package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.enums.SimonSaysTask;
import com.aearost.aranarthcore.objects.AfkLocation;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.ChatGameRound;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles the Simon Says chat game: counting the actions Simon asks for, and the STOP round, won by the first active
 * player who was moving and then stays still long enough.
 */
public class SimonSaysUtils {

    /** How long a STOP round lasts before nobody wins, in ticks (20 seconds). */
    static final int FREEZE_TIMEOUT_TICKS = 400;
    /** How long a player must stay still after moving to win a STOP round, in milliseconds. */
    private static final long FREEZE_HOLD_MILLIS = 3000;
    /** How often a STOP round checks for a winner, in ticks. */
    private static final int FREEZE_CHECK_TICKS = 2;
    /** Players idle for longer than this many seconds when a STOP round starts cannot earn from it. */
    private static final int FREEZE_MAX_IDLE_SECONDS = 60;
    /** How far a player may drift during a STOP round before counting as moved, squared (0.2 blocks). */
    private static final double FREEZE_MOVE_TOLERANCE_SQUARED = 0.04;
    /** How far up or down a player must look for the look tasks, in degrees of pitch. */
    private static final float LOOK_PITCH = 80F;

    private static final Random random = new Random();
    /** Player UUID - how many times they have done the current task. */
    private static final Map<UUID, Integer> taskProgress = new ConcurrentHashMap<>();
    /** Player UUID - where they stood when the current STOP round started or when they last moved, for every player in it. */
    private static final Map<UUID, Location> freezeAnchors = new ConcurrentHashMap<>();
    /** Player UUID - when they last moved in milliseconds, for the players in the STOP round who have moved, so their stop was intentional. */
    private static final Map<UUID, Long> freezeLastMoves = new ConcurrentHashMap<>();
    /** Enrolls the players in a STOP round, then checks for a winner. */
    private static volatile BukkitTask freezeTask = null;

    private SimonSaysUtils() {
    }

    /**
     * Creates a Simon Says round.
     *
     * @param requestedTask The task to ask for, or null for a random one.
     * @return The round.
     */
    public static ChatGameRound createRound(SimonSaysTask requestedTask) {
        SimonSaysTask[] tasks = SimonSaysTask.values();
        SimonSaysTask task = Objects.nonNull(requestedTask) ? requestedTask : tasks[random.nextInt(tasks.length)];
        return new ChatGameRound(ChatGameType.SIMON_SAYS, task.name(), task.name());
    }

    /**
     * Determines whether a Simon Says round is active, so action handlers can return early.
     *
     * @return True if a Simon Says round is active.
     */
    public static boolean isActive() {
        return ChatGameUtils.getCurrentType() == ChatGameType.SIMON_SAYS;
    }

    /**
     * Provides what Simon tells the player to do, in their language.
     *
     * @param player The player.
     * @param taskName The name of the task.
     * @return The instruction.
     */
    public static String getTaskText(Player player, String taskName) {
        SimonSaysTask task = SimonSaysTask.fromName(taskName);
        if (Objects.isNull(task)) {
            return taskName;
        }
        return Lang.getFor(player, task.getLangKey());
    }

    /**
     * Prepares this server for a new round of any game, clearing what the last Simon Says round tracked and starting
     * the STOP round if this is one. Called by ChatGameUtils while holding its game lock.
     *
     * @param round The new round.
     */
    static void beginRound(ChatGameRound round) {
        reset();
        if (isFreezeRound(round)) {
            startFreeze(round.answer());
        }
    }

    /**
     * Determines whether a round is a STOP round, which has its own shorter time limit.
     *
     * @param round The round.
     * @return True if the round is a STOP round.
     */
    static boolean isFreezeRound(ChatGameRound round) {
        return round.type() == ChatGameType.SIMON_SAYS && SimonSaysTask.FREEZE.name().equals(round.answer());
    }

    /**
     * Clears the progress of the current round and cancels a running STOP round. Called by ChatGameUtils whenever a
     * round ends.
     */
    static void reset() {
        taskProgress.clear();
        freezeAnchors.clear();
        freezeLastMoves.clear();
        if (Objects.nonNull(freezeTask)) {
            freezeTask.cancel();
            freezeTask = null;
        }
    }

    /**
     * Counts an action towards the active task and wins the round for the player once they have done it enough
     * times.
     *
     * @param player The player who did the action.
     * @param task The task the action belongs to.
     */
    public static void progressTask(Player player, SimonSaysTask task) {
        String answer = ChatGameUtils.getCurrentAnswer();
        if (!isActive() || task == SimonSaysTask.FREEZE || !task.name().equals(answer)) {
            return;
        }

        int progress = taskProgress.merge(player.getUniqueId(), 1, Integer::sum);
        if (progress >= task.getRequiredCount() && ChatGameUtils.claimWin(player, answer)) {
            AfkUtils.registerActivity(player);
        }
    }

