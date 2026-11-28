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

public class GuiDelhome {

    private final Player player;
    private final Inventory initializedGui;

    public GuiDelhome(Player player) {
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
        int guiSize = aranarthPlayer.getHomes().size();
        String guiName = Lang.getFor(player, "gui.delhome.title");

        if (guiSize % 9 != 0) {
            guiSize = ((int) (double) (guiSize / 9) + 1) * 9;
        }

        Inventory gui = GuiHolder.create(player, guiSize, guiName);

        for (Home home : aranarthPlayer.getHomes()) {
            ItemStack homeItem = new ItemStack(home.getIcon(), 1);
            ItemMeta homeItemMeta = homeItem.getItemMeta();
            homeItemMeta.setDisplayName(Lang.getFor(player, "gui.delhome.home_name", "name", home.getName()));
            homeItem.setItemMeta(homeItemMeta);
            gui.addItem(homeItem);
        }

        return gui;
    }
}
