package com.pokebox.pokeabilities.ability.type.pokemon;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Random;

public class MewTeleportAbility extends Ability {

    private static final Random RANDOM = new Random();
    private static final int MAX_ATTEMPTS = 10;

    public MewTeleportAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (player == null || !player.isOnline()) return;

        boolean targetMode = getCustomOption("target-mode", false);
        double radius = getCustomOption("radius", 20.0);

        Player subject;
        if (targetMode && target != null && target.isOnline()) {
            subject = target;
        } else {
            subject = player;
        }

        World world = subject.getWorld();
        Location origin = subject.getLocation();

        Location safeLocation = findSafeLocation(origin, radius, world);

        if (safeLocation == null) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.mewteleport.no-safe-location");
            if (msg == null || msg.isEmpty()) {
                msg = "<red>No safe location found to teleport!</red>";
            }
            player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            return;
        }

        world.playSound(origin, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);

        for (int i = 0; i < 30; i++) {
            double angle = 2 * Math.PI * i / 30;
            double px = origin.getX() + 1.5 * Math.cos(angle);
            double pz = origin.getZ() + 1.5 * Math.sin(angle);
            double py = origin.getY() + 0.5 + 1.5 * Math.sin(i * 0.5);
            Location particleLoc = new Location(world, px, py, pz);
            world.spawnParticle(Particle.END_ROD, particleLoc, 1, 0.05, 0.05, 0.05, 0);
            world.spawnParticle(Particle.DUST, particleLoc, 1, 0, 0, 0, 0,
                    new Particle.DustOptions(Color.fromRGB(0xFF88FF), 1.2f));
        }

        subject.teleport(safeLocation);

        world.playSound(safeLocation, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.2f);

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (ticks >= 15) {
                    this.cancel();
                    return;
                }

                for (int i = 0; i < 6; i++) {
                    double angle = 2 * Math.PI * i / 6 + ticks * 0.3;
                    double px = safeLocation.getX() + 1.0 * Math.cos(angle);
                    double pz = safeLocation.getZ() + 1.0 * Math.sin(angle);
                    double py = safeLocation.getY() + 0.5 + 1.0 * Math.sin(ticks * 0.4 + i);
                    Location particleLoc = new Location(world, px, py, pz);
                    world.spawnParticle(Particle.END_ROD, particleLoc, 1, 0, 0, 0, 0);
                    world.spawnParticle(Particle.DUST, particleLoc, 1, 0, 0, 0, 0,
                            new Particle.DustOptions(Color.fromRGB(0xFF88FF), 1.0f));
                }

                ticks++;
            }
        }.runTaskTimer(PokeAbilities.getInstance(), 0L, 1L);

        String successMsg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.mewteleport.success");
        if (successMsg != null && !successMsg.isEmpty()) {
            subject.sendMessage(MiniMessage.miniMessage().deserialize(successMsg));
        }
    }

    private Location findSafeLocation(Location origin, double radius, World world) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            double dx = 2 * radius * (RANDOM.nextDouble() - 0.5);
            double dz = 2 * radius * (RANDOM.nextDouble() - 0.5);
            double dy = RANDOM.nextDouble() * radius - radius * 0.5;

            Location candidate = origin.clone().add(dx, dy, dz);

            if (candidate.getY() < world.getMinHeight() + 1) continue;
            if (candidate.getY() > world.getMaxHeight() - 1) continue;

            Block feetBlock = candidate.getBlock();
            Block headBlock = candidate.clone().add(0, 1, 0).getBlock();
            Block groundBlock = candidate.clone().add(0, -1, 0).getBlock();

            if (feetBlock.getType().isSolid() || headBlock.getType().isSolid()) continue;
            if (!groundBlock.getType().isSolid()) continue;
            if (feetBlock.getType() == Material.LAVA || feetBlock.getType() == Material.WATER) continue;
            if (headBlock.getType() == Material.LAVA || headBlock.getType() == Material.WATER) continue;
            if (groundBlock.getType() == Material.LAVA || groundBlock.getType() == Material.WATER) continue;

            return candidate.add(0.5, 0, 0.5);
        }

        return null;
    }
}
