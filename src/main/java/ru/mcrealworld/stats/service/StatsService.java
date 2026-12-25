package ru.mcrealworld.stats.service;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.entity.Player;
import ru.mcrealworld.stats.MCRWStatsPlugin;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot.LeaderboardEntry;
import ru.mcrealworld.stats.storage.DatabaseManager.CachedRow;

import java.io.File;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class StatsService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            .withZone(ZoneId.systemDefault());
    private static final DecimalFormat NUMBER_FORMAT;

    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator(' ');
        NUMBER_FORMAT = new DecimalFormat("#,###", symbols);
    }

    private final MCRWStatsPlugin plugin;

    public StatsService(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Поиск цели по нику с проверкой, что аккаунт не был удалён сервером за неактивность.
     */
    public Optional<OfflinePlayer> resolveValidPlayer(String nameInput) {
        Player online = Bukkit.getPlayerExact(nameInput);
        if (online != null) {
            return Optional.of(online);
        }

        UUID cachedUuid = plugin.getDatabaseManager().findUuidByName(nameInput);
        if (cachedUuid != null) {
            if (isValidExistingAccount(cachedUuid)) {
                return Optional.of(Bukkit.getOfflinePlayer(cachedUuid));
            } else {
                plugin.getDatabaseManager().deletePlayerCompletely(cachedUuid);
                return Optional.empty();
            }
        }

        OfflinePlayer cachedOffline = Bukkit.getOfflinePlayerIfCached(nameInput);
        if (cachedOffline != null && isValidExistingAccount(cachedOffline.getUniqueId())) {
            return Optional.of(cachedOffline);
        }

        return Optional.empty();
    }

    public boolean isValidExistingAccount(UUID uuid) {
        if (Bukkit.getPlayer(uuid) != null) {
            return true;
        }
        boolean verifyFiles = plugin.getConfig().getBoolean("cleanup.verify-files-on-lookup", true);
        if (!verifyFiles) {
            return true;
        }
        boolean exists = plugin.getStatsParser().hasAccountFiles(uuid);
        if (!exists) {
            plugin.getDatabaseManager().deletePlayerCompletely(uuid);
        }
        return exists;
    }

    /**
     * Загружает актуальный снимок статистики. Если игрок онлайн, предварительно сбрасывает
     * кэш его статистики на диск, чтобы JSON отражал текущую сессию.
     */
    public Optional<PlayerStatsSnapshot> loadSnapshot(UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            online.saveData();
        } else if (!isValidExistingAccount(uuid)) {
            return Optional.empty();
        }

        OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
        String name = online != null ? online.getName()
                : (offline.getName() != null ? offline.getName() : uuid.toString().substring(0, 8));

        long firstPlayed = offline.getFirstPlayed();
        int activeDays = plugin.getDatabaseManager().countActiveDays(uuid);
        if (online != null && activeDays == 0) {
            plugin.getDatabaseManager().recordDailyActivity(uuid, name, firstPlayed);
            activeDays = plugin.getDatabaseManager().countActiveDays(uuid);
        }

        PlayerStatsSnapshot snapshot = plugin.getStatsParser().parse(uuid, name, firstPlayed, activeDays);
        plugin.getDatabaseManager().upsertSnapshotCache(snapshot);
        return Optional.of(snapshot);
    }

    /**
     * Сканирует все живые файлы в world/players/stats/ (и world/stats/)
     * и обновляет кэш Топ-10 для всех игроков сервера, включая оффлайн.
     */
    public String syncAllExistingPlayersWithReport() {
        File worldFolder = plugin.getStatsParser().resolveMainWorldFolder();
        File modernDir = new File(worldFolder, "players/stats");
        File legacyDir = new File(worldFolder, "stats");
        File statsDir = modernDir.exists() ? modernDir : legacyDir;


        File[] files = statsDir.listFiles((d, name) -> name.endsWith(".json"));
        if (files == null || files.length == 0) {
            return "Папка пуста или не найдена: " + statsDir.getAbsolutePath();
        }

        Map<UUID, String> userCacheNames = loadUserCacheNames();
        int synced = 0;
        int noName = 0;

        for (File f : files) {
            String raw = f.getName();
            if (raw.length() <= 5) continue;

            UUID uuid;
            try {
                uuid = UUID.fromString(raw.substring(0, raw.length() - 5));
            } catch (IllegalArgumentException e) {
                continue;
            }

            OfflinePlayer op = Bukkit.getOfflinePlayer(uuid);
            String name = op.getName();
            if (name == null || name.isBlank()) {
                name = userCacheNames.get(uuid);
            }
            if (name == null || name.isBlank()) {
                name = readEssentialsLastAccountName(uuid);
            }
            if (name == null || name.isBlank()) {
                // Если ника нет ни в usercache, ни в Essentials — проверяем Jobs/LuckPerms или пропускаем
                noName++;
                continue;
            }

            long firstPlayed = op.getFirstPlayed();
            if (firstPlayed <= 0L) {
                File dataFile = plugin.getStatsParser().getPlayerDataFile(uuid);
                firstPlayed = dataFile.exists() ? dataFile.lastModified() : f.lastModified();
            }

            int activeDays = plugin.getDatabaseManager().countActiveDays(uuid);
            PlayerStatsSnapshot snapshot = plugin.getStatsParser().parseFromJsonFallback(uuid, name, firstPlayed, activeDays, f);
            plugin.getDatabaseManager().upsertSnapshotCache(snapshot);
            synced++;
        }

        return "Файлов в " + statsDir.getName() + ": " + files.length + " | Прогружено: " + synced + " | Без ника в кэше: " + noName;
    }

    private Map<UUID, String> loadUserCacheNames() {
        Map<UUID, String> map = new HashMap<>();
        File cacheFile = new File(Bukkit.getWorldContainer(), "usercache.json");
        if (!cacheFile.exists()) return map;
        try (java.io.FileReader reader = new java.io.FileReader(cacheFile, StandardCharsets.UTF_8)) {
            com.google.gson.JsonElement el = com.google.gson.JsonParser.parseReader(reader);
            if (el != null && el.isJsonArray()) {
                for (com.google.gson.JsonElement item : el.getAsJsonArray()) {
                    if (!item.isJsonObject()) continue;
                    com.google.gson.JsonObject obj = item.getAsJsonObject();
                    if (obj.has("uuid") && obj.has("name")) {
                        try {
                            map.put(UUID.fromString(obj.get("uuid").getAsString()), obj.get("name").getAsString());
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return map;
    }

    private String readEssentialsLastAccountName(UUID uuid) {
        File essFile = new File("plugins/Essentials/userdata/" + uuid + ".yml");
        if (!essFile.exists()) return null;
        try {
            org.bukkit.configuration.file.YamlConfiguration cfg = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(essFile);
            return cfg.getString("last-account-name");
        } catch (Exception ignored) {
            return null;
        }
    }

    /**
     * Полностью обнуляет ванильную статистику, достижения и счётчики активности игрока,
     * но сохраняет файлы аккаунта на диске и дату первого входа (firstPlayed).
     */
    public void resetPlayerStatistics(Player player) {
        UUID uuid = player.getUniqueId();

        // 1. Сброс всех статистик в памяти сервера
        for (Statistic stat : Statistic.values()) {
            try {
                switch (stat.getType()) {
                    case UNTYPED -> player.setStatistic(stat, 0);
                    case BLOCK, ITEM -> {
                        for (org.bukkit.Material mat : org.bukkit.Material.values()) {
                            if ((stat.getType() == Statistic.Type.BLOCK && mat.isBlock())
                                    || (stat.getType() == Statistic.Type.ITEM && mat.isItem())) {
                                try {
                                    if (player.getStatistic(stat, mat) > 0) {
                                        player.setStatistic(stat, mat, 0);
                                    }
                                } catch (IllegalArgumentException ignored) {
                                }
                            }
                        }
                    }
                    case ENTITY -> {
                        for (org.bukkit.entity.EntityType type : org.bukkit.entity.EntityType.values()) {
                            if (type.isAlive()) {
                                try {
                                    if (player.getStatistic(stat, type) > 0) {
                                        player.setStatistic(stat, type, 0);
                                    }
                                } catch (IllegalArgumentException ignored) {
                                }
                            }
                        }
                    }
                }
            } catch (IllegalArgumentException ignored) {
            }
        }

        // 2. Отзыв всех выполненных достижений (рецепты не трогаем)
        Iterator<Advancement> it = Bukkit.advancementIterator();
        while (it.hasNext()) {
            Advancement adv = it.next();
            if (adv.getKey().toString().startsWith("minecraft:recipes/")) {
                continue;
            }
            AdvancementProgress progress = player.getAdvancementProgress(adv);
            for (String criteria : progress.getAwardedCriteria()) {
                progress.revokeCriteria(criteria);
            }
        }

        // 3. Сохраняем пустой прогресс на диск, чтобы файлы остались живыми
        player.saveData();
        writeEmptyStatsJsonIfNeeded(plugin.getStatsParser().getStatsFile(uuid));

        // 4. Обнуляем кэш и активные дни в SQLite с сохранением firstPlayed
        plugin.getDatabaseManager().resetPlayerStatsOnly(uuid, player.getName(), player.getFirstPlayed());
    }

    private void writeEmptyStatsJsonIfNeeded(File file) {
        if (file == null) return;
        try {
            if (!file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }
            try (FileWriter fw = new FileWriter(file, StandardCharsets.UTF_8)) {
                fw.write("{\"stats\":{}}");
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Не удалось перезаписать файл статистики при сбросе: " + e.getMessage());
        }
    }

    public List<LeaderboardEntry> getLeaderboard(String category) {
        List<CachedRow> rows = plugin.getDatabaseManager().getTopRows(category, 10);
        List<LeaderboardEntry> result = new ArrayList<>(rows.size());
        long now = System.currentTimeMillis();

        for (CachedRow row : rows) {
            long daysJoin = row.firstPlayed() > 0 ? Math.max(0L, (now - row.firstPlayed()) / 86_400_000L) : 0L;
            String formatted = switch (category) {
                case "playtime" -> formatDurationSeconds(((long) row.value()) / 20L);
                case "advancements" -> String.format(Locale.US, "%.1f%%", row.value());
                case "aviate_distance" -> formatKm((long) row.value()) + " км";
                default -> formatNumber((long) row.value());
            };
            result.add(new LeaderboardEntry(row.uuid(), row.name(), (long) row.value(), formatted, daysJoin));
        }
        return result;
    }

    public String formatJoinDate(long millis) {
        if (millis <= 0L) return "—";
        return DATE_FORMAT.format(Instant.ofEpochMilli(millis));
    }

    public String formatDurationSeconds(long totalSeconds) {
        long days = totalSeconds / 86400L;
        long hours = (totalSeconds % 86400L) / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;

        return plugin.getLocaleManager().raw("gui.time-format", "<days>d <hours>h <minutes>m")
                .replace("<days>", String.valueOf(days))
                .replace("<hours>", String.valueOf(hours))
                .replace("<minutes>", String.valueOf(minutes));
    }

    public String formatNumber(long value) {
        return NUMBER_FORMAT.format(value);
    }

    public String formatKm(long centimeters) {
        double km = centimeters / 100_000.0;
        return String.format(Locale.US, "%.2f", km);
    }
}

