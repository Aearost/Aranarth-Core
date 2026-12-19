package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.PrefixStyle;
import com.aearost.aranarthcore.enums.Pronouns;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.UUID;

/**
 * Provides the chat and tab prefixes of the Council, Architect, Saint, Avatar and progression ranks.
 */
public class PrefixUtils {

    /** Prefix colors for each rank, indexed from Peasant (0) to Emperor (8). */
    private static final String[] RANK_BRACKET_COLORS = {"&8", "&d", "&7", "&5", "&8", "&6", "&6", "&6", "&6"};
    private static final String[] RANK_TEXT_COLORS = {"&a", "&a", "&f", "&d", "&7", "&e", "&b", "&9", "&4"};
    private static final String[] RANK_SYMBOL_COLORS = {"&#6FCF4F", "&#FF9EC7", "&#F0F0F0", "&#B05CE6", "&#8A8A8A", "&#FFE14D", "&#4DE0FF", "&#4D6BFF",
            "&#D11A1A"};
    private static final String RANK_SYMBOL = "❖";
    private static final String ARCHITECT_SYMBOL = "&#4CA64C&l\uD83D\uDD28&r"; // Hammer emoji
    private static final String AVATAR_SYMBOL = "&5❋&r";
    /** Prefix names for the Council ranks (Helper, Moderator, Admin). */
    private static final String[] COUNCIL_NAMES = {"Helper", "Moderator", "Admin"};
    private static final String[] COUNCIL_COLORS = {"&6", "&3", "&4"};
    /** Prefix names for the Saint ranks (Acolyte, Disciple, Seraph). */
    private static final String[] SAINT_NAMES = {"Acolyte", "Disciple", "Seraph"};
    private static final String[] SAINT_COLORS = {"&#FFE58A", "&#8AB8FF", "&#FF8A8A"};
    private static final String ROLE_BRACKET_COLOR = "&8";

    /**
     * Provides the player's full rank prefix followed by a space.
     *
     * @param aranarthPlayer The player whose rank is shown.
     * @return The full rank prefix with a trailing reset and space.
     */
    public static String getRankPrefix(AranarthPlayer aranarthPlayer) {
        return formatRank(aranarthPlayer.getRank(), aranarthPlayer.getPronouns(), PrefixStyle.FULL) + " &r";
    }

    /**
     * Provides a rank prefix in the given prefix style.
     *
     * @param rank The rank, where 0 is Peasant and 8 is Emperor.
     * @param pronouns The pronouns that determine the variant of the rank name.
     * @param style The prefix style to display the rank in.
     * @return The rank prefix with a trailing reset.
     */
    public static String getRankPrefix(int rank, Pronouns pronouns, PrefixStyle style) {
        return formatRank(rank, pronouns, style) + "&r";
    }

    /**
     * Formats a rank in the given prefix style, without any trailing reset or spacing.
     *
     * @param rank The rank, where 0 is Peasant and 8 is Emperor. Out of range ranks show as Peasant.
     * @param pronouns The pronouns that determine the variant of the rank name.
     * @param style The prefix style to display the rank in.
     * @return The formatted rank.
     */
    private static String formatRank(int rank, Pronouns pronouns, PrefixStyle style) {
        if (rank < 0 || rank > RankUtils.MAX_RANK) {
            rank = 0;
        }
        if (style == PrefixStyle.SYMBOL) {
            return RANK_SYMBOL_COLORS[rank] + RANK_SYMBOL;
        }

        String name = pronouns.getRankName(rank);
        if (style == PrefixStyle.SHORT) {
            name = name.substring(0, 1);
        }
        return RANK_BRACKET_COLORS[rank] + "&l[" + RANK_TEXT_COLORS[rank] + "&l" + name + RANK_BRACKET_COLORS[rank] + "&l]";
    }

