package com.pokebox.pokeabilities.ability;

import com.pokebox.pokeabilities.model.ActivationType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public record AbilityContext(
        Player player,
        Player target,
        ActivationType activationType,
        ItemStack item,
        long timestamp,
        Map<String, Object> metadata
) {

    public AbilityContext {
        if (player == null) {
            throw new IllegalArgumentException("player cannot be null");
        }
        if (activationType == null) {
            throw new IllegalArgumentException("activationType cannot be null");
        }
        if (timestamp <= 0) {
            timestamp = System.currentTimeMillis();
        }
    }

    public AbilityContext(Player player, ActivationType activationType, ItemStack item) {
        this(player, null, activationType, item, System.currentTimeMillis(), Map.of());
    }

    @SuppressWarnings("unchecked")
    public <T> T getMetadata(String key, T defaultValue) {
        if (metadata == null) return defaultValue;
        Object value = metadata.get(key);
        return value != null ? (T) value : defaultValue;
    }

    public boolean hasTarget() {
        return target != null && target.isOnline();
    }
}
