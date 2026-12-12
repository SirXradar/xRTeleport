package com.sirxradar.xrteleport.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sirxradar.xrteleport.PluginServices;
import com.sirxradar.xrteleport.data.BackPoint;
import com.sirxradar.xrteleport.service.TeleportContext;
import com.sirxradar.xrteleport.service.TeleportKind;
import com.sirxradar.xrteleport.util.Permissions;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class BackCommand implements XrCommand {

    private final PluginServices services;

    public BackCommand(final @NotNull PluginServices services) {
        this.services = services;
    }

    @Override
    public @NotNull LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("back")
                .requires(source -> source.getSender().hasPermission(Permissions.BACK))
                .executes(context -> {
                    if (!(context.getSource().getSender() instanceof Player player)) {
                        this.services.messages().send(context.getSource().getSender(), "error.player-only");
                        return 0;
                    }

                    final BackPoint point = this.services.back().take(player);
                    if (point == null) {
                        this.services.messages().send(player, "teleport.no-back");
                        return 0;
                    }
                    final Location destination = point.toLocation();
                    if (destination == null) {
                        this.services.messages().send(player, "teleport.back-world-missing");
                        if (this.services.settings().back().consumeOnUse()) {
                            this.services.back().restore(player, point);
                        }
                        return 0;
                    }

                    final boolean consumed = this.services.settings().back().consumeOnUse();
                    this.services.coordinator().request(player, destination,
                                    TeleportContext.of(TeleportKind.BACK, ""))
                            .thenAccept(success -> {
                                if (!Boolean.TRUE.equals(success) && consumed) {
                                    this.services.back().restore(player, point);
                                }
                            });
                    return Command.SINGLE_SUCCESS;
                })
                .build();
    }

    @Override
    public @NotNull String description() {
        return "Return to your previous location";
    }
}
