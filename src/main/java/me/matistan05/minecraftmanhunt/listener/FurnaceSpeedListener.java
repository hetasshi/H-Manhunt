package me.matistan05.minecraftmanhunt.listener;

import me.matistan05.minecraftmanhunt.config.Settings;
import me.matistan05.minecraftmanhunt.game.Match;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.FurnaceStartSmeltEvent;

public final class FurnaceSpeedListener implements Listener {
    private final Settings settings;
    private final Match match;

    public FurnaceSpeedListener(Settings settings, Match match) {
        this.settings = settings;
        this.match = match;
    }

    @EventHandler
    public void onStartSmelt(FurnaceStartSmeltEvent event) {
        if (!match.phase().isActive() || !settings.fastFurnaces()) {
            return;
        }
        if (match.session() == null || match.session().contains(event.getBlock().getWorld())) {
            event.setTotalCookTime(Math.max(1, event.getTotalCookTime() / 2));
        }
    }
}
