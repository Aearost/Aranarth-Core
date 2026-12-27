package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.BendingMotion;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemSwingAnimation;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSwingAnimation;
import com.projectkorra.projectkorra.ability.CoreAbility;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CrossbowMeta;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the arm motions players make while bending, such as a slam when the ground is torn open. The motions are only shown on
 * the clients and work with any item, or none, in the hands.
 * <p>
 * The game ignores a swing that starts during the first half of another. The motion of an ability fired with a left-click
 * is therefore held back until the click's own swing comes in, and shown to the other players in its place.
 * <p>
 * The game can also only swing one arm at a time. For a slam with both, the other players briefly see the player with an
 * invisible loaded crossbow, which holds both arms out to where they look, while they look up and then down.
 */
public class BendingMotionUtils {

    /** Alternating motions start with the main hand again after this long without one. */
    private static final int ALTERNATE_RESET_TICKS = 60;
    /** Ticks that the normal swing of a left-click lasts. */
    private static final int CLICK_SWING_TICKS = 6;
    /** The pitch the player seems to look at in each step of a double slam, which the arms follow. */
    private static final float[] DOUBLE_SLAM_PITCHES = {-80, -80, -10, 60, 60};
    /** Ticks between two steps, which is how long clients take to turn a player to a new pitch. */
    private static final int DOUBLE_SLAM_STEP_TICKS = 2;

    /** Player UUID - the motion they make once their last swing has made room for it. */
    private static final Map<UUID, PendingMotion> pendingMotions = new HashMap<>();
    /** Player UUID - the timing of their last swing. */
    private static final Map<UUID, LastSwing> lastSwings = new HashMap<>();
    /** Player UUID - their last alternating motion. */
    private static final Map<UUID, LastAlternation> lastAlternations = new HashMap<>();
    /** UUIDs of the players who are in the middle of a double slam. */
    private static final Set<UUID> doubleSlamPlayers = new HashSet<>();
    /** Paths in abilities.yml that were already warned about having an unknown motion. */
    private static final Set<String> warnedPaths = new HashSet<>();

    /**
     * Makes the player of the ability move their arms as set by the ability's {@code Motion} in abilities.yml. Does
     * nothing if the ability was prevented from starting.
     *
     * @param ability The ability.
     */
    public static void play(CoreAbility ability) {
        BendingMotion motion = getMotion(ability.getName() + ".Motion");
        if (motion == BendingMotion.NONE || !ability.isStarted()) {
            return;
        }

        Player player = ability.getPlayer();
        UUID uuid = player.getUniqueId();
        if (Objects.isNull(pendingMotions.put(uuid, new PendingMotion(motion, true)))) {
            schedulePending(player, motion);
        }
    }

    /**
     * Keeps the player of the ability moving as set by the ability's {@code ChannelMotion} in abilities.yml. Called on every
     * tick the ability is channeled, and starts the motion again each time the last swing has ended.
     * <p>
     * The player does not see it themselves, as an empty hand would keep punching on their own screen.
     *
     * @param ability The ability.
     */
    public static void playChannel(CoreAbility ability) {
        Player player = ability.getPlayer();
        UUID uuid = player.getUniqueId();
        LastSwing last = lastSwings.get(uuid);
        if (pendingMotions.containsKey(uuid) || (Objects.nonNull(last) && Bukkit.getCurrentTick() < last.endTick())) {
            return;
        }

        BendingMotion motion = getMotion(ability.getName() + ".ChannelMotion");
        if (motion != BendingMotion.NONE) {
            show(player, motion, false);
        }
    }

