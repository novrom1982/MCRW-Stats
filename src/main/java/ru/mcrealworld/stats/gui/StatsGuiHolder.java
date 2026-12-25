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
        TOP
    }

    public static final List<String> TOP_CATEGORIES = List.of(
            "playtime",
            "mob_kills",
            "blocks_mined",
            "advancements",
            "active_days"
    );

    private final UUID targetUuid;
    private final String targetName;
    private Tab activeTab;
    private int topCategoryIndex;
    private long resetConfirmExpiresAt;
    private Inventory inventory;

    public StatsGuiHolder(UUID targetUuid, String targetName, Tab activeTab) {
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.activeTab = activeTab;
        this.topCategoryIndex = 0;
        this.resetConfirmExpiresAt = 0L;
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
        this.resetConfirmExpiresAt = 0L;
    }

    public String getCurrentTopCategory() {
        return TOP_CATEGORIES.get(topCategoryIndex % TOP_CATEGORIES.size());
    }

    public void cycleTopCategory() {
        this.topCategoryIndex = (this.topCategoryIndex + 1) % TOP_CATEGORIES.size();
    }

    public boolean isResetConfirmActive() {
        return System.currentTimeMillis() < resetConfirmExpiresAt;
    }

    public void armResetConfirm(int timeoutSeconds) {
        this.resetConfirmExpiresAt = System.currentTimeMillis() + (timeoutSeconds * 1000L);
    }

    public void clearResetConfirm() {
        this.resetConfirmExpiresAt = 0L;
    }
}

