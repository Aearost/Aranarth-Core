package com.aearost.aranarthcore.enums;

import java.util.Objects;

/**
 * Represents a group of bending stats that scales with the player's rank, each of which the player can turn off.
 */
public enum RankBoost {
    DAMAGE(false),
    COOLDOWN(true),
    RANGE(false),
    RADIUS(false),
    SPEED(false),
    DURATION(false),
    CHARGE_TIME(true),
    KNOCKBACK(false);

    private final boolean isLowerBetter;

    RankBoost(boolean isLowerBetter) {
        this.isLowerBetter = isLowerBetter;
    }

    /**
     * Provides the RankBoost matching the ID, ignoring case.
     *
     * @param id The ID of the boost.
     * @return The matching RankBoost, or null if there is none.
     */
    public static RankBoost fromId(String id) {
        if (Objects.isNull(id)) {
            return null;
        }

        for (RankBoost boost : values()) {
            if (boost.getId().equalsIgnoreCase(id.trim())) {
                return boost;
            }
        }
        return null;
    }

    /**
     * Provides the ID that players type, that is saved with their toggles, and that ends the boost's lang key.
     *
     * @return The ID, such as {@code chargetime}.
     */
    public String getId() {
        return name().toLowerCase().replace("_", "");
    }

    public boolean isLowerBetter() {
        return isLowerBetter;
    }
}
