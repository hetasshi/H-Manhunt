package me.matistan05.minecraftmanhunt.world;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

record MainThread(Plugin plugin) implements Executor {
    @Override
    public void execute(Runnable command) {
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, command);
        }
    }

    void later(Runnable command, long ticks) {
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskLater(plugin, command, ticks);
        }
    }

    CompletableFuture<Void> nextTick() {
        return CompletableFuture.runAsync(() -> { }, this);
    }
}
