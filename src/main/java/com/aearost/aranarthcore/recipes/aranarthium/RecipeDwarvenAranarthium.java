package com.aearost.aranarthcore.recipes.aranarthium;

import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumDwarven;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.Plugin;

public class RecipeDwarvenAranarthium {

    public RecipeDwarvenAranarthium(Plugin plugin) {
        createRecipe(plugin);
    }

    /**
     * Creates the recipe for getting Dwarven Aranarthium.
     *
     * @param plugin The plugin.
     */
    private void createRecipe(Plugin plugin) {
        NamespacedKey nk = new NamespacedKey(plugin, "AC_DWARVEN_ARANARTHIUM");
        ShapedRecipe recipe = new ShapedRecipe(nk, new AranarthiumDwarven().getItem());

        recipe.shape("HBH", "AEA", "GRG");

        recipe.setIngredient('H', Material.GOAT_HORN);
        recipe.setIngredient('B', Material.GLOW_BERRIES);
        recipe.setIngredient('A', Material.ANCIENT_DEBRIS);
        recipe.setIngredient('E', Material.ECHO_SHARD);
        recipe.setIngredient('G', Material.GOLD_BLOCK);
        recipe.setIngredient('R', Material.RABBIT_FOOT);

        Bukkit.addRecipe(recipe);
    }
}
