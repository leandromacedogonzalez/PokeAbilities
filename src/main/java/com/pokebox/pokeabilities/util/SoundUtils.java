package com.pokebox.pokeabilities.util;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.config.ConfigManager;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

public class SoundUtils {

    private static PokeAbilities plugin;

    private SoundUtils() {
    }

    public static void init(PokeAbilities plugin) {
        SoundUtils.plugin = plugin;
    }

    public static void playSound(Player player, String soundKey) {
        if (player == null || soundKey == null || soundKey.isEmpty()) return;

        FileConfiguration soundsConfig = plugin.getConfigManager().getConfig("sounds");
        if (soundsConfig == null) return;

        String path = "sounds." + soundKey;
        if (!soundsConfig.contains(path)) return;

        String soundName = soundsConfig.getString(path + ".sound");
        if (soundName == null) return;

        float volume = (float) soundsConfig.getDouble(path + ".volume", 1.0);
        float pitch = (float) soundsConfig.getDouble(path + ".pitch", 1.0);

        Sound sound = parseSound(soundName);
        if (sound != null) {
            player.playSound(player.getLocation(), sound, volume, pitch);
        } else {
            try {
                player.playSound(player.getLocation(), soundName, volume, pitch);
            } catch (Exception ignored) {
            }
        }
    }

    public static void playSound(Location location, String soundKey) {
        if (location == null || location.getWorld() == null || soundKey == null) return;

        FileConfiguration soundsConfig = plugin.getConfigManager().getConfig("sounds");
        if (soundsConfig == null) return;

        String path = "sounds." + soundKey;
        if (!soundsConfig.contains(path)) return;

        String soundName = soundsConfig.getString(path + ".sound");
        if (soundName == null) return;

        float volume = (float) soundsConfig.getDouble(path + ".volume", 1.0);
        float pitch = (float) soundsConfig.getDouble(path + ".pitch", 1.0);

        Sound sound = parseSound(soundName);
        if (sound != null) {
            location.getWorld().playSound(location, sound, volume, pitch);
        } else {
            try {
                location.getWorld().playSound(location, soundName, volume, pitch);
            } catch (Exception ignored) {
            }
        }
    }

    public static void playSound(Player player, Sound sound, float volume, float pitch) {
        if (player == null || sound == null) return;
        player.playSound(player.getLocation(), sound, volume, pitch);
    }

    public static void playSound(Location location, Sound sound, float volume, float pitch) {
        if (location == null || location.getWorld() == null || sound == null) return;
        location.getWorld().playSound(location, sound, volume, pitch);
    }

    @SuppressWarnings("deprecation")
    public static Sound parseSound(String soundName) {
        if (soundName == null || soundName.isEmpty()) return null;
        try {
            return Sound.valueOf(soundName.toUpperCase().replace(" ", "_").replace(".", "_"));
        } catch (IllegalArgumentException e) {
            try {
                return Sound.valueOf(soundName.toUpperCase());
            } catch (IllegalArgumentException e2) {
                return null;
            }
        }
    }

    public static boolean soundExists(String soundName) {
        return parseSound(soundName) != null;
    }

    public static void playSound(Player player, String soundName, float volume, float pitch) {
        if (player == null || soundName == null) return;
        Sound sound = parseSound(soundName);
        if (sound != null) {
            player.playSound(player.getLocation(), sound, volume, pitch);
        } else {
            try {
                player.playSound(player.getLocation(), soundName, volume, pitch);
            } catch (Exception ignored) {
            }
        }
    }

    public static void playSound(Location location, String soundName, float volume, float pitch) {
        if (location == null || location.getWorld() == null || soundName == null) return;
        Sound sound = parseSound(soundName);
        if (sound != null) {
            location.getWorld().playSound(location, sound, volume, pitch);
        } else {
            try {
                location.getWorld().playSound(location, soundName, volume, pitch);
            } catch (Exception ignored) {
            }
        }
    }
}
