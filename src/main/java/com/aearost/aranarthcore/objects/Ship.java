package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.ShipSize;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.BlockPositionUtils;
import com.aearost.aranarthcore.utils.PlacedFoodUtils;
import com.aearost.aranarthcore.utils.ShipUtils;
import com.projectkorra.projectkorra.util.TempBlock;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Shulker;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents a ship sailing on the water. It is drawn with block displays riding one anchor, and while it is still
 * its deck is made solid by invisible shulkers so players can walk around on it. Once it moves, only seated players
 * come along: the deck lets go of everyone standing on it, as if the ship were not there.
 *
 * <p>Seats are invisible, unaware mobs moved by velocity. A teleported vehicle teleports its riding players every
 * tick, which the anti-cheat flags as ignored server teleports, while a vehicle moved by its own physics carries its
 * riders the way any mount does.
 */
public class Ship {

    /** How many times as fast a ship brakes as it speeds up. */
    private static final double BRAKING_FACTOR = 2;
    /**
     * The longest step the ship is checked against the world in. A fast ship moves more than a block a tick, so it
     * is checked at every step along the way and can never skip through a thin wall or pillar.
     */
    private static final double MAX_CHECK_STEP = 0.5;
    /** Ships drawn with more blocks than this turn their displays every second tick, to send fewer updates. */
    private static final int THROTTLE_TURN_PARTS = 600;
    /** Ships drawn with more blocks than this turn their displays every third tick. */
    private static final int HEAVY_THROTTLE_TURN_PARTS = 1500;
    /**
     * Ticks after the deck turns solid in which players caught inside it are lifted on top. A client can sink a
     * little before it learns of the new boxes, and a player even slightly inside a box falls straight through it.
     */
    private static final int LIFT_CHECK_TICKS = 20;
    /** How many boxes stacked on each other a player can be lifted through in one check. */
    private static final int MAX_LIFTS = 4;
    /** Blocks per tick when sailing backwards. */
    private static final double MAX_REVERSE_SPEED = 0.08;
    /** Fraction of the speed kept each tick with nobody pressing forward or back. */
    private static final double DRAG = 0.97;
    /** Speed under which a drifting ship stops. */
    private static final double MIN_SPEED = 0.002;
    /** The share of its full sail speed a ship needs to break into ice. */
    private static final double ICE_BREAK_SPEED_SHARE = 0.5;
    /** The share of its full sail speed under which a medium ship already plowing through ice gets stuck in it. */
    private static final double ICE_STUCK_SPEED_SHARE = 0.1;
    /** The share of its full sail speed a medium ship loses for each block of ice it breaks. */
    private static final double ICE_SPEED_LOSS = 0.005;
    /** Ticks after breaking ice in which a medium ship cannot speed up, long enough to reach the next row of ice. */
    private static final int PLOW_TICKS = 20;
    /** How far away breaking ice can be heard, in blocks. */
    private static final double ICE_BREAK_SOUND_RANGE = 16;
    /** How far away from its middle a sailing ship can be heard, in blocks. */
    private static final double SAIL_SOUND_RANGE = 16;
    /** Ticks between two sounds of water washing along the hull. */
    private static final int HULL_SOUND_TICKS = 8;
    /** Ticks between two waves breaking on the bow, which only happens above half of full sail. */
    private static final int WAVE_SOUND_TICKS = 40;
    /** The volume of water along the hull when the ship barely moves. */
    private static final float MIN_HULL_VOLUME = 0.2F;
    /** The volume of water along the hull at full sail. */
    private static final float MAX_HULL_VOLUME = 0.7F;
    /** The volume of a wave breaking on the bow. */
    private static final float WAVE_VOLUME = 0.3F;
    /** Degrees per tick the ship turns at standstill. */
    private static final float MIN_TURN_RATE = 0.8F;
    /** Degrees per tick the ship turns at full sail. */
    private static final float MAX_TURN_RATE = 2.2F;
    /**
     * Ticks the client takes to slide the ship's displays to their new position. A seat is a mob, which clients slide
     * over 3 ticks, so the ship uses the same to keep seated players in step with the deck they see.
     */
    private static final int TELEPORT_TICKS = 3;
    /** Ticks the ship must be still before its deck becomes solid again, so a tap on the helm does not flicker it. */
    private static final int SETTLE_TICKS = 20;
    /** The size of the seat mobs, small enough that they never bump into the ship. */
    private static final double SEAT_SCALE = 0.25;
    /** How far below the point a rider sits on a seat mob floats before anyone sits on it. */
    private static final double SEAT_MOB_DROP = 0.45;
    /** The size of an item drawn on the ship, matching an item in an item frame. */
    private static final float ITEM_PART_SCALE = 0.5F;
    /** How far a rider's feet sit below the point they sit on. */
    private static final double RIDER_HIP_HEIGHT = 0.6;
    /** The smallest gap to its spot that a seat is moved to close. */
    private static final double MIN_SEAT_CORRECTION = 0.0001;

