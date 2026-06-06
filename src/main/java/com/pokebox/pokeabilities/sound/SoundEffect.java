package com.pokebox.pokeabilities.sound;

import com.pokebox.pokeabilities.config.ConfigManager;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.Objects;

public class SoundEffect {

    private final Sound sound;
    private final float volume;
    private final float pitch;
    private final boolean enabled;

    public SoundEffect(Sound sound, float volume, float pitch, boolean enabled) {
        this.sound = Objects.requireNonNull(sound, "sound cannot be null");
        this.volume = Math.max(0, volume);
        this.pitch = Math.max(0, pitch);
        this.enabled = enabled;
    }

    @SuppressWarnings("deprecation")
    public SoundEffect(ConfigurationSection section) {
        Objects.requireNonNull(section, "section cannot be null");
        String soundName = section.getString("sound", "BLOCK_NOTE_BLOCK_PLING");
        Sound parsedSound;
        try {
            parsedSound = Sound.valueOf(soundName.toUpperCase());
        } catch (IllegalArgumentException e) {
            parsedSound = Sound.BLOCK_NOTE_BLOCK_PLING;
        }
        this.sound = parsedSound;
        this.volume = (float) Math.max(0, section.getDouble("volume", 1.0));
        this.pitch = (float) Math.max(0, section.getDouble("pitch", 1.0));
        this.enabled = section.getBoolean("enabled", true);
    }

    public static SoundEffect load(String path, ConfigManager config) {
        Objects.requireNonNull(path, "path cannot be null");
        Objects.requireNonNull(config, "config cannot be null");
        ConfigurationSection section = config.getConfig("sounds").getConfigurationSection(path);
        if (section == null) return null;
        return new SoundEffect(section);
    }

    public void play(Player player) {
        if (!enabled || player == null || !player.isOnline()) return;
        player.playSound(player.getLocation(), sound, volume, pitch);
    }

    public void play(Location location) {
        if (!enabled || location == null || location.getWorld() == null) return;
        location.getWorld().playSound(location, sound, volume, pitch);
    }

    public void play(World world, Location location) {
        if (!enabled || world == null || location == null) return;
        world.playSound(location, sound, volume, pitch);
    }

    public Sound getSound() { return sound; }
    public float getVolume() { return volume; }
    public float getPitch() { return pitch; }
    public boolean isEnabled() { return enabled; }
}
