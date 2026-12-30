package com.aearost.aranarthcore.objects;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the resource pack has everything that the Flying Boar and its piglet need.
 */
class FlyingBoarBodyTest {

    private static final Path ASSETS = Path.of("src", "main", "resources", "pack", "assets");

    /**
     * Checks that an adult and a piglet have a model for every piece.
     */
    @Test
    void everyPieceHasModel() {
        // The resource pack is not part of the repository
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        for (String name : new String[]{"body", "head", "wing_left", "wing_right", "leg_front_left", "leg_front_right", "leg_back_left",
                "leg_back_right", "baby_body", "baby_head", "baby_wing_left", "baby_wing_right", "baby_legs_front", "baby_legs_back"}) {
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "flying_boar", name + ".json"))), name);
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "models", "item", "creature", "flying_boar", name + ".json"))), name);
        }
    }

    /**
     * Checks that the pig under it has its see-through skins, and that minimaps know the icons that belong to them.
     */
    @Test
    void skinsHaveMinimapIcons() throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path icons = ASSETS.resolve(Path.of("xaerominimap", "entity", "icon"));
        String definition = Files.readString(icons.resolve(Path.of("definition", "minecraft", "pig.json")));
        for (String name : new String[]{"flying_boar", "flying_boar_baby"}) {
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "textures", "entity", "pig", name + ".png"))), name);
            assertTrue(Files.isRegularFile(icons.resolve(Path.of("sprite", "aranarthcore_" + name + ".png"))), name);
            assertTrue(definition.contains("\"aranarthcore:textures/entity/pig/" + name + ".png%false\": \"outlined_sprite:aranarthcore_" + name + ".png\""), name);
        }
    }
}
