package com.sirxradar.xrteleport.config;

import com.sirxradar.xrteleport.xRTeleprt;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Typed, immutable snapshot of config.yml.
 *
 * <p>Each section is replaced atomically on {@link #reload()}, so asynchronous
 * readers always observe a consistent value without holding locks. Services keep
 * a single {@code Settings} reference for their entire lifetime.</p>
 */
public final class Settings {

    /** bStats plugin id of xRTeleport: https://bstats.org/plugin/bukkit/xRTeleport */
    public static final int DEFAULT_BSTATS_ID = 36017;

    private final xRTeleprt plugin;

    private volatile General general = new General(false);
    private volatile Requests requests = Requests.defaults();
    private volatile Warmup warmup = Warmup.defaults();
    private volatile Cooldowns cooldowns = new Cooldowns(15, 30, 10, 5);
    private volatile Safety safety = new Safety(true, 6, false);
    private volatile Economy economy = Economy.defaults();
    private volatile Back back = new Back(5, true, false, true, true);
    private volatile Storage storage = new Storage(300, 300);
    private volatile Dialogs dialogs = new Dialogs(true, true);
    private volatile Metrics metrics = new Metrics(true, DEFAULT_BSTATS_ID);
    private volatile Set<String> blockedWorlds = Collections.emptySet();

    public Settings(final @NotNull xRTeleprt plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        final var config = this.plugin.getConfig();

        this.general = new General(config.getBoolean("general.debug", false));

        final NotificationMode notification = NotificationMode.parse(
                config.getString("requests.notification", "CHAT"));
        final Set<String> worlds = new HashSet<>();
        for (final String world : config.getStringList("teleport.blocked-worlds")) {
            worlds.add(world.toLowerCase(Locale.ROOT));
        }
        this.blockedWorlds = Collections.unmodifiableSet(worlds);
        this.requests = new Requests(
                Math.max(5, config.getInt("requests.expiry-seconds", 60)),
                Math.max(30, config.getInt("requests.offline-expiry-seconds", 900)),
                Math.max(1, config.getInt("requests.max-pending-outgoing", 5)),
                Math.max(1, config.getInt("requests.max-pending-incoming", 10)),
                notification,
                config.getBoolean("requests.cross-world", true),
                this.blockedWorlds
        );

        this.warmup = new Warmup(
                Math.max(0, config.getInt("teleport.warmup.seconds", 5)),
                config.getBoolean("teleport.warmup.cancel-on-move", true),
                Math.max(0.0D, config.getDouble("teleport.warmup.move-tolerance", 0.35D)),
                config.getBoolean("teleport.warmup.cancel-on-damage", true),
                config.getBoolean("teleport.warmup.bossbar.enabled", true),
                enumValue(BossBar.Color.class, config.getString("teleport.warmup.bossbar.color"), BossBar.Color.PURPLE),
                enumValue(BossBar.Overlay.class, config.getString("teleport.warmup.bossbar.overlay"), BossBar.Overlay.PROGRESS)
        );

        this.cooldowns = new Cooldowns(
                config.getInt("teleport.cooldowns.request", 15),
                config.getInt("teleport.cooldowns.back", 30),
                config.getInt("teleport.cooldowns.tphere", 10),
                config.getInt("teleport.cooldowns.tp", 5)
        );

        this.safety = new Safety(
                config.getBoolean("teleport.safety.enabled", true),
                Math.clamp(config.getInt("teleport.safety.radius", 6), 1, 16),
                config.getBoolean("teleport.safety.allow-unsafe-fallback", false)
        );

        final Map<String, Double> costs = new LinkedHashMap<>();
        final ConfigurationSection costSection = config.getConfigurationSection("teleport.economy.costs");
        if (costSection != null) {
            for (final String key : costSection.getKeys(false)) {
                costs.put(key.toLowerCase(Locale.ROOT), Math.max(0.0D, costSection.getDouble(key)));
            }
        }
        this.economy = new Economy(Collections.unmodifiableMap(costs));

        this.back = new Back(
                Math.clamp(config.getInt("teleport.back.max-history", 5), 1, 32),
                config.getBoolean("teleport.back.record-on-back", true),
                config.getBoolean("teleport.back.consume-on-use", false),
                config.getBoolean("teleport.back.record-deaths", true),
                config.getBoolean("teleport.back.death-message", true)
        );

        this.storage = new Storage(
                Math.max(30, config.getInt("storage.save-interval-seconds", 300)),
                Math.max(30, config.getInt("storage.evict-after-seconds", 300))
        );

        this.dialogs = new Dialogs(
                config.getBoolean("dialogs.incoming-request", true),
                config.getBoolean("dialogs.request-picker", true)
        );

        this.metrics = new Metrics(
                config.getBoolean("integrations.bstats.enabled", true),
                Math.max(0,                 config.getInt("integrations.bstats.plugin-id", DEFAULT_BSTATS_ID))
        );
    }

    public boolean moduleEnabled(final @NotNull ModuleId module) {
        return this.plugin.getConfig().getBoolean(module.configPath(), true);
    }

    public General general() {
        return this.general;
    }

    public Requests requests() {
        return this.requests;
    }

    public Warmup warmup() {
        return this.warmup;
    }

    public Cooldowns cooldowns() {
        return this.cooldowns;
    }

    public Safety safety() {
        return this.safety;
    }

    public Economy economy() {
        return this.economy;
    }

    public Back back() {
        return this.back;
    }

    public Storage storage() {
        return this.storage;
    }

    public Dialogs dialogs() {
        return this.dialogs;
    }

    public Metrics metrics() {
        return this.metrics;
    }

    private static <E extends Enum<E>> E enumValue(
            final @NotNull Class<E> type,
            final @Nullable String raw,
            final @NotNull E fallback
    ) {
        if (raw == null) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException ignored) {
            return fallback;
        }
    }

    public record General(boolean debug) {
    }

    public record Requests(
            int expirySeconds,
            int offlineExpirySeconds,
            int maxPendingOutgoing,
            int maxPendingIncoming,
            NotificationMode notification,
            boolean crossWorld,
            Set<String> blockedWorlds
    ) {
        private static Requests defaults() {
            return new Requests(60, 900, 5, 10, NotificationMode.CHAT, true, Collections.emptySet());
        }

        public boolean isBlockedWorld(final @Nullable String worldName) {
            return worldName != null && this.blockedWorlds.contains(worldName.toLowerCase(Locale.ROOT));
        }
    }

    public enum NotificationMode {
        CHAT,
        DIALOG,
        BOTH,
        NONE;

        public boolean usesChat() {
            return this == CHAT || this == BOTH;
        }

        public boolean usesDialog() {
            return this == DIALOG || this == BOTH;
        }

        static NotificationMode parse(final @Nullable String raw) {
            if (raw == null) {
                return CHAT;
            }
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (final IllegalArgumentException ignored) {
                return CHAT;
            }
        }
    }

    public record Warmup(
            int seconds,
            boolean cancelOnMove,
            double moveTolerance,
            boolean cancelOnDamage,
            boolean bossbar,
            BossBar.Color bossbarColor,
            BossBar.Overlay bossbarOverlay
    ) {
        private static Warmup defaults() {
            return new Warmup(5, true, 0.35D, true, true,
                    BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
        }
    }

    public record Cooldowns(int request, int back, int tphere, int tp) {
        public int seconds(final @NotNull String key) {
            return switch (key) {
                case "request" -> this.request;
                case "back" -> this.back;
                case "tphere" -> this.tphere;
                case "tp" -> this.tp;
                default -> 0;
            };
        }
    }

    public record Safety(boolean enabled, int radius, boolean allowUnsafeFallback) {
    }

    public record Economy(Map<String, Double> costs) {
        private static Economy defaults() {
            return new Economy(Map.of());
        }

        public double cost(final @NotNull String kind) {
            return this.costs.getOrDefault(kind, 0.0D);
        }
    }

    public record Back(int maxHistory, boolean recordOnBack, boolean consumeOnUse, boolean recordDeaths, boolean deathMessage) {
    }

    public record Storage(int saveIntervalSeconds, int evictAfterSeconds) {
    }

    public record Dialogs(boolean incomingRequest, boolean requestPicker) {
    }

    /**
     * Anonymous usage statistics.
     *
     * @param pluginId the numeric plugin id from https://bstats.org, or 0 when
     *                 the plugin has not been registered there yet
     */
    public record Metrics(boolean enabled, int pluginId) {
    }
}
