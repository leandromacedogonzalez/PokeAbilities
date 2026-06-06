package com.pokebox.pokeabilities.util;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

public class LocationUtils {

    private LocationUtils() {
    }

    public static Location findSafeLocation(Location origin, int radius) {
        if (origin == null || origin.getWorld() == null) return origin;

        World world = origin.getWorld();
        int startX = origin.getBlockX();
        int startY = origin.getBlockY();
        int startZ = origin.getBlockZ();

        for (int y = startY; y <= startY + radius; y++) {
            for (int x = startX - radius; x <= startX + radius; x++) {
                for (int z = startZ - radius; z <= startZ + radius; z++) {
                    Location loc = new Location(world, x + 0.5, y, z + 0.5);
                    if (isSafeLocation(loc)) {
                        return loc;
                    }
                }
            }
        }

        for (int y = startY - 1; y >= startY - radius && y > world.getMinHeight(); y--) {
            for (int x = startX - radius; x <= startX + radius; x++) {
                for (int z = startZ - radius; z <= startZ + radius; z++) {
                    Location loc = new Location(world, x + 0.5, y, z + 0.5);
                    if (isSafeLocation(loc)) {
                        return loc;
                    }
                }
            }
        }

        return origin;
    }

    public static boolean isSafeLocation(Location location) {
        if (location == null || location.getWorld() == null) return false;

        Block block = location.getBlock();
        Block below = block.getRelative(BlockFace.DOWN);
        Block above = block.getRelative(BlockFace.UP);

        boolean blockSafe = block.getType().isAir() && above.getType().isAir();
        boolean belowSolid = below.getType().isSolid() && below.getType() != Material.LAVA;
        boolean notDangerous = block.getType() != Material.LAVA
                && block.getType() != Material.FIRE
                && block.getType() != Material.CACTUS
                && block.getType() != Material.MAGMA_BLOCK;

        return blockSafe && belowSolid && notDangerous;
    }

    public static boolean isInVoid(Player player) {
        if (player == null) return false;
        return player.getLocation().getY() < player.getWorld().getMinHeight();
    }

    public static boolean isInLava(Player player) {
        if (player == null) return false;
        Block block = player.getLocation().getBlock();
        return block.getType() == Material.LAVA;
    }

    public static boolean isInWater(Player player) {
        if (player == null) return false;
        Block block = player.getLocation().getBlock();
        return block.getType() == Material.WATER;
    }

    public static Location getTargetBlock(Player player, int maxDistance) {
        if (player == null) return null;

        RayTraceResult result = player.getWorld().rayTraceBlocks(
                player.getEyeLocation(),
                player.getEyeLocation().getDirection(),
                maxDistance,
                FluidCollisionMode.NEVER);

        if (result != null && result.getHitBlock() != null) {
            return result.getHitBlock().getLocation();
        }
        return null;
    }

    public static List<Entity> getEntitiesInCone(Location origin, Vector direction, double range, double angle) {
        if (origin == null || direction == null) return Collections.emptyList();

        World world = origin.getWorld();
        if (world == null) return Collections.emptyList();

        List<Entity> result = new ArrayList<>();
        double cosAngle = Math.cos(Math.toRadians(angle));

        for (Entity entity : world.getNearbyEntities(origin, range, range, range)) {
            if (entity instanceof LivingEntity && entity.getLocation().equals(origin)) continue;

            Vector toEntity = entity.getLocation().toVector().subtract(origin.toVector());
            double distance = toEntity.length();
            if (distance > range || distance <= 0) continue;

            Vector normalized = toEntity.normalize();
            double dot = normalized.dot(direction.clone().normalize());

            if (dot >= cosAngle) {
                result.add(entity);
            }
        }

        return result;
    }

    public static List<Entity> getEntitiesInRadius(Location location, double radius) {
        if (location == null || location.getWorld() == null) return Collections.emptyList();

        return new ArrayList<>(location.getWorld().getNearbyEntities(location, radius, radius, radius));
    }

    public static List<Player> getNearbyPlayers(Location location, double radius) {
        if (location == null || location.getWorld() == null) return Collections.emptyList();

        List<Player> players = new ArrayList<>();
        for (Entity entity : location.getWorld().getNearbyEntities(location, radius, radius, radius)) {
            if (entity instanceof Player) {
                players.add((Player) entity);
            }
        }
        return players;
    }

    public static List<Location> getSphere(Location center, double radius, boolean hollow) {
        if (center == null || center.getWorld() == null) return Collections.emptyList();

        List<Location> result = new ArrayList<>();
        World world = center.getWorld();
        double radiusSq = radius * radius;
        double innerRadiusSq = hollow ? (radius - 1) * (radius - 1) : 0;

        for (double x = -radius; x <= radius; x++) {
            for (double y = -radius; y <= radius; y++) {
                for (double z = -radius; z <= radius; z++) {
                    double distSq = x * x + y * y + z * z;
                    if (distSq <= radiusSq && (!hollow || distSq > innerRadiusSq)) {
                        result.add(center.clone().add(x, y, z));
                    }
                }
            }
        }

        return result;
    }

    public static List<Location> getCircle(Location center, double radius, int points) {
        if (center == null || center.getWorld() == null || points <= 0) return Collections.emptyList();

        List<Location> result = new ArrayList<>();
        World world = center.getWorld();

        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            double x = radius * Math.cos(angle);
            double z = radius * Math.sin(angle);
            result.add(center.clone().add(x, 0, z));
        }

        return result;
    }

    public static double distance2D(Location from, Location to) {
        if (from == null || to == null) return 0;
        double dx = from.getX() - to.getX();
        double dz = from.getZ() - to.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    public static Vector getDirection(Location from, Location to) {
        if (from == null || to == null) return new Vector(0, 0, 0);
        Vector diff = to.toVector().subtract(from.toVector());
        if (diff.lengthSquared() == 0) return new Vector(0, 0, 0);
        return diff.normalize();
    }

    public static Location getHighestBlock(Location location) {
        if (location == null || location.getWorld() == null) return location;
        World world = location.getWorld();
        Block highest = world.getHighestBlockAt(location.getBlockX(), location.getBlockZ());
        return highest.getLocation().add(0.5, 1, 0.5);
    }

    public static boolean isInRegion(Location location, Location pos1, Location pos2) {
        if (location == null || pos1 == null || pos2 == null) return false;
        double minX = Math.min(pos1.getX(), pos2.getX());
        double minY = Math.min(pos1.getY(), pos2.getY());
        double minZ = Math.min(pos1.getZ(), pos2.getZ());
        double maxX = Math.max(pos1.getX(), pos2.getX());
        double maxY = Math.max(pos1.getY(), pos2.getY());
        double maxZ = Math.max(pos1.getZ(), pos2.getZ());

        return location.getX() >= minX && location.getX() <= maxX
                && location.getY() >= minY && location.getY() <= maxY
                && location.getZ() >= minZ && location.getZ() <= maxZ;
    }
}
