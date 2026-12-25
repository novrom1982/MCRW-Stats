package ru.mcrealworld.stats.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import ru.mcrealworld.stats.MCRWStatsPlugin;

import java.util.List;
import java.util.Map;

public final class MCRWStatsAdminCommand implements CommandExecutor, TabCompleter {

    private final MCRWStatsPlugin plugin;

    public MCRWStatsAdminCommand(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("mcrwstats.admin")) {
            plugin.getLocaleManager().send(sender, "messages.no-permission");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("cleanup")) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                int removed = plugin.getDatabaseManager().pruneDeletedAccounts();
                plugin.getLocaleManager().send(sender, "messages.cleanup-done", Map.of("count", String.valueOf(removed)));
            });
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("sync")) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                String report = plugin.getStatsService().syncAllExistingPlayersWithReport();
                sender.sendMessage("§a[MCRW-Stats] §f" + report);
            });
            return true;
        }

        plugin.reloadConfig();
        plugin.getLocaleManager().reload();
        plugin.getStatsParser().refreshAdvancementRegistry();
        plugin.getLocaleManager().send(sender, "messages.reloaded");
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission("mcrwstats.admin")) {
            return List.of("reload", "cleanup", "sync");
        }
        return List.of();
    }
}
