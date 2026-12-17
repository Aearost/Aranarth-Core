package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionSiege;
import com.aearost.aranarthcore.objects.Outpost;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles Dominion sieges: a Dominion that surrounds another Dominion's land (or one of its outposts) with its claims
 * absorbs that land a few chunks every in-game week, while the besieged fight back with a defensive boost.
 */
public class DominionSiegeUtils {

    /** In-game weeks in about 7 real days (an in-game week lasts 2h 40m), so every siege ends in about a week. */
    private static final int SIEGE_LENGTH_WEEKS = 63;
    private static final double CHUNK_RATIO = 1.5;
    private static final double BALANCE_RATIO = 2.5;
    private static final double FOOD_RATIO = 0.25;
    /** Kills of the attackers by the besieged that make the siege fail. */
    private static final int KILLS_TO_BREAK = 10;
    /** Chunks left in the besieged land at or below which the defensive boost rises to level II. */
    private static final int STRONG_BOOST_CHUNKS = 25;
    private static final long BOOST_REFRESH_TICKS = 40L;
    private static final int BOOST_DURATION_TICKS = 100;
    /** Most chunks the surround check walks before giving up, so a huge open ring cannot stall the server. */
    private static final int MAX_SURROUND_CHECK_CHUNKS = 250_000;

    /**
     * Starts a siege if the conqueror's claims in the world now surround another Dominion's land and every rule is met.
     * When several are surrounded at once, the one lowest on {@code /d list} is besieged first.
     *
     * @param conqueror The Dominion that just claimed a chunk.
     * @param world The world the chunk was claimed in.
     */
    public static void tryStartSiege(Dominion conqueror, World world) {
        if (AranarthUtils.isSmpWorld(world.getName()) || !canStartSiege(conqueror)) {
            return;
        }

        Set<Long> wall = getClaimKeys(conqueror, world);
        List<Dominion> placement = DominionLevelUtils.getDominionsSortedByPlacement();
        List<SiegeTarget> targets = new ArrayList<>();
        for (Dominion target : DominionUtils.getDominions()) {
            if (!isEligibleTarget(conqueror, target) || !meetsSiegeRules(conqueror, target)) {
                continue;
            }

            for (SiegeTarget siegeTarget : getTargetsInWorld(target, world)) {
                if (isSurrounded(siegeTarget.chunks(), wall)) {
                    targets.add(siegeTarget);
                }
            }
        }
        if (targets.isEmpty()) {
            return;
        }

        // Lowest on /d list first, main land before outposts
        targets.sort(Comparator.comparingInt((SiegeTarget target) -> -placement.indexOf(target.dominion()))
                .thenComparing(target -> Objects.nonNull(target.outpost())));
        startSiege(conqueror, targets.get(0));
    }

    /**
     * Determines if the Dominion may begin a siege, following the same limits as {@code /d conquer}.
     *
     * @param conqueror The Dominion.
     * @return True if the Dominion may begin a siege.
     */
    private static boolean canStartSiege(Dominion conqueror) {
        if (Objects.nonNull(DominionUtils.getConquerorOfDominion(conqueror))) {
            return false;
        }
        if (Objects.nonNull(conqueror.getConqueredRequest()) || Objects.nonNull(conqueror.getSiege())) {
            return false;
        }
        if (DominionUtils.isConquering(conqueror)) {
            return false;
        }

        long lastAttempt = conqueror.getLastConquerAttemptTimestamp();
        return lastAttempt <= 0 || System.currentTimeMillis() - lastAttempt >= DominionUtils.CONQUER_COOLDOWN_MS;
    }

