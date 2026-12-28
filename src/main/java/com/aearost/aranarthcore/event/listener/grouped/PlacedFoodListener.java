package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.PlacedFoodType;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.DrinkwareUtils;
import com.aearost.aranarthcore.utils.PlacedFoodUtils;
import com.aearost.aranarthcore.utils.PlateUtils;
import com.gmail.nossr50.datatypes.skills.SuperAbilityType;
import com.gmail.nossr50.events.skills.abilities.McMMOPlayerAbilityActivateEvent;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.PotionContents;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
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
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionType;

import java.util.List;
import java.util.Objects;

/**
 * Handles placing, eating and breaking foods, Plates and cups set down in the world, breaks any that lose the block under
 * them, throws glazed Plates like a frisbee, lets players feast on placed cakes at full hunger, and drinks full cups held in
 * hand.
 *
 * <p>Its own listener, as placed food needs entity attacks and many block changes that no central dispatcher routes,
 * and its clicks must run after every protection listener has had its say.
 */
public class PlacedFoodListener implements Listener {

    /** How far a player reaches when the reach attribute is missing, as in vanilla Survival. */
    private static final double DEFAULT_REACH = 4.5;

    public PlacedFoodListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Throws a glazed Plate held while right-clicking the air.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteractAir(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR || e.getHand() != EquipmentSlot.HAND || !PlateUtils.isGlazed(e.getItem())) {
            return;
        }

