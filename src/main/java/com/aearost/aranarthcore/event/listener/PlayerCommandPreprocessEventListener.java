package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.player.AvatarAbilityChange;
import com.aearost.aranarthcore.event.player.CommandLabelLowercase;
import com.aearost.aranarthcore.event.player.CommandOverrides;
import com.aearost.aranarthcore.utils.AvatarUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.Objects;

/**
 * Centralizes all logic to be called when a command is entered by a player.
 */
public class PlayerCommandPreprocessEventListener implements Listener {

    public PlayerCommandPreprocessEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Lowercases the label of a command entered by a player before any other listener reads it, so every command check
     * sees the same name however it was typed.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommandLowest(PlayerCommandPreprocessEvent e) {
        new CommandLabelLowercase().execute(e);
    }

    /**
     * Handles a command entered by a player, unless another listener already blocked it.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (Objects.nonNull(AvatarUtils.getCurrentAvatar()) && AvatarUtils.getCurrentAvatar().getUuid().equals(e.getPlayer().getUniqueId())) {
            new AvatarAbilityChange().execute(e);
        }
        new CommandOverrides().execute(e);
    }
}
