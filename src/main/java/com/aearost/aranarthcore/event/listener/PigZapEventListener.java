package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PigZapEvent;

import java.util.Objects;

/**
 * Centralizes all logic to be called when lightning is about to turn a pig into a Zombified Piglin.
 */
public class PigZapEventListener implements Listener {

    public PigZapEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles lightning striking a custom animal that is a pig underneath, which stays what it is.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onPigZap(PigZapEvent e) {
        if (Objects.nonNull(CustomMobUtils.getType(e.getEntity()))) {
            e.setCancelled(true);
        }
    }
}
