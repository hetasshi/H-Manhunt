package me.matistan05.minecraftmanhunt.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Settings {
    private static final Pattern WORLD_PREFIX = Pattern.compile("[a-z0-9_-]+");

    private final JavaPlugin plugin;

    public Settings(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean dayOnStart() {
        return flag("gameplay.day-on-start");
    }

    public boolean clearWeatherOnStart() {
        return flag("gameplay.weather-clear-on-start");
    }

    public int headStartSeconds() {
        return atLeast(0, "gameplay.head-start-seconds");
    }

    public int speedrunnerLives() {
        return atLeast(1, "gameplay.speedrunners-lives");
    }

    public boolean spectatorAfterDeath() {
        return flag("gameplay.spectator-after-death");
    }

    public boolean teleportOnStart() {
        return flag("gameplay.teleport-on-start");
    }

    public boolean friendlyFire() {
        return flag("gameplay.friendly-fire");
    }

    public boolean clearInventories() {
        return flag("gameplay.clear-inventories");
    }

    public boolean takeAwayOps() {
        return flag("gameplay.take-away-ops");
    }

    public boolean pauseEnabled() {
        return flag("gameplay.pause-enabled");
    }

    public boolean fastFurnaces() {
        return flag("gameplay.fast-furnace-speed");
    }

    public boolean permissionsEnabled() {
        return flag("permissions.enabled");
    }

    public boolean compassMenu() {
        return flag("compass.menu-enabled");
    }

    public boolean trackNearest() {
        return flag("compass.track-nearest-mode");
    }

    public boolean trackPortals() {
        return flag("compass.track-portals");
    }

    public boolean bossBarRadar() {
        return flag("compass.bossbar-radar");
    }

    public boolean matchWorldsEnabled() {
        return flag("match-worlds.enabled");
    }

    public boolean poolEnabled() {
        return flag("match-worlds.pool.enabled");
    }

    public int poolBatchSize() {
        return atLeast(1, "match-worlds.pool.batch-size");
    }

    public String poolWorldPrefix() {
        return worldPrefix("match-worlds.pool.world-prefix", "manhunt_pool_");
    }

    public boolean preparePoolOnStartup() {
        return flag("match-worlds.pool.prepare-on-startup-if-empty");
    }

    public int poolStartupDelaySeconds() {
        return atLeast(0, "match-worlds.pool.prepare-startup-delay-seconds");
    }

    public int poolDelayBetweenWorldsSeconds() {
        return atLeast(1, "match-worlds.pool.delay-between-worlds-seconds");
    }

    public boolean unloadReadyWorlds() {
        return flag("match-worlds.pool.unload-ready-worlds");
    }

    public boolean preparePoolOnMatchStart() {
        return flag("match-worlds.pool.generate-on-start-if-empty");
    }

    public boolean deleteUsedWorlds() {
        return flag("match-worlds.pool.delete-used-worlds");
    }

    public String matchWorldPrefix() {
        return worldPrefix("match-worlds.auto-generate.world-prefix", "manhunt_match_");
    }

    public int keepLatestWorlds() {
        return atLeast(0, "match-worlds.auto-generate.keep-latest-worlds");
    }

    public int maxGenerationAttempts() {
        return atLeast(1, "match-worlds.auto-generate.max-attempts");
    }

    public int minScoreToAccept() {
        return config().getInt("match-worlds.auto-generate.min-score-to-accept");
    }

    public boolean acceptBestCandidate() {
        return flag("match-worlds.auto-generate.accept-best-candidate-if-threshold-missed");
    }

    public List<Long> fixedSeeds() {
        return config().getLongList("match-worlds.auto-generate.fixed-seeds");
    }

    public int structureSearchRadiusChunks() {
        return atLeast(8, "match-worlds.auto-generate.structure-search-radius-chunks");
    }

    public int rareStructureSearchRadiusChunks() {
        return atLeast(16, "match-worlds.auto-generate.rare-structure-search-radius-chunks");
    }

    public int startDistanceFromAnchor() {
        return atLeast(40, "match-worlds.auto-generate.start-distance-from-anchor");
    }

    public int anchorWeight(String structure) {
        return atLeast(0, "match-worlds.auto-generate.anchor-weights." + structure);
    }

    public boolean preferSmithVillage() {
        return flag("match-worlds.auto-generate.village.prefer-smith-building");
    }

    public boolean requireSmithVillage() {
        return flag("match-worlds.auto-generate.village.require-smith-building");
    }

    public int smithSearchRadiusBlocks() {
        return Math.clamp(config().getInt("match-worlds.auto-generate.village.smith-search-radius-blocks"), 24, 128);
    }

    public boolean casualEnabled() {
        return flag("casual.enabled");
    }

    public int warpCooldownSeconds() {
        return atLeast(0, "casual.warp-shadows.cooldown-seconds");
    }

    public int warpMaxDistance() {
        return atLeast(4, "casual.warp-shadows.max-distance");
    }

    public int warpBufferZone() {
        return atLeast(0, "casual.warp-shadows.buffer-zone");
    }

    public boolean updatesEnabled() {
        return flag("updates.enabled");
    }

    public boolean checkUpdatesOnStartup() {
        return flag("updates.check-on-startup");
    }

    public String updateOwner() {
        return text("updates.github.owner");
    }

    public String updateRepository() {
        return text("updates.github.repository");
    }

    public boolean allowPrerelease() {
        return flag("updates.github.allow-prerelease");
    }

    public String updateAssetName() {
        return text("updates.github.asset-name");
    }

    private FileConfiguration config() {
        return plugin.getConfig();
    }

    private boolean flag(String key) {
        return config().getBoolean(key);
    }

    private int atLeast(int min, String key) {
        return Math.max(min, config().getInt(key));
    }

    private String text(String key) {
        return config().getString(key, "").trim();
    }

    private String worldPrefix(String key, String fallback) {
        String prefix = text(key).toLowerCase(Locale.ROOT);
        return WORLD_PREFIX.matcher(prefix).matches() ? prefix : fallback;
    }
}
