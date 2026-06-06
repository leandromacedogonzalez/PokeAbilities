package com.pokebox.pokeabilities.api;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Objects;
import java.util.UUID;

public class AbilityRemoveEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID playerId;
    private final String abilityId;
    private int amount;
    private boolean cancelled;

    public AbilityRemoveEvent(UUID playerId, String abilityId, int amount) {
        this.playerId = Objects.requireNonNull(playerId, "playerId cannot be null");
        this.abilityId = Objects.requireNonNull(abilityId, "abilityId cannot be null");
        this.amount = Math.max(1, amount);
        this.cancelled = false;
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
        this.amount = Math.max(1, amount);
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
