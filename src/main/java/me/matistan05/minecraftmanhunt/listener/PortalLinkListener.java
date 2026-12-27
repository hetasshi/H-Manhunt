package me.matistan05.minecraftmanhunt.listener;

import io.papermc.paper.event.entity.EntityPortalReadyEvent;
import me.matistan05.minecraftmanhunt.game.Match;
import me.matistan05.minecraftmanhunt.world.MatchWorldSession;
import org.bukkit.PortalType;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

public final class PortalLinkListener implements Listener {
    private final Match match;

    public PortalLinkListener(Match match) {
        this.match = match;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPortalReady(EntityPortalReadyEvent event) {
        MatchWorldSession session = match.session();
        World source = event.getEntity().getWorld();
        if (session == null || !session.contains(source)) {
            return;
        }
        World.Environment other;
        if (event.getPortalType() == PortalType.NETHER) {
            other = World.Environment.NETHER;
        } else if (event.getPortalType() == PortalType.ENDER) {
            other = World.Environment.THE_END;
        } else {
            return;
        }
        World target = session.linkedWorld(source.getEnvironment() == other ? World.Environment.NORMAL : other);
        if (target != null) {
            event.setTargetWorld(target);
        }
    }
}
