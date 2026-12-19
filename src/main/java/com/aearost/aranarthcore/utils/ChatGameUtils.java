package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.enums.QuestTrigger;
import com.aearost.aranarthcore.enums.SimonSaysTask;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.ChatGameRound;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Runs the chat games: picks which game each round plays, keeps the round in sync across the network, and handles
 * winning, streaks, rewards and records for every game. Each game creates its rounds and checks its answers in its
 * own Utils ({@link UnscrambleUtils}, {@link MissingLettersUtils}, {@link QuickMathUtils}, {@link TriviaUtils} and
 * {@link SimonSaysUtils}). Survival schedules the rounds; SMP only joins them.
 */
public class ChatGameUtils {

    /** Each value is proportional to the cost to reach the next rank from that tier. */
    private static final double[] RANK_REWARDS = {50, 100, 200, 400, 700, 1000, 1500, 2000, 2500};

    private static final Random random = new Random();
    private static final Object gameLock = new Object();
    private static final Object globalRecordLock = new Object();
    private static volatile ChatGameType currentType = null;
    /** The answer of the active round, which also identifies the round, or null when no round is active. */
    private static volatile String currentAnswer = null;
    private static volatile String currentGameOrigin = null;
    private static volatile ChatGameType lastType = null;
    /** The player on the current streak of consecutive wins. Guarded by {@code gameLock}, like {@code streakCount}. */
    private static UUID streakWinnerUUID = null;
    private static int streakCount = 0;
    /** Ends the active round with no winner (cancelled on a win). */
    private static volatile BukkitTask timeoutTask = null;
    /** Guarded by {@code gameLock}, since NetworkManager reschedules from its own thread. */
    private static BukkitTask nextGameTask = null;
    /** When the current round started in milliseconds, for the answer speed. */
    private static volatile long gameStartTime = 0;
    /** The all-time fastest Unscramble answer. */
    private static volatile UUID globalBestHolderUUID = null;
    private static volatile String globalBestHolderNickname = "";
    private static volatile double globalBestTime = 0;

    private ChatGameUtils() {
    }