        e.setCancelled(true);
        PlateUtils.throwPlate(e.getPlayer(), EquipmentSlot.HAND);
    }

    /**
     * Eats a slice of a placed cake at full hunger, or places a held glazed Plate or ground food on the clicked block when
     * it fits there, instead of eating the food. Potions and brews are placed by a plain click like cups, and drunk by
     * clicking the air. Splash and Lingering Potions are only placed while sneaking, so a plain click still throws them.
     * Only the main hand places anything.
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
        // Only the main hand places, so food, Plates and cups held in the off hand are eaten, drunk or used as usual
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }

        ItemStack item = e.getItem();
        boolean plate = PlateUtils.isGlazed(item);
        PlacedFoodType type = PlacedFoodType.of(item);
        if (!plate && (Objects.isNull(type) || type.getPlacement() != PlacedFoodType.Placement.GROUND)) {
            return;
        }
        if (Objects.nonNull(type) && type.shattersIntoEffect() && !sneaking) {
            return;
        }
        // A Water Bottle used on dirt turns it to mud as usual, even while sneaking
        if (type == PlacedFoodType.POTION && isWater(item) && Tag.CONVERTIBLE_TO_MUD.isTagged(clicked.getType())
                && e.getBlockFace() != BlockFace.DOWN) {
            return;
        }
        // The click opens or uses the block instead, unless sneaking skips the block
        if (clicked.getType().isInteractable() && !sneaking) {
            return;
        }
        // Carrots and Potatoes are planted in farmland as usual
        if (clicked.getType() == Material.FARMLAND) {
            return;
        }
        // A Glass Bottle aimed at water fills up as usual, even when the block behind the water was clicked
        if (type == PlacedFoodType.GLASS_BOTTLE && isAimingAtWater(player)) {
            return;
        }

        boolean placed = plate ? PlateUtils.place(player, clicked, e.getBlockFace(), e.getHand())
                : PlacedFoodUtils.place(player, clicked, e.getBlockFace(), e.getHand(), type);
        if (placed) {
            e.setCancelled(true);
        }
    }

    /**
     * Determines if the player's hunger bar is full while they can get hungry, the only time vanilla refuses a slice.
     */
    private static boolean isFull(Player player) {
        return player.getFoodLevel() >= 20 && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    private static boolean isAimingAtWater(Player player) {
        AttributeInstance range = player.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
        int reach = (int) Math.ceil(Objects.isNull(range) ? DEFAULT_REACH : range.getValue());
        Block target = player.getTargetBlockExact(reach, FluidCollisionMode.SOURCE_ONLY);
        return Objects.nonNull(target) && target.getType() == Material.WATER;
    }

    private static boolean isWater(ItemStack item) {
        PotionContents contents = item.getData(DataComponentTypes.POTION_CONTENTS);
        return Objects.nonNull(contents) && contents.potion() == PotionType.WATER;
    }

    private static boolean isHoldingAnything(Player player) {
        return !player.getInventory().getItemInMainHand().isEmpty() || !player.getInventory().getItemInOffHand().isEmpty();
    }

    /**
     * Takes a bite out of a placed food, adds to a pile of the same food, or uses a placed Plate, that a player
     * right-clicked.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Interaction interaction)) {
            return;
        }
        boolean food = PlacedFoodUtils.isPlacedFood(interaction);
        if (!food && !PlateUtils.isPlacedPlate(interaction)) {
            return;
        }

        e.setCancelled(true);
        // One click is one bite, so only the main hand's half of the click counts
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (food) {
            if (!PlacedFoodUtils.addToPile(e.getPlayer(), interaction, EquipmentSlot.HAND)) {
                PlacedFoodUtils.eat(e.getPlayer(), interaction);
            }
        } else {
            PlateUtils.interact(e.getPlayer(), interaction);
        }
    }

    /**
     * Drinks a full cup held in hand, giving its drink's effect and leaving the empty cup.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent e) {
        if (DrinkwareUtils.isFull(e.getItem())) {
            DrinkwareUtils.drinkFromHand(e);
        }
    }

    /**
     * Breaks a placed food or Plate that a player punched.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(PrePlayerAttackEntityEvent e) {
        if (!(e.getAttacked() instanceof Interaction interaction)) {
            return;
        }

        if (PlacedFoodUtils.isPlacedFood(interaction)) {
            e.setCancelled(true);
            PlacedFoodUtils.markPunched(e.getPlayer());
            PlacedFoodUtils.punch(e.getPlayer(), interaction);
        } else if (PlateUtils.isPlacedPlate(interaction)) {
            e.setCancelled(true);
            PlacedFoodUtils.markPunched(e.getPlayer());
            PlateUtils.punch(e.getPlayer(), interaction);
        }
    }

    /**
     * Stops mcMMO's Berserk from starting when a player punches placed food, a Plate or a cup, or swings while holding a
     * cup, as none of them are blocks or mobs Berserk is meant for.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onAbilityActivate(McMMOPlayerAbilityActivateEvent e) {
        if (e.getAbility() != SuperAbilityType.BERSERK) {
            return;
        }

        Player player = e.getPlayer();
        if (PlacedFoodUtils.punchedRecently(player) || DrinkwareUtils.isDrinkware(player.getInventory().getItemInMainHand())) {
            e.setCancelled(true);
        }
    }

    /**
     * Shatters a thrown Plate on whatever it hit.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onProjectileHit(ProjectileHitEvent e) {
        PlateUtils.shatter(e);
    }

    /**
     * Keeps a block from being placed inside placed food or a Plate.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (PlacedFoodUtils.isOccupied(e.getBlockPlaced())) {
            e.setCancelled(true);
        }
    }

    /**
     * Keeps water and lava from being poured into placed food or a Plate.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (PlacedFoodUtils.isOccupied(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /**
     * Breaks placed food or a Plate whose block underneath was broken.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        check(e.getBlock());
    }

    /**
     * Breaks placed food or a Plate whose block underneath burned away.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        check(e.getBlock());
    }

    /**
     * Breaks placed food or a Plate whose block underneath faded, such as melting ice.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFade(BlockFadeEvent e) {
        check(e.getBlock());
    }

    /**
     * Breaks placed food or a Plate whose leaves underneath decayed.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDecay(LeavesDecayEvent e) {
        check(e.getBlock());
    }

    /**
     * Breaks placed food or a Plate whose block underneath started falling, or was changed by a mob such as an Enderman.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) {
        check(e.getBlock());
    }

    /**
     * Breaks placed food caught in an explosion, or whose block underneath was blown up.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        checkAll(e.blockList());
    }

    /**
     * Breaks placed food caught in a block explosion, or whose block underneath was blown up.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        checkAll(e.blockList());
    }

    /**
     * Breaks placed food that a piston pushed a block into, or whose block underneath was pushed away.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        check(e.getBlock().getRelative(e.getDirection()));
        checkMoved(e.getBlocks(), e.getDirection());
    }

    /**
     * Breaks placed food or a Plate whose block underneath was pulled away by a sticky piston.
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
     * Checks the food or Plate in the changed block, or resting on it, once the change has happened. Most blocks have
     * neither, so nothing is scheduled for them.
     */
    private static void check(Block block) {
        if (PlacedFoodUtils.isOccupied(block) || PlacedFoodUtils.isOccupied(block.getRelative(BlockFace.UP))) {
            PlacedFoodUtils.checkLater(block);
        }
    }
}
