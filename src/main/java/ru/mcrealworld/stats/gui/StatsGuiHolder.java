package ru.mcrealworld.stats.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public final class StatsGuiHolder implements InventoryHolder {

    public enum Tab {
        GENERAL,
        COMBAT,
        MINING,
        TRAVEL,
        ADVANCEMENTS,
        TOP,
        CONFIRM_RESET
    }

    public static final List<String> TOP_CATEGORIES = List.of(
            "playtime",
            "mob_kills",
            "player_kills",
            "blocks_mined",
            "blocks_placed",
            "diamonds_mined",
            "ancient_debris",
            "advancements",
            "active_days",
            "villager_trades",
            "fish_caught",
            "aviate_distance"
    );

    private final UUID targetUuid;
    private final String targetName;
    private Tab activeTab;
    private int topCategoryIndex;
    private String selectedAdvancementCategory;
    private int advancementPage;
    private Inventory inventory;

    public StatsGuiHolder(UUID targetUuid, String targetName, Tab activeTab) {
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.activeTab = activeTab;
        this.topCategoryIndex = 0;
        this.selectedAdvancementCategory = null;
        this.advancementPage = 0;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    public UUID getTargetUuid() {
        return targetUuid;
    }

    public String getTargetName() {
        return targetName;
    }

    public Tab getActiveTab() {
        return activeTab;
    }

    public void setActiveTab(Tab activeTab) {
        this.activeTab = activeTab;
        if (activeTab != Tab.ADVANCEMENTS) {
            this.selectedAdvancementCategory = null;
            this.advancementPage = 0;
        }
    }

    public int getTopCategoryIndex() {
        return topCategoryIndex;
    }

    public String getCurrentTopCategory() {
        return TOP_CATEGORIES.get(topCategoryIndex % TOP_CATEGORIES.size());
    }

    public void nextTopCategory() {
        this.topCategoryIndex = (this.topCategoryIndex + 1) % TOP_CATEGORIES.size();
    }

    public void prevTopCategory() {
        this.topCategoryIndex = (this.topCategoryIndex - 1 + TOP_CATEGORIES.size()) % TOP_CATEGORIES.size();
    }

    public String getSelectedAdvancementCategory() {
        return selectedAdvancementCategory;
    }

    public void setSelectedAdvancementCategory(String category) {
        this.selectedAdvancementCategory = category;
        this.advancementPage = 0;
    }

    public int getAdvancementPage() {
        return advancementPage;
    }

    public void setAdvancementPage(int page) {
        this.advancementPage = Math.max(0, page);
    }
}
