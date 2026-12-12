package com.sirxradar.xrteleport.data;

import com.sirxradar.xrteleport.xRTeleprt;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Cached player state persisted as one YAML file per UUID.
 *
 * <p>Writes are serialised per player through a chained future, written to a
 * temporary file and moved atomically. Loads wait for any in-flight write, so a
 * quick reconnect can never read a stale snapshot.</p>
 */
public final class PlayerDataStore {

    private final xRTeleprt plugin;
    private final File directory;
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();
    private final Map<UUID, CompletableFuture<Void>> writeChains = new ConcurrentHashMap<>();

    public PlayerDataStore(final @NotNull xRTeleprt plugin) {
        this.plugin = plugin;
        this.directory = new File(plugin.getDataFolder(), "playerdata");
        if (!this.directory.exists() && !this.directory.mkdirs()) {
            plugin.getLogger().severe("Could not create the playerdata directory.");
        }
    }

    /**
     * Loads a player's file on the calling thread. Used by
     * {@code AsyncPlayerPreLoginEvent}, which is already off the main thread.
     */
    public @NotNull PlayerData preload(final @NotNull UUID uniqueId) {
        return loadAsync(uniqueId).join();
    }

    public @NotNull CompletableFuture<PlayerData> loadAsync(final @NotNull UUID uniqueId) {
        final CompletableFuture<Void> pending = this.writeChains.get(uniqueId);
        final CompletableFuture<PlayerData> result = new CompletableFuture<>();
        final CompletableFuture<Void> ready = pending == null
                ? CompletableFuture.completedFuture(null)
                : pending.handle((ignored, failure) -> null);

        ready.thenRun(() -> Bukkit.getAsyncScheduler().runNow(this.plugin, task -> {
            try {
                final PlayerData loaded = this.cache.computeIfAbsent(uniqueId, this::read);
                result.complete(loaded);
            } catch (final RuntimeException exception) {
                result.completeExceptionally(exception);
            }
        }));
        return result;
    }

    public @NotNull PlayerData data(final @NotNull UUID uniqueId) {
        return this.cache.computeIfAbsent(uniqueId, PlayerData::new);
    }

    /**
     * Returns the cached entry without creating one. Used by read-only
     * integrations so an offline lookup can never overwrite disk state with
     * defaults on the next autosave.
     */
    public @Nullable PlayerData cached(final @NotNull UUID uniqueId) {
        return this.cache.get(uniqueId);
    }

    public boolean isLoaded(final @NotNull UUID uniqueId) {
        return this.cache.containsKey(uniqueId);
    }

    public @NotNull CompletableFuture<Void> saveAsync(final @NotNull PlayerData data) {
        return saveAsync(data.snapshot());
    }

    public @NotNull CompletableFuture<Void> saveAsync(final @NotNull PlayerData.Snapshot snapshot) {
        return this.writeChains.compute(snapshot.uniqueId(), (uniqueId, previous) -> {
            final CompletableFuture<Void> base = previous == null
                    ? CompletableFuture.completedFuture(null)
                    : previous;
            return base.handle((ignored, failure) -> null)
                    .thenCompose(ignored -> writeAsync(snapshot));
        });
    }

    public void saveAllAsync() {
        for (final PlayerData data : this.cache.values()) {
            saveAsync(data);
        }
    }

    /**
     * Drops a cached player after their final save has completed.
     */
    public void discard(final @NotNull UUID uniqueId) {
        this.cache.remove(uniqueId);
        this.writeChains.computeIfPresent(uniqueId, (ignored, chain) -> chain.isDone() ? null : chain);
    }

    /**
     * Synchronous final flush. Only used while the plugin is disabling.
     */
    public void flush() {
        for (final PlayerData data : this.cache.values()) {
            try {
                write(data.snapshot());
            } catch (final RuntimeException exception) {
                this.plugin.getLogger().log(Level.SEVERE, "Failed to flush data for " + data.uniqueId(), exception);
            }
        }
        this.cache.clear();
        this.writeChains.clear();
    }

    private @NotNull CompletableFuture<Void> writeAsync(final @NotNull PlayerData.Snapshot snapshot) {
        final CompletableFuture<Void> future = new CompletableFuture<>();
        Bukkit.getAsyncScheduler().runNow(this.plugin, task -> {
            try {
                write(snapshot);
                future.complete(null);
            } catch (final RuntimeException exception) {
                this.plugin.getLogger().log(Level.SEVERE, "Failed to save data for " + snapshot.uniqueId(), exception);
                future.completeExceptionally(exception);
            }
        });
        return future;
    }

    private @NotNull PlayerData read(final @NotNull UUID uniqueId) {
        final File file = new File(this.directory, uniqueId + ".yml");
        if (!file.isFile()) {
            return new PlayerData(uniqueId);
        }
        final YamlConfiguration configuration = YamlConfiguration.loadConfiguration(file);
        final PlayerData data = new PlayerData(uniqueId);
        data.requestsEnabled(configuration.getBoolean("requests-enabled", true));
        data.acceptsOfflineRequests(configuration.getBoolean("accepts-offline-requests", false));
        data.dialogNotifications(configuration.getBoolean("dialog-notifications", true));

        final List<BackPoint> history = new ArrayList<>();
        final List<?> rawHistory = configuration.getList("back-history");
        if (rawHistory != null) {
            for (final Object element : rawHistory) {
                if (element instanceof Map<?, ?> map) {
                    final BackPoint point = BackPoint.deserialise(map);
                    if (point != null) {
                        history.add(point);
                    }
                }
            }
        }
        for (final BackPoint point : history) {
            data.addLastBack(point, Integer.MAX_VALUE);
        }
        return data;
    }

    private void write(final @NotNull PlayerData.Snapshot snapshot) {
        final YamlConfiguration configuration = new YamlConfiguration();
        configuration.set("requests-enabled", snapshot.requestsEnabled());
        configuration.set("accepts-offline-requests", snapshot.acceptsOfflineRequests());
        configuration.set("dialog-notifications", snapshot.dialogNotifications());

        final List<Map<String, Object>> history = new ArrayList<>(snapshot.backHistory().size());
        for (final BackPoint point : snapshot.backHistory()) {
            history.add(point.serialise());
        }
        configuration.set("back-history", history);

        final Path target = new File(this.directory, snapshot.uniqueId() + ".yml").toPath();
        try {
            final Path temporary = Files.createTempFile(this.directory.toPath(), snapshot.uniqueId() + "-", ".tmp");
            Files.writeString(temporary, configuration.saveToString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (final AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (final IOException exception) {
            throw new IllegalStateException("Could not write " + target, exception);
        }
    }

    public int cachedPlayers() {
        return this.cache.size();
    }
}
