package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.integration.SquaremapIntegration;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.event.AbilityStartEvent;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers;
import io.papermc.paper.datacomponent.item.SwingAnimation;
import io.papermc.paper.datacomponent.item.UseCooldown;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ComplexEntityPart;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the Blue Spirit Mask, which counts as the helmet of any Aranarthium set, hides its wearer from the live map,
 * keeps their name out of the death messages of the players they kill and keeps them from starting bending abilities
 * (Hidden Identity). A wearer holding a sword in each hand fights with both, like Jet's Hook Swords: left-click swings
 * the off-hand sword and right-click the main-hand one, each on its own cooldown, for a share of its damage that grows
 * with their rank and without critical hits or sweeps.
 */
public class MaskRelicUtils {

    /** The highest rank, Emperor, at which the blades deal their largest share of damage. */
    private static final int EMPEROR_RANK = 8;
    /** A player's attack damage before any weapon, which a sword's own damage is added to. */
    private static final double BASE_ATTACK_DAMAGE = 1.0;
    /** A player's attack speed before any weapon, which a sword's own attack speed is added to. */
    private static final double BASE_ATTACK_SPEED = 4.0;
    /**
     * Added to a dual-wielding wearer's attack speed, so the game's swing recharge never applies: each sword has its own
     * cooldown instead.
     */
    private static final double DUAL_ATTACK_SPEED_BONUS = 100.0;
    /**
     * Ticks the main-hand sword's own (unseen) left-click swing lasts. Kept to one tick, as a swing cannot start while
     * another is in its first half, which would hide the off-hand swing shown in its place.
     */
    private static final int HIDDEN_SWING_TICKS = 1;
    /** Ticks between two Hidden Identity reminders to the same wearer, as every click that would bend sends one. */
    private static final int HIDDEN_IDENTITY_MESSAGE_TICKS = 40;

    /** Wearers this class hid from the live map, so only they are shown again. */
    private static final Set<UUID> hiddenFromMap = new HashSet<>();
    /** Player UUID - the hotbar slot of the main-hand sword that was given the swing components of the pair. */
    private static final Map<UUID, Integer> bladeSlots = new HashMap<>();
    /** Player UUID - the server tick of their last off-hand (left-click) swing that hit. */
    private static final Map<UUID, Integer> offHandSwingTicks = new HashMap<>();
    /** Player UUID - the server tick of the last Hidden Identity reminder they were sent. */
    private static final Map<UUID, Integer> hiddenIdentityMessageTicks = new HashMap<>();
    /**
     * The cooldown group given to a wielded main-hand sword, so its cooldown greys it out alone. It also marks the sword
     * as one this class changed, so the change is always taken off again.
     */
    private static NamespacedKey bladeCooldownGroup;
    private static NamespacedKey attackSpeedKey;
    /** True while a main-hand swing deals its damage, so its hit is not taken for an off-hand swing. */
    private static boolean isStriking;
    private static BukkitTask tickTask;

    /**
     * Starts the tick that gives a dual-wielding wearer's main-hand sword the components its swings need, and takes them
     * off any sword that is no longer wielded.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        bladeCooldownGroup = new NamespacedKey(plugin, "relic_mask_blade");
        attackSpeedKey = new NamespacedKey(plugin, "relic_mask_attack_speed");
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
        }
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, MaskRelicUtils::tick, 1L, 1L);
    }

    /**
     * Shows every online wearer on the live map again and takes the swing components off every wielded sword, used when
     * the plugin is disabled, before the inventories are saved. Offline wearers are skipped for the map: squaremap
     * rejects them, and the hiding is not persisted, so a restart resets it anyway.
     */
    public static void disable() {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
            tickTask = null;
        }
        if (Bukkit.getPluginManager().isPluginEnabled("squaremap")) {
            for (UUID uuid : hiddenFromMap) {
                if (Objects.nonNull(Bukkit.getPlayer(uuid))) {
                    SquaremapIntegration.setPlayerHidden(uuid, false);
                }
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            stripBlades(player);
            removeFastSwing(player);
        }
        hiddenFromMap.clear();
        bladeSlots.clear();
        offHandSwingTicks.clear();
        hiddenIdentityMessageTicks.clear();
    }

    /**
     * Determines if the item is the Mask relic.
     *
     * @param item The item.
     * @return True if the item is the Mask.
     */
    public static boolean isMask(ItemStack item) {
        return RelicUtils.isRelic(item) && RelicUtils.getRelicType(item) == RelicType.MASK;
    }

