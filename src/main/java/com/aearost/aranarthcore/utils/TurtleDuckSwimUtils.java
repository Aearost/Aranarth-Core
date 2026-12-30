package com.aearost.aranarthcore.utils;

import io.papermc.paper.block.fluid.FluidData;
import org.bukkit.Bukkit;
import org.bukkit.Fluid;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Chicken;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Handles how Turtle Ducks move on the water: they sit on its surface, paddle to where they want to go, and ducklings follow the path that
 * their mother swam. Only gentle pushes are added to their own movement, so bumps, knockback and bending still move them.
 */
public class TurtleDuckSwimUtils {

    private static final long MOVE_PERIOD = 2L; // ticks
    /** How deep they sit in the water, in blocks. */
    private static final double ADULT_DRAUGHT = 0.22;
    private static final double BABY_DRAUGHT = 0.1;
    /** The fastest they rise by themselves. Anything faster is a push or a hop onto the shore. */
    private static final double MAX_RISE = 0.2;
    private static final double MAX_SINK = 0.1;
    /** Blocks per tick from which something else threw them, which they do not paddle against. */
    private static final double THROW_SPEED = 0.35;
    /** The share of its own speed that a duck takes on every time, and how much the water slows it down in between. */
    private static final double PADDLE_SHARE = 0.4;
    private static final double DRAG_COMPENSATION = 1.71;
    /** The most blocks per tick a duckling paddles to keep up. */
    private static final double FOLLOW_SPEED = 0.2;
    private static final double MAX_TURN = 20; // degrees
    private static final double ARRIVAL_DISTANCE = 0.3;

    /** Blocks between two points of the path that a mother leaves behind, and how many of them there are at most. */
    private static final double TRAIL_STEP = 0.25;
    private static final int TRAIL_LENGTH = 32;
    /** Points of that path between a mother and her first duckling, and between two ducklings. */
    private static final int FIRST_GAP = 4;
    private static final int NEXT_GAP = 2;

    /** Loaded Turtle Duck - how it moves. */
    private static final Map<Chicken, Motion> motions = new HashMap<>();
    private static BukkitTask moveTask;

    /**
     * Starts moving the Turtle Ducks that are on the water.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        moveTask = Bukkit.getScheduler().runTaskTimer(plugin, TurtleDuckSwimUtils::moveAll, MOVE_PERIOD, MOVE_PERIOD);
    }

    /**
     * Stops moving the Turtle Ducks.
     */
    public static void disable() {
        if (Objects.nonNull(moveTask)) {
            moveTask.cancel();
            moveTask = null;
        }
        motions.clear();
    }

    /**
     * Forgets a Turtle Duck that is gone.
     *
     * @param duck The Turtle Duck.
     */
    static void forget(Chicken duck) {
        motions.remove(duck);
    }

    /**
     * Keeps track of a Turtle Duck, so that it floats.
     *
     * @param duck The Turtle Duck.
     */
    static void track(Chicken duck) {
        motions.computeIfAbsent(duck, key -> new Motion());
    }

    /**
     * Makes a Turtle Duck paddle in a straight line once it is on the water.
     *
     * @param duck The Turtle Duck.
     * @param goal Where it goes, or null to let it drift.
     * @param speed Blocks per tick.
     */
    static void swimTo(Chicken duck, Location goal, double speed) {
        Motion motion = motions.get(duck);
        if (Objects.nonNull(motion)) {
            motion.goal = goal;
            motion.speed = speed;
            motion.mother = null;
        }
    }

    /**
     * Makes a duckling paddle along in the row behind its mother.
     *
     * @param duckling The duckling.
     * @param mother The mother.
     * @param place How many ducklings are in front of it.
     */
    static void follow(Chicken duckling, Chicken mother, int place) {
        Motion motion = motions.get(duckling);
        if (Objects.nonNull(motion)) {
            motion.mother = mother;
            motion.place = place;
        }
    }

    /**
     * Checks whether a Turtle Duck is on its way to somewhere on the water.
     *
     * @param duck The Turtle Duck.
     * @return True if it did not arrive yet.
     */
    static boolean isPaddling(Chicken duck) {
        Motion motion = motions.get(duck);
        return Objects.nonNull(motion) && Objects.nonNull(motion.goal);
    }

    /**
     * Checks whether a Turtle Duck floats on water that is deep enough.
     *
     * @param duck The Turtle Duck.
     * @return True if it is on the water.
     */
    static boolean isSwimming(Chicken duck) {
        Motion motion = motions.get(duck);
        return Objects.nonNull(motion) && motion.isSwimming;
    }

    /**
     * Provides the place of a duckling in the row behind its mother, on the path that she took.
     *
     * @param mother The mother.
     * @param place How many ducklings are in front of it.
     * @return The location, or null if she has not moved that far yet.
     */
    static Location getPlaceInRow(Chicken mother, int place) {
        Motion motion = motions.get(mother);
        if (Objects.isNull(motion)) {
            return null;
        }
        int index = motion.trail.size() - FIRST_GAP - NEXT_GAP * place;
        return index < 0 ? null : motion.trail.get(index).clone();
    }

