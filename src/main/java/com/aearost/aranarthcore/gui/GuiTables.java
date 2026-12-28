package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Objects;

/**
 * Displays the Tables GUI, which lets the player open any crafting station without the block.
 */
public class GuiTables {

    private final Player player;
    private final Inventory initializedGui;

    /**
     * Creates the GUI for the given player.
     *
     * @param player The player viewing the GUI.
     */
    public GuiTables(Player player) {
        this.player = player;
        this.initializedGui = initializeGui(player);
    }

    /**
     * Opens the GUI for the player.
     */
    public void openGui() {
        player.closeInventory();
        player.openInventory(initializedGui);
    }

    private Inventory initializeGui(Player player) {
        Inventory gui = GuiHolder.create(player, 9, Lang.getFor(player, "gui.tables.title"));

        ItemStack sawmill = new ItemStack(Material.OAK_LOG);
        ItemMeta sawmillMeta = sawmill.getItemMeta();
        if (Objects.nonNull(sawmillMeta)) {
            sawmillMeta.setDisplayName(Lang.getFor(player, "gui.recipes.station_sawmill"));
            sawmill.setItemMeta(sawmillMeta);
        }

        gui.setItem(0, createTableItem(player, new ItemStack(Material.CRAFTING_TABLE), "/craft, /workbench, /wb, /ct"));
        gui.setItem(1, createTableItem(player, new ItemStack(Material.STONECUTTER), "/stonecutter"));
        gui.setItem(2, createTableItem(player, sawmill, "/sawmill"));
        gui.setItem(3, createTableItem(player, new ItemStack(Material.ANVIL), "/anvil"));
        gui.setItem(4, createTableItem(player, new ItemStack(Material.GRINDSTONE), "/grindstone"));
        gui.setItem(5, createTableItem(player, new ItemStack(Material.SMITHING_TABLE), "/smithing"));
        gui.setItem(6, createTableItem(player, new ItemStack(Material.FLETCHING_TABLE), "/fletching"));
        gui.setItem(7, createTableItem(player, new ItemStack(Material.CARTOGRAPHY_TABLE), "/cartography"));
        gui.setItem(8, createTableItem(player, new ItemStack(Material.LOOM), "/loom"));
        return gui;
    }

    /**
     * Adds the lore displaying the command(s) used to open the table directly.
     *
     * @param player The player viewing the GUI.
     * @param item The table's display item.
     * @param command The command(s) that open the table.
     * @return The item with its lore applied.
     */
    private ItemStack createTableItem(Player player, ItemStack item, String command) {
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setLore(List.of(Lang.getFor(player, "gui.tables.command", "command", command)));
        item.setItemMeta(meta);
        return item;
    }
}
