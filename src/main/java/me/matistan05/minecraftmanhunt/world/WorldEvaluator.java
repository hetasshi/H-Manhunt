package me.matistan05.minecraftmanhunt.world;

import me.matistan05.minecraftmanhunt.config.Settings;
import org.bukkit.Chunk;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.generator.structure.Structure;
import org.bukkit.loot.LootTable;
import org.bukkit.util.BiomeSearchResult;
import org.bukkit.util.StructureSearchResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.IntUnaryOperator;
import java.util.function.ToIntFunction;

final class WorldEvaluator {
    private static final int LAND_SEARCH_RADIUS = 2048;
    private static final int SPAWN_RADIUS = 32;
    private static final int HINT_DISTANCE = 48;
    private static final int SAFE_SURFACE_SPREAD = 24;
    private static final int CHEST_TO_LAVA_RADIUS = 6;
    private static final int STRUCTURE_SPACING_CHUNKS = 24;
    private static final long CHUNK_TIMEOUT_MINUTES = 5;

    private final Settings settings;
    private final MainThread mainThread;

    WorldEvaluator(Settings settings, MainThread mainThread) {
        this.settings = settings;
        this.mainThread = mainThread;
    }

    private static final class Survey {
        private final World world;
        private Location spawn;
        private final StringBuilder details;
        private final List<Anchor> anchors = new ArrayList<>();
        private int score;

        private Survey(World world, long seed) {
            this.world = world;
            this.spawn = findLand(world);
            this.details = new StringBuilder("seed=").append(seed);
        }

        private void add(String name, Object value, int points) {
            score += points;
            details.append(", ").append(name).append('=').append(value).append('(').append(points).append(')');
        }

        private void add(Anchor anchor) {
            add(anchor.type().key, anchor.distance() + "b", anchor.score());
            anchors.add(anchor);
        }
    }

    enum AnchorType {
        VILLAGE("village", "деревня", 70, 12,
                Structure.VILLAGE_PLAINS, Structure.VILLAGE_DESERT, Structure.VILLAGE_SAVANNA,
                Structure.VILLAGE_SNOWY, Structure.VILLAGE_TAIGA),
        RUINED_PORTAL("ruined-portal", "разрушенный портал", 56, 12,
                Structure.RUINED_PORTAL, Structure.RUINED_PORTAL_DESERT, Structure.RUINED_PORTAL_JUNGLE,
                Structure.RUINED_PORTAL_MOUNTAIN, Structure.RUINED_PORTAL_SWAMP),
        SHIPWRECK("shipwreck", "корабль", 40, 14, Structure.SHIPWRECK, Structure.SHIPWRECK_BEACHED),
        PILLAGER_OUTPOST("pillager-outpost", "башня разбойников", 18, 24, Structure.PILLAGER_OUTPOST),
        WOODLAND_MANSION("woodland-mansion", "лесной особняк", 24, 28, Structure.MANSION);

        private final String key;
        private final String title;
        private final int maxScore;
        private final int blocksPerPoint;
        private final List<Structure> structures;

        AnchorType(String key, String title, int maxScore, int blocksPerPoint, Structure... structures) {
            this.key = key;
            this.title = title;
            this.maxScore = maxScore;
            this.blocksPerPoint = blocksPerPoint;
            this.structures = List.of(structures);
        }

        private int score(int distance) {
            return Math.max(0, maxScore - distance / blocksPerPoint);
        }

        private boolean isRare() {
            return this == PILLAGER_OUTPOST || this == WOODLAND_MANSION;
        }
    }

    private record Anchor(AnchorType type, Location location, int distance, int score, @Nullable Smith smith) {
        private String title() {
            return smith == null ? type.title : type.title + " с кузницей";
        }
    }

    private enum Smith {
        TOOLSMITH("village/village_toolsmith", 18),
        WEAPONSMITH("village/village_weaponsmith", 28);

        private final String lootTable;
        private final int bonus;

        Smith(String lootTable, int bonus) {
            this.lootTable = lootTable;
            this.bonus = bonus;
        }
    }

    CompletableFuture<Evaluation> evaluate(World world, long seed) {
        Survey survey = new Survey(world, seed);
        CompletableFuture<Void> steps = loadArea(world, survey.spawn, SPAWN_RADIUS)
                .thenRun(() -> scoreSpawn(survey));
        for (AnchorType type : AnchorType.values()) {
            steps = steps.thenCompose(ignored -> surveyStructure(survey, type));
        }
        return steps.thenCompose(ignored -> {
            Anchor anchor = pickAnchor(survey.anchors, candidate -> settings.anchorWeight(candidate.type().key),
                    ThreadLocalRandom.current()::nextInt);
            return findStart(survey, anchor).thenCompose(start ->
                    describeStart(survey, start, anchor).thenApply(hint -> new Evaluation(
                            StartPoint.of(start), survey.score, survey.details.toString(), hint)));
        });
    }

