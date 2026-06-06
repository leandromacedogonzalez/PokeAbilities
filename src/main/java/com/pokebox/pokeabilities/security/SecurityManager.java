package com.pokebox.pokeabilities.security;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.config.ConfigManager;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class SecurityManager {

    private static volatile SecurityManager instance;

    private final PokeAbilities plugin;
    private final ConfigManager configManager;
    private final Map<UUID, ClickTracker> clickTrackers;
    private final Map<UUID, Map<String, Long>> eventSpamTracker;
    private final Map<UUID, List<String>> dupeAttemptLog;
    private int maxClickRate;
    private int spamThresholdMs;
    private int dupeWindowTicks;
    private boolean enforceNbtValidation;
    private boolean trackDupeAttempts;
    private int cleanupTaskId;

    private SecurityManager() {
        this.plugin = PokeAbilities.getInstance();
        this.configManager = ConfigManager.getInstance();
        this.clickTrackers = new ConcurrentHashMap<>();
        this.eventSpamTracker = new ConcurrentHashMap<>();
        this.dupeAttemptLog = new ConcurrentHashMap<>();
        loadConfig();
        startCleanupTask();
        instance = this;
    }

    public static SecurityManager getInstance() {
        if (instance == null) {
            synchronized (SecurityManager.class) {
                if (instance == null) {
                    instance = new SecurityManager();
                }
            }
        }
        return instance;
    }

    public void loadConfig() {
        var config = configManager.getConfig("config");
        if (config == null) return;
        this.maxClickRate = config.getInt("security.max-click-rate", 20);
        this.spamThresholdMs = config.getInt("security.spam-threshold-ms", 500);
        this.dupeWindowTicks = config.getInt("security.dupe-window-ticks", 100);
        this.enforceNbtValidation = config.getBoolean("security.enforce-nbt-validation", true);
        this.trackDupeAttempts = config.getBoolean("security.track-dupe-attempts", true);
    }

    public boolean isItemSpoofed(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) return false;
        if (!item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        var pdc = meta.getPersistentDataContainer();
        String abilityId = pdc.get(
                new org.bukkit.NamespacedKey(plugin, "ability_id"), PersistentDataType.STRING);
        if (abilityId == null) return false;
        if (!enforceNbtValidation) return false;
        String checksum = pdc.get(
                new org.bukkit.NamespacedKey(plugin, "ability_checksum"), PersistentDataType.STRING);
        if (checksum == null) return true;
        String expected = generateChecksum(abilityId, item.getType().name());
        return !checksum.equals(expected);
    }

    public boolean hasValidNBT(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        var pdc = meta.getPersistentDataContainer();
        var key = new org.bukkit.NamespacedKey(plugin, "ability_id");
        String abilityId = pdc.get(key, PersistentDataType.STRING);
        if (abilityId == null || abilityId.isEmpty()) return false;
        if (!enforceNbtValidation) return true;
        var checksumKey = new org.bukkit.NamespacedKey(plugin, "ability_checksum");
        String checksum = pdc.get(checksumKey, PersistentDataType.STRING);
        if (checksum == null) return false;
        String expected = generateChecksum(abilityId, item.getType().name());
        return checksum.equals(expected);
    }

    public boolean isValidAbilityItem(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) return false;
        if (!item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        var pdc = meta.getPersistentDataContainer();
        var key = new org.bukkit.NamespacedKey(plugin, "ability_id");
        String abilityId = pdc.get(key, PersistentDataType.STRING);
        if (abilityId == null || abilityId.isEmpty()) return false;
        com.pokebox.pokeabilities.ability.AbilityRegistry registry =
                com.pokebox.pokeabilities.ability.AbilityRegistry.getInstance();
        if (registry == null) return false;
        Ability ability = registry.getAbility(abilityId);
        if (ability == null) return false;
        if (!ability.getMaterial().equals(item.getType())) return false;
        if (ability.getCustomModelData() > 0) {
            if (!meta.hasCustomModelData()) return false;
            if (meta.getCustomModelData() != ability.getCustomModelData()) return false;
        }
        return !enforceNbtValidation || !isItemSpoofed(item);
    }

    public boolean isAsyncViolation(AsyncPlayerPreLoginEvent event) {
        if (event == null) return false;
        String hostname = event.getHostname();
        if (hostname == null) return false;
        String ip = event.getAddress() != null ? event.getAddress().getHostAddress() : "";
        var config = configManager.getConfig("config");
        if (config == null) return false;
        List<String> blockedIps = config.getStringList("security.blocked-ips");
        if (blockedIps.contains(ip)) return true;
        List<String> blockedHosts = config.getStringList("security.blocked-hostnames");
        for (String blocked : blockedHosts) {
            if (hostname.toLowerCase().contains(blocked.toLowerCase())) return true;
        }
        return false;
    }

    public void validateItemNBT(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        var pdc = meta.getPersistentDataContainer();
        var key = new org.bukkit.NamespacedKey(plugin, "ability_id");
        String abilityId = pdc.get(key, PersistentDataType.STRING);
        if (abilityId == null || abilityId.isEmpty()) return;
        if (!enforceNbtValidation) return;
        var checksumKey = new org.bukkit.NamespacedKey(plugin, "ability_checksum");
        String existing = pdc.get(checksumKey, PersistentDataType.STRING);
        String expected = generateChecksum(abilityId, item.getType().name());
        if (!expected.equals(existing)) {
            pdc.set(checksumKey, PersistentDataType.STRING, expected);
            item.setItemMeta(meta);
        }
    }

    public boolean isClickSpam(Player player) {
        if (player == null) return false;
        if (player.hasPermission("pokeabilities.bypass.spam")) return false;
        ClickTracker tracker = clickTrackers.computeIfAbsent(
                player.getUniqueId(), k -> new ClickTracker());
        return tracker.isSpam(maxClickRate);
    }

    public boolean isEventSpam(Player player, String eventType) {
        if (player == null || eventType == null) return false;
        if (player.hasPermission("pokeabilities.bypass.spam")) return false;
        long now = System.currentTimeMillis();
        Map<String, Long> playerEvents = eventSpamTracker.computeIfAbsent(
                player.getUniqueId(), k -> new ConcurrentHashMap<>());
        Long lastTime = playerEvents.get(eventType);
        if (lastTime != null && (now - lastTime) < spamThresholdMs) {
            return true;
        }
        playerEvents.put(eventType, now);
        return false;
    }

    public boolean isInventoryExploit(InventoryClickEvent event) {
        if (event == null) return false;
        if (event.getInventory() == null) return false;
        InventoryType type = event.getInventory().getType();
        if (type == InventoryType.CRAFTING || type == InventoryType.PLAYER) {
            int slot = event.getSlot();
            if (slot == 39 || slot == 38 || slot == 37 || slot == 36) return true;
        }
        if (type == InventoryType.ANVIL || type == InventoryType.GRINDSTONE
                || type == InventoryType.CARTOGRAPHY || type == InventoryType.LOOM
                || type == InventoryType.STONECUTTER || type == InventoryType.SMITHING) {
            if (event.getRawSlot() == 2) return true;
        }
        if (event.getClick().isCreativeAction()) return true;
        return false;
    }

    public boolean isDupeAttempt(Player player, ItemStack item) {
        if (player == null || item == null || !trackDupeAttempts) return false;
        if (!Ability.isAbilityItem(item)) return false;
        UUID playerId = player.getUniqueId();
        String itemKey = item.getType().name() + ":" + item.getAmount();
        long now = System.currentTimeMillis();
        List<String> recentItems = dupeAttemptLog.get(playerId);
        if (recentItems == null) {
            dupeAttemptLog.put(playerId, Collections.synchronizedList(new ArrayList<>()));
            recentItems = dupeAttemptLog.get(playerId);
        }
        long window = dupeWindowTicks * 50L;
        synchronized (recentItems) {
            recentItems.removeIf(entry -> {
                String[] parts = entry.split("\\|");
                if (parts.length < 2) return true;
                try {
                    return (now - Long.parseLong(parts[0])) > window;
                } catch (NumberFormatException e) {
                    return true;
                }
            });
            for (String entry : recentItems) {
                String[] parts = entry.split("\\|");
                if (parts.length >= 2 && parts[1].equals(itemKey)) {
                    return true;
                }
            }
            recentItems.add(now + "|" + itemKey);
        }
        return false;
    }

    public void trackClick(Player player) {
        if (player == null) return;
        ClickTracker tracker = clickTrackers.computeIfAbsent(
                player.getUniqueId(), k -> new ClickTracker());
        tracker.addTimestamp(System.currentTimeMillis());
    }

    public int getClickRate(Player player) {
        if (player == null) return 0;
        ClickTracker tracker = clickTrackers.get(player.getUniqueId());
        if (tracker == null) return 0;
        return tracker.getClickRate();
    }

    public Map<UUID, ClickTracker> getClickTrackers() {
        return Collections.unmodifiableMap(clickTrackers);
    }

    public void cleanupOldEntries() {
        long now = System.currentTimeMillis();
        long oneMinute = 60000L;
        clickTrackers.entrySet().removeIf(entry -> {
            if (entry.getValue() == null) return true;
            entry.getValue().cleanup(now);
            if (entry.getValue().timestamps.isEmpty()) return true;
            return false;
        });
        eventSpamTracker.entrySet().removeIf(entry -> {
            if (entry.getValue() == null) return true;
            entry.getValue().values().removeIf(time -> (now - time) > oneMinute);
            return entry.getValue().isEmpty();
        });
        dupeAttemptLog.entrySet().removeIf(entry -> {
            if (entry.getValue() == null) return true;
            long window = dupeWindowTicks * 50L;
            synchronized (entry.getValue()) {
                entry.getValue().removeIf(e -> {
                    String[] parts = e.split("\\|");
                    if (parts.length < 2) return true;
                    try {
                        return (now - Long.parseLong(parts[0])) > Math.max(window, oneMinute);
                    } catch (NumberFormatException ex) {
                        return true;
                    }
                });
                return entry.getValue().isEmpty();
            }
        });
    }

    private void startCleanupTask() {
        this.cleanupTaskId = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            try {
                cleanupOldEntries();
            } catch (Exception ignored) {
            }
        }, 1200L, 1200L).getTaskId();
    }

    public void cancelCleanupTask() {
        Bukkit.getScheduler().cancelTask(cleanupTaskId);
    }

    @SuppressWarnings("deprecation")
    private String generateChecksum(String abilityId, String materialName) {
        String raw = abilityId + ":" + materialName + ":" + plugin.getDescription().getVersion();
        return Integer.toHexString(raw.hashCode());
    }

    public static class ClickTracker {
        private final List<Long> timestamps;

        public ClickTracker() {
            this.timestamps = Collections.synchronizedList(new ArrayList<>());
        }

        public void addTimestamp(long timestamp) {
            timestamps.add(timestamp);
        }

        public boolean isSpam(int maxClickRate) {
            cleanup(System.currentTimeMillis());
            return timestamps.size() > maxClickRate;
        }

        public int getClickRate() {
            long now = System.currentTimeMillis();
            cleanup(now);
            return timestamps.size();
        }

        public void cleanup(long now) {
            long oneSecondAgo = now - 1000L;
            timestamps.removeIf(t -> t < oneSecondAgo);
        }

        public List<Long> getTimestamps() {
            return List.copyOf(timestamps);
        }
    }
}
