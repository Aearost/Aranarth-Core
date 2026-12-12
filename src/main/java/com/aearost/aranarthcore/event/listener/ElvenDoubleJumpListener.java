package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.ElvenArmorUtils;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

/**
 * Handles the Elven Aranarthium double-jump passive ability.
 * Players wearing a full set of Elven Aranarthium can double-jump once per jump by sneaking mid-air.
 */
public class ElvenDoubleJumpListener implements Listener {

    public ElvenDoubleJumpListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Marks a wearer as eligible for a Double Jump when they leave the ground.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onJump(PlayerJumpEvent e) {
        ElvenArmorUtils.markDoubleJumpReady(e);
    }

    /**
     * Applies the Double Jump when an eligible wearer presses sneak while airborne.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onSneak(PlayerToggleSneakEvent e) {
        ElvenArmorUtils.tryDoubleJump(e);
    }

    /**
     * Forgets a player's Double Jump when they leave.
     *
     * @param e The event.
     */
    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        ElvenArmorUtils.clearDoubleJump(e.getPlayer());
    }
}
