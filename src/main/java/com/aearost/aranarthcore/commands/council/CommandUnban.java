package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Punishment;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PunishmentUtils;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.ban.ProfileBanList;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Unbans the specified player before their ban duration ends.
 */
public class CommandUnban {

    /**
     * @param sender The user that entered the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    public static boolean onCommand(CommandSender sender, String[] args) {
        if (sender instanceof Player player) {
            if (player.hasPermission("aranarth.unban")) {
                unbanPlayer(sender, args);
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            }
        } else {
            unbanPlayer(sender, args);
        }
        return true;
    }

    /**
     * Helper method to unban the input player.
     *
     * @param sender The user that entered the command.
     * @param args The arguments of the command.
     */
    private static void unbanPlayer(CommandSender sender, String[] args) {
        if (args.length == 1) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "ac unban <player> <reason>")));
            return;
        }

        UUID senderUuid = null;
        if (sender instanceof Player senderPlayer) {
            senderUuid = senderPlayer.getUniqueId();
        }

        UUID uuid = AranarthUtils.getUUIDFromUsername(args[1]);
        if (Objects.nonNull(uuid)) {
            if (args.length >= 3) {
                StringBuilder reason = new StringBuilder();
                for (int i = 2; i < args.length; i++) {
                    reason.append(args[i]);
                    if (i < args.length - 1) {
                        reason.append(" ");
                    }
                }

                OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

                ProfileBanList profileBanList = Bukkit.getBanList(BanList.Type.PROFILE);
                if (Objects.isNull(profileBanList.getBanEntry(player.getPlayerProfile()))) {
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_banned", "name", aranarthPlayer.getNickname())));
                    return;
                }
                profileBanList.pardon(player.getPlayerProfile());

                Punishment punishment = new Punishment(uuid, LocalDateTime.now(), "UNBAN", reason.toString(), senderUuid);
                AranarthUtils.addPunishment(uuid, punishment, false);
                PunishmentUtils.issued(punishment, AranarthUtils.getNickname(player), "", -1);
                sender.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(sender, "unban.success", "player", AranarthUtils.getNickname(player), "reason", reason.toString())));
            } else {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "unban.must_specify_reason")));
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", args[1])));
        }
    }
}
