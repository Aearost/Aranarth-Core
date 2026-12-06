package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Objects;

public class GuiHomes {

    private final Player player;
    private final Inventory initializedGui;

    public GuiHomes(Player player) {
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
        Location bedSpawn = player.getBedSpawnLocation();
        int guiSize = aranarthPlayer.getHomes().size() + (Objects.nonNull(bedSpawn) ? 1 : 0);
        int maxHomes = AranarthUtils.getMaxHomeNum(player);
        String guiName = Lang.getFor(player, "gui.homes.title", "count", String.valueOf(aranarthPlayer.getHomes().size()), "max", String.valueOf(maxHomes));

        // Size is based on which method is used
        // If the amount is a multiple of 9, use a full row
        if (guiSize % 9 != 0) {
            guiSize = ((int) (double) (guiSize / 9) + 1) * 9;
        }

        Inventory gui = GuiHolder.create(player, guiSize, guiName);

        int slot = 0;

        if (Objects.nonNull(bedSpawn)) {
            ItemStack bedItem = new ItemStack(Material.RED_BED, 1);
            ItemMeta bedMeta = bedItem.getItemMeta();
            bedMeta.setDisplayName(Lang.getFor(player, "gui.homes.bed_spawn"));
            bedItem.setItemMeta(bedMeta);
            gui.setItem(slot++, bedItem);
        }

        for (Home home : aranarthPlayer.getHomes()) {
            ItemStack homeItem = new ItemStack(home.getIcon(), 1);
            ItemMeta homeItemMeta = homeItem.getItemMeta();
            homeItemMeta.setDisplayName(Lang.getFor(player, "gui.homes.home_name", "name", home.getName()));
            homeItem.setItemMeta(homeItemMeta);
            gui.setItem(slot++, homeItem);
        }

        return gui;
    }
}
