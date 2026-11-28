package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.gui.GuiHomes;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.PendingTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Allows the player to teleport to one of their homes
 */
public class CommandHome implements CommandExecutor {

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
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            if (args.length >= 1) {
                StringBuilder homeNameBuilder = new StringBuilder();
                for (int i = 0; i < args.length; i++) {
                    homeNameBuilder.append(args[i]);
                    if (i < args.length - 1) {
                        homeNameBuilder.append(" ");
                    }
                }

                String homeName = homeNameBuilder.toString();

                // "Bed" is reserved for the player's bed spawn
                if (AranarthUtils.isReservedHomeName(homeName)) {
                    AranarthUtils.teleportToBedSpawn(player);
                    return true;
                }

                for (Home home : aranarthPlayer.getHomes()) {
                    if (homeName.equalsIgnoreCase(ChatUtils.stripColorFormatting(home.getName()))) {
                        if (home.isSmpHome() && !AranarthUtils.isOriginalPlayer(player.getUniqueId())) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.no_og_smp")));
                            return true;
                        }
                        boolean networkActive = NetworkManager.isActive();

                        // Survival server - SMP home: transfer to SMP then teleport there
                        if (networkActive && home.isSmpHome() && !AranarthCore.isSmpServer()) {
                            String smpWorldPart = home.getWorldName().substring(4); // strip "smp:"
                            double hx = home.getLocation().getX();
                            double hy = home.getLocation().getY();
                            double hz = home.getLocation().getZ();
                            float hyaw = home.getLocation().getYaw();
                            float hpitch = home.getLocation().getPitch();
                            String smpServer = AranarthCore.getInstance().getConfig()
                                    .getString("network.servers.smp", "smp");
                            AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                                    aranarthPlayer.isInAdminMode(), home.getName(), Lang.getFor(player, "teleport.transferring_named", "name", home.getName()),
                                    success -> {
                                        if (success) {
                                            NetworkManager.getInstance().saveInventoryAndTransfer(player, smpServer,
                                                    new PendingTeleport(smpWorldPart, hx, hy, hz, hyaw, hpitch,
                                                            home.getName(), Lang.getFor(player, "home.teleported", "name", home.getName())));
                                        }
                                    });
                            return true;
                        }

                        // SMP server - Survival home: transfer to Survival then teleport there
                        if (networkActive && !home.isSmpHome() && AranarthCore.isSmpServer()) {
                            double hx = home.getLocation().getX();
                            double hy = home.getLocation().getY();
                            double hz = home.getLocation().getZ();
                            float hyaw = home.getLocation().getYaw();
                            float hpitch = home.getLocation().getPitch();
                            String survivalServer = AranarthCore.getInstance().getConfig()
                                    .getString("network.servers.survival", "survival");
                            AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                                    aranarthPlayer.isInAdminMode(), home.getName(), Lang.getFor(player, "teleport.transferring_named", "name", home.getName()),
                                    success -> {
                                        if (success) {
                                            NetworkManager.getInstance().saveInventoryAndTransfer(player, survivalServer,
                                                    new PendingTeleport(home.getWorldName(), hx, hy, hz, hyaw, hpitch,
                                                            home.getName(), Lang.getFor(player, "home.teleported", "name", home.getName())));
                                        }
                                    });
                            return true;
                        }

                        // Same-server home
                        AranarthUtils.teleportPlayer(player, player.getLocation(), home.getLocation(), aranarthPlayer.isInAdminMode(), home.getName(),
                                Lang.getFor(player, "home.teleported", "name", home.getName()), success -> {
                                    if (success) {
                                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.teleported", "name", home.getName())));
                                    } else {
                                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.failed", "name", home.getName())));
                                    }
                                });
                        return true;
                    }
                }
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.not_found")));
            } else {
                // The GUI still opens when the only entry is the bed spawn
                if (aranarthPlayer.getHomes().isEmpty() && Objects.isNull(player.getBedSpawnLocation())) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.no_homes")));
                } else {
                    GuiHomes gui = new GuiHomes(player);
                    gui.openGui();
                    return true;
                }
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
        }
        return false;
    }
}
