package com.pokebox.pokeabilities.util;

import com.pokebox.pokeabilities.PokeAbilities;

import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.util.function.Consumer;

public class TaskUtils {

    private static PokeAbilities plugin;

    private TaskUtils() {
    }

    public static void init(PokeAbilities plugin) {
        TaskUtils.plugin = plugin;
    }

    public static void runSync(Runnable runnable) {
        if (runnable == null) return;
        if (Bukkit.isPrimaryThread()) {
            runnable.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, runnable);
        }
    }

    public static void runAsync(Runnable runnable) {
        if (runnable == null) return;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, runnable);
    }

    public static void runLater(Runnable runnable, long delay) {
        if (runnable == null) return;
        Bukkit.getScheduler().runTaskLater(plugin, runnable, Math.max(0, delay));
    }

    public static void runLaterAsync(Runnable runnable, long delay) {
        if (runnable == null) return;
        Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, runnable, Math.max(0, delay));
    }

    public static void runTimer(Runnable runnable, long delay, long period) {
        if (runnable == null) return;
        Bukkit.getScheduler().runTaskTimer(plugin, runnable, Math.max(0, delay), Math.max(1, period));
    }

    public static void runAsyncTimer(Runnable runnable, long delay, long period) {
        if (runnable == null) return;
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, runnable, Math.max(0, delay), Math.max(1, period));
    }

    public static void runTaskTimer(Consumer<BukkitTask> consumer, long delay, long period) {
        if (consumer == null) return;
        Bukkit.getScheduler().runTaskTimer(plugin, consumer, Math.max(0, delay), Math.max(1, period));
    }

    public static void runTaskTimerAsync(Consumer<BukkitTask> consumer, long delay, long period) {
        if (consumer == null) return;
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, consumer, Math.max(0, delay), Math.max(1, period));
    }

    public static void runSyncDelayed(Runnable runnable, long delay) {
        runLater(runnable, delay);
    }

    public static void cancelAll() {
        Bukkit.getScheduler().cancelTasks(plugin);
    }

    public static void cancelTask(int taskId) {
        Bukkit.getScheduler().cancelTask(taskId);
    }

    public static boolean isPrimaryThread() {
        return Bukkit.isPrimaryThread();
    }
}
