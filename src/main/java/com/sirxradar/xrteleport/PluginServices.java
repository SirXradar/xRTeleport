package com.sirxradar.xrteleport;

import com.sirxradar.xrteleport.command.CommandRegistrar;
import com.sirxradar.xrteleport.config.Messages;
import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.data.PlayerDataStore;
import com.sirxradar.xrteleport.listener.BackListener;
import com.sirxradar.xrteleport.listener.PlayerLifecycleListener;
import com.sirxradar.xrteleport.listener.WarmupListener;
import com.sirxradar.xrteleport.module.ModuleManager;
import com.sirxradar.xrteleport.service.BackService;
import com.sirxradar.xrteleport.service.CooldownService;
import com.sirxradar.xrteleport.service.DialogService;
import com.sirxradar.xrteleport.service.EconomyService;
import com.sirxradar.xrteleport.service.EffectsService;
import com.sirxradar.xrteleport.service.RequestService;
import com.sirxradar.xrteleport.service.SafetyService;
import com.sirxradar.xrteleport.service.TeleportCoordinator;
import com.sirxradar.xrteleport.service.TeleportService;
import com.sirxradar.xrteleport.service.WarmupService;
import com.sirxradar.xrteleport.integration.MetricsService;
import com.sirxradar.xrteleport.integration.PlaceholderService;
import com.sirxradar.xrteleport.util.Schedulers;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.TimeUnit;

/**
 * Composition root. Every service is created once here, wired explicitly and
 * kept free of static state or service locators.
 */
public final class PluginServices {

    private final xRTeleprt plugin;
    private final Settings settings;
    private final Messages messages;
    private final PlayerDataStore store;
    private final ModuleManager modules;

    private final EffectsService effects;
    private final SafetyService safety;
    private final EconomyService economy;
    private final CooldownService cooldowns;
    private final BackService back;
    private final WarmupService warmups;
    private final TeleportService teleports;
    private final TeleportCoordinator coordinator;
    private final RequestService requests;
    private final DialogService dialogs;
    private final PlaceholderService placeholders;
    private final MetricsService metrics;
    private final CommandRegistrar commands;

    private volatile ScheduledTask autosaveTask;

    public PluginServices(final @NotNull xRTeleprt plugin) {
        this.plugin = plugin;
        this.settings = new Settings(plugin);
        this.messages = new Messages(plugin, settings);
        this.store = new PlayerDataStore(plugin);
        this.modules = new ModuleManager(plugin, settings);

        this.effects = this.modules.register(new EffectsService(plugin, messages));
        this.safety = this.modules.register(new SafetyService(plugin, settings));
        this.economy = this.modules.register(new EconomyService(plugin, settings));
        this.cooldowns = this.modules.register(new CooldownService(settings));
        this.back = this.modules.register(new BackService(settings, store));
        this.warmups = this.modules.register(new WarmupService(plugin, settings, messages, effects));

        this.teleports = new TeleportService(plugin, settings, back, effects);
        this.coordinator = new TeleportCoordinator(plugin, settings, messages, cooldowns, economy,
                warmups, safety, teleports);

        this.requests = this.modules.register(new RequestService(plugin, settings, messages, store,
                cooldowns, coordinator, effects));
        this.dialogs = this.modules.register(new DialogService(plugin, settings, messages, requests));
        this.requests.dialogNotifier(this.dialogs);
        this.placeholders = this.modules.register(new PlaceholderService(plugin, requests, back,
                cooldowns, warmups, store));

        this.metrics = new MetricsService(plugin, settings, modules);
        this.commands = new CommandRegistrar(this);
    }

    public void enable() {
        this.plugin.getLogger().info("Platform: " + (Schedulers.folia()
                ? "Folia with regionised threading"
                : "Paper with a single main thread"));
        this.modules.enableAll();
        this.registerListeners();
        this.startAutosave();
        this.metrics.start();
    }

    /**
     * Reloads configuration and message files. Module toggles require a restart
     * because command registration is immutable after enable.
     *
     * @return elapsed milliseconds
     */
    public long reload() {
        final long started = System.nanoTime();
        this.plugin.reloadConfig();
        this.settings.reload();
        this.messages.reload();
        this.modules.reloadAll();
        this.startAutosave();
        return (System.nanoTime() - started) / 1_000_000L;
    }

    public void shutdown() {
        stopAutosave();
        this.metrics.shutdown();
        this.modules.disableAll();
        this.store.flush();
    }

    private void registerListeners() {
        final var manager = this.plugin.getServer().getPluginManager();
        manager.registerEvents(new PlayerLifecycleListener(this.plugin, this.settings,
                this.store, this.requests, this.warmups, this.cooldowns), this.plugin);
        if (this.modules.isActive(ModuleId.BACK)) {
            manager.registerEvents(new BackListener(this.settings, this.messages, this.back), this.plugin);
        }
        if (this.modules.isActive(ModuleId.WARMUP)) {
            manager.registerEvents(new WarmupListener(this.settings, this.warmups), this.plugin);
        }
    }

    private void startAutosave() {
        stopAutosave();
        final long interval = this.settings.storage().saveIntervalSeconds();
        this.autosaveTask = Bukkit.getAsyncScheduler().runAtFixedRate(this.plugin,
                task -> this.store.saveAllAsync(), interval, interval, TimeUnit.SECONDS);
    }

    private void stopAutosave() {
        final ScheduledTask task = this.autosaveTask;
        if (task != null) {
            task.cancel();
            this.autosaveTask = null;
        }
    }

    public @NotNull xRTeleprt plugin() {
        return this.plugin;
    }

    public @NotNull Settings settings() {
        return this.settings;
    }

    public @NotNull Messages messages() {
        return this.messages;
    }

    public @NotNull PlayerDataStore store() {
        return this.store;
    }

    public @NotNull ModuleManager modules() {
        return this.modules;
    }

    public @NotNull EffectsService effects() {
        return this.effects;
    }

    public @NotNull SafetyService safety() {
        return this.safety;
    }

    public @NotNull EconomyService economy() {
        return this.economy;
    }

    public @NotNull CooldownService cooldowns() {
        return this.cooldowns;
    }

    public @NotNull BackService back() {
        return this.back;
    }

    public @NotNull WarmupService warmups() {
        return this.warmups;
    }

    public @NotNull TeleportService teleports() {
        return this.teleports;
    }

    public @NotNull TeleportCoordinator coordinator() {
        return this.coordinator;
    }

    public @NotNull RequestService requests() {
        return this.requests;
    }

    public @NotNull DialogService dialogs() {
        return this.dialogs;
    }

    public @NotNull PlaceholderService placeholders() {
        return this.placeholders;
    }

    public @NotNull CommandRegistrar commands() {
        return this.commands;
    }
}
