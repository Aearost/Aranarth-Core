package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DateUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PrefixUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongConsumer;

/**
 * Provides the input player's last known time on the server.
 */
public class CommandSeen implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (sender instanceof Player player) {
            if (!player.hasPermission("aranarth.seen")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "seen.cannot_use")));
                return true;
            }
        }

        if (args.length == 0) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "seen <player>")));
            return true;
        } else {
            UUID uuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[0]);
            if (Objects.nonNull(uuid)) {
                OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(uuid);
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);

                // Check if the player is online on another server in the network
                NetworkPlayer remotePlayer = NetworkManager.isActive()
                        ? NetworkManager.getInstance().getRemotePlayer(uuid) : null;

                // Resolve display name regardless of which server the player is on
                String rankPrefix;
                String displayName;
                if (Objects.nonNull(aranarthPlayer)) {
                    rankPrefix = PrefixUtils.getRankPrefix(aranarthPlayer);
                    displayName = aranarthPlayer.getNickname();
                } else if (Objects.nonNull(remotePlayer)) {
                    rankPrefix = "";
                    String remoteNick = remotePlayer.getNickname();
                    displayName = (Objects.isNull(remoteNick) || remoteNick.isEmpty())
                            ? remotePlayer.getUsername()
                            : ChatUtils.stripColorFormatting(remoteNick);
                } else {
                    rankPrefix = "";
                    String bukkit = offlinePlayer.getName();
                    displayName = Objects.nonNull(bukkit) ? bukkit : args[0];
                }

                boolean isOnline = AranarthUtils.isVisiblyOnline(sender, uuid);
                if (isOnline) {
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "seen.online", "prefix", rankPrefix, "player", displayName)));
                    return true;
                } else {
                    getDisplayDate(sender, offlinePlayer, result ->
                            sender.sendMessage(
                                    ChatUtils.chatMessage(Lang.getFor(sender, "seen.last_seen", "prefix", rankPrefix, "player", displayName, "date", result))));
                    return true;
                }
            } else {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", args[0])));
                return true;
            }
        }
    }

    /**
     * Provides the lang key of the name of the input month.
     *
     * @param month The number of the month.
     * @return The lang key of the name of the input month.
     */
    private static String getMonthName(int month) {
        return switch (month) {
            case 1 -> "date.month_january";
            case 2 -> "date.month_february";
            case 3 -> "date.month_march";
            case 4 -> "date.month_april";
            case 5 -> "date.month_may";
            case 6 -> "date.month_june";
            case 7 -> "date.month_july";
            case 8 -> "date.month_august";
            case 9 -> "date.month_september";
            case 10 -> "date.month_october";
            case 11 -> "date.month_november";
            case 12 -> "date.month_december";
            default -> "NULL";
        };
    }

    /**
     * Provides the date the player was last seen on the network, in the sender's timezone.
     *
     * @param sender The sender that executed the command.
     * @param offlinePlayer The player who is offline.
     * @param callback Receives the date to display, on the main thread.
     */
    public static void getDisplayDate(CommandSender sender, OfflinePlayer offlinePlayer, Consumer<String> callback) {
        if (sender instanceof Player player) {
            AranarthUtils.getPlayerTimezone(player, zoneId ->
                    getLastSeen(offlinePlayer, lastSeen -> callback.accept(calculateDisplayDate(lastSeen, zoneId, sender))));
        } else {
            getLastSeen(offlinePlayer, lastSeen -> callback.accept(calculateDisplayDate(lastSeen, ZoneId.systemDefault(), sender)));
        }
    }

    /**
     * Provides when the player was last seen on any server, as getLastPlayed() only covers this server.
     *
     * @param offlinePlayer The player who is offline.
     * @param callback Receives the time in milliseconds, or 0 if it is not known, on the main thread.
     */
    private static void getLastSeen(OfflinePlayer offlinePlayer, LongConsumer callback) {
        long lastPlayedHere = offlinePlayer.getLastPlayed();
        if (!DatabaseManager.isActive()) {
            callback.accept(lastPlayedHere);
            return;
        }

        UUID uuid = offlinePlayer.getUniqueId();
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            long lastSeen = Math.max(lastPlayedHere, DatabaseManager.getInstance().loadPlayerLastSeen(uuid));
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> callback.accept(lastSeen));
        });
    }

    /**
     * Determines the date to display in the sender's timezone.
     *
     * @param lastSeen The time in milliseconds the player was last seen, or 0 if it is not known.
     * @param timezone The sender's timezone.
     * @param sender The sender that executed the command.
     */
    private static String calculateDisplayDate(long lastSeen, ZoneId timezone, CommandSender sender) {
        if (lastSeen <= 0) {
            return Lang.getFor(sender, "seen.date_unknown");
        }
        if (Objects.isNull(timezone)) {
            timezone = ZoneId.systemDefault();
        }
        LocalDateTime localDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(lastSeen), timezone);

        String month = Lang.getFor(sender, getMonthName(localDateTime.getMonthValue()));
        String dateWithSuffix = DateUtils.getDayNumWithSuffix(sender, localDateTime.getDayOfMonth());
        int year = localDateTime.getYear();

        int hourAsInt = localDateTime.getHour();
        String hour;
        if (hourAsInt < 10) {
            hour = "0" + hourAsInt;
        } else {
            hour = hourAsInt + "";
        }

        int minuteAsInt = localDateTime.getMinute();
        String minute;
        if (minuteAsInt < 10) {
            minute = "0" + minuteAsInt;
        } else {
            minute = minuteAsInt + "";
        }

        String timezoneName = timezone.getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
        return Lang.getFor(sender, "seen.date_format", "month", month, "day", dateWithSuffix, "year", year, "time", hour + ":" + minute, "zone", timezoneName);
    }
}
