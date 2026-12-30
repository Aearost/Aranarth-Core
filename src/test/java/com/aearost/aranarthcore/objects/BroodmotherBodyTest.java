package com.aearost.aranarthcore.objects;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the resource pack has everything that the Broodmother needs.
 */
class BroodmotherBodyTest {

    private static final Path ASSETS = Path.of("src", "main", "resources", "pack", "assets");

    /**
     * Checks that there is a model for every piece.
     */
    @Test
    void everyPieceHasModel() {
        // The resource pack is not part of the repository
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        for (String name : new String[]{"body", "head", "fang_left", "fang_right", "leg_left_1", "leg_left_2", "leg_left_3", "leg_left_4",
                "leg_right_1", "leg_right_2", "leg_right_3", "leg_right_4"}) {
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "broodmother", name + ".json"))), name);
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "models", "item", "creature", "broodmother", name + ".json"))), name);
        }
    }

    /**
     * Checks that her minimap marker has its see-through skin, and that minimaps know the icon that belongs to it.
     */
    @Test
    void markerHasMinimapIcon() throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path icons = ASSETS.resolve(Path.of("xaerominimap", "entity", "icon"));
        String definition = Files.readString(icons.resolve(Path.of("definition", "minecraft", "frog.json")));
        assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "textures", "entity", "frog", "broodmother.png"))));
        assertTrue(Files.isRegularFile(icons.resolve(Path.of("sprite", "aranarthcore_broodmother.png"))));
        assertTrue(definition.contains("\"aranarthcore:textures/entity/frog/broodmother.png\": \"outlined_sprite:aranarthcore_broodmother.png\""));
    }
}
