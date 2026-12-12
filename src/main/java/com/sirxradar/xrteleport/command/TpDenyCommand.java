package com.sirxradar.xrteleport.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sirxradar.xrteleport.PluginServices;
import com.sirxradar.xrteleport.service.TeleportRequest;
import com.sirxradar.xrteleport.util.Permissions;
import com.sirxradar.xrteleport.util.Text;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class TpDenyCommand implements XrCommand {

    private final PluginServices services;

    public TpDenyCommand(final @NotNull PluginServices services) {
        this.services = services;
    }

    @Override
    public @NotNull LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("tpadeny")
                .requires(source -> source.getSender().hasPermission(Permissions.TP_DENY))
                .executes(context -> deny(context, null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandSupport.ONLINE_PLAYERS)
                        .executes(context -> deny(context, CommandSupport.argument(context, "player"))))
                .build();
    }

    private int deny(final @NotNull CommandContext<CommandSourceStack> context, final @Nullable String senderName) {
        if (!(context.getSource().getSender() instanceof Player player)) {
            this.services.messages().send(context.getSource().getSender(), "error.player-only");
            return 0;
        }
        final TeleportRequest request;
        if (senderName != null) {
            request = this.services.requests().find(player, senderName);
            if (request == null) {
                this.services.messages().send(player, "request.deny-not-found", Text.p("target", senderName));
                return 0;
            }
        } else {
            request = this.services.requests().latest(player);
            if (request == null) {
                this.services.messages().send(player, "error.no-requests");
                return 0;
            }
        }
        this.services.requests().deny(player, request);
        return Command.SINGLE_SUCCESS;
    }

    @Override
    public @NotNull String description() {
        return "Deny a pending teleport request";
    }

    @Override
    public @NotNull List<String> aliases() {
        return List.of("tpno");
    }
}
