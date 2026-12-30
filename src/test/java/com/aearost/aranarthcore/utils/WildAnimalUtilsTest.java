package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.enums.WildHabitat;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the extra wildlife follows the months.
 */
class WildAnimalUtilsTest {

    /**
     * Checks the limit of every kind of month, which has to stay from 20 to 60.
     */
    @Test
    void jungleLimitsFollowTheMonths() {
        assertEquals(60, getLimit(WildHabitat.JUNGLE, Month.FAUNIVOR));
        assertEquals(45, getLimit(WildHabitat.JUNGLE, Month.FOLLIVOR));
        assertEquals(38, getLimit(WildHabitat.JUNGLE, Month.SOLARVOR));
        assertEquals(34, getLimit(WildHabitat.JUNGLE, Month.AESTIVOR));
        assertEquals(30, getLimit(WildHabitat.JUNGLE, Month.FLORIVOR));
        assertEquals(25, getLimit(WildHabitat.JUNGLE, Month.IGNIVOR));
        assertEquals(23, getLimit(WildHabitat.JUNGLE, Month.GLACIVOR));
        assertEquals(22, getLimit(WildHabitat.JUNGLE, Month.OBSCURVOR));
        assertEquals(20, getLimit(WildHabitat.JUNGLE, Month.FRIGORVOR));
        for (Month month : Month.values()) {
            assertTrue(getLimit(WildHabitat.JUNGLE, month) >= 20 && getLimit(WildHabitat.JUNGLE, month) <= 60, month.name());
        }
    }

    /**
     * Checks that the smaller habitats follow the months in the same way.
     */
    @Test
    void smallerHabitatsFollowTheMonths() {
        for (WildHabitat habitat : new WildHabitat[]{WildHabitat.SWAMP, WildHabitat.SAVANNA}) {
            assertEquals(30, getLimit(habitat, Month.FAUNIVOR));
            assertEquals(15, getLimit(habitat, Month.FLORIVOR));
            assertEquals(10, getLimit(habitat, Month.FRIGORVOR));
        }
        assertEquals(16, getLimit(WildHabitat.RIVER, Month.FAUNIVOR));
        assertEquals(8, getLimit(WildHabitat.RIVER, Month.FLORIVOR));
        assertEquals(5, getLimit(WildHabitat.RIVER, Month.FRIGORVOR));
    }

    private static int getLimit(WildHabitat habitat, Month month) {
        return WildAnimalUtils.getMaxNearby(habitat.getAnimalLimit(), month.getAnimalSpawnMultiplier());
    }
}
