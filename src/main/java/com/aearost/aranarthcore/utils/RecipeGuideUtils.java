package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RecipeStation;
import com.aearost.aranarthcore.items.AranarthItem;
import com.aearost.aranarthcore.items.ChorusDiamond;
import com.aearost.aranarthcore.items.GodAppleFragment;
import com.aearost.aranarthcore.items.SugarcaneBlock;
import com.aearost.aranarthcore.items.aranarthium.armour.AquaticAranarthiumBoots;
import com.aearost.aranarthcore.items.aranarthium.armour.AquaticAranarthiumChestplate;
import com.aearost.aranarthcore.items.aranarthium.armour.AquaticAranarthiumElytra;
import com.aearost.aranarthcore.items.aranarthium.armour.AquaticAranarthiumHelmet;
import com.aearost.aranarthcore.items.aranarthium.armour.AquaticAranarthiumLeggings;
import com.aearost.aranarthcore.items.aranarthium.armour.ArdentAranarthiumBoots;
import com.aearost.aranarthcore.items.aranarthium.armour.ArdentAranarthiumChestplate;
import com.aearost.aranarthcore.items.aranarthium.armour.ArdentAranarthiumElytra;
import com.aearost.aranarthcore.items.aranarthium.armour.ArdentAranarthiumHelmet;
import com.aearost.aranarthcore.items.aranarthium.armour.ArdentAranarthiumLeggings;
import com.aearost.aranarthcore.items.aranarthium.armour.DwarvenAranarthiumBoots;
import com.aearost.aranarthcore.items.aranarthium.armour.DwarvenAranarthiumChestplate;
import com.aearost.aranarthcore.items.aranarthium.armour.DwarvenAranarthiumElytra;
import com.aearost.aranarthcore.items.aranarthium.armour.DwarvenAranarthiumHelmet;
import com.aearost.aranarthcore.items.aranarthium.armour.DwarvenAranarthiumLeggings;
import com.aearost.aranarthcore.items.aranarthium.armour.EchoAranarthiumBoots;
import com.aearost.aranarthcore.items.aranarthium.armour.EchoAranarthiumChestplate;
import com.aearost.aranarthcore.items.aranarthium.armour.EchoAranarthiumElytra;
import com.aearost.aranarthcore.items.aranarthium.armour.EchoAranarthiumHelmet;
import com.aearost.aranarthcore.items.aranarthium.armour.EchoAranarthiumLeggings;
import com.aearost.aranarthcore.items.aranarthium.armour.ElvenAranarthiumBoots;
import com.aearost.aranarthcore.items.aranarthium.armour.ElvenAranarthiumChestplate;
import com.aearost.aranarthcore.items.aranarthium.armour.ElvenAranarthiumElytra;
import com.aearost.aranarthcore.items.aranarthium.armour.ElvenAranarthiumHelmet;
import com.aearost.aranarthcore.items.aranarthium.armour.ElvenAranarthiumLeggings;
import com.aearost.aranarthcore.items.aranarthium.armour.FaeAranarthiumBoots;
import com.aearost.aranarthcore.items.aranarthium.armour.FaeAranarthiumChestplate;
import com.aearost.aranarthcore.items.aranarthium.armour.FaeAranarthiumElytra;
import com.aearost.aranarthcore.items.aranarthium.armour.FaeAranarthiumHelmet;
import com.aearost.aranarthcore.items.aranarthium.armour.FaeAranarthiumLeggings;
import com.aearost.aranarthcore.items.aranarthium.armour.ScorchedAranarthiumBoots;
import com.aearost.aranarthcore.items.aranarthium.armour.ScorchedAranarthiumChestplate;
import com.aearost.aranarthcore.items.aranarthium.armour.ScorchedAranarthiumElytra;
import com.aearost.aranarthcore.items.aranarthium.armour.ScorchedAranarthiumHelmet;
import com.aearost.aranarthcore.items.aranarthium.armour.ScorchedAranarthiumLeggings;
import com.aearost.aranarthcore.items.aranarthium.armour.SoulboundAranarthiumBoots;
import com.aearost.aranarthcore.items.aranarthium.armour.SoulboundAranarthiumChestplate;
import com.aearost.aranarthcore.items.aranarthium.armour.SoulboundAranarthiumElytra;
import com.aearost.aranarthcore.items.aranarthium.armour.SoulboundAranarthiumHelmet;
import com.aearost.aranarthcore.items.aranarthium.armour.SoulboundAranarthiumLeggings;
import com.aearost.aranarthcore.items.aranarthium.clusters.CopperCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.DiamondCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.EmeraldCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.GoldCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.IronCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.LapisCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.QuartzCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.RedstoneCluster;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumAquatic;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumArdent;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumDwarven;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumEcho;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumElven;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumFae;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumIngot;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumScorched;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumSoulbound;
import com.aearost.aranarthcore.items.arrowhead.Arrowhead;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadAmethyst;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadDiamond;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadDragon;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadExplosive;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadGold;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadGrapple;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadGust;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadHoming;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadIron;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadLightning;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadObsidian;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadRooting;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadShifting;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadSmoke;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadSpectral;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadTether;
import com.aearost.aranarthcore.items.arrowhead.ArrowheadTide;
import com.aearost.aranarthcore.items.essence.EssenceBlank;
import com.aearost.aranarthcore.items.netherite.NetheriteElytra;
import com.aearost.aranarthcore.items.produce.FruitSapling;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import com.aearost.aranarthcore.objects.RecipeGuideEntry;
import com.aearost.aranarthcore.recipes.RecipeEssences;
import com.aearost.aranarthcore.recipes.pastry.RecipePastries;
import com.aearost.aranarthcore.recipes.produce.RecipeFruitSapling;
import com.aearost.aranarthcore.trees.CustomTrees;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.StonecuttingRecipe;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Builds and caches every custom recipe displayed in the recipes guide.
 */
