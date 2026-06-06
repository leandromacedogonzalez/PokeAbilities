package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.util.VersionUtils;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class RocketAbility extends Ability {

    private static final Set<UUID> fallDamageImmune = new HashSet<>();

    public RocketAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (player == null || !player.isOnline()) return;

        double power = getCustomOption("power", 3.0);
        double horizontal = getCustomOption("horizontal", 0.5);

        Vector direction = player.getLocation().getDirection();
        direction.setY(0);
        if (direction.lengthSquared() > 0) {
            direction.normalize();
        }
        Vector velocity = direction.multiply(horizontal).setY(power);
        player.setVelocity(velocity);

        fallDamageImmune.add(player.getUniqueId());

        Particle explosionParticle = VersionUtils.getExplosionParticle();
        if (explosionParticle != null) {
            player.getWorld().spawnParticle(explosionParticle, player.getLocation(), 5, 0.5, 0.5, 0.5, 0);
        }

        if (VersionUtils.getFirework() != null) {
            player.getWorld().spawnParticle(VersionUtils.getFirework(), player.getLocation().add(0, 0.5, 0),
                    40, 0.3, 0.3, 0.3, 0.1);
        }
        player.getWorld().spawnParticle(Particle.FLAME, player.getLocation().add(0, 0.5, 0),
                30, 0.2, 0.2, 0.2, 0.05);
        if (VersionUtils.getCampfireCosySmoke() != null) {
            player.getWorld().spawnParticle(VersionUtils.getCampfireCosySmoke(), player.getLocation().add(0, 0.5, 0),
                    20, 0.3, 0.3, 0.3, 0.02);
        }

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.5f, 0.8f);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.6f);

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead()) {
                    fallDamageImmune.remove(player.getUniqueId());
                    this.cancel();
                    return;
                }

                if (ticks >= 60) {
                    fallDamageImmune.remove(player.getUniqueId());
                    this.cancel();
                    return;
                }

                if (ticks < 20) {
                    player.getWorld().spawnParticle(Particle.FLAME, player.getLocation().add(0, -0.5, 0),
                            5, 0.2, 0.1, 0.2, 0.02);
                    player.getWorld().spawnParticle(Particle.SMOKE, player.getLocation().add(0, -0.5, 0),
                            3, 0.2, 0.1, 0.2, 0.01);
                }

                ticks++;
            }
        }.runTaskTimer(PokeAbilities.getInstance(), 0L, 1L);

        new BukkitRunnable() {
            @Override
            public void run() {
                fallDamageImmune.remove(player.getUniqueId());
            }
        }.runTaskLater(PokeAbilities.getInstance(), 60L);

        String msg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.rocket.used");
        if (msg != null && !msg.isEmpty()) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
        }
    }

    public static boolean hasFallDamageImmunity(UUID playerId) {
        return fallDamageImmune.contains(playerId);
    }

    public static void removeFallDamageImmunity(UUID playerId) {
        fallDamageImmune.remove(playerId);
    }
}
