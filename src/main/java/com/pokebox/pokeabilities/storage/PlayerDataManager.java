package com.pokebox.pokeabilities.storage;

import com.pokebox.pokeabilities.cache.AbilityCache;
import com.pokebox.pokeabilities.database.DatabaseManager;
import com.pokebox.pokeabilities.model.PlayerAbility;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;

public class PlayerDataManager {

    private final AbilityCache cache;
    private final DatabaseManager database;
    private final java.util.logging.Logger logger;

    public PlayerDataManager(AbilityCache cache, DatabaseManager database) {
        this.cache = Objects.requireNonNull(cache, "cache cannot be null");
        this.database = Objects.requireNonNull(database, "database cannot be null");
        this.logger = java.util.logging.Logger.getLogger("PokeAbilities.PlayerData");
    }

    public CompletableFuture<List<PlayerAbility>> loadPlayerAbilities(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");

        List<PlayerAbility> cached = cache.getAbilities(playerId);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }

        return database.queryAsync(() -> {
            List<PlayerAbility> abilities = new ArrayList<>();
            String prefix = database.getTablePrefix();
            String sql = "SELECT uuid, ability_id, amount, obtained_time, uses, kills "
                    + "FROM " + prefix + "player_abilities WHERE uuid = ?";

            try (Connection conn = database.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, playerId.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        PlayerAbility pa = new PlayerAbility(
                                playerId,
                                rs.getString("ability_id"),
                                rs.getInt("amount"),
                                rs.getLong("obtained_time"),
                                rs.getInt("uses"),
                                rs.getInt("kills")
                        );
                        abilities.add(pa);
                    }
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load abilities for " + playerId, e);
                throw new RuntimeException(e);
            }

            if (!abilities.isEmpty()) {
                cache.setAbilities(playerId, abilities);
            }
            return abilities;
        });
    }

    public CompletableFuture<Void> savePlayerAbility(UUID playerId, PlayerAbility ability) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        Objects.requireNonNull(ability, "ability cannot be null");

        cache.addAbility(playerId, ability);

        return database.executeFuture(() -> {
            String prefix = database.getTablePrefix();
            String sql;
            if (database.getType() == com.pokebox.pokeabilities.database.DatabaseType.MYSQL) {
                sql = "INSERT INTO " + prefix + "player_abilities (uuid, ability_id, amount, obtained_time, uses, kills) "
                        + "VALUES (?, ?, ?, ?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE amount = amount + VALUES(amount), "
                        + "uses = GREATEST(uses, VALUES(uses)), "
                        + "kills = GREATEST(kills, VALUES(kills))";
            } else {
                sql = "INSERT INTO " + prefix + "player_abilities (uuid, ability_id, amount, obtained_time, uses, kills) "
                        + "VALUES (?, ?, ?, ?, ?, ?) "
                        + "ON CONFLICT(uuid, ability_id) DO UPDATE SET "
                        + "amount = amount + ?, "
                        + "uses = MAX(uses, ?), "
                        + "kills = MAX(kills, ?)";
            }

            try (Connection conn = database.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, playerId.toString());
                ps.setString(2, ability.getAbilityId().toLowerCase());
                ps.setInt(3, ability.getAmount());
                ps.setLong(4, ability.getObtainedTime());
                ps.setInt(5, ability.getUses());
                ps.setInt(6, ability.getKills());
                if (database.getType() == com.pokebox.pokeabilities.database.DatabaseType.SQLITE) {
                    ps.setInt(7, ability.getAmount());
                    ps.setInt(8, ability.getUses());
                    ps.setInt(9, ability.getKills());
                }
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save ability " + ability.getAbilityId()
                        + " for " + playerId, e);
            }
        });
    }

    public CompletableFuture<Void> savePlayerAbilities(UUID playerId, List<PlayerAbility> abilities) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        Objects.requireNonNull(abilities, "abilities cannot be null");

        if (!abilities.isEmpty()) {
            cache.setAbilities(playerId, abilities);
        }

        return database.executeFuture(() -> {
            String prefix = database.getTablePrefix();
            String sql;
            if (database.getType() == com.pokebox.pokeabilities.database.DatabaseType.MYSQL) {
                sql = "INSERT INTO " + prefix + "player_abilities (uuid, ability_id, amount, obtained_time, uses, kills) "
                        + "VALUES (?, ?, ?, ?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE amount = VALUES(amount), "
                        + "obtained_time = VALUES(obtained_time), "
                        + "uses = VALUES(uses), "
                        + "kills = VALUES(kills)";
            } else {
                sql = "INSERT INTO " + prefix + "player_abilities (uuid, ability_id, amount, obtained_time, uses, kills) "
                        + "VALUES (?, ?, ?, ?, ?, ?) "
                        + "ON CONFLICT(uuid, ability_id) DO UPDATE SET "
                        + "amount = ?, "
                        + "obtained_time = ?, "
                        + "uses = ?, "
                        + "kills = ?";
            }

            try (Connection conn = database.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                for (PlayerAbility ability : abilities) {
                    ps.setString(1, playerId.toString());
                    ps.setString(2, ability.getAbilityId().toLowerCase());
                    ps.setInt(3, ability.getAmount());
                    ps.setLong(4, ability.getObtainedTime());
                    ps.setInt(5, ability.getUses());
                    ps.setInt(6, ability.getKills());
                    if (database.getType() == com.pokebox.pokeabilities.database.DatabaseType.SQLITE) {
                        ps.setInt(7, ability.getAmount());
                        ps.setLong(8, ability.getObtainedTime());
                        ps.setInt(9, ability.getUses());
                        ps.setInt(10, ability.getKills());
                    }
                    ps.addBatch();
                }
                ps.executeBatch();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to batch save abilities for " + playerId, e);
            }
        });
    }

    public CompletableFuture<Void> removePlayerAbility(UUID playerId, String abilityId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        Objects.requireNonNull(abilityId, "abilityId cannot be null");

        String id = abilityId.toLowerCase();
        List<PlayerAbility> cached = cache.getAbilities(playerId);
        if (cached != null) {
            cached.removeIf(pa -> pa.getAbilityId().equals(id));
            if (cached.isEmpty()) {
                cache.remove(playerId);
            } else {
                cache.setAbilities(playerId, cached);
            }
        }

        return database.removePlayerAbilityAsync(playerId, id);
    }

    public CompletableFuture<Void> clearPlayerAbilities(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");

        cache.remove(playerId);
        return database.clearPlayerAbilitiesAsync(playerId);
    }

    public List<PlayerAbility> getCachedAbilities(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        List<PlayerAbility> abilities = cache.getAbilities(playerId);
        if (abilities == null) return Collections.emptyList();
        return abilities;
    }

    public void addAbility(UUID playerId, String abilityId, int amount) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        Objects.requireNonNull(abilityId, "abilityId cannot be null");

        PlayerAbility ability = new PlayerAbility(playerId, abilityId, amount);
        cache.addAbility(playerId, ability);
        database.savePlayerAbilityAsync(playerId, abilityId, amount);
    }

    public void removeAbility(UUID playerId, String abilityId, int amount) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        Objects.requireNonNull(abilityId, "abilityId cannot be null");

        boolean removed = cache.removeAbility(playerId, abilityId, amount);
        if (removed) {
            database.executeFuture(() -> {
                String prefix = database.getTablePrefix();
                try (Connection conn = database.getConnection()) {
                    String updateSql = "UPDATE " + prefix + "player_abilities SET amount = MAX(0, amount - ?) WHERE uuid = ? AND ability_id = ?";
                    try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                        ps.setInt(1, amount);
                        ps.setString(2, playerId.toString());
                        ps.setString(3, abilityId.toLowerCase());
                        ps.executeUpdate();
                    }
                    String deleteSql = "DELETE FROM " + prefix + "player_abilities WHERE uuid = ? AND ability_id = ? AND amount <= 0";
                    try (PreparedStatement ps = conn.prepareStatement(deleteSql)) {
                        ps.setString(1, playerId.toString());
                        ps.setString(2, abilityId.toLowerCase());
                        ps.executeUpdate();
                    }
                } catch (SQLException e) {
                    logger.log(Level.WARNING, "Failed to remove ability amount", e);
                }
            });
        }
    }

    public int getAbilityCount(UUID playerId, String abilityId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        Objects.requireNonNull(abilityId, "abilityId cannot be null");

        List<PlayerAbility> cached = cache.getAbilities(playerId);
        if (cached != null) {
            for (PlayerAbility pa : cached) {
                if (pa.getAbilityId().equalsIgnoreCase(abilityId)) {
                    return pa.getAmount();
                }
            }
            return 0;
        }

        try {
            return database.queryAsync(() -> {
                String prefix = database.getTablePrefix();
                String sql = "SELECT amount FROM " + prefix + "player_abilities WHERE uuid = ? AND ability_id = ?";
                try (Connection conn = database.getConnection();
                     PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, playerId.toString());
                    ps.setString(2, abilityId.toLowerCase());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            return rs.getInt("amount");
                        }
                    }
                } catch (SQLException e) {
                    logger.log(Level.WARNING, "Failed to get ability count", e);
                }
                return 0;
            }).get(3, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            logger.log(Level.WARNING, "Timed out getting ability count for " + playerId, e);
            return 0;
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to get ability count for " + playerId, e);
            return 0;
        }
    }

    public boolean hasAbility(UUID playerId, String abilityId) {
        return getAbilityCount(playerId, abilityId) > 0;
    }
}
