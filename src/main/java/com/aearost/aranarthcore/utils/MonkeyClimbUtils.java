package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.MonkeyBody;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Fox;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the Monkeys that are up in the trees: finding trunks to climb and leaves to swing below, and moving the Monkeys
 * along those, which the game has no way of moving for. No blocks ever change.
 */
public class MonkeyClimbUtils {

    private static final int GROUND_SEARCH_RADIUS = 8;
    private static final int TREETOP_SEARCH_RADIUS = 6;
    private static final int MIN_CLIMB_HEIGHT = 4;
    private static final int MAX_CLIMB_HEIGHT = 40;
    private static final double WALK_SPEED = 0.12; // blocks per tick
    private static final double CLIMB_SPEED = 0.09; // blocks per tick
    private static final double FLEE_CLIMB_SPEED = 0.18; // blocks per tick
    /** Slow enough that every hold lasts 15 ticks, which is 5 poses. */
    private static final double SWING_SPEED = MonkeyBody.HOLD_DISTANCE / 15;
    private static final double TRUNK_WALK_SPEED = 1.1;
    private static final double TRUNK_FLEE_SPEED = 1.6;
    private static final int TRUNK_WALK_TIMEOUT = 200; // ticks
    private static final double TRUNK_REACH = 0.9;
    private static final float TURN_PER_TICK = 15;
    /** Blocks a Monkey may be inside a block, and how many blocks up it is moved at most to get out. */
    private static final double BLOCK_MARGIN = 0.02;
    private static final int MAX_FREE_HEIGHT = 2;
    /** Blocks a Monkey may be behind on its way before it waits, as the game does not move mobs far from players every tick. */
    private static final double MAX_LAG = 0.3;
    /** Blocks past which something else moved it, so it lets go. */
    private static final double MAX_DISPLACEMENT = 2;
    /** Blocks per tick that a Monkey has to be faster than it moves by itself to count as thrown, such as by bending. */
    private static final double THROW_SPEED = 0.2;

    private static final int MIN_SWING_LENGTH = 4;
    private static final int MAX_SWING_LENGTH = 10;
    /** How far below a treetop its lowest leaves may be. */
    private static final int MAX_LEAF_DEPTH = 8;
    private static final int MIN_PERCH_TIME = 200; // ticks
    private static final int MAX_PERCH_TIME = 900; // ticks
    /** How often it swings to another tree instead of climbing down. */
    private static final double SWING_CHANCE = 0.65;

    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
    /** The columns around a Monkey, from the nearest to the farthest. */
    private static final List<int[]> COLUMNS = createColumns();

    /** Monkey UUID - its trip through the trees. */
    private static final Map<UUID, Trip> trips = new HashMap<>();
    private static BukkitTask moveTask;

    private static List<int[]> createColumns() {
        List<int[]> columns = new ArrayList<>();
        for (int x = -GROUND_SEARCH_RADIUS; x <= GROUND_SEARCH_RADIUS; x++) {
            for (int z = -GROUND_SEARCH_RADIUS; z <= GROUND_SEARCH_RADIUS; z++) {
                columns.add(new int[]{x, z});
            }
        }
        columns.sort(Comparator.comparingInt(column -> column[0] * column[0] + column[1] * column[1]));
        return Collections.unmodifiableList(columns);
    }

    /**
     * Makes every Monkey let go, used when the plugin is disabled, as they would hang in the air for good otherwise.
     */
    public static void disable() {
        if (Objects.nonNull(moveTask)) {
            moveTask.cancel();
            moveTask = null;
        }
        for (Trip trip : trips.values()) {
            letGo(trip);
        }
        trips.clear();
    }

    /**
     * Gives a fox back its own movement, which may have been saved while it was up in a tree.
     *
     * @param fox The fox.
     */
    public static void restoreMovement(Fox fox) {
        fox.setGravity(true);
        fox.setNoPhysics(false);
        fox.setAware(true);
        fox.setCollidable(true);
        fox.setFallDistance(0);
    }

    /**
     * Checks whether a Monkey is on its way to a tree or up in one.
     *
     * @param fox The Monkey.
     * @return True if it is.
     */
    public static boolean isClimbing(Fox fox) {
        return trips.containsKey(fox.getUniqueId());
    }

