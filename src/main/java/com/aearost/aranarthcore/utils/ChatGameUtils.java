package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.QuestTrigger;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages the chat word-scramble mini-game.
 */
public class ChatGameUtils {

    // Each value is proportional to the cost to reach the next rank from that tier
    private static final double[] RANK_REWARDS = {50, 100, 200, 400, 700, 1000, 1500, 2000, 2500};

    private static final List<String> wordPool = new ArrayList<>();
    private static final List<String> remainingWords = new ArrayList<>();
    private static final Random random = new Random();
    private static final Object gameLock = new Object();
    // Global all-time speed record
    private static final Object globalRecordLock = new Object();
    private static final int TIMEOUT_TICKS = 600; // 30 seconds
    private static Plugin plugin;
    private static volatile String currentAnswer = null;
    private static volatile String currentScrambled = null;
    private static volatile String currentGameOrigin = null;
    // Streak state tracks consecutive wins by the same player
    private static volatile UUID streakWinnerUUID = null;
    private static volatile int streakCount = 0;
    // Timeout task for the active game (cancelled on win)
    private static volatile BukkitTask timeoutTask = null;
    // Timestamp (ms) when the current game started, for speed calculation
    private static volatile long gameStartTime = 0;
    private static volatile UUID globalBestHolderUUID = null;
    private static volatile String globalBestHolderNickname = "";
    private static volatile double globalBestTime = 0;

    private ChatGameUtils() {
    }

    /**
     * Loads words from the words.txt resource file and schedules the first game.
     */
    public static void initialize(Plugin p) {
        plugin = p;
        File wordsFile = new File(plugin.getDataFolder(), "words.txt");
        if (!wordsFile.exists()) {
            plugin.saveResource("words.txt", false);
        }
        syncBundledWords(wordsFile);
        loadWords(wordsFile);
        if (!wordPool.isEmpty()) {
            scheduleNextGame(plugin);
        }
    }