    /**
     * Finds the surface of the water at a location, looking up from it.
     *
     * @param location The location.
     * @return The height of the surface, or NaN if there is no water.
     */
    static double findSurface(Location location) {
        Block block = location.getBlock();
        if (!hasWater(block)) {
            return Double.NaN;
        }
        // Any deeper than this and it only has to keep rising
        for (int i = 0; i < 4 && hasWater(block.getRelative(BlockFace.UP)); i++) {
            block = block.getRelative(BlockFace.UP);
        }
        Location top = block.getLocation();
        FluidData fluid = top.getWorld().getFluidData(top);
        return top.getY() + fluid.computeHeight(top);
    }

    private static boolean hasWater(Block block) {
        Fluid fluid = block.getWorld().getFluidData(block.getLocation()).getFluidType();
        return fluid == Fluid.WATER || fluid == Fluid.FLOWING_WATER;
    }

    private static void moveAll() {
        Iterator<Map.Entry<Chicken, Motion>> iterator = motions.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Chicken, Motion> entry = iterator.next();
            Chicken duck = entry.getKey();
            if (!duck.isValid()) {
                iterator.remove();
                continue;
            }
            Motion motion = entry.getValue();
            if (duck.isAdult()) {
                extendTrail(duck.getLocation(), motion.trail);
            }
            move(duck, motion);
        }
    }

    private static void extendTrail(Location location, List<Location> trail) {
        if (!trail.isEmpty()) {
            Location last = trail.getLast();
            double distance = last.getWorld().equals(location.getWorld()) ? last.distance(location) : Double.MAX_VALUE;
            if (distance < TRAIL_STEP) {
                return;
            }
            // Nothing can follow a path through a teleport
            if (distance > TRAIL_STEP * 8) {
                trail.clear();
            }
        }
        trail.add(location);
        if (trail.size() > TRAIL_LENGTH) {
            trail.removeFirst();
        }
    }

    /**
     * Keeps a Turtle Duck on the surface and pushes it a little towards its goal.
     */
    private static void move(Chicken duck, Motion motion) {
        Location location = duck.getLocation();
        double surface = duck.isInsideVehicle() ? Double.NaN : findSurface(location);
        // It may have bobbed just above the water
        if (Double.isNaN(surface) && motion.isSwimming && !duck.isOnGround()) {
            surface = findSurface(location.clone().subtract(0, 0.25, 0));
        }
        double height = surface - (duck.isAdult() ? ADULT_DRAUGHT : BABY_DRAUGHT);
        // In a puddle it stands on the ground
        motion.isSwimming = !Double.isNaN(surface) && !(duck.isOnGround() && height < location.getY() + 0.05);
        if (!motion.isSwimming) {
            return;
        }

        Vector velocity = duck.getVelocity();
        Vector changed = velocity.clone();
        if (velocity.getY() <= MAX_RISE) {
            changed.setY(Math.clamp((height - location.getY()) * 0.4, -MAX_SINK, MAX_RISE));
        }
        if (Math.hypot(velocity.getX(), velocity.getZ()) < THROW_SPEED) {
            paddle(duck, motion, location, changed);
        }
        // Every change is sent to the players around it, so a duck that lies still is left alone
        if (changed.distanceSquared(velocity) > 0.00005) {
            duck.setVelocity(changed);
        }
    }

    private static void paddle(Chicken duck, Motion motion, Location location, Vector velocity) {
        boolean isFollowing = Objects.nonNull(motion.mother);
        if (isFollowing) {
            motion.goal = getPlaceInRow(motion.mother, motion.place);
            motion.speed = FOLLOW_SPEED;
        }
        Vector way = new Vector();
        if (Objects.nonNull(motion.goal) && motion.goal.getWorld().equals(location.getWorld())) {
            way = motion.goal.toVector().subtract(location.toVector()).setY(0);
            double distance = way.length();
            if (distance < ARRIVAL_DISTANCE) {
                motion.goal = null;
                way.zero();
            } else {
                // Slows down on the last part, but stays close behind its mother
                way.multiply(Math.min(motion.speed, distance * (isFollowing ? 0.3 : 0.15)) / distance);
                turnTowards(duck, location, way);
            }
        }
        velocity.setX(velocity.getX() * (1 - PADDLE_SHARE) + way.getX() * PADDLE_SHARE * DRAG_COMPENSATION);
        velocity.setZ(velocity.getZ() * (1 - PADDLE_SHARE) + way.getZ() * PADDLE_SHARE * DRAG_COMPENSATION);
    }

    private static void turnTowards(Chicken duck, Location location, Vector way) {
        float wantedYaw = (float) Math.toDegrees(Math.atan2(-way.getX(), way.getZ()));
        float bodyYaw = duck.getBodyYaw();
        double turn = Math.clamp(Location.normalizeYaw(wantedYaw - bodyYaw), -MAX_TURN, MAX_TURN);
        float yaw = Location.normalizeYaw(bodyYaw + (float) turn);
        duck.setBodyYaw(yaw);
        duck.setRotation(yaw, location.getPitch());
    }

    /**
     * Represents how a Turtle Duck moves while it is loaded.
     */
    private static class Motion {

        /** The path that an adult took last, from old to new. */
        private final List<Location> trail = new ArrayList<>();
        /** The mother that a duckling swims behind, or null. */
        private Chicken mother;
        private int place;
        private Location goal;
        private double speed;
        private boolean isSwimming;
    }
}
