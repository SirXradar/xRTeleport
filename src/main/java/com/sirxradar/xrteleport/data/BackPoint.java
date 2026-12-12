package com.sirxradar.xrteleport.data;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A serialisable snapshot of a location. Worlds are stored by name so a point
 * survives restarts and world unload/reload cycles.
 */
public record BackPoint(
        @NotNull String world,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        long createdAt
) {

    public static @NotNull BackPoint of(final @NotNull Location location) {
        return new BackPoint(
                location.getWorld() == null ? "" : location.getWorld().getName(),
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getYaw(),
                location.getPitch(),
                System.currentTimeMillis()
        );
    }

    public @Nullable Location toLocation() {
        final World bukkitWorld = Bukkit.getWorld(this.world);
        if (bukkitWorld == null) {
            return null;
        }
        return new Location(bukkitWorld, this.x, this.y, this.z, this.yaw, this.pitch);
    }

    public @NotNull String describe() {
        return this.world + " " + Math.round(this.x) + ", " + Math.round(this.y) + ", " + Math.round(this.z);
    }

    public @NotNull Map<String, Object> serialise() {
        final Map<String, Object> map = new LinkedHashMap<>(6);
        map.put("world", this.world);
        map.put("x", this.x);
        map.put("y", this.y);
        map.put("z", this.z);
        map.put("yaw", this.yaw);
        map.put("pitch", this.pitch);
        map.put("created-at", this.createdAt);
        return map;
    }

    public static @Nullable BackPoint deserialise(final @NotNull Map<?, ?> map) {
        final Object world = map.get("world");
        if (!(world instanceof String worldName) || worldName.isBlank()) {
            return null;
        }
        return new BackPoint(
                worldName,
                number(map.get("x")),
                number(map.get("y")),
                number(map.get("z")),
                (float) number(map.get("yaw")),
                (float) number(map.get("pitch")),
                (long) number(map.get("created-at"))
        );
    }

    private static double number(final @Nullable Object value) {
        return value instanceof Number number ? number.doubleValue() : 0.0D;
    }
}
