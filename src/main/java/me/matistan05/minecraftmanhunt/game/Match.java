package me.matistan05.minecraftmanhunt.game;

import me.matistan05.minecraftmanhunt.config.Settings;
import me.matistan05.minecraftmanhunt.text.Text;
import me.matistan05.minecraftmanhunt.tracking.CompassManager;
import me.matistan05.minecraftmanhunt.tracking.LocatorBar;
import me.matistan05.minecraftmanhunt.tracking.RadarManager;
import me.matistan05.minecraftmanhunt.tracking.TargetFinder;
import me.matistan05.minecraftmanhunt.world.MatchWorldManager;
import me.matistan05.minecraftmanhunt.world.MatchWorldSession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class Match {
    private static final long TICKS_PER_SECOND = 20L;
    private static final long VOTE_DURATION_TICKS = 60 * TICKS_PER_SECOND;
    private static final int RESUME_PROTECTION_TICKS = 100;
    private static final Title.Times TITLE_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofSeconds(1), Duration.ofMillis(500));

    private final Plugin plugin;
    private final Settings settings;
    private final MatchWorldManager worlds;
    private final PlayerStateStore playerStates;
    private final Roster roster = new Roster();
    private final TargetFinder targetFinder;
    private final CompassManager compasses;
    private final RadarManager radar;
    private final TeamManager teams = new TeamManager();
    private final WorldRules worldRules = new WorldRules();
    private final PauseVote vote = new PauseVote();
    private final Set<UUID> spectators = new HashSet<>();

    private Phase phase = Phase.IDLE;
    private int generation;
    private @Nullable MatchWorldSession session;
    private @Nullable BukkitTask countdown;
    private @Nullable BukkitTask voteExpiry;

    public Match(Plugin plugin, Settings settings, PlayerStateStore playerStates) {
        this.plugin = plugin;
        this.settings = settings;
        this.playerStates = playerStates;
        this.worlds = new MatchWorldManager(plugin, settings, () -> phase != Phase.IDLE);
        this.targetFinder = new TargetFinder(settings, roster);
        this.compasses = new CompassManager(plugin, roster, targetFinder);
        this.radar = new RadarManager(plugin, roster);
    }

    public Phase phase() {
        return phase;
    }

    public Roster roster() {
        return roster;
    }

    public CompassManager compasses() {
        return compasses;
    }

    public TargetFinder targetFinder() {
        return targetFinder;
    }

    public MatchWorldManager worlds() {
        return worlds;
    }

    public @Nullable MatchWorldSession session() {
        return session;
    }

    public boolean isActiveHunter(Player player) {
        return phase.isActive() && roster.hunter(player.getUniqueId()) != null;
    }

    public boolean isInvolved(UUID playerId) {
        return phase.isActive() && (roster.contains(playerId) || spectators.contains(playerId));
    }

    public boolean isFrozen(Player player) {
        return switch (phase) {
            case PAUSED -> roster.contains(player.getUniqueId());
            case HEAD_START -> roster.hunter(player.getUniqueId()) != null;
            default -> false;
        };
    }

    public boolean join(Player player, boolean asHunter) {
        UUID id = player.getUniqueId();
        boolean alreadyInRole = asHunter ? roster.hunter(id) != null : roster.speedrunner(id) != null;
        if (alreadyInRole || phase.isActive() && roster.contains(id)) {
            return false;
        }
        Participant participant = asHunter ? new Hunter(player) : new Speedrunner(player);
        roster.add(participant);
        if (phase.isActive()) {
            spectators.remove(id);
            setUp(participant, player, session == null ? null : session.startLocation());
        }
        return true;
    }

    public void leave(Participant participant) {
        roster.remove(participant.id());
        if (phase.isActive()) {
            release(participant);
            checkVote(null);
        }
    }

    public void stopIfRoleEmpty() {
        if (phase != Phase.IDLE && !roster.hasBothRoles()) {
            broadcast("<gray>Игра остановлена: одна из ролей осталась без игроков.");
            stop();
        }
    }

    public void start(CommandSender sender) {
        String problem = startProblem();
        if (problem != null) {
            Text.send(sender, "<red><problem>", Text.arg("problem", problem));
            return;
        }
        if (!settings.matchWorldsEnabled()) {
            begin(null);
            return;
        }
        phase = Phase.PREPARING;
        int expected = ++generation;
        Text.send(sender, "<gray>Подготавливаю матч-мир...");
        worlds.prepare().thenAccept(preparation -> {
            MatchWorldSession prepared = preparation.session();
            if (generation != expected || phase != Phase.PREPARING) {
                if (prepared != null) {
                    worlds.giveBack(prepared);
                }
                return;
            }
            phase = Phase.IDLE;
            if (prepared == null) {
                Text.send(sender, "<red>Не удалось подготовить матч-мир: <white><reason>",
                        Text.arg("reason", preparation.failure()));
                return;
            }
            String lateProblem = startProblem();
            if (lateProblem != null) {
                worlds.giveBack(prepared);
                Text.send(sender, "<red><problem>", Text.arg("problem", lateProblem));
                return;
            }
            Text.send(sender, "<gray>Матч-мир готов, оценка: <white><score>", Text.arg("score", prepared.score()));
            begin(prepared);
        });
    }

    private @Nullable String startProblem() {
        if (phase == Phase.PREPARING) {
            return "Матч-мир уже готовится!";
        }
        if (phase != Phase.IDLE) {
            return "Игра уже идёт!";
        }
        if (roster.speedrunners().isEmpty()) {
            return "Нет спидраннеров!";
        }
        if (roster.hunters().isEmpty()) {
            return "Нет хантеров!";
        }
        List<String> offline = roster.all().stream()
                .filter(participant -> participant.player() == null)
                .map(Participant::name)
                .toList();
        return offline.isEmpty() ? null : "Не в сети: " + String.join(", ", offline);
    }

    private void begin(@Nullable MatchWorldSession preparedSession) {
        session = preparedSession;
        generation++;
        phase = Phase.HEAD_START;

        List<World> matchWorlds = matchWorlds();
        for (World world : matchWorlds) {
            if (settings.dayOnStart()) {
                world.setTime(0);
            }
            if (settings.clearWeatherOnStart()) {
                world.setStorm(false);
                world.setThundering(false);
            }
        }
        teams.create(settings.friendlyFire());
        if (settings.bossBarRadar()) {
            radar.start();
        } else {
            worldRules.override(matchWorlds, GameRules.LOCATOR_BAR, true);
        }

        Location start = resolveStart();
        if (session != null && start != null) {
            start.getWorld().setSpawnLocation(start);
        }
        for (Participant participant : roster.all()) {
            Player player = participant.player();
            if (player != null) {
                setUp(participant, player, start);
            }
        }
        compasses.start();
        startCountdown(settings.headStartSeconds());
    }

    private List<World> matchWorlds() {
        return session == null ? Bukkit.getWorlds() : session.worlds();
    }

    private @Nullable Location resolveStart() {
        if (session != null) {
            return session.startLocation();
        }
        Player first = roster.speedrunners().getFirst().player();
        return settings.teleportOnStart() && first != null ? first.getLocation() : null;
    }

    private void startCountdown(int seconds) {
        if (seconds == 0) {
            run();
            return;
        }
        countdown = plugin.getServer().getScheduler().runTaskTimer(plugin, new Runnable() {
            private int left = seconds;

            @Override
            public void run() {
                if (left == 0) {
                    cancel(countdown);
                    Match.this.run();
                    return;
                }
                broadcast("<gray>Осталось <gradient:#ff4444:#ffaaaa><seconds></gradient> секунд!",
                        Text.arg("seconds", left));
                title("<dark_purple><seconds>", Text.arg("seconds", left));
                left--;
            }
        }, 0L, TICKS_PER_SECOND);
    }

    private void run() {
        phase = Phase.RUNNING;
        title("<gradient:#aa0000:#ff0000><bold>СТАРТ!</bold></gradient>");
        broadcast("<gradient:#ff4444:#ffaaaa>Игра началась!</gradient>");
        for (Player player : roster.onlinePlayers()) {
            player.setFallDistance(0);
            player.playSound(player.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_5, 0.45f, 1.0f);
        }
    }

    private void setUp(Participant participant, Player player, @Nullable Location destination) {
        if (player.isDead()) {
            player.spigot().respawn();
        }
        playerStates.capture(player);
        if (settings.takeAwayOps()) {
            player.setOp(false);
        }
        player.closeInventory();
        player.leaveVehicle();
        if (destination != null) {
            player.teleport(destination, PlayerTeleportEvent.TeleportCause.PLUGIN);
        }
        if (settings.clearInventories()) {
            player.getInventory().clear();
        }
        resetVitals(player);
        revokeAdvancements(player);
        teams.join(participant, player);
        LocatorBar.apply(player, participant instanceof Hunter && !settings.bossBarRadar());

        switch (participant) {
            case Hunter hunter -> {
                if (settings.trackNearest()) {
                    hunter.trackNearest();
                } else {
                    hunter.track(null);
                }
                compasses.give(player);
            }
            case Speedrunner speedrunner -> {
                speedrunner.setLives(settings.speedrunnerLives());
                speedrunner.forgetLocations();
                speedrunner.rememberLocation(player.getLocation());
                if (session != null) {
                    Text.send(player, "<gradient:#55ffaa:#aaffcc><hint></gradient>",
                            Text.arg("hint", session.runnerHint()));
                }
            }
        }
    }

    private static void resetVitals(Player player) {
        player.setGameMode(GameMode.SURVIVAL);
        AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
        player.setHealth(maxHealth == null ? 20 : maxHealth.getValue());
        player.setFoodLevel(20);
        player.setSaturation(5);
        player.setExhaustion(0);
        player.setFireTicks(0);
        player.setFallDistance(0);
        player.clearActivePotionEffects();
    }

    private static void revokeAdvancements(Player player) {
        Iterator<Advancement> advancements = Bukkit.advancementIterator();
        while (advancements.hasNext()) {
            AdvancementProgress progress = player.getAdvancementProgress(advancements.next());
            List.copyOf(progress.getAwardedCriteria()).forEach(progress::revokeCriteria);
        }
    }

    public void onSpeedrunnerDeath(Player player, Speedrunner speedrunner) {
        TagResolver name = Text.arg("name", speedrunner.name());
        int lives = speedrunner.loseLife();
        if (lives > 0) {
            broadcast("<gray>Спидраннер <gradient:#ff4444:#ffaaaa><name></gradient> погиб! "
                    + "Осталось жизней: <white><lives>", name, Text.arg("lives", lives));
            return;
        }
        if (roster.speedrunners().size() == 1) {
            broadcast("<gradient:#aa0000:#ff0000><bold>Последний спидраннер <name> погиб!</bold></gradient>", name);
            broadcast("<gradient:#ff4444:#ffffff><bold>Охотники победили!</bold></gradient>");
            title("<gradient:#aa0000:#ff0000><bold>ПОБЕДА ОХОТНИКОВ!</bold></gradient>");
            stop();
            return;
        }
        broadcast("<gray>Спидраннер <gradient:#ff4444:#ffaaaa><name></gradient> погиб! Осталось спидраннеров: "
                + "<white><left>", name, Text.arg("left", roster.speedrunners().size() - 1));
        roster.remove(speedrunner.id());
        if (settings.spectatorAfterDeath()) {
            teams.leave(speedrunner);
            radar.hide(speedrunner.id());
            playerStates.restoreOp(speedrunner.id());
            spectators.add(speedrunner.id());
            player.setGameMode(GameMode.SPECTATOR);
        } else {
            release(speedrunner);
        }
        checkVote(null);
    }

    public void onDragonDeath(World world) {
        boolean matchDragon = session != null
                ? session.contains(world)
                : Roster.online(roster.speedrunners()).stream().anyMatch(player -> player.getWorld().equals(world));
        if (phase.isActive() && matchDragon) {
            broadcast("<gradient:#55ff55:#00aa00><bold>Дракон Края убит!</bold></gradient>");
            broadcast("<gradient:#55ff55:#ffffff><bold>Спидраннеры победили!</bold></gradient>");
            title("<gradient:#55ff55:#00aa00><bold>ПОБЕДА!</bold></gradient>");
            stop();
        }
    }

    public void onJoin(Player player) {
        if (!isInvolved(player.getUniqueId())) {
            playerStates.restore(player.getUniqueId());
            compasses.take(player);
        }
    }

    public void onQuit(Player player) {
        if (vote.remove(player.getUniqueId())) {
            broadcast("<gray>Игрок <gradient:#ff4444:#ffaaaa><name></gradient> вышел, его голос аннулирован.",
                    Text.arg("name", player.getName()));
        }
        checkVote(player.getUniqueId());
    }

    public @Nullable Location respawnLocation(Player player) {
        return session != null && isInvolved(player.getUniqueId()) ? session.startLocation() : null;
    }

    public void votePause(Player player) {
        boolean pausing = phase == Phase.RUNNING;
        if (!vote.add(player.getUniqueId())) {
            Text.send(player, "<red>Вы уже проголосовали!");
            return;
        }
        broadcast("<gray>Игрок <gradient:#ff4444:#ffaaaa><name></gradient> хочет <action>! (<white><votes>/<total></white>)",
                Text.arg("name", player.getName()),
                Text.arg("action", pausing ? "поставить паузу" : "продолжить игру"),
                Text.arg("votes", vote.count()),
                Text.arg("total", roster.onlinePlayers().size()));
        if (vote.count() == 1) {
            voteExpiry = plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                clearVote();
                broadcast("<gray>Время голосования истекло.");
            }, VOTE_DURATION_TICKS);
        }
        checkVote(null);
    }

    private void checkVote(@Nullable UUID leaving) {
        Set<UUID> eligible = new HashSet<>();
        for (Player player : roster.onlinePlayers()) {
            if (!player.getUniqueId().equals(leaving)) {
                eligible.add(player.getUniqueId());
            }
        }
        if (!vote.isPassed(eligible)) {
            return;
        }
        if (phase == Phase.RUNNING) {
            pause();
        } else if (phase == Phase.PAUSED) {
            resume();
        }
    }

    public void pause() {
        phase = Phase.PAUSED;
        clearVote();
        worldRules.override(matchWorlds(), GameRules.ADVANCE_TIME, false);
        broadcast("<gray>Игра <gradient:#aa0000:#ff0000>приостановлена</gradient>!");
    }

    public void resume() {
        phase = Phase.RUNNING;
        clearVote();
        worldRules.restore(GameRules.ADVANCE_TIME);
        broadcast("<gray>Игра <gradient:#ff4444:#ffaaaa>возобновлена</gradient>!");
        for (Player player : roster.onlinePlayers()) {
            player.setFallDistance(0);
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, RESUME_PROTECTION_TICKS, 255));
        }
    }

    private void clearVote() {
        cancel(voteExpiry);
        voteExpiry = null;
        vote.clear();
    }

    public void stop() {
        stop(false);
    }

    public void shutDown() {
        stop(true);
    }

    private void stop(boolean shuttingDown) {
        boolean wasActive = phase.isActive();
        phase = Phase.IDLE;
        generation++;
        cancel(countdown);
        countdown = null;
        clearVote();
        compasses.stop();
        radar.stop();
        worldRules.restoreAll();
        if (wasActive) {
            roster.all().forEach(this::release);
            spectators.forEach(playerStates::restore);
            teams.remove();
        }
        spectators.clear();
        roster.clear();

        MatchWorldSession finished = session;
        session = null;
        if (finished != null) {
            worlds.release(finished, shuttingDown);
        }
    }

    private void release(Participant participant) {
        teams.leave(participant);
        radar.hide(participant.id());
        playerStates.restore(participant.id());
        Player player = participant.player();
        if (player != null) {
            compasses.take(player);
        }
    }

    private void broadcast(String template, TagResolver... args) {
        Component message = Text.of(template, args);
        roster.onlinePlayers().forEach(player -> player.sendMessage(message));
        spectators.stream().map(Bukkit::getPlayer)
                .filter(player -> player != null)
                .forEach(player -> player.sendMessage(message));
    }

    private void title(String template, TagResolver... args) {
        Title title = Title.title(Text.of(template, args), Component.empty(), TITLE_TIMES);
        roster.onlinePlayers().forEach(player -> player.showTitle(title));
    }

    private static void cancel(@Nullable BukkitTask task) {
        if (task != null) {
            task.cancel();
        }
    }
}
