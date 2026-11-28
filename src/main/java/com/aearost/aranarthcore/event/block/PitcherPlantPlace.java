package com.aearost.aranarthcore.event.block;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.Levelled;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Adds a light block above the pitcher plant when placed so the plant emits light.
 */
public class PitcherPlantPlace {

    public void execute(BlockPlaceEvent e) {
        ItemStack item = e.getItemInHand();
        Location location = e.getBlockPlaced().getLocation();
        Location locationAbove = new Location(location.getWorld(), location.getX(), location.getY() + 2, location.getZ());
        if (locationAbove.getBlock().getType() == Material.AIR) {
            locationAbove.getBlock().setType(Material.LIGHT);
            Levelled level = (Levelled) locationAbove.getBlock().getBlockData();
            level.setLevel(10);
            locationAbove.getBlock().setBlockData(level, true);
        }
    }
}
