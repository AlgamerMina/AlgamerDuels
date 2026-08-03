package com.elocrucible.sync;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public class EloSyncPlugin extends JavaPlugin {

    private BukkitTask syncTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        scheduleSyncTask();
        getLogger().info("EloSyncPlugin enabled. Syncing every "
                + getConfig().getInt("sync.interval-seconds", 60) + "s.");
    }

    @Override
    public void onDisable() {
        if (syncTask != null) {
            syncTask.cancel();
            syncTask = null;
        }
    }

    private void scheduleSyncTask() {
        if (syncTask != null) {
            syncTask.cancel();
        }
        long intervalTicks = Math.max(20L, getConfig().getLong("sync.interval-seconds", 60L) * 20L);
        // Run async, repeating
        syncTask = new SyncTask(this).runTaskTimerAsynchronously(this, 100L, intervalTicks);
    }

    public void runSyncNow(CommandSender sender) {
        new SyncTask(this, sender).runTaskAsynchronously(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("elosync.admin")) {
            sender.sendMessage("§cYou do not have permission.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§eUsage: /elosync <sync|reload>");
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "sync":
                sender.sendMessage("§aSyncing Elo to the website...");
                runSyncNow(sender);
                return true;
            case "reload":
                reloadConfig();
                scheduleSyncTask();
                sender.sendMessage("§aConfig reloaded.");
                return true;
            default:
                sender.sendMessage("§eUsage: /elosync <sync|reload>");
                return true;
        }
    }
}