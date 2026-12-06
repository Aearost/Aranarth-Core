package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.enums.QuestTrigger;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Shop;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.CropUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.MarketUtils;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.aearost.aranarthcore.utils.QuestUtils;
import com.aearost.aranarthcore.utils.ShopIslandUtils;
import com.aearost.aranarthcore.utils.ShopUtils;
import com.aearost.aranarthcore.utils.TradeMarketUtils;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.block.ShulkerBox;
import org.bukkit.block.Sign;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Handles the interacting with a player shop.
 */
public class ShopInteract {

    public void execute(PlayerInteractEvent e) {
        // Left or right-clicking the sign, including placing and breaking
        if (e.getClickedBlock().getType().name().endsWith("_SIGN")) {
            Player player = e.getPlayer();
            AranarthPlayer clickUser = AranarthUtils.getPlayer(player.getUniqueId());
            Location signLocation = e.getClickedBlock().getLocation();
            Block chestBlock = ShopUtils.getChestBlockForSign(e.getClickedBlock());
            Location locationBelow = Objects.nonNull(chestBlock) ? chestBlock.getLocation() : null;
            Shop shop = ShopUtils.getShopFromLocation(signLocation);

            // Player shop
            if (Objects.nonNull(locationBelow) && Objects.nonNull(shop) && Objects.nonNull(shop.getUuid()) &&
                    Objects.nonNull(AranarthUtils.getPlayer(shop.getUuid()))) {
                if (Objects.nonNull(shop)) {
                    e.setCancelled(true);

                    AranarthPlayer shopUser = AranarthUtils.getPlayer(shop.getUuid());

                    if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
                        // If editing your own shop
                        if (shop.getUuid().equals(player.getUniqueId())) {
                            e.setCancelled(false);
                            return;
                        }

                        // Enables bulk mode for the purchase
                        if (clickUser.getBulkTransactionNum() == 1 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                            // If bulk mode was enabled at a different shop, reset and let ShopBulkTransaction prompt for this one
                            if (!shop.getLocation().equals(clickUser.getBulkTransactionShopLocation())) {
                                clickUser.setBulkTransactionNum(0);
                                AranarthUtils.setPlayer(player.getUniqueId(), clickUser);
                                return;
                            }
                            shop = new Shop(shop.getUuid(), shop.getLocation(), shop.getItem().clone(),
                                    clickUser.getBulkTransactionQuantity(), clickUser.getBulkTransactionPrice(), 0);
                        } else if (clickUser.getBulkTransactionNum() == 0 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                            // The user is just toggling the bulk purchase mode
                            return;
                        }

                        handleBuyLogic(player, clickUser, shopUser, shop, locationBelow);
                    } else if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
                        // If editing your own shop
                        if (shop.getUuid().equals(player.getUniqueId())) {
                            e.setCancelled(false);
                            return;
                        }

                        // Bulk transaction was just completed - reset and skip to re-enable bulk mode for next shop
                        if (clickUser.getBulkTransactionNum() == -1 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                            clickUser.setBulkTransactionNum(0);
                            AranarthUtils.setPlayer(player.getUniqueId(), clickUser);
                            return;
                        }

                        // Enables bulk mode for the sale
                        if (clickUser.getBulkTransactionNum() == 1 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                            // If bulk mode was enabled at a different shop, reset and let ShopBulkTransaction prompt for this one
                            if (!shop.getLocation().equals(clickUser.getBulkTransactionShopLocation())) {
                                clickUser.setBulkTransactionNum(0);
                                AranarthUtils.setPlayer(player.getUniqueId(), clickUser);
                                return;
                            }
                            shop = new Shop(shop.getUuid(), shop.getLocation(), shop.getItem().clone(),
                                    clickUser.getBulkTransactionQuantity(), 0, clickUser.getBulkTransactionPrice());
                        } else if (clickUser.getBulkTransactionNum() == 0 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                            // The user is just toggling the bulk sale mode
                            return;
                        }

                        handleSellLogic(e, player, clickUser, shopUser, shop, locationBelow);
                    }
                } else {
                    if (AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                        if (e.getClickedBlock().getState() instanceof Sign sign) {
                            player.openSign(sign);
                        }
                    }
                }
            } else {
                // Server shop
                // If the clicked block is a sign but the block below is not a chest
                if (Objects.nonNull(shop)) {
                    if (Objects.isNull(shop.getUuid())) {
                        e.setCancelled(true);

                        if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
                            // If editing a server shop
                            if (player.hasPermission("aranarth.shop.modify") && AranarthUtils.isPhysicallySneaking(player.getUniqueId()) &&
                                    player.getGameMode() == GameMode.CREATIVE) {
                                if (e.getClickedBlock().getState() instanceof Sign sign) {
                                    player.openSign(sign);
                                }
                                return;
                            }

                            // Enables bulk mode for the purchase
                            if (clickUser.getBulkTransactionNum() == 1 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                                // If bulk mode was enabled at a different shop, reset and let ShopBulkTransaction prompt for this one
                                if (!shop.getLocation().equals(clickUser.getBulkTransactionShopLocation())) {
                                    clickUser.setBulkTransactionNum(0);
                                    AranarthUtils.setPlayer(player.getUniqueId(), clickUser);
                                    return;
                                }
                                shop = new Shop(shop.getUuid(), shop.getLocation(), shop.getItem().clone(),
                                        clickUser.getBulkTransactionQuantity(), clickUser.getBulkTransactionPrice(), 0);
                            } else if (clickUser.getBulkTransactionNum() == 0 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                                // The user is just toggling the bulk purchase mode
                                return;
                            }

                            handleBuyLogic(player, clickUser, null, shop, null);
                        } else if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
                            // Bulk transaction was just completed - reset and skip to re-enable bulk mode for next shop
                            if (clickUser.getBulkTransactionNum() == -1 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                                clickUser.setBulkTransactionNum(0);
                                AranarthUtils.setPlayer(player.getUniqueId(), clickUser);
                                return;
                            }

                            // Enables bulk mode for the sale
                            if (clickUser.getBulkTransactionNum() == 1 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                                // If bulk mode was enabled at a different shop, reset and let ShopBulkTransaction prompt for this one
                                if (!shop.getLocation().equals(clickUser.getBulkTransactionShopLocation())) {
                                    clickUser.setBulkTransactionNum(0);
                                    AranarthUtils.setPlayer(player.getUniqueId(), clickUser);
                                    return;
                                }
                                shop = new Shop(shop.getUuid(), shop.getLocation(), shop.getItem().clone(),
                                        clickUser.getBulkTransactionQuantity(), 0, clickUser.getBulkTransactionPrice());
                            } else if (clickUser.getBulkTransactionNum() == 0 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                                // The user is just toggling the bulk sale mode
                                return;
                            }
                            if (player.getGameMode() != GameMode.CREATIVE) {
                                handleSellLogic(e, player, clickUser, null, shop, null);
                            } else {
                                e.setCancelled(false);
                                ShopUtils.removeShop(shop);
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.destroyed")));
                                player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 0.1F);
                            }
                        }
                    }
                } else {
                    if (AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                        if (e.getClickedBlock().getState() instanceof Sign sign) {
                            player.openSign(sign);
                        }
                    }
                }
            }
        } else if (isContainer(e.getClickedBlock())) {
            // Left or right-clicking the chest, including opening and breaking
            // Gets both locations if it is a double chest
            BlockState state = e.getClickedBlock().getState();
            Container container = (Container) state;
            Location[] locations = new Location[2];
            if (container.getInventory().getHolder() instanceof DoubleChest doubleChest) {
                Chest leftChest = (Chest) doubleChest.getLeftSide();
                Chest rightChest = (Chest) doubleChest.getRightSide();
                locations[0] = leftChest.getLocation();
                locations[1] = rightChest.getLocation();
            } else {
                locations[0] = e.getClickedBlock().getLocation();
            }

            Shop location1Shop = ShopUtils.getShopForContainer(locations[0].getBlock());
            Shop location2Shop = null;
            if (Objects.nonNull(locations[1])) {
                location2Shop = ShopUtils.getShopForContainer(locations[1].getBlock());
            }

            if (Objects.nonNull(location1Shop) || (Objects.nonNull(locations[1]) && Objects.nonNull(location2Shop))) {
                if (!location1Shop.getUuid().equals(e.getPlayer().getUniqueId()) ||
                        (Objects.nonNull(location2Shop) && !location2Shop.getUuid().equals(e.getPlayer().getUniqueId()))) {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(e.getPlayer().getUniqueId());
                    if (!aranarthPlayer.isInAdminMode()) {
                        // Prevents other players from destroying or opening the chest
                        e.setCancelled(true);
                        if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
                            e.getPlayer().sendMessage(ChatUtils.chatMessage(Lang.getFor(e.getPlayer(), "shop.cannot_destroy_others")));
                        } else if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
                            e.getPlayer().sendMessage(ChatUtils.chatMessage(Lang.getFor(e.getPlayer(), "shop.cannot_open_chest")));
                        }
                    }
                }
            }
        }
    }

    /**
     * Handles all logic involving buying from a shop.
     *
     * @param player The player buying from the shop.
     * @param clickUser The user that clicked the shop sign.
     * @param shopUser The user that owns the shop.
     * @param shop The shop.
     * @param locationBelow The location below the shop sign.
     */
    private void handleBuyLogic(Player player, AranarthPlayer clickUser, AranarthPlayer shopUser, Shop shop, Location locationBelow) {
        // Buy and edit logic
        if (shop.getBuyPrice() > 0) {
            if (clickUser.getBalance() >= shop.getBuyPrice()) {
                boolean isPlayerShop = Objects.nonNull(locationBelow);
                Inventory chestInventory = null;
                if (isPlayerShop) {
                    BlockState state = locationBelow.getBlock().getState();
                    Container container = (Container) state;
                    chestInventory = container.getInventory();
                    if (chestInventory.getHolder() instanceof DoubleChest doubleChest) {
                        chestInventory = doubleChest.getInventory(); // Get the full 54 slot inventory
                    }
                }

                if (isPlayerShop) {
                    // Verifies that there is enough quantity in the chest's inventory
                    // Cycles through the chest's inventory starting from end to beginning
                    // Shulker box contents are only sold from if the shop owner has the shulker assist perk
                    HashMap<Boolean, ItemStack[]> result = checkIfContentsHasShopItems(chestInventory.getContents(), shop,
                            ShopUtils.isChestShulkerStockEnabled(shop));
                    if (result.containsKey(true)) {
                        chestInventory.clear();
                        chestInventory.setContents(result.get(true));
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.not_enough_inventory")));
                        return;
                    }
                }

                // Verifies there is enough space in the player's inventory to add the items
                int spaceForShopItemInPlayerInventory = 0;
                for (ItemStack inventoryItem : player.getInventory().getStorageContents()) {
                    if (Objects.isNull(inventoryItem) || inventoryItem.getType() == Material.AIR) {
                        spaceForShopItemInPlayerInventory += 64;
                        continue;
                    }

                    // Each month changes the lore of crop seeds, must consider that
                    boolean isSameCropSeed = CropUtils.isSameSeasonalItem(inventoryItem, shop.getItem());
                    if (inventoryItem.isSimilar(shop.getItem()) || isSameCropSeed) {
                        spaceForShopItemInPlayerInventory += inventoryItem.getMaxStackSize() - inventoryItem.getAmount();
                    }
                }
                // Also count non-full stacks inside shulker boxes if player has aranarth.shulker permission
                if (player.hasPermission("aranarth.shulker") && !isShulkerBox(shop.getItem())) {
                    for (ItemStack inventoryItem : player.getInventory().getStorageContents()) {
                        if (!isShulkerBox(inventoryItem)) {
                            continue;
                        }
                        BlockStateMeta bsm = (BlockStateMeta) inventoryItem.getItemMeta();
                        ShulkerBox shulker = (ShulkerBox) bsm.getBlockState();
                        for (ItemStack shulkerItem : shulker.getInventory().getContents()) {
                            if (Objects.isNull(shulkerItem)) {
                                continue;
                            }
                            boolean isSameCropSeed = CropUtils.isSameSeasonalItem(shulkerItem, shop.getItem());
                            if (shulkerItem.isSimilar(shop.getItem()) || isSameCropSeed) {
                                spaceForShopItemInPlayerInventory += shulkerItem.getMaxStackSize() - shulkerItem.getAmount();
                            }
                        }
                    }
                }
                if (spaceForShopItemInPlayerInventory < shop.getQuantity()) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.not_enough_space")));
                    clickUser.setBulkTransactionNum(-1);
                    AranarthUtils.setPlayer(player.getUniqueId(), clickUser);
                    return;
                }

                NumberFormat formatter = NumberFormat.getCurrencyInstance();

                // Logic to update balances and chest inventory
                clickUser.setBalance(clickUser.getBalance() - shop.getBuyPrice());
                PersistenceUtils.saveAranarthPlayerImmediately(player.getUniqueId());
                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishBalanceAdjust(player.getUniqueId(), -shop.getBuyPrice());
                }
                if (Objects.nonNull(shopUser)) {
                    shopUser.setBalance(shopUser.getBalance() + shop.getBuyPrice());
                    // Immediately persist the shop owner's new balance
                    PersistenceUtils.saveAranarthPlayerImmediately(shop.getUuid());
                    // If the owner is on another server, broadcast the delta so their in-memory
                    // balance there is updated before the next periodic save overwrites the DB.
                    if (Objects.isNull(Bukkit.getPlayer(shop.getUuid())) && NetworkManager.isActive()) {
                        NetworkManager.getInstance().publishBalanceAdjust(shop.getUuid(), shop.getBuyPrice());
                    }
                    // Ranks the owner's shop island in the shop location GUI
                    if (ShopIslandUtils.SHOPS_WORLD.equals(shop.getWorldName())) {
                        PersistenceUtils.addShopEarningsToDatabase(shop.getUuid(), shop.getBuyPrice());
                    }
                }

                // Logic to add items to player's inventory
                int quantityToDistribute = shop.getQuantity();

                // If player has aranarth.shulker, fill non-full stacks in shulker boxes first
                if (player.hasPermission("aranarth.shulker") && !isShulkerBox(shop.getItem())) {
                    for (int slotIndex = 0; slotIndex < 36 && quantityToDistribute > 0; slotIndex++) {
                        ItemStack invItem = player.getInventory().getItem(slotIndex);
                        if (!isShulkerBox(invItem)) {
                            continue;
                        }
                        BlockStateMeta bsm = (BlockStateMeta) invItem.getItemMeta();
                        ShulkerBox shulker = (ShulkerBox) bsm.getBlockState();
                        Inventory shulkerInv = shulker.getInventory();
                        boolean modified = false;

                        for (int shulkerSlot = 0; shulkerSlot < shulkerInv.getSize() && quantityToDistribute > 0; shulkerSlot++) {
                            ItemStack shulkerItem = shulkerInv.getItem(shulkerSlot);
                            if (Objects.isNull(shulkerItem)) {
                                continue;
                            }
                            boolean isSameCropSeed = CropUtils.isSameSeasonalItem(shulkerItem, shop.getItem());
                            if (shulkerItem.isSimilar(shop.getItem()) || isSameCropSeed) {
                                int spaceInStack = shulkerItem.getMaxStackSize() - shulkerItem.getAmount();
                                if (spaceInStack > 0) {
                                    int addAmount = Math.min(spaceInStack, quantityToDistribute);
                                    shulkerItem.setAmount(shulkerItem.getAmount() + addAmount);
                                    quantityToDistribute -= addAmount;
                                    shulkerInv.setItem(shulkerSlot, shulkerItem);
                                    modified = true;
                                }
                            }
                        }

                        if (modified) {
                            bsm.setBlockState(shulker);
                            invItem.setItemMeta(bsm);
                            player.getInventory().setItem(slotIndex, invItem);
                        }
                    }
                }

                HashMap<Integer, ItemStack> remainder = new HashMap<>();
                if (quantityToDistribute > 0) {
                    ItemStack itemToAdd = shop.getItem().clone();
                    itemToAdd.setAmount(quantityToDistribute);
                    remainder = player.getInventory().addItem(itemToAdd);
                    for (Integer index : remainder.keySet()) {
                        player.getWorld().dropItemNaturally(player.getLocation(), remainder.get(index));
                    }
                }
                String itemname = ChatUtils.getFormattedItemName(shop.getItem().getType().name());
                if (shop.getItem().hasItemMeta()) {
                    if (shop.getItem().getItemMeta().hasDisplayName()) {
                        itemname = shop.getItem().getItemMeta().getDisplayName();
                    }
                }

                player.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(player, "shop.purchased", "amount", shop.getQuantity(), "item", itemname, "price", formatter.format(shop.getBuyPrice()))));
                if (Objects.nonNull(shop.getUuid()) && !shop.getUuid().equals(player.getUniqueId())) {
                    QuestUtils.progress(player, QuestTrigger.SHOP_BUY, "SHOP", 1, Set.of(), shop.getUuid().toString());
                }
                ItemStack marketBuyItem = shop.getItem().clone();
                marketBuyItem.setAmount(shop.getQuantity());
                TradeMarketUtils.recordTradeTransaction(new ItemStack[]{marketBuyItem}, shop.getBuyPrice());
                clickUser.setBulkTransactionNum(-1);
                AranarthUtils.setPlayer(player.getUniqueId(), clickUser);

                if (!remainder.isEmpty()) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.partial_items_dropped", "count", remainder.size(), "item", itemname)));
                }

                // If the shop owner is online
                if (isPlayerShop) {
                    if (Objects.nonNull(Bukkit.getPlayer(shop.getUuid()))) {
                        Player shopPlayer = Bukkit.getPlayer(shop.getUuid());
                        shopPlayer.sendMessage(
                                ChatUtils.chatMessage(
                                        Lang.getFor(shopPlayer, "shop.owner_purchase_notify", "player", player.getName(), "quantity", shop.getQuantity(),
                                                "item", itemname, "price", formatter.format(shop.getBuyPrice()))));
                    }
                    ShopUtils.refreshShopStockAt(shop.getLocation());
                }
            } else {
                if (clickUser.getBulkTransactionNum() <= 0 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                    return;
                }
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.not_enough_money")));
            }
        }
    }

    /**
     * Handles all logic involving selling to a shop.
     *
     * @param e The event.
     * @param player The player selling the shop.
     * @param clickUser The user that clicked the shop sign.
     * @param shopUser The user that owns the shop.
     * @param shop The shop.
     * @param locationBelow The location below the shop sign.
     */
    private void handleSellLogic(PlayerInteractEvent e, Player player, AranarthPlayer clickUser, AranarthPlayer shopUser, Shop shop, Location locationBelow) {
        if (shop.getSellPrice() > 0) {
            boolean isPlayerShop = Objects.nonNull(locationBelow);

            // For bulk sales with aranarth.shulker perm: compute "leave one per shulker slot" adjusted inventory
            boolean useLeaveOneLogic = clickUser.getBulkTransactionNum() == 1
                    && player.hasPermission("aranarth.shulker")
                    && !isShulkerBox(shop.getItem())
                    && !clickUser.isBulkSellShulkerEnabled();
            HashMap<Integer, ItemStack[]> leaveOneResult = null;
            if (useLeaveOneLogic) {
                leaveOneResult = computeLeaveOneShulkerContents(player.getInventory().getContents(), shop);
                int actualQuantity = leaveOneResult.keySet().iterator().next();
                if (actualQuantity > 0) {
                    // Align to a multiple of the original shop's unit quantity
                    Shop originalShop = ShopUtils.getShopFromLocation(shop.getLocation());
                    int originalUnit = (Objects.nonNull(originalShop)) ? originalShop.getQuantity() : 1;
                    int alignedQuantity = (actualQuantity / originalUnit) * originalUnit;
                    if (alignedQuantity <= 0) {
                        leaveOneResult = null;
                    } else {
                        ItemStack[] modifiedContents = leaveOneResult.values().iterator().next();
                        if (alignedQuantity < actualQuantity) {
                            // Put the leftover back into the first shulker slot that contains the item
                            putBackIntoFirstShulkerSlot(modifiedContents, shop, actualQuantity - alignedQuantity);
                        }
                        leaveOneResult = new HashMap<>();
                        leaveOneResult.put(alignedQuantity, modifiedContents);
                        double pricePerUnit = shop.getSellPrice() / shop.getQuantity();
                        shop.setQuantity(alignedQuantity);
                        shop.setSellPrice(pricePerUnit * alignedQuantity);
                    }
                } else {
                    leaveOneResult = null;
                }
            }

            if (isPlayerShop) {
                if (shopUser.getBalance() < shop.getSellPrice()) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.owner_not_enough_money")));
                    return;
                }
            }

            Inventory chestInventory = null;

            if (isPlayerShop) {
                BlockState state = locationBelow.getBlock().getState();
                Container container = (Container) state;
                chestInventory = container.getInventory();
                if (chestInventory.getHolder() instanceof DoubleChest doubleChest) {
                    chestInventory = doubleChest.getInventory(); // Get the full 54 slot inventory
                }

                // Verifies there is enough space in the chest's inventory to add the items
                // Uses the item's real stack size so sold items can never overflow and be lost
                if (ShopUtils.computeChestFreeSpaceForItem(shop) < shop.getQuantity()) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.no_chest_space")));
                    clickUser.setBulkTransactionNum(-1);
                    AranarthUtils.setPlayer(player.getUniqueId(), clickUser);
                    return;
                }
            }

            // Verifies the player has the items
            Inventory playerInventory = player.getInventory();
            HashMap<Boolean, ItemStack[]> result;
            if (Objects.nonNull(leaveOneResult)) {
                result = new HashMap<>();
                result.put(true, leaveOneResult.values().iterator().next());
            } else if (useLeaveOneLogic) {
                // Leave-one logic was active but nothing could be sold (only 1 item per shulker slot).
                // Do NOT fall back to checkIfContentsHasShopItems - that would consume the kept items.
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "inventory.not_enough")));
                clickUser.setBulkTransactionNum(-1);
                AranarthUtils.setPlayer(player.getUniqueId(), clickUser);
                return;
            } else {
                // When the player is in leave-one mode (aranarth.shulker perm, bulkSellShulker off,
                // not selling a shulker), don't let a regular sell drain protected shulker slots.
                boolean leaveOneMode = player.hasPermission("aranarth.shulker")
                        && !isShulkerBox(shop.getItem())
                        && !clickUser.isBulkSellShulkerEnabled()
                        && clickUser.getBulkTransactionNum() == 1;
                result = checkIfContentsHasShopItems(playerInventory.getContents(), shop, !leaveOneMode);
            }

            if (result.containsKey(true)) {
                NumberFormat formatter = NumberFormat.getCurrencyInstance();

                // Logic to update balances and chest inventory
                clickUser.setBalance(clickUser.getBalance() + shop.getSellPrice());
                // Track sell pressure for dynamic market pricing (server shops only)
                if (Objects.isNull(shop.getUuid())) {
                    MarketUtils.addSellPressure(shop, shop.getQuantity());
                }
                PersistenceUtils.saveAranarthPlayerImmediately(player.getUniqueId());
                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishBalanceAdjust(player.getUniqueId(), shop.getSellPrice());
                }
                if (Objects.nonNull(shopUser)) {
                    shopUser.setBalance(shopUser.getBalance() - shop.getSellPrice());
                    // Same cross-server race fix as in handleBuyLogic
                    PersistenceUtils.saveAranarthPlayerImmediately(shop.getUuid());
                    if (Objects.isNull(Bukkit.getPlayer(shop.getUuid())) && NetworkManager.isActive()) {
                        NetworkManager.getInstance().publishBalanceAdjust(shop.getUuid(), -shop.getSellPrice());
                    }
                    // Payouts count against earnings so buy/sell-back loops cannot inflate the ranking
                    if (ShopIslandUtils.SHOPS_WORLD.equals(shop.getWorldName())) {
                        PersistenceUtils.addShopEarningsToDatabase(shop.getUuid(), -shop.getSellPrice());
                    }
                    ItemStack shopItem = shop.getItem().clone();
                    shopItem.setAmount(shop.getQuantity());
                    chestInventory.addItem(shopItem);
                }

                // Logic to remove items from the player's inventory
                playerInventory.clear();
                playerInventory.setContents(result.get(true));

                String itemname = ChatUtils.getFormattedItemName(shop.getItem().getType().name());
                if (shop.getItem().hasItemMeta()) {
                    if (shop.getItem().getItemMeta().hasDisplayName()) {
                        itemname = shop.getItem().getItemMeta().getDisplayName();
                    }
                }

                player.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(player, "shop.sold", "amount", shop.getQuantity(), "item", itemname, "price", formatter.format(shop.getSellPrice()))));
                ItemStack marketSellItem = shop.getItem().clone();
                marketSellItem.setAmount(shop.getQuantity());
                TradeMarketUtils.recordTradeTransaction(new ItemStack[]{marketSellItem}, shop.getSellPrice());
                clickUser.setBulkTransactionNum(-1);
                AranarthUtils.setPlayer(player.getUniqueId(), clickUser);

                // If the shop owner is online
                if (isPlayerShop) {
                    if (Objects.nonNull(Bukkit.getPlayer(shop.getUuid()))) {
                        Player shopPlayer = Bukkit.getPlayer(shop.getUuid());
                        shopPlayer.sendMessage(
                                ChatUtils.chatMessage(
                                        Lang.getFor(shopPlayer, "shop.owner_sold_notify", "player", player.getName(), "quantity", shop.getQuantity(), "item",
                                                itemname, "price", formatter.format(shop.getSellPrice()))));
                    }
                    ShopUtils.refreshShopStockAt(shop.getLocation());
                }
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "inventory.not_enough")));
            }
        } else {
            if (clickUser.getBulkTransactionNum() == 1 && AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                return;
            }
            if (Objects.nonNull(shop.getUuid())) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.cannot_destroy_others")));
            } else {
                if (!player.hasPermission("aranarth.shop.modify")) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.cannot_destroy_server")));
                }
            }
        }
    }

    /**
     * Adds the given amount back to the first shulker slot (scanning inventory from slot 0)
     * that contains the shop item, after a leave-one alignment leftover.
     *
     * @param contents The modified inventory contents (mutated in place).
     * @param shop The shop whose item is being matched.
     * @param amount The number of items to add back.
     */
    private void putBackIntoFirstShulkerSlot(ItemStack[] contents, Shop shop, int amount) {
        for (ItemStack content : contents) {
            if (!isShulkerBox(content)) {
                continue;
            }
            if (!(content.getItemMeta() instanceof BlockStateMeta bsm)) {
                continue;
            }
            if (!(bsm.getBlockState() instanceof ShulkerBox shulker)) {
                continue;
            }
            Inventory shulkerInv = shulker.getInventory();
            ItemStack[] shulkerContents = shulkerInv.getContents();
            for (ItemStack shulkerContent : shulkerContents) {
                if (Objects.isNull(shulkerContent)) {
                    continue;
                }
                boolean isSameCropSeed = CropUtils.isSameSeasonalItem(shulkerContent, shop.getItem());
                if (shulkerContent.isSimilar(shop.getItem()) || isSameCropSeed) {
                    shulkerContent.setAmount(shulkerContent.getAmount() + amount);
                    shulkerInv.setContents(shulkerContents);
                    bsm.setBlockState(shulker);
                    content.setItemMeta(bsm);
                    return;
                }
            }
        }
    }

    /**
     * Computes the modified inventory for a "leave one per shulker slot" bulk sale.
     * Takes all matching items from regular inventory slots, and takes (amount - 1) from each
     * shulker slot containing the item (for maxStackSize > 1 items), or the full 1 for
     * maxStackSize == 1 items. The total is capped at the shop's original bulk quantity.
     *
     * @param inventory The player's storage contents.
     * @param shop The shop being sold to (quantity used as the cap).
     * @return A map of {actualAmountCollected - modifiedInventoryContents}.
     */
    private HashMap<Integer, ItemStack[]> computeLeaveOneShulkerContents(ItemStack[] inventory, Shop shop) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack is : inventory) {
            items.add(Objects.isNull(is) ? null : is.clone());
        }
        ItemStack[] contents = items.toArray(new ItemStack[0]);

        int bulkQuantity = shop.getQuantity();

        // Step 1: Calculate how much shulker slots can contribute (amount - 1 per slot for maxStackSize > 1)
        int shulkerContribution = 0;
        for (ItemStack invItem : contents) {
            if (!isShulkerBox(invItem)) {
                continue;
            }
            if (!(invItem.getItemMeta() instanceof BlockStateMeta bsm)) {
                continue;
            }
            if (!(bsm.getBlockState() instanceof ShulkerBox shulker)) {
                continue;
            }
            for (ItemStack shulkerItem : shulker.getInventory().getContents()) {
                if (Objects.isNull(shulkerItem)) {
                    continue;
                }
                boolean isSameCropSeed = CropUtils.isSameSeasonalItem(shulkerItem, shop.getItem());
                if (shulkerItem.isSimilar(shop.getItem()) || isSameCropSeed) {
                    shulkerContribution += shulkerItem.getMaxStackSize() > 1
                            ? shulkerItem.getAmount() - 1
                            : 1;
                }
            }
        }

        // Step 2: Take matching items from regular (non-shulker) inventory slots.
        // When shulker items contribute, clear all regular items first so the inventory
        // is fully emptied and any leftover after alignment is returned to the shulker.
        // When no shulker items contribute, only take what is needed (cap at bulkQuantity).
        int collectedFromRegular = 0;
        for (int i = contents.length - 1; i >= 0; i--) {
            if (Objects.isNull(contents[i]) || isShulkerBox(contents[i])) {
                continue;
            }
            boolean isSameCropSeed = CropUtils.isSameSeasonalItem(contents[i], shop.getItem());
            if (contents[i].isSimilar(shop.getItem()) || isSameCropSeed) {
                int take = shulkerContribution > 0
                        ? contents[i].getAmount()
                        : Math.min(bulkQuantity - collectedFromRegular, contents[i].getAmount());
                if (take <= 0) {
                    continue;
                }
                collectedFromRegular += take;
                int remaining = contents[i].getAmount() - take;
                if (remaining <= 0) {
                    contents[i] = null;
                } else {
                    contents[i].setAmount(remaining);
                }
                if (shulkerContribution == 0 && collectedFromRegular >= bulkQuantity) {
                    break;
                }
            }
        }

        int effectiveShulkerContribution = Math.min(shulkerContribution, Math.max(0, bulkQuantity - collectedFromRegular));

        // Step 3: Take (amount - 1) per shulker slot, capped at effectiveShulkerContribution
        int collectedFromShulker = 0;
        for (int i = contents.length - 1; i >= 0 && collectedFromShulker < effectiveShulkerContribution; i--) {
            if (Objects.isNull(contents[i]) || !isShulkerBox(contents[i])) {
                continue;
            }
            if (!(contents[i].getItemMeta() instanceof BlockStateMeta bsm)) {
                continue;
            }
            if (!(bsm.getBlockState() instanceof ShulkerBox shulker)) {
                continue;
            }

            Inventory shulkerInv = shulker.getInventory();
            ItemStack[] shulkerContents = shulkerInv.getContents().clone();
            boolean modified = false;

            for (int j = shulkerContents.length - 1; j >= 0 && collectedFromShulker < effectiveShulkerContribution; j--) {
                if (Objects.isNull(shulkerContents[j])) {
                    continue;
                }
                boolean isSameCropSeed = CropUtils.isSameSeasonalItem(shulkerContents[j], shop.getItem());
                if (shulkerContents[j].isSimilar(shop.getItem()) || isSameCropSeed) {
                    int maxTakeFromSlot = shulkerContents[j].getMaxStackSize() > 1
                            ? shulkerContents[j].getAmount() - 1
                            : 1;
                    int take = Math.min(maxTakeFromSlot, effectiveShulkerContribution - collectedFromShulker);
                    if (take > 0) {
                        collectedFromShulker += take;
                        int remaining = shulkerContents[j].getAmount() - take;
                        if (remaining <= 0) {
                            shulkerContents[j] = null;
                        } else {
                            shulkerContents[j].setAmount(remaining);
                        }
                        modified = true;
                    }
                }
            }

            if (modified) {
                shulkerInv.setContents(shulkerContents);
                bsm.setBlockState(shulker);
                contents[i].setItemMeta(bsm);
            }
        }

        HashMap<Integer, ItemStack[]> result = new HashMap<>();
        result.put(collectedFromRegular + collectedFromShulker, contents);
        return result;
    }

    /**
     * Verifies if the contents contains the full amount needed from the shop.
     * Also scans inside shulker boxes in the inventory for the required items.
     *
     * @param inventory The contents to be verified.
     * @param playerShop The player shop being interacted with.
     * @return Confirmation if the contents contain the full amount from the shop.
     */
    private HashMap<Boolean, ItemStack[]> checkIfContentsHasShopItems(ItemStack[] inventory, Shop playerShop, boolean scanShulkers) {
        // Avoids reference errors
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack is : inventory) {
            if (Objects.isNull(is)) {
                items.add(null);
            } else {
                items.add(is.clone());
            }
        }
        ItemStack[] contents = items.toArray(new ItemStack[0]);

        int needed = playerShop.getQuantity();
        int collected = 0;
        boolean shopItemIsShulker = isShulkerBox(playerShop.getItem());

        // Phase 1: Scan regular (non-shulker) inventory slots from end to beginning
        for (int i = contents.length - 1; i >= 0 && collected < needed; i--) {
            if (Objects.isNull(contents[i]) || isShulkerBox(contents[i])) {
                continue;
            }
            boolean isSameCropSeed = CropUtils.isSameSeasonalItem(contents[i], playerShop.getItem());
            if (contents[i].isSimilar(playerShop.getItem()) || isSameCropSeed) {
                int take = Math.min(needed - collected, contents[i].getAmount());
                collected += take;
                int newAmount = contents[i].getAmount() - take;
                if (newAmount <= 0) {
                    contents[i] = null;
                } else {
                    contents[i].setAmount(newAmount);
                }
            }
        }

        // Phase 2: Scan inside shulker boxes if still not enough (only when shop item is not itself a shulker
        // and the caller permits shulker scanning)
        if (!shopItemIsShulker && scanShulkers) {
            for (int i = contents.length - 1; i >= 0 && collected < needed; i--) {
                if (Objects.isNull(contents[i]) || !isShulkerBox(contents[i])) {
                    continue;
                }
                if (!(contents[i].getItemMeta() instanceof BlockStateMeta bsm)) {
                    continue;
                }
                if (!(bsm.getBlockState() instanceof ShulkerBox shulker)) {
                    continue;
                }

                Inventory shulkerInv = shulker.getInventory();
                ItemStack[] shulkerContents = shulkerInv.getContents().clone();
                boolean modified = false;

                for (int j = shulkerContents.length - 1; j >= 0 && collected < needed; j--) {
                    if (Objects.isNull(shulkerContents[j])) {
                        continue;
                    }
                    boolean isSameCropSeed = CropUtils.isSameSeasonalItem(shulkerContents[j], playerShop.getItem());
                    if (shulkerContents[j].isSimilar(playerShop.getItem()) || isSameCropSeed) {
                        int take = Math.min(needed - collected, shulkerContents[j].getAmount());
                        collected += take;
                        int newAmount = shulkerContents[j].getAmount() - take;
                        if (newAmount <= 0) {
                            shulkerContents[j] = null;
                        } else {
                            shulkerContents[j].setAmount(newAmount);
                        }
                        modified = true;
                    }
                }

                if (modified) {
                    shulkerInv.setContents(shulkerContents);
                    bsm.setBlockState(shulker);
                    contents[i].setItemMeta(bsm);
                }
            }
        }

        HashMap<Boolean, ItemStack[]> results = new HashMap<>();
        results.put(collected >= needed, contents);
        return results;
    }

    /**
     * Determines if the item is a shulker box (with block state meta).
     *
     * @param item The item to check.
     * @return True if the item is a shulker box.
     */
    private boolean isShulkerBox(ItemStack item) {
        if (Objects.isNull(item)) {
            return false;
        }
        return item.getItemMeta() instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof ShulkerBox;
    }

    /**
     * Determines if the block is a valid shop container (chest, trapped chest, barrel, copper chest, or shulker box).
     *
     * @param block The block to check.
     * @return Confirmation of whether the block is a valid shop container.
     */
    private boolean isContainer(Block block) {
        return AranarthUtils.isContainerBlock(block);
    }
}
