package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PermissionUtils;
import com.aearost.aranarthcore.utils.SitUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.event.AbilityStartEvent;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketEntityEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.player.PlayerTakeLecternBookEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.raid.RaidTriggerEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.vehicle.VehicleEntityCollisionEvent;
import org.bukkit.inventory.BlockInventoryHolder;
import org.bukkit.inventory.InventoryHolder;

import java.util.Objects;
import java.util.UUID;

/**
 * Stops visitors, the players who are not OG players, from changing anything in the SMP worlds. Every handler runs at
 * the lowest priority so that the action is cancelled before any other handler or plugin sees it.
 */
public class SmpVisitorListener implements Listener {

    public SmpVisitorListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Prevents visitors from breaking blocks.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
            SmpVisitorUtils.deny(e.getPlayer(), "visitor.cannot_interact");
        }
    }

    /**
     * Prevents visitors from placing blocks.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
            SmpVisitorUtils.deny(e.getPlayer(), "visitor.cannot_interact");
        }
    }

    /**
     * Prevents visitors from using blocks and items. Doors, buttons, levers, pressure plates and the like can still be
     * used in a Dominion region that the visitor was added to, and food, drinks and wearables can still be used anywhere.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent e) {
        Player player = e.getPlayer();
        if (!SmpVisitorUtils.isVisitor(player)) {
            return;
        }

        Block block = e.getClickedBlock();
        // Stepping on pressure plates and tripwires, but also trampling farmland and turtle eggs
        if (e.getAction() == Action.PHYSICAL) {
            if (Objects.isNull(block) || !SmpVisitorUtils.canUseBlock(player, block)) {
                e.setCancelled(true);
            }
            return;
        }
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && Objects.nonNull(block) && SmpVisitorUtils.canUseBlock(player, block)) {
            e.setUseInteractedBlock(Event.Result.ALLOW);
            e.setUseItemInHand(Event.Result.DENY);
            return;
        }

        boolean isRightClick = e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK;
        if (isRightClick && SmpVisitorUtils.isAllowedItemUse(e.getItem(), block)) {
            e.setUseInteractedBlock(Event.Result.DENY);
            return;
        }

        e.setCancelled(true);
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            SmpVisitorUtils.deny(player, "visitor.cannot_interact");
        }
    }

    /**
     * Prevents visitors from interacting with entities, other than clicking something they could ride.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        cancelEntityInteraction(e);
    }

    /**
     * Prevents visitors from interacting with armor stands and other entities at a specific position.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractAtEntity(PlayerInteractAtEntityEvent e) {
        cancelEntityInteraction(e);
    }

    private void cancelEntityInteraction(PlayerInteractEntityEvent e) {
        Player player = e.getPlayer();
        if (!SmpVisitorUtils.isVisitor(player)) {
            return;
        }
        if (SmpVisitorUtils.canClickToRide(player, e.getRightClicked(), player.getInventory().getItem(e.getHand()))) {
            return;
        }

        e.setCancelled(true);
        SmpVisitorUtils.deny(player, "visitor.cannot_interact");
    }

    /**
     * Lets visitors ride only their own pets and mounts, and boats or minecarts while an OG player is nearby.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onMount(EntityMountEvent e) {
        if (e.getEntity() instanceof Player player && isRideDenied(player, e.getMount())) {
            e.setCancelled(true);
        }
    }

    /**
     * Applies the same riding rules to vehicles, which fire this event before the mount event.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onVehicleEnter(VehicleEnterEvent e) {
        if (e.getEntered() instanceof Player player && isRideDenied(player, e.getVehicle())) {
            e.setCancelled(true);
        }
    }

    private boolean isRideDenied(Player player, Entity mount) {
        if (!SmpVisitorUtils.isVisitor(player)) {
            return false;
        }
        // Sitting with /sit puts the player on a cushion
        if (SitUtils.isSitCushion(mount)) {
            return false;
        }

        UUID ownerUuid = SmpVisitorUtils.getOwnerUuid(mount);
        if (Objects.nonNull(ownerUuid) && ownerUuid.equals(player.getUniqueId())) {
            return false;
        }
        if (Objects.isNull(ownerUuid) && SmpVisitorUtils.isUnownedVehicle(mount)) {
            if (SmpVisitorUtils.isOriginalPlayerNearby(mount.getLocation())) {
                return false;
            }
            SmpVisitorUtils.deny(player, "visitor.no_og_nearby", "radius", SmpVisitorUtils.OG_NEARBY_RADIUS);
            return true;
        }

        SmpVisitorUtils.deny(player, "visitor.cannot_ride");
        return true;
    }

    /**
     * Prevents visitors, and the pets and mounts they own, from damaging anything, and prevents anything from damaging
     * visitors.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!SmpVisitorUtils.involvesVisitor(e)) {
            return;
        }

        e.setCancelled(true);
        Player attacker = SmpVisitorUtils.getResponsiblePlayer(e.getDamager());
        if (Objects.nonNull(attacker) && SmpVisitorUtils.isVisitor(attacker)) {
            SmpVisitorUtils.deny(attacker, "visitor.cannot_interact");
        }
    }

    /**
     * Makes mobs ignore visitors, so that they are neither attacked nor followed for food, and stops pets owned by
     * visitors from picking targets.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onTarget(EntityTargetEvent e) {
        if (e.getTarget() instanceof Player target && SmpVisitorUtils.isVisitor(target)) {
            e.setCancelled(true);
            return;
        }

        UUID ownerUuid = SmpVisitorUtils.getOwnerUuid(e.getEntity());
        if (Objects.nonNull(ownerUuid) && Objects.nonNull(e.getTarget()) && SmpVisitorUtils.isVisitor(ownerUuid)) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from picking up items, which would otherwise let them carry SMP items back to Survival.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player player && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from picking up arrows.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickupArrow(PlayerPickupArrowEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from collecting experience orbs.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickupExperience(PlayerPickupExperienceEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from dropping items, as they could not pick them back up.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
            SmpVisitorUtils.deny(e.getPlayer(), "visitor.cannot_interact");
        }
    }

    /**
     * Prevents visitors from opening the inventory of a block or entity, including their own horse, so that no SMP item
     * can end up in their inventory. Plugin GUIs and their own ender chest still open.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventoryOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player player) || !SmpVisitorUtils.isVisitor(player)) {
            return;
        }

        InventoryHolder holder = e.getInventory().getHolder(false);
        boolean isWorldInventory = holder instanceof BlockInventoryHolder
                || holder instanceof DoubleChest
                || (holder instanceof Entity && !(holder instanceof Player))
                || e.getInventory().getType() == InventoryType.MERCHANT;
        if (isWorldInventory) {
            e.setCancelled(true);
            SmpVisitorUtils.deny(player, "visitor.cannot_interact");
        }
    }

    /**
     * Prevents visitors from launching projectiles, such as tridents, ender pearls and splash potions.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onProjectileLaunch(ProjectileLaunchEvent e) {
        if (e.getEntity().getShooter() instanceof Player player && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from shooting bows and crossbows, which also keeps their arrows.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onShootBow(EntityShootBowEvent e) {
        if (e.getEntity() instanceof Player player && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
            SmpVisitorUtils.deny(player, "visitor.cannot_interact");
        }
    }

    /**
     * Prevents visitors from fishing.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onFish(PlayerFishEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from breaking item frames and paintings.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onHangingBreak(HangingBreakByEntityEvent e) {
        if (Objects.isNull(e.getRemover())) {
            return;
        }

        Player player = SmpVisitorUtils.getResponsiblePlayer(e.getRemover());
        if (Objects.nonNull(player) && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from placing item frames and paintings.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onHangingPlace(HangingPlaceEvent e) {
        if (Objects.nonNull(e.getPlayer()) && SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from placing boats, minecarts, armor stands and end crystals.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityPlace(EntityPlaceEvent e) {
        if (Objects.nonNull(e.getPlayer()) && SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
            SmpVisitorUtils.deny(e.getPlayer(), "visitor.cannot_interact");
        }
    }

    /**
     * Prevents visitors from breaking boats and minecarts.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onVehicleDamage(VehicleDamageEvent e) {
        if (Objects.isNull(e.getAttacker())) {
            return;
        }

        Player player = SmpVisitorUtils.getResponsiblePlayer(e.getAttacker());
        if (Objects.nonNull(player) && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from destroying boats and minecarts.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onVehicleDestroy(VehicleDestroyEvent e) {
        if (Objects.isNull(e.getAttacker())) {
            return;
        }

        Player player = SmpVisitorUtils.getResponsiblePlayer(e.getAttacker());
        if (Objects.nonNull(player) && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from posing armor stands or taking their items.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onArmorStandManipulate(PlayerArmorStandManipulateEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from filling buckets.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from emptying buckets.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from scooping up fish and axolotls in buckets.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBucketEntity(PlayerBucketEntityEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from shearing mobs.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onShear(PlayerShearEntityEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from leashing mobs.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onLeash(PlayerLeashEntityEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents mobs from breeding because of a visitor.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreed(EntityBreedEvent e) {
        if (e.getBreeder() instanceof Player player && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from taming mobs.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onTame(EntityTameEvent e) {
        if (e.getOwner() instanceof Player player && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from taking books from lecterns.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onTakeLecternBook(PlayerTakeLecternBookEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from editing signs.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSignChange(SignChangeEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from starting a raid by walking into a village with Bad Omen.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onRaidTrigger(RaidTriggerEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from setting off sculk sensors and shriekers.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSculkVibration(BlockReceiveGameEvent e) {
        if (e.getEntity() instanceof Player player && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from bending.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onAbilityStart(AbilityStartEvent e) {
        Player player = e.getAbility().getPlayer();
        if (Objects.isNull(player) || !SmpVisitorUtils.isVisitor(player)) {
            return;
        }

        e.setCancelled(true);
        // Passives restart on their own, which would repeat the message for as long as the visitor is here
        if (!(e.getAbility() instanceof PassiveAbility)) {
            SmpVisitorUtils.deny(player, "visitor.cannot_interact");
        }
    }

    /**
     * Prevents the mounts, pets and vehicles of visitors from stepping on pressure plates and tripwires or trampling
     * farmland and turtle eggs, other than in a Dominion region that the visitor was added to.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityInteract(EntityInteractEvent e) {
        Player visitor = SmpVisitorUtils.getResponsibleVisitor(e.getEntity());
        if (Objects.nonNull(visitor) && !SmpVisitorUtils.canUseBlock(visitor, e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents anything a visitor rides or owns from changing blocks, such as a Ravager breaking leaves and crops or a
     * boat breaking lily pads.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityChangeBlock(EntityChangeBlockEvent e) {
        if (Objects.nonNull(SmpVisitorUtils.getResponsibleVisitor(e.getEntity()))) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from forming blocks, such as Frost Walker freezing water.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityBlockForm(EntityBlockFormEvent e) {
        if (Objects.nonNull(SmpVisitorUtils.getResponsibleVisitor(e.getEntity()))) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from pushing boats and minecarts, and prevents the ones they ride from pushing or picking up mobs.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onVehicleCollision(VehicleEntityCollisionEvent e) {
        if (Objects.nonNull(SmpVisitorUtils.getResponsibleVisitor(e.getEntity())) || Objects.nonNull(SmpVisitorUtils.getResponsibleVisitor(e.getVehicle()))) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents mobs owned by visitors from dropping items, such as a Sniffer digging up seeds.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityDropItem(EntityDropItemEvent e) {
        if (Objects.nonNull(SmpVisitorUtils.getResponsibleVisitor(e.getEntity()))) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents visitors from getting an omen, which would let them start raids or turn trial spawners ominous.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPotionEffect(EntityPotionEffectEvent e) {
        if (Objects.isNull(e.getNewEffect()) || !SmpVisitorUtils.isOmen(e.getNewEffect().getType())) {
            return;
        }

        if (e.getEntity() instanceof Player player && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents TNT lit by a visitor from destroying blocks.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onExplode(EntityExplodeEvent e) {
        Player player = SmpVisitorUtils.getResponsiblePlayer(e.getEntity());
        if (Objects.nonNull(player) && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Re-evaluates the player's permissions when they enter or leave the SMP worlds, which applies or lifts the visitor
     * restrictions that live on the player.
     *
     * @param e The event.
     */
    @EventHandler
    public void onChangeWorld(PlayerChangedWorldEvent e) {
        boolean wasInVisitorWorld = SmpVisitorUtils.isVisitorWorld(e.getFrom().getName());
        boolean isInVisitorWorld = SmpVisitorUtils.isVisitorWorld(e.getPlayer().getWorld().getName());
        if (wasInVisitorWorld != isInVisitorWorld) {
            PermissionUtils.evaluatePlayerPermissions(e.getPlayer());
        }
    }

    /**
     * Prevents visitors from using the commands that would change something in the SMP, such as Dominion and homepad
     * commands or trading.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getPlayer()) && SmpVisitorUtils.isBlockedCommand(e.getMessage())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(ChatUtils.chatMessage(Lang.getFor(e.getPlayer(), "visitor.cannot_use_command")));
        }
    }

    /**
     * Keeps a visitor's inventory and levels when they die, as they could not pick their items back up.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent e) {
        if (SmpVisitorUtils.isVisitor(e.getEntity())) {
            e.setKeepInventory(true);
            e.getDrops().clear();
            e.setKeepLevel(true);
            e.setDroppedExp(0);
        }
    }

    /**
     * Prevents players who are not OG players from teleporting into the SMP creative world, such as by accepting a
     * teleport request from someone standing in it, and prevents visitors from teleporting with chorus fruit.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onTeleport(PlayerTeleportEvent e) {
        // Chorus fruit could put a visitor inside a build that they then cannot open the door of
        if (e.getCause() == PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT && SmpVisitorUtils.isVisitor(e.getPlayer())) {
            e.setCancelled(true);
            return;
        }
        if (Objects.isNull(e.getTo().getWorld()) || e.getTo().getWorld().equals(e.getFrom().getWorld())) {
            return;
        }

        if (!SmpVisitorUtils.canEnterWorld(e.getPlayer(), e.getTo().getWorld().getName())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(ChatUtils.chatMessage(Lang.getFor(e.getPlayer(), "access.world_restricted")));
        }
    }
}
