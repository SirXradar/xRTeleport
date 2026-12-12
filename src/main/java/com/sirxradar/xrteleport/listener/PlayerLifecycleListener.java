package com.sirxradar.xrteleport.listener;

import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.data.PlayerDataStore;
import com.sirxradar.xrteleport.service.CooldownService;
import com.sirxradar.xrteleport.service.RequestService;
import com.sirxradar.xrteleport.service.WarmupService;
import com.sirxradar.xrteleport.xRTeleprt;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Owns the player cache lifecycle and cleans up per-player runtime state.
 */
public final class PlayerLifecycleListener implements Listener {

    private final xRTeleprt plugin;
    private final Settings settings;
    private final PlayerDataStore store;
    private final RequestService requests;
    private final WarmupService warmups;
    private final CooldownService cooldowns;

    public PlayerLifecycleListener(
            final @NotNull xRTeleprt plugin,
            final @NotNull Settings settings,
            final @NotNull PlayerDataStore store,
            final @NotNull RequestService requests,
            final @NotNull WarmupService warmups,
            final @NotNull CooldownService cooldowns
    ) {
        this.plugin = plugin;
        this.settings = settings;
        this.store = store;
        this.requests = requests;
        this.warmups = warmups;
        this.cooldowns = cooldowns;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreLogin(final @NotNull AsyncPlayerPreLoginEvent event) {
        try {
            this.store.preload(event.getUniqueId());
        } catch (final RuntimeException exception) {
            this.plugin.getLogger().log(Level.SEVERE,
                    "Could not load player data for " + event.getUniqueId(), exception);
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                    Component.text("Your teleport data could not be loaded. Please rejoin."));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(final @NotNull PlayerJoinEvent event) {
        this.requests.deliverPending(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(final @NotNull PlayerQuitEvent event) {
        final UUID uniqueId = event.getPlayer().getUniqueId();
        this.warmups.cancelSilently(event.getPlayer());
        this.cooldowns.clear(uniqueId);
        this.requests.handleQuit(event.getPlayer());

        this.store.saveAsync(this.store.data(uniqueId)).thenRun(() -> {
            final long delay = this.settings.storage().evictAfterSeconds();
            Bukkit.getAsyncScheduler().runDelayed(this.plugin, task ->
                    Bukkit.getGlobalRegionScheduler().execute(this.plugin, () -> {
                        if (Bukkit.getPlayer(uniqueId) == null) {
                            this.store.discard(uniqueId);
                        }
                    }), delay, TimeUnit.SECONDS);
        });
    }
}
