package com.pokebox.pokeabilities.hook;

import com.pokebox.pokeabilities.PokeAbilities;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.logging.Level;

public class HookManager {

    private static HookManager instance;

    private final PokeAbilities plugin;

    private boolean placeholderAPI;
    private boolean vault;
    private boolean worldGuard;
    private boolean oraxen;
    private boolean fancyHolograms;
    private boolean fancyNPCs;
    private boolean protocolLib;
    private boolean luckPerms;

    private WorldGuardHook worldGuardHook;
    private LuckPermsHook luckPermsHook;
    private OraxenHook oraxenHook;

    @SuppressWarnings("this-escape")
    public HookManager(PokeAbilities plugin) {
        this.plugin = plugin;
        instance = this;
        initialize();
    }

    public static HookManager getInstance() {
        return instance;
    }

    public void initialize() {
        this.placeholderAPI = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
        this.vault = setupVault();
        this.worldGuard = Bukkit.getPluginManager().isPluginEnabled("WorldGuard");
        this.oraxen = Bukkit.getPluginManager().isPluginEnabled("Oraxen");
        if (oraxen) {
            try {
                this.oraxenHook = new OraxenHook();
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Failed to initialize Oraxen hook", e);
                this.oraxen = false;
            }
        }
        this.fancyHolograms = Bukkit.getPluginManager().isPluginEnabled("FancyHolograms");
        this.fancyNPCs = Bukkit.getPluginManager().isPluginEnabled("FancyNPCs");
        this.protocolLib = Bukkit.getPluginManager().isPluginEnabled("ProtocolLib");
        this.luckPerms = setupLuckPerms();

        if (worldGuard) {
            try {
                this.worldGuardHook = new WorldGuardHook();
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Failed to initialize WorldGuard hook", e);
                this.worldGuard = false;
            }
        }

        if (worldGuard) {
            Bukkit.getScheduler().runTaskLater(plugin, WorldGuardHook::registerFlag, 40L);
        }

        logHookStatus();
    }

    private boolean setupVault() {
        if (!Bukkit.getPluginManager().isPluginEnabled("Vault")) return false;
        try {
            RegisteredServiceProvider<net.milkbowl.vault.economy.Economy> rsp =
                    Bukkit.getServicesManager().getRegistration(net.milkbowl.vault.economy.Economy.class);
            return rsp != null && rsp.getProvider() != null;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean setupLuckPerms() {
        if (!Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) return false;
        try {
            this.luckPermsHook = new LuckPermsHook();
            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Failed to initialize LuckPerms hook", e);
            return false;
        }
    }

    private void logHookStatus() {
        plugin.getLogger().info("--- Hook Status ---");
        plugin.getLogger().info("PlaceholderAPI: " + (placeholderAPI ? "enabled" : "disabled"));
        plugin.getLogger().info("Vault: " + (vault ? "enabled" : "disabled"));
        plugin.getLogger().info("WorldGuard: " + (worldGuard ? "enabled" : "disabled"));
        plugin.getLogger().info("LuckPerms: " + (luckPerms ? "enabled" : "disabled"));
        plugin.getLogger().info("Oraxen: " + (oraxen ? "enabled" : "disabled"));
        plugin.getLogger().info("FancyHolograms: " + (fancyHolograms ? "enabled" : "disabled"));
        plugin.getLogger().info("FancyNPCs: " + (fancyNPCs ? "enabled" : "disabled"));
        plugin.getLogger().info("ProtocolLib: " + (protocolLib ? "enabled" : "disabled"));
        plugin.getLogger().info("--------------------");
    }

    public boolean isPlaceholderAPIEnabled() {
        return placeholderAPI;
    }

    public boolean isVaultEnabled() {
        return vault;
    }

    public boolean isWorldGuardEnabled() {
        return worldGuard;
    }

    public boolean isOraxenEnabled() {
        return oraxen;
    }

    public boolean isFancyHologramsEnabled() {
        return fancyHolograms;
    }

    public boolean isFancyNPCsEnabled() {
        return fancyNPCs;
    }

    public boolean isProtocolLibEnabled() {
        return protocolLib;
    }

    public boolean isLuckPermsEnabled() {
        return luckPerms;
    }

    public boolean canUseAbility(Player player, Location location) {
        if (!worldGuard || worldGuardHook == null) return true;
        return worldGuardHook.canUseAbility(player, location);
    }

    public String getPrefix(Player player) {
        if (!luckPerms || luckPermsHook == null) return "";
        return luckPermsHook.getPrefix(player);
    }

    public String getSuffix(Player player) {
        if (!luckPerms || luckPermsHook == null) return "";
        return luckPermsHook.getSuffix(player);
    }

    public boolean hasPermission(Player player, String permission) {
        if (!luckPerms || luckPermsHook == null) {
            return player.hasPermission(permission);
        }
        return luckPermsHook.hasPermission(player, permission);
    }

    public WorldGuardHook getWorldGuardHook() {
        return worldGuardHook;
    }

    public LuckPermsHook getLuckPermsHook() {
        return luckPermsHook;
    }

    public OraxenHook getOraxenHook() {
        return oraxenHook;
    }

    public void reload() {
        initialize();
    }
}
