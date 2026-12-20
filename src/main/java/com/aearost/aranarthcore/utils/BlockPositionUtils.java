package com.aearost.aranarthcore.utils;

import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.Objects;
import java.util.Random;

/**
 * Provides the shared ways of turning a block position into a key or tag and back, and of deciding something the same
 * way every time for a spot in a world, and of checking whether a spot is open to place something in.
 */
public class BlockPositionUtils {

    /**
     * Packs a block position into one number, used as the key of in-memory block caches.
     *
     * @param x The x of the block.
     * @param y The y of the block.
     * @param z The z of the block.
     * @return The packed position.
     */
    public static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    /**
     * Packs the position of a block into one number.
     *
     * @param block The block.
     * @return The packed position.
     */
    public static long pack(Block block) {
        return pack(block.getX(), block.getY(), block.getZ());
    }

    /**
     * Provides the block at a position packed by {@link #pack(int, int, int)}.
     *
     * @param world The world of the block.
     * @param key The packed position.
     * @return The block.
     */
    public static Block unpack(World world, long key) {
        int[] position = unpackPosition(key);
        return world.getBlockAt(position[0], position[1], position[2]);
    }

    /**
     * Provides the coordinates packed by {@link #pack(int, int, int)}, which may also be negative offsets.
     *
     * @param key The packed position.
     * @return The x, y and z.
     */
    public static int[] unpackPosition(long key) {
        int x = (int) (key >> 38);
        int z = (int) (key << 26 >> 38);
        int y = (int) (key << 52 >> 52);
        return new int[]{x, y, z};
    }

    /**
     * Provides the "x,y,z" tag of a block, as stored on entities that belong to it.
     *
     * @param block The block.
     * @return The tag.
     */
    public static String toTag(Block block) {
        return block.getX() + "," + block.getY() + "," + block.getZ();
    }

    /**
     * Provides the block an "x,y,z" tag points at.
     *
     * @param world The world of the block.
     * @param tag The tag.
     * @return The block, or null if the tag is missing or malformed.
     */
    public static Block fromTag(World world, String tag) {
        if (Objects.isNull(tag)) {
            return null;
        }
        String[] parts = tag.split(",");
        if (parts.length != 3) {
            return null;
        }
        try {
            return world.getBlockAt(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        } catch (NumberFormatException ignored) {
            // A malformed tag belongs to no block
            return null;
        }
    }

    /**
     * Provides a random that is the same every time for a spot of a world, so whatever it decides never has to be
     * saved. Each feature passes its own salt so features do not decide alike.
     *
     * @param world The world.
     * @param x The x of the spot, a block or chunk coordinate.
     * @param z The z of the spot, a block or chunk coordinate.
     * @param salt The feature's own salt.
     * @return The random for the spot.
     */
    public static Random seededRandom(World world, int x, int z, long salt) {
        return new Random(world.getSeed() ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL) ^ salt);
    }

    /**
     * Determines if something can be placed in the block: it is air or a plant that is replaced when something is
     * placed in it, but never a liquid.
     *
     * @param block The block.
     * @return True if the block is open.
     */
    public static boolean isOpenSpace(Block block) {
        return block.isEmpty() || (block.isReplaceable() && !block.isLiquid());
    }
}
