package ru.mcrealworld.stats.command;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.mcrealworld.stats.MCRWStatsPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class JoinDateCommand implements CommandExecutor, TabCompleter {

    private final MCRWStatsPlugin plugin;

    public JoinDateCommand(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                plugin.getLocaleManager().send(sender, "messages.player-only");
                return true;
            }
            long first = player.getFirstPlayed();
            long days = first > 0 ? Math.max(0L, (System.currentTimeMillis() - first) / 86_400_000L) : 0L;
            plugin.getLocaleManager().send(player, "messages.joindate.self", Map.of(
                    "date", plugin.getStatsService().formatJoinDate(first),
                    "days", String.valueOf(days)
            ));
            return true;
        }

        if (sender instanceof Player p && !p.getName().equalsIgnoreCase(args[0]) && !p.hasPermission("mcrwstats.joindate.others")) {
            plugin.getLocaleManager().send(sender, "messages.no-permission-others");
            return true;
        }

        Optional<OfflinePlayer> resolved = plugin.getStatsService().resolveValidPlayer(args[0]);
        if (resolved.isEmpty()) {
            plugin.getLocaleManager().send(sender, "messages.player-not-found", Map.of("player", args[0]));
            return true;
        }

        OfflinePlayer target = resolved.get();
        long first = target.getFirstPlayed();
        long days = first > 0 ? Math.max(0L, (System.currentTimeMillis() - first) / 86_400_000L) : 0L;
        String targetName = target.getName() != null ? target.getName() : args[0];

        plugin.getLocaleManager().send(sender, "messages.joindate.other", Map.of(
                "player", targetName,
                "date", plugin.getStatsService().formatJoinDate(first),
                "days", String.valueOf(days)
        ));
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission("mcrwstats.joindate.others")) {
            String prefix = args[0].toLowerCase();
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(prefix)) {
                    names.add(p.getName());
                }
            }
            return names;
        }
        return List.of();
    }
}
