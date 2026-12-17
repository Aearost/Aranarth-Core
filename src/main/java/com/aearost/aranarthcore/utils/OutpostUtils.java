package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.DominionRank;
import com.aearost.aranarthcore.objects.Outpost;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;

import java.text.NumberFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages all outpost data and operations.
 */
public class OutpostUtils {

    /**
     * Base chunk limits per outpost index (index 0 = outpost 1, ..., index 3 = outpost 4).
     */
    private static final int[] BASE_CHUNK_LIMITS = {4, 10, 40, 100};

    /**
     * Unlock costs per outpost slot (index 0 = 1st outpost, ..., index 3 = 4th outpost).
     */
    public static final double[] OUTPOST_COSTS = {250_000, 1_000_000, 5_000_000, 25_000_000};

    private static final Map<UUID, Outpost> outpostById = new HashMap<>();
    private static final Map<String, Outpost> chunkKeyToOutpost = new HashMap<>();
    private static final Map<UUID, List<Outpost>> dominionToOutposts = new HashMap<>();

    /**
     * Registers a new outpost in all lookup maps.
     */
    public static void registerOutpost(Outpost outpost) {
        outpostById.put(outpost.getId(), outpost);
        dominionToOutposts.computeIfAbsent(outpost.getDominionId(), k -> new ArrayList<>()).add(outpost);
        for (Chunk chunk : outpost.getChunks()) {
            chunkKeyToOutpost.put(getChunkKey(chunk), outpost);
        }
        DominionUtils.refreshOutpostBiomeCache(outpost);
    }

    /**
     * Updates an existing outpost in the lookup maps (re-syncs chunk index).
     */
    public static void updateOutpost(Outpost outpost) {
        outpostById.put(outpost.getId(), outpost);

        // Refresh chunk map
        chunkKeyToOutpost.entrySet().removeIf(e -> e.getValue().getId().equals(outpost.getId()));
        for (Chunk chunk : outpost.getChunks()) {
            chunkKeyToOutpost.put(getChunkKey(chunk), outpost);
        }
    }

