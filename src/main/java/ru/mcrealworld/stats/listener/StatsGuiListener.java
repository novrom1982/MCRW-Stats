package ru.mcrealworld.stats.listener;

import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import ru.mcrealworld.stats.MCRWStatsPlugin;
import ru.mcrealworld.stats.gui.StatsGuiHolder;
import ru.mcrealworld.stats.gui.StatsGuiHolder.Tab;
import ru.mcrealworld.stats.gui.StatsMenuBuilder;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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

        // Обработка отдельного окна подтверждения сброса (27 слотов)
        if (holder.getActiveTab() == Tab.CONFIRM_RESET) {
            if (slot == 11 && player.getUniqueId().equals(holder.getTargetUuid())) {
                plugin.getStatsService().resetPlayerStatistics(player);
                playSound(player, "reset-success");
                plugin.getLocaleManager().send(player, "messages.reset.success");
                holder.setActiveTab(Tab.GENERAL);
                refreshGui(player, holder);
            } else if (slot == 15) {
                playSound(player, "open");
                holder.setActiveTab(Tab.GENERAL);
                refreshGui(player, holder);
            }
            return;
        }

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

        if (selectedTab != null) {
            if (selectedTab != holder.getActiveTab() || selectedTab == Tab.ADVANCEMENTS) {
                holder.setActiveTab(selectedTab);
                holder.setSelectedAdvancementCategory(null);
                playSound(player, "tab-switch");
                refreshGui(player, holder);
            }
            return;
        }

        // Интерактивная вкладка Достижения
        if (holder.getActiveTab() == Tab.ADVANCEMENTS) {
            if (holder.getSelectedAdvancementCategory() == null) {
                Optional<PlayerStatsSnapshot> snapOpt = plugin.getStatsService().loadSnapshot(holder.getTargetUuid());
                if (snapOpt.isPresent()) {
                    List<String> keys = new ArrayList<>(snapOpt.get().advancementCategories().keySet());
                    for (int i = 0; i < StatsMenuBuilder.ADV_CATEGORY_SLOTS.length && i < keys.size(); i++) {
                        if (slot == StatsMenuBuilder.ADV_CATEGORY_SLOTS[i]) {
                            holder.setSelectedAdvancementCategory(keys.get(i));
                            playSound(player, "tab-switch");
                            refreshGui(player, holder);
                            return;
                        }
                    }
                }
            } else {
                if (slot == 40) {
                    holder.setSelectedAdvancementCategory(null);
                    playSound(player, "tab-switch");
                    refreshGui(player, holder);
                    return;
                }
                if (slot == 38 && holder.getAdvancementPage() > 0) {
                    holder.setAdvancementPage(holder.getAdvancementPage() - 1);
                    playSound(player, "tab-switch");
                    refreshGui(player, holder);
                    return;
                }
                if (slot == 42 && event.getCurrentItem() != null) {
                    holder.setAdvancementPage(holder.getAdvancementPage() + 1);
                    playSound(player, "tab-switch");
                    refreshGui(player, holder);
                    return;
                }
            }
        }

        // Переключение 12 категорий Топ-10 (ЛКМ вперёд, ПКМ назад)
        if (holder.getActiveTab() == Tab.TOP && slot == 13) {
            if (event.isRightClick()) {
                holder.prevTopCategory();
            } else {
                holder.nextTopCategory();
            }
            playSound(player, "tab-switch");
            refreshGui(player, holder);
            return;
        }

        // Открытие отдельного окна подтверждения сброса статистики
        if (slot == 53 && player.getUniqueId().equals(holder.getTargetUuid())) {
            holder.setActiveTab(Tab.CONFIRM_RESET);
            playSound(player, "reset-warning");
            refreshGui(player, holder);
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
            player.playSound(player.getLocation(), Sound.valueOf(raw.toUpperCase()), 0.7f, 1.0f);
        } catch (IllegalArgumentException ignored) {
        }
    }
}
