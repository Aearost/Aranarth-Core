package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.UUID;

/**
 * Provides the number of deaths of the input player.
 */
public class CommandDeaths implements CommandExecutor {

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
            // List their own deaths
            if (args.length == 0) {
                int deathCount = AranarthUtils.getKillsOrDeathsInWorld(player.getUniqueId(), player.getWorld(), false);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "deaths.self", "count", deathCount)));
                return true;
            } else {
                UUID targetUuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[0]);
                if (Objects.nonNull(targetUuid)) {
                    int deathCount = AranarthUtils.getKillsOrDeathsInWorld(targetUuid, player.getWorld(), false);
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(targetUuid);
                    String displayName;
                    if (Objects.nonNull(aranarthPlayer)) {
                        displayName = aranarthPlayer.getNickname();
                    } else {
                        NetworkPlayer remote = NetworkManager.isActive() ? NetworkManager.getInstance().getRemotePlayer(targetUuid) : null;
                        if (Objects.nonNull(remote)) {
                            String nick = remote.getNickname();
                            displayName = (Objects.isNull(nick) || nick.isEmpty()) ? remote.getUsername() : ChatUtils.stripColorFormatting(nick);
                        } else {
                            String bukkit = Bukkit.getOfflinePlayer(targetUuid).getName();
                            displayName = Objects.nonNull(bukkit) ? bukkit : args[0];
                        }
                    }
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "deaths.other", "player", displayName, "count", deathCount)));
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", args[0])));
                }
                return true;
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
    }
}
