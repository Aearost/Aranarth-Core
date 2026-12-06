package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.items.relic.RelicItemFactory;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the powers of Aang's Glider: gliding without an Elytra while its holder is in the air after a jump and holds
 * right-click, its durability while gliding, and the open glider shown above the back of a gliding player.
 */
public class GliderRelicUtils {

    /** The model state of the folded Glider, its default. */
    public static final String CLOSED_STATE = "closed";
    /** The model state of the Glider while its holder glides: an empty hand, as the wings show above the back instead. */
    public static final String OPEN_STATE = "open";
    /** The model state of the item the wings display shows. */
    private static final String WINGS_STATE = "wings";
    private static final int TICKS_PER_SECOND = 20;

    /** Player UUID - their glide with the Glider. */
    private static final Map<UUID, Glide> glides = new HashMap<>();
    /** Player UUID - the server tick from which a player hit out of the air may open the Glider again. */
    private static final Map<UUID, Integer> reopenTicks = new HashMap<>();
    /** Player UUID - the server tick of their last right-click with the Glider. */
    private static final Map<UUID, Integer> lastRightClickTicks = new HashMap<>();
    /** Players who pressed jump since they last stood on the ground, so holding right-click opens the Glider. */
    private static final Set<UUID> jumpers = new HashSet<>();
    private static BukkitTask tickTask;

    /**
     * Starts the tick that keeps glides going, uses durability and moves the wings.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
        }
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, GliderRelicUtils::tick, 1L, 1L);
    }

    /**
     * Ends every glide, removing the wings and folding every open Glider before the inventories are saved.
     */
    public static void disable() {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
            tickTask = null;
        }
        for (UUID uuid : List.copyOf(glides.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (Objects.nonNull(player)) {
                endGlide(player, false);
            } else {
                glides.remove(uuid).removeWings();
            }
        }
        reopenTicks.clear();
        lastRightClickTicks.clear();
        jumpers.clear();
    }

    /**
     * Determines if the item is the Glider relic.
     *
     * @param item The item.
     * @return True if the item is the Glider.
     */
    public static boolean isGlider(ItemStack item) {
        return RelicUtils.isRelic(item) && RelicUtils.getRelicType(item) == RelicType.GLIDER;
    }

    /**
     * Determines if the player holds the Glider in their main hand.
     *
     * @param player The player.
     * @return True if they hold the Glider.
     */
    public static boolean isHolding(Player player) {
        return isGlider(player.getInventory().getItemInMainHand());
    }

    /**
     * Determines if the player is gliding with the Glider right now.
     *
     * @param player The player.
     * @return True if the Glider carries them.
     */
    public static boolean isGliding(Player player) {
        return glides.containsKey(player.getUniqueId());
    }

    /**
     * Determines if the player's chest piece lets them glide by itself: an Elytra, or any item with the glider component,
     * that is not worn down to its last point of durability.
     *
     * @param player The player.
     * @return True if the chest piece glides.
     */
    public static boolean isChestGliding(Player player) {
        ItemStack chest = player.getInventory().getChestplate();
        if (Objects.isNull(chest) || chest.isEmpty()) {
            return false;
        }
        if (chest.getType() != Material.ELYTRA && !chest.hasData(DataComponentTypes.GLIDER)) {
            return false;
        }
        return getDurabilityLeft(chest) > 1;
    }

    /**
     * Provides how much durability the item has left, or {@link Integer#MAX_VALUE} for an item without durability.
     */
    private static int getDurabilityLeft(ItemStack item) {
        if (!(item.getItemMeta() instanceof Damageable damageable)) {
            return Integer.MAX_VALUE;
        }
        int maxDamage = damageable.hasMaxDamage() ? damageable.getMaxDamage() : item.getType().getMaxDurability();
        if (maxDamage <= 0) {
            return Integer.MAX_VALUE;
        }
        return maxDamage - damageable.getDamage();
    }

