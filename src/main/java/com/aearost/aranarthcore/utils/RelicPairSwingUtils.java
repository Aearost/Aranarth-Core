package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.items.relic.RelicItemFactory;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.SwingAnimation;
import io.papermc.paper.datacomponent.item.UseCooldown;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.PKListener;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.util.ComboManager;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.UseCooldownComponent;
import org.bukkit.plugin.Plugin;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the melee swings of the relics held as a pair with their off-hand twin (Kyoshi's Fans and Jet's Hook Swords):
 * left-click swings the off-hand twin and right-click the main-hand relic, each on its own cooldown shown on its slot. A
 * right-click swing also bends as a left-click does, unless the ability on the slot uses right-click itself.
 */
public class RelicPairSwingUtils {

    /**
     * Added to a player's attack speed while they hold a pair, so the game's own swing recharge never applies: each hand
     * has its own cooldown instead, shown on its slot.
     */
    private static final double PAIR_ATTACK_SPEED_BONUS = 100.0;
    /**
     * Ticks the relic's own (unseen) left-click swing lasts. Kept to one tick, as a swing cannot start while another is in
     * its first half, which would hide the off-hand swing shown in its place.
     */
    private static final int HIDDEN_SWING_TICKS = 1;
    /** Marks an entry of {@code PairSwing.RightClickAbilities} that only uses right-click while the player sneaks. */
    private static final String SNEAKING_SUFFIX = ":sneaking";

    /** Player UUID - the server tick of their last off-hand (left-click) swing that hit, whose sweep may still follow. */
    private static final Map<UUID, Integer> offHandSwingTicks = new HashMap<>();
    /** The cooldown group of each paired relic, so the main-hand cooldown greys out the relic alone. */
    private static final Map<RelicType, NamespacedKey> relicCooldownGroups = new EnumMap<>(RelicType.class);
    /** The cooldown group of each relic's off-hand twin, so the off-hand cooldown greys out the twin alone. */
    private static final Map<RelicType, NamespacedKey> twinCooldownGroups = new EnumMap<>(RelicType.class);
    private static final Map<RelicType, NamespacedKey> attackSpeedKeys = new EnumMap<>(RelicType.class);
    /** True while a main-hand swing deals its damage, so its hit is not taken for an off-hand swing. */
    private static boolean isStriking;

