package com.pokebox.pokeabilities.crate;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityRegistry;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.util.ItemBuilder;
import com.pokebox.pokeabilities.util.VersionUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.Particle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

public class CrateManager {

    private static CrateManager instance;

    private final PokeAbilities plugin;
    private final ConfigManager config;
    private final Map<String, Crate> crates;
    private final NamespacedKey crateKey;
    private final NamespacedKey keyCrateIdKey;

    @SuppressWarnings("this-escape")
    public CrateManager(PokeAbilities plugin) {
        this.plugin = plugin;
        this.config = ConfigManager.getInstance();
        this.crates = new HashMap<>();
        this.crateKey = new NamespacedKey(plugin, "crate_id");
        this.keyCrateIdKey = new NamespacedKey(plugin, "key_crate_id");
        instance = this;
        loadCrates();
    }

    public static CrateManager getInstance() {
        return instance;
    }

    @SuppressWarnings("deprecation")
    public void loadCrates() {
        crates.clear();
        FileConfiguration cfg = config.getConfig("crates");
        if (cfg == null) {
            plugin.getLogger().warning("crates.yml is not loaded.");
            return;
        }
        ConfigurationSection cratesSection = cfg.getConfigurationSection("crates");
        if (cratesSection == null) {
            plugin.getLogger().warning("crates.yml contains no 'crates' section.");
            return;
        }
        for (String id : cratesSection.getKeys(false)) {
            try {
                ConfigurationSection sec = cratesSection.getConfigurationSection(id);
                if (sec == null) continue;

                String displayName = sec.getString("display-name", id);
                String materialName = sec.getString("material", "CHEST");
                Material material = Material.getMaterial(materialName.toUpperCase());
                if (material == null || !material.isItem()) material = Material.CHEST;

                int customModelData = sec.getInt("custom-model-data", 0);
                double price = sec.getDouble("price", 0);
                String keyMaterialName = sec.getString("key-material", "TRIPWIRE_HOOK");
                Material keyMat = Material.getMaterial(keyMaterialName.toUpperCase());
                if (keyMat == null || !keyMat.isItem()) keyMat = Material.TRIPWIRE_HOOK;
                String keyMaterial = keyMat.name();

                boolean fireworkEnabled = sec.getBoolean("firework-enabled", true);

                String particleName = sec.getString("particle", "FIREWORK");
                Particle particleType;
                try {
                    particleType = Particle.valueOf(particleName.toUpperCase());
                } catch (IllegalArgumentException e) {
                    particleType = VersionUtils.getFirework();
                }

                String soundName = sec.getString("open-sound", "BLOCK_CHEST_OPEN");
                Sound openSound;
                try {
                    openSound = Sound.valueOf(soundName.toUpperCase());
                } catch (IllegalArgumentException e) {
                    openSound = Sound.BLOCK_CHEST_OPEN;
                }

                List<CrateItem> items = new ArrayList<>();
                ConfigurationSection itemsSection = sec.getConfigurationSection("items");
                if (itemsSection != null) {
                    for (String key : itemsSection.getKeys(false)) {
                        ConfigurationSection itemSec = itemsSection.getConfigurationSection(key);
                        if (itemSec == null) continue;

                        String abilityId = itemSec.getString("ability-id");
                        if (abilityId == null || abilityId.isEmpty()) continue;

                        double weight = itemSec.getDouble("weight", 1.0);
                        weight = Math.max(0.01, weight);

                        ItemStack displayItem = null;
                        ConfigurationSection displaySec = itemSec.getConfigurationSection("display-item");
                        if (displaySec != null) {
                            displayItem = loadDisplayItem(displaySec, abilityId);
                        }
                        if (displayItem == null) {
                            Ability ability = AbilityRegistry.getInstance().getAbility(abilityId);
                            if (ability != null) {
                                displayItem = ability.createItem(1);
                            } else {
                                displayItem = new ItemStack(Material.BARRIER);
                                ItemMeta meta = displayItem.getItemMeta();
                                if (meta != null) {
                                    meta.displayName(Component.text(abilityId));
                                    displayItem.setItemMeta(meta);
                                }
                            }
                        }

                        items.add(new CrateItem(abilityId, weight, displayItem));
                    }
                }

                if (items.isEmpty()) {
                    plugin.getLogger().warning("Crate '" + id + "' has no items, skipping.");
                    continue;
                }

                Crate crate = new Crate(id, displayName, material, customModelData,
                        price, keyMaterial, items, fireworkEnabled, particleType, openSound);
                crates.put(id.toLowerCase(), crate);
                plugin.getLogger().fine("Loaded crate: " + id);
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Failed to load crate '" + id + "'", e);
            }
        }
        plugin.getLogger().info("Loaded " + crates.size() + " crates.");
    }

