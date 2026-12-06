package com.aearost.aranarthcore.recipes.produce;

import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Crafts one piece of produce on its own into what it holds.
 */
public class RecipeProduce {

    public static final String KEY = "AC_PRODUCE";

    /**
     * What each piece of produce is crafted into, and how many.
     *
     * @param type The produce it is crafted into, or null if it is crafted into a vanilla item.
     * @param vanilla The vanilla item it is crafted into, used when type is null.
     */
    private record Result(ProduceType type, Material vanilla, int amount) {

        Result(ProduceType type, int amount) {
            this(type, null, amount);
        }

        Result(Material vanilla, int amount) {
            this(null, vanilla, amount);
        }

        ItemStack create() {
            ItemStack item = Objects.isNull(type) ? new ItemStack(vanilla) : new Produce(type).getItem();
            item.setAmount(amount);
            return item;
        }
    }

    private static final Map<ProduceType, Result> RESULTS = Map.ofEntries(
            Map.entry(ProduceType.RICE_STALK, new Result(ProduceType.RICE, 2)),
            Map.entry(ProduceType.TOMATO, new Result(ProduceType.TOMATO_SEEDS, 2)),
            Map.entry(ProduceType.GREEN_BELL_PEPPER, new Result(ProduceType.BELL_PEPPER_SEEDS, 2)),
            Map.entry(ProduceType.YELLOW_BELL_PEPPER, new Result(ProduceType.BELL_PEPPER_SEEDS, 2)),
            Map.entry(ProduceType.ORANGE_BELL_PEPPER, new Result(ProduceType.BELL_PEPPER_SEEDS, 2)),
            Map.entry(ProduceType.RED_BELL_PEPPER, new Result(ProduceType.BELL_PEPPER_SEEDS, 2)),
            Map.entry(ProduceType.CORN, new Result(ProduceType.CORN_SEEDS, 2)),
            Map.entry(ProduceType.CABBAGE, new Result(ProduceType.CABBAGE_SEEDS, 1)),
            Map.entry(ProduceType.LETTUCE, new Result(ProduceType.LETTUCE_SEEDS, 1)),
            Map.entry(ProduceType.CANTALOUPE_SLICE, new Result(ProduceType.CANTALOUPE_SEEDS, 1)),
            Map.entry(ProduceType.KIWI, new Result(ProduceType.KIWI_SEEDS, 2)),
            Map.entry(ProduceType.ACORN, new Result(Material.OAK_SAPLING, 1)));

    public RecipeProduce(Plugin plugin) {
        createRecipe(plugin);
    }

    /**
     * Creates the recipe.
     *
     * @param plugin The plugin.
     */
    private void createRecipe(Plugin plugin) {
        // Only the bases that no single-item vanilla recipe uses
        Set<Material> bases = EnumSet.noneOf(Material.class);
        for (ProduceType type : RESULTS.keySet()) {
            Material base = type.getBaseMaterial();
            if (base != Material.BEETROOT && base != Material.MELON_SLICE) {
                bases.add(base);
            }
        }
        ShapelessRecipe recipe = new ShapelessRecipe(new NamespacedKey(plugin, KEY), new Produce(ProduceType.RICE).getItem());
        recipe.addIngredient(new RecipeChoice.MaterialChoice(new ArrayList<>(bases)));
        Bukkit.addRecipe(recipe);
    }

    /**
     * Determines if the crafting grid holds exactly one piece of produce and nothing else.
     *
     * @param matrix The crafting grid.
     * @return Confirmation of whether the grid holds a single piece of produce.
     */
    public static boolean isSingleProduce(ItemStack[] matrix) {
        ItemStack only = getOnlyItem(matrix);
        return Objects.nonNull(only) && Objects.nonNull(Produce.getType(only));
    }

    /**
     * Provides what the crafting grid makes, when it holds exactly one piece of produce that can be crafted and nothing else.
     *
     * @return The result, or null if the grid makes nothing.
     */
    public static ItemStack getResult(ItemStack[] matrix) {
        ItemStack only = getOnlyItem(matrix);
        // A plain vanilla item is not produce, and the map cannot be searched for null
        ProduceType type = Objects.isNull(only) ? null : Produce.getType(only);
        Result result = Objects.isNull(type) ? null : RESULTS.get(type);
        return Objects.isNull(result) ? null : result.create();
    }

    /**
     * @return The only item in the crafting grid, or null if it is empty or holds more than one item.
     */
    private static ItemStack getOnlyItem(ItemStack[] matrix) {
        ItemStack only = null;
        for (ItemStack item : matrix) {
            if (Objects.isNull(item) || item.getType() == Material.AIR) {
                continue;
            }
            if (Objects.nonNull(only)) {
                return null;
            }
            only = item;
        }
        return only;
    }
}
