package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.crops.CropType;
import com.aearost.aranarthcore.crops.Crops;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.CropUtils;
import com.aearost.aranarthcore.utils.DateUtils;
import com.aearost.aranarthcore.utils.DisplayCapUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PlotUtils;
import com.aearost.aranarthcore.utils.PricklyPearUtils;
import com.aearost.aranarthcore.utils.ShopIslandUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.destroystokyo.paper.event.block.BlockDestroyEvent;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByBlockEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;

/**
 * Plants, picks and breaks the custom crops, and keeps the vanilla blocks they are made of from growing, spreading,
 * decaying, popping off or being trampled on their own.
 */
public class CropListener implements Listener {

    /**
     * How often crops are checked to grow: every 20 seconds.
     */
    private static final long GROW_TICKS = 400L;

    public CropListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                Crops.track(chunk);
            }
        }
        Bukkit.getScheduler().runTaskTimer(plugin, Crops::growAll, GROW_TICKS, GROW_TICKS);
        PricklyPearUtils.trackLoadedChunks();
        Bukkit.getScheduler().runTaskTimer(plugin, PricklyPearUtils::growAll, PricklyPearUtils.GROW_TICKS, PricklyPearUtils.GROW_TICKS);
    }

    /**
     * Starts tracking the crops and Prickly Pear cacti of a chunk that was loaded.
     *
     * @param e The event.
     */
    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        Crops.track(e.getChunk());
        PricklyPearUtils.track(e.getChunk());
    }

    /**
     * Swaps old fruit heads for their 3D models and applies the display view range and per-chunk display cap to the crop,
     * Prickly Pear, placed food and Plate displays of a chunk whose entities were loaded.
     *
     * @param e The event.
     */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        Crops.refreshStaleDisplays(e.getEntities());
        DisplayCapUtils.refresh(e.getChunk());
    }

    /**
     * Stops tracking the crops and Prickly Pear cacti of a chunk that was unloaded.
     *
     * @param e The event.
     */
    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent e) {
        Crops.untrack(e.getChunk());
        PricklyPearUtils.untrack(e.getChunk());
    }

    /**
     * Right-clicking plants a crop on its soil, picks a ripe crop that grows its fruit back or a Prickly Pear off a cactus, or
     * grows a crop with bone meal.
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        // Vanilla berries, Apples, Melon Slices and Cookies are eaten as fast as the matching custom produce, and Cakes whole
        if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            CropUtils.applyVanillaEatSpeed(e.getPlayer().getInventory().getItemInMainHand());
            CropUtils.applyVanillaEatSpeed(e.getPlayer().getInventory().getItemInOffHand());
        }
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.isBlockedInteraction(e)) {
            return;
        }
        Block clicked = e.getClickedBlock();
        if (Objects.isNull(clicked)) {
            return;
        }
        // Crops are never trampled
        if (e.getAction() == Action.PHYSICAL) {
            if (clicked.getType() == Material.FARMLAND && Objects.nonNull(Crops.getBase(clicked.getRelative(BlockFace.UP)))) {
                e.setCancelled(true);
            }
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = e.getPlayer();
        // Right-clicking a cactus picks one of the Prickly Pears growing on that block
        if (clicked.getType() == Material.CACTUS && PricklyPearUtils.hasPears(clicked)) {
            e.setCancelled(true);
            if (e.getHand() == EquipmentSlot.HAND && canUse(player, clicked) && PricklyPearUtils.pick(clicked, player)) {
                player.swingMainHand();
            }
            return;
        }
        Block base = Crops.getBase(clicked);
        if (Objects.nonNull(base)) {
            e.setCancelled(true);
            if (e.getHand() != EquipmentSlot.HAND || !canUse(player, clicked)) {
                return;
            }
            Crops.Crop crop = Crops.get(base);
            if (Objects.isNull(crop)) {
                return;
            }
            ItemStack hand = player.getInventory().getItemInMainHand();
            // A ripe crop is picked first, even with bone meal in hand, which is then only used once there is nothing to pick
            if (pick(base, clicked, crop, player)) {
                player.swingMainHand();
                return;
            }
            if (hand.getType() == Material.BONE_MEAL) {
                if (Crops.boneMeal(base)) {
                    if (player.getGameMode() != GameMode.CREATIVE) {
                        hand.setAmount(hand.getAmount() - 1);
                    }
                    clicked.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, clicked.getLocation().add(0.5, 0.5, 0.5), 10,
                            0.4, 0.4, 0.4);
                }
                return;
            }
            return;
        }
        // Planting on the top of the soil, or into grass growing on it, which it replaces like a sapling would
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        ProduceType produce = Produce.getType(hand);
        CropType type = Objects.isNull(produce) ? null : CropType.fromPlant(produce);
        if (Objects.isNull(type)) {
            return;
        }
        Block above = clicked.getRelative(BlockFace.UP);
        if (isGroundCover(clicked)) {
            above = clicked;
            clicked = clicked.getRelative(BlockFace.DOWN);
        } else if (e.getBlockFace() != BlockFace.UP) {
            return;
        }
        if (!(above.getType().isAir() || isGroundCover(above)) || !Crops.isSoilIgnoringWater(type, clicked)) {
            return;
        }
        e.setCancelled(true);
        if (!Crops.isSoil(type, clicked)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crops.needs_water")));
            return;
        }
        if (type.isVine()) {
            int post = Crops.findPost(above);
            if (post < 0) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, post == -2 ? "crops.post_taken" : "crops.needs_post")));
                return;
            }
        }
        if (!canBuild(player, above)) {
            return;
        }
        BlockData cover = above.getBlockData();
        if (!above.getType().isAir()) {
            above.setType(Material.AIR, false);
        }
        if (!Crops.plant(above, type)) {
            // Nothing was planted, so the grass it would have replaced comes back
            if (above.getType().isAir()) {
                above.setBlockData(cover, false);
            }
        } else {
            if (player.getGameMode() != GameMode.CREATIVE) {
                hand.setAmount(hand.getAmount() - 1);
            }
            player.swingMainHand();
            above.getWorld().playSound(above.getLocation().add(0.5, 0.2, 0.5), Sound.ITEM_CROP_PLANT, 1F, 1F);
        }
    }

    /**
     * Breaking a ripe field crop harvests it, breaking the fruit of a regrowing crop picks it, and breaking any other part
     * of a crop, or the soil under it, breaks the whole crop. Breaking a cactus drops the Prickly Pears on it.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Block block = e.getBlock();
        Player player = e.getPlayer();
        Block base = Crops.getBase(block);
        // The cactus stalk of a dragonfruit plant is part of its crop, so it is handled with it below
        if (block.getType() == Material.CACTUS && Objects.isNull(base)) {
            PricklyPearUtils.dropAll(block, player);
            return;
        }
        // Breaking a fence of a trellis takes off the leaves that no longer touch a fence, or the whole vine for its post.
        // It is checked once the fence is gone.
        if (Objects.isNull(base) && Tag.FENCES.isTagged(block.getType())) {
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> Crops.checkTrellises(block, player));
            return;
        }
        if (Objects.isNull(base)) {
            Block above = Crops.getBase(block.getRelative(BlockFace.UP));
            if (Objects.nonNull(above) && above.equals(block.getRelative(BlockFace.UP))) {
                Crops.uproot(above, player);
            }
            return;
        }
        e.setCancelled(true);
        Crops.Crop crop = Crops.get(base);
        if (Objects.isNull(crop)) {
            block.setType(Material.AIR);
            return;
        }
        // Breaking a leaf of a vine trims it, and only breaking the plant itself breaks the whole vine
        if (crop.type().isVine() && !block.equals(base)) {
            Crops.trimVine(base, block, player);
            return;
        }
        // Breaking a ripe bush of a tomato plant picks it, and breaking any other part breaks the whole plant
        if (crop.type() == CropType.TOMATO) {
            if (!Crops.pickTomato(base, block, player)) {
                Crops.uproot(base, player);
            }
            return;
        }
        // Breaking a bell pepper picks only that pepper, and breaking any other part breaks the whole plant
        if (crop.type().hasPieces()) {
            if (!Crops.pickPiece(base, block, player, true)) {
                Crops.uproot(base, player);
            }
            return;
        }
        if (crop.type().getMode() == CropType.HarvestMode.REGROW && crop.isRipe() && !crop.isBarren()
                && Crops.isFruitBlock(base, block)) {
            Crops.harvest(base, player, false);
            return;
        }
        Crops.uproot(base, player);
    }

    /**
     * Picks a crop by right-clicking it.
     */
    private static boolean pick(Block base, Block clicked, Crops.Crop crop, Player player) {
        if (crop.type().isVine()) {
            return Crops.pickVineFruit(base, clicked, player);
        }
        if (crop.type().hasPieces()) {
            return Crops.pickPiece(base, clicked, player, false);
        }
        if (crop.type() == CropType.TOMATO) {
            return Crops.pickTomato(base, clicked, player);
        }
        return crop.isRipe() && !crop.isBarren() && (crop.type().getMode() == CropType.HarvestMode.REGROW
                || crop.type().isPickedByClicking() || Crops.isFruitBlock(base, clicked))
                && Crops.harvest(base, player, false);
    }

    /**
     * Determines if the block is grass or a fern growing on the ground, which a crop can be planted into, replacing it.
     */
    private static boolean isGroundCover(Block block) {
        Material material = block.getType();
        return (material == Material.SHORT_GRASS || material == Material.FERN || material == Material.SHORT_DRY_GRASS)
                && Objects.isNull(Crops.getBase(block));
    }

    private static boolean canBuild(Player player, Block block) {
        if (AranarthUtils.getPlayer(player.getUniqueId()).isInAdminMode()) {
            return true;
        }
        if (!isUnprotected(player, block)) {
            return false;
        }
        Dominion dominion = DominionUtils.getDominionOfChunk(block.getChunk());
        return Objects.isNull(dominion) || DominionUtils.hasPermission(player, dominion, DominionPermission.BUILD);
    }

    private static boolean canUse(Player player, Block block) {
        if (AranarthUtils.getPlayer(player.getUniqueId()).isInAdminMode()) {
            return true;
        }
        if (!isUnprotected(player, block)) {
            return false;
        }
        Dominion dominion = DominionUtils.getDominionOfChunk(block.getChunk());
        return Objects.isNull(dominion) || DominionUtils.hasPermission(player, dominion, DominionPermission.MISC_INTERACT);
    }

    /**
     * Determines if the block is free of the spawn, shop island and creative plot protections for the player.
     */
    private static boolean isUnprotected(Player player, Block block) {
        Location location = block.getLocation();
        if (AranarthUtils.isProtectedSpawnLocation(location) || !ShopIslandUtils.canBuild(player, location)) {
            return false;
        }
        return !PlotUtils.isPlotWorld(block.getWorld()) || PlotUtils.isSpawnPlotLocation(location)
                || PlotUtils.canBuild(player, location);
    }

    /**
     * Produce never places the vanilla crop, bush or cocoa of the item it is made from, such as Rice planting Wheat, and a
     * placed cactus is tracked if its tower bears Prickly Pears.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (Objects.nonNull(Produce.getType(e.getItemInHand()))) {
            e.setCancelled(true);
            return;
        }
        // A cactus stacked onto a tower, or planted as a new one, may bear Prickly Pears
        if (e.getBlockPlaced().getType() == Material.CACTUS) {
            PricklyPearUtils.trackPlaced(e.getBlockPlaced());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPhysics(BlockPhysicsEvent e) {
        if (Crops.isCropBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /**
     * Keeps a crop block from popping off when it cannot survive where it is, such as a wild onion's pitcher crop on grass.
     * A cactus that pops off drops its Prickly Pears.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDestroy(BlockDestroyEvent e) {
        if (Crops.isCropBlock(e.getBlock())) {
            e.setCancelled(true);
            return;
        }
        // A cactus that pops off, such as the blocks above one that was broken, drops its Prickly Pears
        if (e.getBlock().getType() == Material.CACTUS) {
            PricklyPearUtils.dropAll(e.getBlock(), null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onGrow(BlockGrowEvent e) {
        Block block = e.getBlock();
        // Nothing grows on top of a crop either, such as a new cactus on the stalk of a dragonfruit plant
        if (Crops.isCropBlock(block) || Crops.isCropBlock(block.getRelative(BlockFace.DOWN))) {
            e.setCancelled(true);
            return;
        }
        // A melon stem of a crop never grows a melon beside it
        Material grown = e.getNewState().getType();
        if (grown == Material.MELON || grown == Material.PUMPKIN) {
            for (BlockFace face : new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}) {
                if (Crops.isCropBlock(block.getRelative(face))) {
                    e.setCancelled(true);
                    return;
                }
            }
        }
    }

    /**
     * Keeps blocks from spreading from or onto a crop, and grass from spreading while the winter snow is around.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent e) {
        if (Crops.isCropBlock(e.getSource()) || Crops.isCropBlock(e.getBlock())) {
            e.setCancelled(true);
            return;
        }

        if (e.getNewState().getType() == Material.GRASS_BLOCK && DateUtils.isGrassSpreadPaused(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent e) {
        if (Crops.isCropBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        if (Crops.isCropBlock(e.getToBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDecay(LeavesDecayEvent e) {
        if (Crops.isCropBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /**
     * The farmland under a crop never dries back to dirt.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFade(BlockFadeEvent e) {
        if (Crops.isCropBlock(e.getBlock()) || e.getBlock().getType() == Material.FARMLAND
                && Crops.isCropBlock(e.getBlock().getRelative(BlockFace.UP))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityTrample(EntityInteractEvent e) {
        Block block = e.getBlock();
        if (block.getType() == Material.FARMLAND && Crops.isCropBlock(block.getRelative(BlockFace.UP))) {
            e.setCancelled(true);
        }
    }

    /**
     * Mobs never eat, trample or pick up a crop.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) {
        Block block = e.getBlock();
        if (Crops.isCropBlock(block) || block.getType() == Material.FARMLAND && Crops.isCropBlock(block.getRelative(BlockFace.UP))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        if (touchesCrop(e.getBlocks()) || Crops.isCropBlock(e.getBlock().getRelative(e.getDirection()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        if (touchesCrop(e.getBlocks())) {
            e.setCancelled(true);
        }
    }

    private static boolean touchesCrop(List<Block> blocks) {
        for (Block block : blocks) {
            if (Crops.isCropBlock(block) || Crops.isCropBlock(block.getRelative(BlockFace.UP))) {
                return true;
            }
        }
        return false;
    }

    /**
     * A crop caught in fire burns away, dropping nothing.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        Block base = Crops.getBase(e.getBlock());
        if (Objects.nonNull(base)) {
            e.setCancelled(true);
            Crops.remove(base);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        explode(e.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        explode(e.blockList());
    }

    /**
     * A crop caught in an explosion is broken, giving back what it was planted from, and is not dropped as vanilla blocks.
     * A cactus caught in one drops its Prickly Pears.
     */
    private static void explode(List<Block> blocks) {
        for (Block block : blocks) {
            if (block.getType() == Material.CACTUS) {
                PricklyPearUtils.dropAll(block, null);
            }
        }
        blocks.removeIf(block -> {
            Block base = Crops.getBase(block);
            if (Objects.isNull(base)) {
                return false;
            }
            Crops.uproot(base, null);
            return true;
        });
    }

    /**
     * Keeps dropped cactus, cactus flowers, Prickly Pears and Dragonfruit from being destroyed by the cactus they fall against.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCactusContact(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.CONTACT || !(e.getEntity() instanceof Item item)) {
            return;
        }

        ItemStack stack = item.getItemStack();
        ProduceType produce = Produce.getType(stack);
        if (stack.getType() == Material.CACTUS || stack.getType() == Material.CACTUS_FLOWER || produce == ProduceType.PRICKLY_PEAR
                || produce == ProduceType.DRAGONFRUIT) {
            e.setCancelled(true);
        }
    }

    /**
     * Players holding sneak take no thorn damage from any berry bush, vanilla sweet berries and blackberries alike.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onThorns(EntityDamageByBlockEvent e) {
        Block block = e.getDamager();
        if (Objects.isNull(block) || block.getType() != Material.SWEET_BERRY_BUSH) {
            return;
        }
        if (e.getEntity() instanceof Player player && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        Block base = Crops.getBase(block);
        if (Objects.isNull(base)) {
            return;
        }
        Crops.Crop crop = Crops.get(base);
        if (Objects.nonNull(crop) && !crop.type().hasThorns()) {
            e.setCancelled(true);
        }
    }
}
