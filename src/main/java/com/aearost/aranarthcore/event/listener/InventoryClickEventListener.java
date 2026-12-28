package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.block.BannerExtendPatternLimit;
import com.aearost.aranarthcore.event.mob.GuiVillagerClick;
import com.aearost.aranarthcore.event.player.AranarthiumArmourCraft;
import com.aearost.aranarthcore.event.player.DoubleBrewingBonus;
import com.aearost.aranarthcore.event.player.FletchingTableCraft;
import com.aearost.aranarthcore.event.player.GuiAranarthClick;
import com.aearost.aranarthcore.event.player.GuiBlacklistClick;
import com.aearost.aranarthcore.event.player.GuiBlacklistEditorClick;
import com.aearost.aranarthcore.event.player.GuiBlacklistSelectClick;
import com.aearost.aranarthcore.event.player.GuiBrewBookClick;
import com.aearost.aranarthcore.event.player.GuiBrewShopClick;
import com.aearost.aranarthcore.event.player.GuiChatGameStatsClick;
import com.aearost.aranarthcore.event.player.GuiCompressorClick;
import com.aearost.aranarthcore.event.player.GuiCrateClick;
import com.aearost.aranarthcore.event.player.GuiCreativeItemsClick;
import com.aearost.aranarthcore.event.player.GuiDefenderAreaSelectClick;
import com.aearost.aranarthcore.event.player.GuiDefenderManageClick;
import com.aearost.aranarthcore.event.player.GuiDefendersClick;
import com.aearost.aranarthcore.event.player.GuiDelhomeClick;
import com.aearost.aranarthcore.event.player.GuiDominionFlagSelectClick;
import com.aearost.aranarthcore.event.player.GuiDominionFoodClick;
import com.aearost.aranarthcore.event.player.GuiDominionMembersClick;
import com.aearost.aranarthcore.event.player.GuiDominionPermissionsClick;
import com.aearost.aranarthcore.event.player.GuiDominionPlayerPermissionsClick;
import com.aearost.aranarthcore.event.player.GuiDominionRegionsClick;
import com.aearost.aranarthcore.event.player.GuiDominionResourceFiltersClick;
import com.aearost.aranarthcore.event.player.GuiDominionResourcesClick;
import com.aearost.aranarthcore.event.player.GuiDominionResourcesPreviewClick;
import com.aearost.aranarthcore.event.player.GuiHeadExchangeClick;
import com.aearost.aranarthcore.event.player.GuiHeadSellClick;
import com.aearost.aranarthcore.event.player.GuiHeadsAdminClick;
import com.aearost.aranarthcore.event.player.GuiHomepadClick;
import com.aearost.aranarthcore.event.player.GuiHomesClick;
import com.aearost.aranarthcore.event.player.GuiJobsClick;
import com.aearost.aranarthcore.event.player.GuiJobsJoinClick;
import com.aearost.aranarthcore.event.player.GuiJobsLeaveClick;
import com.aearost.aranarthcore.event.player.GuiJobsStatsClick;
import com.aearost.aranarthcore.event.player.GuiLoginStreakClick;
import com.aearost.aranarthcore.event.player.GuiMarketValueClick;
import com.aearost.aranarthcore.event.player.GuiMcstatsClick;
import com.aearost.aranarthcore.event.player.GuiMctopClick;
import com.aearost.aranarthcore.event.player.GuiOutpostsClick;
import com.aearost.aranarthcore.event.player.GuiPetFoodClick;
import com.aearost.aranarthcore.event.player.GuiPotionAdd;
import com.aearost.aranarthcore.event.player.GuiPotionListPreventRemoval;
import com.aearost.aranarthcore.event.player.GuiPotionPreventNonPotionAdd;
import com.aearost.aranarthcore.event.player.GuiPotionRemove;
import com.aearost.aranarthcore.event.player.GuiPrefixClick;
import com.aearost.aranarthcore.event.player.GuiQuestsClick;
import com.aearost.aranarthcore.event.player.GuiQuiverClick;
import com.aearost.aranarthcore.event.player.GuiRandomizerClick;
import com.aearost.aranarthcore.event.player.GuiRandomizerPreviewClick;
import com.aearost.aranarthcore.event.player.GuiRankBoostClick;
import com.aearost.aranarthcore.event.player.GuiRanksClick;
import com.aearost.aranarthcore.event.player.GuiRankupClick;
import com.aearost.aranarthcore.event.player.GuiReaperClick;
import com.aearost.aranarthcore.event.player.GuiRecipeViewClick;
import com.aearost.aranarthcore.event.player.GuiRecipesClick;
import com.aearost.aranarthcore.event.player.GuiRelicsClick;
import com.aearost.aranarthcore.event.player.GuiShopLocationClick;
import com.aearost.aranarthcore.event.player.GuiShulkerPreventDrop;
import com.aearost.aranarthcore.event.player.GuiSitColorClick;
import com.aearost.aranarthcore.event.player.GuiSoundsClick;
import com.aearost.aranarthcore.event.player.GuiSpecialistFurnaceClick;
import com.aearost.aranarthcore.event.player.GuiStoreClick;
import com.aearost.aranarthcore.event.player.GuiTablesClick;
import com.aearost.aranarthcore.event.player.GuiToggleClick;
import com.aearost.aranarthcore.event.player.GuiTopDeathsClick;
import com.aearost.aranarthcore.event.player.GuiTopGuessesClick;
import com.aearost.aranarthcore.event.player.GuiTopKillsClick;
import com.aearost.aranarthcore.event.player.GuiTradeClick;
import com.aearost.aranarthcore.event.player.GuiTreesClick;
import com.aearost.aranarthcore.event.player.GuiVoteShopClick;
import com.aearost.aranarthcore.event.player.GuiVoteShopPurchaseClick;
import com.aearost.aranarthcore.event.player.GuiVoteTopClick;
import com.aearost.aranarthcore.event.player.GuiWarpClick;
import com.aearost.aranarthcore.event.player.GuiWrenchClick;
import com.aearost.aranarthcore.event.player.OrderChaosPotionBrewingPrevent;
import com.aearost.aranarthcore.event.player.ShulkerPreventSlotSwitch;
import com.aearost.aranarthcore.gui.GuiAranarth;
import com.aearost.aranarthcore.gui.GuiChatSnapshot;
import com.aearost.aranarthcore.gui.GuiCreativeItems;
import com.aearost.aranarthcore.gui.GuiDefenderAreaSelect;
import com.aearost.aranarthcore.gui.GuiDominionFlagSelect;
import com.aearost.aranarthcore.gui.GuiDominionFood;
import com.aearost.aranarthcore.gui.GuiDominionPermissions;
import com.aearost.aranarthcore.gui.GuiDominionPlayerPermissions;
import com.aearost.aranarthcore.gui.GuiDominionRegions;
import com.aearost.aranarthcore.gui.GuiDominionResourceFilters;
import com.aearost.aranarthcore.gui.GuiDominionResources;
import com.aearost.aranarthcore.gui.GuiDominionResourcesPreview;
import com.aearost.aranarthcore.gui.GuiHeadExchange;
import com.aearost.aranarthcore.gui.GuiHeadSell;
import com.aearost.aranarthcore.gui.GuiHeads;
import com.aearost.aranarthcore.gui.GuiHolder;
import com.aearost.aranarthcore.gui.GuiMarketValue;
import com.aearost.aranarthcore.gui.GuiMcstats;
import com.aearost.aranarthcore.gui.GuiRandomizer;
import com.aearost.aranarthcore.gui.GuiRandomizerPreview;
import com.aearost.aranarthcore.gui.GuiRecipeView;
import com.aearost.aranarthcore.gui.GuiRecipes;
import com.aearost.aranarthcore.gui.GuiRelics;
import com.aearost.aranarthcore.gui.GuiShulker;
import com.aearost.aranarthcore.gui.GuiUser;
import com.aearost.aranarthcore.gui.GuiVoteTop;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.objects.SpecialistFurnace;
import com.aearost.aranarthcore.utils.AfkUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.ProduceTradeUtils;
import com.aearost.aranarthcore.utils.RelicTwinUtils;
import com.aearost.aranarthcore.utils.TradeManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.HopperMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

