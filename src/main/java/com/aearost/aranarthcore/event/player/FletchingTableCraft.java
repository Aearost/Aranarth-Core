package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.QuestTrigger;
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
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.QuestUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.ARROW;
import static com.aearost.aranarthcore.objects.CustomKeys.ARROW_HEAD;

/**
 * Handles all crafting of items within a Fletching Table.
 */
public class FletchingTableCraft {

    public void execute(InventoryClickEvent e) {
        if (!ChatUtils.stripColorFormatting(e.getView().getTitle()).equals("Fletching Table")) {
            return;
        }

        int slot = e.getSlot();

        // Prevent shift clicking all of the player's inventory
        if (e.isShiftClick() && e.getClickedInventory().getType() != InventoryType.WORKBENCH) {
            e.setCancelled(true);
            return;
        }

        if (e.getClickedInventory().getType() == InventoryType.WORKBENCH) {
            // Block invalid UI slots
            if (slot == 1 || slot == 3 || slot == 4 || slot == 6 || slot == 7 || slot == 9) {
                e.setCancelled(true);
                return;
            }

            if (slot == 0 && e.isShiftClick() && Objects.nonNull(e.getCurrentItem()) && e.getCurrentItem().getType() != Material.AIR) {
                e.setCancelled(true);

                ItemStack[] contents = e.getInventory().getContents();
                ItemStack result = e.getCurrentItem().clone();
                Player player = (Player) e.getWhoClicked();

                int craftsPossible = 0;

                // Arrow recipe
                if (isCraftingArrow(contents)) {
                    int headCount = contents[1].getAmount();
                    int stickCount = contents[4].getAmount();
                    int featherCount = contents[7].getAmount();
                    craftsPossible = Math.min(headCount, Math.min(stickCount, featherCount));
                } else {
                    // Arrowhead recipe
                    ItemStack a = safe(contents, 2);
                    ItemStack b = safe(contents, 5);
                    ItemStack c = safe(contents, 8);

                    // Have to manually check in case there are empty slots
                    if (Objects.nonNull(a)) {
                        craftsPossible = a.getAmount();
                    }
                    if (Objects.nonNull(b)) {
                        if (craftsPossible == 0) {
                            craftsPossible = b.getAmount();
                        } else {
                            if (b.getAmount() < craftsPossible) {
                                craftsPossible = b.getAmount();
                            }
                        }
                    }
                    if (Objects.nonNull(c)) {
                        if (craftsPossible == 0) {
                            craftsPossible = c.getAmount();
                        } else {
                            if (c.getAmount() < craftsPossible) {
                                craftsPossible = c.getAmount();
                            }
                        }
                    }
                }

                if (craftsPossible > 0) {
                    // Multiply result amount by craftsPossible
                    result.setAmount(result.getAmount() * craftsPossible);

                    // Only craft if the player's inventory can fit the result
                    HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(result.clone());
                    if (!overflow.isEmpty()) {
                        return;
                    }

                    // Consume ingredients
                    for (int i = 0; i < craftsPossible; i++) {
                        consumeIngredients(e.getInventory());
                    }
                    countFletched(player, result, result.getAmount());

                    addEmptyBottle(result, player);

                    // Refresh result next tick
                    Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> updateResult(e.getInventory()));
                }
                return;
            }

            // Special handling for result slot (slot 0)
            if (slot == 0 && Objects.nonNull(e.getCurrentItem()) && e.getCurrentItem().getType() != Material.AIR) {
                ItemStack result = e.getCurrentItem();
                ItemStack cursor = e.getCursor();

                // Always cancel vanilla so it doesn't try to place the cursor into slot 0
                e.setCancelled(true);

                if (Objects.isNull(cursor) || cursor.getType() == Material.AIR) {
                    // Empty cursor - pick up full result stack (or you can limit to 1 if desired)
                    e.getWhoClicked().setItemOnCursor(result.clone());
                    consumeIngredients(e.getInventory()); // consume for one craft
                    countFletched(e.getWhoClicked(), result, result.getAmount());
                    addEmptyBottle(result, e.getWhoClicked());
                } else if (cursor.isSimilar(result) && cursor.getAmount() < cursor.getMaxStackSize()) {
                    // Stack onto cursor
                    int spaceLeft = cursor.getMaxStackSize() - cursor.getAmount();
                    int toAdd = Math.min(spaceLeft, result.getAmount());
                    if (toAdd > 0) {
                        cursor.setAmount(cursor.getAmount() + toAdd);
                        e.getWhoClicked().setItemOnCursor(cursor);
                        consumeIngredients(e.getInventory()); // consume for one craft
                        addEmptyBottle(result, e.getWhoClicked());
                        countFletched(e.getWhoClicked(), result, toAdd);
                    }
                }

                // Next tick: recompute result based on new ingredients
                Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> updateResult(e.getInventory()));
                return;
            }