    /**
     * Loads the global all-time best unscramble time from the database into the in-memory cache.
     * Called once on startup after chat game data has been loaded.
     */
    public static void loadGlobalBestFromDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager.GlobalBestEntry entry = DatabaseManager.getInstance().loadGlobalBestTime();
        if (Objects.nonNull(entry)) {
            synchronized (globalRecordLock) {
                globalBestHolderUUID = entry.holderUUID();
                globalBestHolderNickname = entry.nickname();
                globalBestTime = entry.time();
            }
        }
    }

    /**
     * Updates the in-memory global best cache. Called when another server beats the record.
     */
    public static void updateGlobalBestCache(UUID holderUUID, String holderNickname, double time) {
        synchronized (globalRecordLock) {
            if (globalBestTime == 0 || time < globalBestTime) {
                globalBestHolderUUID = holderUUID;
                globalBestHolderNickname = holderNickname;
                globalBestTime = time;
            }
        }
    }

    /**
     * Appends words that were newly added to the bundled words.txt into the data folder copy, after upgrading any
     * entry the bundled file now spells with spaces.
     *
     * @param wordsFile The data folder copy of words.txt.
     */
    private static void syncBundledWords(File wordsFile) {
        File snapshotFile = new File(plugin.getDataFolder(), "words_snapshot.txt");
        try (InputStream in = plugin.getResource("words.txt")) {
            if (Objects.isNull(in)) {
                return;
            }
            List<String> bundled = new ArrayList<>();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in))) {
                String line;
                while (Objects.nonNull((line = reader.readLine()))) {
                    line = line.trim().toLowerCase();
                    if (!line.isEmpty() && !line.startsWith("#")) {
                        bundled.add(line);
                    }
                }
            }

            upgradeSpacing(wordsFile, bundled);

            // Without a snapshot, compare against the live file instead
            Set<String> known = new HashSet<>();
            for (String line : Files.readAllLines((snapshotFile.exists() ? snapshotFile : wordsFile).toPath())) {
                known.add(line.trim().toLowerCase());
            }
            Set<String> live = new HashSet<>();
            for (String line : Files.readAllLines(wordsFile.toPath())) {
                live.add(line.trim().toLowerCase());
            }

            List<String> added = new ArrayList<>();
            for (String word : bundled) {
                if (!known.contains(word) && !live.contains(word)) {
                    added.add(word);
                }
            }
            if (!added.isEmpty()) {
                byte[] bytes = Files.readAllBytes(wordsFile.toPath());
                boolean needsNewline = bytes.length > 0 && bytes[bytes.length - 1] != '\n';
                try (PrintWriter pw = new PrintWriter(new FileWriter(wordsFile, true))) {
                    if (needsNewline) {
                        pw.println();
                    }
                    for (String word : added) {
                        pw.println(word);
                    }
                }
                AranarthCore.getInstance().getLogger().info("Added " + added.size() + " new unscramble words to words.txt");
            }
            Files.write(snapshotFile.toPath(), bundled);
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
    private static String joinWord(String word) {
        return word.replaceAll("\\s+", "");
    }

    private static void loadWords(File wordsFile) {
        wordPool.clear();
        try (BufferedReader reader = new BufferedReader(new FileReader(wordsFile))) {
            String line;
            while (Objects.nonNull((line = reader.readLine()))) {
                line = line.trim().toLowerCase();
                if (!line.isEmpty() && !line.startsWith("#")) {
                    wordPool.add(line);
                }
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Failed to load words.txt: " + e.getMessage());
        }
    }

    /**
     * Returns a sorted snapshot of the current word pool, for tab completion.
     */
    public static List<String> getWords() {
        List<String> sorted = new ArrayList<>(wordPool);
        Collections.sort(sorted);
        return sorted;
    }

    /**
     * Adds a word to the pool and appends it to words.txt.
     *
     * @return false if the word already exists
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
        File wordsFile = new File(plugin.getDataFolder(), "words.txt");
        try {
            byte[] bytes = Files.readAllBytes(wordsFile.toPath());
            boolean needsNewline = bytes.length > 0 && bytes[bytes.length - 1] != '\n';
            try (PrintWriter pw = new PrintWriter(new FileWriter(wordsFile, true))) {
                if (needsNewline) {
                    pw.println();
                }
                pw.println(word);
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Failed to save words.txt: " + e.getMessage());
        }
        return true;
    }

    /**
     * Removes a word from the pool and from words.txt.
     *
     * @return false if the word was not found
     */
    public static boolean removeWord(String word) {
        String joined = joinWord(word.toLowerCase());
        if (!wordPool.removeIf(existing -> joinWord(existing).equals(joined))) {
            return false;
        }
        remainingWords.removeIf(existing -> joinWord(existing).equals(joined));
        File wordsFile = new File(plugin.getDataFolder(), "words.txt");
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
     * Schedules the next game to start after a random delay of 5-15 minutes.
     */
    public static void scheduleNextGame(Plugin plugin) {
        // Random delay between 8-10 minutes
        int delay = 9600 + random.nextInt(4800);
        new BukkitRunnable() {
            @Override
            public void run() {
                startGame(plugin);
            }
        }.runTaskLater(plugin, delay);
    }

    private static void startGame(Plugin plugin) {
        if (wordPool.isEmpty()) {
            return;
        }

        String answer;
        String scrambled;
        synchronized (gameLock) {
            if (Objects.nonNull(currentAnswer)) {
                // A cross-server game is already active
                scheduleNextGame(plugin);
                return;
            }

            if (remainingWords.isEmpty()) {
                remainingWords.addAll(wordPool);
                Collections.shuffle(remainingWords, random);
            }

            String word = remainingWords.remove(remainingWords.size() - 1);
            String sc = scramble(word);

            currentAnswer = word;
            currentScrambled = sc;
            currentGameOrigin = NetworkManager.isActive()
                    ? NetworkManager.getInstance().getThisServer()
                    : "local";
            gameStartTime = System.currentTimeMillis();
            answer = word;
            scrambled = sc;

            // Schedule timeout inside the lock so tryAnswer can never miss it
            timeoutTask = new BukkitRunnable() {
                @Override
                public void run() {
                    handleTimeout(plugin, word);
                }
            }.runTaskLater(plugin, TIMEOUT_TICKS);
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, "unscramble.start", "word", scrambled)));
            AranarthUtils.playPingSound(p);
        }

        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishChatGameStart(scrambled, answer);
        }
    }

    private static void handleTimeout(Plugin plugin, String expectedAnswer) {
        synchronized (gameLock) {
            if (!expectedAnswer.equals(currentAnswer)) {
                return; // Game already won or ended
            }
            currentAnswer = null;
            currentScrambled = null;
            currentGameOrigin = null;
            timeoutTask = null;
            streakWinnerUUID = null;
            streakCount = 0;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, "unscramble.nobody_guessed", "word", toTitleCase(expectedAnswer))));
            int cgVol = AranarthUtils.getPlayer(p.getUniqueId()).getChatGameSoundVolume();
            if (cgVol > 0) {
                float cgVf = cgVol / 100f;
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, cgVf, 1.0f);
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, cgVf, 0.1f);
            }
        }
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishChatGameExpire(expectedAnswer);
        }
        scheduleNextGame(plugin);
    }

    /**
     * Checks whether the given message is the correct answer to the active game.
     *
     * @return true if the player guessed correctly (caller should cancel the chat event)
     */
    public static boolean tryAnswer(Player player, String message) {
        String answer;
        String origin;
        int localStreakCount;
        double elapsedSeconds;
        boolean isOrigin;
        synchronized (gameLock) {
            if (Objects.isNull(currentAnswer)) {
                return false;
            }
            if (!message.replaceAll("\\s+", "").equalsIgnoreCase(currentAnswer.replaceAll("\\s+", ""))) {
                return false;
            }

            elapsedSeconds = (System.currentTimeMillis() - gameStartTime) / 1000.0;
            answer = currentAnswer;
            origin = currentGameOrigin;
            currentAnswer = null;
            currentScrambled = null;
            currentGameOrigin = null;
            gameStartTime = 0;

            if (Objects.nonNull(timeoutTask)) {
                timeoutTask.cancel();
                timeoutTask = null;
            }

            isOrigin = !NetworkManager.isActive()
                    || NetworkManager.getInstance().getThisServer().equals(origin);

            if (isOrigin) {
                UUID uuid = player.getUniqueId();
                if (uuid.equals(streakWinnerUUID)) {
                    streakCount++;
                } else {
                    streakWinnerUUID = uuid;
                    streakCount = 1;
                }
                localStreakCount = streakCount;
            } else {
                localStreakCount = 0; // Unused in claim path
            }
        }

        // This server did not originate the game - publish claim immediately from the async chat
        // thread (AranarthUtils.getPlayer is a plain map lookup and publish() dispatches its own
        // async task, so no main-thread hop is needed here).
        if (!isOrigin) {
            AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
            NetworkManager.getInstance().publishChatGameClaim(player.getUniqueId(), ap.getNickname(), elapsedSeconds);
            return true;
        }

        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
            int rank = Math.min(ap.getRank(), RANK_REWARDS.length - 1);
            double baseReward = RANK_REWARDS[rank];
            double multiplier = Math.min(1.0 + 0.1 * (localStreakCount - 1), 2.0);
            double reward = baseReward * multiplier;

            ap.setBalance(ap.getBalance() + reward);
            PersistenceUtils.saveAranarthPlayerImmediately(player.getUniqueId());
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishBalanceAdjust(player.getUniqueId(), reward);
            }
            AranarthUtils.addChatGameGuess(player.getUniqueId());
            AranarthUtils.addChatGameEarnings(player.getUniqueId(), reward);
            QuestUtils.progress(player, QuestTrigger.CHAT_GAME, "WIN", 1);

            // Increment in DB so /topguesses is always accurate across servers
            if (DatabaseManager.isActive()) {
                Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                        DatabaseManager.getInstance().incrementChatGameGuessCount(player.getUniqueId(), reward));
            }

            String winnerNickname = ap.getNickname();
            String timeStr = String.format("%.2f", elapsedSeconds);
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, "unscramble.win", "player", winnerNickname, "word", toTitleCase(answer), "time", timeStr)));
                int cgVol = AranarthUtils.getPlayer(p.getUniqueId()).getChatGameSoundVolume();
                if (cgVol > 0) {
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, cgVol / 100f, 1f);
                }
            }

            if (localStreakCount >= 3) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, "unscramble.streak", "player", winnerNickname, "count", localStreakCount)));
                }
            }

            // Personal best speed check
            double personalBest = AranarthUtils.getChatGameBestTime(player.getUniqueId());
            if (personalBest == 0 || elapsedSeconds < personalBest) {
                AranarthUtils.setChatGameBestTime(player.getUniqueId(), elapsedSeconds);
                if (DatabaseManager.isActive()) {
                    Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                            DatabaseManager.getInstance().updatePersonalBestTime(player.getUniqueId(), elapsedSeconds));
                }
            }

            // Personal best streak check
            int currentHighestStreak = AranarthUtils.getChatGameHighestStreak(player.getUniqueId());
            if (localStreakCount > currentHighestStreak) {
                AranarthUtils.setChatGameHighestStreak(player.getUniqueId(), localStreakCount);
                if (DatabaseManager.isActive()) {
                    Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                            DatabaseManager.getInstance().updateHighestStreak(player.getUniqueId(), localStreakCount));
                }
            }

            // Global record check
            String oldHolderNickname;
            double oldGlobalBestTime;
            boolean newGlobalRecord;
            synchronized (globalRecordLock) {
                if (globalBestTime == 0 || elapsedSeconds < globalBestTime) {
                    newGlobalRecord = true;
                    oldHolderNickname = globalBestHolderNickname;
                    oldGlobalBestTime = globalBestTime;
                    globalBestTime = elapsedSeconds;
                    globalBestHolderUUID = player.getUniqueId();
                    globalBestHolderNickname = winnerNickname;
                } else {
                    newGlobalRecord = false;
                    oldHolderNickname = null;
                    oldGlobalBestTime = 0;
                }
            }

            if (newGlobalRecord && Objects.nonNull(oldHolderNickname) && !oldHolderNickname.isEmpty()) {
                String oldTimeStr = String.format("%.2f", oldGlobalBestTime);
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendMessage(ChatUtils.chatMessage(
                            Lang.getFor(p, "unscramble.record", "player", winnerNickname, "holder", oldHolderNickname, "time", oldTimeStr)));
                }
                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishLangBroadcast("unscramble.record", "player", winnerNickname, "holder", oldHolderNickname, "time",
                            oldTimeStr);
                }
            }

            String rewardText = formatMoney(reward);
            if (localStreakCount > 1) {
                player.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(player, "unscramble.reward_streak", "reward", rewardText, "count", localStreakCount)));
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "unscramble.reward", "reward", rewardText)));
            }

            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishChatGameWin(winnerNickname, answer, player.getUniqueId(),
                        elapsedSeconds, newGlobalRecord, winnerNickname, player.getUniqueId(), elapsedSeconds, localStreakCount);
            }

            // Only the server that originated the game schedules the next one
            if (isOrigin) {
                scheduleNextGame(AranarthCore.getInstance());
            }
        });
        return true;
    }

    private static String formatMoney(double amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMaximumFractionDigits(0);
        return "$" + nf.format(Math.round(amount));
    }

    /**
     * Called by NetworkManager when a non-origin server's player has claimed the active game.
     */
    public static void processRemoteClaim(Plugin plugin, UUID winnerUUID, String winnerNickname, double elapsedSeconds) {
        String answer;
        String origin;
        int localStreakCount;
        synchronized (gameLock) {
            if (Objects.isNull(currentAnswer)) {
                return; // Already ended
            }
            boolean isOriginServer = !NetworkManager.isActive()
                    || NetworkManager.getInstance().getThisServer().equals(currentGameOrigin);
            if (!isOriginServer) {
                return; // Only the origin resolves claims
            }
            answer = currentAnswer;
            origin = currentGameOrigin;
            currentAnswer = null;
            currentScrambled = null;
            currentGameOrigin = null;
            gameStartTime = 0;
            if (Objects.nonNull(timeoutTask)) {
                timeoutTask.cancel();
                timeoutTask = null;
            }
            if (winnerUUID.equals(streakWinnerUUID)) {
                streakCount++;
            } else {
                streakWinnerUUID = winnerUUID;
                streakCount = 1;
            }
            localStreakCount = streakCount;
        }

        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            String timeStr = String.format("%.2f", elapsedSeconds);
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, "unscramble.win", "player", winnerNickname, "word", toTitleCase(answer), "time", timeStr)));
                int cgVol = AranarthUtils.getPlayer(p.getUniqueId()).getChatGameSoundVolume();
                if (cgVol > 0) {
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, cgVol / 100f, 1f);
                }
            }

            if (localStreakCount >= 3) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, "unscramble.streak", "player", winnerNickname, "count", localStreakCount)));
                }
            }

            boolean newGlobalRecord;
            String oldHolderNickname;
            double oldGlobalBestTime;
            synchronized (globalRecordLock) {
                if (globalBestTime == 0 || elapsedSeconds < globalBestTime) {
                    newGlobalRecord = true;
                    oldHolderNickname = globalBestHolderNickname;
                    oldGlobalBestTime = globalBestTime;
                    globalBestTime = elapsedSeconds;
                    globalBestHolderUUID = winnerUUID;
                    globalBestHolderNickname = winnerNickname;
                } else {
                    newGlobalRecord = false;
                    oldHolderNickname = null;
                    oldGlobalBestTime = 0;
                }
            }

            if (newGlobalRecord && Objects.nonNull(oldHolderNickname) && !oldHolderNickname.isEmpty()) {
                String oldTimeStr = String.format("%.2f", oldGlobalBestTime);
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendMessage(ChatUtils.chatMessage(
                            Lang.getFor(p, "unscramble.record", "player", winnerNickname, "holder", oldHolderNickname, "time", oldTimeStr)));
                }
                NetworkManager.getInstance().publishLangBroadcast("unscramble.record", "player", winnerNickname, "holder", oldHolderNickname, "time",
                        oldTimeStr);
            }

            NetworkManager.getInstance().publishChatGameWin(winnerNickname, answer, winnerUUID,
                    elapsedSeconds, newGlobalRecord, winnerNickname, winnerUUID, elapsedSeconds, localStreakCount);

            boolean isOrigin = !NetworkManager.isActive()
                    || NetworkManager.getInstance().getThisServer().equals(origin);
            if (isOrigin) {
                scheduleNextGame(plugin);
            }
        });
    }

    /**
     * Called by NetworkManager when another server has started a chat game.
     */
    public static void applyNetworkGameStart(String scrambled, String answer, String originServer) {
        synchronized (gameLock) {
            currentAnswer = answer;
            currentScrambled = scrambled;
            currentGameOrigin = originServer;
            gameStartTime = System.currentTimeMillis();
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, "unscramble.start", "word", scrambled)));
            AranarthUtils.playPingSound(p);
        }
    }

    /**
     * Called by NetworkManager when a player on another server has won the chat game.
     */
    public static void applyNetworkGameWin(Plugin plugin, String winnerNickname, String answer, UUID winnerUUID,
            double elapsedSeconds, boolean newGlobalRecord, String newHolderNickname, UUID newHolderUUID, double newGlobalBestTime,
            int originStreakCount) {
        boolean wasOrigin;
        int networkStreakCount;
        synchronized (gameLock) {
            wasOrigin = NetworkManager.isActive()
                    && NetworkManager.getInstance().getThisServer().equals(currentGameOrigin);
            currentAnswer = null;
            currentScrambled = null;
            currentGameOrigin = null;
            if (Objects.nonNull(timeoutTask)) {
                timeoutTask.cancel();
                timeoutTask = null;
            }
            if (originStreakCount > 0) {
                streakWinnerUUID = winnerUUID;
                streakCount = originStreakCount;
            } else if (winnerUUID.equals(streakWinnerUUID)) {
                // Fallback for messages from an origin running an older version
                streakCount++;
            } else {
                streakWinnerUUID = winnerUUID;
                streakCount = 1;
            }
            networkStreakCount = streakCount;
        }
        if (newGlobalRecord && Objects.nonNull(newHolderUUID)) {
            updateGlobalBestCache(newHolderUUID, newHolderNickname, newGlobalBestTime);
        }
        // The winner answered on this server, so their quest progress is counted here
        Player localWinner = Bukkit.getPlayer(winnerUUID);
        if (Objects.nonNull(localWinner)) {
            Bukkit.getScheduler().runTask(plugin, () -> QuestUtils.progress(localWinner, QuestTrigger.CHAT_GAME, "WIN", 1));
        }
        String timeStr = String.format("%.2f", elapsedSeconds);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, "unscramble.win", "player", winnerNickname, "word", toTitleCase(answer), "time", timeStr)));
            int cgVol = AranarthUtils.getPlayer(p.getUniqueId()).getChatGameSoundVolume();
            if (cgVol > 0) {
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, cgVol / 100f, 1f);
            }
        }
        if (networkStreakCount >= 3) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, "unscramble.streak", "player", winnerNickname, "count", networkStreakCount)));
            }
        }

        // Award the player if they are on this server
        int streakForReward = networkStreakCount;
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            Player winner = Bukkit.getPlayer(winnerUUID);
            if (Objects.isNull(winner)) {
                return;
            }
            AranarthPlayer ap = AranarthUtils.getPlayer(winner.getUniqueId());
            int rank = Math.min(ap.getRank(), RANK_REWARDS.length - 1);
            double baseReward = RANK_REWARDS[rank];
            double multiplier = Math.min(1.0 + 0.1 * (streakForReward - 1), 2.0);
            double reward = baseReward * multiplier;

            ap.setBalance(ap.getBalance() + reward);
            PersistenceUtils.saveAranarthPlayerImmediately(winner.getUniqueId());
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishBalanceAdjust(winner.getUniqueId(), reward);
            }
            AranarthUtils.addChatGameGuess(winner.getUniqueId());
            AranarthUtils.addChatGameEarnings(winner.getUniqueId(), reward);

            if (DatabaseManager.isActive()) {
                Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                        DatabaseManager.getInstance().incrementChatGameGuessCount(winner.getUniqueId(), reward));
            }

            double personalBest = AranarthUtils.getChatGameBestTime(winner.getUniqueId());
            if (personalBest == 0 || elapsedSeconds < personalBest) {
                AranarthUtils.setChatGameBestTime(winner.getUniqueId(), elapsedSeconds);
                if (DatabaseManager.isActive()) {
                    Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                            DatabaseManager.getInstance().updatePersonalBestTime(winner.getUniqueId(), elapsedSeconds));
                }
            }

            int currentHighestStreak = AranarthUtils.getChatGameHighestStreak(winner.getUniqueId());
            if (streakForReward > currentHighestStreak) {
                AranarthUtils.setChatGameHighestStreak(winner.getUniqueId(), streakForReward);
                if (DatabaseManager.isActive()) {
                    Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                            DatabaseManager.getInstance().updateHighestStreak(winner.getUniqueId(), streakForReward));
                }
            }

            String rewardText = formatMoney(reward);
            if (streakForReward > 1) {
                winner.sendMessage(ChatUtils.chatMessage(Lang.getFor(winner, "unscramble.reward_streak", "reward", rewardText, "count", streakForReward)));
            } else {
                winner.sendMessage(ChatUtils.chatMessage(Lang.getFor(winner, "unscramble.reward", "reward", rewardText)));
            }
        });

        if (wasOrigin) {
            scheduleNextGame(plugin);
        }
    }

    /**
     * Called by NetworkManager when the game on another server expired with no winner.
     */
    public static void applyNetworkGameExpire(Plugin plugin, String answer) {
        boolean wasOrigin;
        synchronized (gameLock) {
            // Always break the streak, even if this server already cleared the game (e.g. a local
            // guess that the origin rejected because it had already timed out)
            streakWinnerUUID = null;
            streakCount = 0;
            if (!answer.equals(currentAnswer)) {
                return; // Already handled locally
            }
            wasOrigin = NetworkManager.isActive()
                    && NetworkManager.getInstance().getThisServer().equals(currentGameOrigin);
            currentAnswer = null;
            currentScrambled = null;
            currentGameOrigin = null;
            if (Objects.nonNull(timeoutTask)) {
                timeoutTask.cancel();
                timeoutTask = null;
            }
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, "unscramble.nobody_guessed", "word", toTitleCase(answer))));
            int cgVol = AranarthUtils.getPlayer(p.getUniqueId()).getChatGameSoundVolume();
            if (cgVol > 0) {
                float cgVf = cgVol / 100f;
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, cgVf, 1.0f);
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, cgVf, 0.1f);
            }
        }
        if (wasOrigin) {
            scheduleNextGame(plugin);
        }
    }

    /**
     * @return true if a word-scramble game is currently active.
     */
    public static boolean isGameActive() {
        return Objects.nonNull(currentAnswer);
    }

    /**
     * @return the currently scrambled word, or null if no game is active.
     */
    public static String getCurrentScrambled() {
        return currentScrambled;
    }

    private static String toTitleCase(String word) {
        if (Objects.isNull(word) || word.isEmpty()) {
            return word;
        }
        String[] parts = word.split(" ");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            String part = parts[i];
            if (!part.isEmpty()) {
                sb.append(Character.toUpperCase(part.charAt(0)));
                if (part.length() > 1) {
                    sb.append(part.substring(1));
                }
            }
        }
        return sb.toString();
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
        String joined = word.replaceAll("\\s+", "");
        if (result.toString().replaceAll("\\s+", "").equalsIgnoreCase(joined) && joined.length() > 1) {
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