    /**
     * Checks whether a Monkey is up in a tree or climbing it.
     *
     * @param fox The Monkey.
     * @return True if it is.
     */
    public static boolean isInTree(Fox fox) {
        Trip trip = trips.get(fox.getUniqueId());
        return Objects.nonNull(trip) && Objects.nonNull(trip.position);
    }

    /**
     * Sends a Monkey up the nearest tree.
     *
     * @param fox The Monkey.
     * @param isFleeing True to go as fast as it can.
     * @return True if there is a tree to climb.
     */
    public static boolean climbNearestTree(Fox fox, boolean isFleeing) {
        Location location = fox.getLocation();
        World world = fox.getWorld();
        int feetY = location.getBlockY();
        for (int[] column : COLUMNS) {
            int x = location.getBlockX() + column[0];
            int z = location.getBlockZ() + column[1];
            if (!world.isChunkLoaded(x >> 4, z >> 4) || !Tag.LOGS.isTagged(world.getBlockAt(x, feetY + 1, z).getType())) {
                continue;
            }
            Trunk trunk = findTrunk(world, x, z, feetY - 2, feetY + 1);
            if (Objects.isNull(trunk) || !fox.getPathfinder().moveTo(trunk.base, isFleeing ? TRUNK_FLEE_SPEED : TRUNK_WALK_SPEED)) {
                continue;
            }

            Trip trip = new Trip(fox, isFleeing);
            trip.trunk = trunk;
            trip.timeoutTick = Bukkit.getCurrentTick() + TRUNK_WALK_TIMEOUT;
            trips.put(fox.getUniqueId(), trip);
            startMoving();
            return true;
        }
        return false;
    }

    /**
     * Makes a Monkey that sits in a tree come down as soon as it can.
     *
     * @param fox The Monkey.
     */
    public static void callDown(Fox fox) {
        Trip trip = trips.get(fox.getUniqueId());
        if (Objects.nonNull(trip) && Objects.nonNull(trip.body())) {
            trip.isCalledDown = true;
        }
    }

    /**
     * Keeps a Monkey up in the trees until it is called down.
     *
     * @param fox The Monkey.
     */
    public static void keepUp(Fox fox) {
        Trip trip = trips.get(fox.getUniqueId());
        if (Objects.nonNull(trip)) {
            trip.isKeptUp = true;
        }
    }

