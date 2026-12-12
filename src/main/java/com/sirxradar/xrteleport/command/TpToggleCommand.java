package com.sirxradar.xrteleport.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sirxradar.xrteleport.PluginServices;
import com.sirxradar.xrteleport.util.Permissions;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class TpToggleCommand implements XrCommand {

    private final PluginServices services;

    public TpToggleCommand(final @NotNull PluginServices services) {
        this.services = services;
    }

    @Override
    public @NotNull LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("tptoggle")
                .requires(source -> source.getSender().hasPermission(Permissions.TP_TOGGLE))
                .executes(context -> {
                    if (!(context.getSource().getSender() instanceof Player player)) {
                        this.services.messages().send(context.getSource().getSender(), "error.player-only");
                        return 0;
                    }
                    this.services.requests().toggleRequests(player);
                    return Command.SINGLE_SUCCESS;
                })
                .build();
    }

    @Override
    public @NotNull String description() {
        return "Toggle incoming teleport requests";
    }
}