    /**
     * Determines if the player may keep gliding on the Glider: they hold one that is not worn down, in a relic world, in
     * Survival or Adventure mode, and their chest piece does not glide by itself.
     */
    private static boolean canKeepGliding(Player player) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (!isGlider(mainHand) || getDurabilityLeft(mainHand) <= 1) {
            return false;
        }
        GameMode gameMode = player.getGameMode();
        if (gameMode != GameMode.SURVIVAL && gameMode != GameMode.ADVENTURE) {
            return false;
        }
        return !player.isFlying() && !isChestGliding(player) && RelicUtils.isRelicWorld(player.getWorld().getName())
                && RelicUtils.isInventoryAvailable(player);
    }

    /**
     * Determines if the player is airborne in a way a glide may go on in: not on the ground, in water or lava, riding
     * something or levitating.
     */
    private static boolean isAirborne(Player player) {
        return !player.isOnGround() && !player.isInWater() && !player.isInLava() && !player.isInsideVehicle()
                && !player.hasPotionEffect(PotionEffectType.LEVITATION);
    }

    private static boolean canStartGliding(Player player) {
        if (isGliding(player) || player.isGliding() || player.isRiptiding() || !isAirborne(player)) {
            return false;
        }
        if (!jumpers.contains(player.getUniqueId()) || !isHoldingRightClick(player)) {
            return false;
        }
        Integer reopenTick = reopenTicks.get(player.getUniqueId());
        if (Objects.nonNull(reopenTick) && Bukkit.getCurrentTick() < reopenTick) {
            return false;
        }
        return canKeepGliding(player);
    }

    private static boolean isHoldingRightClick(Player player) {
        Integer lastRightClick = lastRightClickTicks.get(player.getUniqueId());
        return Objects.nonNull(lastRightClick) && Bukkit.getCurrentTick() - lastRightClick <= RelicUtils.HOLD_WINDOW_TICKS;
    }

    /**
     * Notes a jump, so the Glider opens once its holder is in the air and holds right-click.
     *
     * @param e The event.
     */
    public static void handleInput(PlayerInputEvent e) {
        if (e.getInput().isJump()) {
            jumpers.add(e.getPlayer().getUniqueId());
        }
    }

    /**
     * Notes a right-click on air or a block with the Glider, so the tick keeps it open while the click is held.
     *
     * @param e The event.
     */
    public static void handleInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        if (isGlider(e.getItem())) {
            noteRightClick(e.getPlayer());
        }
    }

    /**
     * Notes a right-click on an entity with the Glider, as a held click repeats on whatever the player looks at.
     *
     * @param e The event.
     */
    public static void handleInteractEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() == EquipmentSlot.HAND && isHolding(e.getPlayer())) {
            noteRightClick(e.getPlayer());
        }
    }

    private static void noteRightClick(Player player) {
        lastRightClickTicks.put(player.getUniqueId(), Bukkit.getCurrentTick());
    }

    /**
     * Stops firework rockets in the off-hand from boosting a player gliding on the Glider. Holding right-click keeps the
     * Glider open, so a held click would otherwise fire a rocket every few ticks.
     *
     * @param e The event.
     * @return True if the use of the rocket was cancelled.
     */
    public static boolean handleOffHandRocket(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.OFF_HAND || Objects.isNull(e.getItem()) || e.getItem().getType() != Material.FIREWORK_ROCKET) {
            return false;
        }
        if (!isGliding(e.getPlayer())) {
            return false;
        }

        e.setUseItemInHand(Event.Result.DENY);
        e.setUseInteractedBlock(Event.Result.DENY);
        return true;
    }

    /**
     * Keeps a player gliding on the Glider in the air. Without an Elytra the game would stop the glide every tick.
     *
     * @param e The event.
     */
    public static void handleGlideToggle(EntityToggleGlideEvent e) {
        if (e.isGliding() || !(e.getEntity() instanceof Player player) || !isGliding(player)) {
            return;
        }
        if (isAirborne(player) && canKeepGliding(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Folds the Glider of a gliding player who is hit by another player, a mob or a projectile, and keeps it shut for a
     * moment.
     *
     * @param e The event.
     */
    public static void handleHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player player) || !isGliding(player) || e.getFinalDamage() <= 0) {
            return;
        }
        if (!RelicConfig.getBoolean("Glider.EndOnHit") || isSelfInflicted(player, e.getDamager())) {
            return;
        }

        endGlide(player, true);
        reopenTicks.put(player.getUniqueId(), Bukkit.getCurrentTick() + RelicConfig.getInt("Glider.HitCooldownTicks"));
    }

    private static boolean isSelfInflicted(Player player, Entity damager) {
        if (damager.equals(player)) {
            return true;
        }
        return damager instanceof Projectile projectile && player.equals(projectile.getShooter());
    }

    /**
     * Starts a glide: the game is told the player glides, the Glider in their hand opens and the wings appear above
     * their back.
     */
    private static void startGlide(Player player) {
        player.setGliding(true);
        Glide glide = new Glide(player.getLocation().toVector(), player.getWorld().getUID());
        glides.put(player.getUniqueId(), glide);
        setMainHandState(player, OPEN_STATE);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_ELYTRA, 0.6F, 1.5F);
        if (!isVanished(player)) {
            glide.setWings(spawnWings(player));
        }
    }

    /**
     * Ends a player's glide on the Glider: the wings are removed, every open Glider they carry folds and, if the Glider
     * was what kept them in the air, they stop gliding.
     *
     * @param player The player.
     * @param isAudible True to play the folding sound.
     */
    private static void endGlide(Player player, boolean isAudible) {
        Glide glide = glides.remove(player.getUniqueId());
        if (Objects.isNull(glide)) {
            return;
        }

        glide.removeWings();
        // A swapped-out or departing inventory is not touched: the relic scan folds the Glider once it is back
        if (RelicUtils.isInventoryAvailable(player)) {
            closeAll(player);
        }
        if (player.isGliding() && !isChestGliding(player)) {
            player.setGliding(false);
        }
        if (isAudible) {
            player.getWorld().playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8F, 1.4F);
        }
    }

    /**
     * Ends the glide of a player who leaves, before their inventory is saved.
     *
     * @param player The player.
     */
    public static void handleQuit(Player player) {
        endGlide(player, false);
        reopenTicks.remove(player.getUniqueId());
        lastRightClickTicks.remove(player.getUniqueId());
        jumpers.remove(player.getUniqueId());
    }

    /**
     * Folds a Glider dropped while open, so it never lies on the ground as an empty model.
     *
     * @param item The item entity.
     */
    public static void handleItemSpawn(Item item) {
        ItemStack stack = item.getItemStack();
        if (isGlider(stack) && OPEN_STATE.equals(RelicItemFactory.getState(stack))) {
            ItemStack closed = stack.clone();
            RelicItemFactory.setState(closed, CLOSED_STATE);
            item.setItemStack(closed);
        }
    }

    /**
     * Folds every open Glider in the player's inventory that is not carrying them right now, such as one moved out of the
     * hand mid-glide. Called once a second by the relic scan.
     *
     * @param player The player.
     */
    public static void refreshItems(Player player) {
        if (isGliding(player)) {
            return;
        }
        closeAll(player);
    }

    private static void closeAll(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (isGlider(item) && OPEN_STATE.equals(RelicItemFactory.getState(item))) {
                ItemStack closed = item.clone();
                RelicItemFactory.setState(closed, CLOSED_STATE);
                inventory.setItem(slot, closed);
            }
        }
        ItemStack cursor = player.getItemOnCursor();
        if (isGlider(cursor) && OPEN_STATE.equals(RelicItemFactory.getState(cursor))) {
            ItemStack closed = cursor.clone();
            RelicItemFactory.setState(closed, CLOSED_STATE);
            player.setItemOnCursor(closed);
        }
    }

    private static void setMainHandState(Player player, String state) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (!isGlider(mainHand) || state.equals(RelicItemFactory.getState(mainHand))) {
            return;
        }
        ItemStack updated = mainHand.clone();
        RelicItemFactory.setState(updated, state);
        player.getInventory().setItemInMainHand(updated);
    }

    private static boolean isVanished(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        return Objects.nonNull(aranarthPlayer) && aranarthPlayer.isVanished();
    }

    private static void tick() {
        Iterator<Map.Entry<UUID, Glide>> iterator = glides.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Glide> entry = iterator.next();
            if (Objects.isNull(Bukkit.getPlayer(entry.getKey()))) {
                entry.getValue().removeWings();
                iterator.remove();
            }
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            // A jump pressed on the ground still counts while it lifts the player off
            if (!isAirborne(player) && !player.getCurrentInput().isJump()) {
                jumpers.remove(player.getUniqueId());
            }
            Glide glide = glides.get(player.getUniqueId());
            if (Objects.nonNull(glide)) {
                updateGlide(player, glide);
            } else if (isHolding(player) && canStartGliding(player)) {
                startGlide(player);
            }
        }
    }

    /**
     * Moves a glide on by a tick: ends it once the player landed, let go of right-click or of the Glider, uses durability
     * every second and moves the wings.
     */
    private static void updateGlide(Player player, Glide glide) {
        if (!player.isGliding() || !player.isValid() || !canKeepGliding(player) || !isHoldingRightClick(player)) {
            endGlide(player, player.isValid());
            return;
        }

        glide.addTick();
        if (glide.getTicks() % TICKS_PER_SECOND == 0) {
            useDurability(player);
            if (!canKeepGliding(player)) {
                endGlide(player, true);
                return;
            }
        }
        setMainHandState(player, OPEN_STATE);
        updateWings(player, glide);
    }

    /**
     * Uses a second's worth of durability, never the last point, so gliding wears the Glider down like an Elytra but
     * never destroys it.
     */
    private static void useDurability(Player player) {
        int perSecond = RelicConfig.getInt("Glider.DurabilityPerSecond");
        int spare = getDurabilityLeft(player.getInventory().getItemInMainHand()) - 1;
        int amount = Math.min(perSecond, spare);
        if (amount > 0) {
            player.damageItemStack(EquipmentSlot.HAND, amount);
        }
    }

    /**
     * Moves the wings above the player's back, turning them with the player's body, and brings them back if they were
     * lost, hidden by a vanish or left in another world.
     */
    private static void updateWings(Player player, Glide glide) {
        Location location = player.getLocation();
        Vector position = location.toVector();
        boolean isSameWorld = player.getWorld().getUID().equals(glide.getWorldUid());
        Vector moved = isSameWorld ? position.clone().subtract(glide.getLastPosition()) : new Vector();
        glide.setLastPosition(position, player.getWorld().getUID());

        ItemDisplay wings = glide.getWings();
        if (isVanished(player)) {
            glide.removeWings();
            return;
        }
        if (Objects.isNull(wings) || !wings.isValid() || !isSameWorld) {
            glide.removeWings();
            glide.setWings(spawnWings(player));
            return;
        }

        Location target = location.clone().add(moved.multiply(RelicConfig.getDouble("Glider.Wings.LeadTicks")));
        target.setYaw(0F);
        target.setPitch(0F);
        wings.teleport(target);
        wings.setInterpolationDelay(0);
        wings.setTransformation(getWingsTransformation(location));
    }

    /**
     * Spawns the display entity that shows the open glider above the player's back.
     */
    private static ItemDisplay spawnWings(Player player) {
        Location location = player.getLocation();
        // Display entities turn with their location, so the wings' turn comes from their transformation alone
        Location spawnAt = location.clone();
        spawnAt.setYaw(0F);
        spawnAt.setPitch(0F);
        ItemDisplay wings = player.getWorld().spawn(spawnAt, ItemDisplay.class, spawned -> {
            spawned.setPersistent(false);
            spawned.setItemStack(createWingsItem());
            spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            spawned.setTeleportDuration(1);
            spawned.setInterpolationDuration(1);
            spawned.setTransformation(getWingsTransformation(location));
        });
        if (!RelicConfig.getBoolean("Glider.Wings.ShowToSelf")) {
            player.hideEntity(AranarthCore.getInstance(), wings);
        }
        return wings;
    }

    /**
     * Creates the item the wings display shows. It is never given to anyone.
     */
    private static ItemStack createWingsItem() {
        ItemStack item = new ItemStack(Material.STICK, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), "relic_" + RelicType.GLIDER.getId()));
        CustomModelDataComponent modelData = meta.getCustomModelDataComponent();
        modelData.setStrings(List.of(WINGS_STATE));
        meta.setCustomModelDataComponent(modelData);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Provides the transformation that lays the wings model (nose towards -z, fabric facing +y) over the back of a player
     * gliding along their look direction, its nose raised by {@code Wings.Tilt} so the tail leans down towards the heels.
     * A gliding player's body runs from their feet along the look direction, with their back facing away from it towards
     * the sky.
     */
    private static Transformation getWingsTransformation(Location location) {
        double yaw = Math.toRadians(location.getYaw());
        double pitch = Math.toRadians(location.getPitch());
        Vector horizontal = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        // Pitch is positive looking down
        Vector forward = horizontal.clone().multiply(Math.cos(pitch)).setY(-Math.sin(pitch));
        Vector back = horizontal.clone().multiply(Math.sin(pitch)).setY(Math.cos(pitch));
        Vector side = forward.clone().crossProduct(back);

        // The tilt turns the wings round the side axis, nose away from the back
        double tilt = Math.toRadians(RelicConfig.getDouble("Glider.Wings.Tilt"));
        Vector noseDirection = forward.clone().multiply(Math.cos(tilt)).add(back.clone().multiply(Math.sin(tilt)));
        Vector fabricUp = back.clone().multiply(Math.cos(tilt)).subtract(forward.clone().multiply(Math.sin(tilt)));
        Matrix3f basis = new Matrix3f(
                (float) side.getX(), (float) side.getY(), (float) side.getZ(),
                (float) fabricUp.getX(), (float) fabricUp.getY(), (float) fabricUp.getZ(),
                (float) -noseDirection.getX(), (float) -noseDirection.getY(), (float) -noseDirection.getZ());
        Quaternionf rotation = new Quaternionf().setFromNormalized(basis);

        Vector offset = forward.clone().multiply(RelicConfig.getDouble("Glider.Wings.Forward"))
                .add(back.clone().multiply(RelicConfig.getDouble("Glider.Wings.Up")));
        float scale = (float) RelicConfig.getDouble("Glider.Wings.Scale");
        return new Transformation(new Vector3f((float) offset.getX(), (float) offset.getY(), (float) offset.getZ()), rotation,
                new Vector3f(scale, scale, scale), new Quaternionf());
    }

    /**
     * Stores one player's glide on the Glider: how long it has lasted, the wings shown above their back and where they
     * were last tick.
     */
    private static class Glide {

        private int ticks;
        private ItemDisplay wings;
        private Vector lastPosition;
        private UUID worldUid;

        private Glide(Vector lastPosition, UUID worldUid) {
            this.lastPosition = lastPosition;
            this.worldUid = worldUid;
        }

        private void addTick() {
            ticks++;
        }

        private void removeWings() {
            if (Objects.nonNull(wings)) {
                wings.remove();
                wings = null;
            }
        }

        private void setLastPosition(Vector lastPosition, UUID worldUid) {
            this.lastPosition = lastPosition;
            this.worldUid = worldUid;
        }

        private int getTicks() {
            return ticks;
        }

        private ItemDisplay getWings() {
            return wings;
        }

        private void setWings(ItemDisplay wings) {
            this.wings = wings;
        }

        private Vector getLastPosition() {
            return lastPosition;
        }

        private UUID getWorldUid() {
            return worldUid;
        }
    }
}
