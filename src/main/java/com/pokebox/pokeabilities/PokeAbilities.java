package com.pokebox.pokeabilities;

import com.pokebox.pokeabilities.ability.AbilityRegistry;
import com.pokebox.pokeabilities.ability.executor.AbilityCommandExecutor;
import com.pokebox.pokeabilities.cache.AbilityCache;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.cooldown.CooldownManager;
import com.pokebox.pokeabilities.crate.CrateManager;
import com.pokebox.pokeabilities.database.DatabaseManager;
import com.pokebox.pokeabilities.economy.EconomyManager;
import com.pokebox.pokeabilities.gui.GuiManager;
import com.pokebox.pokeabilities.hook.HookManager;
import com.pokebox.pokeabilities.listener.AbilityListener;
import com.pokebox.pokeabilities.listener.AntiBuildListener;
import com.pokebox.pokeabilities.stats.StatsManager;

import org.bukkit.Bukkit;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public final class PokeAbilities extends JavaPlugin implements Listener {

    private static PokeAbilities instance;

    private ConfigManager configManager;
    private DatabaseManager databaseManager;
    private AbilityRegistry abilityRegistry;
    private CooldownManager cooldownManager;
    private StatsManager statsManager;
    private EconomyManager economyManager;
    private CrateManager crateManager;
    private GuiManager guiManager;
    private HookManager hookManager;
    private AbilityCache abilityCache;

    private boolean isPaper;
    private int serverVersion;

    public static PokeAbilities getInstance() {
        return instance;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onEnable() {
        instance = this;

        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }

        detectServerSoftware();
        detectServerVersion();

        saveDefaultConfigs();

        this.configManager = ConfigManager.init(this);
        this.abilityCache = new AbilityCache(256);
        this.databaseManager = new DatabaseManager(this);
        this.abilityRegistry = new AbilityRegistry(this);
        this.cooldownManager = new CooldownManager(this);
        this.statsManager = new StatsManager(this);
        this.economyManager = new EconomyManager(this);
        this.crateManager = new CrateManager(this);
        this.guiManager = new GuiManager(this);
        this.hookManager = new HookManager(this);

        AbilityCommandExecutor executor = new AbilityCommandExecutor(this);
        getCommand("pokeabilities").setExecutor(executor);
        getCommand("pokeabilities").setTabCompleter(executor);

        Bukkit.getPluginManager().registerEvents(new AbilityListener(this), this);
        Bukkit.getPluginManager().registerEvents(new AntiBuildListener(), this);

        initializeDatabase();

        abilityRegistry.loadAbilities();

        if (hookManager.isPlaceholderAPIEnabled()) {
            new com.pokebox.pokeabilities.hook.PlaceholderHook(PokeAbilities.getInstance()).register();
            getLogger().info("PlaceholderAPI expansion registered.");
        }

        getLogger().info("PokeAbilities v" + getDescription().getVersion() + " enabled. Server: " +
                (isPaper ? "Paper" : "Bukkit/CraftBukkit") + " " + serverVersion + ".x");
    }

    @Override
    public void onDisable() {
        if (statsManager != null) {
            statsManager.saveAll();
        }
        if (cooldownManager != null) {
            cooldownManager.saveToDatabase();
        }
        com.pokebox.pokeabilities.ability.type.pokemon.PikachuShockAbility.resetStunnedPlayers();
        com.pokebox.pokeabilities.util.BlockUtils.clearAll();
        if (databaseManager != null) {
            databaseManager.shutdown();
        }
        if (abilityCache != null) {
            abilityCache.clear();
        }
        com.pokebox.pokeabilities.ability.type.ExplosiveEggAbility.resetLazyRegistration();
        com.pokebox.pokeabilities.ability.type.PoisonBombAbility.resetLazyRegistration();
        Bukkit.getScheduler().cancelTasks(this);
        getLogger().info("PokeAbilities disabled.");
    }

    private void detectServerSoftware() {
        try {
            Class.forName("com.destroystokyo.paper.PaperConfig");
            this.isPaper = true;
        } catch (ClassNotFoundException e) {
            this.isPaper = false;
        }
    }

    private void detectServerVersion() {
        String bukkitVersion = Bukkit.getBukkitVersion();
        String[] parts = bukkitVersion.split("\\.");
        if (parts.length >= 2) {
            try {
                this.serverVersion = Integer.parseInt(parts.length >= 2 ? parts[1] : parts[0]);
            } catch (NumberFormatException e) {
                this.serverVersion = 0;
            }
        }
    }

    private void initializeDatabase() {
        try {
            databaseManager.initialize();
            getLogger().info("Database initialized (" + databaseManager.getType() + ").");
        } catch (Exception e) {
            getLogger().severe("Failed to initialize database: " + e.getMessage());
            getLogger().severe("The plugin will still work but data persistence is disabled.");
        }
    }

    private void saveDefaultConfigs() {
        String[] configs = {
                "config.yml", "messages.yml", "abilities.yml",
                "menus.yml", "crates.yml", "shop.yml", "database.yml",
                "sounds.yml", "particles.yml", "rarities.yml"
        };
        for (String config : configs) {
            if (!new java.io.File(getDataFolder(), config).exists()) {
                saveResource(config, false);
            }
        }
    }

    public int getServerVersion() {
        return serverVersion;
    }

    public boolean isPaper() {
        return isPaper;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public AbilityRegistry getAbilityRegistry() {
        return abilityRegistry;
    }

    public CooldownManager getCooldownManager() {
        return cooldownManager;
    }

    public StatsManager getStatsManager() {
        return statsManager;
    }

    public EconomyManager getEconomyManager() {
        return economyManager;
    }

    public CrateManager getCrateManager() {
        return crateManager;
    }

    public GuiManager getGuiManager() {
        return guiManager;
    }

    public HookManager getHookManager() {
        return hookManager;
    }

    public AbilityCache getAbilityCache() {
        return abilityCache;
    }
}
