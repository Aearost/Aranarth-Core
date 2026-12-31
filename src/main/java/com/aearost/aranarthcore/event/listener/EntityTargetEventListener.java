package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.mob.DefenderIdlePathfindCancel;
import com.aearost.aranarthcore.event.mob.DefenderTarget;
import com.aearost.aranarthcore.event.mob.InvisibilityMobTargetPrevent;
import com.aearost.aranarthcore.event.mob.PetTargetPrevent;
import com.aearost.aranarthcore.event.mob.PhantomSpawnNotify;
import com.aearost.aranarthcore.event.mob.RavagerTargetPrevent;
import com.aearost.aranarthcore.utils.AquaticArmorUtils;
import com.aearost.aranarthcore.utils.ElvenArmorUtils;
import com.aearost.aranarthcore.utils.FaeArmorUtils;
import com.aearost.aranarthcore.utils.NightstalkerUtils;
import com.aearost.aranarthcore.utils.ScorchedArmorUtils;
import com.aearost.aranarthcore.utils.ShipUtils;
import com.aearost.aranarthcore.utils.StanceUtils;
import com.aearost.aranarthcore.utils.TurtleDuckUtils;
import com.destroystokyo.paper.event.entity.EntityPathfindEvent;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTeleportEvent;

import java.util.Objects;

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

    /**
     * Handles a mob teleporting by itself, such as to its target.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onEntityTeleport(EntityTeleportEvent e) {
        NightstalkerUtils.handleTeleport(e);
    }

    /**
     * Handles a mob choosing a target.
     *
     * @param e The event.
     */
    @EventHandler
    public void onEntityTarget(EntityTargetEvent e) {
        // Iron golems and other mobs would otherwise go after a ship's invisible shulkers
        if (Objects.nonNull(e.getTarget()) && ShipUtils.isShipPart(e.getTarget())) {
            e.setCancelled(true);
            return;
        }

        new DefenderTarget().execute(e);
        AquaticArmorUtils.preventMobTarget(e);
        new InvisibilityMobTargetPrevent().execute(e);
        ScorchedArmorUtils.preventPiglinTarget(e);
        new PetTargetPrevent().execute(e);
        new RavagerTargetPrevent().execute(e);
        new PhantomSpawnNotify().execute(e);
        FaeArmorUtils.preventPhantomTarget(e);
        ElvenArmorUtils.preventBeeTarget(e);
        StanceUtils.preventShadowTarget(e);
        TurtleDuckUtils.preventHunting(e);
        // Last, as it only counts if nothing above stopped the mob
        NightstalkerUtils.handleTarget(e);
    }
}
