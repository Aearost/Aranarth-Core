package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.world.StashenledaPathSnowPrevent;
import com.aearost.aranarthcore.utils.ShipUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFormEvent;

/**
 * Centralizes all logic to be called by blocks forming.
 */
public class BlockFormEventListener implements Listener {

    public BlockFormEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Keeps the water around ships from freezing, and handles snow forming on paths.
     *
     * @param e The event.
     */
    @EventHandler
    public void onBlockForm(BlockFormEvent e) {
        if (e.getNewState().getType() == Material.ICE && ShipUtils.isAtShip(e.getBlock())) {
            e.setCancelled(true);
            return;
        }

        new StashenledaPathSnowPrevent().execute(e);
    }
}