    /**
     * Determines if the player wears the Mask on their head in a world where relic powers work. Every power of the Mask
     * goes through this check, except for hiding the nametag, which works in every world.
     *
     * @param player The player.
     * @return True if the player wears the Mask and its powers apply.
     */
    public static boolean isWearer(Player player) {
        return RelicUtils.isRelicWorld(player.getWorld().getName()) && isMask(player.getInventory().getHelmet());
    }

    /**
     * Determines if the player fights with both blades right now: they wear the Mask, hold a sword that is not a relic in
     * each hand, are in Survival or Adventure mode and are not stunned.
     *
     * @param player The player.
     * @return True if the player is dual-wielding.
     */
    public static boolean isDualWielding(Player player) {
        GameMode gameMode = player.getGameMode();
        if (gameMode != GameMode.SURVIVAL && gameMode != GameMode.ADVENTURE) {
            return false;
        }
        if (!isWearer(player) || !RelicUtils.isInventoryAvailable(player) || GauntletRelicUtils.isStunned(player.getUniqueId())) {
            return false;
        }

        PlayerInventory inventory = player.getInventory();
        return isBlade(inventory.getItemInMainHand()) && isBlade(inventory.getItemInOffHand());
    }

    /**
     * Determines if the item can be one of the two blades: any sword but a relic. A sword that already has a swing
     * animation or a cooldown of its own is left out, as taking the pair's components off would also take its own.
     */
    private static boolean isBlade(ItemStack item) {
        if (Objects.isNull(item) || !Tag.ITEMS_SWORDS.isTagged(item.getType()) || RelicUtils.isRelic(item)) {
            return false;
        }
        if (isWieldedBlade(item)) {
            return true;
        }
        return !item.isDataOverridden(DataComponentTypes.ATTACK_ANIMATION) && !item.isDataOverridden(DataComponentTypes.USE_COOLDOWN);
    }

    /**
     * Determines if the item is a sword this class gave the swing components of the pair, found by its cooldown group.
     */
    private static boolean isWieldedBlade(ItemStack item) {
        if (Objects.isNull(item) || Objects.isNull(bladeCooldownGroup) || !item.isDataOverridden(DataComponentTypes.USE_COOLDOWN)) {
            return false;
        }
        UseCooldown cooldown = item.getData(DataComponentTypes.USE_COOLDOWN);
        if (Objects.isNull(cooldown)) {
            return false;
        }
        Key group = cooldown.cooldownGroup();
        return Objects.nonNull(group) && group.asString().equals(bladeCooldownGroup.asString());
    }

    /**
     * Gives a wielded main-hand sword no swing of its own on a left-click, as that click swings the off-hand sword, and
     * its own cooldown group, so its cooldown greys out this sword alone.
     */
    private static void applyBladeComponents(ItemStack sword) {
        sword.setData(DataComponentTypes.ATTACK_ANIMATION, SwingAnimation.swingAnimation().type(SwingAnimation.Animation.NONE)
                .duration(HIDDEN_SWING_TICKS).build());
        sword.setData(DataComponentTypes.USE_COOLDOWN, UseCooldown.useCooldown(getSwingCooldownTicks(sword) / 20F)
                .cooldownGroup(bladeCooldownGroup).build());
    }