    /**
     * Creates the keys of the cooldown groups and attack speed modifiers of every paired relic.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        relicCooldownGroups.put(RelicType.HOOKS, new NamespacedKey(plugin, "relic_hooks"));
        twinCooldownGroups.put(RelicType.HOOKS, new NamespacedKey(plugin, "relic_hooks_twin"));
        attackSpeedKeys.put(RelicType.HOOKS, new NamespacedKey(plugin, "relic_hooks_attack_speed"));
        relicCooldownGroups.put(RelicType.FANS, new NamespacedKey(plugin, "relic_fans_swing"));
        twinCooldownGroups.put(RelicType.FANS, new NamespacedKey(plugin, "relic_fans_twin"));
        attackSpeedKeys.put(RelicType.FANS, new NamespacedKey(plugin, "relic_fans_attack_speed"));
    }

    /**
     * Takes the pair's attack speed away from every player, before the plugin stops.
     */
    public static void disable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            removeFastSwing(player);
        }
        offHandSwingTicks.clear();
    }

    /**
     * Provides the type of the item if it is a relic that swings as a pair.
     *
     * @param item The item.
     * @return The relic type, or null if the item is not a paired relic.
     */
    public static RelicType getPairedType(ItemStack item) {
        if (!RelicUtils.isRelic(item)) {
            return null;
        }
        RelicType type = RelicUtils.getRelicType(item);
        return Objects.nonNull(type) && type.hasTwin() ? type : null;
    }

    /**
     * Determines if the player can swing the pair in their hands right now: they hold the relic with its twin in a relic
     * world, in Survival or Adventure mode, and are not stunned.
     *
     * @param player The player.
     * @return True if the pair swings.
     */
    public static boolean canSwing(Player player) {
        GameMode gameMode = player.getGameMode();
        if (gameMode != GameMode.SURVIVAL && gameMode != GameMode.ADVENTURE) {
            return false;
        }
        RelicType type = getPairedType(player.getInventory().getItemInMainHand());
        return Objects.nonNull(type) && RelicTwinUtils.isHoldingPair(player, type) && RelicUtils.isRelicWorld(player.getWorld().getName())
                && RelicUtils.isInventoryAvailable(player) && !GauntletRelicUtils.isStunned(player.getUniqueId());
    }

    /**
     * Gives the relic item what its swings need: no swing of its own on a left-click, as that click swings the off-hand
     * twin, and its own cooldown group, so the main-hand cooldown greys out the relic and no other item.
     *
     * @param item The relic item.
     * @param type The relic type.
     */
    public static void applyRelicComponents(ItemStack item, RelicType type) {
        NamespacedKey group = relicCooldownGroups.get(type);
        if (Objects.isNull(group)) {
            return;
        }
        item.setData(DataComponentTypes.ATTACK_ANIMATION, SwingAnimation.swingAnimation().type(SwingAnimation.Animation.NONE)
                .duration(HIDDEN_SWING_TICKS).build());
        item.setData(DataComponentTypes.USE_COOLDOWN, UseCooldown.useCooldown(getSwingCooldownTicks(type) / 20F).cooldownGroup(group).build());
    }

    private static boolean hasRelicComponents(ItemStack item) {
        SwingAnimation attackAnimation = item.getData(DataComponentTypes.ATTACK_ANIMATION);
        return Objects.nonNull(attackAnimation) && attackAnimation.duration() == HIDDEN_SWING_TICKS && item.hasData(DataComponentTypes.USE_COOLDOWN);
    }

    /**
     * Gives an off-hand twin its own cooldown group, so the cooldown of an off-hand swing greys out the twin and never the
     * relic in the main hand.
     *
     * @param meta The meta of the twin being created.
     * @param type The relic type of the twin.
     */
    public static void applyTwinCooldownGroup(ItemMeta meta, RelicType type) {
        NamespacedKey group = twinCooldownGroups.get(type);
        if (Objects.isNull(group)) {
            return;
        }
        UseCooldownComponent cooldown = meta.getUseCooldown();
        cooldown.setCooldownSeconds(getSwingCooldownTicks(type) / 20F);
        cooldown.setCooldownGroup(group);
        meta.setUseCooldown(cooldown);
    }

    /**
     * Provides the ticks between two swings of one hand, from the relic's attack speed.
     *
     * @param type The relic type.
     * @return The cooldown in ticks.
     */
    public static int getSwingCooldownTicks(RelicType type) {
        return Math.max(1, (int) Math.round(20 / RelicConfig.getDouble(type.getConfigSection() + ".AttackSpeed")));
    }

    /**
     * Determines if the off-hand twin of the player is cooling down from its last swing.
     *
     * @param player The player.
     * @return True if the twin in the off-hand is on cooldown.
     */
    public static boolean isOffHandCoolingDown(Player player) {
        ItemStack offHand = player.getInventory().getItemInOffHand();
        return RelicTwinUtils.isTwin(offHand) && player.hasCooldown(offHand);
    }

    /**
     * Gives a player holding a pair an attack speed so high that the game's swing recharge never applies, as each hand
     * keeps its own cooldown, and takes it away from everyone else. Called by the twin sync.
     *
     * @param player The player.
     */
    public static void syncFastSwing(Player player) {
        AttributeInstance instance = player.getAttribute(Attribute.ATTACK_SPEED);
        if (Objects.isNull(instance)) {
            return;
        }
        RelicType wantedType = canSwing(player) ? getPairedType(player.getInventory().getItemInMainHand()) : null;
        for (Map.Entry<RelicType, NamespacedKey> entry : attackSpeedKeys.entrySet()) {
            NamespacedKey key = entry.getValue();
            boolean hasModifier = Objects.nonNull(instance.getModifier(key));
            boolean isWanted = entry.getKey() == wantedType;
            if (isWanted && !hasModifier) {
                // Transient, so it can never be saved onto a player if the server stops while they hold the pair
                instance.addTransientModifier(new AttributeModifier(key, PAIR_ATTACK_SPEED_BONUS, AttributeModifier.Operation.ADD_NUMBER,
                        EquipmentSlotGroup.ANY));
            } else if (!isWanted && hasModifier) {
                instance.removeModifier(key);
            }
        }
    }

    private static void removeFastSwing(Player player) {
        AttributeInstance instance = player.getAttribute(Attribute.ATTACK_SPEED);
        if (Objects.isNull(instance)) {
            return;
        }
        for (NamespacedKey key : attackSpeedKeys.values()) {
            instance.removeModifier(key);
        }
    }

    private static boolean hasFastSwing(AttributeInstance instance) {
        for (NamespacedKey key : attackSpeedKeys.values()) {
            if (Objects.nonNull(instance.getModifier(key))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Swings the off-hand arm instead of the main-hand one when a player holding a pair left-clicks, as a left-click
     * swings the off-hand twin. The relic shows no swing of its own, so a relic held without its twin swings the main
     * hand here instead. The game's own swing is cancelled, as it would block the one shown in its place. Every swing,
     * hit or miss, puts the off-hand twin on its cooldown, shown on its slot, and a twin still cooling down does not
     * swing.
     *
     * @param e The event.
     */
    public static void handleArmSwing(PlayerArmSwingEvent e) {
        Player player = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || Objects.isNull(getPairedType(player.getInventory().getItemInMainHand()))) {
            return;
        }
        e.setCancelled(true);
        if (!canSwing(player)) {
            player.swingMainHand();
            return;
        }

        // A hit is handled before its swing, so a swing in the same tick as a landed hit is that hit's own
        UUID uuid = player.getUniqueId();
        int currentTick = Bukkit.getCurrentTick();
        if (!Objects.equals(offHandSwingTicks.get(uuid), currentTick)) {
            if (isOffHandCoolingDown(player)) {
                return;
            }
            startOffHandCooldown(player);
            offHandSwingTicks.put(uuid, currentTick);
        }
        player.swingOffHand();
    }

    /**
     * Treats a left-click hit by a player holding a pair as a swing of the off-hand twin: it only lands while the twin is
     * off cooldown, then puts it on cooldown. A sweep only follows a swing that landed in the same tick.
     *
     * @param e The event.
     */
    public static void handleAttack(EntityDamageByEntityEvent e) {
        if (isStriking || !(e.getDamager() instanceof Player player)) {
            return;
        }
        if (!canSwing(player)) {
            cancelLeftoverFastSwing(e, player);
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

        if (isOffHandCoolingDown(player) && !Objects.equals(offHandSwingTicks.get(uuid), currentTick)) {
            e.setCancelled(true);
            return;
        }
        startOffHandCooldown(player);
        offHandSwingTicks.put(uuid, currentTick);
    }

    /**
     * Cancels a melee hit dealt while a pair's attack speed is still on a player who no longer holds the pair, such as in
     * the tick after a hotbar change, and takes it off. A hit in that window would land at full strength with any weapon,
     * however fast it is swung.
     */
    private static void cancelLeftoverFastSwing(EntityDamageByEntityEvent e, Player player) {
        AttributeInstance instance = player.getAttribute(Attribute.ATTACK_SPEED);
        if (Objects.isNull(instance) || !hasFastSwing(instance)) {
            return;
        }
        removeFastSwing(player);
        if (e.getDamageSource().getDamageType() == DamageType.PLAYER_ATTACK) {
            e.setCancelled(true);
        }
    }

    /**
     * Lets the other hand's next swing land in full after an off-hand (left-click) hit, once the hit is certain to go
     * through.
     *
     * @param e The event.
     */
    public static void handleHitMonitor(EntityDamageByEntityEvent e) {
        if (e.isCancelled() || isStriking || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || !(e.getDamager() instanceof Player player)) {
            return;
        }
        if (e.getEntity() instanceof LivingEntity target && canSwing(player)) {
            RelicUtils.clearHitImmunity(target);
        }
    }

    /**
     * Swings the main-hand relic at nothing, for a right-click that hits no target, if it is off cooldown.
     *
     * @param player The player.
     */
    public static void swingMainHand(Player player) {
        ItemStack relic = player.getInventory().getItemInMainHand();
        if (player.hasCooldown(relic)) {
            return;
        }
        startMainHandCooldown(player);
        player.swingMainHand();
        bendAsLeftClick(player);
    }

    /**
     * Swings the main-hand relic at the target as hard as a full left-click swing (the relic's damage enchantments
     * included), then greys out the relic until it can swing again. The hit is a real player attack, so every protection
     * and every hit effect applies.
     *
     * @param player The player.
     * @param target The target.
     */
    public static void strike(Player player, LivingEntity target) {
        ItemStack relic = player.getInventory().getItemInMainHand();
        RelicType type = getPairedType(relic);
        if (Objects.isNull(type) || player.hasCooldown(relic)) {
            return;
        }
        player.swingMainHand();

        AttributeInstance attackDamage = player.getAttribute(Attribute.ATTACK_DAMAGE);
        double damage = Objects.isNull(attackDamage) ? RelicConfig.getDouble(type.getConfigSection() + ".AttackDamage") : attackDamage.getValue();
        damage += RelicUtils.getMeleeEnchantmentDamage(relic, target);
        double healthBefore = target.getHealth() + target.getAbsorptionAmount();
        startMainHandCooldown(player);
        DamageSource source = DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(player).withDirectEntity(player).build();
        isStriking = true;
        try {
            target.damage(damage, source);
        } finally {
            isStriking = false;
        }
        if (target.isDead() || target.getHealth() + target.getAbsorptionAmount() < healthBefore) {
            RelicUtils.clearHitImmunity(target);
            // A swing dealt by the plugin does not wear the weapon on its own, as a left-click hit does
            player.damageItemStack(EquipmentSlot.HAND, 1);
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
        } else {
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_NODAMAGE, 1.0F, 1.0F);
        }
        bendAsLeftClick(player);
    }

    /**
     * Makes a right-click swing of the main-hand relic bend as a left-click does, by firing the left-click and arm swing
     * that the bending plugins (ProjectKorra, its addons and AranarthCore's own abilities) start abilities and add combo
     * clicks from. Skipped when the ability uses right-click itself, so the right-click keeps its own meaning.
     */
    private static void bendAsLeftClick(Player player) {
        if (!RelicConfig.getBoolean("PairSwing.RightClickBending") || !player.isOnline() || usesRightClick(player)) {
            return;
        }

        // ProjectKorra and its addons ignore a left-click right after a right-click on a block, as the game can send one
        // by itself, so the player is let through for this one
        UUID uuid = player.getUniqueId();
        Set<UUID> rightClickers = PKListener.getRightClickPlayers();
        boolean wasRightClicker = rightClickers.remove(uuid);
        try {
            Bukkit.getPluginManager().callEvent(new PlayerInteractEvent(player, Action.LEFT_CLICK_AIR, player.getInventory().getItemInMainHand(),
                    null, BlockFace.SELF, EquipmentSlot.HAND));
            Bukkit.getPluginManager().callEvent(new PlayerAnimationEvent(player, PlayerAnimationType.ARM_SWING));
        } finally {
            if (wasRightClicker) {
                rightClickers.add(uuid);
            }
        }
    }

    /**
     * Determines if the player's right-click belongs to their bending: the ability on their slot, or one they are using,
     * is listed in {@code PairSwing.RightClickAbilities}, or the ability on their slot takes a right-click as a step of a
     * combo. Such a right-click never bends as a left-click, and a right-click on a foe is left for the ability to see.
     *
     * @param player The player.
     * @return True if the right-click is used by bending.
     */
    public static boolean usesRightClick(Player player) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bendingPlayer)) {
            return false;
        }
        String boundName = bendingPlayer.getBoundAbilityName();
        for (String entry : RelicConfig.getStringList("PairSwing.RightClickAbilities")) {
            String abilityName = entry;
            if (entry.toLowerCase(Locale.ROOT).endsWith(SNEAKING_SUFFIX)) {
                if (!player.isSneaking()) {
                    continue;
                }
                abilityName = entry.substring(0, entry.length() - SNEAKING_SUFFIX.length());
            }
            if (abilityName.equalsIgnoreCase(boundName) || isUsing(player, abilityName)) {
                return true;
            }
        }
        return isRightClickComboStep(boundName);
    }

    private static boolean isUsing(Player player, String abilityName) {
        CoreAbility ability = CoreAbility.getAbility(abilityName);
        return Objects.nonNull(ability) && CoreAbility.hasAbility(player, ability.getClass());
    }

    /**
     * Determines if any combo takes a right-click with the ability as one of its steps.
     */
    private static boolean isRightClickComboStep(String abilityName) {
        if (Objects.isNull(abilityName) || abilityName.isEmpty()) {
            return false;
        }
        for (ComboManager.ComboAbilityInfo combo : ComboManager.getComboAbilities().values()) {
            for (ComboManager.AbilityInformation step : combo.getAbilities()) {
                if (step.getAbilityName().equalsIgnoreCase(abilityName) && step.getClickType().name().startsWith("RIGHT_CLICK")) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Puts the main-hand relic on the cooldown of one swing, such as after a right-click hook of the Hook Swords.
     *
     * @param player The player.
     */
    public static void startMainHandCooldown(Player player) {
        ItemStack relic = player.getInventory().getItemInMainHand();
        RelicType type = getPairedType(relic);
        if (Objects.isNull(type)) {
            return;
        }
        player.setCooldown(relic, getSwingCooldownTicks(type));
        scheduleSync(player);
    }

    private static void startOffHandCooldown(Player player) {
        RelicType type = getPairedType(player.getInventory().getItemInMainHand());
        if (Objects.isNull(type)) {
            return;
        }
        player.setCooldown(player.getInventory().getItemInOffHand(), getSwingCooldownTicks(type));
        scheduleSync(player);
    }

    /**
     * Syncs the pair on the next tick, so Fans fold shut as soon as a swing puts them on cooldown rather than at the next
     * twin sync. Never done inside the hit itself, which still reads the items in the hands.
     */
    private static void scheduleSync(Player player) {
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            if (player.isOnline()) {
                RelicTwinUtils.syncNow(player);
            }
        });
    }

    /**
     * Gives every paired relic in the player's inventory the components and stats its swings need, such as one made
     * before they were added. Called once a second by the relic scan.
     *
     * @param player The player.
     */
    public static void refreshItems(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            RelicType type = getPairedType(item);
            if (Objects.isNull(type) || hasRelicComponents(item)) {
                continue;
            }
            ItemStack updated = item.clone();
            RelicItemFactory.refreshCombatStats(updated, type);
            applyRelicComponents(updated, type);
            inventory.setItem(slot, updated);
        }
    }

    /**
     * Takes the pair's attack speed away from a player who leaves and forgets their last swing.
     *
     * @param player The player.
     */
    public static void handleQuit(Player player) {
        removeFastSwing(player);
        offHandSwingTicks.remove(player.getUniqueId());
    }
}
