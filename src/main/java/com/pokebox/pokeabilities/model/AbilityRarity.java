package com.pokebox.pokeabilities.model;

public record AbilityRarity(Rarity rarity, int level) {

    public AbilityRarity {
        if (level < 1) {
            throw new IllegalArgumentException("Level must be at least 1");
        }
    }

    public String getDisplayString() {
        return rarity.formatName() + " " + level;
    }

    public String getConfigKey() {
        return rarity.name().toLowerCase() + "_" + level;
    }

    public AbilityRarity nextLevel() {
        return new AbilityRarity(rarity, level + 1);
    }

    public AbilityRarity previousLevel() {
        if (level <= 1) {
            return this;
        }
        return new AbilityRarity(rarity, level - 1);
    }
}
