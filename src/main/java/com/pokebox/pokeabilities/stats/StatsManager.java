package com.pokebox.pokeabilities.stats;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.database.DatabaseManager;
import com.pokebox.pokeabilities.model.AbilityStats;

import org.bukkit.Bukkit;

import java.lang.reflect.Type;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.stream.Collectors;

public class StatsManager {

    private static StatsManager instance;

    private final PokeAbilities plugin;
    private final Map<UUID, AbilityStats> statsCache;
    private final Gson gson;
    private int saveTaskId;
    private final AtomicBoolean saveInProgress = new AtomicBoolean(false);

    private static final Type STRING_INT_MAP_TYPE = new TypeToken<Map<String, Integer>>() {}.getType();

    @SuppressWarnings("this-escape")
    public StatsManager(PokeAbilities plugin) {
        this.plugin = plugin;
        this.statsCache = new ConcurrentHashMap<>();
        this.gson = new Gson();
        instance = this;

        startPeriodicSaveTask();
    }

    public static StatsManager getInstance() {
        return instance;
    }

    public void recordAbilityUse(UUID playerId, String abilityId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        Objects.requireNonNull(abilityId, "abilityId cannot be null");

        AbilityStats stats = statsCache.get(playerId);
        if (stats == null) {
            AbilityStats loaded = loadStatsSync(playerId);
            stats = loaded != null ? loaded : new AbilityStats(playerId);
            AbilityStats existing = statsCache.putIfAbsent(playerId, stats);
            if (existing != null) stats = existing;
        }

        stats.recordUse(abilityId.toLowerCase());
    }

    public void recordKill(UUID playerId, String abilityId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        Objects.requireNonNull(abilityId, "abilityId cannot be null");

        AbilityStats stats = statsCache.get(playerId);
        if (stats == null) {
            AbilityStats loaded = loadStatsSync(playerId);
            stats = loaded != null ? loaded : new AbilityStats(playerId);
            AbilityStats existing = statsCache.putIfAbsent(playerId, stats);
            if (existing != null) stats = existing;
        }

        stats.recordKill(abilityId.toLowerCase());
    }

    public AbilityStats getStats(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");

        AbilityStats stats = statsCache.get(playerId);
        if (stats == null) {
            AbilityStats loaded = loadStatsSync(playerId);
            stats = loaded != null ? loaded : new AbilityStats(playerId);
            AbilityStats existing = statsCache.putIfAbsent(playerId, stats);
            if (existing != null) stats = existing;
        }
        return stats;
    }

    public CompletableFuture<Void> saveStats(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");

        AbilityStats stats = statsCache.get(playerId);
        if (stats == null) {
            return CompletableFuture.completedFuture(null);
        }

        DatabaseManager db = plugin.getDatabaseManager();
        if (db == null || !db.isInitialized()) {
            return CompletableFuture.completedFuture(null);
        }

        String abilityUsesJson = gson.toJson(stats.getAbilityUses());
        String killsJson = gson.toJson(stats.getKillsWithAbility());
        String favoriteAbility = stats.getFavoriteAbility();
        long totalPlayTime = stats.getTotalPlayTime();

        return db.saveStatsAsync(playerId, abilityUsesJson, killsJson, favoriteAbility, totalPlayTime);
    }

    public List<Map.Entry<UUID, Integer>> getTopAbilityUses(int limit) {
        List<Map.Entry<UUID, Integer>> result = new ArrayList<>();
        DatabaseManager db = plugin.getDatabaseManager();
        if (db == null || !db.isInitialized()) return result;

        String prefix = db.getTablePrefix();
        boolean isMySQL = db.getType() == com.pokebox.pokeabilities.database.DatabaseType.MYSQL;

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT uuid, ability_uses FROM " + prefix + "stats")) {
            try (ResultSet rs = ps.executeQuery()) {
                Map<UUID, Integer> totalUses = new HashMap<>();
                while (rs.next()) {
                    UUID uuid;
                    try {
                        uuid = UUID.fromString(rs.getString("uuid"));
                    } catch (IllegalArgumentException e) {
                        plugin.getLogger().fine("Invalid UUID in stats table");
                        continue;
                    }
                    String json = rs.getString("ability_uses");
                    if (json != null && !json.isEmpty() && !json.equals("{}")) {
                        try {
                            Map<String, Integer> uses = gson.fromJson(json, STRING_INT_MAP_TYPE);
                            if (uses != null) {
                                int sum = uses.values().stream().mapToInt(Integer::intValue).sum();
                                totalUses.put(uuid, sum);
                            }
                        } catch (Exception e) {
                            plugin.getLogger().fine("Failed to parse ability_uses for " + uuid);
                        }
                    }
                }

                result = totalUses.entrySet().stream()
                        .sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed())
                        .limit(Math.max(1, limit))
                        .collect(Collectors.toList());
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to get top ability uses", e);
        }

