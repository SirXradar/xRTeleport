package com.sirxradar.xrteleport.service;

import com.sirxradar.xrteleport.config.Messages;
import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.data.PlayerData;
import com.sirxradar.xrteleport.data.PlayerDataStore;
import com.sirxradar.xrteleport.module.XrModule;
import com.sirxradar.xrteleport.util.Permissions;
import com.sirxradar.xrteleport.util.Schedulers;
import com.sirxradar.xrteleport.util.Text;
import com.sirxradar.xrteleport.xRTeleprt;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Request state machine for /tpa and /tpahere.
 *
 * <p>Requests live in per-receiver ordered buckets, so a player can hold
 * several incoming requests without any of them being lost. Offline requests
 * are created after loading the target's persisted preferences and delivered
 * the next time they join.</p>
 */
public final class RequestService implements XrModule {

    private final xRTeleprt plugin;
    private final Settings settings;
    private final Messages messages;
    private final PlayerDataStore store;
    private final CooldownService cooldowns;
    private final TeleportCoordinator coordinator;
    private final EffectsService effects;

    private final Map<UUID, LinkedHashMap<UUID, TeleportRequest>> incoming = new ConcurrentHashMap<>();

    private volatile boolean active;
    private volatile @Nullable IncomingNotifier dialogNotifier;
    private volatile @Nullable ScheduledTask expiryTask;

    public RequestService(
            final @NotNull xRTeleprt plugin,
            final @NotNull Settings settings,
            final @NotNull Messages messages,
            final @NotNull PlayerDataStore store,
            final @NotNull CooldownService cooldowns,
            final @NotNull TeleportCoordinator coordinator,
            final @NotNull EffectsService effects
    ) {
        this.plugin = plugin;
        this.settings = settings;
        this.messages = messages;
        this.store = store;
        this.cooldowns = cooldowns;
        this.coordinator = coordinator;
        this.effects = effects;
    }

    @Override
    public @NotNull ModuleId id() {
        return ModuleId.REQUESTS;
    }

    @Override
    public void enable() {
        this.active = true;
        this.expiryTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(this.plugin, task -> expire(), 20L, 20L);
    }

    @Override
    public void disable() {
        this.active = false;
        if (this.expiryTask != null) {
            this.expiryTask.cancel();
            this.expiryTask = null;
        }
        this.incoming.clear();
    }

    /**
     * Optional dialog presentation hook, wired after both modules are created.
     */
    public void dialogNotifier(final @Nullable IncomingNotifier notifier) {
        this.dialogNotifier = notifier;
    }

    public void request(final @NotNull Player sender, final @NotNull String targetName, final @NotNull TeleportRequest.RequestType type) {
        if (!this.active) {
            return;
        }
        final Player online = Bukkit.getPlayerExact(targetName);
        if (online != null) {
            create(sender, online.getUniqueId(), online.getName(), type, online);
            return;
        }

        final OfflinePlayer offline = Bukkit.getOfflinePlayerIfCached(targetName);
        if (offline == null || offline.getName() == null) {
            this.messages.send(sender, "error.unknown-player", Text.p("target", targetName));
            return;
        }

        final long remaining = this.cooldowns.remainingMillis(sender, "request");
        if (remaining > 0L && !sender.hasPermission(Permissions.BYPASS_COOLDOWN)) {
            this.messages.send(sender, "teleport.cooldown",
                    Text.p("seconds", (long) Math.ceil(remaining / 1000.0D)));
            return;
        }

        this.store.loadAsync(offline.getUniqueId()).thenAccept(data ->
                Schedulers.runFor(this.plugin, sender, () -> {
                    if (!sender.isOnline()) {
                        return;
                    }
                    final Player joined = Bukkit.getPlayer(offline.getUniqueId());
                    if (joined != null) {
                        create(sender, joined.getUniqueId(), joined.getName(), type, joined);
                        return;
                    }
                    if (!data.acceptsOfflineRequests()
                            || (!data.requestsEnabled() && !sender.hasPermission(Permissions.BYPASS_TOGGLE))) {
                        this.messages.send(sender, "request.target-offline", Text.p("target", offline.getName()));
                        return;
                    }
                    final UUID targetId = offline.getUniqueId();
                    final TeleportRequest request = new TeleportRequest(
                            sender.getUniqueId(),
                            sender.getName(),
                            targetId,
                            type,
                            System.currentTimeMillis(),
                            System.currentTimeMillis() + this.settings.requests().offlineExpirySeconds() * 1000L
                    );
                    final String rejection = validate(sender, targetId, request);
                    if (rejection != null) {
                        this.messages.send(sender, rejection, Text.p("target", offline.getName()));
                        return;
                    }
                    this.incoming.computeIfAbsent(targetId, ignored -> new LinkedHashMap<>()).put(sender.getUniqueId(), request);
                    this.cooldowns.apply(sender, "request");
                    this.messages.send(sender, "request.sent-" + request.typeKey(),
                            Text.p("target", offline.getName()),
                            Text.p("seconds", this.settings.requests().offlineExpirySeconds()));
                    this.effects.play("request-sent", sender);
                })).exceptionally(exception -> {
                    this.plugin.getLogger().log(Level.WARNING, "Failed to load offline request target", exception);
                    return null;
                });
    }

