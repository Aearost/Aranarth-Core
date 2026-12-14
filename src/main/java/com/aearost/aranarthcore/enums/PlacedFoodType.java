package com.aearost.aranarthcore.enums;

import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.utils.CustomItemUtils;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.Objects;

/**
 * Represents every food that can be set down in the world, either on the ground or on a Plate, with how many bites it
 * takes and how much food it gives in total. Foods left out, such as Rotten Flesh, can never be placed.
 */
public enum PlacedFoodType {

    APPLE(Material.APPLE, Placement.GROUND, 1, 4, 2.4F, Model.FLAT, null),
    GOLDEN_APPLE(Material.GOLDEN_APPLE, Placement.GROUND, 1, 4, 9.6F, Model.PENDING, null),
    ENCHANTED_GOLDEN_APPLE(Material.ENCHANTED_GOLDEN_APPLE, Placement.GROUND, 1, 4, 9.6F, Model.PENDING, null),
    CHORUS_FRUIT(Material.CHORUS_FRUIT, Placement.PLATE, 1, 4, 2.4F, Model.FLAT, null),
    BREAD(Material.BREAD, Placement.GROUND, 3, 5, 6F, Model.PENDING, null),
    PUMPKIN_PIE(Material.PUMPKIN_PIE, Placement.GROUND, 4, 8, 4.8F, Model.SHOW, null),
    MUSHROOM_STEW(Material.MUSHROOM_STEW, Placement.GROUND, 2, 6, 7.2F, Model.PENDING, Material.BOWL),
    BEETROOT_SOUP(Material.BEETROOT_SOUP, Placement.GROUND, 2, 6, 7.2F, Model.PENDING, Material.BOWL),
    SUSPICIOUS_STEW(Material.SUSPICIOUS_STEW, Placement.GROUND, 2, 6, 7.2F, Model.PENDING, Material.BOWL),
    RABBIT_STEW(Material.RABBIT_STEW, Placement.GROUND, 3, 10, 12F, Model.PENDING, Material.BOWL),
    HONEY_BOTTLE(Material.HONEY_BOTTLE, Placement.GROUND, 1, 6, 1.2F, Model.PENDING, Material.GLASS_BOTTLE),
    GOLDEN_CARROT(Material.GOLDEN_CARROT, Placement.GROUND, 1, 6, 14.4F, Model.PENDING, null),
    CARROT(Material.CARROT, Placement.GROUND, 1, 3, 3.6F, Model.FLAT, null),
    POTATO(Material.POTATO, Placement.GROUND, 1, 1, 0.6F, Model.FLAT, null),
    BAKED_POTATO(Material.BAKED_POTATO, Placement.GROUND, 1, 5, 6F, Model.PENDING, null),
    BEETROOT(Material.BEETROOT, Placement.GROUND, 1, 1, 1.2F, Model.FLAT, null),
    COOKIE(Material.COOKIE, Placement.PLATE, 1, 2, 0.4F, Model.FLAT, null),
    MELON_SLICE(Material.MELON_SLICE, Placement.PLATE, 1, 2, 1.2F, Model.FLAT, null),
    SWEET_BERRIES(Material.SWEET_BERRIES, Placement.PLATE, 1, 2, 0.4F, Model.FLAT, null),
    GLOW_BERRIES(Material.GLOW_BERRIES, Placement.PLATE, 1, 2, 0.4F, Model.FLAT, null),
    DRIED_KELP(Material.DRIED_KELP, Placement.PLATE, 1, 1, 0.6F, Model.FLAT, null),
    BEEF(Material.BEEF, Placement.PLATE, 1, 3, 1.8F, Model.FLAT, null),
    COOKED_BEEF(Material.COOKED_BEEF, Placement.PLATE, 1, 8, 12.8F, Model.FLAT, null),
    PORKCHOP(Material.PORKCHOP, Placement.PLATE, 1, 3, 1.8F, Model.FLAT, null),
    COOKED_PORKCHOP(Material.COOKED_PORKCHOP, Placement.PLATE, 1, 8, 12.8F, Model.FLAT, null),
    CHICKEN(Material.CHICKEN, Placement.PLATE, 1, 2, 1.2F, Model.FLAT, null),
    COOKED_CHICKEN(Material.COOKED_CHICKEN, Placement.PLATE, 1, 6, 7.2F, Model.FLAT, null),
    MUTTON(Material.MUTTON, Placement.PLATE, 1, 2, 1.2F, Model.FLAT, null),
    COOKED_MUTTON(Material.COOKED_MUTTON, Placement.PLATE, 1, 6, 9.6F, Model.FLAT, null),
    RABBIT(Material.RABBIT, Placement.PLATE, 1, 3, 1.8F, Model.FLAT, null),
    COOKED_RABBIT(Material.COOKED_RABBIT, Placement.PLATE, 1, 5, 6F, Model.FLAT, null),
    COD(Material.COD, Placement.PLATE, 1, 2, 0.4F, Model.FLAT, null),
    COOKED_COD(Material.COOKED_COD, Placement.PLATE, 1, 5, 6F, Model.FLAT, null),
    SALMON(Material.SALMON, Placement.PLATE, 1, 2, 0.4F, Model.FLAT, null),
    COOKED_SALMON(Material.COOKED_SALMON, Placement.PLATE, 1, 6, 9.6F, Model.FLAT, null),
    TROPICAL_FISH(Material.TROPICAL_FISH, Placement.PLATE, 1, 1, 0.2F, Model.FLAT, null),
    HONEY_GLAZED_HAM(CustomKeys.HONEY_GLAZED_HAM, Material.COOKED_PORKCHOP, Placement.GROUND, 1, 8, 12.8F, Model.PENDING),
    GOD_APPLE_FRAGMENT(CustomKeys.GOD_APPLE_FRAGMENT, Material.GOLD_NUGGET, Placement.PLATE, 1, 2, 0.4F, Model.FLAT),
    GREEN_APPLE(ProduceType.GREEN_APPLE, Placement.GROUND, 1, 4, 2.4F, Model.FLAT),
    PEAR(ProduceType.PEAR, Placement.GROUND, 1, 4, 2.8F, Model.FLAT),
    CHERRY(ProduceType.CHERRY, Placement.PLATE, 1, 1, 0.4F, Model.FLAT),
    DATE(ProduceType.DATE, Placement.PLATE, 1, 2, 1.6F, Model.FLAT),
    COCONUT(ProduceType.COCONUT, Placement.GROUND, 2, 6, 4.8F, Model.PENDING),
    BANANA(ProduceType.BANANA, Placement.GROUND, 1, 4, 3F, Model.FLAT),
    LEMON(ProduceType.LEMON, Placement.GROUND, 1, 3, 2.4F, Model.FLAT),
    ORANGE(ProduceType.ORANGE, Placement.GROUND, 1, 3, 2.4F, Model.FLAT),
    LIME(ProduceType.LIME, Placement.GROUND, 1, 3, 2.4F, Model.FLAT),
    MANGO(ProduceType.MANGO, Placement.GROUND, 1, 5, 3.6F, Model.FLAT),
    OLIVE(ProduceType.OLIVE, Placement.PLATE, 1, 1, 0.6F, Model.FLAT),
    PLUM(ProduceType.PLUM, Placement.GROUND, 1, 3, 1.8F, Model.FLAT),
    PEACH(ProduceType.PEACH, Placement.GROUND, 1, 4, 2.4F, Model.FLAT),
    POMEGRANATE(ProduceType.POMEGRANATE, Placement.GROUND, 1, 3, 2.4F, Model.FLAT),
    APRICOT(ProduceType.APRICOT, Placement.GROUND, 1, 2, 1.2F, Model.FLAT),
    FIG(ProduceType.FIG, Placement.GROUND, 1, 2, 1.6F, Model.FLAT),
    AVOCADO(ProduceType.AVOCADO, Placement.GROUND, 1, 4, 4.8F, Model.FLAT),
    PERSIMMON(ProduceType.PERSIMMON, Placement.GROUND, 1, 4, 2.4F, Model.FLAT),
    LYCHEE(ProduceType.LYCHEE, Placement.PLATE, 1, 1, 0.6F, Model.FLAT),
    BLUEBERRY(ProduceType.BLUEBERRY, Placement.PLATE, 1, 2, 0.4F, Model.FLAT),
    RASPBERRY(ProduceType.RASPBERRY, Placement.PLATE, 1, 2, 0.4F, Model.FLAT),
    BLACKBERRY(ProduceType.BLACKBERRY, Placement.PLATE, 1, 2, 0.6F, Model.FLAT),
    STRAWBERRY(ProduceType.STRAWBERRY, Placement.PLATE, 1, 2, 1.2F, Model.FLAT),
    PINEAPPLE(ProduceType.PINEAPPLE, Placement.GROUND, 2, 8, 9.6F, Model.PENDING),
    CORN(ProduceType.CORN, Placement.GROUND, 1, 3, 2.4F, Model.PENDING),
    TOMATO(ProduceType.TOMATO, Placement.GROUND, 1, 3, 1.8F, Model.FLAT),
    GREEN_GRAPES(ProduceType.GREEN_GRAPES, Placement.PLATE, 1, 2, 0.6F, Model.FLAT),
    RED_GRAPES(ProduceType.RED_GRAPES, Placement.PLATE, 1, 2, 0.6F, Model.FLAT),
    GREEN_BELL_PEPPER(ProduceType.GREEN_BELL_PEPPER, Placement.GROUND, 1, 3, 1.8F, Model.PENDING),
    YELLOW_BELL_PEPPER(ProduceType.YELLOW_BELL_PEPPER, Placement.GROUND, 1, 3, 1.8F, Model.PENDING),
    ORANGE_BELL_PEPPER(ProduceType.ORANGE_BELL_PEPPER, Placement.GROUND, 1, 3, 1.8F, Model.PENDING),
    RED_BELL_PEPPER(ProduceType.RED_BELL_PEPPER, Placement.GROUND, 1, 3, 1.8F, Model.PENDING),
    CABBAGE(ProduceType.CABBAGE, Placement.GROUND, 1, 3, 2.4F, Model.PENDING),
    LETTUCE(ProduceType.LETTUCE, Placement.GROUND, 1, 2, 1.2F, Model.PENDING),
    SWEET_POTATO(ProduceType.SWEET_POTATO, Placement.GROUND, 1, 1, 0.6F, Model.FLAT),
    CANTALOUPE_SLICE(ProduceType.CANTALOUPE_SLICE, Placement.PLATE, 1, 2, 1.2F, Model.FLAT),
    KIWI(ProduceType.KIWI, Placement.GROUND, 1, 3, 1.8F, Model.FLAT),
    PRICKLY_PEAR(ProduceType.PRICKLY_PEAR, Placement.GROUND, 1, 4, 2.8F, Model.FLAT),
    ROASTED_ACORN(ProduceType.ROASTED_ACORN, Placement.PLATE, 1, 2, 1.6F, Model.FLAT);

