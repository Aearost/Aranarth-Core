package com.aearost.aranarthcore.utils;

import org.bukkit.block.Biome;

import java.util.Set;

/**
 * Provides the groups of biomes that several features share.
 */
public class BiomeUtils {

    /** Every type of jungle. */
    public static final Set<Biome> JUNGLES = Set.of(Biome.JUNGLE, Biome.SPARSE_JUNGLE, Biome.BAMBOO_JUNGLE);
    /** Every type of swamp. */
    public static final Set<Biome> SWAMPS = Set.of(Biome.SWAMP, Biome.MANGROVE_SWAMP);
    /** Every river that is not frozen. */
    public static final Set<Biome> RIVERS = Set.of(Biome.RIVER);
    /** Every type of savanna. */
    public static final Set<Biome> SAVANNAS = Set.of(Biome.SAVANNA, Biome.SAVANNA_PLATEAU, Biome.WINDSWEPT_SAVANNA);
    /** The open, flowery slopes of mountains. */
    public static final Set<Biome> MEADOWS = Set.of(Biome.MEADOW, Biome.CHERRY_GROVE);
}
