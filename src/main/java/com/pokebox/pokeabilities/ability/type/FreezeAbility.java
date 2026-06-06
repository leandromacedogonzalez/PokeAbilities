package com.pokebox.pokeabilities.ability.type;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.util.VersionUtils;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class FreezeAbility extends Ability {

    private static final Set<UUID> frozenPlayers = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Float> originalWalkSpeeds = new ConcurrentHashMap<>();

    public FreezeAbility(String id, ConfigManager configManager) {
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

        if (frozenPlayers.contains(target.getUniqueId())) {
            String msg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.freeze.already-frozen");
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
            }
            return;
        }

        int duration = getCustomOption("duration", 60);

        frozenPlayers.add(target.getUniqueId());

        originalWalkSpeeds.putIfAbsent(target.getUniqueId(), target.getWalkSpeed());
        boolean originalAllowFlight = target.getAllowFlight();
        boolean originalFlying = target.isFlying();

        target.setWalkSpeed(0f);
        target.setAllowFlight(true);
        target.setFlying(true);
        target.setFreezeTicks(duration);

        String targetMsg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.freeze.frozen");
        if (targetMsg != null && !targetMsg.isEmpty()) {
            target.sendMessage(MiniMessage.miniMessage().deserialize(targetMsg));
        }

        String userMsg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.freeze.used");
        if (userMsg != null && !userMsg.isEmpty()) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(userMsg));
        }

        Location targetLoc = target.getLocation();
        target.getWorld().spawnParticle(VersionUtils.getSnowflake(), targetLoc.clone().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.02);
        target.getWorld().spawnParticle(Particle.ITEM_SNOWBALL, targetLoc.clone().add(0, 0.5, 0), 20, 0.3, 0.3, 0.3, 0.1);
        target.getWorld().playSound(targetLoc, Sound.BLOCK_POWDER_SNOW_PLACE, 1.0f, 0.5f);

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!target.isOnline() || target.isDead()) {
                    frozenPlayers.remove(target.getUniqueId());
                    Float restoredSpeed = originalWalkSpeeds.remove(target.getUniqueId());
                    if (restoredSpeed != null) target.setWalkSpeed(restoredSpeed);
                    target.setAllowFlight(originalAllowFlight);
                    target.setFlying(originalFlying && originalAllowFlight);
                    this.cancel();
                    return;
                }

                if (ticks >= duration) {
                    frozenPlayers.remove(target.getUniqueId());
                    Float restoredSpeed = originalWalkSpeeds.remove(target.getUniqueId());
                    if (restoredSpeed != null) target.setWalkSpeed(restoredSpeed);
                    target.setAllowFlight(originalAllowFlight);
                    target.setFlying(originalFlying && originalAllowFlight);
                    target.setFreezeTicks(0);

                    String expireMsg = PokeAbilities.getInstance().getConfigManager().getMessage("ability.freeze.thawed");
                    if (expireMsg != null && !expireMsg.isEmpty()) {
                        target.sendMessage(MiniMessage.miniMessage().deserialize(expireMsg));
                    }

                    target.getWorld().spawnParticle(Particle.DRIPPING_WATER, target.getLocation().add(0, 1, 0),
                            20, 0.5, 0.5, 0.5, 0.05);
                    target.getWorld().playSound(target.getLocation(), Sound.BLOCK_POWDER_SNOW_BREAK, 1.0f, 1.0f);
                    this.cancel();
                    return;
                }

                target.getWorld().spawnParticle(VersionUtils.getSnowflake(), target.getLocation().add(0, 1.5, 0),
                        3, 0.3, 0.3, 0.3, 0.01);

                ticks++;
            }
        }.runTaskTimer(PokeAbilities.getInstance(), 0L, 1L);
    }

    public static boolean isFrozen(UUID playerId) {
        return frozenPlayers.contains(playerId);
    }

    public static Set<UUID> getFrozenPlayers() {
        return Set.copyOf(frozenPlayers);
    }
}
