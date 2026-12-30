package com.aearost.aranarthcore.objects;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the resource pack has everything that the Monkey and its baby need.
 */
class MonkeyBodyTest {

    private static final Path ASSETS = Path.of("src", "main", "resources", "pack", "assets");
    private static final String[] PIECES = {"body", "head", "arm_left", "arm_right", "leg_left", "leg_right", "tail"};

    /**
     * Checks that an adult and a baby have a model for every piece.
     */
    @Test
    void everyPieceHasModel() {
        // The resource pack is not part of the repository
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        for (String piece : PIECES) {
            for (String name : new String[]{piece, "baby_" + piece}) {
                assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "monkey", name + ".json"))), name);
                assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "models", "item", "creature", "monkey", name + ".json"))), name);
            }
        }
    }

    /**
     * Checks that the marker has its see-through skin, and that minimaps know the icon that belongs to it.
     */
    @Test
    void markerHasMinimapIcon() throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "textures", "entity", "frog", "monkey.png"))));
        Path icons = ASSETS.resolve(Path.of("xaerominimap", "entity", "icon"));
        assertTrue(Files.isRegularFile(icons.resolve(Path.of("sprite", "aranarthcore_monkey.png"))));
        assertTrue(Files.readString(icons.resolve(Path.of("definition", "minecraft", "frog.json")))
                .contains("\"aranarthcore:textures/entity/frog/monkey.png\": \"outlined_sprite:aranarthcore_monkey.png\""));
    }
}
