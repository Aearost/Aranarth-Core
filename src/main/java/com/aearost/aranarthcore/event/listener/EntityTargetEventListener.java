package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.mob.AquaticTargetPrevent;
import com.aearost.aranarthcore.event.mob.DefenderIdlePathfindCancel;
import com.aearost.aranarthcore.event.mob.DefenderTarget;
import com.aearost.aranarthcore.event.mob.InvisibilityMobTargetPrevent;
import com.aearost.aranarthcore.event.mob.PetTargetPrevent;
import com.aearost.aranarthcore.event.mob.PhantomSpawnNotify;
import com.aearost.aranarthcore.event.mob.PhantomTargetPrevent;
import com.aearost.aranarthcore.event.mob.PiglinTargetPrevent;
import com.aearost.aranarthcore.event.mob.RavagerTargetPrevent;
import com.aearost.aranarthcore.utils.ElvenArmorUtils;
import com.destroystokyo.paper.event.entity.EntityPathfindEvent;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTargetEvent;

public class EntityTargetEventListener implements Listener {

    public EntityTargetEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Centralizes all logic to be called by an entity targeting another.
     */
    @EventHandler
    public void onEntityPathfind(EntityPathfindEvent e) {
        new DefenderIdlePathfindCancel().execute(e);
    }

    @EventHandler
    public void onEntityTarget(EntityTargetEvent e) {
        new DefenderTarget().execute(e);
        new AquaticTargetPrevent().execute(e);
        new InvisibilityMobTargetPrevent().execute(e);
        new PiglinTargetPrevent().execute(e);
        new PetTargetPrevent().execute(e);
        new RavagerTargetPrevent().execute(e);
        new PhantomSpawnNotify().execute(e);
        new PhantomTargetPrevent().execute(e);
        ElvenArmorUtils.preventBeeTarget(e);
    }
}
