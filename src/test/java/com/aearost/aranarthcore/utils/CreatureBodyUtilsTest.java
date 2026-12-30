package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.Month;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks how many monsters may wear a body.
 */
class CreatureBodyUtilsTest {

    /**
     * Checks that the limit follows the months, and that events cannot take every look away or cost players too many frames.
     */
    @Test
    void monsterLimitFollowsMonths() {
        assertEquals(20, CreatureBodyUtils.getMonsterLimit(Month.FLORIVOR.getMonsterSpawnMultiplier()));
        assertEquals(10, CreatureBodyUtils.getMonsterLimit(Month.ARDORVOR.getMonsterSpawnMultiplier()));
        assertEquals(33, CreatureBodyUtils.getMonsterLimit(Month.FRIGORVOR.getMonsterSpawnMultiplier()));
        assertEquals(10, CreatureBodyUtils.getMonsterLimit(0.05));
        assertEquals(40, CreatureBodyUtils.getMonsterLimit(4));
    }
}
