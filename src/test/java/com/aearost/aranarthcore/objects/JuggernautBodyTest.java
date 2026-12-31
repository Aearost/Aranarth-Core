package com.aearost.aranarthcore.objects;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the resource pack has everything that a Juggernaut needs.
 */
class JuggernautBodyTest {

    private static final Path ASSETS = Path.of("src", "main", "resources", "pack", "assets");
    private static final Path CREATURE = Path.of("item", "creature", "juggernaut");

    /**
     * Checks that every piece has a model for each way that the body shows it.
     */
    @Test
    void everyPieceHasVariants() throws IOException {
        // The resource pack is not part of the repository
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path models = ASSETS.resolve(Path.of("aranarthcore", "models")).resolve(CREATURE);
        for (String name : new String[]{"body", "head", "leg_front_left", "leg_front_right", "leg_back_left", "leg_back_right"}) {
            String item = Files.readString(ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "juggernaut", name + ".json")));
            assertTrue(Files.isRegularFile(models.resolve(name + ".json")), name);
            for (String variant : new String[]{"white", "charged", "charged_white"}) {
                assertTrue(item.contains("\"when\": \"" + variant + "\""), name + " " + variant);
                assertTrue(Files.isRegularFile(models.resolve(name + "_" + variant + ".json")), name + " " + variant);
            }
        }
    }

    /**
     * Checks that the spikes that fly off have a model, and that the glow of a charged one moves.
     */
    @Test
    void spikeAndGlowExist() {
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path textures = ASSETS.resolve(Path.of("aranarthcore", "textures", "item", "creature"));
        assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "juggernaut", "shard.json"))));
        assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "models")).resolve(CREATURE).resolve("shard.json")));
        assertTrue(Files.isRegularFile(textures.resolve("juggernaut_glow.png")));
        assertTrue(Files.isRegularFile(textures.resolve("juggernaut_glow.png.mcmeta")));
    }

    /**
     * Checks that its minimap marker has its see-through skin, and that minimaps know the icon that belongs to it.
     */
    @Test
    void markerHasMinimapIcon() throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path icons = ASSETS.resolve(Path.of("xaerominimap", "entity", "icon"));
        String definition = Files.readString(icons.resolve(Path.of("definition", "minecraft", "frog.json")));
        assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "textures", "entity", "frog", "juggernaut.png"))));
        assertTrue(Files.isRegularFile(icons.resolve(Path.of("sprite", "aranarthcore_juggernaut.png"))));
        assertTrue(definition.contains("\"aranarthcore:textures/entity/frog/juggernaut.png\": \"outlined_sprite:aranarthcore_juggernaut.png\""));
    }
}
