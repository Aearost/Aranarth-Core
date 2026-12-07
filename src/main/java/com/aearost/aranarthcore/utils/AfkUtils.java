package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.objects.AfkLocation;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Input;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Provides the AFK timer, the AFK status of players and the messages tied to it across the network.
 */
public class AfkUtils {

    /** The most characters an AFK reason may show, not counting its color codes. */
    public static final int MAX_REASON_LENGTH = 32;

    /** Matches a hex color code in either the {@code &#RRGGBB} or the bare {@code #RRGGBB} format. */
    private static final Pattern HEX_CODE_PATTERN = Pattern.compile("&?#[a-fA-F0-9]{6}");

    /**
     * Provides the number of seconds without activity after which a player is automatically placed in the AFK status.
     *
     * @return The number of seconds without activity after which a player is automatically placed in the AFK status.
     */
    public static int getAfkSecondsAmount() {
        return AranarthCore.getInstance().getConfig().getInt("players.afk-timeout-seconds", 300);
    }

    /**
     * Determines whether the player has actually been placed in the AFK status, rather than just reaching the timeout.
     *
     * @param aranarthPlayer The player.
     * @return True if the player is currently AFK.
     */
    public static boolean isAfk(AranarthPlayer aranarthPlayer) {
        return Objects.nonNull(aranarthPlayer) && aranarthPlayer.getAfkStartTime() != 0;
    }

