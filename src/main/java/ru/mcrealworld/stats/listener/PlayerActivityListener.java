package ru.mcrealworld.stats.listener;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import ru.mcrealworld.stats.MCRWStatsPlugin;

import java.util.UUID;

public final class PlayerActivityListener implements Listener {

    private final MCRWStatsPlugin plugin;

    public PlayerActivityListener(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        String name = player.getName();
        long firstPlayed = player.getFirstPlayed() > 0 ? player.getFirstPlayed() : System.currentTimeMillis();

        player.saveData();

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            plugin.getDatabaseManager().recordDailyActivity(uuid, name, firstPlayed);
            plugin.getStatsService().loadSnapshot(uuid);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        String name = player.getName();
        long firstPlayed = player.getFirstPlayed();

        player.saveData();

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            plugin.getDatabaseManager().recordDailyActivity(uuid, name, firstPlayed);
            plugin.getStatsService().loadSnapshot(uuid);
        });
    }
}
