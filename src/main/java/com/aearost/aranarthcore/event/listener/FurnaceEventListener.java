package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.SpecialistFurnaceUtils;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

/**
 * Centralizes the events of Blast Furnaces and Smokers, which have their own GUI and smelt several items at once.
 */
public class FurnaceEventListener implements Listener {

    private final AranarthCore plugin;

    public FurnaceEventListener(AranarthCore plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Opens the custom GUI in place of the vanilla one, only once every protection has let the player open the block.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFurnaceOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player player) || !SpecialistFurnaceUtils.isSpecialistInventory(e.getInventory())) {
            return;
        }

        e.setCancelled(true);
        Block block = e.getInventory().getLocation().getBlock();
        Bukkit.getScheduler().runTask(plugin, () -> SpecialistFurnaceUtils.open(player, block));
    }

    /**
     * Prevents vanilla from burning fuel that is only passing through the block's real inventory.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onFurnaceBurn(FurnaceBurnEvent e) {
        if (SpecialistFurnaceUtils.isVanillaBurn(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /**
     * Handles hoppers and droppers inserting into or taking from a Blast Furnace or Smoker.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onHopperMove(InventoryMoveItemEvent e) {
        SpecialistFurnaceUtils.handleHopper(e);
    }

    /**
     * Resumes the furnaces of a chunk that loads.
     *
     * @param e The event.
     */
    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        SpecialistFurnaceUtils.handleChunkLoad(e.getChunk());
    }

    /**
     * Forgets the furnaces of a chunk that unloads.
     *
     * @param e The event.
     */
    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent e) {
        SpecialistFurnaceUtils.handleChunkUnload(e.getChunk());
    }

    /**
     * Makes furnaces caught in an entity's explosion drop their contents if they are destroyed.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        e.blockList().forEach(SpecialistFurnaceUtils::wake);
    }

    /**
     * Makes furnaces caught in a block's explosion drop their contents if they are destroyed.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().forEach(SpecialistFurnaceUtils::wake);
    }

    /**
     * Makes a furnace destroyed by a mob, such as the Wither, drop its contents.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent e) {
        SpecialistFurnaceUtils.wake(e.getBlock());
    }
}
