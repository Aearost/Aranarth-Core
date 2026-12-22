package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Loads the YAML files of the plugin data folder and keeps their keys up to date with the bundled copies.
 */
public class ConfigFileUtils {

    /**
     * Loads a file from the plugin data folder, creating it from the bundled copy if it does not exist yet and adding
     * newly bundled keys to it. Existing values are never changed.
     *
     * @param plugin The plugin.
     * @param fileName The name of the file.
     * @param isRemovingStaleKeys True to also remove the keys that are no longer bundled.
     * @return The loaded configuration, which falls back on the bundled values.
     */
    public static YamlConfiguration loadMerged(Plugin plugin, String fileName, boolean isRemovingStaleKeys) {
        File file = new File(plugin.getDataFolder(), fileName);
        if (!file.exists()) {
            plugin.saveResource(fileName, false);
        }

        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        InputStream stream = plugin.getResource(fileName);
        if (Objects.isNull(stream)) {
            return loaded;
        }

        YamlConfiguration defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        loaded.setDefaults(defaults);

        boolean hasStaleKeys = isRemovingStaleKeys && removeStaleKeys(loaded, defaults);
        boolean hasMissingKeys = hasMissingKeys(loaded, defaults);
        if (hasMissingKeys) {
            loaded.options().copyDefaults(true);
        }
        if (hasStaleKeys || hasMissingKeys) {
            try {
                loaded.save(file);
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().warning("Failed to update " + fileName + ": " + e.getMessage());
            }
        }
        return loaded;
    }

    private static boolean removeStaleKeys(YamlConfiguration loaded, YamlConfiguration defaults) {
        boolean hasStaleKeys = false;
        for (String key : loaded.getKeys(true)) {
            if (!defaults.contains(key)) {
                loaded.set(key, null);
                hasStaleKeys = true;
            }
        }
        return hasStaleKeys;
    }

    private static boolean hasMissingKeys(YamlConfiguration loaded, YamlConfiguration defaults) {
        for (String key : defaults.getKeys(true)) {
            if (!defaults.isConfigurationSection(key) && !loaded.isSet(key)) {
                return true;
            }
        }
        return false;
    }
}
