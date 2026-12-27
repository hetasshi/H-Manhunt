package me.matistan05.minecraftmanhunt.world;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WorldEvaluatorTest {
    @ParameterizedTest
    @CsvSource({"0, 100, юг", "0, -100, север", "100, 0, восток", "-100, 0, запад", "100, -100, северо-восток",
            "-70, 80, юго-запад"})
    void namesDirection(double x, double z, String expected) {
        assertEquals(expected, WorldEvaluator.direction(new Location(null, 0, 0, 0), new Location(null, x, 0, z)));
    }

    @Test
    void picksByWeightAndSkipsZero() {
        List<Integer> weights = List.of(0, 10, 30);
        assertEquals(10, WorldEvaluator.pickAnchor(weights, weight -> weight, total -> 0));
        assertEquals(10, WorldEvaluator.pickAnchor(weights, weight -> weight, total -> 9));
        assertEquals(30, WorldEvaluator.pickAnchor(weights, weight -> weight, total -> 10));
        assertEquals(30, WorldEvaluator.pickAnchor(weights, weight -> weight, total -> total - 1));
        assertNull(WorldEvaluator.pickAnchor(List.of(0), weight -> weight, total -> 0));
    }

    @Test
    void prefersLandBiomes() {
        assertEquals(25, WorldEvaluator.scoreBiome("sunflower_plains"));
        assertEquals(-25, WorldEvaluator.scoreBiome("frozen_river"));
        assertEquals(10, WorldEvaluator.scoreBiome("mushroom_fields"));
    }
}
