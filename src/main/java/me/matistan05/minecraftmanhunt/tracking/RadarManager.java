package me.matistan05.minecraftmanhunt.tracking;

import me.matistan05.minecraftmanhunt.game.Participant;
import me.matistan05.minecraftmanhunt.game.Roster;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class RadarManager {
    private static final long UPDATE_PERIOD_TICKS = 2L;

    private final Plugin plugin;
    private final Roster roster;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private @Nullable BukkitTask task;

    public RadarManager(Plugin plugin, Roster roster) {
        this.plugin = plugin;
        this.roster = roster;
    }

    public void start() {
        stop();
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::update, 0L, UPDATE_PERIOD_TICKS);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        List.copyOf(bars.keySet()).forEach(this::hide);
    }

    public void hide(UUID playerId) {
        BossBar bar = bars.remove(playerId);
        Player player = Bukkit.getPlayer(playerId);
        if (bar != null && player != null) {
            player.hideBossBar(bar);
        }
    }

    private void update() {
        updateTeam(roster.hunters());
        updateTeam(roster.speedrunners());
    }

    private void updateTeam(List<? extends Participant> team) {
        List<Player> players = Roster.online(team);
        for (Player viewer : players) {
            BossBar bar = bars.computeIfAbsent(viewer.getUniqueId(), id -> BossBar.bossBar(
                    Component.empty(), 1.0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS));
            bar.name(RadarRenderer.render(viewer.getYaw(), bearingsToTeammates(viewer, players)));
            viewer.showBossBar(bar);
        }
    }

    private static double[] bearingsToTeammates(Player viewer, List<Player> team) {
        Location from = viewer.getLocation();
        return team.stream()
                .filter(teammate -> !teammate.equals(viewer) && teammate.getWorld().equals(viewer.getWorld()))
                .map(Player::getLocation)
                .mapToDouble(to -> RadarRenderer.bearing(to.getX() - from.getX(), to.getZ() - from.getZ()))
                .toArray();
    }
}
