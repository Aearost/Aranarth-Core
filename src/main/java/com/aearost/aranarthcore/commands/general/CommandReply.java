package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AfkUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.EmojiUtils;
import com.aearost.aranarthcore.utils.Lang;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.UUID;

/**
 * Replies to the last received message.
 */
public class CommandReply implements CommandExecutor {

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
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "reply <message>")));
                return false;
            }

            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            UUID lastMessaged = aranarthPlayer.getLastReceivedMessage();
            if (Objects.isNull(lastMessaged)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "message.no_reply")));
                return false;
            } else {
                OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(lastMessaged);
                // Vanished players appear offline
                if (AranarthUtils.isVanishedFrom(player, lastMessaged)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "message.player_offline")));
                    return false;
                }
                if (!offlinePlayer.isOnline()) {
                    // Check if the target is on another server before giving up
                    if (NetworkManager.isActive()) {
                        NetworkPlayer remoteTarget = NetworkManager.getInstance().getRemotePlayer(lastMessaged);
                        if (Objects.nonNull(remoteTarget)) {
                            AranarthPlayer targetAp = AranarthUtils.getPlayer(lastMessaged);
                            if (Objects.nonNull(targetAp) && targetAp.isTogglingMessages() && !player.hasPermission("aranarth.toggle.bypass")) {
                                String targetNick = targetAp.getNickname().isEmpty()
                                        ? remoteTarget.getUsername()
                                        : ChatUtils.stripColorFormatting(targetAp.getNickname());
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "message.toggling", "player", targetNick)));
                                return true;
                            }
                            StringBuilder msg = new StringBuilder();
                            for (int i = 0; i < args.length; i++) {
                                msg.append(args[i]);
                                if (i < args.length - 1) {
                                    msg.append(" ");
                                }
                            }
                            String assembledMsg = EmojiUtils.translateFor(player, msg.toString());
                            String formattedMsg;
                            if (player.hasPermission("aranarth.chat.hex")) {
                                formattedMsg = ChatUtils.translateHexPlayerColor(player, assembledMsg, "aranarth.chat.gradient");
                            } else if (player.hasPermission("aranarth.chat.color")) {
                                formattedMsg = ChatUtils.playerColorChat(assembledMsg);
                            } else {
                                formattedMsg = assembledMsg;
                            }
                            String senderNickname = aranarthPlayer.getNickname().isEmpty()
                                    ? player.getName()
                                    : aranarthPlayer.getNickname();
                            String targetNickname = remoteTarget.getNickname().isEmpty()
                                    ? remoteTarget.getUsername()
                                    : remoteTarget.getNickname();
                            String prefixStart = "&7⊰&r";
                            String prefixEnd = "&7⊱&r";
                            Component senderPrefixComp = LegacyComponentSerializer.legacySection().deserialize(
                                    ChatUtils.translateToColor(prefixStart + Lang.getFor(player, "message.to") + targetNickname + prefixEnd + " &7&o>> &e&o"));
                            Component senderMsgComp = senderPrefixComp.append(
                                    LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor("&e&o") + formattedMsg));
                            player.sendMessage(ChatUtils.clickableCommand(senderMsgComp,
                                    ChatUtils.translateToColor(Lang.getFor(player, "message.hover_message", "player", targetNickname)),
                                    "/msg " + remoteTarget.getUsername() + " ", true));
                            aranarthPlayer.setLastReceivedMessage(lastMessaged);
                            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                            NetworkManager.getInstance().publishDirectMessage(player.getUniqueId(), senderNickname, lastMessaged, formattedMsg);
                            AfkUtils.warnIfTargetAfk(player, lastMessaged);
                            return true;
                        }
                    }
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "message.player_offline")));
                    return false;
                }

                AranarthPlayer targetAranarthPlayer = AranarthUtils.getPlayer(lastMessaged);
                if (targetAranarthPlayer.isTogglingMessages() && !player.hasPermission("aranarth.toggle.bypass")) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "message.toggling", "player", targetAranarthPlayer.getNickname())));
                    return true;
                }

                ChatUtils.sendPrivateMessage(player, offlinePlayer.getPlayer(), args, true);
                AfkUtils.warnIfTargetAfk(player, lastMessaged);
                return true;
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return false;
        }
    }
}
