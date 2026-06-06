package com.pokebox.pokeabilities.util;

import com.pokebox.pokeabilities.PokeAbilities;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;

public class ParticleUtils {

    private ParticleUtils() {
    }

    public static void spawnParticle(Location location, Particle particle, int count,
                                     double offsetX, double offsetY, double offsetZ, double speed) {
        if (location == null || location.getWorld() == null || particle == null) return;
        location.getWorld().spawnParticle(particle, location, count, offsetX, offsetY, offsetZ, speed);
    }

    public static void spawnParticle(Player player, Particle particle, int count,
                                     double offsetX, double offsetY, double offsetZ, double speed) {
        if (player == null || particle == null) return;
        spawnParticle(player.getLocation(), particle, count, offsetX, offsetY, offsetZ, speed);
    }

    public static void spawnColoredParticle(Location location, Color color, int count) {
        if (location == null || location.getWorld() == null || color == null) return;
        location.getWorld().spawnParticle(
                Particle.DUST,
                location,
                count,
                0, 0, 0,
                0,
                new Particle.DustOptions(color, 1.0f));
    }

    public static void spawnColoredParticle(Location location, Color color, float size) {
        if (location == null || location.getWorld() == null || color == null) return;
        location.getWorld().spawnParticle(
                Particle.DUST,
                location,
                1,
                0, 0, 0,
                0,
                new Particle.DustOptions(color, size));
    }

    public static void spawnLine(Location from, Location to, Particle particle, int pointsPerBlock) {
        if (from == null || to == null || from.getWorld() == null || particle == null) return;
        if (!from.getWorld().equals(to.getWorld())) return;

        World world = from.getWorld();
        double distance = from.distance(to);
        int points = Math.max(1, (int) (distance * pointsPerBlock));

        Vector step = to.toVector().subtract(from.toVector()).normalize().multiply(distance / points);

        for (int i = 0; i <= points; i++) {
            Location point = from.clone().add(step.clone().multiply(i));
            world.spawnParticle(particle, point, 1, 0, 0, 0, 0);
        }
    }

    public static void spawnSphere(Location center, double radius, Particle particle,
                                   int count, boolean outline) {
        if (center == null || center.getWorld() == null || particle == null) return;

        World world = center.getWorld();
        int points = Math.max(count, 10);

        if (outline) {
            int rings = (int) Math.max(4, radius * 4);
            int particlesPerRing = Math.max(8, points / rings);

            for (int i = 0; i < rings; i++) {
                double phi = Math.PI * i / rings;
                double y = radius * Math.cos(phi);
                double ringRadius = radius * Math.sin(phi);

                for (int j = 0; j < particlesPerRing; j++) {
                    double theta = 2 * Math.PI * j / particlesPerRing;
                    double x = ringRadius * Math.cos(theta);
                    double z = ringRadius * Math.sin(theta);
                    world.spawnParticle(particle, center.clone().add(x, y, z), 1, 0, 0, 0, 0);
                }
            }
        } else {
            for (int i = 0; i < points; i++) {
                double theta = Math.random() * 2 * Math.PI;
                double phi = Math.acos(2 * Math.random() - 1);
                double x = radius * Math.sin(phi) * Math.cos(theta);
                double y = radius * Math.cos(phi);
                double z = radius * Math.sin(phi) * Math.sin(theta);
                world.spawnParticle(particle, center.clone().add(x, y, z), 1, 0, 0, 0, 0);
            }
        }
    }

    public static void spawnHelix(Location center, double radius, double height,
                                  int rotations, int points, Particle particle) {
        if (center == null || center.getWorld() == null || particle == null) return;

        World world = center.getWorld();
        int totalPoints = rotations * points;

        for (int i = 0; i < totalPoints; i++) {
            double progress = (double) i / totalPoints;
            double angle = 2 * Math.PI * rotations * progress;
            double y = height * progress - height / 2;
            double x = radius * Math.cos(angle);
            double z = radius * Math.sin(angle);

            world.spawnParticle(particle, center.clone().add(x, y, z), 1, 0, 0, 0, 0);

            double oppositeAngle = angle + Math.PI;
            double ox = radius * Math.cos(oppositeAngle);
            double oz = radius * Math.sin(oppositeAngle);
            world.spawnParticle(particle, center.clone().add(ox, y, oz), 1, 0, 0, 0, 0);
        }
    }

    public static void spawnRing(Location center, double radius, Particle particle, int points) {
        if (center == null || center.getWorld() == null || particle == null) return;

        World world = center.getWorld();
        int actualPoints = Math.max(points, 4);

        for (int i = 0; i < actualPoints; i++) {
            double angle = 2 * Math.PI * i / actualPoints;
            double x = radius * Math.cos(angle);
            double z = radius * Math.sin(angle);
            world.spawnParticle(particle, center.clone().add(x, 0, z), 1, 0, 0, 0, 0);
        }
    }

    public static void spawnCone(Location origin, Vector direction, double range,
                                 double angle, Particle particle, int count) {
        if (origin == null || origin.getWorld() == null || direction == null || particle == null) return;

        World world = origin.getWorld();
        Vector dir = direction.clone().normalize();
        double cosAngle = Math.cos(Math.toRadians(angle));

        for (int i = 0; i < count; i++) {
            double distance = Math.random() * range;
            Vector randomOffset = new Vector(
                    Math.random() - 0.5,
                    Math.random() - 0.5,
                    Math.random() - 0.5
            ).normalize().multiply(distance * Math.tan(Math.toRadians(angle)));

            Vector point = dir.clone().multiply(distance).add(randomOffset);

            if (point.angle(dir) <= Math.toRadians(angle)) {
                world.spawnParticle(particle, origin.clone().add(point), 1, 0, 0, 0, 0);
            }
        }
    }

    public static void spawnBurst(Location center, Particle particle, int count) {
        if (center == null || center.getWorld() == null || particle == null) return;

        World world = center.getWorld();
        for (int i = 0; i < count; i++) {
            double x = (Math.random() - 0.5) * 2;
            double y = (Math.random() - 0.5) * 2;
            double z = (Math.random() - 0.5) * 2;
            Vector dir = new Vector(x, y, z).normalize();
            world.spawnParticle(particle, center.clone().add(dir), 1, 0, 0, 0, 0);
        }
    }

    public static void spawnTrail(Location from, Location to, Particle particle, int count) {
        if (from == null || to == null || from.getWorld() == null || particle == null) return;
        if (!from.getWorld().equals(to.getWorld())) return;

        World world = from.getWorld();
        double totalDistance = from.distance(to);
        if (totalDistance < 0.1) return;

        int steps = Math.max(count, 1);
        Vector step = to.toVector().subtract(from.toVector()).normalize()
                .multiply(totalDistance / steps);

        for (int i = 0; i <= steps; i++) {
            Location point = from.clone().add(step.clone().multiply(i));
            world.spawnParticle(particle, point, 1, 0, 0, 0, 0);
        }
    }

    public static void spawnBlockBreak(Location location, org.bukkit.Material material) {
        if (location == null || location.getWorld() == null || material == null) return;
        location.getWorld().spawnParticle(
                Particle.BLOCK,
                location,
                20,
                0.3, 0.3, 0.3,
                material.createBlockData());
    }

    public static void spawnAreaEffect(Location center, double radius, Particle particle, int count) {
        if (center == null || center.getWorld() == null || particle == null) return;

        List<Location> points = LocationUtils.getSphere(center, radius, true);
        for (Location point : points) {
            if (Math.random() < (double) count / points.size()) {
                center.getWorld().spawnParticle(particle, point, 1, 0, 0, 0, 0);
            }
        }
    }
}
