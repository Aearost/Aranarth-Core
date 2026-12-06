package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.player.ArrowConsume;
import com.aearost.aranarthcore.event.player.SpecialArrowShoot;
import com.aearost.aranarthcore.utils.GauntletRelicUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityShootBowEvent;

/**
 * Centralizes all logic to be called when an arrow is shot from a bow.
 */
public class EntityShootBowEventListener implements Listener {

    public EntityShootBowEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void execute(EntityShootBowEvent e) {
        // A target stunned by the Equalist Gauntlet cannot shoot
        GauntletRelicUtils.handleStunnedShoot(e);
        if (e.isCancelled()) {
            return;
        }
        if (e.getEntity() instanceof Player) {
            // Special arrows shot with Infinity are removed manually, which must happen before the Quiver refill
            new SpecialArrowShoot().execute(e);
            new ArrowConsume().execute(e);
        }
    }
}
