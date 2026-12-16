package com.aearost.aranarthcore.recipes.pastry;

import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.enums.PastryType;
import com.aearost.aranarthcore.items.pastry.Pastry;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.CustomItemUtils;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Crafts every pastry, Pastry Dough and Pie Crust in the crafting table. Pies, small pastries and cookies are shapeless;
 * cakes, tarts, crumbles and Banana Bread keep a fixed shape like the vanilla Cake recipe. Each pastry has its own
 * Bukkit recipe so its ingredients are consumed and Milk Buckets and Honey Bottles leave their container, but the result
 * is always worked out here from the exact items, as produce shares its base with vanilla items.
 */
public class RecipePastries {

    /** Every pastry recipe key starts with this, followed by the pastry. */
    public static final String KEY_PREFIX = "ac_pastry_";

    private static final Ingredient WHEAT = vanilla(Material.WHEAT);
    private static final Ingredient SUGAR = vanilla(Material.SUGAR);
    private static final Ingredient EGG = vanilla(Material.EGG, Material.BLUE_EGG, Material.BROWN_EGG);
    private static final Ingredient MILK = vanilla(Material.MILK_BUCKET);
    private static final Ingredient HONEY = vanilla(Material.HONEY_BOTTLE);
    private static final Ingredient POTATO = vanilla(Material.POTATO);
    private static final Ingredient CARROT = vanilla(Material.CARROT);
    private static final Ingredient COCOA = vanilla(Material.COCOA_BEANS);
    private static final Ingredient BOWL = vanilla(Material.BOWL);
    private static final Ingredient APPLE = new Ingredient(EnumSet.of(Material.APPLE), EnumSet.of(ProduceType.GREEN_APPLE), null);
    private static final Ingredient DOUGH = pastry(PastryType.PASTRY_DOUGH);
    private static final Ingredient CRUST = pastry(PastryType.PIE_CRUST);

