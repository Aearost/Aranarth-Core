package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.gui.GuiChatGameStats;
import com.aearost.aranarthcore.gui.GuiTopGuesses;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Allows the player to see the chat game leaderboard, ranked overall or by one game, or one player's chat game stats.
 */
public class CommandTopGuesses implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
        if (!player.hasPermission("aranarth.topguesses")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            return true;
        }

        if (args.length == 0) {
            GuiTopGuesses.open(player, 0, null);
            return true;
        }

        // Game names are checked before player names
        ChatGameType type = ChatGameType.fromInput(args[0]);
        if (Objects.nonNull(type)) {
            GuiTopGuesses.open(player, 0, type);
        } else {
            GuiChatGameStats.openByName(player, args[0]);
        }
        return true;
    }
}
