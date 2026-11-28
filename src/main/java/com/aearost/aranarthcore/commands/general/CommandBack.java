package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.PendingTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Teleports the player back to their last known location.
 */
public class CommandBack implements CommandExecutor {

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
            if (!player.hasPermission("aranarth.back")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                return true;
            }

            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            if (Objects.nonNull(aranarthPlayer.getLastKnownTeleportLocation())) {
                AranarthUtils.teleportPlayer(player, player.getLocation(), aranarthPlayer.getLastKnownTeleportLocation(), aranarthPlayer.isInAdminMode(),
                        Lang.getFor(player, "teleport.title_previous"), Lang.getFor(player, "teleport.returned"), success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.returned")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.could_not_return")));
                            }
                        });
                return true;
            } else if (NetworkManager.isActive()) {
                // Check for a cross-server /back location (set on cross-server arrival)
                String crossBack = NetworkManager.getInstance().consumeCrossServerBack(player.getUniqueId());
                if (Objects.nonNull(crossBack)) {
                    // Format: "serverKey|world|x|y|z|yaw|pitch"
                    String[] parts = crossBack.split("\\|", 7);
                    if (parts.length == 7) {
                        String serverKey = parts[0];
                        String world = parts[1];
                        double bx = Double.parseDouble(parts[2]);
                        double by = Double.parseDouble(parts[3]);
                        double bz = Double.parseDouble(parts[4]);
                        float byaw = Float.parseFloat(parts[5]);
                        float bpitch = Float.parseFloat(parts[6]);
                        String targetServer = AranarthCore.getInstance().getConfig()
                                .getString("network.servers." + serverKey, serverKey);
                        AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                                aranarthPlayer.isInAdminMode(), Lang.getFor(player, "teleport.title_previous"),
                                Lang.getFor(player, "teleport.transferring_previous"), success -> {
                                    if (success) {
                                        NetworkManager.getInstance().saveInventoryAndTransfer(player, targetServer,
                                                new PendingTeleport(world, bx, by, bz, byaw, bpitch,
                                                        Lang.getFor(player, "teleport.title_previous"), Lang.getFor(player, "teleport.returned")));
                                    }
                                });
                        return true;
                    }
                }
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.no_previous")));
                return true;
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.no_previous")));
                return true;
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
    }
}
