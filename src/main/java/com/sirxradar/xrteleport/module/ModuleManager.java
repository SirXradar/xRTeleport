package com.sirxradar.xrteleport.module;

import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.xRTeleprt;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Owns module registration and lifecycle. The active set is computed once at
 * startup; changing module toggles at runtime is intentionally not supported,
 * as it would require rebuilding the Brigadier tree.
 */
public final class ModuleManager {

    private final xRTeleprt plugin;
    private final Settings settings;
    private final Map<ModuleId, XrModule> registered = new EnumMap<>(ModuleId.class);
    private final Set<ModuleId> active = EnumSet.noneOf(ModuleId.class);

    public ModuleManager(final @NotNull xRTeleprt plugin, final @NotNull Settings settings) {
        this.plugin = plugin;
        this.settings = settings;
    }

    public <T extends XrModule> @NotNull T register(final @NotNull T module) {
        final XrModule previous = this.registered.put(module.id(), module);
        if (previous != null) {
            throw new IllegalStateException("Duplicate module id: " + module.id());
        }
        return module;
    }

    public void enableAll() {
        for (final XrModule module : this.registered.values()) {
            if (!this.settings.moduleEnabled(module.id())) {
                this.plugin.getLogger().info("Module '" + module.id().key() + "' is disabled.");
                continue;
            }
            try {
                module.enable();
                this.active.add(module.id());
            } catch (final RuntimeException exception) {
                this.plugin.getLogger().severe("Failed to enable module '" + module.id().key() + "'.");
                exception.printStackTrace();
            }
        }
    }

    public void reloadAll() {
        for (final ModuleId id : this.active) {
            final XrModule module = this.registered.get(id);
            if (module == null) {
                continue;
            }
            try {
                module.reload();
            } catch (final RuntimeException exception) {
                this.plugin.getLogger().severe("Failed to reload module '" + id.key() + "'.");
                exception.printStackTrace();
            }
        }
    }

    public void disableAll() {
        final List<XrModule> modules = new ArrayList<>(this.registered.values());
        for (int index = modules.size() - 1; index >= 0; index--) {
            final XrModule module = modules.get(index);
            if (!this.active.contains(module.id())) {
                continue;
            }
            try {
                module.disable();
            } catch (final RuntimeException exception) {
                this.plugin.getLogger().severe("Failed to disable module '" + module.id().key() + "'.");
                exception.printStackTrace();
            }
        }
        this.active.clear();
    }

    public boolean isActive(final @NotNull ModuleId id) {
        return this.active.contains(id);
    }

    public @NotNull List<String> activeNames() {
        return this.active.stream().map(id -> id.key()).sorted().toList();
    }
}
