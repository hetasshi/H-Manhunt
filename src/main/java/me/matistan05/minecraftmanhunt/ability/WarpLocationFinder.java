package me.matistan05.minecraftmanhunt.ability;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;

final class WarpLocationFinder {
    private static final int[] ANGLES = {0, 5, 10, 15, 20, 30, 40, 55, 70, 80};
    private static final int[] RADIUS_OFFSETS = {0, -4, 4, -8, 8, -12, 12};
    private static final int[] EXPANDED_RADIUS_OFFSETS = {16, 24};
    private static final int MIN_RADIUS = 4;
    private static final int LOCAL_VERTICAL_RANGE = 22;
    private static final int SURFACE_VERTICAL_RANGE = 8;
    private static final double RADIUS_WEIGHT = 20;
    private static final double WATER_PENALTY = 120;

    private final Location hunter;
    private final Location target;
    private final Vector direction;
    private final int distance;
    private final Executor mainThread;

    private record Step(int angle, int[] radiusOffsets) {
    }

    private record Candidate(Location location, int radiusOffset) {
    }

    private WarpLocationFinder(Location hunter, Location target, int distance, Executor mainThread) {
        this.hunter = hunter;
        this.target = target;
        this.distance = distance;
        this.mainThread = mainThread;
        Vector away = hunter.toVector().subtract(target.toVector()).setY(0);
        this.direction = away.lengthSquared() < 1.0e-6 ? new Vector(1, 0, 0) : away.normalize();
    }

    static CompletableFuture<Optional<Location>> find(Location hunter, Location target, int distance,
                                                      Executor mainThread) {
        List<Step> steps = new ArrayList<>();
        for (int[] offsets : new int[][]{RADIUS_OFFSETS, EXPANDED_RADIUS_OFFSETS}) {
            for (int angle : ANGLES) {
                steps.add(new Step(angle, offsets));
            }
        }
        return new WarpLocationFinder(hunter, target, distance, mainThread).search(steps.iterator());
    }

    private CompletableFuture<Optional<Location>> search(Iterator<Step> steps) {
        if (!steps.hasNext()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        List<Candidate> candidates = candidates(steps.next());
        return loadChunks(candidates).thenComposeAsync(ignored -> {
            Location found = best(candidates, WarpLocationFinder::nearTargetHeight);
            if (found == null && !target.getWorld().hasCeiling()) {
                found = best(candidates, WarpLocationFinder::onSurface);
            }
            if (found == null) {
                return search(steps);
            }
            found.setRotation(hunter.getYaw(), hunter.getPitch());
            return CompletableFuture.completedFuture(Optional.of(found));
        }, mainThread);
    }

    private List<Candidate> candidates(Step step) {
        List<Candidate> candidates = new ArrayList<>();
        for (int angle : step.angle() == 0 ? new int[]{0} : new int[]{step.angle(), -step.angle()}) {
            Vector rotated = direction.clone().rotateAroundY(Math.toRadians(angle));
            for (int offset : step.radiusOffsets()) {
                int radius = Math.max(MIN_RADIUS, distance + offset);
                Location location = target.clone().add(rotated.clone().multiply(radius));
                if (location.getWorld().getWorldBorder().isInside(location)) {
                    candidates.add(new Candidate(location, offset));
                }
            }
        }
        return candidates;
    }

    private static CompletableFuture<Void> loadChunks(List<Candidate> candidates) {
        return CompletableFuture.allOf(candidates.stream()
                .map(candidate -> candidate.location().getWorld().getChunkAtAsync(candidate.location()))
                .toArray(CompletableFuture[]::new));
    }

    private static @Nullable Location best(List<Candidate> candidates,
                                           Function<Location, @Nullable Location> resolver) {
        Location best = null;
        double bestScore = Double.MAX_VALUE;
        for (Candidate candidate : candidates) {
            Location safe = resolver.apply(candidate.location());
            if (safe == null) {
                continue;
            }
            double score = Math.abs(candidate.radiusOffset()) * RADIUS_WEIGHT
                    + Math.abs(safe.getY() - candidate.location().getY())
                    + (safe.getBlock().getType() == Material.WATER ? WATER_PENALTY : 0);
            if (score < bestScore) {
                bestScore = score;
                best = safe;
            }
        }
        return best;
    }

    private static @Nullable Location nearTargetHeight(Location candidate) {
        return findSafe(candidate.getBlock(), LOCAL_VERTICAL_RANGE);
    }

    private static @Nullable Location onSurface(Location candidate) {
        Block ground = candidate.getWorld().getHighestBlockAt(candidate, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        return findSafe(ground.getRelative(0, 1, 0), SURFACE_VERTICAL_RANGE);
    }

    private static @Nullable Location findSafe(Block base, int range) {
        World world = base.getWorld();
        for (int offset = 0; offset <= range; offset++) {
            for (int dy : offset == 0 ? new int[]{0} : new int[]{offset, -offset}) {
                int y = base.getY() + dy;
                if (y <= world.getMinHeight() || y >= world.getMaxHeight() - 1) {
                    continue;
                }
                Block feet = base.getRelative(0, dy, 0);
                if (isSafe(feet)) {
                    return feet.getLocation().add(0.5, 0, 0.5);
                }
            }
        }
        return null;
    }

    private static boolean isSafe(Block feet) {
        if (!isFree(feet) || !isFree(feet.getRelative(0, 1, 0))) {
            return false;
        }
        Block ground = feet.getRelative(0, -1, 0);
        Material type = ground.getType();
        return feet.getType() == Material.WATER || ground.isSolid()
                && type != Material.MAGMA_BLOCK && type != Material.CACTUS && !Tag.CAMPFIRES.isTagged(type);
    }

    private static boolean isFree(Block block) {
        Material type = block.getType();
        return block.isPassable() && type != Material.LAVA && type != Material.POWDER_SNOW
                && type != Material.SWEET_BERRY_BUSH && type != Material.COBWEB && type != Material.WITHER_ROSE
                && type != Material.END_PORTAL && type != Material.NETHER_PORTAL && !Tag.FIRE.isTagged(type);
    }
}