    private ItemStack loadDisplayItem(ConfigurationSection sec, String abilityId) {
        String matName = sec.getString("material", "BARRIER");
        Material mat = Material.getMaterial(matName.toUpperCase());
        if (mat == null || !mat.isItem()) mat = Material.BARRIER;

        ItemStack item = new ItemStack(mat, 1);

        String name = sec.getString("name");
        int cmd = sec.getInt("custom-model-data", 0);

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        if (name != null && !name.isEmpty()) {
            meta.displayName(MiniMessage.miniMessage().deserialize(name));
        } else {
            Ability ability = AbilityRegistry.getInstance().getAbility(abilityId);
            if (ability != null) {
                meta.displayName(ability.getDisplayName());
            } else {
                meta.displayName(Component.text(abilityId));
            }
        }

        if (cmd > 0) {
            meta.setCustomModelData(cmd);
        }

        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE,
                ItemFlag.HIDE_ENCHANTS);
        if (ItemBuilder.getHideSpecificsFlag() != null) {
            meta.addItemFlags(ItemBuilder.getHideSpecificsFlag());
        }

        item.setItemMeta(meta);
        return item;
    }

    public Crate getCrate(String id) {
        if (id == null) return null;
        return crates.get(id.toLowerCase());
    }

    public List<Crate> getAllCrates() {
        return List.copyOf(crates.values());
    }

    public void openCratePreview(Player player, String crateId) {
        Crate crate = getCrate(crateId);
        if (crate == null) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    config.getMessage("crate-not-found", crateId)));
            return;
        }

        int size = Math.min(54, ((crate.items.size() / 9) + 1) * 9);
        if (size < 9) size = 9;

        Component title = MiniMessage.miniMessage().deserialize(
                config.getMessage("crate-preview-title", crate.displayName));
        Inventory inv = Bukkit.createInventory(null, size, title);

        int slot = 0;
        for (CrateItem citem : crate.items) {
            if (slot >= size) break;
            ItemStack display = citem.displayItem.clone();
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                List<Component> lore = meta.lore();
                if (lore == null) lore = new ArrayList<>();
                lore.add(Component.empty());
                lore.add(MiniMessage.miniMessage().deserialize(
                        config.getMessage("crate-preview-weight", String.format("%.1f", citem.weight))));
                meta.lore(lore);
                meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE,
                        ItemFlag.HIDE_ENCHANTS);
                if (ItemBuilder.getHideSpecificsFlag() != null) {
                    meta.addItemFlags(ItemBuilder.getHideSpecificsFlag());
                }
                display.setItemMeta(meta);
            }
            inv.setItem(slot, display);
            slot++;
        }

        player.openInventory(inv);

        if (plugin.getGuiManager() != null) {
            plugin.getGuiManager().registerCratePreview(player, inv);
        }
    }

    public ItemStack createCrateKey(String crateId) {
        Crate crate = getCrate(crateId);
        if (crate == null) return null;

        Material mat;
        try {
            mat = Material.valueOf(crate.keyMaterial);
        } catch (IllegalArgumentException e) {
            mat = Material.TRIPWIRE_HOOK;
        }

        ItemStack key = new ItemStack(mat, 1);
        ItemMeta meta = key.getItemMeta();
        if (meta == null) return key;

        Component keyName = MiniMessage.miniMessage().deserialize(
                config.getMessage("crate-key-name", crate.displayName));
        meta.displayName(keyName);

        List<Component> lore = new ArrayList<>();
        lore.add(MiniMessage.miniMessage().deserialize(
                config.getMessage("crate-key-lore", crate.displayName)));
        meta.lore(lore);

        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE,
                ItemFlag.HIDE_ENCHANTS);
        if (ItemBuilder.getHideSpecificsFlag() != null) {
            meta.addItemFlags(ItemBuilder.getHideSpecificsFlag());
        }

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(keyCrateIdKey, PersistentDataType.STRING, crateId.toLowerCase());

        key.setItemMeta(meta);
        return key;
    }

    public boolean isCrateKey(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        return pdc.has(keyCrateIdKey, PersistentDataType.STRING);
    }

    public String getCrateKeyId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return null;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        return pdc.get(keyCrateIdKey, PersistentDataType.STRING);
    }

    public void openCrate(Player player, String crateId) {
        Crate crate = getCrate(crateId);
        if (crate == null) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    config.getMessage("crate-not-found", crateId)));
            return;
        }

        ItemStack key = findCrateKey(player, crateId);
        if (key == null) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    config.getMessage("crate-no-key", crate.displayName)));
            return;
        }

        ItemStack reward = rollCrateItem(crateId);
        if (reward == null) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    config.getMessage("crate-roll-failed")));
            return;
        }

        ItemStack keyToRemove = key.clone();
        keyToRemove.setAmount(1);
        player.getInventory().removeItem(keyToRemove);

        Map<Integer, ItemStack> leftover = player.getInventory().addItem(reward);
        if (!leftover.isEmpty()) {
            player.getWorld().dropItem(player.getLocation(), reward);
        }

        player.sendMessage(MiniMessage.miniMessage().deserialize(
                config.getMessage("crate-open-success", crate.displayName,
                        reward.getItemMeta() != null && reward.getItemMeta().hasDisplayName()
                                ? MiniMessage.miniMessage().serialize(reward.getItemMeta().displayName())
                                : reward.getType().name())));

        if (crate.openSound != null) {
            player.playSound(player.getLocation(), crate.openSound, 1.0f, 1.0f);
        }

        if (crate.fireworkEnabled) {
            spawnFirework(player);
        }

        if (crate.particleType != null) {
            player.getWorld().spawnParticle(crate.particleType, player.getLocation().add(0, 1, 0),
                    30, 0.5, 0.5, 0.5, 0.1);
        }
    }

    private ItemStack findCrateKey(Player player, String crateId) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType() == Material.AIR) continue;
            String keyId = getCrateKeyId(item);
            if (crateId.equalsIgnoreCase(keyId)) {
                return item;
            }
        }
        return null;
    }

    public ItemStack rollCrateItem(String crateId) {
        Crate crate = getCrate(crateId);
        if (crate == null || crate.items.isEmpty()) return null;

        double totalWeight = 0;
        for (CrateItem citem : crate.items) {
            totalWeight += citem.weight;
        }

        if (totalWeight <= 0) return null;

        double roll = ThreadLocalRandom.current().nextDouble() * totalWeight;
        double cumulative = 0;

        for (CrateItem citem : crate.items) {
            cumulative += citem.weight;
            if (roll <= cumulative) {
                Ability ability = AbilityRegistry.getInstance().getAbility(citem.abilityId);
                if (ability != null) {
                    return ability.createItem(1);
                }
                return citem.displayItem.clone();
            }
        }

        CrateItem last = crate.items.get(crate.items.size() - 1);
        Ability ability = AbilityRegistry.getInstance().getAbility(last.abilityId);
        if (ability != null) {
            return ability.createItem(1);
        }
        return last.displayItem.clone();
    }

    public void giveCrate(Player target, String crateId, int amount) {
        Crate crate = getCrate(crateId);
        if (crate == null) return;

        int remaining = Math.max(1, amount);
        while (remaining > 0) {
            int stackSize = Math.min(remaining, 64);

            ItemStack crateItem = new ItemStack(crate.material, stackSize);
            ItemMeta meta = crateItem.getItemMeta();
            if (meta != null) {
                meta.displayName(MiniMessage.miniMessage().deserialize(crate.displayName));
                List<Component> lore = new ArrayList<>();
                lore.add(MiniMessage.miniMessage().deserialize(
                        config.getMessage("crate-item-lore", crate.id)));
                if (crate.customModelData > 0) {
                    meta.setCustomModelData(crate.customModelData);
                }
                meta.lore(lore);
                meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE,
                        ItemFlag.HIDE_ENCHANTS);
                if (ItemBuilder.getHideSpecificsFlag() != null) {
                    meta.addItemFlags(ItemBuilder.getHideSpecificsFlag());
                }

                PersistentDataContainer pdc = meta.getPersistentDataContainer();
                pdc.set(crateKey, PersistentDataType.STRING, crate.id.toLowerCase());

                crateItem.setItemMeta(meta);
            }

            Map<Integer, ItemStack> leftover = target.getInventory().addItem(crateItem);
            if (!leftover.isEmpty()) {
                target.getWorld().dropItem(target.getLocation(), crateItem);
            }

            remaining -= stackSize;
        }
    }

    public void giveCrateKey(Player target, String crateId, int amount) {
        int remaining = Math.max(1, amount);
        while (remaining > 0) {
            int stackSize = Math.min(remaining, 64);

            ItemStack key = createCrateKey(crateId);
            if (key == null) return;

            key.setAmount(stackSize);

            Map<Integer, ItemStack> leftover = target.getInventory().addItem(key);
            if (!leftover.isEmpty()) {
                target.getWorld().dropItem(target.getLocation(), key);
            }

            remaining -= stackSize;
        }
    }

    private void spawnFirework(Player player) {
        Firework firework = player.getWorld().spawn(player.getLocation(), Firework.class);
        FireworkMeta meta = firework.getFireworkMeta();
        meta.addEffect(FireworkEffect.builder()
                .with(FireworkEffect.Type.BURST)
                .withColor(Color.ORANGE, Color.YELLOW, Color.RED)
                .withFade(Color.WHITE)
                .trail(true)
                .build());
        meta.setPower(0);
        firework.setFireworkMeta(meta);
        Bukkit.getScheduler().runTaskLater(plugin, firework::detonate, 2L);
    }

    public boolean isCrateItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        return pdc.has(crateKey, PersistentDataType.STRING);
    }

    public String getCrateIdFromItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return null;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        return pdc.get(crateKey, PersistentDataType.STRING);
    }

    public static class CrateItem {
        private final String abilityId;
        private final double weight;
        private final ItemStack displayItem;

        public CrateItem(String abilityId, double weight, ItemStack displayItem) {
            this.abilityId = Objects.requireNonNull(abilityId, "abilityId cannot be null");
            this.weight = Math.max(0.01, weight);
            this.displayItem = displayItem != null ? displayItem.clone() : new ItemStack(Material.BARRIER);
        }

        public String getAbilityId() { return abilityId; }
        public double getWeight() { return weight; }
        public ItemStack getDisplayItem() { return displayItem.clone(); }
    }

    public static class Crate {
        private final String id;
        private final String displayName;
        private final Material material;
        private final int customModelData;
        private final double price;
        private final String keyMaterial;
        private final List<CrateItem> items;
        private final boolean fireworkEnabled;
        private final Particle particleType;
        private final Sound openSound;

        public Crate(String id, String displayName, Material material, int customModelData,
                     double price, String keyMaterial, List<CrateItem> items,
                     boolean fireworkEnabled, Particle particleType, Sound openSound) {
            this.id = Objects.requireNonNull(id, "id cannot be null").toLowerCase();
            this.displayName = displayName != null ? displayName : id;
            this.material = material != null ? material : Material.CHEST;
            this.customModelData = customModelData;
            this.price = Math.max(0, price);
            this.keyMaterial = keyMaterial != null ? keyMaterial : "TRIPWIRE_HOOK";
            this.items = items != null ? List.copyOf(items) : List.of();
            this.fireworkEnabled = fireworkEnabled;
            this.particleType = particleType;
            this.openSound = openSound;
        }

        public String getId() { return id; }
        public String getDisplayName() { return displayName; }
        public Material getMaterial() { return material; }
        public int getCustomModelData() { return customModelData; }
        public double getPrice() { return price; }
        public String getKeyMaterial() { return keyMaterial; }
        public List<CrateItem> getItems() { return items; }
        public boolean isFireworkEnabled() { return fireworkEnabled; }
        public Particle getParticleType() { return particleType; }
        public Sound getOpenSound() { return openSound; }
    }
}
