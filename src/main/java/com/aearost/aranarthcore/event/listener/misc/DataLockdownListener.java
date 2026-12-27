package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

/**
 * Refuses every connection while AranarthCore is locked because its core data could not be loaded.
 */
public class DataLockdownListener implements Listener {

    /**
     * Refuses a player who tries to join while the core data is missing.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, ChatUtils.translateToColor(Lang.getDefault("join.data_locked")));
    }
}
