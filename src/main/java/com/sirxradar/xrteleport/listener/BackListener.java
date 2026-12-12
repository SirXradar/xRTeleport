package com.sirxradar.xrteleport.listener;

import com.sirxradar.xrteleport.config.Messages;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.service.BackService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Records death locations so a player can recover their items or return to a
 * farm after respawning.
 */
public final class BackListener implements Listener {

    private final Settings settings;
    private final Messages messages;
    private final BackService back;

    public BackListener(final @NotNull Settings settings, final @NotNull Messages messages, final @NotNull BackService back) {
        this.settings = settings;
        this.messages = messages;
        this.back = back;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(final @NotNull PlayerDeathEvent event) {
        if (!this.settings.back().recordDeaths()) {
            return;
        }
        this.back.record(event.getEntity(), event.getEntity().getLocation());
        if (this.settings.back().deathMessage()) {
            this.messages.send(event.getEntity(), "teleport.death-recorded");
        }
    }
}
