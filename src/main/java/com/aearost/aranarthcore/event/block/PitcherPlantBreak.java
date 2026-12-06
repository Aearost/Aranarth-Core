package com.aearost.aranarthcore.event.block;

import com.aearost.aranarthcore.AranarthCore;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.Ageable;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Random;

/**
 * Drops the pitcher plant pods when the plant is harvested.
 */
public class PitcherPlantBreak {

    public void execute(BlockBreakEvent e) {
        // For breaking the pitcher plant crop
        Location location = e.getBlock().getLocation();
        if (location.getBlock().getType() == Material.PITCHER_CROP) {
            Ageable pitcherPlant = (Ageable) location.getBlock().getBlockData();
            if (pitcherPlant.getAge() == pitcherPlant.getMaximumAge()) {
                Random r = new Random();
                // Will randomly select 0, 1, or 2 seeds
                int amountOfSeeds = r.nextInt(2);
                if (amountOfSeeds > 0) {
                    location.getWorld().dropItemNaturally(location, new ItemStack(Material.PITCHER_POD, amountOfSeeds));
                }
            }
        }

        // For breaking a manually planted pitcher plant
        Location locationAbove = new Location(location.getWorld(), location.getX(), location.getY() + 1, location.getZ());
        Location locationTwoAbove = new Location(location.getWorld(), location.getX(), location.getY() + 2, location.getZ());

        // Breaking top half of plant
        if (locationAbove.getBlock().getType() == Material.LIGHT) {
            locationAbove.getBlock().setType(Material.BARRIER);
            new BukkitRunnable() {
                @Override
                public void run() {
                    locationAbove.getBlock().setType(Material.AIR);
                }
            }.runTaskLater(AranarthCore.getInstance(), 1);
        } else if (locationTwoAbove.getBlock().getType() == Material.LIGHT) {
            // Breaking bottom half of plant
            locationTwoAbove.getBlock().setType(Material.BARRIER);
            new BukkitRunnable() {
                @Override
                public void run() {
                    locationTwoAbove.getBlock().setType(Material.AIR);
                }
            }.runTaskLater(AranarthCore.getInstance(), 1);
        } else if (locationAbove.getBlock().getType() == Material.PITCHER_PLANT) {
            // Breaking the block under the plant
            Location locationAbovePitcherPlant = new Location(location.getWorld(), location.getX(), location.getY() + 3, location.getZ());
            if (locationAbovePitcherPlant.getBlock().getType() == Material.LIGHT) {
                locationAbovePitcherPlant.getBlock().setType(Material.BARRIER);
                new BukkitRunnable() {
                    @Override
                    public void run() {
                        locationAbovePitcherPlant.getBlock().setType(Material.AIR);
                    }
                }.runTaskLater(AranarthCore.getInstance(), 1);
            }
        }
    }
}
