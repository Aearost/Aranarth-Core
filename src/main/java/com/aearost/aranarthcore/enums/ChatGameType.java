package com.aearost.aranarthcore.enums;

import java.util.Locale;

/**
 * Represents the games that the chat game rotates between.
 */
public enum ChatGameType {
    UNSCRAMBLE(600),
    MISSING_LETTERS(600),
    QUICK_MATH(400),
    TRIVIA(600),
    SIMON_SAYS(1200);

    /** How long a round lasts before nobody wins, in ticks. */
    private final int timeoutTicks;

    ChatGameType(int timeoutTicks) {
        this.timeoutTicks = timeoutTicks;
    }

    /**
     * Provides the type with the given name, ignoring case.
     *
     * @param name The name of the type, such as {@code simon_says}.
     * @return The type, or null if no type has that name.
     */
    public static ChatGameType fromName(String name) {
        for (ChatGameType type : values()) {
            if (type.name().equalsIgnoreCase(name)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Provides the type a player typed, ignoring case, underscores and spaces, so {@code simonsays} and
     * {@code simon_says} both match. {@code unscrambler} also matches Unscramble.
     *
     * @param input What the player typed.
     * @return The type, or null if no type matches.
     */
    public static ChatGameType fromInput(String input) {
        String compact = input.replace("_", "").replace(" ", "").toLowerCase(Locale.ROOT);
        if (compact.equals("unscrambler")) {
            return UNSCRAMBLE;
        }
        for (ChatGameType type : values()) {
            if (type.getCompactName().equals(compact)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Determines whether players win this game by typing the answer in chat.
     *
     * @return True if the answer is typed in chat, false if it is an action in the world.
     */
    public boolean isAnsweredInChat() {
        return this != SIMON_SAYS;
    }

    /**
     * Provides the lower-case name used in commands.
     *
     * @return The command name, such as {@code simon_says}.
     */
    public String getCommandName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Provides the lower-case name without underscores that {@code /topguesses} suggests.
     *
     * @return The compact name, such as {@code simonsays}.
     */
    public String getCompactName() {
        return name().replace("_", "").toLowerCase(Locale.ROOT);
    }

    /**
     * Provides the lang key of the game's display name.
     *
     * @return The lang key, such as {@code gui.topguesses.game_simon_says}.
     */
    public String getNameLangKey() {
        return "gui.topguesses.game_" + getCommandName();
    }

    public int getTimeoutTicks() {
        return timeoutTicks;
    }
}
