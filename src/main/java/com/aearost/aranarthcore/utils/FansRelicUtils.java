package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.items.relic.RelicItemFactory;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.ComboAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.attribute.AttributeCache;
import com.projectkorra.projectkorra.attribute.AttributeModification;
import com.projectkorra.projectkorra.attribute.AttributeModifier;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import com.projectkorra.projectkorra.event.AbilityRecalculateAttributeEvent;
import com.projectkorra.projectkorra.event.AbilityStartEvent;
import com.projectkorra.projectkorra.event.PlayerCooldownChangeEvent;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.ComplexEntityPart;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Handles the powers of Kyoshi's Fans: the ability bound to the fans' slot gets the buff of its element while the fans
 * and their off-hand twin are held in a relic world, and each fan swings on its own (see {@link RelicPairSwingUtils}),
 * folding shut while it cools down.
 */
public class FansRelicUtils {

    private static final String CHI_BLOCK_CHANCE = "ChiBlockChance";
    /** The model state of open Fans, their default. */
    public static final String OPEN_STATE = "open";
    /** The model state of Fans folded shut while their swing cools down. */
    public static final String CLOSED_STATE = "closed";

    /** Ability instances that started with the buff, decided once when they start. */
    private static final Set<Ability> buffedAbilities = Collections.newSetFromMap(new WeakHashMap<>());
    /** Ability instance - the targets whose burn it already doubled. */
    private static final Map<Ability, Set<UUID>> doubledBurns = new WeakHashMap<>();
    private static NamespacedKey modificationKey;

    /**
     * Determines if the player holds the Fans with their twin in the off-hand.
     *
     * @param player The player.
     * @return True if the pair is complete.
     */
    public static boolean isHolding(Player player) {
        return RelicTwinUtils.isHoldingPair(player, RelicType.FANS);
    }

    /**
     * Determines if the player's Fans give their buff right now: the pair is held in a relic world.
     *
     * @param player The player.
     * @return True if the buff applies.
     */
    public static boolean canUsePowers(Player player) {
        return isHolding(player) && RelicUtils.isRelicWorld(player.getWorld().getName());
    }

    /**
     * Folds the held Fans shut while their swing cools down, and opens them again once they can swing. The twin in the
     * off-hand folds with its own swing (see {@link RelicTwinUtils}). Called every few ticks and right after a swing.
     *
     * @param player The player.
     */
    public static void syncFold(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack mainHand = inventory.getItemInMainHand();
        if (!isFans(mainHand) || !RelicUtils.isInventoryAvailable(player)) {
            return;
        }

        String wanted = player.hasCooldown(mainHand) ? CLOSED_STATE : OPEN_STATE;
        if (wanted.equals(RelicItemFactory.getState(mainHand))) {
            return;
        }

        ItemStack updated = mainHand.clone();
        RelicItemFactory.setState(updated, wanted);
        inventory.setItemInMainHand(updated);
    }

    /**
     * Determines if the item is Kyoshi's Fans.
     *
     * @param item The item.
     * @return True if the item is the Fans.
     */
    public static boolean isFans(ItemStack item) {
        return RelicUtils.isRelic(item) && RelicUtils.getRelicType(item) == RelicType.FANS;
    }

