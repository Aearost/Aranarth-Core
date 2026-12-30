package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.objects.FlyingBoarBody;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Pig;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Lets the Flying Boars glide down instead of falling. Their own movement is only nudged a little every tick, so blocks still stop them and
 * anything that pushes or throws them still works.
 */
public class FlyingBoarGlideUtils {

    /** Blocks that have to be free under a falling Flying Boar for it to open its wings. */
    private static final double MIN_DROP = 2;
    private static final double GLIDE_SPEED = 0.26; // blocks per tick
    private static final double SINK_SPEED = 0.16; // blocks per tick
    /** How much faster it gets every tick, and how much the wings catch of a fall. */
    private static final double ACCELERATION = 0.06;
    private static final double LIFT = 0.14;
    /** Blocks per tick above its own speed from which something else threw it, which it does not steer against. */
    private static final double THROW_SPEED = 0.15;
    private static final double MAX_TURN = 9; // degrees

    private static final int COURSE_PERIOD = 5; // ticks
    /** Degrees it may turn away from where it is headed, in the order in which it looks. */
    private static final int[] COURSE_TURNS = {0, 25, -25, 50, -50, 80, -80, 120, -120, 180};
    /** Blocks ahead that have to be free, and where it looks at the ground it would land on. */
    private static final double CLEAR_DISTANCE = 1.5;
    private static final double LANDING_DISTANCE = 5;
    private static final int MAX_LANDING_DEPTH = 40;
    private static final Set<Material> HARMFUL_GROUND = Set.of(Material.LAVA, Material.FIRE, Material.SOUL_FIRE, Material.MAGMA_BLOCK,
            Material.CACTUS, Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.SWEET_BERRY_BUSH, Material.POWDER_SNOW, Material.WITHER_ROSE);

    /** Loaded Flying Boar - its flight. */
    private static final Map<Pig, Flight> flights = new HashMap<>();

    /**
     * Forgets every flight.
     */
    static void disable() {
        flights.clear();
    }

    /**
     * Keeps track of a Flying Boar, so that it glides.
     *
     * @param boar The Flying Boar.
     */
    static void track(Pig boar) {
        flights.computeIfAbsent(boar, key -> new Flight());
    }

    /**
     * Checks whether a Flying Boar is in the air with its wings open.
     *
     * @param boar The Flying Boar.
     * @return True if it glides.
     */
    static boolean isGliding(Pig boar) {
        Flight flight = flights.get(boar);
        return Objects.nonNull(flight) && flight.isGliding;
    }

