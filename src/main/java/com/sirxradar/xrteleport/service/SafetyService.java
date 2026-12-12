package com.sirxradar.xrteleport.service;

import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.module.XrModule;
import com.sirxradar.xrteleport.util.Schedulers;
import com.sirxradar.xrteleport.xRTeleprt;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Finds a non-suffocating, non-lethal landing spot near a requested target.
 *
 * <p>Chunks are loaded asynchronously before the block scan, so the search
 * never triggers a synchronous chunk load on the server thread. The scan itself
 * runs after those futures complete and touches at most a 2x2 chunk area.</p>
 */
public final class SafetyService implements XrModule {

    private static final Set<Material> HAZARDS = EnumSet.of(
            Material.LAVA,
            Material.WATER,
            Material.FIRE,
            Material.SOUL_FIRE,
            Material.MAGMA_BLOCK,
            Material.CAMPFIRE,
            Material.SOUL_CAMPFIRE,
            Material.CACTUS,
            Material.SWEET_BERRY_BUSH,
            Material.POWDER_SNOW,
            Material.WITHER_ROSE,
            Material.NETHER_PORTAL,
            Material.END_PORTAL,
            Material.END_GATEWAY
    );

    private final xRTeleprt plugin;
    private final Settings settings;
    private volatile boolean active;

    public SafetyService(final @NotNull xRTeleprt plugin, final @NotNull Settings settings) {
        this.plugin = plugin;
        this.settings = settings;
    }

    @Override
    public @NotNull ModuleId id() {
        return ModuleId.SAFETY;
    }

    @Override
    public void enable() {
        this.active = true;
    }

    @Override
    public void disable() {
        this.active = false;
    }

    public boolean active() {
        return this.active;
    }

    /**
     * @return a future completing with a safe location, the original location
     *         when safety is disabled, or {@code null} when nothing is safe.
     */
    public @NotNull CompletableFuture<Location> prepare(final @NotNull Location requested) {
        if (!this.active || !this.settings.safety().enabled()) {
            return CompletableFuture.completedFuture(requested);
        }
        final World world = requested.getWorld();
        if (world == null) {
            return CompletableFuture.completedFuture(null);
        }

        final int radius = this.settings.safety().radius();
        final int minChunkX = (requested.getBlockX() - radius) >> 4;
        final int maxChunkX = (requested.getBlockX() + radius) >> 4;
        final int minChunkZ = (requested.getBlockZ() - radius) >> 4;
        final int maxChunkZ = (requested.getBlockZ() + radius) >> 4;

        final List<CompletableFuture<Chunk>> loads = new ArrayList<>(4);
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                try {
                    loads.add(world.getChunkAtAsync(chunkX, chunkZ)
                            .exceptionally(exception -> null));
                } catch (final RuntimeException exception) {
                    this.plugin.getLogger().warning("Could not load chunk for safe teleport search: " + exception.getMessage());
                }
            }
        }

        final CompletableFuture<Location> result = new CompletableFuture<>();
        CompletableFuture.allOf(loads.toArray(CompletableFuture[]::new))
                .whenComplete((ignored, error) -> {
                    if (error != null) {
                        result.completeExceptionally(error);
                        return;
                    }
                    // Block reads must happen on the region that owns the location,
                    // which is what Folia calls the owning region thread.
                    try {
                        Schedulers.runAt(this.plugin, requested, () -> {
                            try {
                                result.complete(search(world, requested));
                            } catch (final RuntimeException exception) {
                                result.completeExceptionally(exception);
                            }
                        });
                    } catch (final RuntimeException exception) {
                        result.completeExceptionally(exception);
                    }
                });
        return result;
    }

    private @Nullable Location search(final @NotNull World world, final @NotNull Location requested) {
        if (!world.isChunkLoaded(requested.getBlockX() >> 4, requested.getBlockZ() >> 4)) {
            return null;
        }

        final int radius = this.settings.safety().radius();
        final int baseX = requested.getBlockX();
        final int baseY = requested.getBlockY();
        final int baseZ = requested.getBlockZ();

        for (int ring = 0; ring <= radius; ring++) {
            for (int offsetX = -ring; offsetX <= ring; offsetX++) {
                for (int offsetZ = -ring; offsetZ <= ring; offsetZ++) {
                    if (Math.max(Math.abs(offsetX), Math.abs(offsetZ)) != ring) {
                        continue;
                    }
                    final Location candidate = scanColumn(world, baseX + offsetX, baseY, baseZ + offsetZ, requested);
                    if (candidate != null) {
                        return candidate;
                    }
                }
            }
        }

        return this.settings.safety().allowUnsafeFallback() ? requested : null;
    }

    private @Nullable Location scanColumn(
            final @NotNull World world,
            final int x,
            final int requestedY,
            final int z,
            final @NotNull Location original
    ) {
        final int minHeight = world.getMinHeight() + 1;
        final int maxHeight = world.getMaxHeight() - 2;
        final int clamped = Math.clamp(requestedY, minHeight + 1, maxHeight);

        for (int distance = 0; distance <= 8; distance++) {
            if (distance == 0 && trySpot(world, x, clamped, z, original)) {
                return new Location(world, x + 0.5D, clamped, z + 0.5D, original.getYaw(), original.getPitch());
            }
            if (distance == 0) {
                continue;
            }
            final int above = clamped + distance;
            if (above <= maxHeight && trySpot(world, x, above, z, original)) {
                return new Location(world, x + 0.5D, above, z + 0.5D, original.getYaw(), original.getPitch());
            }
            final int below = clamped - distance;
            if (below >= minHeight + 1 && trySpot(world, x, below, z, original)) {
                return new Location(world, x + 0.5D, below, z + 0.5D, original.getYaw(), original.getPitch());
            }
        }
        return null;
    }

    private boolean trySpot(
            final @NotNull World world,
            final int x,
            final int y,
            final int z,
            final @NotNull Location original
    ) {
        if (!world.getWorldBorder().isInside(new Location(world, x + 0.5D, y, z + 0.5D))) {
            return false;
        }
        final Block floor = world.getBlockAt(x, y - 1, z);
        if (!floor.getType().isSolid() || HAZARDS.contains(floor.getType())) {
            return false;
        }
        if (!isOpen(world.getBlockAt(x, y, z)) || !isOpen(world.getBlockAt(x, y + 1, z))) {
            return false;
        }
        return true;
    }

    private boolean isOpen(final @NotNull Block block) {
        final Material type = block.getType();
        return !type.isSolid() && !HAZARDS.contains(type);
    }
}
