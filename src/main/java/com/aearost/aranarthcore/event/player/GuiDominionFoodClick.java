package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.gui.GuiDominionFood;
import com.aearost.aranarthcore.items.pastry.Pastry;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Handles preventing non-food items from being added to and from the Dominion Food inventory.
 */
public class GuiDominionFoodClick {

    public void execute(InventoryClickEvent e) {
        Player player = (Player) e.getWhoClicked();
        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());

        // Handle navigation row for multi-page food GUIs (ranks 3-5)
        if (Objects.nonNull(dominion) && dominion.getDominionLevel() >= 3
                && Objects.nonNull(e.getClickedInventory())
                && e.getClickedInventory().getType() != InventoryType.PLAYER) {
            int slot = e.getSlot();
            if (slot >= GuiDominionFood.FOOD_SLOTS_PER_PAGE) {
                e.setCancelled(true);
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                int currentPage = aranarthPlayer.getCurrentGuiPageNum();
                int totalPages = GuiDominionFood.getTotalPages(dominion.getDominionLevel());

                if (slot == 45) { // Previous
                    int newPage = (currentPage - 1 + totalPages) % totalPages;
                    saveCurrentPageToDb(player, dominion, currentPage, e.getClickedInventory());
                    aranarthPlayer.setCurrentGuiPageNum(newPage);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    GuiDominionFood.populatePage(e.getClickedInventory(), dominion, newPage);
                    int totalPowerPrev = DominionUtils.getTotalFoodPower(dominion);
                    e.getView().setTitle(GuiDominionFood.buildFoodTitle(player, dominion, totalPowerPrev));
                    player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
                } else if (slot == 49) { // Exit
                    player.closeInventory();
                    player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
                } else if (slot == 53) { // Next
                    int newPage = (currentPage + 1) % totalPages;
                    saveCurrentPageToDb(player, dominion, currentPage, e.getClickedInventory());
                    aranarthPlayer.setCurrentGuiPageNum(newPage);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    GuiDominionFood.populatePage(e.getClickedInventory(), dominion, newPage);
                    int totalPowerNext = DominionUtils.getTotalFoodPower(dominion);
                    e.getView().setTitle(GuiDominionFood.buildFoodTitle(player, dominion, totalPowerNext));
                    player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
                }
                return;
            }
        }

        if (Objects.nonNull(e.getClickedInventory())) {
            if (e.getClickedInventory().getType() == InventoryType.PLAYER) {
                if (Objects.nonNull(e.getCurrentItem()) && !isEligibleFoodItem(e.getCurrentItem())) {
                    e.setCancelled(true);
                }
            } else {
                if (e.getAction() == InventoryAction.HOTBAR_SWAP) {
                    ItemStack hotbarItem = e.getView().getBottomInventory().getItem(e.getHotbarButton());
                    if (Objects.nonNull(hotbarItem) && !isEligibleFoodItem(hotbarItem)) {
                        e.setCancelled(true);
                    }
                }
            }
        }

        if (!e.isCancelled()) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            int currentPage = aranarthPlayer.getCurrentGuiPageNum();
            Inventory top = e.getView().getTopInventory();
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                if (player.getOpenInventory().getTopInventory().equals(top)) {
                    int totalPower = GuiDominionFood.calculatePowerFromOpenGui(dominion, top, currentPage);
                    e.getView().setTitle(GuiDominionFood.buildFoodTitle(player, dominion, totalPower));
                }
            });
        }
    }

    /**
     * Saves the current page's items from the open inventory into the dominion food array and persists it.
     * Used when navigating pages without closing the inventory.
     */
    private void saveCurrentPageToDb(Player player, Dominion dominion, int currentPage, Inventory inv) {
        int foodOffset = currentPage * GuiDominionFood.FOOD_SLOTS_PER_PAGE;
        ItemStack[] food = dominion.getFood();
        for (int i = 0; i < GuiDominionFood.FOOD_SLOTS_PER_PAGE && foodOffset + i < food.length; i++) {
            food[foodOffset + i] = inv.getItem(i);
        }
        dominion.setFood(food);
        DominionUtils.updateDominion(dominion);
    }

    /**
     * Determines if the item is an eligible food item.
     *
     * @param item The food item.
     * @return Confirmation if the item is an eligible food item.
     */
    public boolean isEligibleFoodItem(ItemStack item) {
        // Produce and pastries share their base with vanilla foods, such as every pastry being a Pumpkin Pie underneath
        if (Objects.nonNull(Produce.getType(item)) || Objects.nonNull(Pastry.getType(item))) {
            return false;
        }
        Material type = item.getType();
        return type == Material.ENCHANTED_GOLDEN_APPLE || type == Material.CAKE || type == Material.HAY_BLOCK
                || type == Material.RABBIT_STEW || type == Material.MUSHROOM_STEW || type == Material.BEETROOT_SOUP
                || type == Material.GOLDEN_APPLE || type == Material.COOKED_PORKCHOP || type == Material.COOKED_MUTTON
                || type == Material.COOKED_BEEF || type == Material.COOKED_CHICKEN || type == Material.COOKED_RABBIT
                || type == Material.COOKED_COD || type == Material.COOKED_SALMON || type == Material.PUMPKIN_PIE
                || type == Material.DRIED_KELP_BLOCK || type == Material.BREAD || type == Material.APPLE
                || type == Material.GOLDEN_CARROT || type == Material.PORKCHOP || type == Material.MUTTON
                || type == Material.BEEF || type == Material.CHICKEN || type == Material.RABBIT
                || type == Material.COD || type == Material.SALMON || type == Material.POISONOUS_POTATO
                || type == Material.WHEAT || type == Material.BEETROOT || type == Material.BAKED_POTATO
                || type == Material.CARROT || type == Material.POTATO || type == Material.DRIED_KELP
                || type == Material.MELON_SLICE || type == Material.SWEET_BERRIES || type == Material.GLOW_BERRIES
                || type == Material.CHORUS_FRUIT || type == Material.COOKIE;
    }
}
