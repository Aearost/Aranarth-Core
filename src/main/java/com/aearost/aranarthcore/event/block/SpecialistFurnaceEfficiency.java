package com.aearost.aranarthcore.event.block;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.inventory.FurnaceStartSmeltEvent;

/**
 * Handles Blast Furnaces and Smokers smelting four times as fast as a regular furnace.
 * Vanilla already burns fuel twice as fast in these blocks, so each fuel smelts twice as many items as in a furnace.
 */
public class SpecialistFurnaceEfficiency {

    /** Vanilla blasting and smoking recipes are already twice as fast as smelting. */
    private static final int COOK_TIME_DIVISOR = 2;

    /**
     * Halves the cook time of the item being smelted.
     *
     * @param e The event.
     */
    public void execute(FurnaceStartSmeltEvent e) {
        if (!isSpecialistFurnace(e.getBlock())) {
            return;
        }

        e.setTotalCookTime(Math.max(1, e.getTotalCookTime() / COOK_TIME_DIVISOR));
    }

    private boolean isSpecialistFurnace(Block block) {
        return block.getType() == Material.BLAST_FURNACE || block.getType() == Material.SMOKER;
    }
}
