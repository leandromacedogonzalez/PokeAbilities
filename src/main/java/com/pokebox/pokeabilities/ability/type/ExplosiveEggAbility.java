package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.util.VersionUtils;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Egg;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class ExplosiveEggAbility extends Ability implements Listener {

    private static final Set<UUID> trackedEggs = new HashSet<>();
    private static boolean registered = false;

    @SuppressWarnings("this-escape")
    public ExplosiveEggAbility(String id, ConfigManager configManager) {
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
        Egg egg = player.launchProjectile(Egg.class);
        egg.setVelocity(player.getLocation().getDirection().multiply(1.5));
        trackedEggs.add(egg.getUniqueId());

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_EGG_THROW, 1.0f, 1.0f);

        new BukkitRunnable() {
            @Override
            public void run() {
                trackedEggs.remove(egg.getUniqueId());
            }
        }.runTaskLater(PokeAbilities.getInstance(), 200L);
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (event.getEntity().getType() != EntityType.EGG) return;
        if (!trackedEggs.remove(event.getEntity().getUniqueId())) return;

        Location hitLoc = event.getEntity().getLocation();

        boolean blockDamage = getCustomOption("block-damage", false);
        float explosionPower = ((Number) getCustomOption("explosion-power", 3.0f)).floatValue();

        if (blockDamage) {
            hitLoc.getWorld().createExplosion(hitLoc, explosionPower, false, true);
        } else {
            hitLoc.getWorld().createExplosion(hitLoc, explosionPower, false, false);
        }

        Particle explosionParticle = VersionUtils.getExplosionParticle();
        if (explosionParticle != null) {
            hitLoc.getWorld().spawnParticle(explosionParticle, hitLoc, 3, 2, 2, 2, 0);
        }
        hitLoc.getWorld().spawnParticle(Particle.FLAME, hitLoc, 50, 1.5, 1.5, 1.5, 0.1);
        hitLoc.getWorld().spawnParticle(Particle.LAVA, hitLoc, 20, 1, 1, 1, 0.05);
        if (VersionUtils.getCampfireCosySmoke() != null) {
            hitLoc.getWorld().spawnParticle(VersionUtils.getCampfireCosySmoke(), hitLoc, 30, 1, 1, 1, 0.05);
        }

        hitLoc.getWorld().playSound(hitLoc, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.8f);
        hitLoc.getWorld().playSound(hitLoc, Sound.ENTITY_CREEPER_PRIMED, 1.5f, 1.2f);
    }
}
