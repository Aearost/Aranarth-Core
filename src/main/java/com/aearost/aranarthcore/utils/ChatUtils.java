package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.ExtendedColor;
import com.aearost.aranarthcore.enums.PrefixStyle;
import com.aearost.aranarthcore.enums.SpecialDay;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.ChatPrefix;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionRank;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Provides utility methods to facilitate the formatting of all chat related content.
 */
public class ChatUtils {

    private static final List<String> tips = new ArrayList<>();
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s\u00A7]+");
    /** Serializes Components to section-sign strings, keeping hex colors in the format Bukkit reads. */
    private static final LegacyComponentSerializer HEX_SERIALIZER = LegacyComponentSerializer.builder()
            .character(LegacyComponentSerializer.SECTION_CHAR).hexColors().useUnusualXRepeatedCharacterHexFormat().build();
    private static int tipIndex = 0;

    /**
     * Matches the Discord markdown that changes in-game, following Discord's rules for what renders as formatting.
     */
    private static final Pattern DISCORD_MARKDOWN = Pattern.compile(
            "```.+?```|`[^`]+`|https?://\\S+"
                    + "|\\\\([*_`\\\\])"
                    + "|\\*\\*\\*(?=\\S)(.+?)(?<=\\S)\\*\\*\\*(?!\\*)"
                    + "|\\*\\*(?=\\S)(.+?)(?<=\\S)\\*\\*(?!\\*)"
                    + "|\\*(?=[^\\s*])(.+?)(?<=[^\\s*]|\\*\\*)\\*(?!\\*)"
                    + "|(?<![\\p{L}\\p{N}_])_(?=[^\\s_])(.+?)(?<=[^\\s_])_(?![\\p{L}\\p{N}_])",
            Pattern.DOTALL);

    /**
     * Matches Discord-style ||spoiler|| tags, where the hidden text must contain at least one non-whitespace character.
     */
    public static final Pattern SPOILER_PATTERN = Pattern.compile("\\|\\|(?=[^|]*\\S)([^|]+?)\\|\\|");

    /**
     * The most spoilers turned into placeholders in a single message.
     */
    public static final int MAX_SPOILERS_PER_MESSAGE = 5;

    // Maps &0-&f color codes to their Minecraft hex equivalents
    private static final Map<Character, String> COLOR_CODE_TO_HEX = new HashMap<>();

    static {
        COLOR_CODE_TO_HEX.put('0', "#000000");
        COLOR_CODE_TO_HEX.put('1', "#0000AA");
        COLOR_CODE_TO_HEX.put('2', "#00AA00");
        COLOR_CODE_TO_HEX.put('3', "#00AAAA");
        COLOR_CODE_TO_HEX.put('4', "#AA0000");
        COLOR_CODE_TO_HEX.put('5', "#AA00AA");
        COLOR_CODE_TO_HEX.put('6', "#FFAA00");
        COLOR_CODE_TO_HEX.put('7', "#AAAAAA");
        COLOR_CODE_TO_HEX.put('8', "#555555");
        COLOR_CODE_TO_HEX.put('9', "#5555FF");
        COLOR_CODE_TO_HEX.put('a', "#55FF55");
        COLOR_CODE_TO_HEX.put('b', "#55FFFF");
        COLOR_CODE_TO_HEX.put('c', "#FF5555");
        COLOR_CODE_TO_HEX.put('d', "#FF55FF");
        COLOR_CODE_TO_HEX.put('e', "#FFFF55");
        COLOR_CODE_TO_HEX.put('f', "#FFFFFF");
    }

    /**
     * Returns true if the token is a valid gradient color - either "#RRGGBB", "&X" (0-9, a-f) or an extended color
     * code such as "&g".
     */
    public static boolean isValidGradientColor(String color) {
        if (color.startsWith("#") && color.length() == 7) {
            return color.substring(1).matches("[0-9A-Fa-f]+");
        }
        if (color.startsWith("&") && color.length() == 2) {
            return ExtendedColor.isCode(color.charAt(1)) || COLOR_CODE_TO_HEX.containsKey(Character.toLowerCase(color.charAt(1)));
        }
        return false;
    }

    private static String colorTokenToHex(String color) {
        if (color.startsWith("#")) {
            return color.toUpperCase();
        }
        // Extended codes are case-sensitive, so they are checked before the vanilla codes are lowercased
        ExtendedColor extendedColor = ExtendedColor.fromCode(color.charAt(1));
        if (Objects.nonNull(extendedColor)) {
            return extendedColor.getHex();
        }
        return COLOR_CODE_TO_HEX.get(Character.toLowerCase(color.charAt(1)));
    }

    /**
     * Replaces every extended color code (such as {@code &g}) with its {@code &#RRGGBB} hex code, so the text can be
     * stored and displayed like any other hex text. Links are left as typed, since their parameters often look like
     * codes (such as {@code &t=30s}). Only call this for players with the gradient permission of the feature.
     *
     * @param msg The text as typed by the player.
     * @return The text with the extended color codes replaced.
     */
    public static String expandExtendedColorCodes(String msg) {
        if (Objects.isNull(msg) || !msg.contains("&")) {
            return msg;
        }

        StringBuilder result = new StringBuilder();
        Matcher urlMatcher = URL_PATTERN.matcher(msg);
        int lastEnd = 0;
        while (urlMatcher.find()) {
            result.append(replaceExtendedColorCodes(msg.substring(lastEnd, urlMatcher.start())));
            result.append(urlMatcher.group());
            lastEnd = urlMatcher.end();
        }
        result.append(replaceExtendedColorCodes(msg.substring(lastEnd)));
        return result.toString();
    }

    private static String replaceExtendedColorCodes(String text) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char current = text.charAt(i);
            if (current == '&' && i + 1 < text.length()) {
                ExtendedColor extendedColor = ExtendedColor.fromCode(text.charAt(i + 1));
                if (Objects.nonNull(extendedColor)) {
                    result.append('&').append(extendedColor.getHex());
                    i++;
                    continue;
                }
            }
            result.append(current);
        }
        return result.toString();
    }

    /**
     * Provides whether the text contains an extended color code (such as {@code &g}).
     *
     * @param msg The text as typed by the player.
     * @return True if the text contains an extended color code.
     */
    public static boolean containsExtendedColorCode(String msg) {
        if (Objects.isNull(msg)) {
            return false;
        }
        for (int i = 0; i < msg.length() - 1; i++) {
            if (msg.charAt(i) == '&' && ExtendedColor.isCode(msg.charAt(i + 1))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Allows messages to contain color codes and begin with the AranarthCore prefix.
     *
     * @param msg The message to be formatted.
     * @return The formatted chat message.
     */
    public static String chatMessage(String msg) {
        msg = checkForHex(msg);
        return ChatColor.translateAlternateColorCodes('&', "&8&l[&6&lAC&8&l] &r" + msg);
    }

    /**
     * Allows messages to contain color and hex codes.
     *
     * @param msg The message to be formatted.
     * @return The formatted chat message.
     */
    public static String translateToColor(String msg) {
        msg = checkForHex(msg);
        return ChatColor.translateAlternateColorCodes('&', msg);
    }

    /**
     * Translates text typed by a player with hex chat. The extended color codes are only translated if the player has
     * the gradient permission of that feature, otherwise they stay as typed.
     *
     * @param player The player that typed the text.
     * @param msg The text as typed by the player.
     * @param gradientPermission The gradient permission of the feature, such as {@code aranarth.chat.gradient}.
     * @return The formatted text.
     */
    public static String translateHexPlayerColor(Player player, String msg, String gradientPermission) {
        if (player.hasPermission(gradientPermission)) {
            msg = expandExtendedColorCodes(msg);
        }
        return translateToColor(msg);
    }

    /**
     * Allows messages to contain color codes.
     * To be used only for players that have color chat but not gradient chat permissions.
     *
     * @param msg The message to be formatted.
     * @return The formatted chat message.
     */
    public static String playerColorChat(String msg) {
        if (msg.contains("&#")) {
            return null;
        }
        return ChatColor.translateAlternateColorCodes('&', msg);
    }

    /**
     * Allows messages to contain color codes.
     *
     * @param msg The message to be formatted.
     * @return The formatted chat message.
     */
    public static String translateToGradient(String gradientColors, String msg, boolean isBold) {
        // The text must be without colour formatting
        if (msg.contains("#") || msg.contains("&")) {
            return null;
        }

        String[] colors = gradientColors.split(",");
        int numColors = colors.length;

        // Validate and normalize all color tokens to hex
        for (int ci = 0; ci < numColors; ci++) {
            if (!isValidGradientColor(colors[ci])) {
                return null;
            }
            colors[ci] = colorTokenToHex(colors[ci]);
        }

        // Use code points so emoji (surrogate pairs) are treated as one unit
        int[] codepoints = msg.codePoints().toArray();
        int cpCount = codepoints.length;

        // If the message has fewer code points than colors, use the first color for all
        if (cpCount < numColors) {
            StringBuilder result = new StringBuilder();
            String firstColor = colors[0];
            if (isBold) {
                firstColor += "&l";
            }
            for (int cp : codepoints) {
                result.append(firstColor).append(new String(Character.toChars(cp)));
            }
            msg = result.toString();
        } else {
            // Calculate the transition points based on the number of colors and message length
            int sectionSize = cpCount / (numColors - 1); // Number of code points per gradient section
            StringBuilder result = new StringBuilder();

            for (int i = 0; i < cpCount; i++) {
                // Determine which two colors we're interpolating between
                int colorIndex = Math.min(i / sectionSize, numColors - 2); // Index for the left color
                String startColor = colors[colorIndex];
                String endColor = colors[colorIndex + 1];

                // Calculate the interpolation factor between the two colors (0 to 1)
                int startOfSection = colorIndex * sectionSize;
                int endOfSection = (colorIndex + 1) * sectionSize;
                double x = Math.min(1.0, (i - startOfSection) / (double) (endOfSection - startOfSection));

                // Interpolate the color at position i
                String interpolatedColor = interpolateColor(startColor, endColor, x);
                if (isBold) {
                    interpolatedColor += "&l";
                }
                result.append(interpolatedColor).append(new String(Character.toChars(codepoints[i])));
            }
            msg = result.toString();
        }
        msg = checkForInternalHex(msg);
        return ChatColor.translateAlternateColorCodes('&', msg);
    }

    private static String interpolateColor(String startHex, String endHex, double x) {
        int r1 = Integer.parseInt(startHex.substring(1, 3), 16);
        int g1 = Integer.parseInt(startHex.substring(3, 5), 16);
        int b1 = Integer.parseInt(startHex.substring(5, 7), 16);

        int r2 = Integer.parseInt(endHex.substring(1, 3), 16);
        int g2 = Integer.parseInt(endHex.substring(3, 5), 16);
        int b2 = Integer.parseInt(endHex.substring(5, 7), 16);

        // Linear interpolation for each color component
        int r = (int) (r1 + x * (r2 - r1));
        int g = (int) (g1 + x * (g2 - g1));
        int b = (int) (b1 + x * (b2 - b1));

        // Return the interpolated color in hex
        return String.format("#%02X%02X%02X", r, g, b);
    }

    private static String checkForHex(String msg) {
        // Auto-convert old-format bare hex codes (#RRGGBB) to the new format (&#RRGGBB).
        // The negative lookbehind ensures already-valid &#RRGGBB sequences are left alone.
        msg = msg.replaceAll("(?<!&)#([a-fA-F0-9]{6})", "&#$1");
        Pattern ampPattern = Pattern.compile("&#[a-fA-F0-9]{6}");
        Matcher ampMatcher = ampPattern.matcher(msg);
        while (ampMatcher.find()) {
            String fullMatch = msg.substring(ampMatcher.start(), ampMatcher.end());
            String hexColor = fullMatch.substring(1); // strip the leading & to get #RRGGBB
            msg = msg.replace(fullMatch, ChatColor.of(hexColor) + "");
            ampMatcher = ampPattern.matcher(msg);
        }
        return msg;
    }

    private static String checkForInternalHex(String msg) {
        Pattern pattern = Pattern.compile("#[a-fA-F0-9]{6}");
        Matcher matcher = pattern.matcher(msg);
        while (matcher.find()) {
            String color = msg.substring(matcher.start(), matcher.end());
            msg = msg.replace(color, ChatColor.of(color) + "");
            matcher = pattern.matcher(msg);
        }
        return msg;
    }

    /**
     * Builds a display string where each saved gradient hex code is shown as plain text
     * colored in its own color (e.g. "#FF0000" rendered in red).
     *
     * @param gradientColors Comma-separated hex codes (e.g. "#FF0000,#00FF00").
     * @return A pre-escaped string ready to pass into chatMessage().
     */
    public static String formatGradientColorsDisplay(String gradientColors) {
        String[] colorArray = gradientColors.split(",");
        StringBuilder formatted = new StringBuilder();
        for (int i = 0; i < colorArray.length; i++) {
            String color = colorArray[i]; // e.g. "#FF0000" or "&4"
            if (color.startsWith("&") && color.length() == 2) {
                // Display "&X" literally in its own color. We output: §X&§XX so that
                // translateAlternateColorCodes sees & followed by § (not a valid color char)
                // and leaves the & as a literal character, while the surrounding §X sequences
                // set the correct color.
                char colorChar = color.charAt(1);
                String escape = ChatColor.of(colorTokenToHex(color)) + "";
                formatted.append(escape).append("&").append(escape).append(colorChar);
            } else {
                // Hex code display: insert escape between "#" and the hex digits so that
                // checkForHex won't re-match the display text.
                String escape = ChatColor.of(color) + "";
                formatted.append(escape).append("#").append(escape).append(color.substring(1));
            }
            if (i < colorArray.length - 1) {
                formatted.append(ChatColor.GRAY).append(", ");
            }
        }
        return formatted.toString();
    }

    /**
     * Removes the formatting from messages.
     *
     * @param msg The message to remove formatting.
     * @return The message without the formatting.
     */
    public static String stripColorFormatting(String msg) {
        if (Objects.isNull(msg)) {
            return "";
        }
        // Removes basic color codes
        String colorStripped = ChatColor.stripColor(msg);
        if (colorStripped.contains("&")) {
            String pattern = "&[0-9a-fk-or]";
            colorStripped = colorStripped.replaceAll(pattern, "");
        }

        // Extended color codes are case-sensitive, unlike the basic ones above
        StringBuilder extendedStripped = new StringBuilder();
        for (int i = 0; i < colorStripped.length(); i++) {
            if (colorStripped.charAt(i) == '&' && i + 1 < colorStripped.length() && ExtendedColor.isCode(colorStripped.charAt(i + 1))) {
                i++;
                continue;
            }
            extendedStripped.append(colorStripped.charAt(i));
        }
        colorStripped = extendedStripped.toString();

        // Removes any manually added hex codes (both new &#RRGGBB and old bare #RRGGBB formats)
        colorStripped = colorStripped.replaceAll("&#[a-fA-F0-9]{6}", "");
        colorStripped = colorStripped.replaceAll("(?<!&)#[a-fA-F0-9]{6}", "");

        return colorStripped;
    }

    /**
     * Converts the bold and italics markdown of a Discord message to their in-game format codes.
     *
     * @param msg The Discord message.
     * @return The message using &amp;l and &amp;o format codes.
     */
    public static String discordMarkdownToFormatCodes(String msg) {
        return applyDiscordMarkdown(msg, "");
    }

    /**
     * Converts a section of a Discord message, which is nested within any already active format codes.
     *
     * @param msg The section of the Discord message.
     * @param activeCodes The format codes applied to the whole section.
     * @return The section using format codes.
     */
    private static String applyDiscordMarkdown(String msg, String activeCodes) {
        Matcher matcher = DISCORD_MARKDOWN.matcher(msg);
        StringBuilder result = new StringBuilder();
        int lastEnd = 0;
        while (matcher.find()) {
            result.append(msg, lastEnd, matcher.start());
            lastEnd = matcher.end();

            String content;
            String codes;
            if (Objects.nonNull(matcher.group(2))) {
                content = matcher.group(2);
                codes = "&l&o";
            } else if (Objects.nonNull(matcher.group(3))) {
                content = matcher.group(3);
                codes = "&l";
            } else if (Objects.nonNull(matcher.group(4)) || Objects.nonNull(matcher.group(5))) {
                content = Objects.nonNull(matcher.group(4)) ? matcher.group(4) : matcher.group(5);
                codes = "&o";
            } else {
                // Code blocks and URLs are kept as written, and escaped characters lose their backslash
                result.append(Objects.nonNull(matcher.group(1)) ? matcher.group(1) : matcher.group());
                continue;
            }

            String nestedCodes = activeCodes + codes;
            result.append(nestedCodes).append(applyDiscordMarkdown(content, nestedCodes)).append("&r").append(activeCodes);
        }
        return result.append(msg.substring(lastEnd)).toString();
    }

    /**
     * Converts the bold and italics of a formatted in-game message to Discord markdown.
     *
     * @param msg The message with § format codes, without the prefix of the sender.
     * @return The message using Discord markdown.
     */
    public static String formatCodesToDiscordMarkdown(String msg) {
        if (Objects.isNull(msg)) {
            return null;
        }

        StringBuilder result = new StringBuilder();
        // Whitespace is held back as Discord does not render a marker that is next to whitespace on its inner side
        StringBuilder pendingWhitespace = new StringBuilder();
        Deque<String> openMarkers = new ArrayDeque<>();
        boolean isBold = false;
        boolean isItalic = false;

        for (int i = 0; i < msg.length(); i++) {
            char character = msg.charAt(i);
            if (character == '§' && i + 1 < msg.length()) {
                char code = Character.toLowerCase(msg.charAt(i + 1));
                if (code == 'l') {
                    isBold = true;
                } else if (code == 'o') {
                    isItalic = true;
                } else if (code == 'r' || code == 'x' || Character.digit(code, 16) != -1) {
                    isBold = false;
                    isItalic = false;
                }
                i++;
                continue;
            }

            if (Character.isWhitespace(character)) {
                pendingWhitespace.append(character);
                continue;
            }

            // Markers must close in the opposite order they were opened, so closing one also closes those after it
            while ((openMarkers.contains("**") && !isBold) || (openMarkers.contains("*") && !isItalic)) {
                result.append(openMarkers.pop());
            }
            result.append(pendingWhitespace);
            pendingWhitespace.setLength(0);
            if (isBold && !openMarkers.contains("**")) {
                openMarkers.push("**");
                result.append("**");
            }
            if (isItalic && !openMarkers.contains("*")) {
                openMarkers.push("*");
                result.append("*");
            }

            // A literal asterisk would otherwise end the formatting early
            if (character == '*' && !openMarkers.isEmpty()) {
                result.append('\\');
            }
            result.append(character);
        }

        while (!openMarkers.isEmpty()) {
            result.append(openMarkers.pop());
        }
        return result.append(pendingWhitespace).toString();
    }

    /**
     * Provides whether free text typed by a player is safe to store.
     *
     * @param value The text as typed by the player.
     * @return Whether the text can be stored.
     */
    public static boolean isSafeStoredText(String value) {
        return Objects.nonNull(value) && !value.matches("(?s).*[|*\\[\\]§\\p{Cntrl}].*");
    }

    /**
     * Removes all special characters from the input string.
     *
     * @param value The input string.
     * @return The input string with all special characters removed.
     */
    public static String removeSpecialCharacters(String value) {
        return value.replaceAll("[^\\p{L}0-9 &§#]", "");
    }

    /**
     * Joins the words of an underscored name into one capitalized word, as /ac give names items, such as
     * {@code light_blue} or {@code LIGHT_BLUE} into {@code LightBlue}.
     *
     * @param name The underscored name.
     * @return The joined name.
     */
    public static String toPascalCase(String name) {
        StringBuilder joined = new StringBuilder();
        for (String part : name.toLowerCase(Locale.ROOT).split("_")) {
            if (!part.isEmpty()) {
                joined.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
        }
        return joined.toString();
    }

    /**
     * Formats material names to properly capitalized strings.
     *
     * @param nameToFormat The item name to be formatted.
     * @return The formatted item name.
     */
    public static String getFormattedItemName(String nameToFormat) {
        String[] words = nameToFormat.toLowerCase().split("_");
        StringBuilder fullItemName = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String word = words[i];
            String formattedWord;
            // If it shouldn't be capitalized
            if (word.equals("the") || word.equals("of") || word.equals("and") || word.equals("a") || word.equals("on")) {
                formattedWord = word;
            } else {
                formattedWord = Character.toUpperCase(word.charAt(0)) + word.substring(1);
            }

            if (i == words.length - 1) {
                fullItemName.append(formattedWord);
                break;
            } else {
                fullItemName.append(formattedWord).append(" ");
            }
        }
        return fullItemName.toString();
    }

    /**
     * Fetches a custom holiday server join message based on the current date.
     *
     * @param displayName The player's displayed name.
     * @param specialDay The date that the message should be reflective of.
     * @return The randomly selected join message as a nested lang key (see Lang.key), including the join prefix.
     */
    public static String getSpecialJoinMessage(String displayName, SpecialDay specialDay) {
        Random random = new Random();
        int randomInt = random.nextInt(4);

        String day = switch (specialDay) {
            case VALENTINES -> "valentines";
            case EASTER -> "easter";
            case HALLOWEEN -> "halloween";
            case CHRISTMAS -> "christmas";
        };
        if (Objects.isNull(day)) {
            return displayName;
        }
        // A nested key, so every recipient (on either server) sees the message in their own language
        return Lang.key("join." + day + "_" + (randomInt + 1), "player", displayName);
    }

    /**
     * Fetches a custom holiday server quit message based on the current date.
     *
     * @param displayName The player's displayed name.
     * @param specialDay The date that the message should be reflective of.
     * @return The randomly selected quit message as a nested lang key (see Lang.key), including the quit prefix.
     */
    public static String getSpecialQuitMessage(String displayName, SpecialDay specialDay) {
        Random random = new Random();
        int randomInt = random.nextInt(4);

        String day = switch (specialDay) {
            case VALENTINES -> "valentines";
            case EASTER -> "easter";
            case HALLOWEEN -> "halloween";
            case CHRISTMAS -> "christmas";
        };
        if (Objects.isNull(day)) {
            return displayName;
        }
        // A nested key, so every recipient (on either server) sees the message in their own language
        return Lang.key("quit." + day + "_" + (randomInt + 1), "player", displayName);
    }

    /**
     * Formats the player's prefix based on their current ranks, in the default prefix styles.
     * Used for the console, logs, and Discord.
     *
     * @param player The player sending the message.
     * @return The formatted prefix.
     */
    public static String formatChatPrefix(OfflinePlayer player) {
        return ChatPrefix.of(player).format(PrefixStyle.defaults());
    }

    /**
     * Formats the player's prefix based on their current ranks, in the prefix styles chosen by the viewer.
     *
     * @param player The player sending the message.
     * @param viewer The user who will see the prefix.
     * @return The formatted prefix.
     */
    public static String formatChatPrefix(OfflinePlayer player, CommandSender viewer) {
        return ChatPrefix.of(player).format(AranarthUtils.getPrefixStyles(viewer));
    }

    /**
     * Sends a public chat message, with each viewer seeing the sender's prefix in their own prefix styles.
     *
     * @param viewers The players receiving the message.
     * @param prefix The prefix of the sender.
     * @param message The message, without the prefix.
     */
    public static void sendChatToViewers(Collection<? extends Player> viewers, ChatPrefix prefix, Component message) {
        Map<String, Component> messagesByStyles = new HashMap<>();
        for (Player viewer : viewers) {
            PrefixStyle[] styles = AranarthUtils.getPrefixStyles(viewer);
            // Use Component.empty() as root so the message is a sibling of the prefix, not a child.
            // Children inherit hover/click from their parent, siblings do not.
            Component fullMessage = messagesByStyles.computeIfAbsent(PrefixStyle.encode(styles[0], styles[1], styles[2]),
                    k -> Component.empty().append(prefix.toComponent(styles)).append(message));
            viewer.sendMessage(fullMessage);
        }
    }

    /**
     * Provides the formatted prefix and the name of the player, in the prefix styles chosen by the viewer.
     *
     * @param uuid The UUID of the player.
     * @param viewer The user who will see the prefix.
     * @return The formatted prefix and the name of the player.
     */
    public static String providePrefixAndName(UUID uuid, CommandSender viewer) {
        return ChatPrefix.of(Bukkit.getOfflinePlayer(uuid)).formatName(AranarthUtils.getPrefixStyles(viewer));
    }

    /**
     * Formats the player's message based on their permissions.
     *
     * @param player The player sending the message.
     * @param msg The message to be formatted.
     * @return The formatted message.
     */
    public static String formatChatMessage(Player player, String msg) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (aranarthPlayer.isGradientChatEnabled() && !aranarthPlayer.getGradientChatColors().isEmpty()) {
            String gradientMsg = translateToGradientPreservingUrls(aranarthPlayer.getGradientChatColors(), msg, aranarthPlayer.isGradientChatBold());
            if (Objects.nonNull(gradientMsg)) {
                return gradientMsg;
            }

            // The message has color codes or a stray & or #, so the gradient is built around them
            Component gradientComponent = buildGradientMessageWithUrls(player, aranarthPlayer.getGradientChatColors(), msg,
                    aranarthPlayer.isGradientChatBold());
            if (Objects.nonNull(gradientComponent)) {
                return HEX_SERIALIZER.serialize(gradientComponent);
            }
        }
        if (player.hasPermission("aranarth.chat.hex")) {
            msg = translateHexPlayerColor(player, msg, "aranarth.chat.gradient");
        } else if (player.hasPermission("aranarth.chat.color")) {
            msg = ChatUtils.playerColorChat(msg);
        }
        return msg;
    }

    /**
     * Confirms if the player is currently muted.
     *
     * @param player The player to be verified.
     * @return Confirmation if the player is currently muted.
     */
    public static boolean isPlayerMuted(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

        // YYMMDDhhmm
        String muteEndDate = aranarthPlayer.getMuteEndDate();

        if (muteEndDate.isEmpty()) {
            return false;
        }
        if (muteEndDate.equals("none")) {
            return true;
        }

        LocalDateTime currentDate = LocalDateTime.now();
        LocalDateTime definedMuteDate = getMuteEndAsLocalDateTime(aranarthPlayer);

        // An unreadable end date keeps the player muted until staff unmute them
        return Objects.isNull(definedMuteDate) || definedMuteDate.isAfter(currentDate);
    }

    /**
     * Provides the AranarthPlayer's mute end date as a LocalDateTime object.
     *
     * @param aranarthPlayer The player.
     * @return The player's mute end date as a LocalDateTime object.
     */
    public static LocalDateTime getMuteEndAsLocalDateTime(AranarthPlayer aranarthPlayer) {
        String muteEndDate = aranarthPlayer.getMuteEndDate();

        LocalDateTime definedMuteDate = null;
        try {
            int year = Integer.parseInt("20" + muteEndDate.substring(0, 2));
            int month = Integer.parseInt(trimZero(muteEndDate.substring(2, 4)));
            int day = Integer.parseInt(trimZero(muteEndDate.substring(4, 6)));
            int hour = Integer.parseInt(trimZero(muteEndDate.substring(6, 8)));
            int minute = Integer.parseInt(trimZero(muteEndDate.substring(8, 10)));
            definedMuteDate = LocalDateTime.of(year, month, day, hour, minute);
        } catch (NumberFormatException | DateTimeException | IndexOutOfBoundsException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with parsing the player's mute date...");
            return null;
        }
        return definedMuteDate;
    }

    /**
     * Trims the leading zero if the value is only one digit.
     *
     * @param value The value.
     * @return The trimmed value.
     */
    private static String trimZero(String value) {
        if (value.startsWith("0")) {
            return value.substring(1);
        } else {
            return value;
        }
    }

    /**
     * Handles sending the messages of automatic server tips.
     */
    public static void sendServerTips() {
        if (tips.isEmpty()) {
            tips.add("&7&oNeed some materials? Gather them in &e&o/resource");
            tips.add("&7&oGet your roles in &5&oDiscord &7&owith &e&o/discord link");
            tips.add("&7&oHave any questions about &6&oAranarth&7&o? Check out &e&o/aranarth");
            tips.add("&7&oInterested in special &d&operks? &7&oCheck out &e&o/store");
            tips.add("&7&oUse &e&o/vote &7&oto get daily &a&oVote Crate Keys &7&oto redeem at &e&o/crates");
            tips.add("&7&oFound a &c&obug &7&oor have a &6&osuggestion&7&o? Log it in our &5&oDiscord");
            tips.add("&7&oSell your items at &e&o/market &7&oto earn &a&omoney");
            tips.add("&7&oView the available &d&oin-game ranks &7&oat &e&o/ranks");
            tips.add("&7&oBe sure to follow the rules seen in &e&o/rules");
            tips.add("&7&oSpend your &a&ovote points &7&oin the &e&o/voteshop");
            tips.add("&7&oCreate your own shop island with &e&o/shop create");
            tips.add("&7&oHave you completed your quests today? Check out &e&o/quests");
            tips.add("&7&oMake sure you claim your &e&o/streak &7&oreward every day!");
            tips.add("&7&oMake sure to use your &e&o/mount &7&oto level them up!");
            tips.add("&7&oNeed some money? Join up to 5 with &e&o/jobs");
            tips.add("&7&oCheck out the different brewable drinks with &e&o/brewbook");
            tips.add("&7&oReady to PvP? Use &e&o/toggle barbarian");
            tips.add("&7&oCustomize your in-game sounds with &e&o/sounds");
            tips.add("&7&oCheck out the &e&o/marketvalue &7&oof an item before using &e&o/trade");
            tips.add("&7&oJoin a &e&o/voicechat &7&owith the &e&oSimple Voice Chat &7&omod!");

            Collections.shuffle(tips);
        }

        String message = ChatUtils.chatMessage(tips.get(tipIndex));
        for (Player player : Bukkit.getOnlinePlayers()) {
            AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
            if (Objects.isNull(ap) || !ap.isServerTipsDisabled()) {
                player.sendMessage(message);
            }
        }
        Bukkit.getConsoleSender().sendMessage(message);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishServerTip(message);
        }
        tipIndex++;

        if (tipIndex == tips.size()) {
            tipIndex = 0;

            Collections.shuffle(tips);
        }
    }

    /**
     * Sends a private message from the player to the target.
     *
     * @param player The player sending the message.
     * @param target The player receiving the message.
     * @param args The arguments of the command.
     * @param isReply Whether the message is a reply to a previous message.
     */
    public static void sendPrivateMessage(Player player, Player target, String[] args, boolean isReply) {
        int startIndex = isReply ? 0 : 1;
        StringBuilder msg = new StringBuilder();
        for (int i = startIndex; i < args.length; i++) {
            msg.append(args[i]);
            if (i < args.length - 1) {
                msg.append(" ");
            }
        }
        String assembledMsg = EmojiUtils.translateFor(player, msg.toString());

        // If sending the message to yourself
        if (player.getUniqueId().equals(target.getUniqueId())) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            String prefixStart = "&7⊰&r";
            String prefixEnd = "&7⊱&r";
            String senderPrefix = ChatUtils.translateToColor(prefixStart + Lang.getFor(player, "message.to_yourself") + prefixEnd + " &7&o>> &e&o");
            // Formats to color if the player sending has the permissions (no gradient for private messages)
            String formattedMsg;
            if (player.hasPermission("aranarth.chat.hex")) {
                formattedMsg = translateHexPlayerColor(player, assembledMsg, "aranarth.chat.gradient");
            } else if (player.hasPermission("aranarth.chat.color")) {
                formattedMsg = ChatUtils.playerColorChat(assembledMsg);
            } else {
                formattedMsg = assembledMsg;
            }
            player.sendMessage(ChatUtils.translateToColor(senderPrefix + formattedMsg));
        } else {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            AranarthPlayer targetAranarthPlayer = AranarthUtils.getPlayer(target.getUniqueId());
            String senderDisplay = aranarthPlayer.getNickname().isEmpty() ? player.getName() : aranarthPlayer.getNickname();
            String targetDisplay = targetAranarthPlayer.getNickname().isEmpty() ? target.getName() : targetAranarthPlayer.getNickname();
            String prefixStart = "&7⊰&r";
            String prefixEnd = "&7⊱&r";
            String senderPrefixRaw = prefixStart + Lang.getFor(player, "message.to") + targetDisplay + prefixEnd + " &7&o>> &e&o";
            String targetPrefixRaw = prefixStart + Lang.getFor(target, "message.from") + senderDisplay + prefixEnd + " &7&o>> &e&o";

            // Formats to color if the player sending has the permissions (no gradient for private messages)
            String formattedMsg;
            if (player.hasPermission("aranarth.chat.hex")) {
                formattedMsg = translateHexPlayerColor(player, assembledMsg, "aranarth.chat.gradient");
            } else if (player.hasPermission("aranarth.chat.color")) {
                formattedMsg = ChatUtils.playerColorChat(assembledMsg);
            } else {
                formattedMsg = assembledMsg;
            }

            String coloredFormattedMsg = ChatUtils.translateToColor("&e&o") + formattedMsg;

            Component senderComponent = LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(senderPrefixRaw))
                    .append(LegacyComponentSerializer.legacySection().deserialize(coloredFormattedMsg));
            player.sendMessage(ChatUtils.clickableCommand(senderComponent,
                    ChatUtils.translateToColor(Lang.getFor(player, "message.hover_message", "player", targetDisplay)), "/msg " + target.getName() + " ", true));

            Component targetComponent = LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(targetPrefixRaw))
                    .append(LegacyComponentSerializer.legacySection().deserialize(coloredFormattedMsg));
            target.sendMessage(
                    ChatUtils.clickableCommand(targetComponent, ChatUtils.translateToColor(Lang.getFor(target, "message.hover_reply", "player", senderDisplay)),
                            "/r ", true));
            AranarthUtils.playPingSound(target);

            targetAranarthPlayer.setLastReceivedMessage(player.getUniqueId());
            AranarthUtils.setPlayer(target.getUniqueId(), targetAranarthPlayer);

            aranarthPlayer.setLastReceivedMessage(target.getUniqueId());
            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);

            String adminPrefix = prefixStart + "&r&e" + senderDisplay + " &7&o>> &r&e&o" + targetDisplay + prefixEnd + " &c&o";
            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                AranarthPlayer onlineAranarthPlayer = AranarthUtils.getPlayer(onlinePlayer.getUniqueId());
                if (onlineAranarthPlayer.isInSpyMode()) {
                    if (!player.getUniqueId().equals(onlinePlayer.getUniqueId()) && !target.getUniqueId().equals(onlinePlayer.getUniqueId())) {
                        onlinePlayer.sendMessage(ChatUtils.translateToColor("&8&l[&4&lSPY&8&l] " + adminPrefix + formattedMsg));
                    }
                }
            }
        }
    }

    /**
     * Builds the /tpaccept or /tpdeny prompt as a clickable Component.
     *
     * @return The formatted Component ready to send to a player.
     */
    public static Component buildTpAcceptDenyPrompt(Player player) {
        Component prefix = LegacyComponentSerializer.legacySection().deserialize(chatMessage(Lang.getFor(player, "tp.prompt_use")));
        Component tpa = clickableCommand(
                LegacyComponentSerializer.legacySection().deserialize(translateToColor("&e/tpaccept")),
                translateToColor(Lang.getFor(player, "tp.click_accept")),
                "/tpaccept",
                true
        );
        Component or = LegacyComponentSerializer.legacySection().deserialize(translateToColor(Lang.getFor(player, "tp.prompt_or")));
        Component tpd = clickableCommand(
                LegacyComponentSerializer.legacySection().deserialize(translateToColor("&e/tpdeny")),
                translateToColor(Lang.getFor(player, "tp.click_deny")),
                "/tpdeny",
                true
        );
        return prefix.append(tpa).append(or).append(tpd);
    }

    /**
     * Builds a clickable chat component that suggests a command on click.
     *
     * @param displayComponent The visible text in chat (supports & color codes)
     * @param hoverText The tooltip shown on hover (supports & color codes)
     * @param command The command to suggest or run (include the leading /)
     * @param suggest true = fills chat bar, false = executes immediately
     */
    public static Component clickableCommand(Component displayComponent, String hoverText, String command, boolean suggest) {
        Component hover = LegacyComponentSerializer.legacySection().deserialize(hoverText);
        return displayComponent.hoverEvent(HoverEvent.showText(hover))
                .clickEvent(suggest ? ClickEvent.suggestCommand(command) : ClickEvent.runCommand(command)
                );
    }

    /**
     * Builds a clickable chat component that opens a URL in the player's browser on click.
     *
     * @param displayComponent The visible text in chat
     * @param hoverText The tooltip shown on hover (supports § color codes)
     * @param url The URL to open
     */
    public static Component clickableUrl(Component displayComponent, String hoverText, String url) {
        Component hover = LegacyComponentSerializer.legacySection().deserialize(hoverText);
        return displayComponent.hoverEvent(HoverEvent.showText(hover))
                .clickEvent(ClickEvent.openUrl(url));
    }

    /**
     * Applies gradient formatting to a message while keeping any URLs intact as plain text
     * so that {@link #buildMessageWithUrls} can still detect and make them clickable.
     *
     * @param gradientColors Comma-separated hex color string.
     * @param msg The raw (unformatted) message.
     * @param isBold Whether to apply bold formatting.
     * @return The formatted string, or null if the message cannot be gradient-formatted.
     */
    private static String translateToGradientPreservingUrls(String gradientColors, String msg, boolean isBold) {
        Matcher matcher = URL_PATTERN.matcher(msg);
        if (!matcher.find()) {
            return translateToGradient(gradientColors, msg, isBold);
        }
        StringBuilder result = new StringBuilder();
        int lastEnd = 0;
        matcher.reset();
        while (matcher.find()) {
            if (matcher.start() > lastEnd) {
                String textPart = msg.substring(lastEnd, matcher.start());
                String gradientPart = translateToGradient(gradientColors, textPart, isBold);
                result.append(Objects.nonNull(gradientPart) ? gradientPart : textPart);
            }
            result.append(matcher.group());
            lastEnd = matcher.end();
        }
        if (lastEnd < msg.length()) {
            String textPart = msg.substring(lastEnd);
            String gradientPart = translateToGradient(gradientColors, textPart, isBold);
            result.append(Objects.nonNull(gradientPart) ? gradientPart : textPart);
        }
        return result.toString();
    }

    /**
     * Whether the message contains at least one ||spoiler|| tag.
     */
    public static boolean containsSpoiler(String message) {
        return Objects.nonNull(message) && SPOILER_PATTERN.matcher(message).find();
    }

    /**
     * Builds the [SPOILER] placeholder, which shows the hidden text when hovered over.
     *
     * @param hiddenText The hidden text, with § color codes.
     */
    public static Component buildSpoilerPlaceholder(String hiddenText) {
        Component display = LegacyComponentSerializer.legacySection().deserialize(translateToColor("&8[&6SPOILER&8]"));
        Component hover = LegacyComponentSerializer.legacySection().deserialize(hiddenText);
        return display.hoverEvent(HoverEvent.showText(hover));
    }

    /**
     * Provides the format codes still active at the end of a § formatted string, so text that is split around a
     * spoiler keeps its colors after the placeholder.
     *
     * @param formatted The string with § codes.
     * @return The active color code followed by any active format codes.
     */
    public static String getActiveCodes(String formatted) {
        String color = "";
        StringBuilder formats = new StringBuilder();
        for (int i = 0; i < formatted.length() - 1; i++) {
            if (formatted.charAt(i) != '§') {
                continue;
            }
            char code = Character.toLowerCase(formatted.charAt(i + 1));
            if (code == 'x' && i + 14 <= formatted.length()) {
                color = formatted.substring(i, i + 14);
                formats.setLength(0);
                i += 13;
            } else if (Character.digit(code, 16) != -1) {
                color = formatted.substring(i, i + 2);
                formats.setLength(0);
                i++;
            } else if (code == 'r') {
                color = "";
                formats.setLength(0);
                i++;
            } else if (code >= 'k' && code <= 'o') {
                formats.append('§').append(code);
                i++;
            }
        }
        return color + formats;
    }

    /**
     * Deserializes a legacy-formatted chat message into a Component, replacing any URLs with
     * clickable components that open the link in the player's browser.
     *
     * @param legacyMessage The message string with § color codes
     * @return A Component with embedded clickable URL components
     */
    public static Component buildMessageWithUrls(String legacyMessage) {
        Matcher matcher = URL_PATTERN.matcher(legacyMessage);
        Component result = Component.empty();
        int lastEnd = 0;
        String hoverText = translateToColor("&7Open the link in your browser");

        while (matcher.find()) {
            // Append any text before this URL
            if (matcher.start() > lastEnd) {
                result = result.append(LegacyComponentSerializer.legacySection()
                        .deserialize(legacyMessage.substring(lastEnd, matcher.start())));
            }

            String url = matcher.group();
            String beforeUrl = legacyMessage.substring(0, matcher.start());
            String colorPrefix = "";
            int lastCode = beforeUrl.lastIndexOf('\u00A7');
            if (lastCode != -1 && lastCode + 1 < beforeUrl.length()) {
                colorPrefix = beforeUrl.substring(lastCode, lastCode + 2);
            }
            Component urlComponent = LegacyComponentSerializer.legacySection().deserialize(colorPrefix + url);
            result = result.append(clickableUrl(urlComponent, hoverText, url));
            lastEnd = matcher.end();
        }

        // Append any remaining text after the last URL
        if (lastEnd < legacyMessage.length()) {
            result = result.append(LegacyComponentSerializer.legacySection()
                    .deserialize(legacyMessage.substring(lastEnd)));
        }

        return result;
    }

    /**
     * Builds a gradient-colored chat message Component from the raw message, making any URLs clickable.
     *
     * <p>Color codes the player is allowed to use override the gradient until the next {@code &r}, after which the
     * gradient carries on. The gradient only spans the text it colors, so it flows over the overridden parts.
     *
     * @param player The player sending the message.
     * @param gradientColors Comma-separated hex color string.
     * @param msg The raw message as typed by the player.
     * @param isBold Whether to apply bold formatting to the gradient text.
     * @return A Component with gradient coloring and embedded clickable URLs, or null if the gradient colors are
     * invalid.
     */
    public static Component buildGradientMessageWithUrls(Player player, String gradientColors, String msg, boolean isBold) {
        String[] colors = gradientColors.split(",");
        // Saved colors can also be codes such as "&4" or "&g", so they are all converted to hex
        for (int i = 0; i < colors.length; i++) {
            if (!isValidGradientColor(colors[i])) {
                return null;
            }
            colors[i] = colorTokenToHex(colors[i]);
        }

        List<GradientRun> runs = parseGradientRuns(player, msg);
        int gradientLength = 0;
        for (GradientRun run : runs) {
            if (Objects.isNull(run.color())) {
                gradientLength += run.text().codePointCount(0, run.text().length());
            }
        }

        Component hoverComponent = LegacyComponentSerializer.legacySection().deserialize(translateToColor("&7Open the link in your browser"));
        Component result = Component.empty();
        int gradientIndex = 0;
        for (GradientRun run : runs) {
            Matcher urlMatcher = URL_PATTERN.matcher(run.text());
            int lastEnd = 0;
            while (urlMatcher.find()) {
                if (urlMatcher.start() > lastEnd) {
                    String textPart = run.text().substring(lastEnd, urlMatcher.start());
                    result = result.append(buildGradientRunComponent(run, textPart, colors, gradientLength, gradientIndex, isBold));
                    gradientIndex += gradientAdvance(run, textPart);
                }
                String url = urlMatcher.group();
                Component urlComponent = buildGradientRunComponent(run, url, colors, gradientLength, gradientIndex, isBold)
                        .hoverEvent(HoverEvent.showText(hoverComponent))
                        .clickEvent(ClickEvent.openUrl(url));
                result = result.append(urlComponent);
                gradientIndex += gradientAdvance(run, url);
                lastEnd = urlMatcher.end();
            }
            if (lastEnd < run.text().length()) {
                String textPart = run.text().substring(lastEnd);
                result = result.append(buildGradientRunComponent(run, textPart, colors, gradientLength, gradientIndex, isBold));
                gradientIndex += gradientAdvance(run, textPart);
            }
        }
        return result;
    }

    /**
     * Splits the raw message into runs of text that share the same color override and format codes. Codes the
     * player has no permission for are stripped, and a run with no color override is colored by the gradient.
     */
    private static List<GradientRun> parseGradientRuns(Player player, String msg) {
        List<GradientRun> runs = new ArrayList<>();
        boolean canUseHex = player.hasPermission("aranarth.chat.hex");
        boolean canUseExtendedColors = player.hasPermission("aranarth.chat.gradient");
        if (!canUseHex && !player.hasPermission("aranarth.chat.color")) {
            String stripped = stripColorFormatting(msg);
            if (!stripped.isEmpty()) {
                runs.add(new GradientRun(stripped, null, EnumSet.noneOf(TextDecoration.class)));
            }
            return runs;
        }

        StringBuilder text = new StringBuilder();
        TextColor color = null;
        EnumSet<TextDecoration> decorations = EnumSet.noneOf(TextDecoration.class);
        Matcher urlMatcher = URL_PATTERN.matcher(msg);
        int nextUrlStart = urlMatcher.find() ? urlMatcher.start() : -1;
        int i = 0;
        while (i < msg.length()) {
            // Links are kept as typed, since their parameters often look like codes (such as &t=30s)
            if (i == nextUrlStart) {
                text.append(urlMatcher.group());
                i = urlMatcher.end();
                nextUrlStart = urlMatcher.find() ? urlMatcher.start() : -1;
                continue;
            }

            char current = msg.charAt(i);
            ExtendedColor extendedColor = current == '&' && i + 1 < msg.length() ? ExtendedColor.fromCode(msg.charAt(i + 1)) : null;
            if (canUseExtendedColors && Objects.nonNull(extendedColor)) {
                addGradientRun(runs, text, color, decorations);
                color = TextColor.fromHexString(extendedColor.getHex());
                decorations.clear();
                i += 2;
                continue;
            }

            // Both the &#RRGGBB format and the older bare #RRGGBB format, as with translateToColor
            int hexStart = current == '&' ? i + 1 : i;
            if (canUseHex && hexStart + 7 <= msg.length() && msg.charAt(hexStart) == '#'
                    && msg.substring(hexStart + 1, hexStart + 7).matches("[0-9A-Fa-f]{6}")) {
                addGradientRun(runs, text, color, decorations);
                color = TextColor.fromHexString(msg.substring(hexStart, hexStart + 7));
                decorations.clear();
                i = hexStart + 7;
                continue;
            }

            if (current == '&' && i + 1 < msg.length()) {
                char code = Character.toLowerCase(msg.charAt(i + 1));
                TextDecoration decoration = switch (code) {
                    case 'k' -> TextDecoration.OBFUSCATED;
                    case 'l' -> TextDecoration.BOLD;
                    case 'm' -> TextDecoration.STRIKETHROUGH;
                    case 'n' -> TextDecoration.UNDERLINED;
                    case 'o' -> TextDecoration.ITALIC;
                    default -> null;
                };
                if (COLOR_CODE_TO_HEX.containsKey(code) || code == 'r' || Objects.nonNull(decoration)) {
                    addGradientRun(runs, text, color, decorations);
                    if (Objects.nonNull(decoration)) {
                        decorations.add(decoration);
                    } else {
                        // A color code resets the format codes before it, and &r hands the text back to the gradient
                        color = code == 'r' ? null : TextColor.fromHexString(COLOR_CODE_TO_HEX.get(code));
                        decorations.clear();
                    }
                    i += 2;
                    continue;
                }
            }

            text.append(current);
            i++;
        }
        addGradientRun(runs, text, color, decorations);
        return runs;
    }

    /**
     * Adds the collected text as a run with the current color and format codes, then clears the collected text.
     */
    private static void addGradientRun(List<GradientRun> runs, StringBuilder text, TextColor color, EnumSet<TextDecoration> decorations) {
        if (text.isEmpty()) {
            return;
        }
        runs.add(new GradientRun(text.toString(), color, EnumSet.copyOf(decorations)));
        text.setLength(0);
    }

    /**
     * Builds the Component for a part of a run, either in the run's own color or one gradient color per character.
     */
    private static Component buildGradientRunComponent(GradientRun run, String text, String[] colors, int gradientLength, int gradientStart,
            boolean isBold) {
        TextDecoration[] decorations = run.decorations().toArray(new TextDecoration[0]);
        if (Objects.nonNull(run.color())) {
            return Component.text(text).color(run.color()).decorate(decorations);
        }

        // Code points so emoji (surrogate pairs) are treated as one unit each
        int[] codepoints = text.codePoints().toArray();
        Component result = Component.empty();
        for (int i = 0; i < codepoints.length; i++) {
            Component charComponent = Component.text(new String(Character.toChars(codepoints[i])))
                    .color(getGradientTextColor(colors, colors.length, gradientLength, gradientStart + i))
                    .decorate(decorations);
            if (isBold) {
                charComponent = charComponent.decorate(TextDecoration.BOLD);
            }
            result = result.append(charComponent);
        }
        return result;
    }

    private static int gradientAdvance(GradientRun run, String text) {
        return Objects.isNull(run.color()) ? text.codePointCount(0, text.length()) : 0;
    }

    private static TextColor getGradientTextColor(String[] colors, int numColors, int msgLength, int charIndex) {
        String hex;
        if (numColors < 2 || msgLength < numColors) {
            hex = colors[0];
        } else {
            int sectionSize = msgLength / (numColors - 1);
            int colorIndex = Math.min(charIndex / sectionSize, numColors - 2);
            int startOfSection = colorIndex * sectionSize;
            int endOfSection = (colorIndex + 1) * sectionSize;
            double x = Math.min(1.0, (charIndex - startOfSection) / (double) (endOfSection - startOfSection));
            hex = interpolateColor(colors[colorIndex], colors[colorIndex + 1], x);
        }
        return TextColor.fromHexString(hex);
    }

    /**
     * Helper method to evaluate a dominion chat message.
     * Handles toggling dominion chat, setting the chat type, and sending messages.
     *
     * @param player The player sending the message.
     * @param args The arguments of the command.
     * @param isSingleMessage If the message is one single message or if messages are toggled.
     */
    public static void evaluateDominionMessage(Player player, String[] args, boolean isSingleMessage) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());

        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }

        if (isSingleMessage) {
            if (args.length == 1) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, aranarthPlayer.isInDominionChat() ? "chat.dominion_off" : "chat.dominion_on")));
                aranarthPlayer.setInDominionChat(!aranarthPlayer.isInDominionChat());
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                return;
            }

            if (args.length == 2) {
                String typeArg = args[1].toLowerCase();
                if (typeArg.equals("dominion") || typeArg.equals("ally") || typeArg.equals("truce") || typeArg.equals("allytruce")) {
                    aranarthPlayer.setDominionChatType(typeArg);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "chat.dominion_type_set", "type", typeArg)));
                    return;
                }
            }
        }

        int startIndex = isSingleMessage ? 1 : 0;
        StringBuilder msg = new StringBuilder();
        for (int i = startIndex; i < args.length; i++) {
            msg.append(args[i]);
            if (i < args.length - 1) {
                msg.append(" ");
            }
        }
        // Toggled dominion chat has already been translated by PlayerChatListener
        String assembledMsg = isSingleMessage ? EmojiUtils.translateFor(player, msg.toString()) : msg.toString();

        DominionRank rank = dominion.getMemberRank(player.getUniqueId());
        if (Objects.isNull(rank)) {
            rank = DominionRank.NEWCOMER;
        }
        String rankColor = DominionUtils.getRankColor(rank);
        String nickname = aranarthPlayer.getNickname();
        String dominionName = ChatUtils.stripColorFormatting(dominion.getName());
        String chatType = aranarthPlayer.getDominionChatType();

        String typeLabel;
        String formattedRank;
        if (aranarthPlayer.isDominionMsgCompact()) {
            typeLabel = switch (chatType) {
                case "ally" -> "&5[A] ";
                case "truce" -> "&d[T] ";
                case "allytruce" -> "&5[A]&d[T] ";
                default -> "";
            };
            formattedRank = DominionUtils.getRankColor(rank) + "[" + rank.name().charAt(0) + "]";
        } else {
            typeLabel = switch (chatType) {
                case "ally" -> "&5[Ally] ";
                case "truce" -> "&d[Truce] ";
                case "allytruce" -> "&5[AllyTruce] ";
                default -> "";
            };
            formattedRank = DominionUtils.getFormattedRankName(rank);
        }

        String prefixStart = "&7⊰&r";
        String prefixEnd = "&7⊱&r";
        String prefixReceive = ChatUtils.translateToColor(
                prefixStart + typeLabel + "&e" + dominionName + " &7| " + formattedRank + " &f" + nickname + prefixEnd + " &7&o>> &7&o");

        List<UUID> recipientLeaders = new ArrayList<>();
        recipientLeaders.add(dominion.getLeader());

        if (chatType.equals("ally") || chatType.equals("allytruce")) {
            for (UUID alliedLeader : dominion.getAllied()) {
                Dominion alliedDominion = DominionUtils.getPlayerDominion(alliedLeader);
                if (Objects.nonNull(alliedDominion) && dominion.isAllied(alliedDominion)) {
                    recipientLeaders.add(alliedLeader);
                }
            }
        }

        if (chatType.equals("truce") || chatType.equals("allytruce")) {
            for (UUID trucedLeader : dominion.getTruced()) {
                Dominion trucedDominion = DominionUtils.getPlayerDominion(trucedLeader);
                if (Objects.nonNull(trucedDominion) && dominion.isTruced(trucedDominion)) {
                    if (!recipientLeaders.contains(trucedLeader)) {
                        recipientLeaders.add(trucedLeader);
                    }
                }
            }
        }

        List<UUID> recipientUuids = new ArrayList<>();
        for (UUID leaderUuid : recipientLeaders) {
            Dominion recipientDominion = DominionUtils.getPlayerDominion(leaderUuid);
            if (Objects.nonNull(recipientDominion)) {
                recipientUuids.addAll(recipientDominion.getMembers());
            }
        }

        deliverDominionMessage(prefixReceive + assembledMsg, recipientUuids);

        // Relay to recipients and spies on other servers
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishDominionMessage(prefixReceive + assembledMsg, recipientUuids);
        }

        Bukkit.getConsoleSender().sendMessage(LegacyComponentSerializer.legacySection().deserialize(
                prefixReceive + assembledMsg));
    }

    /**
     * Sends a dominion chat message to the recipients online on this server, and to anyone else here in spy mode.
     *
     * @param message The full message, including its prefix.
     * @param recipients The UUIDs of all players that should receive the message, on any server.
     */
    public static void deliverDominionMessage(String message, Collection<UUID> recipients) {
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            if (recipients.contains(onlinePlayer.getUniqueId())) {
                onlinePlayer.sendMessage(ChatUtils.translateToColor(message));
            } else {
                AranarthPlayer onlineAranarthPlayer = AranarthUtils.getPlayer(onlinePlayer.getUniqueId());
                if (Objects.nonNull(onlineAranarthPlayer) && onlineAranarthPlayer.isInSpyMode()) {
                    onlinePlayer.sendMessage(ChatUtils.translateToColor("&8&l[&4&lSPY&8&l] " + message));
                }
            }
        }
    }

    /**
     * Helper method to evaluate a message for council members.
     *
     * @param sender The sender of the message.
     * @param args The arguments of the command.
     * @param isSingleMessage If the message is one single message or if messages are toggled.
     */
    public static void evaluateCouncilMessage(CommandSender sender, String[] args, boolean isSingleMessage) {
        if (isSingleMessage) {
            if (args.length == 1) {
                if (sender instanceof Player player) {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, aranarthPlayer.isInCouncilChat() ? "chat.council_off" : "chat.council_on")));
                    aranarthPlayer.setInCouncilChat(!aranarthPlayer.isInCouncilChat());
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else {
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
                }
                return;
            }
        }

        int startIndex = isSingleMessage ? 1 : 0;
        StringBuilder msg = new StringBuilder();
        for (int i = startIndex; i < args.length; i++) {
            msg.append(args[i]);
            if (i < args.length - 1) {
                msg.append(" ");
            }
        }
        // Toggled council chat has already been translated by PlayerChatListener
        String assembledMsg = isSingleMessage ? EmojiUtils.translateFor(sender, msg.toString()) : msg.toString();

        String nickname = "";
        Player player = null;
        if (sender instanceof Player) {
            player = (Player) sender;
            nickname = AranarthUtils.getPlayer(player.getUniqueId()).getNickname();
        } else {
            nickname = "&4&lCONSOLE";
        }

        String prefixStart = "&7⊰&r";
        String prefixEnd = "&7⊱&r";
        String prefixReceive = ChatUtils.translateToColor(prefixStart + "&8&lCouncil &e" + nickname + prefixEnd + " &7&o>> &6&o");

        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            if (onlinePlayer.hasPermission("aranarth.councilchat")) {
                onlinePlayer.sendMessage(ChatUtils.translateToColor(prefixReceive + assembledMsg));
            }
        }
        // Relay to council members on other servers
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishCouncilMessage(prefixReceive + assembledMsg);
        }
        // Send message to logs
        AranarthCore.getInstance().getLogger().info(ChatUtils.stripColorFormatting(prefixReceive + assembledMsg));
    }

    /**
     * Represents a part of a gradient chat message that shares the same color override and format codes.
     *
     * @param text The visible text, without codes.
     * @param color The color typed by the player, or null when the text is colored by the gradient.
     * @param decorations The format codes applied to the text.
     */
    private record GradientRun(String text, TextColor color, EnumSet<TextDecoration> decorations) {
    }
}
