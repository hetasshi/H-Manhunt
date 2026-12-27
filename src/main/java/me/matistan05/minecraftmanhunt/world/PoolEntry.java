package me.matistan05.minecraftmanhunt.world;

import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.Nullable;

record PoolEntry(String id, Status status, String baseName, long seed, long createdAt,
                 @Nullable Evaluation evaluation) {
    enum Status {
        PREPARING, READY, ACTIVE, USED, FAILED
    }

    int score() {
        return evaluation == null ? 0 : evaluation.score();
    }

    PoolEntry withStatus(Status newStatus) {
        return new PoolEntry(id, newStatus, baseName, seed, createdAt, evaluation);
    }

    PoolEntry ready(Evaluation result) {
        return new PoolEntry(id, Status.READY, baseName, seed, createdAt, result);
    }

    void save(ConfigurationSection section) {
        section.set("status", status.name());
        section.set("base-world", baseName);
        section.set("seed", seed);
        section.set("created-at", createdAt);
        if (evaluation != null) {
            section.set("score", evaluation.score());
            section.set("detail-message", evaluation.details());
            section.set("runner-hint-message", evaluation.runnerHint());
            evaluation.start().save(section.createSection("start"));
        }
    }

    static PoolEntry load(ConfigurationSection section) {
        ConfigurationSection start = section.getConfigurationSection("start");
        Evaluation evaluation = start == null ? null : new Evaluation(
                StartPoint.load(start),
                section.getInt("score"),
                section.getString("detail-message", ""),
                section.getString("runner-hint-message", ""));
        Status status = parseStatus(section.getString("status"));
        if (status == Status.READY && evaluation == null) {
            status = Status.FAILED;
        }
        return new PoolEntry(section.getName(), status, section.getString("base-world", ""),
                section.getLong("seed"), section.getLong("created-at"), evaluation);
    }

    private static Status parseStatus(@Nullable String value) {
        for (Status status : Status.values()) {
            if (status.name().equals(value)) {
                return status;
            }
        }
        return Status.FAILED;
    }
}
