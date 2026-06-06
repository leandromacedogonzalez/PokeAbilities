package com.pokebox.pokeabilities.cooldown;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityRegistry;
import com.pokebox.pokeabilities.database.DatabaseManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class CooldownManager {

    private static CooldownManager instance;

    private final PokeAbilities plugin;
    private final Map<UUID, Map<String, Long>> cooldowns;
    private final Map<UUID, Long> globalCooldowns;
    private boolean persistenceEnabled;
    private int cleanupTaskId;

    @SuppressWarnings("this-escape")
    public CooldownManager(PokeAbilities plugin) {
        this.plugin = plugin;
        this.cooldowns = new ConcurrentHashMap<>();
        this.globalCooldowns = new ConcurrentHashMap<>();
        this.persistenceEnabled = true;
        instance = this;

        loadFromDatabase();
        startCleanupTask();
    }

    public static CooldownManager getInstance() {
        return instance;
    }

    public void setCooldown(UUID playerId, String abilityId, int seconds) {
        if (playerId == null || abilityId == null) return;
        if (canBypassCooldown(playerId)) return;

        String id = abilityId.toLowerCase();
        long expiry = System.currentTimeMillis() + (Math.max(0, seconds) * 1000L);

        cooldowns.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>()).put(id, expiry);

        if (persistenceEnabled) {
            DatabaseManager db = plugin.getDatabaseManager();
            if (db != null && db.isInitialized()) {
                db.saveCooldownAsync(playerId, id, expiry);
            }
        }
    }

    public void setCooldown(UUID playerId, String abilityId) {
        Ability ability = AbilityRegistry.getInstance().getAbility(abilityId);
        if (ability == null) {
            setCooldown(playerId, abilityId, 0);
            return;
        }
        int baseCooldown = ability.getCooldown();
        double modifier = ability.getRarity().getCooldownModifier();
        int modified = (int) Math.round(baseCooldown * modifier);
        setCooldown(playerId, abilityId, modified);
    }

    public void setGlobalCooldown(UUID playerId, int seconds) {
        if (playerId == null) return;
        if (canBypassCooldown(playerId)) return;

        long expiry = System.currentTimeMillis() + (Math.max(0, seconds) * 1000L);
        globalCooldowns.put(playerId, expiry);
    }

    public long getRemainingCooldown(UUID playerId, String abilityId) {
        if (playerId == null || abilityId == null) return 0;
        if (canBypassCooldown(playerId)) return 0;

        Map<String, Long> playerCooldowns = cooldowns.get(playerId);
        if (playerCooldowns == null) return 0;

        Long expiry = playerCooldowns.get(abilityId.toLowerCase());
        if (expiry == null) return 0;

        long remaining = expiry - System.currentTimeMillis();
        if (remaining <= 0) {
            playerCooldowns.remove(abilityId.toLowerCase());
            if (playerCooldowns.isEmpty()) {
                cooldowns.remove(playerId);
            }
            return 0;
        }

        return remaining / 1000L;
    }

    public long getRemainingGlobalCooldown(UUID playerId) {
        if (playerId == null) return 0;
        if (canBypassCooldown(playerId)) return 0;

        Long expiry = globalCooldowns.get(playerId);
        if (expiry == null) return 0;

        long remaining = expiry - System.currentTimeMillis();
        if (remaining <= 0) {
            globalCooldowns.remove(playerId);
            return 0;
        }

        return remaining / 1000L;
    }

    public boolean hasCooldown(UUID playerId, String abilityId) {
        return getRemainingCooldown(playerId, abilityId) > 0;
    }

    public boolean hasGlobalCooldown(UUID playerId) {
        return getRemainingGlobalCooldown(playerId) > 0;
    }

    public void removeCooldown(UUID playerId, String abilityId) {
        if (playerId == null || abilityId == null) return;

        Map<String, Long> playerCooldowns = cooldowns.get(playerId);
        if (playerCooldowns != null) {
            playerCooldowns.remove(abilityId.toLowerCase());
            if (playerCooldowns.isEmpty()) {
                cooldowns.remove(playerId);
            }
        }

        if (persistenceEnabled) {
            DatabaseManager db = plugin.getDatabaseManager();
            if (db != null && db.isInitialized()) {
                db.executeFuture(() -> {
                    String prefix = db.getTablePrefix();
                    String sql = "DELETE FROM " + prefix + "cooldowns WHERE uuid = ? AND ability_id = ?";
                    try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                        ps.setString(1, playerId.toString());
                        ps.setString(2, abilityId.toLowerCase());
                        ps.executeUpdate();
                    } catch (SQLException e) {
                        plugin.getLogger().log(Level.WARNING, "Failed to remove cooldown from DB", e);
                    }
                });
            }
        }
    }

    public void clearPlayerCooldowns(UUID playerId) {
        if (playerId == null) return;

        cooldowns.remove(playerId);
        globalCooldowns.remove(playerId);

        if (persistenceEnabled) {
            DatabaseManager db = plugin.getDatabaseManager();
            if (db != null && db.isInitialized()) {
                db.executeFuture(() -> {
                    String prefix = db.getTablePrefix();
                    String sql = "DELETE FROM " + prefix + "cooldowns WHERE uuid = ?";
                    try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                        ps.setString(1, playerId.toString());
                        ps.executeUpdate();
                    } catch (SQLException e) {
                        plugin.getLogger().log(Level.WARNING, "Failed to clear cooldowns from DB", e);
                    }
                });
            }
        }
    }

    public void clearAll() {
        cooldowns.clear();
        globalCooldowns.clear();

        if (persistenceEnabled) {
            DatabaseManager db = plugin.getDatabaseManager();
            if (db != null && db.isInitialized()) {
                db.executeFuture(() -> {
                    String prefix = db.getTablePrefix();
                    try (Connection conn = db.getConnection();
                         PreparedStatement ps = conn.prepareStatement("DELETE FROM " + prefix + "cooldowns")) {
                        ps.executeUpdate();
                    } catch (SQLException e) {
                        plugin.getLogger().log(Level.WARNING, "Failed to clear all cooldowns from DB", e);
                    }
                });
            }
        }
    }

    public Map<String, Long> getPlayerCooldowns(UUID playerId) {
        Map<String, Long> playerCooldowns = cooldowns.get(playerId);
        if (playerCooldowns == null) return Collections.emptyMap();
        return Collections.unmodifiableMap(playerCooldowns);
    }

    public void saveCooldowns(DatabaseManager db) {
        if (db == null || !db.isInitialized()) return;

        plugin.getLogger().fine("Saving cooldowns to database...");
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Map<String, Long>> playerEntry : cooldowns.entrySet()) {
            UUID playerId = playerEntry.getKey();
            for (Map.Entry<String, Long> cooldownEntry : playerEntry.getValue().entrySet()) {
                if (cooldownEntry.getValue() > now) {
                    db.saveCooldownAsync(playerId, cooldownEntry.getKey(), cooldownEntry.getValue());
                }
            }
        }
    }

    public void loadCooldowns(DatabaseManager db) {
        if (db == null || !db.isInitialized()) return;

        plugin.getLogger().info("Loading cooldowns from database...");
        String prefix = db.getTablePrefix();
        String sql = "SELECT uuid, ability_id, expiry FROM " + prefix + "cooldowns WHERE expiry > ?";

        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, System.currentTimeMillis());
            try (ResultSet rs = ps.executeQuery()) {
                int loaded = 0;
                while (rs.next()) {
                    UUID playerId = UUID.fromString(rs.getString("uuid"));
                    String abilityId = rs.getString("ability_id");
                    long expiry = rs.getLong("expiry");

                    cooldowns.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>())
                            .put(abilityId, expiry);
                    loaded++;
                }
                plugin.getLogger().info("Loaded " + loaded + " active cooldowns.");
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to load cooldowns from database", e);
        }
    }

    public void saveToDatabase() {
        saveCooldowns(plugin.getDatabaseManager());
    }

    public void loadFromDatabase() {
        DatabaseManager db = plugin.getDatabaseManager();
        if (db != null && db.isInitialized()) {
            loadCooldowns(db);
        }
    }

    public void setPersistenceEnabled(boolean persistenceEnabled) {
        this.persistenceEnabled = persistenceEnabled;
    }

    public boolean isPersistenceEnabled() {
        return persistenceEnabled;
    }

    public boolean canBypassCooldown(UUID playerId) {
        if (playerId == null) return false;
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()) return false;
        return player.hasPermission("pokeabilities.cooldown.bypass")
                || player.hasPermission("pokeabilities.cooldown.*");
    }

    private void startCleanupTask() {
        this.cleanupTaskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long now = System.currentTimeMillis();
            int removed = 0;

            var entryIter = cooldowns.entrySet().iterator();
            while (entryIter.hasNext()) {
                Map.Entry<UUID, Map<String, Long>> playerEntry = entryIter.next();
                Map<String, Long> playerCooldowns = playerEntry.getValue();

                playerCooldowns.values().removeIf(expiry -> expiry <= now);

                if (playerCooldowns.isEmpty()) {
                    entryIter.remove();
                }
                removed += playerCooldowns.size();
            }

            globalCooldowns.values().removeIf(expiry -> expiry <= now);

            if (persistenceEnabled) {
                DatabaseManager db = plugin.getDatabaseManager();
                if (db != null && db.isInitialized()) {
                    db.deleteExpiredCooldownsAsync();
                }
            }

            if (removed > 0) {
                plugin.getLogger().fine("Cleaned " + removed + " expired cooldown entries.");
            }
        }, 600L, 600L).getTaskId();
    }

    public void cancelCleanupTask() {
        Bukkit.getScheduler().cancelTask(cleanupTaskId);
    }
}