    private final World world;
    private final ShipBlueprint blueprint;
    private final int waterBlockY;
    private final double deckY;
    private final ItemDisplay root;
    private final List<BlockDisplay> partDisplays = new ArrayList<>();
    private final List<ItemDisplay> itemDisplays = new ArrayList<>();
    private final List<ItemDisplay> colliderAnchors = new ArrayList<>();
    private final List<Shulker> colliders = new ArrayList<>();
    private final List<Cow> seats = new ArrayList<>();
    /** How far above each seat mob its rider's feet are, measured once someone sits on it. */
    private final double[] riderOffsets;
    /** The players seated on the ship during the last tick. */
    private final Set<UUID> shipPlayers = new HashSet<>();
    private double x;
    private double z;
    private float yaw;
    private double speed;
    private int tickCount;
    private int stillTicks;
    private ShipSize size = ShipSize.SMALL;
    /** Ticks left in which the ship counts as plowing through ice. */
    private int plowTicks;
    /** The share of the full turning speed this ship reaches, lower for bigger ships. */
    private float turnFactor = 1F;
    private boolean wasMoving;
    private boolean hadHelmsman;
    private int liftCheckTicks;
    /**
     * Ticks between turning the displays to the ship's yaw. Turning sends an update for every display, so a big
     * ship turns them less often and lets the client smooth the turn over the ticks in between.
     */
    private final int turnUpdateTicks;
    private int ticksSinceTurnUpdate;
    private boolean isTurnUpdatePending;
    /** The blocks the ship fills at its current pose, kept until it moves. */
    private Set<Long> filledBlocks;
    /** The ice in the way of the move being checked, broken once the whole move turns out to be possible. */
    private final Set<Block> iceInTheWay = new HashSet<>();
    private boolean hasJustStopped;

    /**
     * Launches a ship centered on the given water block.
     *
     * @param world The world.
     * @param blueprint The shape of the ship.
     * @param centerX The X of the center of the ship.
     * @param waterBlockY The Y of the top water block the ship floats on.
     * @param centerZ The Z of the center of the ship.
     * @param yaw The direction the bow faces.
     */
    public Ship(World world, ShipBlueprint blueprint, double centerX, int waterBlockY, double centerZ, float yaw) {
        this.world = world;
        this.blueprint = blueprint;
        this.waterBlockY = waterBlockY;
        this.deckY = waterBlockY + 1 - blueprint.getDeckSink();
        this.x = centerX;
        this.z = centerZ;
        this.yaw = yaw;
        this.riderOffsets = new double[blueprint.getSeats().size()];
        Arrays.fill(riderOffsets, Double.NaN);
        int partCount = blueprint.getParts().size();
        this.turnUpdateTicks = partCount > HEAVY_THROTTLE_TURN_PARTS ? TELEPORT_TICKS : partCount > THROTTLE_TURN_PARTS ? 2 : 1;

        root = spawnAnchor(new Location(world, x, deckY, z));
        Quaternionf rotation = getRotation(yaw);
        for (ShipBlueprint.Part part : blueprint.getParts()) {
            BlockDisplay display = world.spawn(root.getLocation(), BlockDisplay.class, spawned -> {
                spawned.setBlock(part.blockData());
                spawned.setTransformation(getTransformation(part, rotation));
                spawned.setInterpolationDuration(TELEPORT_TICKS);
                // Displays give off no light, so lanterns and torches are drawn fully lit instead
                if (part.blockData().getLightEmission() > 0) {
                    spawned.setBrightness(new Display.Brightness(15, 15));
                }
                tagAsPart(spawned);
            });
            root.addPassenger(display);
            partDisplays.add(display);
        }
        for (ShipBlueprint.ItemPart itemPart : blueprint.getItemParts()) {
            ItemDisplay display = world.spawn(root.getLocation(), ItemDisplay.class, spawned -> {
                spawned.setItemStack(itemPart.item());
                spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                spawned.setTransformation(getTransformation(itemPart, rotation));
                spawned.setInterpolationDuration(TELEPORT_TICKS);
                tagAsPart(spawned);
            });
            root.addPassenger(display);
            itemDisplays.add(display);
        }

        for (int i = 0; i < blueprint.getSeats().size(); i++) {
            Cow seat = spawnSeat(getSeatMobLocation(i));
            ShipUtils.joinNoPushTeam(seat);
            seats.add(seat);
        }
        spawnColliders();
    }

    /**
     * Provides whether every hull cell would float on loaded open water, with nothing solid where the rest of the ship
     * would be and no other ship in the way.
     *
     * @param world The world.
     * @param blueprint The shape of the ship.
     * @param waterBlockY The Y of the top water block the ship floats on.
     * @param centerX The X of the ship's center.
     * @param centerZ The Z of the ship's center.
     * @param shipYaw The direction the bow would face.
     * @param self The ship being moved, which is never in its own way, or null for a ship that is not sailing yet.
     * @return True if the ship fits there.
     */
    public static boolean fits(World world, ShipBlueprint blueprint, int waterBlockY, double centerX, double centerZ, float shipYaw, Ship self) {
        for (ShipBlueprint.Cell cell : blueprint.getHullCells()) {
            Vector rotated = rotate(new Vector(cell.x(), 0, cell.z()), shipYaw);
            int blockX = (int) Math.floor(centerX + rotated.getX());
            int blockZ = (int) Math.floor(centerZ + rotated.getZ());
            if (!world.isChunkLoaded(blockX >> 4, blockZ >> 4)) {
                return false;
            }
            if (!isOpenWater(world.getBlockAt(blockX, waterBlockY, blockZ))) {
                return false;
            }
        }
        for (ShipBlueprint.BodyCell cell : blueprint.getBodyCells()) {
            Vector rotated = rotate(new Vector(cell.x(), 0, cell.z()), shipYaw);
            int blockX = (int) Math.floor(centerX + rotated.getX());
            int blockZ = (int) Math.floor(centerZ + rotated.getZ());
            if (!world.isChunkLoaded(blockX >> 4, blockZ >> 4)) {
                return false;
            }
            // Parts of the hull below the water line need open water, everything above it needs room
            Block block = world.getBlockAt(blockX, waterBlockY + 1 + cell.y(), blockZ);
            if (cell.y() < 0 ? !isOpenWater(block) : !block.isPassable()) {
                return false;
            }
        }
        return !ShipUtils.isBlockedByOtherShip(world, blueprint, waterBlockY, centerX, centerZ, shipYaw, self);
    }

