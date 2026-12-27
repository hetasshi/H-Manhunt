package me.matistan05.minecraftmanhunt.tracking;

import me.matistan05.minecraftmanhunt.game.Hunter;
import me.matistan05.minecraftmanhunt.game.Roster;
import me.matistan05.minecraftmanhunt.game.Speedrunner;
import me.matistan05.minecraftmanhunt.text.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

public final class CompassManager {
    private static final long UPDATE_PERIOD_TICKS = 5L;
    private static final int ITEM_UPDATE_EVERY = 4;
    private static final int PREFERRED_SLOT = 8;

    private final Plugin plugin;
    private final Roster roster;
    private final TargetFinder targetFinder;
    private final NamespacedKey key;
    private @Nullable BukkitTask task;
    private int updates;

    public CompassManager(Plugin plugin, Roster roster, TargetFinder targetFinder) {
        this.plugin = plugin;
        this.roster = roster;
        this.targetFinder = targetFinder;
        this.key = new NamespacedKey(plugin, "manhuntcompass");
    }

    public void start() {
        stop();
        updates = 0;
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::update, 0L, UPDATE_PERIOD_TICKS);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public boolean isCompass(@Nullable ItemStack item) {
        return item != null && item.getType() == Material.COMPASS
                && item.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public void give(Player player) {
        PlayerInventory inventory = player.getInventory();
        if (findSlot(inventory) != -1) {
            return;
        }
        ItemStack displaced = inventory.getItem(PREFERRED_SLOT);
        inventory.setItem(PREFERRED_SLOT, create());
        if (displaced != null) {
            inventory.addItem(displaced).values()
                    .forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
        }
    }

    public void take(Player player) {
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (isCompass(inventory.getItem(slot))) {
                inventory.clear(slot);
            }
        }
        if (isCompass(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }
    }

    private ItemStack create() {
        ItemStack item = ItemStack.of(Material.COMPASS);
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
            meta.displayName(Text.of("<!i><gradient:#ffb347:#ffcc33>Компас охотника</gradient>"));
            meta.lore(List.of(Text.of("<!i><gray>Указывает на спидраннеров")));
            meta.setEnchantmentGlintOverride(true);
        });
        return item;
    }

    private int findSlot(PlayerInventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (isCompass(inventory.getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private void update() {
        for (Speedrunner speedrunner : roster.speedrunners()) {
            Player player = speedrunner.player();
            if (player != null && !player.isDead()) {
                speedrunner.rememberLocation(player.getLocation());
            }
        }
        boolean updateItem = updates++ % ITEM_UPDATE_EVERY == 0;
        for (Hunter hunter : roster.hunters()) {
            Player player = hunter.player();
            if (player != null) {
                point(hunter, player, updateItem);
            }
        }
    }

    public void refresh(Hunter hunter, Player player) {
        point(hunter, player, true);
    }

    private void point(Hunter hunter, Player player, boolean updateItem) {
        TargetFinder.Target target = targetFinder.find(hunter, player);
        boolean needsLodestone = player.getWorld().getEnvironment() != World.Environment.NORMAL;
        if (target != null && !needsLodestone) {
            player.setCompassTarget(target.location());
        }
        int slot = updateItem ? findSlot(player.getInventory()) : -1;
        if (slot == -1) {
            return;
        }
        ItemStack compass = player.getInventory().getItem(slot);
        if (compass == null || !(compass.getItemMeta() instanceof CompassMeta meta)) {
            return;
        }
        Location lodestone = target != null && needsLodestone ? target.location().toBlockLocation() : null;
        if (lodestone != null) {
            lodestone.setYaw(0);
            lodestone.setPitch(0);
        }
        Component name = describe(hunter, target);
        Location currentLodestone = meta.hasLodestone() ? meta.getLodestone() : null;
        if (name.equals(meta.displayName()) && Objects.equals(lodestone, currentLodestone)) {
            return;
        }
        meta.displayName(name);
        meta.setLodestone(lodestone);
        meta.setLodestoneTracked(false);
        compass.setItemMeta(meta);
        player.getInventory().setItem(slot, compass);
    }

    private Component describe(Hunter hunter, TargetFinder.@Nullable Target target) {
        if (target == null) {
            return Text.of("<!i><gradient:#ff5555:#ff9999>Цель в другом мире</gradient>");
        }
        return Text.of("<!i><gradient:#ffb347:#ffcc33>Цель:</gradient> <gray><target>",
                Text.arg("target", (hunter.isTrackingNearest() ? "ближайший спидраннер" : target.speedrunner().name())
                        + (target.lastSeen() ? " (портал)" : "")));
    }
}
