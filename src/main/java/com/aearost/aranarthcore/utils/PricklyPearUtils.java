package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.crops.CropHeads;
import com.aearost.aranarthcore.crops.Crops;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceHeads;
import com.aearost.aranarthcore.items.produce.ProduceType;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Grows, picks and drops the Prickly Pears that grow on the sides of wild and planted cactus towers.
 *
 * <p>Whether a tower bears fruit comes from a fixed hash of its column, so nothing is saved for it. The pears themselves
 * are the item displays on its blocks, and only the bearing towers of loaded chunks are kept in memory.
 */
public class PricklyPearUtils {

    /** Marks a Prickly Pear display, holding the x,y,z of the cactus block it grows on. */
    public static final NamespacedKey PEAR_KEY = new NamespacedKey("aranarthcore", "prickly_pear");
    /** The share of cactus towers that bear Prickly Pears. */
    private static final double BEARING_CHANCE = 0.3;
    private static final long BEARING_SALT = 0x0CAC7051L;
    private static final int MAX_PER_BLOCK = 3;
    private static final int MAX_THREE_TALL = 5;
    private static final int MAX_TALLER = 7;
    /** How many real minutes a bearing tower takes to grow each pear in a month of normal cactus growth. */
    private static final double MINUTES_PER_PEAR = 6;
    /** How often bearing towers are checked to grow: every minute. */
    public static final long GROW_TICKS = 1200L;
    /** The tallest tower that is looked at, well above anything that grows naturally. */
    private static final int MAX_TOWER = 32;
    private static final float PEAR_SCALE = 0.5F;
    /** How far each pear is tipped from upright toward the way its side faces, so its crowned top points out and a little up. */
    private static final float PEAR_TILT = (float) Math.toRadians(70);
    /** How far below the display's origin a head's centre sits at full size, as a head item renders with its base on it. */
    private static final float HEAD_CENTRE_DROP = 0.25F;
    /** How far a pear's centre sits from the centre of its block, so it pokes out of the cactus side. */
    private static final double PEAR_OUT = 0.54;
    /** Two spots on each side of a block, as offsets along the side and up from the bottom of the block. */
    private static final double[][] SIDE_SPOTS = {{-0.2, 0.32}, {0.2, 0.7}};
    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};

    /** The bottom block of every bearing tower in a loaded chunk, by world and then chunk. */
    private static final Map<UUID, Map<Long, Set<Long>>> towers = new HashMap<>();

    /**
     * Determines if the cactus tower standing in the column bears Prickly Pears. The same column always gives the same
     * answer for a world, so it never has to be saved.
     *
     * @param world The world.
     * @param x The x of the column.
     * @param z The z of the column.
     * @return True if the tower bears Prickly Pears.
     */
    public static boolean canBear(World world, int x, int z) {
        return BlockPositionUtils.seededRandom(world, x, z, BEARING_SALT).nextDouble() < BEARING_CHANCE;
    }

    /**
     * Looks for the bearing cactus towers of every chunk that is already loaded.
     */
    public static void trackLoadedChunks() {
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                track(chunk);
            }
        }
    }

    /**
     * Looks for the bearing cactus towers of a chunk that was loaded in a survival world. Only chunks that hold cactus
     * are read, and they are read off the main thread.
     *
     * @param chunk The chunk.
     */
    public static void track(Chunk chunk) {
        World world = chunk.getWorld();
        if (!AranarthUtils.isSurvivalWorld(world.getName()) || !containsCactus(chunk)) {
            return;
        }

        ChunkSnapshot snapshot = chunk.getChunkSnapshot(false, false, false);
        int minY = world.getMinHeight();
        int maxY = world.getMaxHeight();
        AranarthCore plugin = AranarthCore.getInstance();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<Long> found = findBearingTowers(world, snapshot, minY, maxY);
            if (found.isEmpty()) {
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (world.isChunkLoaded(snapshot.getX(), snapshot.getZ())) {
                    chunkTowers(world, snapshot.getX(), snapshot.getZ()).addAll(found);
                }
            });
        });
    }

    /**
     * Determines if any block of the chunk is a cactus, of any age, without reading its blocks one by one.
     */
    private static boolean containsCactus(Chunk chunk) {
        for (int age = 0; age <= 15; age++) {
            Ageable cactus = (Ageable) Material.CACTUS.createBlockData();
            cactus.setAge(age);
            if (chunk.contains(cactus)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Finds the bottom block of every cactus tower in the chunk that bears Prickly Pears.
     */
    private static List<Long> findBearingTowers(World world, ChunkSnapshot snapshot, int minY, int maxY) {
        List<Long> found = new ArrayList<>();
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int x = (snapshot.getX() << 4) + localX;
                int z = (snapshot.getZ() << 4) + localZ;
                if (!canBear(world, x, z)) {
                    continue;
                }

                boolean below = false;
                for (int y = minY; y < maxY; y++) {
                    boolean cactus = snapshot.getBlockType(localX, y, localZ) == Material.CACTUS;
                    if (cactus && !below) {
                        found.add(BlockPositionUtils.pack(x, y, z));
                    }
                    below = cactus;
                }
            }
        }
        return found;
    }

    /**
     * Forgets the bearing towers of a chunk that is no longer loaded. Its pears stay on as saved item displays.
     *
     * @param chunk The chunk.
     */
    public static void untrack(Chunk chunk) {
        Map<Long, Set<Long>> worldTowers = towers.get(chunk.getWorld().getUID());
        if (Objects.nonNull(worldTowers)) {
            worldTowers.remove(chunk.getChunkKey());
        }
    }

    /**
     * Starts keeping track of the tower a cactus was placed on, if it bears Prickly Pears.
     *
     * @param cactus The cactus block that was placed.
     */
    public static void trackPlaced(Block cactus) {
        World world = cactus.getWorld();
        if (!AranarthUtils.isSurvivalWorld(world.getName()) || !canBear(world, cactus.getX(), cactus.getZ())) {
            return;
        }

        Block bottom = getBottom(cactus);
        chunkTowers(world, bottom.getX() >> 4, bottom.getZ() >> 4).add(BlockPositionUtils.pack(bottom));
    }

    /**
     * Grows Prickly Pears on the bearing towers of loaded chunks, each tower having a chance to grow one that follows the
     * seasons of cactus. Pears left on blocks that are no longer part of the tower fall off.
     */
    public static void growAll() {
        double speed = CropUtils.getCropGrowthSpeed(AranarthUtils.getMonth(), Material.CACTUS);
        double chance = speed / MINUTES_PER_PEAR;
        for (Map.Entry<UUID, Map<Long, Set<Long>>> worldEntry : towers.entrySet()) {
            World world = Bukkit.getWorld(worldEntry.getKey());
            if (Objects.isNull(world)) {
                continue;
            }

            for (Set<Long> chunkTowers : worldEntry.getValue().values()) {
                chunkTowers.removeIf(key -> !tickTower(world, key, chance));
            }
        }
    }

    /**
     * Grows a pear on a tower by chance and drops the pears that are no longer on it.
     *
     * @return True if the tower still stands and should be kept track of.
     */
    private static boolean tickTower(World world, long key, double chance) {
        Block bottom = BlockPositionUtils.unpack(world, key);
        // The cactus stalk of a dragonfruit plant grows dragonfruit instead
        if (Crops.isCropBlock(bottom)) {
            return false;
        }

        boolean standing = bottom.getType() == Material.CACTUS && bottom.getRelative(BlockFace.DOWN).getType() != Material.CACTUS;
        int height = standing ? getHeight(bottom) : 0;
        Map<Block, List<ItemDisplay>> pears = findTowerPears(bottom);
        ItemStack item = getPearItem();
        Transformation transformation = getPearTransformation();
        int total = 0;
        for (Map.Entry<Block, List<ItemDisplay>> entry : pears.entrySet()) {
            int level = entry.getKey().getY() - bottom.getY();
            if (level < 1 || level >= height) {
                for (ItemDisplay pear : entry.getValue()) {
                    dropPear(pear);
                }
                continue;
            }
            for (ItemDisplay pear : entry.getValue()) {
                refresh(pear, item, transformation);
            }
            total += entry.getValue().size();
        }
        if (!standing) {
            return false;
        }

        if (total >= getMaxPears(height) || ThreadLocalRandom.current().nextDouble() >= chance) {
            return true;
        }
        List<Block> open = new ArrayList<>();
        for (int level = 1; level < height; level++) {
            Block block = bottom.getRelative(0, level, 0);
            if (pears.getOrDefault(block, List.of()).size() < MAX_PER_BLOCK) {
                open.add(block);
            }
        }
        if (!open.isEmpty()) {
            Block block = open.get(ThreadLocalRandom.current().nextInt(open.size()));
            growPear(block, pears.getOrDefault(block, List.of()));
        }
        return true;
    }

    /**
     * Provides how many pears a tower can hold in all: none on a single cactus, 3 on a tower of 2, 5 on a tower of 3 and 7
     * on anything taller.
     */
    private static int getMaxPears(int height) {
        if (height < 2) {
            return 0;
        }
        if (height == 2) {
            return MAX_PER_BLOCK;
        }
        return height == 3 ? MAX_THREE_TALL : MAX_TALLER;
    }

    /**
     * Grows a pear on a free spot of the cactus block.
     */
    private static void growPear(Block block, List<ItemDisplay> existing) {
        List<Vector> free = new ArrayList<>();
        for (BlockFace side : SIDES) {
            for (double[] spot : SIDE_SPOTS) {
                Vector at = getSpot(block, side, spot);
                boolean taken = false;
                for (ItemDisplay pear : existing) {
                    if (pear.getLocation().toVector().distanceSquared(at) < 0.01) {
                        taken = true;
                        break;
                    }
                }
                if (!taken) {
                    free.add(at);
                }
            }
        }
        if (free.isEmpty()) {
            return;
        }

        Vector at = free.get(ThreadLocalRandom.current().nextInt(free.size()));
        Location location = at.toLocation(block.getWorld());
        // Each pear faces away from the side it grows on, turned a little so they do not all line up
        Vector out = at.clone().subtract(block.getLocation().toVector().add(new Vector(0.5, at.getY() - block.getY(), 0.5)));
        location.setDirection(out);
        location.setYaw(location.getYaw() + ThreadLocalRandom.current().nextInt(-20, 21));
        location.setPitch(0);
        ItemDisplay spawned = block.getWorld().spawn(location, ItemDisplay.class, display -> {
            display.setItemStack(getPearItem());
            display.setTransformation(getPearTransformation());
            display.setBillboard(Display.Billboard.FIXED);
            display.setPersistent(true);
            display.getPersistentDataContainer().set(PEAR_KEY, PersistentDataType.STRING, BlockPositionUtils.toTag(block));
        });
        DisplayCapUtils.track(spawned);
    }

    /**
     * Provides the size and tilt every pear is shown with.
     */
    private static Transformation getPearTransformation() {
        // Turning back about its own x axis tips the head's top away from the cactus, as heads render facing the other way
        Quaternionf tilt = new Quaternionf(new AxisAngle4f(-PEAR_TILT, 1, 0, 0));
        // Moves the tipped head back so it turns about its own centre, keeping it against the cactus at any tilt
        Vector3f centre = tilt.transform(new Vector3f(0, -HEAD_CENTRE_DROP * PEAR_SCALE, 0)).negate();
        return new Transformation(centre, tilt, new Vector3f(PEAR_SCALE, PEAR_SCALE, PEAR_SCALE), new Quaternionf());
    }

    /**
     * Brings a pear grown before its look last changed up to date, so older pears take on the current item, size and
     * tilt without having to regrow.
     */
    private static void refresh(ItemDisplay pear, ItemStack item, Transformation transformation) {
        if (!pear.getItemStack().isSimilar(item)) {
            pear.setItemStack(item);
        }
        Transformation current = pear.getTransformation();
        if (!current.getScale().equals(transformation.getScale(), 1.0E-3F)
                || !current.getLeftRotation().equals(transformation.getLeftRotation(), 1.0E-3F)
                || !current.getTranslation().equals(transformation.getTranslation(), 1.0E-3F)) {
            pear.setTransformation(transformation);
        }
    }

    /**
     * Provides where a spot on a side of the block is, in world coordinates.
     */
    private static Vector getSpot(Block block, BlockFace side, double[] spot) {
        // The direction along the side, turned a quarter from the way the side faces
        double alongX = -side.getModZ();
        double alongZ = side.getModX();
        return new Vector(block.getX() + 0.5 + side.getModX() * PEAR_OUT + alongX * spot[0], block.getY() + spot[1],
                block.getZ() + 0.5 + side.getModZ() * PEAR_OUT + alongZ * spot[0]);
    }

    /**
     * Provides the item a growing pear shows: its head, or the Prickly Pear item until it has a head texture.
     */
    private static ItemStack getPearItem() {
        String texture = ProduceHeads.get(ProduceType.PRICKLY_PEAR.getId());
        return Objects.isNull(texture) ? new Produce(ProduceType.PRICKLY_PEAR).getItem() : CropHeads.item(texture);
    }

    /**
     * Picks the pear on the cactus block that the player is looking at most directly. The tower grows it back over time.
     *
     * @param cactus The cactus block that was right-clicked.
     * @param player The player picking it.
     * @return True if a pear was picked.
     */
    public static boolean pick(Block cactus, Player player) {
        List<ItemDisplay> pears = findPears(cactus);
        if (pears.isEmpty()) {
            return false;
        }

        ItemDisplay picked = null;
        double best = Double.MAX_VALUE;
        Vector eye = player.getEyeLocation().toVector();
        Vector look = player.getEyeLocation().getDirection();
        for (ItemDisplay pear : pears) {
            double distance = pear.getLocation().toVector().subtract(eye).crossProduct(look).length();
            if (distance < best) {
                best = distance;
                picked = pear;
            }
        }
        Location location = picked.getLocation();
        picked.remove();
        DisplayCapUtils.queueRefresh(cactus.getChunk());
        FruitUtils.playPickSound(cactus);
        // Players in Creative mode get nothing, as items dropped there could be picked up again in Survival
        if (player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }

        int amount = Math.min(CropUtils.getMaxHarvest(1, Material.CACTUS), FruitUtils.scaleYield(1, player, Material.CACTUS));
        CropUtils.dropProduce(location, ProduceType.PRICKLY_PEAR, amount);
        FruitUtils.reward(player, 10, 0.20, "PRODUCE_PRICKLY_PEAR");
        return true;
    }

    /**
     * Determines if the cactus block has any Prickly Pears on it.
     *
     * @param cactus The cactus block.
     * @return True if it has a pear on it.
     */
    public static boolean hasPears(Block cactus) {
        return !findPears(cactus).isEmpty();
    }

    /**
     * Drops every pear on a cactus block that is being broken, one each, or removes them without drops for a player in
     * Creative mode.
     *
     * @param cactus The cactus block.
     * @param player The player breaking it, or null if it broke on its own.
     */
    public static void dropAll(Block cactus, Player player) {
        boolean creative = Objects.nonNull(player) && player.getGameMode() == GameMode.CREATIVE;
        for (ItemDisplay pear : findPears(cactus)) {
            if (creative) {
                pear.remove();
            } else {
                dropPear(pear);
            }
        }
        DisplayCapUtils.queueRefresh(cactus.getChunk());
    }

    private static void dropPear(ItemDisplay pear) {
        Location location = pear.getLocation();
        pear.remove();
        CropUtils.dropProduce(location, ProduceType.PRICKLY_PEAR, 1);
    }

    /**
     * Finds the pears growing on a cactus block.
     */
    private static List<ItemDisplay> findPears(Block cactus) {
        String tag = BlockPositionUtils.toTag(cactus);
        List<ItemDisplay> pears = new ArrayList<>();
        for (Entity entity : cactus.getWorld().getNearbyEntities(cactus.getLocation().add(0.5, 0.5, 0.5), 1, 1, 1,
                entity -> entity instanceof ItemDisplay && tag.equals(entity.getPersistentDataContainer().get(PEAR_KEY, PersistentDataType.STRING)))) {
            pears.add((ItemDisplay) entity);
        }
        return pears;
    }

    /**
     * Finds every pear in a tower's column, by the cactus block each one belongs to.
     */
    private static Map<Block, List<ItemDisplay>> findTowerPears(Block bottom) {
        BoundingBox box = new BoundingBox(bottom.getX() - 0.5, bottom.getY(), bottom.getZ() - 0.5, bottom.getX() + 1.5,
                bottom.getY() + MAX_TOWER, bottom.getZ() + 1.5);
        Map<Block, List<ItemDisplay>> pears = new HashMap<>();
        for (Entity entity : bottom.getWorld().getNearbyEntities(box, entity -> entity instanceof ItemDisplay)) {
            Block block = BlockPositionUtils.fromTag(bottom.getWorld(), entity.getPersistentDataContainer().get(PEAR_KEY, PersistentDataType.STRING));
            if (Objects.nonNull(block) && block.getX() == bottom.getX() && block.getZ() == bottom.getZ()) {
                pears.computeIfAbsent(block, ignored -> new ArrayList<>()).add((ItemDisplay) entity);
            }
        }
        return pears;
    }

    private static Block getBottom(Block cactus) {
        Block bottom = cactus;
        for (int i = 0; i < MAX_TOWER && bottom.getRelative(BlockFace.DOWN).getType() == Material.CACTUS; i++) {
            bottom = bottom.getRelative(BlockFace.DOWN);
        }
        return bottom;
    }

    private static int getHeight(Block bottom) {
        int height = 1;
        while (height < MAX_TOWER && bottom.getRelative(0, height, 0).getType() == Material.CACTUS) {
            height++;
        }
        return height;
    }

    private static Set<Long> chunkTowers(World world, int chunkX, int chunkZ) {
        return towers.computeIfAbsent(world.getUID(), ignored -> new HashMap<>())
                .computeIfAbsent(Chunk.getChunkKey(chunkX, chunkZ), ignored -> new HashSet<>());
    }
}
