package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.objects.ChatGameRound;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Handles the Unscramble chat game and the words.txt word pool, which Missing Letters shares.
 */
public class UnscrambleUtils {

    private static final List<String> wordPool = new ArrayList<>();
    private static final List<String> remainingWords = new ArrayList<>();
    private static final Random random = new Random();

    private UnscrambleUtils() {
    }

    /**
     * Loads the word pool from the data folder copy of words.txt, first merging in words newly added to the bundled
     * file.
     */
    public static void loadWords() {
        File wordsFile = getWordsFile();
        if (!wordsFile.exists()) {
            AranarthCore.getInstance().saveResource("words.txt", false);
        }
        syncBundledWords(wordsFile);
        wordPool.clear();
        remainingWords.clear();
        for (String line : ChatGameUtils.readDataLines(wordsFile)) {
            wordPool.add(line.toLowerCase());
        }
    }

    /**
     * Appends words that were newly added to the bundled words.txt into the data folder copy, after upgrading any
     * entry the bundled file now spells with spaces.
     *
     * @param wordsFile The data folder copy of words.txt.
     */
    private static void syncBundledWords(File wordsFile) {
        try {
            List<String> bundled = ChatGameUtils.readBundledLines("words.txt");
            if (Objects.isNull(bundled)) {
                return;
            }
            bundled.replaceAll(String::toLowerCase);
            upgradeSpacing(wordsFile, bundled);
            int added = ChatGameUtils.appendNewBundledLines(wordsFile, "words_snapshot.txt", bundled);
            if (added > 0) {
                AranarthCore.getInstance().getLogger().info("Added " + added + " new unscramble words to words.txt");
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Failed to sync words.txt: " + e.getMessage());
        }
    }

    /**
     * Rewrites entries of the data folder copy that the bundled file spells with spaces (e.g. {@code magmacube} to
     * {@code magma cube}) and drops entries that duplicate another one apart from spacing.
     *
     * @param wordsFile The data folder copy of words.txt.
     * @param bundled The words of the bundled words.txt.
     * @throws IOException If the file cannot be read or written.
     */
    private static void upgradeSpacing(File wordsFile, List<String> bundled) throws IOException {
        Map<String, String> spacedByJoined = new HashMap<>();
        for (String word : bundled) {
            if (word.contains(" ")) {
                spacedByJoined.put(joinWord(word), word);
            }
        }

        List<String> lines = Files.readAllLines(wordsFile.toPath());
        List<String> upgraded = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int changed = 0;
        for (String line : lines) {
            String word = line.trim().toLowerCase();
            if (word.isEmpty() || word.startsWith("#")) {
                upgraded.add(line);
                continue;
            }

            String joined = joinWord(word);
            if (!seen.add(joined)) {
                changed++;
                continue;
            }
            String spaced = spacedByJoined.getOrDefault(joined, word);
            if (!spaced.equals(line)) {
                changed++;
            }
            upgraded.add(spaced);
        }

        if (changed > 0) {
            Files.write(wordsFile.toPath(), upgraded);
            AranarthCore.getInstance().getLogger().info("Fixed spacing or duplicates of " + changed + " unscramble words in words.txt");
        }
    }

    /**
     * Strips all whitespace from a word, so entries that only differ in spacing compare equal.
     *
     * @param word The word.
     * @return The word without whitespace.
     */
    static String joinWord(String word) {
        return word.replaceAll("\\s+", "");
    }

    private static File getWordsFile() {
        return new File(AranarthCore.getInstance().getDataFolder(), "words.txt");
    }

    /**
     * Provides a sorted snapshot of the current word pool, for tab completion.
     *
     * @return The sorted words.
     */
    public static List<String> getWords() {
        List<String> sorted = new ArrayList<>(wordPool);
        Collections.sort(sorted);
        return sorted;
    }

    /**
     * Adds a word to the pool and appends it to words.txt.
     *
     * @param word The word, which may contain spaces.
     * @return False if the word already exists.
     */
    public static boolean addWord(String word) {
        word = word.trim().replaceAll("\\s+", " ").toLowerCase();
        String joined = joinWord(word);
        for (String existing : wordPool) {
            if (joinWord(existing).equals(joined)) {
                return false;
            }
        }
        wordPool.add(word);
        remainingWords.add(word);
        try {
            ChatGameUtils.appendLines(getWordsFile(), List.of(word));
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Failed to save words.txt: " + e.getMessage());
        }
        return true;
    }

    /**
     * Removes a word from the pool and from words.txt.
     *
     * @param word The word.
     * @return False if the word was not found.
     */
    public static boolean removeWord(String word) {
        String joined = joinWord(word.toLowerCase());
        if (!wordPool.removeIf(existing -> joinWord(existing).equals(joined))) {
            return false;
        }
        remainingWords.removeIf(existing -> joinWord(existing).equals(joined));
        File wordsFile = getWordsFile();
        try {
            List<String> lines = Files.readAllLines(wordsFile.toPath());
            List<String> filtered = lines.stream()
                    .filter(line -> !joinWord(line.trim().toLowerCase()).equals(joined))
                    .collect(Collectors.toList());
            Files.write(wordsFile.toPath(), filtered);
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Failed to save words.txt: " + e.getMessage());
        }
        return true;
    }

    /**
     * Determines whether the word pool has any words to play with.
     *
     * @return True if there is at least one word.
     */
    public static boolean hasWords() {
        return !wordPool.isEmpty();
    }

    /**
     * Takes the next word from the shuffled pool, so no word repeats until every word has been used. Unscramble and
     * Missing Letters draw from the same pool.
     *
     * @return The word, or null if the pool is empty.
     */
    static String nextWord() {
        return ChatGameUtils.nextFromBag(wordPool, remainingWords, random);
    }

    /**
     * Creates an Unscramble round from the next word of the pool.
     *
     * @return The round, or null if the pool is empty.
     */
    public static ChatGameRound createRound() {
        String word = nextWord();
        if (Objects.isNull(word)) {
            return null;
        }
        return new ChatGameRound(ChatGameType.UNSCRAMBLE, scramble(word), word);
    }

    /**
     * Determines whether a chat message is the round's word, ignoring case and spacing.
     *
     * @param answer The word of the round.
     * @param message The chat message.
     * @return True if the message is the word.
     */
    public static boolean isCorrectAnswer(String answer, String message) {
        return joinWord(message).equalsIgnoreCase(joinWord(answer));
    }

    private static String scramble(String word) {
        String[] parts = word.split(" ");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }

            // Keep a space between words so each word's capital marks its own word, not a letter mid-phrase
            if (!result.isEmpty()) {
                result.append(' ');
            }
            // Capitalize the first letter before shuffling so it lands at whatever position the shuffle puts it
            String withCapital = Character.toUpperCase(part.charAt(0)) + (part.length() > 1 ? part.substring(1) : "");
            result.append(scramblePart(withCapital));
        }
        // Retry if the scramble is identical to the original joined word
        String joined = joinWord(word);
        if (joinWord(result.toString()).equalsIgnoreCase(joined) && joined.length() > 1) {
            return scramble(word);
        }
        return result.toString();
    }

    private static String scramblePart(String part) {
        List<Character> chars = new ArrayList<>();
        for (char c : part.toCharArray()) {
            chars.add(c);
        }
        String scrambled;
        int attempts = 0;
        do {
            Collections.shuffle(chars, random);
            StringBuilder sb = new StringBuilder();
            for (char c : chars) {
                sb.append(c);
            }
            scrambled = sb.toString();
            attempts++;
        } while (scrambled.equals(part) && attempts < 20);
        return scrambled;
    }
}
