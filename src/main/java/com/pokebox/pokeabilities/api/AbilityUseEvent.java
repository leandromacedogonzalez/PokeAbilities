package com.pokebox.pokeabilities.api;

import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Objects;

public class AbilityUseEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final Player target;
    private final Ability ability;
    private final AbilityContext context;
    private boolean cancelled;

    public AbilityUseEvent(Player player, Player target, Ability ability, AbilityContext context) {
        this.player = Objects.requireNonNull(player, "player cannot be null");
        this.target = target;
        this.ability = Objects.requireNonNull(ability, "ability cannot be null");
        this.context = Objects.requireNonNull(context, "context cannot be null");
        this.cancelled = false;
    }

    public Player getPlayer() {
        return player;
    }

    public Player getTarget() {
        return target;
    }

    public Ability getAbility() {
        return ability;
    }

    public AbilityContext getContext() {
        return context;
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
