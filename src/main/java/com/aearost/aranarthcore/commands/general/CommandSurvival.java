package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.PendingTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.Random;

/**
 * Teleports the player to the Survival world, sharing the Survival inventory.
 */
public class CommandSurvival implements CommandExecutor {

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
            if (Objects.nonNull(AranarthUtils.getTeleportTask(player.getUniqueId()))) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.already_teleporting")));
                return true;
            }

            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

            if (System.currentTimeMillis() < aranarthPlayer.getLastWorldCommandUse() + 60000) {
                if (!aranarthPlayer.isInAdminMode()) {
                    int wait = (int) ((aranarthPlayer.getLastWorldCommandUse() + 60000) - System.currentTimeMillis()) / 1000;
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.world_cooldown", "seconds", String.valueOf(wait))));
                    return true;
                }
            }

            // On the SMP server: countdown here first, then transfer to Survival for RTP on arrival.
            if (AranarthCore.isSmpServer() && NetworkManager.isActive()) {
                AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                        aranarthPlayer.isInAdminMode(), Lang.getFor(player, "teleport.title_survival"), Lang.getFor(player, "teleport.transferring_survival"),
                        success -> {
                            if (success) {
                                PendingTeleport survivalPt =
                                        PendingTeleport.forCommand(
                                                "survival", Lang.getFor(player, "teleport.title_survival"), Lang.getFor(player, "teleport.to_survival"));
                                String survivalServerName = AranarthCore.getInstance().getConfig()
                                        .getString("network.servers.survival", "survival");
                                NetworkManager.getInstance().saveInventoryAndTransfer(player, survivalServerName, survivalPt);
                            }
                        });
                return true;
            }

            World world = Bukkit.getWorld("world");
            Random random = new Random();
            Location selectedLocation = null;
            boolean isLocationFound = false;
            while (!isLocationFound) {
                int x = random.nextInt(24501) - 12250;
                int z = random.nextInt(24501) - 12250;
                if (world.getHighestBlockAt(x, z).getType() != Material.WATER
                        && Objects.isNull(DominionUtils.getDominionOfChunk(world.getChunkAt(x >> 4, z >> 4)))) {
                    isLocationFound = true;
                    selectedLocation = world.getHighestBlockAt(x, z).getLocation();
                    selectedLocation.add(0, 1, 0);
                }
            }

            AranarthUtils.teleportPlayer(player, player.getLocation(), selectedLocation, aranarthPlayer.isInAdminMode(),
                    Lang.getFor(player, "teleport.title_survival"), Lang.getFor(player, "teleport.to_survival"), success -> {
                        if (success) {
                            aranarthPlayer.setLastWorldCommandUse(System.currentTimeMillis());
                            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.to_survival")));
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.could_not_survival")));
                        }
                    });
            return true;
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
    }
}
