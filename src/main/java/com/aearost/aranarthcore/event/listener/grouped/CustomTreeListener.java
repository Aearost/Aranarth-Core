package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.items.produce.FruitSapling;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.trees.CustomTrees;
import com.aearost.aranarthcore.trees.TreeBuilder;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.CustomTreeUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.ShopIslandUtils;
import com.gmail.nossr50.mcMMO;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.TreeType;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Hangable;
import org.bukkit.block.data.type.Sapling;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Grows saplings into their custom tree, unless the player who planted them, or who bone mealed them, has big trees disabled.
 * Bone meal and planted saplings grow through this plugin rather than vanilla, as vanilla only grows a sapling when its own
 * tree would fit, which would stop custom trees from growing next to other trees.
 */
public class CustomTreeListener implements Listener {

    private final Map<StructureGrowEvent, TreeBuilder> customTrees = new IdentityHashMap<>();
    private static boolean growingNow = false;
    private static final long TIMED_GROWTH_TICKS = 600L;
    private static final double TIMED_GROWTH_CHANCE = 0.03;
    private final Random random = new Random();

    public CustomTreeListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                CustomTreeUtils.trackTimedSaplings(chunk);
            }
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::growTimedSaplings, TIMED_GROWTH_TICKS, TIMED_GROWTH_TICKS);
    }

    /**
     * Grows the sapling straight away through the usual growth event, so that protections and quests still apply.
     *
     * @param block The sapling.
     * @param player The player who caused it to grow, or null if it grew on its own.
     */
    public static void growNow(Block block, Player player) {
        TreeType species = switch (block.getType()) {
            case PALE_OAK_SAPLING -> TreeType.PALE_OAK;
            case DARK_OAK_SAPLING -> TreeType.DARK_OAK;
            case BIRCH_SAPLING -> TreeType.BIRCH;
            case POPLAR_SAPLING -> TreeType.POPLAR;
            case SPRUCE_SAPLING -> TreeType.REDWOOD;
            case JUNGLE_SAPLING -> TreeType.SMALL_JUNGLE;
            case ACACIA_SAPLING -> TreeType.ACACIA;
            case CHERRY_SAPLING -> TreeType.CHERRY;
            case MANGROVE_PROPAGULE -> TreeType.MANGROVE;
            case AZALEA, FLOWERING_AZALEA -> TreeType.AZALEA;
            case BROWN_MUSHROOM -> TreeType.BROWN_MUSHROOM;
            case RED_MUSHROOM -> TreeType.RED_MUSHROOM;
            case CRIMSON_FUNGUS -> TreeType.CRIMSON_FUNGUS;
            case WARPED_FUNGUS -> TreeType.WARPED_FUNGUS;
            default -> TreeType.TREE;
        };
        growingNow = true;
        try {
            Bukkit.getPluginManager().callEvent(new StructureGrowEvent(block.getLocation(), species, Objects.nonNull(player), player,
                    new ArrayList<>()));
        } finally {
            growingNow = false;
        }
    }

    /**
     * Gives every planted sapling a chance to grow into its custom tree. Vanilla only grows a sapling when its own tree
     * would fit, so the custom tree would otherwise never grow where the vanilla one does not.
     */
    private void growTimedSaplings() {
        for (Location loc : new ArrayList<>(CustomTreeUtils.getTimedSaplings())) {
            World world = loc.getWorld();
            if (Objects.isNull(world) || !world.isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
                continue;
            }
            Block block = loc.getBlock();
            if (!CustomTreeUtils.growsOnTimer(block.getType()) || Objects.isNull(CustomTreeUtils.getPlanter(block))) {
                CustomTreeUtils.getTimedSaplings().remove(loc);
                continue;
            }
            Integer tickSpeed = world.getGameRuleValue(GameRules.RANDOM_TICK_SPEED);
            if (Objects.isNull(tickSpeed) || tickSpeed <= 0 || block.getLightLevel() < 9
                    || random.nextDouble() >= TIMED_GROWTH_CHANCE * tickSpeed / 3.0) {
                continue;
            }
            // Hanging propagules only age, and saplings that grow a vanilla tree are left to vanilla
            if ((block.getBlockData() instanceof Hangable hangable && hangable.isHanging()) || !growsCustomTree(block, null)) {
                continue;
            }
            growNow(block, null);
        }
    }

    /**
     * Lets bone meal grow a sapling into its custom tree, even where its vanilla tree would not fit.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBoneMealSapling(PlayerInteractEvent e) {
        ItemStack item = e.getItem();
        Block block = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || Objects.isNull(block) || Objects.isNull(item) || item.getType() != Material.BONE_MEAL
                || Objects.isNull(e.getHand()) || !CustomTreeUtils.growsFromBoneMeal(block.getType())
                || (block.getBlockData() instanceof Hangable hangable && hangable.isHanging())) {
            return;
        }
        Player player = e.getPlayer();
        // A fruit sapling of a rare tree only grows where the rare tree can, and never into a vanilla tree
        CustomTrees.Variant fruit = CustomTreeUtils.getFruit(block);
        if (Objects.nonNull(fruit) && !CustomTreeUtils.canFruitGrow(fruit, block)) {
            e.setCancelled(true);
            sendCannotGrow(player, fruit);
            return;
        }
        // Saplings that grow a vanilla tree are left to vanilla bone meal
        if (!growsCustomTree(block, player)) {
            return;
        }
        e.setCancelled(true);
        if (player.getGameMode() != GameMode.CREATIVE) {
            item.setAmount(item.getAmount() - 1);
        }
        player.swingHand(e.getHand());
        Location centre = block.getLocation().add(0.5, 0.5, 0.5);
        block.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, centre, 15, 0.3, 0.3, 0.3);
        block.getWorld().playSound(centre, Sound.ITEM_BONE_MEAL_USE, 1F, 1F);
        if (random.nextDouble() >= 0.45) {
            return;
        }
        if (block.getBlockData() instanceof Sapling sapling && sapling.getStage() < sapling.getMaximumStage()) {
            sapling.setStage(sapling.getStage() + 1);
            block.setBlockData(sapling, false);
            return;
        }
        growNow(block, player);
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        CustomTreeUtils.trackTimedSaplings(e.getChunk());
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent e) {
        CustomTreeUtils.untrackTimedSaplings(e.getChunk());
    }

    /**
     * Replaces the vanilla tree with the custom tree.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onStructureGrow(StructureGrowEvent e) {
        Block origin = e.getLocation().getBlock();
        Material type = origin.getType();
        if (!CustomTreeUtils.isGrowable(type)) {
            return;
        }

        Square square = findSquare(origin, e.getPlayer());
        Set<Block> saplings = square.saplings();
        // Saplings that vanilla consumed as part of this growth are removed too
        for (BlockState state : e.getBlocks()) {
            Block block = state.getBlock();
            if (block.getType() == type) {
                saplings.add(block);
            }
        }
        // A fruit sapling always grows its fruit tree, whatever the planter's /trees choices, and otherwise waits
        CustomTrees.Variant fruit = CustomTreeUtils.getFruit(origin);
        if (Objects.nonNull(fruit) && !CustomTreeUtils.canFruitGrow(fruit, origin)) {
            e.setCancelled(true);
            return;
        }
        if (Objects.isNull(fruit) && !growsCustomTree(origin, square, e.getPlayer())) {
            return;
        }
        // Planted saplings grow on the timer instead, so that they grow at the same pace wherever the vanilla tree fits
        if (!growingNow && Objects.isNull(e.getPlayer()) && !e.isFromBonemeal() && CustomTreeUtils.growsOnTimer(type)
                && Objects.nonNull(getChooser(origin, saplings, null))) {
            e.setCancelled(true);
            return;
        }

        UUID chooser = getChooser(origin, saplings, e.getPlayer());
        Block base = square.corner();
        // Fruit trees grow with their fruit already on them
        TreeBuilder tree = Objects.nonNull(fruit)
                ? CustomTrees.design(fruit, base.getWorld(), new Random(), base.getX(), base.getY(), base.getZ(), -1, true)
                : CustomTrees.design(type, square.size(), base.getWorld(), new Random(), base.getX(), base.getY(),
                base.getZ(), variant -> CustomTreeUtils.isTreeEnabled(chooser, variant));
        if (Objects.isNull(tree)) {
            if (Objects.nonNull(fruit)) {
                e.setCancelled(true);
            }
            return;
        }
        List<BlockState> states = tree.resolve(origin.getLocation(), saplings);
        // It would grow into something a player built, into the land of another Dominion, or onto another shop island, so
        // the sapling waits instead of falling back to a vanilla tree
        if (Objects.isNull(states) || entersOtherDominion(origin, states) || entersOtherIsland(origin, states)) {
            e.setCancelled(true);
            return;
        }
        for (Block sapling : saplings) {
            CustomTreeUtils.clearPlanter(sapling);
        }
        e.getBlocks().clear();
        e.getBlocks().addAll(states);
        customTrees.put(e, tree);
    }

    /**
     * The saplings a tree grows from.
     *
     * @param corner The north-west sapling, or the sapling itself if it is not part of a square.
     * @param size The width of the square, or 1 if it is not part of a square.
     * @param saplings Every sapling of the square.
     */
    private record Square(Block corner, int size, Set<Block> saplings) {

    }

    /**
     * Provides the largest square the sapling is part of, which decides which trees it can grow into. A square only grown
     * by rare trees counts only where one of their conditions is met and the chooser left that tree on, otherwise a smaller
     * square is used.
     *
     * @param player The player who causes it to grow, or null if it grows on its own.
     */
    private static Square findSquare(Block origin, Player player) {
        Material type = origin.getType();
        // A fruit sapling always grows on its own
        if (Objects.nonNull(CustomTreeUtils.getFruit(origin))) {
            Set<Block> saplings = new HashSet<>();
            saplings.add(origin);
            return new Square(origin, 1, saplings);
        }
        List<Integer> normalSizes = CustomTrees.Variant.squareSizes(type);
        List<Integer> sizes = new ArrayList<>(normalSizes);
        for (int size : CustomTrees.Variant.rareSquareSizes(type)) {
            if (!sizes.contains(size)) {
                sizes.add(size);
            }
        }
        sizes.sort((a, b) -> b - a);
        for (int size : sizes) {
            Block corner = CustomTreeUtils.findSquareCorner(origin, size);
            if (Objects.isNull(corner)) {
                continue;
            }
            Set<Block> saplings = new HashSet<>();
            boolean hasFruit = false;
            for (int dx = 0; dx < size; dx++) {
                for (int dz = 0; dz < size; dz++) {
                    Block sapling = corner.getRelative(dx, 0, dz);
                    saplings.add(sapling);
                    hasFruit |= Objects.nonNull(CustomTreeUtils.getFruit(sapling));
                }
            }
            // A square with a fruit sapling in it does not count, so the fruit sapling is never used up by another tree
            if (hasFruit) {
                continue;
            }
            UUID chooser = getChooser(origin, saplings, player);
            if (normalSizes.contains(size)
                    || CustomTrees.hasRare(type, size, variant -> CustomTreeUtils.isTreeEnabled(chooser, variant), corner)) {
                return new Square(corner, size, saplings);
            }
        }
        Set<Block> saplings = new HashSet<>();
        saplings.add(origin);
        return new Square(origin, 1, saplings);
    }

    /**
     * Determines if the sapling grows into a custom tree rather than its vanilla tree.
     *
     * @param block The sapling.
     * @param player The player who causes it to grow, or null if it grows on its own.
     */
    public static boolean growsCustomTree(Block block, Player player) {
        if (!CustomTreeUtils.isGrowable(block.getType())) {
            return false;
        }
        CustomTrees.Variant fruit = CustomTreeUtils.getFruit(block);
        if (Objects.nonNull(fruit)) {
            return CustomTreeUtils.canFruitGrow(fruit, block);
        }
        Square square = findSquare(block, player);
        return growsCustomTree(block, square, player);
    }

    private static boolean growsCustomTree(Block origin, Square square, Player player) {
        int size = square.size();
        Set<Block> saplings = square.saplings();
        Material type = origin.getType();
        // A player who bone meals the sapling decides, otherwise any planter who disabled big trees keeps it vanilla
        boolean canGrowLarge = false;
        if (Objects.nonNull(player)) {
            if (!CustomTreeUtils.isBigTreeEnabled(player.getUniqueId())) {
                return false;
            }
            canGrowLarge = CustomTreeUtils.canGrowLargeTrees(player.getUniqueId());
        } else {
            for (Block sapling : saplings) {
                UUID planter = CustomTreeUtils.getPlanter(sapling);
                if (Objects.nonNull(planter) && !CustomTreeUtils.isBigTreeEnabled(planter)) {
                    return false;
                }
                canGrowLarge |= CustomTreeUtils.canGrowLargeTrees(planter);
            }
        }
        // The largest trees only grow for Dukes and above, so the world is not filled with them, otherwise it grows vanilla
        if (size >= CustomTreeUtils.LARGE_TREE_SIZE && !canGrowLarge) {
            return false;
        }
        // With every tree for it turned off in /trees, it grows vanilla
        UUID chooser = getChooser(origin, saplings, player);
        return CustomTrees.hasDesign(type, size, variant -> CustomTreeUtils.isTreeEnabled(chooser, variant), square.corner());
    }

    /**
     * Provides whose /trees choices decide the tree: the player bone mealing it, otherwise whoever planted it.
     *
     * @return The UUID of the player, or null if nobody is known.
     */
    private static UUID getChooser(Block origin, Set<Block> saplings, Player player) {
        if (Objects.nonNull(player)) {
            return player.getUniqueId();
        }
        UUID planter = CustomTreeUtils.getPlanter(origin);
        if (Objects.nonNull(planter)) {
            return planter;
        }
        for (Block sapling : saplings) {
            planter = CustomTreeUtils.getPlanter(sapling);
            if (Objects.nonNull(planter)) {
                return planter;
            }
        }
        return null;
    }

    /**
     * Determines if any block of the tree is in land claimed by a different Dominion than the sapling it grows from.
     */
    private boolean entersOtherDominion(Block origin, List<BlockState> states) {
        Dominion home = DominionUtils.getDominionOfChunkAnywhere(origin.getChunk());
        UUID homeId = Objects.isNull(home) ? null : home.getId();
        Map<Long, Boolean> checked = new HashMap<>();
        for (BlockState state : states) {
            int chunkX = state.getX() >> 4;
            int chunkZ = state.getZ() >> 4;
            long chunkKey = ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
            Boolean other = checked.get(chunkKey);
            if (Objects.isNull(other)) {
                Dominion dominion = DominionUtils.getDominionOfChunkAnywhere(origin.getWorld().getChunkAt(chunkX, chunkZ));
                other = Objects.nonNull(dominion) && !Objects.equals(dominion.getId(), homeId);
                checked.put(chunkKey, other);
            }
            if (other) {
                return true;
            }
        }
        return false;
    }

    /**
     * Determines if any block of a tree in the shops world is outside the shop island of the sapling it grows from.
     */
    private boolean entersOtherIsland(Block origin, List<BlockState> states) {
        if (!origin.getWorld().getName().equals(ShopIslandUtils.SHOPS_WORLD)) {
            return false;
        }
        UUID home = ShopIslandUtils.getIslandOwnerAtLocation(origin.getLocation());
        Map<Long, Boolean> checked = new HashMap<>();
        for (BlockState state : states) {
            // Checked once per grid cell of the shops world, as each cell holds at most one island
            long cellKey = ((long) Math.floorDiv(state.getX(), ShopIslandUtils.GRID_SIZE) << 32)
                    | (Math.floorDiv(state.getZ(), ShopIslandUtils.GRID_SIZE) & 0xFFFFFFFFL);
            Boolean other = checked.get(cellKey);
            if (Objects.isNull(other)) {
                other = Objects.isNull(home) || !home.equals(ShopIslandUtils.getIslandOwnerAtLocation(state.getLocation()));
                checked.put(cellKey, other);
            }
            if (other) {
                return true;
            }
        }
        return false;
    }

    /**
     * Places the custom tree once every other listener has had the chance to trim it.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onStructureGrowPlace(StructureGrowEvent e) {
        TreeBuilder tree = customTrees.remove(e);
        if (Objects.isNull(tree) || e.isCancelled()) {
            return;
        }
        List<BlockState> states = new ArrayList<>(e.getBlocks());
        e.getBlocks().clear();
        for (BlockState state : states) {
            Block block = state.getBlock();
            block.setBlockData(state.getBlockData(), false);
            // Grown trees are natural, so they are never treated as player-placed
            mcMMO.getChunkManager().setEligible(block);
            CustomTreeUtils.markNoDrop(block);
        }
        // Fruit heads get their texture once they exist, and every piece of fruit is remembered so it can be picked
        tree.applyHeadTextures();
    }

    /**
     * Blocks grown by custom trees that could otherwise be farmed with bone meal drop nothing.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreakNoDrop(BlockBreakEvent e) {
        if (CustomTreeUtils.isNoDrop(e.getBlock())) {
            e.setDropItems(false);
            e.setExpToDrop(0);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplodeNoDrop(EntityExplodeEvent e) {
        removeNoDrop(e.blockList());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplodeNoDrop(BlockExplodeEvent e) {
        removeNoDrop(e.blockList());
    }

    /**
     * Destroys the blocks that drop nothing straight away, so that the explosion does not drop them.
     */
    private void removeNoDrop(List<Block> blocks) {
        blocks.removeIf(block -> {
            if (!CustomTreeUtils.isNoDrop(block)) {
                return false;
            }
            CustomTreeUtils.clearNoDrop(block);
            block.setType(Material.AIR, false);
            return true;
        });
    }

    /**
     * Blocks that drop nothing cannot be moved by pistons, so that they cannot be carried away from where they grew.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(CustomTreeUtils::isNoDrop)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(CustomTreeUtils::isNoDrop)) {
            e.setCancelled(true);
        }
    }

    /**
     * Tells the player where a fruit sapling of a rare tree grows, as it does not grow where it is.
     */
    private static void sendCannotGrow(Player player, CustomTrees.Variant fruit) {
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "produce.fruit_sapling_cannot_grow",
                "condition", Lang.getFor(player, FruitSapling.getConditionKey(fruit)))));
    }

    /**
     * A broken fruit sapling drops itself rather than a plain sapling, as does one that pops off the block broken under it.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreakFruitSapling(BlockBreakEvent e) {
        Block block = e.getBlock();
        boolean drops = e.getPlayer().getGameMode() != GameMode.CREATIVE;
        CustomTrees.Variant fruit = CustomTreeUtils.getFruit(block);
        if (Objects.nonNull(fruit)) {
            e.setDropItems(false);
            if (drops) {
                block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.25, 0.5), new FruitSapling(fruit).getItem());
            }
        }
        popFruitSapling(block.getRelative(0, 1, 0), drops);
    }

    /**
     * Fruit saplings cannot be potted, as a flower pot would give back a plain sapling.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPotFruitSapling(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && Objects.nonNull(block) && block.getType() == Material.FLOWER_POT
                && Objects.nonNull(FruitSapling.getVariant(e.getItem()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplodeFruitSapling(EntityExplodeEvent e) {
        popFruitSaplings(e.blockList());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplodeFruitSapling(BlockExplodeEvent e) {
        popFruitSaplings(e.blockList());
    }

    /**
     * Pops off the fruit saplings caught in an explosion, or standing on a block it destroys, as fruit saplings.
     */
    private void popFruitSaplings(List<Block> blocks) {
        List<Block> above = new ArrayList<>();
        blocks.removeIf(block -> {
            above.add(block.getRelative(0, 1, 0));
            return popFruitSapling(block, true);
        });
        for (Block block : above) {
            popFruitSapling(block, true);
        }
    }

    /**
     * Removes a fruit sapling and drops it as a fruit sapling.
     *
     * @param block The block, which is left alone if it is not a fruit sapling.
     * @param drops Whether the fruit sapling is dropped.
     * @return Confirmation of whether the block was a fruit sapling.
     */
    private static boolean popFruitSapling(Block block, boolean drops) {
        CustomTrees.Variant fruit = CustomTreeUtils.getFruit(block);
        if (Objects.isNull(fruit)) {
            return false;
        }
        CustomTreeUtils.clearPlanter(block);
        block.setType(Material.AIR, false);
        if (drops) {
            block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.25, 0.5), new FruitSapling(fruit).getItem());
        }
        return true;
    }

    /**
     * Fruit saplings cannot be pushed by pistons, nor have the block under them pushed, which would break them into plain
     * saplings.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtendFruitSapling(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(CustomTreeListener::holdsFruitSapling)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetractFruitSapling(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(CustomTreeListener::holdsFruitSapling)) {
            e.setCancelled(true);
        }
    }

    private static boolean holdsFruitSapling(Block block) {
        return Objects.nonNull(CustomTreeUtils.getFruit(block)) || Objects.nonNull(CustomTreeUtils.getFruit(block.getRelative(0, 1, 0)));
    }

    /**
     * Remembers who planted each sapling, so that the tree follows their big tree toggle when it grows.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Block block = e.getBlock();
        if (CustomTreeUtils.isGrowable(block.getType())) {
            CustomTrees.Variant fruit = FruitSapling.getVariant(e.getItemInHand());
            if (Objects.nonNull(fruit) && fruit.getSapling() != block.getType()) {
                fruit = null;
            }
            CustomTreeUtils.setPlanter(block, e.getPlayer().getUniqueId(), fruit);
            if (Objects.nonNull(fruit) && !CustomTreeUtils.canFruitGrow(fruit, block)) {
                sendCannotGrow(e.getPlayer(), fruit);
            }
        } else {
            CustomTreeUtils.clearPlanter(block);
        }
        CustomTreeUtils.clearNoDrop(block);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        CustomTreeUtils.clearRemoved(e.getBlock());
        CustomTreeUtils.clearNoDrop(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        for (Block block : e.blockList()) {
            CustomTreeUtils.clearRemoved(block);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        for (Block block : e.blockList()) {
            CustomTreeUtils.clearRemoved(block);
        }
    }

    /**
     * Saplings washed away by water or lava forget their planter.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFlowFruitSapling(BlockFromToEvent e) {
        // Water and lava would wash a fruit sapling away as a plain sapling
        if (Objects.nonNull(CustomTreeUtils.getFruit(e.getToBlock()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        if (CustomTreeUtils.isGrowable(e.getToBlock().getType())) {
            CustomTreeUtils.clearPlanter(e.getToBlock());
        }
    }
}
