package ru.mcrealworld.stats.listener;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import ru.mcrealworld.stats.MCRWStatsPlugin;
import ru.mcrealworld.stats.gui.StatsGuiHolder;
import ru.mcrealworld.stats.gui.StatsGuiHolder.Tab;

import java.util.Map;

public final class StatsGuiListener implements Listener {

    private final MCRWStatsPlugin plugin;

    public StatsGuiListener(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof StatsGuiHolder holder)) {
            return;
        }
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getInventory())) {
            return;
        }

        int slot = event.getSlot();

        if (slot == 49) {
            playSound(player, "open");
            player.closeInventory();
            return;
        }

        Tab selectedTab = switch (slot) {
            case 1 -> Tab.GENERAL;
            case 2 -> Tab.COMBAT;
            case 3 -> Tab.MINING;
            case 5 -> Tab.TRAVEL;
            case 6 -> Tab.ADVANCEMENTS;
            case 7 -> Tab.TOP;
            default -> null;
        };

        if (selectedTab != null && selectedTab != holder.getActiveTab()) {
            holder.setActiveTab(selectedTab);
            playSound(player, "tab-switch");
            refreshGui(player, holder);
            return;
        }

        if (holder.getActiveTab() == Tab.TOP && slot == 13) {
            holder.cycleTopCategory();
            playSound(player, "tab-switch");
            refreshGui(player, holder);
            return;
        }

        if (slot == 53 && player.getUniqueId().equals(holder.getTargetUuid())) {
            int timeout = plugin.getConfig().getInt("gui.reset-confirm-timeout-seconds", 10);
            if (!holder.isResetConfirmActive()) {
                holder.armResetConfirm(timeout);
                playSound(player, "reset-warning");
                plugin.getLocaleManager().send(player, "messages.reset.prompt", Map.of("seconds", String.valueOf(timeout)));
                refreshGui(player, holder);

                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline()
                            && player.getOpenInventory().getTopInventory().getHolder() instanceof StatsGuiHolder current
                            && current == holder
                            && !current.isResetConfirmActive()) {
                        refreshGui(player, current);
                    }
                }, (timeout * 20L) + 5L);
            } else {
                holder.clearResetConfirm();
                plugin.getStatsService().resetPlayerStatistics(player);
                playSound(player, "reset-success");
                plugin.getLocaleManager().send(player, "messages.reset.success");
                refreshGui(player, holder);
            }
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof StatsGuiHolder) {
            event.setCancelled(true);
        }
    }

    private void refreshGui(Player viewer, StatsGuiHolder holder) {
        plugin.getStatsService().loadSnapshot(holder.getTargetUuid()).ifPresent(snap -> {
            viewer.openInventory(plugin.getMenuBuilder().build(viewer, snap, holder));
        });
    }

    private void playSound(Player player, String key) {
        String raw = plugin.getConfig().getString("gui.sounds." + key, "UI_BUTTON_CLICK");
        try {
            Sound sound = Sound.valueOf(raw.toUpperCase());
            player.playSound(player.getLocation(), sound, 0.7f, 1.0f);
        } catch (IllegalArgumentException ignored) {
        }
    }
}
