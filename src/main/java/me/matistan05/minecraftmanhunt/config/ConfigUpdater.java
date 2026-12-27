package me.matistan05.minecraftmanhunt.config;

import dev.dejvokep.boostedyaml.YamlDocument;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ConfigUpdater {
    static final String VERSION_KEY = "config-version";
    private static final Map<String, String> LEGACY_KEYS = legacyKeys();

    private final Path configPath;
    private final Path backupPath;
    private final Supplier<InputStream> defaults;
    private final Logger logger;

    public ConfigUpdater(Path configPath, Supplier<InputStream> defaults, Logger logger) {
        this.configPath = configPath;
        this.backupPath = configPath.resolveSibling(configPath.getFileName() + ".bak");
        this.defaults = defaults;
        this.logger = logger;
    }

    public boolean update() {
        return edit(true, YamlDocument::update);
    }

    public boolean setValue(String route, Object value) {
        return edit(false, document -> document.set(route, value));
    }

    private boolean edit(boolean migrate, DocumentEdit edit) {
        boolean backedUp = false;
        try {
            Files.createDirectories(configPath.getParent());
            if (Files.exists(configPath)) {
                Files.copy(configPath, backupPath, StandardCopyOption.REPLACE_EXISTING);
                backedUp = true;
                if (migrate) {
                    YamlDocument userValues = YamlDocument.create(configPath.toFile());
                    migrate(userValues);
                    userValues.save();
                }
            }
            try (InputStream stream = defaults.get()) {
                if (stream == null) {
                    throw new IOException("в jar нет встроенного config.yml");
                }
                YamlDocument document = YamlDocument.create(configPath.toFile(), stream);
                edit.apply(document);
                document.save();
            }
            return true;
        } catch (IOException | RuntimeException exception) {
            logger.log(Level.SEVERE, "Не удалось обновить config.yml", exception);
            if (backedUp) {
                restoreBackup();
            }
            return false;
        }
    }

    private void restoreBackup() {
        try {
            Files.copy(backupPath, configPath, StandardCopyOption.REPLACE_EXISTING);
            logger.warning("config.yml восстановлен из резервной копии.");
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Не удалось восстановить config.yml из резервной копии", exception);
        }
    }

    private static void migrate(YamlDocument document) {
        LEGACY_KEYS.forEach((source, target) -> move(document, source, target));

        if (!document.contains(VERSION_KEY)) {
            replaceDefault(document, "match-worlds.auto-generate.structure-search-radius-chunks", 18, 64);
            replaceDefault(document, "match-worlds.auto-generate.rare-structure-search-radius-chunks", 32, 128);
        }
    }

    private static void replaceDefault(YamlDocument document, String route, int oldDefault, int newDefault) {
        if (document.contains(route) && Integer.valueOf(oldDefault).equals(document.get(route))) {
            document.set(route, newDefault);
        }
    }

    private static void move(YamlDocument document, String source, String target) {
        if (!document.contains(source) || document.isSection(source)) {
            return;
        }
        Object value = document.get(source);
        document.remove(source);
        if (!document.contains(target)) {
            document.set(target, value);
        }
    }

    private static Map<String, String> legacyKeys() {
        Map<String, String> keys = new LinkedHashMap<>();
        keys.put("timeSetDayOnStart", "gameplay.day-on-start");
        keys.put("weatherClearOnStart", "gameplay.weather-clear-on-start");
        keys.put("headStartDuration", "gameplay.head-start-seconds");
        keys.put("speedrunnersLives", "gameplay.speedrunners-lives");
        keys.put("spectatorAfterDeath", "gameplay.spectator-after-death");
        keys.put("teleport", "gameplay.teleport-on-start");
        keys.put("friendlyFire", "gameplay.friendly-fire");
        keys.put("clearInventories", "gameplay.clear-inventories");
        keys.put("takeAwayOps", "gameplay.take-away-ops");
        keys.put("enablePauses", "gameplay.pause-enabled");
        keys.put("fastplavka", "gameplay.fast-furnace-speed");
        keys.put("usePermissions", "permissions.enabled");
        keys.put("compassMenu", "compass.menu-enabled");
        keys.put("trackNearestMode", "compass.track-nearest-mode");
        keys.put("trackPortals", "compass.track-portals");
        keys.put("useBossBarRadar", "compass.bossbar-radar");
        keys.put("casual", "casual.enabled");
        keys.put("warpShadowsCooldown", "casual.warp-shadows.cooldown-seconds");
        keys.put("warpShadowsMaxDistance", "casual.warp-shadows.max-distance");
        keys.put("warpShadowsBufferZone", "casual.warp-shadows.buffer-zone");
        keys.put("update.enabled", "updates.enabled");
        keys.put("update.checkOnStartup", "updates.check-on-startup");
        keys.put("update.owner", "updates.github.owner");
        keys.put("update.repository", "updates.github.repository");
        keys.put("update.allowPrerelease", "updates.github.allow-prerelease");
        keys.put("update.assetName", "updates.github.asset-name");
        keys.put("matchWorlds.enabled", "match-worlds.enabled");

        String from = "matchWorlds.autoGenerate.";
        String to = "match-worlds.auto-generate.";
        keys.put(from + "worldPrefix", to + "world-prefix");
        keys.put(from + "keepLatestWorlds", to + "keep-latest-worlds");
        keys.put(from + "maxAttempts", to + "max-attempts");
        keys.put(from + "minScoreToAccept", to + "min-score-to-accept");
        keys.put(from + "acceptBestCandidateIfThresholdMissed", to + "accept-best-candidate-if-threshold-missed");
        keys.put(from + "fixedSeeds", to + "fixed-seeds");
        keys.put(from + "structureSearchRadiusChunks", to + "structure-search-radius-chunks");
        keys.put(from + "rareStructureSearchRadiusChunks", to + "rare-structure-search-radius-chunks");
        keys.put(from + "startDistanceFromAnchor", to + "start-distance-from-anchor");
        keys.put(from + "preferVillageWithSmithBuilding", to + "village.prefer-smith-building");
        keys.put(from + "requireVillageWithSmithBuilding", to + "village.require-smith-building");
        keys.put(from + "villageSmithSearchRadiusBlocks", to + "village.smith-search-radius-blocks");
        keys.put(from + "anchorWeights.village", to + "anchor-weights.village");
        keys.put(from + "anchorWeights.ruinedPortal", to + "anchor-weights.ruined-portal");
        keys.put(from + "anchorWeights.shipwreck", to + "anchor-weights.shipwreck");
        keys.put(from + "anchorWeights.pillagerOutpost", to + "anchor-weights.pillager-outpost");
        keys.put(from + "anchorWeights.woodlandMansion", to + "anchor-weights.woodland-mansion");
        return keys;
    }

    @FunctionalInterface
    private interface DocumentEdit {
        void apply(YamlDocument document) throws IOException;
    }
}
