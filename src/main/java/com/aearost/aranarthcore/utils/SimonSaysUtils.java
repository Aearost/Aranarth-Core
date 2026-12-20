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

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles the Simon Says chat game: counting the actions Simon asks for, and the STOP round where every active player
 * who stays still is rewarded.
 */
public class SimonSaysUtils {

    /** The share of the rank reward that each player who stays still in a STOP round earns. */
    private static final double FREEZE_REWARD_SHARE = 0.5;
    /** How long a STOP round lasts, in ticks. */
    private static final int FREEZE_TICKS = 100;
    /** Players idle for longer than this many seconds when a STOP round starts cannot earn from it. */
    private static final int FREEZE_MAX_IDLE_SECONDS = 60;
    /** How far a player may drift during a STOP round before counting as moved, squared (0.2 blocks). */
    private static final double FREEZE_MOVE_TOLERANCE_SQUARED = 0.04;
    /** How far up or down a player must look for the look tasks, in degrees of pitch. */
    private static final float LOOK_PITCH = 80F;

    private static final Random random = new Random();
    /** Player UUID - how many times they have done the current task. */
    private static final Map<UUID, Integer> taskProgress = new ConcurrentHashMap<>();
    /** Player UUID - where they stood when the current STOP round started, for players still in it. */
    private static final Map<UUID, Location> frozenPlayers = new ConcurrentHashMap<>();
    /** Enrolls the players in a STOP round, then rewards the ones who stayed still once it ends. */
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
     * Determines whether a round is a STOP round, which rewards every player who stays still instead of timing out.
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
        frozenPlayers.clear();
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
     * Handles a player moving during a Simon Says round: looking up or down for the look tasks, or leaving a STOP
     * round by moving.
     *
     * @param e The event.
     */
    public static void handleMove(PlayerMoveEvent e) {
        Player player = e.getPlayer();
        if (!frozenPlayers.isEmpty() && e.hasChangedPosition()) {
            Location start = frozenPlayers.get(player.getUniqueId());
            if (Objects.nonNull(start) && hasMovedFrom(start, e.getTo()) && Objects.nonNull(frozenPlayers.remove(player.getUniqueId()))) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "chatgame.simon_freeze_moved")));
                ChatGameUtils.playFailSound(player);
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
     * Determines whether a player has moved too far from where they stood when a STOP round started.
     *
     * @param start Where the player stood when the round started.
     * @param current Where the player is now.
     * @return True if the player moved.
     */
    private static boolean hasMovedFrom(Location start, Location current) {
        return !Objects.equals(start.getWorld(), current.getWorld()) || start.distanceSquared(current) > FREEZE_MOVE_TOLERANCE_SQUARED;
    }

    /**
     * Starts a STOP round on this server: every active player here is in until they move, and when the round ends the
     * players still in are rewarded.
     *
     * @param answer The answer of the round.
     */
    private static void startFreeze(String answer) {
        // A command that starts the round only takes an AFK sender out of AFK a tick later, so enrolling waits for it
        freezeTask = Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> enrollFreezePlayers(answer));
    }

    /**
     * Enrolls every active player on this server in the STOP round, tells the others why they are left out, and
     * schedules the end of the round.
     *
     * @param answer The answer of the round.
     */
    private static void enrollFreezePlayers(String answer) {
        if (!answer.equals(ChatGameUtils.getCurrentAnswer())) {
            return;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isActiveForFreeze(player)) {
                frozenPlayers.put(player.getUniqueId(), player.getLocation());
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "chatgame.simon_freeze_idle")));
            }
        }
        freezeTask = Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> endFreeze(answer), FREEZE_TICKS);
    }

    /**
     * Determines whether a player may take part in a STOP round, which keeps AFK players from earning by standing
     * still.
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
     * Ends a STOP round on this server and rewards the players here who stayed still. Each server rewards its own
     * players, so no message is sent across the network.
     *
     * @param expectedAnswer The answer of the round that ended.
     */
    private static void endFreeze(String expectedAnswer) {
        // Ending the round clears the tracked players, so they are copied first
        Map<UUID, Location> stillPlayers = new HashMap<>(frozenPlayers);
        freezeTask = null;
        if (!ChatGameUtils.finishFreezeRound(expectedAnswer)) {
            return;
        }

        for (Map.Entry<UUID, Location> entry : stillPlayers.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            // Teleports do not fire a move event, so the position is checked once more
            if (Objects.isNull(player) || hasMovedFrom(entry.getValue(), player.getLocation())) {
                continue;
            }

            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(entry.getKey());
            double reward = ChatGameUtils.getRankReward(aranarthPlayer) * FREEZE_REWARD_SHARE;
            ChatGameUtils.payReward(player, aranarthPlayer, reward);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "chatgame.simon_freeze_win", "reward", ChatGameUtils.formatMoney(reward))));
            ChatGameUtils.playWinSound(player);
        }
    }
}