    private void create(
            final @NotNull Player sender,
            final @NotNull UUID targetId,
            final @NotNull String targetName,
            final @NotNull TeleportRequest.RequestType type,
            final @NotNull Player target
    ) {
        if (!this.active) {
            return;
        }
        if (sender.getUniqueId().equals(targetId)) {
            this.messages.send(sender, "error.self");
            return;
        }

        final long remaining = this.cooldowns.remainingMillis(sender, "request");
        if (remaining > 0L && !sender.hasPermission(Permissions.BYPASS_COOLDOWN)) {
            this.messages.send(sender, "teleport.cooldown",
                    Text.p("seconds", (long) Math.ceil(remaining / 1000.0D)));
            return;
        }

        if (this.settings.requests().isBlockedWorld(target.getWorld().getName())
                || this.settings.requests().isBlockedWorld(sender.getWorld().getName())) {
            this.messages.send(sender, "error.world-blocked",
                    Text.p("world", this.settings.requests().isBlockedWorld(target.getWorld().getName())
                            ? target.getWorld().getName()
                            : sender.getWorld().getName()));
            return;
        }

        if (!this.settings.requests().crossWorld()
                && !sender.getWorld().getUID().equals(target.getWorld().getUID())) {
            this.messages.send(sender, "request.cross-world-blocked");
            return;
        }

        final PlayerData data = this.store.data(targetId);
        if (!data.requestsEnabled() && !sender.hasPermission(Permissions.BYPASS_TOGGLE)) {
            this.messages.send(sender, "request.target-disabled", Text.p("target", targetName));
            return;
        }

        final TeleportRequest request = new TeleportRequest(
                sender.getUniqueId(),
                sender.getName(),
                targetId,
                type,
                System.currentTimeMillis(),
                System.currentTimeMillis() + this.settings.requests().expirySeconds() * 1000L
        );
        final String rejection = validate(sender, targetId, request);
        if (rejection != null) {
            this.messages.send(sender, rejection, Text.p("target", targetName));
            return;
        }

        this.incoming.computeIfAbsent(targetId, ignored -> new LinkedHashMap<>()).put(sender.getUniqueId(), request);
        this.cooldowns.apply(sender, "request");
        this.messages.send(sender, "request.sent-" + request.typeKey(),
                Text.p("target", targetName),
                Text.p("seconds", this.settings.requests().expirySeconds()));
        this.effects.play("request-sent", sender);
        notifyIncoming(target, request);
    }

