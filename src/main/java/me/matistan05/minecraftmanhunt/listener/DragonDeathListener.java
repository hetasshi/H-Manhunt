package me.matistan05.minecraftmanhunt.listener;

import me.matistan05.minecraftmanhunt.game.Match;
import org.bukkit.entity.EnderDragon;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;

public final class DragonDeathListener implements Listener {
    private final Match match;

    public DragonDeathListener(Match match) {
        this.match = match;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (event.getEntity() instanceof EnderDragon dragon) {
            match.onDragonDeath(dragon.getWorld());
        }
    }
}