    private static final List<PastryRecipe> RECIPES = List.of(
            shapeless(PastryType.PASTRY_DOUGH, 3, WHEAT, WHEAT, WHEAT, EGG, SUGAR),
            shapeless(PastryType.PIE_CRUST, 1, DOUGH),
            shapeless(PastryType.BLUEBERRY_PIE, 1, CRUST, times(4, produce(ProduceType.BLUEBERRY)), SUGAR, SUGAR, EGG, WHEAT),
            shapeless(PastryType.CHERRY_PIE, 1, CRUST, times(4, produce(ProduceType.CHERRY)), SUGAR, SUGAR, EGG, WHEAT),
            shapeless(PastryType.APPLE_PIE, 1, CRUST, APPLE, APPLE, APPLE, SUGAR, SUGAR, EGG, WHEAT, WHEAT),
            shapeless(PastryType.PEACH_PIE, 1, CRUST, times(3, produce(ProduceType.PEACH)), SUGAR, SUGAR, EGG, WHEAT, WHEAT),
            shapeless(PastryType.BRAMBLE_PIE, 1, CRUST, produce(ProduceType.RASPBERRY), produce(ProduceType.BLACKBERRY),
                    produce(ProduceType.STRAWBERRY), produce(ProduceType.BLUEBERRY), SUGAR, SUGAR, EGG, WHEAT),
            shapeless(PastryType.LEMON_MERINGUE_PIE, 1, CRUST, times(2, produce(ProduceType.LEMON)), EGG, EGG, EGG, SUGAR, SUGAR, SUGAR),
            shapeless(PastryType.KEY_LIME_PIE, 1, CRUST, times(3, produce(ProduceType.LIME)), EGG, EGG, EGG, SUGAR, SUGAR),
            shapeless(PastryType.HONEY_ACORN_PIE, 1, CRUST, times(3, produce(ProduceType.ROASTED_ACORN)), HONEY, HONEY, EGG, SUGAR, SUGAR),
            shapeless(PastryType.SPOOKY_PIE, 1, CRUST, vanilla(Material.PUMPKIN), times(3, produce(ProduceType.PERSIMMON)), SUGAR, SUGAR, EGG,
                    WHEAT),
            shapeless(PastryType.MEAT_PIE, 1, CRUST, times(2, vanilla(Material.COOKED_BEEF, Material.COOKED_PORKCHOP, Material.COOKED_MUTTON)),
                    POTATO, POTATO, times(2, produce(ProduceType.ONION)), CARROT, produce(ProduceType.GARLIC)),
            shapeless(PastryType.CHICKEN_POT_PIE, 1, CRUST, times(2, vanilla(Material.COOKED_CHICKEN)), POTATO, POTATO,
                    produce(ProduceType.ONION), CARROT, MILK, WHEAT),
            shapeless(PastryType.FISHERMAN_PIE, 1, CRUST, times(2, vanilla(Material.COOKED_COD, Material.COOKED_SALMON)), POTATO, POTATO, POTATO,
                    produce(ProduceType.ONION), MILK, EGG),
            shaped(PastryType.CARROT_CAKE, 1, new String[]{"CCC", "SES", "DMD"}, Map.of('C', CARROT, 'S', SUGAR, 'E', EGG, 'D', DOUGH, 'M', MILK)),
            shaped(PastryType.CHOCOLATE_CAKE, 1, new String[]{"CCC", "SES", "DMD"}, Map.of('C', COCOA, 'S', SUGAR, 'E', EGG, 'D', DOUGH, 'M', MILK)),
            shaped(PastryType.STRAWBERRY_SHORTCAKE, 1, new String[]{"TTT", "STS", "DMD"},
                    Map.of('T', produce(ProduceType.STRAWBERRY), 'S', SUGAR, 'D', DOUGH, 'M', MILK)),
            shaped(PastryType.COFFEE_CAKE, 1, new String[]{"FAF", "SES", "DAD"},
                    Map.of('F', produce(ProduceType.COFFEE_BEANS), 'A', produce(ProduceType.ROASTED_ACORN), 'S', SUGAR, 'E', EGG, 'D', DOUGH)),
            shaped(PastryType.PINEAPPLE_CAKE, 1, new String[]{"PCP", "SHS", "DCD"},
                    Map.of('P', produce(ProduceType.PINEAPPLE), 'C', produce(ProduceType.CHERRY), 'S', SUGAR, 'H', HONEY, 'D', DOUGH)),
            shaped(PastryType.SOLARIS_CAKE, 1, new String[]{"OLO", "GEG", "DHD"},
                    Map.of('O', produce(ProduceType.ORANGE), 'L', produce(ProduceType.LEMON), 'G', produce(ProduceType.MANGO), 'E', EGG, 'H', HONEY,
                            'D', DOUGH)),
            shaped(PastryType.LUNARIS_CAKE, 1, new String[]{"XXX", "SGS", "DGD"},
                    Map.of('X', vanilla(Material.CHORUS_FRUIT), 'G', vanilla(Material.GLOW_BERRIES), 'S', SUGAR, 'D', DOUGH)),
            shaped(PastryType.BLOSSOM_CAKE, 1, new String[]{"PPP", "SCS", "DCD"},
                    Map.of('P', vanilla(Material.PINK_PETALS), 'C', produce(ProduceType.CHERRY), 'S', SUGAR, 'D', DOUGH)),
            shaped(PastryType.BANANA_BREAD, 1, new String[]{"BSB", "WWW"}, Map.of('B', produce(ProduceType.BANANA), 'S', SUGAR, 'W', WHEAT)),
            shaped(PastryType.APPLE_CRUMBLE, 1, new String[]{"SDS", "ABA"}, Map.of('S', SUGAR, 'D', DOUGH, 'A', APPLE, 'B', BOWL)),
            shaped(PastryType.PEACH_COBBLER, 1, new String[]{"SDS", "PBP"}, Map.of('S', SUGAR, 'D', DOUGH, 'P', produce(ProduceType.PEACH), 'B', BOWL)),
            shaped(PastryType.RASPBERRY_TART, 1, new String[]{"RRR", "SCS"}, Map.of('R', produce(ProduceType.RASPBERRY), 'S', SUGAR, 'C', CRUST)),
            shaped(PastryType.APRICOT_TART, 1, new String[]{"AHA", " C "}, Map.of('A', produce(ProduceType.APRICOT), 'H', HONEY, 'C', CRUST)),
            shaped(PastryType.FIG_TART, 1, new String[]{"FHF", " C "}, Map.of('F', produce(ProduceType.FIG), 'H', HONEY, 'C', CRUST)),
            shaped(PastryType.CUSTARD_TART, 1, new String[]{"EME", "SCS"}, Map.of('E', EGG, 'M', MILK, 'S', SUGAR, 'C', CRUST)),
            shapeless(PastryType.APPLE_TURNOVER, 2, DOUGH, APPLE, SUGAR),
            shapeless(PastryType.MUSHROOM_PASTY, 2, DOUGH,
                    vanilla(Material.RED_MUSHROOM, Material.BROWN_MUSHROOM, Material.CRIMSON_FUNGUS, Material.WARPED_FUNGUS),
                    produce(ProduceType.ONION), POTATO),
            shapeless(PastryType.HONEY_BUN, 2, DOUGH, HONEY),
            shapeless(PastryType.DATE_ROLL, 2, DOUGH, times(2, produce(ProduceType.DATE)), SUGAR),
            shapeless(PastryType.BLUEBERRY_MUFFIN, 2, DOUGH, times(2, produce(ProduceType.BLUEBERRY)), SUGAR),
            shapeless(PastryType.CHOCOLATE_BANANA_MUFFIN, 2, DOUGH, produce(ProduceType.BANANA), COCOA, SUGAR),
            shapeless(PastryType.STRAWBERRY_SCONE, 3, DOUGH, produce(ProduceType.STRAWBERRY), MILK),
            shapeless(PastryType.ACORN_COOKIE, 8, WHEAT, produce(ProduceType.ROASTED_ACORN), SUGAR),
            shapeless(PastryType.COCONUT_MACARON, 8, produce(ProduceType.COCONUT), EGG, SUGAR));

