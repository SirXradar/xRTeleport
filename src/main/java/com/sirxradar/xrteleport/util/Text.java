package com.sirxradar.xrteleport.util;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

public final class Text {

    private Text() {
    }

    public static @NotNull TagResolver p(final @NotNull String key, final @NotNull String value) {
        return Placeholder.unparsed(key, value);
    }

    public static @NotNull TagResolver p(final @NotNull String key, final int value) {
        return Placeholder.unparsed(key, Integer.toString(value));
    }

    public static @NotNull TagResolver p(final @NotNull String key, final long value) {
        return Placeholder.unparsed(key, Long.toString(value));
    }

    public static @NotNull TagResolver p(final @NotNull String key, final double value) {
        return Placeholder.unparsed(key, formatNumber(value));
    }

    public static @NotNull String formatNumber(final double value) {
        if (value == Math.rint(value) && !Double.isInfinite(value)) {
            return Long.toString((long) value);
        }
        return String.format(Locale.US, "%.2f", value);
    }
}
