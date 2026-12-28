package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.enums.SimonSaysTask;
import com.aearost.aranarthcore.utils.ChatGameUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.UnscrambleUtils;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Objects;

/**
 * Allows the player to manage the unscramble word pool and to start a chat game round right away.
 */
public class CommandUnscramble {

    private static final String USAGE = "ac unscramble <add|remove|start> <word|game> [task]";

    /**
     * Runs the {@code /ac unscramble} subcommand.
     *
     * @param sender The user that entered the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    public static boolean onCommand(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
        if (!player.hasPermission("aranarth.unscramble")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            return true;
        }
        if (args.length >= 2 && args[1].equalsIgnoreCase("start")) {
            startRound(player, args);
            return true;
        }
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", USAGE)));
            return true;
        }

        String subCommand = args[1].toLowerCase();
        // Multi-word entries keep their spaces so each word is scrambled separately
        String word = String.join(" ", Arrays.copyOfRange(args, 2, args.length)).toLowerCase();
        switch (subCommand) {
            case "add" -> {
                if (UnscrambleUtils.addWord(word)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "unscramble.word_added", "word", word)));
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "unscramble.word_exists", "word", word)));
                }
            }
            case "remove" -> {
                if (UnscrambleUtils.removeWord(word)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "unscramble.word_removed", "word", word)));
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "unscramble.word_not_found", "word", word)));
                }
            }
            default -> player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", USAGE)));
        }
        return true;
    }

    /**
     * Starts a chat game round right away, of a random game or the one given.
     *
     * @param player The player who entered the command.
     * @param args The arguments of the command.
     */
    private static void startRound(Player player, String[] args) {
        ChatGameType type = null;
        if (args.length >= 3) {
            type = ChatGameType.fromName(args[2]);
            if (Objects.isNull(type)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "chatgame.invalid_game", "game", args[2])));
                return;
            }
        }
        SimonSaysTask task = null;
        if (args.length >= 4 && type == ChatGameType.SIMON_SAYS) {
            task = SimonSaysTask.fromName(args[3]);
            if (Objects.isNull(task)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "chatgame.invalid_game", "game", args[3])));
                return;
            }
        }

        if (!ChatGameUtils.startGame(type, task)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "chatgame.start_failed")));
        }
    }
}
