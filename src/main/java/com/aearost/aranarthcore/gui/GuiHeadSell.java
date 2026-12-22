package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.MobHeadUtils;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Displays the Sell Heads GUI, which lets the player sell the mob heads in their inventory.
 */
public class GuiHeadSell {

    public static final String TITLE_KEY = "gui.headsell.title";
    public static final int SLOT_BACK = 36;
    public static final int SLOT_SELL_ALL = 40;
    public static final int SLOT_EXIT = 44;
    private static final int SIZE = 45;
    /** One slot for each slot of a player's inventory, so every type of head they carry always fits. */
    private static final int HEAD_SLOTS = 36;
    private static final int SLOT_NO_HEADS = 13;

    private final Player player;
    private final Inventory gui;

    /**
     * Creates the GUI for the given player.
     *
     * @param player The player viewing the GUI.
     */
    public GuiHeadSell(Player player) {
        this.player = player;
        this.gui = initializeGui();
    }

    /**
     * Opens the GUI for the player.
     */
    public void openGui() {
        player.openInventory(gui);
    }

    private Inventory initializeGui() {
        Inventory inventory = GuiHolder.create(player, SIZE, Lang.getFor(player, TITLE_KEY));
        for (int slot = HEAD_SLOTS; slot < SIZE; slot++) {
            inventory.setItem(slot, GuiHeadExchange.makeGlass());
        }
        inventory.setItem(SLOT_BACK, buildItem(new ItemStack(Material.ARROW), Lang.getFor(player, "gui.heads.back"), List.of()));
        inventory.setItem(SLOT_EXIT, buildItem(new ItemStack(Material.BARRIER), Lang.getFor(player, "gui.exit"), List.of()));

        populateHeads(player, inventory);
        return inventory;
    }

    /**
     * Places every type of sellable head the player carries, so that an open GUI can be refreshed without closing.
     *
     * @param player The player viewing the GUI.
     * @param inventory The inventory of the GUI.
     */
    public static void populateHeads(Player player, Inventory inventory) {
        Map<EntityType, Integer> heads = MobHeadUtils.countSellableHeads(player);
        List<EntityType> shownTypes = new ArrayList<>(heads.keySet());
        // The click handler reads the shown types from here instead of from the items
        GuiHolder.of(inventory).setData(shownTypes);

        for (int slot = 0; slot < HEAD_SLOTS; slot++) {
            if (slot >= shownTypes.size()) {
                inventory.setItem(slot, null);
                continue;
            }
            EntityType type = shownTypes.get(slot);
            inventory.setItem(slot, buildHeadItem(player, type, heads.get(type)));
        }

        if (shownTypes.isEmpty()) {
            inventory.setItem(SLOT_NO_HEADS, buildItem(new ItemStack(Material.RED_STAINED_GLASS_PANE), Lang.getFor(player, "gui.headsell.none"),
                    List.of(Lang.getFor(player, "gui.headsell.none_lore"))));
            inventory.setItem(SLOT_SELL_ALL, GuiHeadExchange.makeGlass());
            return;
        }

        int amount = 0;
        double total = 0;
        for (Map.Entry<EntityType, Integer> entry : heads.entrySet()) {
            amount += entry.getValue();
            total += entry.getValue() * MobHeadUtils.getSellPrice(entry.getKey());
        }
        inventory.setItem(SLOT_SELL_ALL, buildItem(new ItemStack(Material.GOLD_INGOT), Lang.getFor(player, "gui.headsell.sell_all"),
                List.of(buildTotalLine(player, amount, total))));
    }

    private static ItemStack buildHeadItem(Player player, EntityType type, int amount) {
        ItemStack head = MobHeadUtils.createHead(type);
        head.setAmount(Math.min(amount, head.getMaxStackSize()));
        double price = MobHeadUtils.getSellPrice(type);

        List<String> lore = new ArrayList<>();
        lore.add(Lang.getFor(player, "gui.headsell.price", "price", NumberFormat.getCurrencyInstance().format(price)));
        lore.add(buildTotalLine(player, amount, price * amount));
        lore.add(Lang.getFor(player, "gui.headsell.click"));
        lore.add(Lang.getFor(player, "gui.headsell.shift_click"));
        return buildItem(head, "&e" + MobHeadUtils.getHeadName(type), lore);
    }

    private static String buildTotalLine(Player player, int amount, double total) {
        return Lang.getFor(player, "gui.headsell.total", "amount", amount, "price", NumberFormat.getCurrencyInstance().format(total));
    }

    private static ItemStack buildItem(ItemStack item, String name, List<String> lore) {
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setDisplayName(ChatUtils.translateToColor(name));
        meta.setLore(lore.stream().map(ChatUtils::translateToColor).toList());
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Provides the type of head shown in a slot.
     *
     * @param inventory The inventory of the GUI.
     * @param slot The slot.
     * @return The type of mob, or null if the slot does not show a head.
     */
    public static EntityType getTypeAt(Inventory inventory, int slot) {
        if (!(GuiHolder.of(inventory).getData() instanceof List<?> shownTypes) || slot < 0 || slot >= shownTypes.size()) {
            return null;
        }
        return (EntityType) shownTypes.get(slot);
    }
}
