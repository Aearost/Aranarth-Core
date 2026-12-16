package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.ArrowModelUtils;
import com.aearost.aranarthcore.utils.RelicUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRemoveEvent;

/**
 * Centralizes all logic to be called by an entity being removed from the world.
 */
public class EntityRemoveEventListener implements Listener {

    public EntityRemoveEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles an entity leaving the world, such as a dropped relic burning, despawning or falling into the void, or a custom
     * arrow being picked up.
     *
     * @param e The event.
     */
    @EventHandler
    public void onEntityRemove(EntityRemoveEvent e) {
        RelicUtils.handleItemRemoved(e);
        ArrowModelUtils.handleRemove(e);
    }
}
