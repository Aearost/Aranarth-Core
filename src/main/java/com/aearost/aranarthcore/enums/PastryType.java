package com.aearost.aranarthcore.enums;

import com.aearost.aranarthcore.items.produce.ProduceType;
import com.aearost.aranarthcore.utils.ChatUtils;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Represents every pastry, from Pastry Dough and Pie Crust to the pies, cakes, tarts and small pastries made from them,
 * with the food each gives in total and how it is placed. Ids are stored on items and placed foods, so they never change.
 */
public enum PastryType {

    PASTRY_DOUGH("pastry_dough", Family.INGREDIENT, 0, 0F, null),
    PIE_CRUST("pie_crust", Family.INGREDIENT, 0, 0F, null),
    BLUEBERRY_PIE("blueberry_pie", Family.FRUIT_PIE, 8, 6.4F, null),
    CHERRY_PIE("cherry_pie", Family.FRUIT_PIE, 8, 6.4F, null),
    APPLE_PIE("apple_pie", Family.FRUIT_PIE, 8, 6.4F, null),
    PEACH_PIE("peach_pie", Family.FRUIT_PIE, 8, 6.4F, null),
    BRAMBLE_PIE("bramble_pie", Family.SPECIAL_PIE, 10, 8F, null),
    LEMON_MERINGUE_PIE("lemon_meringue_pie", Family.SPECIAL_PIE, 10, 8F, null),
    KEY_LIME_PIE("key_lime_pie", Family.SPECIAL_PIE, 10, 8F, null),
    HONEY_ACORN_PIE("honey_acorn_pie", Family.SPECIAL_PIE, 12, 9.2F, null),
    SPOOKY_PIE("spooky_pie", Family.SPECIAL_PIE, 9, 7.2F, Month.STRIGAVOR),
    MEAT_PIE("meat_pie", Family.SAVOURY_PIE, 12, 14.4F, null),
    CHICKEN_POT_PIE("chicken_pot_pie", Family.SAVOURY_PIE, 12, 12F, null),
    FISHERMAN_PIE("fisherman_pie", Family.SAVOURY_PIE, 12, 12F, null),
    CARROT_CAKE("carrot_cake", Family.CAKE, 14, 5.6F, null),
    CHOCOLATE_CAKE("chocolate_cake", Family.CAKE, 14, 5.6F, null),
    STRAWBERRY_SHORTCAKE("strawberry_shortcake", Family.CAKE, 14, 5.6F, null),
    COFFEE_CAKE("coffee_cake", Family.CAKE, 14, 5.6F, null),
    PINEAPPLE_CAKE("pineapple_cake", Family.CAKE, 14, 5.6F, null),
    SOLARIS_CAKE("solaris_cake", Family.CAKE, 14, 5.6F, Month.SOLARVOR),
    LUNARIS_CAKE("lunaris_cake", Family.CAKE, 14, 5.6F, Month.OBSCURVOR),
    BLOSSOM_CAKE("blossom_cake", Family.CAKE, 14, 5.6F, Month.FLORIVOR),
    BANANA_BREAD("banana_bread", Family.LOAF, 9, 9F, null),
    APPLE_CRUMBLE("apple_crumble", Family.CRUMBLE, 9, 8.4F, null),
    PEACH_COBBLER("peach_cobbler", Family.CRUMBLE, 9, 8.4F, null),
    RASPBERRY_TART("raspberry_tart", Family.TART, 6, 4.8F, null),
    APRICOT_TART("apricot_tart", Family.TART, 6, 4.8F, null),
    FIG_TART("fig_tart", Family.TART, 6, 4.8F, null),
    CUSTARD_TART("custard_tart", Family.TART, 6, 4.8F, null),
    APPLE_TURNOVER("apple_turnover", Family.SMALL, 5, 4F, null),
    MUSHROOM_PASTY("mushroom_pasty", Family.SMALL, 6, 7.2F, null),
    HONEY_BUN("honey_bun", Family.SMALL, 4, 4.8F, null),
    DATE_ROLL("date_roll", Family.SMALL, 4, 4.8F, null),
    BLUEBERRY_MUFFIN("blueberry_muffin", Family.SMALL, 4, 4F, null),
    CHOCOLATE_BANANA_MUFFIN("chocolate_banana_muffin", Family.SMALL, 4, 4F, null),
    STRAWBERRY_SCONE("strawberry_scone", Family.SMALL, 4, 4.8F, null),
    ACORN_COOKIE("acorn_cookie", Family.COOKIE, 2, 0.8F, null),
    COCONUT_MACARON("coconut_macaron", Family.COOKIE, 2, 1.2F, null);

