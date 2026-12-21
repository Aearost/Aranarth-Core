package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.gui.GuiHolder;
import com.aearost.aranarthcore.gui.GuiShulker;
import org.bukkit.Bukkit;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.ListIterator;
import java.util.Objects;

/**
 * Provides the logic for writing the contents of a held shulker GUI back into the shulker box item it was opened from.
 */
public class ShulkerUtils {

    /**
     * Writes the GUI's contents back into the exact shulker box that was opened, searching the whole inventory if it was
     * moved out of its hotbar slot.
     *
     * @param entity The player who opened the shulker box.
     * @param gui The held shulker GUI.
     * @param slot The hotbar slot the shulker box was opened from.
     * @param original A copy of the shulker box as it was when the GUI was opened.
     * @return The updated shulker box, or null if it is no longer in the inventory and the changes were discarded.
     */
    public static ItemStack saveHeldShulker(HumanEntity entity, Inventory gui, int slot, ItemStack original) {
        ItemStack heldItem = entity.getInventory().getItem(slot);
        if (Objects.isNull(heldItem) || !heldItem.isSimilar(original)) {
            slot = findShulkerSlot(entity, original);
            if (slot == -1) {
                AranarthCore.getInstance().getLogger().warning(
                        entity.getName() + " closed a held shulker that is no longer in their inventory, the changes were discarded");
                return null;
            }
            heldItem = entity.getInventory().getItem(slot);
        }

        ItemMeta meta = heldItem.hasItemMeta() ? heldItem.getItemMeta() : Bukkit.getItemFactory().getItemMeta(heldItem.getType());
        if (!(meta instanceof BlockStateMeta blockStateMeta) || !(blockStateMeta.getBlockState() instanceof ShulkerBox shulker)) {
            return null;
        }

        shulker.getInventory().setContents(gui.getContents());
        blockStateMeta.setBlockState(shulker);
        heldItem.setItemMeta(blockStateMeta);
        entity.getInventory().setItem(slot, heldItem);
        return heldItem;
    }

    /**
     * Finds the inventory slot holding the given shulker box.
     */
    private static int findShulkerSlot(HumanEntity entity, ItemStack original) {
        ItemStack[] contents = entity.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (Objects.nonNull(contents[i]) && contents[i].isSimilar(original)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Saves a held shulker GUI that is open when the player dies. The drops are built before the GUI closes, so without
     * this the shulker would drop with its old contents alongside the items already taken out of it.
     *
     * @param e The event.
     */
    public static void saveOnDeath(PlayerDeathEvent e) {
        Player player = e.getEntity();
        if (!GuiShulker.isOpen(player.getOpenInventory())) {
            return;
        }

        Inventory gui = player.getOpenInventory().getTopInventory();
        GuiHolder holder = GuiHolder.of(gui);
        if (Objects.isNull(holder) || !(holder.getData() instanceof GuiShulker.OpenedShulker(int slot, ItemStack original))) {
            return;
        }

        ItemStack updated = saveHeldShulker(player, gui, slot, original);
        if (Objects.isNull(updated)) {
            return;
        }
        // If the death is cancelled the GUI stays open, so a later close must still recognize the saved shulker box
        holder.setData(new GuiShulker.OpenedShulker(slot, updated.clone()));

        // The drops are copies of the inventory, so the stale copy is replaced there too
        List<ItemStack> drops = e.getDrops();
        ListIterator<ItemStack> iterator = drops.listIterator();
        while (iterator.hasNext()) {
            ItemStack drop = iterator.next();
            if (Objects.nonNull(drop) && drop.isSimilar(original)) {
                iterator.set(updated.clone());
                return;
            }
        }
    }
}
