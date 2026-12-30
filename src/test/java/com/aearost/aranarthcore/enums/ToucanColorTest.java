package com.aearost.aranarthcore.enums;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the resource pack has everything that every Toucan color needs.
 */
class ToucanColorTest {

    private static final Path ASSETS = Path.of("src", "main", "resources", "pack", "assets");
    private static final String[] PIECES = {"body", "head", "wing_left", "wing_right", "tail"};

    /**
     * Checks that every piece of the body knows the color, where the rainbow one is what the others fall back to.
     */
    @ParameterizedTest
    @EnumSource(value = ToucanColor.class, names = "RAINBOW", mode = EnumSource.Mode.EXCLUDE)
    void everyColorHasModels(ToucanColor color) throws IOException {
        // The resource pack is not part of the repository
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        for (String piece : PIECES) {
            Path item = ASSETS.resolve(Path.of("aranarthcore", "items", "creature", "toucan", piece + ".json"));
            assertTrue(Files.readString(item).contains("\"when\": \"" + color.getModelName() + "\""), piece);
        }
    }

    /**
     * Checks that the marker has its see-through skin, and that minimaps know the icon that belongs to it.
     */
    @ParameterizedTest
    @EnumSource(ToucanColor.class)
    void everyColorHasMinimapIcon(ToucanColor color) throws IOException {
        Assumptions.assumeTrue(Files.isDirectory(ASSETS));

        String skin = "textures/entity/frog/" + color.getMarkerName() + ".png";
        assertTrue(Files.isRegularFile(ASSETS.resolve("aranarthcore").resolve(skin)));
        Path icons = ASSETS.resolve(Path.of("xaerominimap", "entity", "icon"));
        String sprite = "aranarthcore_" + color.getMarkerName() + ".png";
        assertTrue(Files.isRegularFile(icons.resolve("sprite").resolve(sprite)));
        String definition = Files.readString(icons.resolve(Path.of("definition", "minecraft", "frog.json")));
        assertTrue(definition.contains("\"aranarthcore:" + skin + "\": \"outlined_sprite:" + sprite + "\""));
    }
}
