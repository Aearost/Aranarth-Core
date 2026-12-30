package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent;

import java.util.Objects;

/**
 * Spawns a custom mob at the player's location.
 */
public class CommandSpawnMob {

    /**
     * @param sender The user that entered the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    public static boolean onCommand(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
        if (args.length < 2 || args.length > 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "ac spawnmob <mob> [baby]")));
            return true;
        }

        CustomMobType type;
        try {
            type = CustomMobType.valueOf(args[1].toUpperCase());
        } catch (IllegalArgumentException e) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "custom_mob.unknown", "name", args[1])));
            return true;
        }

        boolean isBaby = args.length == 3;
        if (isBaby && (!type.hasBaby() || !args[2].equalsIgnoreCase("baby"))) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "ac spawnmob <mob> [baby]")));
            return true;
        }

        boolean isSpawned = AranarthUtils.isSurvivalWorld(player.getWorld().getName())
                && Objects.nonNull(CustomMobUtils.spawn(player.getLocation(), type, CreatureSpawnEvent.SpawnReason.CUSTOM, isBaby));
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, isSpawned ? "custom_mob.spawned" : "custom_mob.cannot_spawn",
                "mob", type.getDisplayName())));
        return true;
    }
}