    private final Material material;
    private final ProduceType produce;
    private final NamespacedKey customKey;
    private final Placement placement;
    private final int bites;
    private final int nutrition;
    private final float saturation;
    private final Model model;
    private final Material leftover;

    PlacedFoodType(Material material, Placement placement, int bites, int nutrition, float saturation, Model model, Material leftover) {
        this(material, null, null, placement, bites, nutrition, saturation, model, leftover);
    }

    PlacedFoodType(ProduceType produce, Placement placement, int bites, int nutrition, float saturation, Model model) {
        this(produce.getBaseMaterial(), produce, null, placement, bites, nutrition, saturation, model, null);
    }

    PlacedFoodType(NamespacedKey customKey, Material material, Placement placement, int bites, int nutrition, float saturation, Model model) {
        this(material, null, customKey, placement, bites, nutrition, saturation, model, null);
    }

    PlacedFoodType(Material material, ProduceType produce, NamespacedKey customKey, Placement placement, int bites, int nutrition,
            float saturation, Model model, Material leftover) {
        this.material = material;
        this.produce = produce;
        this.customKey = customKey;
        this.placement = placement;
        this.bites = bites;
        this.nutrition = nutrition;
        this.saturation = saturation;
        this.model = model;
        this.leftover = leftover;
    }

