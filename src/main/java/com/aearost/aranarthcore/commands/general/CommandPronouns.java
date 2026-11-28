package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.enums.Pronouns;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Allows players to change their pronouns.
 */
public class CommandPronouns implements CommandExecutor {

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
            if (args.length == 0) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "pronouns <pronouns>")));
                return true;
            }

            if (args.length > 0) {
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                if (args[0].equalsIgnoreCase("MALE")) {
                    aranarthPlayer.setPronouns(Pronouns.MALE);
                } else if (args[0].equalsIgnoreCase("FEMALE")) {
                    aranarthPlayer.setPronouns(Pronouns.FEMALE);
                } else if (args[0].equalsIgnoreCase("NEUTRAL")) {
                    aranarthPlayer.setPronouns(Pronouns.NEUTRAL);
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "pronouns.unsupported")));
                    return true;
                }

                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                NetworkManager.getInstance().publishPronounsUpdate(player.getUniqueId(), aranarthPlayer.getPronouns().name());
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "pronouns.updated")));
                return true;
            }
            return true;
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
    }
}
