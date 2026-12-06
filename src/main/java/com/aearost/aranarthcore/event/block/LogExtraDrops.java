package com.aearost.aranarthcore.event.block;

import com.aearost.aranarthcore.utils.AranarthUtils;
import com.gmail.nossr50.datatypes.player.McMMOPlayer;
import com.gmail.nossr50.mcMMO;
import com.gmail.nossr50.skills.woodcutting.WoodcuttingManager;
import com.gmail.nossr50.util.EventUtils;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.Random;

/**
 * Drops extra logs during the month of Follivor.
 */
public class LogExtraDrops {

    public void execute(BlockBreakEvent e) {
        if (e.getPlayer().getGameMode() != GameMode.SURVIVAL) {
            return;
        }

        if (AranarthUtils.isHarvestableWithAxe(e.getBlock().getType())) {
            String worldName = e.getBlock().getLocation().getWorld().getName();
            if (worldName.startsWith("world") || AranarthUtils.isSmpWorld(worldName) || worldName.startsWith("resource")) {
                Location loc = e.getBlock().getLocation();
                boolean isEligible = mcMMO.getChunkManager().isEligible(e.getBlock());
                if (isEligible) {
                    // 33% chance of logs doubling
                    if (new Random().nextInt(3) == 0) {
                        e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation(), new ItemStack(e.getBlock().getType()));
                    }

                    McMMOPlayer mcmmoPlayer = EventUtils.getMcMMOPlayer(e.getPlayer());
                    if (Objects.nonNull(mcmmoPlayer)) {
                        WoodcuttingManager woodcuttingManager = new WoodcuttingManager(mcmmoPlayer);
                        woodcuttingManager.processWoodcuttingBlockXP(e.getBlock());
                    }
                }
            }
        }
    }
}
