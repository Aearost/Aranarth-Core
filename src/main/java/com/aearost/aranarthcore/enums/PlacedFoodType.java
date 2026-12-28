package com.aearost.aranarthcore.enums;

import com.aearost.aranarthcore.items.pastry.Pastry;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.utils.CustomItemUtils;
import com.dre.brewery.Brew;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.Objects;

/**
 * Represents every food that can be set down in the world, either on the ground or on a Plate, with how many bites it
 * takes and how much food it gives in total. Foods left out, such as Rotten Flesh, can never be placed. An empty Glass
 * Bottle or Bowl can be set down too, as a placed food with no bites that is already empty.
 *
 * <p>Potions and BreweryX brews are drinks: one sip, no food, and every effect read from the item itself. Splash and
 * Lingering Potions are only shown, and shatter into their effect when broken.
 *
 * <p>Drinking cups such as a Wine Glass are one type, whose cup, drink and placement are handled by {@link
 * com.aearost.aranarthcore.utils.DrinkwareUtils}.
 */
public enum PlacedFoodType {

    APPLE(Material.APPLE, Placement.GROUND, 1, 4, 2.4F, Model.FLAT, null),
    GOLDEN_APPLE(Material.GOLDEN_APPLE, Placement.GROUND, 1, 4, 9.6F, Model.SHOW, null),
    ENCHANTED_GOLDEN_APPLE(Material.ENCHANTED_GOLDEN_APPLE, Placement.GROUND, 1, 4, 9.6F, Model.SHOW, null),
    CHORUS_FRUIT(Material.CHORUS_FRUIT, Placement.PLATE, 1, 4, 2.4F, Model.FLAT, null),
    BREAD(Material.BREAD, Placement.GROUND, 3, 5, 6F, Model.SHOW, null),
    PUMPKIN_PIE(Material.PUMPKIN_PIE, Placement.GROUND, 4, 8, 4.8F, Model.SHOW, null),
    MUSHROOM_STEW(Material.MUSHROOM_STEW, Placement.GROUND, 2, 6, 7.2F, Model.SHOW, Material.BOWL),
    BEETROOT_SOUP(Material.BEETROOT_SOUP, Placement.GROUND, 2, 6, 7.2F, Model.SHOW, Material.BOWL),
    SUSPICIOUS_STEW(Material.SUSPICIOUS_STEW, Placement.GROUND, 2, 6, 7.2F, Model.SHOW, Material.BOWL),
    RABBIT_STEW(Material.RABBIT_STEW, Placement.GROUND, 3, 10, 12F, Model.SHOW, Material.BOWL),
    HONEY_BOTTLE(Material.HONEY_BOTTLE, Placement.GROUND, 1, 6, 1.2F, Model.SHOW, Material.GLASS_BOTTLE),
    GLASS_BOTTLE(Material.GLASS_BOTTLE, Placement.GROUND, 0, 0, 0F, Model.SHOW, Material.GLASS_BOTTLE),
    BOWL(Material.BOWL, Placement.GROUND, 0, 0, 0F, Model.SHOW, Material.BOWL),
    POTION(Material.POTION, Placement.GROUND, 1, 0, 0F, Model.SHOW, Material.GLASS_BOTTLE),
    BREW(Material.POTION, Placement.GROUND, 1, 0, 0F, Model.SHOW, Material.GLASS_BOTTLE),
    SPLASH_POTION(Material.SPLASH_POTION, Placement.GROUND, 0, 0, 0F, Model.SHOW, null),
    LINGERING_POTION(Material.LINGERING_POTION, Placement.GROUND, 0, 0, 0F, Model.SHOW, null),
    GOLDEN_CARROT(Material.GOLDEN_CARROT, Placement.GROUND, 1, 6, 14.4F, Model.SHOW, null),
    CARROT(Material.CARROT, Placement.GROUND, 1, 3, 3.6F, Model.FLAT, null),
    POTATO(Material.POTATO, Placement.GROUND, 1, 1, 0.6F, Model.FLAT, null),
    BAKED_POTATO(Material.BAKED_POTATO, Placement.GROUND, 1, 5, 6F, Model.SHOW, null),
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
    HONEY_GLAZED_HAM(CustomKeys.HONEY_GLAZED_HAM, Material.COOKED_PORKCHOP, Placement.GROUND, 1, 8, 12.8F, Model.SHOW),
    GOD_APPLE_FRAGMENT(CustomKeys.GOD_APPLE_FRAGMENT, Material.GOLD_NUGGET, Placement.PLATE, 1, 2, 0.4F, Model.FLAT),
    DRINKWARE(CustomKeys.DRINKWARE, Material.PAPER, Placement.GROUND, 1, 0, 0F, Model.SHOW),
    GREEN_APPLE(ProduceType.GREEN_APPLE, Placement.GROUND, 1, 4, 2.4F, Model.FLAT),
    PEAR(ProduceType.PEAR, Placement.GROUND, 1, 4, 2.8F, Model.FLAT),
    CHERRY(ProduceType.CHERRY, Placement.PLATE, 1, 1, 0.4F, Model.FLAT),
    DATE(ProduceType.DATE, Placement.PLATE, 1, 2, 1.6F, Model.FLAT),
    COCONUT(ProduceType.COCONUT, Placement.GROUND, 2, 6, 4.8F, Model.SHOW),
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
    PINEAPPLE(ProduceType.PINEAPPLE, Placement.GROUND, 2, 8, 9.6F, Model.SHOW),
    CORN(ProduceType.CORN, Placement.GROUND, 1, 3, 2.4F, Model.FLAT),
    TOMATO(ProduceType.TOMATO, Placement.GROUND, 1, 3, 1.8F, Model.FLAT),
    GREEN_GRAPES(ProduceType.GREEN_GRAPES, Placement.PLATE, 1, 2, 0.6F, Model.FLAT),
    RED_GRAPES(ProduceType.RED_GRAPES, Placement.PLATE, 1, 2, 0.6F, Model.FLAT),
    GREEN_BELL_PEPPER(ProduceType.GREEN_BELL_PEPPER, Placement.GROUND, 1, 3, 1.8F, Model.FLAT),
    YELLOW_BELL_PEPPER(ProduceType.YELLOW_BELL_PEPPER, Placement.GROUND, 1, 3, 1.8F, Model.FLAT),
    ORANGE_BELL_PEPPER(ProduceType.ORANGE_BELL_PEPPER, Placement.GROUND, 1, 3, 1.8F, Model.FLAT),
    RED_BELL_PEPPER(ProduceType.RED_BELL_PEPPER, Placement.GROUND, 1, 3, 1.8F, Model.FLAT),
    CABBAGE(ProduceType.CABBAGE, Placement.GROUND, 1, 3, 2.4F, Model.SHOW),
    LETTUCE(ProduceType.LETTUCE, Placement.GROUND, 1, 2, 1.2F, Model.SHOW),
    SWEET_POTATO(ProduceType.SWEET_POTATO, Placement.GROUND, 1, 1, 0.6F, Model.FLAT),
    CANTALOUPE_SLICE(ProduceType.CANTALOUPE_SLICE, Placement.PLATE, 1, 2, 1.2F, Model.FLAT),
    KIWI(ProduceType.KIWI, Placement.GROUND, 1, 3, 1.8F, Model.FLAT),
    PRICKLY_PEAR(ProduceType.PRICKLY_PEAR, Placement.GROUND, 1, 4, 2.8F, Model.FLAT),
    DRAGONFRUIT(ProduceType.DRAGONFRUIT, Placement.GROUND, 1, 4, 3.2F, Model.FLAT),
    ROASTED_ACORN(ProduceType.ROASTED_ACORN, Placement.PLATE, 1, 2, 1.6F, Model.FLAT),
    BLUEBERRY_PIE(PastryType.BLUEBERRY_PIE),
    CHERRY_PIE(PastryType.CHERRY_PIE),
    APPLE_PIE(PastryType.APPLE_PIE),
    PEACH_PIE(PastryType.PEACH_PIE),
    BRAMBLE_PIE(PastryType.BRAMBLE_PIE),
    LEMON_MERINGUE_PIE(PastryType.LEMON_MERINGUE_PIE),
    KEY_LIME_PIE(PastryType.KEY_LIME_PIE),
    HONEY_ACORN_PIE(PastryType.HONEY_ACORN_PIE),
    SPOOKY_PIE(PastryType.SPOOKY_PIE),
    MEAT_PIE(PastryType.MEAT_PIE),
    CHICKEN_POT_PIE(PastryType.CHICKEN_POT_PIE),
    FISHERMAN_PIE(PastryType.FISHERMAN_PIE),
    CARROT_CAKE(PastryType.CARROT_CAKE),
    CHOCOLATE_CAKE(PastryType.CHOCOLATE_CAKE),
    STRAWBERRY_SHORTCAKE(PastryType.STRAWBERRY_SHORTCAKE),
    COFFEE_CAKE(PastryType.COFFEE_CAKE),
    PINEAPPLE_CAKE(PastryType.PINEAPPLE_CAKE),
    SOLARIS_CAKE(PastryType.SOLARIS_CAKE),
    LUNARIS_CAKE(PastryType.LUNARIS_CAKE),
    BLOSSOM_CAKE(PastryType.BLOSSOM_CAKE),
    BANANA_BREAD(PastryType.BANANA_BREAD),
    APPLE_CRUMBLE(PastryType.APPLE_CRUMBLE),
    PEACH_COBBLER(PastryType.PEACH_COBBLER),
    RASPBERRY_TART(PastryType.RASPBERRY_TART),
    APRICOT_TART(PastryType.APRICOT_TART),
    FIG_TART(PastryType.FIG_TART),
    CUSTARD_TART(PastryType.CUSTARD_TART),
    APPLE_TURNOVER(PastryType.APPLE_TURNOVER),
    MUSHROOM_PASTY(PastryType.MUSHROOM_PASTY),
    HONEY_BUN(PastryType.HONEY_BUN),
    DATE_ROLL(PastryType.DATE_ROLL),
    BLUEBERRY_MUFFIN(PastryType.BLUEBERRY_MUFFIN),
    CHOCOLATE_BANANA_MUFFIN(PastryType.CHOCOLATE_BANANA_MUFFIN),
    STRAWBERRY_SCONE(PastryType.STRAWBERRY_SCONE),
    ACORN_COOKIE(PastryType.ACORN_COOKIE),
    COCONUT_MACARON(PastryType.COCONUT_MACARON);

