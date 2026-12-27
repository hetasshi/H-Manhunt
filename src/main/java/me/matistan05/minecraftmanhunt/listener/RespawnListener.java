package me.matistan05.minecraftmanhunt.listener;

import me.matistan05.minecraftmanhunt.game.Match;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class RespawnListener implements Listener {
    private final Match match;

    public RespawnListener(Match match) {
        this.match = match;
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Location matchSpawn = match.respawnLocation(player);
        boolean ownBed = (event.isBedSpawn() || event.isAnchorSpawn()) && match.session() != null
                && match.session().contains(event.getRespawnLocation().getWorld());
        if (matchSpawn != null && !ownBed) {
            event.setRespawnLocation(matchSpawn);
        }
        if (match.isActiveHunter(player)) {
            match.compasses().give(player);
        }
    }
}
