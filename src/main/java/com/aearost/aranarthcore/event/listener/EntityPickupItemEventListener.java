package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.mob.EntityEggPickupCancel;
import com.aearost.aranarthcore.event.player.BlacklistItemPickupPrevent;
import com.aearost.aranarthcore.event.player.CompressorItemPickup;
import com.aearost.aranarthcore.event.player.QuiverArrowPickup;
import com.aearost.aranarthcore.event.player.ShulkerItemPickup;
import com.aearost.aranarthcore.event.player.WakeFishingPickupXp;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;

import java.util.Objects;

/**
 * Centralizes all logic to be called by an entity picking up an item.
 */
public class EntityPickupItemEventListener implements Listener {

    public EntityPickupItemEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onItemPickup(EntityPickupItemEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (e.getEntity() instanceof Player visitor && SmpVisitorUtils.isVisitor(visitor)) {
            return;
        }

        if (e.getEntity() instanceof Player player) {
            new BlacklistItemPickupPrevent().execute(e);
            new CompressorItemPickup().execute(e);
            new QuiverArrowPickup().execute(e);
            new ShulkerItemPickup().execute(e);
            new WakeFishingPickupXp().execute(e);
        } else if (e.getEntityType() == EntityType.ZOMBIE || e.getEntityType() == EntityType.ZOMBIE_VILLAGER) {
            new EntityEggPickupCancel().execute(e);
        } else if (e.getEntity() instanceof Villager && Objects.nonNull(Produce.getType(e.getItem().getItemStack()))) {
            // Villagers would plant the vanilla crop of the item produce is made from, such as Wheat from Rice
            e.setCancelled(true);
        }
    }
}
