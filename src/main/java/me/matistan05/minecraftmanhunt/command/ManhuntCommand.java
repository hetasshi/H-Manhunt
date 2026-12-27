package me.matistan05.minecraftmanhunt.command;

import me.matistan05.minecraftmanhunt.config.RuleEditor;
import me.matistan05.minecraftmanhunt.config.Settings;
import me.matistan05.minecraftmanhunt.game.Match;
import me.matistan05.minecraftmanhunt.game.Participant;
import me.matistan05.minecraftmanhunt.game.Phase;
import me.matistan05.minecraftmanhunt.game.Roster;
import me.matistan05.minecraftmanhunt.text.Text;
import me.matistan05.minecraftmanhunt.update.UpdateManager;
import me.matistan05.minecraftmanhunt.world.WorldPool;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

public final class ManhuntCommand implements TabExecutor {
    private static final String ALL = "@a";
    private static final String HUNTER = "hunter";
    private static final String SPEEDRUNNER = "speedrunner";
    private static final String NO_PERMISSION = "<red>У вас нет прав на использование этой команды.";
    private static final String HEADER = "<gradient:#ff0000:#ffffff><st>-------</st></gradient> "
            + "<red>Minecraft Manhunt</red> <gradient:#ffffff:#ff0000><st>-------</st></gradient>";
    private static final String FOOTER =
            "<gradient:#ff0000:#ffffff><st>----------------------------------</st></gradient>";

    private final Settings settings;
    private final Match match;
    private final RuleEditor rules;
    private final UpdateManager updates;
    private final Map<String, Subcommand> subcommands = new LinkedHashMap<>();

    public ManhuntCommand(Settings settings, Match match, RuleEditor rules, UpdateManager updates) {
        this.settings = settings;
        this.match = match;
        this.rules = rules;
        this.updates = updates;

        register("add", "<hunter|speedrunner> <игрок...|@a>", "добавить игроков", Access.CONFIGURABLE,
                this::add, this::completeAdd);
        register("remove", "<игрок...|@a>", "удалить игроков", Access.CONFIGURABLE,
                this::remove, this::completeRemove);
        register("start", "", "запуск игры", Access.CONFIGURABLE, this::start, args -> List.of());
        register("reset", "", "сброс игры", Access.CONFIGURABLE, this::reset, args -> List.of());
        register("pause", "", "пауза", Access.OPEN, this::pause, args -> List.of());
        register("unpause", "", "продолжить", Access.OPEN, this::unpause, args -> List.of());
        register("list", "", "список игроков", Access.CONFIGURABLE, this::list, args -> List.of());
        register("rules", "<правило> [значение]", "правила", Access.CONFIGURABLE, this::rules, this::completeRules);
        register("worlds", "<status|prepare|clear>", "пул матч-миров", Access.ADMIN, this::worlds,
                args -> args.length == 1 ? List.of("status", "prepare", "clear")
                        : args.length == 2 && args[0].equals("clear") ? List.of("--all") : List.of());
        register("update", "<check|download>", "обновление плагина", Access.ADMIN, this::update,
                args -> args.length == 1 ? List.of("check", "download") : List.of());
        register("help", "", "справка", Access.CONFIGURABLE, this::help, args -> List.of());
    }

    private enum Access {
        OPEN,
        CONFIGURABLE,
        ADMIN
    }

    @FunctionalInterface
    private interface Handler {
        boolean run(CommandSender sender, String[] args);
    }

    @FunctionalInterface
    private interface Completer {
        Collection<String> complete(String[] args);
    }

    private record Subcommand(String name, String arguments, String description, Access access,
                              Handler handler, Completer completer) {
        private String usage() {
            return ("/manhunt " + name + " " + arguments).trim();
        }
    }

