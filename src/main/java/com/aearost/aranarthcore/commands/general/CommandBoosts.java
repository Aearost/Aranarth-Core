package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.Boost;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Objects;
import java.util.UUID;

/**
 * Allows plays to view all active server boosts.
 * Additionally allows for council members to add or remove boosts.
 */
public class CommandBoosts implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        // Display all active boosts
        if (args.length == 0) {
            displayBoosts(sender);
        } else {
            if (sender instanceof Player player) {
                if (!player.hasPermission("aranarth.boosts.modify")) {
                    displayBoosts(sender);
                    return true;
                }
            }

            if (args.length <= 1) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "boosts <add/remove> <type> [user]")));
                return true;
            } else {
                if (args[0].equals("add") || args[0].equals("remove")) {
                    Boost applied = null;
                    for (Boost boost : Boost.values()) {
                        if (boost.name().equalsIgnoreCase(args[1])) {
                            applied = boost;
                        }
                    }

                    if (Objects.nonNull(applied)) {
                        // Adding a boost
                        if (args[0].equals("add")) {
                            // Store purchases are run from console on both servers and must only be processed on the Survival server
                            if (!(sender instanceof Player) && AranarthCore.isSmpServer()) {
                                return true;
                            }

                            // If a user was entered, attempt to resolve their UUID
                            UUID uuid = null;
                            if (args.length >= 3) {
                                uuid = AranarthUtils.getUUIDFromUsername(args[2]);
                            }
                            AranarthUtils.addServerBoost(applied, null, uuid, false);
                            return true;
                        } else {
                            // Removing a boost
                            AranarthUtils.removeServerBoost(applied);
                            return true;
                        }
                    } else {
                        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "boost.not_found")));
                        return true;
                    }
                } else {
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "boosts <add/remove> <type> <user>")));
                    return true;
                }
            }
        }
        return false;
    }

    private void displayBoosts(CommandSender sender) {
        HashMap<Boost, LocalDateTime> boosts = AranarthUtils.getServerBoosts();
        if (boosts.isEmpty()) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "boost.no_active")));
        } else {
            sender.sendMessage(ChatUtils.translateToColor(Lang.getFor(sender, "boost.list_header")));
            HashMap<String, String> activeBoosts = AranarthUtils.getActiveServerBoostsMessages();
            for (String boost : activeBoosts.keySet()) {
                sender.sendMessage(ChatUtils.translateToColor(Lang.resolve(sender, boost) + " &7| " + activeBoosts.get(boost)));
            }
        }
    }
}
