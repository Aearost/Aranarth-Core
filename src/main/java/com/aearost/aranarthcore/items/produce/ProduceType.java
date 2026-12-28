package com.aearost.aranarthcore.items.produce;

import com.aearost.aranarthcore.utils.ChatUtils;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Every fruit, berry, crop, seed and nut grown by Aranarth's fruit trees, berry bushes and crops.
 */
public enum ProduceType {

    // Tree fruit (the vanilla Apple is the Red Apple)
    GREEN_APPLE("green_apple", Kind.FRUIT, true),
    PEAR("pear", Kind.FRUIT, true),
    CHERRY("cherry", Kind.FRUIT, true),
    DATE("date", Kind.FRUIT, false),
    COCONUT("coconut", Kind.FRUIT, false),
    BANANA("banana", Kind.FRUIT, true),
    LEMON("lemon", Kind.FRUIT, true),
    ORANGE("orange", Kind.FRUIT, true),
    LIME("lime", Kind.FRUIT, true),
    MANGO("mango", Kind.FRUIT, true),
    OLIVE("olive", Kind.FRUIT, false),
    PLUM("plum", Kind.FRUIT, true),
    PEACH("peach", Kind.FRUIT, true),
    POMEGRANATE("pomegranate", Kind.FRUIT, true),
    APRICOT("apricot", Kind.FRUIT, true),
    FIG("fig", Kind.FRUIT, true),
    AVOCADO("avocado", Kind.FRUIT, true),
    PERSIMMON("persimmon", Kind.FRUIT, true),
    LYCHEE("lychee", Kind.FRUIT, true),

    // Berries
    BLUEBERRY("blueberry", Kind.BERRY, false),
    RASPBERRY("raspberry", Kind.BERRY, false),
    BLACKBERRY("blackberry", Kind.BERRY, false),
    STRAWBERRY("strawberry", Kind.BERRY, false),

    // Crops
    CORN("corn", Kind.CROP, false),
    TOMATO("tomato", Kind.CROP, false),
    RICE("rice", Kind.CROP, false),
    RICE_STALK("rice_stalk", Kind.CROP, false),
    GREEN_GRAPES("green_grapes", Kind.CROP, false),
    RED_GRAPES("red_grapes", Kind.CROP, false),
    PINEAPPLE("pineapple", Kind.CROP, false),
    GREEN_BELL_PEPPER("green_bell_pepper", Kind.CROP, false),
    YELLOW_BELL_PEPPER("yellow_bell_pepper", Kind.CROP, false),
    ORANGE_BELL_PEPPER("orange_bell_pepper", Kind.CROP, false),
    RED_BELL_PEPPER("red_bell_pepper", Kind.CROP, false),
    CABBAGE("cabbage", Kind.CROP, false),
    LETTUCE("lettuce", Kind.CROP, false),
    ONION("onion", Kind.CROP, false),
    GARLIC("garlic", Kind.CROP, false),
    SWEET_POTATO("sweet_potato", Kind.CROP, false),
    CANTALOUPE_SLICE("cantaloupe_slice", Kind.CROP, false),
    KIWI("kiwi", Kind.CROP, false),
    COFFEE_BEANS("coffee_beans", Kind.CROP, false),

    // Cactus fruit, which follows the seasons of cactus like a crop
    PRICKLY_PEAR("prickly_pear", Kind.CROP, false),
    DRAGONFRUIT("dragonfruit", Kind.CROP, false),

    // Seeds
    CORN_SEEDS("corn_seeds", Kind.SEED, false),
    TOMATO_SEEDS("tomato_seeds", Kind.SEED, false),
    BELL_PEPPER_SEEDS("bell_pepper_seeds", Kind.SEED, false),
    LETTUCE_SEEDS("lettuce_seeds", Kind.SEED, false),
    CABBAGE_SEEDS("cabbage_seeds", Kind.SEED, false),
    CANTALOUPE_SEEDS("cantaloupe_seeds", Kind.SEED, false),
    KIWI_SEEDS("kiwi_seeds", Kind.SEED, false),

    // Nuts
    ACORN("acorn", Kind.NUT, false),
    ROASTED_ACORN("roasted_acorn", Kind.NUT, false);

