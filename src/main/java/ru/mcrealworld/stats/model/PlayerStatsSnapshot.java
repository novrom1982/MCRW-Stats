package ru.mcrealworld.stats.model;

import org.bukkit.Material;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;

public record PlayerStatsSnapshot(
        UUID uuid,
        String name,
        long firstPlayedMillis,
        long daysSinceFirstJoin,
        long playTimeTicks,
        int uniqueActiveDays,
        double activityScore,

        // Выживание и общие
        long deaths,
        long timeSinceDeathTicks,
        long timeSinceRestTicks,
        long itemsEnchanted,
        long noteblocksPlayed,

        // Бой
        long playerKills,
        long killedByPlayer,
        long totalMobKills,
        long zombiesKilled,
        long skeletonsKilled,
        long creepersKilled,
        long spidersKilled,
        long witchesKilled,
        long phantomsKilled,
        long endermenKilled,
        long shulkersKilled,
        long witherSkeletonsKilled,
        long blazesKilled,
        long ghastsKilled,
        long piglinsKilled,
        long enderDragonsKilled,
        long withersKilled,
        long wardensKilled,
        long elderGuardiansKilled,
        long ravagersKilled,
        long damageDealt,
        long damageTaken,
        long damageBlockedByShield,
        long raidsTriggered,
        long raidsWon,
        long pillagersKilled,
        long vindicatorsKilled,

        // Добыча и строительство
        long totalBlocksMined,
        long ancientDebrisMined,
        long diamondOreMined,
        long emeraldOreMined,
        long goldOreMined,
        long ironOreMined,
        long copperOreMined,
        long coalOreMined,
        long redstoneOreMined,
        long lapisOreMined,
        long quartzOreMined,
        long stoneMined,
        long deepslateMined,
        long logsMined,
        long totalBlocksPlaced,
        long itemsCrafted,
        long anvilUsed,
        long furnaceUsed,
        long itemsUsed,
        long itemsBroken,
        long pickaxesBroken,
        long shovelsBroken,
        long axesBroken,
        long chestsOpened,
        long barrelsOpened,
        long shulkersOpened,
        long enderChestsOpened,
        long brewingUsed,
        long beaconsUsed,

        // Путешествия и мир
        long walkCm,
        long sprintCm,
        long crouchCm,
        long climbCm,
        long aviateCm,
        long boatCm,
        long swimCm,
        long mountCm,
        long horseCm,
        long minecartCm,
        long striderCm,
        long pigCm,
        long ghastCm,
        long jumps,
        long fishCaught,
        long villagerTrades,
        long villagerGifts,
        long bellRings,
        long animalsBred,
        long animalsTamed,
        long pottedPlants,
        long sleepInBed,
        long itemsDropped,
        long itemsPickedUp,

        // Достижения
        int advancementsDone,
        int advancementsTotal,
        double advancementsPercent,
        Map<String, AdvancementCategoryProgress> advancementCategories,
        Map<String, List<AdvancementEntry>> advancementsByCategory
) {
    public record AdvancementCategoryProgress(int done, int total) {
        public double percent() {
            if (total <= 0) return 0.0;
            return Math.min(100.0, (done * 100.0) / total);
        }
    }

    public record AdvancementEntry(
            String key,
            Component titleComponent,
            Component descriptionComponent,
            String sortTitle,
            Material icon,
            boolean done,
            String completedAt
    ) {}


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
}
