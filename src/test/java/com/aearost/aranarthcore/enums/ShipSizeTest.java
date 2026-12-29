package com.aearost.aranarthcore.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks which size a ship gets from its block count.
 */
class ShipSizeTest {

    /**
     * Checks the smallest and biggest block count of every size.
     */
    @Test
    void sizesMatchTheirBlockCounts() {
        assertEquals(ShipSize.SMALL, ShipSize.of(1));
        assertEquals(ShipSize.SMALL, ShipSize.of(500));
        assertEquals(ShipSize.MEDIUM, ShipSize.of(501));
        assertEquals(ShipSize.MEDIUM, ShipSize.of(1000));
        assertEquals(ShipSize.LARGE, ShipSize.of(1001));
        assertEquals(ShipSize.LARGE, ShipSize.of(1500));
    }
}
