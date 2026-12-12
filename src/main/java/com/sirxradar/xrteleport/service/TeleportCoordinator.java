package com.sirxradar.xrteleport.service;

import com.sirxradar.xrteleport.config.Messages;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.util.Permissions;
import com.sirxradar.xrteleport.util.Schedulers;
import com.sirxradar.xrteleport.util.Text;
import com.sirxradar.xrteleport.xRTeleprt;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * Orchestrates every teleport: world rules, cooldown, affordability, safe
 * landing, warmup and finally the platform teleport.
 *
 * <p>The returned future completes exactly once with the outcome, which lets
 * commands report to third parties (for example the admin behind /tphere)
 * without duplicating the pipeline.</p>
 *
 * <p>Every step after the first runs on the region that owns the travelling
 * player, so the same code is correct on Paper and on Folia.</p>
 */
public final class TeleportCoordinator {

    private final xRTeleprt plugin;
    private final Settings settings;
    private final Messages messages;
    private final CooldownService cooldowns;
    private final EconomyService economy;
    private final WarmupService warmups;
    private final SafetyService safety;
    private final TeleportService teleports;

    public TeleportCoordinator(
            final @NotNull xRTeleprt plugin,
            final @NotNull Settings settings,
            final @NotNull Messages messages,
            final @NotNull CooldownService cooldowns,
            final @NotNull EconomyService economy,
            final @NotNull WarmupService warmups,
            final @NotNull SafetyService safety,
            final @NotNull TeleportService teleports
    ) {
        this.plugin = plugin;
        this.settings = settings;
        this.messages = messages;
        this.cooldowns = cooldowns;
        this.economy = economy;
        this.warmups = warmups;
        this.safety = safety;
        this.teleports = teleports;
    }

    public @NotNull CompletableFuture<Boolean> request(
            final @NotNull Player player,
            final @NotNull Location destination,
            final @NotNull TeleportContext context
    ) {
        final CompletableFuture<Boolean> outcome = new CompletableFuture<>();
        Schedulers.runFor(this.plugin, player, () -> start(player, destination, context, outcome));
        return outcome;
    }

    private void start(
            final @NotNull Player player,
            final @NotNull Location destination,
            final @NotNull TeleportContext context,
            final @NotNull CompletableFuture<Boolean> outcome
    ) {
        if (!player.isOnline() || destination.getWorld() == null) {
            outcome.complete(false);
            return;
        }

        final String destinationWorld = destination.getWorld().getName();
        if (isBlocked(destinationWorld) || (context.kind() != TeleportKind.BACK && isBlocked(player.getWorld().getName()))) {
            this.messages.send(player, "error.world-blocked", Text.p("world", destinationWorld));
            outcome.complete(false);
            return;
        }

        if (context.cooldownKey() != null) {
            final long remaining = this.cooldowns.remainingMillis(player, context.cooldownKey());
            if (remaining > 0L) {
                this.messages.send(player, "teleport.cooldown",
                        Text.p("seconds", (long) Math.ceil(remaining / 1000.0D)));
                outcome.complete(false);
                return;
            }
        }

        final double advertisedCost = this.economy.cost(context.kind());
        final boolean charge = advertisedCost > 0.0D && !player.hasPermission(Permissions.BYPASS_COST);
        if (charge && !this.economy.canAfford(player, advertisedCost)) {
            this.messages.send(player, "teleport.economy-insufficient",
                    Text.p("amount", this.economy.format(advertisedCost)));
            outcome.complete(false);
            return;
        }

        final CompletableFuture<Location> prepared = player.hasPermission(Permissions.BYPASS_SAFETY)
                ? CompletableFuture.completedFuture(destination)
                : this.safety.prepare(destination);

        prepared.whenComplete((safeDestination, error) -> Schedulers.runFor(this.plugin, player, () -> {
            if (error != null) {
                this.plugin.getLogger().log(Level.WARNING, "Safe location search failed", error);
                this.messages.send(player, "teleport.failed");
                outcome.complete(false);
                return;
            }
            if (safeDestination == null) {
                this.messages.send(player, "teleport.unsafe");
                outcome.complete(false);
                return;
            }

            final double cost = charge ? advertisedCost : 0.0D;
            this.warmups.begin(player, () -> complete(player, safeDestination, context, cost, outcome));
        }));
    }

    private void complete(
            final @NotNull Player player,
            final @NotNull Location destination,
            final @NotNull TeleportContext context,
            final double cost,
            final @NotNull CompletableFuture<Boolean> outcome
    ) {
        Schedulers.runFor(this.plugin, player, () -> completeNow(player, destination, context, cost, outcome));
    }

    private void completeNow(
            final @NotNull Player player,
            final @NotNull Location destination,
            final @NotNull TeleportContext context,
            final double cost,
            final @NotNull CompletableFuture<Boolean> outcome
    ) {
        if (!player.isOnline()) {
            outcome.complete(false);
            return;
        }
        if (cost > 0.0D && !this.economy.withdraw(player, cost)) {
            this.messages.send(player, "teleport.economy-insufficient",
                    Text.p("amount", this.economy.format(cost)));
            outcome.complete(false);
            return;
        }

        this.teleports.execute(player, destination, context).whenComplete((success, error) ->
                Schedulers.runFor(this.plugin, player, () -> {
                    if (error != null || !Boolean.TRUE.equals(success)) {
                        if (cost > 0.0D) {
                            this.economy.deposit(player, cost);
                        }
                        this.messages.send(player, "teleport.failed");
                        outcome.complete(false);
                        return;
                    }

                    if (context.cooldownKey() != null) {
                        this.cooldowns.apply(player, context.cooldownKey());
                    }
                    this.messages.send(player, "teleport.success-" + context.kind().key(),
                            Text.p("target", context.targetName()));
                    if (cost > 0.0D) {
                        this.messages.send(player, "teleport.economy-charged",
                                Text.p("amount", this.economy.format(cost)));
                    }
                    outcome.complete(true);
                }));
    }

    private boolean isBlocked(final @NotNull String worldName) {
        return this.settings.requests().isBlockedWorld(worldName);
    }
}
