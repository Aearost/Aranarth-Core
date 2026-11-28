package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.PendingTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.ResourceWorldUtils;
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
 * Teleports the player to the Resource world, sharing the Resource inventory.
 */
public class CommandResource implements CommandExecutor {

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

            // The resource world is still being reset and pre-generated
            if (ResourceWorldUtils.isLockedFor(player, "resource")) {
                ResourceWorldUtils.sendLockedMessage(player);
                return true;
            }

            if (System.currentTimeMillis() < aranarthPlayer.getLastWorldCommandUse() + 60000) {
                if (!aranarthPlayer.isInAdminMode()) {
                    int wait = (int) ((aranarthPlayer.getLastWorldCommandUse() + 60000) - System.currentTimeMillis()) / 1000;
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.world_cooldown", "seconds", String.valueOf(wait))));
                    return true;
                }
            }

            // On the SMP server: transfer to Survival, which will dispatch /resource on arrival.
            if (AranarthCore.isSmpServer() && NetworkManager.isActive()) {
                AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                        aranarthPlayer.isInAdminMode(), Lang.getFor(player, "teleport.title_resource"), Lang.getFor(player, "teleport.transferring_resource"),
                        success -> {
                            if (success) {
                                PendingTeleport resourcePt = PendingTeleport.forCommand(
                                        "resource", Lang.getFor(player, "teleport.title_resource"), Lang.getFor(player, "teleport.to_resource"));
                                String survivalServerName = AranarthCore.getInstance().getConfig()
                                        .getString("network.servers.survival", "survival");
                                NetworkManager.getInstance().saveInventoryAndTransfer(player, survivalServerName, resourcePt);
                            }
                        });
                return true;
            }

            World resource = Bukkit.getWorld("resource");
            Random random = new Random();
            Location selectedLocation = null;
            boolean isLocationFound = false;
            while (!isLocationFound) {
                int x = random.nextInt(4501) - 2500;
                int z = random.nextInt(4501) - 2500;
                if (resource.getHighestBlockAt(x, z).getType() != Material.WATER) {
                    isLocationFound = true;
                    selectedLocation = resource.getHighestBlockAt(x, z).getLocation();
                    selectedLocation.add(0, 1, 0);
                }
            }

            AranarthUtils.teleportPlayer(player, player.getLocation(), selectedLocation, aranarthPlayer.isInAdminMode(),
                    Lang.getFor(player, "teleport.title_resource"), Lang.getFor(player, "teleport.to_resource"), success -> {
                        if (success) {
                            aranarthPlayer.setLastWorldCommandUse(System.currentTimeMillis());
                            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.to_resource")));
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.could_not_resource")));
                        }
                    });
            return true;
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
    }
}
