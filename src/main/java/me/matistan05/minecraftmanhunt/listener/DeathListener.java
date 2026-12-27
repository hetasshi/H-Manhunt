package me.matistan05.minecraftmanhunt.listener;

import me.matistan05.minecraftmanhunt.game.Match;
import me.matistan05.minecraftmanhunt.game.Speedrunner;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

public final class DeathListener implements Listener {
    private final Match match;

    public DeathListener(Match match) {
        this.match = match;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        if (!match.phase().isActive()) {
            return;
        }
        Player player = event.getEntity();
        event.getDrops().removeIf(match.compasses()::isCompass);
        Speedrunner speedrunner = match.roster().speedrunner(player.getUniqueId());
        if (speedrunner != null) {
            match.onSpeedrunnerDeath(player, speedrunner);
        }
    }
}