    /**
     * Provides every block the ship fills at the given pose: its hull in the top water layer and the rest above it.
     *
     * @param blueprint The shape of the ship.
     * @param waterBlockY The Y of the top water block the ship floats on.
     * @param centerX The X of the ship's center.
     * @param centerZ The Z of the ship's center.
     * @param shipYaw The direction the bow faces.
     * @return The packed positions of the blocks the ship fills.
     */
    public static Set<Long> getFilledBlocks(ShipBlueprint blueprint, int waterBlockY, double centerX, double centerZ, float shipYaw) {
        Set<Long> filled = getEdgeBlocks(blueprint, waterBlockY, centerX, centerZ, shipYaw);
        double radians = Math.toRadians(shipYaw);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        for (ShipBlueprint.Cell cell : blueprint.getHullCells()) {
            filled.add(BlockPositionUtils.pack((int) Math.floor(centerX + cell.x() * cos - cell.z() * sin), waterBlockY,
                    (int) Math.floor(centerZ + cell.x() * sin + cell.z() * cos)));
        }
        for (ShipBlueprint.BodyCell cell : blueprint.getBodyCells()) {
            filled.add(BlockPositionUtils.pack((int) Math.floor(centerX + cell.x() * cos - cell.z() * sin), waterBlockY + 1 + cell.y(),
                    (int) Math.floor(centerZ + cell.x() * sin + cell.z() * cos)));
        }
        return filled;
    }

    /**
     * Provides the blocks the outside cells of the ship fill at the given pose, which is enough to find whether it
     * runs into anything while sailing.
     *
     * @param blueprint The shape of the ship.
     * @param waterBlockY The Y of the top water block the ship floats on.
     * @param centerX The X of the ship's center.
     * @param centerZ The Z of the ship's center.
     * @param shipYaw The direction the bow faces.
     * @return The packed positions of the blocks the outside of the ship fills.
     */
    public static Set<Long> getEdgeBlocks(ShipBlueprint blueprint, int waterBlockY, double centerX, double centerZ, float shipYaw) {
        Set<Long> filled = new HashSet<>();
        double radians = Math.toRadians(shipYaw);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        for (ShipBlueprint.BodyCell cell : blueprint.getEdgeCells()) {
            filled.add(BlockPositionUtils.pack((int) Math.floor(centerX + cell.x() * cos - cell.z() * sin), waterBlockY + 1 + cell.y(),
                    (int) Math.floor(centerZ + cell.x() * sin + cell.z() * cos)));
        }
        return filled;
    }

    /**
     * Provides every block the ship fills where it is now, worked out again only after it moves.
     *
     * @return The packed positions of the blocks the ship fills.
     */
    public Set<Long> getFilledBlocks() {
        if (Objects.isNull(filledBlocks)) {
            filledBlocks = getFilledBlocks(blueprint, waterBlockY, x, z, yaw);
        }
        return filledBlocks;
    }

    /**
     * Moves the ship by one tick: reads the helmsman's keys, turns and sails if the water ahead is open, lets go of
     * the deck while moving and makes it solid again once the ship has settled, and keeps every seat in its place.
     */
    public void tick() {
        tickCount++;
        plowTicks = Math.max(0, plowTicks - 1);
        shipPlayers.clear();
        for (Cow seat : seats) {
            for (Entity passenger : seat.getPassengers()) {
                shipPlayers.add(passenger.getUniqueId());
            }
        }

        Player helmsman = getHelmsman();
        float turn = 0F;
        if (Objects.nonNull(helmsman)) {
            turn = readHelm(helmsman);
        } else if (hadHelmsman) {
            // Letting go of the helm drops anchor, so the deck is solid at once for the helmsman to step onto
            speed = 0;
            stillTicks = SETTLE_TICKS;
        } else {
            drift();
        }
        hadHelmsman = Objects.nonNull(helmsman);

        hasJustStopped = false;
        boolean hasMoved = move(turn);
        ticksSinceTurnUpdate++;
        if (isTurnUpdatePending && ticksSinceTurnUpdate >= turnUpdateTicks) {
            turnDisplays();
        }
        if (hasMoved) {
            wasMoving = true;
        } else {
            stillTicks++;
            if (stillTicks >= SETTLE_TICKS && colliders.isEmpty()) {
                spawnColliders();
            }
            if (wasMoving) {
                wasMoving = false;
                hasJustStopped = true;
            }
        }
        if (liftCheckTicks > 0 && !colliders.isEmpty()) {
            liftCheckTicks--;
            liftPlayersOntoDeck();
        }
        moveSeats();
    }

