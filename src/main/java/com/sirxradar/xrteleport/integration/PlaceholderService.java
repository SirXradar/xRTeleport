package com.sirxradar.xrteleport.integration;

import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.data.PlayerData;
import com.sirxradar.xrteleport.data.PlayerDataStore;
import com.sirxradar.xrteleport.module.XrModule;
import com.sirxradar.xrteleport.service.BackService;
import com.sirxradar.xrteleport.service.CooldownService;
import com.sirxradar.xrteleport.service.RequestService;
import com.sirxradar.xrteleport.service.WarmupService;
import com.sirxradar.xrteleport.xRTeleprt;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Registers the PlaceholderAPI expansion lazily, only when the plugin is
 * present. The expansion reads live service state, so values update without
 * any cache invalidation.
 */
public final class PlaceholderService implements XrModule {

    private final xRTeleprt plugin;
    private final RequestService requests;
    private final BackService back;
    private final CooldownService cooldowns;
    private final WarmupService warmups;
    private final PlayerDataStore store;

    private @Nullable XrTeleportExpansion expansion;

    public PlaceholderService(
            final @NotNull xRTeleprt plugin,
            final @NotNull RequestService requests,
            final @NotNull BackService back,
            final @NotNull CooldownService cooldowns,
            final @NotNull WarmupService warmups,
            final @NotNull PlayerDataStore store
    ) {
        this.plugin = plugin;
        this.requests = requests;
        this.back = back;
        this.cooldowns = cooldowns;
        this.warmups = warmups;
        this.store = store;
    }

    @Override
    public @NotNull ModuleId id() {
        return ModuleId.PLACEHOLDERS;
    }

    @Override
    public void enable() {
        if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            this.plugin.getLogger().info("PlaceholderAPI is not installed; placeholders are inactive.");
            return;
        }
        this.expansion = new XrTeleportExpansion(this.plugin, this.requests, this.back,
                this.cooldowns, this.warmups, this.store);
        this.expansion.register();
    }

    @Override
    public void disable() {
        if (this.expansion != null) {
            this.expansion.unregister();
            this.expansion = null;
        }
    }

    static @Nullable String resolve(
            final @NotNull String params,
            final @NotNull OfflinePlayer offlinePlayer,
            final @NotNull RequestService requests,
            final @NotNull BackService back,
            final @NotNull CooldownService cooldowns,
            final @NotNull WarmupService warmups,
            final @NotNull PlayerDataStore store,
            final @NotNull String version
    ) {
        final PlayerData cached = store.cached(offlinePlayer.getUniqueId());
        final PlayerData data = cached == null ? new PlayerData(offlinePlayer.getUniqueId()) : cached;
        final Player player = offlinePlayer.getPlayer();
        return switch (params.toLowerCase(Locale.ROOT)) {
            case "version" -> version;
            case "requests", "requests_received" -> player == null
                    ? "0"
                    : Integer.toString(requests.pendingFor(player).size());
            case "back", "back_count" -> Integer.toString(back.historySize(offlinePlayer.getUniqueId()));
            case "back_available" -> back.historySize(offlinePlayer.getUniqueId()) > 0 ? "true" : "false";
            case "toggle" -> data.requestsEnabled() ? "enabled" : "disabled";
            case "toggle_raw" -> Boolean.toString(data.requestsEnabled());
            case "offline" -> data.acceptsOfflineRequests() ? "enabled" : "disabled";
            case "offline_raw" -> Boolean.toString(data.acceptsOfflineRequests());
            case "dialogs_raw" -> Boolean.toString(data.dialogNotifications());
            case "warming" -> player != null && warmups.isWarming(player) ? "true" : "false";
            case "cooldown_request" -> cooldown(player, "request", cooldowns);
            case "cooldown_back" -> cooldown(player, "back", cooldowns);
            case "cooldown_tp" -> cooldown(player, "tp", cooldowns);
            default -> null;
        };
    }

    private static @NotNull String cooldown(
            final @Nullable Player player,
            final @NotNull String bucket,
            final @NotNull CooldownService cooldowns
    ) {
        if (player == null) {
            return "0";
        }
        return Long.toString((long) Math.ceil(cooldowns.remainingMillis(player, bucket) / 1000.0D));
    }

    private static final class XrTeleportExpansion extends me.clip.placeholderapi.expansion.PlaceholderExpansion {

        private final xRTeleprt plugin;
        private final RequestService requests;
        private final BackService back;
        private final CooldownService cooldowns;
        private final WarmupService warmups;
        private final PlayerDataStore store;

        private XrTeleportExpansion(
                final xRTeleprt plugin,
                final RequestService requests,
                final BackService back,
                final CooldownService cooldowns,
                final WarmupService warmups,
                final PlayerDataStore store
        ) {
            this.plugin = plugin;
            this.requests = requests;
            this.back = back;
            this.cooldowns = cooldowns;
            this.warmups = warmups;
            this.store = store;
        }

        @Override
        public @NotNull String getIdentifier() {
            return "xrteleport";
        }

        @Override
        public @NotNull String getAuthor() {
            return "SirXradar";
        }

        @Override
        public @NotNull String getVersion() {
            return this.plugin.getPluginMeta().getVersion();
        }

        @Override
        public boolean persist() {
            return true;
        }

        @Override
        public @Nullable String onRequest(final @NotNull OfflinePlayer player, final @NotNull String params) {
            return resolve(params, player, this.requests, this.back, this.cooldowns,
                    this.warmups, this.store, this.plugin.getPluginMeta().getVersion());
        }
    }
}
