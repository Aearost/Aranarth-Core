package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.PlacedFoodUtils;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;

/**
 * Handles placing, eating and breaking Pumpkin Pies set down in the world, breaks a pie that loses the block under it,
 * and lets players feast on placed cakes at full hunger.
 *
 * <p>Its own listener, as a placed pie needs entity attacks and many block changes that no central dispatcher routes,
 * and its clicks must run after every protection listener has had its say.
 */
public class PlacedFoodListener implements Listener {

    public PlacedFoodListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Eats a slice of a placed cake at full hunger, or places a held Pumpkin Pie on the clicked block when it fits
     * there instead of eating it.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || Objects.isNull(e.getHand()) || Objects.isNull(e.getClickedBlock())) {
            return;
        }
        Player player = e.getPlayer();
        // Food placed or eaten by the main hand on this click must not also be used from the off hand
        if (PlacedFoodUtils.usedThisTick(player)) {
            e.setCancelled(true);
            return;
        }

        Block clicked = e.getClickedBlock();
        boolean sneaking = AranarthUtils.isPhysicallySneaking(player.getUniqueId());
        // Vanilla eats the slice below full hunger, and sneaking with an item in hand skips the cake
        if (e.getHand() == EquipmentSlot.HAND && isFull(player) && !(sneaking && isHoldingAnything(player))
                && PlacedFoodUtils.feastOnCake(player, clicked)) {
            e.setCancelled(true);
            return;
        }

        ItemStack item = e.getItem();
        if (Objects.isNull(item) || item.getType() != Material.PUMPKIN_PIE) {
            return;
        }
        // The click opens or uses the block instead, unless sneaking skips the block
        if (clicked.getType().isInteractable() && !sneaking) {
            return;
        }

        if (PlacedFoodUtils.place(player, clicked, e.getBlockFace(), e.getHand())) {
            e.setCancelled(true);
        }
    }

    /**
     * Determines if the player's hunger bar is full while they can get hungry, the only time vanilla refuses a slice.
     */
    private static boolean isFull(Player player) {
        return player.getFoodLevel() >= 20 && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    private static boolean isHoldingAnything(Player player) {
        return !player.getInventory().getItemInMainHand().isEmpty() || !player.getInventory().getItemInOffHand().isEmpty();
    }

    /**
     * Takes a bite out of a placed pie that a player right-clicked.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Interaction interaction) || !PlacedFoodUtils.isPie(interaction)) {
            return;
        }

        e.setCancelled(true);
        // One click is one bite, so only the main hand's half of the click counts
        if (e.getHand() == EquipmentSlot.HAND) {
            PlacedFoodUtils.eat(e.getPlayer(), interaction);
        }
    }

    /**
     * Breaks a placed pie that a player punched.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(PrePlayerAttackEntityEvent e) {
        if (!(e.getAttacked() instanceof Interaction interaction) || !PlacedFoodUtils.isPie(interaction)) {
            return;
        }

        e.setCancelled(true);
        PlacedFoodUtils.punch(e.getPlayer(), interaction);
    }

    /**
     * Keeps a block from being placed inside a placed pie.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (PlacedFoodUtils.hasPie(e.getBlockPlaced())) {
            e.setCancelled(true);
        }
    }

    /**
     * Keeps water and lava from being poured into a placed pie.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (PlacedFoodUtils.hasPie(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /**
     * Breaks a pie whose block underneath was broken.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        check(e.getBlock());
    }

    /**
     * Breaks a pie whose block underneath burned away.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        check(e.getBlock());
    }

    /**
     * Breaks a pie whose block underneath faded, such as melting ice.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFade(BlockFadeEvent e) {
        check(e.getBlock());
    }

    /**
     * Breaks a pie whose leaves underneath decayed.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDecay(LeavesDecayEvent e) {
        check(e.getBlock());
    }

    /**
     * Breaks a pie whose block underneath started falling, or was changed by a mob such as an Enderman.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) {
        check(e.getBlock());
    }

    /**
     * Breaks a pie caught in an explosion, or whose block underneath was blown up.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        checkAll(e.blockList());
    }

    /**
     * Breaks a pie caught in a block explosion, or whose block underneath was blown up.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        checkAll(e.blockList());
    }

    /**
     * Breaks a pie that a piston pushed a block into, or whose block underneath was pushed away.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        check(e.getBlock().getRelative(e.getDirection()));
        checkMoved(e.getBlocks(), e.getDirection());
    }

    /**
     * Breaks a pie whose block underneath was pulled away by a sticky piston.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        checkMoved(e.getBlocks(), e.getDirection());
    }

    /**
     * Forgets a player who left.
     *
     * @param e The event.
     */
    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        PlacedFoodUtils.forget(e.getPlayer());
    }

    private static void checkMoved(List<Block> blocks, BlockFace direction) {
        for (Block block : blocks) {
            check(block);
            check(block.getRelative(direction));
        }
    }

    private static void checkAll(List<Block> blocks) {
        for (Block block : blocks) {
            check(block);
        }
    }

    /**
     * Checks the pie in the changed block, or resting on it, once the change has happened. Most blocks have neither,
     * so nothing is scheduled for them.
     */
    private static void check(Block block) {
        if (PlacedFoodUtils.hasPie(block) || PlacedFoodUtils.hasPie(block.getRelative(BlockFace.UP))) {
            PlacedFoodUtils.checkLater(block);
        }
    }
}
