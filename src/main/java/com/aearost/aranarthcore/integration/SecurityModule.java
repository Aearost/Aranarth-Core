package com.aearost.aranarthcore.integration;

import com.aearost.aranarthcore.AranarthCore;
import org.bukkit.entity.Player;

/**
 * Represents the private security module, which only private builds include and {@link SecurityHook} loads.
 */
public interface SecurityModule {

    /**
     * Starts the module once the rest of the plugin is enabled.
     *
     * @param plugin The plugin.
     */
    void enable(AranarthCore plugin);

    /**
     * Stops the module before the rest of the plugin is disabled.
     */
    void disable();

    /**
     * Checks a chat message before it is sent, and handles any rule it breaks.
     *
     * @param player The player sending the message.
     * @param message The message.
     * @return True if the message must not be sent.
     */
    boolean isChatBlocked(Player player, String message);
}
