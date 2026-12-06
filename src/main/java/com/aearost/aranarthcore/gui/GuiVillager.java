package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Objects;

public class GuiVillager {

    private final Player player;
    private final Inventory initializedGui;

    public GuiVillager(Player player, Villager villager) {
        this.player = player;
        this.initializedGui = initializeGui(player, villager);
    }

    public void openGui() {
        player.closeInventory();
        player.openInventory(initializedGui);
    }

    private Inventory initializeGui(Player player, Villager villager) {
        Inventory gui = GuiHolder.create(player, 9, Lang.getFor(player, "gui.villager.title"));
        Inventory villagerInventory = villager.getInventory();

        ItemStack barrier = new ItemStack(Material.BARRIER);
        ItemMeta barrierMeta = barrier.getItemMeta();
        if (Objects.nonNull(barrierMeta)) {
            barrierMeta.setDisplayName(Lang.getFor(player, "gui.exit"));
        }
        barrier.setItemMeta(barrierMeta);
        gui.setItem(8, barrier);

        for (int i = 0; i < villagerInventory.getContents().length; i++) {
            ItemStack villagerItem = villagerInventory.getContents()[i];
            gui.setItem(i, villagerItem);
        }

        return gui;
    }
}
