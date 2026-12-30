package com.aearost.aranarthcore.objects;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the resource pack has everything that the Turtle Duck and its duckling need.
 */
class TurtleDuckBodyTest {

    private static final Path ASSETS = Path.of("src", "main", "resources", "pack", "assets");

    /**
     * Checks that an adult and a duckling have a model for every piece.
     */
    @Test
    void everyPieceHasModel() {
        // The resource pack is not part of the repository
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        for (String name : new String[]{"body", "head", "leg_left", "leg_right", "baby_body", "baby_head"}) {
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "turtle_duck", name + ".json"))), name);
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "models", "item", "creature", "turtle_duck", name + ".json"))), name);
        }
    }

    /**
     * Checks that the chicken under it has its see-through skins, and that minimaps know the icons that belong to them.
     */
    @Test
    void skinsHaveMinimapIcons() throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path icons = ASSETS.resolve(Path.of("xaerominimap", "entity", "icon"));
        String definition = Files.readString(icons.resolve(Path.of("definition", "minecraft", "chicken.json")));
        for (String name : new String[]{"turtle_duck", "turtle_duck_baby"}) {
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "textures", "entity", "chicken", name + ".png"))), name);
            assertTrue(Files.isRegularFile(icons.resolve(Path.of("sprite", "aranarthcore_" + name + ".png"))), name);
            assertTrue(definition.contains("\"aranarthcore:textures/entity/chicken/" + name + ".png\": \"outlined_sprite:aranarthcore_" + name + ".png\""), name);
        }
    }
}
