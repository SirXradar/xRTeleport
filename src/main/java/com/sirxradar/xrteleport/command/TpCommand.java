package com.sirxradar.xrteleport.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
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
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class TpCommand implements XrCommand {

    private final PluginServices services;

    public TpCommand(final @NotNull PluginServices services) {
        this.services = services;
    }

    @Override
    public @NotNull LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("tp")
                .requires(source -> source.getSender().hasPermission(Permissions.TP))
                .executes(context -> CommandSupport.usage(context, this.services, "usage.tp"))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandSupport.ONLINE_PLAYERS)
                        .executes(this::teleportSelf)
                        .then(Commands.argument("target", StringArgumentType.word())
                                .suggests(CommandSupport.ONLINE_PLAYERS)
                                .executes(this::teleportOther)))
                .build();
    }

    private int teleportSelf(final @NotNull CommandContext<CommandSourceStack> context) {
        if (!(context.getSource().getSender() instanceof Player sender)) {
            this.services.messages().send(context.getSource().getSender(), "error.player-only");
            return 0;
        }
        final String name = CommandSupport.argument(context, "player");
        final Player destination = Bukkit.getPlayerExact(name);
        if (destination == null) {
            this.services.messages().send(sender, "error.player-offline", Text.p("target", name));
            return 0;
        }
        if (destination.getUniqueId().equals(sender.getUniqueId())) {
            this.services.messages().send(sender, "error.self");
            return 0;
        }
        Schedulers.runFor(this.services.plugin(), destination, () -> this.services.coordinator().request(
                sender, destination.getLocation().clone(),
                TeleportContext.of(TeleportKind.TP, destination.getName())));
        return Command.SINGLE_SUCCESS;
    }

    private int teleportOther(final @NotNull CommandContext<CommandSourceStack> context) {
        final CommandSender sender = context.getSource().getSender();
        if (!sender.hasPermission(Permissions.TP_OTHERS)) {
            this.services.messages().send(sender, "error.no-permission");
            return 0;
        }

        final String first = CommandSupport.argument(context, "player");
        final String second = CommandSupport.argument(context, "target");
        final Player actor = Bukkit.getPlayerExact(first);
        if (actor == null) {
            this.services.messages().send(sender, "error.player-offline", Text.p("target", first));
            return 0;
        }
        final Player destination = Bukkit.getPlayerExact(second);
        if (destination == null) {
            this.services.messages().send(sender, "error.player-offline", Text.p("target", second));
            return 0;
        }
        if (actor.getUniqueId().equals(destination.getUniqueId())) {
            this.services.messages().send(sender, "error.self");
            return 0;
        }

        Schedulers.runFor(this.services.plugin(), destination, () -> this.services.coordinator().request(actor,
                        destination.getLocation().clone(),
                        TeleportContext.withoutCooldown(TeleportKind.TP, destination.getName()))
                .thenAccept(success -> {
                    if (Boolean.TRUE.equals(success) && !sender.equals(actor)) {
                        this.services.messages().send(sender, "teleport.moved-other",
                                Text.p("target", actor.getName()));
                    }
                }));
        return Command.SINGLE_SUCCESS;
    }

    @Override
    public @NotNull String description() {
        return "Teleport yourself or another player";
    }
}
