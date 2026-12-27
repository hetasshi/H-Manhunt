package me.matistan05.minecraftmanhunt.tracking;

import me.matistan05.minecraftmanhunt.config.Settings;
import me.matistan05.minecraftmanhunt.game.Hunter;
import me.matistan05.minecraftmanhunt.game.Roster;
import me.matistan05.minecraftmanhunt.game.Speedrunner;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class TargetFinder {
    private final Settings settings;
    private final Roster roster;

    public TargetFinder(Settings settings, Roster roster) {
        this.settings = settings;
        this.roster = roster;
    }

    public record Target(Speedrunner speedrunner, Location location, boolean lastSeen) {
    }

    public @Nullable Target find(Hunter hunter, Player player) {
        if (!hunter.isTrackingNearest()) {
            Speedrunner selected = selected(hunter);
            return selected == null ? null : locate(selected, player);
        }
        Target nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Speedrunner speedrunner : roster.speedrunners()) {
            Target target = locate(speedrunner, player);
            if (target == null) {
                continue;
            }
            double distance = target.location().distanceSquared(player.getLocation());
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = target;
            }
        }
        return nearest;
    }

    public @Nullable Speedrunner selected(Hunter hunter) {
        Speedrunner selected = roster.speedrunner(hunter.targetId());
        List<Speedrunner> speedrunners = roster.speedrunners();
        return selected == null && !speedrunners.isEmpty() ? speedrunners.getFirst() : selected;
    }

    public void selectNext(Hunter hunter) {
        List<Speedrunner> speedrunners = roster.speedrunners();
        if (!speedrunners.isEmpty()) {
            int next = (speedrunners.indexOf(selected(hunter)) + 1) % speedrunners.size();
            hunter.track(speedrunners.get(next).id());
        }
    }

    private @Nullable Target locate(Speedrunner speedrunner, Player hunter) {
        Player player = speedrunner.player();
        if (player != null && player.getWorld().equals(hunter.getWorld())) {
            return new Target(speedrunner, player.getLocation(), false);
        }
        Location lastSeen = settings.trackPortals() ? speedrunner.lastSeenIn(hunter.getWorld()) : null;
        return lastSeen == null ? null : new Target(speedrunner, lastSeen, true);
    }
}
