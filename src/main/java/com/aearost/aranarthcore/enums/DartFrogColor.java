package com.aearost.aranarthcore.enums;

import java.util.Locale;

/**
 * Represents the colors a Dart Frog can have, each being a frog variant of the server datapack with its own texture.
 */
public enum DartFrogColor {

    BLUE,
    RED,
    GREEN,
    YELLOW,
    VIOLET;

    /**
     * Provides the name shared by the color's frog variant and its texture. It is saved with every frog in the world.
     *
     * @return The name, such as {@code dart_frog_blue}.
     */
    public String getVariantName() {
        return "dart_frog_" + name().toLowerCase(Locale.ROOT);
    }
}
