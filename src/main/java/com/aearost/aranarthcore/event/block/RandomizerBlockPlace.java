package com.aearost.aranarthcore.event.block;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.RandomItem;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.RandomizerUtils;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Randomizes the player's block if it's in their list to randomize.
 */
public class RandomizerBlockPlace {

    private static final int OFF_HAND_SLOT = 40;

    /**
     * Swaps the next block of the player's pattern into their hand, and tills a placed stand-in block into a dirt path.
     * Creative players get the next block put in their hand without needing it in their inventory.
     *
     * @param e The event.
     */
    public void execute(BlockPlaceEvent e) {
        Player player = e.getPlayer();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (!aranarthPlayer.isRandomizing() || !RandomizerUtils.hasPattern(aranarthPlayer)) {
            return;
        }

        List<RandomItem> randomItemList = aranarthPlayer.getRandomItems();
        PlayerInventory inventory = player.getInventory();
        int placedSlot = e.getHand() == EquipmentSlot.HAND ? inventory.getHeldItemSlot() : OFF_HAND_SLOT;
        ItemStack placedItem = e.getItemInHand();
        if (RandomizerUtils.consumeDirtPathStandIn(player, randomItemList, placedItem, placedSlot)) {
            RandomizerUtils.tillIntoDirtPath(player, e.getBlockPlaced());
        } else if (!isPatternItem(randomItemList, placedItem)) {
            return;
        }

        if (player.getGameMode() == GameMode.CREATIVE) {
            setCreativeItem(inventory, placedSlot, placedItem, rollItem(randomItemList));
            return;
        }

        ItemStack[] contents = inventory.getContents();
        if (!hasAllItems(inventory, randomItemList, contents)) {
            if (!aranarthPlayer.isMissingItemMessageSent()) {
                aranarthPlayer.isMissingItemMessageSent(true);
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "randomizer.missing_items")));
            }
            return;
        }

        // Leaves the last block of the stack to auto-replenish
        if (Objects.isNull(contents[placedSlot]) || contents[placedSlot].getAmount() <= 1) {
            return;
        }

        RandomItem selectedItem = rollItem(randomItemList);
        boolean isDirtPath = selectedItem.getItem().getType() == Material.DIRT_PATH;
        int sourceSlot = isDirtPath ? RandomizerUtils.findDirtPathSourceSlot(contents) : findSlot(contents, selectedItem.getItem());
        if (sourceSlot == -1) {
            return;
        }

        ItemStack remainingStack = contents[placedSlot].clone();
        remainingStack.setAmount(contents[placedSlot].getAmount() - 1);
        contents[placedSlot] = contents[sourceSlot].clone();
        contents[sourceSlot] = remainingStack;
        inventory.setContents(contents);
        player.updateInventory();
        if (isDirtPath) {
            RandomizerUtils.setPendingDirtPathSlot(player.getUniqueId(), placedSlot);
        }

        if (aranarthPlayer.isMissingItemMessageSent()) {
            aranarthPlayer.isMissingItemMessageSent(false);
            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        }
    }

    /**
     * Replaces the placed stack with the rolled item like pick block does, so a creative player needs none of the
     * pattern's items. A dirt path is handed over as the block itself, as creative players can place it directly.
     *
     * @param inventory The player's inventory.
     * @param placedSlot The inventory slot the block was placed from.
     * @param placedItem The item the block was placed from.
     * @param selectedItem The rolled item of the pattern.
     */
    private void setCreativeItem(PlayerInventory inventory, int placedSlot, ItemStack placedItem, RandomItem selectedItem) {
        ItemStack nextItem = selectedItem.getItem().clone();
        nextItem.setAmount(Math.min(placedItem.getAmount(), nextItem.getMaxStackSize()));
        inventory.setItem(placedSlot, nextItem);
    }

    private boolean isPatternItem(List<RandomItem> randomItemList, ItemStack item) {
        for (RandomItem randomItem : randomItemList) {
            if (item.isSimilar(randomItem.getItem())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Verifies the player has every item of the pattern, where a dirt path needs a shovel in the hotbar and a block it can till.
     *
     * @param inventory The player's inventory.
     * @param randomItemList The items of the pattern.
     * @param contents The contents of the player's inventory.
     * @return True if every item of the pattern is in the inventory.
     */
    private boolean hasAllItems(PlayerInventory inventory, List<RandomItem> randomItemList, ItemStack[] contents) {
        for (RandomItem randomItem : randomItemList) {
            if (randomItem.getItem().getType() == Material.DIRT_PATH) {
                if (RandomizerUtils.getHotbarShovelSlot(inventory) == -1 || RandomizerUtils.findDirtPathSourceSlot(contents) == -1) {
                    return false;
                }
            } else if (findSlot(contents, randomItem.getItem()) == -1) {
                return false;
            }
        }
        return true;
    }

    private RandomItem rollItem(List<RandomItem> randomItemList) {
        int selectedPercentage = ThreadLocalRandom.current().nextInt(100) + 1;
        int higherBracket = 0;
        for (RandomItem randomItem : randomItemList) {
            higherBracket += randomItem.getPercentage();
            if (selectedPercentage <= higherBracket) {
                return randomItem;
            }
        }
        return randomItemList.getLast();
    }

    private int findSlot(ItemStack[] contents, ItemStack item) {
        for (int slot = 0; slot < contents.length; slot++) {
            if (Objects.nonNull(contents[slot]) && contents[slot].isSimilar(item)) {
                return slot;
            }
        }
        return -1;
    }
}
