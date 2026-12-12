package com.sirxradar.xrteleport.util;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Thread hops that behave the same on Paper and on Folia.
 *
 * <p>On Paper every hop ends up on the main thread. On Folia an entity task runs
 * on the region that owns the entity and a location task runs on the region that
 * owns the location, which is the only supported way to touch that state.</p>
 *
 * <p>Every helper runs inline when the caller already owns the target region, so
 * a single-threaded server never pays for an extra tick.</p>
 */
public final class Schedulers {

    private static final boolean FOLIA = detectFolia();

    private Schedulers() {
    }

    public static boolean folia() {
        return FOLIA;
    }

    public static void runFor(final @NotNull Plugin plugin, final @NotNull Entity entity, final @NotNull Runnable runnable) {
        if (Bukkit.isOwnedByCurrentRegion(entity)) {
            runnable.run();
            return;
        }
        final ScheduledTask task = entity.getScheduler().run(plugin, ignored -> runnable.run(), null);
        if (task == null) {
            plugin.getLogger().fine("Skipped a task for a retired entity: " + entity.getUniqueId());
        }
    }

    public static void runAt(final @NotNull Plugin plugin, final @NotNull Location location, final @NotNull Runnable runnable) {
        if (Bukkit.isOwnedByCurrentRegion(location)) {
            runnable.run();
            return;
        }
        Bukkit.getRegionScheduler().execute(plugin, location, runnable);
    }

    public static void runGlobal(final @NotNull Plugin plugin, final @NotNull Runnable runnable) {
        if (!FOLIA && Bukkit.isPrimaryThread()) {
            runnable.run();
            return;
        }
        Bukkit.getGlobalRegionScheduler().execute(plugin, runnable);
    }

    private static boolean detectFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (final ClassNotFoundException ignored) {
            return false;
        }
    }
}