    private void register(String name, String arguments, String description, Access access,
                          Handler handler, Completer completer) {
        subcommands.put(name, new Subcommand(name, arguments, description, access, handler, completer));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             String @NotNull [] args) {
        Subcommand subcommand = args.length == 0 ? null : subcommands.get(args[0].toLowerCase(Locale.ROOT));
        if (subcommand == null) {
            Text.send(sender, "<gray>Неизвестная команда. Справка: <gradient:#ff4444:#ffaaaa>/manhunt help</gradient>");
            return true;
        }
        if (!isAllowed(sender, subcommand)) {
            Text.send(sender, NO_PERMISSION);
            return true;
        }
        if (!subcommand.handler().run(sender, Arrays.copyOfRange(args, 1, args.length))) {
            Text.send(sender, "<gray>Использование: <white><usage>", Text.arg("usage", subcommand.usage()));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                                      String @NotNull [] args) {
        Collection<String> options;
        if (args.length <= 1) {
            options = subcommands.values().stream()
                    .filter(subcommand -> isAllowed(sender, subcommand))
                    .map(Subcommand::name)
                    .toList();
        } else {
            Subcommand subcommand = subcommands.get(args[0].toLowerCase(Locale.ROOT));
            if (subcommand == null || !isAllowed(sender, subcommand)) {
                return List.of();
            }
            options = subcommand.completer().complete(Arrays.copyOfRange(args, 1, args.length));
        }
        String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }

    private boolean isAllowed(CommandSender sender, Subcommand subcommand) {
        return switch (subcommand.access()) {
            case OPEN -> true;
            case CONFIGURABLE -> !settings.permissionsEnabled() || hasPermission(sender, subcommand.name());
            case ADMIN -> hasPermission(sender, subcommand.name());
        };
    }

    private static boolean hasPermission(CommandSender sender, String subcommand) {
        return sender.hasPermission("manhunt." + subcommand);
    }

    private boolean help(CommandSender sender, String[] args) {
        Text.send(sender, HEADER);
        Text.send(sender, "<gray>Modded by <gradient:#ff0000:#aa0000>hetashi</gradient>");
        for (Subcommand subcommand : subcommands.values()) {
            if (isAllowed(sender, subcommand)) {
                Text.send(sender, "<dark_gray>» <gradient:#ff4444:#ffaaaa><usage></gradient> <gray>- <description>",
                        Text.arg("usage", subcommand.usage()), Text.arg("description", subcommand.description()));
            }
        }
        Text.send(sender, FOOTER);
        return true;
    }

    private boolean add(CommandSender sender, String[] args) {
        if (args.length < 2 || !args[0].equals(HUNTER) && !args[0].equals(SPEEDRUNNER)) {
            return false;
        }
        boolean asHunter = args[0].equals(HUNTER);
        Collection<? extends Player> targets = args[1].equals(ALL)
                ? List.copyOf(Bukkit.getOnlinePlayers())
                : Stream.of(args).skip(1).map(Bukkit::getPlayerExact).filter(player -> player != null).toList();
        long added = targets.stream().filter(player -> match.join(player, asHunter)).count();
        if (added == 0) {
            Text.send(sender, "<red>Никто не добавлен: игроки не в сети, уже в этой роли или матч уже идёт.");
        } else {
            Text.send(sender, "<gray>Добавлено <role>: <gradient:#ff4444:#ffaaaa><count>",
                    Text.arg("role", asHunter ? "охотников" : "спидраннеров"), Text.arg("count", added));
        }
        return true;
    }

    private Collection<String> completeAdd(String[] args) {
        if (args.length == 1) {
            return List.of(SPEEDRUNNER, HUNTER);
        }
        if (args.length > 2 && args[1].equals(ALL)) {
            return List.of();
        }
        Roster roster = match.roster();
        List<String> options = new ArrayList<>(args.length == 2 ? List.of(ALL) : List.of());
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean inRole = args[0].equals(HUNTER)
                    ? roster.hunter(player.getUniqueId()) != null
                    : roster.speedrunner(player.getUniqueId()) != null;
            if (!inRole && !isAlreadyTyped(args, player.getName())) {
                options.add(player.getName());
            }
        }
        return options;
    }

    private boolean remove(CommandSender sender, String[] args) {
        if (args.length == 0) {
            return false;
        }
        List<Participant> targets = args[0].equals(ALL)
                ? match.roster().all()
                : Stream.of(args).distinct().map(match.roster()::byName).filter(found -> found != null).toList();
        if (targets.isEmpty()) {
            Text.send(sender, "<red>Таких игроков нет в составе матча!");
            return true;
        }
        targets.forEach(match::leave);
        Text.send(sender, "<gray>Удалено игроков: <gradient:#ff4444:#ffaaaa><count>", Text.arg("count", targets.size()));
        match.stopIfRoleEmpty();
        return true;
    }

    private Collection<String> completeRemove(String[] args) {
        if (args.length > 1 && args[0].equals(ALL)) {
            return List.of();
        }
        List<String> options = new ArrayList<>(args.length == 1 ? List.of(ALL) : List.of());
        match.roster().all().stream()
                .map(Participant::name)
                .filter(name -> !isAlreadyTyped(args, name))
                .forEach(options::add);
        return options;
    }

    private static boolean isAlreadyTyped(String[] args, String name) {
        return Stream.of(args).limit(args.length - 1L).anyMatch(name::equalsIgnoreCase);
    }

    private boolean start(CommandSender sender, String[] args) {
        match.start(sender);
        return true;
    }

    private boolean reset(CommandSender sender, String[] args) {
        match.stop();
        Text.send(sender, "<gray>Игра <gradient:#aa0000:#ff0000>сброшена</gradient>!");
        return true;
    }

    private boolean pause(CommandSender sender, String[] args) {
        return changePause(sender, "pause", Phase.RUNNING, "<red>Игра уже на паузе!", match::pause);
    }

    private boolean unpause(CommandSender sender, String[] args) {
        return changePause(sender, "unpause", Phase.PAUSED, "<red>Игра не на паузе!", match::resume);
    }

