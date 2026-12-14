package com.aearost.aranarthcore.recipes;

import com.aearost.aranarthcore.items.Plate;
import com.aearost.aranarthcore.utils.PlateUtils;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Creates the Plate recipes: 3 Clay Balls in a row make an Unglazed Plate, whose rim is dyed with one dye or the whole
 * Plate with 2, optionally with a Pottery Sherd's motif, in a crafting table. It is then glazed into a Plate in a furnace,
 * keeping its colour and motif.
 */
public class RecipePlate {

    /** The key of the recipe that dyes an Unglazed Plate, whose result is worked out from the grid. */
    public static final String DYE_KEY = "AC_PLATE_DYE";
    /** The key of the recipe that dyes an Unglazed Plate and gives it a sherd's motif, whose result is worked out from the grid. */
    public static final String SHERD_KEY = "AC_PLATE_SHERD";
    /** The key of the recipe that paints a whole Unglazed Plate with 2 dyes, whose result is worked out from the grid. */
    public static final String SOLID_DYE_KEY = "AC_PLATE_DYE_SOLID";
    /** The key of the recipe that paints a whole Unglazed Plate and its sherd motif, whose result is worked out from the grid. */
    public static final String SOLID_SHERD_KEY = "AC_PLATE_SHERD_SOLID";
    private static final List<String> CUSTOMIZE_KEYS = List.of(DYE_KEY, SHERD_KEY, SOLID_DYE_KEY, SOLID_SHERD_KEY);
    private static final float EXPERIENCE = 0.1F;
    private static final int COOK_TICKS = 200;

    public RecipePlate(Plugin plugin) {
        createRecipes(plugin);
    }

    /**
     * Creates the recipes.
     *
     * @param plugin The plugin.
     */
    private void createRecipes(Plugin plugin) {
        ItemStack blank = new Plate(false, null, null, false).getItem();
        ShapedRecipe clay = new ShapedRecipe(new NamespacedKey(plugin, "AC_PLATE"), blank);
        clay.shape("CCC");
        clay.setIngredient('C', Material.CLAY_BALL);
        Bukkit.addRecipe(clay);

        List<Material> dyes = new ArrayList<>();
        List<Material> sherds = new ArrayList<>();
        for (Material material : Material.values()) {
            if (Objects.nonNull(PlateUtils.getDye(material))) {
                dyes.add(material);
            } else if (Objects.nonNull(PlateUtils.getSherd(material))) {
                sherds.add(material);
            }
        }
        // The result shown is replaced by the real one in CraftingOverridesListener
        addCustomizeRecipe(plugin, DYE_KEY, blank, dyes, 1, null);
        addCustomizeRecipe(plugin, SHERD_KEY, blank, dyes, 1, sherds);
        addCustomizeRecipe(plugin, SOLID_DYE_KEY, blank, dyes, 2, null);
        addCustomizeRecipe(plugin, SOLID_SHERD_KEY, blank, dyes, 2, sherds);

        // One furnace recipe per style, so a furnace keeps stacking the same style in its output as usual
        addFurnaceRecipe(plugin, null, null, false);
        for (DyeColor dye : DyeColor.values()) {
            for (boolean solid : new boolean[]{false, true}) {
                addFurnaceRecipe(plugin, dye, null, solid);
                for (String sherd : PlateUtils.getSherds()) {
                    addFurnaceRecipe(plugin, dye, sherd, solid);
                }
            }
        }
    }

    private void addCustomizeRecipe(Plugin plugin, String key, ItemStack blank, List<Material> dyes, int dyeCount, List<Material> sherds) {
        ShapelessRecipe recipe = new ShapelessRecipe(new NamespacedKey(plugin, key), blank);
        recipe.addIngredient(RecipeChoice.exactChoice(blank));
        for (int i = 0; i < dyeCount; i++) {
            recipe.addIngredient(new RecipeChoice.MaterialChoice(dyes));
        }
        if (Objects.nonNull(sherds)) {
            recipe.addIngredient(new RecipeChoice.MaterialChoice(sherds));
        }
        Bukkit.addRecipe(recipe);
    }

    private void addFurnaceRecipe(Plugin plugin, DyeColor dye, String sherd, boolean solid) {
        String name = "AC_PLATE_GLAZE" + (solid ? "_SOLID" : "") + (Objects.isNull(dye) ? "" : "_" + dye.name())
                + (Objects.isNull(sherd) ? "" : "_" + sherd.toUpperCase(Locale.ROOT));
        RecipeChoice unglazed = RecipeChoice.exactChoice(new Plate(false, dye, sherd, solid).getItem());
        Bukkit.addRecipe(new FurnaceRecipe(new NamespacedKey(plugin, name), new Plate(true, dye, sherd, solid).getItem(), unglazed,
                EXPERIENCE, COOK_TICKS));
    }

    /**
     * Determines if the recipe dyes an Unglazed Plate, whose result depends on the grid.
     *
     * @param recipe The matched recipe.
     * @return True if it is one of the Plate customizing recipes.
     */
    public static boolean isCustomizeRecipe(Recipe recipe) {
        if (!(recipe instanceof Keyed keyed)) {
            return false;
        }
        String key = keyed.getKey().getKey();
        for (String customizeKey : CUSTOMIZE_KEYS) {
            if (customizeKey.equalsIgnoreCase(key)) {
                return true;
            }
        }
        return false;
    }
}
