package com.pokebox.pokeabilities.gui;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityRegistry;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.cooldown.CooldownManager;
import com.pokebox.pokeabilities.crate.CrateManager;
import com.pokebox.pokeabilities.economy.EconomyManager;
import com.pokebox.pokeabilities.menu.MenuBuilder;
import com.pokebox.pokeabilities.model.PlayerAbility;
import com.pokebox.pokeabilities.model.Rarity;
import com.pokebox.pokeabilities.stats.StatsManager;
import com.pokebox.pokeabilities.storage.PlayerDataManager;
import com.pokebox.pokeabilities.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Stack;
import java.util.UUID;
import java.util.function.Consumer;

public class GuiManager implements Listener {

    private static GuiManager instance;

    private final PokeAbilities plugin;
    private final ConfigManager config;
    private final Map<UUID, GuiInstance> openGuis;
    private final Map<UUID, Stack<String>> menuHistory;
    private final Map<UUID, ConfirmationData> pendingConfirmations;

    private List<String> getMessageList(String path) {
        FileConfiguration msg = config.getConfig("messages");
        if (msg == null) return List.of();
        List<String> list = msg.getStringList(path);
        return list != null ? list : List.of();
    }

    @SuppressWarnings("this-escape")
    public GuiManager(PokeAbilities plugin) {
        this.plugin = plugin;
        this.config = ConfigManager.getInstance();
        this.openGuis = new HashMap<>();
        this.menuHistory = new HashMap<>();
        this.pendingConfirmations = new HashMap<>();
        instance = this;
        registerListener();
    }

    public static GuiManager getInstance() {
        return instance;
    }

    public void registerListener() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void unregisterListener() {
        HandlerList.unregisterAll(this);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getCurrentItem() == null || event.getCurrentItem().getType() == Material.AIR) return;

        UUID playerId = player.getUniqueId();
        GuiInstance gui = openGuis.get(playerId);
        if (gui == null) return;

        if (!event.getInventory().equals(gui.inventory)) return;

        event.setCancelled(true);

        if (!gui.actions.containsKey(event.getSlot())) return;
        GuiAction action = gui.actions.get(event.getSlot());
        if (action == null) return;

