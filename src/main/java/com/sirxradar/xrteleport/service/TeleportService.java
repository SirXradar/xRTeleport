package com.sirxradar.xrteleport.service;

import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.util.Text;
import com.sirxradar.xrteleport.xRTeleprt;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * The single place where an entity is actually moved. All policy (cooldowns,
 * warmups, cost, safety) belongs to the coordinator; this service only performs
 * the platform call, records history and emits success feedback.
 */
public final class TeleportService {

    private final xRTeleprt plugin;
    private final Settings settings;
    private final BackService back;
    private final EffectsService effects;

    public TeleportService(
            final @NotNull xRTeleprt plugin,
            final @NotNull Settings settings,
            final @NotNull BackService back,
            final @NotNull EffectsService effects
    ) {
        this.plugin = plugin;
        this.settings = settings;
        this.back = back;
        this.effects = effects;
    }

    public @NotNull CompletableFuture<Boolean> execute(
            final @NotNull Player player,
            final @NotNull Location destination,
            final @NotNull TeleportContext context
    ) {
        final Location origin = player.getLocation().clone();
        if (player.isInsideVehicle()) {
            player.leaveVehicle();
        }

        return player.teleportAsync(destination, PlayerTeleportEvent.TeleportCause.PLUGIN)
                .thenApply(success -> {
                    if (!success) {
                        return false;
                    }
                    if (context.kind() != TeleportKind.BACK || this.settings.back().recordOnBack()) {
                        this.back.record(player, origin);
                    }
                    this.effects.play(
                            context.kind() == TeleportKind.BACK ? "back" : "teleport-success",
                            player,
                            Text.p("target", context.targetName())
                    );
                    return true;
                })
                .exceptionally(exception -> {
                    this.plugin.getLogger().log(Level.WARNING,
                            "Teleport failed for " + player.getName() + " to " + destination, exception);
                    return false;
                });
    }
}
