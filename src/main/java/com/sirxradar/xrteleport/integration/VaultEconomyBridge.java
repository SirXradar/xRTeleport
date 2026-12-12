package com.sirxradar.xrteleport.integration;

import com.sirxradar.xrteleport.service.EconomyService;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Vault implementation of {@link EconomyService.EconomyBridge}.
 *
 * <p>This class must never be loaded unless Vault is present.</p>
 */
public final class VaultEconomyBridge implements EconomyService.EconomyBridge {

    private final Economy economy;

    public VaultEconomyBridge() {
        final RegisteredServiceProvider<Economy> registration =
                Bukkit.getServicesManager().getRegistration(Economy.class);
        this.economy = registration == null ? null : registration.getProvider();
    }

    @Override
    public boolean available() {
        return this.economy != null;
    }

    @Override
    public boolean has(final @NotNull Player player, final double amount) {
        return this.economy != null && this.economy.has(player, amount);
    }

    @Override
    public boolean withdraw(final @NotNull Player player, final double amount) {
        if (this.economy == null) {
            return false;
        }
        return successful(this.economy.withdrawPlayer(player, amount));
    }

    @Override
    public void deposit(final @NotNull Player player, final double amount) {
        if (this.economy != null) {
            this.economy.depositPlayer(player, amount);
        }
    }

    @Override
    public @NotNull String format(final double amount) {
        return this.economy == null ? Double.toString(amount) : this.economy.format(amount);
    }

    private static boolean successful(final @Nullable EconomyResponse response) {
        return response != null && response.transactionSuccess();
    }
}
