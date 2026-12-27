package me.matistan05.minecraftmanhunt.tracking;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

final class RadarRenderer {
    static final String STRIP = "S . . . SW. . . W . . . NW. . . N . . . NE. . . E . . . SE. . . ";
    static final int VISIBLE_CHARS = 25;
    private static final double DEGREES_PER_CHAR = 360.0 / STRIP.length();
    private static final Component TEAMMATE = Component.text('♟', NamedTextColor.GREEN);

    private RadarRenderer() {
    }

    static Component render(float yaw, double[] teammateBearings) {
        int first = indexOf(yaw) - VISIBLE_CHARS / 2;
        boolean[] teammates = new boolean[STRIP.length()];
        for (double bearing : teammateBearings) {
            teammates[indexOf(bearing)] = true;
        }
        TextComponent.Builder line = Component.text();
        for (int i = 0; i < VISIBLE_CHARS; i++) {
            int index = Math.floorMod(first + i, STRIP.length());
            line.append(teammates[index] ? TEAMMATE : symbol(STRIP.charAt(index)));
        }
        return line.build();
    }

    static double bearing(double dx, double dz) {
        return Math.toDegrees(Math.atan2(-dx, dz));
    }

    private static int indexOf(double degrees) {
        return Math.floorMod((int) Math.round(degrees / DEGREES_PER_CHAR), STRIP.length());
    }

    private static Component symbol(char symbol) {
        return Character.isLetter(symbol)
                ? Component.text(symbol, NamedTextColor.WHITE, TextDecoration.BOLD)
                : Component.text(symbol, NamedTextColor.GRAY);
    }
}
