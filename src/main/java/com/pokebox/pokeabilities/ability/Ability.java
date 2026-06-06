package com.pokebox.pokeabilities.ability;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.hook.HookManager;
import com.pokebox.pokeabilities.model.ActivationType;
import com.pokebox.pokeabilities.model.Rarity;
import com.pokebox.pokeabilities.util.ItemBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public abstract class Ability {

    private static NamespacedKey abilityKey;

    private static NamespacedKey getAbilityKey() {
        if (abilityKey == null) {
            abilityKey = new NamespacedKey(PokeAbilities.getInstance(), "ability_id");
        }
        return abilityKey;
    }

    protected final String id;
    protected final String name;
    protected final String description;
    protected final Material material;
    protected final String oraxenItemId;
    protected final int customModelData;
    protected final Rarity rarity;
    protected final int cooldownSeconds;
    protected final ActivationType activationType;
    protected final int maxStack;
    protected final Map<String, Object> customOptions;
    protected final boolean enabled;

    protected Ability(String id, ConfigManager configManager) {
        Objects.requireNonNull(id, "id cannot be null");
        Objects.requireNonNull(configManager, "configManager cannot be null");

        FileConfiguration config = configManager.getConfig("abilities");
        if (config == null) {
            throw new IllegalStateException("abilities.yml is not loaded");
        }

        String path = "abilities." + id;
        if (!config.contains(path)) {
            throw new IllegalArgumentException("Ability '" + id + "' not found in abilities.yml");
        }

        this.id = id.toLowerCase();

        String rawName = config.getString(path + ".display-name");
        if (rawName != null && !rawName.isEmpty()) {
            this.name = rawName;
        } else {
            this.name = id;
        }

        String rawDesc = config.getString(path + ".description", "");
        if (rawDesc != null && !rawDesc.isEmpty()) {
            this.description = rawDesc;
        } else {
            this.description = "";
        }

        String materialName = config.getString(path + ".material", "BARRIER");
        Material mat = Material.getMaterial(materialName.toUpperCase());
        this.material = mat != null && mat.isItem() ? mat : Material.BARRIER;

        this.oraxenItemId = config.getString(path + ".oraxen-item", null);

        this.customModelData = config.getInt(path + ".custom-model-data", 0);

        String rarityName = config.getString(path + ".rarity", "COMMON");
        Rarity loadedRarity;
        try {
            loadedRarity = Rarity.valueOf(rarityName.toUpperCase());
        } catch (IllegalArgumentException e) {
            loadedRarity = Rarity.COMMON;
        }
        this.rarity = loadedRarity;

        double cooldown = config.getDouble(path + ".cooldown", 0.0);
        this.cooldownSeconds = (int) Math.max(0, Math.round(cooldown));

        String activationStr = config.getString(path + ".activation", "RIGHT_CLICK");
        ActivationType loadedActivation;
        try {
            loadedActivation = ActivationType.valueOf(activationStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            loadedActivation = ActivationType.RIGHT_CLICK;
        }
        this.activationType = loadedActivation;

        this.maxStack = Math.max(1, config.getInt(path + ".max-stack", 1));
        this.enabled = config.getBoolean(path + ".enabled", true);

        this.customOptions = new HashMap<>();
        for (String key : config.getConfigurationSection(path).getKeys(true)) {
            if (isCustomOption(key)) {
                Object value = config.get(path + "." + key);
                if (value != null) {
                    this.customOptions.put(key, value);
                }
            }
        }
    }

    private boolean isCustomOption(String key) {
        return !key.equalsIgnoreCase("display-name")
                && !key.equalsIgnoreCase("description")
                && !key.equalsIgnoreCase("material")
                && !key.equalsIgnoreCase("oraxen-item")
                && !key.equalsIgnoreCase("custom-model-data")
                && !key.equalsIgnoreCase("rarity")
                && !key.equalsIgnoreCase("cooldown")
                && !key.equalsIgnoreCase("activation")
                && !key.equalsIgnoreCase("max-stack")
                && !key.equalsIgnoreCase("enabled")
                && !key.equalsIgnoreCase("slot");
    }

    public abstract void execute(Player player, Player target, AbilityContext context);

    public boolean canUse(Player player) {
        if (!enabled) return false;
        if (player == null || !player.isOnline()) return false;
        if (player.isDead()) return false;

        PokeAbilities plugin = PokeAbilities.getInstance();

        if (plugin.getHookManager() != null && plugin.getHookManager().isWorldGuardEnabled()) {
            if (!plugin.getHookManager().canUseAbility(player, player.getLocation())) {
                return false;
            }
        }

        return true;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Rarity getRarity() {
        return rarity;
    }

    public int getCooldown() {
        return cooldownSeconds;
    }

    public ActivationType getActivation() {
        return activationType;
    }

    public Material getMaterial() {
        return material;
    }

    public int getCustomModelData() {
        return customModelData;
    }

    public int getMaxStack() {
        return maxStack;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Map<String, Object> getCustomOptions() {
        return Map.copyOf(customOptions);
    }

    @SuppressWarnings("unchecked")
    public <T> T getCustomOption(String key, T defaultValue) {
        Object value = customOptions.get(key);
        if (value == null) return defaultValue;
        try {
            return (T) value;
        } catch (ClassCastException e) {
            return defaultValue;
        }
    }

    public int getCustomOptionInt(String key, int defaultValue) {
        Object value = customOptions.get(key);
        if (value instanceof Number n) return n.intValue();
        if (value instanceof String s) {
            try { return Integer.parseInt(s); } catch (NumberFormatException e) { return defaultValue; }
        }
        return defaultValue;
    }

    public double getCustomOptionDouble(String key, double defaultValue) {
        Object value = customOptions.get(key);
        if (value instanceof Number n) return n.doubleValue();
        if (value instanceof String s) {
            try { return Double.parseDouble(s); } catch (NumberFormatException e) { return defaultValue; }
        }
        return defaultValue;
    }

    public boolean getCustomOptionBoolean(String key, boolean defaultValue) {
        Object value = customOptions.get(key);
        if (value instanceof Boolean b) return b;
        if (value instanceof String s) return Boolean.parseBoolean(s);
        return defaultValue;
    }

    public Component getDisplayName() {
        Component nameComponent;
        if (name != null && !name.isEmpty()) {
            nameComponent = MiniMessage.miniMessage().deserialize(name);
        } else {
            nameComponent = Component.text(id);
        }
        return nameComponent.colorIfAbsent(rarity.getColor()).decoration(TextDecoration.ITALIC, false);
    }

    public Component getDisplayNameWithRarity() {
        return rarity.formatName()
                .append(Component.text(" "))
                .append(getDisplayName());
    }

    public List<Component> getLore() {
        List<Component> lore = new ArrayList<>();

        if (description != null && !description.isEmpty()) {
            lore.add(Component.text(""));
            lore.add(MiniMessage.miniMessage().deserialize(description)
                    .colorIfAbsent(net.kyori.adventure.text.format.TextColor.color(0xAAAAAA))
                    .decoration(TextDecoration.ITALIC, false));
        }

        lore.add(Component.text(""));
        lore.add(Component.text("Rarity: ").color(net.kyori.adventure.text.format.TextColor.color(0x888888))
                .decoration(TextDecoration.ITALIC, false)
                .append(rarity.formatName()));

        lore.add(Component.text("Activation: ").color(net.kyori.adventure.text.format.TextColor.color(0x888888))
                .decoration(TextDecoration.ITALIC, false)
                .append(Component.text(activationType.name())
                        .color(net.kyori.adventure.text.format.TextColor.color(0xFFFF55))));

        if (cooldownSeconds > 0) {
            lore.add(Component.text("Cooldown: ").color(net.kyori.adventure.text.format.TextColor.color(0x888888))
                    .decoration(TextDecoration.ITALIC, false)
                    .append(Component.text(cooldownSeconds + "s")
                            .color(net.kyori.adventure.text.format.TextColor.color(0x55FFFF))));
        }

        return lore;
    }

    public ItemStack createItem(int amount) {
        int stackAmount = Math.max(1, Math.min(amount, maxStack));
        ItemStack item;

        if (oraxenItemId != null && !oraxenItemId.isEmpty()) {
            HookManager hm = HookManager.getInstance();
            if (hm != null && hm.isOraxenEnabled()) {
                item = hm.getOraxenHook().getItemById(oraxenItemId)
                        .map(i -> i.asQuantity(stackAmount))
                        .orElseGet(() -> new ItemStack(material, stackAmount));
            } else {
                item = new ItemStack(material, stackAmount);
            }
        } else {
            item = new ItemStack(material, stackAmount);
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        meta.displayName(getDisplayName());
        meta.lore(getLore());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE,
                ItemFlag.HIDE_ENCHANTS);
        if (ItemBuilder.getHideSpecificsFlag() != null) {
            meta.addItemFlags(ItemBuilder.getHideSpecificsFlag());
        }

        if (rarity.isGlow()) {
            try {
                meta.setEnchantmentGlintOverride(true);
            } catch (NoSuchMethodError e) {
                try {
                    meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
                } catch (Exception ignored) {
                }
            }
        }

        if (customModelData > 0) {
            meta.setCustomModelData(customModelData);
        }

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(getAbilityKey(), PersistentDataType.STRING, id);

        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createItem() {
        return createItem(1);
    }

    public static Optional<Ability> fromItemStack(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return Optional.empty();
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return Optional.empty();

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String abilityId = pdc.get(getAbilityKey(), PersistentDataType.STRING);

        if (abilityId == null || abilityId.isEmpty()) {
            return Optional.empty();
        }

        AbilityRegistry registry = AbilityRegistry.getInstance();
        if (registry == null) return Optional.empty();

        return Optional.ofNullable(registry.getAbility(abilityId));
    }

    public static boolean isAbilityItem(ItemStack item) {
        return fromItemStack(item).isPresent();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Ability ability)) return false;
        return id.equals(ability.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Ability{" +
                "id='" + id + '\'' +
                ", rarity=" + rarity +
                ", activation=" + activationType +
                ", enabled=" + enabled +
                '}';
    }
}
