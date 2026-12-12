package com.sirxradar.xrteleport.service;

import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.util.Schedulers;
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
 *
 * <p>Reading the player, leaving a vehicle and calling {@code teleportAsync} all
 * happen on the region that owns the player, which Folia requires.</p>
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
        final CompletableFuture<Boolean> result = new CompletableFuture<>();
        Schedulers.runFor(this.plugin, player, () -> perform(player, destination, context, result));
        return result;
    }

    private void perform(
            final @NotNull Player player,
            final @NotNull Location destination,
            final @NotNull TeleportContext context,
            final @NotNull CompletableFuture<Boolean> result
    ) {
        final Location origin = player.getLocation().clone();
        if (player.isInsideVehicle()) {
            player.leaveVehicle();
        }

        player.teleportAsync(destination, PlayerTeleportEvent.TeleportCause.PLUGIN)
                .thenAccept(success -> Schedulers.runFor(this.plugin, player, () -> {
                    if (!Boolean.TRUE.equals(success) || !player.isOnline()) {
                        result.complete(false);
                        return;
                    }
                    if (context.kind() != TeleportKind.BACK || this.settings.back().recordOnBack()) {
                        this.back.record(player, origin);
                    }
                    this.effects.play(
                            context.kind() == TeleportKind.BACK ? "back" : "teleport-success",
                            player,
                            Text.p("target", context.targetName())
                    );
                    result.complete(true);
                }))
                .exceptionally(exception -> {
                    this.plugin.getLogger().log(Level.WARNING,
                            "Teleport failed for " + player.getName() + " to " + destination, exception);
                    result.complete(false);
                    return null;
                });
    }
}
