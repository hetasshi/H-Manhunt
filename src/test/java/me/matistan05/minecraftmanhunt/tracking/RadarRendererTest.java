package me.matistan05.minecraftmanhunt.tracking;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RadarRendererTest {
    private static final int CENTER = RadarRenderer.VISIBLE_CHARS / 2;

    @Test
    void stripCoversFullCircle() {
        assertEquals(64, RadarRenderer.STRIP.length());
    }

    @ParameterizedTest
    @CsvSource({"0, S", "45, SW", "90, W", "135, NW", "180, N", "-180, N", "-135, NE", "-90, E", "-45, SE", "359.9, S"})
    void showsFacingDirectionInCenter(float yaw, String direction) {
        String line = render(yaw);
        assertEquals(RadarRenderer.VISIBLE_CHARS, line.length());
        assertEquals(direction, line.substring(CENTER, CENTER + direction.length()));
    }

    @Test
    void marksTeammateStraightAhead() {
        assertEquals('♟', render(90, RadarRenderer.bearing(-100, 0)).charAt(CENTER));
        assertEquals('♟', render(180, RadarRenderer.bearing(0, -100)).charAt(CENTER));
    }

    @Test
    void hidesTeammateBehind() {
        assertEquals(-1, render(0, RadarRenderer.bearing(0, -100)).indexOf('♟'));
    }

    private static String render(float yaw, double... bearings) {
        return PlainTextComponentSerializer.plainText().serialize(RadarRenderer.render(yaw, bearings));
    }
}
