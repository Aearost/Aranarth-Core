package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Provides the safeguards that stop a failed load from overwriting good data. Nothing may be saved until every core
 * data set has loaded, and a player whose row cannot be read is held so that their stored row is never replaced.
 */
public class DataSafetyUtils {

    /** The number of unreadable rows in one data set that points to a broken format rather than one damaged row. */
    public static final int UNREADABLE_ROW_LIMIT = 3;
    /** The folder within the plugin folder that receives a copy of every row that could not be read. */
    public static final String UNREADABLE_DATA_FOLDER = "unreadable_data";
    // ConcurrentHashMap does not accept null, so this marks a player whose stored row could not be retrieved
    private static final String UNKNOWN_ROW = "";

    private static final List<String> loadFailures = new ArrayList<>();
    private static final Map<String, Integer> unreadableRowCounts = new HashMap<>();
    private static final Map<UUID, String> heldPlayers = new ConcurrentHashMap<>();
    private static volatile boolean isLoading = false;
    private static volatile boolean isSavingAllowed = false;

    /**
     * Starts tracking load failures, and blocks saving until {@link #finishLoading()} succeeds.
     */
    public static synchronized void beginLoading() {
        loadFailures.clear();
        unreadableRowCounts.clear();
        heldPlayers.clear();
        isSavingAllowed = false;
        isLoading = true;
    }

    /**
     * Allows saving if all core data was loaded.
     *
     * @throws IllegalStateException If any core data could not be loaded, listing each failure.
     */
    public static synchronized void finishLoading() {
        isLoading = false;
        if (!loadFailures.isEmpty()) {
            throw new IllegalStateException("Core data could not be loaded: " + String.join("; ", loadFailures));
        }
        isSavingAllowed = true;
    }

    /**
     * Blocks all saving until the next successful load.
     */
    public static synchronized void blockSaving() {
        isLoading = false;
        isSavingAllowed = false;
    }

    public static boolean isSavingAllowed() {
        return isSavingAllowed;
    }

    /**
     * Records that a whole data set could not be loaded, which stops the startup. Does nothing once loading has finished.
     *
     * @param dataSet The name of the data that failed to load.
     * @param cause The reason that it failed.
     */
    public static synchronized void reportLoadFailure(String dataSet, Exception cause) {
        if (isLoading) {
            loadFailures.add(dataSet + " (" + cause + ")");
        }
    }

    /**
     * Records that a single row could not be read during startup and keeps a copy of it. Too many unreadable rows in
     * the same data set stop the startup, as that means the format is broken. Does nothing once loading has finished.
     *
     * @param dataSet The name of the data that the row belongs to.
     * @param key The key of the row.
     * @param row The stored row.
     * @param cause The reason that it could not be read.
     */
    public static synchronized void reportUnreadableRow(String dataSet, String key, String row, Exception cause) {
        if (!isLoading) {
            return;
        }

        backUpRow(dataSet, key, row);
        int count = unreadableRowCounts.merge(dataSet, 1, Integer::sum);
        if (count == UNREADABLE_ROW_LIMIT) {
            reportLoadFailure(dataSet + " has at least " + count + " unreadable rows", cause);
        }
    }

    private static void backUpRow(String dataSet, String key, String row) {
        if (Objects.isNull(row)) {
            return;
        }

        // The hash keeps a copy of each version of the row without writing the same one again on every startup
        String fileName = (dataSet + "-" + key).replaceAll("[^A-Za-z0-9_-]", "_") + "-" + Integer.toHexString(row.hashCode()) + ".txt";
        Path folder = Path.of(System.getProperty("user.dir"), "plugins", "AranarthCore", UNREADABLE_DATA_FOLDER);
        try {
            Files.createDirectories(folder);
            Path file = folder.resolve(fileName);
            if (Files.notExists(file)) {
                Files.writeString(file, row, StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().severe("Could not keep a copy of an unreadable row of " + dataSet + ": " + e.getMessage());
        }
    }

    /**
     * Determines if any row of the data set could not be read during startup.
     *
     * @param dataSet The name of the data.
     * @return True if at least one row could not be read.
     */
    public static synchronized boolean hasUnreadableRows(String dataSet) {
        return unreadableRowCounts.containsKey(dataSet);
    }

    /**
     * Stops a player's stored row from being replaced until it can be read again.
     *
     * @param uuid The UUID of the player.
     * @param row The stored row, or null if it could not be retrieved.
     */
    public static void holdPlayer(UUID uuid, String row) {
        heldPlayers.put(uuid, Objects.isNull(row) ? UNKNOWN_ROW : row);
    }

    /**
     * Allows a player's row to be saved again.
     *
     * @param uuid The UUID of the player.
     */
    public static void releasePlayer(UUID uuid) {
        heldPlayers.remove(uuid);
    }

    /**
     * Determines if a player's stored row must not be replaced.
     *
     * @param uuid The UUID of the player.
     * @return True if the player is held.
     */
    public static boolean isPlayerHeld(UUID uuid) {
        return heldPlayers.containsKey(uuid);
    }

    /**
     * Provides the stored rows of the held players, so that they are kept as they are when the players are saved.
     *
     * @return The stored row of each held player, leaving out those that could not be retrieved.
     */
    public static Map<UUID, String> getHeldPlayerRows() {
        Map<UUID, String> rows = new HashMap<>(heldPlayers);
        rows.values().removeIf(String::isEmpty);
        return rows;
    }
}
