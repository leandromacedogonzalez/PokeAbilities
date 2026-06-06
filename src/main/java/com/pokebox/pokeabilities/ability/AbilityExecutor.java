package com.pokebox.pokeabilities.ability;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.model.ActivationType;
import com.pokebox.pokeabilities.model.PlayerAbility;
import com.pokebox.pokeabilities.util.VersionUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class AbilityExecutor {

    private static AbilityExecutor instance;

    private final PokeAbilities plugin;
    private final AbilityRegistry registry;
    private final ConfigManager configManager;
    private final Map<UUID, Long> globalCooldowns;

    public AbilityExecutor(PokeAbilities plugin) {
        this.plugin = plugin;
        this.registry = plugin.getAbilityRegistry();
        this.configManager = ConfigManager.getInstance();
        this.globalCooldowns = new ConcurrentHashMap<>();
        instance = this;
    }

    public static AbilityExecutor getInstance() {
        return instance;
    }

    public boolean executeAbility(Player player, Ability ability, Player target) {
        return executeAbility(player, ability, target, ability.getActivation());
    }

    public boolean executeAbility(Player player, Ability ability, Player target, ActivationType overrideActivation) {
        if (player == null || ability == null) return false;
        if (!player.isOnline() || player.isDead()) return false;

        AbilityContext context = buildContext(player, ability, target, overrideActivation);
        return executeInternal(player, ability, context);
    }

    public boolean executeAbility(PlayerAbility playerAbility, Player player, Player target) {
        if (playerAbility == null || player == null) return false;

        Ability ability = registry.getAbility(playerAbility.getAbilityId());
        if (ability == null) return false;

        return executeAbility(player, ability, target);
    }

    public boolean executeAbility(PlayerAbility playerAbility, Player player, Player target, ActivationType overrideActivation) {
        if (playerAbility == null || player == null) return false;

        Ability ability = registry.getAbility(playerAbility.getAbilityId());
        if (ability == null) return false;

        return executeAbility(player, ability, target, overrideActivation);
    }

    private boolean executeInternal(Player player, Ability ability, AbilityContext context) {
        if (!ability.isEnabled()) return false;

        if (!player.hasPermission("pokeabilities.ability." + ability.getId())
                && !player.hasPermission("pokeabilities.ability.*")
                && !player.hasPermission("pokeabilities.use.*")) {
            sendMessage(player, configManager.getMessage("general.no-permission"));
            return false;
        }

        if (!ability.canUse(player)) {
            sendMessage(player, configManager.getMessage("error.world-disabled"));
            return false;
        }

        if (!checkGlobalCooldown(player)) return false;

        if (!checkItemRequirement(player, ability, context)) return false;

        long remaining = plugin.getCooldownManager().getRemainingCooldown(player.getUniqueId(), ability.getId());
        if (remaining > 0) {
            String msg = configManager.getMessage("general.cooldown-active",
                    ability.getName(), String.valueOf(remaining));
            sendMessage(player, msg);
            return false;
        }

        try {
            ability.execute(player, context.target(), context);
        } catch (Exception e) {
            plugin.getLogger().severe("Error executing ability " + ability.getId()
                    + " for player " + player.getName() + ": " + e.getMessage());
            e.printStackTrace();
            sendMessage(player, configManager.getMessage("error.unknown-error"));
            return false;
        }

        applyCooldown(player, ability);

        setGlobalCooldown(player);

        recordStatistics(player, ability);

        playEffects(player, ability);

        consumeItem(player, ability, context);

        return true;
    }

    private AbilityContext buildContext(Player player, Ability ability, Player target, ActivationType activation) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("ability_id", ability.getId());
        metadata.put("activation", activation.name());
        metadata.put("cooldown", ability.getCooldown());
        metadata.put("rarity", ability.getRarity().name());

        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir()) {
            item = player.getInventory().getItemInOffHand();
        }

        return new AbilityContext(player, target, activation, item, System.currentTimeMillis(), metadata);
    }

    private boolean checkItemRequirement(Player player, Ability ability, AbilityContext context) {
        ActivationType activation = context.activationType();
        if (activation.isPassive()) return true;

        ItemStack mainHand = player.getInventory().getItemInMainHand();
        boolean hasAbilityItem = Ability.fromItemStack(mainHand)
                .map(a -> a.getId().equals(ability.getId()))
                .orElse(false);

        if (!hasAbilityItem) {
            ItemStack offHand = player.getInventory().getItemInOffHand();
            hasAbilityItem = Ability.fromItemStack(offHand)
                    .map(a -> a.getId().equals(ability.getId()))
                    .orElse(false);
        }

        return hasAbilityItem;
    }

    private boolean checkGlobalCooldown(Player player) {
        Long gcdEnd = globalCooldowns.get(player.getUniqueId());
        if (gcdEnd != null && System.currentTimeMillis() < gcdEnd) {
            double remaining = (gcdEnd - System.currentTimeMillis()) / 1000.0;
            String msg = configManager.getMessage("error.on-cooldown-global",
                    String.format("%.1f", remaining));
            sendMessage(player, msg);
            return false;
        }
        return true;
    }

    private void setGlobalCooldown(Player player) {
        double globalModifier = plugin.getConfigManager().getConfig("config")
                .getDouble("cooldown.global-cooldown-modifier", 1.0);
        if (globalModifier > 0) {
            long gcdTicks = (long) (500 * globalModifier);
            globalCooldowns.put(player.getUniqueId(), System.currentTimeMillis() + gcdTicks);
        }
    }

    private void applyCooldown(Player player, Ability ability) {
        double modifier = ability.getRarity().getCooldownModifier();
        int cooldown = (int) Math.round(ability.getCooldown() * modifier);

        if (player.hasPermission("pokeabilities.cooldown.bypass")
                || player.hasPermission("pokeabilities.cooldown.*")) {
            return;
        }

        plugin.getCooldownManager().setCooldown(player.getUniqueId(), ability.getId(), cooldown);
    }

    private void recordStatistics(Player player, Ability ability) {
        plugin.getStatsManager().recordAbilityUse(player.getUniqueId(), ability.getId());
    }

    @SuppressWarnings("deprecation")
    private void playEffects(Player player, Ability ability) {
        try {
            String soundName = ability.getCustomOption("sound", "ENTITY_EXPERIENCE_ORB_PICKUP");
            if (soundName != null && !soundName.isEmpty()) {
                try {
                    Sound sound = Sound.valueOf(soundName);
                    player.getWorld().playSound(player.getLocation(), sound, 1.0f, 1.0f);
                } catch (IllegalArgumentException e) {
                    try {
                        NamespacedKey soundKey = NamespacedKey.fromString(soundName.toLowerCase());
                        if (soundKey != null) {
                            player.getWorld().playSound(player.getLocation(), soundKey.toString(), 1.0f, 1.0f);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
        } catch (Exception ignored) {
        }

        try {
            boolean particlesEnabled = ability.getCustomOptionBoolean("particles", false);
            if (particlesEnabled) {
                player.getWorld().spawnParticle(
                        VersionUtils.getEnchant(),
                        player.getLocation().add(0, 1, 0),
                        30, 0.5, 0.5, 0.5, 0.1);
            }
        } catch (Exception ignored) {
        }
    }

    private void consumeItem(Player player, Ability ability, AbilityContext context) {
        if (context.activationType().isPassive()) return;

        ItemStack mainHand = player.getInventory().getItemInMainHand();
        Optional<Ability> handAbility = Ability.fromItemStack(mainHand);
        if (handAbility.isPresent() && handAbility.get().getId().equals(ability.getId())) {
            if (mainHand.getAmount() > 1) {
                mainHand.setAmount(mainHand.getAmount() - 1);
            } else {
                player.getInventory().setItemInMainHand(null);
            }
            return;
        }

        ItemStack offHand = player.getInventory().getItemInOffHand();
        Optional<Ability> offAbility = Ability.fromItemStack(offHand);
        if (offAbility.isPresent() && offAbility.get().getId().equals(ability.getId())) {
            if (offHand.getAmount() > 1) {
                offHand.setAmount(offHand.getAmount() - 1);
            } else {
                player.getInventory().setItemInOffHand(null);
            }
        }
    }

    public boolean hasCooldown(Player player, Ability ability) {
        return plugin.getCooldownManager().hasCooldown(player.getUniqueId(), ability.getId());
    }

    public long getRemainingCooldown(Player player, Ability ability) {
        return plugin.getCooldownManager().getRemainingCooldown(player.getUniqueId(), ability.getId());
    }

    public void clearCooldown(Player player, Ability ability) {
        plugin.getCooldownManager().removeCooldown(player.getUniqueId(), ability.getId());
    }

    public void clearAllCooldowns(Player player) {
        plugin.getCooldownManager().clearPlayerCooldowns(player.getUniqueId());
    }

    public void clearAllGlobalCooldowns() {
        globalCooldowns.clear();
    }

    private void sendMessage(Player player, String message) {
        if (message == null || message.isEmpty()) return;
        player.sendMessage(MiniMessage.miniMessage().deserialize(message));
    }

    private void sendMessage(Player player, Component message) {
        if (message == null) return;
        player.sendMessage(message);
    }
}