    private CompletableFuture<Void> loadArea(World world, Location center, int radius) {
        CompletableFuture<Void> loaded = new CompletableFuture<>();
        world.getChunksAtAsync(
                (center.getBlockX() - radius) >> 4, (center.getBlockZ() - radius) >> 4,
                (center.getBlockX() + radius) >> 4, (center.getBlockZ() + radius) >> 4,
                false, () -> loaded.complete(null));
        return loaded.orTimeout(CHUNK_TIMEOUT_MINUTES, TimeUnit.MINUTES).thenRunAsync(() -> { }, mainThread);
    }

    private static Location findLand(World world) {
        Location origin = new Location(world, 0.5, world.getSeaLevel() + 1, 0.5);
        BiomeSearchResult land = world.locateNearestBiome(origin, LAND_SEARCH_RADIUS, 64, 64,
                    Biome.PLAINS, Biome.SUNFLOWER_PLAINS, Biome.FOREST, Biome.FLOWER_FOREST, Biome.BIRCH_FOREST,
                    Biome.DARK_FOREST, Biome.SAVANNA, Biome.TAIGA, Biome.JUNGLE, Biome.SPARSE_JUNGLE, Biome.MEADOW,
                    Biome.CHERRY_GROVE, Biome.SNOWY_PLAINS, Biome.SNOWY_TAIGA, Biome.DESERT);
        return land == null ? origin : land.getLocation();
    }

    private static void scoreSpawn(Survey survey) {
        World world = survey.world;
        Location surface = findSafeSurface(world, survey.spawn, 12);
        if (surface == null) {
            survey.add("safe_spawn", "no", -15);
        } else {
            survey.spawn = surface;
            survey.add("safe_spawn", "yes", 16);
        }
        Location spawn = survey.spawn;

        String biome = biomeAt(world, spawn.getBlockX(), spawn.getBlockZ());
        survey.add("biome", biome, scoreBiome(biome));

        int logs = countLogs(world, spawn.getBlockX(), spawn.getBlockZ(), 16);
        survey.add("wood", logs, Math.min(20, logs * 2));

        int relief = 0;
        int centerY = surfaceY(world, spawn.getBlockX(), spawn.getBlockZ());
        for (int x = -SPAWN_RADIUS; x <= SPAWN_RADIUS; x += 8) {
            for (int z = -SPAWN_RADIUS; z <= SPAWN_RADIUS; z += 8) {
                int y = surfaceY(world, spawn.getBlockX() + x, spawn.getBlockZ() + z);
                relief = Math.max(relief, Math.abs(y - centerY));
            }
        }
        survey.add("relief", relief, Math.min(15, relief / 2));
    }

    static int scoreBiome(String biome) {
        if (containsAny(biome, "ocean", "river")) {
            return -25;
        }
        if (containsAny(biome, "plains", "forest", "savanna")) {
            return 25;
        }
        if (containsAny(biome, "jungle", "taiga", "cherry")) {
            return 18;
        }
        return containsAny(biome, "desert", "badlands") ? 8 : 10;
    }

    private CompletableFuture<Void> surveyStructure(Survey survey, AnchorType type) {
        CompletableFuture<List<Location>> search = CompletableFuture.completedFuture(new ArrayList<>());
        int radiusChunks = type.isRare()
                ? settings.rareStructureSearchRadiusChunks()
                : settings.structureSearchRadiusChunks();
        for (Structure structure : type.structures) {
            search = search.thenApplyAsync(found -> {
                Location location = locate(survey, structure, radiusChunks);
                if (location != null) {
                    found.add(location);
                }
                return found;
            }, mainThread);
        }
        return search.thenCompose(found -> {
            found.sort(Comparator.comparingInt(location -> horizontalDistance(survey.spawn, location)));
            if (type == AnchorType.VILLAGE) {
                return surveyVillages(survey, found);
            }
            if (found.isEmpty()) {
                survey.details.append(", ").append(type.key).append("=none");
            } else {
                Location nearest = found.getFirst();
                int distance = horizontalDistance(survey.spawn, nearest);
                survey.add(new Anchor(type, nearest, distance, type.score(distance), null));
            }
            return CompletableFuture.completedFuture(null);
        });
    }

