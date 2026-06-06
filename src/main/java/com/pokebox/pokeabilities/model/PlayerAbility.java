package com.pokebox.pokeabilities.model;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public class PlayerAbility {

    private final UUID playerId;
    private final String abilityId;
    private int amount;
    private long obtainedTime;
    private final AtomicInteger uses;
    private final AtomicInteger kills;

    public PlayerAbility(UUID playerId, String abilityId, int amount, long obtainedTime, int uses, int kills) {
        this.playerId = Objects.requireNonNull(playerId, "playerId cannot be null");
        this.abilityId = Objects.requireNonNull(abilityId, "abilityId cannot be null");
        this.amount = Math.max(0, amount);
        this.obtainedTime = obtainedTime;
        this.uses = new AtomicInteger(Math.max(0, uses));
        this.kills = new AtomicInteger(Math.max(0, kills));
    }

    public PlayerAbility(UUID playerId, String abilityId, int amount) {
        this(playerId, abilityId, amount, System.currentTimeMillis(), 0, 0);
    }

    public PlayerAbility(UUID playerId, String abilityId) {
        this(playerId, abilityId, 1, System.currentTimeMillis(), 0, 0);
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getAbilityId() {
        return abilityId;
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(int amount) {
        this.amount = Math.max(0, amount);
    }

    public long getObtainedTime() {
        return obtainedTime;
    }

    public void setObtainedTime(long obtainedTime) {
        this.obtainedTime = obtainedTime;
    }

    public int getUses() {
        return uses.get();
    }

    public void setUses(int uses) {
        this.uses.set(Math.max(0, uses));
    }

    public int getKills() {
        return kills.get();
    }

    public void setKills(int kills) {
        this.kills.set(Math.max(0, kills));
    }

    public void incrementUses() {
        this.uses.incrementAndGet();
    }

    public void incrementKills() {
        this.kills.incrementAndGet();
    }

    public boolean isExpired(long currentTime, long durationMillis) {
        return durationMillis > 0 && (currentTime - obtainedTime) > durationMillis;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlayerAbility that)) return false;
        return playerId.equals(that.playerId) && abilityId.equals(that.abilityId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(playerId, abilityId);
    }

    @Override
    public String toString() {
        return "PlayerAbility{" +
                "playerId=" + playerId +
                ", abilityId='" + abilityId + '\'' +
                ", amount=" + amount +
                ", uses=" + uses.get() +
                ", kills=" + kills.get() +
                '}';
    }
}
