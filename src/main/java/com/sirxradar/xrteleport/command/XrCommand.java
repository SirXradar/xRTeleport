package com.sirxradar.xrteleport.command;

import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * A self-contained Brigadier command definition.
 */
public interface XrCommand {

    @NotNull LiteralCommandNode<CommandSourceStack> node();

    @NotNull String description();

    default @NotNull List<String> aliases() {
        return List.of();
    }
}
