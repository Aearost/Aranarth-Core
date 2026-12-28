package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.SimonSaysTask;
import com.aearost.aranarthcore.utils.AfkUtils;
import com.aearost.aranarthcore.utils.ChatGameUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.SimonSaysUtils;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

/**
 * Listens for chat answers to the active chat game, and for the actions that Simon Says asks players to do.
 */
public class ChatGameListener implements Listener {

    public ChatGameListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Checks a chat message against the active chat game.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onChat(AsyncPlayerChatEvent e) {
        if (!ChatGameUtils.isGameActive()) {
            return;
        }
        Player player = e.getPlayer();
        if (ChatUtils.isPlayerMuted(player)) {
            return;
        }
        if (ChatGameUtils.tryAnswer(player, e.getMessage())) {
            e.setCancelled(true);
            // Un-AFK the player since a correct answer counts as real activity.
            // This must be done here because PlayerChatListener returns early on cancelled events,
            // skipping its own AFK removal logic.
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> AfkUtils.registerActivity(player));
        }
    }

    /**
     * Counts a jump towards Simon Says.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onJump(PlayerJumpEvent e) {
        if (SimonSaysUtils.isActive()) {
            SimonSaysUtils.progressTask(e.getPlayer(), SimonSaysTask.JUMP);
        }
    }

    /**
     * Counts starting to sneak towards Simon Says.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onSneak(PlayerToggleSneakEvent e) {
        if (SimonSaysUtils.isActive() && e.isSneaking()) {
            SimonSaysUtils.progressTask(e.getPlayer(), SimonSaysTask.SNEAK);
        }
    }

    /**
     * Counts a caught fish towards Simon Says.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onFish(PlayerFishEvent e) {
        if (SimonSaysUtils.isActive() && e.getState() == PlayerFishEvent.State.CAUGHT_FISH) {
            SimonSaysUtils.progressTask(e.getPlayer(), SimonSaysTask.FISH);
        }
    }

    /**
     * Counts eating or drinking towards Simon Says.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onConsume(PlayerItemConsumeEvent e) {
        if (SimonSaysUtils.isActive()) {
            SimonSaysUtils.progressTask(e.getPlayer(), SimonSaysTask.EAT);
        }
    }

    /**
     * Counts a broken block towards Simon Says.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBlockBreak(BlockBreakEvent e) {
        if (SimonSaysUtils.isActive()) {
            SimonSaysUtils.progressTask(e.getPlayer(), SimonSaysTask.BREAK);
        }
    }

    /**
     * Counts a placed block towards Simon Says.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBlockPlace(BlockPlaceEvent e) {
        if (SimonSaysUtils.isActive()) {
            SimonSaysUtils.progressTask(e.getPlayer(), SimonSaysTask.PLACE);
        }
    }

    /**
     * Counts an arm swing towards Simon Says.
     *
     * @param e The event.
     */
    // Before the swing of a bending ability is cancelled to show its own motion instead
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onArmSwing(PlayerArmSwingEvent e) {
        if (SimonSaysUtils.isActive()) {
            SimonSaysUtils.progressTask(e.getPlayer(), SimonSaysTask.SWING);
        }
    }

    /**
     * Counts a dropped item towards Simon Says.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onDrop(PlayerDropItemEvent e) {
        if (SimonSaysUtils.isActive()) {
            SimonSaysUtils.progressTask(e.getPlayer(), SimonSaysTask.DROP);
        }
    }

    /**
     * Tracks looking up or down and moving during a Simon Says STOP round.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onMove(PlayerMoveEvent e) {
        if (SimonSaysUtils.isActive()) {
            SimonSaysUtils.handleMove(e);
        }
    }
}
