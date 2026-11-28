package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.gui.GuiVoteShop;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Provides the player with a GUI of the vote shop.
 */
public class CommandVoteShop implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (sender instanceof Player player) {
            String worldName = player.getWorld().getName();
            if (AranarthUtils.isSurvivalWorld(worldName)) {
                GuiVoteShop gui = new GuiVoteShop(player);
                gui.openGui();
                return true;
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.survival_only")));
                return true;
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
    }
}
