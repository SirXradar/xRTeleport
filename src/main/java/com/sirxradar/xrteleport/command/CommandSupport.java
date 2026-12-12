package com.sirxradar.xrteleport.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.sirxradar.xrteleport.PluginServices;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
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

    /**
     * Prints the usage card for a command that was sent without its arguments.
     *
     * <p>Brigadier answers an incomplete command with its own error text, so every
     * literal that needs arguments also executes this handler.</p>
     */
    static int usage(
            final @NotNull CommandContext<CommandSourceStack> context,
            final @NotNull PluginServices services,
            final @NotNull String key,
            final @NotNull TagResolver... resolvers
    ) {
        services.messages().sendRaw(context.getSource().getSender(), services.messages().raw(key), resolvers);
        return Command.SINGLE_SUCCESS;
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
