package com.sirxradar.xrteleport;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/**
 * xRTeleport — a modular teleportation suite for Paper.
 *
 * <p>All behaviour lives in {@link PluginServices}; this class only owns the
 * plugin lifecycle and command registration.</p>
 */
public final class xRTeleprt extends JavaPlugin {

    private PluginServices services;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.services = new PluginServices(this);
        this.services.enable();

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                event -> this.services.commands().register(event.registrar()));

        getLogger().info("xRTeleport v" + getPluginMeta().getVersion() + " enabled with modules: "
                + String.join(", ", this.services.modules().activeNames()));
    }

    @Override
    public void onDisable() {
        if (this.services != null) {
            this.services.shutdown();
            this.services = null;
        }
    }

    public @NotNull PluginServices services() {
        return this.services;
    }
}
