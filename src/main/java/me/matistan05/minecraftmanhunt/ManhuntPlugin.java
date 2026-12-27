package me.matistan05.minecraftmanhunt;

import me.matistan05.minecraftmanhunt.ability.WarpShadows;
import me.matistan05.minecraftmanhunt.command.ManhuntCommand;
import me.matistan05.minecraftmanhunt.config.ConfigUpdater;
import me.matistan05.minecraftmanhunt.config.RuleEditor;
import me.matistan05.minecraftmanhunt.config.Settings;
import me.matistan05.minecraftmanhunt.game.Match;
import me.matistan05.minecraftmanhunt.game.PlayerStateStore;
import me.matistan05.minecraftmanhunt.listener.CompassListener;
import me.matistan05.minecraftmanhunt.listener.ConnectionListener;
import me.matistan05.minecraftmanhunt.listener.DeathListener;
import me.matistan05.minecraftmanhunt.listener.DragonDeathListener;
import me.matistan05.minecraftmanhunt.listener.FreezeListener;
import me.matistan05.minecraftmanhunt.listener.FurnaceSpeedListener;
import me.matistan05.minecraftmanhunt.listener.PortalLinkListener;
import me.matistan05.minecraftmanhunt.listener.RespawnListener;
import me.matistan05.minecraftmanhunt.menu.MenuListener;
import me.matistan05.minecraftmanhunt.text.Text;
import me.matistan05.minecraftmanhunt.update.UpdateManager;
import net.kyori.adventure.audience.Audience;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.List;
import java.util.Objects;

public final class ManhuntPlugin extends JavaPlugin {
    private @Nullable Match match;
    private @Nullable UpdateManager updates;

    @Override
    public void onEnable() {
        ConfigUpdater configUpdater = new ConfigUpdater(
                getDataPath().resolve("config.yml"), () -> getResource("config.yml"), getLogger());
        configUpdater.update();
        reloadConfig();

        Settings settings = new Settings(this);
        PlayerStateStore playerStates = new PlayerStateStore(new File(getDataFolder(), "player-state.yml"), getLogger());
        playerStates.restoreAll();
        match = new Match(this, settings, playerStates);
        updates = new UpdateManager(this, settings, getFile().toPath());
        WarpShadows warpShadows = new WarpShadows(this, settings, match, match.targetFinder());

        List<Listener> listeners = List.of(
                new CompassListener(settings, match, warpShadows),
                new ConnectionListener(match),
                new DeathListener(match),
                new DragonDeathListener(match),
                new FreezeListener(match),
                new FurnaceSpeedListener(settings, match),
                new MenuListener(),
                new PortalLinkListener(match),
                new RespawnListener(match));
        listeners.forEach(listener -> getServer().getPluginManager().registerEvents(listener, this));

        PluginCommand command = Objects.requireNonNull(getCommand("manhunt"));
        ManhuntCommand executor = new ManhuntCommand(settings, match,
                new RuleEditor(this, configUpdater::setValue), updates);
        command.setExecutor(executor);
        command.setTabCompleter(executor);

        printBanner(getServer().getConsoleSender());
        updates.checkOnStartup();
        match.worlds().onStartup();
    }

    @Override
    public void onDisable() {
        if (match != null) {
            match.shutDown();
        }
        if (updates != null) {
            updates.close();
        }
    }

    private void printBanner(Audience console) {
        Text.send(console, "<#eb5e28>H-Manhunt <#fffcf2><version></#fffcf2> · оригинал: <#fffcf2>Matistan05</#fffcf2>"
                + " · форк: <#fffcf2>hetashi</#fffcf2>", Text.arg("version", getPluginMeta().getVersion()));
    }
}
