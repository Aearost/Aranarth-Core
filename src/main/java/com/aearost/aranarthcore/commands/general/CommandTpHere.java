package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AfkUtils;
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
 * Sends a request to the input player to have them teleport to the player's location.
 */
public class CommandTpHere implements CommandExecutor {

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
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "tphere <player>")));
                return true;
            } else {
                UUID targetUUID = AranarthUtils.getUUIDFromUsernameOrNickname(args[0]);
                // Fall back to remote roster for players who have never joined this server
                if (Objects.isNull(targetUUID) && NetworkManager.isActive()) {
                    for (NetworkPlayer np : NetworkManager.getInstance().getRemoteRoster().values()) {
                        if (np.getUsername().equalsIgnoreCase(args[0])
                                || (!np.getNickname().isEmpty() && ChatUtils.stripColorFormatting(np.getNickname()).equalsIgnoreCase(args[0]))) {
                            targetUUID = np.getUuid();
                            break;
                        }
                    }
                }
                // Vanished players appear offline
                if (Objects.nonNull(targetUUID) && AranarthUtils.isVanishedFrom(player, targetUUID)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.offline", "name", args[0])));
                    return true;
                }
                if (Objects.nonNull(targetUUID)) {
                    Player target = Bukkit.getPlayer(targetUUID);
                    if (Objects.nonNull(target)) {
                        // Same-server tphere request
                        if (player.getUniqueId().equals(target.getUniqueId())) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.cannot_self")));
                            return true;
                        }

                        AranarthPlayer targetPlayer = AranarthUtils.getPlayer(target.getUniqueId());
                        if (targetPlayer.isTogglingTp()) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.not_accepting", "player", targetPlayer.getNickname())));
                            return true;
                        }

                        AranarthPlayer senderPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                        // Clear any stale /tp request so CommandTpAccept takes the correct branch
                        targetPlayer.setTeleportFromUuid(null);
                        targetPlayer.setTeleportToUuid(player.getUniqueId());
                        AranarthUtils.setPlayer(target.getUniqueId(), targetPlayer);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.tphere_sent", "player", targetPlayer.getNickname())));
                        target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "teleport.tphere_received", "player", senderPlayer.getNickname())));
                        target.sendMessage(ChatUtils.buildTpAcceptDenyPrompt(target));
                        AranarthUtils.playTeleportSound(player);
                        AranarthUtils.playTeleportSound(target);
                        AfkUtils.warnIfTargetAfk(player, targetUUID);
                    } else if (NetworkManager.isActive()) {
                        // Target is on another server
                        NetworkPlayer remoteTarget = NetworkManager.getInstance().getRemotePlayer(targetUUID);
                        if (Objects.isNull(remoteTarget)) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.offline", "name", args[0])));
                            return true;
                        }
                        if (player.getUniqueId().equals(targetUUID)) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.cannot_self")));
                            return true;
                        }
                        AranarthPlayer senderPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.tphere_sent", "player", remoteTarget.getNickname())));
                        NetworkManager.getInstance().publishTpRequest(
                                player.getUniqueId(),
                                senderPlayer.getNickname().isEmpty() ? player.getName() : senderPlayer.getNickname(),
                                targetUUID,
                                true);
                        AranarthUtils.playTeleportSound(player);
                        AfkUtils.warnIfTargetAfk(player, targetUUID);
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.offline", "name", args[0])));
                    }
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.offline", "name", args[0])));
                }
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
        }
        return true;
    }
}
