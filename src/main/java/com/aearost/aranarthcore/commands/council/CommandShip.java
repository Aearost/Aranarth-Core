package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.ShipUtils;
import org.bukkit.FluidCollisionMode;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Allows the player to launch the ship they built, park it back into blocks or summon it back onto the water, and
 * allows staff to launch the sloop or remove the ship closest to them.
 */
public class CommandShip implements CommandExecutor {

    /** How far away the block of a build the player looks at may be. */
    private static final int LOOK_RANGE = 8;
    private static final String PLAYER_USAGE = "ship <launch|dock|summon>";
    private static final String STAFF_USAGE = "ship <launch|dock|summon|spawn|remove>";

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
        if (!player.hasPermission("aranarth.ship.sail") && !player.hasPermission("aranarth.ship")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            return true;
        }
        String usage = player.hasPermission("aranarth.ship") ? STAFF_USAGE : PLAYER_USAGE;
        if (args.length == 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", usage)));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "launch" -> launch(player, args);
            case "dock" -> ShipUtils.dock(player);
            case "summon" -> ShipUtils.summon(player);
            case "spawn" -> {
                if (!player.hasPermission("aranarth.ship")) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                } else if (ShipUtils.launch(player)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.spawned")));
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.no_water")));
                }
            }
            case "remove" -> {
                if (!player.hasPermission("aranarth.ship")) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                } else if (ShipUtils.removeNearest(player.getLocation())) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.removed")));
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.not_found")));
                }
            }
            default -> player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", usage)));
        }
        return true;
    }

    /**
     * Previews the build the player looks at, or confirms or cancels their last preview.
     *
     * @param player The player.
     * @param args The arguments of the command.
     */
    private void launch(Player player, String[] args) {
        if (args.length >= 2 && args[1].equalsIgnoreCase("confirm")) {
            ShipUtils.confirmLaunch(player);
            return;
        }
        if (args.length >= 2 && args[1].equalsIgnoreCase("cancel")) {
            ShipUtils.cancelLaunch(player);
            return;
        }

        Block target = player.getTargetBlockExact(LOOK_RANGE, FluidCollisionMode.NEVER);
        if (Objects.isNull(target)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.scan_no_build")));
            return;
        }
        ShipUtils.previewLaunch(player, target);
    }
}
