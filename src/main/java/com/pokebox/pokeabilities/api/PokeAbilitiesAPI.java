package com.pokebox.pokeabilities.api;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityContext;
import com.pokebox.pokeabilities.ability.AbilityExecutor;
import com.pokebox.pokeabilities.ability.AbilityRegistry;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.cooldown.CooldownManager;
import com.pokebox.pokeabilities.crate.CrateManager;
import com.pokebox.pokeabilities.economy.EconomyManager;
import com.pokebox.pokeabilities.model.AbilityStats;
import com.pokebox.pokeabilities.stats.StatsManager;
import com.pokebox.pokeabilities.storage.PlayerDataManager;

import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class PokeAbilitiesAPI {

    private static volatile PokeAbilitiesAPI instance;

    private final PokeAbilities plugin;
    private final AbilityRegistry abilityRegistry;
    private final CooldownManager cooldownManager;
    private final StatsManager statsManager;
    private final EconomyManager economyManager;
    private final CrateManager crateManager;
    private final ConfigManager configManager;
    private final AbilityExecutor abilityExecutor;
    private final PlayerDataManager playerDataManager;
    private final ReentrantReadWriteLock lock;

    private PokeAbilitiesAPI() {
        this.plugin = PokeAbilities.getInstance();
        this.abilityRegistry = AbilityRegistry.getInstance();
        this.cooldownManager = CooldownManager.getInstance();
        this.statsManager = StatsManager.getInstance();
        this.economyManager = EconomyManager.getInstance();
        this.crateManager = CrateManager.getInstance();
        this.configManager = ConfigManager.getInstance();
        this.abilityExecutor = AbilityExecutor.getInstance();
        this.playerDataManager = new PlayerDataManager(
                plugin.getAbilityCache(), plugin.getDatabaseManager());
        this.lock = new ReentrantReadWriteLock();
    }

    public static PokeAbilitiesAPI getInstance() {
        if (instance == null) {
            synchronized (PokeAbilitiesAPI.class) {
                if (instance == null) {
                    instance = new PokeAbilitiesAPI();
                }
            }
        }
        return instance;
    }

    public List<String> getRegisteredAbilityIds() {
        lock.readLock().lock();
        try {
            if (abilityRegistry == null) return List.of();
            return new ArrayList<>(abilityRegistry.getAbilityIds());
        } finally {
            lock.readLock().unlock();
        }
    }

    public Ability getAbility(String id) {
        if (id == null) return null;
        lock.readLock().lock();
        try {
            return abilityRegistry != null ? abilityRegistry.getAbility(id) : null;
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean hasAbility(Player player, String abilityId) {
        if (player == null || abilityId == null) return false;
        return playerDataManager.hasAbility(player.getUniqueId(), abilityId);
    }

    public int getAbilityCount(Player player, String abilityId) {
        if (player == null || abilityId == null) return 0;
        return playerDataManager.getAbilityCount(player.getUniqueId(), abilityId);
    }

    public void giveAbility(Player player, String abilityId, int amount) {
        if (player == null || abilityId == null || amount < 1) return;
        lock.writeLock().lock();
        try {
            if (abilityRegistry != null) {
                abilityRegistry.giveAbility(player.getUniqueId(), abilityId, amount);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void removeAbility(Player player, String abilityId, int amount) {
        if (player == null || abilityId == null || amount < 1) return;
        lock.writeLock().lock();
        try {
            playerDataManager.removeAbility(player.getUniqueId(), abilityId, amount);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void clearAbilities(Player player) {
        if (player == null) return;
        lock.writeLock().lock();
        try {
            if (abilityRegistry != null) {
                abilityRegistry.clearAbilities(player.getUniqueId());
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean isOnCooldown(Player player, String abilityId) {
        if (player == null || abilityId == null) return false;
        return cooldownManager != null && cooldownManager.hasCooldown(player.getUniqueId(), abilityId);
    }

    public long getRemainingCooldown(Player player, String abilityId) {
        if (player == null || abilityId == null) return 0;
        return cooldownManager != null
                ? cooldownManager.getRemainingCooldown(player.getUniqueId(), abilityId)
                : 0;
    }

    public void setCooldown(Player player, String abilityId, int seconds) {
        if (player == null || abilityId == null || seconds < 0) return;
        if (cooldownManager != null) {
            cooldownManager.setCooldown(player.getUniqueId(), abilityId, seconds);
        }
    }

    public void clearCooldown(Player player, String abilityId) {
        if (player == null || abilityId == null) return;
        if (cooldownManager != null) {
            cooldownManager.removeCooldown(player.getUniqueId(), abilityId);
        }
    }

    public void clearAllCooldowns(Player player) {
        if (player == null) return;
        if (cooldownManager != null) {
            cooldownManager.clearPlayerCooldowns(player.getUniqueId());
        }
    }

    public AbilityStats getStats(Player player) {
        if (player == null) return null;
        return statsManager != null ? statsManager.getStats(player.getUniqueId()) : null;
    }

    public int getTotalAbilityUses(Player player) {
        if (player == null) return 0;
        AbilityStats stats = getStats(player);
        return stats != null ? stats.getTotalUses() : 0;
    }

    public int getAbilityKills(Player player, String abilityId) {
        if (player == null || abilityId == null) return 0;
        AbilityStats stats = getStats(player);
        return stats != null ? stats.getAbilityKills(abilityId) : 0;
    }

    public void executeAbility(Player player, String abilityId, Player target) {
        if (player == null || abilityId == null) return;
        Ability ability = getAbility(abilityId);
        if (ability == null) return;
        if (abilityExecutor != null) {
            abilityExecutor.executeAbility(player, ability, target);
        }
    }

    public boolean canUseAbility(Player player, String abilityId) {
        if (player == null || abilityId == null) return false;
        Ability ability = getAbility(abilityId);
        if (ability == null) return false;
        if (!ability.canUse(player)) return false;
        if (isOnCooldown(player, abilityId)) return false;
        return true;
    }

    public void registerAbility(Ability ability) {
        if (ability == null) return;
        lock.writeLock().lock();
        try {
            if (abilityRegistry != null) {
                AbilityRegisterEvent event = new AbilityRegisterEvent(ability);
                org.bukkit.Bukkit.getPluginManager().callEvent(event);
                if (!event.isCancelled()) {
                    abilityRegistry.register(ability);
                }
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void reloadConfigs() {
        if (configManager != null) {
            configManager.reload();
        }
        if (abilityRegistry != null) {
            abilityRegistry.reloadAll();
        }
        if (crateManager != null) {
            crateManager.loadCrates();
        }
    }

    public EconomyManager getEconomy() {
        return economyManager;
    }

    public CrateManager getCrates() {
        return crateManager;
    }

    public CooldownManager getCooldowns() {
        return cooldownManager;
    }
}
