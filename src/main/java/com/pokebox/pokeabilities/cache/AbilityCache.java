package com.pokebox.pokeabilities.cache;

import com.pokebox.pokeabilities.model.PlayerAbility;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Consumer;
import java.util.function.Function;

public class AbilityCache {

    private final LinkedHashMap<UUID, List<PlayerAbility>> cache;
    private final ReentrantReadWriteLock lock;
    private final int maxSize;

    public AbilityCache(int maxSize) {
        this.maxSize = Math.max(16, maxSize);
        this.lock = new ReentrantReadWriteLock();
        this.cache = new LinkedHashMap<UUID, List<PlayerAbility>>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<UUID, List<PlayerAbility>> eldest) {
                return size() > AbilityCache.this.maxSize;
            }
        };
    }

    public AbilityCache() {
        this(256);
    }

    public List<PlayerAbility> getAbilities(UUID uuid) {
        lock.readLock().lock();
        try {
            List<PlayerAbility> abilities = cache.get(uuid);
            if (abilities == null) return null;
            return new ArrayList<>(abilities);
        } finally {
            lock.readLock().unlock();
        }
    }

    public void setAbilities(UUID uuid, List<PlayerAbility> abilities) {
        lock.writeLock().lock();
        try {
            cache.put(uuid, new ArrayList<>(abilities));
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void remove(UUID uuid) {
        lock.writeLock().lock();
        try {
            cache.remove(uuid);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void clear() {
        lock.writeLock().lock();
        try {
            cache.clear();
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean contains(UUID uuid) {
        lock.readLock().lock();
        try {
            return cache.containsKey(uuid);
        } finally {
            lock.readLock().unlock();
        }
    }

    public int size() {
        lock.readLock().lock();
        try {
            return cache.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    public int getMaxSize() {
        return maxSize;
    }

    public List<UUID> getCachedPlayers() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(cache.keySet());
        } finally {
            lock.readLock().unlock();
        }
    }

    public void addAbility(UUID uuid, PlayerAbility ability) {
        lock.writeLock().lock();
        try {
            List<PlayerAbility> abilities = cache.getOrDefault(uuid, new ArrayList<>());
            int existingIndex = -1;
            for (int i = 0; i < abilities.size(); i++) {
                if (abilities.get(i).getAbilityId().equals(ability.getAbilityId())) {
                    existingIndex = i;
                    break;
                }
            }
            if (existingIndex >= 0) {
                PlayerAbility existing = abilities.get(existingIndex);
                existing.setAmount(existing.getAmount() + ability.getAmount());
            } else {
                abilities.add(ability);
            }
            cache.put(uuid, abilities);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean removeAbility(UUID uuid, String abilityId, int amount) {
        lock.writeLock().lock();
        try {
            List<PlayerAbility> abilities = cache.get(uuid);
            if (abilities == null) return false;

            for (int i = 0; i < abilities.size(); i++) {
                PlayerAbility pa = abilities.get(i);
                if (pa.getAbilityId().equals(abilityId)) {
                    int current = pa.getAmount();
                    if (current < amount) return false;
                    if (current == amount) {
                        abilities.remove(i);
                    } else {
                        pa.setAmount(current - amount);
                    }
                    if (abilities.isEmpty()) {
                        cache.remove(uuid);
                    } else {
                        cache.put(uuid, abilities);
                    }
                    return true;
                }
            }
            return false;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void forEach(Consumer<UUID> consumer) {
        lock.readLock().lock();
        try {
            new ArrayList<>(cache.keySet()).forEach(consumer);
        } finally {
            lock.readLock().unlock();
        }
    }

    public CompletableFuture<List<PlayerAbility>> getAbilitiesAsync(UUID uuid, JavaPlugin plugin) {
        CompletableFuture<List<PlayerAbility>> future = new CompletableFuture<>();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<PlayerAbility> abilities = getAbilities(uuid);
            future.complete(abilities);
        });
        return future;
    }

    public CompletableFuture<Void> setAbilitiesAsync(UUID uuid, List<PlayerAbility> abilities, JavaPlugin plugin) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            setAbilities(uuid, abilities);
            future.complete(null);
        });
        return future;
    }

    public CompletableFuture<List<PlayerAbility>> getOrLoadAsync(UUID uuid, JavaPlugin plugin,
                                                                  Function<UUID, List<PlayerAbility>> loader) {
        CompletableFuture<List<PlayerAbility>> future = new CompletableFuture<>();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<PlayerAbility> cached = getAbilities(uuid);
            if (cached != null) {
                future.complete(cached);
                return;
            }
            List<PlayerAbility> loaded = loader.apply(uuid);
            if (loaded != null) {
                setAbilities(uuid, loaded);
            }
            future.complete(loaded);
        });
        return future;
    }

    public void invalidate(UUID uuid) {
        remove(uuid);
    }

    public boolean isCached(UUID uuid) {
        return contains(uuid);
    }
}
