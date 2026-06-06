package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public class DashAbility extends Ability {

    public DashAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (player == null || !player.isOnline()) return;

        double power = getCustomOption("power", 2.0);

        Vector direction = player.getLocation().getDirection();
        direction.setY(Math.min(direction.getY(), 0.2));
        direction = direction.normalize().multiply(power);

        player.setVelocity(direction);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0f, 1.2f);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.8f, 1.5f);

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!player.isOnline() || ticks >= 15) {
                    this.cancel();
                    return;
                }

                Location current = player.getLocation().add(0, 0.5, 0);
                Vector backwards = player.getLocation().getDirection().normalize().multiply(-0.5);

                player.getWorld().spawnParticle(Particle.CLOUD, current.clone().add(backwards), 3, 0.1, 0.1, 0.1, 0.02);
                player.getWorld().spawnParticle(com.pokebox.pokeabilities.util.VersionUtils.getFirework(), current.clone().add(backwards), 2, 0.1, 0.1, 0.1, 0.02);
                player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, current.clone().add(backwards),
                        2, 0.1, 0.1, 0.1, 0.01);

                ticks++;
            }
        }.runTaskTimer(PokeAbilities.getInstance(), 0L, 1L);

        String msg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.dash.used");
        if (msg != null && !msg.isEmpty()) {
            player.sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(msg));
        }
    }
}
