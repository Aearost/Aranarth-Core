package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.CreatureBodyUtils;
import com.aearost.aranarthcore.utils.NametagUtils;
import io.papermc.paper.event.player.PlayerUntrackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * Centralizes all logic to be called when an entity goes out of a player's sight.
 */
public class PlayerUntrackEntityEventListener implements Listener {

    public PlayerUntrackEntityEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Removes the nametag of a player, or the body of a creature, that goes out of the viewer's sight.
     *
     * @param e The event.
     */
    @EventHandler
    public void onPlayerUntrackEntity(PlayerUntrackEntityEvent e) {
        NametagUtils.handleUntrack(e.getPlayer(), e.getEntity());
        CreatureBodyUtils.handleUntrack(e.getPlayer(), e.getEntity());
    }
}
