package com.aearost.aranarthcore.recipes;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.StonecuttingRecipe;
import org.bukkit.plugin.Plugin;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class RecipeSawmill {

    /** Planks a single log, wood or bamboo block saws into. */
    private static final int PLANKS_PER_LOG = 6;
    /** Recipe key suffixes of the wood products, in the same order as {@link #PRODUCT_COUNTS_PER_PLANK}. */
    private static final List<String> PRODUCT_KEY_SUFFIXES = List.of("stair", "slab", "door", "trapdoor", "plate", "button", "fence", "fence_gate", "stick",
            "sign");
    /** Amount of each wood product a single plank saws into. */
    private static final List<Integer> PRODUCT_COUNTS_PER_PLANK = List.of(1, 2, 1, 1, 1, 2, 1, 1, 3, 1);

    private static final Set<Material> WOOD_BLOCKS = EnumSet.of(
            Material.OAK_LOG, Material.OAK_WOOD, Material.STRIPPED_OAK_LOG, Material.STRIPPED_OAK_WOOD,
            Material.SPRUCE_LOG, Material.SPRUCE_WOOD, Material.STRIPPED_SPRUCE_LOG, Material.STRIPPED_SPRUCE_WOOD,
            Material.BIRCH_LOG, Material.BIRCH_WOOD, Material.STRIPPED_BIRCH_LOG, Material.STRIPPED_BIRCH_WOOD,
            Material.JUNGLE_LOG, Material.JUNGLE_WOOD, Material.STRIPPED_JUNGLE_LOG, Material.STRIPPED_JUNGLE_WOOD,
            Material.ACACIA_LOG, Material.ACACIA_WOOD, Material.STRIPPED_ACACIA_LOG, Material.STRIPPED_ACACIA_WOOD,
            Material.DARK_OAK_LOG, Material.DARK_OAK_WOOD, Material.STRIPPED_DARK_OAK_LOG, Material.STRIPPED_DARK_OAK_WOOD,
            Material.MANGROVE_LOG, Material.MANGROVE_WOOD, Material.STRIPPED_MANGROVE_LOG, Material.STRIPPED_MANGROVE_WOOD,
            Material.CHERRY_LOG, Material.CHERRY_WOOD, Material.STRIPPED_CHERRY_LOG, Material.STRIPPED_CHERRY_WOOD,
            Material.PALE_OAK_LOG, Material.PALE_OAK_WOOD, Material.STRIPPED_PALE_OAK_LOG, Material.STRIPPED_PALE_OAK_WOOD,
            Material.POPLAR_LOG, Material.POPLAR_WOOD, Material.STRIPPED_POPLAR_LOG, Material.STRIPPED_POPLAR_WOOD,
            Material.CRIMSON_STEM, Material.CRIMSON_HYPHAE, Material.STRIPPED_CRIMSON_STEM, Material.STRIPPED_CRIMSON_HYPHAE,
            Material.WARPED_STEM, Material.WARPED_HYPHAE, Material.STRIPPED_WARPED_STEM, Material.STRIPPED_WARPED_HYPHAE,
            Material.BAMBOO_BLOCK, Material.STRIPPED_BAMBOO_BLOCK
    );

    public static boolean isWoodBlock(Material material) {
        return WOOD_BLOCKS.contains(material);
    }

    public RecipeSawmill(Plugin plugin) {
        registerAll(plugin);
    }

    private void registerAll(Plugin plugin) {
        Object[][] woodTypes = {
                {Material.OAK_LOG, Material.OAK_WOOD, Material.STRIPPED_OAK_LOG, Material.STRIPPED_OAK_WOOD, Material.OAK_PLANKS, Material.OAK_STAIRS, Material.OAK_SLAB, Material.OAK_DOOR, Material.OAK_TRAPDOOR, Material.OAK_PRESSURE_PLATE, Material.OAK_BUTTON, Material.OAK_SHELF, Material.OAK_FENCE, Material.OAK_FENCE_GATE, Material.OAK_SIGN},
                {Material.SPRUCE_LOG, Material.SPRUCE_WOOD, Material.STRIPPED_SPRUCE_LOG, Material.STRIPPED_SPRUCE_WOOD, Material.SPRUCE_PLANKS, Material.SPRUCE_STAIRS, Material.SPRUCE_SLAB, Material.SPRUCE_DOOR, Material.SPRUCE_TRAPDOOR, Material.SPRUCE_PRESSURE_PLATE, Material.SPRUCE_BUTTON, Material.SPRUCE_SHELF, Material.SPRUCE_FENCE, Material.SPRUCE_FENCE_GATE, Material.SPRUCE_SIGN},
                {Material.BIRCH_LOG, Material.BIRCH_WOOD, Material.STRIPPED_BIRCH_LOG, Material.STRIPPED_BIRCH_WOOD, Material.BIRCH_PLANKS, Material.BIRCH_STAIRS, Material.BIRCH_SLAB, Material.BIRCH_DOOR, Material.BIRCH_TRAPDOOR, Material.BIRCH_PRESSURE_PLATE, Material.BIRCH_BUTTON, Material.BIRCH_SHELF, Material.BIRCH_FENCE, Material.BIRCH_FENCE_GATE, Material.BIRCH_SIGN},
                {Material.JUNGLE_LOG, Material.JUNGLE_WOOD, Material.STRIPPED_JUNGLE_LOG, Material.STRIPPED_JUNGLE_WOOD, Material.JUNGLE_PLANKS, Material.JUNGLE_STAIRS, Material.JUNGLE_SLAB, Material.JUNGLE_DOOR, Material.JUNGLE_TRAPDOOR, Material.JUNGLE_PRESSURE_PLATE, Material.JUNGLE_BUTTON, Material.JUNGLE_SHELF, Material.JUNGLE_FENCE, Material.JUNGLE_FENCE_GATE, Material.JUNGLE_SIGN},
                {Material.ACACIA_LOG, Material.ACACIA_WOOD, Material.STRIPPED_ACACIA_LOG, Material.STRIPPED_ACACIA_WOOD, Material.ACACIA_PLANKS, Material.ACACIA_STAIRS, Material.ACACIA_SLAB, Material.ACACIA_DOOR, Material.ACACIA_TRAPDOOR, Material.ACACIA_PRESSURE_PLATE, Material.ACACIA_BUTTON, Material.ACACIA_SHELF, Material.ACACIA_FENCE, Material.ACACIA_FENCE_GATE, Material.ACACIA_SIGN},
                {Material.DARK_OAK_LOG, Material.DARK_OAK_WOOD, Material.STRIPPED_DARK_OAK_LOG, Material.STRIPPED_DARK_OAK_WOOD, Material.DARK_OAK_PLANKS, Material.DARK_OAK_STAIRS, Material.DARK_OAK_SLAB, Material.DARK_OAK_DOOR, Material.DARK_OAK_TRAPDOOR, Material.DARK_OAK_PRESSURE_PLATE, Material.DARK_OAK_BUTTON, Material.DARK_OAK_SHELF, Material.DARK_OAK_FENCE, Material.DARK_OAK_FENCE_GATE, Material.DARK_OAK_SIGN},
                {Material.MANGROVE_LOG, Material.MANGROVE_WOOD, Material.STRIPPED_MANGROVE_LOG, Material.STRIPPED_MANGROVE_WOOD, Material.MANGROVE_PLANKS, Material.MANGROVE_STAIRS, Material.MANGROVE_SLAB, Material.MANGROVE_DOOR, Material.MANGROVE_TRAPDOOR, Material.MANGROVE_PRESSURE_PLATE, Material.MANGROVE_BUTTON, Material.MANGROVE_SHELF, Material.MANGROVE_FENCE, Material.MANGROVE_FENCE_GATE, Material.MANGROVE_SIGN},
                {Material.CHERRY_LOG, Material.CHERRY_WOOD, Material.STRIPPED_CHERRY_LOG, Material.STRIPPED_CHERRY_WOOD, Material.CHERRY_PLANKS, Material.CHERRY_STAIRS, Material.CHERRY_SLAB, Material.CHERRY_DOOR, Material.CHERRY_TRAPDOOR, Material.CHERRY_PRESSURE_PLATE, Material.CHERRY_BUTTON, Material.CHERRY_SHELF, Material.CHERRY_FENCE, Material.CHERRY_FENCE_GATE, Material.CHERRY_SIGN},
                {Material.PALE_OAK_LOG, Material.PALE_OAK_WOOD, Material.STRIPPED_PALE_OAK_LOG, Material.STRIPPED_PALE_OAK_WOOD, Material.PALE_OAK_PLANKS, Material.PALE_OAK_STAIRS, Material.PALE_OAK_SLAB, Material.PALE_OAK_DOOR, Material.PALE_OAK_TRAPDOOR, Material.PALE_OAK_PRESSURE_PLATE, Material.PALE_OAK_BUTTON, Material.PALE_OAK_SHELF, Material.PALE_OAK_FENCE, Material.PALE_OAK_FENCE_GATE, Material.PALE_OAK_SIGN},
                {Material.POPLAR_LOG, Material.POPLAR_WOOD, Material.STRIPPED_POPLAR_LOG, Material.STRIPPED_POPLAR_WOOD, Material.POPLAR_PLANKS, Material.POPLAR_STAIRS, Material.POPLAR_SLAB, Material.POPLAR_DOOR, Material.POPLAR_TRAPDOOR, Material.POPLAR_PRESSURE_PLATE, Material.POPLAR_BUTTON, Material.POPLAR_SHELF, Material.POPLAR_FENCE, Material.POPLAR_FENCE_GATE, Material.POPLAR_SIGN},
                {Material.CRIMSON_STEM, Material.CRIMSON_HYPHAE, Material.STRIPPED_CRIMSON_STEM, Material.STRIPPED_CRIMSON_HYPHAE, Material.CRIMSON_PLANKS, Material.CRIMSON_STAIRS, Material.CRIMSON_SLAB, Material.CRIMSON_DOOR, Material.CRIMSON_TRAPDOOR, Material.CRIMSON_PRESSURE_PLATE, Material.CRIMSON_BUTTON, Material.CRIMSON_SHELF, Material.CRIMSON_FENCE, Material.CRIMSON_FENCE_GATE, Material.CRIMSON_SIGN},
                {Material.WARPED_STEM, Material.WARPED_HYPHAE, Material.STRIPPED_WARPED_STEM, Material.STRIPPED_WARPED_HYPHAE, Material.WARPED_PLANKS, Material.WARPED_STAIRS, Material.WARPED_SLAB, Material.WARPED_DOOR, Material.WARPED_TRAPDOOR, Material.WARPED_PRESSURE_PLATE, Material.WARPED_BUTTON, Material.WARPED_SHELF, Material.WARPED_FENCE, Material.WARPED_FENCE_GATE, Material.WARPED_SIGN},
        };

        for (Object[] wood : woodTypes) {
            Material log = (Material) wood[0];
            Material woodMat = (Material) wood[1];
            Material stripLog = (Material) wood[2];
            Material stripWood = (Material) wood[3];
            Material planks = (Material) wood[4];
            Material stair = (Material) wood[5];
            Material slab = (Material) wood[6];
            Material door = (Material) wood[7];
            Material trapdoor = (Material) wood[8];
            Material plate = (Material) wood[9];
            Material button = (Material) wood[10];
            Material shelf = (Material) wood[11];
            Material fence = (Material) wood[12];
            Material fenceGate = (Material) wood[13];
            Material sign = (Material) wood[14];

            String prefix = log.name().toLowerCase();
            List<Material> products = List.of(stair, slab, door, trapdoor, plate, button, fence, fenceGate, Material.STICK, sign);

            // Log as input - crafting planks, stripped log, wood block, shelf
            add(plugin, prefix + "_planks", planks, PLANKS_PER_LOG, log);
            add(plugin, prefix + "_striplog", stripLog, 1, log);
            add(plugin, prefix + "_wood", woodMat, 1, log);
            add(plugin, prefix + "_shelf", shelf, 1, log);
            addWoodProducts(plugin, log, PLANKS_PER_LOG, products);

            // Wood as input - crafting planks, stripped wood, shelf
            add(plugin, woodMat.name().toLowerCase() + "_planks", planks, PLANKS_PER_LOG, woodMat);
            add(plugin, woodMat.name().toLowerCase() + "_stripwood", stripWood, 1, woodMat);
            add(plugin, woodMat.name().toLowerCase() + "_shelf", shelf, 1, woodMat);
            addWoodProducts(plugin, woodMat, PLANKS_PER_LOG, products);

            // Stripped log as input - crafting planks, shelf
            add(plugin, stripLog.name().toLowerCase() + "_planks", planks, PLANKS_PER_LOG, stripLog);
            add(plugin, stripLog.name().toLowerCase() + "_shelf", shelf, 1, stripLog);
            addWoodProducts(plugin, stripLog, PLANKS_PER_LOG, products);

            // Stripped wood as input - crafting planks, shelf
            add(plugin, stripWood.name().toLowerCase() + "_planks", planks, PLANKS_PER_LOG, stripWood);
            add(plugin, stripWood.name().toLowerCase() + "_shelf", shelf, 1, stripWood);
            addWoodProducts(plugin, stripWood, PLANKS_PER_LOG, products);

            // Planks as input - crafting wood products
            addWoodProducts(plugin, planks, 1, products);
            add(plugin, planks.name().toLowerCase() + "_shelf", shelf, 1, planks);
        }

        // Wood as input - turning wood back into logs, since custom trees grow from wood rather than logs
        for (Material[] pair : RecipeWoodToLog.getWoodToLog()) {
            add(plugin, pair[0].name().toLowerCase() + "_log", pair[1], 1, pair[0]);
        }

        // Bamboo
        add(plugin, "bamboo_block_planks", Material.BAMBOO_PLANKS, PLANKS_PER_LOG, Material.BAMBOO_BLOCK);
        add(plugin, "bamboo_block_stripblock", Material.STRIPPED_BAMBOO_BLOCK, 1, Material.BAMBOO_BLOCK);
        add(plugin, "bamboo_block_shelf", Material.BAMBOO_SHELF, 1, Material.BAMBOO_BLOCK);
        add(plugin, "stripped_bamboo_planks", Material.BAMBOO_PLANKS, PLANKS_PER_LOG, Material.STRIPPED_BAMBOO_BLOCK);
        add(plugin, "stripped_bamboo_shelf", Material.BAMBOO_SHELF, 1, Material.STRIPPED_BAMBOO_BLOCK);
        add(plugin, "bamboo_planks_shelf", Material.BAMBOO_SHELF, 1, Material.BAMBOO_PLANKS);

        List<Material> bambooProducts = List.of(Material.BAMBOO_STAIRS, Material.BAMBOO_SLAB, Material.BAMBOO_DOOR, Material.BAMBOO_TRAPDOOR,
                Material.BAMBOO_PRESSURE_PLATE, Material.BAMBOO_BUTTON, Material.BAMBOO_FENCE, Material.BAMBOO_FENCE_GATE, Material.STICK, Material.BAMBOO_SIGN);
        addWoodProducts(plugin, Material.BAMBOO_BLOCK, PLANKS_PER_LOG, bambooProducts);
        addWoodProducts(plugin, Material.STRIPPED_BAMBOO_BLOCK, PLANKS_PER_LOG, bambooProducts);
        addWoodProducts(plugin, Material.BAMBOO_PLANKS, 1, bambooProducts);
    }

    /**
     * Registers a sawmill recipe from the input to each wood product, yielding as much as sawing the input into planks first
     * and then sawing every plank would.
     *
     * @param plugin The plugin registering the recipes.
     * @param input The log, wood, bamboo block or planks being sawed.
     * @param planksPerInput The amount of planks a single input is worth.
     * @param products The wood products, in the same order as {@link #PRODUCT_KEY_SUFFIXES}.
     */
    private void addWoodProducts(Plugin plugin, Material input, int planksPerInput, List<Material> products) {
        String prefix = input.name().toLowerCase();
        for (int i = 0; i < products.size(); i++) {
            add(plugin, prefix + "_" + PRODUCT_KEY_SUFFIXES.get(i), products.get(i), PRODUCT_COUNTS_PER_PLANK.get(i) * planksPerInput, input);
        }
    }

    private void add(Plugin plugin, String key, Material output, int count, Material input) {
        StonecuttingRecipe recipe = new StonecuttingRecipe(
                new NamespacedKey(plugin, "sawmill_" + key),
                new ItemStack(output, count),
                input
        );
        Bukkit.addRecipe(recipe);
    }
}
