package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.ChatGameType;

/**
 * Represents a chat game win from Discord that is kept until the winner links their Discord account.
 *
 * @param type The game, or null if it no longer exists.
 * @param amount The money the win is worth.
 * @param seconds How long the win took, in seconds.
 * @param streak The winner's streak count when they won.
 */
public record ChatGameCredit(ChatGameType type, double amount, double seconds, int streak) {
}
