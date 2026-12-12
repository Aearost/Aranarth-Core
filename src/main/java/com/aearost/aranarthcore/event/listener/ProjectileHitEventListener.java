package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.world.ArrowHit;
import com.aearost.aranarthcore.utils.ArdentArmorUtils;
import com.aearost.aranarthcore.utils.EchoArmorUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;

/**
 * Centralizes all logic to be called when a projectile hits an entity or block.
 */
public class ProjectileHitEventListener implements Listener {

    public ProjectileHitEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles arrows of every kind, including spectral arrows, landing on a block or entity.
     *
     * @param e The event.
     */
    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof AbstractArrow arrow) || arrow instanceof Trident) {
            return;
        }

        // Every arrow shot while wearing Echo Aranarthium sends out a sonar pulse where it lands
        EchoArmorUtils.onArrowLand(arrow);
        new ArrowHit().execute(e);
        // A grapple arrow passing through an entity cancels the hit, so nothing landed to burst
        if (!e.isCancelled()) {
            ArdentArmorUtils.applyShrapnelBolt(e);
        }
    }
}
