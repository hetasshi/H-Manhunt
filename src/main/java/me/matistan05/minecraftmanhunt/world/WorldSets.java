package me.matistan05.minecraftmanhunt.world;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

final class WorldSets {
    private static final String NETHER_SUFFIX = "_nether";
    private static final String END_SUFFIX = "_the_end";
    private static final int UNLOAD_ATTEMPTS = 30;
    private static final long UNLOAD_RETRY_TICKS = 20L;

    private final MainThread mainThread;
    private final Logger logger;

    WorldSets(MainThread mainThread, Logger logger) {
        this.mainThread = mainThread;
        this.logger = logger;
    }

    static @Nullable String worldName(String baseName, World.Environment environment) {
        return switch (environment) {
            case NORMAL -> baseName;
            case NETHER -> baseName + NETHER_SUFFIX;
            case THE_END -> baseName + END_SUFFIX;
            default -> null;
        };
    }

    static List<String> worldNames(String baseName) {
        return List.of(baseName, baseName + NETHER_SUFFIX, baseName + END_SUFFIX);
    }

    private static String baseName(String worldName) {
        for (String suffix : List.of(NETHER_SUFFIX, END_SUFFIX)) {
            if (worldName.endsWith(suffix)) {
                return worldName.substring(0, worldName.length() - suffix.length());
            }
        }
        return worldName;
    }

    CompletableFuture<World> load(String baseName, long seed) {
        return CompletableFuture
                .supplyAsync(() -> createWorld(baseName, World.Environment.NORMAL, seed), mainThread)
                .thenApplyAsync(overworld -> {
                    createWorld(baseName, World.Environment.NETHER, seed);
                    return overworld;
                }, mainThread)
                .thenApplyAsync(overworld -> {
                    createWorld(baseName, World.Environment.THE_END, seed);
                    return overworld;
                }, mainThread);
    }

    private static World createWorld(String baseName, World.Environment environment, long seed) {
        String name = worldName(baseName, environment);
        World world = WorldCreator.name(name)
                .environment(environment)
                .seed(seed)
                .generator(new FixedSpawnGenerator())
                .createWorld();
        if (world == null) {
            throw new IllegalStateException("Сервер не создал мир " + name);
        }
        return world;
    }

    void unloadIfEmpty(String baseName) {
        for (World world : loadedWorlds(baseName)) {
            if (world.getPlayers().isEmpty()) {
                Bukkit.unloadWorld(world, true);
            }
        }
    }

    CompletableFuture<Boolean> retire(String baseName, boolean delete) {
        CompletableFuture<Boolean> result = new CompletableFuture<>();
        mainThread.execute(() -> tryRetire(baseName, delete, UNLOAD_ATTEMPTS, result));
        return result;
    }

    private void tryRetire(String baseName, boolean delete, int attemptsLeft, CompletableFuture<Boolean> result) {
        if (evacuateAndUnload(baseName, !delete)) {
            if (delete) {
                CompletableFuture.supplyAsync(() -> deleteFolders(worldFolders(baseName)))
                        .thenAcceptAsync(result::complete, mainThread);
            } else {
                result.complete(true);
            }
            return;
        }
        if (attemptsLeft <= 1) {
            logger.warning("Не удалось выгрузить матч-мир " + baseName + ", он будет убран при следующем запуске.");
            result.complete(false);
            return;
        }
        mainThread.later(() -> tryRetire(baseName, delete, attemptsLeft - 1, result), UNLOAD_RETRY_TICKS);
    }

    boolean retireNow(String baseName, boolean delete) {
        return evacuateAndUnload(baseName, !delete) && (!delete || deleteFolders(worldFolders(baseName)));
    }

    private boolean evacuateAndUnload(String baseName, boolean save) {
        List<World> worlds = loadedWorlds(baseName);
        Location exit = primaryWorld().getSpawnLocation();
        for (World world : worlds) {
            for (Player player : List.copyOf(world.getPlayers())) {
                if (player.isDead()) {
                    player.spigot().respawn();
                }
                if (worlds.contains(player.getWorld())) {
                    player.leaveVehicle();
                    player.teleport(exit, PlayerTeleportEvent.TeleportCause.PLUGIN);
                }
            }
        }
        boolean unloaded = true;
        for (World world : worlds) {
            unloaded &= world.getPlayers().isEmpty() && Bukkit.unloadWorld(world, save);
        }
        return unloaded;
    }

    List<String> findOnDisk(String prefix) {
        Set<String> baseNames = new TreeSet<>(Comparator.reverseOrder());
        for (Path root : worldRoots()) {
            try (Stream<Path> children = Files.list(root)) {
                children.filter(Files::isDirectory)
                        .map(path -> baseName(path.getFileName().toString()))
                        .filter(name -> name.startsWith(prefix) && name.substring(prefix.length()).matches("\\d+"))
                        .forEach(baseNames::add);
            } catch (IOException exception) {
                logger.log(Level.WARNING, "Не удалось прочитать папку миров " + root, exception);
            }
        }
        return new ArrayList<>(baseNames);
    }

    boolean isLoaded(String baseName) {
        return !loadedWorlds(baseName).isEmpty();
    }

    private static List<World> loadedWorlds(String baseName) {
        List<World> worlds = new ArrayList<>();
        for (String name : worldNames(baseName)) {
            World world = Bukkit.getWorld(name);
            if (world != null) {
                worlds.add(world);
            }
        }
        return worlds;
    }

    private static World primaryWorld() {
        return Bukkit.getWorlds().getFirst();
    }

    private static Set<Path> worldRoots() {
        Set<Path> roots = new LinkedHashSet<>();
        roots.add(Bukkit.getWorldContainer().toPath().toAbsolutePath().normalize());
        Path parent = primaryWorld().getWorldFolder().toPath().toAbsolutePath().normalize().getParent();
        if (parent != null) {
            roots.add(parent);
        }
        return roots;
    }

    private static List<Path> worldFolders(String baseName) {
        List<Path> folders = new ArrayList<>();
        for (Path root : worldRoots()) {
            for (String name : worldNames(baseName)) {
                Path folder = root.resolve(name).normalize();
                if (root.equals(folder.getParent()) && Files.isDirectory(folder)) {
                    folders.add(folder);
                }
            }
        }
        return folders;
    }

    private boolean deleteFolders(Collection<Path> folders) {
        boolean deleted = true;
        for (Path folder : folders) {
            try (Stream<Path> walk = Files.walk(folder)) {
                for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            } catch (IOException exception) {
                logger.log(Level.WARNING, "Не удалось удалить папку мира " + folder, exception);
                deleted = false;
            }
        }
        return deleted;
    }
}
