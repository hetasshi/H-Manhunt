package me.matistan05.minecraftmanhunt.world;

import me.matistan05.minecraftmanhunt.config.Settings;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

record SeedSource(Settings settings) {
    long next(int index) {
        List<Long> fixed = settings.fixedSeeds();
        return fixed.isEmpty() ? ThreadLocalRandom.current().nextLong() : fixed.get(index % fixed.size());
    }
}
