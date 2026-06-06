package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.hook.HookManager;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;

public class WebTrapAbility extends Ability {

    public WebTrapAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (target == null || !target.isOnline()) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("error.no-target");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        int radius = getCustomOption("radius", 3);
        int duration = getCustomOption("duration", 100);

        Location center = target.getLocation().getBlock().getLocation();
        List<Location> placedWebs = new ArrayList<>();

        HookManager hm = HookManager.getInstance();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + y * y + z * z > radius * radius) continue;
                    Location loc = center.clone().add(x, y, z);
                    if (hm != null && !hm.canUseAbility(player, loc)) continue;
                    Block block = loc.getBlock();
                    if (block.getType() == Material.AIR || block.getType() == Material.CAVE_AIR || block.getType() == Material.VOID_AIR) {
                        block.setType(Material.COBWEB);
                        placedWebs.add(loc);
                    }
                }
            }
        }

        center.getWorld().spawnParticle(Particle.BLOCK, center, 60, radius, radius, radius, Material.COBWEB.createBlockData());
        center.getWorld().spawnParticle(Particle.FALLING_DUST, center, 40, radius, radius, radius, Material.COBWEB.createBlockData());
        center.getWorld().playSound(center, Sound.BLOCK_WOOL_PLACE, 1.0f, 1.0f);

        new BukkitRunnable() {
            @Override
            public void run() {
                for (Location loc : placedWebs) {
                    Block block = loc.getBlock();
                    if (block.getType() == Material.COBWEB) {
                        block.setType(Material.AIR);
                    }
                }
            }
        }.runTaskLater(PokeAbilities.getInstance(), duration);
    }
}
