package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.util.VersionUtils;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

public class LightningStrikeAbility extends Ability {

    public LightningStrikeAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (player == null || !player.isOnline()) return;

        Location strikeLocation;
        boolean damage = getCustomOption("damage", false);

        if (target != null && target.isOnline()) {
            strikeLocation = target.getLocation();
        } else {
            RayTraceResult result = player.rayTraceBlocks(100.0);
            if (result != null && result.getHitBlock() != null) {
                strikeLocation = result.getHitBlock().getLocation().add(0.5, 1, 0.5);
            } else {
                strikeLocation = player.getTargetBlockExact(100) != null
                        ? player.getTargetBlockExact(100).getLocation().add(0.5, 1, 0.5)
                        : player.getLocation().add(player.getLocation().getDirection().multiply(30));
            }
        }

        World world = strikeLocation.getWorld();
        if (world == null) return;

        if (damage) {
            world.strikeLightning(strikeLocation);
        } else {
            world.strikeLightningEffect(strikeLocation);
        }

        world.spawnParticle(VersionUtils.getElectricSpark(), strikeLocation, 40, 1.5, 1.5, 1.5, 0.1);
        world.spawnParticle(VersionUtils.getFlash(), strikeLocation, 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.CLOUD, strikeLocation, 15, 1, 0.5, 1, 0.05);
        world.spawnParticle(Particle.SMOKE, strikeLocation.clone().add(0, 1, 0), 20, 0.5, 0.5, 0.5, 0.02);

        try {
            world.playSound(strikeLocation, Sound.valueOf("ENTITY_LIGHTNING_BOLT_THUNDER"), 2.0f, 0.8f);
        } catch (IllegalArgumentException e1) {
            try {
                world.playSound(strikeLocation, Sound.valueOf("ENTITY_LIGHTNINGBOLT_THUNDER"), 2.0f, 0.8f);
            } catch (IllegalArgumentException ignored) {}
        }
        try {
            world.playSound(strikeLocation, Sound.valueOf("ENTITY_LIGHTNING_BOLT_IMPACT"), 1.5f, 1.0f);
        } catch (IllegalArgumentException e1) {
            try {
                world.playSound(strikeLocation, Sound.valueOf("ENTITY_LIGHTNINGBOLT_IMPACT"), 1.5f, 1.0f);
            } catch (IllegalArgumentException ignored) {}
        }

        if (target != null && target.isOnline()) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.lightningstrike.used");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(msg));
            }
        }
    }
}
