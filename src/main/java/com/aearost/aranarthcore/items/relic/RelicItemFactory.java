package com.aearost.aranarthcore.items.relic;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.objects.Relic;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.JobUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.RelicConfig;
import com.aearost.aranarthcore.utils.RelicPairSwingUtils;
import com.aearost.aranarthcore.utils.RelicUtils;
import com.aearost.aranarthcore.utils.SwordRelicUtils;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Repairable;
import io.papermc.paper.datacomponent.item.Weapon;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.set.RegistrySet;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.inventory.meta.components.EquippableComponent;
import org.bukkit.persistence.PersistentDataType;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.RELIC_ID;
import static com.aearost.aranarthcore.objects.CustomKeys.RELIC_STATE;
import static com.aearost.aranarthcore.objects.CustomKeys.RELIC_TYPE;

/**
 * Builds relic items and keeps their lore, model state and anvil enchantments in line with the relic rules.
 */
public class RelicItemFactory {

    /** Players punch for 1 damage, so the item adds the rest of the configured total. */
    private static final double BASE_ATTACK_DAMAGE = 1.0;
    /** Players swing at 4 attacks a second, so the item adds the difference to the configured total. */
    private static final double BASE_ATTACK_SPEED = 4.0;
    private static final String DATE_FORMAT = "MMM d, yyyy";
    /** The ownership lock shown in the lore counts down in steps of this many milliseconds (15 minutes). */
    private static final long LOCK_LORE_STEP = 15 * 60_000L;

