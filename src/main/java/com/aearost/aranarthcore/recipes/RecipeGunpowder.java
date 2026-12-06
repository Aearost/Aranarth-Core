package com.aearost.aranarthcore.recipes;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.plugin.Plugin;

/**
 * Provides the alternate recipe that crafts Gunpowder from Sulfur, Charcoal and Bone Meal.
 */
public class RecipeGunpowder {

    /**
     * Registers the recipe.
     *
     * @param plugin The plugin.
     */
    public RecipeGunpowder(Plugin plugin) {
        createRecipe(plugin);
    }

    /**
     * Creates the recipe for getting Gunpowder.
     *
     * @param plugin The plugin.
     */
    private void createRecipe(Plugin plugin) {
        NamespacedKey nk = new NamespacedKey(plugin, "AC_GUNPOWDER");
        ShapelessRecipe recipe = new ShapelessRecipe(nk, new ItemStack(Material.GUNPOWDER, 2));

        recipe.addIngredient(1, Material.SULFUR);
        recipe.addIngredient(1, Material.CHARCOAL);
        recipe.addIngredient(2, Material.BONE_MEAL);

        Bukkit.addRecipe(recipe);
    }
}
