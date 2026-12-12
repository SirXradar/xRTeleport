package com.sirxradar.xrteleport.service;

import com.sirxradar.xrteleport.config.Messages;
import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.module.XrModule;
import com.sirxradar.xrteleport.util.Permissions;
import com.sirxradar.xrteleport.util.Schedulers;
import com.sirxradar.xrteleport.util.Text;
import com.sirxradar.xrteleport.xRTeleprt;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tick-accurate warmup countdown for a pending teleport.
 *
 * <p>Uses the entity scheduler, so the countdown follows the player's region
 * rather than the global server tick loop. A single task per player enforces
 * movement, damage and disconnect cancellation while keeping allocations out
 * of the hot path.</p>
 */
public final class WarmupService implements XrModule {

    private final xRTeleprt plugin;
    private final Settings settings;
    private final Messages messages;
    private final EffectsService effects;
    private final Map<UUID, PendingWarmup> pending = new ConcurrentHashMap<>();
    private volatile boolean active;

    public WarmupService(
            final @NotNull xRTeleprt plugin,
            final @NotNull Settings settings,
            final @NotNull Messages messages,
            final @NotNull EffectsService effects
    ) {
        this.plugin = plugin;
        this.settings = settings;
        this.messages = messages;
        this.effects = effects;
    }

    @Override
    public @NotNull ModuleId id() {
        return ModuleId.WARMUP;
    }

    @Override
    public void enable() {
        this.active = true;
    }

    @Override
    public void disable() {
        this.active = false;
        for (final PendingWarmup warmup : this.pending.values()) {
            finish(warmup);
        }
        this.pending.clear();
    }

    public boolean active() {
        return this.active;
    }

    /**
     * Starts a warmup, replacing any in-flight teleport for this player. The
     * action runs on the player's entity thread once the countdown completes.
     */
    public void begin(final @NotNull Player player, final @NotNull Runnable action) {
        if (!Bukkit.isOwnedByCurrentRegion(player)) {
            Schedulers.runFor(this.plugin, player, () -> begin(player, action));
            return;
        }
        final int seconds = this.settings.warmup().seconds();
        if (!this.active || seconds <= 0 || player.hasPermission(Permissions.BYPASS_WARMUP)) {
            action.run();
            return;
        }

        cancelSilently(player);
        final long durationMillis = seconds * 1000L;
        final PendingWarmup warmup = new PendingWarmup(player, player.getLocation().clone(), action,
                System.currentTimeMillis() + durationMillis, durationMillis);

        if (this.settings.warmup().bossbar()) {
            warmup.bossBar = BossBar.bossBar(this.messages.render(player, this.messages.raw("teleport.warmup-countdown"),
                            Text.p("seconds", seconds)),
                    1.0F,
                    this.settings.warmup().bossbarColor(),
                    this.settings.warmup().bossbarOverlay());
            player.showBossBar(warmup.bossBar);
        }

        this.messages.send(player, "teleport.warmup-started", Text.p("seconds", seconds));
        this.pending.put(player.getUniqueId(), warmup);
        warmup.task = player.getScheduler().runAtFixedRate(this.plugin, task -> tick(warmup, task), null, 1L, 20L);
        if (warmup.task == null) {
            cancelSilently(player);
        }
    }

    public boolean isWarming(final @NotNull Player player) {
        return this.pending.containsKey(player.getUniqueId());
    }

    public void cancel(final @NotNull Player player, final @NotNull String messageKey) {
        final PendingWarmup warmup = this.pending.remove(player.getUniqueId());
        if (warmup == null) {
            return;
        }
        finish(warmup);
        this.messages.send(player, messageKey);
    }

    public void cancelDamage(final @NotNull Player player) {
        if (!this.settings.warmup().cancelOnDamage()) {
            return;
        }
        cancel(player, "teleport.cancelled-damage");
    }

    public void cancelSilently(final @NotNull Player player) {
        final PendingWarmup warmup = this.pending.remove(player.getUniqueId());
        if (warmup != null) {
            finish(warmup);
        }
    }

    public int activeWarmups() {
        return this.pending.size();
    }

    private void tick(final @NotNull PendingWarmup warmup, final @NotNull ScheduledTask task) {
        final Player player = warmup.player;
        if (!player.isOnline() || this.pending.get(player.getUniqueId()) != warmup) {
            task.cancel();
            finish(warmup);
            return;
        }

        if (this.settings.warmup().cancelOnMove()) {
            final Location origin = warmup.origin;
            final double tolerance = this.settings.warmup().moveTolerance();
            if (!origin.getWorld().equals(player.getWorld())
                    || origin.distanceSquared(player.getLocation()) > tolerance * tolerance) {
                cancel(player, "teleport.cancelled-move");
                return;
            }
        }

        final long remainingMillis = warmup.endsAt - System.currentTimeMillis();
        if (remainingMillis <= 0L) {
            this.pending.remove(player.getUniqueId());
            finish(warmup);
            final Runnable action = warmup.action;
            if (player.isOnline()) {
                action.run();
            }
            return;
        }

        final int remainingSeconds = (int) Math.ceil(remainingMillis / 1000.0D);
        this.messages.actionBar(player, "teleport.warmup-countdown", Text.p("seconds", remainingSeconds));
        if (warmup.bossBar != null) {
            warmup.bossBar.name(this.messages.render(player, this.messages.raw("teleport.warmup-countdown"),
                    Text.p("seconds", remainingSeconds)));
            warmup.bossBar.progress(Math.min(1.0F, Math.max(0.0F, (float) remainingMillis / warmup.durationMillis)));
        }
        this.effects.play("warmup-tick", player);
    }

    private void finish(final @NotNull PendingWarmup warmup) {
        if (warmup.task != null) {
            warmup.task.cancel();
        }
        if (warmup.bossBar != null) {
            warmup.player.hideBossBar(warmup.bossBar);
            warmup.bossBar = null;
        }
    }

    private static final class PendingWarmup {
        private final Player player;
        private final Location origin;
        private final Runnable action;
        private final long endsAt;
        private final long durationMillis;
        private @Nullable ScheduledTask task;
        private @Nullable BossBar bossBar;

        private PendingWarmup(
                final Player player,
                final Location origin,
                final Runnable action,
                final long endsAt,
                final long durationMillis
        ) {
            this.player = player;
            this.origin = origin;
            this.action = action;
            this.endsAt = endsAt;
            this.durationMillis = durationMillis;
        }
    }
}
