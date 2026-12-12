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
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class XrtpCommand implements XrCommand {

    private final PluginServices services;

    public XrtpCommand(final @NotNull PluginServices services) {
        this.services = services;
    }

    @Override
    public @NotNull LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal("xrtp")
                .requires(source -> CommandSupport.hasAny(source.getSender(),
                        Permissions.ADMIN, Permissions.ADMIN_RELOAD, Permissions.ADMIN_DEBUG,
                        Permissions.ADMIN_FORCE, Permissions.ADMIN_CLEAR))
                .executes(this::help)
                .then(Commands.literal("reload")
                        .requires(source -> source.getSender().hasPermission(Permissions.ADMIN_RELOAD))
                        .executes(context -> {
                            final long millis = this.services.reload();
                            this.services.messages().send(context.getSource().getSender(), "admin.reloaded",
                                    Text.p("ms", millis));
                            this.services.plugin().getLogger().info("Configuration reloaded in " + millis + "ms.");
                            return Command.SINGLE_SUCCESS;
                        }))
                .then(Commands.literal("debug")
                        .requires(source -> source.getSender().hasPermission(Permissions.ADMIN_DEBUG))
                        .executes(this::debug))
                .then(Commands.literal("force")
                        .requires(source -> source.getSender().hasPermission(Permissions.ADMIN_FORCE))
                        .executes(context -> CommandSupport.usage(context, this.services, "usage.force"))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandSupport.ONLINE_PLAYERS)
                                .executes(context -> CommandSupport.usage(context, this.services, "usage.force"))
                                .then(Commands.argument("target", StringArgumentType.word())
                                        .suggests(CommandSupport.ONLINE_PLAYERS)
                                        .executes(this::force))))
                .then(Commands.literal("clear")
                        .requires(source -> source.getSender().hasPermission(Permissions.ADMIN_CLEAR))
                        .executes(context -> CommandSupport.usage(context, this.services, "usage.clear"))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests(CommandSupport.ONLINE_PLAYERS)
                                .executes(context -> clear(context, "all"))
                                .then(Commands.literal("requests").executes(context -> clear(context, "requests")))
                                .then(Commands.literal("back").executes(context -> clear(context, "back")))
                                .then(Commands.literal("all").executes(context -> clear(context, "all")))))
                .build();
    }

    private int help(final @NotNull CommandContext<CommandSourceStack> context) {
        this.services.messages().sendRaw(context.getSource().getSender(),
                this.services.messages().raw("admin.help"),
                Text.p("version", this.services.plugin().getPluginMeta().getVersion()));
        return Command.SINGLE_SUCCESS;
    }

    private int debug(final @NotNull CommandContext<CommandSourceStack> context) {
        final CommandSender sender = context.getSource().getSender();
        this.services.messages().sendRaw(sender, this.services.messages().raw("admin.debug-header"));

        final Map<String, String> values = new LinkedHashMap<>();
        values.put("version", this.services.plugin().getPluginMeta().getVersion());
        values.put("server", Bukkit.getVersion());
        values.put("platform", Schedulers.folia() ? "Folia (regionised threading)" : "Paper");
        values.put("java", System.getProperty("java.version", "unknown"));
        values.put("modules", String.join(", ", this.services.modules().activeNames()));
        values.put("requests", this.services.requests().pendingCount() + " pending / "
                + this.services.requests().receivers() + " receiver(s)");
        values.put("warmups", Integer.toString(this.services.warmups().activeWarmups()));
        values.put("cooldowns", this.services.cooldowns().trackedPlayers() + " tracked player(s)");
        values.put("cached-players", Integer.toString(this.services.store().cachedPlayers()));
        values.put("economy", this.services.economy().available() ? "Vault" : "inactive");
        values.put("placeholderapi", Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI") ? "yes" : "no");
        values.put("safety", this.services.safety().active()
                ? "radius " + this.services.settings().safety().radius() : "disabled");
        values.put("blocked-worlds", this.services.settings().requests().blockedWorlds().isEmpty()
                ? "none" : String.join(", ", this.services.settings().requests().blockedWorlds()));
        values.put("players", Bukkit.getOnlinePlayers().size() + "/" + Bukkit.getMaxPlayers());

        for (final Map.Entry<String, String> entry : values.entrySet()) {
            this.services.messages().sendRaw(sender, this.services.messages().raw("admin.debug-line"),
                    Text.p("key", entry.getKey()), Text.p("value", entry.getValue()));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int force(final @NotNull CommandContext<CommandSourceStack> context) {
        final CommandSender sender = context.getSource().getSender();
        final String playerName = CommandSupport.argument(context, "player");
        final String targetName = CommandSupport.argument(context, "target");
        final Player actor = Bukkit.getPlayerExact(playerName);
        if (actor == null) {
            this.services.messages().send(sender, "error.player-offline", Text.p("target", playerName));
            return 0;
        }
        final Player destination = Bukkit.getPlayerExact(targetName);
        if (destination == null) {
            this.services.messages().send(sender, "error.player-offline", Text.p("target", targetName));
            return 0;
        }
        if (actor.getUniqueId().equals(destination.getUniqueId())) {
            this.services.messages().send(sender, "error.self");
            return 0;
        }

        Schedulers.runFor(this.services.plugin(), destination, () -> this.services.coordinator().request(actor,
                        destination.getLocation().clone(),
                        TeleportContext.withoutCooldown(TeleportKind.FORCE, destination.getName()))
                .thenAccept(success -> {
                    if (!Boolean.TRUE.equals(success)) {
                        return;
                    }
                    if (!(sender instanceof Player senderPlayer)
                            || !senderPlayer.getUniqueId().equals(actor.getUniqueId())) {
                        this.services.messages().send(sender, "admin.force-done",
                                Text.p("player", actor.getName()), Text.p("target", destination.getName()));
                    }
                }));
        return Command.SINGLE_SUCCESS;
    }

    private int clear(final @NotNull CommandContext<CommandSourceStack> context, final @NotNull String scope) {
        final CommandSender sender = context.getSource().getSender();
        final String name = CommandSupport.argument(context, "player");
        final Player online = Bukkit.getPlayerExact(name);
        final @Nullable OfflinePlayer cached = online == null ? Bukkit.getOfflinePlayerIfCached(name) : null;
        if (online == null && cached == null) {
            this.services.messages().send(sender, "error.unknown-player", Text.p("target", name));
            return 0;
        }

        final UUID uniqueId = online != null ? online.getUniqueId() : cached.getUniqueId();
        final TagResolver placeholder = Text.p("target", online != null ? online.getName() : name);

        final int requests = scope.equals("back") ? 0 : this.services.requests().clear(uniqueId);
        if (scope.equals("back") || scope.equals("all")) {
            if (online != null) {
                this.services.back().clear(uniqueId);
            } else {
                this.services.store().loadAsync(uniqueId).thenAccept(data -> {
                    data.clearBack();
                    this.services.store().saveAsync(data);
                });
            }
        }

        if (scope.equals("requests")) {
            this.services.messages().send(sender, "admin.clear-requests",
                    placeholder, Text.p("count", requests));
        } else if (scope.equals("back")) {
            this.services.messages().send(sender, "admin.clear-back", placeholder);
        } else {
            this.services.messages().send(sender, "admin.clear-all", placeholder);
        }
        return Command.SINGLE_SUCCESS;
    }

    @Override
    public @NotNull String description() {
        return "xRTeleport administration";
    }

    @Override
    public @NotNull List<String> aliases() {
        return List.of("xrteleport");
    }
}
