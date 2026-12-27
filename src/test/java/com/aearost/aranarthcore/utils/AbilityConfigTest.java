package com.aearost.aranarthcore.utils;

import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests that abilities.yml falls back on the bundled values.
 */
class AbilityConfigTest {

    @Test
    void newKeysCanBeReadRightAfterAnUpdate(@TempDir Path dataFolder) throws IOException {
        // A server's file from before the motions were added
        Files.writeString(dataFolder.resolve("abilities.yml"), "Jolt:\n  Damage: 1.5\n");
        Plugin plugin = mock(Plugin.class);
        when(plugin.getDataFolder()).thenReturn(dataFolder.toFile());
        when(plugin.getResource(anyString())).thenAnswer(call -> AbilityConfig.class.getResourceAsStream("/" + call.getArgument(0)));

        AbilityConfig.load(plugin);

        assertEquals(1.5, AbilityConfig.getDouble("Jolt.Damage"));
        assertEquals("PUNCH", AbilityConfig.getString("Jolt.Motion"));
    }
}
