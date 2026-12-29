package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.ChatGameCredit;
import com.aearost.aranarthcore.objects.ChatGameRound;
import github.scarsz.discordsrv.DiscordSRV;
import github.scarsz.discordsrv.dependencies.jda.api.entities.Message;
import github.scarsz.discordsrv.dependencies.jda.api.utils.MarkdownSanitizer;
import github.scarsz.discordsrv.objects.managers.AccountLinkManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.awt.Color;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Provides the Discord side of the chat games: posting the typed games in #server-chat, accepting answers from there,
 * and keeping the winnings of people without a linked account until they link it.
 */
public class ChatGameDiscordUtils {

    /** Leaves time for the player's balance to finish loading after a server switch. */
    private static final int JOIN_PAYOUT_DELAY_TICKS = 100;

    private ChatGameDiscordUtils() {
    }

    /**
     * Posts the start of a round in Discord. Games that are won by an action are not posted.
     *
     * @param round The round.
     */
    static void announceStart(ChatGameRound round) {
        String prompt = toBold(round.prompt());
        String message = switch (round.type()) {
            case UNSCRAMBLE -> Lang.getDefault("unscramble.start", "word", prompt);
            case MISSING_LETTERS -> Lang.getDefault("chatgame.missing_start", "word", prompt);
            case QUICK_MATH -> Lang.getDefault("chatgame.math_start", "problem", prompt);
            case TRIVIA -> Lang.getDefault("chatgame.trivia_start", "question", prompt);
            case SIMON_SAYS -> null;
        };
        if (Objects.nonNull(message)) {
            DiscordUtils.chatGameMessage(message, Color.YELLOW);
        }
    }

    /**
     * Posts the winner of a round in Discord, along with their streak from 3 wins onwards.
     *
     * @param type The game.
     * @param winnerName The name of the winner.
     * @param shownAnswer The answer as players see it.
     * @param elapsedSeconds How long the winner took, in seconds.
     * @param streak The winner's streak count.
     */
    static void announceWin(ChatGameType type, String winnerName, String shownAnswer, double elapsedSeconds, int streak) {
        String winner = toBold(winnerName);
        String answer = toBold(shownAnswer);
        String time = String.format("%.2f", elapsedSeconds);
        String message = switch (type) {
            case UNSCRAMBLE -> Lang.getDefault("unscramble.win", "player", winner, "word", answer, "time", time);
            case MISSING_LETTERS -> Lang.getDefault("chatgame.missing_win", "player", winner, "word", answer, "time", time);
            case QUICK_MATH -> Lang.getDefault("chatgame.math_win", "player", winner, "answer", answer, "time", time);
            case TRIVIA -> Lang.getDefault("chatgame.trivia_win", "player", winner, "answer", answer, "time", time);
            case SIMON_SAYS -> null;
        };
        if (Objects.isNull(message)) {
            return;
        }

        if (streak >= 3) {
            message += "\n" + Lang.getDefault("unscramble.streak", "player", winner, "count", streak);
        }
        DiscordUtils.chatGameMessage(message, Color.GREEN);
    }

    /**
     * Posts in Discord that nobody won the round, along with its answer.
     *
     * @param type The game.
     * @param shownAnswer The answer as players see it.
     */
    static void announceNobody(ChatGameType type, String shownAnswer) {
        String answer = toBold(shownAnswer);
        String message = switch (type) {
            case UNSCRAMBLE -> Lang.getDefault("unscramble.nobody_guessed", "word", answer);
            case MISSING_LETTERS -> Lang.getDefault("chatgame.missing_nobody", "word", answer);
            case QUICK_MATH -> Lang.getDefault("chatgame.math_nobody", "answer", answer);
            case TRIVIA -> Lang.getDefault("chatgame.trivia_nobody", "answer", answer);
            case SIMON_SAYS -> null;
        };
        if (Objects.nonNull(message)) {
            DiscordUtils.chatGameMessage(message, Color.GRAY);
        }
    }

    /**
     * Shows a value in bold in Discord, without its color codes and with its own markdown shown as typed.
     *
     * @param text The text.
     * @return The bold text.
     */
    private static String toBold(String text) {
        return "**" + MarkdownSanitizer.escape(ChatUtils.stripColorFormatting(text)) + "**";
    }

