package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.LockedContainer;
import com.aearost.aranarthcore.objects.Shop;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.MarketUtils;
import com.aearost.aranarthcore.utils.ShopUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.inventory.ItemStack;

import java.text.DecimalFormat;
import java.util.Objects;

public class ShopCreateListener implements Listener {

    public ShopCreateListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles the creation or updating of a player shop.
     *
     * @param e The event.
     */
    @EventHandler
    public void onPlayerShopCreate(SignChangeEvent e) {
        String[] lines = e.getLines();
        Player player = e.getPlayer();
        Block sign = e.getBlock();

        if (sign.getState() instanceof Sign signState) {
            // If placing a Player Shop
            if (ChatUtils.stripColorFormatting(lines[0]).equals("[Shop]")) {
                if (signState.getBlockData() instanceof WallSign wallSign) {
                    // Check if the target chest already has a shop on any of its faces
                    Block targetChest = getChestBlock(sign);
                    if (Objects.nonNull(targetChest)) {
                        Location[] targetLocs = AranarthUtils.getLocationsOfContainer(targetChest);
                        Shop chestShop = ShopUtils.getShopForContainer(targetLocs[0].getBlock());
                        if (Objects.isNull(chestShop) && Objects.nonNull(targetLocs[1])) {
                            chestShop = ShopUtils.getShopForContainer(targetLocs[1].getBlock());
                        }
                        if (Objects.nonNull(chestShop) && !chestShop.getLocation().equals(sign.getLocation())) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.chest_already_has_shop")));
                            canShopBeRemoved(e);
                            e.setLine(0, "");
                            e.setLine(1, "");
                            e.setLine(2, "");
                            e.setLine(3, "");
                            return;
                        }
                    }
                    if (!canCreateShop(e)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.cannot_create_here")));
                        canShopBeRemoved(e);
                        e.setLine(0, "");
                        e.setLine(1, "");
                        e.setLine(2, "");
                        e.setLine(3, "");
                        return;
                    }

                    // Only enforce the shop limit for new shops, not edits to existing ones
                    boolean isExistingShop = Objects.nonNull(ShopUtils.getShopFromLocation(sign.getLocation()));
                    if (!isExistingShop) {
                        int playerShopNum = 0;
                        if (Objects.nonNull(ShopUtils.getShops().get(player.getUniqueId()))) {
                            playerShopNum = ShopUtils.getShops().get(player.getUniqueId()).size();
                        }

                        int maxShopNum = AranarthUtils.getMaxShopNum(player);
                        if (playerShopNum >= maxShopNum) {
                            if (maxShopNum == 0) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.no_shop")));
                                return;
                            } else if (maxShopNum != -1) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.max_reached", "max", maxShopNum)));
                                return;
                            }
                        }
                    }

                    int[] validSignFormatResult = validSignFormat(lines, player, true);
                    // If all the lines were entered correctly
                    if (validSignFormatResult[1] == 0 && validSignFormatResult[2] == 0 && validSignFormatResult[3] == 0) {
                        // Verifies there is a sign on top, a chest underneath, and at least one item in the first slot of the chest
                        if (isValidChestFormat(player, sign)) {
                            if (getShopItem(sign, true).getType() == Material.AIR) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.cannot_create_here")));
                                return;
                            }

                            String[] priceParts = ChatUtils.stripColorFormatting(lines[2]).split(" ");
                            // Price check
                            if (priceParts[0].equalsIgnoreCase("B")) {
                                // Only buying
                                if (priceParts.length == 2) {
                                    ShopUtils.createOrUpdateShop(e, player, getShopItem(sign, true), getShopQuantity(lines[1]),
                                            getDecimalShopPrice(priceParts[1]), 0);
                                } else if (priceParts.length == 5) {
                                    // Both buying and selling
                                    ShopUtils.createOrUpdateShop(e, player, getShopItem(sign, true), getShopQuantity(lines[1]),
                                            getDecimalShopPrice(priceParts[1]), getDecimalShopPrice(priceParts[4]));
                                }
                            } else {
                                ShopUtils.createOrUpdateShop(e, player, getShopItem(sign, true), getShopQuantity(lines[1]), 0,
                                        getDecimalShopPrice(priceParts[1]));
                            }
                        } else {
                            // Forceful display of the shop in error
                            if (canShopBeRemoved(e)) {
                                displayInvalidFields(e, new int[]{1, 0, 0, 0}, true);
                            }
                        }
                    } else {
                        if (canShopBeRemoved(e)) {
                            displayInvalidFields(e, validSignFormatResult, true);
                        }
                    }
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.must_use_wall_sign")));
                }
            } else if (ChatUtils.stripColorFormatting(lines[0]).equals("[Server Shop]")) {
                // If placing a Server Shop
                if (signState.getBlockData() instanceof WallSign wallSign) {
                    if (player.hasPermission("aranarth.shop.modify")) {
                        int[] validSignFormatResult = validSignFormat(lines, player, false);
                        // If all the lines were entered correctly
                        if (validSignFormatResult[1] == 0 && validSignFormatResult[2] == 0 && validSignFormatResult[3] == 0) {
                            ItemStack heldItem = player.getInventory().getItemInMainHand().clone();

                            if (Objects.nonNull(heldItem) && heldItem.getType() != Material.AIR) {
                                if (heldItem.getType().name().contains("BUNDLE") || heldItem.getType().name().contains("SHULKER_BOX")) {
                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.cannot_create_here")));
                                    return;
                                }

                                String[] priceParts = ChatUtils.stripColorFormatting(lines[2]).split(" ");
                                // Price check
                                if (priceParts[0].equalsIgnoreCase("B")) {
                                    // Only buying
                                    if (priceParts.length == 2) {
                                        ShopUtils.createOrUpdateShop(e, null, heldItem, getShopQuantity(lines[1]), getDecimalShopPrice(priceParts[1]), 0);
                                    } else if (priceParts.length == 5) {
                                        // Both buying and selling
                                        double adminSellPrice = getDecimalShopPrice(priceParts[4]);
                                        ShopUtils.createOrUpdateShop(e, null, heldItem, getShopQuantity(lines[1]), getDecimalShopPrice(priceParts[1]),
                                                adminSellPrice);
                                        Shop created = ShopUtils.getShopFromLocation(e.getBlock().getLocation());
                                        if (Objects.nonNull(created) && adminSellPrice > 0) {
                                            MarketUtils.initOrUpdateServerShop(created, adminSellPrice);
                                            // Refresh sign next tick - SignChangeEvent writes its lines after this handler returns
                                            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> MarketUtils.refreshServerShopSign(created));
                                        }
                                    }
                                } else {
                                    double adminSellPrice = getDecimalShopPrice(priceParts[1]);
                                    ShopUtils.createOrUpdateShop(e, null, heldItem, getShopQuantity(lines[1]), 0, adminSellPrice);
                                    Shop created = ShopUtils.getShopFromLocation(e.getBlock().getLocation());
                                    if (Objects.nonNull(created) && adminSellPrice > 0) {
                                        MarketUtils.initOrUpdateServerShop(created, adminSellPrice);
                                        // Refresh sign next tick - SignChangeEvent writes its lines after this handler returns
                                        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> MarketUtils.refreshServerShopSign(created));
                                    }
                                }
                            } else {
                                // Forceful display of the shop in error
                                if (canShopBeRemoved(e)) {
                                    displayInvalidFields(e, new int[]{1, 0, 0, 0}, false);
                                }
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.not_holding_item")));
                            }
                        } else {
                            if (canShopBeRemoved(e)) {
                                displayInvalidFields(e, validSignFormatResult, false);
                            }
                        }
                    }
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.must_use_wall_sign")));
                }
            } else {
                // Remove if the shop previously existed and now was changed
                if (Objects.nonNull(ShopUtils.getShopFromLocation(e.getBlock().getLocation()))) {
                    if (canShopBeRemoved(e)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.destroyed")));
                    }
                }
            }
        }
    }

    /**
     * Returns the chest block associated with a sign (below or directly attached), or null.
     *
     * @param sign The sign block.
     * @return The container block, or null.
     */
    private Block getChestBlock(Block sign) {
        return ShopUtils.getChestBlockForSign(sign);
    }

    /**
     * Determines if a shop can be created in the particular location.
     *
     * @param e The event.
     * @return Confirmation if the shop can be created.
     */
    private boolean canCreateShop(SignChangeEvent e) {
        Block signBlock = e.getBlock();
        Block chest = getChestBlock(signBlock);
        // If no container is associated, no need to verify further
        if (Objects.isNull(chest)) {
            return true;
        }

        String name = e.getBlock().getLocation().getWorld().getName();
        if (!name.startsWith("world") && !AranarthUtils.isSmpWorld(name) && !name.startsWith("spawn") && !name.startsWith("shops")) {
            return false;
        }

        LockedContainer lockedContainer = AranarthUtils.getLockedContainerAtBlock(chest);
        Location[] locations = AranarthUtils.getLocationsOfContainer(chest);

        // Check all faces of the entire container (including double-chest halves) for existing shops
        Shop existingShop = ShopUtils.getShopForContainer(locations[0].getBlock());
        if (Objects.isNull(existingShop) && Objects.nonNull(locations[1])) {
            existingShop = ShopUtils.getShopForContainer(locations[1].getBlock());
        }

        // Editing the same sign is always an update - allow it
        if (Objects.nonNull(existingShop) && existingShop.getLocation().equals(signBlock.getLocation())) {
            return true;
        }

        // Another shop already occupies this chest - block it
        if (Objects.nonNull(existingShop)) {
            return false;
        }

        // No existing shop - check locked container ownership
        return Objects.isNull(lockedContainer) || lockedContainer.getOwner().equals(e.getPlayer().getUniqueId());
    }

    /**
     * Validates that the format of the shop sign is correct.
     *
     * @param lines The lines of the sign.
     * @param player The player making the change to the sign.
     * @param isPlayerShop Whether it is a player or server shop.
     * @return Confirmation whether the sign is following the valid format or not.
     */
    private int[] validSignFormat(String[] lines, Player player, boolean isPlayerShop) {
        int[] invalidLines = new int[]{0, 0, 0, 0};

        // Quantity check
        int shopQuantityResult = getShopQuantity(ChatUtils.stripColorFormatting(lines[1]));
        if (shopQuantityResult == 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_number")));
            invalidLines[1] = 1;
        } else if (shopQuantityResult == -1) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_format")));
            invalidLines[1] = 1;
        }

        String[] priceParts = ChatUtils.stripColorFormatting(lines[2]).split(" ");
        String incorrectPrice = Lang.getFor(player, "shop.incorrect_price");
        // Price check
        if (priceParts[0].equalsIgnoreCase("B")) {
            // Only buying
            if (priceParts.length == 2) {
                if (getDecimalShopPrice(priceParts[1]) == 0) {
                    player.sendMessage(ChatUtils.chatMessage(incorrectPrice));
                    invalidLines[2] = 1;
                }
            } else if (priceParts.length == 5) {
                // Both buying and selling
                // Verify buy price
                if (getDecimalShopPrice(priceParts[1]) == 0) {
                    player.sendMessage(ChatUtils.chatMessage(incorrectPrice));
                    invalidLines[2] = 1;
                }

                // Verify separator character
                if (!priceParts[2].equals("|")) {
                    player.sendMessage(ChatUtils.chatMessage(incorrectPrice));
                    invalidLines[2] = 1;
                }

                // Verify keyword to Sell
                if (!priceParts[3].equalsIgnoreCase("S")) {
                    player.sendMessage(ChatUtils.chatMessage(incorrectPrice));
                    invalidLines[2] = 1;
                }

                // Verify sell price
                if (getDecimalShopPrice(priceParts[4]) == 0) {
                    player.sendMessage(ChatUtils.chatMessage(incorrectPrice));
                    invalidLines[2] = 1;
                }
            } else {
                player.sendMessage(ChatUtils.chatMessage(incorrectPrice));
                invalidLines[2] = 1;
            }
        } else if (priceParts[0].equalsIgnoreCase("S")) {
            // Only selling
            if (getDecimalShopPrice(priceParts[1]) == 0) {
                player.sendMessage(ChatUtils.chatMessage(incorrectPrice));
                invalidLines[2] = 1;
            }
        } else {
            player.sendMessage(ChatUtils.chatMessage(incorrectPrice));
            invalidLines[2] = 1;
        }

        // Username check
        if (isPlayerShop) {
            if (!ChatUtils.stripColorFormatting(lines[3]).equalsIgnoreCase(player.getName())) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.wrong_username")));
                invalidLines[3] = 1;
            }
        }

        return invalidLines;
    }

    /**
     * Provides the quantity of the shop based on the content of the sign.
     * Returns -1 if something is wrong with the syntax.
     * Returns 0 if there is an incorrect value entered as the number.
     * Returns >0 based on the quantity entered.
     *
     * @param line The line for the shop quantity.
     * @return The quantity of the shop item.
     */
    private int getShopQuantity(String line) {
        String[] quantityLineParts = line.split(" ");
        if (quantityLineParts.length != 2) {
            return -1;
        }

        if (ChatUtils.stripColorFormatting(quantityLineParts[0]).equalsIgnoreCase("QTY")) {
            int quantity = 0;
            try {
                quantity = Integer.parseInt(quantityLineParts[1]);
                if (quantity <= 0) {
                    throw new NumberFormatException();
                }
                return quantity;
            } catch (NumberFormatException ex) {
                return 0;
            }
        } else {
            return -1;
        }
    }

    /**
     * Provides the price of the shop based on the content of the sign.
     *
     * @param price The line for the shop price.
     * @return The price of the shop item.
     */
    private double getDecimalShopPrice(String price) {
        try {
            double priceAsDouble = Double.parseDouble(price);
            if (priceAsDouble <= 0) {
                throw new NumberFormatException();
            }
            DecimalFormat df = new DecimalFormat("0.00");
            return Double.parseDouble(df.format(priceAsDouble));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    /**
     * Validates whether the chest format is correct for a player shop.
     *
     * @param player The player who is making the change to the sign.
     * @param sign The sign of the shop.
     * @return Confirmation whether the chest is correctly placed for the shop.
     */
    private boolean isValidChestFormat(Player player, Block sign) {
        if (!isBlockBelowContainer(sign)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.no_chest")));
            return false;
        }

        if (Objects.isNull(getShopItem(sign, true))) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.first_slot_empty")));
            return false;
        }

        // Will confirm only if all checks are valid
        return true;
    }

    /**
     * Determines if the block below or attached to the wall sign is a valid shop container.
     *
     * @param sign The sign block.
     * @return Confirmation of whether the sign has an associated container.
     */
    private boolean isBlockBelowContainer(Block sign) {
        return Objects.nonNull(getChestBlock(sign));
    }

    /**
     * Provides a single quantity of the item of the shop.
     *
     * @param sign The sign of the shop.
     * @param isPlayerShop Whether the shop is a player shop.
     * @return The single quantity of the item for the shop.
     */
    private ItemStack getShopItem(Block sign, boolean isPlayerShop) {
        Block chestBlock = getChestBlock(sign);

        // If it is a server shop
        if (Objects.isNull(chestBlock) && !isPlayerShop) {
            return new ItemStack(Material.AIR);
        }

        if (Objects.isNull(chestBlock)) {
            return null;
        }

        // Gets the first item in the chest and uses this as the item
        BlockState state = chestBlock.getState();
        Container container = (Container) state;
        ItemStack firstItem = container.getInventory().getContents()[0];
        if (Objects.nonNull(firstItem)) {
            if (firstItem.getType() == Material.AIR || firstItem.getType().name().contains("SHULKER_BOX") || firstItem.getType().name().contains("BUNDLE")) {
                return new ItemStack(Material.AIR);
            }

            ItemStack shopItem = firstItem.clone();
            shopItem.setAmount(1);
            return shopItem;
        } else {
            return null;
        }
    }

    /**
     * Handles the logic to highlight the parts of the lines of the sign if incorrect input is provided.
     *
     * @param e The event.
     * @param incorrectLines The lines number that were entered incorrectly that will be highlighted.
     * @param isPlayerShop Confirmation whether the sign is for a player or server shop.
     */
    private void displayInvalidFields(SignChangeEvent e, int[] incorrectLines, boolean isPlayerShop) {
        if (isPlayerShop) {
            e.setLine(0, ChatUtils.translateToColor("&4&l[Shop]"));
        } else {
            e.setLine(0, ChatUtils.translateToColor("&4&l[Server Shop]"));
        }

        if (incorrectLines[1] == 1) {
            e.setLine(1, ChatUtils.translateToColor("&4&l" + ChatUtils.stripColorFormatting(e.getLine(1))));
        }
        if (incorrectLines[2] == 1) {
            e.setLine(2, ChatUtils.translateToColor("&4&l" + ChatUtils.stripColorFormatting(e.getLine(2))));
        }
        if (incorrectLines[3] == 1) {
            e.setLine(3, ChatUtils.translateToColor("&4&l" + ChatUtils.stripColorFormatting(e.getLine(3))));
        }
    }

    /**
     * Removes the shop at the location if it was previously a shop before making a change to the sign.
     *
     * @param e The event.
     * @return Confirmation whether the shop was successfully removed.
     */
    private boolean canShopBeRemoved(SignChangeEvent e) {
        Location loc = e.getBlock().getLocation();
        Shop shop = ShopUtils.getShopFromLocation(loc);
        if (Objects.nonNull(shop)) {
            ShopUtils.removeShop(shop);

            // Clears lines of all color formatting
            e.setLine(0, ChatUtils.stripColorFormatting(e.getLine(0)));
            e.setLine(1, ChatUtils.stripColorFormatting(e.getLine(1)));
            e.setLine(2, ChatUtils.stripColorFormatting(e.getLine(2)));
            e.setLine(3, ChatUtils.stripColorFormatting(e.getLine(3)));

            return true;
        } else {
            return false;
        }
    }
}
