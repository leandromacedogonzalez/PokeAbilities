package com.pokebox.pokeabilities.api;

import com.pokebox.pokeabilities.ability.Ability;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Objects;

public class AbilityRegisterEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final Ability ability;
    private boolean cancelled;

    public AbilityRegisterEvent(Ability ability) {
        this.ability = Objects.requireNonNull(ability, "ability cannot be null");
        this.cancelled = false;
    }

    public Ability getAbility() {
        return ability;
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
