package com.sirxradar.xrteleport.service;

import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.data.BackPoint;
import com.sirxradar.xrteleport.data.PlayerData;
import com.sirxradar.xrteleport.data.PlayerDataStore;
import com.sirxradar.xrteleport.module.XrModule;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Maintains each player's bounded back history. The service owns only the
 * history, never the teleport itself, which keeps it reusable by death events,
 * regular teleports and admin tooling.
 */
public final class BackService implements XrModule {

    private final Settings settings;
    private final PlayerDataStore store;
    private volatile boolean active;

    public BackService(final @NotNull Settings settings, final @NotNull PlayerDataStore store) {
        this.settings = settings;
        this.store = store;
    }

    @Override
    public @NotNull ModuleId id() {
        return ModuleId.BACK;
    }

    @Override
    public void enable() {
        this.active = true;
    }

    @Override
    public void disable() {
        this.active = false;
    }

    /**
     * Adds a location to the top of the player's history.
     */
    public void record(final @NotNull Player player, final @NotNull Location location) {
        if (!this.active) {
            return;
        }
        final PlayerData data = this.store.data(player.getUniqueId());
        data.pushBack(BackPoint.of(location), this.settings.back().maxHistory());
        this.store.saveAsync(data);
    }

    /**
     * Returns the next /back target. Depending on configuration the point is
     * consumed immediately, which also lets failed teleports restore it.
     */
    public @Nullable BackPoint take(final @NotNull Player player) {
        if (!this.active) {
            return null;
        }
        final PlayerData data = this.store.data(player.getUniqueId());
        if (this.settings.back().consumeOnUse()) {
            final BackPoint point = data.pollBack();
            if (point != null) {
                this.store.saveAsync(data);
            }
            return point;
        }
        return data.peekBack();
    }

    public void restore(final @NotNull Player player, final @NotNull BackPoint point) {
        if (!this.active) {
            return;
        }
        final PlayerData data = this.store.data(player.getUniqueId());
        data.restoreBack(point);
        data.trimBack(this.settings.back().maxHistory());
        this.store.saveAsync(data);
    }

    public int historySize(final @NotNull UUID uniqueId) {
        final PlayerData data = this.store.cached(uniqueId);
        return data == null ? 0 : data.backCount();
    }

    public void clear(final @NotNull UUID uniqueId) {
        final PlayerData data = this.store.data(uniqueId);
        data.clearBack();
        this.store.saveAsync(data);
    }
}
