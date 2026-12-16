package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PermissionUtils;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sets the player in admin mode, allowing them to bypass land claims, chest protections, etc.
 */
public class CommandAdmin {

    /**
     * @param sender The user that entered the command.
     * @param args The arguments of the command.
     */
    public static boolean onCommand(CommandSender sender, String[] args) {
        if (sender instanceof Player player) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

            if (!player.hasPermission("aranarth.adminmode")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                return true;
            }

            if (aranarthPlayer.isInAdminMode()) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "admin.mode_exit")));
                aranarthPlayer.setInAdminMode(false);
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "admin.mode_enter")));
                aranarthPlayer.setInAdminMode(true);
            }
            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
            // Admin mode lifts the SMP visitor restrictions
            PermissionUtils.evaluatePlayerPermissions(player);
            return true;
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
    }
}