    public RecipePastries(Plugin plugin) {
        createRecipes(plugin);
    }

    /**
     * Creates the Bukkit recipe of every pastry. Each slot accepts any item made from the same base, and the exact items are
     * checked by {@link #getResult(ItemStack[])}.
     *
     * @param plugin The plugin.
     */
    private void createRecipes(Plugin plugin) {
        for (PastryRecipe pastryRecipe : RECIPES) {
            NamespacedKey key = new NamespacedKey(plugin, KEY_PREFIX + pastryRecipe.result().getId());
            ItemStack result = createResult(pastryRecipe);
            if (Objects.isNull(pastryRecipe.shape())) {
                ShapelessRecipe recipe = new ShapelessRecipe(key, result);
                for (Ingredient ingredient : pastryRecipe.ingredients()) {
                    recipe.addIngredient(ingredient.choice());
                }
                Bukkit.addRecipe(recipe);
            } else {
                ShapedRecipe recipe = new ShapedRecipe(key, result);
                recipe.shape(pastryRecipe.shape());
                for (Map.Entry<Character, Ingredient> entry : pastryRecipe.keys().entrySet()) {
                    recipe.setIngredient(entry.getKey(), entry.getValue().choice());
                }
                Bukkit.addRecipe(recipe);
            }
        }
    }

    /**
     * Determines if the recipe is one of the pastry recipes.
     *
     * @param recipe The recipe.
     * @return True if it is a pastry recipe.
     */
    public static boolean isPastryRecipe(Recipe recipe) {
        return recipe instanceof Keyed keyed && keyed.getKey().getKey().startsWith(KEY_PREFIX);
    }

    /**
     * Determines if the crafting grid holds the exact items of a pastry recipe, in any month.
     *
     * @param matrix The crafting grid, 2x2 or 3x3.
     * @return True if the grid is a pastry recipe.
     */
    public static boolean isPastryGrid(ItemStack[] matrix) {
        return Objects.nonNull(findRecipe(matrix));
    }

    /**
     * Provides the pastry the crafting grid makes from its exact items. A seasonal pastry is only made in its month.
     *
     * @param matrix The crafting grid, 2x2 or 3x3.
     * @return The pastries made, or null if the grid makes no pastry.
     */
    public static ItemStack getResult(ItemStack[] matrix) {
        PastryRecipe recipe = findRecipe(matrix);
        if (Objects.isNull(recipe)) {
            return null;
        }
        PastryType type = recipe.result();
        if (Objects.nonNull(type.getMonth()) && type.getMonth() != AranarthUtils.getMonth()) {
            return null;
        }
        return createResult(recipe);
    }

