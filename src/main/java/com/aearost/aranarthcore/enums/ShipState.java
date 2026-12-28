package com.aearost.aranarthcore.enums;

/**
 * Used to track where the blocks of a player's ship are while its save file exists.
 */
public enum ShipState {
    /** The ship is sailing, so its blocks exist only in its save file. */
    SAILING,
    /** The ship was parked back into blocks, and its save file is kept until the world has surely saved them. */
    PARKED,
    /** The ship could not be parked when it had to stop sailing, so its owner must summon it back onto the water. */
    STORED
}
