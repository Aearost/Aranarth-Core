package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.RelicMissionUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.raid.RaidFinishEvent;

/**
 * Centralizes all logic to be called by a raid being won.
 */
public class RaidFinishEventListener implements Listener {

    public RaidFinishEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles a raid being won, counting it towards the winners' Hook Swords mission.
     *
     * @param e The event.
     */
    @EventHandler
    public void onRaidFinish(RaidFinishEvent e) {
        RelicMissionUtils.handleRaidFinish(e);
    }
}
