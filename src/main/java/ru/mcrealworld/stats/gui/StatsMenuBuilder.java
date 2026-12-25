package ru.mcrealworld.stats.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import ru.mcrealworld.stats.MCRWStatsPlugin;
import ru.mcrealworld.stats.gui.StatsGuiHolder.Tab;
import ru.mcrealworld.stats.locale.LocaleManager;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot.AdvancementCategoryProgress;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot.LeaderboardEntry;
import ru.mcrealworld.stats.service.StatsService;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class StatsMenuBuilder {

    private final MCRWStatsPlugin plugin;

    public StatsMenuBuilder(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
    }

    public Inventory build(Player viewer, PlayerStatsSnapshot snap, StatsGuiHolder existingHolder) {
        LocaleManager lang = plugin.getLocaleManager();
        StatsGuiHolder holder = existingHolder != null
                ? existingHolder
                : new StatsGuiHolder(snap.uuid(), snap.name(), Tab.GENERAL);

        Component title = lang.component("gui.title", Map.of("player", snap.name()));
        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.setInventory(inv);

        fillBackground(inv);
        renderHeaderTabs(inv, holder.getActiveTab());
        renderFooter(inv, viewer, holder);

        switch (holder.getActiveTab()) {
            case GENERAL -> renderGeneralTab(inv, snap);
            case COMBAT -> renderCombatTab(inv, snap);
            case MINING -> renderMiningTab(inv, snap);
            case TRAVEL -> renderTravelTab(inv, snap);
            case ADVANCEMENTS -> renderAdvancementsTab(inv, snap);
            case TOP -> renderTopTab(inv, holder.getCurrentTopCategory());
        }

        return inv;
    }

    private void fillBackground(Inventory inv) {
        ItemStack glass = createSimpleItem(Material.GRAY_STAINED_GLASS_PANE, Component.empty(), List.of());
        for (int i = 0; i < 9; i++) inv.setItem(i, glass);
        for (int i = 45; i < 54; i++) inv.setItem(i, glass);
    }

    private void renderHeaderTabs(Inventory inv, Tab activeTab) {
        inv.setItem(1, createTabItem(Material.PLAYER_HEAD, "general", activeTab == Tab.GENERAL));
        inv.setItem(2, createTabItem(Material.NETHERITE_SWORD, "combat", activeTab == Tab.COMBAT));
        inv.setItem(3, createTabItem(Material.DIAMOND_PICKAXE, "mining", activeTab == Tab.MINING));
        inv.setItem(5, createTabItem(Material.ELYTRA, "travel", activeTab == Tab.TRAVEL));
        inv.setItem(6, createTabItem(Material.ENCHANTED_BOOK, "advancements", activeTab == Tab.ADVANCEMENTS));
        inv.setItem(7, createTabItem(Material.GOLD_BLOCK, "top", activeTab == Tab.TOP));
    }

    private ItemStack createTabItem(Material mat, String tabKey, boolean selected) {
        LocaleManager lang = plugin.getLocaleManager();
        Component name = lang.component("gui.tabs." + tabKey + ".name", Map.of());
        List<Component> lore = lang.componentList("gui.tabs." + tabKey + ".lore", Map.of());
        ItemStack item = createSimpleItem(mat, name, lore);
        if (selected) {
            ItemMeta meta = item.getItemMeta();
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            item.setItemMeta(meta);
        }
        return item;
    }

    private void renderFooter(Inventory inv, Player viewer, StatsGuiHolder holder) {
        LocaleManager lang = plugin.getLocaleManager();
        inv.setItem(49, createSimpleItem(Material.BARRIER, lang.component("gui.close-button.name", Map.of()), List.of()));

        if (viewer.getUniqueId().equals(holder.getTargetUuid())) {
            int timeout = plugin.getConfig().getInt("gui.reset-confirm-timeout-seconds", 10);
            if (holder.isResetConfirmActive()) {
                inv.setItem(53, createSimpleItem(
                        Material.REDSTONE_BLOCK,
                        lang.component("gui.reset-button.confirm.name", Map.of()),
                        lang.componentList("gui.reset-button.confirm.lore", Map.of("seconds", String.valueOf(timeout)))
                ));
            } else {
                inv.setItem(53, createSimpleItem(
                        Material.TNT,
                        lang.component("gui.reset-button.idle.name", Map.of()),
                        lang.componentList("gui.reset-button.idle.lore", Map.of())
                ));
            }
        }
    }
    private void renderGeneralTab(Inventory inv, PlayerStatsSnapshot s) {
        LocaleManager lang = plugin.getLocaleManager();
        StatsService srv = plugin.getStatsService();

        Map<String, String> profileVars = Map.of(
                "player", s.name(),
                "join_date", srv.formatJoinDate(s.firstPlayedMillis()),
                "join_days", srv.formatNumber(s.daysSinceFirstJoin()),
                "play_time", srv.formatDurationSeconds(s.playTimeSeconds()),
                "active_days", srv.formatNumber(s.uniqueActiveDays()),
                "activity_score", String.format(Locale.US, "%.1f", s.activityScore())
        );
        inv.setItem(20, createPlayerHead(
                s.uuid(),
                lang.component("gui.items.profile.name", profileVars),
                lang.componentList("gui.items.profile.lore", profileVars)
        ));

        Map<String, String> survVars = Map.of(
                "deaths", srv.formatNumber(s.deaths()),
                "mob_kills", srv.formatNumber(s.totalMobKills()),
                "player_kills", srv.formatNumber(s.playerKills()),
                "adv_done", String.valueOf(s.advancementsDone()),
                "adv_total", String.valueOf(s.advancementsTotal()),
                "adv_percent", String.format(Locale.US, "%.1f", s.advancementsPercent()),
                "enchanted", srv.formatNumber(s.itemsEnchanted())
        );
        inv.setItem(24, createSimpleItem(
                Material.TOTEM_OF_UNDYING,
                lang.component("gui.items.general-survival.name", survVars),
                lang.componentList("gui.items.general-survival.lore", survVars)
        ));
    }

    private void renderCombatTab(Inventory inv, PlayerStatsSnapshot s) {
        LocaleManager lang = plugin.getLocaleManager();
        StatsService srv = plugin.getStatsService();

        Map<String, String> pvpVars = Map.of(
                "player_kills", srv.formatNumber(s.playerKills()),
                "player_deaths", srv.formatNumber(s.killedByPlayer()),
                "kd_ratio", String.format(Locale.US, "%.2f", s.kdRatio())
        );
        inv.setItem(20, createSimpleItem(
                Material.DIAMOND_SWORD,
                lang.component("gui.items.combat-pvp.name", pvpVars),
                lang.componentList("gui.items.combat-pvp.lore", pvpVars)
        ));

        Map<String, String> pveVars = Map.of(
                "mob_kills", srv.formatNumber(s.totalMobKills()),
                "zombies", srv.formatNumber(s.zombiesKilled()),
                "skeletons", srv.formatNumber(s.skeletonsKilled()),
                "creepers", srv.formatNumber(s.creepersKilled()),
                "endermen", srv.formatNumber(s.endermenKilled()),
                "wither_skeletons", srv.formatNumber(s.witherSkeletonsKilled()),
                "ender_dragons", srv.formatNumber(s.enderDragonsKilled()),
                "withers", srv.formatNumber(s.withersKilled()),
                "wardens", srv.formatNumber(s.wardensKilled())
        );
        inv.setItem(22, createSimpleItem(
                Material.WITHER_SKELETON_SKULL,
                lang.component("gui.items.combat-pve.name", pveVars),
                lang.componentList("gui.items.combat-pve.lore", pveVars)
        ));

        Map<String, String> dmgVars = Map.of(
                "damage_dealt", srv.formatNumber(s.damageDealt()),
                "damage_taken", srv.formatNumber(s.damageTaken()),
                "damage_blocked", srv.formatNumber(s.damageBlockedByShield())
        );
        inv.setItem(24, createSimpleItem(
                Material.SHIELD,
                lang.component("gui.items.combat-damage.name", dmgVars),
                lang.componentList("gui.items.combat-damage.lore", dmgVars)
        ));
    }

    private void renderMiningTab(Inventory inv, PlayerStatsSnapshot s) {
        LocaleManager lang = plugin.getLocaleManager();
        StatsService srv = plugin.getStatsService();

        Map<String, String> oreVars = Map.of(
                "total_mined", srv.formatNumber(s.totalBlocksMined()),
                "ancient_debris", srv.formatNumber(s.ancientDebrisMined()),
                "diamond_ore", srv.formatNumber(s.diamondOreMined()),
                "emerald_ore", srv.formatNumber(s.emeraldOreMined()),
                "gold_ore", srv.formatNumber(s.goldOreMined()),
                "iron_ore", srv.formatNumber(s.ironOreMined()),
                "coal_ore", srv.formatNumber(s.coalOreMined()),
                "copper_ore", srv.formatNumber(s.copperOreMined())
        );
        inv.setItem(20, createSimpleItem(
                Material.ANCIENT_DEBRIS,
                lang.component("gui.items.mining-ores.name", oreVars),
                lang.componentList("gui.items.mining-ores.lore", oreVars)
        ));

        Map<String, String> buildVars = Map.of(
                "total_placed", srv.formatNumber(s.totalBlocksPlaced()),
                "items_crafted", srv.formatNumber(s.itemsCrafted()),
                "items_used", srv.formatNumber(s.itemsUsed()),
                "items_broken", srv.formatNumber(s.itemsBroken())
        );
        inv.setItem(24, createSimpleItem(
                Material.CRAFTING_TABLE,
                lang.component("gui.items.mining-building.name", buildVars),
                lang.componentList("gui.items.mining-building.lore", buildVars)
        ));
    }
    private void renderTravelTab(Inventory inv, PlayerStatsSnapshot s) {
        LocaleManager lang = plugin.getLocaleManager();
        StatsService srv = plugin.getStatsService();

        Map<String, String> distVars = Map.of(
                "walk_km", srv.formatKm(s.walkCm()),
                "aviate_km", srv.formatKm(s.aviateCm()),
                "boat_km", srv.formatKm(s.boatCm()),
                "mount_km", srv.formatKm(s.mountCm()),
                "swim_km", srv.formatKm(s.swimCm())
        );
        inv.setItem(20, createSimpleItem(
                Material.FILLED_MAP,
                lang.component("gui.items.travel-distance.name", distVars),
                lang.componentList("gui.items.travel-distance.lore", distVars)
        ));

        Map<String, String> worldVars = Map.of(
                "jumps", srv.formatNumber(s.jumps()),
                "fish_caught", srv.formatNumber(s.fishCaught()),
                "villager_trades", srv.formatNumber(s.villagerTrades()),
                "animals_bred", srv.formatNumber(s.animalsBred()),
                "sleep_in_bed", srv.formatNumber(s.sleepInBed())
        );
        inv.setItem(24, createSimpleItem(
                Material.FISHING_ROD,
                lang.component("gui.items.travel-world.name", worldVars),
                lang.componentList("gui.items.travel-world.lore", worldVars)
        ));
    }

    private void renderAdvancementsTab(Inventory inv, PlayerStatsSnapshot s) {
        LocaleManager lang = plugin.getLocaleManager();

        Map<String, String> sumVars = Map.of(
                "done", String.valueOf(s.advancementsDone()),
                "total", String.valueOf(s.advancementsTotal()),
                "percent", String.format(Locale.US, "%.1f", s.advancementsPercent()),
                "progress_bar", buildProgressBar(s.advancementsPercent())
        );
        inv.setItem(13, createSimpleItem(
                Material.NETHER_STAR,
                lang.component("gui.items.advancements-summary.name", sumVars),
                lang.componentList("gui.items.advancements-summary.lore", sumVars)
        ));

        Map<String, Material> tabIcons = Map.of(
                "story", Material.GRASS_BLOCK,
                "nether", Material.NETHERRACK,
                "end", Material.END_STONE,
                "adventure", Material.SPYGLASS,
                "husbandry", Material.WHEAT
        );
        int[] slots = {28, 29, 31, 33, 34};
        int idx = 0;

        for (Map.Entry<String, AdvancementCategoryProgress> entry : s.advancementCategories().entrySet()) {
            if (idx >= slots.length) break;
            String key = entry.getKey();
            AdvancementCategoryProgress prog = entry.getValue();

            String catTitle = lang.raw("gui.advancement-tabs." + key, key);
            Map<String, String> catVars = Map.of(
                    "category_name", catTitle,
                    "done", String.valueOf(prog.done()),
                    "total", String.valueOf(prog.total()),
                    "percent", String.format(Locale.US, "%.1f", prog.percent())
            );
            Material icon = tabIcons.getOrDefault(key, Material.KNOWLEDGE_BOOK);
            inv.setItem(slots[idx++], createSimpleItem(
                    icon,
                    lang.component("gui.items.advancements-category.name", catVars),
                    lang.componentList("gui.items.advancements-category.lore", catVars)
            ));
        }
    }

    private void renderTopTab(Inventory inv, String category) {
        LocaleManager lang = plugin.getLocaleManager();
        StatsService srv = plugin.getStatsService();

        String catDisplay = lang.raw("gui.top-categories." + category, category);
        Map<String, String> switchVars = Map.of("current_category", catDisplay);
        inv.setItem(13, createSimpleItem(
                Material.COMPARATOR,
                lang.component("gui.items.top-category-switch.name", switchVars),
                lang.componentList("gui.items.top-category-switch.lore", switchVars)
        ));

        List<LeaderboardEntry> entries = srv.getLeaderboard(category);
        int[] topSlots = {20, 21, 22, 23, 24, 29, 30, 31, 32, 33};

        for (int i = 0; i < entries.size() && i < topSlots.length; i++) {
            LeaderboardEntry entry = entries.get(i);
            Map<String, String> entryVars = Map.of(
                    "rank", String.valueOf(i + 1),
                    "player", entry.name(),
                    "value", entry.formattedValue(),
                    "join_days", srv.formatNumber(entry.daysSinceFirstJoin())
            );
            inv.setItem(topSlots[i], createPlayerHead(
                    entry.uuid(),
                    lang.component("gui.items.top-entry.name", entryVars),
                    lang.componentList("gui.items.top-entry.lore", entryVars)
            ));
        }
    }

    private String buildProgressBar(double percent) {
        int totalBars = 20;
        int filled = (int) Math.round((percent / 100.0) * totalBars);
        filled = Math.max(0, Math.min(totalBars, filled));
        return "<green>" + "|".repeat(filled) + "</green><dark_gray>" + "|".repeat(totalBars - filled) + "</dark_gray>";
    }

    private ItemStack createSimpleItem(Material material, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(name);
            if (lore != null && !lore.isEmpty()) {
                meta.lore(lore);
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack createPlayerHead(java.util.UUID uuid, Component name, List<Component> lore) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            OfflinePlayer op = Bukkit.getOfflinePlayer(uuid);
            meta.setOwningPlayer(op);
            meta.displayName(name);
            if (lore != null && !lore.isEmpty()) {
                meta.lore(lore);
            }
            head.setItemMeta(meta);
        }
        return head;
    }
}
