package ru.mcrealworld.stats.service;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import ru.mcrealworld.stats.MCRWStatsPlugin;

import java.sql.*;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SkinsRestorerMySqlService {

    public record SkinTexture(String value, String signature) {}

    private final MCRWStatsPlugin plugin;
    private final Map<UUID, SkinTexture> cache = new ConcurrentHashMap<>();
    private final Set<UUID> loading = ConcurrentHashMap.newKeySet();

    public SkinsRestorerMySqlService(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("skins-mysql.enabled", false);
    }

    public void clearCache() {
        cache.clear();
        loading.clear();
    }

    /**
     * Возвращает кэшированную текстуру скина или запускает фоновую загрузку из MySQL SkinsRestorer.
     */
    public SkinTexture getOrLoadAsync(UUID uuid, String playerName) {
        if (!isEnabled()) return null;

        SkinTexture cached = cache.get(uuid);
        if (cached != null) {
            return cached.value().isEmpty() ? null : cached;
        }

        if (loading.add(uuid)) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                try {
                    SkinTexture loaded = fetchFromMySql(uuid, playerName);
                    cache.put(uuid, loaded != null ? loaded : new SkinTexture("", ""));
                } finally {
                    loading.remove(uuid);
                }
            });
        }
        return null;
    }

    public void applyToProfile(PlayerProfile profile, SkinTexture texture) {
        if (profile == null || texture == null || texture.value().isEmpty()) return;
        profile.setProperty(new ProfileProperty("textures", texture.value(), texture.signature()));
    }

    private SkinTexture fetchFromMySql(UUID uuid, String playerName) {
        ConfigurationSection cfg = plugin.getConfig().getConfigurationSection("skins-mysql");
        if (cfg == null) return null;

        String host = cfg.getString("host", "127.0.0.1");
        int port = cfg.getInt("port", 3306);
        String db = cfg.getString("database", "skins");
        String user = cfg.getString("username", "root");
        String pass = cfg.getString("password", "");
        String prefix = cfg.getString("table-prefix", "sr_");

        String jdbcUrl = "jdbc:mysql://" + host + ":" + port + "/" + db + "?useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=utf8";

        try (Connection conn = DriverManager.getConnection(jdbcUrl, user, pass)) {
            String skinIdentifier = findSkinIdentifier(conn, prefix, uuid);
            if (skinIdentifier == null || skinIdentifier.isBlank()) {
                skinIdentifier = playerName;
            }
            if (skinIdentifier == null || skinIdentifier.isBlank()) {
                return null;
            }

            // 1. Поиск в sr_player_skins (лицензионные скины по нику)
            SkinTexture tex = queryTexture(conn,
                    "SELECT value, signature FROM " + prefix + "player_skins WHERE LOWER(last_known_name) = LOWER(?) LIMIT 1",
                    skinIdentifier);
            if (tex != null) return tex;

            // 2. Поиск в sr_custom_skins (кастомные скины по имени)
            tex = queryTexture(conn,
                    "SELECT value, signature FROM " + prefix + "custom_skins WHERE LOWER(name) = LOWER(?) LIMIT 1",
                    skinIdentifier);
            if (tex != null) return tex;

            // 3. Поиск в sr_url_skins (скины по URL)
            tex = queryTexture(conn,
                    "SELECT value, signature FROM " + prefix + "url_skins WHERE url = ? LIMIT 1",
                    skinIdentifier);
            return tex;
        } catch (SQLException e) {
            plugin.getLogger().warning("Не удалось прочитать скин из MySQL SkinsRestorer: " + e.getMessage());
            return null;
        }
    }

    private String findSkinIdentifier(Connection conn, String prefix, UUID uuid) {
        String sql = "SELECT skin_identifier FROM " + prefix + "players WHERE uuid = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("skin_identifier");
                }
            }
        } catch (SQLException ignored) {
        }
        return null;
    }

    private SkinTexture queryTexture(Connection conn, String sql, String param) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String val = rs.getString("value");
                    String sig = rs.getString("signature");
                    if (val != null && !val.isBlank()) {
                        return new SkinTexture(val, sig != null ? sig : "");
                    }
                }
            }
        } catch (SQLException ignored) {
        }
        return null;
    }
}
