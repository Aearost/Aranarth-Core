package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.RelicPairSwingUtils;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Centralizes all logic to be called when a player swings an arm.
 */
public class PlayerArmSwingEventListener implements Listener {

    /**
     * Registers the listener.
     *
     * @param plugin The plugin.
     */
    public PlayerArmSwingEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles a player swinging an arm, such as on a left-click.
     *
     * @param e The event.
     */
    @EventHandler
    public void onPlayerArmSwing(PlayerArmSwingEvent e) {
        // A left-click with Kyoshi's Fans or Jet's Hook Swords swings the off-hand twin, so the off-hand arm swings instead
        RelicPairSwingUtils.handleArmSwing(e);
        // The same goes for the Blue Spirit with a sword in each hand
        MaskRelicUtils.handleArmSwing(e);
    }

    /**
     * Handles showing the motion of a bending ability in place of the swing that fired it, once every bending plugin has
     * seen the left-click.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBendingArmSwing(PlayerArmSwingEvent e) {
        BendingMotionUtils.handleArmSwing(e);
    }
}
