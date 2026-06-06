package com.pokebox.pokeabilities.economy;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityRegistry;
import com.pokebox.pokeabilities.database.DatabaseManager;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class EconomyManager {

    private static EconomyManager instance;

    private final PokeAbilities plugin;
    private Economy vaultEconomy;
    private boolean useVault;
    private final Map<UUID, Double> balances;
    private boolean economyEnabled;
    private boolean vaultChecked;

    public EconomyManager(PokeAbilities plugin) {
        this.plugin = plugin;
        this.balances = new ConcurrentHashMap<>();
        this.economyEnabled = plugin.getConfigManager().getConfig("config")
                .getBoolean("economy.enabled", false);
        instance = this;
    }

    public static EconomyManager getInstance() {
        return instance;
    }

    private boolean setupVault() {
        if (vaultChecked) return useVault;
        vaultChecked = true;

        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            plugin.getLogger().info("Vault not found. Using internal economy.");
            return false;
        }

        try {
            RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager()
                    .getRegistration(Economy.class);
            if (rsp == null) {
                plugin.getLogger().info("Vault found but no economy provider registered. Using internal economy.");
                return false;
            }
            this.vaultEconomy = rsp.getProvider();
            this.useVault = true;
            plugin.getLogger().info("Hooked into Vault economy: " + vaultEconomy.getName());
            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Failed to hook into Vault economy", e);
            return false;
        }
    }

    public double getBalance(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");

        if (useVault) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                return vaultEconomy.getBalance(player);
            }
        }

        return balances.getOrDefault(playerId, getBalanceFromDB(playerId));
    }

    public boolean hasBalance(UUID playerId, double amount) {
        return getBalance(playerId) >= amount;
    }

    public void withdraw(UUID playerId, double amount) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        if (amount < 0) {
            throw new IllegalArgumentException("Cannot withdraw negative amount: " + amount);
        }

        if (useVault) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                if (!vaultEconomy.has(player, amount)) {
                    throw new IllegalStateException("Insufficient funds. Required: " + amount
                            + ", has: " + vaultEconomy.getBalance(player));
                }
                vaultEconomy.withdrawPlayer(player, amount);
                return;
            }
        }

        Double newBalance = balances.compute(playerId, (k, v) -> {
            double current = v != null ? v : getBalanceFromDB(playerId);
            if (current < amount) {
                return null;
            }
            return current - amount;
        });
        if (newBalance == null) {
            throw new IllegalStateException("Insufficient funds. Required: " + amount);
        }
        saveBalance(playerId);
    }

    public void deposit(UUID playerId, double amount) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        if (amount < 0) {
            throw new IllegalArgumentException("Cannot deposit negative amount: " + amount);
        }

        if (useVault) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                vaultEconomy.depositPlayer(player, amount);
                return;
            }
        }

        balances.compute(playerId, (k, v) -> {
            double current = v != null ? v : getBalanceFromDB(playerId);
            return current + amount;
        });
        saveBalance(playerId);
    }

    public boolean canAfford(Player player, double amount) {
        if (player == null) return false;
        return getBalance(player.getUniqueId()) >= amount;
    }

    public boolean buyAbility(Player player, String abilityId) {
        Objects.requireNonNull(player, "player cannot be null");
        Objects.requireNonNull(abilityId, "abilityId cannot be null");

        if (!economyEnabled) {
            plugin.getLogger().fine("Economy is disabled. Cannot buy ability.");
            return false;
        }

        AbilityRegistry registry = AbilityRegistry.getInstance();
        Ability ability = registry.getAbility(abilityId);
        if (ability == null) {
            plugin.getLogger().warning("Attempted to buy unknown ability: " + abilityId);
            return false;
        }

        double price = getBuyPrice(abilityId);
        if (price <= 0) {
            plugin.getLogger().warning("Ability " + abilityId + " has no buy price configured.");
            return false;
        }

        UUID playerId = player.getUniqueId();

        if (!hasBalance(playerId, price)) {
            return false;
        }

        try {
            registry.giveAbility(playerId, abilityId, 1);
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Failed to give ability on purchase", e);
            return false;
        }

        try {
            withdraw(playerId, price);
        } catch (IllegalStateException e) {
            registry.removeAbility(playerId, abilityId, 1);
            return false;
        }
        plugin.getLogger().fine(player.getName() + " bought " + abilityId + " for " + price);
        return true;
    }

    public boolean sellAbility(Player player, String abilityId) {
        Objects.requireNonNull(player, "player cannot be null");
        Objects.requireNonNull(abilityId, "abilityId cannot be null");

        if (!economyEnabled) {
            plugin.getLogger().fine("Economy is disabled. Cannot sell ability.");
            return false;
        }

        AbilityRegistry registry = AbilityRegistry.getInstance();
        if (!registry.exists(abilityId)) {
            plugin.getLogger().warning("Attempted to sell unknown ability: " + abilityId);
            return false;
        }

        double price = getSellPrice(abilityId);
        if (price <= 0) {
            return false;
        }

        UUID playerId = player.getUniqueId();
        boolean removed = registry.removeAbility(playerId, abilityId, 1);
        if (!removed) {
            return false;
        }

        deposit(playerId, price);
        plugin.getLogger().fine(player.getName() + " sold " + abilityId + " for " + price);
        return true;
    }

    public double getBuyPrice(String abilityId) {
        Objects.requireNonNull(abilityId, "abilityId cannot be null");

        FileConfiguration shop = plugin.getConfigManager().getConfig("shop");
        if (shop == null) return 0.0;

        String id = abilityId.toLowerCase();

        double price = shop.getDouble("categories.abilities.items." + id + ".buy-price", -1);
        if (price >= 0) return price;

        ConfigurationSection categories = shop.getConfigurationSection("categories");
        if (categories != null) {
            for (String categoryKey : categories.getKeys(false)) {
                String path = "categories." + categoryKey + ".items." + id + ".buy-price";
                if (shop.contains(path)) {
                    return shop.getDouble(path);
                }
            }
        }

        return 0.0;
    }

    public double getSellPrice(String abilityId) {
        Objects.requireNonNull(abilityId, "abilityId cannot be null");

        FileConfiguration shop = plugin.getConfigManager().getConfig("shop");
        if (shop == null) return 0.0;

        String id = abilityId.toLowerCase();

        double price = shop.getDouble("categories.abilities.items." + id + ".sell-price", -1);
        if (price >= 0) return price;

        ConfigurationSection categories = shop.getConfigurationSection("categories");
        if (categories != null) {
            for (String categoryKey : categories.getKeys(false)) {
                String path = "categories." + categoryKey + ".items." + id + ".sell-price";
                if (shop.contains(path)) {
                    return shop.getDouble(path);
                }
            }
        }

        double buyPrice = getBuyPrice(abilityId);
        if (buyPrice > 0) {
            return buyPrice * 0.5;
        }

        return 0.0;
    }

    public boolean isEconomyEnabled() {
        return economyEnabled;
    }

    public void setEconomyEnabled(boolean economyEnabled) {
        this.economyEnabled = economyEnabled;
    }

    public boolean isUsingVault() {
        return useVault;
    }

    public void reload() {
        this.economyEnabled = plugin.getConfigManager().getConfig("config")
                .getBoolean("economy.enabled", false);
        this.vaultChecked = false;
        if (!setupVault()) {
            useVault = false;
            vaultEconomy = null;
        }
    }

    public void saveBalance(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");

        if (useVault) return;

        Double balance = balances.get(playerId);
        if (balance == null) return;

        DatabaseManager db = plugin.getDatabaseManager();
        if (db != null && db.isInitialized()) {
            db.saveBalanceAsync(playerId, balance);
        }
    }

    public double getBalanceFromDB(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId cannot be null");

        DatabaseManager db = plugin.getDatabaseManager();
        if (db != null && db.isInitialized()) {
            try {
                return db.getBalanceFromDB(playerId);
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Failed to get balance from DB for " + playerId, e);
            }
        }
        return 0.0;
    }

    public void saveAllBalances() {
        if (useVault) return;

        DatabaseManager db = plugin.getDatabaseManager();
        if (db == null || !db.isInitialized()) return;

        for (Map.Entry<UUID, Double> entry : balances.entrySet()) {
            db.saveBalanceAsync(entry.getKey(), entry.getValue());
        }
    }

    public Map<UUID, Double> getBalancesSnapshot() {
        return Map.copyOf(balances);
    }
}
