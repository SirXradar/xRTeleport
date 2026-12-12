package com.sirxradar.xrteleport.service;

import com.sirxradar.xrteleport.config.Messages;
import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.module.XrModule;
import com.sirxradar.xrteleport.util.Schedulers;
import com.sirxradar.xrteleport.xRTeleprt;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Data-driven audio/visual feedback. Every profile is optional; missing
 * fields simply skip that part of the effect.
 */
public final class EffectsService implements XrModule {

    private final xRTeleprt plugin;
    private final Messages messages;
    private final Map<String, EffectProfile> profiles = new HashMap<>();
    private volatile boolean active;

    public EffectsService(final @NotNull xRTeleprt plugin, final @NotNull Messages messages) {
        this.plugin = plugin;
        this.messages = messages;
    }

    @Override
    public @NotNull ModuleId id() {
        return ModuleId.EFFECTS;
    }

    @Override
    public void enable() {
        this.active = true;
        reload();
    }

    @Override
    public void disable() {
        this.active = false;
    }

    @Override
    public void reload() {
        this.profiles.clear();
        final ConfigurationSection section = this.plugin.getConfig().getConfigurationSection("effects");
        if (section == null) {
            return;
        }
        for (final String key : section.getKeys(false)) {
            final ConfigurationSection profile = section.getConfigurationSection(key);
            if (profile == null) {
                continue;
            }
            final String particleName = profile.getString("particle");
            Particle particle = null;
            if (particleName != null && !particleName.isBlank()) {
                try {
                    particle = Registry.PARTICLE_TYPE.get(NamespacedKey.minecraft(particleName.toLowerCase(Locale.ROOT)));
                } catch (final IllegalArgumentException exception) {
                    particle = null;
                }
                if (particle == null) {
                    this.plugin.getLogger().warning("Unknown particle in effects." + key + ": " + particleName);
                }
            }
            this.profiles.put(key, new EffectProfile(
                    profile.getString("sound"),
                    (float) profile.getDouble("volume", 0.7D),
                    (float) profile.getDouble("pitch", 1.0D),
                    particle,
                    Math.max(1, profile.getInt("particle-count", 16)),
                    profile.getString("title"),
                    profile.getString("subtitle")
            ));
        }
    }

    public void play(final @NotNull String key, final @NotNull Player player, final @NotNull TagResolver... resolvers) {
        if (!this.active) {
            return;
        }
        final EffectProfile profile = this.profiles.get(key);
        if (profile == null) {
            return;
        }
        // Particles and location reads belong to the player's region on Folia.
        Schedulers.runFor(this.plugin, player, () -> playNow(profile, player, resolvers));
    }

    private void playNow(
            final @NotNull EffectProfile profile,
            final @NotNull Player player,
            final @NotNull TagResolver... resolvers
    ) {
        final Location location = player.getLocation();

        if (profile.sound() != null && !profile.sound().isBlank()) {
            player.playSound(location, profile.sound(), profile.volume(), profile.pitch());
        }
        if (profile.particle() != null) {
            player.spawnParticle(profile.particle(), location.clone().add(0.0D, 1.0D, 0.0D),
                    profile.particleCount(), 0.35D, 0.65D, 0.35D, 0.02D);
        }
        if (profile.title() != null) {
            final Component title = this.messages.render(player, profile.title(), resolvers);
            final Component subtitle = profile.subtitle() == null
                    ? Component.empty()
                    : this.messages.render(player, profile.subtitle(), resolvers);
            player.showTitle(Title.title(title, subtitle, Title.Times.times(
                    Duration.ofMillis(100), Duration.ofSeconds(2), Duration.ofMillis(300))));
        }
    }

    private record EffectProfile(
            @Nullable String sound,
            float volume,
            float pitch,
            @Nullable Particle particle,
            int particleCount,
            @Nullable String title,
            @Nullable String subtitle
    ) {
    }
}
