package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.LockedContainer;
import com.aearost.aranarthcore.objects.ShipBlueprint;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Provides the rules of player-built ships: finding the blocks of a build, checking it can become a ship, the size caps
 * of each rank, and turning its blocks into the blueprint it is drawn and sailed with.
 */
public class ShipBuildUtils {

    /** The size caps of each rank, from Peasant to Emperor: blocks, length, width and height. */
    private static final int[][] RANK_CAPS = {
            {50, 10, 5, 7},
            {100, 13, 5, 9},
            {150, 16, 7, 11},
            {250, 20, 9, 13},
            {400, 25, 11, 15},
            {600, 28, 13, 17},
            {850, 30, 15, 19},
            {1150, 40, 17, 21},
            {1500, 50, 21, 25}
    };
    /** The only entities a ship carries along. Anything else aboard stays where it is when the ship launches. */
    private static final Set<EntityType> CARRIED_ENTITIES = EnumSet.of(EntityType.ITEM_FRAME, EntityType.GLOW_ITEM_FRAME, EntityType.PAINTING,
            EntityType.ARMOR_STAND);
    /** Blocks per tick a vanilla boat sails on open water. */
    private static final double VANILLA_BOAT_SPEED = 0.4;
    /** Ships up to this many blocks sail as fast as a vanilla boat, and bigger ships sail faster. */
    private static final int BASE_SPEED_BLOCKS = 100;
    /** How many times as fast as a vanilla boat the biggest ship sails. */
    private static final double MAX_SPEED_MULTIPLIER = 3;
    /** The share of the full turning speed the biggest ship turns at. */
    private static final float MIN_TURN_FACTOR = 0.6F;
    /** Past this many solid boxes, only the boxes players stand on are kept, so a huge ship stays light. */
    private static final int MAX_COLLIDERS = 400;
    /** The biggest cube a stretch of deck is merged into. */
    private static final int MAX_COLLIDER_SIZE = 4;
    /** How many problem blocks are listed by name before the rest are only counted. */
    private static final int MAX_LISTED_TYPES = 5;
    /** Blocks that move other blocks or items, or make things, which could duplicate them aboard a ship. */
    private static final Set<Material> REDSTONE_BLOCKS = EnumSet.of(Material.PISTON, Material.STICKY_PISTON, Material.PISTON_HEAD,
            Material.MOVING_PISTON, Material.OBSERVER, Material.DISPENSER, Material.DROPPER, Material.HOPPER, Material.REDSTONE_WIRE,
            Material.REDSTONE_TORCH, Material.REDSTONE_WALL_TORCH, Material.REPEATER, Material.COMPARATOR, Material.TNT, Material.RAIL,
            Material.POWERED_RAIL, Material.DETECTOR_RAIL, Material.ACTIVATOR_RAIL, Material.SCULK_SENSOR, Material.CALIBRATED_SCULK_SENSOR,
            Material.SCULK_SHRIEKER, Material.SCULK_CATALYST, Material.CRAFTER, Material.DAYLIGHT_DETECTOR, Material.TRIPWIRE_HOOK,
            Material.TRIPWIRE, Material.REDSTONE_BLOCK);
    /** Blocks no player may carry off: unbreakable, staff-only, portals, fire and liquids. */
    private static final Set<Material> STAFF_BLOCKS = EnumSet.of(Material.BEDROCK, Material.BARRIER, Material.LIGHT, Material.COMMAND_BLOCK,
            Material.CHAIN_COMMAND_BLOCK, Material.REPEATING_COMMAND_BLOCK, Material.STRUCTURE_BLOCK, Material.STRUCTURE_VOID, Material.JIGSAW,
            Material.END_PORTAL_FRAME, Material.END_PORTAL, Material.END_GATEWAY, Material.NETHER_PORTAL, Material.REINFORCED_DEEPSLATE,
            Material.SPAWNER, Material.TRIAL_SPAWNER, Material.VAULT, Material.FIRE, Material.SOUL_FIRE, Material.LAVA, Material.TEST_BLOCK,
            Material.TEST_INSTANCE_BLOCK);
    /** Plants that only live on soil, which a ship has none of. */
    private static final Set<Material> SOIL_PLANTS = EnumSet.of(Material.SUGAR_CANE, Material.BAMBOO, Material.BAMBOO_SAPLING, Material.CACTUS,
            Material.SWEET_BERRY_BUSH, Material.NETHER_WART, Material.SHORT_GRASS, Material.TALL_GRASS, Material.FERN, Material.LARGE_FERN,
            Material.DEAD_BUSH);
    /** The four faces beside a block on the same layer. */
    private static final BlockFace[] HORIZONTAL_SIDES = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
    /** How far up from the water beside the build its top layer is looked for. */
    private static final int MAX_DEPTH = 64;
    /** The six faces that make two blocks touch face to face. */
    private static final BlockFace[] SIDES = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};

    /**
     * Finds the build the block belongs to and checks whether the player may launch it as a ship.
     *
     * @param player The player launching the build.
     * @param start Any block of the build.
     * @return The build and every reason it cannot be launched, if any.
     */
    public static Scan scan(Player player, Block start) {
        Scan scan = new Scan();
        World world = start.getWorld();
        if (!world.getName().startsWith("world") || !AranarthUtils.isSurvivalWorld(world.getName())) {
            scan.addProblem("ship.scan_wrong_world");
            return scan;
        }
        if (player.getGameMode() != GameMode.SURVIVAL) {
            scan.addProblem("ship.scan_survival_only");
            return scan;
        }
        if (!isBuildBlock(start)) {
            scan.addProblem("ship.scan_no_build");
            return scan;
        }

        int[] caps = getCaps(player);
        if (!fill(scan, start, caps[0])) {
            scan.addProblem("ship.scan_too_many_blocks", "max", String.valueOf(caps[0]));
            return scan;
        }

        checkFloating(scan);
        checkBlocks(scan, player);
        findHelm(scan);
        if (Objects.nonNull(scan.helm)) {
            findPivot(scan);
            if (Objects.nonNull(scan.pivot)) {
                checkSize(scan, caps);
            }
        }
        findEntities(scan);
        checkBuildPermission(scan, player);
        return scan;
    }

    /**
     * Provides the size caps of the player's rank.
     *
     * @param player The player.
     * @return The most blocks, length, width and height of their ship.
     */
    public static int[] getCaps(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        int rank = Objects.isNull(aranarthPlayer) ? 0 : aranarthPlayer.getRank();
        return RANK_CAPS[Math.max(0, Math.min(RANK_CAPS.length - 1, rank))];
    }

    /**
     * Provides how fast a ship of the given size sails and how well it turns. Up to 100 blocks it sails as fast as a
     * vanilla boat; bigger ships carry more sail, up to 3 times that speed at the biggest ship any rank may build (1500 blocks),
     * but turn more slowly, down to 60% of the turning speed.
     *
     * @param blockCount How many blocks the ship is made of.
     * @return The top speed in blocks per tick, and the turn factor.
     */
    public static double[] getSizeFactors(int blockCount) {
        int maxBlocks = RANK_CAPS[RANK_CAPS.length - 1][0];
        double share = Math.max(0, Math.min(1, (blockCount - BASE_SPEED_BLOCKS) / (double) (maxBlocks - BASE_SPEED_BLOCKS)));
        return new double[]{VANILLA_BOAT_SPEED * (1 + (MAX_SPEED_MULTIPLIER - 1) * share), 1 - (1 - MIN_TURN_FACTOR) * share};
    }

    /**
     * Provides whether the block can be part of a build: anything that is not air, water or a water plant.
     *
     * @param block The block.
     * @return True if the block can be part of a build.
     */
    private static boolean isBuildBlock(Block block) {
        return !block.getType().isAir() && !isOpenWater(block.getType());
    }

    /**
     * Provides whether a ship can float on the block.
     *
     * @param type The block's type.
     * @return True if the block is water or a plant growing in it.
     */
    public static boolean isOpenWater(Material type) {
        return type == Material.WATER || type == Material.BUBBLE_COLUMN || type == Material.SEAGRASS
                || type == Material.TALL_SEAGRASS || type == Material.KELP || type == Material.KELP_PLANT;
    }

    /**
     * Collects every block touching the build, by sides and corners, so railings and lanterns join it too.
     *
     * @param scan The scan to fill.
     * @param start Any block of the build.
     * @param maxBlocks The most blocks the build may have.
     * @return False if the build has more blocks than allowed.
     */
    private static boolean fill(Scan scan, Block start, int maxBlocks) {
        Deque<Block> queue = new ArrayDeque<>();
        queue.add(start);
        scan.blocks.put(BlockPositionUtils.pack(start), start);
        while (!queue.isEmpty()) {
            Block block = queue.poll();
            for (int offsetX = -1; offsetX <= 1; offsetX++) {
                for (int offsetY = -1; offsetY <= 1; offsetY++) {
                    for (int offsetZ = -1; offsetZ <= 1; offsetZ++) {
                        if (offsetX == 0 && offsetY == 0 && offsetZ == 0) {
                            continue;
                        }
                        Block neighbour = block.getRelative(offsetX, offsetY, offsetZ);
                        long key = BlockPositionUtils.pack(neighbour);
                        if (scan.blocks.containsKey(key) || !isBuildBlock(neighbour)) {
                            continue;
                        }
                        if (scan.blocks.size() >= maxBlocks) {
                            return false;
                        }
                        scan.blocks.put(key, neighbour);
                        queue.add(neighbour);
                    }
                }
            }
        }
        return true;
    }

    /**
     * Checks that the build floats: it reaches into the water, which may be as deep as the player likes, and every
     * block in the water with nothing of the build under it has water under it. A build joined to a pier or the shore
     * takes in the land it touches, which stands on the ground and fails here. Blocks above the water may hang over
     * open air. The top layer of the water beside the build becomes the ship's water level.
     *
     * @param scan The scan.
     */
    private static void checkFloating(Scan scan) {
        Map<Integer, Integer> surfaces = new HashMap<>();
        for (Block block : scan.blocks.values()) {
            for (BlockFace face : HORIZONTAL_SIDES) {
                Block water = block.getRelative(face);
                if (scan.contains(water) || !isOpenWater(water.getType())) {
                    continue;
                }
                for (int i = 0; i < MAX_DEPTH && isOpenWater(water.getRelative(BlockFace.UP).getType()); i++) {
                    water = water.getRelative(BlockFace.UP);
                }
                surfaces.merge(water.getY(), 1, Integer::sum);
            }
        }
        // The level most of the water around the build reaches, so a waterfall or a pond beside it does not count
        int surface = Integer.MIN_VALUE;
        int mostSides = 0;
        for (Map.Entry<Integer, Integer> entry : surfaces.entrySet()) {
            if (entry.getValue() > mostSides) {
                surface = entry.getKey();
                mostSides = entry.getValue();
            }
        }
        boolean hasWaterLayer = false;
        for (Block block : scan.blocks.values()) {
            if (block.getY() == surface) {
                hasWaterLayer = true;
                break;
            }
        }
        if (!hasWaterLayer) {
            scan.addProblem("ship.scan_not_at_water");
            return;
        }
        scan.waterBlockY = surface;

        List<Block> grounded = new ArrayList<>();
        for (Block block : scan.blocks.values()) {
            Block below = block.getRelative(BlockFace.DOWN);
            if (block.getY() <= surface && !scan.contains(below) && !isOpenWater(below.getType())) {
                grounded.add(block);
            }
        }
        if (!grounded.isEmpty()) {
            scan.addProblem("ship.scan_not_floating", "count", String.valueOf(grounded.size()));
            scan.problemBlocks.addAll(grounded);
            return;
        }
        findDryBlocks(scan);
    }

    /**
     * Finds the air inside the hull below the water line, such as a hold. It is saved with the ship, so the hold is
     * dry again wherever the ship docks, and turns to water where the ship launched from.
     *
     * @param scan The scan.
     */
    private static void findDryBlocks(Scan scan) {
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (Block block : scan.blocks.values()) {
            minX = Math.min(minX, block.getX());
            maxX = Math.max(maxX, block.getX());
            minY = Math.min(minY, block.getY());
            minZ = Math.min(minZ, block.getZ());
            maxZ = Math.max(maxZ, block.getZ());
        }

        Set<Long> visited = new HashSet<>();
        for (Block block : scan.blocks.values()) {
            if (block.getY() > scan.waterBlockY) {
                continue;
            }
            for (BlockFace face : SIDES) {
                Block start = block.getRelative(face);
                if (start.getY() > scan.waterBlockY || !start.getType().isAir() || !visited.add(BlockPositionUtils.pack(start))) {
                    continue;
                }
                // Air reaching past the build is open to the outside, not a hold
                List<Block> pocket = new ArrayList<>();
                boolean isEnclosed = true;
                ArrayDeque<Block> queue = new ArrayDeque<>();
                queue.add(start);
                while (!queue.isEmpty()) {
                    Block air = queue.poll();
                    if (air.getX() < minX || air.getX() > maxX || air.getZ() < minZ || air.getZ() > maxZ || air.getY() < minY) {
                        isEnclosed = false;
                        continue;
                    }
                    pocket.add(air);
                    for (BlockFace side : SIDES) {
                        Block next = air.getRelative(side);
                        if (next.getY() <= scan.waterBlockY && next.getType().isAir() && visited.add(BlockPositionUtils.pack(next))) {
                            queue.add(next);
                        }
                    }
                }
                if (isEnclosed) {
                    scan.dryBlocks.addAll(pocket);
                }
            }
        }
    }

    /**
     * Checks every block against the blocks a ship may not carry, chest shops, and containers locked by someone who
     * has not trusted the player.
     *
     * @param scan The scan.
     * @param player The player launching the build.
     */
    private static void checkBlocks(Scan scan, Player player) {
        Map<Material, Integer> refused = new LinkedHashMap<>();
        boolean hasShop = false;
        boolean hasOthersLock = false;
        for (Block block : scan.blocks.values()) {
            Material type = block.getType();
            if (isRefused(type)) {
                refused.merge(type, 1, Integer::sum);
                scan.problemBlocks.add(block);
                continue;
            }
            if (!AranarthUtils.isContainerBlock(block)) {
                continue;
            }
            if (Objects.nonNull(ShopUtils.getShopForContainer(block))) {
                hasShop = true;
                scan.problemBlocks.add(block);
            }
            LockedContainer lock = AranarthUtils.getLockedContainerAtBlock(block);
            if (Objects.nonNull(lock) && !lock.getOwner().equals(player.getUniqueId()) && !lock.getTrusted().contains(player.getUniqueId())) {
                hasOthersLock = true;
                scan.problemBlocks.add(block);
            }
        }
        if (hasOthersLock) {
            scan.addProblem("ship.scan_locked_container");
        }
        if (!refused.isEmpty()) {
            List<String> names = new ArrayList<>();
            for (Material type : refused.keySet()) {
                if (names.size() == MAX_LISTED_TYPES) {
                    names.add("...");
                    break;
                }
                names.add(ChatUtils.getFormattedItemName(type.name()));
            }
            scan.addProblem("ship.scan_refused_blocks", "blocks", String.join(", ", names));
        }
        if (hasShop) {
            scan.addProblem("ship.scan_shop");
        }
    }

    /**
     * Provides whether a ship may never carry the block.
     *
     * @param type The block's type.
     * @return True if the block is redstone, staff-only, a portal, fire, lava or a plant that needs soil.
     */
    private static boolean isRefused(Material type) {
        return REDSTONE_BLOCKS.contains(type) || STAFF_BLOCKS.contains(type) || SOIL_PLANTS.contains(type)
                || Tag.CROPS.isTagged(type) || Tag.SAPLINGS.isTagged(type) || Tag.SMALL_FLOWERS.isTagged(type);
    }

    /**
     * Finds the helm: an upright stair on an emerald block with an open trapdoor, the wheel, in the block its rider
     * faces. The bow of the ship is the way the helmsman faces.
     *
     * @param scan The scan.
     */
    private static void findHelm(Scan scan) {
        List<Block> helms = new ArrayList<>();
        boolean hasWheellessHelm = false;
        for (Block block : scan.blocks.values()) {
            if (!(block.getBlockData() instanceof Stairs stairs) || stairs.getHalf() != Bisected.Half.BOTTOM
                    || block.getRelative(BlockFace.DOWN).getType() != Material.EMERALD_BLOCK) {
                continue;
            }
            Block wheel = block.getRelative(stairs.getFacing().getOppositeFace());
            if (wheel.getBlockData() instanceof TrapDoor trapDoor && trapDoor.isOpen()) {
                helms.add(block);
            } else {
                hasWheellessHelm = true;
                scan.problemBlocks.add(block);
            }
        }

        if (helms.size() == 1) {
            scan.helm = helms.getFirst();
            BlockFace bow = ((Stairs) scan.helm.getBlockData()).getFacing().getOppositeFace();
            scan.yaw = getYaw(bow);
            return;
        }
        if (helms.size() > 1) {
            scan.addProblem("ship.scan_many_helms");
            scan.problemBlocks.addAll(helms);
        } else if (hasWheellessHelm) {
            scan.addProblem("ship.scan_helm_no_wheel");
        } else {
            scan.addProblem("ship.scan_no_helm");
        }
    }

    /**
     * Picks the block the ship turns around: the bottom block closest to the middle of the hull.
     *
     * @param scan The scan.
     */
    private static void findPivot(Scan scan) {
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (Block block : scan.blocks.values()) {
            if (block.getY() == scan.waterBlockY) {
                minX = Math.min(minX, block.getX());
                maxX = Math.max(maxX, block.getX());
                minZ = Math.min(minZ, block.getZ());
                maxZ = Math.max(maxZ, block.getZ());
            }
        }
        double middleX = (minX + maxX) / 2.0;
        double middleZ = (minZ + maxZ) / 2.0;
        double closest = Double.MAX_VALUE;
        for (Block block : scan.blocks.values()) {
            if (block.getY() != scan.waterBlockY) {
                continue;
            }
            double distance = Math.pow(block.getX() - middleX, 2) + Math.pow(block.getZ() - middleZ, 2);
            if (distance < closest) {
                closest = distance;
                scan.pivot = block;
            }
        }
    }

    /**
     * Checks the length (bow to stern), width and height of the build against the player's rank.
     *
     * @param scan The scan.
     * @param caps The player's caps.
     */
    private static void checkSize(Scan scan, int[] caps) {
        int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Block block : scan.blocks.values()) {
            int[] cell = rotateCell(block.getX() - scan.pivot.getX(), block.getZ() - scan.pivot.getZ(), -scan.yaw);
            int[] position = {cell[0], block.getY(), cell[1]};
            for (int axis = 0; axis < 3; axis++) {
                min[axis] = Math.min(min[axis], position[axis]);
                max[axis] = Math.max(max[axis], position[axis]);
            }
        }
        int width = max[0] - min[0] + 1;
        int height = max[1] - min[1] + 1;
        int length = max[2] - min[2] + 1;
        if (length > caps[1]) {
            scan.addProblem("ship.scan_too_long", "size", String.valueOf(length), "max", String.valueOf(caps[1]));
        }
        if (width > caps[2]) {
            scan.addProblem("ship.scan_too_wide", "size", String.valueOf(width), "max", String.valueOf(caps[2]));
        }
        if (height > caps[3]) {
            scan.addProblem("ship.scan_too_tall", "size", String.valueOf(height), "max", String.valueOf(caps[3]));
        }
    }

    /**
     * Finds the entities the ship carries along: item frames, paintings and armor stands on the build. Every other
     * entity, such as dropped items, mobs and thrown tridents, stays behind.
     *
     * @param scan The scan.
     */
    private static void findEntities(Scan scan) {
        BoundingBox box = null;
        for (Block block : scan.blocks.values()) {
            BoundingBox blockBox = BoundingBox.of(block);
            box = Objects.isNull(box) ? blockBox : box.union(blockBox);
        }
        if (Objects.isNull(box)) {
            return;
        }

        World world = scan.blocks.values().iterator().next().getWorld();
        for (Entity entity : world.getNearbyEntities(box.expand(1, 1, 1, 1, 3, 1))) {
            if (!CARRIED_ENTITIES.contains(entity.getType()) || ShipUtils.isShipPart(entity)) {
                continue;
            }
            Block at = entity.getLocation().getBlock();
            boolean isAboard = entity instanceof Hanging hanging ? scan.contains(at.getRelative(hanging.getFacing().getOppositeFace()))
                    : scan.contains(at) || scan.contains(at.getRelative(BlockFace.DOWN));
            if (isAboard) {
                scan.entities.add(entity);
            }
        }
    }

    /**
     * Checks that the player may build in every chunk the build is in, the same check placing a block passes.
     *
     * @param scan The scan.
     * @param player The player.
     */
    private static void checkBuildPermission(Scan scan, Player player) {
        Map<Chunk, Block> chunks = new HashMap<>();
        for (Block block : scan.blocks.values()) {
            chunks.putIfAbsent(block.getChunk(), block);
        }
        for (Block block : chunks.values()) {
            if (!PlacedFoodUtils.canBuild(player, block)) {
                scan.addProblem("ship.scan_no_build_permission");
                scan.problemBlocks.add(block);
                return;
            }
        }
    }

    /**
     * Builds the blueprint a ship is drawn and sailed with from its blocks. The blocks are turned from the way the ship
     * faced when it was launched into the ship's own frame, where the bow points to +Z.
     *
     * @param blocks The blocks, as offsets from the pivot block in the top water layer.
     * @param launchYaw The way the bow faced when the blocks were saved, a multiple of 90.
     * @param frames The items in item frames aboard, as offsets from the pivot block.
     * @return The blueprint.
     */
    public static ShipBlueprint createBlueprint(Map<Long, BlockData> blocks, int launchYaw, List<FramePart> frames) {
        ShipBlueprint blueprint = new ShipBlueprint();
        Map<Long, BlockData> frameBlocks = new HashMap<>();
        Map<Long, int[]> positions = new HashMap<>();
        for (Map.Entry<Long, BlockData> entry : blocks.entrySet()) {
            int[] offset = BlockPositionUtils.unpackPosition(entry.getKey());
            int[] cell = rotateCell(offset[0], offset[2], -launchYaw);
            // The top water layer is the layer under the deck, Y -1 in the ship's frame
            int frameY = offset[1] - 1;
            BlockData data = entry.getValue().clone();
            data.rotate(toStructureRotation(-launchYaw));
            long key = BlockPositionUtils.pack(cell[0], frameY, cell[1]);
            frameBlocks.put(key, data);
            positions.put(key, new int[]{cell[0], frameY, cell[1]});
        }

        Vector3f fullBlock = new Vector3f(1, 1, 1);
        Set<Long> seatBlocks = new HashSet<>();
        for (Map.Entry<Long, BlockData> entry : frameBlocks.entrySet()) {
            int[] position = positions.get(entry.getKey());
            int frameX = position[0];
            int frameY = position[1];
            int frameZ = position[2];
            if (frameY == -1) {
                blueprint.addHullCell(frameX, frameZ);
            } else {
                blueprint.addBodyCell(frameX, frameY, frameZ);
            }
            // The dry air of a hold is part of the ship's shape but is not drawn
            if (entry.getValue().getMaterial().isAir()) {
                continue;
            }
            if (!isHidden(frameBlocks, frameX, frameY, frameZ)) {
                blueprint.addPart(entry.getValue(), new Vector3f(frameX - 0.5F, frameY, frameZ - 0.5F), fullBlock);
            }
            if (addSeat(blueprint, frameBlocks, entry.getValue(), frameX, frameY, frameZ)) {
                seatBlocks.add(entry.getKey());
            }
        }
        addColliders(blueprint, frameBlocks, positions, seatBlocks);

        for (FramePart frame : frames) {
            double[] center = rotatePoint(frame.x(), frame.z(), -launchYaw);
            BlockFace facing = rotateFace(frame.facing(), -launchYaw);
            blueprint.addItemPart(frame.item(), new Vector3f((float) center[0], (float) (frame.y() - 1), (float) center[1]), facing);
        }
        blueprint.setBlockCount(blocks.size());
        return blueprint;
    }

    /**
     * Provides whether a block is hidden on every side by full blocks of the ship, so it need not be drawn.
     */
    private static boolean isHidden(Map<Long, BlockData> blocks, int x, int y, int z) {
        for (BlockFace face : SIDES) {
            BlockData neighbour = blocks.get(BlockPositionUtils.pack(x + face.getModX(), y + face.getModY(), z + face.getModZ()));
            if (Objects.isNull(neighbour) || !neighbour.getMaterial().isOccluding()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Adds a seat for an upright stair on a diamond block, or the helm for one on an emerald block.
     *
     * @return True if the block is a seat.
     */
    private static boolean addSeat(ShipBlueprint blueprint, Map<Long, BlockData> blocks, BlockData data, int x, int y, int z) {
        if (!(data instanceof Stairs stairs) || stairs.getHalf() != Bisected.Half.BOTTOM) {
            return false;
        }
        BlockData below = blocks.get(BlockPositionUtils.pack(x, y - 1, z));
        if (Objects.isNull(below)) {
            return false;
        }

        Set<ShipBlueprint.Cell> cells = new HashSet<>();
        cells.add(new ShipBlueprint.Cell(x, z));
        if (below.getMaterial() == Material.EMERALD_BLOCK) {
            BlockFace riderFacing = stairs.getFacing().getOppositeFace();
            cells.add(new ShipBlueprint.Cell(x + riderFacing.getModX(), z + riderFacing.getModZ()));
            blueprint.addSeat(new Vector(x, y + 0.5, z), true, cells);
            return true;
        }
        if (below.getMaterial() == Material.DIAMOND_BLOCK) {
            blueprint.addSeat(new Vector(x, y + 0.5, z), false, cells);
            return true;
        }
        return false;
    }

    /**
     * Adds the invisible boxes that make the deck solid while the ship is still. Flat stretches of deck become one
     * cube of up to 4x4, which may reach down into the ship's own blocks or the water under it but never into a
     * cabin. Every other block with a side in the open gets its own box, and blocks hidden inside the ship get none.
     */
    private static void addColliders(ShipBlueprint blueprint, Map<Long, BlockData> blocks, Map<Long, int[]> positions, Set<Long> seatBlocks) {
        Set<Long> assigned = new HashSet<>();
        List<int[]> tops = new ArrayList<>();
        List<int[]> others = new ArrayList<>();
        for (Map.Entry<Long, int[]> entry : positions.entrySet()) {
            int[] position = entry.getValue();
            if (!isSolid(blocks, position[0], position[1], position[2]) || !isExposed(blocks, position)) {
                continue;
            }
            if (isSolid(blocks, position[0], position[1] + 1, position[2])) {
                others.add(position);
            } else {
                tops.add(position);
            }
        }
        tops.sort(Comparator.<int[]>comparingInt(position -> -position[1]).thenComparingInt(position -> position[0])
                .thenComparingInt(position -> position[2]));

        List<double[]> merged = new ArrayList<>();
        List<int[]> singleTops = new ArrayList<>();
        for (int[] top : tops) {
            long key = BlockPositionUtils.pack(top[0], top[1], top[2]);
            if (assigned.contains(key)) {
                continue;
            }
            int size = getCubeSize(blocks, top, assigned, seatBlocks);
            if (size == 1) {
                singleTops.add(top);
                assigned.add(key);
                continue;
            }
            for (int offsetX = 0; offsetX < size; offsetX++) {
                for (int offsetZ = 0; offsetZ < size; offsetZ++) {
                    for (int depth = 0; depth < size; depth++) {
                        assigned.add(BlockPositionUtils.pack(top[0] + offsetX, top[1] - depth, top[2] + offsetZ));
                    }
                }
            }
            merged.add(new double[]{top[0] + (size - 1) / 2.0, top[1] - size + 1, top[2] + (size - 1) / 2.0, size});
        }

        for (double[] cube : merged) {
            blueprint.addCollider(cube[0], cube[1], cube[2], (int) cube[3]);
        }
        for (int[] top : singleTops) {
            blueprint.addCollider(top[0], top[1], top[2]);
        }
        // Walls and railings, unless the ship is so big that only what players stand on is kept
        if (blueprint.getColliders().size() + others.size() > MAX_COLLIDERS) {
            return;
        }
        for (int[] other : others) {
            if (!assigned.contains(BlockPositionUtils.pack(other[0], other[1], other[2]))) {
                blueprint.addCollider(other[0], other[1], other[2]);
            }
        }
    }

    /**
     * Provides the biggest cube a stretch of deck starting at the block can be merged into: every top block of the
     * cube's square must be a free top block, and the rest of the cube may only reach into solid blocks of the ship or
     * the water under it.
     */
    private static int getCubeSize(Map<Long, BlockData> blocks, int[] top, Set<Long> assigned, Set<Long> seatBlocks) {
        for (int size = MAX_COLLIDER_SIZE; size > 1; size--) {
            if (canMerge(blocks, top, size, assigned, seatBlocks)) {
                return size;
            }
        }
        return 1;
    }

    private static boolean canMerge(Map<Long, BlockData> blocks, int[] top, int size, Set<Long> assigned, Set<Long> seatBlocks) {
        for (int offsetX = 0; offsetX < size; offsetX++) {
            for (int offsetZ = 0; offsetZ < size; offsetZ++) {
                int x = top[0] + offsetX;
                int z = top[2] + offsetZ;
                long key = BlockPositionUtils.pack(x, top[1], z);
                if (!isSolid(blocks, x, top[1], z) || isSolid(blocks, x, top[1] + 1, z) || assigned.contains(key) || seatBlocks.contains(key)) {
                    return false;
                }
                for (int depth = 1; depth < size; depth++) {
                    int y = top[1] - depth;
                    // Below the water line, cells that are not part of the ship are the water around it
                    boolean isWaterAround = y < -1 && !blocks.containsKey(BlockPositionUtils.pack(x, y, z));
                    if (!isWaterAround && !isSolid(blocks, x, y, z)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean isSolid(Map<Long, BlockData> blocks, int x, int y, int z) {
        BlockData data = blocks.get(BlockPositionUtils.pack(x, y, z));
        return Objects.nonNull(data) && data.getMaterial().isSolid();
    }

    private static boolean isExposed(Map<Long, BlockData> blocks, int[] position) {
        for (BlockFace face : SIDES) {
            if (!isSolid(blocks, position[0] + face.getModX(), position[1] + face.getModY(), position[2] + face.getModZ())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Provides the yaw a horizontal block face points to, matching the way a ship's yaw turns.
     *
     * @param face The block face.
     * @return The yaw, a multiple of 90.
     */
    public static int getYaw(BlockFace face) {
        return switch (face) {
            case WEST -> 90;
            case NORTH -> 180;
            case EAST -> 270;
            default -> 0;
        };
    }

    /**
     * Snaps a yaw to the nearest multiple of 90 between 0 and 270.
     *
     * @param yaw The yaw.
     * @return The snapped yaw.
     */
    public static int snapYaw(double yaw) {
        return normalize((int) Math.round(yaw / 90.0) * 90);
    }

    private static int normalize(int yaw) {
        return ((yaw % 360) + 360) % 360;
    }

    /**
     * Turns a column offset around the vertical axis by a multiple of 90 degrees, the same way a ship's yaw turns it.
     *
     * @param x The X offset.
     * @param z The Z offset.
     * @param yaw The degrees to turn, a multiple of 90.
     * @return The turned X and Z offsets.
     */
    public static int[] rotateCell(int x, int z, int yaw) {
        return switch (normalize(yaw)) {
            case 90 -> new int[]{-z, x};
            case 180 -> new int[]{-x, -z};
            case 270 -> new int[]{z, -x};
            default -> new int[]{x, z};
        };
    }

    /**
     * Turns a point around the center of the pivot block by a multiple of 90 degrees.
     *
     * @param x The X offset from the pivot block's corner.
     * @param z The Z offset from the pivot block's corner.
     * @param yaw The degrees to turn, a multiple of 90.
     * @return The turned X and Z offsets from the pivot block's center.
     */
    public static double[] rotatePoint(double x, double z, int yaw) {
        double fromCenterX = x - 0.5;
        double fromCenterZ = z - 0.5;
        return switch (normalize(yaw)) {
            case 90 -> new double[]{-fromCenterZ, fromCenterX};
            case 180 -> new double[]{-fromCenterX, -fromCenterZ};
            case 270 -> new double[]{fromCenterZ, -fromCenterX};
            default -> new double[]{fromCenterX, fromCenterZ};
        };
    }

    /**
     * Turns a horizontal block face by a multiple of 90 degrees; up and down stay as they are.
     *
     * @param face The block face.
     * @param yaw The degrees to turn, a multiple of 90.
     * @return The turned block face.
     */
    public static BlockFace rotateFace(BlockFace face, int yaw) {
        if (face == BlockFace.UP || face == BlockFace.DOWN) {
            return face;
        }
        BlockFace[] clockwise = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
        int index = 0;
        for (int i = 0; i < clockwise.length; i++) {
            if (clockwise[i] == face) {
                index = i;
            }
        }
        return clockwise[(index + normalize(yaw) / 90) % 4];
    }

    /**
     * Provides the structure rotation that turns blocks by a multiple of 90 degrees the same way a ship's yaw does.
     *
     * @param yaw The degrees to turn, a multiple of 90.
     * @return The structure rotation.
     */
    public static StructureRotation toStructureRotation(int yaw) {
        return switch (normalize(yaw)) {
            case 90 -> StructureRotation.CLOCKWISE_90;
            case 180 -> StructureRotation.CLOCKWISE_180;
            case 270 -> StructureRotation.COUNTERCLOCKWISE_90;
            default -> StructureRotation.NONE;
        };
    }

    /**
     * Represents the result of checking a build: its blocks and helm, and every reason it cannot be launched.
     */
    public static class Scan {

        private final Map<Long, Block> blocks = new LinkedHashMap<>();
        private final List<String[]> problems = new ArrayList<>();
        private final Set<Block> problemBlocks = new LinkedHashSet<>();
        private final List<Entity> entities = new ArrayList<>();
        /** The air inside the hull below the water line, saved with the ship to keep its hold dry. */
        private final List<Block> dryBlocks = new ArrayList<>();
        private Block helm;
        private Block pivot;
        private int waterBlockY;
        private int yaw;

        private void addProblem(String key, String... replacements) {
            String[] problem = new String[replacements.length + 1];
            problem[0] = key;
            System.arraycopy(replacements, 0, problem, 1, replacements.length);
            problems.add(problem);
        }

        /**
         * Provides whether the block is part of the build.
         *
         * @param block The block.
         * @return True if the block is part of the build.
         */
        public boolean contains(Block block) {
            return blocks.containsKey(BlockPositionUtils.pack(block));
        }

        /**
         * Provides whether the build can be launched.
         *
         * @return True if nothing is wrong with it.
         */
        public boolean isValid() {
            return problems.isEmpty();
        }

        public Map<Long, Block> getBlocks() {
            return blocks;
        }

        public List<Block> getDryBlocks() {
            return dryBlocks;
        }

        public List<String[]> getProblems() {
            return problems;
        }

        public Set<Block> getProblemBlocks() {
            return problemBlocks;
        }

        public List<Entity> getEntities() {
            return entities;
        }

        public Block getHelm() {
            return helm;
        }

        public Block getPivot() {
            return pivot;
        }

        public int getWaterBlockY() {
            return waterBlockY;
        }

        public int getYaw() {
            return yaw;
        }
    }

    /**
     * Represents the item in an item frame aboard a ship, drawn while it sails.
     *
     * @param item The item in the frame.
     * @param x The X offset of the item from the pivot block's corner.
     * @param y The Y offset of the item from the top water layer.
     * @param z The Z offset of the item from the pivot block's corner.
     * @param facing The way the frame faces.
     */
    public record FramePart(ItemStack item, double x, double y, double z, BlockFace facing) {
    }
}
