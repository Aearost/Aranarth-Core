package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.RelicTwinUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

/**
 * Centralizes all logic to be called by a player swapping the items in their hands.
 */
public class PlayerSwapHandItemsEventListener implements Listener {

    public PlayerSwapHandItemsEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles a player swapping their hands, which may never move a relic twin.
     *
     * @param e The event.
     */
    @EventHandler
    public void onSwapHandItems(PlayerSwapHandItemsEvent e) {
        RelicTwinUtils.handleSwapHands(e);
    }
}
