package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PermissionUtils;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.UUID;

/**
 * AC subcommand for managing the OG player list.
 */
public class CommandOG {

    public static boolean onCommand(CommandSender sender, String[] args) {
        if (sender instanceof Player player) {
            if (!player.hasPermission("aranarth.og")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                return true;
            }
        }

        if (args.length < 3) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "ac og <add|remove> <player>")));
            return true;
        }

        String targetName = args[2];
        UUID targetUuid = AranarthUtils.getUUIDFromUsername(targetName);
        if (Objects.isNull(targetUuid)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", targetName)));
            return true;
        }

        switch (args[1].toLowerCase()) {
            case "add" -> {
                if (AranarthUtils.isOriginalPlayer(targetUuid)) {
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "og.already_og", "name", targetName)));
                } else {
                    AranarthUtils.addOriginalPlayer(targetUuid);
                    PersistenceUtils.saveOriginalPlayer(targetUuid, true);
                    if (NetworkManager.isActive()) {
                        NetworkManager.getInstance().publishOriginalPlayerUpdate(targetUuid, true);
                    }
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "og.added", "player", targetName)));
                }
            }
            case "remove" -> {
                if (!AranarthUtils.isOriginalPlayer(targetUuid)) {
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "og.not_og", "name", targetName)));
                } else {
                    AranarthUtils.removeOriginalPlayer(targetUuid);
                    PersistenceUtils.saveOriginalPlayer(targetUuid, false);
                    if (NetworkManager.isActive()) {
                        NetworkManager.getInstance().publishOriginalPlayerUpdate(targetUuid, false);
                    }
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "og.removed", "player", targetName)));
                }
            }
            default -> sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "ac og <add|remove> <player>")));
        }

        // Becoming or no longer being an OG player changes what they may do, such as visiting the SMP
        Player target = Bukkit.getPlayer(targetUuid);
        if (Objects.nonNull(target)) {
            PermissionUtils.evaluatePlayerPermissions(target);
        }
        return true;
    }
}
