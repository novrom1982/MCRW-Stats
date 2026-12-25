package ru.mcrealworld.stats.api;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import ru.mcrealworld.stats.MCRWStatsPlugin;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot;

import java.util.Optional;
import java.util.UUID;

/**
 * Публичный API плагина MCRW-Stats для интеграции с MCRW-Bank и другими модулями проекта.
 */
public final class MCRWStatsAPI {

    private MCRWStatsAPI() {}

    private static MCRWStatsPlugin plugin() {
        MCRWStatsPlugin instance = MCRWStatsPlugin.getInstance();
        if (instance == null) {
            throw new IllegalStateException("MCRW-Stats is not loaded yet!");
        }
        return instance;
    }

    /**
     * Проверяет, существует ли живой профиль игрока (не удалённый за неактивность).
     */
    public static boolean hasValidProfile(UUID uuid) {
        if (Bukkit.getPlayer(uuid) != null) return true;
        return plugin().getStatsParser().hasAccountFiles(uuid);
    }

    /**
     * Полный актуальный снимок статистики игрока (с учётом онлайн-сессии).
     */
    public static Optional<PlayerStatsSnapshot> getPlayerStats(UUID uuid) {
        return plugin().getStatsService().loadSnapshot(uuid);
    }

    /**
     * Timestamp первого входа на сервер (в миллисекундах) или 0, если игрок не найден.
     */
    public static long getFirstPlayedMillis(UUID uuid) {
        if (!hasValidProfile(uuid)) return 0L;
        OfflinePlayer op = Bukkit.getOfflinePlayer(uuid);
        return op.getFirstPlayed();
    }

    /**
     * Количество полных календарных дней с момента первого входа на сервер.
     */
    public static long getDaysSinceFirstJoin(UUID uuid) {
        long first = getFirstPlayedMillis(uuid);
        if (first <= 0L) return 0L;
        return Math.max(0L, (System.currentTimeMillis() - first) / 86_400_000L);
    }

    /**
     * Общее время в игре в секундах.
     */
    public static long getTotalPlayTimeSeconds(UUID uuid) {
        return getPlayerStats(uuid).map(PlayerStatsSnapshot::playTimeSeconds).orElse(0L);
    }

    /**
     * Количество уникальных календарных дней, в которые игрок заходил на сервер.
     */
    public static int getUniqueActiveDays(UUID uuid) {
        if (!hasValidProfile(uuid)) return 0;
        return plugin().getDatabaseManager().countActiveDays(uuid);
    }

    /**
     * Процент выполненных ванильных достижений (0.0 - 100.0).
     */
    public static double getAdvancementCompletionPercent(UUID uuid) {
        return getPlayerStats(uuid).map(PlayerStatsSnapshot::advancementsPercent).orElse(0.0);
    }

    /**
     * Сводный индекс активности игрока (0.0 - 100.0), рассчитанный по весам из config.yml.
     * Используется в MCRW-Bank для анти-твинк проверки и расчёта кредитного лимита.
     */
    public static double getActivityScore(UUID uuid) {
        return getPlayerStats(uuid).map(PlayerStatsSnapshot::activityScore).orElse(0.0);
    }

    /**
     * Удобная проверка минимальных требований для банковских операций (вклады / кредиты).
     */
    public static boolean meetsRequirements(UUID uuid, long minDaysSinceJoin, long minPlayTimeHours, int minUniqueActiveDays, double minActivityScore) {
        return getPlayerStats(uuid)
                .map(s -> s.daysSinceFirstJoin() >= minDaysSinceJoin
                        && (s.playTimeSeconds() / 3600L) >= minPlayTimeHours
                        && s.uniqueActiveDays() >= minUniqueActiveDays
                        && s.activityScore() >= minActivityScore)
                .orElse(false);
    }
}
