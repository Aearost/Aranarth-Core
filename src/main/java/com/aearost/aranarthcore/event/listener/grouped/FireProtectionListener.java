package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.mob.DefenderFireDamage;
import com.aearost.aranarthcore.utils.DwarvenArmorUtils;
import com.aearost.aranarthcore.utils.ScorchedArmorUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.EntityCombustEvent;

/**
 * Handles all logic regarding preventing fire spread and burning.
 */
public class FireProtectionListener implements Listener {

    public FireProtectionListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Prevents scorched armour wearers from ever having fire ticks applied, Dwarven wearers from catching fire during
     * Heat-forged, and Defenders from being ignited by sunlight.
     */
    @EventHandler
    public void onEntityCombust(EntityCombustEvent e) {
        ScorchedArmorUtils.preventCombust(e);
        DwarvenArmorUtils.preventHeatForgedCombust(e);
        new DefenderFireDamage().execute(e);
    }

    /**
     * Prevents fire from spreading.
     */
    @EventHandler
    public void onFireSpread(BlockSpreadEvent e) {
        String worldName = e.getBlock().getWorld().getName();
        if (e.getSource().getType() == Material.FIRE) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents fire from burning blocks in Dominions.
     */
    @EventHandler
    public void onFireBurn(BlockBurnEvent e) {
        e.setCancelled(true);
    }
}
