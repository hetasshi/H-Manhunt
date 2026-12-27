package me.matistan05.minecraftmanhunt.game;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class Hunter extends Participant {
    private boolean trackingNearest;
    private @Nullable UUID targetId;
    private long warpReadyAt;

    public Hunter(Player player) {
        super(player);
    }

    public boolean isTrackingNearest() {
        return trackingNearest;
    }

    public void trackNearest() {
        trackingNearest = true;
    }

    public void track(@Nullable UUID speedrunnerId) {
        trackingNearest = false;
        targetId = speedrunnerId;
    }

    public @Nullable UUID targetId() {
        return targetId;
    }

    public long warpReadyAt() {
        return warpReadyAt;
    }

    public void setWarpReadyAt(long timestamp) {
        warpReadyAt = timestamp;
    }
}
