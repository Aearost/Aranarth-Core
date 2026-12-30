package com.aearost.aranarthcore.enums;

import com.aearost.aranarthcore.utils.BiomeUtils;
import org.bukkit.Material;
import org.bukkit.block.Biome;

import java.util.Set;

/**
 * Represents the kinds of land that have more wildlife than the game gives them.
 */
public enum WildHabitat {
    JUNGLE(30, Set.of(Material.GRASS_BLOCK, Material.PODZOL)),
    SWAMP(15, Set.of(Material.GRASS_BLOCK, Material.MUD, Material.MANGROVE_ROOTS, Material.MUDDY_MANGROVE_ROOTS)),
    SAVANNA(15, Set.of(Material.GRASS_BLOCK, Material.COARSE_DIRT)),
    /** Everything that lives here spawns on the water. */
    RIVER(8, Set.of()),
    MEADOW(5, Set.of(Material.GRASS_BLOCK));

    private final int animalLimit;
    private final Set<Material> ground;

    WildHabitat(int animalLimit, Set<Material> ground) {
        this.animalLimit = animalLimit;
        this.ground = ground;
    }

    /**
     * Finds the habitat that a biome belongs to.
     *
     * @param biome The biome.
     * @return The habitat, or null if the biome has no extra wildlife.
     */
    public static WildHabitat of(Biome biome) {
        for (WildHabitat habitat : values()) {
            if (habitat.getBiomes().contains(biome)) {
                return habitat;
            }
        }
        return null;
    }

    private Set<Biome> getBiomes() {
        return switch (this) {
            case JUNGLE -> BiomeUtils.JUNGLES;
            case SWAMP -> BiomeUtils.SWAMPS;
            case SAVANNA -> BiomeUtils.SAVANNAS;
            case RIVER -> BiomeUtils.RIVERS;
            case MEADOW -> BiomeUtils.MEADOWS;
        };
    }

    /**
     * Provides the most extra animals there can be around a player in a regular month.
     *
     * @return The number of animals.
     */
    public int getAnimalLimit() {
        return animalLimit;
    }

    /**
     * Provides the blocks that the animals spawn on, except for those that spawn on the water.
     *
     * @return The types of blocks.
     */
    public Set<Material> getGround() {
        return ground;
    }
}
