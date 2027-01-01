package com.aearost.aranarthcore.event.mob;

import com.aearost.aranarthcore.objects.BadgerMoleBody;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.CreatureBodyUtils;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.MountUtils;
import com.projectkorra.projectkorra.ability.EarthAbility;
import com.projectkorra.projectkorra.util.TempBlock;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sniffer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Digs a round tunnel with a flat floor in the direction that the rider of a Badger Mole is looking, with enough room for
 * both of them. Ores are left behind at first, and crushed by the next tunnel that is dug through the same place.
 */
public class SnifferTunnel extends BukkitRunnable {

    private static final double RANGE = 25;
    private static final double DEPTH_STEP = 0.5;
    private static final double MAX_RADIUS = 3.5;
    private static final double RADIUS_STEP = 0.25;
    private static final int ANGLE_STEP = 15; // degrees
    /** Blocks from the feet of the mount to the middle of the tunnel, which leaves room above the head of its rider. */
    private static final double MIDDLE_HEIGHT = 2.9;
    /** Spots to dig in one slice of the tunnel, and in one of the smaller tunnel that the dig speeds are made for. */
    private static final double SPOTS_PER_SLICE = MAX_RADIUS / RADIUS_STEP * 360 / ANGLE_STEP;
    private static final double SPOTS_PER_SPEED_SLICE = 216;
    /** How far up or down the rider can look for the mount to still walk through the tunnel, as the height of its direction. */
    private static final double MAX_WALKABLE_HEIGHT = 0.7;
    /** Blocks that a tunnel can rise or drop per block and still count as level. */
    private static final double LEVEL_SLOPE = 0.05;
    /** Room above a tunnel that slopes, as the mount stands on the highest block under its whole length. */
    private static final double SLOPE_HEADROOM = 1;
    private static final long REVERT_TIME_MS = 200_000L; // 3m 20s
    private static final int DIG_XP_BLOCKS_PER_LEVEL = 114;
    /** Ticks between two sounds of breaking blocks. */
    private static final int BREAK_SOUND_TICKS = 3;

    /** Blocks that must never be dug regardless of earthbendability. */
    private static final Set<Material> NON_DIGGABLE = Set.of(
            Material.BEDROCK,
            Material.END_PORTAL_FRAME,
            Material.END_PORTAL,
            Material.NETHER_PORTAL,
            Material.REINFORCED_DEEPSLATE,
            Material.COMMAND_BLOCK,
            Material.CHAIN_COMMAND_BLOCK,
            Material.REPEATING_COMMAND_BLOCK,
            Material.STRUCTURE_BLOCK,
            Material.BARRIER,
            Material.LIGHT
    );

    /** What the ores drop when they are crushed: the same as for any pickaxe without enchantments. */
    private static final ItemStack CRUSHING_TOOL = new ItemStack(Material.NETHERITE_PICKAXE);

    /** The ores that earlier tunnels left behind - when the rock around them is back again, in milliseconds. */
    private static final Map<Block, Long> exposedOres = new HashMap<>();

    private final Map<UUID, SnifferTunnel> activeTunnels;
    private final Player rider;
    private final UUID snifferUUID;
    private final boolean canCrushOres;
    /** The ores that this tunnel left behind, which only the next one may crush. */
    private final Set<Block> oresLeft = new HashSet<>();
    /** The middle of the slice being dug, which is always above the floor by {@link #MIDDLE_HEIGHT}. */
    private final Location middle;
    private final Vector direction;
    private final boolean isWalkable;
    /** Blocks that the ceiling is higher than that of a level tunnel. */
    private final int extraHeight;
    /** The directions across the tunnel, to its side and to its ceiling. */
    private final Vector side;
    private final Vector up;
    private final double spotsPerTick;
    private double spotsLeft;
    private double depth;
    private double radius = RADIUS_STEP;
    private int angle;
    private boolean hasReachedGround;
    private int blocksDiggedThisTunnel;
    private int ticks;
    /** The last block dug since the last sound, and where it was. */
    private BlockData lastDug;
    private Location lastDugLocation;