    /**
     * Provides every pastry recipe as the /recipes guide shows it: the exact items in the grid, the other vanilla items a
     * slot also takes, and the result.
     *
     * @return The recipes.
     */
    public static List<GuideRecipe> getGuideRecipes() {
        List<GuideRecipe> guideRecipes = new ArrayList<>();
        for (PastryRecipe recipe : RECIPES) {
            ItemStack[] grid = new ItemStack[9];
            List<List<Material>> alternatives = new ArrayList<>();
            for (int i = 0; i < grid.length; i++) {
                alternatives.add(List.of());
            }
            if (Objects.isNull(recipe.shape())) {
                for (int i = 0; i < recipe.ingredients().size(); i++) {
                    grid[i] = recipe.ingredients().get(i).display();
                    alternatives.set(i, recipe.ingredients().get(i).alternatives());
                }
            } else {
                for (int row = 0; row < recipe.shape().length; row++) {
                    for (int column = 0; column < recipe.shape()[row].length(); column++) {
                        char symbol = recipe.shape()[row].charAt(column);
                        if (symbol == ' ') {
                            continue;
                        }
                        grid[row * 3 + column] = recipe.keys().get(symbol).display();
                        alternatives.set(row * 3 + column, recipe.keys().get(symbol).alternatives());
                    }
                }
            }
            guideRecipes.add(new GuideRecipe(grid, alternatives, createResult(recipe), recipe.result().getMonth()));
        }
        return guideRecipes;
    }

    /**
     * Provides the pastry recipe whose exact items fill the crafting grid.
     *
     * @return The recipe, or null if none matches.
     */
    private static PastryRecipe findRecipe(ItemStack[] matrix) {
        for (PastryRecipe recipe : RECIPES) {
            boolean matches = Objects.isNull(recipe.shape()) ? matchesShapeless(recipe, matrix) : matchesShaped(recipe, matrix);
            if (matches) {
                return recipe;
            }
        }
        return null;
    }

    private static ItemStack createResult(PastryRecipe recipe) {
        ItemStack result = new Pastry(recipe.result()).getItem();
        result.setAmount(recipe.amount());
        return result;
    }

