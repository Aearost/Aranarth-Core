package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.DominionLevelUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTameEvent;

import java.util.Objects;

public class EntityTameEventListener implements Listener {

    public EntityTameEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Keeps custom animals from being tamed, and increments the owning dominion's cached livestock count when any other
     * tameable mob is tamed.
     *
     * @param e The event.
     */
    @EventHandler
    public void onEntityTame(EntityTameEvent e) {
        if (Objects.nonNull(CustomMobUtils.getType(e.getEntity()))) {
            e.setCancelled(true);
            return;
        }

        if (DominionLevelUtils.isCountedLivestock(e.getEntity())) {
            Dominion dominion = DominionUtils.getDominionOfChunkAnywhere(e.getEntity().getLocation().getChunk());
            if (Objects.nonNull(dominion)) {
                dominion.setCachedLivestockCount(dominion.getCachedLivestockCount() + 1);
                DominionLevelUtils.reevaluateDominion(dominion);
            }
        }
    }
}