    private @Nullable String validate(
            final @NotNull Player sender,
            final @NotNull UUID targetId,
            final @NotNull TeleportRequest request
    ) {
        final LinkedHashMap<UUID, TeleportRequest> bucket = this.incoming.get(targetId);
        if (bucket != null && bucket.containsKey(sender.getUniqueId())) {
            return "request.already-sent";
        }

        final int outgoing = countOutgoing(sender.getUniqueId());
        if (outgoing >= this.settings.requests().maxPendingOutgoing()
                && !sender.hasPermission(Permissions.BYPASS_LIMIT)) {
            return "request.max-pending";
        }

        if (bucket != null && bucket.size() >= this.settings.requests().maxPendingIncoming()) {
            return "request.target-full";
        }
        return null;
    }

    private int countOutgoing(final @NotNull UUID senderId) {
        int count = 0;
        for (final LinkedHashMap<UUID, TeleportRequest> bucket : this.incoming.values()) {
            if (bucket.containsKey(senderId)) {
                count++;
            }
        }
        return count;
    }

    private void notifyIncoming(final @NotNull Player target, final @NotNull TeleportRequest request) {
        final Settings.NotificationMode mode = this.settings.requests().notification();
        final PlayerData data = this.store.data(target.getUniqueId());
        final TagResolver sender = Text.p("sender", request.senderName());

        this.effects.play("request-received", target);

        final IncomingNotifier notifier = this.dialogNotifier;
        final boolean dialogShown = mode.usesDialog()
                && notifier != null
                && data.dialogNotifications()
                && notifier.notifyIncoming(target, request);
        if (mode.usesChat() || (mode == Settings.NotificationMode.DIALOG && !dialogShown)) {
            this.messages.send(target, "request.received-" + request.typeKey(), sender);
        }
    }

    public @NotNull List<TeleportRequest> pendingFor(final @NotNull Player target) {
        final LinkedHashMap<UUID, TeleportRequest> bucket = this.incoming.get(target.getUniqueId());
        if (bucket == null || bucket.isEmpty()) {
            return List.of();
        }
        return List.copyOf(bucket.values());
    }

    public @Nullable TeleportRequest find(final @NotNull Player target, final @NotNull String senderName) {
        final LinkedHashMap<UUID, TeleportRequest> bucket = this.incoming.get(target.getUniqueId());
        if (bucket == null) {
            return null;
        }
        for (final TeleportRequest request : bucket.values()) {
            if (request.senderName().equalsIgnoreCase(senderName)) {
                return request;
            }
        }
        return null;
    }

    public @Nullable TeleportRequest latest(final @NotNull Player target) {
        final LinkedHashMap<UUID, TeleportRequest> bucket = this.incoming.get(target.getUniqueId());
        if (bucket == null) {
            return null;
        }
        TeleportRequest latest = null;
        for (final TeleportRequest request : bucket.values()) {
            latest = request;
        }
        return latest;
    }

    /**
     * Accepts a request only if it is still the live instance in the receiver's
     * bucket. This guards against stale dialog buttons.
     */
    public boolean accept(final @NotNull Player target, final @NotNull TeleportRequest request) {
        final LinkedHashMap<UUID, TeleportRequest> bucket = this.incoming.get(target.getUniqueId());
        if (bucket == null || bucket.get(request.senderId()) != request) {
            this.messages.send(target, "request.accept-not-found", Text.p("target", request.senderName()));
            return false;
        }
        if (request.expired()) {
            bucket.remove(request.senderId());
            if (bucket.isEmpty()) {
                this.incoming.remove(target.getUniqueId());
            }
            this.messages.send(target, "request.expired-target", Text.p("sender", request.senderName()));
            return false;
        }
        bucket.remove(request.senderId());
        if (bucket.isEmpty()) {
            this.incoming.remove(target.getUniqueId());
        }

        final Player sender = Bukkit.getPlayer(request.senderId());
        if (sender == null || !sender.isOnline()) {
            this.messages.send(target, "error.player-offline", Text.p("target", request.senderName()));
            return false;
        }

        final TeleportContext context;
        final Player actor;
        if (request.type() == TeleportRequest.RequestType.TPA) {
            // Both players are read on this thread: the target owns it and the
            // coordinator moves itself to the sender's region.
            actor = sender;
            context = TeleportContext.of(TeleportKind.TPA, target.getName());
            this.messages.send(target, "request.accepted-target");
            this.messages.send(sender, "request.accepted-sender", Text.p("target", target.getName()));
            this.effects.play("request-accepted", target);
            this.effects.play("request-accepted", sender);
            this.coordinator.request(actor, target.getLocation().clone(), context);
            return true;
        }

        // /tpahere moves the target to the sender, so the sender's location is
        // captured on the sender's own region.
        actor = target;
        context = TeleportContext.of(TeleportKind.TPA_HERE, sender.getName());
        this.messages.send(target, "request.accepted-target");
        this.messages.send(sender, "request.accepted-sender", Text.p("target", target.getName()));
        this.effects.play("request-accepted", target);
        this.effects.play("request-accepted", sender);
        Schedulers.runFor(this.plugin, sender,
                () -> this.coordinator.request(actor, sender.getLocation().clone(), context));
        return true;
    }