    /**
     * Checks a Discord message against the active chat game, rewarding the author if they won. Must not be called on the
     * main thread, as looking up the linked account may read from a database.
     *
     * @param message The Discord message.
     * @param discordName The name of the author in Discord.
     * @param content The text of the message.
     * @return True if the message was a winning answer, so it should not be relayed in-game.
     */
    public static boolean tryAnswer(Message message, String discordName, String content) {
        String answer = ChatGameUtils.getMatchingAnswer(content);
        if (Objects.isNull(answer)) {
            return false;
        }

        String discordId = message.getAuthor().getId();
        UUID uuid = getLinkedPlayer(discordId);
        if (Objects.nonNull(uuid)) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getLoadedPlayer(uuid);
            boolean isMuted = Objects.nonNull(aranarthPlayer) && ChatUtils.isPlayerMuted(aranarthPlayer);
            if (isMuted || Bukkit.getOfflinePlayer(uuid).isBanned()) {
                return false;
            }
        } else if (!DatabaseManager.isActive()) {
            // The winnings could not be kept until they link
            return false;
        }
        return ChatGameUtils.claimDiscordWin(uuid, discordId, ChatUtils.stripColorFormatting(discordName), answer,
                reward -> handleReward(message, reward));
    }

    /**
     * Tells a Discord winner what they earned, storing the win first if they have no linked account.
     *
     * @param message The winning Discord message.
     * @param reward How the win was rewarded.
     */
    private static void handleReward(Message message, ChatGameUtils.DiscordReward reward) {
        String amount = ChatGameUtils.formatMoney(reward.win().amount());
        if (reward.isPaid()) {
            reply(message, Lang.getDefault("unscramble.reward", "reward", toBold(amount)));
            return;
        }

        String discordId = message.getAuthor().getId();
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            if (!DatabaseManager.isActive() || !DatabaseManager.getInstance().saveChatGameCredit(discordId, reward.win())) {
                return;
            }
            reply(message, Lang.getDefault("chatgame.discord_unlinked", "reward", toBold(amount)));
            // Links are stored per server, so they may be linked on another one
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishChatGameCredit(discordId);
            }
        });
    }

    private static void reply(Message message, String text) {
        try {
            message.reply(ChatUtils.stripColorFormatting(text)).mentionRepliedUser(false).queue();
        } catch (RuntimeException e) {
            AranarthCore.getInstance().getLogger().warning("Failed to reply to a chat game winner in Discord: " + e.getMessage());
        }
    }

    /**
     * Pays the stored winnings of a Discord user if their account is linked on this server. Must not be called on the
     * main thread.
     *
     * @param discordId The Discord user ID.
     */
    public static void payCreditsIfLinked(String discordId) {
        UUID uuid = getLinkedPlayer(discordId);
        if (Objects.nonNull(uuid)) {
            payCredits(uuid);
        }
    }

    /**
     * Pays a player who just joined any winnings that are still stored for their Discord account.
     *
     * @param uuid The UUID of the player.
     */
    public static void payCreditsAfterJoin(UUID uuid) {
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (Objects.nonNull(Bukkit.getPlayer(uuid))) {
                payCredits(uuid);
            }
        }, JOIN_PAYOUT_DELAY_TICKS);
    }

    /**
     * Pays a player every chat game win stored for the Discord account they are linked to.
     *
     * @param uuid The UUID of the player.
     */
    public static void payCredits(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            AccountLinkManager linkManager = DiscordSRV.getPlugin().getAccountLinkManager();
            String discordId = Objects.isNull(linkManager) ? null : linkManager.getDiscordId(uuid);
            if (Objects.isNull(discordId)) {
                return;
            }
            List<ChatGameCredit> credits = DatabaseManager.getInstance().takeChatGameCredits(discordId);
            if (!credits.isEmpty()) {
                Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> deliverCredits(uuid, discordId, credits));
            }
        });
    }

    /**
     * Adds the given wins to the player's balance and records, storing them again if the player has no data.
     *
     * @param uuid The UUID of the player.
     * @param discordId The Discord user ID the wins were stored for.
     * @param credits The wins.
     */
    private static void deliverCredits(UUID uuid, String discordId, List<ChatGameCredit> credits) {
        if (Objects.isNull(AranarthUtils.getPlayer(uuid))) {
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
                for (ChatGameCredit credit : credits) {
                    DatabaseManager.getInstance().saveChatGameCredit(discordId, credit);
                }
            });
            return;
        }

        double total = 0;
        for (ChatGameCredit credit : credits) {
            total += credit.amount();
        }
        BalanceUtils.adjustBalance(uuid, total);
        for (ChatGameCredit credit : credits) {
            if (Objects.nonNull(credit.type())) {
                ChatGameUtils.recordWin(uuid, credit.type(), credit.amount(), credit.seconds(), credit.streak());
            }
        }

        AranarthCore.getInstance().getLogger().info("Paid " + uuid + " " + ChatGameUtils.formatMoney(total) + " from " + credits.size()
                + " chat game win(s) in Discord");
        Player player = Bukkit.getPlayer(uuid);
        if (Objects.nonNull(player)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "chatgame.discord_paid", "reward", ChatGameUtils.formatMoney(total))));
        }
    }

    /**
     * Provides the player linked to a Discord account on this server.
     *
     * @param discordId The Discord user ID.
     * @return The UUID of the player, or null if the account is not linked.
     */
    private static UUID getLinkedPlayer(String discordId) {
        AccountLinkManager linkManager = DiscordSRV.getPlugin().getAccountLinkManager();
        return Objects.isNull(linkManager) ? null : linkManager.getUuid(discordId);
    }
}
