package com.sirxradar.xrteleport.module;

import com.sirxradar.xrteleport.config.ModuleId;
import org.jetbrains.annotations.NotNull;

/**
 * A feature module with its own lifecycle. Disabled modules are never enabled
 * by the {@link ModuleManager} and their commands are not registered, which
 * keeps the command surface in sync with the configuration.
 */
public interface XrModule {

    @NotNull ModuleId id();

    void enable();

    default void disable() {
    }

    default void reload() {
    }
}
