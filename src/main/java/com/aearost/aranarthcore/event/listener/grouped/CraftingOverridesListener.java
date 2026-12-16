package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.crafting.CraftingOverridesAranarthium;
import com.aearost.aranarthcore.event.crafting.CraftingOverridesArrows;
import com.aearost.aranarthcore.event.crafting.CraftingOverridesChorusDiamond;
import com.aearost.aranarthcore.event.crafting.CraftingOverridesGodAppleFragment;
import com.aearost.aranarthcore.event.crafting.CraftingOverridesHomepad;
import com.aearost.aranarthcore.event.crafting.CraftingOverridesHoneyGlazedHam;
import com.aearost.aranarthcore.event.crafting.CraftingOverridesMap;
import com.aearost.aranarthcore.event.crafting.CraftingOverridesSugarcaneBlock;
import com.aearost.aranarthcore.items.InvisibleItemFrame;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import com.aearost.aranarthcore.recipes.RecipeDrinkware;
import com.aearost.aranarthcore.recipes.RecipePlate;
import com.aearost.aranarthcore.recipes.pastry.RecipePastries;
import com.aearost.aranarthcore.recipes.produce.RecipeFruitSapling;
import com.aearost.aranarthcore.recipes.produce.RecipeProduce;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.CustomItemUtils;
import com.aearost.aranarthcore.utils.CustomItemUtils.Station;
import com.aearost.aranarthcore.utils.DrinkwareUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PlateUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import io.papermc.paper.event.player.CartographyItemEvent;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Crafter;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.CartographyInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.MapMeta;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import static com.aearost.aranarthcore.objects.CustomKeys.ARANARTHIUM_INGOT;
import static com.aearost.aranarthcore.objects.CustomKeys.ARMOR_TYPE;
import static com.aearost.aranarthcore.objects.CustomKeys.ARROW;
import static com.aearost.aranarthcore.objects.CustomKeys.ARROW_HEAD;
import static com.aearost.aranarthcore.objects.CustomKeys.CHORUS_DIAMOND;
import static com.aearost.aranarthcore.objects.CustomKeys.CLUSTER;
import static com.aearost.aranarthcore.objects.CustomKeys.GOD_APPLE_FRAGMENT;
import static com.aearost.aranarthcore.objects.CustomKeys.HOMEPAD;
import static com.aearost.aranarthcore.objects.CustomKeys.HONEY_GLAZED_HAM;
import static com.aearost.aranarthcore.objects.CustomKeys.SUGARCANE_BLOCK;

public class CraftingOverridesListener implements Listener {

    private final AranarthCore plugin;

