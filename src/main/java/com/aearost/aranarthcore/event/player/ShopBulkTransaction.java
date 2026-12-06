package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Shop;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.ShopUtils;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.meta.ItemMeta;

import java.text.NumberFormat;
import java.util.Objects;
import java.util.UUID;

/**
 * Handles toggling the bulk transaction variable.
 */
public class ShopBulkTransaction {

    public void execute(PlayerInteractEvent e) {
        Player player = e.getPlayer();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        Shop shop = ShopUtils.getShopFromLocation(e.getClickedBlock().getLocation());

        // Skip bulk transaction logic when an admin is modifying a server shop
        if (Objects.nonNull(shop) && Objects.isNull(shop.getUuid()) && player.hasPermission("aranarth.shop.modify")
                && AranarthUtils.isPhysicallySneaking(player.getUniqueId()) && player.getGameMode() == GameMode.CREATIVE) {
            return;
        }

        // If they click elsewhere or stop sneaking after enabling/completing a bulk transaction
        if ((aranarthPlayer.getBulkTransactionNum() == 1 || aranarthPlayer.getBulkTransactionNum() == -1) &&
                (Objects.isNull(shop) || !AranarthUtils.isPhysicallySneaking(player.getUniqueId()))) {
            if (aranarthPlayer.getBulkTransactionNum() == 1) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "inventory.bulk_disabled")));
            }
            aranarthPlayer.setBulkTransactionNum(0);
        } else if (aranarthPlayer.getBulkTransactionNum() == 0 && Objects.nonNull(shop) && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
            // If they are enabling the bulk transaction mode
            String itemName = "";
            if (shop.getItem().hasItemMeta()) {
                ItemMeta meta = shop.getItem().getItemMeta();
                if (meta.hasDisplayName()) {
                    itemName = meta.getDisplayName();
                } else {
                    itemName = ChatUtils.getFormattedItemName(shop.getItem().getType().name());
                }
            } else {
                itemName = ChatUtils.getFormattedItemName(shop.getItem().getType().name());
            }

            NumberFormat formatter = NumberFormat.getCurrencyInstance();
            String saleOrPurchase = "";
            if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
                if (shop.getBuyPrice() <= 0) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.no_buying")));
                    return;
                }
                Shop bulkShop = ShopUtils.getBulkShop(shop, player, true);
                if (bulkShop.getQuantity() == shop.getQuantity()) {
                    if (aranarthPlayer.getBalance() < shop.getBuyPrice() * 2) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.not_enough_money")));
                    } else if (ShopUtils.computePlayerFreeSpaceForItem(player, shop) < shop.getQuantity() * 2) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.not_enough_space")));
                    } else if (Objects.nonNull(shop.getUuid()) && ShopUtils.computeChestQuantityOfItem(shop) < shop.getQuantity() * 2) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.not_enough_inventory")));
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.cannot_bulk_purchase")));
                    }
                    return;
                }
                saleOrPurchase = "purchase";
                player.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(player, "shop.bulk_buy_confirm", "quantity", bulkShop.getQuantity(), "item", itemName, "price",
                                formatter.format(bulkShop.getBuyPrice()))));
                aranarthPlayer.setBulkTransactionQuantity(bulkShop.getQuantity());
                aranarthPlayer.setBulkTransactionPrice(bulkShop.getBuyPrice());
            } else if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
                if (shop.getSellPrice() <= 0) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.no_selling")));
                    return;
                }
                Shop bulkShop = ShopUtils.getBulkShop(shop, player, false);
                if (bulkShop.getQuantity() == shop.getQuantity()) {
                    if (ShopUtils.computePlayerQuantityOfItem(player, shop) < shop.getQuantity() * 2) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "inventory.not_enough")));
                    } else if (Objects.nonNull(shop.getUuid()) && AranarthUtils.getPlayer(shop.getUuid()).getBalance() < shop.getSellPrice() * 2) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.owner_not_enough_money")));
                    } else if (Objects.nonNull(shop.getUuid()) && ShopUtils.computeChestFreeSpaceForItem(shop) < shop.getQuantity() * 2) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.no_chest_space")));
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.cannot_bulk_sell")));
                    }
                    return;
                }
                // Apply "leave one per shulker slot" adjustment to displayed quantity/price
                if (player.hasPermission("aranarth.shulker") && !aranarthPlayer.isBulkSellShulkerEnabled()) {
                    int adjustedQuantity = ShopUtils.computeLeaveOneAdjustedQuantity(bulkShop, shop.getQuantity(), player);
                    if (adjustedQuantity <= 0) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "inventory.not_enough")));
                        return;
                    }
                    if (adjustedQuantity != bulkShop.getQuantity()) {
                        double pricePerUnit = bulkShop.getSellPrice() / bulkShop.getQuantity();
                        bulkShop.setQuantity(adjustedQuantity);
                        bulkShop.setSellPrice(pricePerUnit * adjustedQuantity);
                    }
                }
                saleOrPurchase = "sale";
                player.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(player, "shop.bulk_sell_confirm", "quantity", bulkShop.getQuantity(), "item", itemName, "price",
                                formatter.format(bulkShop.getSellPrice()))));
                aranarthPlayer.setBulkTransactionQuantity(bulkShop.getQuantity());
                aranarthPlayer.setBulkTransactionPrice(bulkShop.getSellPrice());
            }
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.bulk_click_confirm", "action", saleOrPurchase)));
            aranarthPlayer.setBulkTransactionNum(1);
            aranarthPlayer.setBulkTransactionShopLocation(shop.getLocation());
            aranarthPlayer.setBulkTransactionExpiry(System.currentTimeMillis() + 5000);
            scheduleBulkTransactionExpiry(player.getUniqueId());
        } else if (aranarthPlayer.getBulkTransactionNum() != -1) {
            // If they just made a purchase/sale (-1), keep the state until sneaking ends to prevent
            // spurious "cannot" messages on rapid re-fires of the same click
            aranarthPlayer.setBulkTransactionNum(0);
        }
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
    }

    public static void scheduleBulkTransactionExpiry(UUID uuid) {
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
            if (Objects.isNull(ap)) {
                return;
            }
            if (System.currentTimeMillis() < ap.getBulkTransactionExpiry()) {
                return;
            }
            if (ap.getBulkTransactionNum() != 1) {
                return;
            }
            ap.setBulkTransactionNum(0);
            AranarthUtils.setPlayer(uuid, ap);
            Player online = Bukkit.getPlayer(uuid);
            if (Objects.nonNull(online)) {
                online.sendMessage(ChatUtils.chatMessage(Lang.getFor(online, "inventory.bulk_auto_disabled")));
            }
        }, 100L);
    }
}
