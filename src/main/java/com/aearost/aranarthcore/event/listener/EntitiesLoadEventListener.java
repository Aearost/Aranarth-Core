package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.ArrowModelUtils;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.WildAnimalUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;

/**
 * Centralizes all logic to be called when the entities of a chunk are loaded.
 */
public class EntitiesLoadEventListener implements Listener {

    public EntitiesLoadEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles the entities of a chunk loading, such as custom arrows stuck in its blocks getting their model back.
     *
     * @param e The event.
     */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        ArrowModelUtils.handleEntitiesLoad(e);
        CustomMobUtils.trackAll(e.getEntities());
        WildAnimalUtils.trackAll(e.getEntities());
    }
}
