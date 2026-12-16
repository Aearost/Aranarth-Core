package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AfkUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Allows the player to toggle their AFK status, optionally with a reason shown to other players.
 */
public class CommandAfk implements CommandExecutor {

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

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (AfkUtils.isAfk(aranarthPlayer)) {
            AfkUtils.toggleAfkStatus(player.getUniqueId(), false);
            return true;
        }

        String reason = null;
        if (args.length > 0) {
            reason = AfkUtils.formatReason(player, String.join(" ", args));
            if (AfkUtils.getVisibleLength(reason) > AfkUtils.MAX_REASON_LENGTH) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "afk.reason_too_long", "max", AfkUtils.MAX_REASON_LENGTH)));
                return true;
            }
            // A muted player still goes AFK, but cannot use the reason to talk to everyone
            if (ChatUtils.isPlayerMuted(player)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.muted")));
                reason = null;
            }
        }

        AfkUtils.enterAfkManually(player, reason);
        return true;
    }
}
