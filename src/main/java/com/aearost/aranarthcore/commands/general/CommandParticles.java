package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Modifies the amount of Aranarth particles seen by the player.
 */
public class CommandParticles implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (args.length == 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "particles.current", "percent", String.valueOf(aranarthPlayer.getParticleNum()))));
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "particles.usage")));
            return true;
        }

        int percentage;
        try {
            percentage = Integer.parseInt(args[0]);
        } catch (NumberFormatException e) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "particles.invalid_range")));
            return true;
        }
        if (percentage < 0 || percentage > 200) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "particles.invalid_range")));
            return true;
        }

        aranarthPlayer.setParticleNum(percentage);
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "particles.set", "percent", String.valueOf(percentage))));
        return true;
    }
}