    private static void schedulePending(Player player, BendingMotion motion) {
        int delay = Math.max(1, getBlockedTicks(player.getUniqueId(), motion));
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> showPending(player), delay);
    }

    /**
     * Provides the ticks until the player's last swing has made room for the motion. Clients ignore a new swing during the
     * first half of another, and do not hold a crossbow out until the last swing has ended.
     */
    private static int getBlockedTicks(UUID uuid, BendingMotion motion) {
        LastSwing last = lastSwings.get(uuid);
        if (Objects.isNull(last)) {
            return 0;
        }
        int readyTick = motion.getHandOrder() == BendingMotion.HandOrder.TOGETHER ? last.endTick() + 1 : last.freeTick();
        return readyTick - Bukkit.getCurrentTick();
    }

    private static void rememberSwing(UUID uuid, int durationTicks) {
        int currentTick = Bukkit.getCurrentTick();
        lastSwings.put(uuid, new LastSwing(currentTick + getFirstHalfTicks(durationTicks), currentTick + durationTicks));
    }

    /**
     * Provides the length of the first half of a swing, with a tick to spare for lag.
     */
    private static int getFirstHalfTicks(int durationTicks) {
        return durationTicks / 2 + 2;
    }

    private static BendingMotion getMotion(String path) {
        String name = AbilityConfig.getString(path);
        try {
            return BendingMotion.valueOf(name);
        } catch (IllegalArgumentException e) {
            if (warnedPaths.add(path)) {
                AranarthCore.getInstance().getLogger().warning("Unknown motion '" + name + "' at " + path + " in abilities.yml");
            }
            return BendingMotion.NONE;
        }
    }

    private static void showPending(Player player) {
        UUID uuid = player.getUniqueId();
        PendingMotion pending = pendingMotions.get(uuid);
        if (Objects.isNull(pending) || !player.isOnline()) {
            return;
        }
        // Another swing or motion may have started since
        if (getBlockedTicks(uuid, pending.motion()) > 0) {
            schedulePending(player, pending.motion());
            return;
        }
        pendingMotions.remove(uuid);
        show(player, pending.motion(), pending.isShownToSelf());
    }

    /**
     * Shows the motion of the ability a left-click fired in place of the click's own swing. A swing that was already
     * replaced, such as by a pair of relics, is left as it is.
     *
     * @param e The event.
     */
    public static void handleArmSwing(PlayerArmSwingEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = e.getPlayer();
        UUID uuid = player.getUniqueId();
        PendingMotion pending = pendingMotions.get(uuid);
        // Any other swing would drop the arms halfway through the slam
        if (Objects.isNull(pending) && doubleSlamPlayers.contains(uuid)) {
            if (!e.isCancelled()) {
                e.setCancelled(true);
                player.resetCooldown();
            }
            return;
        }
        if (Objects.isNull(pending) || e.isCancelled()) {
            pendingMotions.remove(uuid);
            rememberSwing(uuid, CLICK_SWING_TICKS);
            return;
        }

        e.setCancelled(true);
        // The cancelled swing would have restarted the attack recharge
        player.resetCooldown();
        // The player's own client already shows its punch
        if (getBlockedTicks(uuid, pending.motion()) > 0) {
            pendingMotions.put(uuid, new PendingMotion(pending.motion(), false));
            return;
        }
        pendingMotions.remove(uuid);
        show(player, pending.motion(), false);
    }

    private static void show(Player player, BendingMotion motion, boolean isShownToSelf) {
        if (motion.getHandOrder() == BendingMotion.HandOrder.TOGETHER) {
            startDoubleSlam(player, motion, isShownToSelf);
            return;
        }

        boolean isOffHandFirst = motion.getHandOrder() == BendingMotion.HandOrder.ALTERNATING && isOffHandNext(player.getUniqueId());
        swing(player, motion, isOffHandFirst ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, isShownToSelf);
        if (motion.getHandOrder() != BendingMotion.HandOrder.BOTH) {
            return;
        }

        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (player.isOnline()) {
                swing(player, motion, InteractionHand.OFF_HAND, true);
            }
        }, getFirstHalfTicks(motion.getDurationTicks()));
    }

    private static void startDoubleSlam(Player player, BendingMotion motion, boolean isShownToSelf) {
        UUID uuid = player.getUniqueId();
        int endTick = Bukkit.getCurrentTick() + DOUBLE_SLAM_PITCHES.length * DOUBLE_SLAM_STEP_TICKS;
        lastSwings.put(uuid, new LastSwing(endTick, endTick));
        doubleSlamPlayers.add(uuid);
        if (isShownToSelf) {
            sendSwing(player, player, InteractionHand.MAIN_HAND, new ItemSwingAnimation(motion.getType(), motion.getDurationTicks()));
        }
        showDoubleSlamStep(player, getInvisibleCrossbow(), 0);
    }

    /**
     * Shows the given step of a double slam to the other players, or what the player really holds and looks at once it is over.
     */
    private static void showDoubleSlamStep(Player player, ItemStack crossbow, int step) {
        if (!player.isOnline()) {
            return;
        }

        boolean isOver = step >= DOUBLE_SLAM_PITCHES.length;
        ItemStack heldItem = isOver ? player.getInventory().getItemInMainHand() : crossbow;
        float pitch = isOver ? player.getPitch() : DOUBLE_SLAM_PITCHES[step];
        for (Player viewer : player.getTrackedBy()) {
            viewer.sendEquipmentChange(player, EquipmentSlot.HAND, heldItem);
            PacketEvents.getAPI().getPlayerManager().sendPacket(viewer,
                    new WrapperPlayServerEntityRotation(player.getEntityId(), player.getYaw(), pitch, player.isOnGround()));
        }
        if (isOver) {
            doubleSlamPlayers.remove(player.getUniqueId());
            return;
        }

        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> showDoubleSlamStep(player, crossbow, step + 1), DOUBLE_SLAM_STEP_TICKS);
    }

    private static ItemStack getInvisibleCrossbow() {
        ItemStack crossbow = new ItemStack(Material.CROSSBOW);
        CrossbowMeta meta = (CrossbowMeta) crossbow.getItemMeta();
        meta.addChargedProjectile(new ItemStack(Material.ARROW));
        meta.setItemModel(NamespacedKey.minecraft("air"));
        crossbow.setItemMeta(meta);
        return crossbow;
    }

    /**
     * Determines which hand makes the player's next alternating motion, and remembers it for the one after.
     */
    private static boolean isOffHandNext(UUID uuid) {
        int currentTick = Bukkit.getCurrentTick();
        LastAlternation last = lastAlternations.get(uuid);
        boolean isOffHand = Objects.nonNull(last) && !last.isOffHand() && currentTick - last.tick() < ALTERNATE_RESET_TICKS;
        lastAlternations.put(uuid, new LastAlternation(isOffHand, currentTick));
        return isOffHand;
    }

    private static void swing(Player player, BendingMotion motion, InteractionHand hand, boolean isShownToSelf) {
        rememberSwing(player.getUniqueId(), motion.getDurationTicks());
        ItemSwingAnimation animation = new ItemSwingAnimation(motion.getType(), motion.getDurationTicks());
        for (Player viewer : player.getTrackedBy()) {
            sendSwing(viewer, player, hand, animation);
        }
        if (isShownToSelf) {
            sendSwing(player, player, hand, animation);
        }
    }

    private static void sendSwing(Player viewer, Player player, InteractionHand hand, ItemSwingAnimation animation) {
        // Every viewer needs a packet of their own, as a sent one can not be sent again
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, new WrapperPlayServerSwingAnimation(player.getEntityId(), hand, animation));
    }

    /**
     * Forgets the motions of a player who leaves.
     *
     * @param player The player.
     */
    public static void handleQuit(Player player) {
        pendingMotions.remove(player.getUniqueId());
        lastSwings.remove(player.getUniqueId());
        lastAlternations.remove(player.getUniqueId());
        doubleSlamPlayers.remove(player.getUniqueId());
    }

    /**
     * Represents a motion that is about to be shown.
     *
     * @param motion The motion.
     * @param isShownToSelf True if the player sees it as well.
     */
    private record PendingMotion(BendingMotion motion, boolean isShownToSelf) {
    }

    /**
     * Represents the timing of the last swing of a player.
     *
     * @param freeTick The server tick from which a new swing can take its place.
     * @param endTick The server tick on which it ends.
     */
    private record LastSwing(int freeTick, int endTick) {
    }

    /**
     * Represents the last alternating motion of a player.
     *
     * @param isOffHand True if the off-hand made it.
     * @param tick The server tick it was made on.
     */
    private record LastAlternation(boolean isOffHand, int tick) {
    }
}
