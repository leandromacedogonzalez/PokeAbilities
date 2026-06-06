package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public class SwitcherAbility extends Ability {

    public SwitcherAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (target == null || !target.isOnline() || target.isDead()) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("error.no-target");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        if (target.hasPermission("pokeabilities.bypass.switcher")) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("error.cannot-target");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        double range = getCustomOption("range", 15.0);
        if (!player.getWorld().equals(target.getWorld()) || player.getLocation().distance(target.getLocation()) > range) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("error.out-of-range");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        Location playerLoc = player.getLocation();
        Location targetLoc = target.getLocation();

        if (!isSafeLocation(targetLoc) || !isSafeLocation(playerLoc)) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("error.unsafe-location");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        player.teleport(targetLoc);
        target.teleport(playerLoc);

        player.getWorld().spawnParticle(Particle.PORTAL, playerLoc, 50, 0.5, 1, 0.5, 0.1);
        player.getWorld().spawnParticle(Particle.PORTAL, targetLoc, 50, 0.5, 1, 0.5, 0.1);

        player.getWorld().playSound(playerLoc, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
        player.getWorld().playSound(targetLoc, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);

        String msg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.switcher.used");
        if (msg != null && !msg.isEmpty()) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
        }
    }

    private boolean isSafeLocation(Location location) {
        if (location == null) return false;
        Location blockLoc = location.getBlock().getLocation();
        Location above = blockLoc.clone().add(0, 1, 0);
        return !blockLoc.getBlock().getType().isSolid()
                && !above.getBlock().getType().isSolid();
    }
}
