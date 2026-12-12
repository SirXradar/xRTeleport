package com.sirxradar.xrteleport.integration;

import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.module.ModuleManager;
import com.sirxradar.xrteleport.xRTeleprt;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.AdvancedPie;
import org.bstats.charts.SimplePie;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Anonymous usage statistics through bStats.
 *
 * <p>Server owners can turn this off with {@code integrations.bstats.enabled} in
 * config.yml or with the global {@code plugins/bStats/config.yml}. The plugin is
 * skipped when no bStats plugin id is configured, so a fork never sends data to
 * another project's page.</p>
 */
public final class MetricsService {

    private static final String CHART_NOTIFICATION = "notification_mode";
    private static final String CHART_MODULES = "enabled_modules";
    private static final String CHART_WARMUP = "warmup_seconds";

    private final xRTeleprt plugin;
    private final Settings settings;
    private final ModuleManager modules;

    private @Nullable Metrics metrics;

    public MetricsService(
            final @NotNull xRTeleprt plugin,
            final @NotNull Settings settings,
            final @NotNull ModuleManager modules
    ) {
        this.plugin = plugin;
        this.settings = settings;
        this.modules = modules;
    }

    public void start() {
        final Settings.Metrics configuration = this.settings.metrics();
        if (!configuration.enabled()) {
            this.plugin.getLogger().info("bStats is disabled in config.yml.");
            return;
        }
        if (configuration.pluginId() <= 0) {
            this.plugin.getLogger().info("bStats is enabled but integrations.bstats.plugin-id is 0. "
                    + "Register the plugin at https://bstats.org to get an id.");
            return;
        }

        this.metrics = new Metrics(this.plugin, configuration.pluginId());
        this.metrics.addCustomChart(new AdvancedPie(CHART_MODULES, this::activeModules));
        this.metrics.addCustomChart(new SimplePie(CHART_NOTIFICATION,
                () -> this.settings.requests().notification().name().toLowerCase(java.util.Locale.ROOT)));
        this.metrics.addCustomChart(new SimplePie(CHART_WARMUP, this::warmupBucket));
        this.plugin.getLogger().info("bStats enabled with plugin id " + configuration.pluginId() + ".");
    }

    public void shutdown() {
        final Metrics current = this.metrics;
        if (current != null) {
            current.shutdown();
            this.metrics = null;
        }
    }

    private @NotNull Map<String, Integer> activeModules() {
        final Map<String, Integer> values = new LinkedHashMap<>();
        for (final ModuleId module : ModuleId.values()) {
            if (this.modules.isActive(module)) {
                values.put(module.name().toLowerCase(java.util.Locale.ROOT), 1);
            }
        }
        return values;
    }

    private @NotNull String warmupBucket() {
        final int seconds = this.settings.warmup().seconds();
        if (seconds <= 0) {
            return "disabled";
        }
        if (seconds <= 3) {
            return "1-3s";
        }
        if (seconds <= 6) {
            return "4-6s";
        }
        return "7s+";
    }
}
