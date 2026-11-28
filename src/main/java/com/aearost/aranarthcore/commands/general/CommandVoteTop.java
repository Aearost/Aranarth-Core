package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.gui.GuiVoteTop;
import com.aearost.aranarthcore.objects.AranarthVote;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Opens a GUI showing the top voters, with optional year/month filters.
 * Falls back to chat output for non-player senders.
 */
public class CommandVoteTop implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 0) {
            openOrDisplay(sender, null, null, Lang.getFor(sender, "votetop.label_all"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("year")) {
            try {
                int year = Integer.parseInt(args[1]);
                if (year < 1000 || year > 9999) {
                    throw new NumberFormatException();
                }
                openOrDisplay(sender, year, null, Lang.getFor(sender, "votetop.label_year", "year", year));
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "votetop.invalid_year")));
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("month")) {
            try {
                String[] parts = args[1].split("-");
                if (parts.length != 2) {
                    throw new IllegalArgumentException();
                }
                int month = Integer.parseInt(parts[0]);
                int year = Integer.parseInt(parts[1]);
                if (month < 1 || month > 12) {
                    throw new IllegalArgumentException();
                }
                String label = String.format("%02d-%d", month, year);
                openOrDisplay(sender, year, month, label);
            } catch (Exception e) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "votetop.invalid_month")));
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "votetop [month|year] [MM-YYYY|YYYY]")));
        }
        return true;
    }

    /**
     * Opens the GUI for players, or prints to chat for non-player senders.
     */
    private void openOrDisplay(CommandSender sender, Integer year, Integer month, String label) {
        if (sender instanceof Player player) {
            GuiVoteTop.open(player, year, month, 0);
            return;
        }
        displayVoteTop(sender, year, month, label);
    }

    /**
     * Prints the top 10 voters for the given period to chat (used for non-player senders).
     */
    private void displayVoteTop(CommandSender sender, Integer year, Integer month, String label) {
        List<AranarthVote> allVotes = AranarthUtils.getVotes();

        long startTime;
        long endTime;

        // Dictates what the range of votes should be considered
        if (Objects.nonNull(year) && Objects.nonNull(month)) {
            YearMonth yearMonth = YearMonth.of(year, month);
            startTime = yearMonth.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            endTime = yearMonth.atEndOfMonth().atTime(23, 59, 59, 999_000_000).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } else if (Objects.nonNull(year)) {
            startTime = LocalDate.of(year, 1, 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            endTime = LocalDate.of(year, 12, 31).atTime(23, 59, 59, 999_000_000).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } else {
            startTime = Long.MIN_VALUE;
            endTime = Long.MAX_VALUE;
        }

        // Count votes per player within the time range
        Map<UUID, Integer> voteCounts = new HashMap<>();
        for (AranarthVote vote : allVotes) {
            if (vote.getTimestamp() >= startTime && vote.getTimestamp() <= endTime) {
                voteCounts.merge(vote.getUuid(), 1, Integer::sum);
            }
        }

        // Sort descending by vote count and take top 10
        List<Map.Entry<UUID, Integer>> sorted = voteCounts.entrySet().stream()
                .sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed())
                .limit(10)
                .toList();

        if (sorted.isEmpty()) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "votetop.no_votes")));
            return;
        }

        sender.sendMessage(ChatUtils.translateToColor(Lang.getFor(sender, "vote.top_header", "label", label)));

        int rank = 1;
        for (Map.Entry<UUID, Integer> entry : sorted) {
            UUID uuid = entry.getKey();
            int count = entry.getValue();
            String displayedName = ChatUtils.providePrefixAndName(uuid, sender);
            String voteWord = count == 1 ? "vote" : "votes";
            sender.sendMessage(ChatUtils.translateToColor("&8[&6" + rank + "&8] &e" + displayedName + ", &6" + count + " &e" + voteWord));
            rank++;
        }
    }
}
