package me.matistan05.minecraftmanhunt.ability;

import me.matistan05.minecraftmanhunt.config.Settings;
import me.matistan05.minecraftmanhunt.game.Hunter;
import me.matistan05.minecraftmanhunt.game.Match;
import me.matistan05.minecraftmanhunt.game.Phase;
import me.matistan05.minecraftmanhunt.text.Text;
import me.matistan05.minecraftmanhunt.tracking.TargetFinder;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class WarpShadows {
    private static final long SEARCH_TIMEOUT_SECONDS = 30;

    private final Settings settings;
    private final Match match;
    private final TargetFinder targetFinder;

    private final Executor mainThread;
    private final Logger logger;
    private final Set<UUID> searching = new HashSet<>();

    public WarpShadows(Plugin plugin, Settings settings, Match match, TargetFinder targetFinder) {
        this.settings = settings;
        this.match = match;
        this.targetFinder = targetFinder;
        this.mainThread = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
        this.logger = plugin.getLogger();
    }

    public void use(Player player) {
        Hunter hunter = match.roster().hunter(player.getUniqueId());
        if (hunter == null || !settings.casualEnabled() || player.isDead()) {
            return;
        }
        if (match.phase() != Phase.RUNNING) {
            Text.send(player, "<red>Способности доступны только во время игры!");
            return;
        }
        long now = System.currentTimeMillis();
        if (now < hunter.warpReadyAt()) {
            Text.send(player, "<red>Способность на перезарядке! Осталось: <white><seconds>с",
                    Text.arg("seconds", Math.ceilDiv(hunter.warpReadyAt() - now, 1000L)));
            return;
        }
        TargetFinder.Target target = targetFinder.find(hunter, player);
        if (target == null) {
            Text.send(player, "<red>Цель не найдена!");
            return;
        }
        int distance = settings.warpMaxDistance();
        if (player.getLocation().distance(target.location()) <= distance + settings.warpBufferZone()) {
            Text.send(player, "<gradient:#ffaa00:#ffff55>Вы уже близко!</gradient>");
            return;
        }
        if (!searching.add(player.getUniqueId())) {
            Text.send(player, "<gray>Уже ищу точку для варпа...");
            return;
        }
        player.closeInventory();
        WarpLocationFinder.find(player.getLocation(), target.location(), distance, mainThread)
                .orTimeout(SEARCH_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .thenComposeAsync(destination -> warp(player, hunter, destination.orElse(null)), mainThread)
                .whenCompleteAsync((ignored, failure) -> {
                    searching.remove(player.getUniqueId());
                    if (failure != null) {
                        logger.log(Level.WARNING, "Не удалось выполнить варп игрока " + player.getName(), failure);
                        Text.send(player, "<red>Телепортация не удалась, попробуйте ещё раз.");
                    }
                }, mainThread);
    }

    private CompletableFuture<Void> warp(Player player, Hunter hunter, @Nullable Location destination) {
        if (!canWarp(player, hunter)) {
            return CompletableFuture.completedFuture(null);
        }
        if (destination == null || !destination.getWorld().equals(player.getWorld())) {
            Text.send(player, "<red>Безопасная точка для варпа не найдена!");
            return CompletableFuture.completedFuture(null);
        }
        player.leaveVehicle();
        return player.teleportAsync(destination, PlayerTeleportEvent.TeleportCause.PLUGIN)
                .thenAcceptAsync(teleported -> finish(player, hunter, teleported), mainThread);
    }

    private boolean canWarp(Player player, Hunter hunter) {
        return player.isOnline() && !player.isDead() && match.phase() == Phase.RUNNING
                && match.roster().hunter(player.getUniqueId()) == hunter;
    }

    private void finish(Player player, Hunter hunter, boolean teleported) {
        if (!teleported) {
            Text.send(player, "<red>Телепортация не удалась, попробуйте ещё раз.");
            return;
        }
        player.setFallDistance(0);
        hunter.setWarpReadyAt(System.currentTimeMillis() + settings.warpCooldownSeconds() * 1000L);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
        Text.send(player, "<gradient:#aa00ff:#ff55ff><bold>ВАРП ТЕНИ ИСПОЛЬЗОВАН!</bold></gradient>");
    }
}
