package com.pokebox.pokeabilities.util;

import org.bukkit.Particle;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class VersionUtils {

    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();

    public static Particle getExplosionParticle() {
        return resolve("EXPLOSION", "EXPLOSION_LARGE", "EXPLOSION_NORMAL");
    }

    public static Particle getEntityEffect() {
        return resolve("ENTITY_EFFECT", "SPELL_MOB");
    }

    public static Particle getFirework() {
        return resolve("FIREWORK", "FIREWORKS_SPARK");
    }

    public static Particle getInstantEffect() {
        return resolve("INSTANT_EFFECT", "SPELL_INSTANT");
    }

    public static Particle getEnchant() {
        return resolve("ENCHANT", "ENCHANTMENT_TABLE");
    }

    public static Particle getCampfireCosySmoke() {
        return resolve("CAMPFIRE_COSY_SMOKE");
    }

    public static Particle getEnchantedHit() {
        return resolve("ENCHANTED_HIT");
    }

    public static Particle getElectricSpark() {
        return resolve("ELECTRIC_SPARK");
    }

    public static Particle getFlash() {
        return resolve("FLASH");
    }

    public static Particle getSnowflake() {
        return resolve("SNOWFLAKE");
    }

    private static Particle resolve(String primary, String... fallbacks) {
        String cached = CACHE.get(primary);
        if (cached != null) {
            Particle p = tryValueOf(cached);
            if (p != null) return p;
        }
        Particle p = tryValueOf(primary);
        if (p != null) {
            CACHE.put(primary, primary);
            return p;
        }
        for (String fb : fallbacks) {
            p = tryValueOf(fb);
            if (p != null) {
                CACHE.put(primary, fb);
                return p;
            }
        }
        return Particle.FLAME;
    }

    private static Particle tryValueOf(String name) {
        try {
            return Particle.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private VersionUtils() {
    }
}