    /**
     * Determines if the target may be besieged by the conqueror: never allies, truced Dominions, vassals, or a Dominion
     * already caught up in a conquest or siege.
     *
     * @param conqueror The besieging Dominion.
     * @param target The Dominion being checked.
     * @return True if the target may be besieged.
     */
    private static boolean isEligibleTarget(Dominion conqueror, Dominion target) {
        if (conqueror.isSameDominion(target) || conqueror.isAllied(target) || conqueror.isTruced(target)) {
            return false;
        }
        if (conqueror.getConquered().contains(target.getLeader()) || Objects.nonNull(DominionUtils.getConquerorOfDominion(target))) {
            return false;
        }
        if (Objects.nonNull(target.getConqueredRequest()) || Objects.nonNull(target.getSiege())) {
            return false;
        }
        return !DominionUtils.isConquering(target);
    }

    /**
     * Determines if the conqueror is strong enough to besiege the target: 1.5x the chunks, 2.5x the balance and at
     * least 25% of the food power.
     *
     * @param conqueror The besieging Dominion.
     * @param target The besieged Dominion.
     * @return True if every rule is met.
     */
    public static boolean meetsSiegeRules(Dominion conqueror, Dominion target) {
        if (getTotalChunks(conqueror) < getTotalChunks(target) * CHUNK_RATIO) {
            return false;
        }
        if (conqueror.getBalance() < target.getBalance() * BALANCE_RATIO) {
            return false;
        }
        return DominionUtils.getTotalFoodPower(conqueror) >= DominionUtils.getTotalFoodPower(target) * FOOD_RATIO;
    }

    private static int getTotalChunks(Dominion dominion) {
        return dominion.getChunkCount() + OutpostUtils.getTotalOutpostChunkCount(dominion.getId());
    }

    /**
     * Provides every piece of the Dominion's land in the world: its main land and each of its outposts.
     *
     * @param dominion The Dominion.
     * @param world The world.
     * @return The pieces of land, each with at least one chunk.
     */
    private static List<SiegeTarget> getTargetsInWorld(Dominion dominion, World world) {
        List<SiegeTarget> targets = new ArrayList<>();
        List<Chunk> mainChunks = getChunksInWorld(dominion.getChunks(), world);
        if (!mainChunks.isEmpty()) {
            targets.add(new SiegeTarget(dominion, null, mainChunks));
        }
        for (Outpost outpost : OutpostUtils.getDominionOutposts(dominion.getId())) {
            List<Chunk> outpostChunks = getChunksInWorld(outpost.getChunks(), world);
            if (!outpostChunks.isEmpty()) {
                targets.add(new SiegeTarget(dominion, outpost, outpostChunks));
            }
        }
        return targets;
    }

    private static List<Chunk> getChunksInWorld(List<Chunk> chunks, World world) {
        List<Chunk> inWorld = new ArrayList<>();
        for (Chunk chunk : chunks) {
            if (chunk.getWorld().equals(world)) {
                inWorld.add(chunk);
            }
        }
        return inWorld;
    }

    /**
     * Provides the packed coordinates of every chunk the Dominion holds in the world, main land and outposts alike.
     *
     * @param dominion The Dominion.
     * @param world The world.
     * @return The packed chunk coordinates.
     */
    private static Set<Long> getClaimKeys(Dominion dominion, World world) {
        Set<Long> keys = new HashSet<>();
        for (Chunk chunk : getChunksInWorld(dominion.getChunks(), world)) {
            keys.add(Chunk.getChunkKey(chunk.getX(), chunk.getZ()));
        }
        for (Outpost outpost : OutpostUtils.getDominionOutposts(dominion.getId())) {
            for (Chunk chunk : getChunksInWorld(outpost.getChunks(), world)) {
                keys.add(Chunk.getChunkKey(chunk.getX(), chunk.getZ()));
            }
        }
        return keys;
    }

