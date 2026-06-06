package com.pokebox.pokeabilities.listener;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.ability.AbilityExecutor;
import com.pokebox.pokeabilities.ability.AbilityRegistry;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.model.ActivationType;
import com.pokebox.pokeabilities.stats.StatsManager;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.projectiles.ProjectileSource;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class AbilityListener implements Listener {

    private final PokeAbilities plugin;
    private final AbilityRegistry registry;
    private final AbilityExecutor executor;
    private final StatsManager statsManager;
    private final ConfigManager configManager;

    public AbilityListener(PokeAbilities plugin) {
        this.plugin = plugin;
        this.registry = plugin.getAbilityRegistry();
        this.executor = new AbilityExecutor(plugin);
        this.statsManager = plugin.getStatsManager();
        this.configManager = plugin.getConfigManager();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        if (item == null || item.getType().isAir()) return;

        Optional<Ability> optAbility = Ability.fromItemStack(item);
        if (optAbility.isEmpty()) return;

        Ability ability = optAbility.get();
        ActivationType activation = ability.getActivation();

        if (activation.isPassive()) return;

        boolean isRightClick = event.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_AIR
                || event.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK;
        boolean isLeftClick = event.getAction() == org.bukkit.event.block.Action.LEFT_CLICK_AIR
                || event.getAction() == org.bukkit.event.block.Action.LEFT_CLICK_BLOCK;
        boolean isSneaking = player.isSneaking();

        boolean matches;
        if (activation == ActivationType.RIGHT_CLICK) {
            matches = isRightClick && !isSneaking;
        } else if (activation == ActivationType.LEFT_CLICK) {
            matches = isLeftClick && !isSneaking;
        } else if (activation == ActivationType.SHIFT_RIGHT_CLICK) {
            matches = isRightClick && isSneaking;
        } else if (activation == ActivationType.SHIFT_LEFT_CLICK) {
            matches = isLeftClick && isSneaking;
        } else {
            return;
        }

        if (!matches) return;

        if (isRightClick && event.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) {
            Material clicked = event.getClickedBlock().getType();
            if (clicked.name().contains("DOOR") || clicked.name().contains("TRAPDOOR")
                    || clicked.name().contains("FENCE_GATE") || clicked == Material.CHEST
                    || clicked == Material.FURNACE || clicked.name().contains("BUTTON")
                    || clicked.name().contains("LEVER") || clicked.name().contains("SHULKER_BOX")
                    || clicked.name().contains("BARREL") || clicked == Material.CRAFTING_TABLE
                    || clicked == Material.ANVIL || clicked.name().contains("HOPPER")
                    || clicked.name().contains("DISPENSER") || clicked.name().contains("DROPPER")
                    || clicked.name().contains("BED") || clicked == Material.ENDER_CHEST
                    || clicked == Material.ENCHANTING_TABLE || clicked == Material.GRINDSTONE
                    || clicked == Material.SMITHING_TABLE || clicked == Material.CARTOGRAPHY_TABLE
                    || clicked == Material.LOOM || clicked == Material.STONECUTTER
                    || clicked == Material.SMOKER || clicked == Material.BLAST_FURNACE
                    || clicked == Material.CAMPFIRE || clicked == Material.SOUL_CAMPFIRE
                    || clicked == Material.RESPAWN_ANCHOR || clicked == Material.BELL) {
                return;
            }
        }

        event.setCancelled(true);

        executor.executeAbility(player, ability, null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player damager)) return;
        if (!(event.getEntity() instanceof Player target)) return;

        ItemStack item = damager.getInventory().getItemInMainHand();
        if (item == null || item.getType().isAir()) return;

        Optional<Ability> optAbility = Ability.fromItemStack(item);
        if (optAbility.isEmpty()) return;

        Ability ability = optAbility.get();
        if (ability.getActivation() != ActivationType.HIT_PLAYER) return;

        executor.executeAbility(damager, ability, target);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onReceiveDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        if (!(event.getDamager() instanceof Player attacker)) return;

        for (ItemStack item : victim.getInventory().getContents()) {
            if (item == null || item.getType().isAir()) continue;
            Optional<Ability> optAbility = Ability.fromItemStack(item);
            if (optAbility.isEmpty()) continue;
            Ability ability = optAbility.get();
            if (ability.getActivation() != ActivationType.RECEIVE_DAMAGE) continue;

            executor.executeAbility(victim, ability, attacker);
            break;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerKill(EntityDamageByEntityEvent event) {
        if (event.getFinalDamage() <= 0) return;
        if (!(event.getDamager() instanceof Player killer)) return;
        if (!(event.getEntity() instanceof Player victim)) return;

        double healthAfterHit = victim.getHealth() - event.getFinalDamage();
        if (healthAfterHit > 0) return;

        ItemStack weapon = killer.getInventory().getItemInMainHand();
        if (weapon == null || weapon.getType().isAir()) {
            weapon = killer.getInventory().getItemInOffHand();
        }

        if (weapon != null && !weapon.getType().isAir()) {
            Optional<Ability> optAbility = Ability.fromItemStack(weapon);
            if (optAbility.isPresent()) {
                Ability ability = optAbility.get();
                statsManager.recordKill(killer.getUniqueId(), ability.getId());

                if (ability.getActivation() == ActivationType.KILL_PLAYER) {
                    executor.executeAbility(killer, ability, victim);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        ProjectileSource shooter = projectile.getShooter();
        if (!(shooter instanceof Player player)) return;

        ItemStack item = player.getInventory().getItemInMainHand();
        if (item == null || item.getType().isAir()) {
            item = player.getInventory().getItemInOffHand();
        }
        if (item == null || item.getType().isAir()) return;

        Optional<Ability> optAbility = Ability.fromItemStack(item);
        if (optAbility.isEmpty()) return;

        Ability ability = optAbility.get();
        if (ability.getActivation() != ActivationType.PROJECTILE_HIT) return;

        Player target = null;
        if (event.getHitEntity() instanceof Player) {
            target = (Player) event.getHitEntity();
        }

        executor.executeAbility(player, ability, target);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        if (item == null || item.getType().isAir()) return;

        Optional<Ability> optAbility = Ability.fromItemStack(item);
        if (optAbility.isEmpty()) return;

        Ability ability = optAbility.get();
        if (ability.getActivation() != ActivationType.CONSUME) return;

        executor.executeAbility(player, ability, null);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (player.hasMetadata("pokeabilities_antibuild")) {
            event.setCancelled(true);
            return;
        }

        ItemStack item = event.getItemInHand();
        if (item == null || item.getType().isAir()) return;

        Optional<Ability> optAbility = Ability.fromItemStack(item);
        if (optAbility.isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        boolean protect = configManager.getConfig("config")
                .getBoolean("protection.prevent-inventory-move", true);
        if (!protect) return;

        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();
        ItemStack hotbar = event.getHotbarButton() >= 0
                ? player.getInventory().getItem(event.getHotbarButton()) : null;

        if (isAbilityItem(current) || isAbilityItem(cursor) || isAbilityItem(hotbar)) {
            if (isProtectedSlot(event.getSlotType())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;

        boolean protect = configManager.getConfig("config")
                .getBoolean("protection.prevent-inventory-move", true);
        if (!protect) return;

        for (int slot : event.getNewItems().keySet()) {
            ItemStack item = event.getNewItems().get(slot);
            if (isAbilityItem(item)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onItemDrop(PlayerDropItemEvent event) {
        boolean preventDrop = configManager.getConfig("config")
                .getBoolean("protection.prevent-ability-drop", false);
        if (!preventDrop) return;

        ItemStack dropped = event.getItemDrop().getItemStack();
        if (isAbilityItem(dropped)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        boolean dropOnDeath = configManager.getConfig("config")
                .getBoolean("protection.drop-abilities-on-death", false);
        if (dropOnDeath) return;

        event.getDrops().removeIf(this::isAbilityItem);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;

        boolean protect = configManager.getConfig("config")
                .getBoolean("protection.prevent-inventory-move", true);
        if (!protect) return;

        if (event.getInventory().getType().name().contains("SHULKER_BOX")) {
            for (ItemStack item : event.getInventory().getContents()) {
                if (isAbilityItem(item)) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();

        plugin.getDatabaseManager().loadPlayerAbilities(playerId).thenAccept(abilities -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (abilities != null && !abilities.isEmpty()) {
                    plugin.getLogger().fine("Loaded " + abilities.size()
                            + " abilities for " + player.getName());
                }
            });
        });

        plugin.getStatsManager().loadStats(playerId);

        registerPassiveAbilities(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();

        plugin.getStatsManager().saveStats(playerId);
        plugin.getCooldownManager().saveToDatabase();

        plugin.getAbilityCache().remove(playerId);
        plugin.getStatsManager().removeFromCache(playerId);
    }

    private void registerPassiveAbilities(Player player) {
        var abilities = plugin.getAbilityCache().getAbilities(player.getUniqueId());
        if (abilities == null) return;

        for (var pa : abilities) {
            Ability ability = registry.getAbility(pa.getAbilityId());
            if (ability != null && ability.getActivation().isPassive() && ability.isEnabled()) {
                executor.executeAbility(player, ability, null);
            }
        }
    }

    private boolean isAbilityItem(ItemStack item) {
        return item != null && !item.getType().isAir() && Ability.isAbilityItem(item);
    }

    private boolean isProtectedSlot(org.bukkit.event.inventory.InventoryType.SlotType slotType) {
        return slotType == org.bukkit.event.inventory.InventoryType.SlotType.ARMOR
                || slotType == org.bukkit.event.inventory.InventoryType.SlotType.CRAFTING
                || slotType == org.bukkit.event.inventory.InventoryType.SlotType.RESULT;
    }
}
