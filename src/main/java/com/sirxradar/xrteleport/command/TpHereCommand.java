package com.sirxradar.xrteleport.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sirxradar.xrteleport.PluginServices;
import com.sirxradar.xrteleport.service.TeleportContext;
import com.sirxradar.xrteleport.service.TeleportKind;
import com.sirxradar.xrteleport.util.Permissions;
import com.sirxradar.xrteleport.util.Schedulers;
import com.sirxradar.xrteleport.util.Text;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class TpHereCommand implements XrCommand {

    private final PluginServices services;

    public TpHereCommand(final @NotNull PluginServices services) {
        this.services = services;
    }

    @Override
    public @NotNull LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("tphere")
                .requires(source -> source.getSender().hasPermission(Permissions.TP_HERE))
                .executes(context -> CommandSupport.usage(context, this.services, "usage.tphere"))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandSupport.ONLINE_PLAYERS)
                        .executes(context -> {
                            if (!(context.getSource().getSender() instanceof Player sender)) {
                                this.services.messages().send(context.getSource().getSender(), "error.player-only");
                                return 0;
                            }
                            final String name = CommandSupport.argument(context, "player");
                            final Player target = Bukkit.getPlayerExact(name);
                            if (target == null) {
                                this.services.messages().send(sender, "error.player-offline", Text.p("target", name));
                                return 0;
                            }
                            if (target.getUniqueId().equals(sender.getUniqueId())) {
                                this.services.messages().send(sender, "error.self");
                                return 0;
                            }

                            final long remaining = this.services.cooldowns().remainingMillis(sender, "tphere");
                            if (remaining > 0L) {
                                this.services.messages().send(sender, "teleport.cooldown",
                                        Text.p("seconds", (long) Math.ceil(remaining / 1000.0D)));
                                return 0;
                            }

                            // Read the sender's position on the sender's region, then
                            // hand the request to the target's region.
                            Schedulers.runFor(this.services.plugin(), sender, () -> {
                                final org.bukkit.Location destination = sender.getLocation().clone();
                                Schedulers.runFor(this.services.plugin(), target, () ->
                                        this.services.coordinator().request(target, destination,
                                                        TeleportContext.withoutCooldown(TeleportKind.TP_HERE, sender.getName()))
                                                .thenAccept(success -> {
                                                    if (!Boolean.TRUE.equals(success)) {
                                                        return;
                                                    }
                                                    this.services.cooldowns().apply(sender, "tphere");
                                                    this.services.messages().send(sender, "teleport.moved-other",
                                                            Text.p("target", target.getName()));
                                                }));
                            });
                            return Command.SINGLE_SUCCESS;
                        }))
                .build();
    }

    @Override
    public @NotNull String description() {
        return "Teleport a player to you";
    }
}