    /**
     * Places the player in the AFK status through {@code /afk}, pushing their timer past the timeout so the next
     * timer update does not announce them a second time.
     *
     * @param player The player.
     * @param reason The reason shown to other players, already run through {@link #formatReason}, or null for none.
     */
    public static void enterAfkManually(Player player, String reason) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        // + 10 seconds to avoid double AFK messages
        aranarthPlayer.setAfkLocation(new AfkLocation(player.getLocation(), getAfkSecondsAmount() + 10));
        aranarthPlayer.setAfkReason(reason);
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        toggleAfkStatus(player.getUniqueId(), true);
    }

    /**
     * Cleans an AFK reason typed by the player, keeping only the color codes their chat permissions allow and
     * removing anything that could break the messages it is placed in.
     *
     * @param player The player that typed the reason.
     * @param reason The reason as typed.
     * @return The reason with its color codes still in {@code &} form, or null if nothing visible is left.
     */
    public static String formatReason(Player player, String reason) {
        // Control characters would let the reason pose as a nested lang key, and section signs bypass the permissions
        String cleaned = reason.replaceAll("[\\p{Cntrl}\\u00A7]", "").trim();
        if (player.hasPermission("aranarth.chat.hex")) {
            if (player.hasPermission("aranarth.chat.gradient")) {
                cleaned = ChatUtils.expandExtendedColorCodes(cleaned);
            }
        } else if (player.hasPermission("aranarth.chat.color")) {
            cleaned = removeRepeatedly(cleaned, true);
        } else {
            cleaned = removeRepeatedly(cleaned, false);
        }

        cleaned = cleaned.trim();
        if (getVisibleLength(cleaned) == 0) {
            return null;
        }
        return cleaned;
    }

    /**
     * Removes the hex codes, or every color code, until none are left, so that removing one cannot join the text
     * around it into a new code (such as {@code &&cc}).
     */
    private static String removeRepeatedly(String text, boolean isOnlyHex) {
        String previous;
        do {
            previous = text;
            if (isOnlyHex) {
                text = HEX_CODE_PATTERN.matcher(text).replaceAll("");
            } else {
                text = ChatUtils.stripColorFormatting(ChatUtils.translateToColor(text));
            }
        } while (!text.equals(previous));
        return text;
    }

    /**
     * Provides how many characters of the AFK reason are shown once its color codes are applied.
     *
     * @param reason The reason, or null for none.
     * @return The number of visible characters.
     */
    public static int getVisibleLength(String reason) {
        if (Objects.isNull(reason)) {
            return 0;
        }
        return ChatUtils.stripColorFormatting(ChatUtils.translateToColor(reason)).trim().length();
    }

    /**
     * Appends the AFK reason to a message in the recipient's language, leaving the message unchanged when there is
     * no reason.
     *
     * @param recipient The player or console receiving the message.
     * @param message The message the reason belongs to.
     * @param reason The reason, or null for none.
     * @return The message with the reason.
     */
    public static String withReason(CommandSender recipient, String message, String reason) {
        if (Objects.isNull(reason) || reason.isEmpty()) {
            return message;
        }
        return message + " " + Lang.getFor(recipient, "afk.reason", "reason", reason);
    }

    /**
     * Provides the AFK tag shown after the player's name in the tab list, including their reason when they gave one.
     *
     * @param reason The reason, or null for none.
     * @return The tag, starting with a space.
     */
    public static String getTabTag(String reason) {
        if (Objects.isNull(reason) || reason.isEmpty()) {
            return " &7[AFK]";
        }
        return " &7[AFK: " + reason + "&7]";
    }

    /**
     * Toggles the player's AFK status, announcing it to every player who can see them on both servers.
     *
     * @param uuid The UUID of the player.
     * @param isEnablingAfk Whether the player is enabling their AFK status.
     */
    public static void toggleAfkStatus(UUID uuid, boolean isEnablingAfk) {
        Player player = Bukkit.getPlayer(uuid);
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
        if (isEnablingAfk) {
            if (Objects.isNull(aranarthPlayer.getAfkLocation())) {
                AfkLocation afkLocation = new AfkLocation(player.getLocation(), getAfkSecondsAmount());
                aranarthPlayer.setAfkLocation(afkLocation);
            }
            aranarthPlayer.setAfkStartTime(System.currentTimeMillis());

            String nickname = aranarthPlayer.getNickname();
            String reason = aranarthPlayer.getAfkReason();
            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                if (onlinePlayer.getUniqueId().equals(player.getUniqueId())) {
                    onlinePlayer.sendMessage(ChatUtils.chatMessage(withReason(onlinePlayer, Lang.getFor(onlinePlayer, "afk.now_afk"), reason)));
                } else if (!AranarthUtils.isVanishedFrom(onlinePlayer, uuid)) {
                    String message = Lang.getFor(onlinePlayer, "afk.player_now_afk", "name", nickname);
                    onlinePlayer.sendMessage(ChatUtils.chatMessage(withReason(onlinePlayer, message, reason)));
                }
            }
            String logReason = Objects.isNull(reason) ? "" : " (" + ChatUtils.stripColorFormatting(ChatUtils.translateToColor(reason)) + ")";
            AranarthCore.getInstance().getLogger().info(
                    ChatUtils.translateToColor(ChatUtils.stripColorFormatting(aranarthPlayer.getNickname()) + " is now AFK" + logReason));
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishAfkStatus(uuid, aranarthPlayer.getNickname(), true, reason);
            }
        } else {
            if (Objects.isNull(aranarthPlayer.getAfkLocation())) {
                return;
            }
            // They reached the timeout but were never announced as AFK, so only reset their timer
            if (!isAfk(aranarthPlayer)) {
                aranarthPlayer.setAfkLocation(null);
                AranarthUtils.setPlayer(uuid, aranarthPlayer);
                return;
            }
            aranarthPlayer.setAfkLocation(null);
            aranarthPlayer.setAfkStartTime(0);
            aranarthPlayer.setAfkReason(null);
            String nickname = aranarthPlayer.getNickname();
            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                if (onlinePlayer.getUniqueId().equals(player.getUniqueId())) {
                    onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "afk.no_longer_afk")));
                } else if (!AranarthUtils.isVanishedFrom(onlinePlayer, uuid)) {
                    onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "afk.player_no_longer_afk", "name", nickname)));
                }
            }
            AranarthCore.getInstance().getLogger().info(
                    ChatUtils.translateToColor(ChatUtils.stripColorFormatting(aranarthPlayer.getNickname()) + " is no longer AFK"));
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishAfkStatus(uuid, aranarthPlayer.getNickname(), false, null);
            }
        }
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
    }

    /**
     * Treats a real action by the player as activity, taking them out of the AFK status or resetting their AFK timer.
     *
     * @param player The player.
     */
    public static void registerActivity(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(aranarthPlayer) || Objects.isNull(aranarthPlayer.getAfkLocation())) {
            return;
        }

        if (isAfk(aranarthPlayer)) {
            toggleAfkStatus(player.getUniqueId(), false);
        } else {
            // Reset their AFK timer so activity without changing blocks still counts
            aranarthPlayer.setAfkLocation(null);
            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        }
    }

    /**
     * Clears the player's AFK timer and status without announcing anything, such as when they leave the server.
     *
     * @param aranarthPlayer The player.
     */
    public static void clearAfkState(AranarthPlayer aranarthPlayer) {
        aranarthPlayer.setAfkLocation(null);
        aranarthPlayer.setAfkStartTime(0);
        aranarthPlayer.setAfkReason(null);
    }

    /**
     * Advances every online player's AFK timer by 5 seconds and places them in the AFK status once it reaches the
     * timeout.
     */
    public static void updateAfkLocations() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            // A key held through a long ride or walk only fires an input event when it is first pressed
            Input input = player.getCurrentInput();
            if (input.isForward() || input.isBackward() || input.isLeft() || input.isRight()) {
                registerActivity(player);
            }
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            AfkLocation afkLocation = aranarthPlayer.getAfkLocation();
            if (Objects.isNull(afkLocation)) {
                afkLocation = new AfkLocation(player.getLocation(), 0);
                aranarthPlayer.setAfkLocation(afkLocation);
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
            } else if (afkLocation.getSeconds() < getAfkSecondsAmount()) {
                // Only real input resets the timer, so being pushed around by water, mobs or pistons still counts as AFK
                afkLocation.setSeconds(afkLocation.getSeconds() + 5);
                aranarthPlayer.setAfkLocation(afkLocation);
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
            } else if (aranarthPlayer.getAfkStartTime() == 0) {
                // Auto-afk after the timeout, even if the timeout is not a multiple of 5
                toggleAfkStatus(player.getUniqueId(), true);
                // Prevents further calls
                afkLocation.setSeconds(getAfkSecondsAmount() + 5);
                aranarthPlayer.setAfkLocation(afkLocation);
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
            }
        }
    }

    /**
     * Warns the sender when the target of their message or request is AFK, whether the target is on this server or
     * another one.
     *
     * @param sender The player sending the message or request.
     * @param targetUuid The UUID of the targeted player.
     */
    public static void warnIfTargetAfk(Player sender, UUID targetUuid) {
        // Vanished players appear offline, so their AFK status must not leak either
        if (AranarthUtils.isVanishedFrom(sender, targetUuid)) {
            return;
        }

        Player target = Bukkit.getPlayer(targetUuid);
        if (Objects.nonNull(target)) {
            AranarthPlayer targetAranarthPlayer = AranarthUtils.getPlayer(targetUuid);
            if (!isAfk(targetAranarthPlayer)) {
                return;
            }

            sendAfkWarning(sender, targetAranarthPlayer.getNickname(), target.getName(), targetAranarthPlayer.getAfkReason());
            return;
        }

        if (!NetworkManager.isActive()) {
            return;
        }
        NetworkPlayer remoteTarget = NetworkManager.getInstance().getRemotePlayer(targetUuid);
        if (Objects.isNull(remoteTarget) || !remoteTarget.isAfk()) {
            return;
        }

        sendAfkWarning(sender, remoteTarget.getNickname(), remoteTarget.getUsername(), remoteTarget.getAfkReason());
    }

    private static void sendAfkWarning(Player sender, String nickname, String username, String reason) {
        String targetNickname = Objects.isNull(nickname) || nickname.isEmpty() ? username : ChatUtils.stripColorFormatting(nickname);
        String message = Lang.getFor(sender, "afk.target_afk", "name", targetNickname);
        sender.sendMessage(ChatUtils.chatMessage(withReason(sender, message, reason)));
    }
}
