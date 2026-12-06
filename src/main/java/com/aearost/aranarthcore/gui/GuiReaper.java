package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.text.NumberFormat;
import java.util.Arrays;
import java.util.Objects;

/**
 * Displays a player's Reaper Inventory - the items lost on their last death.
 */
public class GuiReaper {

    public static final String TITLE_KEY = "gui.reaper.title";

    private final Inventory inventory;

    public GuiReaper(Player player, ItemStack[] drops, double cost, long deathTime, Location deathLocation, boolean deathLocationKnown,
            String[] record) {
        this.inventory = initializeGui(player, drops, cost, deathTime, deathLocation, deathLocationKnown, record);
    }

    private Inventory initializeGui(Player player, ItemStack[] drops, double cost, long deathTime, Location deathLocation, boolean deathLocationKnown,
            String[] record) {
        Inventory inv = GuiHolder.create(player, 54, Lang.getFor(player, TITLE_KEY));
        // The click handler only ever uses this server-side copy, never what the GUI displays
        ItemStack[] dropsCopy = new ItemStack[drops.length];
        for (int i = 0; i < drops.length; i++) {
            dropsCopy[i] = Objects.isNull(drops[i]) ? null : drops[i].clone();
        }
        GuiHolder.of(inv).setData(new ReaperState(dropsCopy, cost, deathLocation.clone(), deathLocationKnown, deathTime, record.clone()));

        // Display the drop items
        int displaySlots = Math.min(drops.length, 45);
        for (int i = 0; i < displaySlots; i++) {
            if (Objects.nonNull(drops[i])) {
                inv.setItem(i, drops[i].clone());
            }
        }

        // Bottom row filler
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta paneMeta = pane.getItemMeta();
        paneMeta.setDisplayName(ChatUtils.translateToColor("&r"));
        pane.setItemMeta(paneMeta);
        for (int i = 45; i < 54; i++) {
            inv.setItem(i, pane);
        }

        // Purchase button (slot 49)
        NumberFormat nf = NumberFormat.getNumberInstance();
        long hoursLeft = getHoursRemaining(deathTime);
        ItemStack purchase = new ItemStack(Material.LIME_CONCRETE);
        ItemMeta purchaseMeta = purchase.getItemMeta();
        purchaseMeta.setDisplayName(Lang.getFor(player, "gui.reaper.recover"));
        purchaseMeta.setLore(Arrays.asList(
                Lang.getFor(player, "gui.reaper_cost", "cost", nf.format((long) cost)),
                Lang.getFor(player, hoursLeft == 1 ? "gui.reaper_expires_one" : "gui.reaper_expires_many", "hours", hoursLeft)
        ));
        purchase.setItemMeta(purchaseMeta);
        inv.setItem(49, purchase);

        // Drop to death location button (slot 47)
        ItemStack dropButton = new ItemStack(Material.RED_CONCRETE);
        ItemMeta dropMeta = dropButton.getItemMeta();
        dropMeta.setDisplayName(Lang.getFor(player, "gui.reaper.drop"));
        String worldName = Objects.nonNull(deathLocation.getWorld()) ? deathLocation.getWorld().getName() : "world";
        int dx = deathLocation.getBlockX();
        int dy = deathLocation.getBlockY();
        int dz = deathLocation.getBlockZ();
        dropMeta.setLore(Arrays.asList(
                Lang.getFor(player, "gui.reaper_drop_lore1"),
                Lang.getFor(player, "gui.reaper_drop_lore2"),
                Lang.getFor(player, "gui.reaper_location", "world", worldName, "x", dx, "y", dy, "z", dz),
                ChatUtils.translateToColor("&0world:" + worldName + " x:" + deathLocation.getX() + " y:" + deathLocation.getY() + " z:" + deathLocation.getZ())
        ));
        dropButton.setItemMeta(dropMeta);
        inv.setItem(47, dropButton);

        // Close button (slot 45)
        ItemStack close = new ItemStack(Material.BARRIER);
        ItemMeta closeMeta = close.getItemMeta();
        closeMeta.setDisplayName(Lang.getFor(player, "gui.reaper.exit"));
        close.setItemMeta(closeMeta);
        inv.setItem(45, close);

        return inv;
    }

    private long getHoursRemaining(long deathTime) {
        long expiryTime = deathTime + (24L * 60 * 60 * 1000);
        long millisLeft = expiryTime - System.currentTimeMillis();
        return Math.max(1, millisLeft / (1000 * 60 * 60));
    }

    public void openGui(Player player) {
        player.openInventory(inventory);
    }

    /**
     * The Reaper Inventory as it was loaded when the GUI was opened.
     */
    public record ReaperState(ItemStack[] drops, double cost, Location deathLocation, boolean deathLocationKnown, long deathTime,
            String[] record) {
    }
}
