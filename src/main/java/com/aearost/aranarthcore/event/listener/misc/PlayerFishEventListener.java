package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AquaticArmorUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;

public class PlayerFishEventListener implements Listener {

    public PlayerFishEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Gives players wearing full Aquatic Aranarthium 1 extra fish.
     *
     * @param e The event.
     */
    @EventHandler
    public void onPlayerFish(PlayerFishEvent e) {
        AquaticArmorUtils.applyExtraFish(e);
    }
}