    /**
     * Handles a player moving during a Simon Says round: looking up or down for the look tasks, or restarting their
     * still time in a STOP round.
     *
     * @param e The event.
     */
    public static void handleMove(PlayerMoveEvent e) {
        Player player = e.getPlayer();
        if (!freezeAnchors.isEmpty() && e.hasChangedPosition()) {
            Location anchor = freezeAnchors.get(player.getUniqueId());
            if (Objects.nonNull(anchor) && hasMovedFrom(anchor, e.getTo())) {
                markMoved(player.getUniqueId(), e.getTo());
            }
        }

        if (!e.hasChangedOrientation()) {
            return;
        }
        float pitch = e.getTo().getPitch();
        if (pitch <= -LOOK_PITCH) {
            progressTask(player, SimonSaysTask.LOOK_UP);
        } else if (pitch >= LOOK_PITCH) {
            progressTask(player, SimonSaysTask.LOOK_DOWN);
        }
    }

    /**
     * Records that a player in the STOP round moved, so they can win once they stay still long enough.
     *
     * @param uuid The UUID of the player.
     * @param location Where the player is now.
     */
    private static void markMoved(UUID uuid, Location location) {
        freezeAnchors.put(uuid, location.clone());
        freezeLastMoves.put(uuid, System.currentTimeMillis());
    }

    /**
     * Determines whether a player has moved too far from where they stood.
     *
     * @param anchor Where the player stood.
     * @param current Where the player is now.
     * @return True if the player moved.
     */
    private static boolean hasMovedFrom(Location anchor, Location current) {
        return !Objects.equals(anchor.getWorld(), current.getWorld()) || anchor.distanceSquared(current) > FREEZE_MOVE_TOLERANCE_SQUARED;
    }

    /**
     * Starts a STOP round on this server: every active player here takes part, and the first of them to move and then
     * stay still long enough wins.
     *
     * @param answer The answer of the round.
     */
    private static void startFreeze(String answer) {
        // A command that starts the round only takes an AFK sender out of AFK a tick later, so enrolling waits for it
        freezeTask = Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> enrollFreezePlayers(answer));
    }

    /**
     * Enrolls every active player on this server in the STOP round, tells the others why they are left out, and
     * starts checking for a winner.
     *
     * @param answer The answer of the round.
     */
    private static void enrollFreezePlayers(String answer) {
        if (!answer.equals(ChatGameUtils.getCurrentAnswer())) {
            return;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isActiveForFreeze(player)) {
                freezeAnchors.put(player.getUniqueId(), player.getLocation());
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "chatgame.simon_freeze_idle")));
            }
        }
        freezeTask = Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), () -> checkFreezeWinner(answer), FREEZE_CHECK_TICKS, FREEZE_CHECK_TICKS);
    }

    /**
     * Determines whether a player may take part in a STOP round, which keeps AFK players from winning it.
     *
     * @param player The player.
     * @return True if the player is not AFK and pressed a key recently.
     */
    private static boolean isActiveForFreeze(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(aranarthPlayer) || AfkUtils.isAfk(aranarthPlayer)) {
            return false;
        }
        AfkLocation afkLocation = aranarthPlayer.getAfkLocation();
        return Objects.isNull(afkLocation) || afkLocation.getSeconds() <= FREEZE_MAX_IDLE_SECONDS;
    }

    /**
     * Wins the STOP round for the first player here who moved and has since stayed still long enough. Players on
     * other servers race through the normal win claim, so the server that started the round picks one winner.
     *
     * @param answer The answer of the round.
     */
    private static void checkFreezeWinner(String answer) {
        if (!answer.equals(ChatGameUtils.getCurrentAnswer())) {
            return;
        }

        long now = System.currentTimeMillis();
        UUID winnerUUID = null;
        long earliestMove = Long.MAX_VALUE;
        for (Map.Entry<UUID, Long> entry : freezeLastMoves.entrySet()) {
            UUID uuid = entry.getKey();
            Player player = Bukkit.getPlayer(uuid);
            Location anchor = freezeAnchors.get(uuid);
            if (Objects.isNull(player) || Objects.isNull(anchor)) {
                continue;
            }
            // Teleports and vehicles move players without a move event, so the position is checked here too
            if (hasMovedFrom(anchor, player.getLocation())) {
                markMoved(uuid, player.getLocation());
                continue;
            }
            if (now - entry.getValue() >= FREEZE_HOLD_MILLIS && entry.getValue() < earliestMove) {
                earliestMove = entry.getValue();
                winnerUUID = uuid;
            }
        }

        if (Objects.isNull(winnerUUID)) {
            return;
        }
        Player winner = Bukkit.getPlayer(winnerUUID);
        if (Objects.nonNull(winner)) {
            ChatGameUtils.claimWin(winner, answer);
        }
    }
}