    /** Whether Dragonfruit is in the game. It is built but switched off until its look is redone, see docs/dragonfruit.md. */
    public static final boolean DRAGONFRUIT_ENABLED = false;
    /** How long a berry or small snack, such as a cherry, grape or cookie, takes to eat: 4x vanilla, the fastest any food is eaten. */
    public static final float SNACK_EAT_SECONDS = 0.4F;
    /** How long a fruit takes to eat, twice as fast as vanilla food. */
    public static final float FRUIT_EAT_SECONDS = 0.8F;
    /** How long a light pastry, such as a tart, muffin, loaf or crumble, takes to eat. */
    public static final float PASTRY_EAT_SECONDS = 1.2F;
    /** How long vanilla food takes to eat. */
    public static final float NORMAL_EAT_SECONDS = 1.6F;
    /** How long a whole cake or pie takes to eat from the hand. */
    public static final float HEARTY_EAT_SECONDS = 2.0F;

    /**
     * What kind of produce it is.
     */
    public enum Kind {
        FRUIT, BERRY, CROP, SEED, NUT
    }

    private final String id;
    private final Kind kind;
    private final boolean inVoteCrate;

    ProduceType(String id, Kind kind, boolean inVoteCrate) {
        this.id = id;
        this.kind = kind;
        this.inVoteCrate = inVoteCrate;
    }

    public String getId() {
        return id;
    }

    public Kind getKind() {
        return kind;
    }

    /**
     * Determines if the produce is in the game, so it can be given, traded, planted and found in the wild.
     *
     * @return True unless it is Dragonfruit while Dragonfruit is switched off.
     */
    public boolean isEnabled() {
        return this != DRAGONFRUIT || DRAGONFRUIT_ENABLED;
    }

    /**
     * @return Whether the produce can be rolled from a Vote Crate. Fruit of the rare trees (Date, Coconut, Olive) cannot.
     */
    public boolean isInVoteCrate() {
        return inVoteCrate;
    }

    /**
     * The hunger and saturation a food restores, and how long it takes to eat.
     *
     * @param nutrition The hunger points restored, where 20 is a full bar.
     * @param saturation The saturation restored.
     * @param seconds How long it takes to eat.
     */
    public record Food(int nutrition, float saturation, float seconds) {

    }

    /**
     * Provides what the produce restores when eaten, or null if it is not eaten on its own.
     */
    public Food getFood() {
        return switch (this) {
            case GREEN_APPLE -> new Food(4, 2.4F, FRUIT_EAT_SECONDS);
            case PEAR, PRICKLY_PEAR -> new Food(4, 2.8F, FRUIT_EAT_SECONDS);
            case CHERRY -> new Food(1, 0.4F, SNACK_EAT_SECONDS);
            case DATE -> new Food(2, 1.6F, SNACK_EAT_SECONDS);
            case BANANA -> new Food(4, 3.0F, FRUIT_EAT_SECONDS);
            case ORANGE, LEMON, LIME -> new Food(3, 2.4F, FRUIT_EAT_SECONDS);
            case MANGO -> new Food(5, 3.6F, FRUIT_EAT_SECONDS);
            case OLIVE -> new Food(1, 0.2F, SNACK_EAT_SECONDS);
            case PLUM -> new Food(3, 1.8F, FRUIT_EAT_SECONDS);
            case PEACH -> new Food(4, 2.4F, FRUIT_EAT_SECONDS);
            case POMEGRANATE -> new Food(3, 2.4F, FRUIT_EAT_SECONDS);
            case APRICOT -> new Food(2, 1.2F, FRUIT_EAT_SECONDS);
            case FIG -> new Food(2, 1.6F, FRUIT_EAT_SECONDS);
            case AVOCADO -> new Food(4, 4.8F, FRUIT_EAT_SECONDS);
            case PERSIMMON -> new Food(4, 2.4F, FRUIT_EAT_SECONDS);
            case LYCHEE -> new Food(1, 0.6F, SNACK_EAT_SECONDS);
            case BLUEBERRY, RASPBERRY, BLACKBERRY, STRAWBERRY -> new Food(2, 0.4F, SNACK_EAT_SECONDS);
            case CORN -> new Food(3, 2.4F, NORMAL_EAT_SECONDS);
            case TOMATO -> new Food(3, 1.8F, FRUIT_EAT_SECONDS);
            case GREEN_GRAPES, RED_GRAPES -> new Food(2, 0.6F, SNACK_EAT_SECONDS);
            case PINEAPPLE -> new Food(8, 9.6F, NORMAL_EAT_SECONDS);
            case DRAGONFRUIT -> new Food(4, 3.2F, FRUIT_EAT_SECONDS);
            case GREEN_BELL_PEPPER, YELLOW_BELL_PEPPER, ORANGE_BELL_PEPPER, RED_BELL_PEPPER -> new Food(3, 1.8F, NORMAL_EAT_SECONDS);
            case CABBAGE -> new Food(3, 2.4F, NORMAL_EAT_SECONDS);
            case LETTUCE -> new Food(2, 1.2F, NORMAL_EAT_SECONDS);
            case CANTALOUPE_SLICE -> new Food(2, 1.2F, SNACK_EAT_SECONDS);
            case KIWI -> new Food(3, 1.8F, FRUIT_EAT_SECONDS);
            case SWEET_POTATO -> new Food(1, 0.6F, NORMAL_EAT_SECONDS);
            case ROASTED_ACORN -> new Food(2, 1.6F, FRUIT_EAT_SECONDS);
            default -> null;
        };
    }

