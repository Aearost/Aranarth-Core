package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HappyGhast;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Handles how a ridden Flying Bison switches between walking and flying, which its rider does by double-tapping jump.
 */
public class FlyingBisonUtils {

    /** The frog variant of its minimap marker, and the name of its icon. */
    public static final String MARKER_NAME = "flying_bison";

    private static final int DOUBLE_TAP_TICKS = 7;
    /** Long enough for the client's own message on how to dismount to fade. */
    private static final int HINT_DELAY_TICKS = 70;
    private static final int TAKEOFF_TICKS = 8;
    private static final double TAKEOFF_SPEED = 0.4;
    /** The share of its flying speed that the bison walks at. */
    private static final double WALK_SPEED_SHARE = 0.4;
    /** Pushes the bison onto the ground, which also lets it step up and down blocks. */
    private static final double GROUND_PULL = 0.4;
    private static final double GRAVITY = 0.06;
    private static final double MAX_FALL_SPEED = 0.9;
    private static final double SWIM_UP_SPEED = 0.08;
    /** Blocks above the feet from which the bison floats instead of wading. */
    private static final double FLOAT_DEPTH = 1.6;
    /** Blocks below the feet within which the bison counts as standing. */
    private static final double GROUND_REACH = 0.6;

    /** Bison UUID - its current ride. */
    private static final Map<UUID, Ride> rides = new HashMap<>();

    /**
     * Starts a ride, on foot if the bison is on the ground and in flight if it is in the air.
     *
     * @param bison The Happy Ghast that is ridden.
     * @param rider The player who steers it.
     */
    public static void startRide(HappyGhast bison, Player rider) {
        bison.setAware(true);
        Ride ride = new Ride();
        ride.isWalking = isNearGround(bison);
        rides.put(bison.getUniqueId(), ride);
        if (!ride.isWalking) {
            return;
        }

        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (rides.get(bison.getUniqueId()) == ride && ride.isWalking && bison.equals(rider.getVehicle())) {
                sendActionBar(rider, "mount.bison_takeoff_hint");
            }
        }, HINT_DELAY_TICKS);
    }

    /**
     * Ends the ride of a bison. One that was walking stays where it stands instead of floating away.
     *
     * @param bisonUuid The UUID of the bison.
     */
    public static void endRide(UUID bisonUuid) {
        Ride ride = rides.remove(bisonUuid);
        if (Objects.isNull(ride)) {
            return;
        }

        ride.cancelTap();
        if (ride.isWalking && Bukkit.getEntity(bisonUuid) instanceof HappyGhast bison && isNearGround(bison)) {
            bison.setAware(false);
        }
    }

    /**
     * Handles the rider pressing jump: a second press soon after the first one takes off or lands, and a press that
     * is not followed by another one runs the given action.
     *
     * @param bison The bison.
     * @param rider The player who steers it.
     * @param singleTapAction What a single press does.
     */
    public static void pressJump(LivingEntity bison, Player rider, Runnable singleTapAction) {
        Ride ride = rides.get(bison.getUniqueId());
        // Every other key that is pressed while jump is held repeats the input
        if (Objects.isNull(ride) || ride.isJumpHeld) {
            return;
        }

        ride.isJumpHeld = true;
        if (Objects.nonNull(ride.pendingTap)) {
            ride.cancelTap();
            toggleFlight(ride, rider);
            return;
        }

        ride.pendingTap = Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            ride.pendingTap = null;
            if (bison.isValid() && bison.equals(rider.getVehicle())) {
                singleTapAction.run();
            }
        }, DOUBLE_TAP_TICKS);
    }

    private static void toggleFlight(Ride ride, Player rider) {
        ride.isWalking = !ride.isWalking;
        ride.fallSpeed = 0;
        ride.takeoffTicks = ride.isWalking ? 0 : TAKEOFF_TICKS;
        sendActionBar(rider, ride.isWalking ? "mount.bison_landing" : "mount.bison_takeoff");
    }

    private static void sendActionBar(Player player, String langKey) {
        player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(Lang.getFor(player, langKey))));
    }

    /**
     * Handles the rider letting go of jump.
     *
     * @param bisonUuid The UUID of the bison.
     */
    public static void releaseJump(UUID bisonUuid) {
        Ride ride = rides.get(bisonUuid);
        if (Objects.nonNull(ride)) {
            ride.isJumpHeld = false;
        }
    }

    /**
     * Provides whether the bison is being ridden on foot, which includes coming down to land.
     *
     * @param bisonUuid The UUID of the bison.
     * @return True if it walks, or false if it flies or is not ridden.
     */
    public static boolean isWalking(UUID bisonUuid) {
        Ride ride = rides.get(bisonUuid);
        return Objects.nonNull(ride) && ride.isWalking;
    }

    /**
     * Provides the velocity of a ridden bison for this tick.
     *
     * @param bison The bison.
     * @param flight The velocity it would fly at, which follows where the rider looks.
     * @param walk The horizontal velocity towards where the rider steers, at full flying speed.
     * @return The velocity.
     */
    public static Vector getVelocity(LivingEntity bison, Vector flight, Vector walk) {
        Ride ride = rides.get(bison.getUniqueId());
        if (Objects.isNull(ride)) {
            return flight;
        }
        if (!ride.isWalking) {
            if (ride.takeoffTicks > 0) {
                ride.takeoffTicks--;
                return flight.clone().setY(Math.max(flight.getY(), TAKEOFF_SPEED));
            }
            return flight;
        }

        return walk.clone().multiply(WALK_SPEED_SHARE).setY(getWalkingVerticalSpeed(ride, bison));
    }

    private static double getWalkingVerticalSpeed(Ride ride, LivingEntity bison) {
        if (bison.getLocation().add(0, FLOAT_DEPTH, 0).getBlock().isLiquid()) {
            ride.fallSpeed = 0;
            return SWIM_UP_SPEED;
        }
        if (isNearGround(bison)) {
            ride.fallSpeed = GROUND_PULL;
            return -GROUND_PULL;
        }

        ride.fallSpeed = Math.min(MAX_FALL_SPEED, ride.fallSpeed + GRAVITY);
        return -ride.fallSpeed;
    }

    /**
     * Provides whether there is something to stand on right below any part of the bison, as it is 4 blocks wide.
     *
     * @param bison The bison.
     * @return True if the bison is on or just above the ground.
     */
    public static boolean isNearGround(Entity bison) {
        BoundingBox box = bison.getBoundingBox();
        // Stops short of the feet, as the bison would otherwise collide with itself
        return bison.getWorld().hasCollisionsIn(new BoundingBox(box.getMinX() + 0.05, box.getMinY() - GROUND_REACH, box.getMinZ() + 0.05,
                box.getMaxX() - 0.05, box.getMinY() - 0.01, box.getMaxZ() - 0.05));
    }

    /**
     * Represents what a ridden bison is doing.
     */
    private static class Ride {

        private boolean isWalking;
        private boolean isJumpHeld;
        private double fallSpeed;
        private int takeoffTicks;
        /** The first press of jump while a second one may still follow, or null. */
        private BukkitTask pendingTap;

        private void cancelTap() {
            if (Objects.nonNull(pendingTap)) {
                pendingTap.cancel();
                pendingTap = null;
            }
        }
    }
}
