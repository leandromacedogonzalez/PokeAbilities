package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.util.VersionUtils;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class PoisonBombAbility extends Ability implements Listener {

    private static final Set<UUID> trackedProjectiles = new HashSet<>();
    private static boolean registered = false;

    @SuppressWarnings("this-escape")
    public PoisonBombAbility(String id, ConfigManager configManager) {
        super(id, configManager);
        registerListener();
    }

    private void registerListener() {
        if (!registered) {
            PokeAbilities.getInstance().getServer().getPluginManager().registerEvents(this, PokeAbilities.getInstance());
            registered = true;
        }
    }

    public static void resetLazyRegistration() {
        registered = false;
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        Snowball snowball = player.launchProjectile(Snowball.class);
        snowball.setVelocity(player.getLocation().getDirection().multiply(1.2));
        trackedProjectiles.add(snowball.getUniqueId());

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 1.0f, 0.8f);

        new BukkitRunnable() {
            @Override
            public void run() {
                trackedProjectiles.remove(snowball.getUniqueId());
            }
        }.runTaskLater(PokeAbilities.getInstance(), 200L);
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball)) return;
        if (!trackedProjectiles.remove(event.getEntity().getUniqueId())) return;

        Location hitLoc = event.getEntity().getLocation();
        int duration = getCustomOption("duration", 200);
        double radius = getCustomOption("radius", 4.0);
        int amplifier = getCustomOption("amplifier", 1);

        AreaEffectCloud cloud = hitLoc.getWorld().spawn(hitLoc, AreaEffectCloud.class);
        cloud.setDuration(duration);
        cloud.setRadius((float) radius);
        cloud.setRadiusPerTick(0);
        cloud.setRadiusOnUse(0);
        cloud.setWaitTime(10);
        cloud.setReapplicationDelay(20);
        cloud.addCustomEffect(new PotionEffect(PotionEffectType.POISON, duration, amplifier, false, true, true), true);
        cloud.setColor(org.bukkit.Color.fromRGB(70, 180, 70));

        hitLoc.getWorld().spawnParticle(VersionUtils.getEntityEffect(), hitLoc, 60, radius, 1, radius, 0.1);
        hitLoc.getWorld().spawnParticle(VersionUtils.getEntityEffect(), hitLoc, 40, radius, 1, radius, 0.05);
        hitLoc.getWorld().spawnParticle(Particle.ITEM_SLIME, hitLoc, 20, 1, 1, 1, 0.05);

        hitLoc.getWorld().playSound(hitLoc, Sound.ENTITY_SPIDER_HURT, 1.0f, 0.5f);
        hitLoc.getWorld().playSound(hitLoc, Sound.BLOCK_BREWING_STAND_BREW, 1.0f, 1.0f);
    }
}
