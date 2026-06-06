package com.pokebox.pokeabilities.ability.type.pokemon;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.util.VersionUtils;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PikachuShockAbility extends Ability {

    private static final Map<UUID, Float> stunnedPlayers = new ConcurrentHashMap<>();

    public PikachuShockAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (player == null || !player.isOnline()) return;

        double radius = getCustomOption("radius", 5.0);
        double damage = getCustomOption("damage", 6.0);
        int stunDuration = getCustomOption("stun-duration", 40);

        World world = player.getWorld();
        Location origin = player.getLocation();

        try {
            world.playSound(origin, Sound.valueOf("ENTITY_LIGHTNING_BOLT_THUNDER"), 2.0f, 0.8f);
        } catch (IllegalArgumentException e1) {
            try {
                world.playSound(origin, Sound.valueOf("ENTITY_LIGHTNINGBOLT_THUNDER"), 2.0f, 0.8f);
            } catch (IllegalArgumentException ignored) {}
        }
        try {
            world.playSound(origin, Sound.valueOf("ENTITY_LIGHTNING_BOLT_IMPACT"), 1.5f, 1.0f);
        } catch (IllegalArgumentException e1) {
            try {
                world.playSound(origin, Sound.valueOf("ENTITY_LIGHTNINGBOLT_IMPACT"), 1.5f, 1.0f);
            } catch (IllegalArgumentException ignored) {}
        }

        for (Entity entity : world.getNearbyEntities(origin, radius, radius, radius)) {
            if (entity.equals(player)) continue;
            if (!(entity instanceof LivingEntity living)) continue;

            double dist = entity.getLocation().distance(origin);
            if (dist > radius) continue;

            living.damage(damage, player);

            float originalSpeed;
            if (entity instanceof Player p) {
                originalSpeed = p.getWalkSpeed();
                stunnedPlayers.put(p.getUniqueId(), originalSpeed);
                p.setWalkSpeed(0f);

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        Float restoredSpeed = stunnedPlayers.remove(p.getUniqueId());
                        if (restoredSpeed != null) {
                            p.setWalkSpeed(restoredSpeed);
                        }
                    }
                }.runTaskLater(PokeAbilities.getInstance(), stunDuration);
            } else {
                living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, stunDuration, 2, false, true, true));
            }

            world.spawnParticle(VersionUtils.getElectricSpark(), entity.getLocation().add(0, 1, 0),
                    15, 0.5, 0.5, 0.5, 0.1);
            world.spawnParticle(Particle.DUST, entity.getLocation().add(0, 1, 0),
                    8, 0.3, 0.3, 0.3, 0,
                    new Particle.DustOptions(Color.YELLOW, 1.0f));
        }

        new BukkitRunnable() {
            int ticks = 0;
            final int totalTicks = 20;

            @Override
            public void run() {
                if (ticks >= totalTicks) {
                    this.cancel();
                    return;
                }

                double progress = (double) ticks / totalTicks;
                double ringRadius = radius * progress;

                for (int i = 0; i < 12; i++) {
                    double angle = 2 * Math.PI * i / 12;
                    double x = origin.getX() + ringRadius * Math.cos(angle);
                    double z = origin.getZ() + ringRadius * Math.sin(angle);
                    double y = origin.getY() + 0.5 + Math.sin(ticks * 0.5 + i) * 0.5;
                    Location particleLoc = new Location(world, x, y, z);

                    world.spawnParticle(Particle.DUST, particleLoc, 1, 0, 0, 0, 0,
                            new Particle.DustOptions(Color.YELLOW, 1.5f));
                    world.spawnParticle(Particle.DUST, particleLoc, 1, 0, 0, 0, 0,
                            new Particle.DustOptions(Color.WHITE, 1.2f));
                    world.spawnParticle(VersionUtils.getElectricSpark(), particleLoc, 1, 0.1, 0.1, 0.1, 0);
                }

                ticks += 2;
            }
        }.runTaskTimer(PokeAbilities.getInstance(), 0L, 2L);

        world.spawnParticle(VersionUtils.getFlash(), origin, 1, 0, 0, 0, 0);
        world.spawnParticle(VersionUtils.getElectricSpark(), origin, 30, radius * 0.5, radius * 0.5, radius * 0.5, 0.2);
    }

    public static void resetStunnedPlayers() {
        for (Map.Entry<UUID, Float> entry : stunnedPlayers.entrySet()) {
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p != null && p.isOnline()) {
                p.setWalkSpeed(entry.getValue());
            }
        }
        stunnedPlayers.clear();
    }
}