    private static final float PIXELS_PER_BLOCK = 16F;

    private final Material material;
    private final ProduceType produce;
    private final NamespacedKey customKey;
    private final PastryType pastry;
    private final Placement placement;
    private final int bites;
    private final int nutrition;
    private final float saturation;
    private final Model model;
    private final Material leftover;

    PlacedFoodType(Material material, Placement placement, int bites, int nutrition, float saturation, Model model, Material leftover) {
        this(material, null, null, null, placement, bites, nutrition, saturation, model, leftover);
    }

    PlacedFoodType(ProduceType produce, Placement placement, int bites, int nutrition, float saturation, Model model) {
        this(produce.getBaseMaterial(), produce, null, null, placement, bites, nutrition, saturation, model, null);
    }

    PlacedFoodType(NamespacedKey customKey, Material material, Placement placement, int bites, int nutrition, float saturation, Model model) {
        this(material, null, customKey, null, placement, bites, nutrition, saturation, model, null);
    }

    /**
     * Creates a pastry's placed food. Cookies only go on a Plate and lie flat; every other pastry has a 3D model, and a
     * crumble leaves its Bowl placed once eaten up.
     */
    PlacedFoodType(PastryType pastry) {
        this(PastryType.BASE_MATERIAL, null, CustomKeys.PASTRY, pastry, pastry.hasModel() ? Placement.GROUND : Placement.PLATE, pastry.getBites(),
                pastry.getNutrition(), pastry.getSaturation(), pastry.hasModel() ? Model.SHOW : Model.FLAT,
                pastry.isInBowl() ? Material.BOWL : null);
    }

