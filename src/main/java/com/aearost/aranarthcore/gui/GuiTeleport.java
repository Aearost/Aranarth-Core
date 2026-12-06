package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class GuiTeleport {

    private final Player player;
    private final Inventory initializedGui;

    public GuiTeleport(Player player) {
        this.player = player;
        this.initializedGui = initializeGui(player, 0);
    }

    public GuiTeleport(Player player, int pageNum) {
        this.player = player;
        this.initializedGui = initializeGui(player, pageNum);
    }

    public void openGui() {
        player.closeInventory();
        player.openInventory(initializedGui);
    }

    /**
     * Updates an already-open homepad inventory in-place without closing it.
     */
    public void populateInto(Inventory inv) {
        for (int i = 0; i < initializedGui.getSize(); i++) {
            inv.setItem(i, initializedGui.getItem(i));
        }
    }

    private Inventory initializeGui(Player player, int pageNum) {
        List<Home> homes = AranarthUtils.getHomepads();
        int totalHomesOnPage = homes.size();
        int homeNumber = pageNum * 27;

        Inventory gui = GuiHolder.create(player, 36, Lang.getFor(player, "gui.teleport.title"));

        // Initialize Items
        ItemStack previous = new ItemStack(Material.RED_WOOL);
        ItemStack barrier = new ItemStack(Material.BARRIER);
        ItemStack next = new ItemStack(Material.LIME_WOOL);
        ItemStack blank = new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE);

        // Previous
        ItemMeta previousMeta = previous.getItemMeta();
        if (Objects.nonNull(previousMeta)) {
            previousMeta.setDisplayName(Lang.getFor(player, "gui.page_prev"));
            previous.setItemMeta(previousMeta);
        }

        // Barrier
        ItemMeta barrierMeta = barrier.getItemMeta();
        if (Objects.nonNull(barrierMeta)) {
            barrierMeta.setDisplayName(Lang.getFor(player, "gui.exit"));
            barrier.setItemMeta(barrierMeta);
        }

        // Next
        ItemMeta nextMeta = next.getItemMeta();
        if (Objects.nonNull(nextMeta)) {
            nextMeta.setDisplayName(Lang.getFor(player, "gui.page_next"));
            next.setItemMeta(nextMeta);
        }

        // Blank
        ItemMeta blankMeta = blank.getItemMeta();
        if (Objects.nonNull(blankMeta)) {
            blankMeta.setDisplayName(ChatUtils.translateToColor("&f"));
            blank.setItemMeta(blankMeta);
        }

        // Initialize GUI
        gui.setItem(27, previous);
        gui.setItem(28, blank);
        gui.setItem(29, blank);
        gui.setItem(30, blank);
        gui.setItem(31, barrier);
        gui.setItem(32, blank);
        gui.setItem(33, blank);
        gui.setItem(34, blank);
        gui.setItem(35, next);

        for (int i = 0; i < 27; i++) {
            // If the current home being iterated is the last home in the list (none come after)
            if (totalHomesOnPage <= homeNumber) {
                gui.setItem(i, blank);
                continue;
            }
            Home home = homes.get(homeNumber);

            ItemStack homePad = new ItemStack(home.getIcon());
            ItemMeta homeMeta = homePad.getItemMeta();

            List<String> lore = new ArrayList<>();
            lore.add(Lang.getFor(player, "gui.teleport.world", "world", home.getWorldName()));
            lore.add(Lang.getFor(player, "gui.teleport.x", "x", String.valueOf(home.getLocation().getBlockX())));
            lore.add(Lang.getFor(player, "gui.teleport.y", "y", String.valueOf(home.getLocation().getBlockY())));
            lore.add(Lang.getFor(player, "gui.teleport.z", "z", String.valueOf(home.getLocation().getBlockZ())));

            if (Objects.nonNull(homeMeta)) {
                homeMeta.setDisplayName(ChatUtils.translateToColor(home.getName()));
                homeMeta.setLore(lore);
            }
            homePad.setItemMeta(homeMeta);
            gui.setItem(i, homePad);
            homeNumber++;
        }

        return gui;
    }
}
