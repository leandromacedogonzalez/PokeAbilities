package com.pokebox.pokeabilities.util;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityRegistry;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class ItemBuilder {

    private static final NamespacedKey ABILITY_KEY = new NamespacedKey(
            PokeAbilities.getInstance(), "ability_id");

    private static final ItemFlag HIDE_SPECIFICS_FLAG;

    static {
        ItemFlag flag;
        try {
            flag = ItemFlag.valueOf("HIDE_ADDITIONAL_TOOLTIP");
        } catch (IllegalArgumentException e) {
            try {
                flag = ItemFlag.valueOf("HIDE_ITEM_SPECIFICS");
            } catch (IllegalArgumentException e2) {
                flag = null;
            }
        }
        HIDE_SPECIFICS_FLAG = flag;
    }

    public static ItemFlag getHideSpecificsFlag() {
        return HIDE_SPECIFICS_FLAG;
    }

    private Material material;
    private Component displayName;
    private List<Component> lore;
    private int amount;
    private int durability;
    private int customModelData;
    private boolean glow;
    private boolean unbreakable;
    private List<ItemFlag> flags;
    private final Map<String, String> nbtData;

    public ItemBuilder(Material material) {
        this.material = material;
        this.amount = 1;
        this.durability = -1;
        this.customModelData = -1;
        this.glow = false;
        this.unbreakable = false;
        this.flags = new ArrayList<>();
        this.lore = new ArrayList<>();
        this.nbtData = new HashMap<>();
    }

    public ItemBuilder material(Material material) {
        this.material = material;
        return this;
    }

    public ItemBuilder name(Component name) {
        this.displayName = name;
        return this;
    }

    public ItemBuilder name(String miniMessage) {
        this.displayName = MiniMessage.miniMessage().deserialize(miniMessage);
        return this;
    }

    public ItemBuilder lore(List<Component> lore) {
        this.lore = lore != null ? new ArrayList<>(lore) : new ArrayList<>();
        return this;
    }

    public ItemBuilder lore(Component... loreLines) {
        this.lore = new ArrayList<>(Arrays.asList(loreLines));
        return this;
    }

    public ItemBuilder addLore(Component line) {
        this.lore.add(line);
        return this;
    }

    public ItemBuilder amount(int amount) {
        this.amount = Math.max(1, amount);
        return this;
    }

    public ItemBuilder durability(int durability) {
        this.durability = durability;
        return this;
    }

    public ItemBuilder customModelData(int customModelData) {
        this.customModelData = customModelData;
        return this;
    }

    public ItemBuilder glow(boolean glow) {
        this.glow = glow;
        return this;
    }

    public ItemBuilder unbreakable(boolean unbreakable) {
        this.unbreakable = unbreakable;
        return this;
    }

    public ItemBuilder flags(ItemFlag... itemFlags) {
        this.flags.addAll(Arrays.asList(itemFlags));
        return this;
    }

    public ItemBuilder nbt(String key, String value) {
        this.nbtData.put(key, value);
        return this;
    }

    public ItemStack build() {
        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        if (displayName != null) {
            meta.displayName(displayName);
        }

        if (!lore.isEmpty()) {
            meta.lore(lore);
        }

        if (durability >= 0) {
            try {
                if (meta instanceof org.bukkit.inventory.meta.Damageable dmg) {
                    dmg.setDamage(durability);
                }
            } catch (NoSuchMethodError | Exception ignored) {
            }
        }

        if (customModelData >= 0) {
            meta.setCustomModelData(customModelData);
        }

        if (glow) {
            try {
                meta.setEnchantmentGlintOverride(true);
            } catch (NoSuchMethodError e) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            }
        }

        if (unbreakable) {
            meta.setUnbreakable(true);
        }

        if (!flags.isEmpty()) {
            meta.addItemFlags(flags.toArray(new ItemFlag[0]));
        }

        if (!nbtData.isEmpty()) {
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            for (Map.Entry<String, String> entry : nbtData.entrySet()) {
                NamespacedKey key = new NamespacedKey(PokeAbilities.getInstance(), entry.getKey());
                pdc.set(key, PersistentDataType.STRING, entry.getValue());
            }
        }

        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack fromAbility(Ability ability, int amount) {
        return ability.createItem(amount);
    }

    public static boolean isAbilityItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        return pdc.has(ABILITY_KEY, PersistentDataType.STRING);
    }

    public static Optional<Ability> getAbilityFromItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return Optional.empty();
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return Optional.empty();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String abilityId = pdc.get(ABILITY_KEY, PersistentDataType.STRING);
        if (abilityId == null || abilityId.isEmpty()) return Optional.empty();
        AbilityRegistry registry = AbilityRegistry.getInstance();
        if (registry == null) return Optional.empty();
        return Optional.ofNullable(registry.getAbility(abilityId));
    }

    public static ItemBuilder from(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return new ItemBuilder(Material.AIR);
        }
        ItemBuilder builder = new ItemBuilder(item.getType());
        builder.amount = item.getAmount();
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (meta.hasDisplayName()) {
                builder.displayName = meta.displayName();
            }
            if (meta.hasLore()) {
                builder.lore = meta.lore();
            }
            if (meta.hasCustomModelData()) {
                builder.customModelData = meta.getCustomModelData();
            }
            builder.unbreakable = meta.isUnbreakable();
        }
        return builder;
    }
}