    private static void startMoving() {
        if (Objects.isNull(moveTask)) {
            moveTask = Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), MonkeyClimbUtils::moveAll, 1L, 1L);
        }
    }

    private static void moveAll() {
        trips.values().removeIf(trip -> {
            if (canContinue(trip) && move(trip)) {
                return false;
            }
            letGo(trip);
            return true;
        });
        if (trips.isEmpty()) {
            moveTask.cancel();
            moveTask = null;
        }
    }

    /**
     * Checks that nothing happened to the Monkey that makes it let go: getting hurt, moved, leashed or losing its body.
     */
    private static boolean canContinue(Trip trip) {
        Fox fox = trip.fox;
        if (!fox.isValid() || fox.isLeashed() || fox.isInsideVehicle() || fox.getHealth() < trip.health || Objects.isNull(trip.body())
                || isThrown(fox, trip.speed)) {
            return false;
        }
        trip.health = fox.getHealth();
        if (Objects.isNull(trip.position)) {
            return true;
        }
        Location location = fox.getLocation();
        return location.getWorld().equals(trip.world) && location.toVector().distanceSquared(trip.position) < MAX_DISPLACEMENT * MAX_DISPLACEMENT;
    }

    /**
     * Checks whether something else gave a Monkey a push, which is always stronger than how it moved the last tick.
     *
     * @param fox The Monkey.
     * @param ownSpeed How fast it moved by itself.
     * @return True if it was thrown.
     */
    static boolean isThrown(Fox fox, double ownSpeed) {
        return fox.getVelocity().length() > ownSpeed + THROW_SPEED;
    }

    /**
     * Moves a Monkey by one tick.
     *
     * @return True if its trip goes on.
     */
    private static boolean move(Trip trip) {
        if (Objects.isNull(trip.position)) {
            return approachTrunk(trip);
        }
        if (trip.steps.isEmpty()) {
            return sit(trip);
        }

        Step step = trip.steps.peek();
        if (!isStillThere(trip, step)) {
            return false;
        }
        if (trip.fox.getLocation().toVector().distanceSquared(trip.position) > MAX_LAG * MAX_LAG) {
            trip.speed = follow(trip.fox, trip);
            return true;
        }
        double speed = switch (step.stance) {
            case SWING -> SWING_SPEED;
            case CLIMB -> trip.isFleeing ? FLEE_CLIMB_SPEED : CLIMB_SPEED;
            default -> WALK_SPEED;
        };
        Vector way = step.target.clone().subtract(trip.position);
        double distance = way.length();
        if (distance <= speed) {
            trip.position = step.target.clone();
            trip.steps.poll();
        } else {
            trip.position.add(way.multiply(speed / distance));
        }

        MonkeyBody body = trip.body();
        body.setStance(step.stance);
        if (step.stance == MonkeyBody.Stance.SWING) {
            trip.holds += Math.min(speed, distance) / MonkeyBody.HOLD_DISTANCE;
            body.setHolds(trip.holds);
        }
        turnTowards(trip, step);
        trip.speed = follow(trip.fox, trip);
        if (trip.steps.isEmpty()) {
            if (!trip.endsInTree) {
                return false;
            }
            startSitting(trip);
        }
        return true;
    }

    /**
     * Waits for the Monkey to walk up to its trunk, and then grabs it.
     */
    private static boolean approachTrunk(Trip trip) {
        Location location = trip.fox.getLocation();
        Location base = trip.trunk.base;
        double distanceX = location.getX() - base.getX();
        double distanceZ = location.getZ() - base.getZ();
        if (distanceX * distanceX + distanceZ * distanceZ > TRUNK_REACH * TRUNK_REACH || Math.abs(location.getY() - base.getY()) > 1.1) {
            return Bukkit.getCurrentTick() < trip.timeoutTick && trip.fox.getPathfinder().hasPath();
        }

        trip.fox.getPathfinder().stopPathfinding();
        trip.position = location.toVector();
        trip.yaw = trip.fox.getBodyYaw();
        // Up before it goes over a step in the ground, and down after it, as it would cut through the corner otherwise
        Vector corner = base.getY() > location.getY() ? location.toVector().setY(base.getY()) : base.toVector().setY(location.getY());
        trip.steps.add(new Step(corner, MonkeyBody.Stance.GROUND, trip.trunk.yaw, null));
        trip.steps.add(new Step(base.toVector(), MonkeyBody.Stance.GROUND, trip.trunk.yaw, null));
        trip.steps.add(new Step(trip.trunk.side, MonkeyBody.Stance.CLIMB, trip.trunk.yaw, trip.trunk.block));
        trip.steps.add(new Step(trip.trunk.top, MonkeyBody.Stance.GROUND, trip.trunk.yaw, null));
        trip.endsInTree = true;
        takeOverMovement(trip.fox);
        return true;
    }

    /**
     * Takes the movement of a fox away from the game, so that it only moves by its velocity.
     *
     * @param fox The fox.
     */
    static void takeOverMovement(Fox fox) {
        fox.getPathfinder().stopPathfinding();
        fox.setAware(false);
        fox.setGravity(false);
        // Leaves and vines are no obstacle to a Monkey, and every way is checked for anything else
        fox.setNoPhysics(true);
        fox.setCollidable(false);
        // Would fall into the ground a little otherwise
        fox.setVelocity(new Vector());
    }

    /**
     * Provides the body of a Monkey.
     *
     * @param fox The Monkey.
     * @return The body, or null if it has none.
     */
    static MonkeyBody getBody(Fox fox) {
        return CreatureBodyUtils.getBody(fox) instanceof MonkeyBody body ? body : null;
    }

    /**
     * Checks that the trunk or the leaves that the Monkey holds on to are still there, and that nothing was built in its way.
     */
    private static boolean isStillThere(Trip trip, Step step) {
        Vector position = trip.position;
        if (!trip.world.isChunkLoaded(position.getBlockX() >> 4, position.getBlockZ() >> 4)
                || !trip.world.isChunkLoaded(step.target.getBlockX() >> 4, step.target.getBlockZ() >> 4)) {
            return false;
        }
        if (step.stance == MonkeyBody.Stance.SWING) {
            return Tag.LEAVES.isTagged(step.hold.getType()) && isOpen(step.hold.getRelative(BlockFace.DOWN));
        }
        Block feet = trip.world.getBlockAt(position.getBlockX(), (int) Math.floor(position.getY() + 0.5), position.getBlockZ());
        if (!isOpen(feet)) {
            return false;
        }
        return Objects.isNull(step.hold) || isTree(trip.world.getBlockAt(step.hold.getX(), feet.getY(), step.hold.getZ()))
                || feet.getY() >= (int) step.target.getY();
    }

    private static void turnTowards(Trip trip, Step step) {
        float yaw = step.yaw;
        if (Float.isNaN(yaw)) {
            Vector way = step.target.clone().subtract(trip.position);
            if (way.getX() * way.getX() + way.getZ() * way.getZ() < 0.0025) {
                return;
            }
            yaw = (float) Math.toDegrees(Math.atan2(-way.getX(), way.getZ()));
        }
        float difference = Location.normalizeYaw(yaw - trip.yaw);
        trip.yaw = Location.normalizeYaw(trip.yaw + Math.clamp(difference, -TURN_PER_TICK, TURN_PER_TICK));
    }

    /**
     * Moves a fox to where its trip is by its velocity, which looks as smooth as it walking.
     *
     * @return How fast it moves.
     */
    private static double follow(Fox fox, Trip trip) {
        Vector way = trip.position.clone().subtract(fox.getLocation().toVector());
        fox.setVelocity(way);
        fox.setRotation(trip.yaw, 0);
        fox.setBodyYaw(trip.yaw);
        fox.setFallDistance(0);
        return way.length();
    }

    /**
     * Sits down in the treetop, and decides how long to stay there.
     */
    private static void startSitting(Trip trip) {
        trip.isFleeing = false;
        trip.sitUntil = Bukkit.getCurrentTick() + ThreadLocalRandom.current().nextInt(MIN_PERCH_TIME, MAX_PERCH_TIME + 1);
        trip.body().setStance(MonkeyBody.Stance.SIT);
        // Can be bumped into like any mob while it sits, but does not walk off by itself
        restoreMovement(trip.fox);
        freeFromBlocks(trip.fox);
        trip.fox.setAware(false);
    }

    private static boolean sit(Trip trip) {
        trip.position = trip.fox.getLocation().toVector();
        trip.speed = 0;
        Block perch = trip.world.getBlockAt(trip.position.getBlockX(), (int) Math.floor(trip.position.getY() - 0.5), trip.position.getBlockZ());
        if (!isTree(perch)) {
            return false;
        }
        if (!trip.isCalledDown && Bukkit.getCurrentTick() < trip.sitUntil) {
            return true;
        }

        boolean wantsToSwing = trip.isKeptUp || ThreadLocalRandom.current().nextDouble() < SWING_CHANCE;
        if (!trip.isCalledDown && wantsToSwing && startSwinging(trip)) {
            takeOverMovement(trip.fox);
            return true;
        }
        if (trip.isKeptUp && !trip.isCalledDown) {
            startSitting(trip);
            return true;
        }
        // Without a trunk around it jumps down
        if (!startClimbingDown(trip)) {
            return false;
        }
        takeOverMovement(trip.fox);
        return true;
    }

    private static boolean startClimbingDown(Trip trip) {
        Location perch = trip.position.toLocation(trip.world);
        for (int[] column : COLUMNS) {
            if (Math.abs(column[0]) > TREETOP_SEARCH_RADIUS || Math.abs(column[1]) > TREETOP_SEARCH_RADIUS) {
                continue;
            }
            Trunk trunk = findTrunk(trip.world, perch.getBlockX() + column[0], perch.getBlockZ() + column[1], trip.world.getMinHeight(),
                    perch.getBlockY() - MIN_CLIMB_HEIGHT);
            if (Objects.isNull(trunk) || !isWayOpen(trip.world, trip.position, trunk.top)) {
                continue;
            }
            trip.steps.add(new Step(trunk.top, MonkeyBody.Stance.GROUND, Float.NaN, null));
            trip.steps.add(new Step(trunk.side, MonkeyBody.Stance.GROUND, trunk.yaw, null));
            trip.steps.add(new Step(trunk.base.toVector(), MonkeyBody.Stance.CLIMB, trunk.yaw, trunk.block));
            trip.endsInTree = false;
            return true;
        }
        return false;
    }

    /**
     * Finds a trunk with a side that is free all the way from the ground to the top of its tree.
     *
     * @param minBaseY The lowest Y the ground may be at.
     * @param maxBaseY The highest Y the ground may be at.
     * @return The trunk, or null if there is none in that column.
     */
    private static Trunk findTrunk(World world, int x, int z, int minBaseY, int maxBaseY) {
        Location top = ToucanUtils.findTreetop(world, x, z);
        if (Objects.isNull(top)) {
            return null;
        }

        // The lowest part of the tree in this column, which has to be a log
        int topY = top.getBlockY();
        int lowestY = topY;
        while (topY - lowestY <= MAX_CLIMB_HEIGHT && isTree(world.getBlockAt(x, lowestY - 1, z))) {
            lowestY--;
        }
        if (!Tag.LOGS.isTagged(world.getBlockAt(x, lowestY, z).getType())) {
            return null;
        }
        for (BlockFace side : SIDES) {
            int sideX = x + side.getModX();
            int sideZ = z + side.getModZ();
            if (!world.isChunkLoaded(sideX >> 4, sideZ >> 4)) {
                continue;
            }
            int baseY = topY;
            while (baseY > lowestY - 1 && isOpen(world.getBlockAt(sideX, baseY, sideZ))) {
                baseY--;
            }
            Block ground = world.getBlockAt(sideX, baseY, sideZ);
            baseY++;
            boolean isGround = ground.isSolid() && !isTree(ground) && Tag.LOGS.isTagged(world.getBlockAt(x, baseY, z).getType());
            int height = topY - baseY;
            if (!isGround || baseY < minBaseY || baseY > maxBaseY || height < MIN_CLIMB_HEIGHT || height > MAX_CLIMB_HEIGHT) {
                continue;
            }
            float yaw = (float) Math.toDegrees(Math.atan2(side.getModX(), -side.getModZ()));
            return new Trunk(world.getBlockAt(x, baseY, z), new Location(world, sideX + 0.5, baseY, sideZ + 0.5),
                    new Vector(sideX + 0.5, topY, sideZ + 0.5), top.toVector(), yaw);
        }
        return null;
    }

    /**
     * Finds leaves nearby that it can swing below, from one treetop to another.
     */
    private static boolean startSwinging(Trip trip) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int length = random.nextInt(MIN_SWING_LENGTH, MAX_SWING_LENGTH + 1);
        for (int[] column : COLUMNS) {
            if (Math.abs(column[0]) > TREETOP_SEARCH_RADIUS || Math.abs(column[1]) > TREETOP_SEARCH_RADIUS) {
                continue;
            }
            int x = trip.position.getBlockX() + column[0];
            int z = trip.position.getBlockZ() + column[1];
            Location top = ToucanUtils.findTreetop(trip.world, x, z);
            Block hold = findHoldBelow(top);
            if (Objects.isNull(hold) || !isWayOpen(trip.world, trip.position, top.toVector())) {
                continue;
            }

            int firstSide = random.nextInt(SIDES.length);
            for (int i = 0; i < SIDES.length; i++) {
                List<Block> holds = findHolds(hold, SIDES[(firstSide + i) % SIDES.length], length);
                if (holds.size() > MIN_SWING_LENGTH) {
                    addSwing(trip, top, holds);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Follows the leaves in one direction, and turns to the side where they end.
     */
    private static List<Block> findHolds(Block first, BlockFace direction, int length) {
        List<Block> holds = new ArrayList<>();
        holds.add(first);
        BlockFace current = direction;
        while (holds.size() <= length) {
            Block next = findNextHold(holds.getLast(), current);
            if (Objects.isNull(next)) {
                boolean isAlongX = current.getModX() != 0;
                BlockFace turned = isAlongX ? BlockFace.SOUTH : BlockFace.EAST;
                next = findNextHold(holds.getLast(), turned);
                if (Objects.isNull(next) || holds.contains(next)) {
                    turned = turned.getOppositeFace();
                    next = findNextHold(holds.getLast(), turned);
                }
                current = turned;
            }
            if (Objects.isNull(next) || holds.contains(next)) {
                break;
            }
            holds.add(next);
        }
        return holds;
    }

    private static Block findNextHold(Block hold, BlockFace direction) {
        if (!hold.getWorld().isChunkLoaded(hold.getX() + direction.getModX() >> 4, hold.getZ() + direction.getModZ() >> 4)) {
            return null;
        }
        Block next = hold.getRelative(direction);
        for (Block candidate : new Block[]{next, next.getRelative(BlockFace.UP), next.getRelative(BlockFace.DOWN)}) {
            if (isHold(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * Checks whether a Monkey can hang below a block: leaves with enough air for all of it.
     */
    private static boolean isHold(Block block) {
        if (!Tag.LEAVES.isTagged(block.getType())) {
            return false;
        }
        for (int depth = 1; depth <= 2; depth++) {
            Block below = block.getRelative(BlockFace.DOWN, depth);
            if (Tag.LEAVES.isTagged(below.getType()) || !isOpen(below)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Finds the lowest leaves straight below a treetop, if there is nothing but leaves in between.
     *
     * @return The leaves, or null if a Monkey can not hang from them.
     */
    private static Block findHoldBelow(Location top) {
        if (Objects.isNull(top)) {
            return null;
        }
        Block leaves = top.getBlock().getRelative(BlockFace.DOWN);
        for (int depth = 0; depth < MAX_LEAF_DEPTH && Tag.LEAVES.isTagged(leaves.getType()); depth++) {
            if (isHold(leaves)) {
                return leaves;
            }
            leaves = leaves.getRelative(BlockFace.DOWN);
        }
        return null;
    }

    private static void addSwing(Trip trip, Location top, List<Block> holds) {
        // Ends at the last leaves from which it can climb back up, or jumps down at the end
        int last = holds.size() - 1;
        Location end = null;
        for (int i = last; i >= MIN_SWING_LENGTH && Objects.isNull(end); i--) {
            Block hold = holds.get(i);
            Location treetop = ToucanUtils.findTreetop(trip.world, hold.getX(), hold.getZ());
            if (hold.equals(findHoldBelow(treetop))) {
                end = treetop;
                last = i;
            }
        }

        trip.steps.add(new Step(top.toVector(), MonkeyBody.Stance.GROUND, Float.NaN, null));
        trip.steps.add(new Step(getHangingPlace(holds.getFirst()), MonkeyBody.Stance.CLIMB, Float.NaN, null));
        for (int i = 1; i <= last; i++) {
            trip.steps.add(new Step(getHangingPlace(holds.get(i)), MonkeyBody.Stance.SWING, Float.NaN, holds.get(i)));
        }
        trip.endsInTree = Objects.nonNull(end);
        if (trip.endsInTree) {
            trip.steps.add(new Step(end.toVector(), MonkeyBody.Stance.CLIMB, Float.NaN, null));
        }
        trip.holds = 0;
    }

    private static Vector getHangingPlace(Block hold) {
        return new Vector(hold.getX() + 0.5, hold.getY() - MonkeyBody.HANG_HEIGHT, hold.getZ() + 0.5);
    }

    /**
     * Checks that there are only air and leaves on the straight line between two places in the same treetops.
     */
    private static boolean isWayOpen(World world, Vector from, Vector to) {
        Vector way = to.clone().subtract(from);
        int checks = (int) Math.ceil(way.length() * 3);
        for (int i = 0; i <= checks; i++) {
            Vector place = from.clone().add(way.clone().multiply(checks == 0 ? 0 : (double) i / checks));
            if (!world.isChunkLoaded(place.getBlockX() >> 4, place.getBlockZ() >> 4)
                    || !isOpen(world.getBlockAt(place.getBlockX(), (int) Math.floor(place.getY() + 0.1), place.getBlockZ()))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks whether a Monkey gets through a block.
     */
    private static boolean isOpen(Block block) {
        Material type = block.getType();
        return Tag.LEAVES.isTagged(type) || type == Material.COCOA || block.isPassable() && !block.isLiquid();
    }

    private static boolean isTree(Block block) {
        return Tag.LEAVES.isTagged(block.getType()) || Tag.LOGS.isTagged(block.getType());
    }

    /**
     * Ends a trip. A Monkey that is still in the air falls to the ground, which never hurts it.
     */
    private static void letGo(Trip trip) {
        if (Objects.isNull(trip.position)) {
            return;
        }
        release(trip.fox, trip.speed);
        MonkeyBody body = trip.body();
        if (Objects.nonNull(body)) {
            body.setStance(MonkeyBody.Stance.GROUND);
        }
    }

    /**
     * Gives a Monkey its own movement back. One that was thrown keeps flying.
     */
    private static void release(Fox fox, double ownSpeed) {
        if (!isThrown(fox, ownSpeed)) {
            fox.setVelocity(new Vector());
        }
        restoreMovement(fox);
        freeFromBlocks(fox);
    }

    /**
     * Moves a Monkey that is partly inside a block to the nearest free place, as it would sink into the block and suffocate.
     *
     * @param fox The Monkey.
     */
    static void freeFromBlocks(Fox fox) {
        // Slightly smaller, so the blocks it only touches do not count
        BoundingBox box = fox.getBoundingBox().expand(-BLOCK_MARGIN);
        World world = fox.getWorld();
        if (!world.hasCollisionsIn(box)) {
            return;
        }

        Location location = fox.getLocation();
        for (int[] column : COLUMNS) {
            if (Math.abs(column[0]) > 1 || Math.abs(column[1]) > 1) {
                continue;
            }
            boolean isOwnColumn = column[0] == 0 && column[1] == 0;
            for (int up = 0; up <= MAX_FREE_HEIGHT; up++) {
                Vector way = new Vector(isOwnColumn ? 0 : location.getBlockX() + column[0] + 0.5 - location.getX(),
                        location.getBlockY() + up - location.getY(), isOwnColumn ? 0 : location.getBlockZ() + column[1] + 0.5 - location.getZ());
                if (!world.hasCollisionsIn(box.clone().shift(way))) {
                    Vector velocity = fox.getVelocity();
                    fox.teleport(location.add(way));
                    fox.setVelocity(velocity);
                    return;
                }
            }
        }
    }

    /**
     * Represents a trunk that can be climbed.
     *
     * @param block The lowest log.
     * @param base The place on the ground next to it.
     * @param side The place next to the top of the tree, straight above the base.
     * @param top The place on top of the tree.
     * @param yaw The yaw that faces the trunk.
     */
    private record Trunk(Block block, Location base, Vector side, Vector top, float yaw) {

    }

    /**
     * Represents a straight part of the way through the trees.
     *
     * @param target Where it ends.
     * @param stance How the Monkey moves.
     * @param yaw The yaw to face, or NaN to face the way it goes.
     * @param hold The trunk or the leaves it holds on to, or null if there is nothing to check.
     */
    private record Step(Vector target, MonkeyBody.Stance stance, float yaw, Block hold) {

    }

    /**
     * Represents a Monkey that is up in the trees, or on its way there.
     */
    private static class Trip {

        private final Fox fox;
        private final World world;
        private final Deque<Step> steps = new ArrayDeque<>();
        private Trunk trunk;
        /** Where it is, or null while it still walks to the trunk by itself. */
        private Vector position;
        private float yaw;
        private double health;
        /** Blocks per tick that it moves by itself. */
        private double speed;
        private double holds;
        private int timeoutTick;
        private int sitUntil;
        private boolean isFleeing;
        private boolean endsInTree;
        private boolean isCalledDown;
        private boolean isKeptUp;

        private Trip(Fox fox, boolean isFleeing) {
            this.fox = fox;
            this.world = fox.getWorld();
            this.health = fox.getHealth();
            this.isFleeing = isFleeing;
        }

        private MonkeyBody body() {
            return getBody(fox);
        }
    }
}