    /** Every pastry item is made from a Pumpkin Pie, which no vanilla recipe uses and villagers never pick up. */
    public static final Material BASE_MATERIAL = Material.PUMPKIN_PIE;
    private static final float PIXELS_PER_BLOCK = 16F;

    private final String id;
    private final Family family;
    private final int nutrition;
    private final float saturation;
    private final Month month;

    PastryType(String id, Family family, int nutrition, float saturation, Month month) {
        this.id = id;
        this.family = family;
        this.nutrition = nutrition;
        this.saturation = saturation;
        this.month = month;
    }

    /**
     * Provides the pastry type from its stored id.
     *
     * @param id The id.
     * @return The pastry type, or null if there is none.
     */
    public static PastryType fromId(String id) {
        for (PastryType type : values()) {
            if (type.id.equals(id)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Provides the pastry type from its /ac give name.
     *
     * @param giveName The give name, such as ApplePie.
     * @return The pastry type, or null if there is none.
     */
    public static PastryType fromGiveName(String giveName) {
        for (PastryType type : values()) {
            if (type.getGiveName().equals(giveName)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Provides the names of every pastry used by /ac give.
     *
     * @return The give names.
     */
    public static List<String> getGiveNames() {
        List<String> names = new ArrayList<>();
        for (PastryType type : values()) {
            names.add(type.getGiveName());
        }
        return Collections.unmodifiableList(names);
    }

    /**
     * Provides every pastry of the given families that can be made in any month, for trades.
     *
     * @param families The families.
     * @return The pastries.
     */
    public static List<PastryType> ofFamilies(Family... families) {
        List<PastryType> types = new ArrayList<>();
        for (PastryType type : values()) {
            if (Objects.isNull(type.month) && List.of(families).contains(type.family)) {
                types.add(type);
            }
        }
        return types;
    }

    /**
     * Provides the name used by /ac give, such as ApplePie.
     *
     * @return The give name.
     */
    public String getGiveName() {
        return ChatUtils.toPascalCase(id);
    }

    /**
     * Provides the lang key of the pastry's name.
     *
     * @return The lang key.
     */
    public String getLangKey() {
        return "pastry." + id;
    }

    /**
     * Determines if the pastry is food, rather than the Pastry Dough or Pie Crust it is made from.
     *
     * @return True if the pastry can be eaten and placed.
     */
    public boolean isFood() {
        return family != Family.INGREDIENT;
    }

    /**
     * Provides how many bites a placed pastry takes: cakes are sliced like vanilla Cake, pies cut in quarters, Banana Bread
     * eaten like Bread, and every other pastry is one bite.
     *
     * @return The bites.
     */
    public int getBites() {
        return switch (family) {
            case INGREDIENT -> 0;
            case FRUIT_PIE, SPECIAL_PIE, SAVOURY_PIE -> 4;
            case CAKE -> 7;
            case LOAF -> 3;
            default -> 1;
        };
    }

    /**
     * Provides how many stack in one slot: cakes like vanilla Cake and crumbles like stews stack to 1.
     *
     * @return The stack size.
     */
    public int getMaxStackSize() {
        return family == Family.CAKE || family == Family.CRUMBLE ? 1 : 64;
    }

    /**
     * Provides how long the pastry takes to eat from the hand: like any vanilla food, or as fast as a small fruit for cookies.
     *
     * @return The seconds.
     */
    public float getEatSeconds() {
        return family == Family.COOKIE ? ProduceType.SMALL_FRUIT_EAT_SECONDS : ProduceType.NORMAL_EAT_SECONDS;
    }

    /**
     * Determines if the pastry is served in a Bowl, which is given back when it is eaten from the hand and stays placed
     * when it is eaten from the ground.
     *
     * @return True if the pastry is in a Bowl.
     */
    public boolean isInBowl() {
        return family == Family.CRUMBLE;
    }

    /**
     * Determines if the pastry sits on the ground with a 3D model. Cookies are small enough that they only go on a Plate.
     *
     * @return True if the pastry has a placed 3D model.
     */
    public boolean hasModel() {
        return isFood() && family != Family.COOKIE;
    }

    /**
     * Determines if the pastry fits on a quarter of a Plate, where it lies flat. Pies, cakes, loaves and crumbles are too
     * big.
     *
     * @return True if the pastry can go on a Plate.
     */
    public boolean fitsOnPlate() {
        return family == Family.TART || family == Family.SMALL || family == Family.COOKIE;
    }

    /**
     * Provides how many of the pastry pile up in one spot on the ground.
     *
     * @return The most in one pile, 1 for pastries that sit alone.
     */
    public int getMaxPile() {
        return family == Family.SMALL ? 3 : 1;
    }

    /**
     * Provides the width of the clickable box around the placed pastry, wide enough for its biggest stage or pile.
     *
     * @return The width in blocks.
     */
    public float getModelWidth() {
        return switch (family) {
            case CAKE -> this == PINEAPPLE_CAKE ? 16 : 14;
            case LOAF, CRUMBLE -> 10;
            case TART -> 8;
            case SMALL -> 12;
            default -> 14;
        } / PIXELS_PER_BLOCK;
    }

    /**
     * Provides the height of the clickable box around the placed pastry, tall enough for its biggest stage or pile.
     *
     * @return The height in blocks.
     */
    public float getModelHeight() {
        return switch (family) {
            case CAKE -> 11;
            case FRUIT_PIE, SPECIAL_PIE, SAVOURY_PIE -> 8;
            case SMALL -> 7;
            case LOAF, CRUMBLE -> 6;
            default -> 3;
        } / PIXELS_PER_BLOCK;
    }

    /**
     * Provides the Farmer job pay for each pastry crafted. Each ingredient already paid when it was harvested, so this is a
     * small bonus for the extra time, bigger for pastries that take more to make.
     *
     * @return The pay for one pastry.
     */
    public double getCraftPay() {
        return switch (family) {
            case INGREDIENT -> 0;
            case FRUIT_PIE -> 3.00;
            case SPECIAL_PIE, SAVOURY_PIE -> 3.60;
            case CAKE -> 4.20;
            case LOAF -> 2.00;
            case CRUMBLE -> 1.80;
            case TART -> 1.50;
            case SMALL -> 0.60;
            case COOKIE -> 0.10;
        };
    }

    public String getId() {
        return id;
    }

    public Family getFamily() {
        return family;
    }

    public int getNutrition() {
        return nutrition;
    }

    public float getSaturation() {
        return saturation;
    }

    /**
     * Provides the only month the pastry can be crafted in.
     *
     * @return The month, or null if it can be crafted all year.
     */
    public Month getMonth() {
        return month;
    }

    /**
     * Represents a group of pastries that share their stats, bites and placement.
     */
    public enum Family {
        INGREDIENT, FRUIT_PIE, SPECIAL_PIE, SAVOURY_PIE, CAKE, LOAF, CRUMBLE, TART, SMALL, COOKIE
    }
}