    /**
     * Provides the placed food type of the item. Produce and custom foods are matched by their identity, and any other
     * custom item is never a placed food, even when it is made from a food such as a Cooked Porkchop.
     *
     * @param item The item.
     * @return The placed food type, or null if the item cannot be placed.
     */
    public static PlacedFoodType of(ItemStack item) {
        if (Objects.isNull(item) || item.isEmpty()) {
            return null;
        }
        ProduceType produceType = Produce.getType(item);
        NamespacedKey identity = CustomItemUtils.getIdentityKey(item);
        for (PlacedFoodType type : values()) {
            if (Objects.nonNull(produceType)) {
                if (type.produce == produceType) {
                    return type;
                }
            } else if (Objects.nonNull(identity)) {
                if (identity.equals(type.customKey) && item.getType() == type.material) {
                    return type;
                }
            } else if (Objects.isNull(type.produce) && Objects.isNull(type.customKey) && item.getType() == type.material) {
                return type;
            }
        }
        return null;
    }

    /**
     * Provides the placed food type stored on a placed food's entity.
     *
     * @param id The stored id.
     * @return The type, or null if no type has that id.
     */
    public static PlacedFoodType fromId(String id) {
        if (Objects.isNull(id)) {
            return null;
        }
        for (PlacedFoodType type : values()) {
            if (type.getId().equals(id)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Provides the id stored on a placed food's entity, which also names its 3D models, such as
     * {@code aranarthcore:placed_pumpkin_pie_0}.
     *
     * @return The id.
     */
    public String getId() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Provides the hunger one bite restores. The total is split evenly, with any leftover hunger on the first bites, so all
     * of the bites together give exactly the total.
     *
     * @param bite The bite, counted from 0.
     * @return The hunger.
     */
    public int getBiteNutrition(int bite) {
        int base = nutrition / bites;
        return base + (bite < nutrition - base * bites ? 1 : 0);
    }

    /**
     * Provides the saturation one bite restores, an even share of the total.
     *
     * @return The saturation.
     */
    public float getBiteSaturation() {
        return saturation / bites;
    }

    /**
     * Determines if the food can be put on a Plate. Every plate food can, and so can most ground foods, which then lie flat
     * on it like any other food. Pies, stews and the biggest foods are too large for a quarter of a Plate.
     *
     * @return True if the food can be put on a Plate.
     */
    public boolean fitsOnPlate() {
        return switch (this) {
            case PUMPKIN_PIE, MUSHROOM_STEW, BEETROOT_SOUP, SUSPICIOUS_STEW, RABBIT_STEW, COCONUT, HONEY_GLAZED_HAM -> false;
            default -> true;
        };
    }

    public Material getMaterial() {
        return material;
    }

    public Placement getPlacement() {
        return placement;
    }

    public int getBites() {
        return bites;
    }

    public Model getModel() {
        return model;
    }

    /**
     * Provides the container left once the food is eaten up, such as the Bowl of a stew.
     *
     * @return The container, or null if nothing is left.
     */
    public Material getLeftover() {
        return leftover;
    }

    /**
     * Represents where a food can be set down.
     */
    public enum Placement {
        /** Placed on top of a block, or on a Plate. */
        GROUND,
        /** Only placed on a Plate. */
        PLATE
    }

    /**
     * Represents how a placed food is shown.
     */
    public enum Model {
        /** The food's own item, lying flat. */
        FLAT,
        /** A 3D model per bite stage, {@code aranarthcore:placed_<id>_<bites taken>}. */
        SHOW,
        /** Will get a 3D model per bite stage, and lies flat like {@link #FLAT} until those models are made. */
        PENDING
    }
}
