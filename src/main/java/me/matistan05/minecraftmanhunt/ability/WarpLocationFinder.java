package me.matistan05.minecraftmanhunt.ability;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

final class WarpLocationFinder {
    private static final int[] ANGLES = {0, 5, 10, 15, 20, 30, 40, 55, 70, 80};
    private static final int[] RADIUS_OFFSETS = {0, -4, 4, -8, 8, -12, 12};
    private static final int[] EXPANDED_RADIUS_OFFSETS = {16, 24};
    private static final int LOCAL_VERTICAL_RANGE = 22;
    private static final int SURFACE_VERTICAL_RANGE = 8;
    private static final double RADIUS_WEIGHT = 20;
    private static final double WATER_PENALTY = 120;

    private WarpLocationFinder() {
    }

    static @Nullable Location find(Location hunter, Location target, int distance) {
        Vector direction = hunter.toVector().subtract(target.toVector()).setY(0);
        if (direction.lengthSquared() < 1.0e-6) {
            direction = new Vector(1, 0, 0);
        }
        direction.normalize();

        for (int[] offsets : new int[][]{RADIUS_OFFSETS, EXPANDED_RADIUS_OFFSETS}) {
            Location found = search(target, direction, distance, offsets, WarpLocationFinder::nearTargetHeight);
            if (found == null && !target.getWorld().hasCeiling()) {
                found = search(target, direction, distance, offsets, WarpLocationFinder::onSurface);
            }
            if (found != null) {
                found.setYaw(hunter.getYaw());
                found.setPitch(hunter.getPitch());
                return found;
            }
        }
        return null;
    }

    private static @Nullable Location search(Location target, Vector direction, int distance, int[] radiusOffsets,
                                             Function<Location, @Nullable Location> resolver) {
        for (int angle : ANGLES) {
            Location best = null;
            double bestScore = Double.MAX_VALUE;
            for (int signedAngle : angle == 0 ? new int[]{0} : new int[]{angle, -angle}) {
                Vector rotated = direction.clone().rotateAroundY(Math.toRadians(signedAngle));
                for (int offset : radiusOffsets) {
                    int radius = Math.max(4, distance + offset);
                    Location candidate = target.clone().add(rotated.clone().multiply(radius));
                    if (!candidate.getWorld().getWorldBorder().isInside(candidate)) {
                        continue;
                    }
                    Location safe = resolver.apply(candidate);
                    if (safe == null) {
                        continue;
                    }
                    double score = Math.abs(offset) * RADIUS_WEIGHT + Math.abs(safe.getY() - candidate.getY())
                            + (safe.getBlock().getType() == Material.WATER ? WATER_PENALTY : 0);
                    if (score < bestScore) {
                        bestScore = score;
                        best = safe;
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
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
