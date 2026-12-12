package com.sirxradar.xrteleport.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sirxradar.xrteleport.PluginServices;
import com.sirxradar.xrteleport.util.Permissions;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class TpCancelCommand implements XrCommand {

    private final PluginServices services;

    public TpCancelCommand(final @NotNull PluginServices services) {
        this.services = services;
    }

    @Override
    public @NotNull LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("tpacancel")
                .requires(source -> source.getSender().hasPermission(Permissions.TP_CANCEL))
                .executes(context -> cancel(context, null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandSupport.ONLINE_PLAYERS)
                        .executes(context -> cancel(context, CommandSupport.argument(context, "player"))))
                .build();
    }

    private int cancel(final @NotNull com.mojang.brigadier.context.CommandContext<CommandSourceStack> context,
                       final @Nullable String targetName) {
        if (!(context.getSource().getSender() instanceof Player player)) {
            this.services.messages().send(context.getSource().getSender(), "error.player-only");
            return 0;
        }
        this.services.requests().cancelOutgoing(player, targetName);
        return Command.SINGLE_SUCCESS;
    }

    @Override
    public @NotNull String description() {
        return "Cancel teleport requests you have sent";
    }

    @Override
    public @NotNull List<String> aliases() {
        return List.of("tpac");
    }
}
