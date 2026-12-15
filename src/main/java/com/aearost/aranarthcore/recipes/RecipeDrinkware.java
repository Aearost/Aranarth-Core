package com.aearost.aranarthcore.recipes;

import com.aearost.aranarthcore.enums.DrinkwareType;
import com.aearost.aranarthcore.items.Drinkware;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.plugin.Plugin;

import java.util.List;

/**
 * Creates the drinking cup recipes, each cup made from its own materials in a crafting table, and the recipes that fill
 * an empty cup with a potion or brew.
 */
public class RecipeDrinkware {

    private static final String FILL_KEY = "AC_DRINKWARE_FILL";
    private static final String COCONUT_KEY = "AC_COCONUT_CUP";
    private static final int COCONUT_CUPS = 2;
    private static final List<Material> HEADS = List.of(Material.SKELETON_SKULL, Material.WITHER_SKELETON_SKULL, Material.ZOMBIE_HEAD,
            Material.CREEPER_HEAD, Material.PIGLIN_HEAD, Material.DRAGON_HEAD, Material.PLAYER_HEAD);

    public RecipeDrinkware(Plugin plugin) {
        createRecipes(plugin);
    }

    /**
     * Creates the recipes.
     *
     * @param plugin The plugin.
     */
    private void createRecipes(Plugin plugin) {
        // Stemmed cups are crafted top to bottom: bowl, stem, foot
        addColumn(plugin, DrinkwareType.WINE_GLASS, Material.GLASS, Material.GLASS_PANE, Material.GLASS_PANE);
        addColumn(plugin, DrinkwareType.GOBLET, Material.IRON_INGOT, Material.IRON_NUGGET, Material.IRON_NUGGET);
        addColumn(plugin, DrinkwareType.GILDED_CHALICE, Material.GOLD_INGOT, Material.EMERALD, Material.GOLD_INGOT);
        addColumn(plugin, DrinkwareType.CRYSTAL_GOBLET, Material.GLASS, Material.AMETHYST_SHARD, Material.AMETHYST_SHARD);

        addHorn(plugin, DrinkwareType.COPPER_ALE_HORN, Material.COPPER_INGOT);
        addHorn(plugin, DrinkwareType.GOLDEN_ALE_HORN, Material.GOLD_INGOT);
        addHorn(plugin, DrinkwareType.IRON_ALE_HORN, Material.IRON_INGOT);

        ShapelessRecipe coconut = new ShapelessRecipe(new NamespacedKey(plugin, COCONUT_KEY),
                new Drinkware(DrinkwareType.COCONUT_CUP, null).getItem().asQuantity(COCONUT_CUPS));
        coconut.addIngredient(RecipeChoice.exactChoice(new Produce(ProduceType.COCONUT).getItem()));
        Bukkit.addRecipe(coconut);

        // Any mob or player head, though custom textured heads are refused as custom items in CraftingOverridesListener
        ShapelessRecipe skull = new ShapelessRecipe(new NamespacedKey(plugin, "AC_SKULL_MUG"), new Drinkware(DrinkwareType.SKULL_MUG, null).getItem());
        skull.addIngredient(new RecipeChoice.MaterialChoice(HEADS));
        Bukkit.addRecipe(skull);

        ShapedRecipe mug = new ShapedRecipe(new NamespacedKey(plugin, "AC_WOODEN_MUG"), new Drinkware(DrinkwareType.WOODEN_MUG, null).getItem());
        mug.shape("PNP");
        mug.setIngredient('P', new RecipeChoice.MaterialChoice(Tag.PLANKS));
        mug.setIngredient('N', Material.IRON_NUGGET);
        Bukkit.addRecipe(mug);

        // Matches any cup, even one renamed in an anvil. The result shown is worked out from the grid in
        // CraftingOverridesListener, which shows nothing for plain Paper
        ShapelessRecipe fill = new ShapelessRecipe(new NamespacedKey(plugin, FILL_KEY), new Drinkware(DrinkwareType.WINE_GLASS, null).getItem());
        fill.addIngredient(Material.PAPER);
        fill.addIngredient(Material.POTION);
        Bukkit.addRecipe(fill);
    }

    private void addColumn(Plugin plugin, DrinkwareType type, Material top, Material middle, Material bottom) {
        ShapedRecipe recipe = new ShapedRecipe(new NamespacedKey(plugin, "AC_" + type.name()), new Drinkware(type, null).getItem());
        recipe.shape("T", "M", "B");
        recipe.setIngredient('T', top);
        recipe.setIngredient('M', middle);
        recipe.setIngredient('B', bottom);
        Bukkit.addRecipe(recipe);
    }

    private void addHorn(Plugin plugin, DrinkwareType type, Material metal) {
        ShapelessRecipe recipe = new ShapelessRecipe(new NamespacedKey(plugin, "AC_" + type.name()), new Drinkware(type, null).getItem());
        recipe.addIngredient(Material.GOAT_HORN);
        recipe.addIngredient(metal);
        Bukkit.addRecipe(recipe);
    }

    /**
     * Determines if the recipe fills a cup with a potion or brew.
     *
     * @param recipe The matched recipe.
     * @return True if it is the cup filling recipe.
     */
    public static boolean isFillRecipe(Recipe recipe) {
        return recipe instanceof Keyed keyed && keyed.getKey().getKey().equalsIgnoreCase(FILL_KEY);
    }

    /**
     * Determines if the recipe splits a Coconut into Coconut Shell Cups.
     *
     * @param recipe The matched recipe.
     * @return True if it is the Coconut Shell Cup recipe.
     */
    public static boolean isCoconutRecipe(Recipe recipe) {
        return recipe instanceof Keyed keyed && keyed.getKey().getKey().equalsIgnoreCase(COCONUT_KEY);
    }
}
