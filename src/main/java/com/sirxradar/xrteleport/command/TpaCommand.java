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

import java.util.List;

public final class TpaCommand implements XrCommand {

    private final PluginServices services;
    private final TeleportRequest.RequestType type;
    private final String literal;

    public TpaCommand(final @NotNull PluginServices services, final boolean here) {
        this.services = services;
        this.type = here ? TeleportRequest.RequestType.TPA_HERE : TeleportRequest.RequestType.TPA;
        this.literal = here ? "tpahere" : "tpa";
    }

    @Override
    public @NotNull LiteralCommandNode<CommandSourceStack> node() {
        final String permission = this.type == TeleportRequest.RequestType.TPA_HERE
                ? Permissions.TPA_HERE
                : Permissions.TPA;
        final String usage = this.type == TeleportRequest.RequestType.TPA_HERE
                ? "usage.tpahere"
                : "usage.tpa";
        return Commands.literal(this.literal)
                .requires(source -> source.getSender().hasPermission(permission))
                .executes(context -> CommandSupport.usage(context, this.services, usage,
                        Text.p("seconds", this.services.settings().requests().expirySeconds())))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandSupport.ONLINE_PLAYERS)
                        .executes(context -> {
                            if (!(context.getSource().getSender() instanceof Player player)) {
                                this.services.messages().send(context.getSource().getSender(), "error.player-only");
                                return 0;
                            }
                            this.services.requests().request(player,
                                    CommandSupport.argument(context, "player"), this.type);
                            return Command.SINGLE_SUCCESS;
                        }))
                .build();
    }

    @Override
    public @NotNull String description() {
        return this.type == TeleportRequest.RequestType.TPA_HERE
                ? "Ask a player to teleport to you"
                : "Request a teleport to a player";
    }

    @Override
    public @NotNull List<String> aliases() {
        return List.of();
    }
}
