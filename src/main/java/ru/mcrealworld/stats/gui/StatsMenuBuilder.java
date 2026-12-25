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
import ru.mcrealworld.stats.model.PlayerStatsSnapshot.AdvancementEntry;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot.LeaderboardEntry;
import ru.mcrealworld.stats.service.StatsService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class StatsMenuBuilder {

    public static final int[] ADV_CATEGORY_SLOTS = {28, 29, 31, 33, 34};
    public static final int[] ADV_LIST_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };

    private final MCRWStatsPlugin plugin;

    public StatsMenuBuilder(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
    }

    public Inventory build(Player viewer, PlayerStatsSnapshot snap, StatsGuiHolder existingHolder) {
        LocaleManager lang = plugin.getLocaleManager();
        StatsGuiHolder holder = existingHolder != null
                ? existingHolder
                : new StatsGuiHolder(snap.uuid(), snap.name(), Tab.GENERAL);

        if (holder.getActiveTab() == Tab.CONFIRM_RESET) {
            return buildConfirmResetMenu(holder);
        }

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
            case ADVANCEMENTS -> renderAdvancementsTab(inv, snap, holder);
            case TOP -> renderTopTab(inv, holder);
            default -> renderGeneralTab(inv, snap);
        }

        return inv;
    }

    private Inventory buildConfirmResetMenu(StatsGuiHolder holder) {
        LocaleManager lang = plugin.getLocaleManager();
        Inventory inv = Bukkit.createInventory(holder, 27, lang.component("gui.confirm-reset.title", Map.of()));
        holder.setInventory(inv);

        ItemStack darkGlass = createSimpleItem(Material.BLACK_STAINED_GLASS_PANE, Component.empty(), List.of());
        for (int i = 0; i < 27; i++) inv.setItem(i, darkGlass);

        inv.setItem(11, createSimpleItem(
                Material.EMERALD_BLOCK,
                lang.component("gui.confirm-reset.confirm.name", Map.of()),
                lang.componentList("gui.confirm-reset.confirm.lore", Map.of())
        ));
        inv.setItem(13, createSimpleItem(
                Material.TNT,
                lang.component("gui.confirm-reset.info.name", Map.of()),
                lang.componentList("gui.confirm-reset.info.lore", Map.of())
        ));
        inv.setItem(15, createSimpleItem(
                Material.REDSTONE_BLOCK,
                lang.component("gui.confirm-reset.cancel.name", Map.of()),
                lang.componentList("gui.confirm-reset.cancel.lore", Map.of())
        ));
        return inv;
    }

    private void fillBackground(Inventory inv) {
        ItemStack headerGlass = createSimpleItem(Material.GRAY_STAINED_GLASS_PANE, Component.empty(), List.of());
        ItemStack sideGlass = createSimpleItem(Material.BLACK_STAINED_GLASS_PANE, Component.empty(), List.of());

        for (int i = 0; i < 9; i++) inv.setItem(i, headerGlass);
        for (int i = 45; i < 54; i++) inv.setItem(i, headerGlass);

        int[] sideSlots = {9, 17, 18, 26, 27, 35, 36, 44};
        for (int slot : sideSlots) inv.setItem(slot, sideGlass);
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
            inv.setItem(53, createSimpleItem(
                    Material.TNT,
                    lang.component("gui.reset-button.idle.name", Map.of()),
                    lang.componentList("gui.reset-button.idle.lore", Map.of())
            ));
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
        inv.setItem(11, createPlayerHead(s.uuid(),
                lang.component("gui.items.profile.name", profileVars),
                lang.componentList("gui.items.profile.lore", profileVars)));

        Map<String, String> survVars = Map.of(
                "deaths", srv.formatNumber(s.deaths()),
                "time_since_death", srv.formatDurationSeconds(s.timeSinceDeathTicks() / 20L),
                "time_since_rest", srv.formatDurationSeconds(s.timeSinceRestTicks() / 20L),
                "enchanted", srv.formatNumber(s.itemsEnchanted())
        );
        inv.setItem(13, createSimpleItem(Material.TOTEM_OF_UNDYING,
                lang.component("gui.items.general-survival.name", survVars),
                lang.componentList("gui.items.general-survival.lore", survVars)));

        Map<String, String> combatVars = Map.of(
                "player_kills", srv.formatNumber(s.playerKills()),
                "kd_ratio", String.format(Locale.US, "%.2f", s.kdRatio()),
                "mob_kills", srv.formatNumber(s.totalMobKills()),
                "damage_dealt", srv.formatNumber(s.damageDealt())
        );
        inv.setItem(15, createSimpleItem(Material.NETHERITE_AXE,
                lang.component("gui.items.general-combat-brief.name", combatVars),
                lang.componentList("gui.items.general-combat-brief.lore", combatVars)));

        Map<String, String> resVars = Map.of(
                "total_mined", srv.formatNumber(s.totalBlocksMined()),
                "total_placed", srv.formatNumber(s.totalBlocksPlaced()),
                "items_crafted", srv.formatNumber(s.itemsCrafted()),
                "diamond_ore", srv.formatNumber(s.diamondOreMined()),
                "ancient_debris", srv.formatNumber(s.ancientDebrisMined())
        );
        inv.setItem(29, createSimpleItem(Material.DIAMOND,
                lang.component("gui.items.general-resources-brief.name", resVars),
                lang.componentList("gui.items.general-resources-brief.lore", resVars)));

        Map<String, String> socVars = Map.of(
                "villager_trades", srv.formatNumber(s.villagerTrades()),
                "fish_caught", srv.formatNumber(s.fishCaught()),
                "animals_bred", srv.formatNumber(s.animalsBred()),
                "noteblocks", srv.formatNumber(s.noteblocksPlayed())
        );
        inv.setItem(31, createSimpleItem(Material.EMERALD,
                lang.component("gui.items.general-social-brief.name", socVars),
                lang.componentList("gui.items.general-social-brief.lore", socVars)));

        Map<String, String> advVars = Map.of(
                "adv_done", String.valueOf(s.advancementsDone()),
                "adv_total", String.valueOf(s.advancementsTotal()),
                "adv_percent", String.format(Locale.US, "%.1f", s.advancementsPercent()),
                "progress_bar", buildProgressBar(s.advancementsPercent())
        );
        inv.setItem(33, createSimpleItem(Material.NETHER_STAR,
                lang.component("gui.items.general-adv-brief.name", advVars),
                lang.componentList("gui.items.general-adv-brief.lore", advVars)));
    }

    private void renderCombatTab(Inventory inv, PlayerStatsSnapshot s) {
        LocaleManager lang = plugin.getLocaleManager();
        StatsService srv = plugin.getStatsService();

        Map<String, String> pvpVars = Map.of(
                "player_kills", srv.formatNumber(s.playerKills()),
                "player_deaths", srv.formatNumber(s.killedByPlayer()),
                "kd_ratio", String.format(Locale.US, "%.2f", s.kdRatio())
        );
        inv.setItem(11, createSimpleItem(Material.DIAMOND_SWORD,
                lang.component("gui.items.combat-pvp.name", pvpVars),
                lang.componentList("gui.items.combat-pvp.lore", pvpVars)));

        Map<String, String> undeadVars = Map.of(
                "mob_kills", srv.formatNumber(s.totalMobKills()),
                "zombies", srv.formatNumber(s.zombiesKilled()),
                "skeletons", srv.formatNumber(s.skeletonsKilled()),
                "creepers", srv.formatNumber(s.creepersKilled()),
                "spiders", srv.formatNumber(s.spidersKilled()),
                "witches", srv.formatNumber(s.witchesKilled()),
                "phantoms", srv.formatNumber(s.phantomsKilled())
        );
        inv.setItem(13, createSimpleItem(Material.ZOMBIE_HEAD,
                lang.component("gui.items.combat-undead.name", undeadVars),
                lang.componentList("gui.items.combat-undead.lore", undeadVars)));

        Map<String, String> dimVars = Map.of(
                "endermen", srv.formatNumber(s.endermenKilled()),
                "shulkers", srv.formatNumber(s.shulkersKilled()),
                "wither_skeletons", srv.formatNumber(s.witherSkeletonsKilled()),
                "blazes", srv.formatNumber(s.blazesKilled()),
                "ghasts", srv.formatNumber(s.ghastsKilled()),
                "piglins", srv.formatNumber(s.piglinsKilled())
        );
        inv.setItem(15, createSimpleItem(Material.BLAZE_ROD,
                lang.component("gui.items.combat-dimensions.name", dimVars),
                lang.componentList("gui.items.combat-dimensions.lore", dimVars)));

        Map<String, String> bossVars = Map.of(
                "ender_dragons", srv.formatNumber(s.enderDragonsKilled()),
                "withers", srv.formatNumber(s.withersKilled()),
                "wardens", srv.formatNumber(s.wardensKilled()),
                "elder_guardians", srv.formatNumber(s.elderGuardiansKilled()),
                "ravagers", srv.formatNumber(s.ravagersKilled())
        );
        inv.setItem(29, createSimpleItem(Material.DRAGON_HEAD,
                lang.component("gui.items.combat-bosses.name", bossVars),
                lang.componentList("gui.items.combat-bosses.lore", bossVars)));

        Map<String, String> dmgVars = Map.of(
                "damage_dealt", srv.formatNumber(s.damageDealt()),
                "damage_taken", srv.formatNumber(s.damageTaken()),
                "damage_blocked", srv.formatNumber(s.damageBlockedByShield())
        );
        inv.setItem(31, createSimpleItem(Material.SHIELD,
                lang.component("gui.items.combat-damage.name", dmgVars),
                lang.componentList("gui.items.combat-damage.lore", dmgVars)));

        Map<String, String> raidVars = Map.of(
                "raids_triggered", srv.formatNumber(s.raidsTriggered()),
                "raids_won", srv.formatNumber(s.raidsWon()),
                "pillagers", srv.formatNumber(s.pillagersKilled()),
                "vindicators", srv.formatNumber(s.vindicatorsKilled())
        );
        inv.setItem(33, createSimpleItem(Material.CROSSBOW,
                lang.component("gui.items.combat-raids.name", raidVars),
                lang.componentList("gui.items.combat-raids.lore", raidVars)));
    }
    private void renderMiningTab(Inventory inv, PlayerStatsSnapshot s) {
        LocaleManager lang = plugin.getLocaleManager();
        StatsService srv = plugin.getStatsService();

        Map<String, String> preciousVars = Map.of(
                "ancient_debris", srv.formatNumber(s.ancientDebrisMined()),
                "diamond_ore", srv.formatNumber(s.diamondOreMined()),
                "emerald_ore", srv.formatNumber(s.emeraldOreMined())
        );
        inv.setItem(11, createSimpleItem(Material.ANCIENT_DEBRIS,
                lang.component("gui.items.mining-precious.name", preciousVars),
                lang.componentList("gui.items.mining-precious.lore", preciousVars)));

        Map<String, String> commonVars = Map.of(
                "gold_ore", srv.formatNumber(s.goldOreMined()),
                "iron_ore", srv.formatNumber(s.ironOreMined()),
                "copper_ore", srv.formatNumber(s.copperOreMined()),
                "coal_ore", srv.formatNumber(s.coalOreMined()),
                "redstone_ore", srv.formatNumber(s.redstoneOreMined()),
                "lapis_ore", srv.formatNumber(s.lapisOreMined()),
                "quartz_ore", srv.formatNumber(s.quartzOreMined())
        );
        inv.setItem(13, createSimpleItem(Material.RAW_GOLD,
                lang.component("gui.items.mining-common-ores.name", commonVars),
                lang.componentList("gui.items.mining-common-ores.lore", commonVars)));

        Map<String, String> landVars = Map.of(
                "total_mined", srv.formatNumber(s.totalBlocksMined()),
                "total_placed", srv.formatNumber(s.totalBlocksPlaced()),
                "stone_mined", srv.formatNumber(s.stoneMined()),
                "deepslate_mined", srv.formatNumber(s.deepslateMined()),
                "logs_mined", srv.formatNumber(s.logsMined())
        );
        inv.setItem(15, createSimpleItem(Material.BRICKS,
                lang.component("gui.items.mining-landscape.name", landVars),
                lang.componentList("gui.items.mining-landscape.lore", landVars)));

        Map<String, String> craftVars = Map.of(
                "items_crafted", srv.formatNumber(s.itemsCrafted()),
                "enchanted", srv.formatNumber(s.itemsEnchanted()),
                "anvil_used", srv.formatNumber(s.anvilUsed()),
                "furnace_used", srv.formatNumber(s.furnaceUsed())
        );
        inv.setItem(29, createSimpleItem(Material.CRAFTING_TABLE,
                lang.component("gui.items.mining-crafting.name", craftVars),
                lang.componentList("gui.items.mining-crafting.lore", craftVars)));

        Map<String, String> toolVars = Map.of(
                "items_used", srv.formatNumber(s.itemsUsed()),
                "items_broken", srv.formatNumber(s.itemsBroken()),
                "pickaxes_broken", srv.formatNumber(s.pickaxesBroken()),
                "shovels_broken", srv.formatNumber(s.shovelsBroken()),
                "axes_broken", srv.formatNumber(s.axesBroken())
        );
        inv.setItem(31, createSimpleItem(Material.NETHERITE_PICKAXE,
                lang.component("gui.items.mining-tools.name", toolVars),
                lang.componentList("gui.items.mining-tools.lore", toolVars)));

        Map<String, String> contVars = Map.of(
                "chests_opened", srv.formatNumber(s.chestsOpened()),
                "barrels_opened", srv.formatNumber(s.barrelsOpened()),
                "shulkers_opened", srv.formatNumber(s.shulkersOpened()),
                "enderchests_opened", srv.formatNumber(s.enderChestsOpened()),
                "brewing_used", srv.formatNumber(s.brewingUsed()),
                "beacons_used", srv.formatNumber(s.beaconsUsed())
        );
        inv.setItem(33, createSimpleItem(Material.SHULKER_BOX,
                lang.component("gui.items.mining-containers.name", contVars),
                lang.componentList("gui.items.mining-containers.lore", contVars)));
    }

    private void renderTravelTab(Inventory inv, PlayerStatsSnapshot s) {
        LocaleManager lang = plugin.getLocaleManager();
        StatsService srv = plugin.getStatsService();

        Map<String, String> groundVars = Map.of(
                "walk_km", srv.formatKm(s.walkCm()),
                "sprint_km", srv.formatKm(s.sprintCm()),
                "crouch_km", srv.formatKm(s.crouchCm()),
                "climb_km", srv.formatKm(s.climbCm()),
                "jumps", srv.formatNumber(s.jumps())
        );
        inv.setItem(11, createSimpleItem(Material.LEATHER_BOOTS,
                lang.component("gui.items.travel-ground.name", groundVars),
                lang.componentList("gui.items.travel-ground.lore", groundVars)));

        Map<String, String> airVars = Map.of(
                "aviate_km", srv.formatKm(s.aviateCm()),
                "boat_km", srv.formatKm(s.boatCm()),
                "swim_km", srv.formatKm(s.swimCm())
        );
        inv.setItem(13, createSimpleItem(Material.FIREWORK_ROCKET,
                lang.component("gui.items.travel-air-water.name", airVars),
                lang.componentList("gui.items.travel-air-water.lore", airVars)));

        Map<String, String> mountVars = Map.of(
                "mount_km", srv.formatKm(s.mountCm()),
                "horse_km", srv.formatKm(s.horseCm()),
                "minecart_km", srv.formatKm(s.minecartCm()),
                "strider_km", srv.formatKm(s.striderCm()),
                "pig_km", srv.formatKm(s.pigCm()),
                "ghast_km", srv.formatKm(s.ghastCm())
        );
        inv.setItem(15, createSimpleItem(Material.SADDLE,
                lang.component("gui.items.travel-mounts.name", mountVars),
                lang.componentList("gui.items.travel-mounts.lore", mountVars)));

        Map<String, String> farmVars = Map.of(
                "animals_bred", srv.formatNumber(s.animalsBred()),
                "animals_tamed", srv.formatNumber(s.animalsTamed()),
                "fish_caught", srv.formatNumber(s.fishCaught()),
                "potted_plants", srv.formatNumber(s.pottedPlants())
        );
        inv.setItem(29, createSimpleItem(Material.WHEAT,
                lang.component("gui.items.travel-farming.name", farmVars),
                lang.componentList("gui.items.travel-farming.lore", farmVars)));

        Map<String, String> vilVars = Map.of(
                "villager_trades", srv.formatNumber(s.villagerTrades()),
                "villager_gifts", srv.formatNumber(s.villagerGifts()),
                "bell_rings", srv.formatNumber(s.bellRings())
        );
        inv.setItem(31, createSimpleItem(Material.BELL,
                lang.component("gui.items.travel-villagers.name", vilVars),
                lang.componentList("gui.items.travel-villagers.lore", vilVars)));

        Map<String, String> lifeVars = Map.of(
                "sleep_in_bed", srv.formatNumber(s.sleepInBed()),
                "items_dropped", srv.formatNumber(s.itemsDropped()),
                "items_picked_up", srv.formatNumber(s.itemsPickedUp())
        );
        inv.setItem(33, createSimpleItem(Material.RED_BED,
                lang.component("gui.items.travel-lifestyle.name", lifeVars),
                lang.componentList("gui.items.travel-lifestyle.lore", lifeVars)));
    }
    private void renderAdvancementsTab(Inventory inv, PlayerStatsSnapshot s, StatsGuiHolder holder) {
        LocaleManager lang = plugin.getLocaleManager();
        String selectedCat = holder.getSelectedAdvancementCategory();

        if (selectedCat == null) {
            Map<String, String> sumVars = Map.of(
                    "done", String.valueOf(s.advancementsDone()),
                    "total", String.valueOf(s.advancementsTotal()),
                    "percent", String.format(Locale.US, "%.1f", s.advancementsPercent()),
                    "progress_bar", buildProgressBar(s.advancementsPercent())
            );
            inv.setItem(13, createSimpleItem(Material.NETHER_STAR,
                    lang.component("gui.items.advancements-summary.name", sumVars),
                    lang.componentList("gui.items.advancements-summary.lore", sumVars)));

            Map<String, Material> tabIcons = Map.of(
                    "story", Material.GRASS_BLOCK,
                    "nether", Material.NETHERRACK,
                    "end", Material.END_STONE,
                    "adventure", Material.SPYGLASS,
                    "husbandry", Material.WHEAT
            );

            int idx = 0;
            for (Map.Entry<String, AdvancementCategoryProgress> entry : s.advancementCategories().entrySet()) {
                if (idx >= ADV_CATEGORY_SLOTS.length) break;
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
                inv.setItem(ADV_CATEGORY_SLOTS[idx++], createSimpleItem(icon,
                        lang.component("gui.items.advancements-category.name", catVars),
                        lang.componentList("gui.items.advancements-category.lore", catVars)));
            }
            return;
        }

        List<AdvancementEntry> entries = s.advancementsByCategory().getOrDefault(selectedCat, List.of());
        int pageSize = ADV_LIST_SLOTS.length;
        int maxPage = Math.max(1, (int) Math.ceil(entries.size() / (double) pageSize));
        int page = Math.min(holder.getAdvancementPage(), maxPage - 1);
        holder.setAdvancementPage(page);

        int start = page * pageSize;
        for (int i = 0; i < pageSize && (start + i) < entries.size(); i++) {
            AdvancementEntry adv = entries.get(start + i);
            String baseKey = adv.done() ? "gui.items.advancement-entry-done" : "gui.items.advancement-entry-open";

            Component prefix = adv.done()
                    ? Component.text("✔ ", net.kyori.adventure.text.format.NamedTextColor.GREEN)
                    : Component.text("✘ ", net.kyori.adventure.text.format.NamedTextColor.RED);
            Component itemName = prefix.append(adv.titleComponent()
                            .colorIfAbsent(adv.done()
                                    ? net.kyori.adventure.text.format.NamedTextColor.GREEN
                                    : net.kyori.adventure.text.format.NamedTextColor.RED))
                    .decorationIfAbsent(net.kyori.adventure.text.format.TextDecoration.ITALIC, net.kyori.adventure.text.format.TextDecoration.State.FALSE);

            List<Component> lore = new ArrayList<>();
            lore.add(adv.descriptionComponent()
                    .colorIfAbsent(net.kyori.adventure.text.format.NamedTextColor.GRAY)
                    .decorationIfAbsent(net.kyori.adventure.text.format.TextDecoration.ITALIC, net.kyori.adventure.text.format.TextDecoration.State.FALSE));
            lore.add(Component.empty());

            List<Component> statusLines = lang.componentList(baseKey + ".lore", Map.of(
                    "description", "",
                    "completed_at", adv.completedAt()
            ));
            for (int j = 2; j < statusLines.size(); j++) {
                lore.add(statusLines.get(j));
            }

            ItemStack item = createSimpleItem(
                    adv.done() ? adv.icon() : Material.GRAY_DYE,
                    itemName,
                    lore
            );
            if (adv.done()) {
                ItemMeta meta = item.getItemMeta();
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                item.setItemMeta(meta);
            }
            inv.setItem(ADV_LIST_SLOTS[i], item);
        }

        inv.setItem(40, createSimpleItem(Material.DARK_OAK_DOOR,
                lang.component("gui.items.advancements-back.name", Map.of()), List.of()));

        if (page > 0) {
            inv.setItem(38, createSimpleItem(Material.ARROW,
                    lang.component("gui.items.advancements-page-prev.name",
                            Map.of("page", String.valueOf(page), "max_page", String.valueOf(maxPage))),
                    List.of()));
        }
        if (page + 1 < maxPage) {
            inv.setItem(42, createSimpleItem(Material.ARROW,
                    lang.component("gui.items.advancements-page-next.name",
                            Map.of("page", String.valueOf(page + 2), "max_page", String.valueOf(maxPage))),
                    List.of()));
        }
    }

    private void renderTopTab(Inventory inv, StatsGuiHolder holder) {
        LocaleManager lang = plugin.getLocaleManager();
        StatsService srv = plugin.getStatsService();
        String category = holder.getCurrentTopCategory();

        String catDisplay = lang.raw("gui.top-categories." + category, category);
        Map<String, String> switchVars = Map.of(
                "current_category", catDisplay,
                "index", String.valueOf(holder.getTopCategoryIndex() + 1),
                "total", String.valueOf(StatsGuiHolder.TOP_CATEGORIES.size())
        );
        inv.setItem(13, createSimpleItem(Material.COMPARATOR,
                lang.component("gui.items.top-category-switch.name", switchVars),
                lang.componentList("gui.items.top-category-switch.lore", switchVars)));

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
            inv.setItem(topSlots[i], createPlayerHead(entry.uuid(),
                    lang.component("gui.items.top-entry.name", entryVars),
                    lang.componentList("gui.items.top-entry.lore", entryVars)));
        }
    }

    private List<Component> wrapLore(List<Component> rawLore) {
        return new ArrayList<>(rawLore);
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
            if (lore != null && !lore.isEmpty()) meta.lore(lore);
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
            String playerName = op.getName() != null ? op.getName() : "";

            com.destroystokyo.paper.profile.PlayerProfile profile = Bukkit.createProfile(uuid, playerName);
            ru.mcrealworld.stats.service.SkinsRestorerMySqlService.SkinTexture tex =
                    plugin.getSkinsService().getOrLoadAsync(uuid, playerName);
            if (tex != null) {
                plugin.getSkinsService().applyToProfile(profile, tex);
            }
            meta.setPlayerProfile(profile);

            meta.displayName(name);
            if (lore != null && !lore.isEmpty()) meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            head.setItemMeta(meta);
        }
        head.setData(io.papermc.paper.datacomponent.DataComponentTypes.TOOLTIP_DISPLAY,
                io.papermc.paper.datacomponent.item.TooltipDisplay.tooltipDisplay()
                        .addHiddenComponents(io.papermc.paper.datacomponent.DataComponentTypes.PROFILE)
                        .build());
        return head;
    }
}
