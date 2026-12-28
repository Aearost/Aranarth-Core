package com.aearost.aranarthcore.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the chance for chi strikes to chiblock.
 */
class ChiBlockUtilsTest {

    /**
     * Checks that ProjectKorra's roll and the added roll together chiblock exactly as often as the wanted chance.
     */
    @Test
    void bothRollsAddUpToTheWantedChance() {
        double secondRoll = ChiBlockUtils.getMissingChance(20.0, 35.0);
        assertEquals(0.35, 0.2 + 0.8 * secondRoll, 1e-9);
    }

    /**
     * Checks that a chance below the normal one never becomes a negative roll.
     */
    @Test
    void lowerChanceNeverRolls() {
        assertEquals(0.0, ChiBlockUtils.getMissingChance(20.0, 10.0));
    }
}
