package com.pokebox.pokeabilities.util;

import com.pokebox.pokeabilities.PokeAbilities;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BlockUtils {

    private static final Map<String, List<BlockRestoreEntry>> TEMPORARY_BLOCKS = new HashMap<>();

    private BlockUtils() {
    }

    public static void clearAll() {
        synchronized (TEMPORARY_BLOCKS) {
            TEMPORARY_BLOCKS.clear();
        }
    }

    public static void setBlockTemporary(Location location, Material material, int ticks) {
        if (location == null || location.getWorld() == null || material == null) return;

        World world = location.getWorld();
        Block block = location.getBlock();
        BlockData original = block.getBlockData().clone();

        block.setType(material);

        String key = world.getName() + ":" + location.getBlockX() + "," + location.getBlockY() + "," + location.getBlockZ();
        BlockRestoreEntry entry = new BlockRestoreEntry(location, original);

        synchronized (TEMPORARY_BLOCKS) {
            List<BlockRestoreEntry> entries = TEMPORARY_BLOCKS.get(key);
            if (entries != null) {
                entries.clear();
            }
            TEMPORARY_BLOCKS.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
        }

        Bukkit.getScheduler().runTaskLater(PokeAbilities.getInstance(), () -> {
            synchronized (TEMPORARY_BLOCKS) {
                TEMPORARY_BLOCKS.remove(key);
            }
            block.setBlockData(original, true);
        }, ticks);
    }

    public static void setBlocksTemporary(Map<Location, Material> blocks, int ticks) {
        if (blocks == null || blocks.isEmpty()) return;

        for (Map.Entry<Location, Material> entry : blocks.entrySet()) {
            setBlockTemporary(entry.getKey(), entry.getValue(), ticks);
        }
    }

    public static void restoreBlocks(Map<Location, BlockData> originalStates) {
        if (originalStates == null || originalStates.isEmpty()) return;

        for (Map.Entry<Location, BlockData> entry : originalStates.entrySet()) {
            Location loc = entry.getKey();
            if (loc != null && loc.getWorld() != null) {
                loc.getBlock().setBlockData(entry.getValue(), true);
            }
        }
    }

    public static Map<Location, BlockData> getBlockStates(List<Location> locations) {
        if (locations == null || locations.isEmpty()) return Collections.emptyMap();

        Map<Location, BlockData> states = new HashMap<>();
        for (Location loc : locations) {
            if (loc != null && loc.getWorld() != null) {
                states.put(loc, loc.getBlock().getBlockData().clone());
            }
        }
        return states;
    }

    public static List<Location> generateSphere(Location center, double radius, boolean hollow) {
        if (center == null || center.getWorld() == null) return Collections.emptyList();

        List<Location> result = new ArrayList<>();
        World world = center.getWorld();
        double radiusSq = radius * radius;
        double innerRadiusSq = hollow ? (radius - 1) * (radius - 1) : 0;

        int minX = (int) Math.floor(center.getX() - radius);
        int maxX = (int) Math.ceil(center.getX() + radius);
        int minY = (int) Math.max(Math.floor(center.getY() - radius), world.getMinHeight());
        int maxY = (int) Math.min(Math.ceil(center.getY() + radius), world.getMaxHeight() - 1);
        int minZ = (int) Math.floor(center.getZ() - radius);
        int maxZ = (int) Math.ceil(center.getZ() + radius);

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    double dx = x - center.getX();
                    double dy = y - center.getY();
                    double dz = z - center.getZ();
                    double distSq = dx * dx + dy * dy + dz * dz;

                    if (distSq <= radiusSq && (!hollow || distSq >= innerRadiusSq)) {
                        result.add(new Location(world, x, y, z));
                    }
                }
            }
        }

        return result;
    }

    public static List<Location> generateCage(Location center, int size) {
        if (center == null || center.getWorld() == null || size < 1) return Collections.emptyList();

        List<Location> result = new ArrayList<>();
        World world = center.getWorld();
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();

        int half = size / 2;

        for (int x = cx - half; x <= cx + half; x++) {
            for (int y = cy; y <= cy + size; y++) {
                for (int z = cz - half; z <= cz + half; z++) {
                    boolean edgeX = (x == cx - half || x == cx + half);
                    boolean edgeZ = (z == cz - half || z == cz + half);
                    boolean top = (y == cy + size);

                    if (top) {
                        result.add(new Location(world, x, y, z));
                    } else if ((edgeX || edgeZ) && y < cy + size) {
                        result.add(new Location(world, x, y, z));
                    }
                }
            }
        }

        return result;
    }

    public static List<Location> generateWall(Location start, Location end) {
        if (start == null || end == null || start.getWorld() == null) return Collections.emptyList();
        if (!start.getWorld().equals(end.getWorld())) return Collections.emptyList();

        List<Location> result = new ArrayList<>();
        World world = start.getWorld();

        int minX = Math.min(start.getBlockX(), end.getBlockX());
        int maxX = Math.max(start.getBlockX(), end.getBlockX());
        int minY = Math.min(start.getBlockY(), end.getBlockY());
        int maxY = Math.max(start.getBlockY(), end.getBlockY());
        int minZ = Math.min(start.getBlockZ(), end.getBlockZ());
        int maxZ = Math.max(start.getBlockZ(), end.getBlockZ());

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    boolean edgeX = (x == minX || x == maxX);
                    boolean edgeZ = (z == minZ || z == maxZ);

                    if (minX == maxX && minZ == maxZ) {
                        result.add(new Location(world, x, y, z));
                    } else if (minX == maxX) {
                        if (edgeZ) {
                            result.add(new Location(world, x, y, z));
                        }
                    } else if (minZ == maxZ) {
                        if (edgeX) {
                            result.add(new Location(world, x, y, z));
                        }
                    } else if (edgeX || edgeZ) {
                        result.add(new Location(world, x, y, z));
                    }
                }
            }
        }

        return result;
    }

    public static void setBlocks(List<Location> locations, Material material) {
        if (locations == null || locations.isEmpty()) return;
        for (Location loc : locations) {
            if (loc != null && loc.getWorld() != null) {
                loc.getBlock().setType(material);
            }
        }
    }

    public static void setBlocksData(Map<Location, BlockData> blockDataMap) {
        if (blockDataMap == null || blockDataMap.isEmpty()) return;
        for (Map.Entry<Location, BlockData> entry : blockDataMap.entrySet()) {
            Location loc = entry.getKey();
            if (loc != null && loc.getWorld() != null) {
                loc.getBlock().setBlockData(entry.getValue(), false);
            }
        }
    }

    public static boolean isSolid(Location location) {
        if (location == null || location.getWorld() == null) return false;
        return location.getBlock().getType().isSolid();
    }

    private record BlockRestoreEntry(Location location, BlockData originalData) {
    }
}