    /**
     * Gives the main-hand sword of every dual-wielding wearer the swing components of the pair, and takes them off a
     * sword that is no longer wielded, such as one moved out of the hand or held after the Mask came off.
     */
    private static void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            syncBlades(player);
        }
    }

    private static void syncBlades(Player player) {
        UUID uuid = player.getUniqueId();
        boolean isWanted = isDualWielding(player);
        PlayerInventory inventory = player.getInventory();
        int heldSlot = inventory.getHeldItemSlot();
        Integer bladeSlot = bladeSlots.get(uuid);
        boolean isMainHandWielded = isWieldedBlade(inventory.getItemInMainHand());

        // A changed sword anywhere but the held slot of a wielder, such as one just moved, gets its components taken off
        boolean isStale = Objects.nonNull(bladeSlot) && (!isWanted || bladeSlot != heldSlot || !isMainHandWielded);
        boolean isStray = Objects.isNull(bladeSlot) && isMainHandWielded && !isWanted;
        if (isStale || isStray) {
            stripBlades(player);
            bladeSlots.remove(uuid);
            isMainHandWielded = false;
        }
        if (isWanted) {
            if (!isMainHandWielded) {
                ItemStack sword = inventory.getItemInMainHand().clone();
                applyBladeComponents(sword);
                inventory.setItem(heldSlot, sword);
            }
            bladeSlots.put(uuid, heldSlot);
        }
        syncFastSwing(player, isWanted);
    }

    /**
     * Takes the swing components of the pair off every sword in the player's inventory and on their cursor.
     *
     * @param player The player.
     */
    public static void stripBlades(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (isWieldedBlade(item)) {
                inventory.setItem(slot, getStrippedCopy(item));
            }
        }
        ItemStack cursor = player.getItemOnCursor();
        if (isWieldedBlade(cursor)) {
            player.setItemOnCursor(getStrippedCopy(cursor));
        }
    }

    private static ItemStack getStrippedCopy(ItemStack sword) {
        ItemStack stripped = sword.clone();
        stripped.resetData(DataComponentTypes.ATTACK_ANIMATION);
        stripped.resetData(DataComponentTypes.USE_COOLDOWN);
        return stripped;
    }

    /**
     * Takes the swing components of the pair off a wielder's swords before an inventory click or drag is handled, so a
     * changed sword can never be moved into a container. Every player is checked, so a changed sword left behind (such as
     * one stored by a game mode swap) is cleaned too. They come back on the next tick if the player still wields the pair.
     *
     * @param player The player clicking.
     */
    public static void handleInventoryClick(Player player) {
        bladeSlots.remove(player.getUniqueId());
        stripBlades(player);
    }

    /**
     * Takes the swing components of the pair off a sword that is dropped or spawned as an item.
     *
     * @param item The item entity.
     */
    public static void handleItemSpawn(Item item) {
        ItemStack stack = item.getItemStack();
        if (isWieldedBlade(stack)) {
            item.setItemStack(getStrippedCopy(stack));
        }
    }

    /**
     * Takes the swing components of the pair off the swords a player drops on death and those they keep.
     *
     * @param e The event.
     */
    public static void handleDeath(PlayerDeathEvent e) {
        List<ItemStack> drops = e.getDrops();
        for (int i = 0; i < drops.size(); i++) {
            if (isWieldedBlade(drops.get(i))) {
                drops.set(i, getStrippedCopy(drops.get(i)));
            }
        }
        stripBlades(e.getEntity());
        bladeSlots.remove(e.getEntity().getUniqueId());
    }

    /**
     * Takes the swing components of the pair off a joining player's swords, in case the server stopped without doing so.
     *
     * @param player The player.
     */
    public static void handleJoin(Player player) {
        stripBlades(player);
    }

    /**
     * Takes the swing components of the pair off a leaving player's swords before their inventory is saved, and forgets
     * their swings.
     *
     * @param player The player.
     */
    public static void handleQuit(Player player) {
        UUID uuid = player.getUniqueId();
        stripBlades(player);
        removeFastSwing(player);
        bladeSlots.remove(uuid);
        offHandSwingTicks.remove(uuid);
        hiddenIdentityMessageTicks.remove(uuid);
    }

    /**
     * Gives a dual-wielding wearer an attack speed so high that the game's swing recharge never applies, as each sword
     * keeps its own cooldown, and takes it away once they stop.
     */
    private static void syncFastSwing(Player player, boolean isWanted) {
        AttributeInstance instance = player.getAttribute(Attribute.ATTACK_SPEED);
        if (Objects.isNull(instance) || Objects.isNull(attackSpeedKey)) {
            return;
        }
        boolean hasModifier = Objects.nonNull(instance.getModifier(attackSpeedKey));
        if (isWanted && !hasModifier) {
            // Transient, so it can never be saved onto a player if the server stops while they dual-wield
            instance.addTransientModifier(new AttributeModifier(attackSpeedKey, DUAL_ATTACK_SPEED_BONUS, AttributeModifier.Operation.ADD_NUMBER,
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
     * Swings the off-hand arm instead of the main-hand one when a dual-wielding wearer left-clicks, as a left-click swings
     * the off-hand sword. The game's own swing is cancelled, as it would block the one shown in its place. Every swing,
     * hit or miss, puts the off-hand sword on its cooldown, and a sword still cooling down does not swing.
     *
     * @param e The event.
     */
    public static void handleArmSwing(PlayerArmSwingEvent e) {
        Player player = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || !isWieldedBlade(player.getInventory().getItemInMainHand())) {
            return;
        }
        e.setCancelled(true);
        if (!isDualWielding(player)) {
            player.swingMainHand();
            return;
        }

        // A hit is handled before its swing, so a swing in the same tick as a landed hit is that hit's own
        UUID uuid = player.getUniqueId();
        int currentTick = Bukkit.getCurrentTick();
        if (!Objects.equals(offHandSwingTicks.get(uuid), currentTick)) {
            ItemStack offHand = player.getInventory().getItemInOffHand();
            if (player.hasCooldown(offHand)) {
                return;
            }
            player.setCooldown(offHand, getSwingCooldownTicks(offHand));
            offHandSwingTicks.put(uuid, currentTick);
        }
        player.swingOffHand();
    }

    /**
     * Treats a left-click hit by a dual-wielding wearer as a swing of the off-hand sword: it only lands while that sword
     * is off cooldown, then deals that sword's share of damage, never a critical hit. Sweeps are cancelled.
     *
     * @param e The event.
     */
    public static void handleAttack(EntityDamageByEntityEvent e) {
        if (isStriking || !(e.getDamager() instanceof Player player)) {
            return;
        }
        if (!isDualWielding(player)) {
            cancelLeftoverFastSwing(e, player);
            return;
        }
        if (e.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) {
            e.setCancelled(true);
            return;
        }
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || !(e.getEntity() instanceof LivingEntity target)) {
            return;
        }

        UUID uuid = player.getUniqueId();
        int currentTick = Bukkit.getCurrentTick();
        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (player.hasCooldown(offHand) && !Objects.equals(offHandSwingTicks.get(uuid), currentTick)) {
            e.setCancelled(true);
            return;
        }
        player.setCooldown(offHand, getSwingCooldownTicks(offHand));
        offHandSwingTicks.put(uuid, currentTick);

        // The player's attack damage holds the main-hand sword's, so it is swapped for the off-hand sword's. Setting the
        // whole damage also drops the bonus of a critical hit
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        double damage = getAttackDamage(player) - getAttributeBonus(mainHand, Attribute.ATTACK_DAMAGE) + getAttributeBonus(offHand, Attribute.ATTACK_DAMAGE);
        damage += RelicUtils.getMeleeEnchantmentDamage(offHand, target);
        e.setDamage(damage * getDamageMultiplier(player));
    }

    /**
     * Cancels a melee hit dealt while the pair's attack speed is still on a player who no longer dual-wields, such as in
     * the tick after a hotbar change, and takes it off. A hit in that window would land at full strength with any weapon,
     * however fast it is swung.
     */
    private static void cancelLeftoverFastSwing(EntityDamageByEntityEvent e, Player player) {
        AttributeInstance instance = player.getAttribute(Attribute.ATTACK_SPEED);
        if (Objects.isNull(instance) || Objects.isNull(attackSpeedKey) || Objects.isNull(instance.getModifier(attackSpeedKey))) {
            return;
        }
        instance.removeModifier(attackSpeedKey);
        if (e.getDamageSource().getDamageType() == DamageType.PLAYER_ATTACK) {
            e.setCancelled(true);
        }
    }

    /**
     * Lets the other sword's next swing land in full after a left-click hit by a dual-wielding wearer, once the hit is
     * certain to go through.
     *
     * @param e The event.
     */
    public static void handleHitMonitor(EntityDamageByEntityEvent e) {
        if (e.isCancelled() || isStriking || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || !(e.getDamager() instanceof Player player)) {
            return;
        }
        if (e.getEntity() instanceof LivingEntity target && isDualWielding(player)) {
            RelicUtils.clearHitImmunity(target);
        }
    }

    /**
     * Wears down the off-hand sword instead of the main-hand one when a left-click hit lands, as that hit was the
     * off-hand sword's.
     *
     * @param e The event.
     */
    public static void handleItemDamage(PlayerItemDamageEvent e) {
        Player player = e.getPlayer();
        if (isStriking || !isWieldedBlade(e.getItem()) || !Objects.equals(offHandSwingTicks.get(player.getUniqueId()), Bukkit.getCurrentTick())) {
            return;
        }
        e.setCancelled(true);
        player.damageItemStack(EquipmentSlot.OFF_HAND, e.getOriginalDamage());
    }

    /**
     * Swings the main-hand sword at the foe a dual-wielding wearer right-clicks. A player's own pets, villagers and mounts
     * keep their usual right-click.
     *
     * @param e The event.
     * @return True if the click was used for a swing.
     */
    public static boolean handleInteractEntity(PlayerInteractEntityEvent e) {
        Player player = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || !isDualWielding(player)) {
            return false;
        }
        Entity clicked = e.getRightClicked();
        if (clicked instanceof ComplexEntityPart part) {
            clicked = part.getParent();
        }
        if (!(clicked instanceof LivingEntity target) || !RelicUtils.isStrikeable(player, target)) {
            return false;
        }

        e.setCancelled(true);
        strike(player, target);
        return true;
    }

    /**
     * Swings the main-hand sword when a dual-wielding wearer right-clicks the air or a block, as a left-click swings the
     * off-hand one. Right-clicking a block that can be used (a door, a chest) uses the block instead.
     *
     * @param e The event.
     */
    public static void handleInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        Player player = e.getPlayer();
        if (!isWieldedBlade(e.getItem()) || !isDualWielding(player)) {
            return;
        }
        Block clicked = e.getClickedBlock();
        if (Objects.nonNull(clicked) && clicked.getType().isInteractable() && !AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
            return;
        }

        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (!player.hasCooldown(mainHand)) {
            player.setCooldown(mainHand, getSwingCooldownTicks(mainHand));
            player.swingMainHand();
        }
    }

    /**
     * Swings the main-hand sword at the target for its share of a full swing's damage (its damage enchantments included,
     * never a critical hit), then greys out the sword until it can swing again. The hit is a real player attack, so every
     * protection and every hit effect applies.
     */
    private static void strike(Player player, LivingEntity target) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (player.hasCooldown(mainHand)) {
            return;
        }
        player.swingMainHand();

        double damage = (getAttackDamage(player) + RelicUtils.getMeleeEnchantmentDamage(mainHand, target)) * getDamageMultiplier(player);
        double healthBefore = target.getHealth() + target.getAbsorptionAmount();
        player.setCooldown(mainHand, getSwingCooldownTicks(mainHand));
        DamageSource source = DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(player).withDirectEntity(player).build();
        isStriking = true;
        try {
            target.damage(damage, source);
            if (target.isDead() || target.getHealth() + target.getAbsorptionAmount() < healthBefore) {
                RelicUtils.clearHitImmunity(target);
                // A swing dealt by the plugin does not wear the sword on its own, as a left-click hit does
                player.damageItemStack(EquipmentSlot.HAND, 1);
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
            } else {
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_NODAMAGE, 1.0F, 1.0F);
            }
        } finally {
            isStriking = false;
        }
    }

    /**
     * Provides the player's attack damage, which includes the main-hand sword's damage and effects such as Strength.
     */
    private static double getAttackDamage(Player player) {
        AttributeInstance attackDamage = player.getAttribute(Attribute.ATTACK_DAMAGE);
        if (Objects.isNull(attackDamage)) {
            return BASE_ATTACK_DAMAGE + getAttributeBonus(player.getInventory().getItemInMainHand(), Attribute.ATTACK_DAMAGE);
        }
        return attackDamage.getValue();
    }

    /**
     * Provides the share of a sword's damage each blade deals, which grows evenly from Peasant to Emperor.
     *
     * @param player The player dual wielding.
     * @return The damage multiplier for the player's rank.
     */
    public static double getDamageMultiplier(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        int rank = Objects.isNull(aranarthPlayer) ? 0 : Math.max(0, Math.min(EMPEROR_RANK, aranarthPlayer.getRank()));
        double peasantMultiplier = RelicConfig.getDouble("Mask.DualWield.PeasantDamageMultiplier");
        double emperorMultiplier = RelicConfig.getDouble("Mask.DualWield.EmperorDamageMultiplier");
        return peasantMultiplier + (emperorMultiplier - peasantMultiplier) * rank / EMPEROR_RANK;
    }

    /**
     * Provides the ticks between two swings of the sword, from its own attack speed (a vanilla sword swings at 1.6, every
     * 13 ticks).
     */
    private static int getSwingCooldownTicks(ItemStack sword) {
        double attackSpeed = BASE_ATTACK_SPEED + getAttributeBonus(sword, Attribute.ATTACK_SPEED);
        return Math.max(1, (int) Math.round(20 / Math.max(0.1, attackSpeed)));
    }

    /**
     * Provides the flat amount the item adds to the attribute while held in the main hand, from its attribute modifiers
     * (its default ones included).
     */
    private static double getAttributeBonus(ItemStack item, Attribute attribute) {
        ItemAttributeModifiers modifiers = item.getData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (Objects.isNull(modifiers)) {
            return 0;
        }

        double bonus = 0;
        for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
            AttributeModifier modifier = entry.modifier();
            if (entry.attribute().equals(attribute) && modifier.getOperation() == AttributeModifier.Operation.ADD_NUMBER
                    && entry.getGroup().test(EquipmentSlot.HAND)) {
                bonus += modifier.getAmount();
            }
        }
        return bonus;
    }

    /**
     * Keeps a wearer from starting bending abilities, as bending would give away who is behind the Mask. Passives keep
     * working, which may still give them away to a sharp eye.
     *
     * @param e The event.
     */
    public static void handleAbilityStart(AbilityStartEvent e) {
        if (e.getAbility() instanceof PassiveAbility) {
            return;
        }
        Player player = e.getAbility().getPlayer();
        if (Objects.isNull(player) || !isWearer(player)) {
            return;
        }

        e.setCancelled(true);
        UUID uuid = player.getUniqueId();
        int currentTick = Bukkit.getCurrentTick();
        Integer lastMessageTick = hiddenIdentityMessageTicks.get(uuid);
        if (Objects.isNull(lastMessageTick) || currentTick - lastMessageTick >= HIDDEN_IDENTITY_MESSAGE_TICKS) {
            hiddenIdentityMessageTicks.put(uuid, currentTick);
            player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(
                    Lang.getFor(player, "relic.mask_hidden_identity"))));
        }
    }

    /**
     * Hides new wearers from the live map and shows players who took the Mask off or left the relic worlds. Players who
     * were already hidden (such as with {@code /squaremap hide}) are left alone, so they are never shown by mistake.
     * squaremap only accepts online players, so a wearer who logged off stays in the set until they are back online.
     * Called once a second by the relic scan.
     */
    public static void refreshMapHiding() {
        if (!Bukkit.getPluginManager().isPluginEnabled("squaremap")) {
            return;
        }

        Set<UUID> wearers = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isWearer(player)) {
                wearers.add(player.getUniqueId());
            }
        }
        for (UUID uuid : List.copyOf(hiddenFromMap)) {
            if (!wearers.contains(uuid) && Objects.nonNull(Bukkit.getPlayer(uuid))) {
                hiddenFromMap.remove(uuid);
                SquaremapIntegration.setPlayerHidden(uuid, false);
            }
        }
        for (UUID uuid : wearers) {
            if (hiddenFromMap.contains(uuid) || SquaremapIntegration.isPlayerHidden(uuid)) {
                continue;
            }
            SquaremapIntegration.setPlayerHidden(uuid, true);
            hiddenFromMap.add(uuid);
        }
    }

    /**
     * Replaces the death message of a player killed by a wearer, so it names the Blue Spirit instead of the killer. The
     * server log keeps the real name for staff. Must run before the death message is sent to the other server.
     *
     * @param e The event.
     */
    public static void hideKillerInDeathMessage(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = getNamedKiller(e);
        if (Objects.isNull(killer) || killer.equals(victim) || !isWearer(killer)) {
            return;
        }

        e.setDeathMessage(ChatUtils.translateToColor(Lang.getDefault("relic.mask_death_message", "player", victim.getName())));
        AranarthCore.getInstance().getLogger().info(victim.getName() + " was killed by " + killer.getName() + " wearing the Blue Spirit Mask");
    }

    /**
     * Provides the player a death message would name as the killer: the player who caused the damage, the owner of the
     * mount that caused it, or for deaths without a causing entity (a fall or fire while fighting) the player who last hit
     * the victim.
     */
    private static Player getNamedKiller(PlayerDeathEvent e) {
        Entity causingEntity = e.getDamageSource().getCausingEntity();
        if (causingEntity instanceof Player player) {
            return player;
        }
        if (Objects.isNull(causingEntity)) {
            return e.getEntity().getKiller();
        }

        String[] mountInfo = MountUtils.getActiveMountInfo(causingEntity.getUniqueId());
        if (Objects.isNull(mountInfo)) {
            return null;
        }
        try {
            return Bukkit.getPlayer(UUID.fromString(mountInfo[0]));
        } catch (IllegalArgumentException ignored) {
            // A mount entry without a valid owner names nobody
            return null;
        }
    }
}