    private boolean changePause(CommandSender sender, String subcommand, Phase required, String wrongPhase,
                                Runnable action) {
        boolean canForce = hasPermission(sender, subcommand);
        boolean canVote = sender instanceof Player player && match.roster().contains(player.getUniqueId());
        if (!canForce && !canVote) {
            Text.send(sender, "<red>Голосовать могут только участники матча!");
        } else if (match.phase() != Phase.RUNNING && match.phase() != Phase.PAUSED) {
            Text.send(sender, "<red>Игра не запущена!");
        } else if (required == Phase.RUNNING && !settings.pauseEnabled()) {
            Text.send(sender, "<red>Паузы отключены!");
        } else if (match.phase() != required) {
            Text.send(sender, wrongPhase);
        } else if (canForce) {
            action.run();
        } else {
            match.votePause((Player) sender);
        }
        return true;
    }

    private boolean list(CommandSender sender, String[] args) {
        Roster roster = match.roster();
        if (roster.all().isEmpty()) {
            Text.send(sender, "<red>В матче нет игроков!");
            return true;
        }
        Text.send(sender, HEADER);
        listRole(sender, "<gradient:#ff4444:#ffaaaa>Спидраннеры:</gradient>", "<dark_green>", roster.speedrunners());
        listRole(sender, "<gradient:#aa0000:#ff0000>Хантеры:</gradient>", "<dark_red>", roster.hunters());
        Text.send(sender, FOOTER);
        return true;
    }

    private static void listRole(CommandSender sender, String title, String color, List<? extends Participant> role) {
        if (role.isEmpty()) {
            return;
        }
        Text.send(sender, title);
        for (Participant participant : role) {
            Text.send(sender, color + "<name>" + (participant.player() == null ? " <gray>(не в сети)" : ""),
                    Text.arg("name", participant.name()));
        }
    }

    private boolean rules(CommandSender sender, String[] args) {
        if (args.length != 1 && args.length != 2) {
            return false;
        }
        String key = args[0];
        if (!rules.exists(key)) {
            Text.send(sender, "<red>Такого правила нет. Проверьте файл config.yml.");
            return true;
        }
        RuleEditor.Type type = rules.type(key);
        if (type == RuleEditor.Type.UNSUPPORTED) {
            Text.send(sender, "<red>Этот параметр можно изменить только в config.yml.");
            return true;
        }
        if (args.length == 1) {
            Text.send(sender, "<gray>Значение правила <gradient:#ff4444:#ffaaaa><key></gradient>: <white><value>",
                    Text.arg("key", key), Text.arg("value", rules.value(key)));
            return true;
        }
        try {
            if (rules.set(key, args[1])) {
                Text.send(sender, "<gray>Правило <gradient:#ff4444:#ffaaaa><key></gradient> изменено на: <white><value>",
                        Text.arg("key", key), Text.arg("value", rules.value(key)));
            } else {
                Text.send(sender, "<red>Не удалось сохранить правило, подробности в консоли сервера.");
            }
        } catch (IllegalArgumentException exception) {
            Text.send(sender, "<red>Значение должно быть <hint>!", Text.arg("hint", type.hint()));
        }
        return true;
    }

    private Collection<String> completeRules(String[] args) {
        return switch (args.length) {
            case 1 -> rules.editableKeys();
            case 2 -> rules.suggestions(args[0]);
            default -> List.of();
        };
    }

    private boolean worlds(CommandSender sender, String[] args) {
        if (args.length == 0) {
            return false;
        }
        WorldPool pool = match.worlds().pool();
        switch (args[0]) {
            case "status" -> {
                WorldPool.Status status = pool.status();
                Text.send(sender, "<gray>Пул матч-миров: READY=<white><ready></white>, PREPARING=<white><preparing></white>, "
                                + "ACTIVE=<white><active></white>, USED=<white><used></white>, FAILED=<white><failed></white>, "
                                + "подготовка=<white><batch></white>",
                        Text.arg("ready", status.ready()), Text.arg("preparing", status.preparing()),
                        Text.arg("active", status.active()), Text.arg("used", status.used()),
                        Text.arg("failed", status.failed()),
                        Text.arg("batch", status.batchRunning() ? "идёт" : "не идёт"));
            }
            case "prepare" -> {
                if (!settings.matchWorldsEnabled() || !settings.poolEnabled()) {
                    Text.send(sender, "<red>Пул отключён: проверьте match-worlds.enabled и match-worlds.pool.enabled.");
                } else if (pool.startBatch()) {
                    Text.send(sender, "<gray>Подготовка партии матч-миров запущена.");
                } else {
                    Text.send(sender, "<red>Партия матч-миров уже готовится!");
                }
            }
            case "clear" -> {
                if (args.length == 2 && args[1].equals("--all")) {
                    match.stop();
                }
                Text.send(sender, "<gray>Удаляется комплектов: <white><count>", Text.arg("count", pool.clear()));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private boolean update(CommandSender sender, String[] args) {
        if (args.length != 1) {
            return false;
        }
        switch (args[0]) {
            case "check" -> updates.check(sender, false);
            case "download" -> updates.check(sender, true);
            default -> {
                return false;
            }
        }
        return true;
    }
}
