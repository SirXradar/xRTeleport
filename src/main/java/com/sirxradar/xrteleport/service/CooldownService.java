package com.sirxradar.xrteleport.service;

import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.util.Permissions;
import com.sirxradar.xrteleport.module.XrModule;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player, per-bucket wall-clock cooldowns. Bucket durations come from
 * config so operators can tune request, back and admin teleports separately.
 */
public final class CooldownService implements XrModule {

    private final Settings settings;
    private final Map<UUID, Map<String, Long>> cooldowns = new ConcurrentHashMap<>();
    private volatile boolean active;

    public CooldownService(final @NotNull Settings settings) {
        this.settings = settings;
    }

    @Override
    public @NotNull ModuleId id() {
        return ModuleId.COOLDOWN;
    }

    @Override
    public void enable() {
        this.active = true;
    }

    @Override
    public void disable() {
        this.active = false;
        this.cooldowns.clear();
    }

    public long remainingMillis(final @NotNull Player player, final @NotNull String bucket) {
        if (!this.active || player.hasPermission(Permissions.BYPASS_COOLDOWN)) {
            return 0L;
        }
        final Map<String, Long> buckets = this.cooldowns.get(player.getUniqueId());
        if (buckets == null) {
            return 0L;
        }
        final Long expiresAt = buckets.get(bucket);
        if (expiresAt == null) {
            return 0L;
        }
        final long remaining = expiresAt - System.currentTimeMillis();
        if (remaining <= 0L) {
            buckets.remove(bucket);
            return 0L;
        }
        return remaining;
    }

    public void apply(final @NotNull Player player, final @NotNull String bucket) {
        if (!this.active || player.hasPermission(Permissions.BYPASS_COOLDOWN)) {
            return;
        }
        final int seconds = this.settings.cooldowns().seconds(bucket);
        if (seconds <= 0) {
            return;
        }
        this.cooldowns
                .computeIfAbsent(player.getUniqueId(), ignored -> new ConcurrentHashMap<>())
                .put(bucket, System.currentTimeMillis() + seconds * 1000L);
    }

    public void clear(final @NotNull UUID uniqueId) {
        this.cooldowns.remove(uniqueId);
    }

    public int trackedPlayers() {
        return this.cooldowns.size();
    }
}