/**
 * Centralizes all logic to be called by clicking in an inventory.
 */
public class InventoryClickEventListener implements Listener {

    public InventoryClickEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Prevents hopper minecarts from draining locked containers.
     */
    @EventHandler(ignoreCancelled = true)
    public void onHopperMinecartPull(InventoryMoveItemEvent e) {
        if (!(e.getDestination().getHolder() instanceof HopperMinecart)) {
            return;
        }
        Location sourceLocation = e.getSource().getLocation();
        if (Objects.nonNull(sourceLocation) && Objects.nonNull(AranarthUtils.getLockedContainerAtBlock(sourceLocation.getBlock()))) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents hoppers from extracting double brew copies before the player can pick them up.
     */
    @EventHandler
    public void onInventoryMove(InventoryMoveItemEvent e) {
        if (DoubleBrewingBonus.activeCopyLocations.isEmpty()) {
            return;
        }
        if (!(e.getSource() instanceof BrewerInventory brewer)) {
            return;
        }
        Location loc = brewer.getLocation();
        if (Objects.nonNull(loc) && DoubleBrewingBonus.activeCopyLocations.contains(loc)) {
            if (e.getItem().hasItemMeta()) {
                ItemMeta meta = e.getItem().getItemMeta();
                if (meta.getPersistentDataContainer().has(CustomKeys.BREWING_COPY, PersistentDataType.BYTE)) {
                    e.setCancelled(true);
                }
            }
        }
    }

    /**
     * Drags skip every click handler, so they could place items into slots that the GUI would never
     * accept from a click.
     */
    @EventHandler
    public void onInventoryDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player player) {
            // The Blue Spirit's wielded sword never leaves the hand with the components of the pair
            MaskRelicUtils.handleInventoryClick(player);
        }
        RelicTwinUtils.handleInventoryDrag(e);
        if (e.isCancelled()) {
            return;
        }
        if (e.getView().getTopInventory() instanceof MerchantInventory merchant) {
            ProduceTradeUtils.refreshPaymentLater(merchant);
        }
        GuiHolder holder = GuiHolder.of(e.getView().getTopInventory());
        if (Objects.isNull(holder) || holder.isDragAllowed()) {
            return;
        }
        if (holder.getData() instanceof SpecialistFurnace) {
            new GuiSpecialistFurnaceClick().execute(e);
            return;
        }
        int topSize = e.getView().getTopInventory().getSize();
        for (int rawSlot : e.getRawSlots()) {
            if (rawSlot < topSize) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        // Only inventories created by AranarthCore are GUIs, so a chest renamed in an anvil can never reach a handler
        boolean isGui = GuiHolder.isGui(e.getView());
        // Chat snapshot GUIs are purely view-only
        if (isGui && GuiChatSnapshot.isSnapshotGui(e.getView().getTopInventory())) {
            e.setCancelled(true);
            if (e.getWhoClicked() instanceof Player snapshotViewer) {
                AfkUtils.registerActivity(snapshotViewer);
            }
            return;
        }
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        // Done first so GUI clicks that return early still count as activity
        AfkUtils.registerActivity(player);
        // The Blue Spirit's wielded sword never leaves the hand with the components of the pair
        MaskRelicUtils.handleInventoryClick(player);
        // A relic twin can never be moved, so no other handler may see a click on one
        if (RelicTwinUtils.handleInventoryClick(e)) {
            return;
        }
        if (isGui && e.getView().getType() == InventoryType.CHEST) {
            if (GuiHolder.of(e.getView().getTopInventory()).getData() instanceof SpecialistFurnace) {
                new GuiSpecialistFurnaceClick().execute(e);
            } else if (GuiHolder.of(e.getView().getTopInventory()).getData() instanceof GuiUser.HubData hubData) {
                GuiUser.handleClick(e, hubData);
            } else if (GuiHolder.of(e.getView().getTopInventory()).getData() instanceof GuiRelics.Screen) {
                new GuiRelicsClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.wrench.title"))) {
                new GuiWrenchClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.teleport.title"))) {
                new GuiHomepadClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.blacklistselect.title_clear"))
                    || ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.blacklistselect.title_select"))) {
                new GuiBlacklistSelectClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith(Lang.getFor(player, "gui.blacklisteditor.title_prefix"))
                    && e.getView().getTopInventory().getSize() == 54) {
                new GuiBlacklistEditorClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.blacklist.title"))) {
                new GuiBlacklistClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.villager.title"))) {
                new GuiVillagerClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.quiver.title"))
                    || ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.quiver.title_select"))) {
                new GuiQuiverClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith(Lang.getFor(player, "gui.potions.title_view").split("\\(")[0].trim())
                    ||
                    ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith(Lang.getFor(player, "gui.potions.title_remove").split("\\(")[0].trim())) {
                new GuiPotionRemove().execute(e);
                new GuiPotionListPreventRemoval().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith(Lang.getFor(player, "gui.potions.title_add").split("\\(")[0].trim())) {
                new GuiPotionPreventNonPotionAdd().execute(e);
                new GuiPotionAdd().execute(e);
            } else if (GuiShulker.isOpen(e.getView())) {
                new GuiShulkerPreventDrop().execute(e);
                new ShulkerPreventSlotSwitch().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiAranarth.TITLE_KEY))) {
                new GuiAranarthClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiRecipes.TITLE_KEY))) {
                new GuiRecipesClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiRecipeView.TITLE_KEY))) {
                new GuiRecipeViewClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiCreativeItems.TITLE_KEY))) {
                new GuiCreativeItemsClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.ranks.title"))) {
                new GuiRanksClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.rankup.title"))) {
                new GuiRankupClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith(Lang.getFor(player, "gui.homes.title").split("\\(")[0].trim())) {
                new GuiHomesClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.delhome.title"))) {
                new GuiDelhomeClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.warps.title"))) {
                new GuiWarpClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.tables.title"))) {
                new GuiTablesClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith(Lang.getFor(player, "gui.store.title_main").split(" - ")[0] + " - ")) {
                new GuiStoreClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith(Lang.getFor(player, "gui.compressor.title"))) {
                new GuiCompressorClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiRandomizer.TITLE_KEY))) {
                new GuiRandomizerClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiRandomizerPreview.TITLE_KEY))) {
                new GuiRandomizerPreviewClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith(Lang.getFor(player, "gui.crate.title_vote").split(" - ")[0] + " - ")) {
                new GuiCrateClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.shoplocation.title"))) {
                new GuiShopLocationClick().execute(e);
            } else if (GuiDominionFood.isFoodTitle(player, ChatUtils.stripColorFormatting(e.getView().getTitle()))) {
                new GuiDominionFoodClick().execute(e);
            } else if (GuiHolder.of(e.getView().getTopInventory()).getData() instanceof GuiDominionResourceFilters.Screen) {
                new GuiDominionResourceFiltersClick().execute(e);
            } else if (GuiDominionResources.isResourcesTitle(player, ChatUtils.stripColorFormatting(e.getView().getTitle()))) {
                new GuiDominionResourcesClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).endsWith(Lang.getFor(player, GuiDominionResourcesPreview.TITLE_SUFFIX_KEY))) {
                new GuiDominionResourcesPreviewClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiDominionFlagSelect.TITLE_MOB_SPAWNING_KEY))
                    || ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiDominionFlagSelect.TITLE_PVP_KEY))
                    || ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiDominionFlagSelect.TITLE_BENDING_KEY))
                    || ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiDominionFlagSelect.TITLE_EXPLOSIONS_KEY))) {
                new GuiDominionFlagSelectClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiDominionPermissions.HUB_TITLE_KEY))
                    || GuiHolder.of(e.getView().getTopInventory()).getData() instanceof GuiDominionPermissions.RankScreen) {
                new GuiDominionPermissionsClick().execute(e);
            } else if (GuiHolder.of(e.getView().getTopInventory()).getData() instanceof GuiDominionPlayerPermissions.Screen) {
                new GuiDominionPlayerPermissionsClick().execute(e);
            } else if (GuiHolder.of(e.getView().getTopInventory()).getData() instanceof GuiDominionRegions.Screen) {
                new GuiDominionRegionsClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiDefenderAreaSelect.TITLE_KEY))) {
                new GuiDefenderAreaSelectClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.defendermanage.title"))) {
                new GuiDefenderManageClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith(
                    Lang.getFor(player, "gui.defenders.title").split("\\(")[0].trim() + " (")) {
                new GuiDefendersClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.outposts.title"))) {
                new GuiOutpostsClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.dominionmembers.title"))) {
                new GuiDominionMembersClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.brewbook.title"))) {
                new GuiBrewBookClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.brewshop.title"))) {
                new GuiBrewShopClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.voteshop.title"))) {
                new GuiVoteShopClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.voteshoppurchase.title"))) {
                new GuiVoteShopPurchaseClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.topdeaths.title"))) {
                new GuiTopDeathsClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.topkills.title"))) {
                new GuiTopKillsClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.topguesses.title"))) {
                new GuiTopGuessesClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.chatgamestats.title"))) {
                new GuiChatGameStatsClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.quests.title"))) {
                new GuiQuestsClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.jobs.title"))) {
                new GuiJobsClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.jobsjoin.title"))) {
                new GuiJobsJoinClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.jobsstats.title"))) {
                new GuiJobsStatsClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.jobsleave.title"))) {
                new GuiJobsLeaveClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(
                    ChatUtils.stripColorFormatting(Lang.getFor(player, "gui.loginstreak.title")))) {
                new GuiLoginStreakClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.toggle.title"))) {
                new GuiToggleClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.trees.title"))) {
                new GuiTreesClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.rankboost.title"))) {
                new GuiRankBoostClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.sitcolor.title"))) {
                new GuiSitColorClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.prefix.title"))) {
                new GuiPrefixClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.sounds.title"))) {
                new GuiSoundsClick().execute(e);
            } else if (GuiVoteTop.isVoteTopTitle(player, ChatUtils.stripColorFormatting(e.getView().getTitle()))) {
                new GuiVoteTopClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).startsWith("Top ")
                    && !ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.topkills.title"))
                    && !ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.topdeaths.title"))
                    && !ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.topguesses.title"))) {
                new GuiMctopClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.petfood.title"))) {
                new GuiPetFoodClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiHeadExchange.TITLE_KEY))) {
                new GuiHeadExchangeClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiHeadSell.TITLE_KEY))) {
                new GuiHeadSellClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiHeads.ADMIN_TITLE_KEY))) {
                new GuiHeadsAdminClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiMarketValue.TITLE_KEY))) {
                new GuiMarketValueClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, GuiMcstats.TITLE_SELF_KEY))
                    || ChatUtils.stripColorFormatting(e.getView().getTitle()).endsWith(Lang.getFor(player, GuiMcstats.TITLE_SUFFIX_KEY))) {
                new GuiMcstatsClick().execute(e);
            } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals(Lang.getFor(player, "gui.reaper.title"))) {
                new GuiReaperClick().execute(e);
            } else if (TradeManager.isTradeGuiOpen(player)) {
                new GuiTradeClick().execute(e);
            }
        } else if (e.getView().getTopInventory() instanceof MerchantInventory merchant) {
            ProduceTradeUtils.onMerchantClick(e, merchant);
        } else if (e.getView().getType() != InventoryType.CHEST) {
            if (Objects.nonNull(e.getClickedInventory())) {
                if (e.getView().getType() == InventoryType.ANVIL || e.getView().getType() == InventoryType.SMITHING) {
                    new AranarthiumArmourCraft().execute(e);
                } else if (e.getClickedInventory().getType() == InventoryType.LOOM) {
                    new BannerExtendPatternLimit().execute(e);
                } else if (ChatUtils.stripColorFormatting(e.getView().getTitle()).equals("Fletching Table")) {
                    new FletchingTableCraft().execute(e);
                } else if (e.getView().getType() == InventoryType.BREWING) {
                    new OrderChaosPotionBrewingPrevent().execute(e);
                    new DoubleBrewingBonus().execute(e);
                }
            }
        }

//        new QuiverSwitchSlots().execute(e);
    }
}
