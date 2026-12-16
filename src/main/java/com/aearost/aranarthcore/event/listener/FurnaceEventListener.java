package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.block.SpecialistFurnaceEfficiency;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.FurnaceStartSmeltEvent;

/**
 * Centralizes all logic to be called by furnaces, blast furnaces and smokers starting to smelt.
 */
public class FurnaceEventListener implements Listener {

    public FurnaceEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles a furnace starting to smelt a new item.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onFurnaceStartSmelt(FurnaceStartSmeltEvent e) {
        new SpecialistFurnaceEfficiency().execute(e);
    }
}
