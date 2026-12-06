package com.aearost.aranarthcore.enums;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlotGroup;

import java.util.Objects;
import java.util.Set;

/**
 * Represents the seven Avatar relics, with the persisted id, base item and enchantment rules of each.
 */
public enum RelicType {

    FANS("fans", "Fans", "open", Material.PAPER, Material.GOLD_INGOT, EquipmentSlotGroup.MAINHAND,
            Set.of(Enchantment.UNBREAKING)),
    KNIVES("knives", "Knives", "3", Material.STICK, Material.IRON_INGOT, EquipmentSlotGroup.MAINHAND,
            Set.of(Enchantment.UNBREAKING)),
    GLIDER("glider", "Glider", "closed", Material.STICK, Material.STICK, EquipmentSlotGroup.MAINHAND,
            Set.of(Enchantment.UNBREAKING, Enchantment.KNOCKBACK)),
    SWORD("sword", "Sword", "normal", Material.NETHERITE_SWORD, Material.NETHERITE_SCRAP, EquipmentSlotGroup.MAINHAND,
            Set.of(Enchantment.SHARPNESS, Enchantment.SMITE, Enchantment.BANE_OF_ARTHROPODS, Enchantment.KNOCKBACK,
            Enchantment.FIRE_ASPECT, Enchantment.LOOTING, Enchantment.SWEEPING_EDGE, Enchantment.UNBREAKING)),
    GAUNTLET("glove", "Glove", "charging", Material.LEATHER, Material.LEATHER, EquipmentSlotGroup.MAINHAND,
            Set.of(Enchantment.UNBREAKING)),
    HOOKS("hooks", "HookSwords", "normal", Material.IRON_SWORD, Material.IRON_INGOT, EquipmentSlotGroup.MAINHAND,
            Set.of(Enchantment.UNBREAKING, Enchantment.SHARPNESS, Enchantment.SMITE, Enchantment.BANE_OF_ARTHROPODS,
            Enchantment.LOOTING)),
    MASK("mask", "Mask", "normal", Material.IRON_HELMET, Material.IRON_INGOT, EquipmentSlotGroup.HEAD,
            Set.of(Enchantment.UNBREAKING, Enchantment.PROTECTION, Enchantment.THORNS, Enchantment.RESPIRATION,
            Enchantment.AQUA_AFFINITY));

    /** Stored in the item's PDC and the database, so it must never change. */
    private final String id;
    /** The section of this relic in relics.yml. */
    private final String configSection;
    /** The model state a newly created relic starts in. */
    private final String defaultState;
    private final Material baseMaterial;
    private final Material repairMaterial;
    /** The slot the relic's attributes apply in. */
    private final EquipmentSlotGroup slotGroup;
    /** The enchantments the relic may receive in an anvil, besides Mending which every relic allows. */
    private final Set<Enchantment> allowedEnchantments;

    RelicType(String id, String configSection, String defaultState, Material baseMaterial, Material repairMaterial,
            EquipmentSlotGroup slotGroup, Set<Enchantment> allowedEnchantments) {
        this.id = id;
        this.configSection = configSection;
        this.defaultState = defaultState;
        this.baseMaterial = baseMaterial;
        this.repairMaterial = repairMaterial;
        this.slotGroup = slotGroup;
        this.allowedEnchantments = allowedEnchantments;
    }

    /**
     * Provides the relic type with the given persisted id or command name.
     *
     * @param id The persisted id, such as {@code fans}, or the name typed in commands, such as {@code gauntlet}.
     * @return The relic type, or null if no relic type has that id or name.
     */
    public static RelicType fromId(String id) {
        if (Objects.isNull(id)) {
            return null;
        }
        for (RelicType type : values()) {
            if (type.id.equalsIgnoreCase(id) || type.getCommandName().equalsIgnoreCase(id)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Provides the name typed for the relic in commands. It is the persisted id, except for the Gauntlet, whose id stays
     * {@code glove} from before it was renamed.
     *
     * @return The command name.
     */
    public String getCommandName() {
        return this == GAUNTLET ? "gauntlet" : id;
    }

    /**
     * Determines if the relic may hold the enchantment.
     *
     * @param enchantment The enchantment.
     * @return True if the enchantment is Mending or on the relic's whitelist.
     */
    public boolean isEnchantmentAllowed(Enchantment enchantment) {
        return enchantment.equals(Enchantment.MENDING) || allowedEnchantments.contains(enchantment);
    }

    /**
     * Determines if the relic is held as a pair: while it is in the selected slot, a display-only twin is shown in the
     * empty off-hand, and its powers only work with that twin.
     *
     * @return True if the relic has an off-hand twin.
     */
    public boolean hasTwin() {
        return this == FANS || this == HOOKS;
    }

    /**
     * Provides the lang key of the relic's display name.
     *
     * @return The lang key.
     */
    public String getNameKey() {
        return "relic.name_" + id;
    }

    /**
     * Provides the lang key of the relic's power description shown in its lore.
     *
     * @return The lang key.
     */
    public String getPowerKey() {
        return "relic.lore_power_" + id;
    }

    public String getId() {
        return id;
    }

    public String getConfigSection() {
        return configSection;
    }

    public String getDefaultState() {
        return defaultState;
    }

    public Material getBaseMaterial() {
        return baseMaterial;
    }

    public Material getRepairMaterial() {
        return repairMaterial;
    }

    public EquipmentSlotGroup getSlotGroup() {
        return slotGroup;
    }

    public Set<Enchantment> getAllowedEnchantments() {
        return allowedEnchantments;
    }
}
