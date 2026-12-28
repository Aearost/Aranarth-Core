package com.aearost.aranarthcore.utils;

import org.bukkit.Material;

/**
 * Provides helpers for the log and wood blocks of trees and nether fungi.
 */
public class WoodUtils {

    /**
     * Provides the block with bark on every side that matches a log or stem: wood for a log and hyphae for a nether
     * stem.
     *
     * @param type The log or stem.
     * @return The matching wood or hyphae block, or null if the type is not a log or stem.
     */
    public static Material getWoodVariant(Material type) {
        String name = type.name();
        if (name.endsWith("_LOG")) {
            return Material.matchMaterial(name.substring(0, name.length() - "_LOG".length()) + "_WOOD");
        }
        if (name.endsWith("_STEM")) {
            return Material.matchMaterial(name.substring(0, name.length() - "_STEM".length()) + "_HYPHAE");
        }
        return null;
    }

    /**
     * Provides the leaves that grow on the same tree as a log or wood block.
     *
     * @param type The log or wood block.
     * @return The matching leaves, or null if the type is not a log or wood block of a tree with leaves.
     */
    public static Material getLeavesVariant(Material type) {
        String name = type.name();
        if (!name.endsWith("_LOG") && !name.endsWith("_WOOD")) {
            return null;
        }
        return Material.matchMaterial(name.substring(0, name.lastIndexOf('_')) + "_LEAVES");
    }
}
