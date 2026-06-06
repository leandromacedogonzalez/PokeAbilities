package com.pokebox.pokeabilities.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConfigManager {

    private static ConfigManager instance;
    private final JavaPlugin plugin;
    private final Map<String, FileConfiguration> configs;
    private final Map<String, File> configFiles;

    private static final List<String> CONFIG_NAMES = List.of(
            "config", "messages", "abilities", "menus", "crates",
            "shop", "database", "sounds", "particles", "rarities"
    );

    private ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.configs = new HashMap<>();
        this.configFiles = new HashMap<>();
        loadConfigs();
    }

    public static ConfigManager init(JavaPlugin plugin) {
        if (instance == null) {
            instance = new ConfigManager(plugin);
        }
        return instance;
    }

    public static ConfigManager getInstance() {
        return instance;
    }

    public void loadConfigs() {
        configs.clear();
        configFiles.clear();
        for (String name : CONFIG_NAMES) {
            loadConfig(name);
        }
    }

    private void loadConfig(String name) {
        File file = new File(plugin.getDataFolder(), name + ".yml");
        configFiles.put(name, file);

        if (!file.exists()) {
            plugin.saveResource(name + ".yml", false);
        }

        FileConfiguration config = YamlConfiguration.loadConfiguration(file);

        try (InputStream defaultStream = plugin.getResource(name + ".yml")) {
            if (defaultStream != null) {
                YamlConfiguration defaultConfig = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(defaultStream, StandardCharsets.UTF_8));
                config.setDefaults(defaultConfig);
            }
        } catch (java.io.IOException e) {
            plugin.getLogger().warning("Failed to close config stream for " + name);
        }

        configs.put(name, config);
    }

    public void reload() {
        loadConfigs();
    }

    public void saveConfig(String name) {
        FileConfiguration config = configs.get(name);
        File file = configFiles.get(name);
        if (config != null && file != null) {
            try {
                config.save(file);
            } catch (Exception e) {
                plugin.getLogger().severe("Could not save config " + name + ".yml: " + e.getMessage());
            }
        }
    }

    public FileConfiguration getConfig(String name) {
        return configs.get(name);
    }

    public String getMessage(String path, String... placeholders) {
        FileConfiguration messages = configs.get("messages");
        if (messages == null || !messages.contains(path)) {
            return "<red>Message not found: " + path + "</red>";
        }
        String message = messages.getString(path);
        if (message == null) {
            return "<red>Message not found: " + path + "</red>";
        }
        if (placeholders != null) {
            for (int i = 0; i < placeholders.length; i++) {
                message = message.replace("{" + i + "}", placeholders[i] != null ? placeholders[i] : "");
            }
        }
        return message;
    }

    public String getMessage(String path) {
        return getMessage(path, (String[]) null);
    }

    public boolean isConfigLoaded(String name) {
        return configs.containsKey(name);
    }

    public void backupConfig(String name) {
        File file = configFiles.get(name);
        if (file != null && file.exists()) {
            File backup = new File(plugin.getDataFolder(), name + "_backup.yml");
            if (file.renameTo(backup)) {
                plugin.getLogger().info("Backed up " + name + ".yml to " + backup.getName());
            }
        }
    }
}
