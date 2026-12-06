package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.gui.GuiWarps;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.PendingTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Allows the player to warp to the input warp name.
 */
public class CommandWarp implements CommandExecutor {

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
                if (AranarthUtils.getWarps().isEmpty()) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.no_warps")));
                    return true;
                }
                GuiWarps gui = new GuiWarps(player);
                gui.openGui();
                return true;
            } else if (args.length == 1) {
                if (args[0].equalsIgnoreCase("create") || args[0].equalsIgnoreCase("delete")) {
                    if (player.hasPermission("aranarth.warp.modify")) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "warp create|delete <name>")));
                        return true;
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return true;
                    }
                } else {
                    for (Home warp : AranarthUtils.getWarps()) {
                        if (ChatUtils.stripColorFormatting(warp.getName()).equalsIgnoreCase(args[0])) {
                            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

                            // Cross-server warp: player on SMP trying to use a Survival warp
                            if (NetworkManager.isActive() && !warp.isSmpHome() && AranarthCore.isSmpServer()) {
                                double wx = warp.getLocation().getX();
                                double wy = warp.getLocation().getY();
                                double wz = warp.getLocation().getZ();
                                float wyaw = warp.getLocation().getYaw();
                                float wpitch = warp.getLocation().getPitch();
                                String survivalServer = AranarthCore.getInstance().getConfig()
                                        .getString("network.servers.survival", "survival");
                                AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                                        aranarthPlayer.isInAdminMode(), warp.getName(),
                                        Lang.getFor(player, "teleport.transferring_named", "name", warp.getName()), success -> {
                                            if (success) {
                                                NetworkManager.getInstance().saveInventoryAndTransfer(player, survivalServer,
                                                        new PendingTeleport(warp.getWorldName(), wx, wy, wz, wyaw, wpitch,
                                                                warp.getName(), Lang.getFor(player, "warp.teleported", "name", warp.getName())));
                                            }
                                        });
                                return true;
                            }

                            // Cross-server warp: player on Survival trying to use an SMP warp
                            if (NetworkManager.isActive() && warp.isSmpHome() && !AranarthCore.isSmpServer()) {
                                String smpWorldPart = warp.getWorldName().substring(4); // strip "smp:"
                                double wx = warp.getLocation().getX();
                                double wy = warp.getLocation().getY();
                                double wz = warp.getLocation().getZ();
                                float wyaw = warp.getLocation().getYaw();
                                float wpitch = warp.getLocation().getPitch();
                                String smpServer = AranarthCore.getInstance().getConfig()
                                        .getString("network.servers.smp", "smp");
                                AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                                        aranarthPlayer.isInAdminMode(), warp.getName(),
                                        Lang.getFor(player, "teleport.transferring_named", "name", warp.getName()), success -> {
                                            if (success) {
                                                NetworkManager.getInstance().saveInventoryAndTransfer(player, smpServer,
                                                        new PendingTeleport(smpWorldPart, wx, wy, wz, wyaw, wpitch,
                                                                warp.getName(), Lang.getFor(player, "warp.teleported", "name", warp.getName())));
                                            }
                                        });
                                return true;
                            }

                            // Guard: warp belongs to the other server but cross-server routing isn't
                            // available (NetworkManager inactive or warp has a null world). Refuse
                            // gracefully instead of trying a teleport that will fail as "unsafe".
                            boolean warpIsForOtherServer = (warp.isSmpHome() != AranarthCore.isSmpServer());
                            if (warpIsForOtherServer || Objects.isNull(warp.getLocation().getWorld())) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.not_available")));
                                return true;
                            }

                            // Same-server warp
                            AranarthUtils.teleportPlayer(player, player.getLocation(), warp.getLocation(), aranarthPlayer.isInAdminMode(), warp.getName(),
                                    Lang.getFor(player, "warp.teleported", "name", warp.getName()), success -> {
                                        if (success) {
                                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.teleported", "name", warp.getName())));
                                        } else {
                                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.could_not", "name", warp.getName())));
                                        }
                                    });
                            return true;
                        }
                    }
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.not_found", "name", args[0])));
                    return true;
                }
            } else {
                if (args[0].equalsIgnoreCase("create")) {
                    if (player.hasPermission("aranarth.warp.modify")) {
                        String warpName = ChatUtils.translateToColor(args[1]);
                        warpName = ChatUtils.removeSpecialCharacters(warpName);
                        for (Home warp : AranarthUtils.getWarps()) {
                            if (ChatUtils.stripColorFormatting(warp.getName()).equalsIgnoreCase(ChatUtils.stripColorFormatting(warpName))) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.already_exists", "name", warpName)));
                                return true;
                            }
                        }

                        Home warp = new Home(warpName, player.getLocation(), Material.BARRIER);
                        AranarthUtils.addWarp(warp);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.added", "name", warp.getName())));
                        return true;
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return true;
                    }
                } else if (args[0].equalsIgnoreCase("delete")) {
                    if (player.hasPermission("aranarth.warp.modify")) {
                        Home warpToDelete = null;
                        for (Home warp : AranarthUtils.getWarps()) {
                            if (ChatUtils.stripColorFormatting(warp.getName()).equalsIgnoreCase(args[1])) {
                                warpToDelete = warp;
                                break;
                            }
                        }

                        if (Objects.nonNull(warpToDelete)) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.removed", "name", warpToDelete.getName())));
                            AranarthUtils.removeWarp(warpToDelete);
                            return true;
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.not_found", "name", args[1])));
                            return true;
                        }
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return true;
                    }
                }
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
        return false;
    }
}
