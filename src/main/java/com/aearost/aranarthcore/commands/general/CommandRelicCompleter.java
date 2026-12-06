package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.objects.Relic;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.RelicUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles the auto complete functionality while using the /relic command. Admin subcommands are only suggested to admins.
 */
public class CommandRelicCompleter implements TabCompleter {

    /** How many characters of a relic id are suggested, enough to tell them apart. */
    private static final int SHORT_ID_LENGTH = 8;

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean isAdmin = sender.hasPermission("aranarth.relic.admin");
        if (args.length == 1) {
            List<String> suggestions = new ArrayList<>(AranarthUtils.getNetworkPlayerNames(args[0]));
            if ("player".startsWith(args[0].toLowerCase())) {
                suggestions.add("player");
            }
            if (isAdmin) {
                suggestions.addAll(filter(CommandRelic.ADMIN_SUBCOMMANDS, args[0]));
            }
            return suggestions;
        }

        String subcommand = args[0].toLowerCase();
        if (subcommand.equals("player") && args.length == 2) {
            return AranarthUtils.getNetworkPlayerNames(args[1]);
        }
        if (!isAdmin || !CommandRelic.ADMIN_SUBCOMMANDS.contains(subcommand)) {
            return List.of();
        }

        if (subcommand.equals("destroy") || subcommand.equals("setowner")) {
            if (args.length == 2) {
                return getLivingRelicIds(args[1]);
            }
            if (args.length == 3 && subcommand.equals("setowner")) {
                return AranarthUtils.getNetworkPlayerNames(args[2]);
            }
            return List.of();
        }
        if (args.length == 2) {
            return AranarthUtils.getNetworkPlayerNames(args[1]);
        }
        if (args.length == 3 && !subcommand.equals("refill")) {
            List<String> typeIds = new ArrayList<>();
            for (RelicType type : RelicType.values()) {
                typeIds.add(type.getCommandName());
            }
            return filter(typeIds, args[2]);
        }
        return List.of();
    }

    private static List<String> getLivingRelicIds(String input) {
        List<String> ids = new ArrayList<>();
        for (Relic relic : RelicUtils.getRelics()) {
            String shortId = relic.getId().toString().substring(0, SHORT_ID_LENGTH);
            if (!relic.isDestroyed() && shortId.startsWith(input.toLowerCase())) {
                ids.add(shortId);
            }
        }
        return ids;
    }

    private static List<String> filter(List<String> options, String input) {
        List<String> matches = new ArrayList<>();
        for (String option : options) {
            if (option.startsWith(input.toLowerCase())) {
                matches.add(option);
            }
        }
        return matches;
    }
}
