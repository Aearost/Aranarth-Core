package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Objects;

public class GuiWarps {

    private final Player player;
    private final Inventory initializedGui;

    public GuiWarps(Player player) {
        this.player = player;
        this.initializedGui = initializeGui(player);
    }

    public void openGui() {
        player.closeInventory();
        if (Objects.nonNull(initializedGui)) {
            player.openInventory(initializedGui);
        }
    }

    private Inventory initializeGui(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        Inventory gui = null;
        int guiSize = AranarthUtils.getWarps().size();
        String guiName = Lang.getFor(player, "gui.warps.title");

        // Size is based on which method is used
        // If the amount is a multiple of 9, use a full row
        if (guiSize % 9 != 0) {
            guiSize = ((int) (double) (guiSize / 9) + 1) * 9;
        }

        gui = GuiHolder.create(player, guiSize, guiName);

        for (Home warp : AranarthUtils.getWarps()) {
            ItemStack homeItem = new ItemStack(warp.getIcon(), 1);
            ItemMeta homeItemMeta = homeItem.getItemMeta();
            homeItemMeta.setDisplayName(Lang.getFor(player, "gui.warps.warp_name", "name", warp.getName()));
            homeItem.setItemMeta(homeItemMeta);
            gui.addItem(homeItem);
        }

        return gui;
    }
}
