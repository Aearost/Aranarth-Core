package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DateUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.CommandSender;

/**
 * Toggles full snow on both servers for testing purposes, which greatly speeds up how quickly snow and ice form and melt.
 */
public class CommandFullSnow {

    /**
     * Toggles full snow. Access is limited to {@code aranarth.ac.owner} through {@code CommandAC.OWNER_SUBCOMMANDS}.
     *
     * @param sender The user that entered the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    public static boolean onCommand(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "ac fullsnow")));
            return true;
        }

        boolean isEnabling = !DateUtils.isFullSnow();
        DateUtils.setFullSnow(isEnabling);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishFullSnow(isEnabling);
        }

        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, isEnabling ? "ac.fullsnow_enabled" : "ac.fullsnow_disabled")));
        return true;
    }
}
