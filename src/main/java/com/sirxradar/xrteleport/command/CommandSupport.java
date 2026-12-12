package com.sirxradar.xrteleport.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

final class CommandSupport {

    static final SuggestionProvider<CommandSourceStack> ONLINE_PLAYERS = (context, builder) -> {
        final String remaining = builder.getRemainingLowerCase();
        for (final Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().toLowerCase(Locale.ROOT).startsWith(remaining)) {
                builder.suggest(player.getName());
            }
        }
        return builder.buildFuture();
    };

    private CommandSupport() {
    }

    static @Nullable String argument(final @NotNull CommandContext<CommandSourceStack> context, final @NotNull String name) {
        return com.mojang.brigadier.arguments.StringArgumentType.getString(context, name);
    }

    static boolean hasAny(final @NotNull CommandSender sender, final @NotNull String... permissions) {
        for (final String permission : permissions) {
            if (sender.hasPermission(permission)) {
                return true;
            }
        }
        return false;
    }
}
