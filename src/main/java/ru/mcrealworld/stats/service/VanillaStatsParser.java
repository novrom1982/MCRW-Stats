package ru.mcrealworld.stats.service;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.advancement.Advancement;
import org.bukkit.configuration.file.FileConfiguration;
import ru.mcrealworld.stats.MCRWStatsPlugin;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot.AdvancementCategoryProgress;

import java.io.File;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class VanillaStatsParser {

    private final MCRWStatsPlugin plugin;
    private final Set<String> validAdvancements = new HashSet<>();
    private final Map<String, Set<String>> categoryAdvancements = new LinkedHashMap<>();

    public VanillaStatsParser(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
        refreshAdvancementRegistry();
    }

    public void refreshAdvancementRegistry() {
        validAdvancements.clear();
        categoryAdvancements.clear();

        List<String> defaultTabs = List.of("story", "nether", "end", "adventure", "husbandry");
        for (String tab : defaultTabs) {
            categoryAdvancements.put(tab, new HashSet<>());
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
                categoryAdvancements.computeIfAbsent(category, k -> new HashSet<>()).add(key);
            }
        }
    }

    public int getTotalTrackedAdvancements() {
        return validAdvancements.size();
    }

    public File getStatsFile(UUID uuid) {
        String worldName = plugin.getConfig().getString("main-world", "world");
        return new File(Bukkit.getWorldContainer(), worldName + "/stats/" + uuid + ".json");
    }

    public File getAdvancementsFile(UUID uuid) {
        String worldName = plugin.getConfig().getString("main-world", "world");
        return new File(Bukkit.getWorldContainer(), worldName + "/advancements/" + uuid + ".json");
    }

    public File getPlayerDataFile(UUID uuid) {
        String worldName = plugin.getConfig().getString("main-world", "world");
        return new File(Bukkit.getWorldContainer(), worldName + "/playerdata/" + uuid + ".dat");
    }

    public boolean hasAccountFiles(UUID uuid) {
        return getStatsFile(uuid).exists() || getPlayerDataFile(uuid).exists();
    }

    public PlayerStatsSnapshot parse(UUID uuid, String playerName, long firstPlayedMillis, int uniqueActiveDays) {
        long now = System.currentTimeMillis();
        long daysSinceJoin = firstPlayedMillis > 0 ? Math.max(0L, (now - firstPlayedMillis) / 86_400_000L) : 0L;

        JsonObject statsRoot = readJsonObject(getStatsFile(uuid));
        JsonObject statsMap = statsRoot != null && statsRoot.has("stats") && statsRoot.get("stats").isJsonObject()
                ? statsRoot.getAsJsonObject("stats")
                : new JsonObject();

        JsonObject custom = getSection(statsMap, "minecraft:custom");
        JsonObject killed = getSection(statsMap, "minecraft:killed");
        JsonObject killedBy = getSection(statsMap, "minecraft:killed_by");
        JsonObject mined = getSection(statsMap, "minecraft:mined");
        JsonObject crafted = getSection(statsMap, "minecraft:crafted");
        JsonObject used = getSection(statsMap, "minecraft:used");
        JsonObject broken = getSection(statsMap, "minecraft:broken");

        long playTimeTicks = getLong(custom, "minecraft:play_time");
        if (playTimeTicks == 0L) {
            playTimeTicks = getLong(custom, "minecraft:play_one_minute");
        }

        long deaths = getLong(custom, "minecraft:deaths");
        long playerKills = getLong(custom, "minecraft:player_kills");
        long killedByPlayer = getLong(killedBy, "minecraft:player");
        long totalMobKills = sumAllValues(killed);

        long zombies = getLong(killed, "minecraft:zombie")
                + getLong(killed, "minecraft:zombie_villager")
                + getLong(killed, "minecraft:husk")
                + getLong(killed, "minecraft:drowned");
        long skeletons = getLong(killed, "minecraft:skeleton")
                + getLong(killed, "minecraft:stray")
                + getLong(killed, "minecraft:bogged")
                + getLong(killed, "minecraft:parched");
        long creepers = getLong(killed, "minecraft:creeper");
        long endermen = getLong(killed, "minecraft:enderman");
        long witherSkeletons = getLong(killed, "minecraft:wither_skeleton");
        long enderDragons = getLong(killed, "minecraft:ender_dragon");
        long withers = getLong(killed, "minecraft:wither");
        long wardens = getLong(killed, "minecraft:warden");

        long damageDealt = getLong(custom, "minecraft:damage_dealt") / 20L;
        long damageTaken = getLong(custom, "minecraft:damage_taken") / 20L;
        long damageBlocked = getLong(custom, "minecraft:damage_blocked_by_shield") / 20L;

        long totalMined = sumAllValues(mined);
        long ancientDebris = getLong(mined, "minecraft:ancient_debris");
        long diamondOre = getLong(mined, "minecraft:diamond_ore") + getLong(mined, "minecraft:deepslate_diamond_ore");
        long emeraldOre = getLong(mined, "minecraft:emerald_ore") + getLong(mined, "minecraft:deepslate_emerald_ore");
        long goldOre = getLong(mined, "minecraft:gold_ore")
                + getLong(mined, "minecraft:deepslate_gold_ore")
                + getLong(mined, "minecraft:nether_gold_ore");
        long ironOre = getLong(mined, "minecraft:iron_ore") + getLong(mined, "minecraft:deepslate_iron_ore");
        long coalOre = getLong(mined, "minecraft:coal_ore") + getLong(mined, "minecraft:deepslate_coal_ore");
        long copperOre = getLong(mined, "minecraft:copper_ore") + getLong(mined, "minecraft:deepslate_copper_ore");

        long totalPlaced = sumBlockPlacements(used);
        long itemsCrafted = sumAllValues(crafted);
        long itemsUsed = sumAllValues(used);
        long itemsBroken = sumAllValues(broken);
        long itemsEnchanted = getLong(custom, "minecraft:enchant_item");

        long walkCm = getLong(custom, "minecraft:walk_one_cm")
                + getLong(custom, "minecraft:sprint_one_cm")
                + getLong(custom, "minecraft:crouch_one_cm");
        long aviateCm = getLong(custom, "minecraft:aviate_one_cm");
        long boatCm = getLong(custom, "minecraft:boat_one_cm");
        long mountCm = getLong(custom, "minecraft:horse_one_cm")
                + getLong(custom, "minecraft:pig_one_cm")
                + getLong(custom, "minecraft:strider_one_cm")
                + getLong(custom, "minecraft:minecart_one_cm")
                + getLong(custom, "minecraft:happy_ghast_one_cm");
        long swimCm = getLong(custom, "minecraft:swim_one_cm")
                + getLong(custom, "minecraft:walk_on_water_one_cm")
                + getLong(custom, "minecraft:walk_under_water_one_cm");

        long jumps = getLong(custom, "minecraft:jump");
        long fishCaught = getLong(custom, "minecraft:fish_caught");
        long villagerTrades = getLong(custom, "minecraft:traded_with_villager");
        long animalsBred = getLong(custom, "minecraft:animals_bred");
        long sleepInBed = getLong(custom, "minecraft:sleep_in_bed");
        Set<String> completedAdvancements = parseCompletedAdvancements(getAdvancementsFile(uuid));
        int advDone = 0;
        for (String key : validAdvancements) {
            if (completedAdvancements.contains(key)) {
                advDone++;
            }
        }
        int advTotal = validAdvancements.size();
        double advPercent = advTotal > 0 ? Math.min(100.0, (advDone * 100.0) / advTotal) : 0.0;

        Map<String, AdvancementCategoryProgress> catProgress = new LinkedHashMap<>();
        for (Map.Entry<String, Set<String>> entry : categoryAdvancements.entrySet()) {
            Set<String> keys = entry.getValue();
            if (keys.isEmpty()) continue;
            int catDone = 0;
            for (String k : keys) {
                if (completedAdvancements.contains(k)) {
                    catDone++;
                }
            }
            catProgress.put(entry.getKey(), new AdvancementCategoryProgress(catDone, keys.size()));
        }

        double activityScore = calculateActivityScore(daysSinceJoin, playTimeTicks / 20L, uniqueActiveDays, advPercent);

        return new PlayerStatsSnapshot(
                uuid, playerName, firstPlayedMillis, daysSinceJoin, playTimeTicks, uniqueActiveDays, activityScore,
                deaths, playerKills, killedByPlayer, totalMobKills,
                zombies, skeletons, creepers, endermen, witherSkeletons, enderDragons, withers, wardens,
                damageDealt, damageTaken, damageBlocked,
                totalMined, ancientDebris, diamondOre, emeraldOre, goldOre, ironOre, coalOre, copperOre,
                totalPlaced, itemsCrafted, itemsUsed, itemsBroken, itemsEnchanted,
                walkCm, aviateCm, boatCm, mountCm, swimCm,
                jumps, fishCaught, villagerTrades, animalsBred, sleepInBed,
                advDone, advTotal, advPercent, catProgress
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

        double sJoin = Math.min(1.0, daysSinceJoin / tJoin) * wJoin;
        double sPlay = Math.min(1.0, playHours / tPlay) * wPlay;
        double sDays = Math.min(1.0, uniqueActiveDays / tDays) * wDays;
        double sAdv = Math.min(1.0, advPercent / 100.0) * wAdv;

        double total = sJoin + sPlay + sDays + sAdv;
        return Math.round(Math.min(100.0, Math.max(0.0, total)) * 10.0) / 10.0;
    }

    private Set<String> parseCompletedAdvancements(File file) {
        Set<String> completed = new HashSet<>();
        JsonObject root = readJsonObject(file);
        if (root == null) return completed;

        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            String key = entry.getKey();
            if ("DataVersion".equals(key) || key.startsWith("minecraft:recipes/")) {
                continue;
            }
            if (!entry.getValue().isJsonObject()) continue;

            JsonObject obj = entry.getValue().getAsJsonObject();
            if (obj.has("done") && obj.get("done").isJsonPrimitive() && obj.get("done").getAsBoolean()) {
                completed.add(key);
            }
        }
        return completed;
    }

    private JsonObject readJsonObject(File file) {
        if (file == null || !file.exists() || !file.isFile()) {
            return null;
        }
        try (FileReader reader = new FileReader(file, StandardCharsets.UTF_8)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            return parsed != null && parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (Exception e) {
            plugin.getLogger().warning("Не удалось прочитать JSON файл " + file.getName() + ": " + e.getMessage());
            return null;
        }
    }

    private JsonObject getSection(JsonObject parent, String key) {
        if (parent.has(key) && parent.get(key).isJsonObject()) {
            return parent.getAsJsonObject(key);
        }
        return new JsonObject();
    }

    private long getLong(JsonObject obj, String key) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
            try {
                return obj.get(key).getAsLong();
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }
        return 0L;
    }

    private long sumAllValues(JsonObject obj) {
        long sum = 0L;
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            if (entry.getValue().isJsonPrimitive()) {
                try {
                    sum += entry.getValue().getAsLong();
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return sum;
    }

    private long sumBlockPlacements(JsonObject usedSection) {
        long sum = 0L;
        for (Map.Entry<String, JsonElement> entry : usedSection.entrySet()) {
            NamespacedKey nk = NamespacedKey.fromString(entry.getKey());
            if (nk != null) {
                Material mat = Registry.MATERIAL.get(nk);
                if (mat != null && mat.isBlock() && entry.getValue().isJsonPrimitive()) {
                    try {
                        sum += entry.getValue().getAsLong();
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return sum;
    }
}