    public boolean deny(final @NotNull Player target, final @NotNull TeleportRequest request) {
        final LinkedHashMap<UUID, TeleportRequest> bucket = this.incoming.get(target.getUniqueId());
        if (bucket == null || bucket.get(request.senderId()) != request) {
            this.messages.send(target, "request.deny-not-found", Text.p("target", request.senderName()));
            return false;
        }
        bucket.remove(request.senderId());
        if (bucket.isEmpty()) {
            this.incoming.remove(target.getUniqueId());
        }
        this.messages.send(target, "request.denied-target", Text.p("sender", request.senderName()));
        final Player sender = Bukkit.getPlayer(request.senderId());
        if (sender != null) {
            this.messages.send(sender, "request.denied-sender", Text.p("target", target.getName()));
        }
        this.effects.play("request-denied", target);
        return true;
    }

    public int cancelOutgoing(final @NotNull Player sender, final @Nullable String targetName) {
        int removed = 0;
        final UUID filterId = targetName == null ? null : resolveId(targetName);
        final List<UUID> emptyBuckets = new ArrayList<>(4);
        for (final Map.Entry<UUID, LinkedHashMap<UUID, TeleportRequest>> entry : this.incoming.entrySet()) {
            final LinkedHashMap<UUID, TeleportRequest> bucket = entry.getValue();
            final TeleportRequest request = bucket.get(sender.getUniqueId());
            if (request == null) {
                continue;
            }
            if (filterId != null && !entry.getKey().equals(filterId)) {
                continue;
            }
            bucket.remove(sender.getUniqueId());
            removed++;
            if (bucket.isEmpty()) {
                emptyBuckets.add(entry.getKey());
            }
            final Player target = Bukkit.getPlayer(entry.getKey());
            if (target != null) {
                this.messages.send(target, "request.cancelled-notify", Text.p("sender", sender.getName()));
            }
        }
        emptyBuckets.forEach(this.incoming::remove);
        if (removed == 0) {
            this.messages.send(sender, "error.no-requests");
        } else if (targetName == null) {
            this.messages.send(sender, "request.cancelled-all", Text.p("count", removed));
        } else {
            this.messages.send(sender, "request.cancelled", Text.p("target", targetName));
        }
        return removed;
    }

