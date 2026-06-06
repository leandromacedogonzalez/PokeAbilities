package com.pokebox.pokeabilities.ability.type.pokemon;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.util.VersionUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

public class LucarioAuraAbility extends Ability {

    public LucarioAuraAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void execute(Player player, Player target, AbilityContext context) {
        if (player == null || !player.isOnline()) return;

        int duration = getCustomOption("duration", 200);
        int strengthAmplifier = getCustomOption("strength-amplifier", 1);
        int speedAmplifier = getCustomOption("speed-amplifier", 1);
        int resistanceAmplifier = getCustomOption("resistance-amplifier", 0);

        player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, duration, strengthAmplifier, false, true, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, duration, speedAmplifier, false, true, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, duration, resistanceAmplifier, false, true, true));

        player.sendTitle("§b§lAura activated!", "§7Inner power unleashed...", 10, 40, 20);

        player.sendActionBar(MiniMessage.miniMessage().deserialize("<bold><blue>Aura activated!</blue></bold>"));

        World world = player.getWorld();
        Location origin = player.getLocation();

        world.playSound(origin, Sound.ENTITY_PLAYER_LEVELUP, 1.5f, 0.8f);

        world.spawnParticle(VersionUtils.getEnchantedHit(), origin.add(0, 1, 0), 50, 1.5, 1.5, 1.5, 0);
        world.spawnParticle(Particle.DUST, origin, 30, 1, 1, 1, 0,
                new Particle.DustOptions(Color.fromRGB(0x0000FF), 1.5f));

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead()) {
                    onEnd();
                    this.cancel();
                    return;
                }

                if (ticks >= duration) {
                    onEnd();
                    this.cancel();
                    return;
                }

                Location playerLoc = player.getLocation().add(0, 0.5, 0);
                double auraRadius = 2.0;
                double angle = ticks * 0.05;

                for (int ring = 0; ring < 2; ring++) {
                    double ringOffset = ring * Math.PI;
                    for (int i = 0; i < 8; i++) {
                        double theta = angle + ringOffset + (i * 2 * Math.PI / 8);
                        double yOffset = 1.5 * Math.sin(ticks * 0.08 + ring + i * 0.5) + 1.0;
                        double px = playerLoc.getX() + auraRadius * Math.cos(theta);
                        double pz = playerLoc.getZ() + auraRadius * Math.sin(theta);
                        double py = playerLoc.getY() + yOffset;
                        Location particleLoc = new Location(world, px, py, pz);

                        if (ring == 0) {
                            world.spawnParticle(Particle.END_ROD, particleLoc, 1, 0.02, 0.02, 0.02, 0);
                        } else {
                            world.spawnParticle(Particle.DUST, particleLoc, 1, 0, 0, 0, 0,
                                    new Particle.DustOptions(Color.fromRGB(0x0044FF), 1.0f));
                        }
                    }
                }

                for (int i = 0; i < 3; i++) {
                    double theta = 2 * Math.PI * Math.random();
                    double phi = Math.acos(2 * Math.random() - 1);
                    double r = 1.5;
                    double px = playerLoc.getX() + r * Math.sin(phi) * Math.cos(theta);
                    double py = playerLoc.getY() + r * Math.cos(phi) + 0.5;
                    double pz = playerLoc.getZ() + r * Math.sin(phi) * Math.sin(theta);
                    Location sphereLoc = new Location(world, px, py, pz);
                    world.spawnParticle(Particle.END_ROD, sphereLoc, 1, 0, 0, 0, 0);
                }

                if (ticks % 5 == 0) {
                    world.spawnParticle(VersionUtils.getEnchantedHit(), playerLoc, 3, 0.3, 0.3, 0.3, 0);
                }

                ticks++;
            }

            private void onEnd() {
                player.removePotionEffect(PotionEffectType.STRENGTH);
                player.removePotionEffect(PotionEffectType.SPEED);
                player.removePotionEffect(PotionEffectType.RESISTANCE);

                world.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_NODAMAGE, 1.0f, 0.5f);
                world.spawnParticle(Particle.DUST, player.getLocation().add(0, 1, 0), 30,
                        0.5, 0.5, 0.5, 0,
                        new Particle.DustOptions(Color.fromRGB(0x000044), 1.5f));
            }
        }.runTaskTimer(PokeAbilities.getInstance(), 0L, 1L);
    }
}
