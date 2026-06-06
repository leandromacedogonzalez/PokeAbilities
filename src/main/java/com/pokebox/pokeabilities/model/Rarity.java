package com.pokebox.pokeabilities.model;

import com.pokebox.pokeabilities.config.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;

public enum Rarity {

    COMMON,
    UNCOMMON,
    RARE,
    EPIC,
    LEGENDARY,
    MYTHIC,
    POKEMON;

    private volatile Component displayName;
    private volatile TextColor color;
    private volatile boolean glow;
    private volatile Material material;
    private volatile int customModelData;
    private volatile Sound sound;
    private volatile double dropChance;
    private volatile double cooldownModifier;

    Rarity() {
        this.displayName = Component.text(name());
        this.color = TextColor.color(0xFFFFFF);
        this.glow = false;
        this.material = Material.BARRIER;
        this.customModelData = 0;
        this.sound = Sound.ENTITY_EXPERIENCE_ORB_PICKUP;
        this.dropChance = 0.0;
        this.cooldownModifier = 1.0;
    }

    @SuppressWarnings("deprecation")
    public static void fromConfig(ConfigManager configManager) {
        FileConfiguration config = configManager.getConfig("rarities");
        if (config == null) return;

        for (Rarity rarity : values()) {
            String path = "rarities." + rarity.name();
            if (!config.contains(path)) continue;

            rarity.displayName = MiniMessage.miniMessage().deserialize(
                    config.getString(path + ".display-name", rarity.name()));

            String hexColor = config.getString(path + ".color", "#FFFFFF");
            try {
                rarity.color = TextColor.fromHexString(hexColor);
            } catch (IllegalArgumentException e) {
                rarity.color = TextColor.color(0xFFFFFF);
            }

            rarity.glow = config.getBoolean(path + ".glow", false);

            String materialName = config.getString(path + ".material", "BARRIER");
            Material mat = Material.getMaterial(materialName.toUpperCase());
            if (mat != null && mat.isItem()) {
                rarity.material = mat;
            } else {
                rarity.material = Material.BARRIER;
            }

            rarity.customModelData = config.getInt(path + ".custom-model-data", 0);

            String soundName = config.getString(path + ".sound", "ENTITY_EXPERIENCE_ORB_PICKUP");
            try {
                rarity.sound = Sound.valueOf(soundName.toUpperCase());
            } catch (IllegalArgumentException e) {
                rarity.sound = Sound.ENTITY_EXPERIENCE_ORB_PICKUP;
            }

            rarity.dropChance = config.getDouble(path + ".drop-chance", 0.0);

            rarity.cooldownModifier = config.getDouble(path + ".cooldown-modifier", 1.0);
        }
    }

    public Component getDisplayName() {
        return displayName;
    }

    public TextColor getColor() {
        return color;
    }

    public boolean isGlow() {
        return glow;
    }

    public Material getMaterial() {
        return material;
    }

    public int getCustomModelData() {
        return customModelData;
    }

    public Sound getSound() {
        return sound;
    }

    public double getDropChance() {
        return dropChance;
    }

    public double getCooldownModifier() {
        return cooldownModifier;
    }

    public Component formatName() {
        return displayName.color(color);
    }
}
