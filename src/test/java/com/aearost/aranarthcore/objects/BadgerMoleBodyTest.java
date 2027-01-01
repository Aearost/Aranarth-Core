package com.aearost.aranarthcore.objects;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the resource pack has everything that a Badger Mole needs.
 */
class BadgerMoleBodyTest {

    private static final Path ASSETS = Path.of("src", "main", "resources", "pack", "assets");
    private static final Path CREATURE = Path.of("item", "creature", "badger_mole");

    /**
     * Checks that every piece has a model, and that its head can blink.
     */
    @Test
    void everyPieceHasModel() throws IOException {
        // The resource pack is not part of the repository
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        Path models = ASSETS.resolve(Path.of("aranarthcore", "models")).resolve(CREATURE);
        Path items = ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "badger_mole"));
        for (String name : new String[]{"body", "head", "jaw", "ear_left", "ear_right", "tail", "arm_left", "arm_right", "hand_left", "hand_right",
                "leg_left", "leg_right"}) {
            assertTrue(Files.isRegularFile(items.resolve(name + ".json")), name);
            assertTrue(Files.isRegularFile(models.resolve(name + ".json")), name);
        }
        assertTrue(Files.readString(items.resolve("head.json")).contains("\"when\": \"blink\""));
        assertTrue(Files.isRegularFile(models.resolve("head_blink.json")));
    }
}
