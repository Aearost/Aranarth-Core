package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiBrewBook;
import com.aearost.aranarthcore.gui.GuiBrewShop;
import com.aearost.aranarthcore.items.brew.BrewRecipe;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.BrewRecipeUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.text.NumberFormat;
import java.util.Objects;

/**
 * Handles clicks inside the Brew Recipe Shop GUI.
 */
public class GuiBrewShopClick {

    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);
        // Only the GUI's own buttons count, never the player's inventory
        if (e.getClickedInventory() != e.getView().getTopInventory()) {
            return;
        }
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        ItemStack clicked = e.getCurrentItem();
        if (Objects.isNull(clicked) || clicked.getType() == Material.AIR) {
            return;
        }

        int slot = e.getSlot();

        // Previous page
        if (slot == 45 && clicked.getType() == Material.RED_WOOL) {
            int currentPage = getCurrentPage(player);
            if (currentPage > 0) {
                new GuiBrewShop(player, currentPage - 1).populateInto(e.getView().getTopInventory());
            }
            return;
        }

        // Next page
        if (slot == 53 && clicked.getType() == Material.LIME_WOOL) {
            int currentPage = getCurrentPage(player);
            new GuiBrewShop(player, currentPage + 1).populateInto(e.getView().getTopInventory());
            return;
        }

        // Back to brew book
        if (slot == 49 && clicked.getType() == Material.BOOK) {
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 1.0f);
            new GuiBrewBook(player, 0).openGui();
            return;
        }

        // Recipe purchase (items are in slots 9-44)
        if (slot >= 9 && slot < 45 && clicked.getType() == Material.POTION) {
            // Find which recipe this is by matching display name
            if (!clicked.hasItemMeta() || !clicked.getItemMeta().hasDisplayName()) {
                return;
            }
            String rawName = ChatUtils.stripColorFormatting(clicked.getItemMeta().getDisplayName()).trim();

            BrewRecipe target = null;
            for (BrewRecipe r : BrewRecipe.values()) {
                if (r.getTier() == BrewRecipe.Tier.COMMON && r.getDisplayName().equalsIgnoreCase(rawName)) {
                    target = r;
                    break;
                }
            }
            if (Objects.isNull(target)) {
                return;
            }

            // Already unlocked
            if (BrewRecipeUtils.isUnlocked(player.getUniqueId(), target)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "brew.already_unlocked", "name", target.getDisplayName())));
                return;
            }

            // Check balance
            AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
            if (ap.getBalance() < target.getPrice()) {
                NumberFormat fmt = NumberFormat.getInstance();
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "brew.not_enough_money", "amount", fmt.format(target.getPrice()))));
                return;
            }

            // Deduct and unlock
            NumberFormat fmt = NumberFormat.getInstance();
            ap.setBalance(ap.getBalance() - target.getPrice());
            AranarthUtils.setPlayer(player.getUniqueId(), ap);
            PersistenceUtils.saveAranarthPlayerImmediately(player.getUniqueId());
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishBalanceAdjust(player.getUniqueId(), -target.getPrice());
            }
            BrewRecipeUtils.unlock(player.getUniqueId(), target.getId());

            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "brew.recipe_unlocked", "recipe", target.getDisplayName())));
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "brew.use_brewbook")));

            player.closeInventory();
        }
    }

    private int getCurrentPage(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        return aranarthPlayer.getCurrentGuiPageNum();
    }
}