    PlacedFoodType(Material material, ProduceType produce, NamespacedKey customKey, PastryType pastry, Placement placement, int bites,
            int nutrition, float saturation, Model model, Material leftover) {
        this.material = material;
        this.produce = produce;
        this.customKey = customKey;
        this.pastry = pastry;
        this.placement = placement;
        this.bites = bites;
        this.nutrition = nutrition;
        this.saturation = saturation;
        this.model = model;
        this.leftover = leftover;
    }

    /**
     * Provides the placed food type of the item. Produce and custom foods are matched by their identity, and any other
     * custom item is never a placed food, even when it is made from a food such as a Cooked Porkchop. A potion holding a
     * BreweryX brew is a brew.
     *
     * @param item The item.
     * @return The placed food type, or null if the item cannot be placed.
     */
    public static PlacedFoodType of(ItemStack item) {
        if (Objects.isNull(item) || item.isEmpty()) {
            return null;
        }
        ProduceType produceType = Produce.getType(item);
        // Pastry Dough and Pie Crust have no placed food, as they are not food
        PastryType pastryType = Pastry.getType(item);
        NamespacedKey identity = CustomItemUtils.getIdentityKey(item);
        if (item.getType() == Material.POTION && isBrew(item)) {
            return Objects.isNull(identity) ? BREW : null;
        }
        for (PlacedFoodType type : values()) {
            // A brew is only ever found above, as it shares its material with every potion
            if (type == BREW) {
                continue;
            }
            if (Objects.nonNull(produceType)) {
                if (type.produce == produceType) {
                    return type;
                }
            } else if (Objects.nonNull(pastryType)) {
                if (type.pastry == pastryType) {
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
     * Determines if the potion holds a BreweryX brew. Without BreweryX, nothing is a brew.
     */
    private static boolean isBrew(ItemStack item) {
        return Bukkit.getPluginManager().isPluginEnabled("BreweryX") && Brew.isBrew(item);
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
        if (bites == 0) {
            return 0;
        }
        int base = nutrition / bites;
        return base + (bite < nutrition - base * bites ? 1 : 0);
    }

    /**
     * Provides the saturation one bite restores, an even share of the total.
     *
     * @return The saturation.
     */
    public float getBiteSaturation() {
        return bites == 0 ? 0 : saturation / bites;
    }

    /**
     * Determines if the food can be put on a Plate. Every plate food can, and so can most ground foods, which then lie flat
     * on it like any other food. Pies, stews and the biggest foods are too large for a quarter of a Plate.
     *
     * @return True if the food can be put on a Plate.
     */
    public boolean fitsOnPlate() {
        if (Objects.nonNull(pastry)) {
            return pastry.fitsOnPlate();
        }
        return switch (this) {
            case PUMPKIN_PIE, MUSHROOM_STEW, BEETROOT_SOUP, SUSPICIOUS_STEW, RABBIT_STEW, COCONUT, HONEY_GLAZED_HAM, GLASS_BOTTLE, BOWL, POTION,
                 BREW, SPLASH_POTION, LINGERING_POTION, DRINKWARE -> false;
            default -> true;
        };
    }

    /**
     * Provides how many of the food can be piled up in one spot on the ground. Only small single-bite foods with a 3D
     * model pile up; every other food sits alone.
     *
     * @return The most that fit in one pile, 1 for foods that never pile up.
     */
    public int getMaxPile() {
        if (Objects.nonNull(pastry)) {
            return pastry.getMaxPile();
        }
        return switch (this) {
            case GOLDEN_APPLE, ENCHANTED_GOLDEN_APPLE, GOLDEN_CARROT, BAKED_POTATO -> 3;
            default -> 1;
        };
    }

    /**
     * Determines if the food's empty container stays where it was placed once the food is eaten up, as the Bowl of a stew
     * and the Glass Bottle of a Honey Bottle do, instead of dropping as an item. Punching it gives the container back.
     *
     * @return True if the container stays placed.
     */
    public boolean keepsLeftoverPlaced() {
        return Objects.nonNull(leftover);
    }

    /**
     * Determines if the food is a glass container, which shatters with a glass sound when broken.
     *
     * @return True if the food is glass.
     */
    public boolean isGlass() {
        return this == HONEY_BOTTLE || this == GLASS_BOTTLE || isPotion();
    }

    /**
     * Determines if the food is a potion or a brew, including Splash and Lingering Potions.
     *
     * @return True if the food is a potion or a brew.
     */
    public boolean isPotion() {
        return this == POTION || this == BREW || shattersIntoEffect();
    }

    /**
     * Determines if the food is a Splash or Lingering Potion, which cannot be drunk and releases its effect when broken.
     *
     * @return True if the food shatters into its effect.
     */
    public boolean shattersIntoEffect() {
        return this == SPLASH_POTION || this == LINGERING_POTION;
    }

    /**
     * Provides the width of the clickable box around the food's 3D model, wide enough for its biggest stage or pile.
     *
     * @return The width in blocks.
     */
    public float getModelWidth() {
        if (Objects.nonNull(pastry)) {
            return pastry.getModelWidth();
        }
        return switch (this) {
            case HONEY_BOTTLE, GLASS_BOTTLE, POTION, BREW, SPLASH_POTION, LINGERING_POTION -> 6;
            case COCONUT, PINEAPPLE, CABBAGE -> 8;
            case MUSHROOM_STEW, BEETROOT_SOUP, SUSPICIOUS_STEW, RABBIT_STEW, BOWL -> 10;
            case GOLDEN_APPLE, ENCHANTED_GOLDEN_APPLE, BREAD, LETTUCE -> 12;
            case HONEY_GLAZED_HAM -> 16;
            default -> 14;
        } / PIXELS_PER_BLOCK;
    }

    /**
     * Provides the height of the clickable box around the food's 3D model, tall enough for its biggest stage or pile.
     *
     * @return The height in blocks.
     */
    public float getModelHeight() {
        if (Objects.nonNull(pastry)) {
            return pastry.getModelHeight();
        }
        return switch (this) {
            case GOLDEN_CARROT -> 3;
            case BREAD, LETTUCE -> 5;
            case MUSHROOM_STEW, BEETROOT_SOUP, SUSPICIOUS_STEW, RABBIT_STEW, HONEY_GLAZED_HAM, BOWL -> 6;
            case GOLDEN_APPLE, ENCHANTED_GOLDEN_APPLE, COCONUT, CABBAGE -> 8;
            case BAKED_POTATO -> 9;
            case HONEY_BOTTLE, GLASS_BOTTLE, POTION, BREW, SPLASH_POTION, LINGERING_POTION -> 8;
            case PINEAPPLE -> 16;
            default -> 4;
        } / PIXELS_PER_BLOCK;
    }

    public Material getMaterial() {
        return material;
    }

    public Placement getPlacement() {
        return placement;
    }

    public ProduceType getProduce() {
        return produce;
    }

    public int getBites() {
        return bites;
    }

    /**
     * Provides the pastry the placed food is.
     *
     * @return The pastry, or null if the food is not a pastry.
     */
    public PastryType getPastry() {
        return pastry;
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
        /**
         * A 3D model per bite stage, {@code aranarthcore:placed_<id>_<bites taken>}, or per pile size for foods that pile
         * up, {@code aranarthcore:placed_<id>_stack_<count>}.
         */
        SHOW
    }
}
