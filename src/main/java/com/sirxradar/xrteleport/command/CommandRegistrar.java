package com.sirxradar.xrteleport.command;

import com.sirxradar.xrteleport.PluginServices;
import com.sirxradar.xrteleport.config.ModuleId;
import io.papermc.paper.command.brigadier.Commands;
import org.jetbrains.annotations.NotNull;

/**
 * Builds and registers the complete command tree.
 *
 * <p>Feature commands are only registered when their module is active. The
 * lifecycle registrar re-runs this on server reload, so permissions and
 * commands stay consistent.</p>
 */
public final class CommandRegistrar {

    private final PluginServices services;

    public CommandRegistrar(final @NotNull PluginServices services) {
        this.services = services;
    }

    public void register(final @NotNull Commands registrar) {
        if (this.services.modules().isActive(ModuleId.REQUESTS)) {
            this.register(registrar, new TpaCommand(this.services, false));
            this.register(registrar, new TpaCommand(this.services, true));
            this.register(registrar, new TpAcceptCommand(this.services));
            this.register(registrar, new TpDenyCommand(this.services));
            this.register(registrar, new TpToggleCommand(this.services));
            this.register(registrar, new TpOfflineCommand(this.services));
            this.register(registrar, new TpCancelCommand(this.services));
        }
        if (this.services.modules().isActive(ModuleId.BACK)) {
            this.register(registrar, new BackCommand(this.services));
        }

        this.register(registrar, new TpHereCommand(this.services));
        this.register(registrar, new TpCommand(this.services));
        this.register(registrar, new XrtpCommand(this.services));
    }

    private void register(final @NotNull Commands registrar, final @NotNull XrCommand command) {
        registrar.register(command.node(), command.description(), command.aliases());
    }
}
