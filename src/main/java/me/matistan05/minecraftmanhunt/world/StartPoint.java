package me.matistan05.minecraftmanhunt.world;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

record StartPoint(double x, double y, double z) {
    static StartPoint of(Location location) {
        return new StartPoint(location.getX(), location.getY(), location.getZ());
    }

    static StartPoint load(ConfigurationSection section) {
        return new StartPoint(section.getDouble("x"), section.getDouble("y"), section.getDouble("z"));
    }

    void save(ConfigurationSection section) {
        section.set("x", x);
        section.set("y", y);
        section.set("z", z);
    }

    Location in(World world) {
        return new Location(world, x, y, z);
    }
}
