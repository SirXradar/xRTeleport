package com.sirxradar.xrteleport.config;

import com.sirxradar.xrteleport.integration.PlaceholderApiTag;
import com.sirxradar.xrteleport.xRTeleprt;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Loads messages.yml once into a flat key map and renders it through MiniMessage.
 *
 * <p>PlaceholderAPI is injected as a per-audience {@link TagResolver}, so PAPI
 * values work in every message without any command-level plumbing.</p>
 */
public final class Messages {

    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final String MISSING = "<red>Missing message key: <white>%s</white></red>";

    private final xRTeleprt plugin;
    private final Settings settings;
    private final Map<String, String> values = new ConcurrentHashMap<>();

    private volatile String prefix = "";
    private volatile boolean placeholderApi;

    public Messages(final @NotNull xRTeleprt plugin, final @NotNull Settings settings) {
        this.plugin = plugin;
        this.settings = settings;
        final File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        reload();
    }

    public void reload() {
        final File file = new File(this.plugin.getDataFolder(), "messages.yml");
        final YamlConfiguration configuration = YamlConfiguration.loadConfiguration(file);
        this.values.clear();
        for (final String key : configuration.getKeys(true)) {
            final String value = configuration.getString(key);
            if (value != null && !configuration.isConfigurationSection(key)) {
                this.values.put(key, value);
            }
        }
        this.prefix = configuration.getString("prefix", "");
        this.placeholderApi = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
    }

    public @NotNull String raw(final @NotNull String key) {
        final String value = this.values.get(key);
        if (value != null) {
            return value;
        }
        if (this.settings.general().debug()) {
            this.plugin.getLogger().warning("Missing message key: " + key);
        }
        return String.format(MISSING, key);
    }

    public void send(final @NotNull Audience audience, final @NotNull String key, final @NotNull TagResolver... resolvers) {
        audience.sendMessage(render(audience, this.prefix + raw(key), resolvers));
    }

    public void sendRaw(final @NotNull Audience audience, final @NotNull String raw, final @NotNull TagResolver... resolvers) {
        audience.sendMessage(render(audience, raw, resolvers));
    }

    public void actionBar(final @NotNull Audience audience, final @NotNull String key, final @NotNull TagResolver... resolvers) {
        audience.sendActionBar(render(audience, raw(key), resolvers));
    }

    public void title(
            final @NotNull Audience audience,
            final @NotNull String titleKey,
            final @NotNull String subtitleKey,
            final @NotNull TagResolver... resolvers
    ) {
        final Component title = render(audience, raw(titleKey), resolvers);
        final Component subtitle = render(audience, raw(subtitleKey), resolvers);
        audience.showTitle(Title.title(title, subtitle, Title.Times.times(
                Duration.ofMillis(150), Duration.ofSeconds(2), Duration.ofMillis(350))));
    }

    public @NotNull Component component(final @NotNull Audience audience, final @NotNull String key, final @NotNull TagResolver... resolvers) {
        return render(audience, raw(key), resolvers);
    }

    public @NotNull Component render(final @NotNull Audience audience, final @NotNull String raw, final @NotNull TagResolver... resolvers) {
        try {
            return MINI.deserialize(raw, withPlaceholderApi(audience, resolvers));
        } catch (final RuntimeException exception) {
            this.plugin.getLogger().log(Level.WARNING, "Failed to parse MiniMessage: " + raw, exception);
            return Component.text(raw);
        }
    }

    private @NotNull TagResolver[] withPlaceholderApi(final @NotNull Audience audience, final @NotNull TagResolver[] resolvers) {
        if (!this.placeholderApi || !(audience instanceof Player player)) {
            return resolvers;
        }
        final TagResolver[] combined = Arrays.copyOf(resolvers, resolvers.length + 1);
        combined[resolvers.length] = new PlaceholderApiTag(player);
        return combined;
    }
}
