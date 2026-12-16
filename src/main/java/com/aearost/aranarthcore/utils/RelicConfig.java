package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Loads relics.yml, which holds the tunable values (stats, ownership timers, mission targets) of the Avatar relics.
 */
public class RelicConfig {

    private static final String FILE_NAME = "relics.yml";

    private static final Set<String> warnedPaths = new HashSet<>();
    private static YamlConfiguration config = new YamlConfiguration();

    /**
     * Loads relics.yml from the plugin data folder, creating it from the bundled copy if it does not exist yet, adding
     * newly bundled keys and removing keys that are no longer bundled.
     *
     * @param plugin The plugin.
     */
    public static void load(Plugin plugin) {
        File file = new File(plugin.getDataFolder(), FILE_NAME);
        if (!file.exists()) {
            plugin.saveResource(FILE_NAME, false);
        }

        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        InputStream stream = plugin.getResource(FILE_NAME);
        if (Objects.nonNull(stream)) {
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
            loaded.setDefaults(defaults);

            boolean hasStaleKeys = false;
            for (String key : loaded.getKeys(true)) {
                if (!defaults.contains(key)) {
                    loaded.set(key, null);
                    hasStaleKeys = true;
                }
            }

            boolean hasMissingKeys = false;
            for (String key : defaults.getKeys(true)) {
                if (!defaults.isConfigurationSection(key) && !loaded.isSet(key)) {
                    hasMissingKeys = true;
                    break;
                }
            }
            if (hasMissingKeys) {
                loaded.options().copyDefaults(true);
            }
            if (hasStaleKeys || hasMissingKeys) {
                try {
                    loaded.save(file);
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().warning("Failed to update " + FILE_NAME + ": " + e.getMessage());
                }
            }
        }

        config = loaded;
        warnedPaths.clear();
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

    public static List<String> getStringList(String path) {
        checkPath(path);
        return config.getStringList(path);
    }

    public static List<Double> getDoubleList(String path) {
        checkPath(path);
        return config.getDoubleList(path);
    }

    /**
     * Logs a single warning for a path that exists in neither the server's relics.yml nor the bundled copy.
     */
    private static void checkPath(String path) {
        if (!config.contains(path) && warnedPaths.add(path)) {
            AranarthCore.getInstance().getLogger().warning("Missing value '" + path + "' in " + FILE_NAME + " - defaulting to 0");
        }
    }
}
