package me.matistan05.minecraftmanhunt.tracking;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

public final class LocatorBar {
    private static final double UNLIMITED_RANGE = 6.0e7;

    private LocatorBar() {
    }

    public static void apply(Player player, boolean visible) {
        double range = visible ? UNLIMITED_RANGE : 0;
        setRange(player, Attribute.WAYPOINT_TRANSMIT_RANGE, range);
        setRange(player, Attribute.WAYPOINT_RECEIVE_RANGE, range);
    }

    private static void setRange(Player player, Attribute attribute, double range) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(range);
        }
    }
}
