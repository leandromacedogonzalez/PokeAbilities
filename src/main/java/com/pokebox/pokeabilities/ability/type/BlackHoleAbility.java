package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.util.VersionUtils;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public class BlackHoleAbility extends Ability {

    public BlackHoleAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (player == null || !player.isOnline()) return;

        double radius = getCustomOption("radius", 6.0);
        int duration = getCustomOption("duration", 60);
        double strength = getCustomOption("strength", 0.5);

        Location center;
        if (target != null && target.isOnline()) {
            center = target.getLocation();
        } else {
            center = player.getTargetBlockExact(50) != null
                    ? player.getTargetBlockExact(50).getLocation().add(0.5, 1, 0.5)
                    : player.getLocation().add(player.getLocation().getDirection().multiply(10));
        }

        Location finalCenter = center.clone();
        player.getWorld().playSound(finalCenter, Sound.ENTITY_WITHER_SPAWN, 2.0f, 0.3f);

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (ticks >= duration) {
                    finalCenter.getWorld().spawnParticle(VersionUtils.getFlash(), finalCenter, 1, 0, 0, 0, 0);
                    finalCenter.getWorld().playSound(finalCenter, Sound.ENTITY_ENDER_DRAGON_GROWL, 2.0f, 0.2f);
                    this.cancel();
                    return;
                }

                double progress = (double) ticks / duration;

                for (Entity entity : finalCenter.getWorld().getNearbyEntities(finalCenter, radius, radius, radius)) {
                    if (entity.getType() == EntityType.ITEM
                            || entity.getType() == EntityType.EXPERIENCE_ORB
                            || entity instanceof LivingEntity) {
                        if (entity instanceof Player && ((Player) entity).hasPermission("pokeabilities.bypass.blackhole")) {
                            continue;
                        }

                        Vector direction = finalCenter.toVector().subtract(entity.getLocation().toVector());
                        double distance = direction.length();
                        if (distance < 0.5) {
                            entity.setVelocity(new Vector(0, 0.2, 0));
                            continue;
                        }

                        double pullStrength = strength * (1.0 - (distance / radius));
                        direction.normalize().multiply(Math.max(pullStrength, 0.05));
                        entity.setVelocity(entity.getVelocity().add(direction));
                    }
                }

                double spiralAngle = ticks * 0.3;
                for (int i = 0; i < 3; i++) {
                    double angle = spiralAngle + (i * Math.PI * 2 / 3);
                    double spiralRadius = radius * (1.0 - progress * 0.7);
                    double x = Math.cos(angle) * spiralRadius;
                    double z = Math.sin(angle) * spiralRadius;
                    Location particleLoc = finalCenter.clone().add(x, 0.5 + Math.sin(angle * 2) * 0.5, z);
                    finalCenter.getWorld().spawnParticle(Particle.DRAGON_BREATH, particleLoc, 2, 0.1, 0.1, 0.1, 0.02);
                    finalCenter.getWorld().spawnParticle(Particle.PORTAL, particleLoc, 3, 0.1, 0.1, 0.1, 0.05);
                }

                finalCenter.getWorld().spawnParticle(VersionUtils.getEntityEffect(), finalCenter.clone().add(0, 0.5, 0),
                        5, 0.5, 0.5, 0.5, org.bukkit.Color.fromRGB(80, 0, 80));

                if (ticks % 10 == 0) {
                    finalCenter.getWorld().playSound(finalCenter, Sound.ENTITY_ENDERMAN_SCREAM, 0.5f, 0.3f);
                }

                ticks++;
            }
        }.runTaskTimer(PokeAbilities.getInstance(), 0L, 1L);
    }
}
