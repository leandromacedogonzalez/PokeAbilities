package com.pokebox.pokeabilities.hook;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.ability.Ability;
import com.pokebox.pokeabilities.ability.AbilityRegistry;
import com.pokebox.pokeabilities.model.AbilityStats;
import com.pokebox.pokeabilities.stats.StatsManager;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PlaceholderHook extends PlaceholderExpansion {

    private final PokeAbilities plugin;
    private final AbilityRegistry abilityRegistry;
    private final StatsManager statsManager;

    public PlaceholderHook(PokeAbilities plugin) {
        this.plugin = plugin;
        this.abilityRegistry = plugin.getAbilityRegistry();
        this.statsManager = plugin.getStatsManager();
    }

    @Override
    public @NotNull String getIdentifier() {
        return "pokeabilities";
    }

    @Override
    @SuppressWarnings("deprecation")
    public @NotNull String getAuthor() {
        return plugin.getDescription().getAuthors().isEmpty()
                ? "PokeBox"
                : String.join(", ", plugin.getDescription().getAuthors());
    }

    @Override
    @SuppressWarnings("deprecation")
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public @Nullable String onPlaceholderRequest(Player player, @NotNull String params) {
        if (player == null) return "";

        String[] args = params.split("_", 2);
        String identifier = args[0].toLowerCase();

        switch (identifier) {
            case "cooldown": {
                if (args.length < 2) return "";
                String abilityId = args[1].toLowerCase();
                long remaining = plugin.getCooldownManager()
                        .getRemainingCooldown(player.getUniqueId(), abilityId);
                return remaining > 0 ? String.valueOf(remaining) : "0";
            }
            case "ability": {
                if (args.length < 2) return "";
                String[] sub = args[1].split("_", 2);
                if (sub.length < 2) return "";
                int slot;
                try {
                    slot = Integer.parseInt(sub[0]);
                } catch (NumberFormatException e) {
                    return "";
                }
                String type = sub[1].toLowerCase();
                return handleAbilitySlot(player, slot, type);
            }
            case "top": {
                if (args.length < 2) return "";
                String[] sub = args[1].split("_", 2);
                if (sub.length < 2) return "";
                int position;
                try {
                    position = Integer.parseInt(sub[0]);
                } catch (NumberFormatException e) {
                    return "";
                }
                String type = sub[1].toLowerCase();
                return handleTop(position, type);
            }
            case "uses": {
                if (args.length < 2) return "";
                String abilityId = args[1].toLowerCase();
                AbilityStats stats = statsManager.getStats(player.getUniqueId());
                return String.valueOf(stats.getAbilityUses(abilityId));
            }
            case "kills": {
                if (args.length < 2) return "";
                String abilityId = args[1].toLowerCase();
                AbilityStats stats = statsManager.getStats(player.getUniqueId());
                return String.valueOf(stats.getAbilityKills(abilityId));
            }
            case "favorite":
            case "favourite": {
                AbilityStats stats = statsManager.getStats(player.getUniqueId());
                String fav = stats.getFavoriteAbility();
                return fav != null ? fav : "None";
            }
            case "total":
                if (args.length < 2) return "";
                switch (args[1].toLowerCase()) {
                    case "uses": {
                        AbilityStats usesStats = statsManager.getStats(player.getUniqueId());
                        return String.valueOf(usesStats.getTotalUses());
                    }
                    case "kills": {
                        AbilityStats killsStats = statsManager.getStats(player.getUniqueId());
                        return String.valueOf(killsStats.getTotalKills());
                    }
                    default:
                        return "";
                }
            case "has": {
                if (args.length < 2) return "";
                String abilityId = args[1].toLowerCase();
                if (!abilityRegistry.exists(abilityId)) return "false";
                List<com.pokebox.pokeabilities.model.PlayerAbility> abilities =
                        plugin.getAbilityCache().getAbilities(player.getUniqueId());
                if (abilities == null) return "false";
                boolean has = abilities.stream()
                        .anyMatch(pa -> pa.getAbilityId().equals(abilityId) && pa.getAmount() > 0);
                return has ? "true" : "false";
            }
            case "ability_count":
            case "abilitycount": {
                List<com.pokebox.pokeabilities.model.PlayerAbility> abilities =
                        plugin.getAbilityCache().getAbilities(player.getUniqueId());
                if (abilities == null) return "0";
                return String.valueOf(abilities.stream().mapToInt(com.pokebox.pokeabilities.model.PlayerAbility::getAmount).sum());
            }
            default:
                return "";
        }
    }

    private String handleAbilitySlot(Player player, int slot, String type) {
        try {
            var items = player.getInventory().getContents();
            int index = slot - 1;
            if (index < 0 || index >= items.length || items[index] == null) return "";
            Ability ability = Ability.fromItemStack(items[index]).orElse(null);
            if (ability == null) return "";

            return switch (type) {
                case "name" -> ability.getName();
                case "rarity" -> ability.getRarity().name();
                case "id" -> ability.getId();
                case "displayname" -> ability.getDisplayName().toString();
                default -> "";
            };
        } catch (Exception e) {
            return "";
        }
    }

    private String handleTop(int position, String type) {
        int limit = Math.max(1, position);
        List<Map.Entry<UUID, Integer>> entries;
        StatsManager sm = plugin.getStatsManager();

        switch (type) {
            case "name": {
                entries = sm.getTopAbilityUses(limit);
                if (position > entries.size()) return "";
                UUID uuid = entries.get(position - 1).getKey();
                String name = BukkitNameHelper.getName(uuid);
                return name != null ? name : "Unknown";
            }
            case "uses": {
                entries = sm.getTopAbilityUses(limit);
                if (position > entries.size()) return "0";
                return String.valueOf(entries.get(position - 1).getValue());
            }
            case "kills": {
                entries = sm.getTopKills(limit);
                if (position > entries.size()) return "0";
                return String.valueOf(entries.get(position - 1).getValue());
            }
            default:
                return "";
        }
    }

    @SuppressWarnings("deprecation")
    private static final class BukkitNameHelper {
        static String getName(UUID uuid) {
            Player p = org.bukkit.Bukkit.getPlayer(uuid);
            if (p != null) return p.getName();
            return "Unknown";
        }
    }
}
