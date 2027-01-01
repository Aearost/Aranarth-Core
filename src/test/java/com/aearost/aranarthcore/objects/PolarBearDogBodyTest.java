package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.BadgerMoleUtils;
import com.aearost.aranarthcore.utils.FlyingBisonUtils;
import com.aearost.aranarthcore.utils.PolarBearDogUtils;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the resource pack has everything that a Polar Bear Dog needs, and that all mounts with a body have a minimap icon.
 */
class PolarBearDogBodyTest {

    private static final Path ASSETS = Path.of("src", "main", "resources", "pack", "assets");
    private static final Path CREATURE = Path.of("item", "creature", "polar_bear_dog");

    /**
     * Checks that every piece has a model, and that its head can blink.
     */
    @Test
    void everyPieceHasModel() throws IOException {
        // The resource pack is not part of the repository
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path models = ASSETS.resolve(Path.of("aranarthcore", "models")).resolve(CREATURE);
        Path items = ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "polar_bear_dog"));
        for (String name : new String[]{"body", "head", "jaw", "ear_left", "ear_right", "tail", "leg_front_left", "leg_front_right",
                "leg_back_left", "leg_back_right"}) {
            assertTrue(Files.isRegularFile(items.resolve(name + ".json")), name);
            assertTrue(Files.isRegularFile(models.resolve(name + ".json")), name);
        }
        assertTrue(Files.readString(items.resolve("head.json")).contains("\"when\": \"blink\""));
        assertTrue(Files.isRegularFile(models.resolve("head_blink.json")));
    }

    /**
     * Checks that the minimap markers have their see-through skin, and that minimaps know the icon that belongs to them.
     */
    @Test
    void markersHaveMinimapIcon() throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path icons = ASSETS.resolve(Path.of("xaerominimap", "entity", "icon"));
        String definition = Files.readString(icons.resolve(Path.of("definition", "minecraft", "frog.json")));
        for (String marker : new String[]{PolarBearDogUtils.MARKER_NAME, BadgerMoleUtils.MARKER_NAME, FlyingBisonUtils.MARKER_NAME}) {
            assertTrue(Files.isRegularFile(ASSETS.resolve(Path.of("aranarthcore", "textures", "entity", "frog", marker + ".png"))), marker);
            assertTrue(Files.isRegularFile(icons.resolve(Path.of("sprite", "aranarthcore_" + marker + ".png"))), marker);
            String entry = "\"aranarthcore:textures/entity/frog/" + marker + ".png\": \"outlined_sprite:aranarthcore_" + marker + ".png\"";
            assertTrue(definition.contains(entry), marker);
        }
    }
}
