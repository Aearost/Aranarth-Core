package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.utils.AranarthUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Handles the auto complete functionality while using the /topguesses command, suggesting the games and the players
 * online across the network.
 */
public class CommandTopGuessesCompleter implements TabCompleter {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return The suggestions for the argument being typed.
     */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }

        String input = args[0].toLowerCase(Locale.ROOT);
        List<String> suggestions = new ArrayList<>();
        for (ChatGameType type : ChatGameType.values()) {
            if (type.getCompactName().startsWith(input)) {
                suggestions.add(type.getCompactName());
            }
        }
        suggestions.addAll(AranarthUtils.getNetworkPlayerNames(args[0]));
        return suggestions;
    }
}
