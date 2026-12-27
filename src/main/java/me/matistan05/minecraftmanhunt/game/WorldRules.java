package me.matistan05.minecraftmanhunt.game;

import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class WorldRules {
    private final Map<GameRule<Boolean>, Map<UUID, Boolean>> originals = new HashMap<>();

    void override(Collection<World> worlds, GameRule<Boolean> rule, boolean value) {
        Map<UUID, Boolean> saved = originals.computeIfAbsent(rule, key -> new HashMap<>());
        for (World world : worlds) {
            Boolean current = world.getGameRuleValue(rule);
            if (current != null) {
                saved.putIfAbsent(world.getUID(), current);
                world.setGameRule(rule, value);
            }
        }
    }

    void restore(GameRule<Boolean> rule) {
        Map<UUID, Boolean> saved = originals.remove(rule);
        if (saved == null) {
            return;
        }
        saved.forEach((worldId, value) -> {
            World world = Bukkit.getWorld(worldId);
            if (world != null) {
                world.setGameRule(rule, value);
            }
        });
    }

    void restoreAll() {
        for (GameRule<Boolean> rule : Map.copyOf(originals).keySet()) {
            restore(rule);
        }
    }
}
