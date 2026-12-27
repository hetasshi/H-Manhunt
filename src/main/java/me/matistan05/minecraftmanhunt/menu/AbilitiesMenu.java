package me.matistan05.minecraftmanhunt.menu;

import me.matistan05.minecraftmanhunt.ability.WarpShadows;
import me.matistan05.minecraftmanhunt.config.Settings;
import me.matistan05.minecraftmanhunt.text.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public final class AbilitiesMenu extends Menu {
    private static final int WARP_SLOT = 4;

    private final WarpShadows warpShadows;

    public AbilitiesMenu(Settings settings, WarpShadows warpShadows) {
        super(1, Text.of("<gradient:#ffaa00:#ffff55>Способности охотника</gradient>"));
        this.warpShadows = warpShadows;

        ItemStack warp = ItemStack.of(Material.GOLD_INGOT);
        warp.editMeta(meta -> {
            meta.displayName(Text.of("<!i><gradient:#aa00ff:#ff55ff><bold>Варп тени</bold></gradient>"));
            meta.lore(List.of(
                    Text.of("<!i><gray>Телепортация в сторону спидраннера,"),
                    Text.of("<!i><gray>за <white><distance></white> блоков до него.",
                            Text.arg("distance", settings.warpMaxDistance())),
                    Component.empty(),
                    Text.of("<!i><gray>Перезарядка: <white><seconds>с",
                            Text.arg("seconds", settings.warpCooldownSeconds()))));
        });
        getInventory().setItem(WARP_SLOT, warp);
    }

    @Override
    protected void onClick(Player player, int slot) {
        if (slot == WARP_SLOT) {
            warpShadows.use(player);
        }
    }
}
