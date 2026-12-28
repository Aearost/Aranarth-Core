package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.objects.ChatGameRound;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;

/**
 * Handles the Trivia chat game and its trivia.txt question pool.
 */
public class TriviaUtils {

    /** Separates a question from its accepted answers, both in trivia.txt and in the round's answer. */
    private static final String ANSWER_SEPARATOR = "|";

    /** Each entry is a line of trivia.txt: the question, then its accepted answers. */
    private static final List<String> questionPool = new ArrayList<>();
    private static final List<String> remainingQuestions = new ArrayList<>();
    private static final Random random = new Random();

    private TriviaUtils() {
    }

    /**
     * Loads the question pool from the data folder copy of trivia.txt, first merging in questions newly added to the
     * bundled file.
     */
    public static void loadQuestions() {
        File triviaFile = new File(AranarthCore.getInstance().getDataFolder(), "trivia.txt");
        if (!triviaFile.exists()) {
            AranarthCore.getInstance().saveResource("trivia.txt", false);
        }
        syncBundledQuestions(triviaFile);
        questionPool.clear();
        remainingQuestions.clear();
        for (String line : ChatGameUtils.readDataLines(triviaFile)) {
            // A question needs at least one answer after it
            if (line.contains(ANSWER_SEPARATOR)) {
                questionPool.add(line);
            }
        }
    }

    /**
     * Appends questions that were newly added to the bundled trivia.txt into the data folder copy.
     *
     * @param triviaFile The data folder copy of trivia.txt.
     */
    private static void syncBundledQuestions(File triviaFile) {
        try {
            List<String> bundled = ChatGameUtils.readBundledLines("trivia.txt");
            if (Objects.isNull(bundled)) {
                return;
            }
            int added = ChatGameUtils.appendNewBundledLines(triviaFile, "trivia_snapshot.txt", bundled);
            if (added > 0) {
                AranarthCore.getInstance().getLogger().info("Added " + added + " new trivia questions to trivia.txt");
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Failed to sync trivia.txt: " + e.getMessage());
        }
    }

    /**
     * Determines whether the question pool has any questions to ask.
     *
     * @return True if there is at least one question.
     */
    public static boolean hasQuestions() {
        return !questionPool.isEmpty();
    }

    /**
     * Creates a Trivia round from the next question of the pool.
     *
     * @return The round, or null if the pool is empty.
     */
    public static ChatGameRound createRound() {
        String line = ChatGameUtils.nextFromBag(questionPool, remainingQuestions, random);
        if (Objects.isNull(line)) {
            return null;
        }
        int separator = line.indexOf(ANSWER_SEPARATOR);
        return new ChatGameRound(ChatGameType.TRIVIA, line.substring(0, separator).trim(), line.substring(separator + 1).trim());
    }

    /**
     * Determines whether a chat message matches any of the question's accepted answers.
     *
     * @param answer The accepted answers, separated by {@code |}.
     * @param message The chat message.
     * @return True if the message is an accepted answer.
     */
    public static boolean isCorrectAnswer(String answer, String message) {
        String normalizedMessage = normalizeAnswer(message);
        if (normalizedMessage.isEmpty()) {
            return false;
        }
        for (String accepted : answer.split("\\|")) {
            if (normalizedMessage.equals(normalizeAnswer(accepted))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Reduces an answer to its letters and digits, without a leading "the", so small differences in spelling like
     * {@code Sozin's Comet} and {@code sozins comet} still match.
     *
     * @param text The answer.
     * @return The normalized answer.
     */
    private static String normalizeAnswer(String text) {
        String lower = text.trim().toLowerCase(Locale.ROOT);
        if (lower.startsWith("the ")) {
            lower = lower.substring(4);
        }
        StringBuilder normalized = new StringBuilder();
        for (char c : lower.toCharArray()) {
            if (Character.isLetterOrDigit(c)) {
                normalized.append(c);
            }
        }
        return normalized.toString();
    }

    /**
     * Provides the answer that players are shown: the first accepted answer.
     *
     * @param answer The accepted answers, separated by {@code |}.
     * @return The first accepted answer.
     */
    public static String getShownAnswer(String answer) {
        int separator = answer.indexOf(ANSWER_SEPARATOR);
        return separator >= 0 ? answer.substring(0, separator) : answer;
    }
}
