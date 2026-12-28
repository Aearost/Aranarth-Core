package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.player.GuiCrateClose;
import com.aearost.aranarthcore.event.player.GuiDominionFoodClose;
import com.aearost.aranarthcore.event.player.GuiEnhancedAranarthiumClose;
import com.aearost.aranarthcore.event.player.GuiFletchingTableClose;
import com.aearost.aranarthcore.event.player.GuiHeadExchangeClose;
import com.aearost.aranarthcore.event.player.GuiPetFoodClose;
import com.aearost.aranarthcore.event.player.GuiPotionAddClose;
import com.aearost.aranarthcore.event.player.GuiQuiverClose;
import com.aearost.aranarthcore.event.player.GuiShulkerClose;
import com.aearost.aranarthcore.event.player.GuiTradeClose;
import com.aearost.aranarthcore.event.player.ShopContainerClose;
import com.aearost.aranarthcore.gui.GuiChatSnapshot;
import com.aearost.aranarthcore.gui.GuiDominionFood;
import com.aearost.aranarthcore.gui.GuiHeadExchange;
import com.aearost.aranarthcore.gui.GuiHolder;
import com.aearost.aranarthcore.gui.GuiShulker;
import com.aearost.aranarthcore.gui.GuiWrench;
import com.aearost.aranarthcore.objects.SpecialistFurnace;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.SpecialistFurnaceUtils;
import com.aearost.aranarthcore.utils.TradeManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;

import java.util.Objects;

/**
 * Centralizes all logic to be called by closing an inventory.
 */
public class InventoryCloseEventListener implements Listener {

    public InventoryCloseEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent e) {
        // Only inventories created by AranarthCore are GUIs, so a chest renamed in an anvil can never reach a handler
        boolean isGui = GuiHolder.isGui(e.getView());
        if (isGui && GuiChatSnapshot.isSnapshotGui(e.getInventory())) {
            GuiChatSnapshot.close(e.getInventory());
            return;
        }
        SpecialistFurnace furnace = SpecialistFurnaceUtils.getFurnace(e.getInventory());
        if (Objects.nonNull(furnace)) {
            SpecialistFurnaceUtils.handleClose(furnace);
            return;
        }
        if (!(e.getPlayer() instanceof Player player)) {
            return;
        }
        if (isGui && e.getView().getType() == InventoryType.CHEST) {
            if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.wrench.title"))) {
                GuiWrench.openBlocks.remove(player.getUniqueId());
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith(Lang.getFor(player, "gui.potions.title_add").split("\\(")[0].trim())) {
                new GuiPotionAddClose().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.quiver.title"))) {
                new GuiQuiverClose().execute(e);
            } else if (GuiShulker.isOpen(e.getView())) {
                new GuiShulkerClose().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith(Lang.getFor(player, "gui.crate.title_vote").split(" - ")[0] + " - ")) {
                new GuiCrateClose().execute(e);
            } else if (GuiDominionFood.isFoodTitle(player, ChatUtils.stripColorFormatting(e.getView().getTitle()))) {
                new GuiDominionFoodClose().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.petfood.title"))) {
                new GuiPetFoodClose().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiHeadExchange.TITLE_KEY))) {
                new GuiHeadExchangeClose().execute(e);
            } else if (TradeManager.isTradeGuiOpen(player)) {
                new GuiTradeClose().execute(e);
            }
        } else if (!isGui && (e.getView().getType() == InventoryType.CHEST || e.getView().getType() == InventoryType.BARREL
                || e.getView().getType() == InventoryType.SHULKER_BOX)) {
            // Shop containers, which are real blocks and never GUIs
            new ShopContainerClose().execute(e, player);
        } else if (e.getView().getType() == InventoryType.ANVIL) {
            // Anvils and crafting tables cannot be given a custom title, so these titles can be trusted
            if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals("Aranarthium Anvil")) {
                new GuiEnhancedAranarthiumClose().execute(e);
            }
        } else if (e.getView().getType() == InventoryType.WORKBENCH) {
            if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals("Fletching Table")) {
                new GuiFletchingTableClose().execute(e);
            }
        }
    }
}
