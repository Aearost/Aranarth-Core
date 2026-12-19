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

    public int getTimeoutTicks() {
        return timeoutTicks;
    }
}
