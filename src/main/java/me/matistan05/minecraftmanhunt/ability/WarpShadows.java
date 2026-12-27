package me.matistan05.minecraftmanhunt.ability;

import me.matistan05.minecraftmanhunt.config.Settings;
import me.matistan05.minecraftmanhunt.game.Hunter;
import me.matistan05.minecraftmanhunt.game.Match;
import me.matistan05.minecraftmanhunt.game.Phase;
import me.matistan05.minecraftmanhunt.text.Text;
import me.matistan05.minecraftmanhunt.tracking.TargetFinder;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class WarpShadows {
    private final Settings settings;
    private final Match match;
    private final TargetFinder targetFinder;

    public WarpShadows(Settings settings, Match match, TargetFinder targetFinder) {
        this.settings = settings;
        this.match = match;
        this.targetFinder = targetFinder;
    }

    public void use(Player player) {
        Hunter hunter = match.roster().hunter(player.getUniqueId());
        if (hunter == null || !settings.casualEnabled() || player.isDead()) {
            return;
        }
        if (match.phase() != Phase.RUNNING) {
            Text.send(player, "<red>Способности доступны только во время игры!");
            return;
        }
        long now = System.currentTimeMillis();
        if (now < hunter.warpReadyAt()) {
            Text.send(player, "<red>Способность на перезарядке! Осталось: <white><seconds>с",
                    Text.arg("seconds", Math.ceilDiv(hunter.warpReadyAt() - now, 1000L)));
            return;
        }
        TargetFinder.Target target = targetFinder.find(hunter, player);
        if (target == null) {
            Text.send(player, "<red>Цель не найдена!");
            return;
        }
        int distance = settings.warpMaxDistance();
        if (player.getLocation().distance(target.location()) <= distance + settings.warpBufferZone()) {
            Text.send(player, "<gradient:#ffaa00:#ffff55>Вы уже близко!</gradient>");
            return;
        }
        Location destination = WarpLocationFinder.find(player.getLocation(), target.location(), distance);
        if (destination == null) {
            Text.send(player, "<red>Безопасная точка для варпа не найдена!");
            return;
        }
        player.closeInventory();
        player.leaveVehicle();
        if (!player.teleport(destination, PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            Text.send(player, "<red>Телепортация не удалась, попробуйте ещё раз.");
            return;
        }
        player.setFallDistance(0);
        hunter.setWarpReadyAt(now + settings.warpCooldownSeconds() * 1000L);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
        Text.send(player, "<gradient:#aa00ff:#ff55ff><bold>ВАРП ТЕНИ ИСПОЛЬЗОВАН!</bold></gradient>");
    }
}
