package com.pokebox.pokeabilities.ability.type.pokemon;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.hook.HookManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PokeballAbility extends Ability {

    private static final BlockData RED_STAINED_GLASS = Material.RED_STAINED_GLASS.createBlockData();
    private static final BlockData WHITE_STAINED_GLASS = Material.WHITE_STAINED_GLASS.createBlockData();

    public PokeballAbility(String id, ConfigManager configManager) {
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

        int duration = getCustomOption("duration", 100);
        int radius = getCustomOption("radius", 2);

        World world = target.getWorld();
        Location center = target.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);

        target.teleport(center.clone().add(0, 0.5, 0));

        Map<Location, BlockData> changedBlocks = new HashMap<>();

        HookManager hm = HookManager.getInstance();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    double dist = Math.sqrt(x * x + y * y + z * z);
                    if (dist > radius + 0.5 || dist < radius - 0.8) continue;

                    Location loc = center.clone().add(x, y, z);
                    if (hm != null && !hm.canUseAbility(player, loc)) continue;
                    Block block = loc.getBlock();
                    changedBlocks.put(loc, block.getBlockData());

                    boolean isRed = (x + y + z) % 2 == 0;
                    block.setBlockData(isRed ? RED_STAINED_GLASS : WHITE_STAINED_GLASS, false);
                }
            }
        }

        target.sendTitle("§c§lYou've been caught!", "§7Trapped in a Pokeball!", 10, duration, 10);

        world.playSound(center, Sound.ENTITY_ENDER_EYE_DEATH, 1.0f, 0.8f);
        world.playSound(center, Sound.ENTITY_ARROW_HIT_PLAYER, 1.0f, 1.0f);

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!target.isOnline() || target.isDead()) {
                    restoreBlocks();
                    this.cancel();
                    return;
                }

                if (ticks >= duration) {
                    restoreBlocks();
                    target.teleport(center.clone().add(0, 0.5, 0));
                    world.playSound(center, Sound.BLOCK_GLASS_BREAK, 1.0f, 1.2f);
                    world.spawnParticle(Particle.CLOUD, center, 30, 1, 1, 1, 0.1);
                    this.cancel();
                    return;
                }

                double angle = ticks * 0.1;
                double particleRadius = radius + 0.5;
                for (int i = 0; i < 4; i++) {
                    double theta = angle + (i * Math.PI / 2);
                    double px = center.getX() + particleRadius * Math.cos(theta);
                    double pz = center.getZ() + particleRadius * Math.sin(theta);
                    double py = center.getY() + 0.5 + (Math.sin(ticks * 0.15 + i) * 1.2);
                    Location particleLoc = new Location(world, px, py, pz);

                    if ((ticks + i) % 3 == 0) {
                        world.spawnParticle(Particle.DUST, particleLoc, 1, 0, 0, 0, 0,
                                new Particle.DustOptions(Color.RED, 1.2f));
                    } else {
                        world.spawnParticle(Particle.DUST, particleLoc, 1, 0, 0, 0, 0,
                                new Particle.DustOptions(Color.WHITE, 1.2f));
                    }
                }

                if (ticks % 20 == 0) {
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_BELL, 0.5f, 1.5f);
                }

                ticks++;
            }

            private void restoreBlocks() {
                for (Map.Entry<Location, BlockData> entry : changedBlocks.entrySet()) {
                    Block block = entry.getKey().getBlock();
                    if (block.getType() == Material.RED_STAINED_GLASS || block.getType() == Material.WHITE_STAINED_GLASS) {
                        block.setBlockData(entry.getValue(), false);
                    }
                }
            }
        }.runTaskTimer(PokeAbilities.getInstance(), 0L, 1L);
    }
}
