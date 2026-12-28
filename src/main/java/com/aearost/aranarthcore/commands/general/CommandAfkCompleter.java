package com.aearost.aranarthcore.commands.general;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;

/**
 * Handles the auto complete functionality while using the /afk command.
 */
public class CommandAfkCompleter implements TabCompleter {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return The hint for the optional reason, or an empty list once the player has started typing.
     */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1 && args[0].isEmpty()) {
            return List.of("reason");
        }
        return List.of();
    }
}
