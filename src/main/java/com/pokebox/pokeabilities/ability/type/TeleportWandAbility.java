package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

public class TeleportWandAbility extends Ability {

    public TeleportWandAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (player == null || !player.isOnline()) return;

        double maxDistance = getCustomOption("max-distance", 50.0);

        Block targetBlock = player.getTargetBlockExact((int) Math.ceil(maxDistance));

        if (targetBlock == null || targetBlock.getType() == Material.AIR) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.teleportwand.no-block");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        Location blockLoc = targetBlock.getLocation();
        Location playerLoc = player.getLocation();
        if (!playerLoc.getWorld().equals(blockLoc.getWorld())) return;
        double distance = playerLoc.distance(blockLoc);
        if (distance > maxDistance) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("error.out-of-range");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        Location teleportLocation = findSafeLocation(blockLoc);
        if (teleportLocation == null) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("error.unsafe-location");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        Location from = player.getLocation();
        player.teleport(teleportLocation);

        player.getWorld().spawnParticle(Particle.PORTAL, from, 50, 0.5, 1, 0.5, 0.1);
        player.getWorld().spawnParticle(Particle.PORTAL, teleportLocation, 50, 0.5, 1, 0.5, 0.1);
        player.getWorld().spawnParticle(Particle.END_ROD, teleportLocation, 15, 0.3, 0.3, 0.3, 0.05);

        player.getWorld().playSound(teleportLocation, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
        player.getWorld().playSound(from, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.8f);

        String msg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.teleportwand.used");
        if (msg != null && !msg.isEmpty()) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
        }
    }

    private Location findSafeLocation(Location blockLoc) {
        Location below = blockLoc.clone();
        Location at = blockLoc.clone().add(0.5, 1, 0.5);
        Location above = blockLoc.clone().add(0.5, 2, 0.5);

        boolean belowSolid = below.getBlock().getType().isSolid();
        boolean atSolid = at.getBlock().getType().isSolid();
        boolean aboveSolid = above.getBlock().getType().isSolid();

        if (!belowSolid) {
            for (int y = -1; y >= -5; y--) {
                Location check = blockLoc.clone().add(0.5, y, 0.5);
                Location ground = check.clone().add(0, -1, 0);
                if (ground.getBlock().getType().isSolid() && !check.getBlock().getType().isSolid()
                        && !check.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                    check.setYaw(0);
                    check.setPitch(0);
                    return check;
                }
            }
        }

        if (belowSolid && !atSolid && !aboveSolid) {
            at.setYaw(0);
            at.setPitch(0);
            return at;
        }

        if (belowSolid && atSolid && !aboveSolid) {
            above.setYaw(0);
            above.setPitch(0);
            return above;
        }

        for (int y = 1; y <= 5; y++) {
            Location check = blockLoc.clone().add(0.5, y + 1, 0.5);
            Location ground = blockLoc.clone().add(0.5, y, 0.5);
            if (ground.getBlock().getType().isSolid() && !check.getBlock().getType().isSolid()
                    && !check.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                check.setYaw(0);
                check.setPitch(0);
                return check;
            }
        }

        return null;
    }
}
