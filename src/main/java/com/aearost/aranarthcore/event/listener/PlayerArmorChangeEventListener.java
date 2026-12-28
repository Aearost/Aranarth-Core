package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AranarthiumUtils;
import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * Centralizes all logic to be called by a player's worn armor changing.
 */
public class PlayerArmorChangeEventListener implements Listener {

    public PlayerArmorChangeEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Gives the Aranarthium set effects the moment a full set is put on, instead of on the next refresh.
     *
     * @param e The event.
     */
    @EventHandler
    public void onArmorChange(PlayerArmorChangeEvent e) {
        AranarthiumUtils.applyArmorEffectsNextTick(e.getPlayer());
    }
}
