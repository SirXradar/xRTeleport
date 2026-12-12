package com.sirxradar.xrteleport.service;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Describes why a teleport is happening. Kept immutable so it can safely cross
 * the asynchronous safety/teleport stages.
 */
public record TeleportContext(
        @NotNull TeleportKind kind,
        @NotNull String targetName,
        @Nullable String cooldownKey
) {

    public static @NotNull TeleportContext of(final @NotNull TeleportKind kind, final @NotNull String targetName) {
        return new TeleportContext(kind, targetName, kind.cooldownKey());
    }

    public static @NotNull TeleportContext withoutCooldown(final @NotNull TeleportKind kind, final @NotNull String targetName) {
        return new TeleportContext(kind, targetName, null);
    }
}
