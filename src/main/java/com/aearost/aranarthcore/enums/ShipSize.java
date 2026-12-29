package com.aearost.aranarthcore.enums;

/**
 * Represents how big a player's ship is, which decides how it sails and what it does to ice.
 */
public enum ShipSize {
    /** The nimblest ship. It gets up to speed the quickest, but ice stops it. */
    SMALL(500, 0.75, 25, 0.8F, 0.7F, "ship.size_small"),
    /** The fastest ship. It plows through ice, but every block of it costs speed. */
    MEDIUM(1000, 0.95, 50, 0.65F, 0.6F, "ship.size_medium"),
    /** The slowest ship. It crushes ice without slowing down. */
    LARGE(Integer.MAX_VALUE, 0.65, 100, 0.5F, 0.5F, "ship.size_large");

    private final int maxBlocks;
    private final double maxSpeed;
    private final int accelerationTicks;
    private final float hullPitch;
    private final float wavePitch;
    private final String langKey;

    ShipSize(int maxBlocks, double maxSpeed, int accelerationTicks, float hullPitch, float wavePitch, String langKey) {
        this.maxBlocks = maxBlocks;
        this.maxSpeed = maxSpeed;
        this.accelerationTicks = accelerationTicks;
        this.hullPitch = hullPitch;
        this.wavePitch = wavePitch;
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

    /**
     * Provides how deep the water washing along the hull sounds. Bigger ships sound deeper.
     *
     * @return The lowest pitch of the sound, where 0.5 is the deepest the game can play.
     */
    public float getHullPitch() {
        return hullPitch;
    }

    /**
     * Provides how deep the waves breaking on the bow sound. Bigger ships sound deeper.
     *
     * @return The lowest pitch of the sound, where 0.5 is the deepest the game can play.
     */
    public float getWavePitch() {
        return wavePitch;
    }

    public String getLangKey() {
        return langKey;
    }
}
