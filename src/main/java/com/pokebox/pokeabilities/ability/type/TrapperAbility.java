package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.hook.HookManager;
import com.pokebox.pokeabilities.util.VersionUtils;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;

public class TrapperAbility extends Ability {

    public TrapperAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (target == null || !target.isOnline()) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("error.no-target");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        int size = getCustomOption("size", 3);
        int duration = getCustomOption("duration", 80);
        String blockMaterialName = getCustomOption("block-material", "BEDROCK");
        Material parsedMaterial = Material.getMaterial(blockMaterialName.toUpperCase());
        final Material blockMaterial = (parsedMaterial != null && parsedMaterial.isBlock()) ? parsedMaterial : Material.BEDROCK;

        Location center = target.getLocation().getBlock().getLocation();
        List<Location> placedBlocks = new ArrayList<>();

        HookManager hm = HookManager.getInstance();
        for (int x = -size; x <= size; x++) {
            for (int y = -size; y <= size; y++) {
                for (int z = -size; z <= size; z++) {
                    if (Math.abs(x) == size || Math.abs(y) == size || Math.abs(z) == size) {
                        Location loc = center.clone().add(x, y, z);
                        if (hm != null && !hm.canUseAbility(player, loc)) continue;
                        Block block = loc.getBlock();
                        if (block.getType() == Material.AIR
                                || block.getType() == Material.CAVE_AIR
                                || block.getType() == Material.VOID_AIR
                                || block.getType() == Material.WATER
                                || block.getType() == Material.LAVA) {
                            block.setType(blockMaterial);
                            placedBlocks.add(loc);
                        }
                    }
                }
            }
        }

        player.getWorld().spawnParticle(VersionUtils.getInstantEffect(), center.clone().add(0, 1, 0), 80, size, size, size, 0.2);
        player.getWorld().playSound(center, Sound.BLOCK_ANVIL_PLACE, 0.8f, 0.5f);

        new BukkitRunnable() {
            @Override
            public void run() {
                for (Location loc : placedBlocks) {
                    Block block = loc.getBlock();
                    if (block.getType() == blockMaterial) {
                        block.setType(Material.AIR);
                    }
                }
                player.getWorld().spawnParticle(Particle.BLOCK, center.clone().add(0, 1, 0),
                        40, size, size, size, blockMaterial.createBlockData());
            }
        }.runTaskLater(PokeAbilities.getInstance(), duration);
    }
}
