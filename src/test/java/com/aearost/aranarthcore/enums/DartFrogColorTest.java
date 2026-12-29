package com.aearost.aranarthcore.enums;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks that every Dart Frog color has a texture in the resource pack.
 */
class DartFrogColorTest {

    /**
     * Checks that the texture has the size of the vanilla frog texture.
     */
    @ParameterizedTest
    @EnumSource(DartFrogColor.class)
    void everyColorHasTexture(DartFrogColor color) throws IOException {
        Path folder = Path.of("src", "main", "resources", "pack", "assets", "aranarthcore", "textures", "entity", "frog");
        // The resource pack is not part of the repository
        Assumptions.assumeTrue(Files.isDirectory(folder));

        BufferedImage texture = ImageIO.read(folder.resolve(color.getVariantName() + ".png").toFile());
        assertEquals(48, texture.getWidth());
        assertEquals(48, texture.getHeight());
    }
}
