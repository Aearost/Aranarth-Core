package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Displays information regarding the input player.
 */
public class CommandPetTransfer implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "pettransfer <player>")));
            return true;
        } else {
            if (sender instanceof Player player) {
                boolean isPlayerFound = false;
                // Does the player exist
                for (OfflinePlayer offlinePlayer : Bukkit.getOfflinePlayers()) {
                    if (Objects.nonNull(AranarthUtils.getPlayer(offlinePlayer.getUniqueId()))) {
                        if (offlinePlayer.getName().equalsIgnoreCase(args[0])) {
                            if (offlinePlayer.getUniqueId().equals(player.getUniqueId())) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "pet.already_owner")));
                                return true;
                            }

                            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                            aranarthPlayer.setPetTransferUuid(offlinePlayer.getUniqueId());
                            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "pet.transfer_prompt", "player", offlinePlayer.getName())));
                            isPlayerFound = true;
                            return true;
                        }
                    }
                }
                if (!isPlayerFound) {
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", args[0])));
                    return true;
                }
            }
        }
        return true;
    }
}
