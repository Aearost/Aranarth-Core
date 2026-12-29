package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.event.mob.ChargedCreeperSpawn;
import com.aearost.aranarthcore.event.mob.VentivorBreezeSpawn;
import com.aearost.aranarthcore.event.mob.WanderingTraderSpawn;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntitySpawnEvent;

public class EntitySpawnEventListener implements Listener {

    public EntitySpawnEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Centralizes all logic to be called by an entity spawning.
     * <p>
     * Runs at {@code HIGH} so Dominion, spawn, plot and shop protections have already cancelled blocked spawns.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onEntitySpawn(EntitySpawnEvent e) {
        if (e.getEntityType() == EntityType.WITHER && e.getLocation().getWorld().getName().startsWith("world")) {
            e.setCancelled(true);
            return;
        }

        if (e.getEntityType() == EntityType.WANDERING_TRADER) {
            new WanderingTraderSpawn().execute(e);
        } else if (e.getEntityType() == EntityType.CREEPER) {
            new ChargedCreeperSpawn().execute(e);
        }

        if (AranarthUtils.getMonth() == Month.VENTIVOR) {
            new VentivorBreezeSpawn().execute(e);
        }

        CustomMobUtils.handleSpawn(e);
    }
}