public class RecipeGuideUtils {

    private static final List<String> ARANARTHIUM_VARIANT_KEYS = List.of(
            "ac_aquatic_aranarthium", "ac_ardent_aranarthium", "ac_dwarven_aranarthium", "ac_elven_aranarthium",
            "ac_fae_aranarthium", "ac_scorched_aranarthium", "ac_soulbound_aranarthium"
    );
    private static final String ECHO_ARANARTHIUM_KEY = "ac_echo_aranarthium";

    private static List<RecipeGuideEntry> entries;

    /**
     * Provides all custom recipes, building them on first access.
     */
    public static List<RecipeGuideEntry> getEntries() {
        if (Objects.isNull(entries)) {
            entries = buildEntries();
        }
        return entries;
    }

    /**
     * Provides all custom recipes matching the given filter, or all recipes if there is no filter.
     */
    public static List<RecipeGuideEntry> getEntries(String filter) {
        if (Objects.isNull(filter) || filter.isEmpty()) {
            return getEntries();
        }
        return getEntries().stream().filter(entry -> entry.matches(filter)).toList();
    }

    private static List<RecipeGuideEntry> buildEntries() {
        List<RecipeGuideEntry> crafting = new ArrayList<>();
        Map<Material, List<ItemStack>> sawmillOutputs = new TreeMap<>(Comparator.comparing(Material::name));
        String namespace = AranarthCore.getInstance().getName().toLowerCase(Locale.ROOT);

        Iterator<Recipe> iterator = Bukkit.recipeIterator();
        while (iterator.hasNext()) {
            Recipe recipe = iterator.next();
            if (!(recipe instanceof Keyed keyed) || !keyed.getKey().getNamespace().equals(namespace)) {
                continue;
            }
            String key = keyed.getKey().getKey().toLowerCase(Locale.ROOT);

            if (recipe instanceof StonecuttingRecipe stonecutting) {
                if (stonecutting.getInputChoice() instanceof RecipeChoice.MaterialChoice choice) {
                    for (Material input : choice.getChoices()) {
                        sawmillOutputs.computeIfAbsent(input, k -> new ArrayList<>()).add(stonecutting.getResult());
                    }
                }
            } else if (key.startsWith(RecipePastries.KEY_PREFIX)) {
                // A pastry recipe only takes the base of each ingredient, so its exact items are listed on their own below
                continue;
            } else if (recipe instanceof ShapedRecipe shaped) {
                // The swapped cluster orientation of an essence recipe is not shown separately
                if (key.startsWith(RecipeEssences.KEY_PREFIX) && key.endsWith(RecipeEssences.ALT_SUFFIX)) {
                    continue;
                }
                Map<Material, ItemStack> substitutions = getSubstitutions(key);
                ItemStack[] grid = new ItemStack[9];
                List<List<Material>> alternatives = emptyAlternatives();
                String[] shape = shaped.getShape();
                Map<Character, RecipeChoice> choiceMap = shaped.getChoiceMap();
                for (int row = 0; row < shape.length; row++) {
                    for (int col = 0; col < shape[row].length(); col++) {
                        RecipeChoice choice = choiceMap.get(shape[row].charAt(col));
                        int index = row * 3 + col;
                        grid[index] = fromChoice(choice, substitutions);
                        alternatives.set(index, getAlternatives(choice));
                    }
                }
                // Only the middle Echo Shard of Echo Aranarthium is an Aranarthium Ingot, the two beside it are vanilla shards
                if (key.equals(ECHO_ARANARTHIUM_KEY)) {
                    grid[4] = new AranarthiumIngot().getItem();
                }
                crafting.add(createEntry(RecipeStation.CRAFTING, grid, alternatives, List.of(shaped.getResult()), getCraftingNotes(key)));
            } else if (recipe instanceof ShapelessRecipe shapeless) {
                // A fruit sapling recipe only stands in for every fruit of that sapling, so each fruit is listed on its own below
                if (key.startsWith(RecipeFruitSapling.KEY_PREFIX.toLowerCase(Locale.ROOT))) {
                    continue;
                }
                Map<Material, ItemStack> substitutions = getSubstitutions(key);
                ItemStack[] grid = new ItemStack[9];
                List<List<Material>> alternatives = emptyAlternatives();
                List<RecipeChoice> choices = shapeless.getChoiceList();
                for (int i = 0; i < choices.size() && i < 9; i++) {
                    grid[i] = fromChoice(choices.get(i), substitutions);
                    alternatives.set(i, getAlternatives(choices.get(i)));
                }
                crafting.add(createEntry(RecipeStation.CRAFTING, grid, alternatives, List.of(shapeless.getResult()), getCraftingNotes(key)));
            }
        }

        addFruitSaplingEntries(crafting);
        addPastryEntries(crafting);
        crafting.sort(Comparator.comparing(entry -> getName(entry.getResults().getFirst())));

        List<RecipeGuideEntry> all = new ArrayList<>(crafting);
        addFletchingEntries(all);
        addAnvilEntries(all);
        for (Map.Entry<Material, List<ItemStack>> sawmill : sawmillOutputs.entrySet()) {
            ItemStack[] grid = new ItemStack[9];
            grid[4] = new ItemStack(sawmill.getKey());
            all.add(createEntry(RecipeStation.SAWMILL, grid, emptyAlternatives(), sawmill.getValue(),
                    List.of("gui.recipes.note_sawmill1", "gui.recipes.note_sawmill2")));
        }
        return Collections.unmodifiableList(all);
    }