    /**
     * Determines if the land is fully enclosed by the wall of claims. It walks outward in the four directions through
     * every chunk that is not part of the wall (wilderness and other Dominions' land alike); if it can step past the
     * wall's outer bounds, the land is not surrounded.
     *
     * @param land The chunks of the land being checked.
     * @param wall The packed coordinates of the surrounding Dominion's chunks.
     * @return True if the land is surrounded.
     */
    private static boolean isSurrounded(List<Chunk> land, Set<Long> wall) {
        if (land.isEmpty() || wall.isEmpty()) {
            return false;
        }

        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (long key : wall) {
            int x = getKeyX(key);
            int z = getKeyZ(key);
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
        }

        Set<Long> visited = new HashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        for (Chunk chunk : land) {
            long key = Chunk.getChunkKey(chunk.getX(), chunk.getZ());
            if (wall.contains(key)) {
                continue;
            }
            visited.add(key);
            queue.add(key);
        }

        int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty()) {
            long current = queue.poll();
            int x = getKeyX(current);
            int z = getKeyZ(current);
            if (x <= minX || x >= maxX || z <= minZ || z >= maxZ) {
                // A non-wall chunk on or past the wall's outer edge can always step outside
                return false;
            }

            for (int[] direction : directions) {
                long next = Chunk.getChunkKey(x + direction[0], z + direction[1]);
                if (wall.contains(next) || !visited.add(next)) {
                    continue;
                }
                if (visited.size() > MAX_SURROUND_CHECK_CHUNKS) {
                    return false;
                }
                queue.add(next);
            }
        }
        return true;
    }

    private static int getKeyX(long key) {
        return (int) key;
    }

    private static int getKeyZ(long key) {
        return (int) (key >> 32);
    }

    /**
     * Begins the siege and notifies both Dominions on every server.
     *
     * @param conqueror The besieging Dominion.
     * @param target The land being besieged.
     */
    private static void startSiege(Dominion conqueror, SiegeTarget target) {
        Dominion besieged = target.dominion();
        UUID outpostId = Objects.nonNull(target.outpost()) ? target.outpost().getId() : null;
        besieged.setSiege(new DominionSiege(conqueror.getId(), outpostId, System.currentTimeMillis(), target.chunks().size()));
        DominionUtils.updateDominion(besieged);

        String landName = getLandName(besieged, target.outpost());
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            int dominionVolume = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getDominionSoundVolume();
            if (conqueror.getMembers().contains(onlinePlayer.getUniqueId())) {
                if (dominionVolume > 0) {
                    onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_2, 2F * (dominionVolume / 100f), 1F);
                }
                onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.conquer_attempt_notify", "name", landName)));
            } else if (besieged.getMembers().contains(onlinePlayer.getUniqueId())) {
                if (dominionVolume > 0) {
                    onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_4, 2F * (dominionVolume / 100f), 1F);
                }
                onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.being_conquered_notify", "name", conqueror.getName())));
                onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.conquest_auto_warning")));
            }
        }
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishDominionConquestUpdate("siege_request", conqueror, besieged);
        }
        DominionUtils.announceConquestStart(conqueror, landName, besieged);
    }

    /**
     * Surrenders the besieged land, as {@code /d surrender} does for a conquest. A besieged outpost is handed over to
     * the conqueror at once, while besieged main land makes the Dominion the conqueror's vassal.
     *
     * @param conqueror The besieging Dominion.
     * @param besieged The surrendering Dominion.
     */
    public static void surrender(Dominion conqueror, Dominion besieged) {
        DominionSiege siege = besieged.getSiege();
        Outpost outpost = Objects.nonNull(siege.getOutpostId()) ? OutpostUtils.getOutpostById(siege.getOutpostId()) : null;
        if (Objects.isNull(outpost)) {
            DominionUtils.makeVassal(besieged, conqueror, "surrender");
            return;
        }

        // Hand the outpost over chunk by chunk so each one keeps the usual rules for joining the conqueror
        SiegeTarget target = resolveTarget(besieged, siege);
        while (Objects.nonNull(target) && !takeChunk(conqueror, besieged, target)) {
            target = resolveTarget(besieged, siege);
        }
        absorbLand(conqueror, besieged, outpost);
    }

    /**
     * Advances every siege hosted on this server by one in-game week. Each siege is re-checked first and ends if the
     * ring is broken or the conqueror no longer meets the rules. Otherwise the conqueror takes its share of chunks,
     * unless the besieged killed more attackers than they lost this week.
     */
    public static void processWeeklySieges() {
        for (Dominion besieged : new ArrayList<>(DominionUtils.getDominions())) {
            DominionSiege siege = besieged.getSiege();
            if (Objects.isNull(siege) || !DominionUtils.getDominions().contains(besieged)) {
                continue;
            }

            Dominion conqueror = DominionUtils.getDominionById(siege.getConquerorId());
            SiegeTarget target = resolveTarget(besieged, siege);
            if (Objects.isNull(conqueror) || Objects.isNull(target)) {
                // The conqueror or the besieged land no longer exists
                besieged.setSiege(null);
                DominionUtils.updateDominion(besieged);
                continue;
            }
            // The hosting server runs the siege and the other server receives it through the sync
            if (!DominionUtils.isHostedHere(conqueror) || target.chunks().isEmpty()) {
                continue;
            }

            World world = target.chunks().get(0).getWorld();
            if (!isSurrounded(target.chunks(), getClaimKeys(conqueror, world)) || !meetsSiegeRules(conqueror, besieged)) {
                failSiege(conqueror, besieged, target.outpost());
                continue;
            }

            boolean isHeld = siege.getWeekKills() > siege.getWeekDeaths();
            siege.setWeekKills(0);
            siege.setWeekDeaths(0);
            if (isHeld) {
                DominionUtils.updateDominion(besieged);
                notifySiegeWeek(conqueror, besieged, target.outpost(), "siege_held", 0, target.chunks().size());
                continue;
            }

            int chunksPerWeek = Math.max(1, (int) Math.ceil(siege.getStartChunks() / (double) SIEGE_LENGTH_WEEKS));
            int taken = 0;
            boolean isAbsorbed = false;
            for (int i = 0; i < chunksPerWeek; i++) {
                taken++;
                if (takeChunk(conqueror, besieged, target)) {
                    isAbsorbed = true;
                    break;
                }
                target = resolveTarget(besieged, siege);
                if (Objects.isNull(target)) {
                    break;
                }
            }

            if (isAbsorbed) {
                absorbLand(conqueror, besieged, target.outpost());
            } else {
                DominionUtils.updateDominion(besieged);
                notifySiegeWeek(conqueror, besieged, target.outpost(), "siege_week", taken, target.chunks().size());
            }
        }

        recheckRings();
    }

    /**
     * Starts the next siege for Dominions that have attacked before and whose cooldown is over, so a second Dominion
     * caught in the same ring is besieged once the first siege ends.
     */
    private static void recheckRings() {
        for (Dominion conqueror : new ArrayList<>(DominionUtils.getDominions())) {
            if (conqueror.getLastConquerAttemptTimestamp() <= 0 || !DominionUtils.isHostedHere(conqueror)) {
                continue;
            }

            Set<World> worlds = new HashSet<>();
            for (Chunk chunk : conqueror.getChunks()) {
                worlds.add(chunk.getWorld());
            }
            for (Outpost outpost : OutpostUtils.getDominionOutposts(conqueror.getId())) {
                for (Chunk chunk : outpost.getChunks()) {
                    worlds.add(chunk.getWorld());
                }
            }
            for (World world : worlds) {
                if (!canStartSiege(conqueror)) {
                    break;
                }
                tryStartSiege(conqueror, world);
            }
        }
    }

    /**
     * Provides the land under siege with its current chunks.
     *
     * @param besieged The besieged Dominion.
     * @param siege The siege.
     * @return The besieged land, or null if the besieged outpost no longer exists.
     */
    private static SiegeTarget resolveTarget(Dominion besieged, DominionSiege siege) {
        if (Objects.isNull(siege.getOutpostId())) {
            return new SiegeTarget(besieged, null, besieged.getChunks());
        }

        Outpost outpost = OutpostUtils.getOutpostById(siege.getOutpostId());
        if (Objects.isNull(outpost)) {
            return null;
        }
        return new SiegeTarget(besieged, outpost, outpost.getChunks());
    }

    /**
     * Takes one chunk of the besieged land: the one closest to the conqueror that keeps the rest connected, with the
     * home chunk last. The chunk loses its locks and is handed to the conqueror if it borders their land and they
     * have room, otherwise it becomes wilderness.
     *
     * @param conqueror The besieging Dominion.
     * @param besieged The besieged Dominion.
     * @param target The besieged land.
     * @return True if the land's home chunk was reached, meaning the land is fully absorbed.
     */
    private static boolean takeChunk(Dominion conqueror, Dominion besieged, SiegeTarget target) {
        Outpost outpost = target.outpost();
        Chunk homeChunk = Objects.nonNull(outpost) ? outpost.getHome().getChunk() : besieged.getDominionHome().getChunk();
        if (target.chunks().size() <= 1) {
            return true;
        }

        Set<Long> wall = getClaimKeys(conqueror, homeChunk.getWorld());
        Chunk chunkToTake = null;
        long closestDistance = Long.MAX_VALUE;
        for (Chunk candidate : target.chunks()) {
            if (isSameChunk(candidate, homeChunk)) {
                continue;
            }

            boolean staysConnected = Objects.nonNull(outpost)
                    ? OutpostUtils.isAllOutpostClaimsConnectedAfterUnclaiming(outpost, candidate)
                    : DominionUtils.isAllClaimsConnectedAfterUnclaiming(besieged, candidate);
            if (!staysConnected) {
                continue;
            }

            long distance = getDistanceToWall(candidate, wall);
            if (distance < closestDistance) {
                closestDistance = distance;
                chunkToTake = candidate;
            }
        }
        if (Objects.isNull(chunkToTake)) {
            return true;
        }

        if (Objects.nonNull(outpost)) {
            OutpostUtils.removeOutpostChunk(besieged, outpost, chunkToTake);
        } else {
            DominionUtils.removePenaltyChunk(besieged, chunkToTake);
            DominionLevelUtils.reevaluateDominion(besieged);
        }
        giveChunk(conqueror, chunkToTake);
        return false;
    }

    private static boolean isSameChunk(Chunk first, Chunk second) {
        return first.getX() == second.getX() && first.getZ() == second.getZ() && first.getWorld().equals(second.getWorld());
    }

    private static long getDistanceToWall(Chunk chunk, Set<Long> wall) {
        long closest = Long.MAX_VALUE;
        for (long key : wall) {
            long dx = getKeyX(key) - chunk.getX();
            long dz = getKeyZ(key) - chunk.getZ();
            closest = Math.min(closest, dx * dx + dz * dz);
        }
        return closest;
    }

    /**
     * Hands a taken chunk to the conqueror's main land or one of its outposts if it borders it and has room.
     *
     * @param conqueror The besieging Dominion.
     * @param chunk The taken chunk, already free.
     */
    private static void giveChunk(Dominion conqueror, Chunk chunk) {
        if (DominionUtils.isConnectedToClaims(conqueror.getChunks(), chunk) && conqueror.getChunks().size() < conqueror.getMaxChunks()) {
            DominionUtils.addClaimedChunk(conqueror, chunk);
            return;
        }

        for (Outpost outpost : OutpostUtils.getDominionOutposts(conqueror.getId())) {
            if (OutpostUtils.isConnectedToOutpostClaims(outpost.getChunks(), chunk)
                    && outpost.getChunks().size() < OutpostUtils.getOutpostMaxChunks(outpost)) {
                OutpostUtils.addOutpostChunk(conqueror, outpost, chunk);
                return;
            }
        }
    }

    /**
     * Completes the siege once the home chunk is reached: an outpost is removed, while main land disbands the whole
     * Dominion. The home chunk then goes to the conqueror like any other taken chunk.
     *
     * @param conqueror The besieging Dominion.
     * @param besieged The besieged Dominion.
     * @param outpost The besieged outpost, or null when the main land was besieged.
     */
    private static void absorbLand(Dominion conqueror, Dominion besieged, Outpost outpost) {
        String landName = getLandName(besieged, outpost);
        Chunk homeChunk = Objects.nonNull(outpost) ? outpost.getHome().getChunk() : besieged.getDominionHome().getChunk();
        AranarthUtils.removeLocksInChunk(homeChunk);
        besieged.setSiege(null);
        conqueror.setLastConquerAttemptTimestamp(System.currentTimeMillis());
        DominionUtils.updateDominion(conqueror);

        if (Objects.nonNull(outpost)) {
            OutpostUtils.disbandOutpost(besieged, outpost);
            DominionUtils.updateDominion(besieged);
        } else {
            DominionUtils.updateDominionLeader(besieged, null, true);
        }
        giveChunk(conqueror, homeChunk);

        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            int dominionVolume = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getDominionSoundVolume();
            if (dominionVolume > 0) {
                onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_7, dominionVolume / 100f, 1F);
            }
            onlinePlayer.sendMessage(ChatUtils.chatMessage(
                    Lang.getFor(onlinePlayer, "dominion.conquered_broadcast", "name", landName, "conqueror", conqueror.getName())));
        }
        DiscordUtils.dominionMessage(conqueror, landName + " has been conquered by " + conqueror.getName(), new Color(101, 0, 0));
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishLangBroadcast("dominion.conquered_broadcast", "name", landName, "conqueror", conqueror.getName());
            if (Objects.nonNull(outpost)) {
                // a=besieged, b=conqueror
                NetworkManager.getInstance().publishDominionConquestUpdate("siege_absorbed", besieged, conqueror);
            }
        }
    }

    /**
     * Ends the siege in the besieged Dominion's favor, with the same announcement as a failed conquest.
     *
     * @param conqueror The besieging Dominion.
     * @param besieged The besieged Dominion.
     * @param outpost The besieged outpost, or null when the main land was besieged.
     */
    private static void failSiege(Dominion conqueror, Dominion besieged, Outpost outpost) {
        String landName = getLandName(besieged, outpost);
        besieged.setSiege(null);
        conqueror.setLastConquerAttemptTimestamp(System.currentTimeMillis());
        DominionUtils.updateDominion(besieged);
        DominionUtils.updateDominion(conqueror);

        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            int dominionVolume = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getDominionSoundVolume();
            if (dominionVolume > 0) {
                onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_0, dominionVolume / 100f, 1F);
            }
            onlinePlayer.sendMessage(ChatUtils.chatMessage(
                    Lang.getFor(onlinePlayer, "dominion.conquest_failed_broadcast", "conqueror", conqueror.getName(), "defender", landName)));
        }
        DiscordUtils.dominionMessage(besieged, conqueror.getName() + "'s conquest of " + landName + " has failed", new Color(135, 245, 220));
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishLangBroadcast("dominion.conquest_failed_broadcast", "conqueror", conqueror.getName(), "defender", landName);
            // a=besieged, b=conqueror
            NetworkManager.getInstance().publishDominionConquestUpdate("siege_failed", besieged, conqueror);
        }
    }

    /**
     * Tells the online members of both Dominions, on every server, how this week of the siege went.
     *
     * @param conqueror The besieging Dominion.
     * @param besieged The besieged Dominion.
     * @param outpost The besieged outpost, or null when the main land was besieged.
     * @param type Either {@code siege_week} or {@code siege_held}.
     * @param taken The number of chunks taken this week.
     * @param left The number of chunks the besieged land has left.
     */
    private static void notifySiegeWeek(Dominion conqueror, Dominion besieged, Outpost outpost, String type, int taken, int left) {
        sendSiegeWeekMessages(type, conqueror, besieged, getLandName(besieged, outpost), taken, left);
        if (NetworkManager.isActive()) {
            // a=besieged, b=conqueror
            NetworkManager.getInstance().publishSiegeWeek(type, besieged, conqueror, getLandName(besieged, outpost), taken, left);
        }
    }

    /**
     * Sends this week's siege messages to the online members of both Dominions on this server.
     *
     * @param type Either {@code siege_week} or {@code siege_held}.
     * @param conqueror The besieging Dominion.
     * @param besieged The besieged Dominion.
     * @param landName The name of the besieged land.
     * @param taken The number of chunks taken this week.
     * @param left The number of chunks the besieged land has left.
     */
    public static void sendSiegeWeekMessages(String type, Dominion conqueror, Dominion besieged, String landName, int taken, int left) {
        boolean isHeld = type.equals("siege_held");
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            if (besieged.getMembers().contains(onlinePlayer.getUniqueId())) {
                onlinePlayer.sendMessage(ChatUtils.chatMessage(isHeld
                        ? Lang.getFor(onlinePlayer, "dominion.siege_held_own", "name", conqueror.getName())
                        : Lang.getFor(onlinePlayer, "dominion.siege_chunks_lost", "name", conqueror.getName(), "count", taken, "left", left)));
            } else if (conqueror.getMembers().contains(onlinePlayer.getUniqueId())) {
                onlinePlayer.sendMessage(ChatUtils.chatMessage(isHeld
                        ? Lang.getFor(onlinePlayer, "dominion.siege_held", "name", landName)
                        : Lang.getFor(onlinePlayer, "dominion.siege_chunks_gained", "name", landName, "count", taken, "left", left)));
            }
        }
    }

    /**
     * Resolves sieges that have reached a deadline, following the same rules as a conquest: besieged that nobody logs on
     * for in 3 days become the conqueror's vassal, and a siege still running after 7 days fails. A siege also fails
     * when its attackers have been inactive for 3 days or the besieged reach 10 kills. Runs on Survival alongside the
     * conquest deadline checks.
     */
    public static void checkSiegeDeadlines() {
        long now = System.currentTimeMillis();
        for (Dominion besieged : new ArrayList<>(DominionUtils.getDominions())) {
            DominionSiege siege = besieged.getSiege();
            if (Objects.isNull(siege)) {
                continue;
            }

            Dominion conqueror = DominionUtils.getDominionById(siege.getConquerorId());
            if (Objects.isNull(conqueror)) {
                besieged.setSiege(null);
                DominionUtils.updateDominion(besieged);
                continue;
            }

            if (siege.getDefenderLastSeen() > 0 && now - siege.getDefenderLastSeen() >= DominionUtils.CONQUEST_INACTIVITY_MS) {
                DominionUtils.makeVassal(besieged, conqueror, "conquest_auto");
                continue;
            }

            boolean isInactive = siege.getConquerorLastSeen() > 0 && now - siege.getConquerorLastSeen() >= DominionUtils.CONQUEST_INACTIVITY_MS;
            boolean isExpired = now - siege.getStartTimestamp() >= DominionUtils.CONQUEST_DEADLINE_MS;
            if (isInactive || isExpired || siege.getTotalKills() >= KILLS_TO_BREAK) {
                Outpost outpost = Objects.nonNull(siege.getOutpostId()) ? OutpostUtils.getOutpostById(siege.getOutpostId()) : null;
                failSiege(conqueror, besieged, outpost);
            }
        }
    }

    /**
     * Records a kill between a besieged Dominion and its besieger. The besieged killing an attacker counts towards
     * holding the week and breaking the siege; an attacker killing one of the besieged counts against holding it.
     *
     * @param victimDominion The Dominion of the player who died.
     * @param killerDominion The Dominion of the player who killed them.
     */
    public static void recordKill(Dominion victimDominion, Dominion killerDominion) {
        DominionSiege killerSiege = killerDominion.getSiege();
        if (Objects.nonNull(killerSiege) && killerSiege.getConquerorId().equals(victimDominion.getId())) {
            killerSiege.setWeekKills(killerSiege.getWeekKills() + 1);
            killerSiege.setTotalKills(killerSiege.getTotalKills() + 1);
            publishSiegeState(killerDominion);
            return;
        }

        DominionSiege victimSiege = victimDominion.getSiege();
        if (Objects.nonNull(victimSiege) && victimSiege.getConquerorId().equals(killerDominion.getId())) {
            victimSiege.setWeekDeaths(victimSiege.getWeekDeaths() + 1);
            publishSiegeState(victimDominion);
        }
    }

    /**
     * Resets the inactivity clock of every siege the player's Dominion takes part in, on either side, when one of its
     * members logs on.
     *
     * @param dominion The Dominion of the player who logged on.
     */
    public static void markMemberSeen(Dominion dominion) {
        if (Objects.nonNull(dominion.getSiege())) {
            dominion.getSiege().setDefenderLastSeen(System.currentTimeMillis());
            publishSiegeState(dominion);
        }

        Dominion besieged = getBesiegedBy(dominion);
        if (Objects.nonNull(besieged)) {
            besieged.getSiege().setConquerorLastSeen(System.currentTimeMillis());
            publishSiegeState(besieged);
        }
    }

    private static void publishSiegeState(Dominion besieged) {
        DominionUtils.updateDominion(besieged);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishDominionConquestUpdate("siege_update", besieged, null);
        }
    }

    /**
     * Determines if one of the two Dominions is besieging the other.
     *
     * @param first The first Dominion.
     * @param second The second Dominion.
     * @return True if a siege is underway between them, in either direction.
     */
    public static boolean isSiegeBetween(Dominion first, Dominion second) {
        if (Objects.nonNull(first.getSiege()) && first.getSiege().getConquerorId().equals(second.getId())) {
            return true;
        }
        return Objects.nonNull(second.getSiege()) && second.getSiege().getConquerorId().equals(first.getId());
    }

    /**
     * Provides the Dominion that the input Dominion is besieging.
     *
     * @param conqueror The Dominion.
     * @return The besieged Dominion, or null if it is not besieging anyone.
     */
    public static Dominion getBesiegedBy(Dominion conqueror) {
        for (Dominion besieged : DominionUtils.getDominions()) {
            if (Objects.nonNull(besieged.getSiege()) && besieged.getSiege().getConquerorId().equals(conqueror.getId())) {
                return besieged;
            }
        }
        return null;
    }

    /**
     * Provides the name shown for the besieged land: the outpost's name, or the Dominion's for its main land.
     *
     * @param besieged The besieged Dominion.
     * @param outpost The besieged outpost, or null when the main land was besieged.
     * @return The land's name.
     */
    public static String getLandName(Dominion besieged, Outpost outpost) {
        return Objects.nonNull(outpost) ? outpost.getName() : besieged.getName();
    }

    /**
     * Starts the task that gives the members of a besieged Dominion Strength and Regeneration while they stand in their
     * besieged land, raised to level II once the land is down to its last 25 chunks.
     */
    public static void startDefensiveBoostTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
                    if (Objects.isNull(dominion) || Objects.isNull(dominion.getSiege())) {
                        continue;
                    }

                    SiegeTarget target = resolveTarget(dominion, dominion.getSiege());
                    if (Objects.isNull(target) || !isStandingIn(player, target.chunks())) {
                        continue;
                    }

                    int amplifier = target.chunks().size() <= STRONG_BOOST_CHUNKS ? 1 : 0;
                    player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, BOOST_DURATION_TICKS, amplifier, true, false, true));
                    player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, BOOST_DURATION_TICKS, amplifier, true, false, true));
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), BOOST_REFRESH_TICKS, BOOST_REFRESH_TICKS);
    }

    private static boolean isStandingIn(Player player, List<Chunk> chunks) {
        int chunkX = player.getLocation().getBlockX() >> 4;
        int chunkZ = player.getLocation().getBlockZ() >> 4;
        for (Chunk chunk : chunks) {
            if (chunk.getX() == chunkX && chunk.getZ() == chunkZ && chunk.getWorld().equals(player.getWorld())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Represents one piece of a Dominion's land that can be besieged: its main land, or one of its outposts.
     *
     * @param dominion The Dominion that owns the land.
     * @param outpost The outpost, or null for the main land.
     * @param chunks The land's chunks.
     */
    private record SiegeTarget(Dominion dominion, Outpost outpost, List<Chunk> chunks) {
    }
}