    public CraftingOverridesListener(AranarthCore plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles all overrides of default vanilla recipes to cater to custom recipes.
     *
     * @param e The event.
     */
    @EventHandler
    public void preCraftItem(PrepareItemCraftEvent e) {
        ItemStack[] matrix = e.getInventory().getMatrix();
        // An Unglazed Plate is dyed, or dyed and given a sherd's motif, by its own recipes, whose result depends on the grid
        if (RecipePlate.isCustomizeRecipe(e.getRecipe())) {
            e.getInventory().setResult(PlateUtils.getCraftResult(matrix));
            return;
        }
        // A cup is filled with a potion or brew by its own recipe, whose result depends on the grid
        if (RecipeDrinkware.isFillRecipe(e.getRecipe())) {
            e.getInventory().setResult(DrinkwareUtils.getFillResult(matrix));
            return;
        }
        // A Coconut is split into two Coconut Shell Cups, before a single piece of produce matches its base's recipes
        if (RecipeDrinkware.isCoconutRecipe(e.getRecipe())) {
            return;
        }
        // Pastries are worked out from the exact items, as produce, Pastry Dough and Pie Crust share their base with vanilla items
        if (isPastryCraft(e.getRecipe(), matrix)) {
            e.getInventory().setResult(RecipePastries.getResult(matrix));
            return;
        }
        // Any matched recipe consumes both items, such as two Wrenches placed diagonally matching Shears
        if (Objects.nonNull(e.getRecipe())) {
            ItemStack repairResult = getCustomRepairResult(matrix);
            if (Objects.nonNull(repairResult)) {
                e.getInventory().setResult(repairResult);
                return;
            }
        }
        // A single piece of produce also matches vanilla recipes of its base, such as a Tomato matching Beetroot into Red Dye
        if (isProduceRecipe(e.getRecipe()) || (Objects.nonNull(e.getRecipe()) && RecipeProduce.isSingleProduce(matrix))) {
            e.getInventory().setResult(RecipeProduce.getResult(matrix));
            return;
        }
        if (isFruitSaplingRecipe(e.getRecipe())) {
            e.getInventory().setResult(RecipeFruitSapling.getResult(matrix));
            return;
        }
        if (Objects.nonNull(e.getRecipe()) && isAllowedProduceRecipe(e.getRecipe().getResult(), matrix)) {
            return;
        }
        if (CustomItemUtils.containsDisallowed(matrix, Station.CRAFTING)) {
            // Silently hidden, as the matrix is often only partially filled (i.e a single Wrench matching Iron Nuggets)
            e.getInventory().setResult(null);
            return;
        }
        if (e.getInventory().contains(Material.BAMBOO_BLOCK)) {
            new CraftingOverridesSugarcaneBlock().preCraft(e);
        }
        if (CraftingOverridesMap.isMapCopyRecipe(e.getInventory().getMatrix(), e.getInventory().getResult())) {
            new CraftingOverridesMap().preCraft(e);
        }
    }

    /**
     * Determines if the craft is a pastry, either through a pastry recipe or a vanilla recipe the same items happen to
     * match.
     *
     * @param recipe The matched recipe, or null.
     * @param matrix The crafting grid.
     * @return True if the grid is a pastry craft.
     */
    private static boolean isPastryCraft(Recipe recipe, ItemStack[] matrix) {
        if (Objects.isNull(recipe)) {
            return false;
        }
        return RecipePastries.isPastryRecipe(recipe) || RecipePastries.isPastryGrid(matrix);
    }

    private static boolean isProduceRecipe(Recipe recipe) {
        return recipe instanceof Keyed keyed && keyed.getKey().getKey().equalsIgnoreCase(RecipeProduce.KEY);
    }

    private static boolean isFruitSaplingRecipe(Recipe recipe) {
        return recipe instanceof Keyed keyed
                && keyed.getKey().getKey().toUpperCase().startsWith(RecipeFruitSapling.KEY_PREFIX);
    }

    /**
     * Determines if  the vanilla recipe is one that produce may be used in.
     *
     * @param result The result of the matched vanilla recipe.
     * @param matrix The crafting grid.
     * @return Confirmation of whether the produce in the grid may be used in the recipe.
     */
    private static boolean isAllowedProduceRecipe(ItemStack result, ItemStack[] matrix) {
        ProduceType allowed = switch (Objects.isNull(result) ? Material.AIR : result.getType()) {
            case GOLDEN_APPLE -> ProduceType.GREEN_APPLE;
            case GLISTERING_MELON_SLICE -> ProduceType.CANTALOUPE_SLICE;
            default -> null;
        };
        if (Objects.isNull(allowed)) {
            return false;
        }
        boolean hasProduce = false;
        for (ItemStack item : matrix) {
            if (Objects.isNull(item) || !CustomItemUtils.isCustomItem(item)) {
                continue;
            }
            if (Produce.getType(item) != allowed) {
                return false;
            }
            hasProduce = true;
        }
        return hasProduce;
    }

    /**
     * Handles cancelling improper crafting recipes.
     *
     * @param e The event.
     */
    @EventHandler
    public void onCraftItem(CraftItemEvent e) {
        HumanEntity player = e.getWhoClicked();
        ItemStack result = e.getRecipe().getResult();
        if (RecipePlate.isCustomizeRecipe(e.getRecipe())) {
            if (Objects.isNull(PlateUtils.getCraftResult(e.getInventory().getMatrix()))) {
                e.setCancelled(true);
            }
            return;
        }
        if (RecipeDrinkware.isFillRecipe(e.getRecipe())) {
            if (Objects.isNull(DrinkwareUtils.getFillResult(e.getInventory().getMatrix()))) {
                e.setCancelled(true);
            }
            return;
        }
        if (RecipeDrinkware.isCoconutRecipe(e.getRecipe())) {
            return;
        }
        if (isPastryCraft(e.getRecipe(), e.getInventory().getMatrix())) {
            if (Objects.isNull(RecipePastries.getResult(e.getInventory().getMatrix()))) {
                e.setCancelled(true);
            }
            return;
        }
        // Repairing two of the same custom item is handled in preCraftItem
        if (Objects.nonNull(getCustomRepairResult(e.getInventory().getMatrix()))) {
            return;
        }
        if (isProduceRecipe(e.getRecipe()) || RecipeProduce.isSingleProduce(e.getInventory().getMatrix())) {
            if (Objects.isNull(RecipeProduce.getResult(e.getInventory().getMatrix()))) {
                e.setCancelled(true);
            }
            return;
        }
        if (isFruitSaplingRecipe(e.getRecipe())) {
            if (Objects.isNull(RecipeFruitSapling.getResult(e.getInventory().getMatrix()))) {
                e.setCancelled(true);
            }
            return;
        }
        if (isAllowedProduceRecipe(result, e.getInventory().getMatrix())) {
            return;
        }
        if (CustomItemUtils.containsDisallowed(e.getInventory().getMatrix(), Station.CRAFTING)) {
            e.setCancelled(true);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.cannot_use_ingredient")));
            return;
        }
        if (CraftingOverridesMap.isMapCopyRecipe(e.getInventory().getMatrix(), result)) {
            CraftingOverridesMap mapHandler = new CraftingOverridesMap();
            mapHandler.onCraft(e, player);
            if (!e.isCancelled()) {
                // Restore the source map on the next tick (Bukkit consumes it as part of the recipe)
                ItemStack[] matrix = e.getInventory().getMatrix();
                for (int i = 0; i < matrix.length; i++) {
                    if (Objects.nonNull(matrix[i]) && matrix[i].getType() == Material.FILLED_MAP) {
                        ItemStack sourceMap = matrix[i].clone();
                        mapHandler.tagAsOriginal(sourceMap);
                        int inventorySlot = i + 1; // CraftingInventory: slot 0 = result, 1-9 = grid
                        Bukkit.getScheduler().runTask(plugin, () -> e.getInventory().setItem(inventorySlot, sourceMap));
                        break;
                    }
                }
            }
            return;
        }
        for (ItemStack ingredient : e.getInventory().getMatrix()) {
            if (Objects.isNull(ingredient)) {
                continue;
            }

            if (hasKey(ARANARTHIUM_INGOT, e, ingredient) || hasKey(CLUSTER, e, ingredient) || hasKey(ARMOR_TYPE, e, ingredient)) {
                new CraftingOverridesAranarthium().onCraft(e, ingredient, player);
            }

            if (hasKey(CHORUS_DIAMOND, e, ingredient) || hasKey(HOMEPAD, e, ingredient)) {
                new CraftingOverridesChorusDiamond().onCraft(e, ingredient, player);
            }
            if (hasKey(HOMEPAD, e, ingredient)) {
                new CraftingOverridesHomepad().onCraft(e, ingredient, player);
            }

            if (hasKey(GOD_APPLE_FRAGMENT, e, ingredient) || result.getType() == Material.ENCHANTED_GOLDEN_APPLE) {
                new CraftingOverridesGodAppleFragment().onCraft(e, ingredient, player);
            }

            if (hasKey(HONEY_GLAZED_HAM, e, ingredient)) {
                new CraftingOverridesHoneyGlazedHam().onCraft(e, ingredient, player);
            }

            if (hasKey(SUGARCANE_BLOCK, e, ingredient)) {
                new CraftingOverridesSugarcaneBlock().onCraft(e, ingredient, player);
            }

            if (hasKey(ARROW, e, ingredient) || hasKey(ARROW_HEAD, e, ingredient) || result.getType() == Material.ARROW) {
                new CraftingOverridesArrows().onCraft(e, ingredient, player);
            }

            if (result.isSimilar(new InvisibleItemFrame().getItem())) {
                if (!player.hasPermission("aranarth.invisible_item_frame")) {
                    e.setCancelled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.no_permission")));
                    break;
                }
            }
        }
    }

    /**
     * Gives back the Glass Bottle of a potion or brew poured into a cup in a crafting grid, once the craft went through.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFillCup(CraftItemEvent e) {
        if (RecipeDrinkware.isFillRecipe(e.getRecipe())) {
            DrinkwareUtils.giveBackBottle(e.getWhoClicked());
        }
    }

    /**
     * Enforces all crafting overrides when an item is crafted by a Crafter block.
     *
     * @param e The event.
     */
    @EventHandler
    public void onCrafterCraft(CrafterCraftEvent e) {
        ItemStack result = e.getResult();
        Crafter crafter = (Crafter) e.getBlock().getState();
        if (CraftingOverridesMap.isMapCopyRecipe(crafter.getInventory().getContents(), result)) {
            e.setCancelled(true);
            return;
        }
        // Pastries are only baked by hand
        if (isProduceRecipe(e.getRecipe()) || isFruitSaplingRecipe(e.getRecipe()) || RecipePastries.isPastryRecipe(e.getRecipe())) {
            e.setCancelled(true);
            return;
        }
        for (ItemStack ingredient : crafter.getInventory().getContents()) {
            if (Objects.isNull(ingredient)) {
                continue;
            }

            // Prevent vanilla recipes from matching custom items (custom items should not be craftable in a crafter)
            if (ingredient.hasItemMeta() && !ingredient.getItemMeta().getPersistentDataContainer().isEmpty()) {
                e.setCancelled(true);
                return;
            }

            if (hasKey(ARANARTHIUM_INGOT, result, ingredient) || hasKey(CLUSTER, result, ingredient) || hasKey(ARMOR_TYPE, result, ingredient)) {
                new CraftingOverridesAranarthium().onCrafterCraft(e, ingredient);
            }

            if (hasKey(CHORUS_DIAMOND, result, ingredient) || hasKey(HOMEPAD, result, ingredient)) {
                new CraftingOverridesChorusDiamond().onCrafterCraft(e, ingredient);
            }
            if (hasKey(HOMEPAD, result, ingredient)) {
                new CraftingOverridesHomepad().onCrafterCraft(e, ingredient);
            }

            if (hasKey(GOD_APPLE_FRAGMENT, result, ingredient) || result.getType() == Material.ENCHANTED_GOLDEN_APPLE) {
                new CraftingOverridesGodAppleFragment().onCrafterCraft(e, ingredient);
            }

            if (hasKey(HONEY_GLAZED_HAM, result, ingredient)) {
                new CraftingOverridesHoneyGlazedHam().onCrafterCraft(e, ingredient);
            }

            if (hasKey(SUGARCANE_BLOCK, result, ingredient)) {
                new CraftingOverridesSugarcaneBlock().onCrafterCraft(e, ingredient);
            }

            if (hasKey(ARROW, result, ingredient) || hasKey(ARROW_HEAD, result, ingredient) || result.getType() == Material.ARROW) {
                new CraftingOverridesArrows().onCrafterCraft(e, ingredient);
            }

            if (result.isSimilar(new InvisibleItemFrame().getItem())) {
                e.setCancelled(true);
                break;
            }
        }
    }

    /**
     * Tags a map as Original when a player right-clicks to activate a blank map.
     *
     * @param e The event.
     */
    @EventHandler
    public void onMapActivate(PlayerInteractEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.isBlockedInteraction(e)) {
            return;
        }

        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (Objects.isNull(e.getItem()) || e.getItem().getType() != Material.MAP) {
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = e.getPlayer();
        // Snapshot existing filled map IDs so we can identify the newly created one after activation
        Set<Integer> existingMapIds = new HashSet<>();
        for (ItemStack item : player.getInventory().getContents()) {
            if (Objects.nonNull(item) && item.getType() == Material.FILLED_MAP) {
                existingMapIds.add(((MapMeta) item.getItemMeta()).getMapId());
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            CraftingOverridesMap mapHandler = new CraftingOverridesMap();
            for (int i = 0; i < player.getInventory().getSize(); i++) {
                ItemStack item = player.getInventory().getItem(i);
                if (Objects.isNull(item) || item.getType() != Material.FILLED_MAP) {
                    continue;
                }
                if (!existingMapIds.contains(((MapMeta) item.getItemMeta()).getMapId())) {
                    mapHandler.tagAsOriginal(item);
                    player.getInventory().setItem(i, item);
                }
            }
        }, 1L);
    }

    /**
     * Handles the cartography table result preview for map copying.
     *
     * @param e The event.
     */
    @EventHandler
    public void onPrepareCartographyResult(PrepareResultEvent e) {
        if (e.getInventory() instanceof CartographyInventory inv && CraftingOverridesMap.isCartographyMapCopyRecipe(inv)) {
            new CraftingOverridesMap().preCartographyCraft(e);
        }
    }

    /**
     * Handles a player taking the result from a cartography table for map copying.
     *
     * @param e The event.
     */
    @EventHandler
    public void onCartographyResultClick(CartographyItemEvent e) {
        CartographyInventory inv = e.getInventory();
        if (!CraftingOverridesMap.isCartographyMapCopyRecipe(inv)) {
            return;
        }
        CraftingOverridesMap mapHandler = new CraftingOverridesMap();
        mapHandler.onCartographyCraft(e);
        if (!e.isCancelled()) {
            // Bukkit consumes slot 0 as part of the recipe - restore it on the next tick
            ItemStack originalMap = inv.getItem(0).clone();
            mapHandler.tagAsOriginal(originalMap);
            Bukkit.getScheduler().runTask(plugin, () -> inv.setItem(0, originalMap));
        }
    }

    /**
     * Provides the result of repairing two of the same custom item together.
     *
     * @param matrix The crafting matrix.
     * @return The repaired item, or null if the matrix is not two of the same durable custom item.
     */
    private ItemStack getCustomRepairResult(ItemStack[] matrix) {
        ItemStack first = null;
        ItemStack second = null;
        for (ItemStack ingredient : matrix) {
            if (Objects.isNull(ingredient) || ingredient.getType() == Material.AIR) {
                continue;
            }
            if (Objects.isNull(first)) {
                first = ingredient;
            } else if (Objects.isNull(second)) {
                second = ingredient;
            } else {
                return null;
            }
        }
        if (Objects.isNull(second)) {
            return null;
        }
        return CustomItemUtils.createRepairResult(first, second);
    }

    /**
     * Determines if the provided NamespacedKey is applied to the input ingredient or result of the recipe.
     *
     * @param key The NamespacedKey to search for.
     * @param e The crafting event which contains the result.
     * @param ingredient The ingredient to be searched for.
     * @return Confirmation whether the input ingredient of the result of the recipe contains the NamespacedKey.
     */
    private boolean hasKey(NamespacedKey key, CraftItemEvent e, ItemStack ingredient) {
        ItemMeta resultMeta;
        ItemMeta ingredientMeta;
        if (e.getRecipe().getResult().hasItemMeta()) {
            resultMeta = e.getRecipe().getResult().getItemMeta();
            if (resultMeta.getPersistentDataContainer().has(key)) {
                return true;
            }
        }

        if (ingredient.hasItemMeta()) {
            ingredientMeta = ingredient.getItemMeta();
            if (ingredientMeta.getPersistentDataContainer().has(key)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Determines if the provided NamespacedKey is applied to the input ingredient or result item.
     *
     * @param key The NamespacedKey to search for.
     * @param result The result ItemStack.
     * @param ingredient The ingredient to be searched for.
     * @return Confirmation whether the ingredient or result contains the NamespacedKey.
     */
    private boolean hasKey(NamespacedKey key, ItemStack result, ItemStack ingredient) {
        if (result.hasItemMeta()) {
            if (result.getItemMeta().getPersistentDataContainer().has(key)) {
                return true;
            }
        }
        if (ingredient.hasItemMeta()) {
            if (ingredient.getItemMeta().getPersistentDataContainer().has(key)) {
                return true;
            }
        }
        return false;
    }
}
