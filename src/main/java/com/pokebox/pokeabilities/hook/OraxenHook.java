package com.pokebox.pokeabilities.hook;

import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class OraxenHook {

    private static final Logger LOGGER = Logger.getLogger("PokeAbilities");

    public OraxenHook() {
    }

    public Optional<ItemStack> getItemById(String id) {
        if (id == null || id.isEmpty()) return Optional.empty();
        try {
            Class<?> cls = Class.forName("io.th0rgal.oraxen.api.OraxenItems");
            Object result = cls.getMethod("getItemById", String.class).invoke(null, id);
            return Optional.ofNullable((ItemStack) result);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to get Oraxen item by id: " + id, e);
            return Optional.empty();
        }
    }

    public Optional<String> getIdByItem(ItemStack item) {
        if (item == null || item.isEmpty()) return Optional.empty();
        try {
            Class<?> cls = Class.forName("io.th0rgal.oraxen.api.OraxenItems");
            Object result = cls.getMethod("getIdByItem", ItemStack.class).invoke(null, item);
            if (result instanceof String s && !s.isEmpty()) {
                return Optional.of(s);
            }
            return Optional.empty();
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public boolean exists(String id) {
        if (id == null || id.isEmpty()) return false;
        try {
            Class<?> cls = Class.forName("io.th0rgal.oraxen.api.OraxenItems");
            Object result = cls.getMethod("exists", String.class).invoke(null, id);
            return result instanceof Boolean && (Boolean) result;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isOraxenItem(ItemStack item) {
        return getIdByItem(item).isPresent();
    }
}
