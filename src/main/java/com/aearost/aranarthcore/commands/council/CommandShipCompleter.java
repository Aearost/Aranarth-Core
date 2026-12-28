package com.aearost.aranarthcore.commands.council;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;

/**
 * Allows the player to tab-complete the subcommands of /ship.
 */
public class CommandShipCompleter implements TabCompleter {

    private static final List<String> PLAYER_SUBCOMMANDS = List.of("launch", "dock", "summon");
    private static final List<String> STAFF_SUBCOMMANDS = List.of("launch", "dock", "summon", "spawn", "remove");

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1 || (!sender.hasPermission("aranarth.ship.sail") && !sender.hasPermission("aranarth.ship"))) {
            return List.of();
        }

        List<String> subcommands = sender.hasPermission("aranarth.ship") ? STAFF_SUBCOMMANDS : PLAYER_SUBCOMMANDS;
        List<String> matches = new ArrayList<>();
        for (String subcommand : subcommands) {
            if (subcommand.startsWith(args[0].toLowerCase())) {
                matches.add(subcommand);
            }
        }
        return matches;
    }
}
