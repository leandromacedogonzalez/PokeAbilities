package com.pokebox.pokeabilities.ability.executor;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityExecutor;
import com.pokebox.pokeabilities.ability.AbilityRegistry;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.model.Rarity;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public class AbilityCommandExecutor implements CommandExecutor, TabCompleter {

    private final PokeAbilities plugin;
    private final AbilityRegistry registry;
    private final ConfigManager configManager;

    private static final List<String> SUBCOMMANDS = List.of(
            "give", "giveall", "remove", "clear", "reload", "debug",
            "list", "info", "create", "delete", "cooldown", "stats",
            "top", "menu", "admin", "shop", "crate", "confirm"
    );

    private static final List<String> COOLDOWN_SUBCOMMANDS = List.of("check", "clear", "clearall", "clearglobal");
    private static final List<String> BOOLEAN_OPTIONS = List.of("true", "false");

    public AbilityCommandExecutor(PokeAbilities plugin) {
        this.plugin = plugin;
        this.registry = plugin.getAbilityRegistry();
        this.configManager = ConfigManager.getInstance();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender, label);
            return true;
        }

        String subcommand = args[0].toLowerCase();
        String[] subArgs = Arrays.copyOfRange(args, 1, args.length);

        return switch (subcommand) {
            case "give" -> handleGive(sender, subArgs);
            case "giveall" -> handleGiveAll(sender, subArgs);
            case "remove" -> handleRemove(sender, subArgs);
            case "clear" -> handleClear(sender, subArgs);
            case "reload" -> handleReload(sender, subArgs);
            case "debug" -> handleDebug(sender, subArgs);
            case "list" -> handleList(sender, subArgs);
            case "info" -> handleInfo(sender, subArgs);
            case "create" -> handleCreate(sender, subArgs);
            case "delete" -> handleDelete(sender, subArgs);
            case "cooldown" -> handleCooldown(sender, subArgs);
            case "stats" -> handleStats(sender, subArgs);
            case "top" -> handleTop(sender, subArgs);
            case "menu" -> handleMenu(sender, subArgs);
            case "admin" -> handleAdmin(sender, subArgs);
            case "shop" -> handleShop(sender, subArgs);
            case "crate" -> handleCrate(sender, subArgs);
            case "confirm" -> handleConfirm(sender, subArgs);
            default -> {
                sendMessage(sender, "<red>Unknown subcommand. Use /" + label + " help.</red>");
                yield true;
            }
        };
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(SUBCOMMANDS, args[0]);
        }

        String subcommand = args[0].toLowerCase();
        String[] subArgs = Arrays.copyOfRange(args, 1, args.length);

        return switch (subcommand) {
            case "give" -> tabGive(sender, subArgs);
            case "giveall" -> tabGiveAll(sender, subArgs);
            case "remove" -> tabRemove(sender, subArgs);
            case "clear" -> tabClear(sender, subArgs);
            case "info" -> tabInfo(sender, subArgs);
            case "delete" -> tabDelete(sender, subArgs);
            case "cooldown" -> tabCooldown(sender, subArgs);
            case "create" -> tabCreate(sender, subArgs);
            default -> List.of();
        };
    }

    private boolean handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.command.give")) {
            return noPermission(sender);
        }
        if (args.length < 2) {
            sendMessage(sender, "<red>Usage: /pa give <player> <ability> [amount]</red>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sendMessage(sender, configManager.getMessage("general.invalid-player", args[0]));
            return true;
        }

        String abilityId = args[1].toLowerCase();
        if (!registry.exists(abilityId)) {
            sendMessage(sender, configManager.getMessage("general.invalid-ability", abilityId));
            return true;
        }

        int amount = 1;
        if (args.length >= 3) {
            try {
                amount = Integer.parseInt(args[2]);
                if (amount < 1) {
                    sendMessage(sender, "<red>Amount must be at least 1.</red>");
                    return true;
                }
            } catch (NumberFormatException e) {
                sendMessage(sender, "<red>Invalid amount: " + args[2] + "</red>");
                return true;
            }
        }

        Ability ability = registry.getAbility(abilityId);
        registry.giveAbility(target.getUniqueId(), abilityId, amount);

        sendMessage(sender, configManager.getMessage("commands.ability-given",
                ability.getName(), target.getName()));
        sendMessage(target, configManager.getMessage("general.ability-received", ability.getName()));
        return true;
    }

    private boolean handleGiveAll(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.command.give")) {
            return noPermission(sender);
        }
        if (args.length < 1) {
            sendMessage(sender, "<red>Usage: /pa giveall <ability> [amount]</red>");
            return true;
        }

        String abilityId = args[0].toLowerCase();
        if (!registry.exists(abilityId)) {
            sendMessage(sender, configManager.getMessage("general.invalid-ability", abilityId));
            return true;
        }

        int amount = 1;
        if (args.length >= 2) {
            try {
                amount = Integer.parseInt(args[1]);
                if (amount < 1) {
                    sendMessage(sender, "<red>Amount must be at least 1.</red>");
                    return true;
                }
            } catch (NumberFormatException e) {
                sendMessage(sender, "<red>Invalid amount: " + args[1] + "</red>");
                return true;
            }
        }

        Ability ability = registry.getAbility(abilityId);
        int count = 0;

        for (Player online : Bukkit.getOnlinePlayers()) {
            registry.giveAbility(online.getUniqueId(), abilityId, amount);
            sendMessage(online, configManager.getMessage("general.ability-received", ability.getName()));
            count++;
        }

        sendMessage(sender, "<green>Given " + amount + "x " + ability.getName()
                + " to " + count + " online players.</green>");
        return true;
    }

    private boolean handleRemove(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.command.remove")) {
            return noPermission(sender);
        }
        if (args.length < 2) {
            sendMessage(sender, "<red>Usage: /pa remove <player> <ability> [amount]</red>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sendMessage(sender, configManager.getMessage("general.invalid-player", args[0]));
            return true;
        }

        String abilityId = args[1].toLowerCase();
        if (!registry.exists(abilityId)) {
            sendMessage(sender, configManager.getMessage("general.invalid-ability", abilityId));
            return true;
        }

        int amount = 1;
        if (args.length >= 3) {
            try {
                amount = Integer.parseInt(args[2]);
                if (amount < 1) {
                    sendMessage(sender, "<red>Amount must be at least 1.</red>");
                    return true;
                }
            } catch (NumberFormatException e) {
                sendMessage(sender, "<red>Invalid amount: " + args[2] + "</red>");
                return true;
            }
        }

        boolean removed = registry.removeAbility(target.getUniqueId(), abilityId, amount);
        if (removed) {
            sendMessage(sender, configManager.getMessage("commands.ability-removed-from",
                    registry.getAbility(abilityId).getName(), target.getName()));
        } else {
            sendMessage(sender, "<red>Failed to remove ability. Player may not have enough.</red>");
        }
        return true;
    }

    private boolean handleClear(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.command.clear")) {
            return noPermission(sender);
        }
        if (args.length < 1) {
            sendMessage(sender, "<red>Usage: /pa clear <player></red>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sendMessage(sender, configManager.getMessage("general.invalid-player", args[0]));
            return true;
        }

        registry.clearAbilities(target.getUniqueId());
        sendMessage(sender, configManager.getMessage("commands.ability-cleared", target.getName()));
        return true;
    }

    private boolean handleReload(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.command.reload")) {
            return noPermission(sender);
        }

        try {
            configManager.reload();
            Rarity.fromConfig(configManager);
            registry.reloadAll();
            sendMessage(sender, configManager.getMessage("admin.reload-success"));
            plugin.getLogger().info("Configuration reloaded by " + sender.getName());
        } catch (Exception e) {
            sendMessage(sender, "<red>Error during reload: " + e.getMessage() + "</red>");
            plugin.getLogger().severe("Reload error: " + e.getMessage());
            e.printStackTrace();
        }
        return true;
    }

    @SuppressWarnings("deprecation")
    private boolean handleDebug(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.admin")) {
            return noPermission(sender);
        }

        if (args.length < 1) {
            sendMessage(sender, "<red>Usage: /pa debug <on|off|info></red>");
            return true;
        }

        return switch (args[0].toLowerCase()) {
            case "on" -> {
                plugin.getConfig().set("debug", true);
                plugin.saveConfig();
                sendMessage(sender, configManager.getMessage("admin.debug-enabled"));
                yield true;
            }
            case "off" -> {
                plugin.getConfig().set("debug", false);
                plugin.saveConfig();
                sendMessage(sender, configManager.getMessage("admin.debug-disabled"));
                yield true;
            }
            case "info" -> {
                sendMessage(sender, "<gold>=== Debug Info ===</gold>");
                sendMessage(sender, "<gray>Abilities loaded: " + registry.getAbilityCount() + "</gray>");
                sendMessage(sender, "<gray>Cache size: " + plugin.getAbilityCache().size() + "</gray>");
                sendMessage(sender, "<gray>Server: " + (plugin.isPaper() ? "Paper" : "Bukkit") + "</gray>");
                sendMessage(sender, "<gray>Version: " + plugin.getDescription().getVersion() + "</gray>");
                yield true;
            }
            default -> {
                sendMessage(sender, "<red>Unknown debug option: " + args[0] + "</red>");
                yield true;
            }
        };
    }

    private boolean handleList(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.command.list")) {
            return noPermission(sender);
        }

        Collection<String> ids = registry.getAbilityIds();
        if (ids.isEmpty()) {
            sendMessage(sender, "<gray>No abilities are currently registered.</gray>");
            return true;
        }

        sendMessage(sender, configManager.getMessage("commands.ability-list-header"));
        for (String id : ids) {
            Ability ability = registry.getAbility(id);
            if (ability == null) continue;
            Component entry = ability.getRarity().formatName()
                    .append(Component.text(" " + ability.getName() + " "))
                    .append(Component.text("(" + id + ")")
                            .color(TextColor.color(0x888888))
                            .decoration(TextDecoration.ITALIC, true));
            sender.sendMessage(Component.text("  ").append(entry));
        }
        return true;
    }

    private boolean handleInfo(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.command.info")) {
            return noPermission(sender);
        }
        if (args.length < 1) {
            sendMessage(sender, "<red>Usage: /pa info <ability></red>");
            return true;
        }

        String abilityId = args[0].toLowerCase();
        if (!registry.exists(abilityId)) {
            sendMessage(sender, configManager.getMessage("general.invalid-ability", abilityId));
            return true;
        }

        Ability ability = registry.getAbility(abilityId);
        sendMessage(sender, "<gold>=== " + ability.getName() + " ===</gold>");
        sendMessage(sender, "<gray>ID: <white>" + ability.getId() + "</white></gray>");
        sendMessage(sender, "<gray>Rarity: " + ability.getRarity().formatName() + "</gray>");
        sendMessage(sender, "<gray>Activation: <yellow>" + ability.getActivation().name() + "</yellow></gray>");
        sendMessage(sender, "<gray>Cooldown: <aqua>" + ability.getCooldown() + "s</aqua></gray>");
        sendMessage(sender, "<gray>Material: <white>" + ability.getMaterial().name() + "</white></gray>");
        sendMessage(sender, "<gray>Custom Model Data: <white>" + ability.getCustomModelData() + "</white></gray>");
        sendMessage(sender, "<gray>Max Stack: <white>" + ability.getMaxStack() + "</white></gray>");
        sendMessage(sender, "<gray>Enabled: " + (ability.isEnabled() ? "<green>Yes</green>" : "<red>No</red>") + "</gray>");

        if (!ability.getDescription().isEmpty()) {
            sendMessage(sender, "<gray>Description: <white>" + ability.getDescription() + "</white></gray>");
        }

        if (!ability.getCustomOptions().isEmpty()) {
            sendMessage(sender, "<gray>Options:</gray>");
            ability.getCustomOptions().forEach((key, value) -> {
                sendMessage(sender, "  <dark_gray>-</dark_gray> <gray>" + key + ": <white>" + value + "</white></gray>");
            });
        }
        return true;
    }

    private boolean handleCreate(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.command.create")) {
            return noPermission(sender);
        }
        if (args.length < 1) {
            sendMessage(sender, "<red>Usage: /pa create <ability> [player]</red>");
            return true;
        }

        String abilityId = args[0].toLowerCase();
        if (!registry.exists(abilityId)) {
            sendMessage(sender, configManager.getMessage("general.invalid-ability", abilityId));
            return true;
        }

        Player target;
        if (args.length >= 2) {
            target = Bukkit.getPlayer(args[1]);
            if (target == null) {
                sendMessage(sender, configManager.getMessage("general.invalid-player", args[1]));
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sendMessage(sender, "<red>Console must specify a player.</red>");
            return true;
        }

        Ability ability = registry.getAbility(abilityId);
        ItemStack item = ability.createItem();
        Map<Integer, ItemStack> leftover = target.getInventory().addItem(item);
        if (!leftover.isEmpty()) {
            target.getWorld().dropItem(target.getLocation(), item);
        }

        sendMessage(sender, "<green>Created ability item for " + ability.getName() + " and gave to "
                + target.getName() + ".</green>");
        return true;
    }

    private boolean handleDelete(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.command.delete")) {
            return noPermission(sender);
        }
        if (args.length < 2) {
            sendMessage(sender, "<red>Usage: /pa delete <player> <ability></red>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sendMessage(sender, configManager.getMessage("general.invalid-player", args[0]));
            return true;
        }

        String abilityId = args[1].toLowerCase();
        if (!registry.exists(abilityId)) {
            sendMessage(sender, configManager.getMessage("general.invalid-ability", abilityId));
            return true;
        }

        int removedCount = 0;
        for (ItemStack item : target.getInventory().getContents()) {
            if (item == null || item.getType().isAir()) continue;
            Optional<Ability> optAbility = Ability.fromItemStack(item);
            if (optAbility.isPresent() && optAbility.get().getId().equals(abilityId)) {
                int amt = item.getAmount();
                removedCount += amt;
                target.getInventory().removeItem(item);
            }
        }

        registry.removeAbility(target.getUniqueId(), abilityId, Integer.MAX_VALUE);

        if (removedCount > 0) {
            Ability ability = registry.getAbility(abilityId);
            sendMessage(sender, "<red>Removed " + removedCount + "x " + ability.getName()
                    + " from " + target.getName() + ".</red>");
            sendMessage(target, configManager.getMessage("general.ability-removed", ability.getName()));
        } else {
            sendMessage(sender, "<yellow>No ability items found for " + abilityId + " on " + target.getName() + ".</yellow>");
        }
        return true;
    }

    private boolean handleCooldown(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.cooldown.*")) {
            return noPermission(sender);
        }
        if (args.length < 1) {
            sendMessage(sender, "<red>Usage: /pa cooldown <check|clear|clearall|clearglobal> [player] [ability]</red>");
            return true;
        }

        return switch (args[0].toLowerCase()) {
            case "check" -> handleCooldownCheck(sender, args);
            case "clear" -> handleCooldownClear(sender, args);
            case "clearall" -> handleCooldownClearAll(sender, args);
            case "clearglobal" -> handleCooldownClearGlobal(sender, args);
            default -> {
                sendMessage(sender, "<red>Unknown cooldown subcommand: " + args[0] + "</red>");
                yield true;
            }
        };
    }

    private boolean handleCooldownCheck(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMessage(sender, "<red>Usage: /pa cooldown check <player> [ability]</red>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sendMessage(sender, configManager.getMessage("general.invalid-player", args[1]));
            return true;
        }

        if (args.length >= 3) {
            String abilityId = args[2].toLowerCase();
            if (!registry.exists(abilityId)) {
                sendMessage(sender, configManager.getMessage("general.invalid-ability", abilityId));
                return true;
            }
            long remaining = plugin.getCooldownManager()
                    .getRemainingCooldown(target.getUniqueId(), abilityId);
            sendMessage(sender, configManager.getMessage("commands.cooldown-check",
                    abilityId, String.valueOf(remaining)));
        } else {
            sendMessage(sender, "<gold>Cooldowns for " + target.getName() + ":</gold>");
            for (String id : registry.getAbilityIds()) {
                long remaining = plugin.getCooldownManager()
                        .getRemainingCooldown(target.getUniqueId(), id);
                if (remaining > 0) {
                    sendMessage(sender, "  <gray>" + id + ": <yellow>" + remaining + "s</yellow></gray>");
                }
            }
        }
        return true;
    }

    private boolean handleCooldownClear(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendMessage(sender, "<red>Usage: /pa cooldown clear <player> <ability></red>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sendMessage(sender, configManager.getMessage("general.invalid-player", args[1]));
            return true;
        }

        String abilityId = args[2].toLowerCase();
        if (!registry.exists(abilityId)) {
            sendMessage(sender, configManager.getMessage("general.invalid-ability", abilityId));
            return true;
        }

        plugin.getCooldownManager().removeCooldown(target.getUniqueId(), abilityId);
        sendMessage(sender, configManager.getMessage("commands.cooldown-cleared", abilityId, target.getName()));
        return true;
    }

    private boolean handleCooldownClearAll(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMessage(sender, "<red>Usage: /pa cooldown clearall <player></red>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sendMessage(sender, configManager.getMessage("general.invalid-player", args[1]));
            return true;
        }

        plugin.getCooldownManager().clearPlayerCooldowns(target.getUniqueId());
        sendMessage(sender, configManager.getMessage("commands.cooldowns-cleared-all", target.getName()));
        return true;
    }

    private boolean handleCooldownClearGlobal(CommandSender sender, String[] args) {
        AbilityExecutor executor = AbilityExecutor.getInstance();
        if (executor != null) {
            executor.clearAllGlobalCooldowns();
        }
        sendMessage(sender, configManager.getMessage("commands.cooldowns-cleared-global"));
        return true;
    }

    private boolean handleStats(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.stats.*") && !sender.hasPermission("pokeabilities.stats.self")) {
            return noPermission(sender);
        }

        Player target;
        if (args.length >= 1) {
            if (!sender.hasPermission("pokeabilities.stats.*")) {
                return noPermission(sender);
            }
            target = Bukkit.getPlayer(args[0]);
            if (target == null) {
                sendMessage(sender, configManager.getMessage("general.invalid-player", args[0]));
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sendMessage(sender, "<red>Console must specify a player.</red>");
            return true;
        }

        UUID uuid = target.getUniqueId();
        sendMessage(sender, configManager.getMessage("stats.player-stats-header", target.getName()));

        int abilitiesOwned = plugin.getAbilityCache().getAbilities(uuid) != null
                ? plugin.getAbilityCache().getAbilities(uuid).size() : 0;
        sendMessage(sender, configManager.getMessage("stats.abilities-owned", String.valueOf(abilitiesOwned)));
        return true;
    }

    private boolean handleTop(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pokeabilities.stats.*")) {
            return noPermission(sender);
        }

        sendMessage(sender, "<gold>=== Top Ability Users ===</gold>");
        sendMessage(sender, "<gray>This feature requires database integration.</gray>");
        return true;
    }

    private boolean handleMenu(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sendMessage(sender, configManager.getMessage("general.player-only"));
            return true;
        }
        if (!player.hasPermission("pokeabilities.menu")) {
            return noPermission(sender);
        }

        if (plugin.getGuiManager() != null) {
            plugin.getGuiManager().openMainMenu(player);
        } else {
            sendMessage(sender, "<red>GUI system is not available.</red>");
        }
        return true;
    }

    private boolean handleAdmin(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sendMessage(sender, configManager.getMessage("general.player-only"));
            return true;
        }
        if (!player.hasPermission("pokeabilities.adminmenu")) {
            return noPermission(sender);
        }

        if (plugin.getGuiManager() != null) {
            plugin.getGuiManager().openAdminMenu(player);
        } else {
            sendMessage(sender, "<red>Admin GUI is not available.</red>");
        }
        return true;
    }

    private boolean handleShop(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sendMessage(sender, configManager.getMessage("general.player-only"));
            return true;
        }
        if (!player.hasPermission("pokeabilities.shop")) {
            return noPermission(sender);
        }

        if (plugin.getGuiManager() != null) {
            plugin.getGuiManager().openShopMenu(player);
        } else {
            sendMessage(sender, "<red>Shop system is not available.</red>");
        }
        return true;
    }

    private boolean handleCrate(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sendMessage(sender, configManager.getMessage("general.player-only"));
            return true;
        }
        if (!player.hasPermission("pokeabilities.crate.*")) {
            return noPermission(sender);
        }

        if (plugin.getCrateManager() != null) {
            plugin.getGuiManager().openCrateMenu(player);
        } else {
            sendMessage(sender, "<red>Crate system is not available.</red>");
        }
        return true;
    }

    private boolean handleConfirm(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sendMessage(sender, configManager.getMessage("general.player-only"));
            return true;
        }
        if (args.length < 2) {
            sendMessage(sender, "<red>Usage: /pa confirm <buy|sell> <id></red>");
            return true;
        }
        String type = args[0].toLowerCase();
        String id = args[1].toLowerCase();
        if (plugin.getGuiManager() != null) {
            plugin.getGuiManager().handleConfirmation(player, type, id, true);
        }
        return true;
    }

    @SuppressWarnings("deprecation")
    private void sendHelp(CommandSender sender, String label) {
        sendMessage(sender, configManager.getMessage("commands.help-header"));

        List<HelpEntry> entries = List.of(
                new HelpEntry("give <player> <ability> [amount]", "Give ability to player", "pokeabilities.command.give"),
                new HelpEntry("giveall <ability> [amount]", "Give ability to all online", "pokeabilities.command.give"),
                new HelpEntry("remove <player> <ability> [amount]", "Remove ability from player", "pokeabilities.command.remove"),
                new HelpEntry("clear <player>", "Clear all abilities from player", "pokeabilities.command.clear"),
                new HelpEntry("reload", "Reload configuration", "pokeabilities.command.reload"),
                new HelpEntry("debug <on|off|info>", "Toggle debug mode", "pokeabilities.admin"),
                new HelpEntry("list", "List all abilities", "pokeabilities.command.list"),
                new HelpEntry("info <ability>", "View ability details", "pokeabilities.command.info"),
                new HelpEntry("create <ability> [player]", "Create ability item", "pokeabilities.command.create"),
                new HelpEntry("delete <player> <ability>", "Delete ability from player", "pokeabilities.command.delete"),
                new HelpEntry("cooldown <check|clear|clearall|clearglobal> [player] [ability]", "Manage cooldowns", "pokeabilities.cooldown.*"),
                new HelpEntry("stats [player]", "View player stats", "pokeabilities.stats.*"),
                new HelpEntry("top", "View top ability users", "pokeabilities.stats.*"),
                new HelpEntry("menu", "Open abilities menu", "pokeabilities.menu"),
                new HelpEntry("admin", "Open admin panel", "pokeabilities.adminmenu"),
                new HelpEntry("shop", "Open ability shop", "pokeabilities.shop"),
                new HelpEntry("crate", "Open crate menu", "pokeabilities.crate.*")
        );

        for (HelpEntry entry : entries) {
            if (sender.hasPermission(entry.permission())) {
                sendMessage(sender, configManager.getMessage("commands.help-list-entry",
                        label + " " + entry.usage(), entry.description()));
            }
        }

        sendMessage(sender, configManager.getMessage("commands.help-about",
                plugin.getDescription().getVersion(), plugin.getDescription().getAuthors().toString()));
    }

    private boolean noPermission(CommandSender sender) {
        sendMessage(sender, configManager.getMessage("general.no-permission"));
        return true;
    }

    private void sendMessage(CommandSender sender, String message) {
        if (message == null || message.isEmpty()) return;
        sender.sendMessage(MiniMessage.miniMessage().deserialize(message));
    }

    private void sendMessage(CommandSender sender, Component message) {
        if (message == null) return;
        sender.sendMessage(message);
    }

    private List<String> filter(List<String> options, String prefix) {
        if (prefix == null || prefix.isEmpty()) return options;
        return options.stream()
                .filter(s -> s.regionMatches(true, 0, prefix, 0, prefix.length()))
                .collect(Collectors.toList());
    }

    private List<String> tabGive(CommandSender sender, String[] args) {
        if (args.length == 1) return null;
        if (args.length == 2) return filter(new ArrayList<>(registry.getAbilityIds()), args[1]);
        if (args.length == 3) return List.of("1", "2", "4", "8", "16", "32", "64");
        return List.of();
    }

    private List<String> tabGiveAll(CommandSender sender, String[] args) {
        if (args.length == 1) return filter(new ArrayList<>(registry.getAbilityIds()), args[0]);
        if (args.length == 2) return List.of("1", "2", "4", "8", "16", "32", "64");
        return List.of();
    }

    private List<String> tabRemove(CommandSender sender, String[] args) {
        if (args.length == 1) return null;
        if (args.length == 2) return filter(new ArrayList<>(registry.getAbilityIds()), args[1]);
        if (args.length == 3) return List.of("1", "2", "4", "8", "16", "32", "64");
        return List.of();
    }

    private List<String> tabClear(CommandSender sender, String[] args) {
        if (args.length == 1) return null;
        return List.of();
    }

    private List<String> tabInfo(CommandSender sender, String[] args) {
        if (args.length == 1) return filter(new ArrayList<>(registry.getAbilityIds()), args[0]);
        return List.of();
    }

    private List<String> tabDelete(CommandSender sender, String[] args) {
        if (args.length == 1) return null;
        if (args.length == 2) return filter(new ArrayList<>(registry.getAbilityIds()), args[1]);
        return List.of();
    }

    private List<String> tabCooldown(CommandSender sender, String[] args) {
        if (args.length == 1) return filter(COOLDOWN_SUBCOMMANDS, args[0]);
        if (args.length == 2) return null;
        if (args.length == 3) return filter(new ArrayList<>(registry.getAbilityIds()), args[2]);
        return List.of();
    }

    private List<String> tabCreate(CommandSender sender, String[] args) {
        if (args.length == 1) return filter(new ArrayList<>(registry.getAbilityIds()), args[0]);
        if (args.length == 2) return null;
        return List.of();
    }

    private record HelpEntry(String usage, String description, String permission) {
    }
}
