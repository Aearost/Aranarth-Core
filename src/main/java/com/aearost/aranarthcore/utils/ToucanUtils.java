package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.ToucanColor;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.objects.ToucanBody;
import com.destroystokyo.paper.entity.Pathfinder;
import com.destroystokyo.paper.entity.ai.VanillaGoal;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the Toucans: their body and color, their mate, their shyness and the trees they roost on.
 */
public class ToucanUtils {

    private static final double SHY_DISTANCE = 8;
    private static final double SHY_DISTANCE_SNEAKING = 4;
    /** How far a Toucan flies away from a player, and how close to the player it may end up at least. */
    private static final double MIN_FLEE_DISTANCE = 10;
    private static final double MAX_FLEE_DISTANCE = 18;
    private static final double SAFE_DISTANCE = 12;
    private static final double MAX_FLEE_ANGLE = Math.PI / 2.5;
    private static final double FLEE_SPEED = 2;
    private static final int FLEE_ATTEMPTS = 24;

    private static final double ROOST_DISTANCE = 24;
    private static final int ROOST_ATTEMPTS = 24;
    private static final double ROOST_SPEED = 1.2;
    /** How close fruit has to hang for leaves to belong to a fruit tree. */
    private static final int FRUIT_RADIUS = 4;
    /** Blocks from which a Toucan flies back to its mate, and past which it gives up on it. */
    private static final double MATE_DISTANCE = 8;
    private static final double MAX_MATE_DISTANCE = 48;

    /** One in this many ticks of the custom mobs a Toucan on the ground flies up to a tree. */
    private static final int ROOST_CHANCE = 20;
    /** One in this many ticks of the custom mobs a Toucan croaks. */
    private static final int CROAK_CHANCE = 60;

    /**
     * Gets a parrot that just spawned or loaded ready to be a Toucan.
     *
     * @param parrot The parrot.
     */
    public static void prepare(Parrot parrot) {
        // Parrots trail after any other animal, which would lead it away from its mate and its tree
        Bukkit.getMobGoals().removeGoal(parrot, VanillaGoal.FOLLOW_MOB);
        updateBody(parrot);
    }

    /**
     * Gives a Toucan a random color.
     *
     * @param parrot The Toucan.
     */
    public static void applyRandomColor(Parrot parrot) {
        ToucanColor[] colors = ToucanColor.values();
        saveColor(parrot, colors[ThreadLocalRandom.current().nextInt(colors.length)]);
    }

    private static void saveColor(Parrot parrot, ToucanColor color) {
        parrot.getPersistentDataContainer().set(CustomKeys.TOUCAN_COLOR, PersistentDataType.STRING, color.name());
    }

    /**
     * Provides the color of a Toucan.
     *
     * @param entity The Toucan.
     * @return The color.
     */
    public static ToucanColor getColor(Entity entity) {
        String colorName = entity.getPersistentDataContainer().get(CustomKeys.TOUCAN_COLOR, PersistentDataType.STRING);
        for (ToucanColor color : ToucanColor.values()) {
            if (color.name().equals(colorName)) {
                return color;
            }
        }
        return ToucanColor.RAINBOW;
    }

    /**
     * Makes two Toucans a pair, which share a color and stay together.
     *
     * @param first The Toucan that decides the color.
     * @param second The other Toucan.
     */
    public static void pair(Parrot first, Parrot second) {
        ToucanColor color = getColor(first);
        saveColor(second, color);
        if (CreatureBodyUtils.getBody(second) instanceof ToucanBody body) {
            body.setColor(color);
        }
        saveMate(first, second);
        saveMate(second, first);
    }

    private static void saveMate(Parrot parrot, Parrot mate) {
        parrot.getPersistentDataContainer().set(CustomKeys.TOUCAN_MATE, PersistentDataType.STRING, mate.getUniqueId().toString());
    }

    /**
     * Provides the mate of a Toucan while it is close enough to matter.
     *
     * @return The mate, or null if there is none around.
     */
    private static Parrot getMate(Parrot parrot) {
        String mateUuid = parrot.getPersistentDataContainer().get(CustomKeys.TOUCAN_MATE, PersistentDataType.STRING);
        if (Objects.isNull(mateUuid)) {
            return null;
        }
        if (!(Bukkit.getEntity(UUID.fromString(mateUuid)) instanceof Parrot mate) || !mate.isValid()) {
            return null;
        }
        return WildAnimalUtils.isWithin(mate, parrot, MAX_MATE_DISTANCE) ? mate : null;
    }

    /**
     * Makes a Toucan without a body look and sound like a regular parrot.
     *
     * @param parrot The parrot.
     */
    public static void showParrot(Parrot parrot) {
        parrot.setInvisible(false);
        parrot.setSilent(false);
    }

    /**
     * Lets a Toucan fly away, return to its mate, roost or do whatever else it is up to.
     *
     * @param parrot The Toucan.
     */
    public static void tick(Parrot parrot) {
        updateBody(parrot);
        CustomMobUtils.showGivenName(parrot);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (parrot.isSilent() && random.nextInt(CROAK_CHANCE) == 0) {
            CustomMobUtils.playSound(parrot.getLocation(), Sound.ENTITY_FROG_AMBIENT, 0.9F, random.nextFloat(1.4F, 1.7F));
        }
        if (!WildAnimalUtils.isFree(parrot)) {
            return;
        }

        Parrot mate = getMate(parrot);
        if (flee(parrot, mate) || parrot.getPathfinder().hasPath()) {
            return;
        }
        // Only one of the two follows, or they would keep swapping places
        if (Objects.nonNull(mate) && parrot.getUniqueId().compareTo(mate.getUniqueId()) > 0 && !WildAnimalUtils.isWithin(mate, parrot, MATE_DISTANCE)) {
            parrot.getPathfinder().moveTo(mate.getLocation(), ROOST_SPEED);
            return;
        }
        if (parrot.isOnGround() && !isInTree(parrot) && random.nextInt(ROOST_CHANCE) == 0) {
            roost(parrot);
        }
    }

