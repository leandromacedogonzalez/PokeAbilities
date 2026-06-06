package com.pokebox.pokeabilities.api;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Objects;
import java.util.UUID;

public class AbilityCooldownEndEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID playerId;
    private final String abilityId;

    public AbilityCooldownEndEvent(UUID playerId, String abilityId) {
        this.playerId = Objects.requireNonNull(playerId, "playerId cannot be null");
        this.abilityId = Objects.requireNonNull(abilityId, "abilityId cannot be null");
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getAbilityId() {
        return abilityId;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
