package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.player.AvatarAbilityChange;
import com.aearost.aranarthcore.event.player.CommandOverrides;
import com.aearost.aranarthcore.utils.AvatarUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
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