    /**
     * Lifts every player standing inside one of the deck's boxes onto the top of it, so nobody falls through a deck
     * that turned solid around their feet.
     */
    private void liftPlayersOntoDeck() {
        for (Player player : world.getNearbyPlayers(getLocation(), blueprint.getRadius() + 2)) {
            if (player.isInsideVehicle()) {
                continue;
            }
            Location location = player.getLocation();
            BoundingBox playerBox = player.getBoundingBox();
            boolean isLifted = false;
            for (int i = 0; i < MAX_LIFTS; i++) {
                double top = Double.NaN;
                for (Shulker collider : colliders) {
                    BoundingBox box = collider.getBoundingBox();
                    if (box.overlaps(playerBox) && (Double.isNaN(top) || box.getMaxY() > top)) {
                        top = box.getMaxY();
                    }
                }
                if (Double.isNaN(top)) {
                    break;
                }
                playerBox.shift(0, top - playerBox.getMinY(), 0);
                isLifted = true;
            }
            if (isLifted) {
                location.setY(playerBox.getMinY());
                player.setFallDistance(0);
                player.teleport(location);
            }
        }
    }

    /**
     * Sails and turns the ship if the water ahead is open.
     *
     * @param turn The degrees to turn this tick.
     * @return True if the ship moved.
     */
    private boolean move(float turn) {
        if (speed == 0 && turn == 0F) {
            return false;
        }

        float newYaw = yaw + turn;
        double radians = Math.toRadians(newYaw);
        double newX = x - Math.sin(radians) * speed;
        double newZ = z + Math.cos(radians) * speed;
        if (!fitsAlongTheWay(newX, newZ, newYaw)) {
            // Run aground: stop dead, but still let the helmsman turn away from the obstacle
            speed = 0;
            plowTicks = 0;
            newX = x;
            newZ = z;
            if (turn == 0F || !fitsAlongTheWay(x, z, newYaw)) {
                return false;
            }
        }

        breakIce();
        // Standing players are not carried, so the deck lets go of them instead of shoving them around
        removeColliders();
        stillTicks = 0;
        if (newYaw != yaw) {
            isTurnUpdatePending = true;
        }
        x = newX;
        z = newZ;
        yaw = newYaw;
        filledBlocks = null;
        root.teleport(new Location(world, x, deckY, z));
        if (Math.abs(speed) > size.getMaxSpeed() / 2 && tickCount % 4 == 0) {
            spawnWake();
        }
        playSailSounds();
        return true;
    }

    /**
     * Plays the water washing along the hull, louder the faster the ship sails, and waves breaking on the bow once it
     * is fast enough to throw spray. Bigger ships sound deeper. A ship turning on the spot is silent.
     */
    private void playSailSounds() {
        if (speed == 0) {
            return;
        }

        float speedShare = (float) Math.min(1, Math.abs(speed) / size.getMaxSpeed());
        if (tickCount % HULL_SOUND_TICKS == 0) {
            float volume = MIN_HULL_VOLUME + (MAX_HULL_VOLUME - MIN_HULL_VOLUME) * speedShare;
            playSailSound(Sound.ENTITY_BOAT_PADDLE_WATER, volume, size.getHullPitch());
        }
        if (speedShare > 0.5F && tickCount % WAVE_SOUND_TICKS == 0) {
            playSailSound(Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, WAVE_VOLUME, size.getWavePitch());
        }
    }

    /**
     * Plays a sound of the sailing ship to its riders and everyone nearby. The sound is tied to an entity instead of a
     * place, as a fast ship would leave it behind. Riders hear it from themselves, so it is just as loud in every seat.
     *
     * @param sound The sound.
     * @param volume The volume before the listener's own setting.
     * @param basePitch The lowest pitch, raised a little at random so that the sound does not feel looped.
     */
    private void playSailSound(Sound sound, float volume, float basePitch) {
        float pitch = basePitch + ThreadLocalRandom.current().nextFloat() * 0.25F;
        for (Player rider : getRiders()) {
            playTransportationSound(rider, rider, sound, volume, pitch);
        }
        for (Player listener : world.getNearbyPlayers(root.getLocation(), SAIL_SOUND_RANGE)) {
            if (!shipPlayers.contains(listener.getUniqueId())) {
                playTransportationSound(listener, root, sound, volume, pitch);
            }
        }
    }

    private void playTransportationSound(Player listener, Entity source, Sound sound, float volume, float pitch) {
        float share = getTransportationVolume(listener);
        if (share > 0) {
            listener.playSound(source, sound, SoundCategory.BLOCKS, volume * share, pitch);
        }
    }

