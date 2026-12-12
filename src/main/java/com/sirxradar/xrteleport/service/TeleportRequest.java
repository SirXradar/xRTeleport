package com.sirxradar.xrteleport.service;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Immutable request record. Identity is the sender UUID inside the receiver's
 * request bucket, so a newer request from the same player replaces the old one.
 */
public record TeleportRequest(
        @NotNull UUID senderId,
        @NotNull String senderName,
        @NotNull UUID targetId,
        @NotNull RequestType type,
        long createdAt,
        long expiresAt
) {

    public boolean expired() {
        return System.currentTimeMillis() >= this.expiresAt;
    }

    public int remainingSeconds() {
        return (int) Math.max(0L, Math.ceil((this.expiresAt - System.currentTimeMillis()) / 1000.0D));
    }

    public @NotNull String typeKey() {
        return this.type == RequestType.TPA_HERE ? "tpahere" : "tpa";
    }

    public enum RequestType {
        TPA,
        TPA_HERE
    }
}
