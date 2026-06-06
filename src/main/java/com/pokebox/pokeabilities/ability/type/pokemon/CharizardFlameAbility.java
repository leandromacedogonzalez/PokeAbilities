package com.pokebox.pokeabilities.ability.type.pokemon;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

public class CharizardFlameAbility extends Ability {

    public CharizardFlameAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (player == null || !player.isOnline()) return;

        double range = getCustomOption("range", 8.0);
        double damage = getCustomOption("damage", 4.0);
        int fireDuration = getCustomOption("fire-duration", 60);
        double angleDegrees = getCustomOption("angle", 30.0);
        double angleRadians = Math.toRadians(angleDegrees);

        World world = player.getWorld();
        Location origin = player.getEyeLocation();
        Vector direction = origin.getDirection().normalize();

        world.playSound(origin, Sound.ENTITY_BLAZE_SHOOT, 1.5f, 0.8f);

        Set<LivingEntity> hitEntities = new HashSet<>();

        double stepSize = 0.5;
        int steps = (int) (range / stepSize);

        for (int i = 1; i <= steps; i++) {
            double dist = i * stepSize;
            Location checkLoc = origin.clone().add(direction.clone().multiply(dist));

            double coneRadius = dist * Math.tan(angleRadians);

            for (double dx = -coneRadius; dx <= coneRadius; dx += coneRadius / 2) {
                for (double dy = -coneRadius; dy <= coneRadius; dy += coneRadius / 2) {
                    if (dx * dx + dy * dy > coneRadius * coneRadius) continue;

                    Vector offset = new Vector(dx, dy, 0);
                    offset = rotateVector(offset, direction);

                    Location particleLoc = checkLoc.clone().add(offset);
                    if (particleLoc.getBlock().getType().isSolid()) continue;

                    world.spawnParticle(Particle.FLAME, particleLoc, 1, 0.1, 0.1, 0.1, 0.02);
                    world.spawnParticle(Particle.LAVA, particleLoc, 1, 0.05, 0.05, 0.05, 0.01);

                    if (Math.random() < 0.3) {
                        world.spawnParticle(Particle.LARGE_SMOKE, particleLoc, 1, 0.1, 0.1, 0.1, 0.02);
                    }
                }
            }

            double checkRadius = coneRadius + 0.5;
            for (Entity entity : world.getNearbyEntities(checkLoc, checkRadius, checkRadius, checkRadius)) {
                if (entity.equals(player)) continue;
                if (!(entity instanceof LivingEntity living)) continue;
                if (hitEntities.contains(living)) continue;

                if (!isInCone(origin, direction, living.getLocation(), angleRadians, range)) continue;
                if (living.getLocation().distance(origin) > range) continue;

                hitEntities.add(living);
                living.damage(damage, player);
                living.setFireTicks(fireDuration);
            }
        }

        new BukkitRunnable() {
            int ticks = 0;
            final int totalTicks = 15;

            @Override
            public void run() {
                if (ticks >= totalTicks) {
                    this.cancel();
                    return;
                }

                double progress = (double) (ticks + 1) / totalTicks;
                double currentRange = range * progress;

                for (int i = 0; i < 5; i++) {
                    double dist = currentRange * (0.3 + 0.7 * Math.random());
                    double coneRadius = dist * Math.tan(angleRadians) * Math.random();
                    double angle = 2 * Math.PI * Math.random();

                    double dx = coneRadius * Math.cos(angle);
                    double dy = coneRadius * Math.sin(angle);

                    Vector offset = new Vector(dx, dy, 0);
                    offset = rotateVector(offset, direction);

                    Location particleLoc = origin.clone().add(direction.clone().multiply(dist)).add(offset);
                    if (!particleLoc.getBlock().getType().isSolid()) {
                        world.spawnParticle(Particle.FLAME, particleLoc, 1, 0, 0, 0, 0);
                        world.spawnParticle(Particle.LAVA, particleLoc, 1, 0, 0, 0, 0);
                    }
                }

                ticks++;
            }
        }.runTaskTimer(PokeAbilities.getInstance(), 0L, 1L);
    }

    private Vector rotateVector(Vector vec, Vector direction) {
        Vector normalizedDir = direction.clone().normalize();
        if (Math.abs(normalizedDir.getY()) > 0.99) {
            if (normalizedDir.getY() > 0) {
                return new Vector(vec.getX(), vec.getZ(), vec.getY());
            } else {
                return new Vector(vec.getX(), -vec.getZ(), -vec.getY());
            }
        }

        Vector up = new Vector(0, 1, 0);
        Vector axis = normalizedDir.clone().crossProduct(up).normalize();
        double angle = Math.acos(normalizedDir.dot(up));

        return vec.clone().rotateAroundAxis(axis, -angle);
    }

    private boolean isInCone(Location origin, Vector direction, Location target, double angleRadians, double range) {
        Vector toTarget = target.toVector().subtract(origin.toVector());
        double dist = toTarget.length();
        if (dist > range || dist < 0.1) return false;

        Vector dirToTarget = toTarget.normalize();
        double dot = direction.dot(dirToTarget);

        return dot >= Math.cos(angleRadians);
    }
}
