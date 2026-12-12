package com.sirxradar.xrteleport.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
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

public final class TpAcceptCommand implements XrCommand {

    private final PluginServices services;

    public TpAcceptCommand(final @NotNull PluginServices services) {
        this.services = services;
    }

    @Override
    public @NotNull LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("tpaccept")
                .requires(source -> source.getSender().hasPermission(Permissions.TP_ACCEPT))
                .executes(context -> accept(context, null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandSupport.ONLINE_PLAYERS)
                        .executes(context -> accept(context, CommandSupport.argument(context, "player"))))
                .build();
    }

    private int accept(final @NotNull com.mojang.brigadier.context.CommandContext<CommandSourceStack> context,
                       final @Nullable String senderName) {
        if (!(context.getSource().getSender() instanceof Player player)) {
            this.services.messages().send(context.getSource().getSender(), "error.player-only");
            return 0;
        }

        if (senderName != null) {
            final TeleportRequest request = this.services.requests().find(player, senderName);
            if (request == null) {
                this.services.messages().send(player, "request.accept-not-found", Text.p("target", senderName));
                return 0;
            }
            this.services.requests().accept(player, request);
            return Command.SINGLE_SUCCESS;
        }

        final List<TeleportRequest> pending = this.services.requests().pendingFor(player);
        if (pending.isEmpty()) {
            this.services.messages().send(player, "error.no-requests");
            return 0;
        }
        if (pending.size() > 1
                && this.services.settings().dialogs().requestPicker()
                && this.services.dialogs().showPicker(player, pending)) {
            return Command.SINGLE_SUCCESS;
        }

        final TeleportRequest latest = pending.get(pending.size() - 1);
        this.services.requests().accept(player, latest);
        return Command.SINGLE_SUCCESS;
    }

    @Override
    public @NotNull String description() {
        return "Accept a pending teleport request";
    }

    @Override
    public @NotNull List<String> aliases() {
        return List.of("tpyes");
    }
}