    /**
     * Provides the player's own Transportation volume from {@code /sounds}.
     *
     * @param listener The player hearing the sound.
     * @return The share of the full volume to play sounds at, where 0 is muted.
     */
    private static float getTransportationVolume(Player listener) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(listener.getUniqueId());
        return Objects.isNull(aranarthPlayer) ? 1F : aranarthPlayer.getTransportationSoundVolume() / 100F;
    }

    /**
     * Turns every display to the ship's current yaw. The client slides them there over the next few ticks.
     */
    private void turnDisplays() {
        isTurnUpdatePending = false;
        ticksSinceTurnUpdate = 0;
        Quaternionf rotation = getRotation(yaw);
        List<ShipBlueprint.Part> parts = blueprint.getParts();
        for (int i = 0; i < partDisplays.size(); i++) {
            BlockDisplay display = partDisplays.get(i);
            display.setInterpolationDelay(0);
            display.setTransformation(getTransformation(parts.get(i), rotation));
        }
        List<ShipBlueprint.ItemPart> itemParts = blueprint.getItemParts();
        for (int i = 0; i < itemDisplays.size(); i++) {
            ItemDisplay display = itemDisplays.get(i);
            display.setInterpolationDelay(0);
            display.setTransformation(getTransformation(itemParts.get(i), rotation));
        }
    }

    /**
     * Breaks the ice the ship is sailing into: open water in the hull's way, and nothing above the water line. Every
     * block of it slows a medium ship down.
     */
    private void breakIce() {
        if (iceInTheWay.isEmpty()) {
            return;
        }

        for (Block block : iceInTheWay) {
            world.spawnParticle(Particle.BLOCK, block.getLocation().add(0.5, 0.5, 0.5), 10, 0.3, 0.3, 0.3, Material.ICE.createBlockData());
            block.setType(block.getY() <= waterBlockY ? Material.WATER : Material.AIR);
        }
        // One sound for all of it, as a wide bow breaks many blocks at once
        playIceBreakSound(iceInTheWay.iterator().next().getLocation());
        if (size == ShipSize.MEDIUM) {
            speed = Math.max(0, speed - size.getMaxSpeed() * ICE_SPEED_LOSS * iceInTheWay.size());
            plowTicks = PLOW_TICKS;
        }
        iceInTheWay.clear();
    }

    /**
     * Plays the sound of breaking ice to everyone nearby, each at their own Transportation volume from {@code /sounds}.
     *
     * @param location Where the ice broke.
     */
    private void playIceBreakSound(Location location) {
        for (Player listener : world.getNearbyPlayers(location, ICE_BREAK_SOUND_RANGE)) {
            float volume = getTransportationVolume(listener);
            if (volume > 0) {
                listener.playSound(location, Sound.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, volume, 0.8F);
            }
        }
    }

    /**
     * Checks the ship against the world at every step between where it is and where it is going this tick, noting the
     * ice it would break on the way.
     *
     * @param newX The X the ship is going to.
     * @param newZ The Z the ship is going to.
     * @param newYaw The way the bow will face.
     * @return True if the ship fits all along the way.
     */
    private boolean fitsAlongTheWay(double newX, double newZ, float newYaw) {
        iceInTheWay.clear();
        // The ends of a long ship sweep further than its center when it turns
        double sweep = Math.max(Math.hypot(newX - x, newZ - z), blueprint.getRadius() * Math.toRadians(Math.abs(newYaw - yaw)));
        int steps = Math.max(1, (int) Math.ceil(sweep / MAX_CHECK_STEP));
        for (int i = 1; i <= steps; i++) {
            double share = i / (double) steps;
            if (!fitsWhileSailing(x + (newX - x) * share, z + (newZ - z) * share, yaw + (newYaw - yaw) * (float) share)) {
                return false;
            }
        }
        return canBreakIceInTheWay();
    }

    /**
     * Provides whether the helmsman may break all the ice in the way, so a ship cannot damage protected land.
     *
     * @return True if there is no ice in the way or the helmsman may break all of it.
     */
    private boolean canBreakIceInTheWay() {
        if (iceInTheWay.isEmpty()) {
            return true;
        }
        Player helmsman = getHelmsman();
        if (Objects.isNull(helmsman)) {
            return false;
        }

        for (Block block : iceInTheWay) {
            if (!PlacedFoodUtils.canBuild(helmsman, block)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Provides whether the ship is big and fast enough to break the block and it is regular ice. Ice from bending is left
     * alone as it reverts by itself, and so is ice at the water line over air, where its water would pour down.
     *
     * @param block The block in the way.
     * @return True if the ship can break the block.
     */
    private boolean isBreakableIce(Block block) {
        double neededShare = plowTicks > 0 ? ICE_STUCK_SPEED_SHARE : ICE_BREAK_SPEED_SHARE;
        return block.getType() == Material.ICE && size != ShipSize.SMALL && speed >= size.getMaxSpeed() * neededShare && !TempBlock.isTempBlock(block)
                && (block.getY() > waterBlockY || !block.getRelative(BlockFace.DOWN).isEmpty());
    }

    /**
     * Provides whether the outside of the ship would float on loaded open water with nothing solid in its way and no
     * other ship there. A sailing ship moves less than a block between checks, so whatever it runs into meets its
     * outside first, and checking only those cells keeps big ships cheap to sail. Ice the ship can break is noted
     * instead of being in the way.
     *
     * @param centerX The X of the ship's center.
     * @param centerZ The Z of the ship's center.
     * @param shipYaw The direction the bow would face.
     * @return True if the ship fits.
     */
    private boolean fitsWhileSailing(double centerX, double centerZ, float shipYaw) {
        double radians = Math.toRadians(shipYaw);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        for (ShipBlueprint.BodyCell cell : blueprint.getEdgeCells()) {
            int blockX = (int) Math.floor(centerX + cell.x() * cos - cell.z() * sin);
            int blockZ = (int) Math.floor(centerZ + cell.x() * sin + cell.z() * cos);
            if (!world.isChunkLoaded(blockX >> 4, blockZ >> 4)) {
                return false;
            }
            Block block = world.getBlockAt(blockX, waterBlockY + 1 + cell.y(), blockZ);
            boolean isClear = cell.y() < 0 ? isOpenWater(block) : block.getType().isAir() || block.isPassable();
            if (isClear) {
                continue;
            }
            if (!isBreakableIce(block)) {
                return false;
            }
            iceInTheWay.add(block);
        }
        return !ShipUtils.isBlockedByOtherShip(world, blueprint, waterBlockY, centerX, centerZ, shipYaw, this);
    }

    /**
     * Gives every seat the velocity that brings it to its spot on the ship by the end of the tick. The seat's own
     * physics then move it, carrying its rider along without teleporting them.
     */
    private void moveSeats() {
        for (int i = 0; i < seats.size(); i++) {
            Cow seat = seats.get(i);
            List<Entity> passengers = seat.getPassengers();
            if (!passengers.isEmpty() && Double.isNaN(riderOffsets[i])) {
                riderOffsets[i] = passengers.getFirst().getLocation().getY() - seat.getLocation().getY();
            }

            Vector gap = getSeatMobLocation(i).toVector().subtract(seat.getLocation().toVector());
            if (gap.lengthSquared() < MIN_SEAT_CORRECTION * MIN_SEAT_CORRECTION) {
                if (seat.getVelocity().lengthSquared() > 0) {
                    seat.setVelocity(new Vector());
                }
                continue;
            }
            seat.setVelocity(gap);
        }
    }

    /**
     * Provides where a seat mob belongs: once someone sat on it, low enough that its rider sits on the seat's block,
     * and until then just above the deck.
     *
     * @param index The index of the seat.
     * @return The seat mob's location.
     */
    private Location getSeatMobLocation(int index) {
        Vector seatPoint = blueprint.getSeats().get(index).position();
        double mobHeight = Double.isNaN(riderOffsets[index])
                ? seatPoint.getY() - SEAT_MOB_DROP
                : seatPoint.getY() - RIDER_HIP_HEIGHT - riderOffsets[index];
        return toWorld(new Vector(seatPoint.getX(), mobHeight, seatPoint.getZ()), x, z, yaw);
    }

    /**
     * Removes every entity of the ship, letting its riders off first.
     */
    public void remove() {
        for (Cow seat : seats) {
            seat.eject();
            ShipUtils.leaveNoPushTeam(seat);
            seat.remove();
        }
        removeColliders();
        for (BlockDisplay display : partDisplays) {
            display.remove();
        }
        for (ItemDisplay display : itemDisplays) {
            display.remove();
        }
        root.eject();
        root.remove();
        shipPlayers.clear();
    }

    /**
     * Provides whether every entity of the ship still exists. A ship whose chunk unloaded or whose entities were
     * killed must be removed.
     *
     * @return True if the ship is intact.
     */
    public boolean isIntact() {
        if (!root.isValid()) {
            return false;
        }
        for (Cow seat : seats) {
            if (!seat.isValid()) {
                return false;
            }
        }
        for (int i = 0; i < colliders.size(); i++) {
            if (!colliders.get(i).isValid() || !colliderAnchors.get(i).isValid()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Provides whether the entity is one of this ship's clickable pieces.
     *
     * @param entity The entity.
     * @return True if the entity is one of this ship's seats or deck shulkers.
     */
    public boolean owns(Entity entity) {
        return (entity instanceof Cow seat && seats.contains(seat)) || (entity instanceof Shulker collider && colliders.contains(collider));
    }

    /**
     * Finds the seat a player clicking the given entity wants to sit in: the seat itself, or the deck under a seat or
     * the helm's wheel.
     *
     * @param clicked The entity that was clicked.
     * @return The seat, or null if the click was not on or next to a seat.
     */
    public Cow getSeatFor(Entity clicked) {
        if (clicked instanceof Cow seat && seats.contains(seat)) {
            return seat;
        }

        if (!(clicked instanceof Shulker collider)) {
            return null;
        }
        int index = colliders.indexOf(collider);
        if (index < 0) {
            return null;
        }
        Vector offset = blueprint.getColliders().get(index).offset();
        ShipBlueprint.Cell cell = new ShipBlueprint.Cell(offset.getBlockX(), offset.getBlockZ());
        List<ShipBlueprint.Seat> blueprintSeats = blueprint.getSeats();
        for (int i = 0; i < blueprintSeats.size(); i++) {
            if (blueprintSeats.get(i).cells().contains(cell)) {
                return seats.get(i);
            }
        }
        return null;
    }

    /**
     * Provides whether the seat steers the ship.
     *
     * @param seat The seat.
     * @return True if the seat is the helm.
     */
    public boolean isHelm(Cow seat) {
        int index = seats.indexOf(seat);
        return index >= 0 && blueprint.getSeats().get(index).isHelm();
    }

    /**
     * Provides the current center of the ship at deck height.
     *
     * @return The location of the ship.
     */
    public Location getLocation() {
        return new Location(world, x, deckY, z);
    }

    /**
     * Provides the player steering the ship.
     *
     * @return The helmsman, or null if nobody is at the helm.
     */
    public Player getHelmsman() {
        List<ShipBlueprint.Seat> blueprintSeats = blueprint.getSeats();
        for (int i = 0; i < blueprintSeats.size(); i++) {
            if (!blueprintSeats.get(i).isHelm()) {
                continue;
            }
            for (Entity passenger : seats.get(i).getPassengers()) {
                if (passenger instanceof Player player) {
                    return player;
                }
            }
        }
        return null;
    }

    /**
     * Updates the speed from the helmsman's forward and back keys.
     *
     * @param helmsman The player at the helm.
     * @return The degrees the ship turns this tick.
     */
    private float readHelm(Player helmsman) {
        Input input = helmsman.getCurrentInput();
        double maxSpeed = size.getMaxSpeed();
        double acceleration = maxSpeed / size.getAccelerationTicks();
        if (input.isForward()) {
            // A ship plowing through ice only keeps the speed it has left, or it would never get stuck
            if (plowTicks == 0) {
                speed = Math.min(maxSpeed, speed + acceleration);
            }
        } else if (input.isBackward()) {
            speed = Math.max(-MAX_REVERSE_SPEED, speed - acceleration * BRAKING_FACTOR);
        } else {
            drift();
        }

        float turnRate = (MIN_TURN_RATE + (MAX_TURN_RATE - MIN_TURN_RATE) * (float) Math.min(1, Math.abs(speed) / maxSpeed)) * turnFactor;
        float turn = 0F;
        // A rising yaw turns to the right
        if (input.isLeft()) {
            turn -= turnRate;
        }
        if (input.isRight()) {
            turn += turnRate;
        }
        return turn;
    }

    private void drift() {
        speed *= DRAG;
        if (Math.abs(speed) < MIN_SPEED) {
            speed = 0;
        }
    }

    private static boolean isOpenWater(Block block) {
        Material type = block.getType();
        return type == Material.WATER || type == Material.BUBBLE_COLUMN || type == Material.SEAGRASS
                || type == Material.TALL_SEAGRASS || type == Material.KELP || type == Material.KELP_PLANT;
    }

    /**
     * Makes the deck solid with invisible shulkers at the ship's current pose.
     */
    private void spawnColliders() {
        liftCheckTicks = LIFT_CHECK_TICKS;
        for (ShipBlueprint.Collider collider : blueprint.getColliders()) {
            ItemDisplay anchor = spawnAnchor(toWorld(collider.offset(), x, z, yaw));
            Shulker shulker = world.spawn(anchor.getLocation(), Shulker.class, spawned -> {
                spawned.setAI(false);
                spawned.setInvisible(true);
                spawned.setSilent(true);
                spawned.setInvulnerable(true);
                spawned.setGravity(false);
                spawned.setPeek(0F);
                if (collider.size() > 1) {
                    AttributeInstance scale = spawned.getAttribute(Attribute.SCALE);
                    if (Objects.nonNull(scale)) {
                        scale.setBaseValue(collider.size());
                    }
                }
                // Keeps the shulkers out of the hostile mob cap
                spawned.setRemoveWhenFarAway(false);
                tagAsPart(spawned);
            });
            // Riding an anchor keeps the shulker exactly in place instead of snapping to the block grid
            anchor.addPassenger(shulker);
            ShipUtils.joinNoPushTeam(shulker);
            colliderAnchors.add(anchor);
            colliders.add(shulker);
        }
    }

    private void removeColliders() {
        for (Shulker shulker : colliders) {
            ShipUtils.leaveNoPushTeam(shulker);
            shulker.remove();
        }
        for (ItemDisplay anchor : colliderAnchors) {
            anchor.remove();
        }
        colliders.clear();
        colliderAnchors.clear();
    }

    /**
     * Spawns an invisible seat mob that never thinks, falls, makes a sound, takes damage, gets pushed or despawns.
     *
     * @param location Where the seat goes.
     * @return The seat.
     */
    private Cow spawnSeat(Location location) {
        return world.spawn(location, Cow.class, spawned -> {
            spawned.setAware(false);
            spawned.setGravity(false);
            spawned.setInvisible(true);
            spawned.setSilent(true);
            spawned.setInvulnerable(true);
            spawned.setCollidable(false);
            spawned.setRemoveWhenFarAway(false);
            spawned.setAdult();
            spawned.setAgeLock(true);
            AttributeInstance scale = spawned.getAttribute(Attribute.SCALE);
            if (Objects.nonNull(scale)) {
                scale.setBaseValue(SEAT_SCALE);
            }
            tagAsPart(spawned);
        });
    }

    private void spawnWake() {
        double radians = Math.toRadians(yaw);
        for (ShipBlueprint.Cell cell : blueprint.getHullCells()) {
            // Only the cells at the very front of the hull throw spray
            if (blueprint.isHullCell(cell.x(), cell.z() + 1)) {
                continue;
            }
            Location location = toWorld(new Vector(cell.x(), 0, cell.z() + 0.5), x, z, yaw);
            location.setY(waterBlockY + 1);
            location.add(-Math.sin(radians) * 0.3, 0, Math.cos(radians) * 0.3);
            world.spawnParticle(Particle.SPLASH, location, 6, 0.3, 0.05, 0.3, 0);
        }
    }

    private ItemDisplay spawnAnchor(Location location) {
        return world.spawn(location, ItemDisplay.class, spawned -> {
            spawned.setTeleportDuration(TELEPORT_TICKS);
            tagAsPart(spawned);
        });
    }

    private void tagAsPart(Entity entity) {
        // Never saved, so a crash can never leave pieces of a ship behind
        entity.setPersistent(false);
        entity.getPersistentDataContainer().set(CustomKeys.SHIP_PART, PersistentDataType.BYTE, (byte) 1);
    }

    /**
     * Converts an offset in the ship's frame into a world location for the given pose.
     *
     * @param offset The offset in the ship's frame.
     * @param centerX The X of the ship's center.
     * @param centerZ The Z of the ship's center.
     * @param shipYaw The direction the bow faces.
     * @return The world location.
     */
    private Location toWorld(Vector offset, double centerX, double centerZ, float shipYaw) {
        Vector rotated = rotate(offset, shipYaw);
        return new Location(world, centerX + rotated.getX(), deckY + offset.getY(), centerZ + rotated.getZ());
    }

    /**
     * Turns an offset in the ship's frame around the vertical axis to the given yaw.
     *
     * @param offset The offset in the ship's frame.
     * @param shipYaw The direction the bow faces.
     * @return The turned offset.
     */
    private static Vector rotate(Vector offset, float shipYaw) {
        double radians = Math.toRadians(shipYaw);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        return new Vector(offset.getX() * cos - offset.getZ() * sin, offset.getY(), offset.getX() * sin + offset.getZ() * cos);
    }

    /**
     * Provides the rotation that turns the ship's frame to the given yaw, matching {@code toWorld}.
     *
     * @param shipYaw The direction the bow faces.
     * @return The rotation.
     */
    private Quaternionf getRotation(float shipYaw) {
        return new Quaternionf().rotationY((float) -Math.toRadians(shipYaw));
    }

    /**
     * Places an item relative to the anchor: the item is turned to face its way in the ship's frame, then its center
     * and the item itself are turned together around the anchor.
     *
     * @param itemPart The item.
     * @param rotation The ship's rotation.
     * @return The transformation of the item's display.
     */
    private Transformation getTransformation(ShipBlueprint.ItemPart itemPart, Quaternionf rotation) {
        Vector3f translation = rotation.transform(new Vector3f(itemPart.center()));
        Quaternionf facing = new Quaternionf(rotation).mul(getFacingRotation(itemPart.facing()));
        return new Transformation(translation, facing, new Vector3f(ITEM_PART_SCALE), new Quaternionf());
    }

    /**
     * Provides the rotation that turns an item drawn facing south to face the given way, the way an item frame does.
     *
     * @param facing The way the item faces.
     * @return The rotation.
     */
    private static Quaternionf getFacingRotation(BlockFace facing) {
        return switch (facing) {
            case UP -> new Quaternionf().rotationX((float) -Math.toRadians(90));
            case DOWN -> new Quaternionf().rotationX((float) Math.toRadians(90));
            case NORTH -> new Quaternionf().rotationY((float) Math.toRadians(180));
            case EAST -> new Quaternionf().rotationY((float) Math.toRadians(90));
            case WEST -> new Quaternionf().rotationY((float) -Math.toRadians(90));
            default -> new Quaternionf();
        };
    }

    /**
     * Places a part relative to the anchor: the block is scaled, then its corner offset and the block itself are
     * turned together around the anchor.
     *
     * @param part The part.
     * @param rotation The ship's rotation.
     * @return The transformation of the part's display.
     */
    private Transformation getTransformation(ShipBlueprint.Part part, Quaternionf rotation) {
        Vector3f translation = rotation.transform(new Vector3f(part.corner()));
        return new Transformation(translation, new Quaternionf(rotation), new Vector3f(part.scale()), new Quaternionf());
    }

    /**
     * Provides whether the ship came to a stop during the last tick after sailing.
     *
     * @return True if the ship has just stopped.
     */
    public boolean hasJustStopped() {
        return hasJustStopped;
    }

    /**
     * Provides whether the ship is sailing or turning right now.
     *
     * @return True if the ship is moving.
     */
    public boolean isMoving() {
        return stillTicks == 0 && tickCount > 0;
    }

    /**
     * Provides the players seated on the ship right now, the helmsman included.
     *
     * @return The seated players.
     */
    public List<Player> getRiders() {
        List<Player> riders = new ArrayList<>();
        for (Cow seat : seats) {
            for (Entity passenger : seat.getPassengers()) {
                if (passenger instanceof Player player) {
                    riders.add(player);
                }
            }
        }
        return riders;
    }

    /**
     * Sets how the ship sails and turns for its size.
     *
     * @param size The size of the ship.
     * @param turnFactor The share of the full turning speed the ship reaches.
     */
    public void setSize(ShipSize size, float turnFactor) {
        this.size = size;
        this.turnFactor = turnFactor;
    }

    public Set<UUID> getShipPlayers() {
        return shipPlayers;
    }

    public World getWorld() {
        return world;
    }

    public ShipBlueprint getBlueprint() {
        return blueprint;
    }

    public int getWaterBlockY() {
        return waterBlockY;
    }

    public double getX() {
        return x;
    }

    public double getZ() {
        return z;
    }

    public float getYaw() {
        return yaw;
    }
}