        return result;
    }

    public List<Map.Entry<UUID, Integer>> getTopKills(int limit) {
        List<Map.Entry<UUID, Integer>> result = new ArrayList<>();
        DatabaseManager db = plugin.getDatabaseManager();
        if (db == null || !db.isInitialized()) return result;

        String prefix = db.getTablePrefix();

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT uuid, kills FROM " + prefix + "stats")) {
            try (ResultSet rs = ps.executeQuery()) {
                Map<UUID, Integer> totalKills = new HashMap<>();
                while (rs.next()) {
                    UUID uuid;
                    try {
                        uuid = UUID.fromString(rs.getString("uuid"));
                    } catch (IllegalArgumentException e) {
                        plugin.getLogger().fine("Invalid UUID in stats table");
                        continue;
                    }
                    String json = rs.getString("kills");
                    if (json != null && !json.isEmpty() && !json.equals("{}")) {
                        try {
                            Map<String, Integer> kills = gson.fromJson(json, STRING_INT_MAP_TYPE);
                            if (kills != null) {
                                int sum = kills.values().stream().mapToInt(Integer::intValue).sum();
                                totalKills.put(uuid, sum);
                            }
                        } catch (Exception e) {
                            plugin.getLogger().fine("Failed to parse kills for " + uuid);
                        }
                    }
                }

                result = totalKills.entrySet().stream()
                        .sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed())
                        .limit(Math.max(1, limit))
                        .collect(Collectors.toList());
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to get top kills", e);
        }

        return result;
    }

    public String getFavoriteAbility(UUID playerId) {
        return getStats(playerId).getFavoriteAbility();
    }

    public int getTotalUses(UUID playerId) {
        return getStats(playerId).getTotalUses();
    }

    public CompletableFuture<Void> loadStats(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");

        return CompletableFuture.runAsync(() -> {
            AbilityStats loaded = loadStatsSync(playerId);
            if (loaded != null) {
                statsCache.put(playerId, loaded);
            } else {
                statsCache.put(playerId, new AbilityStats(playerId));
            }
        }, runnable -> {
            if (Bukkit.isPrimaryThread()) {
                Bukkit.getScheduler().runTaskAsynchronously(plugin, runnable);
            } else {
                runnable.run();
            }
        });
    }

    private AbilityStats loadStatsSync(UUID playerId) {
        DatabaseManager db = plugin.getDatabaseManager();
        if (db == null || !db.isInitialized()) return null;

        String prefix = db.getTablePrefix();
        String sql = "SELECT ability_uses, kills, favorite_ability, total_play_time "
                + "FROM " + prefix + "stats WHERE uuid = ?";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, playerId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Map<String, Integer> abilityUses = new HashMap<>();
                    Map<String, Integer> kills = new HashMap<>();

                    String usesJson = rs.getString("ability_uses");
                    if (usesJson != null && !usesJson.isEmpty()) {
                        try {
                            Map<String, Integer> parsed = gson.fromJson(usesJson, STRING_INT_MAP_TYPE);
                            if (parsed != null) abilityUses.putAll(parsed);
                        } catch (Exception e) {
                            plugin.getLogger().fine("Failed to parse ability_uses for " + playerId);
                        }
                    }

                    String killsJson = rs.getString("kills");
                    if (killsJson != null && !killsJson.isEmpty()) {
                        try {
                            Map<String, Integer> parsed = gson.fromJson(killsJson, STRING_INT_MAP_TYPE);
                            if (parsed != null) kills.putAll(parsed);
                        } catch (Exception e) {
                            plugin.getLogger().fine("Failed to parse kills for " + playerId);
                        }
                    }

                    String favoriteAbility = rs.getString("favorite_ability");
                    long totalPlayTime = rs.getLong("total_play_time");

                    return new AbilityStats(playerId, abilityUses, kills, favoriteAbility, totalPlayTime);
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to load stats for " + playerId, e);
        }

        return null;
    }

    public void saveAll() {
        plugin.getLogger().info("Saving all player stats to database...");

        for (UUID playerId : statsCache.keySet()) {
            saveStats(playerId);
        }

        plugin.getLogger().info("Saved " + statsCache.size() + " players' stats.");
    }

    public void removeFromCache(UUID playerId) {
        statsCache.remove(playerId);
    }

    public void clearCache() {
        statsCache.clear();
    }

    public int getCachedCount() {
        return statsCache.size();
    }

    private void startPeriodicSaveTask() {
        long interval = plugin.getConfigManager().getConfig("config")
                .getLong("async.async-save-interval", 200);

        this.saveTaskId = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            if (statsCache.isEmpty()) return;
            if (!saveInProgress.compareAndSet(false, true)) return;

            try {
                for (UUID playerId : statsCache.keySet()) {
                    saveStats(playerId);
                }
            } finally {
                saveInProgress.set(false);
            }
        }, interval, interval).getTaskId();
    }

    public void cancelPeriodicSaveTask() {
        Bukkit.getScheduler().cancelTask(saveTaskId);
    }
}
