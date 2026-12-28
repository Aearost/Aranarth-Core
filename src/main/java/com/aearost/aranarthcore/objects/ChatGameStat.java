package com.aearost.aranarthcore.objects;

/**
 * Represents a player's record in one chat game.
 *
 * @param wins How many rounds of the game the player won.
 * @param earnings How much money the player earned from the game.
 * @param bestTime The player's fastest win in seconds, or 0 if they have none.
 */
public record ChatGameStat(int wins, double earnings, double bestTime) {

    /** A record with no wins. */
    public static final ChatGameStat EMPTY = new ChatGameStat(0, 0, 0);

    /**
     * Provides this record with one more win added.
     *
     * @param earned The money earned from the win.
     * @param seconds How long the win took, in seconds.
     * @return The new record.
     */
    public ChatGameStat withWin(double earned, double seconds) {
        return new ChatGameStat(wins + 1, earnings + earned, fasterOf(bestTime, seconds));
    }

    /**
     * Provides the faster of two times, where 0 means no time.
     *
     * @param first The first time in seconds, or 0.
     * @param second The second time in seconds, or 0.
     * @return The faster time, or 0 if neither is set.
     */
    public static double fasterOf(double first, double second) {
        if (first <= 0) {
            return Math.max(second, 0);
        }
        if (second <= 0) {
            return first;
        }
        return Math.min(first, second);
    }
}
