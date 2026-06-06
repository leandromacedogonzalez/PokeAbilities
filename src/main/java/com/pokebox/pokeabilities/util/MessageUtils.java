package com.pokebox.pokeabilities.util;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.config.ConfigManager;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MessageUtils {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{([^}]+)\\}");

    private static PokeAbilities plugin;
    private static ConfigManager configManager;

    private MessageUtils() {
    }

    public static void init(PokeAbilities plugin) {
        MessageUtils.plugin = plugin;
        MessageUtils.configManager = plugin.getConfigManager();
    }

    public static Component format(String message) {
        if (message == null || message.isEmpty()) return Component.empty();
        return MINI_MESSAGE.deserialize(message);
    }

    public static Component format(String message, Map<String, String> placeholders) {
        if (message == null || message.isEmpty()) return Component.empty();
        String resolved = replacePlaceholdersText(message, placeholders);
        return MINI_MESSAGE.deserialize(resolved);
    }

    public static List<Component> format(List<String> messages) {
        if (messages == null || messages.isEmpty()) return Collections.emptyList();
        List<Component> result = new ArrayList<>();
        for (String msg : messages) {
            result.add(format(msg));
        }
        return result;
    }

    public static void sendMessage(Player player, String path) {
        if (player == null || path == null) return;
        String message = getMessage(path);
        if (message.isEmpty()) return;
        player.sendMessage(MINI_MESSAGE.deserialize(message));
    }

    public static void sendMessage(Player player, String path, Map<String, String> placeholders) {
        if (player == null || path == null) return;
        String message = getMessage(path);
        if (message.isEmpty()) return;
        String resolved = replacePlaceholdersText(message, placeholders);
        player.sendMessage(MINI_MESSAGE.deserialize(resolved));
    }

    public static void sendTitle(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        if (player == null) return;
        Audience audience = (Audience) player;
        Component titleComponent = title != null ? MINI_MESSAGE.deserialize(title) : Component.empty();
        Component subtitleComponent = subtitle != null ? MINI_MESSAGE.deserialize(subtitle) : Component.empty();
        Title.Times times = Title.Times.times(
                Duration.ofMillis(fadeIn * 50L),
                Duration.ofMillis(stay * 50L),
                Duration.ofMillis(fadeOut * 50L));
        Title titleObj = Title.title(titleComponent, subtitleComponent, times);
        audience.showTitle(titleObj);
    }

    public static void sendActionBar(Player player, String message) {
        if (player == null || message == null || message.isEmpty()) return;
        Audience audience = (Audience) player;
        audience.sendActionBar(MINI_MESSAGE.deserialize(message));
    }

    public static String colorize(String text) {
        if (text == null || text.isEmpty()) return "";
        Component deserialized = MINI_MESSAGE.deserialize(text);
        return MINI_MESSAGE.serialize(deserialized);
    }

    public static Component replacePlaceholders(Component component, Map<String, String> placeholders) {
        if (component == null || placeholders == null || placeholders.isEmpty()) return component;
        String serialized = MINI_MESSAGE.serialize(component);
        String resolved = replacePlaceholdersText(serialized, placeholders);
        return MINI_MESSAGE.deserialize(resolved);
    }

    public static String stripTags(String message) {
        if (message == null || message.isEmpty()) return "";
        return MINI_MESSAGE.stripTags(message);
    }

    public static TagResolver[] createTagResolvers(Map<String, String> placeholders) {
        if (placeholders == null || placeholders.isEmpty()) return new TagResolver[0];
        List<TagResolver> resolvers = new ArrayList<>();
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            resolvers.add(Placeholder.parsed(entry.getKey(), entry.getValue()));
        }
        return resolvers.toArray(new TagResolver[0]);
    }

    public static void broadcast(String path) {
        String message = getMessage(path);
        if (message.isEmpty()) return;
        Component component = MINI_MESSAGE.deserialize(message);
        plugin.getServer().broadcast(component);
    }

    public static void broadcast(String path, Map<String, String> placeholders) {
        String message = getMessage(path);
        if (message.isEmpty()) return;
        String resolved = replacePlaceholdersText(message, placeholders);
        plugin.getServer().broadcast(MINI_MESSAGE.deserialize(resolved));
    }

    private static String getMessage(String path) {
        if (configManager == null) return "<red>Config not loaded</red>";
        FileConfiguration messages = configManager.getConfig("messages");
        if (messages == null || !messages.contains(path)) {
            return "<red>Message not found: " + path + "</red>";
        }
        String msg = messages.getString(path);
        return msg != null ? msg : "";
    }

    private static String replacePlaceholdersText(String text, Map<String, String> placeholders) {
        if (text == null || placeholders == null || placeholders.isEmpty()) return text;
        StringBuffer sb = new StringBuffer();
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(text);
        while (matcher.find()) {
            String key = matcher.group(1);
            String replacement = placeholders.getOrDefault(key, matcher.group(0));
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
