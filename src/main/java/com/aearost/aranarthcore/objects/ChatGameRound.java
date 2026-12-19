package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.ChatGameType;

/**
 * Represents one round of a chat game.
 *
 * @param type The game.
 * @param prompt What the round shows players: the scrambled word, the problem, the question or the Simon Says task.
 * @param answer The answer, which also identifies the round: several accepted answers separated by {@code |} for
 *         trivia, or the task name for Simon Says.
 */
public record ChatGameRound(ChatGameType type, String prompt, String answer) {
}
