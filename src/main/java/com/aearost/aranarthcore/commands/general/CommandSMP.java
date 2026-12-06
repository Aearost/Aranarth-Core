package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.PendingTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Teleports the player to the SMP world, sharing the SMP inventory.
 */
public class CommandSMP implements CommandExecutor {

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
            if (!AranarthUtils.isOriginalPlayer(player.getUniqueId())) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "access.smp_restricted")));
                return true;
            }

            // If already on the SMP server, teleport to SMP spawn
            if (AranarthCore.isSmpServer()) {
                if (Objects.nonNull(AranarthUtils.getTeleportTask(player.getUniqueId()))) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.already_teleporting")));
                    return true;
                }
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                Location smpSpawn = new Location(Bukkit.getWorld(AranarthCore.getSmpMainWorldName()), 0.5, 120, 3, 180, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), smpSpawn, aranarthPlayer.isInAdminMode(), "&e&lSMP",
                        Lang.getFor(player, "teleport.to_smp"), success -> {
                            if (!success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.could_not_smp")));
                            }
                        });
                return true;
            }

            if (Objects.nonNull(AranarthUtils.getTeleportTask(player.getUniqueId()))) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.already_teleporting")));
                return true;
            }

            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

            if (AranarthCore.isPublicServer() && NetworkManager.isActive()) {
                // Countdown on this server first, then transfer on completion.
                AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                        aranarthPlayer.isInAdminMode(), "&e&lSMP", Lang.getFor(player, "teleport.transferring_smp"), success -> {
                            if (success) {
                                PendingTeleport smpPt =
                                        new PendingTeleport(
                                                "world", 0.5, 120.0, 3.0, 180.0f, 0.0f,
                                                "&e&lSMP", Lang.getFor(player, "teleport.to_smp"));
                                String smpServerName = AranarthCore.getInstance().getConfig()
                                        .getString("network.servers.smp", "smp");
                                NetworkManager.getInstance().saveInventoryAndTransfer(player, smpServerName, smpPt);
                            }
                        });
            } else {
                // Test server (or public server without active networking): local teleport as before.
                Location smpSpawn = new Location(Bukkit.getWorld(AranarthCore.getSmpMainWorldName()), 0.5, 120, 3, 180, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), smpSpawn, aranarthPlayer.isInAdminMode(), "&e&lSMP",
                        Lang.getFor(player, "teleport.to_smp"), success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.to_smp")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.could_not_smp")));
                            }
                        });
            }
            return true;
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
    }
}