    /**
     * Provides the vanilla item the produce is made from.
     */
    public Material getBaseMaterial() {
        return switch (this) {
            case BLUEBERRY, RASPBERRY, BLACKBERRY, STRAWBERRY, GREEN_GRAPES, RED_GRAPES -> Material.SWEET_BERRIES;
            case CANTALOUPE_SLICE -> Material.MELON_SLICE;
            case TOMATO, GREEN_BELL_PEPPER, YELLOW_BELL_PEPPER, ORANGE_BELL_PEPPER, RED_BELL_PEPPER, CABBAGE, LETTUCE,
                 ONION, GARLIC -> Material.BEETROOT;
            case SWEET_POTATO -> Material.POTATO;
            case CORN -> Material.CARROT;
            case RICE_STALK -> Material.WHEAT;
            case RICE, CORN_SEEDS, TOMATO_SEEDS, BELL_PEPPER_SEEDS, LETTUCE_SEEDS, CABBAGE_SEEDS, KIWI_SEEDS -> Material.WHEAT_SEEDS;
            case CANTALOUPE_SEEDS -> Material.MELON_SEEDS;
            case COFFEE_BEANS -> Material.COCOA_BEANS;
            // Acorns are roasted by matching the exact item, so they keep a base no vanilla recipe uses
            case ACORN, ROASTED_ACORN -> Material.FIREWORK_STAR;
            // Tree fruit, Kiwi, Pineapple, Prickly Pear and Dragonfruit
            default -> Material.APPLE;
        };
    }

    /**
     * Determines if the item shows how the season changes its growth and yield.
     */
    public boolean hasSeasonalLore() {
        return kind != Kind.NUT;
    }

    /**
     * @return The lang key of the produce's name.
     */
    public String getLangKey() {
        return "produce." + id;
    }

    /**
     * @return The name used by /ac give, such as AppleGreen.
     */
    public String getGiveName() {
        // Colours go last so each family sorts together, such as the bell peppers next to Bell Pepper Seeds
        return switch (this) {
            case GREEN_APPLE -> "AppleGreen";
            case GREEN_GRAPES -> "GrapesGreen";
            case RED_GRAPES -> "GrapesRed";
            case GREEN_BELL_PEPPER -> "BellPepperGreen";
            case YELLOW_BELL_PEPPER -> "BellPepperYellow";
            case ORANGE_BELL_PEPPER -> "BellPepperOrange";
            case RED_BELL_PEPPER -> "BellPepperRed";
            default -> ChatUtils.toPascalCase(id);
        };
    }

    /**
     * Provides the produce type from its persistent data id.
     *
     * @param id The id.
     * @return The produce type, or null if there is none.
     */
    public static ProduceType fromId(String id) {
        for (ProduceType type : values()) {
            if (type.id.equals(id)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Provides the produce type from its /ac give name.
     *
     * @param giveName The give name, such as AppleGreen.
     * @return The produce type, or null if there is none.
     */
    public static ProduceType fromGiveName(String giveName) {
        for (ProduceType type : values()) {
            if (type.isEnabled() && type.getGiveName().equals(giveName)) {
                return type;
            }
        }
        return null;
    }

    /**
     * @return The names of every produce type used by /ac give.
     */
    public static List<String> getGiveNames() {
        List<String> names = new ArrayList<>();
        for (ProduceType type : values()) {
            if (type.isEnabled()) {
                names.add(type.getGiveName());
            }
        }
        return Collections.unmodifiableList(names);
    }

    /**
     * @return Every produce type that can be rolled from a Vote Crate.
     */
    public static List<ProduceType> getVoteCrateFruit() {
        List<ProduceType> fruit = new ArrayList<>();
        for (ProduceType type : values()) {
            if (type.inVoteCrate) {
                fruit.add(type);
            }
        }
        return fruit;
    }
}
