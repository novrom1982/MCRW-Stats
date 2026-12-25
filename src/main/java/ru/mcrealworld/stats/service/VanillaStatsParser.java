package ru.mcrealworld.stats.service;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.papermc.paper.advancement.AdvancementDisplay;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import ru.mcrealworld.stats.MCRWStatsPlugin;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot.AdvancementCategoryProgress;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot.AdvancementEntry;
import net.kyori.adventure.text.Component;

import java.io.File;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class VanillaStatsParser {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final MCRWStatsPlugin plugin;
    private final Set<String> validAdvancements = new HashSet<>();
    private final Map<String, List<Advancement>> categoryAdvancements = new LinkedHashMap<>();

    public VanillaStatsParser(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
        refreshAdvancementRegistry();
    }

    public void refreshAdvancementRegistry() {
        validAdvancements.clear();
        categoryAdvancements.clear();

        for (String tab : List.of("story", "nether", "end", "adventure", "husbandry")) {
            categoryAdvancements.put(tab, new ArrayList<>());
        }

        Iterator<Advancement> iterator = Bukkit.advancementIterator();
        while (iterator.hasNext()) {
            Advancement adv = iterator.next();
            String key = adv.getKey().toString();
            if (key.startsWith("minecraft:recipes/") || adv.getDisplay() == null) {
                continue;
            }
            validAdvancements.add(key);

            String path = adv.getKey().getKey();
            int slashIndex = path.indexOf('/');
            if (slashIndex > 0) {
                String category = path.substring(0, slashIndex);
                categoryAdvancements.computeIfAbsent(category, k -> new ArrayList<>()).add(adv);
            }
        }
    }

    public int getTotalTrackedAdvancements() {
        return validAdvancements.size();
    }

    public File resolveMainWorldFolder() {
        String worldName = plugin.getConfig().getString("main-world", "world");
        return new File(Bukkit.getWorldContainer(), worldName);
    }

    public File getStatsFile(UUID uuid) {
        File worldFolder = resolveMainWorldFolder();
        File modern = new File(worldFolder, "players/stats/" + uuid + ".json");
        if (modern.exists()) return modern;
        File legacy = new File(worldFolder, "stats/" + uuid + ".json");
        return legacy.exists() ? legacy : modern;
    }

    public File getAdvancementsFile(UUID uuid) {
        File worldFolder = resolveMainWorldFolder();
        File modern = new File(worldFolder, "players/advancements/" + uuid + ".json");
        if (modern.exists()) return modern;
        File legacy = new File(worldFolder, "advancements/" + uuid + ".json");
        return legacy.exists() ? legacy : modern;
    }

    public File getPlayerDataFile(UUID uuid) {
        File worldFolder = resolveMainWorldFolder();
        File modern = new File(worldFolder, "players/data/" + uuid + ".dat");
        if (modern.exists()) return modern;
        File legacy = new File(worldFolder, "playerdata/" + uuid + ".dat");
        return legacy.exists() ? legacy : modern;
    }

    public boolean hasAccountFiles(UUID uuid) {
        return getStatsFile(uuid).exists()
                || getPlayerDataFile(uuid).exists()
                || getAdvancementsFile(uuid).exists();
    }

    public PlayerStatsSnapshot parse(UUID uuid, String playerName, long firstPlayedMillis, int uniqueActiveDays) {
        long now = System.currentTimeMillis();
        long daysSinceJoin = firstPlayedMillis > 0 ? Math.max(0L, (now - firstPlayedMillis) / 86_400_000L) : 0L;
        OfflinePlayer op = Bukkit.getOfflinePlayer(uuid);

        long playTimeTicks = safeStat(op, Statistic.PLAY_ONE_MINUTE);
        long deaths = safeStat(op, Statistic.DEATHS);
        long timeSinceDeath = safeStat(op, Statistic.TIME_SINCE_DEATH);
        long timeSinceRest = safeStat(op, Statistic.TIME_SINCE_REST);
        long itemsEnchanted = safeStat(op, Statistic.ITEM_ENCHANTED);
        long noteblocksPlayed = safeStat(op, Statistic.NOTEBLOCK_PLAYED);

        // Бой
        long playerKills = safeStat(op, Statistic.PLAYER_KILLS);
        long killedByPlayer = safeEntityStat(op, Statistic.ENTITY_KILLED_BY, EntityType.PLAYER);

        long totalMobKills = 0L;
        for (EntityType type : EntityType.values()) {
            if (type.isAlive() && type != EntityType.PLAYER) {
                totalMobKills += safeEntityStat(op, Statistic.KILL_ENTITY, type);
            }
        }

        long zombies = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.ZOMBIE)
                + safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.ZOMBIE_VILLAGER)
                + safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.HUSK)
                + safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.DROWNED);
        long skeletons = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.SKELETON)
                + safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.STRAY)
                + safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.BOGGED)
                + safeEntityStatByKey(op, Statistic.KILL_ENTITY, "parched");
        long creepers = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.CREEPER);
        long spiders = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.SPIDER)
                + safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.CAVE_SPIDER);
        long witches = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.WITCH);
        long phantoms = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.PHANTOM);

        long endermen = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.ENDERMAN);
        long shulkers = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.SHULKER);
        long witherSkeletons = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.WITHER_SKELETON);
        long blazes = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.BLAZE);
        long ghasts = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.GHAST);
        long piglins = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.PIGLIN)
                + safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.PIGLIN_BRUTE)
                + safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.ZOMBIFIED_PIGLIN);

        long enderDragons = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.ENDER_DRAGON);
        long withers = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.WITHER);
        long wardens = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.WARDEN);
        long elderGuardians = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.ELDER_GUARDIAN);
        long ravagers = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.RAVAGER);

        long damageDealt = safeStat(op, Statistic.DAMAGE_DEALT) / 20L;
        long damageTaken = safeStat(op, Statistic.DAMAGE_TAKEN) / 20L;
        long damageBlocked = safeStat(op, Statistic.DAMAGE_BLOCKED_BY_SHIELD) / 20L;

        long raidsTriggered = safeStat(op, Statistic.RAID_TRIGGER);
        long raidsWon = safeStat(op, Statistic.RAID_WIN);
        long pillagers = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.PILLAGER);
        long vindicators = safeEntityStat(op, Statistic.KILL_ENTITY, EntityType.VINDICATOR);
        // Добыча и строительство
        long totalMined = 0L;
        long totalPlaced = 0L;
        long itemsCrafted = 0L;
        long itemsUsed = 0L;
        long itemsBroken = 0L;
        long logsMined = 0L;
        long pickaxesBroken = 0L;
        long shovelsBroken = 0L;
        long axesBroken = 0L;

        for (Material mat : Material.values()) {
            if (mat.isLegacy()) continue;
            String mName = mat.name();

            if (mat.isBlock()) {
                long minedCount = safeMatStat(op, Statistic.MINE_BLOCK, mat);
                totalMined += minedCount;
                if (mName.endsWith("_LOG") || mName.endsWith("_STEM")) {
                    logsMined += minedCount;
                }
                long usedBlock = safeMatStat(op, Statistic.USE_ITEM, mat);
                totalPlaced += usedBlock;
                itemsUsed += usedBlock;
            } else if (mat.isItem()) {
                itemsUsed += safeMatStat(op, Statistic.USE_ITEM, mat);
            }

            if (mat.isItem()) {
                itemsCrafted += safeMatStat(op, Statistic.CRAFT_ITEM, mat);
                long brokenCount = safeMatStat(op, Statistic.BREAK_ITEM, mat);
                itemsBroken += brokenCount;
                if (mName.endsWith("_PICKAXE")) pickaxesBroken += brokenCount;
                else if (mName.endsWith("_SHOVEL")) shovelsBroken += brokenCount;
                else if (mName.endsWith("_AXE")) axesBroken += brokenCount;
            }
        }

        long ancientDebris = safeMatStat(op, Statistic.MINE_BLOCK, Material.ANCIENT_DEBRIS);
        long diamondOre = safeMatStat(op, Statistic.MINE_BLOCK, Material.DIAMOND_ORE)
                + safeMatStat(op, Statistic.MINE_BLOCK, Material.DEEPSLATE_DIAMOND_ORE);
        long emeraldOre = safeMatStat(op, Statistic.MINE_BLOCK, Material.EMERALD_ORE)
                + safeMatStat(op, Statistic.MINE_BLOCK, Material.DEEPSLATE_EMERALD_ORE);
        long goldOre = safeMatStat(op, Statistic.MINE_BLOCK, Material.GOLD_ORE)
                + safeMatStat(op, Statistic.MINE_BLOCK, Material.DEEPSLATE_GOLD_ORE)
                + safeMatStat(op, Statistic.MINE_BLOCK, Material.NETHER_GOLD_ORE);
        long ironOre = safeMatStat(op, Statistic.MINE_BLOCK, Material.IRON_ORE)
                + safeMatStat(op, Statistic.MINE_BLOCK, Material.DEEPSLATE_IRON_ORE);
        long copperOre = safeMatStat(op, Statistic.MINE_BLOCK, Material.COPPER_ORE)
                + safeMatStat(op, Statistic.MINE_BLOCK, Material.DEEPSLATE_COPPER_ORE);
        long coalOre = safeMatStat(op, Statistic.MINE_BLOCK, Material.COAL_ORE)
                + safeMatStat(op, Statistic.MINE_BLOCK, Material.DEEPSLATE_COAL_ORE);
        long redstoneOre = safeMatStat(op, Statistic.MINE_BLOCK, Material.REDSTONE_ORE)
                + safeMatStat(op, Statistic.MINE_BLOCK, Material.DEEPSLATE_REDSTONE_ORE);
        long lapisOre = safeMatStat(op, Statistic.MINE_BLOCK, Material.LAPIS_ORE)
                + safeMatStat(op, Statistic.MINE_BLOCK, Material.DEEPSLATE_LAPIS_ORE);
        long quartzOre = safeMatStat(op, Statistic.MINE_BLOCK, Material.NETHER_QUARTZ_ORE);
        long stoneMined = safeMatStat(op, Statistic.MINE_BLOCK, Material.STONE)
                + safeMatStat(op, Statistic.MINE_BLOCK, Material.COBBLESTONE);
        long deepslateMined = safeMatStat(op, Statistic.MINE_BLOCK, Material.DEEPSLATE)
                + safeMatStat(op, Statistic.MINE_BLOCK, Material.COBBLED_DEEPSLATE);

        long anvilUsed = safeStatByName(op, "INTERACT_WITH_ANVIL") + safeStatByName(op, "ANVIL_USED");
        long furnaceUsed = safeStat(op, Statistic.FURNACE_INTERACTION)
                + safeStatByName(op, "INTERACT_WITH_BLAST_FURNACE")
                + safeStatByName(op, "INTERACT_WITH_SMOKER");
        long chestsOpened = safeStat(op, Statistic.CHEST_OPENED);
        long barrelsOpened = safeStat(op, Statistic.OPEN_BARREL);
        long shulkersOpened = safeStat(op, Statistic.SHULKER_BOX_OPENED);
        long enderChestsOpened = safeStat(op, Statistic.ENDERCHEST_OPENED);
        long brewingUsed = safeStat(op, Statistic.BREWINGSTAND_INTERACTION);
        long beaconsUsed = safeStat(op, Statistic.BEACON_INTERACTION);

        // Путешествия и мир
        long walkCm = safeStat(op, Statistic.WALK_ONE_CM);
        long sprintCm = safeStat(op, Statistic.SPRINT_ONE_CM);
        long crouchCm = safeStat(op, Statistic.CROUCH_ONE_CM);
        long climbCm = safeStat(op, Statistic.CLIMB_ONE_CM);
        long aviateCm = safeStat(op, Statistic.AVIATE_ONE_CM);
        long boatCm = safeStat(op, Statistic.BOAT_ONE_CM);
        long swimCm = safeStat(op, Statistic.SWIM_ONE_CM)
                + safeStat(op, Statistic.WALK_ON_WATER_ONE_CM)
                + safeStat(op, Statistic.WALK_UNDER_WATER_ONE_CM);
        long horseCm = safeStat(op, Statistic.HORSE_ONE_CM);
        long minecartCm = safeStat(op, Statistic.MINECART_ONE_CM);
        long striderCm = safeStat(op, Statistic.STRIDER_ONE_CM);
        long pigCm = safeStat(op, Statistic.PIG_ONE_CM);
        long ghastCm = safeStatByName(op, "HAPPY_GHAST_ONE_CM");
        long mountCm = horseCm + minecartCm + striderCm + pigCm + ghastCm;

        long jumps = safeStat(op, Statistic.JUMP);
        long fishCaught = safeStat(op, Statistic.FISH_CAUGHT);
        long villagerTrades = safeStat(op, Statistic.TRADED_WITH_VILLAGER);
        long villagerGifts = safeStat(op, Statistic.TALKED_TO_VILLAGER);
        long bellRings = safeStat(op, Statistic.BELL_RING);
        long animalsBred = safeStat(op, Statistic.ANIMALS_BRED);
        long animalsTamed = safeStatByName(op, "ANIMALS_TAME") + safeStatByName(op, "ANIMALS_TAMED");
        long pottedPlants = safeStat(op, Statistic.FLOWER_POTTED);
        long sleepInBed = safeStat(op, Statistic.SLEEP_IN_BED);
        long itemsDropped = safeStat(op, Statistic.DROP_COUNT);

        long itemsPickedUp = 0L;
        for (Material mat : Material.values()) {
            if (!mat.isLegacy() && mat.isItem()) {
                itemsPickedUp += safeMatStat(op, Statistic.PICKUP, mat);
            }
        }
        // Детализация достижений с датами из JSON
        Map<String, String> completionDates = readAdvancementDates(uuid);
        Player online = Bukkit.getPlayer(uuid);

        int advDone = 0;
        Map<String, AdvancementCategoryProgress> catProgress = new LinkedHashMap<>();
        Map<String, List<AdvancementEntry>> advByCat = new LinkedHashMap<>();

        for (Map.Entry<String, List<Advancement>> entry : categoryAdvancements.entrySet()) {
            String catKey = entry.getKey();
            List<Advancement> list = entry.getValue();
            if (list.isEmpty()) continue;

            int catDone = 0;
            List<AdvancementEntry> entries = new ArrayList<>(list.size());

            for (Advancement adv : list) {
                String advKey = adv.getKey().toString();
                boolean isDone = completionDates.containsKey(advKey);
                if (!isDone && online != null) {
                    AdvancementProgress prog = online.getAdvancementProgress(adv);
                    isDone = prog.isDone();
                }

                if (isDone) {
                    catDone++;
                    advDone++;
                }

                AdvancementDisplay display = adv.getDisplay();
                Component titleComp = display != null ? display.title() : Component.text(advKey);
                Component descComp = display != null ? display.description() : Component.empty();
                String sortTitle = display != null ? PLAIN.serialize(display.title()) : advKey;
                Material icon = display != null ? display.icon().getType() : Material.BOOK;
                String dateStr = completionDates.getOrDefault(advKey, "—");

                entries.add(new AdvancementEntry(advKey, titleComp, descComp, sortTitle, icon, isDone, dateStr));
            }

            entries.sort(Comparator.comparing(AdvancementEntry::done).reversed()
                    .thenComparing(AdvancementEntry::sortTitle));

            catProgress.put(catKey, new AdvancementCategoryProgress(catDone, list.size()));
            advByCat.put(catKey, entries);
        }

        int advTotal = validAdvancements.size();
        double advPercent = advTotal > 0 ? Math.min(100.0, (advDone * 100.0) / advTotal) : 0.0;
        double activityScore = calculateActivityScore(daysSinceJoin, playTimeTicks / 20L, uniqueActiveDays, advPercent);

        return new PlayerStatsSnapshot(
                uuid, playerName, firstPlayedMillis, daysSinceJoin, playTimeTicks, uniqueActiveDays, activityScore,
                deaths, timeSinceDeath, timeSinceRest, itemsEnchanted, noteblocksPlayed,
                playerKills, killedByPlayer, totalMobKills,
                zombies, skeletons, creepers, spiders, witches, phantoms,
                endermen, shulkers, witherSkeletons, blazes, ghasts, piglins,
                enderDragons, withers, wardens, elderGuardians, ravagers,
                damageDealt, damageTaken, damageBlocked,
                raidsTriggered, raidsWon, pillagers, vindicators,
                totalMined, ancientDebris, diamondOre, emeraldOre, goldOre, ironOre, copperOre, coalOre,
                redstoneOre, lapisOre, quartzOre, stoneMined, deepslateMined, logsMined,
                totalPlaced, itemsCrafted, anvilUsed, furnaceUsed,
                itemsUsed, itemsBroken, pickaxesBroken, shovelsBroken, axesBroken,
                chestsOpened, barrelsOpened, shulkersOpened, enderChestsOpened, brewingUsed, beaconsUsed,
                walkCm, sprintCm, crouchCm, climbCm, aviateCm, boatCm, swimCm,
                mountCm, horseCm, minecartCm, striderCm, pigCm, ghastCm,
                jumps, fishCaught, villagerTrades, villagerGifts, bellRings,
                animalsBred, animalsTamed, pottedPlants, sleepInBed, itemsDropped, itemsPickedUp,
                advDone, advTotal, advPercent, catProgress, advByCat
        );
    }

    public double calculateActivityScore(long daysSinceJoin, long playTimeSeconds, int uniqueActiveDays, double advPercent) {
        FileConfiguration cfg = plugin.getConfig();
        double wJoin = cfg.getDouble("activity-score.weights.days-since-join", 20.0);
        double wPlay = cfg.getDouble("activity-score.weights.play-time-hours", 35.0);
        double wDays = cfg.getDouble("activity-score.weights.unique-active-days", 30.0);
        double wAdv = cfg.getDouble("activity-score.weights.advancements-percent", 15.0);

        double tJoin = Math.max(1.0, cfg.getDouble("activity-score.targets.days-since-join", 60.0));
        double tPlay = Math.max(1.0, cfg.getDouble("activity-score.targets.play-time-hours", 100.0));
        double tDays = Math.max(1.0, cfg.getDouble("activity-score.targets.unique-active-days", 25.0));

        double playHours = playTimeSeconds / 3600.0;
        double total = Math.min(1.0, daysSinceJoin / tJoin) * wJoin
                + Math.min(1.0, playHours / tPlay) * wPlay
                + Math.min(1.0, uniqueActiveDays / tDays) * wDays
                + Math.min(1.0, advPercent / 100.0) * wAdv;

        return Math.round(Math.min(100.0, Math.max(0.0, total)) * 10.0) / 10.0;
    }

    private Map<String, String> readAdvancementDates(UUID uuid) {
        Map<String, String> result = new HashMap<>();
        File file = getAdvancementsFile(uuid);
        if (!file.exists() || !file.isFile()) return result;

        try (FileReader reader = new FileReader(file, StandardCharsets.UTF_8)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (parsed == null || !parsed.isJsonObject()) return result;

            for (Map.Entry<String, JsonElement> entry : parsed.getAsJsonObject().entrySet()) {
                if (!validAdvancements.contains(entry.getKey()) || !entry.getValue().isJsonObject()) continue;
                JsonObject obj = entry.getValue().getAsJsonObject();
                if (obj.has("done") && obj.get("done").isJsonPrimitive() && obj.get("done").getAsBoolean()) {
                    String latestDate = "—";
                    if (obj.has("criteria") && obj.get("criteria").isJsonObject()) {
                        for (Map.Entry<String, JsonElement> crit : obj.getAsJsonObject("criteria").entrySet()) {
                            if (crit.getValue().isJsonPrimitive()) {
                                String raw = crit.getValue().getAsString();
                                if (raw.length() >= 16) {
                                    latestDate = raw.substring(0, 10) + " " + raw.substring(11, 16);
                                }
                            }
                        }
                    }
                    result.put(entry.getKey(), latestDate);
                }
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    private long safeStat(OfflinePlayer op, Statistic stat) {
        try { return Math.max(0L, op.getStatistic(stat)); } catch (Exception ignored) { return 0L; }
    }

    private long safeStatByName(OfflinePlayer op, String statName) {
        try { return Math.max(0L, op.getStatistic(Statistic.valueOf(statName))); } catch (Exception ignored) { return 0L; }
    }

    private long safeMatStat(OfflinePlayer op, Statistic stat, Material mat) {
        try { return Math.max(0L, op.getStatistic(stat, mat)); } catch (Exception ignored) { return 0L; }
    }

    private long safeEntityStat(OfflinePlayer op, Statistic stat, EntityType type) {
        try { return Math.max(0L, op.getStatistic(stat, type)); } catch (Exception ignored) { return 0L; }
    }

    private long safeEntityStatByKey(OfflinePlayer op, Statistic stat, String entityName) {
        try {
            EntityType type = Registry.ENTITY_TYPE.get(NamespacedKey.minecraft(entityName));
            return type != null ? safeEntityStat(op, stat, type) : 0L;
        } catch (Exception ignored) {
            return 0L;
        }
    }

    public PlayerStatsSnapshot parseFromJsonFallback(UUID uuid, String playerName, long firstPlayedMillis, int uniqueActiveDays, File statsFile) {
        if (Bukkit.getPlayer(uuid) != null) {
            return parse(uuid, playerName, firstPlayedMillis, uniqueActiveDays);
        }

        long now = System.currentTimeMillis();
        long daysSinceJoin = firstPlayedMillis > 0 ? Math.max(0L, (now - firstPlayedMillis) / 86_400_000L) : 0L;

        com.google.gson.JsonObject statsMap = new com.google.gson.JsonObject();
        try (java.io.FileReader reader = new java.io.FileReader(statsFile, java.nio.charset.StandardCharsets.UTF_8)) {
            com.google.gson.JsonElement el = com.google.gson.JsonParser.parseReader(reader);
            if (el != null && el.isJsonObject() && el.getAsJsonObject().has("stats")) {
                statsMap = el.getAsJsonObject().getAsJsonObject("stats");
            }
        } catch (Exception ignored) {
        }

        com.google.gson.JsonObject custom = statsMap.has("minecraft:custom") ? statsMap.getAsJsonObject("minecraft:custom") : new com.google.gson.JsonObject();
        com.google.gson.JsonObject killed = statsMap.has("minecraft:killed") ? statsMap.getAsJsonObject("minecraft:killed") : new com.google.gson.JsonObject();
        com.google.gson.JsonObject mined = statsMap.has("minecraft:mined") ? statsMap.getAsJsonObject("minecraft:mined") : new com.google.gson.JsonObject();
        com.google.gson.JsonObject used = statsMap.has("minecraft:used") ? statsMap.getAsJsonObject("minecraft:used") : new com.google.gson.JsonObject();

        long playTimeTicks = jsonLong(custom, "minecraft:play_time");
        if (playTimeTicks == 0L) playTimeTicks = jsonLong(custom, "minecraft:play_one_minute");

        long playerKills = jsonLong(custom, "minecraft:player_kills");
        long totalMobKills = jsonSum(killed);
        long totalMined = jsonSum(mined);
        long ancientDebris = jsonLong(mined, "minecraft:ancient_debris");
        long diamondOre = jsonLong(mined, "minecraft:diamond_ore") + jsonLong(mined, "minecraft:deepslate_diamond_ore");
        long aviateCm = jsonLong(custom, "minecraft:aviate_one_cm");
        long fishCaught = jsonLong(custom, "minecraft:fish_caught");
        long villagerTrades = jsonLong(custom, "minecraft:traded_with_villager");

        long totalPlaced = 0L;
        for (Map.Entry<String, com.google.gson.JsonElement> e : used.entrySet()) {
            NamespacedKey nk = NamespacedKey.fromString(e.getKey());
            if (nk != null) {
                Material m = Registry.MATERIAL.get(nk);
                if (m != null && m.isBlock() && e.getValue().isJsonPrimitive()) {
                    totalPlaced += e.getValue().getAsLong();
                }
            }
        }

        Map<String, String> completionDates = readAdvancementDates(uuid);
        int advDone = 0;
        for (String key : validAdvancements) {
            if (completionDates.containsKey(key)) advDone++;
        }
        int advTotal = validAdvancements.size();
        double advPercent = advTotal > 0 ? Math.min(100.0, (advDone * 100.0) / advTotal) : 0.0;
        double activityScore = calculateActivityScore(daysSinceJoin, playTimeTicks / 20L, uniqueActiveDays, advPercent);

        return new PlayerStatsSnapshot(
                uuid, playerName, firstPlayedMillis, daysSinceJoin, playTimeTicks, uniqueActiveDays, activityScore,
                0, 0, 0, 0, 0,
                playerKills, 0, totalMobKills,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0,
                totalMined, ancientDebris, diamondOre, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                totalPlaced, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, aviateCm, 0, 0, 0, 0, 0, 0, 0, 0,
                0, fishCaught, villagerTrades, 0, 0, 0, 0, 0, 0, 0, 0,
                advDone, advTotal, advPercent, Map.of(), Map.of()
        );
    }

    private long jsonLong(com.google.gson.JsonObject obj, String key) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsLong() : 0L;
    }

    private long jsonSum(com.google.gson.JsonObject obj) {
        long s = 0L;
        for (Map.Entry<String, com.google.gson.JsonElement> e : obj.entrySet()) {
            if (e.getValue().isJsonPrimitive()) s += e.getValue().getAsLong();
        }
        return s;
    }
}
