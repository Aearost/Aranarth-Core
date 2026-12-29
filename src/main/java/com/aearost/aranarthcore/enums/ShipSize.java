package com.aearost.aranarthcore.enums;

/**
 * Represents how big a player's ship is, which decides how it sails and what it does to ice.
 */
public enum ShipSize {
    /** The nimblest ship. It gets up to speed the quickest, but ice stops it. */
    SMALL(500, 0.75, 25, "ship.size_small"),
    /** The fastest ship. It plows through ice, but every block of it costs speed. */
    MEDIUM(1000, 0.95, 50, "ship.size_medium"),
    /** The slowest ship. It crushes ice without slowing down. */
    LARGE(Integer.MAX_VALUE, 0.65, 100, "ship.size_large");

    private final int maxBlocks;
    private final double maxSpeed;
    private final int accelerationTicks;
    private final String langKey;

    ShipSize(int maxBlocks, double maxSpeed, int accelerationTicks, String langKey) {
        this.maxBlocks = maxBlocks;
        this.maxSpeed = maxSpeed;
        this.accelerationTicks = accelerationTicks;
        this.langKey = langKey;
    }

    /**
     * Provides the size of a ship made of the given number of blocks.
     *
     * @param blockCount How many blocks the ship is made of.
     * @return The size.
     */
    public static ShipSize of(int blockCount) {
        for (ShipSize size : values()) {
            if (blockCount <= size.maxBlocks) {
                return size;
            }
        }
        return LARGE;
    }

    /**
     * Provides the top speed of the ship. A vanilla boat sails at 0.4.
     *
     * @return The blocks per tick the ship sails at full sail.
     */
    public double getMaxSpeed() {
        return maxSpeed;
    }

    /**
     * Provides how long the ship takes to reach full sail from a standstill. It brakes twice as fast.
     *
     * @return The ticks the ship takes.
     */
    public int getAccelerationTicks() {
        return accelerationTicks;
    }

    public String getLangKey() {
        return langKey;
    }
}