    /**
     * Creates a tunnel that starts at the mount.
     *
     * @param rider The player riding the mount.
     * @param sniffer The sniffer under the body of the Badger Mole.
     * @param activeTunnels The tunnels being dug, by mount.
     * @param digSpeed The dig speed of the mount.
     * @param canCrushOres True if it may crush the ores that earlier tunnels left behind.
     */
    public SnifferTunnel(Player rider, Sniffer sniffer, Map<UUID, SnifferTunnel> activeTunnels, int digSpeed, boolean canCrushOres) {
        this.activeTunnels = activeTunnels;
        this.rider = rider;
        this.canCrushOres = canCrushOres;
        this.snifferUUID = sniffer.getUniqueId();
        this.middle = sniffer.getLocation().add(0, MIDDLE_HEIGHT, 0);
        Location eyes = rider.getEyeLocation();
        this.direction = eyes.getDirection();
        // Taken from the yaw, as there would be no side when looking straight up or down
        double yaw = Math.toRadians(eyes.getYaw());
        this.side = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
        this.up = direction.getCrossProduct(side).normalize();
        this.spotsPerTick = digSpeed * SPOTS_PER_SLICE / SPOTS_PER_SPEED_SLICE;
        this.isWalkable = Math.abs(direction.getY()) <= MAX_WALKABLE_HEIGHT;
        double slope = Math.abs(direction.getY()) / Math.hypot(direction.getX(), direction.getZ());
        this.extraHeight = isWalkable && slope > LEVEL_SLOPE ? (int) Math.ceil(slope * sniffer.getWidth() / 2 + SLOPE_HEADROOM) : 0;
        setBodyDigging(true);
    }

    /**
     * Digs the next part of the tunnel, until it is as long as it can be.
     */
    @Override
    public void run() {
        Entity entity = Bukkit.getEntity(snifferUUID);
        if (!(entity instanceof Sniffer) || entity.isDead()) {
            finish();
            return;
        }

        spotsLeft += spotsPerTick;
        while (spotsLeft >= 1) {
            if (depth > RANGE) {
                finish();
                return;
            }
            digSpot();
            boolean isNextSlice = advance();
            // The same rule as for EarthTunnel, which reaches less far ahead of its bender
            if (isNextSlice && AranarthBendingUtils.preventAbilityNearDominion(rider, middle)) {
                finish();
                return;
            }
            spotsLeft--;
        }
        playEffects(entity.getLocation());
        ticks++;
    }

    /**
     * Digs the next spot of the slice, and the ones above it if the tunnel needs a higher ceiling.
     */
    private void digSpot() {
        double turn = Math.toRadians(angle);
        Location spot = middle.clone()
                .add(side.clone().multiply(Math.cos(turn) * radius))
                .add(up.clone().multiply(Math.sin(turn) * radius));
        dig(spot);
        if (angle <= 180) {
            for (int i = 0; i < extraHeight; i++) {
                dig(spot.add(0, 1, 0));
            }
        }
    }

    private void dig(Location spot) {
        Block block = spot.getBlock();
        if (block.getType().isAir()) {
            // An earlier tunnel
            hasReachedGround = hasReachedGround || TempBlock.isTempBlock(block);
            return;
        }
        if (isFloor(block) || !AranarthBendingUtils.canBendBlock(rider, block)) {
            return;
        }
        if (isOre(block)) {
            handleOre(block, spot);
            return;
        }
        if (!isDiggable(block)) {
            return;
        }

        hasReachedGround = true;
        lastDug = block.getBlockData();
        lastDugLocation = spot.clone();
        if (TempBlock.isTempBlock(block)) {
            block.setType(Material.AIR, false);
        } else {
            new TempBlock(block, Material.AIR).setRevertTime(REVERT_TIME_MS);
        }
        countDugBlock();
    }

    /**
     * Crushes an ore that an earlier tunnel left behind, for good and with its drops, or leaves it to the next one.
     */
    private void handleOre(Block block, Location spot) {
        // Ores that an ability moved or made go back to where they were, which would leave two of them
        if (TempBlock.isTempBlock(block) || EarthAbility.getMovedEarth().containsKey(block)) {
            return;
        }
        if (!canCrushOres || exposedOres.getOrDefault(block, 0L) < System.currentTimeMillis()) {
            oresLeft.add(block);
            return;
        }

        hasReachedGround = true;
        lastDug = block.getBlockData();
        lastDugLocation = spot.clone();
        exposedOres.remove(block);
        block.breakNaturally(CRUSHING_TOOL, false, true);
        countDugBlock();
    }

