package com.pokebox.pokeabilities.api;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Objects;
import java.util.UUID;

public class AbilityCooldownStartEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID playerId;
    private final String abilityId;
    private int seconds;
    private boolean cancelled;

    public AbilityCooldownStartEvent(UUID playerId, String abilityId, int seconds) {
        this.playerId = Objects.requireNonNull(playerId, "playerId cannot be null");
        this.abilityId = Objects.requireNonNull(abilityId, "abilityId cannot be null");
        this.seconds = Math.max(0, seconds);
        this.cancelled = false;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getAbilityId() {
        return abilityId;
    }

    public int getCooldownSeconds() {
        return seconds;
    }

    public void setCooldownSeconds(int seconds) {
        this.seconds = Math.max(0, seconds);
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
