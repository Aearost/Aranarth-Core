package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.objects.ChatGameRound;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Handles the Missing Letters chat game, where players fill in the hidden letters of a word from the Unscramble pool.
 */
public class MissingLettersUtils {

    /** The share of each word's letters that is hidden. */
    private static final double MISSING_LETTER_SHARE = 0.4;

    private static final Random random = new Random();

    private MissingLettersUtils() {
    }

    /**
     * Creates a Missing Letters round from the next word of the Unscramble pool.
     *
     * @return The round, or null if the pool is empty.
     */
    public static ChatGameRound createRound() {
        String word = UnscrambleUtils.nextWord();
        if (Objects.isNull(word)) {
            return null;
        }
        return new ChatGameRound(ChatGameType.MISSING_LETTERS, hideLetters(word), word);
    }

    /**
     * Determines whether a chat message is the round's word, ignoring case and spacing.
     *
     * @param answer The word of the round.
     * @param message The chat message.
     * @return True if the message is the word.
     */
    public static boolean isCorrectAnswer(String answer, String message) {
        return UnscrambleUtils.isCorrectAnswer(answer, message);
    }

    /**
     * Hides some of the letters of each word behind underscores, keeping at least one letter of each word, and spaces
     * the letters out so the gaps are easy to count.
     *
     * @param word The word, which may contain spaces.
     * @return The word with letters hidden, such as {@code K _ r _ a}.
     */
    private static String hideLetters(String word) {
        List<String> shownParts = new ArrayList<>();
        for (String part : ChatGameUtils.toTitleCase(word).split(" ")) {
            if (part.isEmpty()) {
                continue;
            }

            List<Integer> letterSlots = new ArrayList<>();
            for (int slot = 0; slot < part.length(); slot++) {
                if (Character.isLetter(part.charAt(slot))) {
                    letterSlots.add(slot);
                }
            }
            int hiddenCount = Math.min(letterSlots.size() - 1, Math.max(1, (int) Math.round(letterSlots.size() * MISSING_LETTER_SHARE)));
            Collections.shuffle(letterSlots, random);
            Set<Integer> hiddenSlots = new HashSet<>(letterSlots.subList(0, Math.max(0, hiddenCount)));

            List<String> characters = new ArrayList<>();
            for (int slot = 0; slot < part.length(); slot++) {
                characters.add(hiddenSlots.contains(slot) ? "_" : String.valueOf(part.charAt(slot)));
            }
            shownParts.add(String.join(" ", characters));
        }
        return String.join("   ", shownParts);
    }
}
