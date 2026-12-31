package com.aearost.aranarthcore.utils;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks when a look counts as staring at a Nightstalker, and whom it sees itself.
 */
class NightstalkerUtilsTest {

    /**
     * Checks that a look has to be more exact the further away its face is.
     */
    @Test
    void staringNeedsExactLook() {
        assertTrue(NightstalkerUtils.isLookingAlong(new Vector(0, 0, 1), new Vector(0, 0, 60)));
        assertTrue(NightstalkerUtils.isLookingAlong(new Vector(0, 0, 1), new Vector(0.2, 0, 3)));
        assertFalse(NightstalkerUtils.isLookingAlong(new Vector(0, 0, 1), new Vector(4, 0, 60)));
        assertFalse(NightstalkerUtils.isLookingAlong(new Vector(0, 0, -1), new Vector(0, 0, 5)));
        assertFalse(NightstalkerUtils.isLookingAlong(new Vector(0, 0, 1), new Vector()));
    }

    /**
     * Checks that it sees whoever is roughly ahead of it, but nobody at its side or behind it.
     */
    @Test
    void sightIsOnlyAhead() {
        Vector look = new Vector(0, 0, 1);
        assertTrue(NightstalkerUtils.isInView(look, new Vector(0, -2, 10)));
        assertTrue(NightstalkerUtils.isInView(look, new Vector(8, 0, 5)));
        assertFalse(NightstalkerUtils.isInView(look, new Vector(10, 0, 5)));
        assertFalse(NightstalkerUtils.isInView(look, new Vector(0, 0, -3)));
    }
}
