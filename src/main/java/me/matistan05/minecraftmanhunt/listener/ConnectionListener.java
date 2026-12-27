package me.matistan05.minecraftmanhunt.listener;

import me.matistan05.minecraftmanhunt.game.Match;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class ConnectionListener implements Listener {
    private final Match match;

    public ConnectionListener(Match match) {
        this.match = match;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        match.onJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        match.onQuit(event.getPlayer());
    }
}