    private void countDugBlock() {
        blocksDiggedThisTunnel++;
        if (blocksDiggedThisTunnel >= DIG_XP_BLOCKS_PER_LEVEL) {
            MountUtils.addDigXp(snifferUUID, 1);
            blocksDiggedThisTunnel -= DIG_XP_BLOCKS_PER_LEVEL;
        }
    }

    /**
     * Moves on to the next spot: around the circle first, then to a wider circle, then further ahead.
     *
     * @return True if the spot is in the next slice of the tunnel.
     */
    private boolean advance() {
        angle += ANGLE_STEP;
        if (angle < 360) {
            return false;
        }
        angle = 0;
        radius += RADIUS_STEP;
        if (radius <= MAX_RADIUS) {
            return false;
        }
        radius = RADIUS_STEP;
        depth += DEPTH_STEP;
        Vector step = direction.clone().multiply(DEPTH_STEP);
        // Only rises from where the ground starts, as the mount could not reach the tunnel from below otherwise
        if (!hasReachedGround && isWalkable && direction.getY() > 0) {
            step.setY(0);
        }
        middle.add(step);
        return true;
    }

    /**
     * Provides whether a block is part of the ground to walk on, which rises or drops along with the tunnel.
     */
    private boolean isFloor(Block block) {
        return isWalkable && block.getY() + 1 <= middle.getY() - MIDDLE_HEIGHT + 0.01;
    }

    private boolean isDiggable(Block block) {
        Material type = block.getType();
        if (NON_DIGGABLE.contains(type) || block.isLiquid()) {
            return false;
        }
        // Only allow blocks that ProjectKorra considers earthbendable (earth, metal, sand, mud)
        return EarthAbility.isEarthbendable(type, true, true, false);
    }

    private boolean isOre(Block block) {
        return block.getType().name().endsWith("_ORE") || block.getType() == Material.ANCIENT_DEBRIS;
    }

    /**
     * Plays the claws raking through the ground in time with the strokes of the body, and the blocks that break.
     */
    private void playEffects(Location mount) {
        if (Objects.isNull(lastDug)) {
            return;
        }

        if (ticks % BadgerMoleBody.CLAW_STROKE_TICKS == 0) {
            CustomMobUtils.playSound(mount, Sound.ITEM_SHOVEL_FLATTEN, 1.1F, 0.5F + 0.1F * (ticks % 2));
            CustomMobUtils.playSound(mount, Sound.BLOCK_ROOTED_DIRT_BREAK, 1.2F, 0.6F);
        }
        if (ticks % BREAK_SOUND_TICKS == 0) {
            CustomMobUtils.playSound(mount, lastDug.getSoundGroup().getBreakSound(), 0.7F, 0.65F + 0.05F * (ticks % 4));
            lastDugLocation.getWorld().spawnParticle(Particle.BLOCK, lastDugLocation, 14, 1.2, 1.2, 1.2, 0, lastDug);
            lastDug = null;
        }
    }

    private void finish() {
        activeTunnels.remove(snifferUUID);
        cancel();
    }

    /**
     * Stops digging, whether the tunnel is done, its rider let go or the mount is gone.
     */
    @Override
    public synchronized void cancel() {
        super.cancel();
        setBodyDigging(false);
        long now = System.currentTimeMillis();
        exposedOres.values().removeIf(end -> end < now);
        for (Block ore : oresLeft) {
            exposedOres.put(ore, now + REVERT_TIME_MS);
        }
        oresLeft.clear();
    }

    private void setBodyDigging(boolean isDigging) {
        Entity entity = Bukkit.getEntity(snifferUUID);
        if (Objects.nonNull(entity) && CreatureBodyUtils.getBody(entity) instanceof BadgerMoleBody body) {
            body.setDigging(isDigging);
        }
    }
}
