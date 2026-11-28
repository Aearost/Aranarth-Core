package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.CreativeSwapUtils;
import com.aearost.aranarthcore.utils.ItemUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.util.Objects;

/**
 * Allows admins to forcefully swap a player's active inventory with one of their stored inventory types.
 */
public class CommandInvSwap {

    /**
     * @param sender The user that entered the command.
     * @param args The arguments of the command.
     */
    public static boolean onCommand(CommandSender sender, String[] args) {
        if (sender instanceof Player player) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            if (!player.hasPermission("aranarth.invswap")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                return true;
            }

            if (args.length < 2) {
                player.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "ac invswap <SURVIVAL|ARENA|CREATIVE> [player]")));
                return true;
            }

            String typeArg = args[1].toUpperCase();
            if (!typeArg.equals("SURVIVAL") && !typeArg.equals("ARENA") && !typeArg.equals("CREATIVE")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "invswap.invalid_type")));
                return true;
            }

            Player target;
            AranarthPlayer targetAranarthPlayer;
            if (args.length >= 3) {
                target = Bukkit.getPlayer(args[2]);
                if (Objects.isNull(target)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", args[2])));
                    return true;
                }
                targetAranarthPlayer = AranarthUtils.getPlayer(target.getUniqueId());
            } else {
                target = player;
                targetAranarthPlayer = aranarthPlayer;
            }

            // In Creative mode in a Survival world, the target holds their creative inventory, so the survival one comes back first
            CreativeSwapUtils.restoreBeforeLeaving(target);

            // Determine the current inventory type from the target's world
            String worldName = target.getWorld().getName();
            String currentType;
            if (AranarthUtils.isSurvivalWorld(worldName)) {
                currentType = "SURVIVAL";
            } else if (worldName.startsWith("arena")) {
                currentType = "ARENA";
            } else if (worldName.startsWith("creative")) {
                currentType = "CREATIVE";
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "invswap.unknown_type")));
                return true;
            }

            if (currentType.equals(typeArg)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "invswap.no_change")));
                return true;
            }

            try {
                // Read the stored inventory for the requested type before overwriting
                String storedInventory = switch (typeArg) {
                    case "SURVIVAL" -> targetAranarthPlayer.getSurvivalInventory();
                    case "ARENA" -> targetAranarthPlayer.getArenaInventory();
                    default -> targetAranarthPlayer.getCreativeInventory();
                };

                // Save the current active inventory into the requested type's slot
                String currentInventoryBase64 = ItemUtils.toBase64(target.getInventory());
                switch (typeArg) {
                    case "SURVIVAL" -> targetAranarthPlayer.setSurvivalInventory(currentInventoryBase64);
                    case "ARENA" -> targetAranarthPlayer.setArenaInventory(currentInventoryBase64);
                    default -> targetAranarthPlayer.setCreativeInventory(currentInventoryBase64);
                }

                // Load the stored inventory into the active inventory
                if (!storedInventory.isEmpty()) {
                    target.getInventory().setContents(ItemUtils.itemStackArrayFromBase64(storedInventory));
                } else {
                    target.getInventory().clear();
                }

                AranarthUtils.setPlayer(target.getUniqueId(), targetAranarthPlayer);

                if (target.equals(player)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "invswap.success", "player", player.getName(), "type", typeArg)));
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "invswap.success", "player", target.getName(), "type", typeArg)));
                    target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "invswap.notified", "type", typeArg)));
                }
            } catch (IOException e) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "invswap.error")));
            }

            return true;
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
    }
}
