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

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TimeMachineAbility extends Ability {

    private static final Map<UUID, List<LocationEntry>> locationHistory = new ConcurrentHashMap<>();

    public TimeMachineAbility(String id, ConfigManager configManager) {
        super(id, configManager);
    }

    @Override
    public void execute(Player player, Player target, AbilityContext context) {
        if (!player.isOnline() || player.isDead()) return;

        int seconds = getCustomOption("seconds", 5);
        long targetTime = System.currentTimeMillis() - (seconds * 1000L);

        List<LocationEntry> history = locationHistory.computeIfAbsent(player.getUniqueId(), k -> new ArrayList<>());
        recordLocation(player);

        Location targetLocation = null;
        Iterator<LocationEntry> it = history.iterator();
        while (it.hasNext()) {
            LocationEntry entry = it.next();
            if (entry.timestamp < targetTime) {
                it.remove();
                if (targetLocation == null) {
                    targetLocation = entry.location;
                }
            }
        }

        if (targetLocation == null && !history.isEmpty()) {
            targetLocation = history.get(0).location;
        }

        if (targetLocation == null) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.timemachine.no-location");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        Location from = player.getLocation();
        player.teleport(targetLocation);

        player.getWorld().spawnParticle(Particle.PORTAL, from, 40, 0.5, 1, 0.5, 0.1);
        player.getWorld().spawnParticle(Particle.PORTAL, targetLocation, 40, 0.5, 1, 0.5, 0.1);

        player.getWorld().spawnParticle(Particle.WITCH, from.add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.05);
        for (int i = 0; i < 10; i++) {
            double offset = i * 0.5;
            Location trail = from.clone().add(Math.sin(offset) * 2, 0.5, Math.cos(offset) * 2);
            player.getWorld().spawnParticle(Particle.END_ROD, trail, 3, 0.1, 0.1, 0.1, 0.02);
        }

        player.getWorld().playSound(targetLocation, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.2f);
        player.getWorld().playSound(targetLocation, Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.5f);

        String msg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.timemachine.used");
        if (msg != null && !msg.isEmpty()) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
        }
    }

    public static void recordLocation(Player player) {
        if (player == null || !player.isOnline()) return;
        List<LocationEntry> history = locationHistory.computeIfAbsent(player.getUniqueId(), k -> new ArrayList<>());
        history.add(new LocationEntry(player.getLocation(), System.currentTimeMillis()));

        long cutoff = System.currentTimeMillis() - 30_000;
        history.removeIf(e -> e.timestamp < cutoff);
    }

    private record LocationEntry(Location location, long timestamp) {}
}