    /**
     * Loads every game's pool and, on Survival, schedules the first round.
     */
    public static void initialize() {
        UnscrambleUtils.loadWords();
        TriviaUtils.loadQuestions();
        scheduleNextGame();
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
     *
     * @param holderUUID The UUID of the new record holder.
     * @param holderNickname The nickname of the new record holder.
     * @param time The new record time in seconds.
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
     * Reads the entries of a text file bundled in the plugin jar, skipping blank lines and {@code #} comments.
     *
     * @param resourceName The name of the bundled file.
     * @return The trimmed entries, or null if the jar has no such file.
     * @throws IOException If the file cannot be read.
     */
    static List<String> readBundledLines(String resourceName) throws IOException {
        try (InputStream in = AranarthCore.getInstance().getResource(resourceName)) {
            if (Objects.isNull(in)) {
                return null;
            }
            List<String> bundled = new ArrayList<>();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while (Objects.nonNull((line = reader.readLine()))) {
                    line = line.trim();
                    if (!line.isEmpty() && !line.startsWith("#")) {
                        bundled.add(line);
                    }
                }
            }
            return bundled;
        }
    }

    /**
     * Appends the bundled entries that are neither in the last snapshot of the bundled file nor in the data folder
     * copy, so entries an admin removed are not added back, then saves the new snapshot.
     *
     * @param dataFile The data folder copy of the file.
     * @param snapshotName The name of the snapshot file in the data folder.
     * @param bundled The entries of the bundled file.
     * @return How many entries were appended.
     * @throws IOException If a file cannot be read or written.
     */
    static int appendNewBundledLines(File dataFile, String snapshotName, List<String> bundled) throws IOException {
        File snapshotFile = new File(AranarthCore.getInstance().getDataFolder(), snapshotName);
        // Without a snapshot, compare against the live file instead
        Set<String> known = new HashSet<>();
        for (String line : Files.readAllLines((snapshotFile.exists() ? snapshotFile : dataFile).toPath())) {
            known.add(line.trim().toLowerCase());
        }
        Set<String> live = new HashSet<>();
        for (String line : Files.readAllLines(dataFile.toPath())) {
            live.add(line.trim().toLowerCase());
        }

        List<String> added = new ArrayList<>();
        for (String entry : bundled) {
            String key = entry.toLowerCase();
            if (!known.contains(key) && !live.contains(key)) {
                added.add(entry);
            }
        }
        if (!added.isEmpty()) {
            appendLines(dataFile, added);
        }
        Files.write(snapshotFile.toPath(), bundled);
        return added.size();
    }

    /**
     * Appends lines to the end of a file, starting a new line first if the file does not end with one.
     *
     * @param file The file.
     * @param lines The lines to append.
     * @throws IOException If the file cannot be read or written.
     */
    static void appendLines(File file, List<String> lines) throws IOException {
        byte[] bytes = Files.readAllBytes(file.toPath());
        boolean needsNewline = bytes.length > 0 && bytes[bytes.length - 1] != '\n';
        try (PrintWriter writer = new PrintWriter(new FileWriter(file, StandardCharsets.UTF_8, true))) {
            if (needsNewline) {
                writer.println();
            }
            for (String line : lines) {
                writer.println(line);
            }
        }
    }

    /**
     * Reads the entries of a data folder file, skipping blank lines and {@code #} comments.
     *
     * @param file The file.
     * @return The trimmed entries, empty if the file cannot be read.
     */
    static List<String> readDataLines(File file) {
        List<String> entries = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) {
                    entries.add(line);
                }
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Failed to load " + file.getName() + ": " + e.getMessage());
        }
        return entries;
    }

    /**
     * Takes the next entry from a shuffled bag, refilling the bag from the pool once it is empty, so no entry repeats
     * until every entry has been used.
     *
     * @param pool Every entry.
     * @param bag The entries not used yet.
     * @param random The random used to shuffle the bag.
     * @return The entry, or null if the pool is empty.
     */
    static String nextFromBag(List<String> pool, List<String> bag, Random random) {
        if (bag.isEmpty()) {
            if (pool.isEmpty()) {
                return null;
            }
            bag.addAll(pool);
            Collections.shuffle(bag, random);
        }
        return bag.remove(bag.size() - 1);
    }

    /**
     * Schedules the next round to start after a random delay of 8-12 minutes, replacing any round already scheduled.
     * Only Survival schedules rounds.
     */
    public static void scheduleNextGame() {
        if (AranarthCore.isSmpServer()) {
            return;
        }

        // 8-12 minutes
        int delay = 9600 + random.nextInt(4800);
        synchronized (gameLock) {
            // Cancelling a task that already ran does nothing, so the field never needs clearing
            if (Objects.nonNull(nextGameTask)) {
                nextGameTask.cancel();
            }
            nextGameTask = Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
                if (!startGame(null, null)) {
                    scheduleNextGame();
                }
            }, delay);
        }
    }

    /**
     * Starts a round on this server and sends it to the other servers.
     *
     * @param requestedType The game to play, or null for a random one.
     * @param requestedTask The Simon Says task, or null for a random one. Ignored by the other games.
     * @return True if a round was started, false if one is already active or the game has nothing to ask.
     */
    public static boolean startGame(ChatGameType requestedType, SimonSaysTask requestedTask) {
        ChatGameRound round;
        synchronized (gameLock) {
            if (Objects.nonNull(currentAnswer)) {
                return false;
            }

            ChatGameType type = Objects.nonNull(requestedType) ? requestedType : pickType();
            if (Objects.isNull(type)) {
                return false;
            }
            round = switch (type) {
                case UNSCRAMBLE -> UnscrambleUtils.createRound();
                case MISSING_LETTERS -> MissingLettersUtils.createRound();
                case QUICK_MATH -> QuickMathUtils.createRound();
                case TRIVIA -> TriviaUtils.createRound();
                case SIMON_SAYS -> SimonSaysUtils.createRound(requestedTask);
            };
            if (Objects.isNull(round)) {
                return false;
            }

            String origin = NetworkManager.isActive() ? NetworkManager.getInstance().getThisServer() : "local";
            beginRound(round, origin);
            // A STOP round ends itself through SimonSaysUtils instead of timing out
            if (!SimonSaysUtils.isFreezeRound(round)) {
                String answer = round.answer();
                // Schedule the timeout inside the lock so a winner can never miss it
                timeoutTask = Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> handleTimeout(answer), type.getTimeoutTicks());
            }
        }

        announceStart(round);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishChatGameStart(round.type(), round.prompt(), round.answer());
        }
        return true;
    }

    /**
     * Picks a random game that has something to ask, avoiding the game of the previous round.
     *
     * @return The game, or null if none of the games can run.
     */
    private static ChatGameType pickType() {
        List<ChatGameType> options = new ArrayList<>();
        for (ChatGameType type : ChatGameType.values()) {
            boolean hasContent = switch (type) {
                case UNSCRAMBLE, MISSING_LETTERS -> UnscrambleUtils.hasWords();
                case TRIVIA -> TriviaUtils.hasQuestions();
                case QUICK_MATH, SIMON_SAYS -> true;
            };
            if (hasContent && type != lastType) {
                options.add(type);
            }
        }
        if (options.isEmpty()) {
            return null;
        }
        return options.get(random.nextInt(options.size()));
    }

    /**
     * Sets the given round as the active one. Must be called while holding {@code gameLock}.
     *
     * @param round The round.
     * @param origin The server that started the round.
     */
    private static void beginRound(ChatGameRound round, String origin) {
        currentType = round.type();
        currentAnswer = round.answer();
        currentGameOrigin = origin;
        lastType = round.type();
        gameStartTime = System.currentTimeMillis();
        SimonSaysUtils.beginRound(round);
    }

    /**
     * Clears the active round and cancels its timers. Must be called while holding {@code gameLock}.
     */
    private static void clearRound() {
        currentType = null;
        currentAnswer = null;
        currentGameOrigin = null;
        gameStartTime = 0;
        if (Objects.nonNull(timeoutTask)) {
            timeoutTask.cancel();
            timeoutTask = null;
        }
        SimonSaysUtils.reset();
    }

    /**
     * Determines whether the given server started the active round.
     *
     * @param origin The server that started the round.
     * @return True if this server started it.
     */
    private static boolean isThisServer(String origin) {
        return !NetworkManager.isActive() || NetworkManager.getInstance().getThisServer().equals(origin);
    }

    /**
     * Ends the round with no winner once its time runs out.
     *
     * @param expectedAnswer The answer of the round that timed out.
     */
    private static void handleTimeout(String expectedAnswer) {
        ChatGameType type;
        synchronized (gameLock) {
            if (!expectedAnswer.equals(currentAnswer)) {
                // The round was already won or ended
                return;
            }
            type = currentType;
            timeoutTask = null;
            clearRound();
            streakWinnerUUID = null;
            streakCount = 0;
        }

        announceNobody(type, expectedAnswer);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishChatGameExpire(type, expectedAnswer);
        }
        scheduleNextGame();
    }

    /**
     * Ends a Simon Says STOP round on this server, which every server does on its own timer, and schedules the next
     * round if this server started it.
     *
     * @param expectedAnswer The answer of the STOP round.
     * @return True if the round was still active and has now ended.
     */
    static boolean finishFreezeRound(String expectedAnswer) {
        boolean wasOrigin;
        synchronized (gameLock) {
            if (!expectedAnswer.equals(currentAnswer)) {
                return false;
            }
            wasOrigin = isThisServer(currentGameOrigin);
            clearRound();
        }

        if (wasOrigin) {
            scheduleNextGame();
        }
        return true;
    }

    /**
     * Checks whether the given message is the correct answer to the active round.
     *
     * @param player The player who sent the message.
     * @param message The message.
     * @return True if the player answered correctly, so the chat message should be cancelled.
     */
    public static boolean tryAnswer(Player player, String message) {
        ChatGameType type = currentType;
        String answer = currentAnswer;
        if (Objects.isNull(type) || Objects.isNull(answer)) {
            return false;
        }

        boolean isCorrect = switch (type) {
            case UNSCRAMBLE -> UnscrambleUtils.isCorrectAnswer(answer, message);
            case MISSING_LETTERS -> MissingLettersUtils.isCorrectAnswer(answer, message);
            case QUICK_MATH -> QuickMathUtils.isCorrectAnswer(answer, message);
            case TRIVIA -> TriviaUtils.isCorrectAnswer(answer, message);
            // Simon Says is won by actions, not chat
            case SIMON_SAYS -> false;
        };
        return isCorrect && claimWin(player, answer);
    }

    /**
     * Ends the round in the player's favor. On the server that started the round the win is processed here; on any
     * other server it is claimed from the server that started it.
     *
     * @param player The winner.
     * @param expectedAnswer The answer of the round the player won.
     * @return True if the player won, false if the round had already ended.
     */
    static boolean claimWin(Player player, String expectedAnswer) {
        ChatGameType type;
        int localStreakCount;
        double elapsedSeconds;
        boolean isOrigin;
        synchronized (gameLock) {
            if (!expectedAnswer.equals(currentAnswer)) {
                return false;
            }

            elapsedSeconds = (System.currentTimeMillis() - gameStartTime) / 1000.0;
            type = currentType;
            isOrigin = isThisServer(currentGameOrigin);
            clearRound();

            if (isOrigin) {
                localStreakCount = advanceStreak(player.getUniqueId());
            } else {
                // Unused when claiming
                localStreakCount = 0;
            }
        }

        // The server that started the round processes the win. getPlayer is a plain map lookup and publish() runs its
        // own async task, so this can be called from the async chat thread
        if (!isOrigin) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            NetworkManager.getInstance().publishChatGameClaim(player.getUniqueId(), aranarthPlayer.getNickname(), elapsedSeconds);
            return true;
        }

        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            String winnerNickname = AranarthUtils.getPlayer(player.getUniqueId()).getNickname();
            announceWin(type, winnerNickname, expectedAnswer, elapsedSeconds, localStreakCount);
            rewardWinner(player, type, elapsedSeconds, localStreakCount);
            boolean newGlobalRecord = updateGlobalRecord(type, player.getUniqueId(), winnerNickname, elapsedSeconds);
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishChatGameWin(type, winnerNickname, expectedAnswer, player.getUniqueId(),
                        elapsedSeconds, newGlobalRecord, winnerNickname, player.getUniqueId(), elapsedSeconds, localStreakCount);
            }
            scheduleNextGame();
        });
        return true;
    }

    /**
     * Adds a win to the streak of consecutive wins, starting a new streak if someone else won the last round. Wins in
     * every game count towards the same streak. Must be called while holding {@code gameLock}.
     *
     * @param winnerUUID The UUID of the winner.
     * @return The winner's streak count.
     */
    private static int advanceStreak(UUID winnerUUID) {
        if (winnerUUID.equals(streakWinnerUUID)) {
            streakCount++;
        } else {
            streakWinnerUUID = winnerUUID;
            streakCount = 1;
        }
        return streakCount;
    }

    /**
     * Processes a win claimed by a player on another server. Called by NetworkManager on the server that started the
     * round.
     *
     * @param winnerUUID The UUID of the winner.
     * @param winnerNickname The nickname of the winner.
     * @param elapsedSeconds How long the winner took, in seconds.
     */
    public static void processRemoteClaim(UUID winnerUUID, String winnerNickname, double elapsedSeconds) {
        ChatGameType type;
        String answer;
        int localStreakCount;
        synchronized (gameLock) {
            if (Objects.isNull(currentAnswer)) {
                // Already ended
                return;
            }
            if (!isThisServer(currentGameOrigin)) {
                // Only the server that started the round resolves claims
                return;
            }
            type = currentType;
            answer = currentAnswer;
            clearRound();
            localStreakCount = advanceStreak(winnerUUID);
        }

        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            announceWin(type, winnerNickname, answer, elapsedSeconds, localStreakCount);
            boolean newGlobalRecord = updateGlobalRecord(type, winnerUUID, winnerNickname, elapsedSeconds);
            NetworkManager.getInstance().publishChatGameWin(type, winnerNickname, answer, winnerUUID,
                    elapsedSeconds, newGlobalRecord, winnerNickname, winnerUUID, elapsedSeconds, localStreakCount);
            scheduleNextGame();
        });
    }

    /**
     * Joins a round that another server started. Called by NetworkManager.
     *
     * @param type The game.
     * @param prompt What the round shows players.
     * @param answer The answer of the round.
     * @param originServer The server that started the round.
     */
    public static void applyNetworkGameStart(ChatGameType type, String prompt, String answer, String originServer) {
        ChatGameRound round = new ChatGameRound(type, prompt, answer);
        synchronized (gameLock) {
            beginRound(round, originServer);
        }
        announceStart(round);
    }

    /**
     * Ends the round after a player won it on another server, and rewards the winner if they are on this server.
     * Called by NetworkManager.
     *
     * @param type The game.
     * @param winnerNickname The nickname of the winner.
     * @param answer The answer of the round.
     * @param winnerUUID The UUID of the winner.
     * @param elapsedSeconds How long the winner took, in seconds.
     * @param newGlobalRecord True if the win set a new global record.
     * @param newHolderNickname The nickname of the new record holder.
     * @param newHolderUUID The UUID of the new record holder, or null if there is no new record.
     * @param newGlobalBestTime The new record time in seconds.
     * @param originStreakCount The winner's streak count as the server that started the round counted it, or 0 if it
     *         was not sent.
     */
    public static void applyNetworkGameWin(ChatGameType type, String winnerNickname, String answer, UUID winnerUUID, double elapsedSeconds,
            boolean newGlobalRecord, String newHolderNickname, UUID newHolderUUID, double newGlobalBestTime, int originStreakCount) {
        boolean wasOrigin;
        int networkStreakCount;
        synchronized (gameLock) {
            wasOrigin = NetworkManager.isActive() && NetworkManager.getInstance().getThisServer().equals(currentGameOrigin);
            clearRound();
            if (originStreakCount > 0) {
                streakWinnerUUID = winnerUUID;
                streakCount = originStreakCount;
                networkStreakCount = originStreakCount;
            } else {
                // Fallback for messages from a server running an older version
                networkStreakCount = advanceStreak(winnerUUID);
            }
        }
        if (newGlobalRecord && Objects.nonNull(newHolderUUID)) {
            updateGlobalBestCache(newHolderUUID, newHolderNickname, newGlobalBestTime);
        }

        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            announceWin(type, winnerNickname, answer, elapsedSeconds, networkStreakCount);
            // The winner answered on this server, so they are rewarded here
            Player winner = Bukkit.getPlayer(winnerUUID);
            if (Objects.nonNull(winner)) {
                rewardWinner(winner, type, elapsedSeconds, networkStreakCount);
            }
        });

        if (wasOrigin) {
            scheduleNextGame();
        }
    }

    /**
     * Ends the round after it expired with no winner on another server. Called by NetworkManager.
     *
     * @param type The game.
     * @param answer The answer of the round.
     */
    public static void applyNetworkGameExpire(ChatGameType type, String answer) {
        boolean wasOrigin;
        synchronized (gameLock) {
            // Always break the streak, even if this server already cleared the round (e.g. a local answer that the
            // origin rejected because it had already timed out)
            streakWinnerUUID = null;
            streakCount = 0;
            if (!answer.equals(currentAnswer)) {
                // Already handled locally
                return;
            }
            wasOrigin = NetworkManager.isActive() && NetworkManager.getInstance().getThisServer().equals(currentGameOrigin);
            clearRound();
        }

        announceNobody(type, answer);
        if (wasOrigin) {
            scheduleNextGame();
        }
    }

    /**
     * Shows the start of a round to every player on this server.
     *
     * @param round The round.
     */
    private static void announceStart(ChatGameRound round) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            String message = switch (round.type()) {
                case UNSCRAMBLE -> Lang.getFor(player, "unscramble.start", "word", round.prompt());
                case MISSING_LETTERS -> Lang.getFor(player, "chatgame.missing_start", "word", round.prompt());
                case QUICK_MATH -> Lang.getFor(player, "chatgame.math_start", "problem", round.prompt());
                case TRIVIA -> Lang.getFor(player, "chatgame.trivia_start", "question", round.prompt());
                case SIMON_SAYS -> Lang.getFor(player, "chatgame.simon_start", "task", SimonSaysUtils.getTaskText(player, round.answer()));
            };
            player.sendMessage(ChatUtils.chatMessage(message));
            AranarthUtils.playPingSound(player);
        }
    }

    /**
     * Shows the winner of a round to every player on this server, along with their streak from 3 wins onwards.
     *
     * @param type The game.
     * @param winnerNickname The nickname of the winner.
     * @param answer The answer of the round.
     * @param elapsedSeconds How long the winner took, in seconds.
     * @param streak The winner's streak count.
     */
    private static void announceWin(ChatGameType type, String winnerNickname, String answer, double elapsedSeconds, int streak) {
        String time = String.format("%.2f", elapsedSeconds);
        String shownAnswer = getShownAnswer(type, answer);
        for (Player player : Bukkit.getOnlinePlayers()) {
            String message = switch (type) {
                case UNSCRAMBLE -> Lang.getFor(player, "unscramble.win", "player", winnerNickname, "word", shownAnswer, "time", time);
                case MISSING_LETTERS -> Lang.getFor(player, "chatgame.missing_win", "player", winnerNickname, "word", shownAnswer, "time", time);
                case QUICK_MATH -> Lang.getFor(player, "chatgame.math_win", "player", winnerNickname, "answer", shownAnswer, "time", time);
                case TRIVIA -> Lang.getFor(player, "chatgame.trivia_win", "player", winnerNickname, "answer", shownAnswer, "time", time);
                case SIMON_SAYS -> Lang.getFor(player, "chatgame.simon_win", "player", winnerNickname, "time", time);
            };
            player.sendMessage(ChatUtils.chatMessage(message));
            playWinSound(player);
            if (streak >= 3) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "unscramble.streak", "player", winnerNickname, "count", streak)));
            }
        }
    }

    /**
     * Shows every player on this server that nobody won the round, along with its answer.
     *
     * @param type The game.
     * @param answer The answer of the round.
     */
    private static void announceNobody(ChatGameType type, String answer) {
        ChatGameType shownType = Objects.nonNull(type) ? type : ChatGameType.UNSCRAMBLE;
        String shownAnswer = getShownAnswer(shownType, answer);
        for (Player player : Bukkit.getOnlinePlayers()) {
            String message = switch (shownType) {
                case UNSCRAMBLE -> Lang.getFor(player, "unscramble.nobody_guessed", "word", shownAnswer);
                case MISSING_LETTERS -> Lang.getFor(player, "chatgame.missing_nobody", "word", shownAnswer);
                case QUICK_MATH -> Lang.getFor(player, "chatgame.math_nobody", "answer", shownAnswer);
                case TRIVIA -> Lang.getFor(player, "chatgame.trivia_nobody", "answer", shownAnswer);
                case SIMON_SAYS -> Lang.getFor(player, "chatgame.simon_nobody");
            };
            player.sendMessage(ChatUtils.chatMessage(message));
            playFailSound(player);
        }
    }

    /**
     * Provides the answer as players see it, with each word capitalized.
     *
     * @param type The game.
     * @param answer The answer of the round.
     * @return The answer to show.
     */
    private static String getShownAnswer(ChatGameType type, String answer) {
        return toTitleCase(type == ChatGameType.TRIVIA ? TriviaUtils.getShownAnswer(answer) : answer);
    }

    /**
     * Pays the round's reward to a winner on this server and records their win, personal best and streak.
     *
     * @param winner The winner.
     * @param type The game.
     * @param elapsedSeconds How long the winner took, in seconds.
     * @param streak The winner's streak count.
     */
    private static void rewardWinner(Player winner, ChatGameType type, double elapsedSeconds, int streak) {
        UUID uuid = winner.getUniqueId();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
        double multiplier = Math.min(1.0 + 0.1 * (streak - 1), 2.0);
        double reward = getRankReward(aranarthPlayer) * multiplier;

        payReward(winner, aranarthPlayer, reward);
        AranarthUtils.addChatGameGuess(uuid);
        AranarthUtils.addChatGameEarnings(uuid, reward);
        QuestUtils.progress(winner, QuestTrigger.CHAT_GAME, "WIN", 1);
        // Increment in the DB so /topguesses is always accurate across servers
        if (DatabaseManager.isActive()) {
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                    DatabaseManager.getInstance().incrementChatGameGuessCount(uuid, reward));
        }

        // Answer times are only comparable within Unscramble, so the other games do not set personal bests
        double personalBest = AranarthUtils.getChatGameBestTime(uuid);
        if (type == ChatGameType.UNSCRAMBLE && (personalBest == 0 || elapsedSeconds < personalBest)) {
            AranarthUtils.setChatGameBestTime(uuid, elapsedSeconds);
            if (DatabaseManager.isActive()) {
                Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                        DatabaseManager.getInstance().updatePersonalBestTime(uuid, elapsedSeconds));
            }
        }

        if (streak > AranarthUtils.getChatGameHighestStreak(uuid)) {
            AranarthUtils.setChatGameHighestStreak(uuid, streak);
            if (DatabaseManager.isActive()) {
                Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                        DatabaseManager.getInstance().updateHighestStreak(uuid, streak));
            }
        }

        String rewardText = formatMoney(reward);
        if (streak > 1) {
            winner.sendMessage(ChatUtils.chatMessage(Lang.getFor(winner, "unscramble.reward_streak", "reward", rewardText, "count", streak)));
        } else {
            winner.sendMessage(ChatUtils.chatMessage(Lang.getFor(winner, "unscramble.reward", "reward", rewardText)));
        }
    }

    /**
     * Provides the base chat game reward for the player's rank, before any streak bonus.
     *
     * @param aranarthPlayer The player.
     * @return The reward.
     */
    static double getRankReward(AranarthPlayer aranarthPlayer) {
        int rank = Math.min(aranarthPlayer.getRank(), RANK_REWARDS.length - 1);
        return RANK_REWARDS[rank];
    }

    /**
     * Adds money to a player's balance, saves it and syncs it to the other servers.
     *
     * @param player The player.
     * @param aranarthPlayer The player's data.
     * @param reward The amount.
     */
    static void payReward(Player player, AranarthPlayer aranarthPlayer, double reward) {
        aranarthPlayer.setBalance(aranarthPlayer.getBalance() + reward);
        PersistenceUtils.saveAranarthPlayerImmediately(player.getUniqueId());
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishBalanceAdjust(player.getUniqueId(), reward);
        }
    }

    /**
     * Checks an Unscramble win against the global record, announcing a beaten record on every server.
     *
     * @param type The game.
     * @param winnerUUID The UUID of the winner.
     * @param winnerNickname The nickname of the winner.
     * @param elapsedSeconds How long the winner took, in seconds.
     * @return True if the win set a new global record.
     */
    private static boolean updateGlobalRecord(ChatGameType type, UUID winnerUUID, String winnerNickname, double elapsedSeconds) {
        if (type != ChatGameType.UNSCRAMBLE) {
            return false;
        }

        String oldHolderNickname;
        double oldGlobalBestTime;
        synchronized (globalRecordLock) {
            if (globalBestTime != 0 && elapsedSeconds >= globalBestTime) {
                return false;
            }
            oldHolderNickname = globalBestHolderNickname;
            oldGlobalBestTime = globalBestTime;
            globalBestTime = elapsedSeconds;
            globalBestHolderUUID = winnerUUID;
            globalBestHolderNickname = winnerNickname;
        }

        if (Objects.nonNull(oldHolderNickname) && !oldHolderNickname.isEmpty()) {
            String oldTime = String.format("%.2f", oldGlobalBestTime);
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(player, "unscramble.record", "player", winnerNickname, "holder", oldHolderNickname, "time", oldTime)));
            }
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishLangBroadcast("unscramble.record", "player", winnerNickname, "holder", oldHolderNickname, "time", oldTime);
            }
        }
        return true;
    }

    /**
     * Plays the chat game win sound at the player's chat game volume.
     *
     * @param player The player.
     */
    static void playWinSound(Player player) {
        int volume = AranarthUtils.getPlayer(player.getUniqueId()).getChatGameSoundVolume();
        if (volume > 0) {
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, volume / 100F, 1F);
        }
    }

    /**
     * Plays the chat game fail sound at the player's chat game volume.
     *
     * @param player The player.
     */
    static void playFailSound(Player player) {
        int volume = AranarthUtils.getPlayer(player.getUniqueId()).getChatGameSoundVolume();
        if (volume > 0) {
            float volumeFraction = volume / 100F;
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, volumeFraction, 1.0F);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, volumeFraction, 0.1F);
        }
    }

    /**
     * Formats an amount of money as whole dollars, such as {@code $1,500}.
     *
     * @param amount The amount.
     * @return The formatted amount.
     */
    static String formatMoney(double amount) {
        NumberFormat numberFormat = NumberFormat.getNumberInstance(Locale.US);
        numberFormat.setMaximumFractionDigits(0);
        return "$" + numberFormat.format(Math.round(amount));
    }

    /**
     * Capitalizes the first letter of each word.
     *
     * @param word The text, which may contain spaces.
     * @return The capitalized text.
     */
    static String toTitleCase(String word) {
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

    /**
     * Determines whether a chat game round is active.
     *
     * @return True if a round is active.
     */
    public static boolean isGameActive() {
        return Objects.nonNull(currentAnswer);
    }

    static ChatGameType getCurrentType() {
        return currentType;
    }

    static String getCurrentAnswer() {
        return currentAnswer;
    }
}
