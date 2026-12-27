package me.matistan05.minecraftmanhunt.game;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Speedrunner extends Participant {
    private final Map<UUID, Location> lastSeen = new HashMap<>();
    private int lives = 1;

    public Speedrunner(Player player) {
        super(player);
    }

    public int lives() {
        return lives;
    }

    public void setLives(int lives) {
        this.lives = lives;
    }

    public int loseLife() {
        return --lives;
    }

    public void rememberLocation(Location location) {
        lastSeen.put(location.getWorld().getUID(), location);
    }

    public @Nullable Location lastSeenIn(World world) {
        Location location = lastSeen.get(world.getUID());
        return location == null ? null : location.clone();
    }

    public void forgetLocations() {
        lastSeen.clear();
    }
}
