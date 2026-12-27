package me.matistan05.minecraftmanhunt.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigUpdaterTest {
    private static final String RADIUS = "match-worlds.auto-generate.structure-search-radius-chunks";

    @TempDir
    private Path folder;
    private Path config;
    private ConfigUpdater updater;

    @BeforeEach
    void setUp() {
        config = folder.resolve("data").resolve("config.yml");
        updater = new ConfigUpdater(config, () -> getClass().getResourceAsStream("/config.yml"), Logger.getAnonymousLogger());
    }

    @Test
    void createsMissingConfigWithComments() throws IOException {
        assertTrue(updater.update());
        assertTrue(Files.readString(config).contains("# Начинать матч днем"));
        assertEquals(64, load().getInt(RADIUS));
    }

    @Test
    void movesLegacyKeysAndKeepsUserValues() throws IOException {
        write("""
                headStartDuration: 45
                casual: false
                warpShadowsCooldown: 77
                matchWorlds:
                  enabled: false
                  autoGenerate:
                    fixedSeeds: [1, 2]
                    anchorWeights:
                      village: 5
                """);
        assertTrue(updater.update());
        YamlConfiguration yaml = load();
        assertEquals(45, yaml.getInt("gameplay.head-start-seconds"));
        assertFalse(yaml.getBoolean("casual.enabled"));
        assertEquals(77, yaml.getInt("casual.warp-shadows.cooldown-seconds"));
        assertFalse(yaml.getBoolean("match-worlds.enabled"));
        assertEquals(List.of(1L, 2L), yaml.getLongList("match-worlds.auto-generate.fixed-seeds"));
        assertEquals(5, yaml.getInt("match-worlds.auto-generate.anchor-weights.village"));
        assertFalse(yaml.contains("headStartDuration"));
        assertFalse(yaml.contains("matchWorlds"));
    }

    @Test
    void raisesOldDefaultRadiusOnlyOnce() throws IOException {
        write("match-worlds: {auto-generate: {structure-search-radius-chunks: 18}}");
        updater.update();
        assertEquals(64, load().getInt(RADIUS));

        assertTrue(updater.setValue(RADIUS, 18));
        updater.update();
        assertEquals(18, load().getInt(RADIUS));
    }

    @Test
    void keepsCustomRadius() throws IOException {
        write("match-worlds: {auto-generate: {structure-search-radius-chunks: 25}}");
        updater.update();
        assertEquals(25, load().getInt(RADIUS));
    }

    @Test
    void leavesBrokenConfigUntouched() throws IOException {
        write("gameplay: [unclosed");
        assertFalse(updater.update());
        assertEquals("gameplay: [unclosed", Files.readString(config));
    }

    private void write(String content) throws IOException {
        Files.createDirectories(config.getParent());
        Files.writeString(config, content);
    }

    private YamlConfiguration load() {
        return YamlConfiguration.loadConfiguration(config.toFile());
    }
}