    private static @Nullable Location locate(Survey survey, Structure structure, int radiusChunks) {
        int cells = Math.ceilDiv(radiusChunks, STRUCTURE_SPACING_CHUNKS);
        StructureSearchResult result = survey.world.locateNearestStructure(survey.spawn, structure, cells, false);
        if (result == null || horizontalDistance(survey.spawn, result.getLocation()) > radiusChunks * 16) {
            return null;
        }
        return result.getLocation();
    }

    private CompletableFuture<Void> surveyVillages(Survey survey, List<Location> villages) {
        List<Anchor> candidates = new ArrayList<>();
        CompletableFuture<Void> steps = CompletableFuture.completedFuture(null);
        int radius = settings.smithSearchRadiusBlocks();
        for (Location village : villages) {
            steps = steps.thenCompose(ignored -> loadArea(survey.world, village, radius)).thenRun(() -> {
                Smith smith = findSmith(survey.world, village, radius);
                int distance = horizontalDistance(survey.spawn, village);
                int score = AnchorType.VILLAGE.score(distance) + (smith == null ? 0 : smith.bonus);
                candidates.add(new Anchor(AnchorType.VILLAGE, village, distance, score, smith));
            });
        }
        return steps.thenRun(() -> {
            Anchor best = chooseVillage(candidates);
            if (best == null) {
                survey.details.append(", village=").append(candidates.isEmpty() ? "none" : "no_smith");
                return;
            }
            survey.add(best);
            survey.details.append(", smith=").append(best.smith() == null ? "none" : best.smith());
        });
    }

    private @Nullable Anchor chooseVillage(List<Anchor> candidates) {
        Comparator<Anchor> byScore = Comparator.comparingInt(Anchor::score);
        if (settings.preferSmithVillage() || settings.requireSmithVillage()) {
            Anchor withSmith = candidates.stream().filter(anchor -> anchor.smith() != null).max(byScore).orElse(null);
            if (withSmith != null || settings.requireSmithVillage()) {
                return withSmith;
            }
        }
        return candidates.stream().max(byScore).orElse(null);
    }

    private static @Nullable Smith findSmith(World world, Location village, int radius) {
        Smith best = null;
        for (int x = (village.getBlockX() - radius) >> 4; x <= (village.getBlockX() + radius) >> 4; x++) {
            for (int z = (village.getBlockZ() - radius) >> 4; z <= (village.getBlockZ() + radius) >> 4; z++) {
                Chunk chunk = world.getChunkAt(x, z);
                for (BlockState state : chunk.getTileEntities(block -> block.getType() == Material.CHEST, false)) {
                    Smith smith = smithOf(state);
                    if (smith != null && (best == null || smith.bonus > best.bonus) && hasLavaNearby(state.getBlock())) {
                        best = smith;
                    }
                }
            }
        }
        return best;
    }

    private static @Nullable Smith smithOf(BlockState state) {
        LootTable lootTable = state instanceof Chest chest ? chest.getLootTable() : null;
        if (lootTable != null) {
            for (Smith smith : Smith.values()) {
                if (lootTable.getKey().getKey().endsWith(smith.lootTable)) {
                    return smith;
                }
            }
        }
        return null;
    }

