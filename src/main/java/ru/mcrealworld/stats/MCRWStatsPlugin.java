package ru.mcrealworld.stats;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import ru.mcrealworld.stats.command.JoinDateCommand;
import ru.mcrealworld.stats.command.MCRWStatsAdminCommand;
import ru.mcrealworld.stats.command.StatsCommand;
import ru.mcrealworld.stats.gui.StatsMenuBuilder;
import ru.mcrealworld.stats.listener.PlayerActivityListener;
import ru.mcrealworld.stats.listener.StatsGuiListener;
import ru.mcrealworld.stats.locale.LocaleManager;
import ru.mcrealworld.stats.service.SkinsRestorerMySqlService;
import ru.mcrealworld.stats.service.StatsService;
import ru.mcrealworld.stats.service.VanillaStatsParser;
import ru.mcrealworld.stats.storage.DatabaseManager;

import java.sql.SQLException;

public final class MCRWStatsPlugin extends JavaPlugin {

    private static MCRWStatsPlugin instance;

    private LocaleManager localeManager;
    private DatabaseManager databaseManager;
    private VanillaStatsParser statsParser;
    private StatsService statsService;
    private StatsMenuBuilder menuBuilder;
    private SkinsRestorerMySqlService skinsService;

    public static MCRWStatsPlugin getInstance() {
        return instance;
    }
    public SkinsRestorerMySqlService getSkinsService() { return skinsService; }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        this.localeManager = new LocaleManager(this);
        this.databaseManager = new DatabaseManager(this);
        try {
            this.databaseManager.init();
        } catch (SQLException e) {
            getLogger().severe("Критическая ошибка инициализации SQLite data.db: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.statsParser = new VanillaStatsParser(this);
        this.statsService = new StatsService(this);
        this.skinsService = new SkinsRestorerMySqlService(this);
        this.menuBuilder = new StatsMenuBuilder(this);

        registerCommands();
        getServer().getPluginManager().registerEvents(new StatsGuiListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerActivityListener(this), this);

        if (getConfig().getBoolean("cleanup.prune-deleted-accounts-on-startup", true)) {
            Bukkit.getScheduler().runTaskLaterAsynchronously(this, () -> {
                int removed = databaseManager.pruneDeletedAccounts();
                if (removed > 0) {
                    getLogger().info("Очищено устаревших профилей из data.db (аккаунты удалены за неактивность): " + removed);
                }
            }, 60L);
        }

        Bukkit.getScheduler().runTaskLaterAsynchronously(this, () -> {
            String report = statsService.syncAllExistingPlayersWithReport();
            getLogger().info(report);
        }, 100L);

        long autosaveTicks = Math.max(60L, getConfig().getLong("cleanup.autosave-interval-seconds", 300L)) * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player online : Bukkit.getOnlinePlayers()) {
                online.saveData();
                statsService.loadSnapshot(online.getUniqueId());
            }
        }, autosaveTicks, autosaveTicks);

        getLogger().info("MCRW-Stats v" + getDescription().getVersion() + " успешно запущен!");
    }

    @Override
    public void onDisable() {
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.saveData();
            if (statsService != null) {
                statsService.loadSnapshot(online.getUniqueId());
            }
        }
        if (databaseManager != null) {
            databaseManager.close();
        }
        instance = null;
    }

    private void registerCommands() {
        StatsCommand statsCmd = new StatsCommand(this);
        PluginCommand stats = getCommand("stats");
        if (stats != null) {
            stats.setExecutor(statsCmd);
            stats.setTabCompleter(statsCmd);
        }

        JoinDateCommand jdCmd = new JoinDateCommand(this);
        PluginCommand joindate = getCommand("joindate");
        if (joindate != null) {
            joindate.setExecutor(jdCmd);
            joindate.setTabCompleter(jdCmd);
        }

        MCRWStatsAdminCommand adminCmd = new MCRWStatsAdminCommand(this);
        PluginCommand admin = getCommand("mcrwstats");
        if (admin != null) {
            admin.setExecutor(adminCmd);
            admin.setTabCompleter(adminCmd);
        }
    }

    public LocaleManager getLocaleManager() {
        return localeManager;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public VanillaStatsParser getStatsParser() {
        return statsParser;
    }

    public StatsService getStatsService() {
        return statsService;
    }

    public StatsMenuBuilder getMenuBuilder() {
        return menuBuilder;
    }
}
