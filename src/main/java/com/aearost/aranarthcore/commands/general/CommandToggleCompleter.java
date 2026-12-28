package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.enums.RankBoost;
import com.aearost.aranarthcore.gui.GuiTrees;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Handles the auto complete functionality while using the /toggle command.
 */
public class CommandToggleCompleter implements TabCompleter {

    private static final List<String> TOGGLE_OPTIONS = List.of(
            "aranarthium", "barbarian", "blacklist", "changeclaim", "chat", "chestlock",
            "emoji", "firetype", "compressor", "daymessage", "dmsgcompact", "gate",
            "gradientchat", "inventory", "invisiblearmor", "jobsmsg", "messages", "pethurt",
            "randomizer", "rankboost", "reaper", "shulker", "shulkerbulk", "sit", "size", "spawnboost", "teleport", "tree", "weathermessage"
    );

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(TOGGLE_OPTIONS, args[0]);
        }
        if (args.length == 2) {
            if (args[0].equalsIgnoreCase("gradientchat")) {
                return filter(List.of("bold", "get", "#hex1,&2,#hex3,..."), args[1]);
            }
            if (args[0].equalsIgnoreCase("blacklist")) {
                return filter(List.of("off", "ignore", "trash"), args[1]);
            }
            if (args[0].equalsIgnoreCase("rankboost")) {
                List<String> boosts = new ArrayList<>(List.of("all", "none"));
                for (RankBoost boost : RankBoost.values()) {
                    boosts.add(boost.getId());
                }
                return filter(boosts, args[1]);
            }
            if (args[0].equalsIgnoreCase("tree") || args[0].equalsIgnoreCase("bigtree")) {
                return filter(GuiTrees.toggleable().stream().map(variant -> variant.name().toLowerCase()).toList(), args[1]);
            }
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String input) {
        if (input.isEmpty()) {
            return new ArrayList<>(options);
        }
        return options.stream()
                .filter(s -> s.toLowerCase().startsWith(input.toLowerCase()))
                .collect(Collectors.toList());
    }
}
