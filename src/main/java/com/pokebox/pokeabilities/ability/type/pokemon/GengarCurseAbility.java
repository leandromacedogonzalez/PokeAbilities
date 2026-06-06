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

public class GengarCurseAbility extends Ability {

    public GengarCurseAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void execute(Player player, Player target, AbilityContext context) {
        if (target == null || !target.isOnline()) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("error.no-target");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        int duration = getCustomOption("duration", 120);
        int weaknessAmplifier = getCustomOption("weakness-amplifier", 1);
        int slownessAmplifier = getCustomOption("slowness-amplifier", 1);
        int blindnessAmplifier = getCustomOption("blindness-amplifier", 0);

        World world = target.getWorld();
        Location targetLoc = target.getLocation();

        target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, duration, weaknessAmplifier, false, true, true));
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, duration, slownessAmplifier, false, true, true));
        target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, duration, blindnessAmplifier, false, true, true));

        target.sendTitle("§5§lYou've been cursed!", "§7Darkness consumes you...", 10, 60, 10);

        world.playSound(targetLoc, Sound.ENTITY_GHAST_SCREAM, 1.5f, 0.5f);
        world.playSound(targetLoc, Sound.ENTITY_WITHER_AMBIENT, 1.0f, 0.8f);

        world.spawnParticle(VersionUtils.getEntityEffect(), targetLoc.add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0,
                new Particle.DustOptions(Color.fromRGB(0x4A0080), 1.5f));

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!target.isOnline() || target.isDead()) {
                    playEndEffects();
                    this.cancel();
                    return;
                }

                if (ticks >= duration) {
                    playEndEffects();
                    this.cancel();
                    return;
                }

                if (ticks > 0 && ticks % 20 == 0) {
                    target.damage(2.0);
                    world.playSound(target.getLocation(), Sound.ENTITY_WITHER_HURT, 0.5f, 0.7f);
                }

                Location loc = target.getLocation().add(0, 1.5, 0);
                double angle = ticks * 0.15;
                for (int i = 0; i < 3; i++) {
                    double theta = angle + (i * 2 * Math.PI / 3);
                    double radius = 0.8;
                    double px = loc.getX() + radius * Math.cos(theta);
                    double pz = loc.getZ() + radius * Math.sin(theta);
                    double py = loc.getY() + 0.3 * Math.sin(ticks * 0.2 + i);
                    Location particleLoc = new Location(world, px, py, pz);

                    world.spawnParticle(VersionUtils.getEntityEffect(), particleLoc, 0,
                            (double) (0x4A) / 255.0,
                            (double) (0x00) / 255.0,
                            (double) (0x80) / 255.0,
                            1.0);
                }

                if (ticks % 10 == 0) {
                    world.spawnParticle(Particle.WITCH, target.getLocation().add(0, 0.5, 0),
                            5, 0.3, 0.3, 0.3, 0);
                }

                ticks++;
            }

            private void playEndEffects() {
                if (target.isOnline()) {
                    target.removePotionEffect(PotionEffectType.WEAKNESS);
                    target.removePotionEffect(PotionEffectType.SLOWNESS);
                    target.removePotionEffect(PotionEffectType.BLINDNESS);
                }
                world.playSound(target.getLocation(), Sound.ENTITY_WITHER_DEATH, 1.0f, 0.5f);
                world.spawnParticle(Particle.WITCH, target.getLocation().add(0, 1, 0),
                        30, 0.5, 0.5, 0.5, 0.5);
            }
        }.runTaskTimer(PokeAbilities.getInstance(), 0L, 1L);
    }
}
