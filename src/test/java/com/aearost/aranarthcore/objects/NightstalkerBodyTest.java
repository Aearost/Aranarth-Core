package com.aearost.aranarthcore.objects;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the resource pack has everything that a Nightstalker needs.
 */
class NightstalkerBodyTest {

    private static final Path ASSETS = Path.of("src", "main", "resources", "pack", "assets");
    private static final Path CREATURE = Path.of("item", "creature", "nightstalker");

    /**
     * Checks that every piece has a model, and that its core can light up.
     */
    @Test
    void everyPieceHasModel() throws IOException {
        // The resource pack is not part of the repository
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path models = ASSETS.resolve(Path.of("aranarthcore", "models")).resolve(CREATURE);
        Path items = ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "nightstalker"));
        for (String name : new String[]{"body", "head", "jaw", "arm_left", "arm_right", "claw_left", "claw_right", "leg_left", "leg_right",
                "shin_left", "shin_right"}) {
            assertTrue(Files.isRegularFile(items.resolve(name + ".json")), name);
            assertTrue(Files.isRegularFile(models.resolve(name + ".json")), name);
        }
        assertTrue(Files.readString(items.resolve("body.json")).contains("\"when\": \"lit\""));
        assertTrue(Files.isRegularFile(models.resolve("body_lit.json")));
    }

    /**
     * Checks that its minimap marker has its see-through skin, and that minimaps know the icon that belongs to it.
     */
    @Test
    void markerHasMinimapIcon() throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path icons = ASSETS.resolve(Path.of("xaerominimap", "entity", "icon"));
        String definition = Files.readString(icons.resolve(Path.of("definition", "minecraft", "frog.json")));
        assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "textures", "entity", "frog", "nightstalker.png"))));
        assertTrue(Files.isRegularFile(icons.resolve(Path.of("sprite", "aranarthcore_nightstalker.png"))));
        assertTrue(definition.contains("\"aranarthcore:textures/entity/frog/nightstalker.png\": \"outlined_sprite:aranarthcore_nightstalker.png\""));
    }
}
