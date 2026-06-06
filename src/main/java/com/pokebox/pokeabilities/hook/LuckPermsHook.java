package com.pokebox.pokeabilities.hook;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.model.user.User;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class LuckPermsHook {

    private final LuckPerms api;

    public LuckPermsHook() {
        this.api = LuckPermsProvider.get();
    }

    public LuckPerms getApi() {
        return api;
    }

    public String getPrefix(Player player) {
        if (player == null) return "";
        try {
            User user = api.getUserManager().getUser(player.getUniqueId());
            if (user == null) return "";
            CachedMetaData metaData = user.getCachedData().getMetaData();
            String prefix = metaData.getPrefix();
            return prefix != null ? prefix : "";
        } catch (Exception e) {
            return "";
        }
    }

    public String getSuffix(Player player) {
        if (player == null) return "";
        try {
            User user = api.getUserManager().getUser(player.getUniqueId());
            if (user == null) return "";
            CachedMetaData metaData = user.getCachedData().getMetaData();
            String suffix = metaData.getSuffix();
            return suffix != null ? suffix : "";
        } catch (Exception e) {
            return "";
        }
    }

    public boolean hasPermission(Player player, String permission) {
        if (player == null) return false;
        if (permission == null || permission.isEmpty()) return true;
        try {
            User user = api.getUserManager().getUser(player.getUniqueId());
            if (user == null) return false;
            return user.getCachedData().getPermissionData().checkPermission(permission).asBoolean();
        } catch (Exception e) {
            return false;
        }
    }

    public Optional<String> getPrimaryGroup(Player player) {
        if (player == null) return Optional.empty();
        try {
            User user = api.getUserManager().getUser(player.getUniqueId());
            if (user == null) return Optional.empty();
            return Optional.ofNullable(user.getPrimaryGroup());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public Optional<String> getMetaValue(Player player, String key) {
        if (player == null || key == null) return Optional.empty();
        try {
            User user = api.getUserManager().getUser(player.getUniqueId());
            if (user == null) return Optional.empty();
            CachedMetaData metaData = user.getCachedData().getMetaData();
            return Optional.ofNullable(metaData.getMetaValue(key));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public boolean userExists(UUID uuid) {
        if (uuid == null) return false;
        try {
            return api.getUserManager().getUser(uuid) != null;
        } catch (Exception e) {
            return false;
        }
    }
}