    private @Nullable UUID resolveId(final @NotNull String name) {
        final Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online.getUniqueId();
        }
        final OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        return cached == null ? null : cached.getUniqueId();
    }

    public int clear(final @NotNull UUID uniqueId) {
        int removed = 0;
        final LinkedHashMap<UUID, TeleportRequest> received = this.incoming.remove(uniqueId);
        if (received != null) {
            removed += received.size();
        }
        final List<UUID> emptied = new ArrayList<>(4);
        for (final Map.Entry<UUID, LinkedHashMap<UUID, TeleportRequest>> entry : this.incoming.entrySet()) {
            if (entry.getValue().remove(uniqueId) != null) {
                removed++;
            }
            if (entry.getValue().isEmpty()) {
                emptied.add(entry.getKey());
            }
        }
        emptied.forEach(this.incoming::remove);
        return removed;
    }

    /**
     * Delivers requests that were created while the player was offline.
     */
    public void deliverPending(final @NotNull Player player) {
        if (!this.active) {
            return;
        }
        final LinkedHashMap<UUID, TeleportRequest> bucket = this.incoming.get(player.getUniqueId());
        if (bucket == null || bucket.isEmpty()) {
            return;
        }
        for (final TeleportRequest request : List.copyOf(bucket.values())) {
            if (request.expired()) {
                bucket.remove(request.senderId());
                continue;
            }
            this.messages.send(player, "request.delivered-offline", Text.p("sender", request.senderName()));
            notifyIncoming(player, request);
        }
        if (bucket.isEmpty()) {
            this.incoming.remove(player.getUniqueId());
        }
    }

    /**
     * Removes every request involving a player who just disconnected.
     */
    public void handleQuit(final @NotNull Player player) {
        final UUID uniqueId = player.getUniqueId();
        final LinkedHashMap<UUID, TeleportRequest> received = this.incoming.remove(uniqueId);
        if (received != null) {
            for (final TeleportRequest request : received.values()) {
                final Player sender = Bukkit.getPlayer(request.senderId());
                if (sender != null) {
                    this.messages.send(sender, "request.receiver-left", Text.p("target", player.getName()));
                }
            }
        }

        final List<UUID> empty = new ArrayList<>(4);
        for (final Map.Entry<UUID, LinkedHashMap<UUID, TeleportRequest>> entry : this.incoming.entrySet()) {
            if (entry.getValue().remove(uniqueId) != null) {
                final Player target = Bukkit.getPlayer(entry.getKey());
                if (target != null) {
                    this.messages.send(target, "request.cancelled-notify", Text.p("sender", player.getName()));
                }
            }
            if (entry.getValue().isEmpty()) {
                empty.add(entry.getKey());
            }
        }
        empty.forEach(this.incoming::remove);
    }

    public void toggleRequests(final @NotNull Player player) {
        final PlayerData data = this.store.data(player.getUniqueId());
        data.requestsEnabled(!data.requestsEnabled());
        this.store.saveAsync(data);
        this.messages.send(player, data.requestsEnabled() ? "request.toggle-on" : "request.toggle-off");
    }

    public void toggleOffline(final @NotNull Player player) {
        final PlayerData data = this.store.data(player.getUniqueId());
        data.acceptsOfflineRequests(!data.acceptsOfflineRequests());
        this.store.saveAsync(data);
        this.messages.send(player, data.acceptsOfflineRequests() ? "request.offline-on" : "request.offline-off");
    }

    private void expire() {
        if (!this.active) {
            return;
        }
        final long now = System.currentTimeMillis();
        final List<UUID> empty = new ArrayList<>(4);
        for (final Map.Entry<UUID, LinkedHashMap<UUID, TeleportRequest>> entry : this.incoming.entrySet()) {
            final LinkedHashMap<UUID, TeleportRequest> bucket = entry.getValue();
            final List<TeleportRequest> expired = new ArrayList<>(1);
            for (final TeleportRequest request : bucket.values()) {
                if (request.expiresAt() <= now) {
                    expired.add(request);
                }
            }
            for (final TeleportRequest request : expired) {
                bucket.remove(request.senderId());
                final Player target = Bukkit.getPlayer(entry.getKey());
                if (target != null) {
                    this.messages.send(target, "request.expired-target", Text.p("sender", request.senderName()));
                }
                final Player sender = Bukkit.getPlayer(request.senderId());
                if (sender != null) {
                    final Player targetPlayer = Bukkit.getPlayer(entry.getKey());
                    this.messages.send(sender, "request.expired-sender",
                            Text.p("target", targetPlayer == null ? "?" : targetPlayer.getName()));
                }
            }
            if (bucket.isEmpty()) {
                empty.add(entry.getKey());
            }
        }
        empty.forEach(this.incoming::remove);
    }

    public int pendingCount() {
        return this.incoming.values().stream().mapToInt(Map::size).sum();
    }

    public int receivers() {
        return this.incoming.size();
    }

    public interface IncomingNotifier {
        boolean notifyIncoming(@NotNull Player target, @NotNull TeleportRequest request);
    }
}
