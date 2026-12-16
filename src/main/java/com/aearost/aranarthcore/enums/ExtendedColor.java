package com.aearost.aranarthcore.enums;

import java.util.Objects;

/**
 * Represents the extra color codes beyond the vanilla &0-&f, available to players with hex chat. Each letter holds a
 * pair of shades, where the lowercase code is the lighter shade and the uppercase code is the darker one.
 */
public enum ExtendedColor {

    LIME('g', "#A8E61D"),
    MOSS('G', "#6B8E23"),
    SEAFOAM('j', "#71EEB8"),
    EMERALD('J', "#17DD62"),
    SKY('y', "#87CEEB"),
    COBALT('Y', "#0047AB"),
    SLATE('z', "#708090"),
    CHARCOAL('Z', "#36454F"),
    LAVENDER('v', "#B497E7"),
    GRAPE('V', "#6F2DA8"),
    CHERRY_BLOSSOM('p', "#FFB7C5"),
    PLUM('P', "#8E4585"),
    SALMON('s', "#FA8072"),
    RASPBERRY('S', "#E30B5C"),
    TANGERINE('t', "#FF8C1A"),
    CORAL('T', "#FF7F50"),
    AMBER('u', "#FFBF00"),
    CARAMEL('U', "#C68E3F"),
    CREAM('w', "#FFF5D6"),
    SAND('W', "#C2B280"),
    COCOA('h', "#7B4A2A"),
    COFFEE('H', "#4B3621");

    private final char code;
    private final String hex;

    ExtendedColor(char code, String hex) {
        this.code = code;
        this.hex = hex;
    }

    /**
     * Provides the extended color for a code character, matching its case exactly.
     *
     * @param code The character that follows the {@code &}.
     * @return The extended color, or null if the character is not an extended color code.
     */
    public static ExtendedColor fromCode(char code) {
        for (ExtendedColor color : values()) {
            if (color.code == code) {
                return color;
            }
        }
        return null;
    }

    /**
     * Provides whether a character is an extended color code, matching its case exactly.
     *
     * @param code The character that follows the {@code &}.
     * @return True if the character is an extended color code.
     */
    public static boolean isCode(char code) {
        return Objects.nonNull(fromCode(code));
    }

    public char getCode() {
        return code;
    }

    public String getHex() {
        return hex;
    }
}
