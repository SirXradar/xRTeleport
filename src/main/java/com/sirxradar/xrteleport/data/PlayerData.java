package com.sirxradar.xrteleport.data;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Mutable session state for one player. All mutation happens on the server
 * thread; persistence works from immutable {@link Snapshot}s so async writes
 * can never observe a half-updated deque.
 */
public final class PlayerData {

    private final UUID uniqueId;
    private final Deque<BackPoint> backHistory = new ArrayDeque<>();

    private boolean requestsEnabled = true;
    private boolean acceptsOfflineRequests = false;
    private boolean dialogNotifications = true;

    public PlayerData(final @NotNull UUID uniqueId) {
        this.uniqueId = uniqueId;
    }

    public @NotNull UUID uniqueId() {
        return this.uniqueId;
    }

    public boolean requestsEnabled() {
        return this.requestsEnabled;
    }

    public void requestsEnabled(final boolean value) {
        this.requestsEnabled = value;
    }

    public boolean acceptsOfflineRequests() {
        return this.acceptsOfflineRequests;
    }

    public void acceptsOfflineRequests(final boolean value) {
        this.acceptsOfflineRequests = value;
    }

    public boolean dialogNotifications() {
        return this.dialogNotifications;
    }

    public void dialogNotifications(final boolean value) {
        this.dialogNotifications = value;
    }

    public void pushBack(final @NotNull BackPoint point, final int maximum) {
        this.backHistory.addFirst(point);
        while (this.backHistory.size() > maximum) {
            this.backHistory.removeLast();
        }
    }

    public @Nullable BackPoint peekBack() {
        return this.backHistory.peekFirst();
    }

    public @Nullable BackPoint pollBack() {
        return this.backHistory.pollFirst();
    }

    public void restoreBack(final @NotNull BackPoint point) {
        this.backHistory.addFirst(point);
    }

    public void addLastBack(final @NotNull BackPoint point, final int maximum) {
        this.backHistory.addLast(point);
        while (this.backHistory.size() > maximum) {
            this.backHistory.removeLast();
        }
    }

    public void trimBack(final int maximum) {
        while (this.backHistory.size() > Math.max(1, maximum)) {
            this.backHistory.removeLast();
        }
    }

    public int backCount() {
        return this.backHistory.size();
    }

    public void clearBack() {
        this.backHistory.clear();
    }

    public @NotNull Snapshot snapshot() {
        return new Snapshot(
                this.uniqueId,
                this.requestsEnabled,
                this.acceptsOfflineRequests,
                this.dialogNotifications,
                List.copyOf(this.backHistory)
        );
    }

    public record Snapshot(
            @NotNull UUID uniqueId,
            boolean requestsEnabled,
            boolean acceptsOfflineRequests,
            boolean dialogNotifications,
            @NotNull List<BackPoint> backHistory
    ) {
    }
}
