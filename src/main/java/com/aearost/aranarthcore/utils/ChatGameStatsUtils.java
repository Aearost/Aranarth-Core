package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.ChatGameStat;
import org.bukkit.Bukkit;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stores each player's wins, earnings and fastest time in every chat game, and builds the leaderboard that
 * {@code /topguesses} shows. The overall totals and longest streak stay in the older chat game guesses data.
 */
public class ChatGameStatsUtils {

    private static final String FILE_NAME = "chat_game_stats.txt";

    /** Player UUID - their record in each game. The inner maps are replaced, never changed, so they can be read async. */
    private static final Map<UUID, Map<ChatGameType, ChatGameStat>> gameStats = new ConcurrentHashMap<>();

    private ChatGameStatsUtils() {
    }

    /**
     * Adds a win to the player's record in the game, in memory and in the database.
     *
     * @param uuid The UUID of the winner.
     * @param type The game.
     * @param earned The money earned from the win.
     * @param seconds How long the win took, in seconds.
     */
    public static void recordWin(UUID uuid, ChatGameType type, double earned, double seconds) {
        gameStats.compute(uuid, (key, old) -> {
            Map<ChatGameType, ChatGameStat> updated = Objects.isNull(old) ? new EnumMap<>(ChatGameType.class) : new EnumMap<>(old);
            updated.put(type, updated.getOrDefault(type, ChatGameStat.EMPTY).withWin(earned, seconds));
            return updated;
        });
        if (DatabaseManager.isActive()) {
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                    DatabaseManager.getInstance().recordChatGameWin(uuid, type, earned, seconds));
        }
    }

    /**
     * Loads every player's game records from the database, falling back to the file if the database has none.
     */
    public static void loadFromDatabase() {
        Map<UUID, Map<ChatGameType, ChatGameStat>> loaded = DatabaseManager.getInstance().loadAllChatGameStats();
        if (loaded.isEmpty()) {
            loadFromFile();
            return;
        }
        gameStats.clear();
        gameStats.putAll(loaded);
    }

    /**
     * Loads every player's game records from {@code chat_game_stats.txt}, where each line is
     * {@code uuid|GAME|wins|earnings|bestTime}.
     */
    public static void loadFromFile() {
        File file = new File(AranarthCore.getInstance().getDataFolder(), FILE_NAME);
        if (!file.exists()) {
            return;
        }

        try {
            for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] fields = line.split("\\|");
                if (fields.length < 5) {
                    continue;
                }
                ChatGameType type = ChatGameType.fromName(fields[1]);
                if (Objects.isNull(type)) {
                    continue;
                }
                ChatGameStat stat = new ChatGameStat(Integer.parseInt(fields[2]), Double.parseDouble(fields[3]), Double.parseDouble(fields[4]));
                gameStats.computeIfAbsent(UUID.fromString(fields[0]), uuid -> new EnumMap<>(ChatGameType.class)).put(type, stat);
            }
        } catch (IOException | IllegalArgumentException e) {
            AranarthCore.getInstance().getLogger().warning("Failed to load " + FILE_NAME + ": " + e.getMessage());
        }
    }

    /**
     * Saves every player's game records to {@code chat_game_stats.txt}.
     */
    public static void saveToFile() {
        File file = new File(AranarthCore.getInstance().getDataFolder(), FILE_NAME);
        try (FileWriter writer = new AtomicFileWriter(file)) {
            writer.write("#uuid|game|wins|earnings|bestTime\n");
            for (Map.Entry<UUID, Map<ChatGameType, ChatGameStat>> entry : gameStats.entrySet()) {
                for (Map.Entry<ChatGameType, ChatGameStat> game : entry.getValue().entrySet()) {
                    ChatGameStat stat = game.getValue();
                    writer.write(entry.getKey() + "|" + game.getKey().name() + "|" + stat.wins() + "|" + stat.earnings() + "|" + stat.bestTime() + "\n");
                }
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Failed to save " + FILE_NAME + ": " + e.getMessage());
        }
    }

    /**
     * Builds the leaderboard from the database, which holds the wins from every server, or from this server's memory
     * when there is no database. Blocks on the database, so call it async.
     *
     * @return The leaderboard.
     */
    public static Leaderboard loadLeaderboard() {
        if (DatabaseManager.isActive()) {
            DatabaseManager database = DatabaseManager.getInstance();
            return new Leaderboard(database.loadAllChatGameGuesses(), database.loadAllChatGameStats());
        }

        Map<UUID, DatabaseManager.ChatGameEntry> totals = new HashMap<>();
        for (Map.Entry<UUID, Integer> entry : new HashMap<>(AranarthUtils.getChatGameGuesses()).entrySet()) {
            UUID uuid = entry.getKey();
            totals.put(uuid, new DatabaseManager.ChatGameEntry(entry.getValue(), AranarthUtils.getChatGameEarnings().getOrDefault(uuid, 0.0), "", "",
                    AranarthUtils.getChatGameBestTime(uuid), AranarthUtils.getChatGameHighestStreak(uuid)));
        }
        return new Leaderboard(totals, new HashMap<>(gameStats));
    }

    /**
     * Represents a snapshot of every player's chat game records.
     *
     * @param totals Player UUID - their overall totals, longest streak and fastest Unscramble time from before the
     *         per-game records existed.
     * @param perGame Player UUID - their record in each game.
     */
    public record Leaderboard(Map<UUID, DatabaseManager.ChatGameEntry> totals, Map<UUID, Map<ChatGameType, ChatGameStat>> perGame) {

        /**
         * Provides a player's overall totals.
         *
         * @param uuid The UUID of the player.
         * @return The totals, or null if the player has never won.
         */
        public DatabaseManager.ChatGameEntry getTotals(UUID uuid) {
            return totals.get(uuid);
        }

        /**
         * Provides a player's record in one game. Unscramble's fastest time also counts the fastest time recorded
         * before the per-game records existed.
         *
         * @param uuid The UUID of the player.
         * @param type The game.
         * @return The record, empty if the player has never won the game.
         */
        public ChatGameStat getStat(UUID uuid, ChatGameType type) {
            ChatGameStat stat = perGame.getOrDefault(uuid, Map.of()).getOrDefault(type, ChatGameStat.EMPTY);
            DatabaseManager.ChatGameEntry entry = totals.get(uuid);
            if (type != ChatGameType.UNSCRAMBLE || Objects.isNull(entry)) {
                return stat;
            }
            return new ChatGameStat(stat.wins(), stat.earnings(), ChatGameStat.fasterOf(stat.bestTime(), entry.bestTime()));
        }

        /**
         * Provides the players who have won, most wins first.
         *
         * @param type The game to sort by, or null to sort by the overall totals.
         * @return The UUIDs of the players.
         */
        public List<UUID> getSortedPlayers(ChatGameType type) {
            if (Objects.isNull(type)) {
                return totals.entrySet().stream()
                        .filter(entry -> entry.getValue().guessCount() > 0)
                        .sorted(Comparator.comparingInt((Map.Entry<UUID, DatabaseManager.ChatGameEntry> entry) -> entry.getValue().guessCount()).reversed())
                        .map(Map.Entry::getKey)
                        .toList();
            }
            return perGame.keySet().stream()
                    .filter(uuid -> getStat(uuid, type).wins() > 0)
                    .sorted(Comparator.comparingInt((UUID uuid) -> getStat(uuid, type).wins()).reversed())
                    .toList();
        }

        /**
         * Provides how many rounds have been won across the network.
         *
         * @param type The game, or null for every game.
         * @return The number of rounds won.
         */
        public int getRoundsWon(ChatGameType type) {
            if (Objects.isNull(type)) {
                return totals.values().stream().mapToInt(DatabaseManager.ChatGameEntry::guessCount).sum();
            }
            return perGame.keySet().stream().mapToInt(uuid -> getStat(uuid, type).wins()).sum();
        }

        /**
         * Provides how much money chat games have paid out across the network.
         *
         * @param type The game, or null for every game.
         * @return The amount paid out.
         */
        public double getPaidOut(ChatGameType type) {
            if (Objects.isNull(type)) {
                return totals.values().stream().mapToDouble(DatabaseManager.ChatGameEntry::totalEarnings).sum();
            }
            return perGame.keySet().stream().mapToDouble(uuid -> getStat(uuid, type).earnings()).sum();
        }

        /**
         * Provides the player with the fastest win in a game.
         *
         * @param type The game.
         * @return The UUID of the record holder, or null if nobody has a time.
         */
        public UUID getRecordHolder(ChatGameType type) {
            // Unscramble times from before the per-game records exist only in the totals
            Set<UUID> players = new HashSet<>(perGame.keySet());
            if (type == ChatGameType.UNSCRAMBLE) {
                players.addAll(totals.keySet());
            }

            UUID holder = null;
            double best = 0;
            for (UUID uuid : players) {
                double time = getStat(uuid, type).bestTime();
                if (time > 0 && (best == 0 || time < best)) {
                    best = time;
                    holder = uuid;
                }
            }
            return holder;
        }

        /**
         * Provides the name to show for a player: their nickname on this or another server, then the nickname or
         * username stored with their records, then their UUID.
         *
         * @param uuid The UUID of the player.
         * @return The name, without color codes from stored nicknames.
         */
        public String getDisplayName(UUID uuid) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
            if (Objects.nonNull(aranarthPlayer)) {
                return aranarthPlayer.getNickname();
            }
            NetworkPlayer remotePlayer = NetworkManager.isActive() ? NetworkManager.getInstance().getRemotePlayer(uuid) : null;
            if (Objects.nonNull(remotePlayer) && !remotePlayer.getNickname().isEmpty()) {
                return remotePlayer.getNickname();
            }
            DatabaseManager.ChatGameEntry entry = totals.get(uuid);
            if (Objects.nonNull(entry) && !entry.nickname().isEmpty()) {
                return ChatUtils.stripColorFormatting(entry.nickname());
            }
            if (Objects.nonNull(entry) && !entry.username().isEmpty()) {
                return entry.username();
            }
            String name = Bukkit.getOfflinePlayer(uuid).getName();
            return Objects.nonNull(name) ? name : uuid.toString();
        }
    }
}
