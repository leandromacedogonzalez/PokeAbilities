package com.pokebox.pokeabilities.particle;

import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.util.VersionUtils;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Objects;

public class ParticleEffect {

    private final Particle particle;
    private final int count;
    private final double speed;
    private final double offsetX;
    private final double offsetY;
    private final double offsetZ;
    private final String shape;
    private final Color color;
    private final boolean enabled;

    public ParticleEffect(Particle particle, int count, double speed,
                          double offsetX, double offsetY, double offsetZ,
                          String shape, Color color, boolean enabled) {
        this.particle = Objects.requireNonNull(particle, "particle cannot be null");
        this.count = Math.max(0, count);
        this.speed = Math.max(0, speed);
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
        this.shape = shape != null ? shape.toUpperCase() : "NONE";
        this.color = color;
        this.enabled = enabled;
    }

    public ParticleEffect(ConfigurationSection section) {
        Objects.requireNonNull(section, "section cannot be null");
        String particleName = section.getString("particle", "FIREWORK");
        Particle parsedParticle;
        try {
            parsedParticle = Particle.valueOf(particleName.toUpperCase());
        } catch (IllegalArgumentException e) {
            parsedParticle = VersionUtils.getFirework();
        }
        this.particle = parsedParticle;
        this.count = Math.max(0, section.getInt("count", 1));
        this.speed = Math.max(0, section.getDouble("speed", 0.0));
        this.offsetX = section.getDouble("offset-x", 0.0);
        this.offsetY = section.getDouble("offset-y", 0.0);
        this.offsetZ = section.getDouble("offset-z", 0.0);
        this.shape = section.getString("shape", "NONE").toUpperCase();
        this.enabled = section.getBoolean("enabled", true);
        Color parsedColor = null;
        if (section.contains("color")) {
            String colorStr = section.getString("color");
            if (colorStr != null && !colorStr.isEmpty()) {
                try {
                    if (colorStr.startsWith("#")) {
                        parsedColor = Color.fromRGB(Integer.parseInt(colorStr.substring(1), 16));
                    } else {
                        String[] rgb = colorStr.split(",");
                        if (rgb.length == 3) {
                            parsedColor = Color.fromRGB(
                                    Integer.parseInt(rgb[0].trim()),
                                    Integer.parseInt(rgb[1].trim()),
                                    Integer.parseInt(rgb[2].trim()));
                        }
                    }
                } catch (Exception e) {
                }
            }
        }
        this.color = parsedColor;
    }

    public static ParticleEffect load(String path, ConfigManager config) {
        Objects.requireNonNull(path, "path cannot be null");
        Objects.requireNonNull(config, "config cannot be null");
        ConfigurationSection section = config.getConfig("particles").getConfigurationSection(path);
        if (section == null) return null;
        return new ParticleEffect(section);
    }

    public void spawn(Location location) {
        if (!enabled || location == null || location.getWorld() == null) return;
        World world = location.getWorld();
        if (particle == Particle.DUST && color != null) {
            world.spawnParticle(particle, location, count, offsetX, offsetY, offsetZ, speed,
                    new Particle.DustOptions(color, 1.0f));
        } else {
            world.spawnParticle(particle, location, count, offsetX, offsetY, offsetZ, speed);
        }
    }

    public void spawn(Location location, Player target) {
        if (!enabled || location == null || location.getWorld() == null) return;
        if (target == null) {
            spawn(location);
            return;
        }
        World world = location.getWorld();
        if (particle == Particle.DUST && color != null) {
            target.spawnParticle(particle, location, count, offsetX, offsetY, offsetZ, speed,
                    new Particle.DustOptions(color, 1.0f));
        } else {
            target.spawnParticle(particle, location, count, offsetX, offsetY, offsetZ, speed);
        }
    }

    public void spawnLine(Location from, Location to) {
        if (!enabled || from == null || to == null || from.getWorld() == null) return;
        if (!from.getWorld().equals(to.getWorld())) return;
        World world = from.getWorld();
        double distance = from.distance(to);
        if (distance < 0.1) {
            spawn(from);
            return;
        }
        int points = Math.max(2, (int) (distance * 2));
        Vector step = to.toVector().subtract(from.toVector()).normalize().multiply(distance / points);
        for (int i = 0; i <= points; i++) {
            Location point = from.clone().add(step.clone().multiply(i));
            if (particle == Particle.DUST && color != null) {
                world.spawnParticle(particle, point, 1, 0, 0, 0, 0,
                        new Particle.DustOptions(color, 1.0f));
            } else {
                world.spawnParticle(particle, point, 1, 0, 0, 0, 0);
            }
        }
    }

    public void spawnShape(Location center, int points) {
        if (!enabled || center == null || center.getWorld() == null) return;
        World world = center.getWorld();
        int actualPoints = Math.max(3, points);
        switch (shape) {
            case "CIRCLE":
            case "RING":
                for (int i = 0; i < actualPoints; i++) {
                    double angle = 2 * Math.PI * i / actualPoints;
                    double x = offsetX * Math.cos(angle);
                    double z = offsetZ * Math.sin(angle);
                    Location loc = center.clone().add(x, offsetY, z);
                    if (particle == Particle.DUST && color != null) {
                        world.spawnParticle(particle, loc, 1, 0, 0, 0, 0,
                                new Particle.DustOptions(color, 1.0f));
                    } else {
                        world.spawnParticle(particle, loc, 1, 0, 0, 0, 0);
                    }
                }
                break;
            case "SPHERE":
                for (int i = 0; i < actualPoints; i++) {
                    double theta = Math.random() * 2 * Math.PI;
                    double phi = Math.acos(2 * Math.random() - 1);
                    double x = offsetX * Math.sin(phi) * Math.cos(theta);
                    double y = offsetY * Math.cos(phi);
                    double z = offsetZ * Math.sin(phi) * Math.sin(theta);
                    Location loc = center.clone().add(x, y, z);
                    if (particle == Particle.DUST && color != null) {
                        world.spawnParticle(particle, loc, 1, 0, 0, 0, 0,
                                new Particle.DustOptions(color, 1.0f));
                    } else {
                        world.spawnParticle(particle, loc, 1, 0, 0, 0, 0);
                    }
                }
                break;
            case "HELIX":
                int rotations = Math.max(1, (int) (actualPoints / 10.0));
                for (int i = 0; i < actualPoints; i++) {
                    double progress = (double) i / actualPoints;
                    double angle = 2 * Math.PI * rotations * progress;
                    double x = offsetX * Math.cos(angle);
                    double z = offsetZ * Math.sin(angle);
                    double y = offsetY * progress - offsetY / 2;
                    Location loc = center.clone().add(x, y, z);
                    if (particle == Particle.DUST && color != null) {
                        world.spawnParticle(particle, loc, 1, 0, 0, 0, 0,
                                new Particle.DustOptions(color, 1.0f));
                    } else {
                        world.spawnParticle(particle, loc, 1, 0, 0, 0, 0);
                    }
                }
                break;
            default:
                spawn(center);
                break;
        }
    }

    public Particle getParticle() { return particle; }
    public int getCount() { return count; }
    public double getSpeed() { return speed; }
    public double getOffsetX() { return offsetX; }
    public double getOffsetY() { return offsetY; }
    public double getOffsetZ() { return offsetZ; }
    public String getShape() { return shape; }
    public Color getColor() { return color; }
    public boolean isEnabled() { return enabled; }
}
