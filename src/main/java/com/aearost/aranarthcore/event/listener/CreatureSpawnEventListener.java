package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.mob.ParrotJumpCancelDismount;
import com.aearost.aranarthcore.event.mob.PhantomSpawnNotify;
import com.aearost.aranarthcore.event.mob.PillagerOutpostSpawnCancel;
import com.aearost.aranarthcore.utils.IllagerOnslaughtUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Pillager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;

public class CreatureSpawnEventListener implements Listener {

    public CreatureSpawnEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Centralizes all logic to be called by a creature spawning.
     */
    @EventHandler
    public void onCreatureSpawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.PATROL) {
            IllagerOnslaughtUtils.handlePatrolSpawn(e);
            if (e.isCancelled()) {
                return;
            }
        }

        if (e.getEntity() instanceof Pillager) {
            new PillagerOutpostSpawnCancel().execute(e);
        } else if (e.getEntity() instanceof Parrot) {
            new ParrotJumpCancelDismount().execute(e);
        } else if (e.getEntity() instanceof Phantom && e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) {
            new PhantomSpawnNotify().execute(e);
        }
    }
}
