package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.block.ContainerAutoLock;
import com.aearost.aranarthcore.event.block.EyeblossomPlace;
import com.aearost.aranarthcore.event.block.HomepadPlace;
import com.aearost.aranarthcore.event.block.HopperPlace;
import com.aearost.aranarthcore.event.block.PitcherPlantPlace;
import com.aearost.aranarthcore.event.block.RandomizerBlockPlace;
import com.aearost.aranarthcore.event.block.SugarcaneBlockPlace;
import com.aearost.aranarthcore.event.block.TorchflowerPlace;
import com.aearost.aranarthcore.event.player.PlayerAutoReplenishSlot;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.DominionLevelUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.aearost.aranarthcore.utils.SpecialistFurnaceUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Centralizes all logic to be called by blocks being placed.
 */
public class BlockPlaceEventListener implements Listener {

    public BlockPlaceEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            return;
        }

        SpecialistFurnaceUtils.handlePlace(e.getBlock());
        ItemStack is = e.getItemInHand();

        if (is.getType() == Material.HOPPER) {
            new HopperPlace().execute(e);
        } else if (is.getType() == Material.BAMBOO_BLOCK) {
            new SugarcaneBlockPlace().execute(e);
        } else {
            if (is.getType() == Material.HEAVY_WEIGHTED_PRESSURE_PLATE) {
                new HomepadPlace().execute(e);
            } else if (is.getType() == Material.TORCHFLOWER) {
                new TorchflowerPlace().execute(e);
            } else if (is.getType() == Material.PITCHER_PLANT) {
                new PitcherPlantPlace().execute(e);
            } else if (is.getType() == Material.OPEN_EYEBLOSSOM) {
                new EyeblossomPlace().execute(e);
            } else if (AranarthUtils.isContainerBlock(e.getBlock())) {
                new ContainerAutoLock().execute(e);
            }
            new RandomizerBlockPlace().execute(e);
        }
        new PlayerAutoReplenishSlot().execute(e);

        // Track farmland placed directly (e.g. creative mode) for dominion level criteria
        if (e.getBlock().getType() == Material.FARMLAND) {
            Dominion dominion = DominionUtils.getDominionOfChunkAnywhere(e.getBlock().getChunk());
            if (Objects.nonNull(dominion)) {
                dominion.setCachedFarmlandCount(dominion.getCachedFarmlandCount() + 1);
                DominionLevelUtils.reevaluateDominion(dominion);
            }
        }
    }
}
