package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.items.relic.RelicItemFactory;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.SwingAnimation;
import io.papermc.paper.datacomponent.item.UseCooldown;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Allay;
import org.bukkit.entity.Animals;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Boss;
import org.bukkit.entity.ComplexEntityPart;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HappyGhast;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowman;
import org.bukkit.entity.Steerable;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.WaterMob;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MainHand;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.inventory.meta.components.UseCooldownComponent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Handles the powers of Jet's Hook Swords, held as a pair with the mirrored twin in the off-hand: left-click swings the
 * off-hand sword and right-click the main-hand one, each on its own cooldown; the same clicks hook a block with that hand's
 * sword to hang from and climb hand over hand, a hook pull yanks a target closer and the pair climbs up trees.
 */
public class HookSwordsRelicUtils {

    /** The model state of the Hook Swords, its default. */
    public static final String NORMAL_STATE = "normal";
    /** The model state of the Hook Swords while the main-hand sword is hooked into a block: the hand is empty. */
    public static final String HOOKED_STATE = "hooked";
    /** Blocks between the top of a hanging player's head and the hook, so the hilts of the hooked swords are above them. */
    private static final double HANG_GAP = 1.0;
    /** Blocks between a hanging player's body and the wall they hang against. */
    private static final double WALL_GAP = 0.05;
    /** A player pulled onto a ledge lets go once they are this close to standing on it. */
    private static final double ARRIVE_DISTANCE = 0.1;
    /** A player pulled onto a ledge lets go after this many ticks even if something stopped them short of it. */
    private static final int LEDGE_MAX_TICKS = 40;
    /** How many blocks above a hooked block are checked for a ledge to climb onto when a hanging player jumps. */
    private static final int LEDGE_SEARCH_BLOCKS = 3;
    /** A hanging player this far from where they hang was moved away, such as by a teleport, so they let go. */
    private static final double LET_GO_DISTANCE = 8.0;
    /** Shrinks the box checked for room at a hanging spot, so touching a wall does not count as being inside it. */
    private static final double ROOM_MARGIN = 0.01;
    /**
     * Added to a player's attack speed while they hold the pair, so the game's own swing recharge never applies: each
     * sword has its own cooldown instead, shown on its slot.
     */
    private static final double PAIR_ATTACK_SPEED_BONUS = 100.0;
    /**
     * Where the tip of the hook sits in the sword model, in blocks from its centre, as an item display shows it: turned
     * half round, so right of the blade, near the top.
     */
    private static final Vector3f HOOK_TIP = new Vector3f(0.2F, 0.86F, 0F);
    /** How deep the tip of a hooked sword sinks into its block, in blocks. */
    private static final float HOOK_DEPTH = 0.06F;
    /** How far a hook display is lifted off the block, so it takes its light from the air in front of the block. */
    private static final double DISPLAY_LIFT = 0.01;
    /** How far each hooked sword is shown to the side of the hanging player's middle, the main hand's on its own side. */
    private static final double HOOK_SPREAD = 0.3;
    /** The furthest a hooked sword's display is moved sideways from where it caught, so it stays on its block. */
    private static final double MAX_SPREAD_SHIFT = 0.4;
    /**
     * Ticks the relic's own (unseen) left-click swing lasts. Kept to one tick, as a swing cannot start while another is in
     * its first half, which would hide the off-hand swing shown in its place.
     */
    private static final int HIDDEN_SWING_TICKS = 1;
    /** The hook pull never goes slower than this share of its full speed, however close the target. */
    private static final double MIN_SPEED_SHARE = 0.45;
    /** How far a climber's box reaches past its sides when looking for a trunk or leaves to climb. */
    private static final double CLIMB_REACH = 0.08;
    /** The top and bottom of a climber's box are trimmed by this much, so the ground and the ceiling do not count. */
    private static final double CLIMB_TRIM = 0.1;
    /** Blocks between two particles of the line drawn to the hook point. */
    private static final double LINE_STEP = 0.5;

    /** Player UUID - the swords they have hooked into blocks and where they hang. */
    private static final Map<UUID, Hang> hangs = new HashMap<>();
    /** Player UUID - the server tick from which they may hook a block again. */
    private static final Map<UUID, Integer> hookReadyTicks = new HashMap<>();
    /** Player UUID - the server tick from which they may pull again. */
    private static final Map<UUID, Integer> pullReadyTicks = new HashMap<>();
    /** Player UUID - the server tick of their last off-hand (left-click) swing that hit, whose sweep may still follow. */
    private static final Map<UUID, Integer> offHandSwingTicks = new HashMap<>();
    /** The cooldown group of the off-hand twin, so the off-hand sword's cooldown greys out the twin alone. */
    private static NamespacedKey twinCooldownGroup;
    /** The cooldown group of the relic itself, so the main-hand sword's cooldown greys out the relic alone. */
    private static NamespacedKey relicCooldownGroup;
    /** Marks a player whose gravity the hooks turned off, so it is turned back on even after a crash. */
    private static NamespacedKey hangingKey;
    private static NamespacedKey attackSpeedKey;
    /** True while a main-hand swing deals its damage, so its hit is not taken for an off-hand swing. */
    private static boolean isStriking;
    private static BukkitTask tickTask;