            // All other clicks: let vanilla finish, then recompute next tick
            if (e.getAction().name().startsWith("PICKUP")
                    || e.getAction().name().startsWith("PLACE")
                    || e.getAction() == InventoryAction.SWAP_WITH_CURSOR) {
                if (e.getSlot() == 0 && Objects.nonNull(e.getCursor()) && Objects.isNull(e.getCurrentItem())) {
                    e.setCancelled(true);
                    return;
                }

                addEmptyBottle(e.getCurrentItem(), e.getWhoClicked());

                Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> updateResult(e.getInventory()));
            } else {
                e.setCancelled(true);
            }
        }

        // Double clicking the item in inventory to take it from the result slot
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            e.setCancelled(true);
        }
    }

    /**
     * Counts custom arrows made in the Fletching Table towards the Fletch Custom Arrows quest.
     *
     * @param crafter The player.
     * @param result The item that was made.
     * @param amount How many were made.
     */
    private void countFletched(HumanEntity crafter, ItemStack result, int amount) {
        if (crafter instanceof Player player && result.hasItemMeta()
                && result.getItemMeta().getPersistentDataContainer().has(ARROW, PersistentDataType.STRING)) {
            QuestUtils.progress(player, QuestTrigger.FLETCH, result.getType().name(), amount);
        }
    }

    /**
     * Decreases the ingredients once crafting in the Fletching Table.
     *
     * @param inventory The inventory of the Fletching Table
     */
    private void consumeIngredients(Inventory inventory) {
        decrement(inventory, 2, 1);
        decrement(inventory, 5, 1);
        decrement(inventory, 8, 1);
    }

    /**
     * Decrements the ingredient and updates the ingredient based on what remains.
     *
     * @param inventory The inventory of the Fletching Table.
     * @param slot The slot of the ingredient.
     * @param amount The amount being decremented.
     */
    private void decrement(Inventory inventory, int slot, int amount) {
        ItemStack item = inventory.getItem(slot);
        if (Objects.isNull(item) || item.getType() == Material.AIR) {
            return;
        }

        int newAmount = item.getAmount() - amount;
        if (newAmount > 0) {
            item.setAmount(newAmount);
            inventory.setItem(slot, item);
        } else {
            inventory.setItem(slot, null);
        }
    }

    /**
     * Updates the result of the recipe in the Fletching Table.
     *
     * @param inventory The inventory of the Fletching Table.
     */
    private void updateResult(Inventory inventory) {
        ItemStack[] contents = inventory.getContents().clone();

        ItemStack result = computeArrowResult(contents);
        if (Objects.isNull(result)) {
            result = computeArrowFromShortRecipe(contents);
        }
        if (Objects.isNull(result)) {
            result = computeArrowheadResult(contents);
        }

        inventory.setItem(0, result); // Can be null, emptying the slot.
    }

    /**
     * Determines the result of the arrow based on the inventory.
     *
     * @param inventory The inventory of the Fletching Table.
     * @return The result of the recipe if the input recipe was valid.
     */
    private ItemStack computeArrowResult(ItemStack[] inventory) {
        ItemStack arrowhead = safe(inventory, 2);
        ItemStack stick = safe(inventory, 5);
        ItemStack feather = safe(inventory, 8);

        if (Objects.isNull(arrowhead) || Objects.isNull(stick) || Objects.isNull(feather)) {
            return null;
        }
        if (stick.getType() != Material.STICK || feather.getType() != Material.FEATHER) {
            return null;
        }
        if (!arrowhead.hasItemMeta()) {
            return null;
        }
        if (!arrowhead.getItemMeta().getPersistentDataContainer().has(ARROW_HEAD, PersistentDataType.STRING)) {
            return null;
        }

        String special = arrowhead.getItemMeta().getPersistentDataContainer().get(ARROW_HEAD, PersistentDataType.STRING);
        if (Objects.isNull(special)) {
            return null;
        }

        return AranarthUtils.getArrowFromType(special);
    }

    /**
     * Determines the result of the alternative short recipe: custom arrowhead + vanilla arrow = special arrow.
     * Valid configurations (arrowhead must be above the arrow, no gaps):
     * - Slot 2 (arrowhead) + Slot 5 (vanilla arrow), Slot 8 empty
     * - Slot 2 empty, Slot 5 (arrowhead) + Slot 8 (vanilla arrow)
     * The default "arrowhead" type is excluded.
     *
     * @param inventory The inventory of the Fletching Table.
     * @return The special arrow result, or null if the input does not match the recipe.
     */
    private ItemStack computeArrowFromShortRecipe(ItemStack[] inventory) {
        ItemStack slot2 = safe(inventory, 2);
        ItemStack slot5 = safe(inventory, 5);
        ItemStack slot8 = safe(inventory, 8);

        ItemStack head;
        ItemStack arrow;

        if (Objects.nonNull(slot2) && Objects.nonNull(slot5) && Objects.isNull(slot8)) {
            head = slot2;
            arrow = slot5;
        } else if (Objects.isNull(slot2) && Objects.nonNull(slot5) && Objects.nonNull(slot8)) {
            head = slot5;
            arrow = slot8;
        } else {
            return null;
        }

        // Head must be a custom arrowhead, excluding the default "arrowhead" type
        if (!head.hasItemMeta()) {
            return null;
        }
        PersistentDataContainer headPdc = head.getItemMeta().getPersistentDataContainer();
        if (!headPdc.has(ARROW_HEAD, PersistentDataType.STRING)) {
            return null;
        }
        String headType = headPdc.get(ARROW_HEAD, PersistentDataType.STRING);
        if (Objects.isNull(headType) || headType.equals("arrowhead")) {
            return null;
        }

        // Arrow must be a vanilla arrow (no custom ARROW PDC)
        if (arrow.getType() != Material.ARROW) {
            return null;
        }
        if (arrow.hasItemMeta() && arrow.getItemMeta().getPersistentDataContainer().has(ARROW, PersistentDataType.STRING)) {
            return null;
        }

        ItemStack result = AranarthUtils.getArrowFromType(headType);
        if (Objects.nonNull(result)) {
            result.setAmount(1);
        }
        return result;
    }

    /**
     * Determines the result of the arrowhead based on the inventory.
     *
     * @param inventory The inventory of the Fletching Table.
     * @return The result of the recipe if the input recipe was valid.
     */
    private ItemStack computeArrowheadResult(ItemStack[] inventory) {
        // Only 2,5,8 are valid ingredient slots and exactly one of them must be filled
        ItemStack a = safe(inventory, 2);
        ItemStack b = safe(inventory, 5);
        ItemStack c = safe(inventory, 8);

        int filled = countNonEmpty(a, b, c);

        // Basic arrowheads
        if (filled == 1) {
            ItemStack single = firstNonEmpty(a, b, c);
            if (Objects.isNull(single)) {
                return null;
            }

            if (single.hasItemMeta()) {
                if (single.getItemMeta().getPersistentDataContainer().has(ARROW_HEAD)) {
                    return null;
                }
            }

            Material type = single.getType();
            if (type == Material.FLINT) {
                return new Arrowhead().getItem();
            }
            if (type == Material.IRON_INGOT) {
                return new ArrowheadIron().getItem();
            }
            if (type == Material.GOLD_INGOT) {
                return new ArrowheadGold().getItem();
            }
            if (type == Material.AMETHYST_SHARD) {
                return new ArrowheadAmethyst().getItem();
            }
            if (type == Material.OBSIDIAN) {
                ItemStack is = new ArrowheadObsidian().getItem();
                is.setAmount(2);
                return is;
            }
            if (type == Material.DIAMOND) {
                return new ArrowheadDiamond().getItem();
            }
        } else {
            ItemStack[] ingredients = new ItemStack[]{a, b, c};

            // Explosive Arrowheads
            ItemStack[] explosiveRecipe = new ItemStack[]{new Arrowhead().getItem(),
                    new ItemStack(Material.GUNPOWDER),
                    new ItemStack(Material.FLINT)};
            if (matchesIngredients(ingredients, explosiveRecipe)) {
                return new ArrowheadExplosive().getItem();
            }

            // Lightning Arrowheads
            ItemStack[] lightningRecipe = new ItemStack[]{new Arrowhead().getItem(),
                    new ItemStack(Material.LIGHTNING_ROD),
                    null};
            if (matchesIngredients(ingredients, lightningRecipe)) {
                return new ArrowheadLightning().getItem();
            }

            // Spectral Arrowheads
            ItemStack[] spectralRecipe = new ItemStack[]{new ArrowheadGold().getItem(),
                    new ItemStack(Material.GLOWSTONE),
                    null};
            if (matchesIngredients(ingredients, spectralRecipe)) {
                return new ArrowheadSpectral().getItem();
            }

            // Rooting Arrowheads
            ItemStack[] rootingArrow = new ItemStack[]{new Arrowhead().getItem(),
                    new ItemStack(Material.HANGING_ROOTS),
                    null};
            if (matchesIngredients(ingredients, rootingArrow)) {
                return new ArrowheadRooting().getItem();
            }

            // Gust Arrowheads
            ItemStack[] gustRecipe = new ItemStack[]{new Arrowhead().getItem(),
                    new ItemStack(Material.WIND_CHARGE),
                    null};
            if (matchesIngredients(ingredients, gustRecipe)) {
                return new ArrowheadGust().getItem();
            }

            // Dragon Arrowheads
            ItemStack[] dragonRecipe = new ItemStack[]{new ArrowheadObsidian().getItem(),
                    new ItemStack(Material.DRAGON_BREATH),
                    null};
            if (matchesIngredients(ingredients, dragonRecipe)) {
                return new ArrowheadDragon().getItem();
            }

            // Grapple Arrowheads
            ItemStack[] grappleRecipe = new ItemStack[]{new ArrowheadIron().getItem(),
                    new ItemStack(Material.IRON_INGOT),
                    new ItemStack(Material.STRING)};
            if (matchesIngredients(ingredients, grappleRecipe)) {
                return new ArrowheadGrapple().getItem();
            }

            // Homing Arrowheads
            ItemStack[] homingRecipe = new ItemStack[]{new ArrowheadAmethyst().getItem(),
                    new ItemStack(Material.ENDER_EYE),
                    null};
            if (matchesIngredients(ingredients, homingRecipe)) {
                return new ArrowheadHoming().getItem();
            }

            // Smoke Arrowheads
            ItemStack[] smokeRecipe = new ItemStack[]{new ArrowheadObsidian().getItem(),
                    new ItemStack(Material.CHARCOAL),
                    null};
            if (matchesIngredients(ingredients, smokeRecipe)) {
                return new ArrowheadSmoke().getItem();
            }

            // Shifting Arrowheads
            ItemStack[] shiftingRecipe = new ItemStack[]{new ArrowheadAmethyst().getItem(),
                    new ItemStack(Material.ENDER_PEARL),
                    null};
            if (matchesIngredients(ingredients, shiftingRecipe)) {
                return new ArrowheadShifting().getItem();
            }

            // Tether Arrowheads
            ItemStack[] tetherRecipe = new ItemStack[]{new ArrowheadIron().getItem(),
                    new ItemStack(Material.STRING),
                    null};
            if (matchesIngredients(ingredients, tetherRecipe)) {
                return new ArrowheadTether().getItem();
            }

            // Tide Arrowheads
            ItemStack[] tideRecipe = new ItemStack[]{new ArrowheadIron().getItem(),
                    new ItemStack(Material.PRISMARINE_SHARD),
                    new ItemStack(Material.NAUTILUS_SHELL)};
            if (matchesIngredients(ingredients, tideRecipe)) {
                return new ArrowheadTide().getItem();
            }
        }

        return null;
    }

    /**
     * Determines if the input ingredients match the recipe's ingredients in a shapeless pattern.
     *
     * @param ingredients The ingredients currently in the Fletching Table.
     * @param recipeIngredients The ingredients in the recipe.
     * @return Confirmation whether the input ingredients match the recipe's ingredients in a shapeless pattern.
     */
    private boolean matchesIngredients(ItemStack[] ingredients, ItemStack[] recipeIngredients) {
        boolean[] matched = new boolean[3];

        for (int i = 0; i < 3; i++) {
            ItemStack ingredient = ingredients[i];

            boolean foundMatch = false;

            for (int j = 0; j < 3; j++) {
                if (matched[j]) {
                    continue;
                }

                ItemStack recipeIngredient = recipeIngredients[j];

                // Both can be null
                if (Objects.isNull(ingredient) && Objects.isNull(recipeIngredient)) {
                    matched[j] = true;
                    foundMatch = true;
                    break;
                }

                // If only one is null but the other is not
                if (Objects.isNull(ingredient) || Objects.isNull(recipeIngredient)) {
                    continue;
                }

                // Arrowheads only match by their tag, so that ones made before a lore change still craft
                boolean isArrowhead = recipeIngredient.hasItemMeta()
                        && recipeIngredient.getItemMeta().getPersistentDataContainer().has(ARROW_HEAD, PersistentDataType.STRING);
                boolean isSameItem = isArrowhead ? ingredient.getType() == recipeIngredient.getType() : ingredient.isSimilar(recipeIngredient);
                if (isSameItem && isPdcMatching(ingredient, recipeIngredient, ARROW_HEAD)) {
                    matched[j] = true;
                    foundMatch = true;
                    break;
                }
            }

            // If the second array doesn't contain the item in the first, then they do not match
            if (!foundMatch) {
                return false;
            }
        }

        return true;
    }

    /**
     * Determines whether the PersistentDataContainer matches between the two input ingredients.
     *
     * @param ingredient The ingredient in the Fletching Table.
     * @param recipeIngredient The ingredient in the recipe.
     * @param key The key being verified.
     * @return Confirmation whether the PersistentDataContainer matches between the two input ingredients.
     */
    private boolean isPdcMatching(ItemStack ingredient, ItemStack recipeIngredient, NamespacedKey key) {
        // Both are regular ingredients with no meta
        if (!ingredient.hasItemMeta() && !recipeIngredient.hasItemMeta()) {
            return true;
        }

        // One has meta, the other doesn't
        if (!ingredient.hasItemMeta() || !recipeIngredient.hasItemMeta()) {
            return false;
        }

        PersistentDataContainer ingredientPdc = ingredient.getItemMeta().getPersistentDataContainer();
        PersistentDataContainer recipePdc = recipeIngredient.getItemMeta().getPersistentDataContainer();

        boolean ingredientHasKey = ingredientPdc.has(key, PersistentDataType.STRING);
        boolean recipeHasKey = recipePdc.has(key, PersistentDataType.STRING);

        // If only one has the PDC
        if (ingredientHasKey != recipeHasKey) {
            return false;
        }

        // If neither have the PDC
        if (!ingredientHasKey) {
            return true;
        }

        // Both have the PDC, the value must align
        String ingredientValue = ingredientPdc.get(key, PersistentDataType.STRING);
        String recipeValue = recipePdc.get(key, PersistentDataType.STRING);

        return Objects.nonNull(recipeValue) && recipeValue.equals(ingredientValue);
    }

    private ItemStack safe(ItemStack[] inv, int i) {
        if (i < 0 || i >= inv.length) {
            return null;
        }
        ItemStack it = inv[i];
        return (Objects.isNull(it) || it.getType() == Material.AIR) ? null : it;
    }

    private int countNonEmpty(ItemStack... arr) {
        int n = 0;
        for (ItemStack s : arr) {
            if (Objects.nonNull(s)) {
                n++;
            }
        }
        return n;
    }

    private ItemStack firstNonEmpty(ItemStack... arr) {
        for (ItemStack s : arr) {
            if (Objects.nonNull(s)) {
                return s;
            }
        }
        return null;
    }

    private void updateInventoryResult(InventoryClickEvent e) {
        ItemStack[] craftingInventory = e.getInventory().getContents().clone();

        if (isCraftingArrow(craftingInventory)) {
            String specialArrowType = craftingInventory[2].getItemMeta().getPersistentDataContainer().get(ARROW_HEAD, PersistentDataType.STRING);
            ItemStack arrow = AranarthUtils.getArrowFromType(specialArrowType);

            craftingInventory[0] = arrow;
            e.getInventory().setContents(craftingInventory);
        } else {
            ItemStack arrowhead = craftingArrowhead(e.getInventory().getContents());
            if (Objects.nonNull(arrowhead)) {
                craftingInventory[0] = arrowhead;
                e.getInventory().setContents(craftingInventory);
            }
        }
    }

    /**
     * Confirms whether the player is crafting an arrow.
     *
     * @param inventory The inventory of the Fletching Table.
     * @return Confirmation whether the player is crafting an arrow.
     */
    private boolean isCraftingArrow(ItemStack[] inventory) {
        if (inventory[4].getType() == Material.STICK && inventory[7].getType() == Material.FEATHER) {
            if (inventory[1].hasItemMeta()) {
                if (inventory[1].getItemMeta().getPersistentDataContainer().has(ARROW_HEAD)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Confirms and provides the arrowhead the player is attempting to craft
     *
     * @param inventory The inventory of the Fletching Table.
     * @return The arrowhead if it was crafted successfully, or null if the recipe is invalid.
     */
    private ItemStack craftingArrowhead(ItemStack[] inventory) {
        // Only track the 3 relevant ingredients
        ItemStack[] ingredients = new ItemStack[3];
        ingredients[0] = inventory[2];
        ingredients[1] = inventory[5];
        ingredients[2] = inventory[8];

        ItemStack arrowhead = null;
        arrowhead = basicArrowHeadCraft(ingredients);

        return arrowhead;
    }

    private ItemStack basicArrowHeadCraft(ItemStack[] ingredients) {
        int emptyCount = 0;
        ItemStack arrowheadToReturn = null;
        for (ItemStack ingredient : ingredients) {
            if (Objects.isNull(ingredient)) {
                emptyCount++;
                continue;
            }

            if (ingredient.getType() == Material.FLINT) {
                arrowheadToReturn = new Arrowhead().getItem();
            } else if (ingredient.getType() == Material.IRON_INGOT) {
                arrowheadToReturn = new ArrowheadIron().getItem();
            } else if (ingredient.getType() == Material.GOLD_INGOT) {
                arrowheadToReturn = new ArrowheadGold().getItem();
            } else if (ingredient.getType() == Material.AMETHYST_SHARD) {
                arrowheadToReturn = new ArrowheadAmethyst().getItem();
            } else if (ingredient.getType() == Material.OBSIDIAN) {
                arrowheadToReturn = new ArrowheadObsidian().getItem();
                arrowheadToReturn.setAmount(2);
            } else if (ingredient.getType() == Material.DIAMOND) {
                arrowheadToReturn = new ArrowheadDiamond().getItem();
            }
        }

        // Ensures that only 1 slot was filled
        if (emptyCount != 2) {
            return null;
        } else {
            return arrowheadToReturn;
        }
    }

    /**
     * Adds an empty bottle to the player's inventory when crafting a Dragon's Breath Arrowhead.
     *
     * @param result The result.
     * @param player The player.
     */
    private void addEmptyBottle(ItemStack result, HumanEntity player) {
        if (Objects.isNull(result)) {
            return;
        }
        String type = result.getItemMeta().getPersistentDataContainer().get(ARROW_HEAD, PersistentDataType.STRING);
        if (Objects.isNull(type)) {
            return;
        }

        if (type.equals("dragon")) {
            HashMap<Integer, ItemStack> nonAdded = player.getInventory().addItem(new ItemStack(Material.GLASS_BOTTLE));
            if (!nonAdded.isEmpty()) {
                // Will only ever be 1 item
                player.getLocation().getWorld().dropItemNaturally(player.getLocation(), nonAdded.get(0));
            }
        }
    }
}
