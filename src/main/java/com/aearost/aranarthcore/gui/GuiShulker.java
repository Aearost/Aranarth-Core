package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Objects;

/**
 * Displays the contents of the shulker box held in the player's main hand, which lets the player edit it without placing it.
 */
public class GuiShulker {

    private final Player player;
    private final Inventory initializedGui;

    /**
     * Creates the GUI for the given player.
     *
     * @param player The player viewing the GUI.
     * @param shulkerInventory The inventory of the held shulker box.
     */
    public GuiShulker(Player player, Inventory shulkerInventory) {
        this.player = player;
        this.initializedGui = initializeGui(player, shulkerInventory);
    }

    /**
     * Opens the GUI for the player.
     */
    public void openGui() {
        player.closeInventory();
        player.openInventory(initializedGui);
    }

    /**
     * Determines if the top inventory of the view is a held shulker GUI. The title follows the shulker's name, so it
     * cannot be used to recognize the GUI.
     *
     * @param view The inventory view.
     * @return True if the top inventory is a held shulker GUI.
     */
    public static boolean isOpen(InventoryView view) {
        if (Objects.isNull(view)) {
            return false;
        }

        GuiHolder holder = GuiHolder.of(view.getTopInventory());
        return Objects.nonNull(holder) && holder.getData() instanceof OpenedShulker;
    }

    private Inventory initializeGui(Player player, Inventory shulkerInventory) {
        ItemStack heldItem = player.getInventory().getItemInMainHand();
        Inventory gui = GuiHolder.create(player, 27, getTitle(player, heldItem));
        // Remembers exactly which shulker was opened so the contents can only be written back into it
        GuiHolder.of(gui).setData(new OpenedShulker(player.getInventory().getHeldItemSlot(), heldItem.clone()));
        GuiHolder.of(gui).allowDrag();
        for (int i = 0; i < shulkerInventory.getSize(); i++) {
            gui.setItem(i, shulkerInventory.getItem(i));
        }
        return gui;
    }

    /**
     * Gets the shulker box's custom name with its colors, or the default title if it has none.
     */
    private String getTitle(Player player, ItemStack heldItem) {
        ItemMeta meta = heldItem.getItemMeta();
        if (Objects.nonNull(meta) && meta.hasDisplayName()) {
            return meta.getDisplayName();
        }
        return Lang.getFor(player, "gui.shulker.title");
    }

    /**
     * The hotbar slot and a copy of the shulker box as it was when the GUI was opened.
     */
    public record OpenedShulker(int slot, ItemStack original) {

    }
}