        handleAction(player, action, gui);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        UUID playerId = event.getPlayer().getUniqueId();
        openGuis.remove(playerId);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        openGuis.remove(playerId);
        menuHistory.remove(playerId);
        pendingConfirmations.remove(playerId);
    }

    private void handleAction(Player player, GuiAction action, GuiInstance currentGui) {
        if (action == null || action.type == null) return;

        switch (action.type) {
            case OPEN_MENU:
                openMenuById(player, action.value);
                break;
            case COMMAND:
                String cmd = action.value != null ? action.value : "";
                cmd = cmd.replace("%player%", player.getName());
                player.performCommand(cmd);
                break;
            case CLOSE:
                player.closeInventory();
                openGuis.remove(player.getUniqueId());
                break;
            case ABILITY_INFO:
                if (action.value != null) {
                    openAbilityInfo(player, action.value);
                }
                break;
            case BUY:
                if (action.value != null) {
                    EconomyManager econ = EconomyManager.getInstance();
                    double price = econ.getBuyPrice(action.value);
                    openConfirmationGui(player, "buy", action.value, price, confirmed -> {
                        if (confirmed) {
                            boolean success = econ.buyAbility(player, action.value);
                            if (success) {
                                player.sendMessage(MiniMessage.miniMessage().deserialize(
                                        config.getMessage("buy-success", action.value)));
                            } else {
                                player.sendMessage(MiniMessage.miniMessage().deserialize(
                                        config.getMessage("buy-failed", action.value)));
                            }
                        }
                    });
                }
                break;
            case SELL:
                if (action.value != null) {
                    EconomyManager econ = EconomyManager.getInstance();
                    double price = econ.getSellPrice(action.value);
                    openConfirmationGui(player, "sell", action.value, price, confirmed -> {
                        if (confirmed) {
                            boolean success = econ.sellAbility(player, action.value);
                            if (success) {
                                player.sendMessage(MiniMessage.miniMessage().deserialize(
                                        config.getMessage("sell-success", action.value)));
                            } else {
                                player.sendMessage(MiniMessage.miniMessage().deserialize(
                                        config.getMessage("sell-failed", action.value)));
                            }
                        }
                    });
                }
                break;
            case CRATE_PREVIEW:
                if (action.value != null) {
                    CrateManager.getInstance().openCratePreview(player, action.value);
                }
                break;
            case OPEN_CRATE:
                if (action.value != null) {
                    player.closeInventory();
                    CrateManager.getInstance().openCrate(player, action.value);
                }
                break;
            case NEXT_PAGE:
                if (currentGui.page < currentGui.maxPage) {
                    currentGui.page++;
                    reopenCurrentMenu(player, currentGui);
                }
                break;
            case PREV_PAGE:
                if (currentGui.page > 0) {
                    currentGui.page--;
                    reopenCurrentMenu(player, currentGui);
                }
                break;
            case BACK:
                player.closeInventory();
                Stack<String> history = menuHistory.get(player.getUniqueId());
                if (history != null && !history.isEmpty()) {
                    String prevMenu = history.pop();
                    if (prevMenu != null && !prevMenu.isEmpty()) {
                        openMenuById(player, prevMenu);
                    }
                }
                break;
        }
    }

    private void openMenuById(Player player, String menuId) {
        if (menuId == null || menuId.isEmpty()) return;
        switch (menuId.toLowerCase()) {
            case "main":
            case "main-menu":
                openMainMenu(player);
                break;
            case "admin":
            case "admin-menu":
                openAdminMenu(player);
                break;
            case "abilities":
                openAbilitiesMenu(player, 0);
                break;
            case "cooldowns":
                openCooldownsMenu(player);
                break;
            case "stats":
                openStatsMenu(player);
                break;
            case "shop":
                openShopMenu(player);
                break;
            case "crates":
                openCrateMenu(player);
                break;
            default:
                if (menuId.startsWith("shop_")) {
                    String category = menuId.substring(5);
                    openShopCategory(player, category, 0);
                } else if (menuId.startsWith("crate_")) {
                    String crateId = menuId.substring(6);
                    openCratePreview(player, crateId);
                } else if (menuId.startsWith("filter_")) {
                    String filter = menuId.substring(7);
                    openAbilitiesMenu(player, filter, 0);
                } else {
                    MenuBuilder builder = loadMenuLayout(menuId);
                    if (builder != null) {
                        Inventory inv = builder.build();
                        String title = getMenuTitle(menuId);
                        UUID playerId = player.getUniqueId();
                        GuiInstance gui = new GuiInstance(player, menuId,
                                title != null ? title : menuId,
                                inv, builder.getActions(), 0, 0);
                        openGuis.put(playerId, gui);
                        player.openInventory(inv);
                    } else {
                        player.sendMessage(MiniMessage.miniMessage().deserialize(
                                config.getMessage("menu-not-found", menuId)));
                    }
                }
                break;
        }
    }

    private void reopenCurrentMenu(Player player, GuiInstance gui) {
        player.closeInventory();
        switch (gui.menuId) {
            case "abilities":
                openAbilitiesMenu(player, gui.page);
                break;
            default:
                if (gui.menuId != null && gui.menuId.startsWith("shop_")) {
                    String category = gui.menuId.substring(5);
                    openShopCategory(player, category, gui.page);
                } else {
                    openMenuById(player, gui.menuId);
                }
                break;
        }
    }

    public void pushMenuHistory(Player player, String menuId) {
        menuHistory.computeIfAbsent(player.getUniqueId(), k -> new Stack<>()).push(menuId);
    }

    public void openMainMenu(Player player) {
        pushMenuHistory(player, "main");

        MenuBuilder builder = loadMenuLayout("main");
        if (builder == null) {
            builder = MenuBuilder.create(config.getMessage("menu-main-title"), 6);
            builder.fill(Material.GRAY_STAINED_GLASS_PANE)
                    .border(Material.BLACK_STAINED_GLASS_PANE)
                    .setItem(22, Material.BOOK, config.getMessage("menu-abilities-name"),
                            getMessageList("menu-abilities-lore"),
                            new GuiAction(GuiAction.Type.OPEN_MENU, "abilities"))
                    .setItem(31, Material.CLOCK, config.getMessage("menu-cooldowns-name"),
                            getMessageList("menu-cooldowns-lore"),
                            new GuiAction(GuiAction.Type.OPEN_MENU, "cooldowns"))
                    .setItem(13, Material.NETHER_STAR, config.getMessage("menu-stats-name"),
                            getMessageList("menu-stats-lore"),
                            new GuiAction(GuiAction.Type.OPEN_MENU, "stats"))
                    .setItem(40, Material.EMERALD, config.getMessage("menu-shop-name"),
                            getMessageList("menu-shop-lore"),
                            new GuiAction(GuiAction.Type.OPEN_MENU, "shop"))
                    .setItem(49, Material.CHEST, config.getMessage("menu-crates-name"),
                            getMessageList("menu-crates-lore"),
                            new GuiAction(GuiAction.Type.OPEN_MENU, "crates"));
        }

        Inventory inv = builder.build();
        UUID playerId = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "main", inv, builder.getActions(), 0, 0);
        openGuis.put(playerId, gui);
        player.openInventory(inv);
    }

    public void openAdminMenu(Player player) {
        if (!player.hasPermission("pokeabilities.admin")) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    config.getMessage("no-permission")));
            return;
        }

        pushMenuHistory(player, "admin");

        MenuBuilder builder = loadMenuLayout("admin");
        if (builder == null) {
            builder = MenuBuilder.create(config.getMessage("menu-admin-title"), 4);
            builder.fill(Material.GRAY_STAINED_GLASS_PANE)
                    .setItem(13, Material.COMMAND_BLOCK, config.getMessage("menu-admin-reload-name"),
                            getMessageList("menu-admin-reload-lore"),
                            new GuiAction(GuiAction.Type.COMMAND, "pokeabilities reload"))
                    .setItem(15, Material.BARRIER, config.getMessage("menu-admin-close-name"),
                            getMessageList("menu-admin-close-lore"),
                            new GuiAction(GuiAction.Type.CLOSE, null));
        }

        Inventory inv = builder.build();
        UUID playerId = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "admin", inv, builder.getActions(), 0, 0);
        openGuis.put(playerId, gui);
        player.openInventory(inv);
    }

    public void openAbilitiesMenu(Player player, int page) {
        pushMenuHistory(player, "abilities");

        PlayerDataManager pdm = new PlayerDataManager(
                plugin.getAbilityCache(), plugin.getDatabaseManager());
        List<PlayerAbility> abilities = pdm.getCachedAbilities(player.getUniqueId());
        if (abilities.isEmpty()) {
            abilities = new ArrayList<>();
        }

        int itemsPerPage = 45;
        int maxPage = Math.max(0, (int) Math.ceil((double) abilities.size() / itemsPerPage) - 1);
        if (page > maxPage) page = maxPage;
        if (page < 0) page = 0;

        int startIndex = page * itemsPerPage;
        int endIndex = Math.min(startIndex + itemsPerPage, abilities.size());
        List<PlayerAbility> pageAbilities = abilities.subList(startIndex, endIndex);

        MenuBuilder builder = MenuBuilder.create(config.getMessage("menu-abilities-title"), 6);
        builder.fill(Material.GRAY_STAINED_GLASS_PANE);

        Rarity[] rarities = Rarity.values();
        for (int i = 0; i < Math.min(rarities.length, 9); i++) {
            int slot = i;
            Rarity r = rarities[i];
            builder.setItem(slot, r.getMaterial(),
                    r.formatName().append(Component.text(" Filter").color(TextColor.color(0xAAAAAA))
                            .decoration(TextDecoration.ITALIC, false)),
                    List.of(MiniMessage.miniMessage().deserialize(
                            "<gray>Click to filter by ").append(r.formatName())),
                    r.getCustomModelData(), false,
                    new GuiAction(GuiAction.Type.OPEN_MENU, "filter_" + r.name().toLowerCase()));
        }

        int slot = 9;
        for (PlayerAbility pa : pageAbilities) {
            if (slot >= 54) break;
            Ability ability = AbilityRegistry.getInstance().getAbility(pa.getAbilityId());
            if (ability == null) {
                slot++;
                continue;
            }
            ItemStack item = ability.createItem(Math.min(pa.getAmount(), 64));
            builder.setItem(slot, item, new GuiAction(GuiAction.Type.ABILITY_INFO, pa.getAbilityId()));
            slot++;
        }

        builder.setItem(48, Material.ARROW, config.getMessage("menu-previous-page-name"),
                        getMessageList("menu-previous-page-lore"),
                        new GuiAction(GuiAction.Type.PREV_PAGE, null))
                .setItem(50, Material.ARROW, config.getMessage("menu-next-page-name"),
                        getMessageList("menu-next-page-lore"),
                        new GuiAction(GuiAction.Type.NEXT_PAGE, null))
                .setItem(49, Material.BARRIER, config.getMessage("menu-back-name"),
                        getMessageList("menu-back-lore"),
                        new GuiAction(GuiAction.Type.BACK, null));

        Inventory inv = builder.build();
        UUID playerId = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "abilities", inv, builder.getActions(), page, maxPage);
        openGuis.put(playerId, gui);
        player.openInventory(inv);
    }

    public void openAbilitiesMenu(Player player, String filter, int page) {
        pushMenuHistory(player, "abilities");

        PlayerDataManager pdm = new PlayerDataManager(
                plugin.getAbilityCache(), plugin.getDatabaseManager());
        List<PlayerAbility> allAbilities = pdm.getCachedAbilities(player.getUniqueId());
        if (allAbilities == null) allAbilities = new ArrayList<>();

        List<PlayerAbility> filtered = new ArrayList<>();
        for (PlayerAbility pa : allAbilities) {
            Ability ability = AbilityRegistry.getInstance().getAbility(pa.getAbilityId());
            if (ability != null && ability.getRarity().name().equalsIgnoreCase(filter)) {
                filtered.add(pa);
            }
        }

        int itemsPerPage = 45;
        int maxPage = Math.max(0, (int) Math.ceil((double) filtered.size() / itemsPerPage) - 1);
        if (page > maxPage) page = maxPage;
        if (page < 0) page = 0;

        int startIndex = page * itemsPerPage;
        int endIndex = Math.min(startIndex + itemsPerPage, filtered.size());
        List<PlayerAbility> pageAbilities = filtered.subList(startIndex, endIndex);

        MenuBuilder builder = MenuBuilder.create(config.getMessage("menu-abilities-title"), 6);
        builder.fill(Material.GRAY_STAINED_GLASS_PANE);

        int slot = 9;
        for (PlayerAbility pa : pageAbilities) {
            if (slot >= 54) break;
            Ability ability = AbilityRegistry.getInstance().getAbility(pa.getAbilityId());
            if (ability == null) {
                slot++;
                continue;
            }
            ItemStack item = ability.createItem(Math.min(pa.getAmount(), 64));
            builder.setItem(slot, item, new GuiAction(GuiAction.Type.ABILITY_INFO, pa.getAbilityId()));
            slot++;
        }

        builder.setItem(48, Material.ARROW, config.getMessage("menu-previous-page-name"),
                        getMessageList("menu-previous-page-lore"),
                        new GuiAction(GuiAction.Type.PREV_PAGE, null))
                .setItem(50, Material.ARROW, config.getMessage("menu-next-page-name"),
                        getMessageList("menu-next-page-lore"),
                        new GuiAction(GuiAction.Type.NEXT_PAGE, null))
                .setItem(49, Material.BARRIER, config.getMessage("menu-back-name"),
                        getMessageList("menu-back-lore"),
                        new GuiAction(GuiAction.Type.BACK, null));

        Inventory inv = builder.build();
        UUID playerId = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "abilities", inv, builder.getActions(), page, maxPage);
        openGuis.put(playerId, gui);
        player.openInventory(inv);
    }

    public void openCooldownsMenu(Player player) {
        pushMenuHistory(player, "cooldowns");

        CooldownManager cooldownManager = CooldownManager.getInstance();
        Map<String, Long> cooldowns = cooldownManager.getPlayerCooldowns(player.getUniqueId());
        long globalCooldown = cooldownManager.getRemainingGlobalCooldown(player.getUniqueId());

        MenuBuilder builder = MenuBuilder.create(config.getMessage("menu-cooldowns-title"), 4);
        builder.fill(Material.GRAY_STAINED_GLASS_PANE);

        if (globalCooldown > 0) {
            builder.setItem(13, Material.CLOCK,
                    MiniMessage.miniMessage().deserialize(config.getMessage("menu-cooldowns-global-name")),
                    List.of(MiniMessage.miniMessage().deserialize(
                            "<gray>Global cooldown: <yellow>" + globalCooldown + "s</yellow>")),
                    0, true,
                    new GuiAction(GuiAction.Type.CLOSE, null));
        }

        int slot = 18;
        for (Map.Entry<String, Long> entry : cooldowns.entrySet()) {
            if (slot >= 35) break;
            String abilityId = entry.getKey();
            long remaining = cooldownManager.getRemainingCooldown(player.getUniqueId(), abilityId);
            if (remaining <= 0) continue;

            Ability ability = AbilityRegistry.getInstance().getAbility(abilityId);
            Material mat = ability != null ? ability.getMaterial() : Material.BARRIER;
            Component name = ability != null ? ability.getDisplayName() : Component.text(abilityId);

            builder.setItem(slot, mat,
                    name,
                    List.of(MiniMessage.miniMessage().deserialize(
                            "<gray>Cooldown: <red>" + remaining + "s</red>")),
                    0, false,
                    new GuiAction(GuiAction.Type.CLOSE, null));
            slot++;
        }

        if (slot == 18) {
            builder.setItem(22, Material.BARRIER, config.getMessage("menu-cooldowns-none-name"),
                    getMessageList("menu-cooldowns-none-lore"),
                    new GuiAction(GuiAction.Type.CLOSE, null));
        }

        builder.setItem(31, Material.BARRIER, config.getMessage("menu-back-name"),
                getMessageList("menu-back-lore"),
                new GuiAction(GuiAction.Type.BACK, null));

        Inventory inv = builder.build();
        UUID playerId = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "cooldowns", inv, builder.getActions(), 0, 0);
        openGuis.put(playerId, gui);
        player.openInventory(inv);
    }

    public void openStatsMenu(Player player) {
        pushMenuHistory(player, "stats");

        StatsManager statsManager = StatsManager.getInstance();
        var stats = statsManager.getStats(player.getUniqueId());

        MenuBuilder builder = MenuBuilder.create(config.getMessage("menu-stats-title"), 4);
        builder.fill(Material.GRAY_STAINED_GLASS_PANE);

        builder.setItem(11, Material.DIAMOND_SWORD,
                MiniMessage.miniMessage().deserialize(config.getMessage("menu-stats-uses-name")),
                List.of(MiniMessage.miniMessage().deserialize(
                        "<gray>Total uses: <yellow>" + stats.getTotalUses() + "</yellow>")),
                0, false,
                new GuiAction(GuiAction.Type.CLOSE, null));

        builder.setItem(13, Material.SKELETON_SKULL,
                MiniMessage.miniMessage().deserialize(config.getMessage("menu-stats-kills-name")),
                List.of(MiniMessage.miniMessage().deserialize(
                        "<gray>Total kills: <red>" + stats.getTotalKills() + "</red>")),
                0, false,
                new GuiAction(GuiAction.Type.CLOSE, null));

        String favAbility = stats.getFavoriteAbility();
        if (favAbility != null && !favAbility.isEmpty()) {
            Ability fav = AbilityRegistry.getInstance().getAbility(favAbility);
            Material favMat = fav != null ? fav.getMaterial() : Material.NETHER_STAR;
            builder.setItem(15, favMat,
                    MiniMessage.miniMessage().deserialize(config.getMessage("menu-stats-favorite-name")),
                    List.of(MiniMessage.miniMessage().deserialize(
                            "<gray>Favorite: <aqua>" + favAbility + "</aqua>")),
                    0, false,
                    new GuiAction(GuiAction.Type.CLOSE, null));
        }

        builder.setItem(31, Material.BARRIER, config.getMessage("menu-back-name"),
                getMessageList("menu-back-lore"),
                new GuiAction(GuiAction.Type.BACK, null));

        Inventory inv = builder.build();
        UUID playerId = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "stats", inv, builder.getActions(), 0, 0);
        openGuis.put(playerId, gui);
        player.openInventory(inv);
    }

    public void openShopMenu(Player player) {
        pushMenuHistory(player, "shop");

        MenuBuilder builder = loadMenuLayout("shop");
        if (builder == null) {
            builder = MenuBuilder.create(config.getMessage("menu-shop-title"), 4);
            builder.fill(Material.GRAY_STAINED_GLASS_PANE);

            FileConfiguration shopCfg = config.getConfig("shop");
            if (shopCfg != null) {
                ConfigurationSection categories = shopCfg.getConfigurationSection("categories");
                if (categories != null) {
                    int slot = 11;
                    for (String category : categories.getKeys(false)) {
                        if (slot > 15) break;
                        String displayName = categories.getString(category + ".display-name", category);
                        String matName = categories.getString(category + ".material", "CHEST");
                        Material mat = Material.getMaterial(matName.toUpperCase());
                        if (mat == null || !mat.isItem()) mat = Material.CHEST;

                        builder.setItem(slot, mat,
                                MiniMessage.miniMessage().deserialize(displayName),
                                List.of(MiniMessage.miniMessage().deserialize(
                                        "<gray>Click to browse " + category)),
                                0, false,
                                new GuiAction(GuiAction.Type.OPEN_MENU, "shop_" + category));
                        slot++;
                    }
                }
            }

            builder.setItem(31, Material.BARRIER, config.getMessage("menu-back-name"),
                    getMessageList("menu-back-lore"),
                    new GuiAction(GuiAction.Type.BACK, null));
        }

        Inventory inv = builder.build();
        UUID playerId = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "shop", inv, builder.getActions(), 0, 0);
        openGuis.put(playerId, gui);
        player.openInventory(inv);
    }

    public void openShopCategory(Player player, String category, int page) {
        pushMenuHistory(player, "shop_" + category);

        FileConfiguration shopCfg = config.getConfig("shop");
        if (shopCfg == null) return;

        ConfigurationSection catSection = shopCfg.getConfigurationSection("categories." + category);
        if (catSection == null) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    config.getMessage("shop-category-not-found", category)));
            return;
        }

        String displayName = catSection.getString("display-name", category);
        ConfigurationSection itemsSection = catSection.getConfigurationSection("items");
        if (itemsSection == null) itemsSection = catSection;

        List<String> itemKeys = new ArrayList<>(itemsSection.getKeys(false));
        int itemsPerPage = 45;
        int maxPage = Math.max(0, (int) Math.ceil((double) itemKeys.size() / itemsPerPage) - 1);
        if (page < 0) page = 0;
        if (page > maxPage) page = maxPage;

        MenuBuilder builder = MenuBuilder.create(
                MiniMessage.miniMessage().deserialize(displayName), 6);
        builder.fill(Material.GRAY_STAINED_GLASS_PANE);

        int startIndex = page * itemsPerPage;
        int endIndex = Math.min(startIndex + itemsPerPage, itemKeys.size());
        List<String> pageKeys = itemKeys.subList(startIndex, endIndex);

        int slot = 9;
        for (String itemKey : pageKeys) {
            if (slot >= 54) break;
            ConfigurationSection itemSec = itemsSection.getConfigurationSection(itemKey);
            if (itemSec == null) continue;

            String matName = itemSec.getString("material", "BARRIER");
            Material mat = Material.getMaterial(matName.toUpperCase());
            if (mat == null || !mat.isItem()) mat = Material.BARRIER;

            String itemDisplayName = itemSec.getString("display-name", itemKey);
            double buyPrice = itemSec.getDouble("buy-price", 0);
            double sellPrice = itemSec.getDouble("sell-price", 0);

            List<Component> lore = new ArrayList<>();
            if (buyPrice > 0) {
                lore.add(MiniMessage.miniMessage().deserialize(
                        "<green>Buy: $" + String.format("%.2f", buyPrice)));
            }
            if (sellPrice > 0) {
                lore.add(MiniMessage.miniMessage().deserialize(
                        "<red>Sell: $" + String.format("%.2f", sellPrice)));
            }

            GuiAction clickAction;
            if (buyPrice > 0) {
                clickAction = new GuiAction(GuiAction.Type.BUY, itemKey);
            } else if (sellPrice > 0) {
                clickAction = new GuiAction(GuiAction.Type.SELL, itemKey);
            } else {
                clickAction = new GuiAction(GuiAction.Type.CLOSE, null);
            }

            builder.setItem(slot, mat,
                    MiniMessage.miniMessage().deserialize(itemDisplayName),
                    lore, 0, false, clickAction);
            slot++;
        }

        builder.setItem(48, Material.ARROW, config.getMessage("menu-previous-page-name"),
                        getMessageList("menu-previous-page-lore"),
                        new GuiAction(GuiAction.Type.PREV_PAGE, null))
                .setItem(50, Material.ARROW, config.getMessage("menu-next-page-name"),
                        getMessageList("menu-next-page-lore"),
                        new GuiAction(GuiAction.Type.NEXT_PAGE, null))
                .setItem(49, Material.BARRIER, config.getMessage("menu-back-name"),
                        getMessageList("menu-back-lore"),
                        new GuiAction(GuiAction.Type.BACK, null));

        Inventory inv = builder.build();
        UUID pid = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "shop_" + category, inv, builder.getActions(), page, maxPage);
        openGuis.put(pid, gui);
        player.openInventory(inv);
    }

    public void openCrateMenu(Player player) {
        pushMenuHistory(player, "crates");

        CrateManager crateManager = CrateManager.getInstance();
        List<com.pokebox.pokeabilities.crate.CrateManager.Crate> crates = crateManager.getAllCrates();

        MenuBuilder builder = MenuBuilder.create(config.getMessage("menu-crates-title"), 4);
        builder.fill(Material.GRAY_STAINED_GLASS_PANE);

        int slot = 11;
        for (com.pokebox.pokeabilities.crate.CrateManager.Crate crate : crates) {
            if (slot > 24) break;

            ItemStack crateItem = new ItemStack(crate.getMaterial(), 1);
            ItemMeta meta = crateItem.getItemMeta();
            if (meta != null) {
                meta.displayName(MiniMessage.miniMessage().deserialize(crate.getDisplayName()));
                List<Component> lore = new ArrayList<>();
                lore.add(MiniMessage.miniMessage().deserialize(
                        "<gray>Price: <gold>$" + String.format("%.2f", crate.getPrice())));
                lore.add(MiniMessage.miniMessage().deserialize(
                        "<gray>Items: <yellow>" + crate.getItems().size()));
                lore.add(Component.empty());
                lore.add(MiniMessage.miniMessage().deserialize(
                        "<green>Left-click to preview"));
                lore.add(MiniMessage.miniMessage().deserialize(
                        "<green>Right-click to open"));
                meta.lore(lore);
                if (crate.getCustomModelData() > 0) {
                    meta.setCustomModelData(crate.getCustomModelData());
                }
                meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE,
                        ItemFlag.HIDE_ENCHANTS);
                if (ItemBuilder.getHideSpecificsFlag() != null) {
                    meta.addItemFlags(ItemBuilder.getHideSpecificsFlag());
                }
                crateItem.setItemMeta(meta);
            }

            builder.setItem(slot, crateItem, new GuiAction(GuiAction.Type.CRATE_PREVIEW, crate.getId()));
            slot++;
        }

        builder.setItem(31, Material.BARRIER, config.getMessage("menu-back-name"),
                getMessageList("menu-back-lore"),
                new GuiAction(GuiAction.Type.BACK, null));

        Inventory inv = builder.build();
        UUID pid = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "crates", inv, builder.getActions(), 0, 0);
        openGuis.put(pid, gui);
        player.openInventory(inv);
    }

    public void openCratePreview(Player player, String crateId) {
        pushMenuHistory(player, "crate_" + crateId);
        CrateManager.getInstance().openCratePreview(player, crateId);
    }

    public void registerCratePreview(Player player, Inventory inv) {
        UUID pid = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "crate_preview", inv, new HashMap<>(), 0, 0);
        openGuis.put(pid, gui);
    }

    public void openConfirmationGui(Player player, String type, String id, double price, Consumer<Boolean> callback) {
        ConfirmationData data = new ConfirmationData(type, id, price, callback);
        pendingConfirmations.put(player.getUniqueId(), data);

        MenuBuilder builder = MenuBuilder.create(config.getMessage("menu-confirm-title"), 3);
        builder.fill(Material.GRAY_STAINED_GLASS_PANE);

        String actionName = type.equalsIgnoreCase("buy") ? "Buy" : "Sell";

        builder.setItem(11, Material.LIME_WOOL,
                MiniMessage.miniMessage().deserialize(config.getMessage("menu-confirm-accept-name")),
                List.of(MiniMessage.miniMessage().deserialize(
                        "<gray>" + actionName + " <yellow>" + id +
                        "</yellow> for <gold>$" + String.format("%.2f", price))),
                0, true,
                new GuiAction(GuiAction.Type.COMMAND, "pokeabilities confirm " + type + " " + id));

        builder.setItem(15, Material.RED_WOOL,
                MiniMessage.miniMessage().deserialize(config.getMessage("menu-confirm-deny-name")),
                List.of(MiniMessage.miniMessage().deserialize("<gray>Cancel transaction")),
                0, false,
                new GuiAction(GuiAction.Type.CLOSE, null));

        Inventory inv = builder.build();
        UUID pid = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "confirm", inv, builder.getActions(), 0, 0);
        openGuis.put(pid, gui);
        player.openInventory(inv);
    }

    public void handleConfirmation(Player player, String type, String id, boolean accepted) {
        UUID pid = player.getUniqueId();
        ConfirmationData data = pendingConfirmations.remove(pid);
        if (data == null) return;
        if (!data.type.equals(type) || !data.id.equals(id)) return;
        data.callback.accept(accepted);
        if (!accepted) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    config.getMessage("transaction-cancelled")));
        }
    }

    private MenuBuilder loadMenuLayout(String menuId) {
        FileConfiguration menusCfg = config.getConfig("menus");
        if (menusCfg == null) return null;

        String path = "menus." + menuId;
        if (!menusCfg.contains(path)) return null;

        String title = menusCfg.getString(path + ".title", "Menu");
        int size = menusCfg.getInt(path + ".size", 27);
        boolean fillGlass = menusCfg.getBoolean(path + ".fill-glass", false);

        MenuBuilder builder = MenuBuilder.create(title, size / 9);

        if (fillGlass) {
            builder.fill(Material.GRAY_STAINED_GLASS_PANE);
        }

        ConfigurationSection itemsSection = menusCfg.getConfigurationSection(path + ".items");
        if (itemsSection == null) return builder;

        for (String slotKey : itemsSection.getKeys(false)) {
            try {
                int slot = Integer.parseInt(slotKey);
                ConfigurationSection itemSec = itemsSection.getConfigurationSection(slotKey);
                if (itemSec == null) continue;

                String matName = itemSec.getString("material", "BARRIER");
                Material mat = Material.getMaterial(matName.toUpperCase());
                if (mat == null || !mat.isItem()) mat = Material.BARRIER;

                String name = itemSec.getString("name", "");
                List<String> loreStrings = itemSec.getStringList("lore");
                int cmd = itemSec.getInt("custom-model-data", 0);
                boolean glow = itemSec.getBoolean("glow", false);
                int amount = Math.max(1, itemSec.getInt("amount", 1));

                String typeStr = itemSec.getString("type", "CLOSE");
                String value = itemSec.getString("value");

                GuiAction.Type actionType;
                try {
                    actionType = GuiAction.Type.valueOf(typeStr.toUpperCase());
                } catch (IllegalArgumentException e) {
                    actionType = GuiAction.Type.CLOSE;
                }

                GuiAction action = new GuiAction(actionType, value);

                List<Component> loreComponents = new ArrayList<>();
                for (String line : loreStrings) {
                    loreComponents.add(MiniMessage.miniMessage().deserialize(line));
                }

                builder.setItem(slot, mat,
                        name != null && !name.isEmpty()
                                ? MiniMessage.miniMessage().deserialize(name)
                                : Component.text(""),
                        loreComponents, cmd, glow, action);
            } catch (NumberFormatException e) {
                plugin.getLogger().fine("Invalid slot key in menus.yml: " + slotKey);
            }
        }

        return builder;
    }

    private String getMenuTitle(String menuId) {
        FileConfiguration menusCfg = config.getConfig("menus");
        if (menusCfg == null) return null;
        return menusCfg.getString("menus." + menuId + ".title");
    }

    private void openAbilityInfo(Player player, String abilityId) {
        Ability ability = AbilityRegistry.getInstance().getAbility(abilityId);
        if (ability == null) return;

        pushMenuHistory(player, "ability_" + abilityId);

        MenuBuilder builder = MenuBuilder.create(config.getMessage("menu-ability-info-title"), 3);
        builder.fill(Material.GRAY_STAINED_GLASS_PANE);

        ItemStack abilityItem = ability.createItem(1);
        builder.setItem(13, abilityItem, new GuiAction(GuiAction.Type.CLOSE, null));

        EconomyManager econ = EconomyManager.getInstance();
        double buyPrice = econ.getBuyPrice(abilityId);
        double sellPrice = econ.getSellPrice(abilityId);

        if (buyPrice > 0) {
            builder.setItem(11, Material.EMERALD,
                    MiniMessage.miniMessage().deserialize(config.getMessage("menu-shop-buy-name")),
                    List.of(MiniMessage.miniMessage().deserialize(
                            "<green>$" + String.format("%.2f", buyPrice))),
                    0, false,
                    new GuiAction(GuiAction.Type.BUY, abilityId));
        }

        if (sellPrice > 0) {
            builder.setItem(15, Material.GOLD_INGOT,
                    MiniMessage.miniMessage().deserialize(config.getMessage("menu-shop-sell-name")),
                    List.of(MiniMessage.miniMessage().deserialize(
                            "<gold>$" + String.format("%.2f", sellPrice))),
                    0, false,
                    new GuiAction(GuiAction.Type.SELL, abilityId));
        }

        builder.setItem(22, Material.BARRIER, config.getMessage("menu-back-name"),
                getMessageList("menu-back-lore"),
                new GuiAction(GuiAction.Type.BACK, null));

        Inventory inv = builder.build();
        UUID pid = player.getUniqueId();
        GuiInstance gui = new GuiInstance(player, "ability_" + abilityId, inv, builder.getActions(), 0, 0);
        openGuis.put(pid, gui);
        player.openInventory(inv);
    }

    public static class GuiInstance {
        private final Player player;
        private final String title;
        private final String menuId;
        private final Inventory inventory;
        private final Map<Integer, GuiAction> actions;
        private int page;
        private int maxPage;

        public GuiInstance(Player player, String menuId, String title, Inventory inventory,
                           Map<Integer, GuiAction> actions, int page, int maxPage) {
            this.player = player;
            this.menuId = menuId;
            this.title = title;
            this.inventory = inventory;
            this.actions = actions != null ? actions : new HashMap<>();
            this.page = Math.max(0, page);
            this.maxPage = Math.max(0, maxPage);
        }

        public GuiInstance(Player player, String title, Inventory inventory,
                           Map<Integer, GuiAction> actions, int page, int maxPage) {
            this(player, title, title, inventory, actions, page, maxPage);
        }

        public Player getPlayer() { return player; }
        public String getTitle() { return title; }
        public String getMenuId() { return menuId; }
        public Inventory getInventory() { return inventory; }
        public Map<Integer, GuiAction> getActions() { return actions; }
        public int getPage() { return page; }
        public void setPage(int page) { this.page = Math.max(0, page); }
        public int getMaxPage() { return maxPage; }
        public void setMaxPage(int maxPage) { this.maxPage = Math.max(0, maxPage); }
    }

    public static class GuiAction {
        private final Type type;
        private final String value;

        public GuiAction(Type type, String value) {
            this.type = type;
            this.value = value;
        }

        public Type getType() { return type; }
        public String getValue() { return value; }

        public enum Type {
            OPEN_MENU,
            COMMAND,
            CLOSE,
            ABILITY_INFO,
            BUY,
            SELL,
            CRATE_PREVIEW,
            OPEN_CRATE,
            NEXT_PAGE,
            PREV_PAGE,
            BACK
        }
    }

    private record ConfirmationData(String type, String id, double price, Consumer<Boolean> callback) {}
}
