package me.matistan05.minecraftmanhunt.menu;

import me.matistan05.minecraftmanhunt.game.Speedrunner;
import me.matistan05.minecraftmanhunt.text.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public final class TargetMenu extends Menu {
    private static final int MAX_ROWS = 6;

    private final List<UUID> targets;
    private final Consumer<UUID> onSelect;

    public TargetMenu(List<Speedrunner> speedrunners, Consumer<UUID> onSelect) {
        super(Math.clamp(Math.ceilDiv(speedrunners.size(), 9), 1, MAX_ROWS), Text.of("<red>Выберите спидраннера!"));
        List<Speedrunner> shown = speedrunners.stream().limit(MAX_ROWS * 9L).toList();
        this.targets = shown.stream().map(Speedrunner::id).toList();
        this.onSelect = onSelect;
        for (int slot = 0; slot < shown.size(); slot++) {
            getInventory().setItem(slot, head(shown.get(slot)));
        }
    }

    private static ItemStack head(Speedrunner speedrunner) {
        ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
        head.editMeta(SkullMeta.class, meta -> {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(speedrunner.id()));
            meta.displayName(Text.of("<!i><white><name>", Text.arg("name", speedrunner.name())));
        });
        return head;
    }

    @Override
    protected void onClick(Player player, int slot) {
        if (slot < targets.size()) {
            onSelect.accept(targets.get(slot));
            player.closeInventory();
        }
    }
}