    /**
     * Gives the Toucan its body, or leaves it looking like a parrot for as long as there are too many bodies around.
     */
    private static void updateBody(Parrot parrot) {
        if (!CreatureBodyUtils.attachIfRoom(parrot, ToucanBody::new)) {
            // It may have been saved while it wore its body
            showParrot(parrot);
        }
    }

    /**
     * Makes the Toucan fly to a treetop away from a player who is too close to it or to its mate.
     *
     * @return True if a player is too close, or it is still on its way.
     */
    private static boolean flee(Parrot parrot, Parrot mate) {
        Player player = WildAnimalUtils.findScaryPlayer(parrot, SHY_DISTANCE, SHY_DISTANCE_SNEAKING);
        if (Objects.isNull(player) && Objects.nonNull(mate)) {
            player = WildAnimalUtils.findScaryPlayer(mate, SHY_DISTANCE, SHY_DISTANCE_SNEAKING);
        }
        if (Objects.isNull(player)) {
            return false;
        }

        Pathfinder pathfinder = parrot.getPathfinder();
        Pathfinder.PathResult path = pathfinder.getCurrentPath();
        Location goal = Objects.isNull(path) ? null : path.getFinalPoint();
        if (Objects.nonNull(goal) && goal.distanceSquared(player.getLocation()) > SAFE_DISTANCE * SAFE_DISTANCE) {
            return true;
        }

        Location destination = findRefuge(parrot.getLocation(), player.getLocation());
        if (Objects.nonNull(destination)) {
            pathfinder.moveTo(destination, FLEE_SPEED);
        }
        return true;
    }

    /**
     * Finds a treetop on the other side of the Toucan than the player, or a place in the air if there is none.
     */
    private static Location findRefuge(Location location, Location threat) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Vector away = location.toVector().subtract(threat.toVector()).setY(0);
        if (away.lengthSquared() < 0.01) {
            away = threat.getDirection().setY(0).add(new Vector(0.01, 0, 0));
        }
        away.normalize();
        for (int attempt = 0; attempt < FLEE_ATTEMPTS; attempt++) {
            Vector offset = away.clone().rotateAroundY(random.nextDouble(-MAX_FLEE_ANGLE, MAX_FLEE_ANGLE))
                    .multiply(random.nextDouble(MIN_FLEE_DISTANCE, MAX_FLEE_DISTANCE));
            Location column = location.clone().add(offset);
            Location treetop = findTreetop(location.getWorld(), column.getBlockX(), column.getBlockZ());
            if (Objects.nonNull(treetop) && treetop.distanceSquared(threat) > SAFE_DISTANCE * SAFE_DISTANCE) {
                return treetop;
            }
        }

        Location air = location.clone().add(away.multiply(MIN_FLEE_DISTANCE)).add(0, 5, 0);
        return air.isChunkLoaded() && air.getBlock().isPassable() ? air : null;
    }

    /**
     * Makes the Toucan fly up to the leaves of a fruit tree, or of any other tree if there is none around.
     */
    private static void roost(Parrot parrot) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location location = parrot.getLocation();
        Location destination = null;
        for (int attempt = 0; attempt < ROOST_ATTEMPTS; attempt++) {
            double angle = random.nextDouble(2 * Math.PI);
            double distance = random.nextDouble(ROOST_DISTANCE);
            Location treetop = findTreetop(location.getWorld(), (int) Math.floor(location.getX() + Math.cos(angle) * distance),
                    (int) Math.floor(location.getZ() + Math.sin(angle) * distance));
            if (Objects.isNull(treetop)) {
                continue;
            }
            if (FruitUtils.isNearFruit(treetop.getBlock(), FRUIT_RADIUS)) {
                destination = treetop;
                break;
            }
            if (Objects.isNull(destination) || treetop.distanceSquared(location) < destination.distanceSquared(location)) {
                destination = treetop;
            }
        }
        if (Objects.nonNull(destination)) {
            parrot.getPathfinder().moveTo(destination, ROOST_SPEED);
        }
    }

    private static boolean isInTree(Parrot parrot) {
        Block perch = parrot.getLocation().subtract(0, 0.2, 0).getBlock();
        return Tag.LEAVES.isTagged(perch.getType()) || Tag.LOGS.isTagged(perch.getType());
    }

    /**
     * Finds the top of the tree in a column, without loading any chunk.
     *
     * @param world The world.
     * @param x The X of the column.
     * @param z The Z of the column.
     * @return The place on top of the leaves, or null if there is no tree.
     */
    public static Location findTreetop(World world, int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        Block leaves = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING);
        Block feet = leaves.getRelative(BlockFace.UP);
        if (!Tag.LEAVES.isTagged(leaves.getType()) || !feet.isPassable() || !feet.getRelative(BlockFace.UP).isPassable()) {
            return null;
        }
        return feet.getLocation().add(0.5, 0, 0.5);
    }
}
