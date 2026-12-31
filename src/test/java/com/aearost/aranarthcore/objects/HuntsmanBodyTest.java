package com.aearost.aranarthcore.objects;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the resource pack has everything that a Huntsman needs.
 */
class HuntsmanBodyTest {

    private static final Path ASSETS = Path.of("src", "main", "resources", "pack", "assets");

    /**
     * Checks that there is a model for every piece.
     */
    @Test
    void everyPieceHasModel() {
        // The resource pack is not part of the repository
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        for (String name : new String[]{"body", "head", "arm_left", "bow", "arm_right", "arrows", "thigh_left", "thigh_right", "shin_left", "shin_right"}) {
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "huntsman", name + ".json"))), name);
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "models", "item", "creature", "huntsman", name + ".json"))), name);
        }
    }

    /**
     * Checks that the bow and the hand have a model for every way that the body shows them.
     */
    @Test
    void bowAndHandHaveVariants() throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path items = ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "huntsman"));
        assertTrue(Files.readString(items.resolve("bow.json")).contains("\"when\": \"loose\""));
        String hand = Files.readString(items.resolve("arrows.json"));
        assertTrue(hand.contains("\"when\": \"none\"") && hand.contains("\"when\": \"one\""));
        for (String name : new String[]{"bow_loose", "hand", "one_arrow"}) {
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "models", "item", "creature", "huntsman", name + ".json"))), name);
        }
    }

    /**
     * Checks that its minimap marker has its see-through skin, and that minimaps know the icon that belongs to it.
     */
    @Test
    void markerHasMinimapIcon() throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path icons = ASSETS.resolve(Path.of("xaerominimap", "entity", "icon"));
        String definition = Files.readString(icons.resolve(Path.of("definition", "minecraft", "frog.json")));
        assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "textures", "entity", "frog", "huntsman.png"))));
        assertTrue(Files.isRegularFile(icons.resolve(Path.of("sprite", "aranarthcore_huntsman.png"))));
        assertTrue(definition.contains("\"aranarthcore:textures/entity/frog/huntsman.png\": \"outlined_sprite:aranarthcore_huntsman.png\""));
    }
}