    /**
     * Starts the tick that holds hanging players in place and lets holders climb trees.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        twinCooldownGroup = new NamespacedKey(plugin, "relic_hooks_twin");
        relicCooldownGroup = new NamespacedKey(plugin, "relic_hooks");
        hangingKey = new NamespacedKey(plugin, "relic_hooks_hanging");
        attackSpeedKey = new NamespacedKey(plugin, "relic_hooks_attack_speed");
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
        }
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, HookSwordsRelicUtils::tick, 1L, 1L);
    }

    /**
     * Lets every hanging player go and takes the pair's attack speed away, before the inventories are saved.
     */
    public static void disable() {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
            tickTask = null;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            Hang hang = hangs.get(player.getUniqueId());
            if (Objects.nonNull(hang)) {
                letGo(player, hang);
            }
            removeFastSwing(player);
        }
        hangs.clear();
        hookReadyTicks.clear();
        pullReadyTicks.clear();
        offHandSwingTicks.clear();
    }

    /**
     * Determines if the item is the Hook Swords relic.
     *
     * @param item The item.
     * @return True if the item is the Hook Swords.
     */
    public static boolean isHookSwords(ItemStack item) {
        return RelicUtils.isRelic(item) && RelicUtils.getRelicType(item) == RelicType.HOOKS;
    }

    /**
     * Determines if the player holds the Hook Swords as a pair: the relic in the selected slot and its twin in the
     * off-hand.
     *
     * @param player The player.
     * @return True if the pair is complete.
     */
    public static boolean isHolding(Player player) {
        return RelicTwinUtils.isHoldingPair(player, RelicType.HOOKS);
    }

    /**
     * Determines if the player can use the powers of the Hook Swords right now: they hold the pair in a relic world, in
     * Survival or Adventure mode, and are not stunned.
     *
     * @param player The player.
     * @return True if the powers work.
     */
    public static boolean canUsePowers(Player player) {
        GameMode gameMode = player.getGameMode();
        if (gameMode != GameMode.SURVIVAL && gameMode != GameMode.ADVENTURE) {
            return false;
        }
        return isHolding(player) && RelicUtils.isRelicWorld(player.getWorld().getName()) && RelicUtils.isInventoryAvailable(player)
                && !GauntletRelicUtils.isStunned(player.getUniqueId());
    }

    /**
     * Gives the relic item what its swings need: no swing of its own on a left-click, as that click swings the off-hand
     * sword, and its own cooldown group, so the main-hand sword's cooldown greys out the relic and no other sword.
     *
     * @param item The Hook Swords relic item.
     */
    public static void applyRelicComponents(ItemStack item) {
        if (Objects.isNull(relicCooldownGroup)) {
            return;
        }
        item.setData(DataComponentTypes.ATTACK_ANIMATION, SwingAnimation.swingAnimation().type(SwingAnimation.Animation.NONE)
                .duration(HIDDEN_SWING_TICKS).build());
        item.setData(DataComponentTypes.USE_COOLDOWN, UseCooldown.useCooldown(getSwingCooldownTicks() / 20F).cooldownGroup(relicCooldownGroup)
                .build());
    }

    private static boolean hasRelicComponents(ItemStack item) {
        SwingAnimation attackAnimation = item.getData(DataComponentTypes.ATTACK_ANIMATION);
        return Objects.nonNull(attackAnimation) && attackAnimation.duration() == HIDDEN_SWING_TICKS && item.hasData(DataComponentTypes.USE_COOLDOWN);
    }

    /**
     * Gives the off-hand twin its own cooldown group, so the cooldown of an off-hand swing greys out the twin and never the
     * relic in the main hand.
     *
     * @param meta The meta of the twin being created.
     */
    public static void applyTwinCooldownGroup(ItemMeta meta) {
        if (Objects.isNull(twinCooldownGroup)) {
            return;
        }
        UseCooldownComponent cooldown = meta.getUseCooldown();
        cooldown.setCooldownSeconds(getSwingCooldownTicks() / 20F);
        cooldown.setCooldownGroup(twinCooldownGroup);
        meta.setUseCooldown(cooldown);
    }

    /**
     * Provides the ticks between two swings of one sword, from the relic's attack speed.
     */
    private static int getSwingCooldownTicks() {
        return Math.max(1, (int) Math.round(20 / RelicConfig.getDouble("HookSwords.AttackSpeed")));
    }

    /**
     * Gives a player holding the pair an attack speed so high that the game's swing recharge never applies, as each sword
     * keeps its own cooldown, and takes it away from everyone else. Called by the twin sync.
     *
     * @param player The player.
     */
    public static void syncFastSwing(Player player) {
        AttributeInstance instance = player.getAttribute(Attribute.ATTACK_SPEED);
        if (Objects.isNull(instance) || Objects.isNull(attackSpeedKey)) {
            return;
        }
        boolean hasModifier = Objects.nonNull(instance.getModifier(attackSpeedKey));
        boolean isWanted = canUsePowers(player);
        if (isWanted && !hasModifier) {
            // Transient, so it can never be saved onto a player if the server stops while they hold the pair
            instance.addTransientModifier(new AttributeModifier(attackSpeedKey, PAIR_ATTACK_SPEED_BONUS, AttributeModifier.Operation.ADD_NUMBER,
                    EquipmentSlotGroup.ANY));
        } else if (!isWanted && hasModifier) {
            instance.removeModifier(attackSpeedKey);
        }
    }

    private static void removeFastSwing(Player player) {
        AttributeInstance instance = player.getAttribute(Attribute.ATTACK_SPEED);
        if (Objects.nonNull(instance) && Objects.nonNull(attackSpeedKey)) {
            instance.removeModifier(attackSpeedKey);
        }
    }

    /**
     * Swings the off-hand arm instead of the main-hand one when a player holding the pair left-clicks, as a left-click
     * swings the off-hand sword. The relic shows no swing of its own, so a relic held without its twin swings the main
     * hand here instead. The game's own swing is cancelled, as it would block the one shown in its place. Every swing,
     * hit or miss, puts the off-hand sword on its cooldown, shown on its slot, and a sword still cooling down does not
     * swing.
     *
     * @param e The event.
     */
    public static void handleArmSwing(PlayerArmSwingEvent e) {
        Player player = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || !isHookSwords(player.getInventory().getItemInMainHand())) {
            return;
        }
        e.setCancelled(true);
        if (!canUsePowers(player)) {
            player.swingMainHand();
            return;
        }

        // A hit is handled before its swing, so a swing in the same tick as a landed hit is that hit's own
        UUID uuid = player.getUniqueId();
        int currentTick = Bukkit.getCurrentTick();
        if (!Objects.equals(offHandSwingTicks.get(uuid), currentTick)) {
            ItemStack twin = player.getInventory().getItemInOffHand();
            if (player.hasCooldown(twin)) {
                return;
            }
            player.setCooldown(twin, getSwingCooldownTicks());
            offHandSwingTicks.put(uuid, currentTick);
        }
        player.swingOffHand();
    }

    /**
     * Treats a left-click hit by a player holding the pair as a swing of the off-hand sword: it only lands while that
     * sword is off cooldown, then puts it on cooldown. A sweep only follows a swing that landed in the same tick.
     *
     * @param e The event.
     */
    public static void handleAttack(EntityDamageByEntityEvent e) {
        if (isStriking || !(e.getDamager() instanceof Player player) || !canUsePowers(player)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        int currentTick = Bukkit.getCurrentTick();
        if (e.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) {
            if (!Objects.equals(offHandSwingTicks.get(uuid), currentTick)) {
                e.setCancelled(true);
            }
            return;
        }
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            return;
        }

        ItemStack twin = player.getInventory().getItemInOffHand();
        if (player.hasCooldown(twin) && !Objects.equals(offHandSwingTicks.get(uuid), currentTick)) {
            e.setCancelled(true);
            return;
        }
        player.setCooldown(twin, getSwingCooldownTicks());
        offHandSwingTicks.put(uuid, currentTick);
    }

    /**
     * Lets the other sword's next swing land in full after an off-hand (left-click) hit, once the hit is certain to go
     * through.
     *
     * @param e The event.
     */
    public static void handleHitMonitor(EntityDamageByEntityEvent e) {
        if (e.isCancelled() || isStriking || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || !(e.getDamager() instanceof Player player)) {
            return;
        }
        if (e.getEntity() instanceof LivingEntity target && canUsePowers(player)) {
            clearHitImmunity(target);
        }
    }

    /**
     * Clears the short immunity a hit leaves on its target, on the next tick, so a swing of the other sword soon after is
     * not cut down to nothing. Each sword's own cooldown still limits how often it can swing.
     */
    private static void clearHitImmunity(LivingEntity target) {
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            if (target.isValid()) {
                target.setNoDamageTicks(0);
            }
        });
    }

    /**
     * Hooks the block a player clicks with the pair, using the sword of the clicking hand: right-click for the main hand,
     * left-click for the off-hand. Sneak + right-click pulls the target the player looks at instead, and sneak + left-click
     * mines as usual. Right-clicking a block that can be used (a door, a chest) uses the block instead.
     *
     * @param e The event.
     */
    public static void handleInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !isHookSwords(e.getItem())) {
            return;
        }
        Player player = e.getPlayer();
        Block clicked = e.getClickedBlock();
        if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
            if (!player.isSneaking() && Objects.nonNull(clicked) && canUsePowers(player)
                    && hook(player, EquipmentSlot.OFF_HAND, clicked, e.getBlockFace(), e.getInteractionPoint())) {
                e.setCancelled(true);
            }
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (Objects.nonNull(clicked) && clicked.getType().isInteractable() && !player.isSneaking()) {
            return;
        }
        if (!isHolding(player)) {
            if (!player.getInventory().getItemInOffHand().isEmpty() && !RelicTwinUtils.isTwin(player.getInventory().getItemInOffHand())) {
                RelicTwinUtils.sendOffHandNeeded(player, RelicType.HOOKS);
            }
            return;
        }
        if (!canUsePowers(player)) {
            return;
        }

        if (player.isSneaking()) {
            e.setCancelled(true);
            LivingEntity target = findPullTarget(player);
            if (Objects.nonNull(target)) {
                pull(player, target);
            }
            return;
        }
        // The hooks only catch a block the player actually clicked, never one far off in the air
        if (Objects.nonNull(clicked) && hook(player, EquipmentSlot.HAND, clicked, e.getBlockFace(), e.getInteractionPoint())) {
            e.setCancelled(true);
            return;
        }
        // A right-click that catches nothing still swings the main-hand sword, as a left-click does the off-hand one
        ItemStack relic = player.getInventory().getItemInMainHand();
        if (!player.hasCooldown(relic)) {
            player.setCooldown(relic, getSwingCooldownTicks());
            player.swingMainHand();
        }
    }

    /**
     * Knocks a hooked player off the wall when they are hurt, and keeps the hooks from catching again for a moment so
     * they fall.
     *
     * @param e The event.
     */
    public static void handleDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player) || e.getFinalDamage() <= 0) {
            return;
        }
        UUID uuid = player.getUniqueId();
        Hang hang = hangs.remove(uuid);
        if (Objects.isNull(hang)) {
            return;
        }

        letGo(player, hang);
        hookReadyTicks.put(uuid, Bukkit.getCurrentTick() + RelicConfig.getInt("HookSwords.Hook.KnockOffCooldownTicks"));
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_CHAIN_BREAK, 0.8F, 1.2F);
    }

    /**
     * Swings the main-hand sword at the foe a player right-clicks with the pair, or pulls the entity they right-click while
     * sneaking. A player's own pets are left alone, so their food inventory still opens.
     *
     * @param e The event.
     * @return True if the click was used for a swing or a pull.
     */
    public static boolean handleInteractEntity(PlayerInteractEntityEvent e) {
        Player player = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || !canUsePowers(player)) {
            return false;
        }
        Entity clicked = e.getRightClicked();
        if (clicked instanceof ComplexEntityPart part) {
            clicked = part.getParent();
        }
        if (!(clicked instanceof LivingEntity target)) {
            return false;
        }

        if (player.isSneaking()) {
            if (!isPullable(player, target)) {
                return false;
            }
            e.setCancelled(true);
            pull(player, target);
            return true;
        }
        if (!isStrikeable(player, target)) {
            return false;
        }
        e.setCancelled(true);
        strike(player, target);
        return true;
    }

    /**
     * Determines if a right-click on the target swings the main-hand sword at it: a player or any mob, the same as a
     * left-click. Villagers, allays, pets, mounts and Dominion Defenders keep their usual right-click unless they are
     * after the player.
     */
    private static boolean isStrikeable(Player player, LivingEntity target) {
        if (target.equals(player) || target instanceof ArmorStand || target.isDead() || DefenderUtils.isDefender(target.getUniqueId())) {
            return false;
        }
        if (target instanceof Player targetPlayer) {
            return targetPlayer.getGameMode() != GameMode.CREATIVE && targetPlayer.getGameMode() != GameMode.SPECTATOR;
        }
        if (!(target instanceof Mob mob)) {
            return false;
        }
        if (target instanceof Enemy || player.equals(mob.getTarget())) {
            return true;
        }
        if (target instanceof AbstractVillager || target instanceof Allay || target instanceof AbstractHorse || target instanceof HappyGhast) {
            return false;
        }
        if (target instanceof Tameable tameable && tameable.isTamed()) {
            return false;
        }
        return !(target instanceof Steerable steerable && steerable.hasSaddle());
    }

    /**
     * Swings the main-hand sword at the target as hard as a full left-click swing (the relic's damage enchantments
     * included), then greys out the relic until it can swing again. The hit is a real player attack, so every protection
     * and every hit effect applies.
     */
    private static void strike(Player player, LivingEntity target) {
        ItemStack relic = player.getInventory().getItemInMainHand();
        if (player.hasCooldown(relic)) {
            return;
        }
        player.swingMainHand();

        AttributeInstance attackDamage = player.getAttribute(Attribute.ATTACK_DAMAGE);
        double damage = Objects.isNull(attackDamage) ? RelicConfig.getDouble("HookSwords.AttackDamage") : attackDamage.getValue();
        damage += getEnchantmentDamage(relic, target);
        double healthBefore = target.getHealth() + target.getAbsorptionAmount();
        player.setCooldown(relic, getSwingCooldownTicks());
        DamageSource source = DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(player).withDirectEntity(player).build();
        isStriking = true;
        try {
            target.damage(damage, source);
        } finally {
            isStriking = false;
        }
        if (target.isDead() || target.getHealth() + target.getAbsorptionAmount() < healthBefore) {
            clearHitImmunity(target);
            // A swing dealt by the plugin does not wear the weapon on its own, as a left-click hit does
            player.damageItemStack(EquipmentSlot.HAND, 1);
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
        } else {
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_NODAMAGE, 1.0F, 1.0F);
        }
    }

    /**
     * Provides the extra damage the relic's Sharpness, Smite and Bane of Arthropods add to a hit on the target, the same
     * as the game adds to a left-click swing, which a swing dealt by the plugin does not get on its own.
     */
    private static double getEnchantmentDamage(ItemStack relic, LivingEntity target) {
        double bonus = 0;
        int sharpness = relic.getEnchantmentLevel(Enchantment.SHARPNESS);
        if (sharpness > 0) {
            bonus += 0.5 * sharpness + 0.5;
        }
        if (Tag.ENTITY_TYPES_SENSITIVE_TO_SMITE.isTagged(target.getType())) {
            bonus += 2.5 * relic.getEnchantmentLevel(Enchantment.SMITE);
        }
        if (Tag.ENTITY_TYPES_SENSITIVE_TO_BANE_OF_ARTHROPODS.isTagged(target.getType())) {
            bonus += 2.5 * relic.getEnchantmentLevel(Enchantment.BANE_OF_ARTHROPODS);
        }
        return bonus;
    }

    /**
     * Hooks the clicked block with one hand's sword and pulls the player to hang beneath the hook, or up onto the block
     * when its top was clicked. A first hook must be above the player's eyes; while hanging, only a block within reach of
     * the latest hook can be caught, so a cliff is climbed one hook length at a time.
     *
     * @return True if the click was used by the hooks, even if they found no hold, so a left-click does not mine.
     */
    private static boolean hook(Player player, EquipmentSlot hand, Block block, BlockFace face, Location interactionPoint) {
        if (player.isInsideVehicle() || player.isFlying() || player.isGliding() || player.isRiptiding() || player.isSwimming()) {
            return false;
        }
        if (!block.isCollidable() || Objects.isNull(face)) {
            return false;
        }
        UUID uuid = player.getUniqueId();
        Vector hookPoint = Objects.nonNull(interactionPoint) ? interactionPoint.toVector()
                : block.getLocation().toVector().add(new Vector(0.5, 0.5, 0.5)).add(face.getDirection().multiply(0.5));
        Hang hang = hangs.get(uuid);
        if (Objects.isNull(hang) && hookPoint.getY() <= player.getEyeLocation().getY()) {
            return false;
        }
        if (Objects.nonNull(hang) && hand == hang.getLatestHand()) {
            // Climbing is hand over hand: the sword that caught last holds on until the other one has caught
            player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_HIT, 0.6F, 0.6F);
            return true;
        }
        int currentTick = Bukkit.getCurrentTick();
        Integer readyTick = hookReadyTicks.get(uuid);
        if (Objects.nonNull(readyTick) && currentTick < readyTick) {
            return true;
        }
        double reach = RelicConfig.getDouble("HookSwords.Hook.Reach");
        if (Objects.nonNull(hang) && hang.getLatestHook().getPoint().distance(hookPoint) > reach) {
            player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_HIT, 0.6F, 0.6F);
            return true;
        }
        boolean isLedge = face == BlockFace.UP;
        Vector anchor = findAnchor(player, block, face, hookPoint, Objects.isNull(hang));
        if (Objects.isNull(anchor)) {
            player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_HIT, 0.6F, 0.6F);
            return true;
        }

        hookReadyTicks.put(uuid, currentTick + RelicConfig.getInt("HookSwords.Hook.CooldownTicks"));
        if (Objects.isNull(hang)) {
            // Hanging needs no gravity, and the mark turns it back on even if the server stops before they let go
            player.setGravity(false);
            player.getPersistentDataContainer().set(hangingKey, PersistentDataType.BOOLEAN, true);
            hang = new Hang(player.getWorld());
            hangs.put(uuid, hang);
        }
        Vector out = getOutDirection(player, face, hookPoint);
        Hook hook = new Hook(block, face, hookPoint, out, spawnHookDisplay(block, face, hookPoint, out));
        hang.setHook(hand, hook);
        // A sword left further behind than a hook length comes loose and returns to its hand
        EquipmentSlot otherHand = hand == EquipmentSlot.HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND;
        Hook otherHook = hang.getHook(otherHand);
        if (Objects.nonNull(otherHook) && otherHook.getPoint().distance(hookPoint) > reach) {
            hang.removeHook(otherHand);
        }
        hang.setAnchor(anchor, isLedge, currentTick);
        placeHookDisplays(player, hang);
        player.setFallDistance(0F);
        if (hand == EquipmentSlot.HAND) {
            // A right-click hook is a swing of the main-hand sword, so it cools down like one, as a left-click hook does
            player.setCooldown(player.getInventory().getItemInMainHand(), getSwingCooldownTicks());
            player.swingMainHand();
        }
        setMainHandState(player, hang.hasHook(EquipmentSlot.HAND) ? HOOKED_STATE : NORMAL_STATE);
        drawLine(player.getWorld(), player.getEyeLocation().toVector(), hookPoint);
        player.getWorld().playSound(hookPoint.toLocation(player.getWorld()), Sound.ITEM_TRIDENT_HIT_GROUND, 0.6F, 1.4F);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_CHAIN_STEP, 0.8F, 1.2F);
        return true;
    }

    /**
     * Finds where the player's feet go when they hook the block: standing on its top for a ledge, otherwise hanging just
     * off the wall (or straight under a ceiling) with the hilts of the swords above their head. A first hook too low to
     * hang from leaves the player standing where they are.
     *
     * @return The spot, or null if the player has no room there.
     */
    private static Vector findAnchor(Player player, Block block, BlockFace face, Vector hookPoint, boolean mayStand) {
        double halfWidth = player.getWidth() / 2;
        Vector anchor;
        if (face == BlockFace.UP) {
            BoundingBox top = block.getBoundingBox();
            // Kept far enough in from the edges that the player stands on the block rather than beside it
            double x = Math.max(top.getMinX() + halfWidth, Math.min(top.getMaxX() - halfWidth, hookPoint.getX()));
            double z = Math.max(top.getMinZ() + halfWidth, Math.min(top.getMaxZ() - halfWidth, hookPoint.getZ()));
            anchor = new Vector(x, top.getMaxY(), z);
        } else {
            anchor = hookPoint.clone();
            if (face != BlockFace.DOWN) {
                anchor.add(face.getDirection().multiply(halfWidth + WALL_GAP));
            }
            anchor.setY(hookPoint.getY() - player.getHeight() - HANG_GAP);
        }

        if (hasRoom(player, anchor)) {
            return anchor;
        }
        double feetY = player.getLocation().getY();
        if (mayStand && face != BlockFace.UP && anchor.getY() < feetY) {
            anchor.setY(feetY);
            if (hasRoom(player, anchor)) {
                return anchor;
            }
        }
        return null;
    }

    private static boolean hasRoom(Player player, Vector feet) {
        double halfWidth = player.getWidth() / 2;
        BoundingBox room = new BoundingBox(feet.getX() - halfWidth, feet.getY(), feet.getZ() - halfWidth,
                feet.getX() + halfWidth, feet.getY() + player.getHeight(), feet.getZ() + halfWidth).expand(-ROOM_MARGIN);
        return !player.getWorld().hasCollisionsIn(room);
    }

    /**
     * Finds the top a hanging player can climb onto when they jump: the first block at or above one of their hooked blocks,
     * at most {@code LEDGE_SEARCH_BLOCKS} up, with room to stand on it. The latest hook is tried first.
     *
     * @return Where the player's feet go, or null if there is no such ledge.
     */
    private static Vector findLedge(Player player, Hang hang) {
        List<Hook> hooks = new ArrayList<>();
        hooks.add(hang.getLatestHook());
        for (Hook hook : hang.getHooks()) {
            if (!hooks.contains(hook)) {
                hooks.add(hook);
            }
        }
        Vector feet = player.getLocation().toVector();
        for (Hook hook : hooks) {
            Block candidate = hook.getBlock();
            for (int i = 0; i < LEDGE_SEARCH_BLOCKS && candidate.isCollidable(); i++) {
                // Stepping straight over the edge closest to the player
                Vector ledge = findAnchor(player, candidate, BlockFace.UP, feet, false);
                if (Objects.nonNull(ledge)) {
                    return ledge;
                }
                candidate = candidate.getRelative(BlockFace.UP);
            }
        }
        return null;
    }

    /**
     * Provides the side of a hooked sword that faces away from its block: out of a wall, or towards the player on a ceiling
     * or a top. The hook curls the other way, into the block.
     */
    private static Vector getOutDirection(Player player, BlockFace face, Vector hookPoint) {
        if (face != BlockFace.UP && face != BlockFace.DOWN) {
            return face.getDirection();
        }
        Vector out = player.getLocation().toVector().subtract(hookPoint).setY(0);
        if (out.lengthSquared() < 1.0E-4) {
            out = player.getLocation().getDirection().setY(0).multiply(-1);
        }
        if (out.lengthSquared() < 1.0E-4) {
            out = new Vector(1, 0, 0);
        }
        return out.normalize();
    }

    /**
     * Shows a hooked sword at its hook point: hanging down from the hook, the tip of the hook in the block, so the holder
     * and everyone near can see where the swords are caught.
     */
    private static ItemDisplay spawnHookDisplay(Block block, BlockFace face, Vector hookPoint, Vector out) {
        // The hook curls into the block, with the blade hanging just in front of it
        Vector inward = out.clone().multiply(-1);
        Vector up = new Vector(0, 1, 0);
        Vector side = inward.clone().crossProduct(up);
        Matrix3f basis = new Matrix3f(
                (float) inward.getX(), (float) inward.getY(), (float) inward.getZ(),
                (float) up.getX(), (float) up.getY(), (float) up.getZ(),
                (float) side.getX(), (float) side.getY(), (float) side.getZ());
        Quaternionf rotation = new Quaternionf().setFromNormalized(basis);
        // Moves the model so the tip of its hook sits on the hook point, sunk a little into the block
        Vector3f translation = basis.transform(new Vector3f(HOOK_TIP)).negate()
                .add(new Vector3f((float) inward.getX(), (float) inward.getY(), (float) inward.getZ()).mul(HOOK_DEPTH));
        if (face == BlockFace.DOWN) {
            // The top of the sword would poke into the ceiling above its tip
            translation.add(0F, -0.25F, 0F);
        }

        Location spawnAt = hookPoint.clone().add(face.getDirection().multiply(DISPLAY_LIFT)).toLocation(block.getWorld());
        Transformation transformation = new Transformation(translation, rotation, new Vector3f(1F, 1F, 1F), new Quaternionf());
        return block.getWorld().spawn(spawnAt, ItemDisplay.class, spawned -> {
            spawned.setPersistent(false);
            spawned.setItemStack(createHookDisplayItem());
            spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            spawned.setTransformation(transformation);
        });
    }

    /**
     * Moves each hooked sword's display to its own side of the hanging player, keeping its height and the block it is in,
     * so the main-hand sword shows on the main-hand side and the off-hand sword on the other, whichever spot was clicked.
     */
    private static void placeHookDisplays(Player player, Hang hang) {
        boolean isRightHanded = player.getMainHand() == MainHand.RIGHT;
        Vector middle = hang.getAnchor();
        for (EquipmentSlot hand : List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND)) {
            Hook hook = hang.getHook(hand);
            if (Objects.isNull(hook) || !hook.getDisplay().isValid()) {
                continue;
            }
            // The player's right while they face the block (for a wall) or look ahead (on a ceiling or a top)
            Vector facing = hook.getFace() == BlockFace.UP || hook.getFace() == BlockFace.DOWN
                    ? player.getLocation().getDirection().setY(0) : hook.getOut().clone().multiply(-1);
            if (facing.lengthSquared() < 1.0E-4) {
                continue;
            }
            facing.normalize();
            Vector right = new Vector(-facing.getZ(), 0, facing.getX());
            double side = (hand == EquipmentSlot.HAND) == isRightHanded ? HOOK_SPREAD : -HOOK_SPREAD;
            double shift = Math.clamp(middle.dot(right) + side - hook.getPoint().dot(right), -MAX_SPREAD_SHIFT, MAX_SPREAD_SHIFT);
            Vector position = hook.getPoint().clone().add(right.multiply(shift)).add(hook.getFace().getDirection().multiply(DISPLAY_LIFT));
            hook.getDisplay().teleport(position.toLocation(player.getWorld()));
        }
    }

    /**
     * Creates the item a hook display shows: one sword of the pair. It is never given to anyone.
     */
    private static ItemStack createHookDisplayItem() {
        ItemStack item = new ItemStack(Material.STICK, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), "relic_" + RelicType.HOOKS.getId()));
        CustomModelDataComponent modelData = meta.getCustomModelDataComponent();
        modelData.setStrings(List.of(NORMAL_STATE));
        meta.setCustomModelDataComponent(modelData);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Finds the entity a sneaking player looks at within the pull range, never through a block.
     *
     * @return The target, or null if there is none.
     */
    private static LivingEntity findPullTarget(Player player) {
        Location eye = player.getEyeLocation();
        RayTraceResult result = player.getWorld().rayTrace(eye, eye.getDirection(), RelicConfig.getDouble("HookSwords.Pull.Range"),
                FluidCollisionMode.NEVER, true, 0.3, entity -> entity instanceof LivingEntity living && isPullable(player, living));
        if (Objects.isNull(result) || !(result.getHitEntity() instanceof LivingEntity target)) {
            return null;
        }
        return target;
    }

    /**
     * Determines if the hooks may catch the entity: a living target the player can see that is not themselves, a boss, an
     * armor stand, a Dominion Defender, their own pet or vehicle, or a player in Creative or Spectator mode.
     */
    private static boolean isPullable(Player player, LivingEntity target) {
        if (target.equals(player) || target instanceof ArmorStand || target instanceof Boss || target.isDead() || !player.canSee(target)) {
            return false;
        }
        if (DefenderUtils.isDefender(target.getUniqueId())) {
            return false;
        }
        if (target.equals(player.getVehicle()) || target.isInsideVehicle()) {
            return false;
        }
        if (target instanceof Player targetPlayer
                && (targetPlayer.getGameMode() == GameMode.CREATIVE || targetPlayer.getGameMode() == GameMode.SPECTATOR)) {
            return false;
        }
        return !(target instanceof Tameable pet && pet.isTamed() && player.getUniqueId().equals(pet.getOwnerUniqueId()));
    }

    /**
     * Yanks the target towards the player, as hard as a knockback the target's knockback resistance allows. The pull only
     * happens where the Dominion the target stands in allows it.
     */
    private static void pull(Player player, LivingEntity target) {
        if (isOnCooldown(player, pullReadyTicks, "relic.hooks_pull_cooldown") || !canPull(player, target)) {
            return;
        }

        double range = RelicConfig.getDouble("HookSwords.Pull.Range");
        Vector toPlayer = player.getLocation().toVector().subtract(target.getLocation().toVector()).setY(0);
        double distance = toPlayer.length();
        Vector velocity = distance < 1.0E-3 ? new Vector() : toPlayer.normalize();
        double share = Math.max(MIN_SPEED_SHARE, Math.min(1.0, distance / range));
        velocity.multiply(RelicConfig.getDouble("HookSwords.Pull.Strength") * share);
        velocity.setY(RelicConfig.getDouble("HookSwords.Pull.Lift"));
        AttributeInstance resistance = target.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        double resisted = Objects.isNull(resistance) ? 0 : Math.max(0, Math.min(1, resistance.getValue()));
        target.setVelocity(target.getVelocity().add(velocity.multiply(1 - resisted)));

        pullReadyTicks.put(player.getUniqueId(), Bukkit.getCurrentTick() + RelicConfig.getInt("HookSwords.Pull.CooldownTicks"));
        drawLine(player.getWorld(), player.getEyeLocation().toVector(), target.getLocation().toVector().add(new Vector(0, target.getHeight() / 2, 0)));
        player.getWorld().playSound(target.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1.0F, 1.2F);
    }

    /**
     * Determines if the Dominion the target stands in lets the player pull it: a player only where the player could attack
     * them, a villager or a peaceful creature only with the permission leashing it there needs. Defenders, bosses, pets
     * and mounts are already ruled out by {@link #isPullable(Player, LivingEntity)}.
     */
    private static boolean canPull(Player player, LivingEntity target) {
        if (target instanceof Player targetPlayer && !DominionUtils.canAttackPlayer(player, targetPlayer)) {
            return false;
        }
        return canMoveCreature(player, target);
    }

    /**
     * Determines if the player may move a villager or a peaceful creature out of the Dominion it stands in: only with the
     * permission that leashing it there needs, so the hooks cannot carry off another Dominion's villagers or animals.
     */
    private static boolean canMoveCreature(Player player, LivingEntity target) {
        boolean isVillager = target instanceof AbstractVillager;
        boolean isCreature = target instanceof Animals || target instanceof WaterMob || target instanceof Allay || target instanceof Snowman;
        if (!isVillager && !isCreature) {
            return true;
        }
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.nonNull(aranarthPlayer) && aranarthPlayer.isInAdminMode()) {
            return true;
        }
        Dominion dominion = DominionUtils.getDominionOfChunkAnywhere(target.getLocation().getChunk());
        if (Objects.isNull(dominion)) {
            return true;
        }
        return DominionUtils.hasPermission(player, dominion, isVillager ? DominionPermission.VILLAGER : DominionPermission.MISC_INTERACT);
    }

    /**
     * Determines if a power is still on cooldown for the player, telling them how long is left if it is.
     */
    private static boolean isOnCooldown(Player player, Map<UUID, Integer> readyTicks, String messageKey) {
        Integer readyTick = readyTicks.get(player.getUniqueId());
        int currentTick = Bukkit.getCurrentTick();
        if (Objects.isNull(readyTick) || currentTick >= readyTick) {
            return false;
        }
        // Rounded up to whole seconds
        int seconds = (readyTick - currentTick + 19) / 20;
        player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(
                Lang.getFor(player, messageKey, "seconds", seconds))));
        return true;
    }

    /**
     * Draws the line of the thrown hooks between two points.
     */
    private static void drawLine(World world, Vector from, Vector to) {
        Vector step = to.clone().subtract(from);
        double length = step.length();
        if (length < LINE_STEP) {
            return;
        }
        step.normalize().multiply(LINE_STEP);
        Vector point = from.clone();
        for (double travelled = 0; travelled < length; travelled += LINE_STEP) {
            world.spawnParticle(Particle.CRIT, point.toLocation(world), 1, 0, 0, 0, 0);
            point.add(step);
        }
    }

    private static void setMainHandState(Player player, String state) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (!isHookSwords(mainHand) || state.equals(RelicItemFactory.getState(mainHand))) {
            return;
        }
        ItemStack updated = mainHand.clone();
        RelicItemFactory.setState(updated, state);
        player.getInventory().setItemInMainHand(updated);
    }

    /**
     * Lets go of the hooks: gravity comes back on, the hooked swords return to their hands and every Hook Swords the
     * player carries shows its normal state again.
     */
    private static void letGo(Player player, Hang hang) {
        hang.removeAllHooks();
        player.setGravity(true);
        player.getPersistentDataContainer().remove(hangingKey);
        // A swapped-out or departing inventory is not touched: the relic scan resets the hooks once it is back
        if (RelicUtils.isInventoryAvailable(player)) {
            resetStates(player);
        }
    }

    private static void resetStates(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (isAwayFromHand(item)) {
                ItemStack reset = item.clone();
                RelicItemFactory.setState(reset, NORMAL_STATE);
                inventory.setItem(slot, reset);
            }
        }
        ItemStack cursor = player.getItemOnCursor();
        if (isAwayFromHand(cursor)) {
            ItemStack reset = cursor.clone();
            RelicItemFactory.setState(reset, NORMAL_STATE);
            player.setItemOnCursor(reset);
        }
    }

    /**
     * Determines if the Hook Swords item shows a state that only belongs on a player who is hooked onto a block.
     */
    private static boolean isAwayFromHand(ItemStack item) {
        if (!isHookSwords(item)) {
            return false;
        }
        String state = RelicItemFactory.getState(item);
        return HOOKED_STATE.equals(state);
    }

    /**
     * Determines if the player's off-hand sword is hooked into a block, so their off-hand twin hides.
     *
     * @param player The player.
     * @return True if the off-hand sword is hooked.
     */
    public static boolean isOffHandHooked(Player player) {
        Hang hang = hangs.get(player.getUniqueId());
        return Objects.nonNull(hang) && hang.hasHook(EquipmentSlot.OFF_HAND);
    }

    /**
     * Gives every Hook Swords in the player's inventory the components their swings need, and resets those left showing a
     * hooked state while the player is not hooked onto a block, such as a pair moved out of the hand mid-climb. Called
     * once a second by the relic scan.
     *
     * @param player The player.
     */
    public static void refreshItems(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (isHookSwords(item) && !hasRelicComponents(item)) {
                ItemStack updated = item.clone();
                applyRelicComponents(updated);
                inventory.setItem(slot, updated);
            }
        }
        if (!hangs.containsKey(player.getUniqueId())) {
            resetStates(player);
        }
    }

    /**
     * Resets Hook Swords dropped mid-climb, so they never lie on the ground showing a hooked state.
     *
     * @param item The item entity.
     */
    public static void handleItemSpawn(Item item) {
        ItemStack stack = item.getItemStack();
        if (isAwayFromHand(stack)) {
            ItemStack reset = stack.clone();
            RelicItemFactory.setState(reset, NORMAL_STATE);
            item.setItemStack(reset);
        }
    }

    /**
     * Lets go of the hooks for a player who leaves, before their inventory is saved, and forgets their cooldowns.
     *
     * @param player The player.
     */
    public static void handleQuit(Player player) {
        UUID uuid = player.getUniqueId();
        Hang hang = hangs.remove(uuid);
        if (Objects.nonNull(hang)) {
            letGo(player, hang);
        }
        removeFastSwing(player);
        hookReadyTicks.remove(uuid);
        pullReadyTicks.remove(uuid);
        offHandSwingTicks.remove(uuid);
    }

    private static void tick() {
        int currentTick = Bukkit.getCurrentTick();
        Iterator<Map.Entry<UUID, Hang>> iterator = hangs.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Hang> entry = iterator.next();
            Hang hang = entry.getValue();
            Player player = Bukkit.getPlayer(entry.getKey());
            if (Objects.isNull(player)) {
                hang.removeAllHooks();
                iterator.remove();
                continue;
            }
            if (shouldLetGo(player, hang, currentTick)) {
                iterator.remove();
                letGo(player, hang);
                continue;
            }
            // Jumping while hanging climbs onto the top of the cliff, if there is one in reach
            if (!hang.isLedge() && player.getCurrentInput().isJump()) {
                Vector ledge = findLedge(player, hang);
                if (Objects.nonNull(ledge)) {
                    hang.setAnchor(ledge, true, currentTick);
                    player.getWorld().playSound(player.getLocation(), Sound.BLOCK_CHAIN_STEP, 0.8F, 1.5F);
                }
            }
            holdOrPull(player, hang);
        }

        if (currentTick % 20 == 0) {
            hookReadyTicks.values().removeIf(readyTick -> readyTick < currentTick);
            pullReadyTicks.values().removeIf(readyTick -> readyTick < currentTick);
            offHandSwingTicks.values().removeIf(swingTick -> swingTick < currentTick);
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            // Gravity left off by a crash mid-climb comes back on
            if (currentTick % 20 == 0 && !hangs.containsKey(player.getUniqueId()) && player.getPersistentDataContainer().has(hangingKey)) {
                player.setGravity(true);
                player.getPersistentDataContainer().remove(hangingKey);
            }
            climb(player);
        }
    }

    /**
     * Determines if a hooked player lets go: they sneak, can no longer use the powers, the block of their latest hook is
     * gone, they were moved far away, or they reached the top of a ledge.
     */
    private static boolean shouldLetGo(Player player, Hang hang, int currentTick) {
        if (player.isDead() || !player.isValid() || !player.getWorld().equals(hang.getWorld()) || !canUsePowers(player)) {
            return true;
        }
        if (player.isInsideVehicle() || player.isFlying() || player.isGliding() || player.isSwimming() || player.getCurrentInput().isSneak()) {
            return true;
        }
        if (Objects.isNull(hang.getLatestHook()) || !hang.getLatestHook().getBlock().isCollidable()) {
            return true;
        }

        double distance = player.getLocation().toVector().distance(hang.getAnchor());
        if (distance > LET_GO_DISTANCE) {
            return true;
        }
        return hang.isLedge() && (distance < ARRIVE_DISTANCE || currentTick - hang.getAnchorTick() > LEDGE_MAX_TICKS);
    }

    /**
     * Pulls a hooked player towards where they hang at the hook speed, then holds them there. A player climbing onto a
     * ledge is first pulled straight up the wall and only then over the edge, so they never catch on it.
     */
    private static void holdOrPull(Player player, Hang hang) {
        Vector position = player.getLocation().toVector();
        Vector target = hang.getAnchor().clone();
        if (hang.isLedge() && position.getY() < target.getY() - ARRIVE_DISTANCE) {
            target.setX(position.getX());
            target.setZ(position.getZ());
            target.setY(target.getY() + ARRIVE_DISTANCE);
        }
        Vector toTarget = target.subtract(position);
        double distance = toTarget.length();
        double speed = RelicConfig.getDouble("HookSwords.Hook.Speed");
        player.setVelocity(distance > speed ? toTarget.multiply(speed / distance) : toTarget);
        player.setFallDistance(0F);
    }

    /**
     * Lets a player holding the pair climb a tree like a ladder: walking or jumping into a log or leaves carries them up,
     * and sneaking against it holds them in place.
     */
    private static void climb(Player player) {
        if (hangs.containsKey(player.getUniqueId())) {
            return;
        }
        if (player.isFlying() || player.isGliding() || player.isInsideVehicle() || player.isSwimming() || !canUsePowers(player)) {
            return;
        }
        Input input = player.getCurrentInput();
        boolean isMoving = input.isForward() || input.isBackward() || input.isLeft() || input.isRight() || input.isJump();
        if ((!isMoving && !player.isSneaking()) || !isTouchingTree(player)) {
            return;
        }

        Vector velocity = player.getVelocity();
        if (player.isSneaking()) {
            velocity.setY(Math.max(velocity.getY(), 0));
        } else {
            velocity.setY(Math.max(velocity.getY(), RelicConfig.getDouble("HookSwords.Climb.Speed")));
        }
        player.setVelocity(velocity);
        player.setFallDistance(0F);
    }

    /**
     * Determines if a log or leaves block is right beside the player's body.
     */
    private static boolean isTouchingTree(Player player) {
        BoundingBox box = player.getBoundingBox().clone().expand(CLIMB_REACH, -CLIMB_TRIM, CLIMB_REACH);
        World world = player.getWorld();
        for (int x = (int) Math.floor(box.getMinX()); x <= (int) Math.floor(box.getMaxX()); x++) {
            for (int y = (int) Math.floor(box.getMinY()); y <= (int) Math.floor(box.getMaxY()); y++) {
                for (int z = (int) Math.floor(box.getMinZ()); z <= (int) Math.floor(box.getMaxZ()); z++) {
                    Block block = world.getBlockAt(x, y, z);
                    if ((Tag.LOGS.isTagged(block.getType()) || Tag.LEAVES.isTagged(block.getType())) && block.getBoundingBox().overlaps(box)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Represents a player hooked onto blocks: the sword of each hand that is hooked, which hook is the latest, where their
     * feet hang (or stand, for a ledge) and whether that spot is a ledge they are climbing onto.
     */
    private static class Hang {

        private final World world;
        private final Map<EquipmentSlot, Hook> hooks = new EnumMap<>(EquipmentSlot.class);
        private EquipmentSlot latestHand;
        private Vector anchor;
        private boolean isLedge;
        private int anchorTick;

        private Hang(World world) {
            this.world = world;
        }

        private void setHook(EquipmentSlot hand, Hook hook) {
            removeHook(hand);
            hooks.put(hand, hook);
            latestHand = hand;
        }

        private void removeHook(EquipmentSlot hand) {
            Hook hook = hooks.remove(hand);
            if (Objects.nonNull(hook)) {
                hook.removeDisplay();
            }
        }

        private void removeAllHooks() {
            for (Hook hook : hooks.values()) {
                hook.removeDisplay();
            }
            hooks.clear();
        }

        private boolean hasHook(EquipmentSlot hand) {
            return hooks.containsKey(hand);
        }

        private Hook getHook(EquipmentSlot hand) {
            return hooks.get(hand);
        }

        private Iterable<Hook> getHooks() {
            return hooks.values();
        }

        /**
         * Provides the hook the player last caught a block with, or null if none is left.
         */
        private Hook getLatestHook() {
            return Objects.isNull(latestHand) ? null : hooks.get(latestHand);
        }

        private EquipmentSlot getLatestHand() {
            return latestHand;
        }

        private void setAnchor(Vector anchor, boolean isLedge, int anchorTick) {
            this.anchor = anchor;
            this.isLedge = isLedge;
            this.anchorTick = anchorTick;
        }

        private World getWorld() {
            return world;
        }

        private Vector getAnchor() {
            return anchor;
        }

        private boolean isLedge() {
            return isLedge;
        }

        private int getAnchorTick() {
            return anchorTick;
        }
    }

    /**
     * Represents one sword hooked into a block: the block and face, the point its hook caught and the display showing it.
     */
    private static class Hook {

        private final Block block;
        private final BlockFace face;
        private final Vector point;
        /** The side of the sword facing away from the block. */
        private final Vector out;
        private final ItemDisplay display;

        private Hook(Block block, BlockFace face, Vector point, Vector out, ItemDisplay display) {
            this.block = block;
            this.face = face;
            this.point = point;
            this.out = out;
            this.display = display;
        }

        private void removeDisplay() {
            if (display.isValid()) {
                display.remove();
            }
        }

        private Block getBlock() {
            return block;
        }

        private BlockFace getFace() {
            return face;
        }

        private Vector getPoint() {
            return point;
        }

        private Vector getOut() {
            return out;
        }

        private ItemDisplay getDisplay() {
            return display;
        }
    }
}
