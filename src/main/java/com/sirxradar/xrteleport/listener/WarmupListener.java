package com.sirxradar.xrteleport.listener;

import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.service.WarmupService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Cancels warmups on damage and on external teleports, closing the two common
 * ways a warmup could otherwise be abused to escape combat.
 */
public final class WarmupListener implements Listener {

    private final Settings settings;
    private final WarmupService warmups;

    public WarmupListener(final @NotNull Settings settings, final @NotNull WarmupService warmups) {
        this.settings = settings;
        this.warmups = warmups;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(final @NotNull EntityDamageEvent event) {
        if (!this.settings.warmup().cancelOnDamage() || !(event.getEntity() instanceof Player player)) {
            return;
        }
        this.warmups.cancelDamage(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExternalTeleport(final @NotNull PlayerTeleportEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN
                || event.getCause() == PlayerTeleportEvent.TeleportCause.UNKNOWN) {
            return;
        }
        if (this.warmups.isWarming(event.getPlayer())) {
            this.warmups.cancel(event.getPlayer(), "teleport.cancelled-generic");
        }
    }
}
