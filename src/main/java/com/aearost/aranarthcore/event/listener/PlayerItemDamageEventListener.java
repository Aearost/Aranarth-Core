package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.player.DurabilityDecreaseWarning;
import com.aearost.aranarthcore.event.player.EssenceResilienceProtect;
import com.aearost.aranarthcore.event.player.PlayerAutoReplenishSlot;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.RelicUtils;
import com.aearost.aranarthcore.utils.SoulboundArmorUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerItemMendEvent;

/**
 * Centralizes all logic to be called by an item taking damage, breaking or being repaired by Mending.
 */
public class PlayerItemDamageEventListener implements Listener {

    private final AranarthCore plugin;

    public PlayerItemDamageEventListener(AranarthCore plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onItemDamage(PlayerItemDamageEvent e) {
        // A left-click hit by the Blue Spirit with a sword in each hand wears the off-hand sword instead
        MaskRelicUtils.handleItemDamage(e);
        if (e.isCancelled()) {
            return;
        }
        new EssenceResilienceProtect().executeDurability(e);
        if (e.isCancelled()) {
            return;
        }
        new DurabilityDecreaseWarning().execute(e);
    }

    /**
     * Destroys a relic that broke and refills the slot of any other broken item.
     *
     * @param e The event.
     */
    @EventHandler
    public void onItemBreak(PlayerItemBreakEvent e) {
        RelicUtils.handleItemBreak(e);
        new PlayerAutoReplenishSlot().execute(e, plugin);
    }

    /**
     * Handles Soul-mended doubling how much durability each XP point repairs on a Soulbound wearer's Mending item. It
     * runs at the highest priority so that other plugins have already had their chance to cancel the mend before the
     * free part of the repair is done.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemMend(PlayerItemMendEvent e) {
        SoulboundArmorUtils.applySoulMending(e);
    }
}