    /**
     * Provides the styles the viewer sees everyone's prefixes in.
     * The console and any other non-player viewer always uses the default styles.
     *
     * @param viewer The user who will see the prefixes.
     * @return The council, saint, and rank prefix styles.
     */
    public static PrefixStyle[] getPrefixStyles(CommandSender viewer) {
        if (viewer instanceof Player player) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            if (Objects.nonNull(aranarthPlayer)) {
                return aranarthPlayer.getPrefixStyles();
            }
        }
        return PrefixStyle.defaults();
    }

    /**
     * Builds the prefix elements, grouped as symbols on the left, short values in the middle, and full values
     * on the right. Within each group, the Council, Architect, Saint, Avatar, and rank priority is kept.
     *
     * @param councilRank The Council rank, where 0 is no Council rank.
     * @param councilStyle The style of the Council prefix.
     * @param isArchitect True if the player is an Architect.
     * @param saintRank The Saint rank, where 0 is no Saint rank.
     * @param saintStyle The style of the Saint prefix.
     * @param isAvatar True if the player is the current Avatar.
     * @param rank The rank, where 0 is Peasant and 8 is Emperor.
     * @param pronouns The pronouns that determine the variant of the rank name.
     * @param rankStyle The style of the rank prefix.
     * @return The prefix elements, without any trailing space.
     */
    public static String buildPrefixElements(int councilRank, PrefixStyle councilStyle, boolean isArchitect,
            int saintRank, PrefixStyle saintStyle, boolean isAvatar,
            int rank, Pronouns pronouns, PrefixStyle rankStyle) {
        // Indexed by PrefixStyle ordinal: FULL, SHORT, SYMBOL
        StringBuilder[] groups = {new StringBuilder(), new StringBuilder(), new StringBuilder()};
        groups[councilStyle.ordinal()].append(getCouncilPrefix(councilRank, councilStyle));
        if (isArchitect) {
            groups[PrefixStyle.SYMBOL.ordinal()].append(ARCHITECT_SYMBOL);
        }
        groups[saintStyle.ordinal()].append(getSaintPrefix(saintRank, saintStyle));
        if (isAvatar) {
            groups[PrefixStyle.SYMBOL.ordinal()].append(AVATAR_SYMBOL);
        }
        groups[rankStyle.ordinal()].append(getRankPrefix(rank, pronouns, rankStyle));
        return groups[PrefixStyle.SYMBOL.ordinal()].toString()
                + groups[PrefixStyle.SHORT.ordinal()]
                + groups[PrefixStyle.FULL.ordinal()];
    }

    /**
     * Provides a Saint rank prefix in the given prefix style.
     *
     * @param saintRank The Saint rank, where 0 is no Saint rank.
     * @param style The prefix style to display the Saint rank in.
     * @return The Saint prefix, or an empty String if there is no Saint rank.
     */
    public static String getSaintPrefix(int saintRank, PrefixStyle style) {
        if (saintRank < 1 || saintRank > SAINT_NAMES.length) {
            return "";
        }

        String color = SAINT_COLORS[saintRank - 1];
        return switch (style) {
            case SYMBOL -> color + "⚜&r";
            case SHORT -> ROLE_BRACKET_COLOR + "&l[" + color + "&lS" + ROLE_BRACKET_COLOR + "&l]&r";
            case FULL -> ROLE_BRACKET_COLOR + "&l[" + color + "&l" + SAINT_NAMES[saintRank - 1] + ROLE_BRACKET_COLOR + "&l]&r";
        };
    }

    /**
     * Provides a Council rank prefix in the given prefix style.
     *
     * @param councilRank The Council rank, where 0 is no Council rank.
     * @param style The prefix style to display the Council rank in.
     * @return The Council prefix, or an empty String if there is no Council rank.
     */
    public static String getCouncilPrefix(int councilRank, PrefixStyle style) {
        if (councilRank < 1 || councilRank > COUNCIL_NAMES.length) {
            return "";
        }

        String color = COUNCIL_COLORS[councilRank - 1];
        String name = COUNCIL_NAMES[councilRank - 1];
        return switch (style) {
            case SYMBOL -> color + "۞&r";
            case SHORT -> ROLE_BRACKET_COLOR + "&l[" + color + "&l" + name.charAt(0) + ROLE_BRACKET_COLOR + "&l]&r";
            case FULL -> ROLE_BRACKET_COLOR + "&l[" + color + "&l" + name + ROLE_BRACKET_COLOR + "&l]&r";
        };
    }

    /**
     * Provides the player's Architect symbol.
     *
     * @param aranarthPlayer The player whose Architect rank is shown.
     * @return The Architect symbol, or an empty String if the player is not an Architect.
     */
    public static String getArchitectPrefix(AranarthPlayer aranarthPlayer) {
        if (aranarthPlayer.getArchitectRank() != 1) {
            return "";
        }
        return ARCHITECT_SYMBOL;
    }

    /**
     * Provides the player's Avatar symbol.
     *
     * @param aranarthPlayer The player whose Avatar status is shown.
     * @return The Avatar symbol, or an empty String if the player is not the current Avatar.
     */
    public static String getAvatarPrefix(AranarthPlayer aranarthPlayer) {
        if (Objects.isNull(AvatarUtils.getCurrentAvatar())) {
            return "";
        }

        UUID avatarUuid = AvatarUtils.getCurrentAvatar().getUuid();
        UUID playerUuid = AranarthUtils.getUUIDFromUsername(aranarthPlayer.getUsername());
        if (Objects.nonNull(avatarUuid) && Objects.nonNull(playerUuid) && avatarUuid.equals(playerUuid)) {
            return AVATAR_SYMBOL;
        }
        return "";
    }
}
