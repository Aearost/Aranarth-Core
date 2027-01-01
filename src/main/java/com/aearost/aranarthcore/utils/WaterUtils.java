package com.aearost.aranarthcore.utils;

import io.papermc.paper.block.fluid.FluidData;
import org.bukkit.Fluid;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/**
 * Provides where the water is for the creatures that swim in it.
 */
public class WaterUtils {

    /**
     * Finds the surface of the water at a location, looking up from it.
     *
     * @param location The location.
     * @return The height of the surface, or NaN if there is no water.
     */
    public static double findSurface(Location location) {
        Block block = location.getBlock();
        if (!hasWater(block)) {
            return Double.NaN;
        }
        // Any deeper than this and it only has to keep rising
        for (int i = 0; i < 4 && hasWater(block.getRelative(BlockFace.UP)); i++) {
            block = block.getRelative(BlockFace.UP);
        }
        Location top = block.getLocation();
        FluidData fluid = top.getWorld().getFluidData(top);
        return top.getY() + fluid.computeHeight(top);
    }

    private static boolean hasWater(Block block) {
        Fluid fluid = block.getWorld().getFluidData(block.getLocation()).getFluidType();
        return fluid == Fluid.WATER || fluid == Fluid.FLOWING_WATER;
    }
}
