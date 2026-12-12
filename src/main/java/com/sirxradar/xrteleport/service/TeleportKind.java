package com.sirxradar.xrteleport.service;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum TeleportKind {
    TPA("tpa"),
    TPA_HERE("tpahere"),
    BACK("back"),
    TP_HERE("tphere"),
    TP("tp"),
    FORCE("force");

    private final String key;

    TeleportKind(final @NotNull String key) {
        this.key = key;
    }

    public @NotNull String key() {
        return this.key;
    }

    /**
     * Cooldown bucket charged when the teleport is initiated. Request-based
     * teleports are charged when the request is sent, not when it is accepted.
     */
    public @Nullable String cooldownKey() {
        return switch (this) {
            case BACK -> "back";
            case TP_HERE -> "tphere";
            case TP, FORCE -> "tp";
            case TPA, TPA_HERE -> null;
        };
    }
}
