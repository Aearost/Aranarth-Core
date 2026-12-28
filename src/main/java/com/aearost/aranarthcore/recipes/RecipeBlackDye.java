package com.aearost.aranarthcore.recipes;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.plugin.Plugin;

/**
 * Registers the recipes that crush Charcoal or Coal into Black Dye.
 */
public class RecipeBlackDye {

    public RecipeBlackDye(Plugin plugin) {
        createRecipe(plugin, "AC_BLACK_DYE", Material.CHARCOAL);
        createRecipe(plugin, "AC_BLACK_DYE_FROM_COAL", Material.COAL);
    }

    /**
     * Creates a recipe that turns a single ingredient into 2 Black Dye.
     *
     * @param plugin The plugin.
     * @param key The recipe key.
     * @param ingredient The material crushed into the dye.
     */
    private void createRecipe(Plugin plugin, String key, Material ingredient) {
        NamespacedKey nk = new NamespacedKey(plugin, key);
        ShapelessRecipe recipe = new ShapelessRecipe(nk, new ItemStack(Material.BLACK_DYE, 2));

        recipe.addIngredient(1, ingredient);

        Bukkit.addRecipe(recipe);
    }
}
