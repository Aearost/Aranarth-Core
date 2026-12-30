package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.MonkeyBody;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Fox;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the baby Monkeys that ride on the back of an adult, on the ground as well as up in the trees.
 */
public class MonkeyRideUtils {

    /** Blocks from which a baby can hop on. */
    private static final double HOP_ON_DISTANCE = 1.8;
    /** Blocks past which a baby lost its adult, such as when one of them was teleported. */
    private static final double MAX_DISTANCE = 5;
    /** Where the baby itself is while it rides, compared to the feet of the adult, so that it can be clicked and hit there. */
    private static final double BACK_DISTANCE = 0.43;
    private static final double BACK_HEIGHT = 0.4;
    /** Blocks per tick at which a baby hops off, to the back and up. */
    private static final double HOP_OFF_SPEED = 0.22;
    private static final int MIN_RIDE_TIME = 400; // ticks
    private static final int MAX_RIDE_TIME = 1200; // ticks

    /** Adult - the ride it gives. */
    private static final Map<Fox, Ride> rides = new HashMap<>();
    private static BukkitTask moveTask;

    /**
     * Makes every baby get off, used when the plugin is disabled.
     */
    public static void disable() {
        if (Objects.nonNull(moveTask)) {
            moveTask.cancel();
            moveTask = null;
        }
        rides.values().forEach(MonkeyRideUtils::end);
        rides.clear();
    }

    /**
     * Checks whether a baby is on the back of an adult.
     *
     * @param baby The baby.
     * @return True if it is.
     */
    public static boolean isRiding(Fox baby) {
        for (Ride ride : rides.values()) {
            if (ride.baby.equals(baby)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether a baby could ride an adult right now, wherever the two are.
     *
     * @param adult The adult.
     * @param baby The baby.
     * @return True if neither of them is taken, tied up or out of reach in a tree.
     */
    public static boolean canRide(Fox adult, Fox baby) {
        return isFree(adult) && isFree(baby) && adult.isAdult() && !baby.isAdult() && adult.getWorld().equals(baby.getWorld())
                && !rides.containsKey(adult) && !isRiding(baby) && !MonkeyClimbUtils.isInTree(adult);
    }

    private static boolean isFree(Fox fox) {
        return fox.isValid() && Objects.nonNull(MonkeyClimbUtils.getBody(fox)) && !fox.isLeashed() && !fox.isInsideVehicle();
    }

    /**
     * Lets a baby hop on the back of an adult if it is close enough.
     *
     * @param adult The adult.
     * @param baby The baby.
     * @return True if it hopped on.
     */
    public static boolean hopOn(Fox adult, Fox baby) {
        if (!canRide(adult, baby) || adult.getLocation().distanceSquared(baby.getLocation()) > HOP_ON_DISTANCE * HOP_ON_DISTANCE) {
            return false;
        }

        int endTick = Bukkit.getCurrentTick() + ThreadLocalRandom.current().nextInt(MIN_RIDE_TIME, MAX_RIDE_TIME + 1);
        MonkeyClimbUtils.takeOverMovement(baby);
        Ride ride = new Ride(adult, baby, endTick);
        rides.put(adult, ride);
        move(ride);
        if (Objects.isNull(moveTask)) {
            moveTask = Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), MonkeyRideUtils::moveAll, 1L, 1L);
        }
        return true;
    }

    private static void moveAll() {
        rides.values().removeIf(ride -> {
            if (canContinue(ride)) {
                move(ride);
                return false;
            }
            end(ride);
            return true;
        });
        if (rides.isEmpty()) {
            moveTask.cancel();
            moveTask = null;
        }
    }

    /**
     * Checks that both are still fine, and that it is not time to get off. A baby never gets off in a tree or in the air.
     */
    private static boolean canContinue(Ride ride) {
        Fox adult = ride.adult;
        Fox baby = ride.baby;
        if (!isFree(adult) || !isFree(baby) || baby.isAdult() || !adult.getWorld().equals(baby.getWorld())
                || adult.getLocation().distanceSquared(baby.getLocation()) > MAX_DISTANCE * MAX_DISTANCE || MonkeyClimbUtils.isThrown(baby, ride.speed)) {
            return false;
        }
        return Bukkit.getCurrentTick() < ride.endTick || MonkeyClimbUtils.isClimbing(adult) || !adult.isOnGround();
    }

    private static void move(Ride ride) {
        MonkeyBody adultBody = MonkeyClimbUtils.getBody(ride.adult);
        // Either of them may have got a new body in the meantime
        MonkeyClimbUtils.getBody(ride.baby).setCarrier(adultBody);
        adultBody.setCarrying(true);

        Location location = ride.adult.getLocation();
        float yaw = ride.adult.getBodyYaw();
        Vector back = getBackDirection(yaw).multiply(BACK_DISTANCE).setY(BACK_HEIGHT);
        Vector way = location.toVector().add(back).subtract(ride.baby.getLocation().toVector());
        ride.baby.setVelocity(way);
        ride.baby.setRotation(yaw, 0);
        ride.baby.setBodyYaw(yaw);
        ride.baby.setFallDistance(0);
        ride.speed = way.length();
    }

    private static Vector getBackDirection(float yaw) {
        double radians = Math.toRadians(yaw);
        return new Vector(Math.sin(radians), 0, -Math.cos(radians));
    }

    /**
     * Lets the baby hop off to the back, unless something threw it off.
     */
    private static void end(Ride ride) {
        Fox baby = ride.baby;
        MonkeyBody babyBody = MonkeyClimbUtils.getBody(baby);
        if (Objects.nonNull(babyBody)) {
            babyBody.setCarrier(null);
        }
        MonkeyBody adultBody = MonkeyClimbUtils.getBody(ride.adult);
        if (Objects.nonNull(adultBody)) {
            adultBody.setCarrying(false);
        }

        boolean isThrown = MonkeyClimbUtils.isThrown(baby, ride.speed);
        MonkeyClimbUtils.restoreMovement(baby);
        if (baby.getWorld().hasCollisionsIn(baby.getBoundingBox()) && ride.adult.isValid() && ride.adult.getWorld().equals(baby.getWorld())) {
            // The adult stands with its back to a wall
            baby.teleport(ride.adult.getLocation());
        }
        MonkeyClimbUtils.freeFromBlocks(baby);
        if (!isThrown) {
            baby.setVelocity(getBackDirection(ride.adult.getBodyYaw()).setY(1).multiply(HOP_OFF_SPEED));
        }
    }

    /**
     * Represents a baby on the back of an adult.
     */
    private static class Ride {

        private final Fox adult;
        private final Fox baby;
        private final int endTick;
        /** Blocks per tick that the baby moves along with the adult. */
        private double speed;

        private Ride(Fox adult, Fox baby, int endTick) {
            this.adult = adult;
            this.baby = baby;
            this.endTick = endTick;
        }
    }
}
