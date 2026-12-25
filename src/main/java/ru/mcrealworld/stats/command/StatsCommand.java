package ru.mcrealworld.stats.command;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.mcrealworld.stats.MCRWStatsPlugin;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class StatsCommand implements CommandExecutor, TabCompleter {

    private final MCRWStatsPlugin plugin;

    public StatsCommand(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.getLocaleManager().send(sender, "messages.player-only");
            return true;
        }

        OfflinePlayer target;
        if (args.length == 0) {
            target = player;
        } else {
            if (!player.getName().equalsIgnoreCase(args[0]) && !player.hasPermission("mcrwstats.stats.others")) {
                plugin.getLocaleManager().send(player, "messages.no-permission-others");
                playSound(player, "denied");
                return true;
            }
            Optional<OfflinePlayer> resolved = plugin.getStatsService().resolveValidPlayer(args[0]);
            if (resolved.isEmpty()) {
                plugin.getLocaleManager().send(player, "messages.player-not-found", Map.of("player", args[0]));
                playSound(player, "denied");
                return true;
            }
            target = resolved.get();
        }

        Optional<PlayerStatsSnapshot> snapshot = plugin.getStatsService().loadSnapshot(target.getUniqueId());
        if (snapshot.isEmpty()) {
            plugin.getLocaleManager().send(player, "messages.player-not-found", Map.of("player", args.length > 0 ? args[0] : player.getName()));
            playSound(player, "denied");
            return true;
        }

        player.openInventory(plugin.getMenuBuilder().build(player, snapshot.get(), null));
        playSound(player, "open");
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission("mcrwstats.stats.others")) {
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

    private void playSound(Player player, String key) {
        String raw = plugin.getConfig().getString("gui.sounds." + key, "UI_BUTTON_CLICK");
        try {
            player.playSound(player.getLocation(), Sound.valueOf(raw.toUpperCase()), 0.7f, 1.0f);
        } catch (IllegalArgumentException ignored) {
        }
    }
}