    /**
     * Matches every item in the grid to a different ingredient, in any arrangement.
     */
    private static boolean matchesShapeless(PastryRecipe recipe, ItemStack[] matrix) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack item : matrix) {
            if (!isEmpty(item)) {
                items.add(item);
            }
        }
        if (items.size() != recipe.ingredients().size()) {
            return false;
        }
        return assign(items, 0, recipe.ingredients(), new boolean[recipe.ingredients().size()]);
    }

    /**
     * Finds an ingredient for each remaining item by trying every free one, as ingredients such as an Apple or a Green
     * Apple can overlap.
     */
    private static boolean assign(List<ItemStack> items, int index, List<Ingredient> ingredients, boolean[] used) {
        if (index == items.size()) {
            return true;
        }
        for (int i = 0; i < ingredients.size(); i++) {
            if (used[i] || !ingredients.get(i).matches(items.get(index))) {
                continue;
            }
            used[i] = true;
            if (assign(items, index + 1, ingredients, used)) {
                return true;
            }
            used[i] = false;
        }
        return false;
    }

    /**
     * Matches the grid to the shape anywhere in it, or to its mirror image, as vanilla shaped recipes do.
     */
    private static boolean matchesShaped(PastryRecipe recipe, ItemStack[] matrix) {
        int size = (int) Math.round(Math.sqrt(matrix.length));
        String[] shape = recipe.shape();
        int rows = shape.length;
        int columns = shape[0].length();
        for (int top = 0; top + rows <= size; top++) {
            for (int left = 0; left + columns <= size; left++) {
                if (matchesAt(recipe, matrix, size, top, left, false) || matchesAt(recipe, matrix, size, top, left, true)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesAt(PastryRecipe recipe, ItemStack[] matrix, int size, int top, int left, boolean mirrored) {
        String[] shape = recipe.shape();
        int columns = shape[0].length();
        for (int row = 0; row < size; row++) {
            for (int column = 0; column < size; column++) {
                ItemStack item = matrix[row * size + column];
                int shapeRow = row - top;
                int shapeColumn = column - left;
                boolean inside = shapeRow >= 0 && shapeRow < shape.length && shapeColumn >= 0 && shapeColumn < columns;
                char symbol = inside ? shape[shapeRow].charAt(mirrored ? columns - 1 - shapeColumn : shapeColumn) : ' ';
                if (symbol == ' ') {
                    if (!isEmpty(item)) {
                        return false;
                    }
                } else if (!recipe.keys().get(symbol).matches(item)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isEmpty(ItemStack item) {
        return Objects.isNull(item) || item.getType() == Material.AIR;
    }

    private static PastryRecipe shapeless(PastryType result, int amount, Object... ingredients) {
        List<Ingredient> list = new ArrayList<>();
        for (Object ingredient : ingredients) {
            if (ingredient instanceof Ingredient single) {
                list.add(single);
            } else if (ingredient instanceof List<?> several) {
                for (Object each : several) {
                    list.add((Ingredient) each);
                }
            }
        }
        return new PastryRecipe(result, amount, List.copyOf(list), null, null);
    }

    private static PastryRecipe shaped(PastryType result, int amount, String[] shape, Map<Character, Ingredient> keys) {
        return new PastryRecipe(result, amount, null, shape, keys);
    }

    private static List<Ingredient> times(int count, Ingredient ingredient) {
        List<Ingredient> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(ingredient);
        }
        return list;
    }

    private static Ingredient vanilla(Material... materials) {
        return new Ingredient(EnumSet.of(materials[0], materials), EnumSet.noneOf(ProduceType.class), null);
    }

    private static Ingredient produce(ProduceType type) {
        return new Ingredient(EnumSet.noneOf(Material.class), EnumSet.of(type), null);
    }

    private static Ingredient pastry(PastryType type) {
        return new Ingredient(EnumSet.noneOf(Material.class), EnumSet.noneOf(ProduceType.class), type);
    }

    /**
     * Represents a pastry recipe as the /recipes guide shows it.
     *
     * @param grid The 3x3 grid of exact items, null where empty.
     * @param alternatives The other vanilla items each slot also takes.
     * @param result The pastries made.
     * @param month The only month it bakes in, or null if it bakes all year.
     */
    public record GuideRecipe(ItemStack[] grid, List<List<Material>> alternatives, ItemStack result, Month month) {

    }

    /**
     * Represents a pastry's recipe: shapeless when shape is null, otherwise a fixed shape whose symbols are keys.
     */
    private record PastryRecipe(PastryType result, int amount, List<Ingredient> ingredients, String[] shape, Map<Character, Ingredient> keys) {

    }

    /**
     * Represents one slot of a recipe, accepting plain vanilla items of the given materials, the given produce, or the given
     * pastry. A custom item never counts as the vanilla item it is made from.
     */
    private record Ingredient(Set<Material> vanilla, Set<ProduceType> produce, PastryType pastry) {

        boolean matches(ItemStack item) {
            if (isEmpty(item)) {
                return false;
            }
            PastryType pastryType = Pastry.getType(item);
            if (Objects.nonNull(pastryType)) {
                return pastryType == pastry;
            }
            ProduceType produceType = Produce.getType(item);
            if (Objects.nonNull(produceType)) {
                return produce.contains(produceType);
            }
            return !CustomItemUtils.isCustomItem(item) && vanilla.contains(item.getType());
        }

        ItemStack display() {
            if (Objects.nonNull(pastry)) {
                return new Pastry(pastry).getItem();
            }
            if (vanilla.isEmpty()) {
                return new Produce(produce.iterator().next()).getItem();
            }
            return new ItemStack(vanilla.iterator().next());
        }

        List<Material> alternatives() {
            return vanilla.size() > 1 ? List.copyOf(vanilla) : List.of();
        }

        RecipeChoice choice() {
            Set<Material> bases = EnumSet.noneOf(Material.class);
            bases.addAll(vanilla);
            for (ProduceType type : produce) {
                bases.add(type.getBaseMaterial());
            }
            if (Objects.nonNull(pastry)) {
                bases.add(PastryType.BASE_MATERIAL);
            }
            return new RecipeChoice.MaterialChoice(new ArrayList<>(bases));
        }
    }
}
