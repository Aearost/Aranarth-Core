package com.aearost.aranarthcore.event.player;

import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.Locale;

/**
 * Handles lowercasing the label of a command typed by a player, so that {@code /EC} runs {@code /ec}.
 */
public class CommandLabelLowercase {

    /**
     * Lowercases the command label while leaving every argument exactly as typed.
     *
     * @param e The event.
     */
    public void execute(PlayerCommandPreprocessEvent e) {
        String message = e.getMessage();
        int spaceIndex = message.indexOf(' ');
        String label = spaceIndex == -1 ? message : message.substring(0, spaceIndex);
        String lowercaseLabel = label.toLowerCase(Locale.ROOT);
        if (label.equals(lowercaseLabel)) {
            return;
        }

        e.setMessage(lowercaseLabel + message.substring(label.length()));
    }
}
