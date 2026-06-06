package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scheduler.BukkitRunnable;

public class AntiBuildAbility extends Ability {

    public AntiBuildAbility(String id, ConfigManager configManager) {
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

        int duration = getCustomOption("duration", 100);

        target.setMetadata("pokeabilities_antibuild", new FixedMetadataValue(PokeAbilities.getInstance(), duration));

        String targetMsg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.antibuild.notify");
        if (targetMsg != null && !targetMsg.isEmpty()) {
            target.sendMessage(MiniMessage.miniMessage().deserialize(targetMsg));
        }

        String userMsg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.antibuild.used");
        if (userMsg != null && !userMsg.isEmpty()) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(userMsg));
        }

        target.getWorld().spawnParticle(Particle.BLOCK, target.getLocation().add(0, 1, 0),
                30, 0.5, 0.5, 0.5, org.bukkit.Material.BARRIER.createBlockData());
        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 0.8f, 0.5f);

        new BukkitRunnable() {
            @Override
            public void run() {
                if (target.isOnline()) {
                    target.removeMetadata("pokeabilities_antibuild", PokeAbilities.getInstance());
                    String expireMsg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.antibuild.expired");
                    if (expireMsg != null && !expireMsg.isEmpty()) {
                        target.sendMessage(MiniMessage.miniMessage().deserialize(expireMsg));
                    }
                }
            }
        }.runTaskLater(PokeAbilities.getInstance(), duration);
    }

}