    private static boolean hasLavaNearby(Block chest) {
        for (int x = -CHEST_TO_LAVA_RADIUS; x <= CHEST_TO_LAVA_RADIUS; x++) {
            for (int z = -CHEST_TO_LAVA_RADIUS; z <= CHEST_TO_LAVA_RADIUS; z++) {
                for (int y = -5; y <= 4; y++) {
                    if (chest.getRelative(x, y, z).getType() == Material.LAVA) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    static <T> @Nullable T pickAnchor(List<T> anchors, ToIntFunction<T> weight, IntUnaryOperator random) {
        int total = anchors.stream().mapToInt(weight).sum();
        if (total <= 0) {
            return null;
        }
        int roll = random.applyAsInt(total);
        for (T anchor : anchors) {
            roll -= weight.applyAsInt(anchor);
            if (roll < 0) {
                return anchor;
            }
        }
        return null;
    }

    private CompletableFuture<Location> findStart(Survey survey, @Nullable Anchor anchor) {
        CompletableFuture<Location> search = CompletableFuture.completedFuture(null);
        if (anchor != null) {
            Vector direction = survey.spawn.toVector().subtract(anchor.location().toVector()).setY(0);
            if (direction.lengthSquared() < 1) {
                direction = new Vector(1, 0, 0);
            }
            direction.normalize().multiply(settings.startDistanceFromAnchor());
            for (int degrees : new int[]{0, 90, -90, 180}) {
                Location candidate = anchor.location().clone()
                        .add(direction.clone().rotateAroundY(Math.toRadians(degrees)));
                search = search.thenCompose(found -> found != null
                        ? CompletableFuture.completedFuture(found)
                        : safeSurfaceNear(survey.world, candidate));
            }
        }
        return search
                .thenCompose(found -> found != null
                        ? CompletableFuture.completedFuture(found)
                        : safeSurfaceNear(survey.world, survey.spawn))
                .thenApply(found -> found != null ? found : survey.spawn.toCenterLocation());
    }

    private CompletableFuture<Location> safeSurfaceNear(World world, Location center) {
        return loadArea(world, center, SAFE_SURFACE_SPREAD)
                .thenApply(ignored -> findSafeSurface(world, center, SAFE_SURFACE_SPREAD));
    }

    private static @Nullable Location findSafeSurface(World world, Location center, int spread) {
        int step = Math.max(1, spread / 2);
        Location best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int dx = -spread; dx <= spread; dx += step) {
            for (int dz = -spread; dz <= spread; dz += step) {
                int distance = Math.abs(dx) + Math.abs(dz);
                Block ground = world.getBlockAt(center.getBlockX() + dx,
                        surfaceY(world, center.getBlockX() + dx, center.getBlockZ() + dz), center.getBlockZ() + dz);
                if (distance < bestDistance && isSafeGround(ground)) {
                    bestDistance = distance;
                    best = ground.getLocation().add(0.5, 1, 0.5);
                }
            }
        }
        return best;
    }

    private static boolean isSafeGround(Block ground) {
        Block feet = ground.getRelative(0, 1, 0);
        return ground.isSolid()
                && ground.getType() != Material.MAGMA_BLOCK
                && ground.getType() != Material.CACTUS
                && ground.getType() != Material.POWDER_SNOW
                && feet.isPassable() && !feet.isLiquid()
                && feet.getRelative(0, 1, 0).isPassable();
    }

    private CompletableFuture<String> describeStart(Survey survey, Location start, @Nullable Anchor anchor) {
        if (anchor != null) {
            Location target = anchor.location();
            return CompletableFuture.completedFuture("Рядом есть " + anchor.title()
                    + ": X " + target.getBlockX() + ", Z " + target.getBlockZ()
                    + " (≈" + horizontalDistance(start, target) + " блоков, " + direction(start, target) + ").");
        }
        return loadArea(survey.world, start, HINT_DISTANCE).thenApply(ignored -> describeSurroundings(survey.world, start));
    }

    private static String describeSurroundings(World world, Location start) {
        Location bestPoint = null;
        int bestLogs = 0;
        for (int x = -HINT_DISTANCE; x <= HINT_DISTANCE; x += HINT_DISTANCE) {
            for (int z = -HINT_DISTANCE; z <= HINT_DISTANCE; z += HINT_DISTANCE) {
                int logs = countLogs(world, start.getBlockX() + x, start.getBlockZ() + z, 8);
                if ((x != 0 || z != 0) && logs > bestLogs) {
                    bestLogs = logs;
                    bestPoint = start.clone().add(x, 0, z);
                }
            }
        }
        return bestPoint == null
                ? "Полезных структур рядом нет, осмотритесь у спавна."
                : "Ближайшие деревья: " + direction(start, bestPoint) + ".";
    }

    static String direction(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        String[] names = {"юг", "юго-запад", "запад", "северо-запад", "север", "северо-восток", "восток", "юго-восток"};
        int index = (int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45);
        return names[Math.floorMod(index, names.length)];
    }

    private static int countLogs(World world, int centerX, int centerZ, int radius) {
        int count = 0;
        for (int x = centerX - radius; x <= centerX + radius; x += 4) {
            for (int z = centerZ - radius; z <= centerZ + radius; z += 4) {
                Block top = world.getHighestBlockAt(x, z);
                for (int depth = 0; depth <= 6; depth++) {
                    if (Tag.LOGS.isTagged(top.getRelative(0, -depth, 0).getType())) {
                        count++;
                        break;
                    }
                }
            }
        }
        return count;
    }

    private static int surfaceY(World world, int x, int z) {
        return world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
    }

    private static String biomeAt(World world, int x, int z) {
        return world.getBiome(x, surfaceY(world, x, z), z).getKey().getKey();
    }

    private static int horizontalDistance(Location first, Location second) {
        return (int) Math.hypot(first.getX() - second.getX(), first.getZ() - second.getZ());
    }

    private static boolean containsAny(String text, String... parts) {
        for (String part : parts) {
            if (text.contains(part)) {
                return true;
            }
        }
        return false;
    }
}
