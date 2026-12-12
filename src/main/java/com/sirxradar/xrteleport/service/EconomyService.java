package com.sirxradar.xrteleport.service;

import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.integration.VaultEconomyBridge;
import com.sirxradar.xrteleport.module.XrModule;
import com.sirxradar.xrteleport.util.Text;
import com.sirxradar.xrteleport.xRTeleprt;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Thin, nullable facade over Vault. Every call is a no-op when the module is
 * disabled, Vault is missing or no economy provider is registered, which keeps
 * the teleport pipeline free of availability checks.
 */
public final class EconomyService implements XrModule {

    private final xRTeleprt plugin;
    private final Settings settings;
    private volatile EconomyBridge bridge;
    private volatile boolean active;

    public EconomyService(final @NotNull xRTeleprt plugin, final @NotNull Settings settings) {
        this.plugin = plugin;
        this.settings = settings;
    }

    @Override
    public @NotNull ModuleId id() {
        return ModuleId.ECONOMY;
    }

    @Override
    public void enable() {
        this.active = true;
        if (this.plugin.getServer().getPluginManager().getPlugin("Vault") == null) {
            this.plugin.getLogger().info("Vault is not installed; teleport costs are inactive.");
            return;
        }
        try {
            final EconomyBridge candidate = new VaultEconomyBridge();
            if (candidate.available()) {
                this.bridge = candidate;
                this.plugin.getLogger().info("Hooked into Vault economy provider.");
            } else {
                this.plugin.getLogger().info("Vault is installed but no economy provider is registered.");
            }
        } catch (final LinkageError | RuntimeException exception) {
            this.plugin.getLogger().warning("Could not hook into Vault: " + exception.getMessage());
        }
    }

    @Override
    public void disable() {
        this.active = false;
        this.bridge = null;
    }

    public boolean available() {
        return this.active && this.bridge != null;
    }

    public double cost(final @NotNull TeleportKind kind) {
        if (!available()) {
            return 0.0D;
        }
        return this.settings.economy().cost(kind.key());
    }

    public boolean canAfford(final @NotNull Player player, final double amount) {
        if (amount <= 0.0D || !available()) {
            return true;
        }
        return this.bridge.has(player, amount);
    }

    public boolean withdraw(final @NotNull Player player, final double amount) {
        if (amount <= 0.0D || !available()) {
            return true;
        }
        return this.bridge.withdraw(player, amount);
    }

    public void deposit(final @NotNull Player player, final double amount) {
        if (amount <= 0.0D || !available()) {
            return;
        }
        this.bridge.deposit(player, amount);
    }

    public @NotNull String format(final double amount) {
        final EconomyBridge current = this.bridge;
        if (current != null) {
            return current.format(amount);
        }
        return Text.formatNumber(amount);
    }

    /**
     * Isolated Vault contract. Implemented in {@link VaultEconomyBridge} so
     * Vault classes are only loaded when the plugin is actually present.
     */
    public interface EconomyBridge {
        boolean available();

        boolean has(@NotNull Player player, double amount);

        boolean withdraw(@NotNull Player player, double amount);

        void deposit(@NotNull Player player, double amount);

        @NotNull String format(double amount);
    }
}
