package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Lists the players with the highest balances.
 */
public class CommandBalanceTop implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        // Read off the main thread and reused for a minute, as this reads every player's balance
        DatabaseManager.getInstance().getCachedPlayerBalances(balances -> showPage(sender, args, balances));
        return true;
    }

    /**
     * Sends the requested page of balances.
     */
    private static void showPage(CommandSender sender, String[] args, Map<UUID, DatabaseManager.BalanceEntry> balances) {
        List<String> lines = baltopSetup(sender, balances);

        double generalPageAmount = lines.size() / 10.0;
        int totalPageNumber = (int) generalPageAmount;

        // Adds one if there isn't exactly 10 players on the last page
        if (generalPageAmount % 1 != 0) {
            totalPageNumber++;
        }

        int page = 1;

        if (args.length > 0) {
            try {
                page = Integer.parseInt(args[0]);

                // If it's an invalid input
                if (page <= 0) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "baltop.invalid_page")));
                return;
            }

            if (page > totalPageNumber) {
                page = totalPageNumber;
            }
        }

        // Build navigation header with clickable navigation buttons
        Component prevButton;
        if (page > 1) {
            Component prevDisplay = LegacyComponentSerializer.legacyAmpersand().deserialize("&8[&6&l<<&8]");
            prevButton = ChatUtils.clickableCommand(prevDisplay, ChatUtils.translateToColor(Lang.getFor(sender, "general.go_to_page", "page", page - 1)),
                    "/baltop " + (page - 1), false);
        } else {
            prevButton = LegacyComponentSerializer.legacyAmpersand().deserialize("&8[&7<<&8]");
        }

        Component nextButton;
        if (page < totalPageNumber) {
            Component nextDisplay = LegacyComponentSerializer.legacyAmpersand().deserialize("&8[&6&l>>&8]");
            nextButton = ChatUtils.clickableCommand(nextDisplay, ChatUtils.translateToColor(Lang.getFor(sender, "general.go_to_page", "page", page + 1)),
                    "/baltop " + (page + 1), false);
        } else {
            nextButton = LegacyComponentSerializer.legacyAmpersand().deserialize("&8[&7>>&8]");
        }

        Component titleMiddle = LegacyComponentSerializer.legacyAmpersand().deserialize(Lang.getFor(sender, "baltop.header"));
        sender.sendMessage(prevButton.append(titleMiddle).append(nextButton));

        sender.sendMessage(ChatUtils.translateToColor(Lang.getFor(sender, "general.showing_page", "page", page, "total", totalPageNumber)));

        int line = (page * 10) - 10;
        page++;

        for (int i = 0; i < 10; i++) {
            sender.sendMessage(ChatUtils.translateToColor(lines.get(line)));
            line++;
            if (lines.size() == line) {
                break;
            }
        }
    }

    /**
     * Provides the full list of all players' balances, queried fresh from the database
     * so that balances from other servers are included.
     *
     * @param sender The user viewing the balances, whose prefix styles are used.
     * @return The full list of all player's balances.
     */
    private static List<String> baltopSetup(CommandSender sender, Map<UUID, DatabaseManager.BalanceEntry> balances) {
        List<Map.Entry<UUID, DatabaseManager.BalanceEntry>> sorted = new ArrayList<>(balances.entrySet());
        sorted.sort(Comparator.<Map.Entry<UUID, DatabaseManager.BalanceEntry>>comparingDouble(e -> e.getValue().balance()).reversed());

        List<String> lines = new ArrayList<>();
        NumberFormat formatter = NumberFormat.getCurrencyInstance();

        int counter = 1;
        for (Map.Entry<UUID, DatabaseManager.BalanceEntry> entry : sorted) {
            UUID uuid = entry.getKey();
            DatabaseManager.BalanceEntry balanceEntry = entry.getValue();
            AranarthPlayer aranarthPlayer = AranarthUtils.getAranarthPlayers().get(uuid);

            String displayedName;
            if (Objects.nonNull(aranarthPlayer)) {
                displayedName = ChatUtils.providePrefixAndName(uuid, sender);
            } else {
                // Player is not loaded on this server - use DB nickname/username for display.
                // If they are currently online on another server, prefer the remote roster entry.
                NetworkPlayer remote = NetworkManager.isActive()
                        ? NetworkManager.getInstance().getRemotePlayer(uuid) : null;
                if (Objects.nonNull(remote)) {
                    String remoteNick = remote.getNickname();
                    displayedName = (Objects.isNull(remoteNick) || remoteNick.isEmpty())
                            ? remote.getUsername()
                            : ChatUtils.stripColorFormatting(remoteNick);
                } else {
                    String nick = balanceEntry.nickname();
                    String username = balanceEntry.username();
                    if (Objects.isNull(username) || username.isEmpty()) {
                        // DB username column missing - fall back to Bukkit's cached player name
                        String bukkit = Bukkit.getOfflinePlayer(uuid).getName();
                        username = Objects.nonNull(bukkit) ? bukkit : "Unknown";
                    }
                    displayedName = (Objects.isNull(nick) || nick.isEmpty())
                            ? username
                            : ChatUtils.stripColorFormatting(nick);
                }
            }

            lines.add("&8[&6" + counter + "&8] &e" + displayedName + ", &6" + formatter.format(balanceEntry.balance()));
            counter++;
        }

        return lines;
    }
}
