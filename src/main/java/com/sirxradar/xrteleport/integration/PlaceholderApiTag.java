package com.sirxradar.xrteleport.integration;

import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.Context;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Exposes PlaceholderAPI values to MiniMessage as {@code <papi:player_name>}.
 *
 * <p>The resolver is bound to a single audience, which lets us honour the
 * relational placeholders of the player currently receiving the message.</p>
 */
public final class PlaceholderApiTag implements TagResolver {

    private final Player player;

    public PlaceholderApiTag(final @NotNull Player player) {
        this.player = player;
    }

    @Override
    public boolean has(final @NotNull String name) {
        return name.equals("papi") || name.equals("placeholder");
    }

    @Override
    public @Nullable Tag resolve(final @NotNull String name, final @NotNull ArgumentQueue arguments, final @NotNull Context context) {
        if (!has(name) || !arguments.hasNext()) {
            return null;
        }
        final String identifier = arguments.pop().value();
        final String value = PlaceholderAPI.setPlaceholders(this.player, '%' + identifier + '%');
        return Tag.selfClosingInserting(Component.text(value));
    }
}
