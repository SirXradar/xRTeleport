package com.sirxradar.xrteleport.config;

/**
 * Identifiers for every independently toggleable feature module.
 *
 * <p>The key maps directly to {@code modules.<key>} in config.yml. Module state
 * is read once on enable, because command trees are built from it.</p>
 */
public enum ModuleId {
    REQUESTS("requests"),
    BACK("back"),
    WARMUP("warmup"),
    COOLDOWN("cooldown"),
    ECONOMY("economy"),
    EFFECTS("effects"),
    DIALOGS("dialogs"),
    PLACEHOLDERS("placeholders"),
    SAFETY("safety");

    private final String key;

    ModuleId(final String key) {
        this.key = key;
    }

    public String key() {
        return this.key;
    }

    public String configPath() {
        return "modules." + this.key;
    }
}