    /**
     * Removes an outpost from all lookup maps and notifies online dominion members.
     */
    public static void disbandOutpost(Dominion dominion, Outpost outpost) {
        DefenderUtils.teleportOutpostDefendersToDominion(dominion, outpost.getId());
        boolean releasedRegionChunk = false;
        for (Chunk chunk : outpost.getChunks()) {
            releasedRegionChunk |= DominionUtils.releaseRegionChunk(dominion, chunk);
        }
        if (releasedRegionChunk) {
            DominionUtils.updateDominion(dominion);
        }
        outpostById.remove(outpost.getId());
        chunkKeyToOutpost.entrySet().removeIf(e -> e.getValue().getId().equals(outpost.getId()));
        List<Outpost> list = dominionToOutposts.get(dominion.getId());
        if (Objects.nonNull(list)) {
            list.remove(outpost);
        }
        notifyMembers(dominion, "&cThe outpost &e" + outpost.getName()
                + " &chas been disbanded!");
        if (DatabaseManager.isActive()) {
            UUID outpostId = outpost.getId();
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                    DatabaseManager.getInstance().deleteOutpost(outpostId));
        }
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishOutpostDisband(outpost.getId());
        }
    }

    /**
     * Removes an outpost stub from all in-memory maps without touching the database,
     * sending member notifications, or publishing network events. Used by the cross-server
     * disband handler on the receiving server.
     */
    public static void evictOutpostFromMemory(UUID outpostId) {
        Outpost outpost = outpostById.remove(outpostId);
        if (Objects.isNull(outpost)) {
            return;
        }
        chunkKeyToOutpost.entrySet().removeIf(e -> e.getValue().getId().equals(outpostId));
        List<Outpost> list = dominionToOutposts.get(outpost.getDominionId());
        if (Objects.nonNull(list)) {
            list.remove(outpost);
        }
    }

    /**
     * Shifts all outpost indices down by one.
     */
    public static void shiftOutpostIndicesDown(UUID dominionId, int disbandedIndex) {
        List<Outpost> all = dominionToOutposts.getOrDefault(dominionId, Collections.emptyList());
        for (Outpost outpost : all) {
            if (outpost.getOutpostIndex() > disbandedIndex) {
                outpost.setOutpostIndex(outpost.getOutpostIndex() - 1);
            }
        }
    }

    /**
     * Returns all outposts for a dominion, sorted by outpost index ascending.
     */
    public static List<Outpost> getDominionOutposts(UUID dominionId) {
        List<Outpost> outposts = dominionToOutposts.getOrDefault(dominionId, Collections.emptyList());
        return outposts.stream()
                .sorted(Comparator.comparingInt(Outpost::getOutpostIndex))
                .collect(Collectors.toList());
    }

    /**
     * Returns the outpost that owns the given chunk, or null if unclaimed by any outpost.
     */
    public static Outpost getOutpostOfChunk(Chunk chunk) {
        return chunkKeyToOutpost.get(getChunkKey(chunk));
    }

    /**
     * Returns the outpost that owns the chunk with the given lookup key, without loading the chunk.
     *
     * @param chunkKey The chunk key in the format world:x:z.
     * @return The owning outpost, or null if not part of an outpost.
     */
    public static Outpost getOutpostOfChunkKey(String chunkKey) {
        return chunkKeyToOutpost.get(chunkKey);
    }

    /**
     * Returns the outpost with the given ID, or null.
     */
    public static Outpost getOutpostById(UUID id) {
        return outpostById.get(id);
    }

    /**
     * Returns the outpost the player is currently standing in, or null if not in any outpost.
     */
    public static Outpost getOutpostPlayerIsIn(Player player) {
        return getOutpostOfChunk(player.getLocation().getChunk());
    }

    /**
     * Returns the base chunk limit for a given outpost index (1-4).
     */
    public static int getBaseChunkLimit(int outpostIndex) {
        return BASE_CHUNK_LIMITS[outpostIndex - 1];
    }

    /**
     * Returns the maximum chunks this outpost can claim, including bought extras.
     */
    public static int getOutpostMaxChunks(Outpost outpost) {
        return getBaseChunkLimit(outpost.getOutpostIndex()) + outpost.getBoughtChunks();
    }

    /**
     * Returns how many outpost slots are allowed at the given dominion level.
     */
    public static int allowedOutpostCount(int dominionLevel) {
        return Math.max(0, dominionLevel - 1);
    }

    /**
     * Returns the next available outpost index for a dominion, or -1 if at the cap.
     */
    public static int getNextOutpostIndex(Dominion dominion) {
        int allowed = allowedOutpostCount(dominion.getDominionLevel());
        List<Outpost> existing = getDominionOutposts(dominion.getId());
        Set<Integer> usedIndices = existing.stream()
                .map(Outpost::getOutpostIndex)
                .collect(Collectors.toSet());
        for (int i = 1; i <= allowed; i++) {
            if (!usedIndices.contains(i)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Calculates the total cost of buying additional outpost chunks.
     * The base multiplier (1.06) scales down to 1.001 over 12 Aranarth years (360 real-life days)
     * based on the age of the Dominion.
     */
    public static double calculateBuyOutpostChunksCost(int currentBought, int amount, Dominion dominion) {
        // April 2, 2026 00:00:00 UTC - 17th of Solarvor, Year 109 (founding date for ancient/legacy dominions)
        long ancientFoundedMs = 1775088000000L;
        long foundedTimestamp = dominion.getFoundedTimestamp() == 0L ? ancientFoundedMs : dominion.getFoundedTimestamp();
        long ageMs = System.currentTimeMillis() - foundedTimestamp;
        long twelveAranarthYears = 12L * 30 * 24 * 60 * 60 * 1000;
        double multiplier;
        if (ageMs >= twelveAranarthYears) {
            multiplier = 1.001;
        } else {
            double progress = (double) ageMs / twelveAranarthYears;
            multiplier = 1.06 - progress * (1.06 - 1.001);
        }
        double total = 0;
        for (int i = 0; i < amount; i++) {
            total += 50_000 * Math.pow(multiplier, currentBought + i);
        }
        return total;
    }

    /**
     * Returns true if the input chunk is side-adjacent to at least one chunk in the outpost's chunks
     * within the same world.
     */
    public static boolean isConnectedToOutpostClaims(List<Chunk> outpostChunks, Chunk chunk) {
        int cx = chunk.getX();
        int cz = chunk.getZ();
        for (Chunk existing : outpostChunks) {
            if (!existing.getWorld().getName().equals(chunk.getWorld().getName())) {
                continue;
            }
            int dx = Math.abs(existing.getX() - cx);
            int dz = Math.abs(existing.getZ() - cz);
            if ((dx == 1 && dz == 0) || (dx == 0 && dz == 1)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns true if removing the input chunk from the outpost's chunks would leave
     * all remaining chunks still connected (BFS check). Single-chunk outposts always pass.
     */
    public static boolean isAllOutpostClaimsConnectedAfterUnclaiming(Outpost outpost, Chunk chunkToRemove) {
        List<Chunk> remaining = new ArrayList<>(outpost.getChunks());
        remaining.remove(chunkToRemove);
        if (remaining.size() <= 1) {
            return true;
        }
        Set<Chunk> visited = new HashSet<>();
        Deque<Chunk> queue = new ArrayDeque<>();
        Chunk start = remaining.get(0);
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty()) {
            Chunk current = queue.poll();
            for (Chunk other : remaining) {
                if (visited.contains(other)) {
                    continue;
                }
                if (isSideAdjacent(current, other)) {
                    visited.add(other);
                    queue.add(other);
                }
            }
        }
        return visited.size() == remaining.size();
    }

    /**
     * Attempts to claim the input chunk for the given outpost.
     * Deducts $250 from the dominion balance on success.
     *
     * @return A chat-formatted message describing the outcome.
     */
    public static String claimOutpostChunk(Player player, Outpost outpost, Dominion dominion, Chunk chunkToClaim) {
        int claimPrice = 1000;
        if (dominion.getBalance() < claimPrice) {
            return Lang.getFor(player, "dominion.cannot_afford");
        }
        int maxChunks = getOutpostMaxChunks(outpost);
        if (outpost.getChunks().size() >= maxChunks) {
            return Lang.getFor(player, "outpost.chunk_limit", "name", outpost.getName(), "max", maxChunks);
        }
        if (!outpost.getChunks().isEmpty() && !isConnectedToOutpostClaims(outpost.getChunks(), chunkToClaim)) {
            return Lang.getFor(player, "outpost.claim_not_connected");
        }
        dominion.setBalance(dominion.getBalance() - claimPrice);
        PersistenceUtils.saveSingleDominionToDatabase(dominion);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishDominionBalanceAdjust(dominion.getId(), -claimPrice);
        }
        addOutpostChunk(dominion, outpost, chunkToClaim);
        return Lang.getFor(player, "outpost.claimed_chunks", "name", outpost.getName(), "count", outpost.getChunks().size(), "max", maxChunks);
    }

    /**
     * Adds the chunk to the outpost without any cost or limit checks.
     *
     * @param dominion The Dominion that owns the outpost.
     * @param outpost The outpost gaining the chunk.
     * @param chunk The chunk being added.
     */
    public static void addOutpostChunk(Dominion dominion, Outpost outpost, Chunk chunk) {
        outpost.getChunks().add(chunk);
        chunkKeyToOutpost.put(getChunkKey(chunk), outpost);
        DominionUtils.updateDominion(dominion);
        DominionUtils.refreshOutpostBiomeCache(outpost);
    }

    /**
     * Attempts to unclaim the chunk the player is standing in from the given outpost.
     *
     * @return A chat-formatted message describing the outcome.
     */
    public static String unclaimOutpostChunk(Player player, Outpost outpost, Dominion dominion, Chunk chunk) {
        if (!dominion.getLeader().equals(player.getUniqueId())
                && dominion.getMemberRank(player.getUniqueId()) != DominionRank.LIEUTENANT) {
            return Lang.getFor(player, "outpost.unclaim_rank_required");
        }
        if (!DominionUtils.hasPermission(player, dominion, DominionPermission.MANAGE_OUTPOSTS)
                && !dominion.getLeader().equals(player.getUniqueId())) {
            return Lang.getFor(player, "outpost.no_manage_permission");
        }
        Chunk homeChunk = outpost.getHome().getChunk();
        if (chunk.getX() == homeChunk.getX() && chunk.getZ() == homeChunk.getZ()
                && chunk.getWorld().equals(homeChunk.getWorld())) {
            return Lang.getFor(player, "outpost.unclaim_home");
        }
        if (!isAllOutpostClaimsConnectedAfterUnclaiming(outpost, chunk)) {
            return Lang.getFor(player, "outpost.unclaim_disconnect");
        }
        outpost.getChunks().remove(chunk);
        chunkKeyToOutpost.remove(getChunkKey(chunk));
        DominionUtils.releaseRegionChunk(dominion, chunk);
        DominionUtils.updateDominion(dominion);
        DominionUtils.refreshOutpostBiomeCache(outpost);

        // Refund half the claim price
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        aranarthPlayer.setBalance(aranarthPlayer.getBalance() + (500));
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        PersistenceUtils.saveAranarthPlayerImmediately(player.getUniqueId());
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishBalanceAdjust(player.getUniqueId(), 500);
        }

        return Lang.getFor(player, "outpost.unclaimed");
    }

    /**
     * Force-removes one chunk from an outpost for penalty purposes (no refund).
     *
     * @return true if the outpost was disbanded (home chunk reached), false if a chunk was removed.
     */
    public static boolean removePenaltyChunkFromOutpost(Dominion dominion, Outpost outpost) {
        Chunk homeChunk = outpost.getHome().getChunk();

        if (outpost.getChunks().size() == 1) {
            // Only the home chunk left, disband the outpost
            AranarthUtils.removeLocksInChunk(homeChunk);
            disbandOutpost(dominion, outpost);
            return true;
        }

        Chunk toRemove = null;
        List<Chunk> chunks = outpost.getChunks();
        for (int i = chunks.size() - 1; i >= 0; i--) {
            Chunk candidate = chunks.get(i);
            if (candidate.getX() == homeChunk.getX() && candidate.getZ() == homeChunk.getZ()
                    && candidate.getWorld().equals(homeChunk.getWorld())) {
                continue;
            }
            if (isAllOutpostClaimsConnectedAfterUnclaiming(outpost, candidate)) {
                toRemove = candidate;
                break;
            }
        }

        if (Objects.nonNull(toRemove)) {
            removeOutpostChunk(dominion, outpost, toRemove);
            notifyMembers(dominion, "&cA chunk has been lost from outpost &e" + outpost.getName()
                    + " &cfor failing to maintain the required dominion level");
        }
        return false;
    }

    /**
     * Removes the chunk from the outpost with no refund, breaking the locks of every container in it.
     * The caller must make sure the chunk is not the outpost's home and that the rest stays connected.
     *
     * @param dominion The Dominion that owns the outpost.
     * @param outpost The outpost losing the chunk.
     * @param chunk The chunk being removed.
     */
    public static void removeOutpostChunk(Dominion dominion, Outpost outpost, Chunk chunk) {
        AranarthUtils.removeLocksInChunk(chunk);
        outpost.getChunks().remove(chunk);
        chunkKeyToOutpost.remove(getChunkKey(chunk));
        if (DominionUtils.releaseRegionChunk(dominion, chunk)) {
            DominionUtils.updateDominion(dominion);
        }
        updateOutpost(outpost);
        DominionUtils.refreshOutpostBiomeCache(outpost);
    }

    public static String getChunkKey(Chunk chunk) {
        return chunk.getWorld().getName() + ":" + chunk.getX() + ":" + chunk.getZ();
    }

    private static boolean isSideAdjacent(Chunk a, Chunk b) {
        if (!a.getWorld().equals(b.getWorld())) {
            return false;
        }
        int dx = Math.abs(a.getX() - b.getX());
        int dz = Math.abs(a.getZ() - b.getZ());
        return dx + dz == 1;
    }

    private static void notifyMembers(Dominion dominion, String message) {
        for (UUID memberUuid : dominion.getMembers()) {
            Player member = Bukkit.getPlayer(memberUuid);
            if (Objects.nonNull(member) && member.isOnline()) {
                member.sendMessage(ChatUtils.chatMessage(message));
            }
        }
    }

    /**
     * Returns a formatted cost string for purchasing the nth outpost slot.
     */
    public static String getFormattedOutpostCost(int outpostIndex) {
        NumberFormat fmt = NumberFormat.getCurrencyInstance();
        return fmt.format(OUTPOST_COSTS[outpostIndex - 1]);
    }

    /**
     * Returns the total number of chunks claimed across all outposts of the given dominion.
     */
    public static int getTotalOutpostChunkCount(UUID dominionId) {
        int total = 0;
        for (Outpost outpost : getDominionOutposts(dominionId)) {
            total += outpost.getChunkCount();
        }
        return total;
    }
}
