package com.pokebox.pokeabilities.database;

import com.pokebox.pokeabilities.PokeAbilities;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.file.FileConfiguration;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public class DatabaseManager {

    private static DatabaseManager instance;

    private final PokeAbilities plugin;
    private HikariDataSource dataSource;
    private DatabaseType type;
    private ExecutorService executor;
    private boolean initialized;
    private String tablePrefix;

    public DatabaseManager(PokeAbilities plugin) {
        this.plugin = plugin;
        instance = this;
    }

    public static DatabaseManager getInstance() {
        return instance;
    }

    public void initialize() {
        FileConfiguration config = plugin.getConfigManager().getConfig("database");
        if (config == null) {
            plugin.getLogger().severe("database.yml not loaded. Cannot initialize database.");
            return;
        }

        String typeStr = config.getString("type", "SQLITE").toUpperCase();
        try {
            this.type = DatabaseType.valueOf(typeStr);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid database type '" + typeStr + "'. Defaulting to SQLITE.");
            this.type = DatabaseType.SQLITE;
        }

        this.tablePrefix = config.getString("settings.table-prefix", "pa_");

        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setPoolName("PokeAbilities-Hikari");
        hikariConfig.setConnectionTimeout(config.getInt("mysql.pool-settings.connection-timeout", 30000));
        hikariConfig.setIdleTimeout(config.getInt("mysql.pool-settings.idle-timeout", 600000));
        hikariConfig.setMaxLifetime(config.getInt("mysql.pool-settings.max-lifetime", 1800000));
        hikariConfig.setMinimumIdle(config.getInt("mysql.pool-settings.min-idle", 2));
        hikariConfig.setMaximumPoolSize(config.getInt("mysql.pool-settings.max-pool-size", 10));
        hikariConfig.setLeakDetectionThreshold(30000L);

        switch (type) {
            case MYSQL -> {
                String host = config.getString("mysql.host", "localhost");
                int port = config.getInt("mysql.port", 3306);
                String database = config.getString("mysql.database", "pokeabilities");
                String username = config.getString("mysql.username", "root");
                String password = config.getString("mysql.password", "");
                boolean useSsl = config.getBoolean("mysql.use-ssl", false);

                hikariConfig.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database
                        + "?useSSL=" + useSsl
                        + "&allowPublicKeyRetrieval=true"
                        + "&characterEncoding=UTF-8"
                        + "&serverTimezone=UTC");
                hikariConfig.setUsername(username);
                hikariConfig.setPassword(password);
                hikariConfig.setDriverClassName("com.mysql.cj.jdbc.Driver");

                Properties mysqlProps = new Properties();
                mysqlProps.setProperty("cachePrepStmts", "true");
                mysqlProps.setProperty("prepStmtCacheSize", "250");
                mysqlProps.setProperty("prepStmtCacheSqlLimit", "2048");
                mysqlProps.setProperty("useServerPrepStmts", "true");
                mysqlProps.setProperty("rewriteBatchedStatements", "true");
                mysqlProps.setProperty("maintainTimeStats", "false");
                hikariConfig.setDataSourceProperties(mysqlProps);
            }
            case SQLITE -> {
                String filePath = config.getString("sqlite.file", "data/database.db");
                File dbFile = new File(plugin.getDataFolder(), filePath);
                File parentDir = dbFile.getParentFile();
                if (parentDir != null && !parentDir.exists()) {
                    parentDir.mkdirs();
                }
                hikariConfig.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
                hikariConfig.setDriverClassName("org.sqlite.JDBC");
                hikariConfig.setConnectionTestQuery("SELECT 1");
                hikariConfig.setMaximumPoolSize(1);
                hikariConfig.setMinimumIdle(1);

                hikariConfig.setConnectionInitSql("PRAGMA journal_mode=WAL;PRAGMA synchronous=NORMAL;PRAGMA foreign_keys=ON;PRAGMA busy_timeout=5000");
            }
        }

        try {
            this.dataSource = new HikariDataSource(hikariConfig);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to initialize HikariCP connection pool", e);
            return;
        }

        this.executor = Executors.newFixedThreadPool(4, r -> {
            Thread t = new Thread(r, "PokeAbilities-DB-Worker");
            t.setDaemon(true);
            return t;
        });

        createTables();
        migrate();

        this.initialized = true;
        plugin.getLogger().info("Database initialized (" + type + "). Prefix: '" + tablePrefix + "'");
    }

    public void shutdown() {
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            plugin.getLogger().info("Database connection pool closed.");
        }
        initialized = false;
    }

    public HikariDataSource getDataSource() {
        return dataSource;
    }

    public Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            throw new SQLException("DataSource is not initialized or is closed.");
        }
        return dataSource.getConnection();
    }

    public DatabaseType getType() {
        return type;
    }

    public String getTablePrefix() {
        return tablePrefix;
    }

    public boolean isInitialized() {
        return initialized;
    }

    public void executeAsync(Runnable runnable) {
        if (executor == null || executor.isShutdown()) {
            plugin.getLogger().warning("Attempted to execute async DB task but executor is not available.");
            return;
        }
        executor.execute(runnable);
    }

    public CompletableFuture<Void> executeFuture(Runnable runnable) {
        if (executor == null || executor.isShutdown()) {
            return CompletableFuture.failedFuture(new IllegalStateException("Database executor is not available"));
        }
        return CompletableFuture.runAsync(runnable, executor);
    }

    public <T> CompletableFuture<T> queryAsync(Callable<T> callable) {
        if (executor == null || executor.isShutdown()) {
            return CompletableFuture.failedFuture(new IllegalStateException("Database executor is not available"));
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                return callable.call();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, executor);
    }

    private void createTables() {
        String prefix = tablePrefix;

        String playerAbilitiesSQL;
        String cooldownsSQL;
        String statsSQL;
        String economySQL;
        String schemaVersionSQL;

        if (type == DatabaseType.MYSQL) {
            playerAbilitiesSQL = "CREATE TABLE IF NOT EXISTS " + prefix + "player_abilities ("
                    + "uuid VARCHAR(36) NOT NULL, "
                    + "ability_id VARCHAR(64) NOT NULL, "
                    + "amount INT NOT NULL DEFAULT 1, "
                    + "obtained_time BIGINT NOT NULL, "
                    + "uses INT NOT NULL DEFAULT 0, "
                    + "kills INT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (uuid, ability_id)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

            cooldownsSQL = "CREATE TABLE IF NOT EXISTS " + prefix + "cooldowns ("
                    + "uuid VARCHAR(36) NOT NULL, "
                    + "ability_id VARCHAR(64) NOT NULL, "
                    + "expiry BIGINT NOT NULL, "
                    + "PRIMARY KEY (uuid, ability_id)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

            statsSQL = "CREATE TABLE IF NOT EXISTS " + prefix + "stats ("
                    + "uuid VARCHAR(36) NOT NULL, "
                    + "ability_uses TEXT, "
                    + "kills TEXT, "
                    + "favorite_ability VARCHAR(64), "
                    + "total_play_time BIGINT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (uuid)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

            economySQL = "CREATE TABLE IF NOT EXISTS " + prefix + "economy ("
                    + "uuid VARCHAR(36) NOT NULL, "
                    + "balance DOUBLE NOT NULL DEFAULT 0.0, "
                    + "PRIMARY KEY (uuid)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

            schemaVersionSQL = "CREATE TABLE IF NOT EXISTS " + prefix + "schema_version ("
                    + "version INT NOT NULL, "
                    + "applied_at BIGINT NOT NULL, "
                    + "PRIMARY KEY (version)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";
        } else {
            playerAbilitiesSQL = "CREATE TABLE IF NOT EXISTS " + prefix + "player_abilities ("
                    + "uuid VARCHAR(36) NOT NULL, "
                    + "ability_id VARCHAR(64) NOT NULL, "
                    + "amount INT NOT NULL DEFAULT 1, "
                    + "obtained_time BIGINT NOT NULL, "
                    + "uses INT NOT NULL DEFAULT 0, "
                    + "kills INT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (uuid, ability_id)"
                    + ")";

            cooldownsSQL = "CREATE TABLE IF NOT EXISTS " + prefix + "cooldowns ("
                    + "uuid VARCHAR(36) NOT NULL, "
                    + "ability_id VARCHAR(64) NOT NULL, "
                    + "expiry BIGINT NOT NULL, "
                    + "PRIMARY KEY (uuid, ability_id)"
                    + ")";

            statsSQL = "CREATE TABLE IF NOT EXISTS " + prefix + "stats ("
                    + "uuid VARCHAR(36) NOT NULL, "
                    + "ability_uses TEXT, "
                    + "kills TEXT, "
                    + "favorite_ability VARCHAR(64), "
                    + "total_play_time BIGINT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (uuid)"
                    + ")";

            economySQL = "CREATE TABLE IF NOT EXISTS " + prefix + "economy ("
                    + "uuid VARCHAR(36) NOT NULL, "
                    + "balance DOUBLE NOT NULL DEFAULT 0.0, "
                    + "PRIMARY KEY (uuid)"
                    + ")";

            schemaVersionSQL = "CREATE TABLE IF NOT EXISTS " + prefix + "schema_version ("
                    + "version INT NOT NULL, "
                    + "applied_at BIGINT NOT NULL, "
                    + "PRIMARY KEY (version)"
                    + ")";
        }

        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(playerAbilitiesSQL);
            stmt.executeUpdate(cooldownsSQL);
            stmt.executeUpdate(statsSQL);
            stmt.executeUpdate(economySQL);
            stmt.executeUpdate(schemaVersionSQL);
            plugin.getLogger().fine("Database tables created/verified.");
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to create database tables", e);
        }
    }

    private void migrate() {
        String prefix = tablePrefix;
        int currentVersion = getSchemaVersion(prefix);
        int targetVersion = 1;

        if (currentVersion >= targetVersion) {
            return;
        }

        plugin.getLogger().info("Running database migration from v" + currentVersion + " to v" + targetVersion);

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (currentVersion < 1) {
                    applyV1Migration(conn, prefix);
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT OR IGNORE INTO " + prefix + "schema_version (version, applied_at) VALUES (?, ?)")) {
                    if (type == DatabaseType.MYSQL) {
                        try (PreparedStatement upsert = conn.prepareStatement(
                                "INSERT INTO " + prefix + "schema_version (version, applied_at) VALUES (?, ?) "
                                        + "ON DUPLICATE KEY UPDATE applied_at = VALUES(applied_at)")) {
                            upsert.setInt(1, targetVersion);
                            upsert.setLong(2, System.currentTimeMillis());
                            upsert.executeUpdate();
                        }
                    } else {
                        ps.setInt(1, targetVersion);
                        ps.setLong(2, System.currentTimeMillis());
                        ps.executeUpdate();
                    }
                }

                conn.commit();
                plugin.getLogger().info("Migration to v" + targetVersion + " completed.");
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to run database migration", e);
        }
    }

    private void applyV1Migration(Connection conn, String prefix) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            if (type == DatabaseType.MYSQL) {
                stmt.executeUpdate("ALTER TABLE " + prefix + "player_abilities MODIFY COLUMN amount INT NOT NULL DEFAULT 1");
            }
        } catch (SQLException e) {
            plugin.getLogger().fine("Migration V1 already applied or not needed: " + e.getMessage());
        }
    }

    private int getSchemaVersion(String prefix) {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT MAX(version) FROM " + prefix + "schema_version");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            plugin.getLogger().fine("No schema version found (fresh database).");
        }
        return 0;
    }

    public boolean isConnected() {
        if (dataSource == null || dataSource.isClosed()) return false;
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            return false;
        }
    }

    public CompletableFuture<List<com.pokebox.pokeabilities.model.PlayerAbility>> loadPlayerAbilities(UUID playerId) {
        return queryAsync(() -> {
            String prefix = tablePrefix;
            String sql = "SELECT * FROM " + prefix + "player_abilities WHERE uuid = ?";
            List<com.pokebox.pokeabilities.model.PlayerAbility> results = new ArrayList<>();
            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, playerId.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String abilityId = rs.getString("ability_id");
                        int amount = rs.getInt("amount");
                        long obtainedTime = rs.getLong("obtained_time");
                        int uses = rs.getInt("uses");
                        int kills = rs.getInt("kills");
                        results.add(new com.pokebox.pokeabilities.model.PlayerAbility(
                                playerId, abilityId, amount, obtainedTime, uses, kills));
                    }
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load abilities for " + playerId, e);
            }
            return results;
        });
    }

    public CompletableFuture<Void> savePlayerAbilityAsync(UUID playerId, String abilityId, int amount) {
        return executeFuture(() -> {
            String prefix = tablePrefix;
            String sql;
            if (type == DatabaseType.MYSQL) {
                sql = "INSERT INTO " + prefix + "player_abilities (uuid, ability_id, amount, obtained_time, uses, kills) "
                        + "VALUES (?, ?, ?, ?, 0, 0) "
                        + "ON DUPLICATE KEY UPDATE amount = amount + VALUES(amount)";
            } else {
                sql = "INSERT INTO " + prefix + "player_abilities (uuid, ability_id, amount, obtained_time, uses, kills) "
                        + "VALUES (?, ?, ?, ?, 0, 0) "
                        + "ON CONFLICT(uuid, ability_id) DO UPDATE SET amount = amount + ?";
            }

            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, playerId.toString());
                ps.setString(2, abilityId.toLowerCase());
                ps.setInt(3, amount);
                ps.setLong(4, System.currentTimeMillis());
                if (type == DatabaseType.SQLITE) {
                    ps.setInt(5, amount);
                }
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save player ability for " + playerId, e);
            }
        });
    }

    public CompletableFuture<Void> setPlayerAbilityAmountAsync(UUID playerId, String abilityId, int amount) {
        return executeFuture(() -> {
            String prefix = tablePrefix;
            String sql;
            if (type == DatabaseType.MYSQL) {
                sql = "INSERT INTO " + prefix + "player_abilities (uuid, ability_id, amount, obtained_time, uses, kills) "
                        + "VALUES (?, ?, ?, ?, 0, 0) "
                        + "ON DUPLICATE KEY UPDATE amount = ?";
            } else {
                sql = "INSERT INTO " + prefix + "player_abilities (uuid, ability_id, amount, obtained_time, uses, kills) "
                        + "VALUES (?, ?, ?, ?, 0, 0) "
                        + "ON CONFLICT(uuid, ability_id) DO UPDATE SET amount = ?";
            }

            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, playerId.toString());
                ps.setString(2, abilityId.toLowerCase());
                ps.setInt(3, amount);
                ps.setLong(4, System.currentTimeMillis());
                ps.setInt(5, amount);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to set player ability amount for " + playerId, e);
            }
        });
    }

    public CompletableFuture<Void> removePlayerAbilityAsync(UUID playerId, String abilityId) {
        return executeFuture(() -> {
            String prefix = tablePrefix;
            String sql = "DELETE FROM " + prefix + "player_abilities WHERE uuid = ? AND ability_id = ?";
            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, playerId.toString());
                ps.setString(2, abilityId.toLowerCase());
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to remove player ability for " + playerId, e);
            }
        });
    }

    public CompletableFuture<Void> clearPlayerAbilitiesAsync(UUID playerId) {
        return executeFuture(() -> {
            String prefix = tablePrefix;
            String sql = "DELETE FROM " + prefix + "player_abilities WHERE uuid = ?";
            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, playerId.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to clear abilities for " + playerId, e);
            }
        });
    }

    public CompletableFuture<Void> saveCooldownAsync(UUID playerId, String abilityId, long expiry) {
        return executeFuture(() -> {
            String prefix = tablePrefix;
            String sql;
            if (type == DatabaseType.MYSQL) {
                sql = "INSERT INTO " + prefix + "cooldowns (uuid, ability_id, expiry) VALUES (?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE expiry = ?";
            } else {
                sql = "INSERT INTO " + prefix + "cooldowns (uuid, ability_id, expiry) VALUES (?, ?, ?) "
                        + "ON CONFLICT(uuid, ability_id) DO UPDATE SET expiry = ?";
            }
            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, playerId.toString());
                ps.setString(2, abilityId.toLowerCase());
                ps.setLong(3, expiry);
                ps.setLong(4, expiry);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save cooldown for " + playerId, e);
            }
        });
    }

    public CompletableFuture<Void> deleteExpiredCooldownsAsync() {
        return executeFuture(() -> {
            String prefix = tablePrefix;
            String sql = "DELETE FROM " + prefix + "cooldowns WHERE expiry <= ?";
            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, System.currentTimeMillis());
                int deleted = ps.executeUpdate();
                if (deleted > 0) {
                    plugin.getLogger().fine("Cleaned " + deleted + " expired cooldowns.");
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "Failed to delete expired cooldowns", e);
            }
        });
    }

    public CompletableFuture<Void> saveStatsAsync(UUID playerId, String abilityUsesJson, String killsJson,
                                                   String favoriteAbility, long totalPlayTime) {
        return executeFuture(() -> {
            String prefix = tablePrefix;
            String sql;
            if (type == DatabaseType.MYSQL) {
                sql = "INSERT INTO " + prefix + "stats (uuid, ability_uses, kills, favorite_ability, total_play_time) "
                        + "VALUES (?, ?, ?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE ability_uses = ?, kills = ?, favorite_ability = ?, total_play_time = ?";
            } else {
                sql = "INSERT INTO " + prefix + "stats (uuid, ability_uses, kills, favorite_ability, total_play_time) "
                        + "VALUES (?, ?, ?, ?, ?) "
                        + "ON CONFLICT(uuid) DO UPDATE SET ability_uses = ?, kills = ?, favorite_ability = ?, total_play_time = ?";
            }
            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, playerId.toString());
                ps.setString(2, abilityUsesJson);
                ps.setString(3, killsJson);
                ps.setString(4, favoriteAbility);
                ps.setLong(5, totalPlayTime);
                ps.setString(6, abilityUsesJson);
                ps.setString(7, killsJson);
                ps.setString(8, favoriteAbility);
                ps.setLong(9, totalPlayTime);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save stats for " + playerId, e);
            }
        });
    }

    public CompletableFuture<Void> saveBalanceAsync(UUID playerId, double balance) {
        return executeFuture(() -> {
            String prefix = tablePrefix;
            String sql;
            if (type == DatabaseType.MYSQL) {
                sql = "INSERT INTO " + prefix + "economy (uuid, balance) VALUES (?, ?) "
                        + "ON DUPLICATE KEY UPDATE balance = ?";
            } else {
                sql = "INSERT INTO " + prefix + "economy (uuid, balance) VALUES (?, ?) "
                        + "ON CONFLICT(uuid) DO UPDATE SET balance = ?";
            }
            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, playerId.toString());
                ps.setDouble(2, balance);
                ps.setDouble(3, balance);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save balance for " + playerId, e);
            }
        });
    }

    public double getBalanceFromDB(UUID playerId) {
        String prefix = tablePrefix;
        String sql = "SELECT balance FROM " + prefix + "economy WHERE uuid = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, playerId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getDouble("balance");
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to get balance for " + playerId, e);
        }
        return 0.0;
    }
}