    /**
     * Swings the main-hand fan when a player holding the Fans right-clicks the air or a block, as a left-click swings the
     * off-hand one. Right-clicking a block that can be used (a door, a chest) uses the block instead.
     *
     * @param e The event.
     */
    public static void handleInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        Player player = e.getPlayer();
        Block clicked = e.getClickedBlock();
        if (Objects.nonNull(clicked) && clicked.getType().isInteractable() && !AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
            return;
        }
        if (!isHolding(player)) {
            ItemStack offHand = player.getInventory().getItemInOffHand();
            if (!offHand.isEmpty() && !RelicTwinUtils.isTwin(offHand) && RelicUtils.isRelicWorld(player.getWorld().getName())) {
                RelicTwinUtils.sendOffHandNeeded(player, RelicType.FANS);
            }
            return;
        }
        if (RelicPairSwingUtils.canSwing(player)) {
            RelicPairSwingUtils.swingMainHand(player);
        }
    }

    /**
     * Swings the main-hand fan at the foe a player right-clicks with the Fans.
     *
     * @param e The event.
     * @return True if the click was used for a swing.
     */
    public static boolean handleInteractEntity(PlayerInteractEntityEvent e) {
        Player player = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || !isFans(player.getInventory().getItemInMainHand()) || !RelicPairSwingUtils.canSwing(player)) {
            return false;
        }
        Entity clicked = e.getRightClicked();
        if (clicked instanceof ComplexEntityPart part) {
            clicked = part.getParent();
        }
        if (!(clicked instanceof LivingEntity target) || !RelicUtils.isStrikeable(player, target)) {
            return false;
        }

        // A foe right-clicked for an ability that uses right-click (such as Jab) is left for the ability to see
        if (!RelicPairSwingUtils.usesRightClick(player)) {
            e.setCancelled(true);
        }
        RelicPairSwingUtils.strike(player, target);
        return true;
    }

    /**
     * Determines if the Fans are folded shut.
     *
     * @param item The Fans.
     * @return True if they are closed.
     */
    public static boolean isClosed(ItemStack item) {
        return CLOSED_STATE.equals(RelicItemFactory.getState(item));
    }

    /**
     * Opens Fans dropped while closed, so they never lie on the ground folded shut.
     *
     * @param item The item entity.
     */
    public static void handleItemSpawn(Item item) {
        ItemStack stack = item.getItemStack();
        if (isFans(stack) && isClosed(stack)) {
            ItemStack opened = stack.clone();
            RelicItemFactory.setState(opened, OPEN_STATE);
            item.setItemStack(opened);
        }
    }

    /**
     * Opens Fans that are put away while closed, so they only stay shut in the hand.
     *
     * @param e The event.
     */
    public static void handleHeldChange(PlayerItemHeldEvent e) {
        PlayerInventory inventory = e.getPlayer().getInventory();
        ItemStack previous = inventory.getItem(e.getPreviousSlot());
        if (isFans(previous) && isClosed(previous)) {
            ItemStack opened = previous.clone();
            RelicItemFactory.setState(opened, OPEN_STATE);
            inventory.setItem(e.getPreviousSlot(), opened);
        }
    }

    /**
     * Marks an ability that starts from the fans' slot as buffed and uses the fans' durability for it. Abilities whose
     * element has nothing to buff (such as an airbending ability without a range) are left alone.
     *
     * @param e The event.
     */
    public static void handleAbilityStart(AbilityStartEvent e) {
        Ability ability = e.getAbility();
        Player player = ability.getPlayer();
        if (Objects.isNull(player) || ability instanceof PassiveAbility || ability instanceof ComboAbility) {
            return;
        }
        if (!isHolding(player)) {
            remindOffHand(player);
            return;
        }
        if (!(ability instanceof CoreAbility coreAbility) || !isOnFansSlot(player, ability.getName())) {
            return;
        }
        if (!isBuffApplicable(coreAbility)) {
            return;
        }

        buffedAbilities.add(ability);
        int durability = RelicConfig.getInt("Fans.DurabilityPerUse");
        if (durability > 0) {
            player.damageItemStack(EquipmentSlot.HAND, durability);
        }
    }

    /**
     * Tells a player bending with the Fans but something else in their off-hand that the buff needs a free off-hand.
     */
    private static void remindOffHand(Player player) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (RelicUtils.getRelicType(mainHand) != RelicType.FANS || !RelicUtils.isRelic(mainHand)) {
            return;
        }
        if (RelicUtils.isRelicWorld(player.getWorld().getName()) && !player.getInventory().getItemInOffHand().isEmpty()) {
            RelicTwinUtils.sendOffHandNeeded(player, RelicType.FANS);
        }
    }

    /**
     * Determines if the ability is bound to the selected slot of a player whose Fans can give their buff.
     */
    private static boolean isOnFansSlot(Player player, String abilityName) {
        if (!canUsePowers(player)) {
            return false;
        }
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        return Objects.nonNull(bendingPlayer) && abilityName.equalsIgnoreCase(bendingPlayer.getBoundAbilityName());
    }

    /**
     * Determines if the Fans have something to buff on the ability, given its element.
     */
    private static boolean isBuffApplicable(CoreAbility ability) {
        Element element = getBaseElement(ability);
        if (element == Element.AIR) {
            return hasAttribute(ability, Attribute.RANGE);
        }
        if (element == Element.CHI) {
            return hasAttribute(ability, CHI_BLOCK_CHANCE);
        }
        return element == Element.WATER || element == Element.EARTH || element == Element.FIRE;
    }

    /**
     * Provides the element of the ability, or the parent element of its sub-element.
     */
    private static Element getBaseElement(Ability ability) {
        Element element = ability.getElement();
        if (element instanceof Element.SubElement subElement) {
            return subElement.getParentElement();
        }
        return element;
    }

    private static boolean hasAttribute(CoreAbility ability, String attribute) {
        Map<String, AttributeCache> attributes = CoreAbility.getAttributeCache(ability);
        if (Objects.isNull(attributes)) {
            return false;
        }
        for (String name : attributes.keySet()) {
            if (name.equalsIgnoreCase(attribute)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Applies the buff of a buffed ability's element to its attributes: airbending Range, firebending FireTicks and
     * chiblocking ChiBlockChance.
     *
     * @param e The event.
     */
    public static void applyAttributeBuff(AbilityRecalculateAttributeEvent e) {
        CoreAbility ability = e.getAbility();
        if (!buffedAbilities.contains(ability)) {
            return;
        }
        if (Objects.isNull(modificationKey)) {
            modificationKey = new NamespacedKey(AranarthCore.getInstance(), "relic_fans");
        }

        Element element = getBaseElement(ability);
        String attribute = e.getAttribute();
        if (element == Element.AIR && attribute.equalsIgnoreCase(Attribute.RANGE)) {
            e.addModification(AttributeModification.of(AttributeModifier.MULTIPLICATION, RelicConfig.getDouble("Fans.Buffs.AirRangeMultiplier"),
                    AttributeModification.PRIORITY_NORMAL, modificationKey));
        } else if (element == Element.FIRE && attribute.equalsIgnoreCase(Attribute.FIRE_TICK)) {
            e.addModification(AttributeModification.of(AttributeModifier.MULTIPLICATION, RelicConfig.getDouble("Fans.Buffs.FireTicksMultiplier"),
                    AttributeModification.PRIORITY_NORMAL, modificationKey));
        } else if (element == Element.CHI && attribute.equalsIgnoreCase(CHI_BLOCK_CHANCE)) {
            // Chances stored as a fraction (0.15) get the bonus as a fraction too
            double bonus = RelicConfig.getDouble("Fans.Buffs.ChiBlockChanceBonus");
            Object original = e.getOriginalValue();
            if ((original instanceof Double || original instanceof Float) && ((Number) original).doubleValue() <= 1.0) {
                bonus /= 100.0;
            }
            e.addModification(AttributeModification.of(AttributeModifier.ADDITION, bonus, AttributeModification.PRIORITY_NORMAL, modificationKey));
        }
    }

    /**
     * Shortens the cooldown of a waterbending ability bound to the fans' slot as it is added.
     *
     * @param e The event.
     */
    public static void applyCooldownBuff(PlayerCooldownChangeEvent e) {
        if (e.getResult() != PlayerCooldownChangeEvent.Result.ADDED || !(e.getPlayer() instanceof Player player)) {
            return;
        }
        CoreAbility ability = CoreAbility.getAbility(e.getAbility());
        if (Objects.isNull(ability) || getBaseElement(ability) != Element.WATER || !isOnFansSlot(player, e.getAbility())) {
            return;
        }

        e.setCooldown(Math.round(e.getCooldown() * RelicConfig.getDouble("Fans.Buffs.WaterCooldownMultiplier")));
    }

    /**
     * Raises the damage of a buffed earthbending ability.
     *
     * @param e The event.
     */
    public static void applyDamageBuff(AbilityDamageEntityEvent e) {
        Ability ability = e.getAbility();
        if (Objects.isNull(ability) || !buffedAbilities.contains(ability) || getBaseElement(ability) != Element.EARTH) {
            return;
        }
        e.setDamage(e.getDamage() * RelicConfig.getDouble("Fans.Buffs.EarthDamageMultiplier"));
    }

    /**
     * Doubles the burn of what a buffed firebending ability without a FireTicks attribute hits, once per target.
     *
     * @param e The event.
     */
    public static void applyBurnBuff(AbilityDamageEntityEvent e) {
        Ability ability = e.getAbility();
        if (Objects.isNull(ability) || !buffedAbilities.contains(ability) || getBaseElement(ability) != Element.FIRE) {
            return;
        }
        if (ability instanceof CoreAbility coreAbility && hasAttribute(coreAbility, Attribute.FIRE_TICK)) {
            return;
        }
        Entity target = e.getEntity();
        if (!doubledBurns.computeIfAbsent(ability, key -> new HashSet<>()).add(target.getUniqueId())) {
            return;
        }

        // The ability sets the target alight after the damage, so the burn is read a tick later
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            if (!target.isValid() || target.getFireTicks() <= 0) {
                return;
            }
            double multiplier = RelicConfig.getDouble("Fans.Buffs.FireTicksMultiplier");
            int maxTicks = RelicConfig.getInt("Fans.Buffs.FireMaxBurnTicks");
            int doubled = (int) Math.min(maxTicks, Math.round(target.getFireTicks() * multiplier));
            if (doubled > target.getFireTicks()) {
                target.setFireTicks(doubled);
            }
        });
    }
}
