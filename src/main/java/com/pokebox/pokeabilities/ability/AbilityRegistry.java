package com.pokebox.pokeabilities.ability;

import com.pokebox.pokeabilities.PokeAbilities;
import com.pokebox.pokeabilities.cache.AbilityCache;
import com.pokebox.pokeabilities.config.ConfigManager;
import com.pokebox.pokeabilities.model.ActivationType;
import com.pokebox.pokeabilities.model.PlayerAbility;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class AbilityRegistry {

    private static AbilityRegistry instance;

    private final PokeAbilities plugin;
    private final ConfigManager configManager;
    private final Map<String, Ability> abilities;
    private final Map<ActivationType, List<Ability>> abilitiesByActivation;
    private boolean loaded;

    public AbilityRegistry(PokeAbilities plugin) {
        this.plugin = plugin;
        this.configManager = ConfigManager.getInstance();
        this.abilities = new ConcurrentHashMap<>();
        this.abilitiesByActivation = new ConcurrentHashMap<>();
        this.loaded = false;

        instance = this;
    }

    public static AbilityRegistry getInstance() {
        return instance;
    }

    public void loadAbilities() {
        abilities.clear();
        abilitiesByActivation.clear();

        FileConfiguration config = configManager.getConfig("abilities");
        if (config == null) {
            plugin.getLogger().severe("abilities.yml is not loaded. Cannot load abilities.");
            return;
        }

        if (!config.contains("abilities")) {
            plugin.getLogger().warning("abilities.yml contains no 'abilities' section.");
            return;
        }

        for (String abilityId : config.getConfigurationSection("abilities").getKeys(false)) {
            try {
                Ability ability = createAbility(abilityId);
                if (ability != null && ability.isEnabled()) {
                    register(ability);
                } else if (ability != null) {
                    register(ability);
                    plugin.getLogger().info("Ability '" + abilityId + "' loaded but is disabled.");
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Failed to load ability '" + abilityId + "': " + e.getMessage(), e);
            }
        }

        loaded = true;
        plugin.getLogger().info("Loaded " + abilities.size() + " abilities.");
    }

    public void reloadAll() {
        loadAbilities();
    }

    public void register(Ability ability) {
        if (ability == null) return;

        abilities.put(ability.getId().toLowerCase(), ability);

        abilitiesByActivation.computeIfAbsent(ability.getActivation(), k -> new ArrayList<>())
                .add(ability);
    }

    public void unregister(String id) {
        if (id == null) return;
        Ability removed = abilities.remove(id.toLowerCase());
        if (removed != null) {
            abilitiesByActivation.values().forEach(list -> list.remove(removed));
        }
    }

    public Ability getAbility(String id) {
        if (id == null) return null;
        return abilities.get(id.toLowerCase());
    }

    public boolean exists(String id) {
        return id != null && abilities.containsKey(id.toLowerCase());
    }

    public boolean isRegistered(String id) {
        return exists(id);
    }

    public Collection<String> getAbilityIds() {
        return Collections.unmodifiableSet(abilities.keySet());
    }

    public List<Ability> getAllAbilities() {
        return List.copyOf(abilities.values());
    }

    public List<Ability> getAbilitiesByActivation(ActivationType type) {
        return abilitiesByActivation.getOrDefault(type, Collections.emptyList());
    }

    public String getAbilityRarity(String id) {
        Ability ability = getAbility(id);
        if (ability == null) return "UNKNOWN";
        return ability.getRarity().name();
    }

    public String getAbilityDescription(String id) {
        Ability ability = getAbility(id);
        if (ability == null) return "";
        return ability.getDescription();
    }

    public int getAbilityCount() {
        return abilities.size();
    }

    public boolean isLoaded() {
        return loaded;
    }

    public void giveAbility(UUID playerId, String abilityId, int amount) {
        if (playerId == null || abilityId == null) return;

        Ability ability = getAbility(abilityId);
        if (ability == null) return;

        plugin.getDatabaseManager().savePlayerAbilityAsync(playerId, abilityId, amount).thenRun(() -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                PlayerAbility playerAbility = new PlayerAbility(playerId, abilityId, amount);
                plugin.getAbilityCache().addAbility(playerId, playerAbility);

                Player player = Bukkit.getPlayer(playerId);
                if (player != null && player.isOnline()) {
                    ItemStack item = ability.createItem(amount);
                    Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
                    if (!leftover.isEmpty()) {
                        player.getWorld().dropItem(player.getLocation(), item);
                    }
                }

                plugin.getLogger().fine("Saved ability " + abilityId + " for player " + playerId);
            });
        });
    }

    public boolean removeAbility(UUID playerId, String abilityId, int amount) {
        if (playerId == null || abilityId == null) return false;
        return plugin.getAbilityCache().removeAbility(playerId, abilityId, amount);
    }

    public void clearAbilities(UUID playerId) {
        if (playerId == null) return;
        plugin.getAbilityCache().remove(playerId);
    }

    @SuppressWarnings("unchecked")
    public <T extends Ability> T getAbilityAs(String id, Class<T> type) {
        Ability ability = getAbility(id);
        if (type.isInstance(ability)) {
            return (T) ability;
        }
        return null;
    }

    private Ability createAbility(String id) {
        return switch (id) {
            case "Switcher", "switcher" -> new com.pokebox.pokeabilities.ability.type.SwitcherAbility(id, configManager);
            case "WebTrap", "webtrap" -> new com.pokebox.pokeabilities.ability.type.WebTrapAbility(id, configManager);
            case "TimeMachine", "timemachine" -> new com.pokebox.pokeabilities.ability.type.TimeMachineAbility(id, configManager);
            case "Trapper", "trapper" -> new com.pokebox.pokeabilities.ability.type.TrapperAbility(id, configManager);
            case "AntiBuild", "antibuild" -> new com.pokebox.pokeabilities.ability.type.AntiBuildAbility(id, configManager);
            case "Freeze", "freeze" -> new com.pokebox.pokeabilities.ability.type.FreezeAbility(id, configManager);
            case "Rocket", "rocket" -> new com.pokebox.pokeabilities.ability.type.RocketAbility(id, configManager);
            case "ExplosiveEgg", "explosiveegg" -> new com.pokebox.pokeabilities.ability.type.ExplosiveEggAbility(id, configManager);
            case "PoisonBomb", "poisonbomb" -> new com.pokebox.pokeabilities.ability.type.PoisonBombAbility(id, configManager);
            case "LightningStrike", "lightningstrike" -> new com.pokebox.pokeabilities.ability.type.LightningStrikeAbility(id, configManager);
            case "BlackHole", "blackhole" -> new com.pokebox.pokeabilities.ability.type.BlackHoleAbility(id, configManager);
            case "Dash", "dash" -> new com.pokebox.pokeabilities.ability.type.DashAbility(id, configManager);
            case "TeleportWand", "teleportwand" -> new com.pokebox.pokeabilities.ability.type.TeleportWandAbility(id, configManager);
            case "Pokeball", "pokeball" -> new com.pokebox.pokeabilities.ability.type.pokemon.PokeballAbility(id, configManager);
            case "PikachuShock", "pikachushock" -> new com.pokebox.pokeabilities.ability.type.pokemon.PikachuShockAbility(id, configManager);
            case "CharizardFlame", "charizardflame" -> new com.pokebox.pokeabilities.ability.type.pokemon.CharizardFlameAbility(id, configManager);
            case "GengarCurse", "gengarcurse" -> new com.pokebox.pokeabilities.ability.type.pokemon.GengarCurseAbility(id, configManager);
            case "MewTeleport", "mewteleport" -> new com.pokebox.pokeabilities.ability.type.pokemon.MewTeleportAbility(id, configManager);
            case "LucarioAura", "lucarioaura" -> new com.pokebox.pokeabilities.ability.type.pokemon.LucarioAuraAbility(id, configManager);
            default -> {
                plugin.getLogger().warning("Unknown ability type '" + id
                        + "'. Using generic implementation. Create a dedicated class in ability.type package.");
                yield new GenericAbility(id, configManager);
            }
        };
    }

    private static final class GenericAbility extends Ability {

        GenericAbility(String id, ConfigManager configManager) {
            super(id, configManager);
        }

        @Override
        public void execute(Player player, Player target, AbilityContext context) {
            ConfigManager cm = ConfigManager.getInstance();
            String msg = cm.getMessage("general.ability-used", getName());
            if (msg != null && !msg.isEmpty()) {
                player.sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(msg));
            }
        }
    }
}
