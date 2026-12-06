package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiEnhancedAranarthium;
import com.aearost.aranarthcore.gui.GuiHolder;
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
import com.aearost.aranarthcore.items.netherite.NetheriteElytra;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.ARANARTHIUM_INGOT;
import static com.aearost.aranarthcore.objects.CustomKeys.ARMOR_TYPE;
import static com.aearost.aranarthcore.objects.CustomKeys.ESSENCE_LEVEL;
import static com.aearost.aranarthcore.objects.CustomKeys.ESSENCE_TYPE;
import static com.aearost.aranarthcore.objects.CustomKeys.NETHERITE_ITEM;

/**
 * Enhances the piece of netherite armour to one of the Aranarthium armours.
 */
public class AranarthiumArmourCraft {

    public void execute(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player player) {
            Inventory inventory = e.getClickedInventory();
            if (e.getClickedInventory().getType() == InventoryType.ANVIL) {
                int slot = e.getSlot();

                // Placing on empty slot
                if (e.getAction() == InventoryAction.PLACE_ALL || e.getAction() == InventoryAction.PLACE_ONE || e.getAction() == InventoryAction.PLACE_ALL) {
                    ItemStack armor = null;
                    ItemStack ingot = null;
                    boolean isArmorFirst = false;

                    if (slot == 0) {
                        if (hasNetheriteArmour(e.getCursor()) && hasEnhancedAranarthium(inventory.getItem(1))) {
                            armor = e.getCursor().clone();
                            ingot = inventory.getItem(1).clone();
                            isArmorFirst = true;
                        } else if (hasEnhancedAranarthium(e.getCursor()) && hasNetheriteArmour(inventory.getItem(1))) {
                            ingot = e.getCursor().clone();
                            armor = inventory.getItem(1).clone();
                        } else if (hasPlainElytra(e.getCursor()) && hasNetheriteIngot(inventory.getItem(1))) {
                            armor = e.getCursor().clone();
                            ingot = inventory.getItem(1).clone();
                            isArmorFirst = true;
                        } else if (hasNetheriteIngot(e.getCursor()) && hasPlainElytra(inventory.getItem(1))) {
                            ingot = e.getCursor().clone();
                            armor = inventory.getItem(1).clone();
                        }
                    } else if (slot == 1) {
                        if (hasNetheriteArmour(e.getCursor()) && hasEnhancedAranarthium(inventory.getItem(0))) {
                            armor = e.getCursor().clone();
                            ingot = inventory.getItem(0).clone();
                        } else if (hasEnhancedAranarthium(e.getCursor()) && hasNetheriteArmour(inventory.getItem(0))) {
                            ingot = e.getCursor().clone();
                            armor = inventory.getItem(0).clone();
                            isArmorFirst = true;
                        } else if (hasPlainElytra(e.getCursor()) && hasNetheriteIngot(inventory.getItem(0))) {
                            armor = e.getCursor().clone();
                            ingot = inventory.getItem(0).clone();
                        } else if (hasNetheriteIngot(e.getCursor()) && hasPlainElytra(inventory.getItem(0))) {
                            ingot = e.getCursor().clone();
                            armor = inventory.getItem(0).clone();
                            isArmorFirst = true;
                        }
                    }
                    // Yield the enhanced armor
                    if (Objects.nonNull(armor) & Objects.nonNull(ingot)) {
                        // Determined before the inputs are removed so that a failure can never delete them
                        ItemStack result = determineArmourResult(armor, ingot);
                        inventory.clear();
                        e.getCursor().setAmount(0);
                        new GuiEnhancedAranarthium(player, armor, ingot, result, isArmorFirst).openGui();
                    }
                } else if (e.getAction() == InventoryAction.PICKUP_ALL || e.getAction() == InventoryAction.PICKUP_HALF
                        || e.getAction() == InventoryAction.PICKUP_ONE || e.getAction() == InventoryAction.PICKUP_SOME
                        || e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
                    // Picking up
                    if (slot == 0 || slot == 1) {
                        inventory.setItem(2, null);
                        // Paper hands shift-clicks in a plugin-made anvil to a hidden vanilla anvil, which ignores these slots
                        if (e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY && GuiHolder.isGui(e.getView())) {
                            e.setCancelled(true);
                            moveOutOfGuiAnvil(player, inventory, slot);
                        }
                    } else if (slot == 2) {
                        boolean armorInFirst = hasNetheriteArmour(inventory.getItem(0)) && hasEnhancedAranarthium(inventory.getItem(1)) &&
                                Objects.nonNull(inventory.getItem(2));
                        boolean ingotInFirst = hasEnhancedAranarthium(inventory.getItem(0)) && hasNetheriteArmour(inventory.getItem(1)) &&
                                Objects.nonNull(inventory.getItem(2));
                        boolean netheriteElytraArmorFirst =
                                hasPlainElytra(inventory.getItem(0)) && hasNetheriteIngot(inventory.getItem(1)) && Objects.nonNull(inventory.getItem(2));
                        boolean netheriteElytraIngotFirst =
                                hasNetheriteIngot(inventory.getItem(0)) && hasPlainElytra(inventory.getItem(1)) && Objects.nonNull(inventory.getItem(2));
                        if (armorInFirst || ingotInFirst || netheriteElytraArmorFirst || netheriteElytraIngotFirst) {
                            ItemStack result = inventory.getItem(2).clone();
                            if (e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
                                // The result is handed out here, so the vanilla shift-click must not also move it
                                e.setCancelled(true);
                                if (player.getInventory().firstEmpty() == -1) {
                                    return;
                                }
                                inventory.setItem(2, null);
                                player.getInventory().addItem(result);
                            }

                            inventory.getItem(0).setAmount(inventory.getItem(0).getAmount() - 1);
                            inventory.getItem(1).setAmount(inventory.getItem(1).getAmount() - 1);

                            ItemMeta meta = result.getItemMeta();
                            player.playSound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.5F, 1.5F);
                            String displayName = meta.getDisplayName();
                            String strippedName = ChatUtils.stripColorFormatting(displayName).toLowerCase();
                            if (strippedName.startsWith("a") || strippedName.startsWith("e")
                                    || strippedName.startsWith("i") || strippedName.startsWith("o")
                                    || strippedName.startsWith("u")) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "aranarthium.forged", "article", "an", "item", displayName)));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "aranarthium.forged", "article", "a", "item", displayName)));
                            }
                        }
                    }
                }
            } else if (e.getClickedInventory().getType() == InventoryType.PLAYER) {
                if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals("Aranarthium Anvil")
                        && e.getAction().name().startsWith("PICKUP")) {
                    // Prevents non-Aranarthium items from being added to the Aranarthium Anvil
                    if (!hasNetheriteArmour(e.getClickedInventory().getItem(e.getSlot()))
                            && !hasEnhancedAranarthium(e.getClickedInventory().getItem(e.getSlot()))
                            && !hasNetheriteIngot(e.getClickedInventory().getItem(e.getSlot()))) {
                        e.setCancelled(true);
                        return;
                    } else if (Objects.nonNull(e.getView().getTopInventory().getItem(2))) {
                        // Prevents changing inventory if there is a result
                        e.setCancelled(true);
                    }
                } else if (e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
                    // Shift clicking into the anvil
                    if (Objects.nonNull(e.getView().getTopInventory().getItem(2))) {
                        e.setCancelled(true);
                        return;
                    }

                    ItemStack armor = null;
                    ItemStack ingot = null;
                    boolean isArmorFirst = false;

                    ItemStack clickedItem = inventory.getItem(e.getSlot());
                    ItemStack first = e.getView().getTopInventory().getStorageContents()[0];
                    ItemStack second = e.getView().getTopInventory().getStorageContents()[1];
                    boolean isGuiAnvil = GuiHolder.isGui(e.getView());

                    // Prevents aranarthium from disappearing when it is the only item in the anvil
                    if (!isGuiAnvil && hasEnhancedAranarthium(clickedItem)) {
                        if (hasEnhancedAranarthium(first)) {
                            if (clickedItem.isSimilar(first)) {
                                int remainingSpace = first.getMaxStackSize() - first.getAmount();
                                // If it is not a full stack
                                if (remainingSpace > 0) {
                                    int leftoverToBeAdded = clickedItem.getAmount() - remainingSpace;
                                    // Can add everything
                                    if (leftoverToBeAdded <= 0) {
                                        inventory.setItem(e.getSlot(), null);
                                        first.setAmount(first.getAmount() + clickedItem.getAmount());
                                        return;
                                    } else {
                                        ItemStack clickedItemClone = clickedItem.clone();
                                        clickedItemClone.setAmount(leftoverToBeAdded);
                                        inventory.setItem(e.getSlot(), clickedItemClone);
                                        first.setAmount(first.getMaxStackSize());
                                        return;
                                    }
                                } else {
                                    e.setCancelled(true);
                                }
                            } else {
                                e.setCancelled(true);
                            }
                        } else if (hasEnhancedAranarthium(second)) {
                            if (clickedItem.isSimilar(second)) {
                                int remainingSpace = second.getMaxStackSize() - second.getAmount();
                                if (remainingSpace > 0) {
                                    int movedAmount = Math.min(remainingSpace, clickedItem.getAmount());
                                    second.setAmount(second.getAmount() + movedAmount);
                                    clickedItem.setAmount(clickedItem.getAmount() - movedAmount);
                                    inventory.setItem(e.getSlot(), clickedItem.getAmount() > 0 ? clickedItem : null);
                                    e.setCancelled(true);
                                    return;
                                } else {
                                    e.setCancelled(true);
                                }
                            } else {
                                e.setCancelled(true);
                            }
                        }
                    }

                    // Placing into the first slot
                    if (Objects.isNull(first) && Objects.nonNull(second)) {
                        if (hasNetheriteArmour(second) && hasEnhancedAranarthium(clickedItem)) {
                            armor = second.clone();
                            ingot = clickedItem.clone();
                            isArmorFirst = true;
                        } else if (hasEnhancedAranarthium(second) && hasNetheriteArmour(clickedItem)) {
                            ingot = second.clone();
                            armor = clickedItem.clone();
                        } else if (hasPlainElytra(second) && hasNetheriteIngot(clickedItem)) {
                            armor = second.clone();
                            ingot = clickedItem.clone();
                            isArmorFirst = true;
                        } else if (hasNetheriteIngot(second) && hasPlainElytra(clickedItem)) {
                            ingot = second.clone();
                            armor = clickedItem.clone();
                        }
                    } else if (Objects.nonNull(first) && Objects.isNull(second)) {
                        // Placing into the second slot
                        if (hasNetheriteArmour(first) && hasEnhancedAranarthium(clickedItem)) {
                            armor = first.clone();
                            ingot = clickedItem.clone();
                            isArmorFirst = true;
                        } else if (hasEnhancedAranarthium(first) && hasNetheriteArmour(clickedItem)) {
                            ingot = first.clone();
                            armor = clickedItem.clone();
                        } else if (hasPlainElytra(first) && hasNetheriteIngot(clickedItem)) {
                            armor = first.clone();
                            ingot = clickedItem.clone();
                            isArmorFirst = true;
                        } else if (hasNetheriteIngot(first) && hasPlainElytra(clickedItem)) {
                            ingot = first.clone();
                            armor = clickedItem.clone();
                        }
                    }

                    // Yield the enhanced armor
                    if (Objects.nonNull(armor) && Objects.nonNull(ingot)) {
                        // Determined before the inputs are removed so that a failure can never delete them
                        ItemStack result = determineArmourResult(armor, ingot);
                        e.setCancelled(true);
                        e.getView().getTopInventory().clear();
                        inventory.clear(e.getSlot());
                        e.getCursor().setAmount(0);
                        new GuiEnhancedAranarthium(player, armor, ingot, result, isArmorFirst).openGui();
                        return;
                    }

                    // Paper hands shift-clicks in a plugin-made anvil to a hidden vanilla anvil, which swallows the item
                    if (isGuiAnvil) {
                        e.setCancelled(true);
                        moveIntoGuiAnvil(inventory, e.getSlot(), e.getView().getTopInventory());
                    }
                }
            } else if (e.getClickedInventory().getType() == InventoryType.SMITHING) {
                if (e.getSlot() == 3) {
                    ItemStack result = e.getClickedInventory().getItem(e.getSlot());
                    if (Objects.nonNull(result)) {
                        if (result.hasItemMeta()) {
                            if (result.getItemMeta().getPersistentDataContainer().has(ARMOR_TYPE)) {
                                e.setCancelled(true);
                                player.closeInventory();
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "aranarthium.cannot_trim")));
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Moves the clicked stack from the player's inventory into the Aranarthium Anvil GUI's input slots, topping up
     * matching stacks before filling an empty slot.
     *
     * @param playerInventory The player's inventory.
     * @param slot The clicked slot in the player's inventory.
     * @param anvil The Aranarthium Anvil GUI.
     */
    private void moveIntoGuiAnvil(Inventory playerInventory, int slot, Inventory anvil) {
        ItemStack clickedItem = playerInventory.getItem(slot);
        if (Objects.isNull(clickedItem)) {
            return;
        }
        // Prevents non-Aranarthium items from being added to the Aranarthium Anvil
        if (!hasNetheriteArmour(clickedItem) && !hasEnhancedAranarthium(clickedItem) && !hasNetheriteIngot(clickedItem)) {
            return;
        }

        ItemStack remaining = clickedItem.clone();
        for (int inputSlot = 0; inputSlot <= 1 && remaining.getAmount() > 0; inputSlot++) {
            ItemStack input = anvil.getItem(inputSlot);
            if (Objects.isNull(input) || !input.isSimilar(remaining)) {
                continue;
            }
            int movedAmount = Math.min(input.getMaxStackSize() - input.getAmount(), remaining.getAmount());
            if (movedAmount <= 0) {
                continue;
            }
            input.setAmount(input.getAmount() + movedAmount);
            anvil.setItem(inputSlot, input);
            remaining.setAmount(remaining.getAmount() - movedAmount);
        }
        for (int inputSlot = 0; inputSlot <= 1 && remaining.getAmount() > 0; inputSlot++) {
            if (Objects.isNull(anvil.getItem(inputSlot))) {
                anvil.setItem(inputSlot, remaining.clone());
                remaining.setAmount(0);
            }
        }

        playerInventory.setItem(slot, remaining.getAmount() > 0 ? remaining : null);
    }

    /**
     * Moves an input stack of the Aranarthium Anvil GUI into the player's inventory, keeping whatever does not fit.
     *
     * @param player The player.
     * @param anvil The Aranarthium Anvil GUI.
     * @param slot The clicked input slot.
     */
    private void moveOutOfGuiAnvil(Player player, Inventory anvil, int slot) {
        ItemStack input = anvil.getItem(slot);
        if (Objects.isNull(input)) {
            return;
        }

        Map<Integer, ItemStack> leftover = player.getInventory().addItem(input.clone());
        anvil.setItem(slot, leftover.isEmpty() ? null : leftover.values().iterator().next());
    }

    /**
     * Determines if the input slot is a normal netherite armour piece or Netherite Elytra.
     *
     * @param item The item in the anvil to be verified.
     * @return Confirmation of whether the input slot is a normal netherite armour piece.
     */
    private boolean hasNetheriteArmour(ItemStack item) {
        if (Objects.nonNull(item)) {
            Material type = item.getType();
            if (type == Material.NETHERITE_HELMET || type == Material.NETHERITE_CHESTPLATE
                    || type == Material.NETHERITE_LEGGINGS || type == Material.NETHERITE_BOOTS) {
                if (item.hasItemMeta()) {
                    // Prevents enhanced armour from being used
                    return !item.getItemMeta().getPersistentDataContainer().has(ARMOR_TYPE);
                }
                return true;
            }
            // Only a Netherite Elytra (has NETHERITE_ITEM tag, no ARMOR_TYPE tag) is valid input
            if (type == Material.ELYTRA) {
                if (!item.hasItemMeta()) {
                    return false;
                }
                PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
                return pdc.has(NETHERITE_ITEM) && !pdc.has(ARMOR_TYPE);
            }
        }
        return false;
    }

    /**
     * Determines if the item is a regular elytra.
     */
    private boolean hasPlainElytra(ItemStack item) {
        if (Objects.isNull(item) || item.getType() != Material.ELYTRA) {
            return false;
        }
        if (!item.hasItemMeta()) {
            return true;
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        return !pdc.has(ARMOR_TYPE) && !pdc.has(NETHERITE_ITEM);
    }

    /**
     * Determines if the item is a netherite ingot.
     */
    private boolean hasNetheriteIngot(ItemStack item) {
        return Objects.nonNull(item) && item.getType() == Material.NETHERITE_INGOT;
    }

    /**
     * Copies essence PDC entries and lore from the source item to the result item.
     */
    private void transferEssence(ItemStack source, ItemStack result) {
        if (!source.hasItemMeta() || !result.hasItemMeta()) {
            return;
        }
        String essenceType = AranarthUtils.getEssenceType(source);
        if (Objects.isNull(essenceType)) {
            return;
        }

        ItemMeta resultMeta = result.getItemMeta();
        int essenceLevel = AranarthUtils.getEssenceLevel(source);
        resultMeta.getPersistentDataContainer().set(ESSENCE_TYPE, PersistentDataType.STRING, essenceType);
        resultMeta.getPersistentDataContainer().set(ESSENCE_LEVEL, PersistentDataType.INTEGER, essenceLevel);

        // Copy essence lore lines - any line in source that isn't already in result
        List<String> sourceLore = source.getItemMeta().getLore();
        List<String> resultLore = resultMeta.getLore();
        if (Objects.nonNull(sourceLore) && Objects.nonNull(resultLore)) {
            for (String loreLine : sourceLore) {
                if (!resultLore.contains(loreLine)) {
                    resultLore.add(loreLine);
                }
            }
            resultMeta.setLore(resultLore);
        }

        result.setItemMeta(resultMeta);
    }

    /**
     * Determines if the input slot is an enhanced Aranarthium ingot.
     *
     * @param item The item in the anvil to be verified.
     * @return Confirmation of whether the input slot is an enhanced Aranarthium ingot.
     */
    private boolean hasEnhancedAranarthium(ItemStack item) {
        if (Objects.nonNull(item)) {
            Material type = item.getType();
            if (type == Material.ECHO_SHARD) {
                if (item.hasItemMeta()) {
                    // Ensures an enhanced aranarthium is used and not a standard one
                    if (item.getItemMeta().getPersistentDataContainer().has(ARANARTHIUM_INGOT)
                            && !item.getItemMeta().getPersistentDataContainer().get(ARANARTHIUM_INGOT, PersistentDataType.STRING).equals("aranarthium")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Determines which armour piece should be returned from the input armor and ingot.
     *
     * @param armor The armor piece.
     * @param ingot The enhanced Aranarthium ingot.
     * @return The enhanced Aranarthium armor piece.
     */
    private ItemStack determineArmourResult(ItemStack armor, ItemStack ingot) {
        if (ingot.getType() == Material.NETHERITE_INGOT) {
            ItemStack netheriteElytra = new NetheriteElytra().getItem();
            // Transfer enchantments from the source elytra, which can be over-leveled
            armor.getEnchantments().forEach(netheriteElytra::addUnsafeEnchantment);
            // Transfer durability from the source elytra
            if (armor.hasItemMeta() && netheriteElytra.hasItemMeta()) {
                ItemMeta resultMeta = netheriteElytra.getItemMeta();
                if (armor.getItemMeta() instanceof Damageable damagedArmor && resultMeta instanceof Damageable damagedResult) {
                    damagedResult.setDamage(damagedArmor.getDamage());
                }
                netheriteElytra.setItemMeta(resultMeta);
            }
            transferEssence(armor, netheriteElytra);
            return netheriteElytra;
        }
        String ingotName = ingot.getItemMeta().getPersistentDataContainer().get(ARANARTHIUM_INGOT, PersistentDataType.STRING);
        Material type = armor.getType();
        ItemStack enhancedAranarthiumArmor = null;
        switch (ingotName) {
            case "aquatic" -> {
                if (type == Material.NETHERITE_HELMET) {
                    enhancedAranarthiumArmor = new AquaticAranarthiumHelmet().getItem();
                } else if (type == Material.NETHERITE_CHESTPLATE) {
                    enhancedAranarthiumArmor = new AquaticAranarthiumChestplate().getItem();
                } else if (type == Material.NETHERITE_LEGGINGS) {
                    enhancedAranarthiumArmor = new AquaticAranarthiumLeggings().getItem();
                } else if (type == Material.NETHERITE_BOOTS) {
                    enhancedAranarthiumArmor = new AquaticAranarthiumBoots().getItem();
                } else if (type == Material.ELYTRA) {
                    enhancedAranarthiumArmor = new AquaticAranarthiumElytra().getItem();
                }
            }
            case "ardent" -> {
                if (type == Material.NETHERITE_HELMET) {
                    enhancedAranarthiumArmor = new ArdentAranarthiumHelmet().getItem();
                } else if (type == Material.NETHERITE_CHESTPLATE) {
                    enhancedAranarthiumArmor = new ArdentAranarthiumChestplate().getItem();
                } else if (type == Material.NETHERITE_LEGGINGS) {
                    enhancedAranarthiumArmor = new ArdentAranarthiumLeggings().getItem();
                } else if (type == Material.NETHERITE_BOOTS) {
                    enhancedAranarthiumArmor = new ArdentAranarthiumBoots().getItem();
                } else if (type == Material.ELYTRA) {
                    enhancedAranarthiumArmor = new ArdentAranarthiumElytra().getItem();
                }
            }
            case "dwarven" -> {
                if (type == Material.NETHERITE_HELMET) {
                    enhancedAranarthiumArmor = new DwarvenAranarthiumHelmet().getItem();
                } else if (type == Material.NETHERITE_CHESTPLATE) {
                    enhancedAranarthiumArmor = new DwarvenAranarthiumChestplate().getItem();
                } else if (type == Material.NETHERITE_LEGGINGS) {
                    enhancedAranarthiumArmor = new DwarvenAranarthiumLeggings().getItem();
                } else if (type == Material.NETHERITE_BOOTS) {
                    enhancedAranarthiumArmor = new DwarvenAranarthiumBoots().getItem();
                } else if (type == Material.ELYTRA) {
                    enhancedAranarthiumArmor = new DwarvenAranarthiumElytra().getItem();
                }
            }
            case "elven" -> {
                if (type == Material.NETHERITE_HELMET) {
                    enhancedAranarthiumArmor = new ElvenAranarthiumHelmet().getItem();
                } else if (type == Material.NETHERITE_CHESTPLATE) {
                    enhancedAranarthiumArmor = new ElvenAranarthiumChestplate().getItem();
                } else if (type == Material.NETHERITE_LEGGINGS) {
                    enhancedAranarthiumArmor = new ElvenAranarthiumLeggings().getItem();
                } else if (type == Material.NETHERITE_BOOTS) {
                    enhancedAranarthiumArmor = new ElvenAranarthiumBoots().getItem();
                } else if (type == Material.ELYTRA) {
                    enhancedAranarthiumArmor = new ElvenAranarthiumElytra().getItem();
                }
            }
            case "scorched" -> {
                if (type == Material.NETHERITE_HELMET) {
                    enhancedAranarthiumArmor = new ScorchedAranarthiumHelmet().getItem();
                } else if (type == Material.NETHERITE_CHESTPLATE) {
                    enhancedAranarthiumArmor = new ScorchedAranarthiumChestplate().getItem();
                } else if (type == Material.NETHERITE_LEGGINGS) {
                    enhancedAranarthiumArmor = new ScorchedAranarthiumLeggings().getItem();
                } else if (type == Material.NETHERITE_BOOTS) {
                    enhancedAranarthiumArmor = new ScorchedAranarthiumBoots().getItem();
                } else if (type == Material.ELYTRA) {
                    enhancedAranarthiumArmor = new ScorchedAranarthiumElytra().getItem();
                }
            }
            case "soulbound" -> {
                if (type == Material.NETHERITE_HELMET) {
                    enhancedAranarthiumArmor = new SoulboundAranarthiumHelmet().getItem();
                } else if (type == Material.NETHERITE_CHESTPLATE) {
                    enhancedAranarthiumArmor = new SoulboundAranarthiumChestplate().getItem();
                } else if (type == Material.NETHERITE_LEGGINGS) {
                    enhancedAranarthiumArmor = new SoulboundAranarthiumLeggings().getItem();
                } else if (type == Material.NETHERITE_BOOTS) {
                    enhancedAranarthiumArmor = new SoulboundAranarthiumBoots().getItem();
                } else if (type == Material.ELYTRA) {
                    enhancedAranarthiumArmor = new SoulboundAranarthiumElytra().getItem();
                }
            }
            case "echo" -> {
                if (type == Material.NETHERITE_HELMET) {
                    enhancedAranarthiumArmor = new EchoAranarthiumHelmet().getItem();
                } else if (type == Material.NETHERITE_CHESTPLATE) {
                    enhancedAranarthiumArmor = new EchoAranarthiumChestplate().getItem();
                } else if (type == Material.NETHERITE_LEGGINGS) {
                    enhancedAranarthiumArmor = new EchoAranarthiumLeggings().getItem();
                } else if (type == Material.NETHERITE_BOOTS) {
                    enhancedAranarthiumArmor = new EchoAranarthiumBoots().getItem();
                } else if (type == Material.ELYTRA) {
                    enhancedAranarthiumArmor = new EchoAranarthiumElytra().getItem();
                }
            }
            case "fae" -> {
                if (type == Material.NETHERITE_HELMET) {
                    enhancedAranarthiumArmor = new FaeAranarthiumHelmet().getItem();
                } else if (type == Material.NETHERITE_CHESTPLATE) {
                    enhancedAranarthiumArmor = new FaeAranarthiumChestplate().getItem();
                } else if (type == Material.NETHERITE_LEGGINGS) {
                    enhancedAranarthiumArmor = new FaeAranarthiumLeggings().getItem();
                } else if (type == Material.NETHERITE_BOOTS) {
                    enhancedAranarthiumArmor = new FaeAranarthiumBoots().getItem();
                } else if (type == Material.ELYTRA) {
                    enhancedAranarthiumArmor = new FaeAranarthiumElytra().getItem();
                }
            }
        }
        // Keeps the higher of the two levels, where the source armor's enchants can be over-leveled
        for (Map.Entry<Enchantment, Integer> entry : armor.getEnchantments().entrySet()) {
            Enchantment enchantment = entry.getKey();
            int level = Math.max(entry.getValue(), enhancedAranarthiumArmor.getEnchantmentLevel(enchantment));
            enhancedAranarthiumArmor.addUnsafeEnchantment(enchantment, level);
        }

        // Transfer durability from the source armor
        if (armor.hasItemMeta() && enhancedAranarthiumArmor.hasItemMeta()) {
            ItemMeta resultMeta = enhancedAranarthiumArmor.getItemMeta();
            if (armor.getItemMeta() instanceof Damageable damagedArmor && resultMeta instanceof Damageable damagedResult) {
                damagedResult.setDamage(damagedArmor.getDamage());
            }
            enhancedAranarthiumArmor.setItemMeta(resultMeta);
        }
        transferEssence(armor, enhancedAranarthiumArmor);

        return enhancedAranarthiumArmor;
    }
}
