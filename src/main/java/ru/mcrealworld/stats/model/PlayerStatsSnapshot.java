package ru.mcrealworld.stats.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public record PlayerStatsSnapshot(
        UUID uuid,
        String name,
        long firstPlayedMillis,
        long daysSinceFirstJoin,
        long playTimeTicks,
        int uniqueActiveDays,
        double activityScore,

        // Бой
        long deaths,
        long playerKills,
        long killedByPlayer,
        long totalMobKills,
        long zombiesKilled,
        long skeletonsKilled,
        long creepersKilled,
        long endermenKilled,
        long witherSkeletonsKilled,
        long enderDragonsKilled,
        long withersKilled,
        long wardensKilled,
        long damageDealt,
        long damageTaken,
        long damageBlockedByShield,

        // Добыча и строительство
        long totalBlocksMined,
        long ancientDebrisMined,
        long diamondOreMined,
        long emeraldOreMined,
        long goldOreMined,
        long ironOreMined,
        long coalOreMined,
        long copperOreMined,
        long totalBlocksPlaced,
        long itemsCrafted,
        long itemsUsed,
        long itemsBroken,
        long itemsEnchanted,

        // Путешествия и мир
        long walkCm,
        long aviateCm,
        long boatCm,
        long mountCm,
        long swimCm,
        long jumps,
        long fishCaught,
        long villagerTrades,
        long animalsBred,
        long sleepInBed,

        // Достижения (динамически из реестра сервера)
        int advancementsDone,
        int advancementsTotal,
        double advancementsPercent,
        Map<String, AdvancementCategoryProgress> advancementCategories
) {
    public record AdvancementCategoryProgress(int done, int total) {
        public double percent() {
            if (total <= 0) return 0.0;
            return Math.min(100.0, (done * 100.0) / total);
        }
    }

    public record LeaderboardEntry(
            UUID uuid,
            String name,
            long rawValue,
            String formattedValue,
            long daysSinceFirstJoin
    ) {}

    public long playTimeSeconds() {
        return playTimeTicks / 20L;
    }

    public double kdRatio() {
        if (killedByPlayer <= 0) {
            return playerKills;
        }
        return (double) playerKills / (double) killedByPlayer;
    }

    public static PlayerStatsSnapshot empty(UUID uuid, String name, long firstPlayedMillis, long daysSinceFirstJoin, int advancementsTotal) {
        return new PlayerStatsSnapshot(
                uuid, name, firstPlayedMillis, daysSinceFirstJoin,
                0L, 0, 0.0,
                0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
                0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
                0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
                0, advancementsTotal, 0.0, new LinkedHashMap<>()
        );
    }
}

