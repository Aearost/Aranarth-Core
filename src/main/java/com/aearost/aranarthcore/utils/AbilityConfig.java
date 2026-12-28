package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Loads abilities.yml, which holds the tunable values (damage, cooldowns, ranges, durations, etc.) of every AranarthCore ability.
 */
public class AbilityConfig {

    private static final String FILE_NAME = "abilities.yml";

    private static YamlConfiguration config = new YamlConfiguration();
    private static final Set<String> warnedPaths = new HashSet<>();

    /**
     * Loads abilities.yml from the plugin data folder, creating it from the bundled copy if it does not exist yet.
     */
    public static void load(Plugin plugin) {
        config = ConfigFileUtils.loadMerged(plugin, FILE_NAME, true);
        warnedPaths.clear();
    }

    /**
     * Checks whether a value exists at the path, in either the server's abilities.yml or the bundled copy.
     *
     * @param path The path to check.
     * @return True if a value exists at the path.
     */
    public static boolean contains(String path) {
        return config.contains(path);
    }

    public static double getDouble(String path) {
        checkPath(path);
        return config.getDouble(path);
    }

    public static long getLong(String path) {
        checkPath(path);
        return config.getLong(path);
    }

    public static int getInt(String path) {
        checkPath(path);
        return config.getInt(path);
    }

    public static boolean getBoolean(String path) {
        checkPath(path);
        return config.getBoolean(path);
    }

    /**
     * Provides the text at the path.
     *
     * @param path The path of the value.
     * @return The text, or an empty string if there is none.
     */
    public static String getString(String path) {
        checkPath(path);
        // Passing a fallback to the config itself would skip the bundled copy
        return Objects.requireNonNullElse(config.getString(path), "");
    }

    /**
     * Logs a single warning for a path that exists in neither the server's abilities.yml nor the bundled copy.
     */
    private static void checkPath(String path) {
        if (!config.contains(path) && warnedPaths.add(path)) {
            AranarthCore.getInstance().getLogger().warning("Missing value '" + path + "' in " + FILE_NAME + " - defaulting to 0");
        }
    }
}
