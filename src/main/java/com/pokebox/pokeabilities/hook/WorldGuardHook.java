package com.pokebox.pokeabilities.hook;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.flags.StateFlag.State;
import com.sk89q.worldguard.protection.flags.registry.FlagConflictException;
import com.sk89q.worldguard.protection.flags.registry.FlagRegistry;
import com.sk89q.worldguard.protection.regions.RegionContainer;

import org.bukkit.entity.Player;

public class WorldGuardHook {

    private static StateFlag POKEABILITIES_ALLOW_FLAG;
    private static boolean flagRegistered;

    private final WorldGuard worldGuard;
    private final RegionContainer regionContainer;

    public WorldGuardHook() {
        this.worldGuard = WorldGuard.getInstance();
        this.regionContainer = worldGuard.getPlatform().getRegionContainer();
    }

    public static void registerFlag() {
        if (flagRegistered) return;
        try {
            WorldGuard wg = WorldGuard.getInstance();
            FlagRegistry registry = wg.getFlagRegistry();
            StateFlag flag = new StateFlag("pokeabilities-allow", true);
            registry.register(flag);
            POKEABILITIES_ALLOW_FLAG = flag;
            flagRegistered = true;
        } catch (FlagConflictException e) {
            Flag<?> existing = WorldGuard.getInstance().getFlagRegistry().get("pokeabilities-allow");
            if (existing instanceof StateFlag) {
                POKEABILITIES_ALLOW_FLAG = (StateFlag) existing;
                flagRegistered = true;
            }
        } catch (IllegalStateException e) {
            org.bukkit.Bukkit.getLogger().info("PokeAbilities: WorldGuard flag registration deferred.");
        }
    }

    public boolean canUseAbility(Player player, org.bukkit.Location location) {
        if (location == null) return true;

        LocalPlayer localPlayer = WorldGuardPlugin.inst().wrapPlayer(player);
        com.sk89q.worldedit.util.Location wgLocation = BukkitAdapter.adapt(location);
        ApplicableRegionSet regions = regionContainer.createQuery().getApplicableRegions(wgLocation);

        if (regions.size() == 0) return true;
        if (POKEABILITIES_ALLOW_FLAG == null) return true;

        State state = regions.queryState(localPlayer, POKEABILITIES_ALLOW_FLAG);
        return state != State.DENY;
    }

    public boolean isInPvPRegion(org.bukkit.Location location) {
        if (location == null) return false;

        com.sk89q.worldedit.util.Location wgLocation = BukkitAdapter.adapt(location);
        ApplicableRegionSet regions = regionContainer.createQuery().getApplicableRegions(wgLocation);

        if (regions.size() == 0) return false;

        for (var region : regions) {
            try {
                State state = region.getFlag(Flags.PVP);
                if (state == State.ALLOW) return true;
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    public boolean isInSpawnRegion(org.bukkit.Location location) {
        if (location == null) return false;

        com.sk89q.worldedit.util.Location wgLocation = BukkitAdapter.adapt(location);
        ApplicableRegionSet regions = regionContainer.createQuery().getApplicableRegions(wgLocation);

        if (regions.size() == 0) return false;

        for (var region : regions) {
            if (region.getId().toLowerCase().contains("spawn")) return true;
            try {
                var blockedCmds = region.getFlag(Flags.BLOCKED_CMDS);
                if (blockedCmds != null && !blockedCmds.isEmpty()) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    public static StateFlag getFlag() {
        return POKEABILITIES_ALLOW_FLAG;
    }
}
