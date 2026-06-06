package com.pokebox.pokeabilities.model;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class AbilityStats {

    private final UUID playerId;
    private final Map<String, Integer> abilityUses;
    private final Map<String, Integer> killsWithAbility;
    private String favoriteAbility;
    private long totalPlayTime;

    public AbilityStats(UUID playerId) {
        this.playerId = Objects.requireNonNull(playerId, "playerId cannot be null");
        this.abilityUses = new ConcurrentHashMap<>();
        this.killsWithAbility = new ConcurrentHashMap<>();
        this.favoriteAbility = null;
        this.totalPlayTime = 0;
    }

    public AbilityStats(UUID playerId, Map<String, Integer> abilityUses,
                        Map<String, Integer> killsWithAbility,
                        String favoriteAbility, long totalPlayTime) {
        this.playerId = Objects.requireNonNull(playerId, "playerId cannot be null");
        this.abilityUses = new ConcurrentHashMap<>(abilityUses != null ? abilityUses : new ConcurrentHashMap<>());
        this.killsWithAbility = new ConcurrentHashMap<>(killsWithAbility != null ? killsWithAbility : new ConcurrentHashMap<>());
        this.favoriteAbility = favoriteAbility;
        this.totalPlayTime = Math.max(0, totalPlayTime);
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public Map<String, Integer> getAbilityUses() {
        return Collections.unmodifiableMap(abilityUses);
    }

    public Map<String, Integer> getKillsWithAbility() {
        return Collections.unmodifiableMap(killsWithAbility);
    }

    public String getFavoriteAbility() {
        if (favoriteAbility != null) return favoriteAbility;
        return computeFavoriteAbility();
    }

    public void setFavoriteAbility(String favoriteAbility) {
        this.favoriteAbility = favoriteAbility;
    }

    public long getTotalPlayTime() {
        return totalPlayTime;
    }

    public void setTotalPlayTime(long totalPlayTime) {
        this.totalPlayTime = Math.max(0, totalPlayTime);
    }

    public void recordUse(String abilityId) {
        Objects.requireNonNull(abilityId, "abilityId cannot be null");
        abilityUses.merge(abilityId, 1, Integer::sum);
        updateFavorite();
    }

    public void recordKill(String abilityId) {
        Objects.requireNonNull(abilityId, "abilityId cannot be null");
        killsWithAbility.merge(abilityId, 1, Integer::sum);
        updateFavorite();
    }

    public int getTotalUses() {
        return abilityUses.values().stream().mapToInt(Integer::intValue).sum();
    }

    public int getTotalKills() {
        return killsWithAbility.values().stream().mapToInt(Integer::intValue).sum();
    }

    public int getAbilityUses(String abilityId) {
        return abilityUses.getOrDefault(abilityId, 0);
    }

    public int getAbilityKills(String abilityId) {
        return killsWithAbility.getOrDefault(abilityId, 0);
    }

    public void addPlayTime(long delta) {
        if (delta > 0) {
            this.totalPlayTime += delta;
        }
    }

    public void reset() {
        abilityUses.clear();
        killsWithAbility.clear();
        favoriteAbility = null;
        totalPlayTime = 0;
    }

    private void updateFavorite() {
        String newFavorite = computeFavoriteAbility();
        if (newFavorite != null) {
            this.favoriteAbility = newFavorite;
        }
    }

    private String computeFavoriteAbility() {
        return abilityUses.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    public AbilityStats copy() {
        return new AbilityStats(playerId, new ConcurrentHashMap<>(abilityUses),
                new ConcurrentHashMap<>(killsWithAbility), favoriteAbility, totalPlayTime);
    }
}
