package me.matistan05.minecraftmanhunt.world;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

public final class MatchWorldSession {
    private final String baseName;
    private final @Nullable String poolEntryId;
    private final Evaluation evaluation;

    MatchWorldSession(String baseName, @Nullable String poolEntryId, Evaluation evaluation) {
        this.baseName = baseName;
        this.poolEntryId = poolEntryId;
        this.evaluation = evaluation;
    }

    public String baseName() {
        return baseName;
    }

    @Nullable String poolEntryId() {
        return poolEntryId;
    }

    public String runnerHint() {
        return evaluation.runnerHint();
    }

    public int score() {
        return evaluation.score();
    }

    String details() {
        return evaluation.details();
    }

    public @Nullable Location startLocation() {
        World world = Bukkit.getWorld(baseName);
        return world == null ? null : evaluation.start().in(world);
    }

    public List<World> worlds() {
        return WorldSets.worldNames(baseName).stream().map(Bukkit::getWorld).filter(Objects::nonNull).toList();
    }

    public boolean contains(@Nullable World world) {
        return world != null && WorldSets.worldNames(baseName).contains(world.getName());
    }

    public @Nullable World linkedWorld(World.Environment environment) {
        String name = WorldSets.worldName(baseName, environment);
        return name == null ? null : Bukkit.getWorld(name);
    }
}
