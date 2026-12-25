package ru.mcrealworld.stats.storage;

import org.bukkit.Bukkit;
import ru.mcrealworld.stats.MCRWStatsPlugin;
import ru.mcrealworld.stats.model.PlayerStatsSnapshot;

import java.io.File;
import java.sql.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

public final class DatabaseManager {

    private final MCRWStatsPlugin plugin;
    private Connection connection;

    public DatabaseManager(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
    }

    public void init() throws SQLException {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        File dbFile = new File(plugin.getDataFolder(), "data.db");
        String url = "jdbc:sqlite:" + dbFile.getAbsolutePath();
        connection = DriverManager.getConnection(url);

        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL;");
            st.execute("PRAGMA synchronous=NORMAL;");

            st.execute("""
                CREATE TABLE IF NOT EXISTS player_profiles (
                    uuid TEXT PRIMARY KEY,
                    name TEXT NOT NULL,
                    first_played INTEGER NOT NULL,
                    play_time_ticks INTEGER NOT NULL DEFAULT 0,
                    mob_kills INTEGER NOT NULL DEFAULT 0,
                    blocks_mined INTEGER NOT NULL DEFAULT 0,
                    advancements_percent REAL NOT NULL DEFAULT 0.0,
                    unique_active_days INTEGER NOT NULL DEFAULT 0,
                    last_active_date TEXT
                );
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS player_active_days (
                    uuid TEXT NOT NULL,
                    active_date TEXT NOT NULL,
                    PRIMARY KEY (uuid, active_date)
                );
            """);
        }
    }

    public synchronized void recordDailyActivity(UUID uuid, String name, long firstPlayed) {
        if (connection == null) return;
        String today = LocalDate.now(ZoneId.systemDefault()).toString();

        try {
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT OR IGNORE INTO player_active_days (uuid, active_date) VALUES (?, ?)")) {
                ps.setString(1, uuid.toString());
                ps.setString(2, today);
                ps.executeUpdate();
            }

            int activeDays = countActiveDays(uuid);

            try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO player_profiles (uuid, name, first_played, unique_active_days, last_active_date)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT(uuid) DO UPDATE SET
                    name = excluded.name,
                    first_played = CASE WHEN player_profiles.first_played <= 0 THEN excluded.first_played ELSE player_profiles.first_played END,
                    unique_active_days = excluded.unique_active_days,
                    last_active_date = excluded.last_active_date
            """)) {
                ps.setString(1, uuid.toString());
                ps.setString(2, name);
                ps.setLong(3, firstPlayed);
                ps.setInt(4, activeDays);
                ps.setString(5, today);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Ошибка записи ежедневной активности для " + name + ": " + e.getMessage());
        }
    }

    public synchronized int countActiveDays(UUID uuid) {
        if (connection == null) return 0;
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) FROM player_active_days WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Ошибка подсчёта дней активности: " + e.getMessage());
        }
        return 0;
    }

    public synchronized void upsertSnapshotCache(PlayerStatsSnapshot snap) {
        if (connection == null) return;
        try (PreparedStatement ps = connection.prepareStatement("""
            INSERT INTO player_profiles (
                uuid, name, first_played, play_time_ticks, mob_kills, blocks_mined, advancements_percent, unique_active_days
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(uuid) DO UPDATE SET
                name = excluded.name,
                first_played = excluded.first_played,
                play_time_ticks = excluded.play_time_ticks,
                mob_kills = excluded.mob_kills,
                blocks_mined = excluded.blocks_mined,
                advancements_percent = excluded.advancements_percent,
                unique_active_days = excluded.unique_active_days
        """)) {
            ps.setString(1, snap.uuid().toString());
            ps.setString(2, snap.name());
            ps.setLong(3, snap.firstPlayedMillis());
            ps.setLong(4, snap.playTimeTicks());
            ps.setLong(5, snap.totalMobKills());
            ps.setLong(6, snap.totalBlocksMined());
            ps.setDouble(7, snap.advancementsPercent());
            ps.setInt(8, snap.uniqueActiveDays());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("Ошибка обновления кэша профиля " + snap.name() + ": " + e.getMessage());
        }
    }

    public synchronized void resetPlayerStatsOnly(UUID uuid, String name, long firstPlayed) {
        if (connection == null) return;
        try {
            try (PreparedStatement delDays = connection.prepareStatement(
                    "DELETE FROM player_active_days WHERE uuid = ?")) {
                delDays.setString(1, uuid.toString());
                delDays.executeUpdate();
            }

            try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO player_profiles (
                    uuid, name, first_played, play_time_ticks, mob_kills, blocks_mined, advancements_percent, unique_active_days, last_active_date
                ) VALUES (?, ?, ?, 0, 0, 0, 0.0, 0, NULL)
                ON CONFLICT(uuid) DO UPDATE SET
                    name = excluded.name,
                    first_played = excluded.first_played,
                    play_time_ticks = 0,
                    mob_kills = 0,
                    blocks_mined = 0,
                    advancements_percent = 0.0,
                    unique_active_days = 0,
                    last_active_date = NULL
            """)) {
                ps.setString(1, uuid.toString());
                ps.setString(2, name);
                ps.setLong(3, firstPlayed);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Ошибка сброса статистики в БД для " + name + ": " + e.getMessage());
        }
    }
    public synchronized void deletePlayerCompletely(UUID uuid) {
        if (connection == null) return;
        try {
            try (PreparedStatement ps1 = connection.prepareStatement("DELETE FROM player_active_days WHERE uuid = ?")) {
                ps1.setString(1, uuid.toString());
                ps1.executeUpdate();
            }
            try (PreparedStatement ps2 = connection.prepareStatement("DELETE FROM player_profiles WHERE uuid = ?")) {
                ps2.setString(1, uuid.toString());
                ps2.executeUpdate();
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Ошибка удаления профиля из БД: " + e.getMessage());
        }
    }

    public synchronized int pruneDeletedAccounts() {
        if (connection == null) return 0;
        List<UUID> toDelete = new ArrayList<>();

        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT uuid FROM player_profiles")) {
            while (rs.next()) {
                try {
                    UUID uuid = UUID.fromString(rs.getString("uuid"));
                    if (Bukkit.getPlayer(uuid) != null) {
                        continue;
                    }
                    if (!plugin.getStatsParser().hasAccountFiles(uuid)) {
                        toDelete.add(uuid);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Ошибка сканирования устаревших профилей: " + e.getMessage());
            return 0;
        }

        for (UUID uuid : toDelete) {
            deletePlayerCompletely(uuid);
        }
        return toDelete.size();
    }

    public synchronized UUID findUuidByName(String name) {
        if (connection == null) return null;
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT uuid FROM player_profiles WHERE LOWER(name) = LOWER(?) LIMIT 1")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return UUID.fromString(rs.getString("uuid"));
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public synchronized List<CachedRow> getTopRows(String column, int limit) {
        List<CachedRow> rows = new ArrayList<>();
        if (connection == null) return rows;

        String safeColumn = switch (column) {
            case "playtime" -> "play_time_ticks";
            case "mob_kills" -> "mob_kills";
            case "blocks_mined" -> "blocks_mined";
            case "advancements" -> "advancements_percent";
            case "active_days" -> "unique_active_days";
            default -> "play_time_ticks";
        };

        String sql = "SELECT uuid, name, first_played, " + safeColumn + " AS val FROM player_profiles ORDER BY " + safeColumn + " DESC LIMIT ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID uuid = UUID.fromString(rs.getString("uuid"));
                    if (Bukkit.getPlayer(uuid) == null && !plugin.getStatsParser().hasAccountFiles(uuid)) {
                        deletePlayerCompletely(uuid);
                        continue;
                    }
                    rows.add(new CachedRow(
                            uuid,
                            rs.getString("name"),
                            rs.getLong("first_played"),
                            rs.getDouble("val")
                    ));
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Ошибка выборки Топ-10 (" + column + "): " + e.getMessage());
        }
        return rows;
    }

    public record CachedRow(UUID uuid, String name, long firstPlayed, double value) {}

    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
        }
    }
}
