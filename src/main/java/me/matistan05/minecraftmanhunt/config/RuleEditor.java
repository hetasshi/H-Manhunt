package me.matistan05.minecraftmanhunt.config;

import org.bukkit.configuration.Configuration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;
import java.util.function.BiPredicate;

public final class RuleEditor {
    private final JavaPlugin plugin;
    private final BiPredicate<String, Object> writer;

    public RuleEditor(JavaPlugin plugin, BiPredicate<String, Object> writer) {
        this.plugin = plugin;
        this.writer = writer;
    }

    public enum Type {
        BOOLEAN("true или false"),
        INTEGER("целым числом"),
        UNSUPPORTED("поддерживаемым типом");

        private final String hint;

        Type(String hint) {
            this.hint = hint;
        }

        public String hint() {
            return hint;
        }

        static Type of(Object value) {
            if (value instanceof Boolean) {
                return BOOLEAN;
            }
            return value instanceof Integer ? INTEGER : UNSUPPORTED;
        }

        Object parse(String raw) {
            return switch (this) {
                case INTEGER -> Integer.valueOf(raw);
                case BOOLEAN -> switch (raw.toLowerCase(Locale.ROOT)) {
                    case "true" -> true;
                    case "false" -> false;
                    default -> throw new IllegalArgumentException(raw);
                };
                case UNSUPPORTED -> throw new IllegalArgumentException(raw);
            };
        }
    }

    public boolean exists(String key) {
        return plugin.getConfig().contains(key);
    }

    public Type type(String key) {
        Configuration defaults = plugin.getConfig().getDefaults();
        if (defaults == null || ConfigUpdater.VERSION_KEY.equals(key)) {
            return Type.UNSUPPORTED;
        }
        return Type.of(defaults.get(key));
    }

    public Object value(String key) {
        return plugin.getConfig().get(key);
    }

    public boolean set(String key, String raw) {
        boolean saved = writer.test(key, type(key).parse(raw));
        plugin.reloadConfig();
        return saved;
    }

    public List<String> editableKeys() {
        return plugin.getConfig().getKeys(true).stream()
                .filter(key -> type(key) != Type.UNSUPPORTED)
                .toList();
    }

    public List<String> suggestions(String key) {
        return switch (type(key)) {
            case BOOLEAN -> List.of("true", "false");
            case INTEGER -> List.of(String.valueOf(value(key)));
            case UNSUPPORTED -> List.of();
        };
    }
}
