package me.matistan05.minecraftmanhunt.listener;

import io.papermc.paper.event.entity.EntityPortalReadyEvent;
import me.matistan05.minecraftmanhunt.game.Match;
import me.matistan05.minecraftmanhunt.world.MatchWorldSession;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.PortalType;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.Nullable;

public final class PortalLinkListener implements Listener {
    private static final int END_PLATFORM_X = 100;
    private static final int END_PLATFORM_Y = 48;
    private static final int END_PLATFORM_Z = 0;
    private static final int END_PLATFORM_RADIUS = 2;
    private static final int END_PLATFORM_CLEARANCE = 3;

    private final Match match;

    public PortalLinkListener(Match match) {
        this.match = match;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPortalReady(EntityPortalReadyEvent event) {
        MatchWorldSession session = match.session();
        World source = event.getEntity().getWorld();
        if (event.getPortalType() != PortalType.NETHER || session == null || !session.contains(source)) {
            return;
        }
        World target = session.linkedWorld(source.getEnvironment() == World.Environment.NETHER
                ? World.Environment.NORMAL
                : World.Environment.NETHER);
        if (target != null) {
            event.setTargetWorld(target);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerPortal(PlayerPortalEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.END_PORTAL) {
            Location destination = endPortalDestination(event.getFrom().getWorld());
            if (destination != null) {
                event.setTo(destination);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent event) {
        if (event.getPortalType() == PortalType.ENDER) {
            Location destination = endPortalDestination(event.getFrom().getWorld());
            if (destination != null) {
                event.setTo(destination);
            }
        }
    }

    private @Nullable Location endPortalDestination(World source) {
        MatchWorldSession session = match.session();
        if (session == null || !session.contains(source)) {
            return null;
        }
        if (source.getEnvironment() == World.Environment.THE_END) {
            return session.startLocation();
        }
        World end = session.linkedWorld(World.Environment.THE_END);
        if (end == null) {
            return null;
        }
        buildEndPlatform(end);
        return new Location(end, END_PLATFORM_X + 0.5, END_PLATFORM_Y + 1, END_PLATFORM_Z + 0.5, 90, 0);
    }

    private static void buildEndPlatform(World end) {
        for (int x = -END_PLATFORM_RADIUS; x <= END_PLATFORM_RADIUS; x++) {
            for (int z = -END_PLATFORM_RADIUS; z <= END_PLATFORM_RADIUS; z++) {
                for (int y = 0; y <= END_PLATFORM_CLEARANCE; y++) {
                    Material material = y == 0 ? Material.OBSIDIAN : Material.AIR;
                    Block block = end.getBlockAt(END_PLATFORM_X + x, END_PLATFORM_Y + y, END_PLATFORM_Z + z);
                    if (block.getType() != material) {
                        block.setType(material);
                    }
                }
            }
        }
    }
}
