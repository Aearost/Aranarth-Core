package com.aearost.aranarthcore.enums;

import java.util.Locale;

/**
 * Represents the colors a Toucan can have, each with its own textures for the body and the minimap icon.
 */
public enum ToucanColor {

    RAINBOW,
    ORANGE,
    EMERALD,
    SUNSET,
    SKY;

    /**
     * Provides the name of the color in the models of the resource pack.
     *
     * @return The name, such as {@code rainbow}.
     */
    public String getModelName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Provides the name of the frog variant that marks a Toucan of this color on minimaps.
     *
     * @return The name, such as {@code toucan_rainbow}.
     */
    public String getMarkerName() {
        return "toucan_" + getModelName();
    }
}
