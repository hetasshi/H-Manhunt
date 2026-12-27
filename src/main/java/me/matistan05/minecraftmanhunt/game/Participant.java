package me.matistan05.minecraftmanhunt.game;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public abstract sealed class Participant permits Hunter, Speedrunner {
    private final UUID id;
    private final String name;

    protected Participant(Player player) {
        this.id = player.getUniqueId();
        this.name = player.getName();
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public @Nullable Player player() {
        return Bukkit.getPlayer(id);
    }
}