    /**
     * Moves every Flying Boar that is in the air by one tick.
     */
    static void moveAll() {
        Iterator<Map.Entry<Pig, Flight>> iterator = flights.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Pig, Flight> entry = iterator.next();
            Pig boar = entry.getKey();
            if (!boar.isValid()) {
                iterator.remove();
                continue;
            }

            Flight flight = entry.getValue();
            boolean wasGliding = flight.isGliding;
            move(boar, flight);
            if ((flight.isGliding || wasGliding) && CreatureBodyUtils.getBody(boar) instanceof FlyingBoarBody body) {
                body.setGliding(flight.isGliding);
            }
        }
    }

    private static void move(Pig boar, Flight flight) {
        if (boar.isOnGround()) {
            flight.isGliding = false;
            return;
        }
        // Its wings always save it, also when something carried or threw it up there
        boar.setFallDistance(0);
        if (boar.isInWater() || boar.isInLava() || boar.isInsideVehicle() || boar.isLeashed() || boar.hasPotionEffect(PotionEffectType.LEVITATION)) {
            flight.isGliding = false;
            return;
        }

        Vector velocity = boar.getVelocity();
        if (!flight.isGliding) {
            if (velocity.getY() >= 0 || !hasRoomBelow(boar)) {
                return;
            }
            flight.isGliding = true;
            flight.ticks = 0;
            boolean isMoving = Math.hypot(velocity.getX(), velocity.getZ()) > 0.05;
            flight.course = isMoving ? getYaw(velocity) : boar.getBodyYaw();
            CustomMobUtils.playSound(boar.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 0.5F, boar.isAdult() ? 0.9F : 1.4F);
        }
        boar.getPathfinder().stopPathfinding();
        if (flight.ticks++ % COURSE_PERIOD == 0) {
            flight.course = findCourse(boar, Float.isNaN(flight.course) ? boar.getBodyYaw() : flight.course);
        }
        glide(boar, flight, velocity);
    }

    private static boolean hasRoomBelow(Pig boar) {
        BoundingBox box = boar.getBoundingBox();
        return !boar.getWorld().hasCollisionsIn(new BoundingBox(box.getMinX(), box.getMinY() - MIN_DROP, box.getMinZ(),
                box.getMaxX(), box.getMinY() - 0.01, box.getMaxZ()));
    }

    /**
     * Slows the fall of a Flying Boar and pushes it forward, a little every tick.
     */
    private static void glide(Pig boar, Flight flight, Vector velocity) {
        if (velocity.getY() < -SINK_SPEED) {
            velocity.setY(Math.min(velocity.getY() + LIFT, -SINK_SPEED));
        }
        boolean isThrown = Math.hypot(velocity.getX(), velocity.getZ()) > GLIDE_SPEED + THROW_SPEED;
        if (!isThrown && !Float.isNaN(flight.course)) {
            WildAnimalUtils.turnTowards(boar, flight.course, MAX_TURN);
            Vector change = getDirection(boar.getBodyYaw()).multiply(GLIDE_SPEED).subtract(velocity.clone().setY(0));
            if (change.length() > ACCELERATION) {
                change.normalize().multiply(ACCELERATION);
            }
            velocity.add(change);
        }
        boar.setVelocity(velocity);
    }

    /**
     * Finds a way to glide that is free and does not end in anything harmful.
     *
     * @param yaw Where it is headed.
     * @return The yaw to glide to, or NaN if it can only go straight down.
     */
    private static float findCourse(Pig boar, float yaw) {
        for (int turn : COURSE_TURNS) {
            float course = Location.normalizeYaw(yaw + turn);
            Vector direction = getDirection(course);
            Location ahead = boar.getLocation().add(direction.clone().multiply(CLEAR_DISTANCE));
            BoundingBox box = boar.getBoundingBox().shift(direction.clone().multiply(CLEAR_DISTANCE)).shift(0, 0.05, 0);
            if (isLoaded(ahead) && !boar.getWorld().hasCollisionsIn(box) && isSafeLanding(boar.getLocation().add(direction.multiply(LANDING_DISTANCE)))) {
                return course;
            }
        }
        return Float.NaN;
    }

    /**
     * Checks that there is something harmless to land on under a location, without loading any chunk.
     *
     * @param location The location.
     * @return True if a Flying Boar can come down there.
     */
    static boolean isSafeLanding(Location location) {
        if (!isLoaded(location)) {
            return false;
        }
        Block block = location.getBlock();
        for (int depth = 0; depth < MAX_LANDING_DEPTH && block.getY() >= block.getWorld().getMinHeight(); depth++) {
            if (HARMFUL_GROUND.contains(block.getType())) {
                return false;
            }
            if (block.isLiquid() || !block.isPassable()) {
                return true;
            }
            block = block.getRelative(BlockFace.DOWN);
        }
        return false;
    }

    private static boolean isLoaded(Location location) {
        World world = location.getWorld();
        return world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    /**
     * Provides the yaw that faces the way something moves.
     *
     * @param way The way.
     * @return The yaw.
     */
    static float getYaw(Vector way) {
        return (float) Math.toDegrees(Math.atan2(-way.getX(), way.getZ()));
    }

    private static Vector getDirection(float yaw) {
        double angle = Math.toRadians(yaw);
        return new Vector(-Math.sin(angle), 0, Math.cos(angle));
    }

    /**
     * Represents what a Flying Boar does in the air.
     */
    private static class Flight {

        private boolean isGliding;
        private int ticks;
        /** The yaw it glides to, or NaN if there is no free way. */
        private float course;
    }
}
