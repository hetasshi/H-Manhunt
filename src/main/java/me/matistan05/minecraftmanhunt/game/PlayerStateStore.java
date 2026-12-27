package me.matistan05.minecraftmanhunt.game;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class PlayerStateStore {
    private final File file;
    private final Logger logger;
    private final Map<UUID, State> states = new HashMap<>();

    public PlayerStateStore(File file, Logger logger) {
        this.file = file;
        this.logger = logger;
        load();
    }

    void capture(Player player) {
        states.putIfAbsent(player.getUniqueId(), new State(
                player.isOp(),
                player.getGameMode(),
                baseValue(player, Attribute.WAYPOINT_TRANSMIT_RANGE),
                baseValue(player, Attribute.WAYPOINT_RECEIVE_RANGE)));
        save();
    }

    public void restore(UUID id) {
        restoreOp(id);
        Player player = Bukkit.getPlayer(id);
        State state = states.get(id);
        if (player == null || state == null) {
            return;
        }
        player.setGameMode(state.gameMode());
        setBaseValue(player, Attribute.WAYPOINT_TRANSMIT_RANGE, state.transmitRange());
        setBaseValue(player, Attribute.WAYPOINT_RECEIVE_RANGE, state.receiveRange());
        states.remove(id);
        save();
    }

    void restoreOp(UUID id) {
        State state = states.get(id);
        Player player = Bukkit.getPlayer(id);
        if (player != null && state != null && state.op()) {
            player.setOp(true);
        }
    }

    public void restoreAll() {
        List.copyOf(states.keySet()).forEach(this::restore);
    }

    private static @Nullable Double baseValue(Player player, Attribute attribute) {
        AttributeInstance instance = player.getAttribute(attribute);
        return instance == null ? null : instance.getBaseValue();
    }

    private static void setBaseValue(Player player, Attribute attribute, @Nullable Double value) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null && value != null) {
            instance.setBaseValue(value);
        }
    }

    private void load() {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String key : yaml.getKeys(false)) {
            ConfigurationSection section = yaml.getConfigurationSection(key);
            if (section == null) {
                continue;
            }
            try {
                states.put(UUID.fromString(key), new State(
                        section.getBoolean("op"),
                        GameMode.valueOf(section.getString("game-mode", GameMode.SURVIVAL.name())),
                        (Double) section.get("transmit-range"),
                        (Double) section.get("receive-range")));
            } catch (IllegalArgumentException | ClassCastException exception) {
                logger.warning("Пропущена повреждённая запись " + key + " в " + file.getName());
            }
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        states.forEach((id, state) -> {
            ConfigurationSection section = yaml.createSection(id.toString());
            section.set("op", state.op());
            section.set("game-mode", state.gameMode().name());
            section.set("transmit-range", state.transmitRange());
            section.set("receive-range", state.receiveRange());
        });
        try {
            yaml.save(file);
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Не удалось сохранить " + file.getName(), exception);
        }
    }

    private record State(boolean op, GameMode gameMode, @Nullable Double transmitRange, @Nullable Double receiveRange) {
    }
}