    /**
     * Adds the arrowhead and arrow recipes crafted in a Fletching Table.
     * Ingredients are placed in the middle column of the grid.
     */
    private static void addFletchingEntries(List<RecipeGuideEntry> all) {
        List<String> notes = List.of("gui.recipes.note_fletching1", "gui.recipes.note_fletching2");

        // Basic arrowheads
        Object[][] basicArrowheads = {
                {Material.FLINT, new Arrowhead().getItem(), 1},
                {Material.IRON_INGOT, new ArrowheadIron().getItem(), 1},
                {Material.GOLD_INGOT, new ArrowheadGold().getItem(), 1},
                {Material.AMETHYST_SHARD, new ArrowheadAmethyst().getItem(), 1},
                {Material.OBSIDIAN, new ArrowheadObsidian().getItem(), 2},
                {Material.DIAMOND, new ArrowheadDiamond().getItem(), 1}
        };
        for (Object[] arrowhead : basicArrowheads) {
            ItemStack result = ((ItemStack) arrowhead[1]).clone();
            result.setAmount((int) arrowhead[2]);
            all.add(createEntry(RecipeStation.FLETCHING,
                    middleColumn(new ItemStack((Material) arrowhead[0]), null, null),
                    emptyAlternatives(), List.of(result), notes));
        }

        // Special arrowheads
        ItemStack arrowhead = new Arrowhead().getItem();
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(arrowhead, new ItemStack(Material.GUNPOWDER), new ItemStack(Material.FLINT)),
                emptyAlternatives(), List.of(new ArrowheadExplosive().getItem()), notes));
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(arrowhead, new ItemStack(Material.LIGHTNING_ROD), null),
                emptyAlternatives(), List.of(new ArrowheadLightning().getItem()), notes));
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(new ArrowheadGold().getItem(), new ItemStack(Material.GLOWSTONE), null),
                emptyAlternatives(), List.of(new ArrowheadSpectral().getItem()), notes));
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(arrowhead, new ItemStack(Material.HANGING_ROOTS), null),
                emptyAlternatives(), List.of(new ArrowheadRooting().getItem()), notes));
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(arrowhead, new ItemStack(Material.WIND_CHARGE), null),
                emptyAlternatives(), List.of(new ArrowheadGust().getItem()), notes));
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(new ArrowheadObsidian().getItem(), new ItemStack(Material.DRAGON_BREATH), null),
                emptyAlternatives(), List.of(new ArrowheadDragon().getItem()), notes));
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(new ArrowheadIron().getItem(), new ItemStack(Material.IRON_INGOT), new ItemStack(Material.STRING)),
                emptyAlternatives(), List.of(new ArrowheadGrapple().getItem()), notes));
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(new ArrowheadAmethyst().getItem(), new ItemStack(Material.ENDER_EYE), null),
                emptyAlternatives(), List.of(new ArrowheadHoming().getItem()), notes));
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(new ArrowheadObsidian().getItem(), new ItemStack(Material.CHARCOAL), null),
                emptyAlternatives(), List.of(new ArrowheadSmoke().getItem()), notes));
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(new ArrowheadAmethyst().getItem(), new ItemStack(Material.ENDER_PEARL), null),
                emptyAlternatives(), List.of(new ArrowheadShifting().getItem()), notes));
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(new ArrowheadIron().getItem(), new ItemStack(Material.STRING), null),
                emptyAlternatives(), List.of(new ArrowheadTether().getItem()), notes));
        all.add(createEntry(RecipeStation.FLETCHING,
                middleColumn(new ArrowheadIron().getItem(), new ItemStack(Material.PRISMARINE_SHARD), new ItemStack(Material.NAUTILUS_SHELL)),
                emptyAlternatives(), List.of(new ArrowheadTide().getItem()), notes));

        // Arrows - arrowhead + stick + feather, or arrowhead + vanilla arrow for special arrowheads
        Map<String, ItemStack> arrowheadsByType = new LinkedHashMap<>();
        arrowheadsByType.put("arrowhead", new Arrowhead().getItem());
        arrowheadsByType.put("iron", new ArrowheadIron().getItem());
        arrowheadsByType.put("gold", new ArrowheadGold().getItem());
        arrowheadsByType.put("amethyst", new ArrowheadAmethyst().getItem());
        arrowheadsByType.put("obsidian", new ArrowheadObsidian().getItem());
        arrowheadsByType.put("diamond", new ArrowheadDiamond().getItem());
        arrowheadsByType.put("explosive", new ArrowheadExplosive().getItem());
        arrowheadsByType.put("lightning", new ArrowheadLightning().getItem());
        arrowheadsByType.put("spectral", new ArrowheadSpectral().getItem());
        arrowheadsByType.put("rooting", new ArrowheadRooting().getItem());
        arrowheadsByType.put("gust", new ArrowheadGust().getItem());
        arrowheadsByType.put("dragon", new ArrowheadDragon().getItem());
        arrowheadsByType.put("grapple", new ArrowheadGrapple().getItem());
        arrowheadsByType.put("homing", new ArrowheadHoming().getItem());
        arrowheadsByType.put("smoke", new ArrowheadSmoke().getItem());
        arrowheadsByType.put("shifting", new ArrowheadShifting().getItem());
        arrowheadsByType.put("tether", new ArrowheadTether().getItem());
        arrowheadsByType.put("tide", new ArrowheadTide().getItem());

        for (Map.Entry<String, ItemStack> type : arrowheadsByType.entrySet()) {
            ItemStack arrow = AranarthUtils.getArrowFromType(type.getKey());
            if (Objects.isNull(arrow)) {
                continue;
            }
            all.add(createEntry(RecipeStation.FLETCHING,
                    middleColumn(type.getValue(), new ItemStack(Material.STICK), new ItemStack(Material.FEATHER)),
                    emptyAlternatives(), List.of(arrow), notes));

            if (!type.getKey().equals("arrowhead")) {
                ItemStack singleArrow = arrow.clone();
                singleArrow.setAmount(1);
                all.add(createEntry(RecipeStation.FLETCHING,
                        middleColumn(type.getValue(), new ItemStack(Material.ARROW), null),
                        emptyAlternatives(), List.of(singleArrow), notes));
            }
        }
    }

    /**
     * Adds the Netherite Elytra and enhanced Aranarthium armour recipes made in an Anvil.
     */
    private static void addAnvilEntries(List<RecipeGuideEntry> all) {
        List<String> notes = List.of("gui.recipes.note_anvil");
        ItemStack netheriteElytra = new NetheriteElytra().getItem();

        all.add(createEntry(RecipeStation.ANVIL,
                anvilGrid(new ItemStack(Material.ELYTRA), new ItemStack(Material.NETHERITE_INGOT)),
                emptyAlternatives(), List.of(netheriteElytra), notes));

        all.add(createEntry(RecipeStation.ANVIL,
                anvilGrid(new AranarthiumIngot().getItem(), new ItemStack(Material.MACE)),
                emptyAlternatives(), List.of(new EssenceBlank().getItem()),
                List.of("gui.recipes.note_anvil", "gui.recipes.note_essence_crush")));

        ItemStack[] bases = {
                new ItemStack(Material.NETHERITE_HELMET), new ItemStack(Material.NETHERITE_CHESTPLATE),
                new ItemStack(Material.NETHERITE_LEGGINGS), new ItemStack(Material.NETHERITE_BOOTS), netheriteElytra
        };
        Object[][] sets = {
                {new AranarthiumAquatic().getItem(), new ItemStack[]{new AquaticAranarthiumHelmet().getItem(), new AquaticAranarthiumChestplate().getItem(),
                        new AquaticAranarthiumLeggings().getItem(), new AquaticAranarthiumBoots().getItem(), new AquaticAranarthiumElytra().getItem()}},
                {new AranarthiumArdent().getItem(), new ItemStack[]{new ArdentAranarthiumHelmet().getItem(), new ArdentAranarthiumChestplate().getItem(),
                        new ArdentAranarthiumLeggings().getItem(), new ArdentAranarthiumBoots().getItem(), new ArdentAranarthiumElytra().getItem()}},
                {new AranarthiumDwarven().getItem(), new ItemStack[]{new DwarvenAranarthiumHelmet().getItem(), new DwarvenAranarthiumChestplate().getItem(),
                        new DwarvenAranarthiumLeggings().getItem(), new DwarvenAranarthiumBoots().getItem(), new DwarvenAranarthiumElytra().getItem()}},
                {new AranarthiumEcho().getItem(), new ItemStack[]{new EchoAranarthiumHelmet().getItem(), new EchoAranarthiumChestplate().getItem(),
                        new EchoAranarthiumLeggings().getItem(), new EchoAranarthiumBoots().getItem(), new EchoAranarthiumElytra().getItem()}},
                {new AranarthiumElven().getItem(), new ItemStack[]{new ElvenAranarthiumHelmet().getItem(), new ElvenAranarthiumChestplate().getItem(),
                        new ElvenAranarthiumLeggings().getItem(), new ElvenAranarthiumBoots().getItem(), new ElvenAranarthiumElytra().getItem()}},
                {new AranarthiumFae().getItem(), new ItemStack[]{new FaeAranarthiumHelmet().getItem(), new FaeAranarthiumChestplate().getItem(),
                        new FaeAranarthiumLeggings().getItem(), new FaeAranarthiumBoots().getItem(), new FaeAranarthiumElytra().getItem()}},
                {new AranarthiumScorched().getItem(), new ItemStack[]{new ScorchedAranarthiumHelmet().getItem(), new ScorchedAranarthiumChestplate().getItem(),
                        new ScorchedAranarthiumLeggings().getItem(), new ScorchedAranarthiumBoots().getItem(), new ScorchedAranarthiumElytra().getItem()}},
                {new AranarthiumSoulbound().getItem(), new ItemStack[]{new SoulboundAranarthiumHelmet().getItem(), new SoulboundAranarthiumChestplate().getItem(),
                        new SoulboundAranarthiumLeggings().getItem(), new SoulboundAranarthiumBoots().getItem(), new SoulboundAranarthiumElytra().getItem()}}
        };
        for (Object[] set : sets) {
            ItemStack ingot = (ItemStack) set[0];
            ItemStack[] pieces = (ItemStack[]) set[1];
            for (int i = 0; i < pieces.length; i++) {
                all.add(createEntry(RecipeStation.ANVIL, anvilGrid(bases[i], ingot),
                        emptyAlternatives(), List.of(pieces[i]), notes));
            }
        }
    }

    /**
     * Adds a recipe for each fruit sapling: its fruit, or a vanilla Apple for the Apple Tree, with the sapling of its tree.
     */
    private static void addFruitSaplingEntries(List<RecipeGuideEntry> crafting) {
        for (CustomTrees.Variant variant : FruitSapling.getVariants()) {
            String fruitId = FruitSapling.getFruitId(variant);
            ProduceType produce = ProduceType.fromId(fruitId);
            ItemStack fruit = Objects.isNull(produce) ? new ItemStack(Material.APPLE) : new Produce(produce).getItem();
            ItemStack[] grid = new ItemStack[9];
            grid[0] = fruit;
            grid[1] = new ItemStack(variant.getSapling());
            crafting.add(createEntry(RecipeStation.CRAFTING, grid, emptyAlternatives(),
                    List.of(new FruitSapling(variant).getItem()), List.of()));
        }
    }

    /**
     * Adds a recipe for each pastry with its exact ingredients, noting the month a seasonal pastry bakes in.
     */
    private static void addPastryEntries(List<RecipeGuideEntry> crafting) {
        for (RecipePastries.GuideRecipe recipe : RecipePastries.getGuideRecipes()) {
            List<String> notes = Objects.isNull(recipe.month())
                    ? List.of()
                    : List.of("gui.recipes.note_pastry_" + recipe.month().name().toLowerCase(Locale.ROOT));
            crafting.add(createEntry(RecipeStation.CRAFTING, recipe.grid(), recipe.alternatives(), List.of(recipe.result()), notes));
        }
    }

    /**
     * Provides the custom items that a recipe's registered vanilla ingredients actually represent,
     * as enforced by the crafting overrides.
     */
    private static Map<Material, ItemStack> getSubstitutions(String key) {
        Map<Material, ItemStack> substitutions = new HashMap<>();
        switch (key) {
            case "ac_god_apple" -> substitutions.put(Material.GOLD_NUGGET, new GodAppleFragment().getItem());
            case "ac_home_pad" -> substitutions.put(Material.DIAMOND, new ChorusDiamond().getItem());
            case "ac_sugarcane_from_sugarcane_block" -> substitutions.put(Material.BAMBOO_BLOCK, new SugarcaneBlock().getItem());
            case "ac_aranarthium_ingot" -> {
                substitutions.put(Material.PRISMARINE_CRYSTALS, new DiamondCluster().getItem());
                substitutions.put(Material.TURTLE_SCUTE, new EmeraldCluster().getItem());
                substitutions.put(Material.GOLD_NUGGET, new GoldCluster().getItem());
                substitutions.put(Material.IRON_NUGGET, new IronCluster().getItem());
                substitutions.put(Material.BLAZE_POWDER, new CopperCluster().getItem());
                substitutions.put(Material.FERMENTED_SPIDER_EYE, new RedstoneCluster().getItem());
                substitutions.put(Material.BLUE_DYE, new LapisCluster().getItem());
                substitutions.put(Material.PHANTOM_MEMBRANE, new QuartzCluster().getItem());
            }
            default -> {
                if (ARANARTHIUM_VARIANT_KEYS.contains(key)) {
                    substitutions.put(Material.ECHO_SHARD, new AranarthiumIngot().getItem());
                } else if (key.startsWith(RecipeEssences.KEY_PREFIX)) {
                    for (AranarthItem cluster : List.of(new CopperCluster(), new DiamondCluster(), new EmeraldCluster(), new GoldCluster(),
                            new IronCluster(), new LapisCluster(), new QuartzCluster(), new RedstoneCluster())) {
                        ItemStack clusterItem = cluster.getItem();
                        substitutions.put(clusterItem.getType(), clusterItem);
                    }
                    substitutions.put(Material.PRISMARINE_SHARD, new EssenceBlank().getItem());
                }
            }
        }
        return substitutions;
    }

    private static List<String> getCraftingNotes(String key) {
        if (key.equals("ac_home_pad")) {
            return List.of("gui.recipes.note_smp");
        }
        if (key.startsWith(RecipeEssences.KEY_PREFIX)) {
            return List.of("gui.recipes.note_essence_imbued", "gui.recipes.note_essence_guide");
        }
        return List.of();
    }

    private static ItemStack fromChoice(RecipeChoice choice, Map<Material, ItemStack> substitutions) {
        if (choice instanceof RecipeChoice.MaterialChoice materialChoice && !materialChoice.getChoices().isEmpty()) {
            Material material = materialChoice.getChoices().getFirst();
            ItemStack substitute = substitutions.get(material);
            return Objects.nonNull(substitute) ? substitute.clone() : new ItemStack(material);
        } else if (choice instanceof RecipeChoice.ExactChoice exactChoice && !exactChoice.getChoices().isEmpty()) {
            ItemStack item = exactChoice.getChoices().getFirst().clone();
            item.setAmount(1);
            return item;
        }
        return null;
    }

    private static List<Material> getAlternatives(RecipeChoice choice) {
        if (choice instanceof RecipeChoice.MaterialChoice materialChoice && materialChoice.getChoices().size() > 1) {
            return List.copyOf(materialChoice.getChoices());
        }
        return List.of();
    }

    private static List<List<Material>> emptyAlternatives() {
        List<List<Material>> alternatives = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            alternatives.add(List.of());
        }
        return alternatives;
    }

    private static ItemStack[] middleColumn(ItemStack top, ItemStack middle, ItemStack bottom) {
        ItemStack[] grid = new ItemStack[9];
        grid[1] = Objects.isNull(top) ? null : top.clone();
        grid[4] = middle;
        grid[7] = bottom;
        return grid;
    }

    private static ItemStack[] anvilGrid(ItemStack first, ItemStack second) {
        ItemStack[] grid = new ItemStack[9];
        grid[3] = first.clone();
        grid[5] = second.clone();
        return grid;
    }

    private static RecipeGuideEntry createEntry(RecipeStation station, ItemStack[] grid, List<List<Material>> alternatives,
            List<ItemStack> results, List<String> noteKeys) {
        StringBuilder searchText = new StringBuilder(station.name().toLowerCase());
        for (ItemStack result : results) {
            searchText.append(' ').append(getName(result).toLowerCase());
        }

        // Sawmill entries are listed by their input, as each input produces many results
        ItemStack icon;
        if (station == RecipeStation.SAWMILL) {
            icon = grid[4].clone();
            searchText.append(' ').append(getName(icon).toLowerCase());
        } else {
            icon = results.getFirst().clone();
        }
        return new RecipeGuideEntry(station, icon, grid, results, alternatives, noteKeys, searchText.toString());
    }

    /**
     * Provides the English name of the item, using the custom display name if there is one.
     */
    public static String getName(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (Objects.nonNull(meta) && meta.hasDisplayName()) {
            return ChatUtils.stripColorFormatting(meta.getDisplayName());
        }
        return ChatUtils.getFormattedItemName(item.getType().name());
    }
}
