package com.pokebox.pokeabilities.animation;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.util.VersionUtils;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AnimationManager {

    private static volatile AnimationManager instance;

    private final PokeAbilities plugin;
    private final ConfigManager configManager;
    private final Map<String, Integer> activeAnimations;
    private boolean enabled;

    private AnimationManager() {
        this.plugin = PokeAbilities.getInstance();
        this.configManager = ConfigManager.getInstance();
        this.activeAnimations = new ConcurrentHashMap<>();
        var config = configManager.getConfig("config");
        this.enabled = config == null || config.getBoolean("animations.enabled", config.getBoolean("animation.enabled", true));
        instance = this;
    }

    public static AnimationManager getInstance() {
        if (instance == null) {
            synchronized (AnimationManager.class) {
                if (instance == null) {
                    instance = new AnimationManager();
                }
            }
        }
        return instance;
    }

    public void reload() {
        var config = configManager.getConfig("config");
        this.enabled = config == null || config.getBoolean("animations.enabled", config.getBoolean("animation.enabled", true));
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void playAnimation(Player player, String animationType, Location location, Map<String, Object> params) {
        if (!enabled || player == null || animationType == null || location == null) return;
        AnimationType type;
        try {
            type = AnimationType.valueOf(animationType.toUpperCase());
        } catch (IllegalArgumentException e) {
            return;
        }
        Particle particle = VersionUtils.getFirework();
        if (particle == null) particle = Particle.FLAME;
        if (params != null && params.containsKey("particle")) {
            Object pObj = params.get("particle");
            if (pObj instanceof Particle p) {
                particle = p;
            } else if (pObj instanceof String s) {
                try {
                    particle = Particle.valueOf(s.toUpperCase());
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        int duration = params != null && params.containsKey("duration")
                ? ((Number) params.getOrDefault("duration", 20)).intValue() : 20;
        switch (type) {
            case SWIRL -> {
                int radius = params != null && params.containsKey("radius")
                        ? ((Number) params.get("radius")).intValue() : 2;
                playSwirlEffect(location, particle, duration, radius);
            }
            case SPIRAL -> {
                int radius = params != null && params.containsKey("radius")
                        ? ((Number) params.get("radius")).intValue() : 2;
                double height = params != null && params.containsKey("height")
                        ? ((Number) params.get("height")).doubleValue() : 3.0;
                playSpiralEffect(location, particle, duration, radius, height);
            }
            case BEAM -> {
                Location to = params != null && params.containsKey("target")
                        ? (Location) params.get("target") : player.getLocation().add(0, 10, 0);
                int points = params != null && params.containsKey("points")
                        ? ((Number) params.get("points")).intValue() : 20;
                playBeamEffect(location, to, particle, points);
            }
            case EXPLOSION -> {
                int count = params != null && params.containsKey("count")
                        ? ((Number) params.get("count")).intValue() : 50;
                float power = params != null && params.containsKey("power")
                        ? ((Number) params.get("power")).floatValue() : 1.0f;
                playExplosionEffect(location, particle, count, power);
            }
            case SHOCKWAVE -> {
                int radius = params != null && params.containsKey("radius")
                        ? ((Number) params.get("radius")).intValue() : 3;
                int rings = params != null && params.containsKey("rings")
                        ? ((Number) params.get("rings")).intValue() : 5;
                playShockwaveEffect(location, particle, radius, rings);
            }
            case AURA -> {
                int interval = params != null && params.containsKey("interval")
                        ? ((Number) params.get("interval")).intValue() : 10;
                playAuraEffect(player, particle, duration, interval);
            }
            case CAGE -> {
                int size = params != null && params.containsKey("size")
                        ? ((Number) params.get("size")).intValue() : 2;
                playCageEffect(location, particle, duration, size);
            }
            case CAPTURE -> playCaptureEffect(location, duration);
            case HELIX -> {
                int radius = params != null && params.containsKey("radius")
                        ? ((Number) params.get("radius")).intValue() : 2;
                double height = params != null && params.containsKey("height")
                        ? ((Number) params.get("height")).doubleValue() : 4.0;
                int rotations = params != null && params.containsKey("rotations")
                        ? ((Number) params.get("rotations")).intValue() : 3;
                int points = params != null && params.containsKey("points")
                        ? ((Number) params.get("points")).intValue() : 40;
                playHelixEffect(location, particle, radius, height, rotations, points, duration);
            }
            case BURST -> {
                int count = params != null && params.containsKey("count")
                        ? ((Number) params.get("count")).intValue() : 30;
                playBurstEffect(location, particle, count);
            }
            default -> {
            }
        }
    }

    public void playSwirlEffect(Location center, Particle particle, int ticks, int radius) {
        if (!enabled || center == null || center.getWorld() == null || particle == null) return;
        World world = center.getWorld();
        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (tick >= ticks) {
                    cancel();
                    return;
                }
                double angle = (2 * Math.PI * tick) / ticks;
                double x = radius * Math.cos(angle);
                double z = radius * Math.sin(angle);
                double y = 0.5 + (double) tick / ticks * 2;
                world.spawnParticle(particle, center.clone().add(x, y, z), 1, 0, 0, 0, 0);
                world.spawnParticle(particle, center.clone().add(-x, y, -z), 1, 0, 0, 0, 0);
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    public void playSpiralEffect(Location center, Particle particle, int ticks, int radius, double height) {
        if (!enabled || center == null || center.getWorld() == null || particle == null) return;
        World world = center.getWorld();
        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (tick >= ticks) {
                    cancel();
                    return;
                }
                double progress = (double) tick / ticks;
                double angle = 2 * Math.PI * 3 * progress;
                double y = height * progress;
                double x = radius * Math.cos(angle);
                double z = radius * Math.sin(angle);
                world.spawnParticle(particle, center.clone().add(x, y, z), 1, 0, 0, 0, 0);
                double ox = radius * Math.cos(angle + Math.PI);
                double oz = radius * Math.sin(angle + Math.PI);
                world.spawnParticle(particle, center.clone().add(ox, y, oz), 1, 0, 0, 0, 0);
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    public void playBeamEffect(Location from, Location to, Particle particle, int points) {
        if (!enabled || from == null || to == null || from.getWorld() == null || particle == null) return;
        if (!from.getWorld().equals(to.getWorld())) return;
        World world = from.getWorld();
        int actualPoints = Math.max(2, points);
        new BukkitRunnable() {
            int index = 0;
            @Override
            public void run() {
                if (index > actualPoints) {
                    cancel();
                    return;
                }
                double progress = (double) index / actualPoints;
                Location point = from.clone().add(to.toVector().subtract(from.toVector()).multiply(progress));
                world.spawnParticle(particle, point, 2, 0.2, 0.2, 0.2, 0);
                index++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    public void playExplosionEffect(Location location, Particle particle, int count, float power) {
        if (!enabled || location == null || location.getWorld() == null || particle == null) return;
        World world = location.getWorld();
        world.spawnParticle(particle, location, count, power, power, power, 0.3);
        Particle explosionParticle = VersionUtils.getExplosionParticle();
        if (explosionParticle != null) {
            world.spawnParticle(explosionParticle, location, 1, 0, 0, 0, 0);
        }
    }

    public void playShockwaveEffect(Location center, Particle particle, int radius, int rings) {
        if (!enabled || center == null || center.getWorld() == null || particle == null) return;
        World world = center.getWorld();
        int actualRings = Math.max(1, rings);
        new BukkitRunnable() {
            int ring = 0;
            @Override
            public void run() {
                if (ring >= actualRings) {
                    cancel();
                    return;
                }
                double currentRadius = (double) (ring + 1) / actualRings * radius;
                int particlesPerRing = Math.max(8, (int) (currentRadius * 8));
                for (int i = 0; i < particlesPerRing; i++) {
                    double angle = 2 * Math.PI * i / particlesPerRing;
                    double x = currentRadius * Math.cos(angle);
                    double z = currentRadius * Math.sin(angle);
                    world.spawnParticle(particle, center.clone().add(x, 0, z), 1, 0, 0, 0, 0);
                }
                ring++;
            }
        }.runTaskTimer(plugin, 0L, 3L);
    }

    public void playAuraEffect(Player player, Particle particle, int duration, int interval) {
        if (!enabled || player == null || particle == null) return;
        String taskKey = "aura_" + player.getUniqueId();
        cancelAnimation(taskKey);
        int taskId = new BukkitRunnable() {
            int elapsed = 0;
            @Override
            public void run() {
                if (elapsed >= duration || !player.isOnline()) {
                    cancel();
                    activeAnimations.remove(taskKey);
                    return;
                }
                Location loc = player.getLocation().add(0, 1, 0);
                World world = loc.getWorld();
                if (world == null) return;
                for (int i = 0; i < 8; i++) {
                    double angle = 2 * Math.PI * i / 8;
                    double x = 0.8 * Math.cos(angle);
                    double z = 0.8 * Math.sin(angle);
                    world.spawnParticle(particle, loc.clone().add(x, 0.2, z), 1, 0, 0, 0, 0);
                }
                elapsed += interval;
            }
        }.runTaskTimer(plugin, 0L, interval).getTaskId();
        activeAnimations.put(taskKey, taskId);
    }

    public void playCageEffect(Location center, Particle particle, int duration, int size) {
        if (!enabled || center == null || center.getWorld() == null || particle == null) return;
        World world = center.getWorld();
        int actualSize = Math.max(1, size);
        int totalTicks = Math.max(1, duration);
        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (tick >= totalTicks) {
                    cancel();
                    return;
                }
                for (int i = 0; i < 4; i++) {
                    double angle = Math.PI / 2 * i;
                    double x = actualSize * Math.cos(angle);
                    double z = actualSize * Math.sin(angle);
                    for (int h = 0; h <= actualSize * 2; h++) {
                        world.spawnParticle(particle, center.clone().add(x, h * 0.5, z), 1, 0, 0, 0, 0);
                    }
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    public void playCaptureEffect(Location center, int duration) {
        if (!enabled || center == null || center.getWorld() == null) return;
        World world = center.getWorld();
        int totalTicks = Math.max(1, duration);
        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (tick >= totalTicks) {
                    cancel();
                    return;
                }
                double progress = (double) tick / totalTicks;
                double radius = 1.5 * (1 - progress);
                for (int i = 0; i < 6; i++) {
                    double angle = 2 * Math.PI * i / 6 + tick * 0.3;
                    double x = radius * Math.cos(angle);
                    double z = radius * Math.sin(angle);
                    double y = 0.5 + progress * 1.5;
                    world.spawnParticle(Particle.DUST, center.clone().add(x, y, z), 1,
                            new Particle.DustOptions(Color.RED, 1.0f));
                    world.spawnParticle(Particle.DUST, center.clone().add(-x, y, -z), 1,
                            new Particle.DustOptions(Color.WHITE, 1.0f));
                }
                if (tick == totalTicks - 1 && VersionUtils.getFirework() != null) {
                    world.spawnParticle(VersionUtils.getFirework(), center.clone().add(0, 1, 0), 20, 0.5, 0.5, 0.5, 0.1);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void playHelixEffect(Location center, Particle particle, int radius, double height,
                                  int rotations, int points, int duration) {
        if (!enabled || center == null || center.getWorld() == null || particle == null) return;
        World world = center.getWorld();
        int totalPoints = Math.max(4, points);
        new BukkitRunnable() {
            int tick = 0;
            double elapsed = 0;
            @Override
            public void run() {
                if (elapsed >= duration) {
                    cancel();
                    return;
                }
                for (int i = 0; i < totalPoints / Math.max(1, duration); i++) {
                    double progress = (double) tick / totalPoints;
                    double angle = 2 * Math.PI * rotations * progress;
                    double y = height * progress;
                    double x = radius * Math.cos(angle);
                    double z = radius * Math.sin(angle);
                    world.spawnParticle(particle, center.clone().add(x, y, z), 1, 0, 0, 0, 0);
                    double ox = radius * Math.cos(angle + Math.PI);
                    double oz = radius * Math.sin(angle + Math.PI);
                    world.spawnParticle(particle, center.clone().add(ox, y, oz), 1, 0, 0, 0, 0);
                    tick++;
                }
                elapsed++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void playBurstEffect(Location location, Particle particle, int count) {
        if (!enabled || location == null || location.getWorld() == null || particle == null) return;
        World world = location.getWorld();
        int actualCount = Math.max(1, count);
        for (int i = 0; i < actualCount; i++) {
            double x = (Math.random() - 0.5) * 4;
            double y = (Math.random() - 0.5) * 4;
            double z = (Math.random() - 0.5) * 4;
            Vector dir = new Vector(x, y, z).normalize();
            world.spawnParticle(particle, location.clone().add(dir), 1, 0, 0, 0, 0);
        }
    }

    public void cancelAnimation(String key) {
        if (key == null) return;
        Integer taskId = activeAnimations.remove(key);
        if (taskId != null) {
            Bukkit.getScheduler().cancelTask(taskId);
        }
    }

    public void cancelAllAnimations() {
        for (Integer taskId : activeAnimations.values()) {
            Bukkit.getScheduler().cancelTask(taskId);
        }
        activeAnimations.clear();
    }

    public int getActiveAnimationCount() {
        return activeAnimations.size();
    }
}
