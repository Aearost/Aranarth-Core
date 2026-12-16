package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.objects.RandomItem;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Displays the Randomizer Preview GUI, which lets the player see how a randomizer pattern would look when placed.
 */
public class GuiRandomizerPreview {

    public static final String TITLE_KEY = "gui.randomizer.preview_title";
    public static final int BACK_SLOT = 49;
    /** The top five rows, filled with the pattern's items. */
    private static final int PREVIEW_SLOTS = 45;
    private static final int SIZE = 54;

    private final Player player;
    private final Inventory gui;

    /**
     * Creates the GUI for the given player, laying out the pattern's items in a new random order.
     *
     * @param player The player viewing the GUI.
     * @param randomItems The items of the pattern to preview.
     */
    public GuiRandomizerPreview(Player player, List<RandomItem> randomItems) {
        this.player = player;
        this.gui = initializeGui(randomItems);
    }

    /**
     * Opens the GUI for the player.
     */
    public void openGui() {
        player.closeInventory();
        player.openInventory(gui);
    }

    private Inventory initializeGui(List<RandomItem> randomItems) {
        Inventory inventory = GuiHolder.create(player, SIZE, Lang.getFor(player, TITLE_KEY));

        List<ItemStack> previewItems = buildPreviewItems(randomItems);
        for (int slot = 0; slot < previewItems.size(); slot++) {
            inventory.setItem(slot, previewItems.get(slot));
        }

        ItemStack blank = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta blankMeta = blank.getItemMeta();
        if (Objects.nonNull(blankMeta)) {
            blankMeta.setDisplayName(ChatUtils.translateToColor("&f"));
            blank.setItemMeta(blankMeta);
        }
        for (int slot = PREVIEW_SLOTS; slot < SIZE; slot++) {
            inventory.setItem(slot, blank);
        }

        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        if (Objects.nonNull(backMeta)) {
            backMeta.setDisplayName(Lang.getFor(player, "gui.back_red"));
            back.setItemMeta(backMeta);
        }
        inventory.setItem(BACK_SLOT, back);
        return inventory;
    }

    /**
     * Splits the preview slots between the pattern's items by their percentages, giving every item at least one slot,
     * then shuffles them.
     *
     * @param randomItems The items of the pattern.
     * @return One item per preview slot, in a random order.
     */
    private List<ItemStack> buildPreviewItems(List<RandomItem> randomItems) {
        int itemCount = randomItems.size();
        int[] counts = new int[itemCount];
        double[] remainders = new double[itemCount];
        int assigned = 0;
        for (int i = 0; i < itemCount; i++) {
            double exact = randomItems.get(i).getPercentage() * PREVIEW_SLOTS / 100.0;
            counts[i] = Math.max(1, (int) exact);
            remainders[i] = exact - (int) exact;
            assigned += counts[i];
        }

        // Gives the leftover slots to the items closest to earning another one
        while (assigned < PREVIEW_SLOTS) {
            int best = 0;
            for (int i = 1; i < itemCount; i++) {
                if (remainders[i] > remainders[best]) {
                    best = i;
                }
            }
            counts[best]++;
            remainders[best] = -1;
            assigned++;
        }

        // Rare items bumped up to one slot can overfill the preview, so the most common items give slots back
        while (assigned > PREVIEW_SLOTS) {
            int largest = 0;
            for (int i = 1; i < itemCount; i++) {
                if (counts[i] > counts[largest]) {
                    largest = i;
                }
            }
            counts[largest]--;
            assigned--;
        }

        List<ItemStack> previewItems = new ArrayList<>();
        for (int i = 0; i < itemCount; i++) {
            ItemStack displayItem = buildDisplayItem(randomItems.get(i));
            for (int j = 0; j < counts[i]; j++) {
                previewItems.add(displayItem.clone());
            }
        }
        Collections.shuffle(previewItems);
        return previewItems;
    }

    private ItemStack buildDisplayItem(RandomItem randomItem) {
        ItemStack displayItem = new ItemStack(randomItem.getItem().getType(), 1);
        ItemMeta meta = displayItem.getItemMeta();
        if (Objects.isNull(meta)) {
            return displayItem;
        }

        meta.setLore(List.of(Lang.getFor(player, "gui.randomizer.preview_chance", "percent", randomItem.getPercentage())));
        displayItem.setItemMeta(meta);
        return displayItem;
    }
}
