package me.matistan05.minecraftmanhunt.listener;

import me.matistan05.minecraftmanhunt.ability.WarpShadows;
import me.matistan05.minecraftmanhunt.config.Settings;
import me.matistan05.minecraftmanhunt.game.Hunter;
import me.matistan05.minecraftmanhunt.game.Match;
import me.matistan05.minecraftmanhunt.menu.AbilitiesMenu;
import me.matistan05.minecraftmanhunt.menu.TargetMenu;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;

public final class CompassListener implements Listener {
    private final Settings settings;
    private final Match match;
    private final WarpShadows warpShadows;

    public CompassListener(Settings settings, Match match, WarpShadows warpShadows) {
        this.settings = settings;
        this.match = match;
        this.warpShadows = warpShadows;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!match.isActiveHunter(player) || !match.compasses().isCompass(event.getItem())) {
            return;
        }
        Hunter hunter = match.roster().hunter(player.getUniqueId());
        if (event.getAction().isLeftClick()) {
            if (settings.trackNearest()) {
                hunter.trackNearest();
                match.compasses().refresh(hunter, player);
            }
        } else if (event.getAction().isRightClick()) {
            event.setUseItemInHand(Event.Result.DENY);
            if (player.isSneaking() && settings.casualEnabled()) {
                event.setUseInteractedBlock(Event.Result.DENY);
                new AbilitiesMenu(settings, warpShadows).open(player);
            } else {
                chooseTarget(hunter, player);
            }
        }
    }

    private void chooseTarget(Hunter hunter, Player player) {
        if (hunter.isTrackingNearest()) {
            hunter.track(hunter.targetId());
        } else if (settings.compassMenu()) {
            new TargetMenu(match.roster().speedrunners(), targetId -> {
                hunter.track(targetId);
                match.compasses().refresh(hunter, player);
            }).open(player);
            return;
        } else {
            match.targetFinder().selectNext(hunter);
        }
        match.compasses().refresh(hunter, player);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (match.isActiveHunter(event.getPlayer())
                && match.compasses().isCompass(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }
}
