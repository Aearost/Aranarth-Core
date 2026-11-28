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
 * Teleports the player to the arena world, sharing the survival inventory.
 */
public class CommandArena implements CommandExecutor {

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
                return false;
            }

            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

            // On the SMP server: arena world lives on Survival - count down then transfer.
            if (AranarthCore.isSmpServer() && NetworkManager.isActive()) {
                AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                        aranarthPlayer.isInAdminMode(), Lang.getFor(player, "teleport.title_arena"), Lang.getFor(player, "teleport.transferring_arena"),
                        success -> {
                            if (success) {
                                PendingTeleport pt = PendingTeleport.forCommand(
                                        "arena", Lang.getFor(player, "teleport.title_arena"), Lang.getFor(player, "teleport.to_arena"));
                                String survivalServerName = AranarthCore.getInstance().getConfig()
                                        .getString("network.servers.survival", "survival");
                                NetworkManager.getInstance().saveInventoryAndTransfer(player, survivalServerName, pt);
                            }
                        });
                return true;
            }

            AranarthUtils.teleportPlayer(player, player.getLocation(), AranarthUtils.getArenaSpawnLocation(), aranarthPlayer.isInAdminMode(),
                    Lang.getFor(player, "teleport.title_arena"), Lang.getFor(player, "teleport.to_arena"), success -> {
                        if (success) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.to_arena")));
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.could_not_arena")));
                        }
                    });
            return true;
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
        }
        return false;
    }
}