    /**
     * Creates the item of a relic instance.
     *
     * @param relic The relic.
     * @return The relic item.
     */
    public static ItemStack createItem(Relic relic) {
        RelicType type = relic.getType();
        ItemStack item = new ItemStack(type.getBaseMaterial(), 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setMaxStackSize(1);
        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), "relic_" + type.getId()));
        meta.getPersistentDataContainer().set(RELIC_TYPE, PersistentDataType.STRING, type.getId());
        meta.getPersistentDataContainer().set(RELIC_ID, PersistentDataType.STRING, relic.getId().toString());
        applyState(meta, getInitialState(type));
        meta.setDisplayName(ChatUtils.translateToColor(Lang.getDefault(type.getNameKey())));
        if (meta instanceof Damageable damageable) {
            damageable.setMaxDamage(RelicConfig.getInt(type.getConfigSection() + ".Durability"));
            // A stick, paper or leather has no damage value of its own, and without one the item never wears down
            damageable.setDamage(0);
        }
        applyAttributes(meta, type);
        if (type == RelicType.MASK) {
            EquippableComponent equippable = meta.getEquippable();
            equippable.setSlot(EquipmentSlot.HEAD);
            // No equipment asset: the head layer then renders the item's 3D model, like the Aranarthium 3D helmets
            equippable.setModel(null);
            equippable.setEquipSound(Sound.ITEM_ARMOR_EQUIP_IRON);
            meta.setEquippable(equippable);
        }
        meta.setLore(buildLore(relic));
        item.setItemMeta(meta);

        // Lava, fire and cactus must be able to destroy every relic, including the netherite Sword
        item.unsetData(DataComponentTypes.DAMAGE_RESISTANT);
        item.setData(DataComponentTypes.REPAIRABLE, Repairable.repairable(
                RegistrySet.keySetFromValues(RegistryKey.ITEM, List.of(type.getRepairMaterial().asItemType()))));
        // A stick, paper or leather is not a weapon, so the staff, the Fans and the Gauntlet are given one point of wear per hit
        if (type == RelicType.GLIDER || type == RelicType.FANS || type == RelicType.GAUNTLET) {
            item.setData(DataComponentTypes.WEAPON, Weapon.weapon().itemDamagePerAttack(1).build());
        }
        if (type.hasTwin()) {
            RelicPairSwingUtils.applyRelicComponents(item, type);
        }
        return item;
    }

    /**
     * Determines if the relic item has durability but no damage value, which leaves it unable to wear down.
     *
     * @param item The relic item.
     * @return True if the item needs a damage value of 0.
     */
    public static boolean isMissingDamage(ItemStack item) {
        return item.hasData(DataComponentTypes.MAX_DAMAGE) && !item.hasData(DataComponentTypes.DAMAGE);
    }

    /**
     * Gives Fans made before they became a melee weapon their attack stats and wear per hit. Other relics are left as
     * they are.
     *
     * @param item The relic item, changed in place.
     * @param type The relic type.
     */
    public static void refreshCombatStats(ItemStack item, RelicType type) {
        if (type != RelicType.FANS) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return;
        }

        if (Objects.isNull(meta.getAttributeModifiers(Attribute.ATTACK_DAMAGE)) || meta.getAttributeModifiers(Attribute.ATTACK_DAMAGE).isEmpty()) {
            applyAttributes(meta, type);
            item.setItemMeta(meta);
        }
        item.setData(DataComponentTypes.WEAPON, Weapon.weapon().itemDamagePerAttack(1).build());
    }

    /**
     * Sets the relic's attack or armor attributes to the totals in relics.yml. The Knives keep a fist's stats.
     */
    private static void applyAttributes(ItemMeta meta, RelicType type) {
        String section = type.getConfigSection();
        if (type == RelicType.MASK) {
            meta.addAttributeModifier(Attribute.ARMOR, new AttributeModifier(new NamespacedKey(AranarthCore.getInstance(), "relic_mask_armor"),
                    RelicConfig.getDouble(section + ".Armor"), AttributeModifier.Operation.ADD_NUMBER, type.getSlotGroup()));
            meta.addAttributeModifier(Attribute.ARMOR_TOUGHNESS, new AttributeModifier(new NamespacedKey(AranarthCore.getInstance(),
                    "relic_mask_toughness"), RelicConfig.getDouble(section + ".ArmorToughness"), AttributeModifier.Operation.ADD_NUMBER,
                    type.getSlotGroup()));
            return;
        }
        if (type == RelicType.KNIVES) {
            return;
        }

        // The vanilla keys make the tooltip show the totals, like on a sword
        meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(NamespacedKey.minecraft("base_attack_damage"),
                RelicConfig.getDouble(section + ".AttackDamage") - BASE_ATTACK_DAMAGE, AttributeModifier.Operation.ADD_NUMBER,
                type.getSlotGroup()));
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(NamespacedKey.minecraft("base_attack_speed"),
                RelicConfig.getDouble(section + ".AttackSpeed") - BASE_ATTACK_SPEED, AttributeModifier.Operation.ADD_NUMBER,
                type.getSlotGroup()));
        // The staff's built-in knockback is an attribute, as a grindstone would strip an enchantment (and pay EXP for it)
        if (type == RelicType.GLIDER) {
            meta.addAttributeModifier(Attribute.ATTACK_KNOCKBACK, new AttributeModifier(new NamespacedKey(AranarthCore.getInstance(),
                    "relic_glider_knockback"), RelicConfig.getDouble("Glider.Knockback"), AttributeModifier.Operation.ADD_NUMBER,
                    type.getSlotGroup()));
        }
    }

    /**
     * Provides the model state a new relic item of the type starts in: the Sword starts with its comet edge while Seiko's
     * Comet is active.
     *
     * @param type The relic type.
     * @return The state.
     */
    public static String getInitialState(RelicType type) {
        if (type == RelicType.SWORD) {
            return SwordRelicUtils.getCurrentState();
        }
        return type.getDefaultState();
    }

    /**
     * Creates an item that looks like a relic but is not one: it has no relic id, so it is never tracked, never treated
     * as a relic by any rule and cannot be turned into one. Used for the icons of the {@code /relic} GUI.
     *
     * @param type The relic type it shows.
     * @param name The colored display name.
     * @param lore The colored lore lines.
     * @return The display item.
     */
    public static ItemStack createDisplayItem(RelicType type, String name, List<String> lore) {
        ItemStack item = new ItemStack(type.getBaseMaterial(), 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), "relic_" + type.getId()));
        CustomModelDataComponent modelData = meta.getCustomModelDataComponent();
        modelData.setStrings(List.of(getInitialState(type)));
        meta.setCustomModelDataComponent(modelData);
        meta.setDisplayName(name);
        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Builds the lines that describe a relic type's stats, as shown in the {@code /relic} GUI.
     *
     * @param type The relic type.
     * @param viewer The player reading them.
     * @return The colored lines.
     */
    public static List<String> buildStatLines(RelicType type, Player viewer) {
        String section = type.getConfigSection();
        List<String> lines = new ArrayList<>();
        if (type == RelicType.MASK) {
            lines.add(ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_armor", "value", formatStat(RelicConfig.getDouble(section + ".Armor")))));
        } else if (type == RelicType.KNIVES) {
            lines.add(ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_bending_tool")));
        } else {
            lines.add(ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_stats_weapon", "damage",
                    formatStat(RelicConfig.getDouble(section + ".AttackDamage")), "speed", formatStat(RelicConfig.getDouble(section + ".AttackSpeed")))));
        }
        return lines;
    }

    private static String formatStat(double value) {
        return value == Math.floor(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    /**
     * Provides the model state of the Knives for the number of knives left: three knives, two, one or an empty sheath.
     *
     * @param knives The knives left.
     * @return The state.
     */
    public static String getKnivesState(int knives) {
        int maxKnives = Math.max(1, RelicConfig.getInt("Knives.MaxKnives"));
        if (knives <= 0) {
            return "empty";
        }
        // Thirds of a full set, so the default 32 gives 1-10, 11-21 and 22-32
        if (knives * 3 > maxKnives * 2) {
            return "3";
        }
        if (knives * 3 > maxKnives) {
            return "2";
        }
        return "1";
    }

    /**
     * Builds the relic's lore: its power, owner, when it was obtained and the ownership lock if one is running.
     *
     * @param relic The relic.
     * @return The colored lore lines.
     */
    public static List<String> buildLore(Relic relic) {
        RelicType type = relic.getType();
        String ownerName = AranarthUtils.getNickname(Bukkit.getOfflinePlayer(relic.getOwnerUuid()));
        String obtained = new SimpleDateFormat(DATE_FORMAT).format(new Date(relic.getObtainedAt()));

        List<String> lore = new ArrayList<>();
        lore.add(ChatUtils.translateToColor(Lang.getDefault(type.getPowerKey())));
        lore.add("");
        lore.add(ChatUtils.translateToColor(Lang.getDefault("relic.lore_owner", "owner", ownerName)));
        lore.add(ChatUtils.translateToColor(Lang.getDefault("relic.lore_obtained", "date", obtained)));
        if (relic.isLocked()) {
            // Rounded up to whole steps, as every lore change replaces the item and resets the holder's attack charge
            long remaining = relic.getLockUntil() - System.currentTimeMillis();
            String timeLeft = JobUtils.formatCooldown((remaining + LOCK_LORE_STEP - 1) / LOCK_LORE_STEP * LOCK_LORE_STEP);
            lore.add(ChatUtils.translateToColor(Lang.getDefault("relic.lore_locked", "time", timeLeft)));
        }
        lore.add("");
        lore.add(ChatUtils.translateToColor(Lang.getDefault("relic.lore_tag")));
        return lore;
    }

    /**
     * Replaces the item's lore.
     *
     * @param item The relic item.
     * @param lore The colored lore lines.
     */
    public static void applyLore(ItemStack item, List<String> lore) {
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return;
        }
        meta.setLore(lore);
        item.setItemMeta(meta);
    }

    /**
     * Determines if the relic item has a model state.
     *
     * @param item The relic item.
     * @return True if a state is stored on it.
     */
    public static boolean hasState(ItemStack item) {
        return item.getPersistentDataContainer().has(RELIC_STATE, PersistentDataType.STRING);
    }

    /**
     * Provides the relic item's model state.
     *
     * @param item The relic item.
     * @return The state, or null if it has none.
     */
    public static String getState(ItemStack item) {
        return item.getPersistentDataContainer().get(RELIC_STATE, PersistentDataType.STRING);
    }

    /**
     * Sets the relic item's model state, which the resource pack uses to pick its model.
     *
     * @param item The relic item.
     * @param state The state, such as {@code open} or {@code 3}.
     */
    public static void setState(ItemStack item, String state) {
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return;
        }
        applyState(meta, state);
        item.setItemMeta(meta);
    }

    /**
     * Stores the state on the meta and mirrors it into the first custom model data string.
     */
    private static void applyState(ItemMeta meta, String state) {
        meta.getPersistentDataContainer().set(RELIC_STATE, PersistentDataType.STRING, state);
        CustomModelDataComponent modelData = meta.getCustomModelDataComponent();
        modelData.setStrings(List.of(state));
        meta.setCustomModelDataComponent(modelData);
    }

    /**
     * Applies an enchanted book to a relic in an anvil. Vanilla anvils refuse most of them, as the paper, stick and leather
     * bases cannot be enchanted, so the result is built here for every relic. Only the relic's allowed enchantments are
     * applied, combining equal levels like vanilla.
     *
     * @param relicItem The relic in the left slot.
     * @param book The enchanted book in the right slot.
     * @param renameText The name typed into the anvil, or null if none.
     * @return The result and its cost, or null if the book adds nothing to the relic.
     */
    public static AnvilResult applyEnchantedBook(ItemStack relicItem, ItemStack book, String renameText) {
        RelicType type = RelicUtils.getRelicType(relicItem);
        if (Objects.isNull(type) || !(book.getItemMeta() instanceof EnchantmentStorageMeta bookMeta)) {
            return null;
        }

        ItemStack result = relicItem.clone();
        ItemMeta meta = result.getItemMeta();
        int cost = 0;
        for (Map.Entry<Enchantment, Integer> entry : bookMeta.getStoredEnchants().entrySet()) {
            Enchantment enchantment = entry.getKey();
            int bookLevel = entry.getValue();
            if (!type.isEnchantmentAllowed(enchantment) || isConflicting(meta, enchantment)) {
                continue;
            }

            int currentLevel = meta.getEnchantLevel(enchantment);
            int newLevel;
            if (currentLevel == bookLevel && bookLevel < enchantment.getMaxLevel()) {
                newLevel = bookLevel + 1;
            } else {
                newLevel = Math.max(currentLevel, bookLevel);
            }
            if (newLevel == currentLevel) {
                continue;
            }
            meta.addEnchant(enchantment, newLevel, true);
            // Books cost half, like in vanilla
            cost += Math.max(1, enchantment.getAnvilCost() / 2) * newLevel;
        }
        if (cost == 0) {
            return null;
        }

        if (Objects.nonNull(renameText) && !renameText.isBlank()) {
            meta.setDisplayName(renameText);
            cost++;
        }
        result.setItemMeta(meta);

        int relicWork = Objects.requireNonNullElse(relicItem.getData(DataComponentTypes.REPAIR_COST), 0);
        int bookWork = Objects.requireNonNullElse(book.getData(DataComponentTypes.REPAIR_COST), 0);
        result.setData(DataComponentTypes.REPAIR_COST, Math.max(relicWork, bookWork) * 2 + 1);
        return new AnvilResult(result, cost + relicWork + bookWork);
    }

    /**
     * Determines if the enchantment conflicts with a different enchantment already on the item.
     */
    private static boolean isConflicting(ItemMeta meta, Enchantment enchantment) {
        for (Enchantment existing : meta.getEnchants().keySet()) {
            if (!existing.equals(enchantment) && existing.conflictsWith(enchantment)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Determines if every enchantment on the relic item is allowed for its type.
     *
     * @param item The relic item.
     * @return True if the item holds no enchantment outside its whitelist.
     */
    public static boolean hasOnlyAllowedEnchantments(ItemStack item) {
        RelicType type = RelicUtils.getRelicType(item);
        if (Objects.isNull(type)) {
            return true;
        }
        for (Enchantment enchantment : item.getEnchantments().keySet()) {
            if (!type.isEnchantmentAllowed(enchantment)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Stores the result of applying a book to a relic in an anvil.
     *
     * @param item The enchanted relic.
     * @param cost The level cost.
     */
    public record AnvilResult(ItemStack item, int cost) {
    }
}
