package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Shop;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.block.ShulkerBox;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class ShopUtils {

    private static final HashMap<UUID, List<Shop>> shops = new HashMap<>();
    private static final HashMap<Shop, ItemDisplay> shopToHologram = new HashMap<>();

    /**
     * Confirms whether the location (a sign) is a player or server shop or not.
     *
     * @param location The location of the sign.
     * @return Confirmation whether the location is a player or server shop or not.
     */
    public boolean isSignPlayerShop(Location location) {
        return Objects.nonNull(getShopFromLocation(location));
    }

    /**
     * Provides the current list of player shops.
     *
     * @return The list of player shops.
     */
    public static HashMap<UUID, List<Shop>> getShops() {
        return shops;
    }

    /**
     * Provides the shop at the input sign location.
     *
     * @param location The location of the sign.
     * @return The player shop if it exists.
     */
    public static Shop getShopFromLocation(Location location) {
        for (UUID uuid : shops.keySet()) {
            for (Shop shop : shops.get(uuid)) {
                if (shop.getLocation().equals(location)) {
                    return shop;
                }
            }
        }
        return null;
    }

    /**
     * Returns the chest block associated with a shop sign, or null if none.
     *
     * @param signBlock The sign block.
     * @return The container block, or null.
     */
    public static Block getChestBlockForSign(Block signBlock) {
        Block below = signBlock.getRelative(BlockFace.DOWN);
        if (AranarthUtils.isContainerBlock(below)) {
            return below;
        }
        if (signBlock.getBlockData() instanceof WallSign wallSign) {
            BlockFace attachedFace = wallSign.getFacing().getOppositeFace();
            Block attached = signBlock.getRelative(attachedFace);
            if (AranarthUtils.isContainerBlock(attached)) {
                return attached;
            }
        }
        return null;
    }

    /**
     * Returns the shop whose sign is on any face of the given container block, or null if none.
     * Checks the block above and all four cardinal wall-sign faces.
     *
     * @param container The container block.
     * @return The shop, or null.
     */
    public static Shop getShopForContainer(Block container) {
        Shop above = getShopFromLocation(container.getRelative(BlockFace.UP).getLocation());
        if (Objects.nonNull(above)) {
            return above;
        }
        for (BlockFace face : new BlockFace[]{BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Block adjacent = container.getRelative(face);
            if (adjacent.getBlockData() instanceof WallSign ws && ws.getFacing() == face) {
                Shop shop = getShopFromLocation(adjacent.getLocation());
                if (Objects.nonNull(shop)) {
                    return shop;
                }
            }
        }
        return null;
    }

    /**
     * Adding the input shop by the associated UUID.
     *
     * @param uuid The UUID. Null if it is a server shop.
     * @param newShop The new player shop.
     */
    public static void addShop(UUID uuid, Shop newShop) {
        List<Shop> uuidShops = shops.get(uuid);
        if (Objects.isNull(uuidShops)) {
            uuidShops = new ArrayList<>();
        }
        uuidShops.add(newShop);
        shops.put(uuid, uuidShops);
    }

    /**
     * Handles the logic of creating or updating a shop.
     *
     * @param e The event.
     * @param player The player who created the shop.
     * @param shopItem The item being bought or sold in the shop.
     * @param quantity The quantity of the item being bought or sold in the shop.
     * @param buyPrice The price to buy the item from the shop.
     * @param sellPrice The price to sell the item to the shop.
     */
    public static void createOrUpdateShop(SignChangeEvent e, Player player, ItemStack shopItem, int quantity, double buyPrice, double sellPrice) {
        HashMap<UUID, List<Shop>> shops = ShopUtils.getShops();
        if (Objects.isNull(shops)) {
            shops = new HashMap<>();
        }

        List<Shop> playerShops = null;
        UUID uuid = null;
        if (Objects.nonNull(player)) {
            uuid = player.getUniqueId();
        }

        playerShops = shops.get(uuid);
        if (Objects.isNull(playerShops)) {
            playerShops = new ArrayList<>();
        }

        Block sign = e.getBlock();
        Location loc = sign.getLocation();
        Shop existingShop = ShopUtils.getShopFromLocation(loc);

        // If the shop exists, remove it
        if (Objects.nonNull(existingShop)) {
            ShopUtils.removeShop(existingShop);
        }

        Shop newShop = new Shop(uuid, e.getBlock().getLocation(), shopItem, quantity, buyPrice, sellPrice);
        ShopUtils.addShop(uuid, newShop);
        if (Objects.nonNull(player)) {
            e.setLine(0, ChatUtils.translateToColor("&6&l[Shop]"));
            e.setLine(1, ChatUtils.translateToColor("&0&l" + ChatUtils.stripColorFormatting(e.getLines()[1]).toUpperCase()));
            e.setLine(2, ChatUtils.translateToColor(fixPriceLine(ChatUtils.stripColorFormatting(e.getLines()[2])).toUpperCase()));
            e.setLine(3, ChatUtils.translateToColor("&0" + player.getName()));
        } else {
            e.setLine(0, ChatUtils.translateToColor("&6&l[Server Shop]"));
            e.setLine(1, ChatUtils.translateToColor("&0&l" + ChatUtils.stripColorFormatting(e.getLines()[1]).toUpperCase()));
            e.setLine(2, ChatUtils.translateToColor(fixPriceLine(ChatUtils.stripColorFormatting(e.getLines()[2]).toUpperCase())));
            e.setLine(3, ChatUtils.getFormattedItemName(shopItem.getType().name()));
        }

        if (Objects.isNull(existingShop)) {
            e.getPlayer().sendMessage(ChatUtils.chatMessage(Lang.getFor(e.getPlayer(), "shop.created")));
        } else {
            e.getPlayer().sendMessage(ChatUtils.chatMessage(Lang.getFor(e.getPlayer(), "shop.updated")));
        }

        initializeShopHologram(newShop);
        refreshShopStock(newShop);
        e.getPlayer().playSound(e.getPlayer(), Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
    }

    /**
     * Removes redundant decimal values from the price line.
     *
     * @param line The line.
     * @return The line without the extra decimal values.
     */
    private static String fixPriceLine(String line) {
        String[] parts = line.split(" ");
        // Cannot use the Currency formatter as it would take up extra characters
        DecimalFormat df = new DecimalFormat("0.00");
        if (parts[0].equalsIgnoreCase("B")) {
            if (parts.length == 2) {
                double priceAsDouble = Double.parseDouble(parts[1]);
                double trimmedPrice = Double.parseDouble(df.format(priceAsDouble));
                String asString = (trimmedPrice + "");
                if (asString.contains(".")) {
                    String decimalAmount = asString.split("\\.")[1];
                    if (decimalAmount.equals("0") || decimalAmount.equals("00")) {
                        return "&0&lB &r" + asString.split("\\.")[0];
                    }
                }
                return "&0&lB &r" + trimmedPrice;
            } else {
                double buyPriceAsDouble = Double.parseDouble(parts[1]);
                double trimmedBuyPrice = Double.parseDouble(df.format(buyPriceAsDouble));
                double sellPriceAsDouble = Double.parseDouble(parts[4]);
                double trimmedSellPrice = Double.parseDouble(df.format(sellPriceAsDouble));
                String buyAsString = (trimmedBuyPrice + "");
                if (buyAsString.contains(".")) {
                    String decimalAmount = buyAsString.split("\\.")[1];
                    if (decimalAmount.equals("0") || decimalAmount.equals("00")) {
                        buyAsString = "&0&lB &r" + buyAsString.split("\\.")[0];
                    } else {
                        buyAsString = "&0&lB &r" + buyAsString;
                    }
                }
                String sellAsString = (trimmedSellPrice + "");
                if (sellAsString.contains(".")) {
                    String decimalAmount = sellAsString.split("\\.")[1];
                    if (decimalAmount.equals("0") || decimalAmount.equals("00")) {
                        sellAsString = "&0&lS &r" + sellAsString.split("\\.")[0];
                    } else {
                        sellAsString = "&0&lS &r" + sellAsString;
                    }
                }

                return buyAsString + " | " + sellAsString;
            }
        } else {
            double priceAsDouble = Double.parseDouble(parts[1]);
            double trimmedPrice = Double.parseDouble(df.format(priceAsDouble));
            String asString = (trimmedPrice + "");
            if (asString.contains(".")) {
                String decimalAmount = asString.split("\\.")[1];
                if (decimalAmount.equals("0") || decimalAmount.equals("00")) {
                    return "&0&lS &r" + asString.split("\\.")[0];
                }
            }
            return "&0&lS &r" + trimmedPrice;
        }
    }

    /**
     * Removes the shop from the shops hashmap.
     *
     * @param shop The shop.
     */
    public static void removeShop(Shop shop) {
        List<Shop> uuidShops = shops.get(shop.getUuid());
        int shopSlotToDelete = -1;
        for (int i = 0; i < uuidShops.size(); i++) {
            if (uuidShops.get(i).equals(shop)) {
                shopSlotToDelete = i;
                break;
            }
        }

        // Only delete if a shop was found
        if (shopSlotToDelete != -1) {
            removeShopHologram(shop);
            uuidShops.remove(shopSlotToDelete);
            shops.put(shop.getUuid(), uuidShops);
        }
    }

    /**
     * Creates a hologram of the shop item.
     *
     * @param shop The shop.
     */
    public static void initializeShopHologram(Shop shop) {
        if (Objects.nonNull(shop)) {
            ItemStack item = shop.getItem().clone();
            item.setAmount(1);

            Location loc;
            // Player shop - anchor the hologram above the chest regardless of where the sign is
            if (Objects.nonNull(shop.getUuid())) {
                Block chestBlock = getChestBlockForSign(shop.getLocation().getBlock());
                loc = (Objects.nonNull(chestBlock) ? chestBlock.getLocation() : shop.getLocation()).clone();
                loc.add(0.5, 1.15, 0.5);
            } else {
                // Server shop
                loc = shop.getLocation().clone();
                loc.add(0.5, 1.15, 0.5);
            }

            // Remove any pre-existing holograms at this location
            // Major lag without this check, as it piles up over time
            BoundingBox box = BoundingBox.of(loc, 0.5, 3, 0.5);
            for (Entity entity : loc.getWorld().getNearbyEntities(box)) {
                if (entity instanceof ItemDisplay) {
                    entity.remove();
                }
            }

            ItemDisplay hologram = loc.getWorld().spawn(loc, ItemDisplay.class);
            hologram.setItemStack(item);
            hologram.setBillboard(Display.Billboard.CENTER);
            hologram.setGravity(false);
            hologram.setVelocity(new Vector(0, 0, 0));
            hologram.setInvulnerable(true);
            hologram.setPersistent(false);

            // Decreases the size of the display
            Vector3f scale = new Vector3f(0.35F, 0.35F, 0.35F);
            Quaternionf rotate180 = new Quaternionf().rotateY((float) Math.PI);
            Transformation transformation = new Transformation(new Vector3f(0, 0, 0), rotate180, scale, new Quaternionf());
            hologram.setTransformation(transformation);

            shopToHologram.put(shop, hologram);
        }
    }

    /**
     * Removes a hologram of the shop item.
     *
     * @param shop The shop.
     */
    public static void removeShopHologram(Shop shop) {
        if (Objects.nonNull(shop)) {
            ItemDisplay hologram = shopToHologram.get(shop);
            if (Objects.nonNull(hologram)) {
                hologram.remove();

                // Bug when server is restarted that holograms are created and orphaned
                // This cleans them up
                Location loc = hologram.getLocation();
                BoundingBox box = BoundingBox.of(loc, 0.5, 3, 0.5);
                Collection<Entity> nearby = loc.getWorld().getNearbyEntities(box);
                for (Entity entity : nearby) {
                    if (entity instanceof ItemDisplay) {
                        entity.remove();
                    }
                }

                shopToHologram.put(shop, hologram);
                shopToHologram.remove(shop);
            }
        }
    }

    /**
     * Determines if the item is a shulker box (with block state meta).
     *
     * @param item The item to check.
     * @return True if the item is a shulker box.
     */
    private static boolean isShulkerBox(ItemStack item) {
        if (Objects.isNull(item)) {
            return false;
        }
        return item.getItemMeta() instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof ShulkerBox;
    }

    /**
     * Creates all holograms for all shops.
     */
    public static void initializeAllHolograms() {
        for (UUID uuid : shops.keySet()) {
            for (Shop shop : shops.get(uuid)) {
                Location loc = shop.getLocation();
                // Skip shops whose world isn't loaded on this server instance
                if (Objects.isNull(loc.getWorld())) {
                    continue;
                }
                // Only initialize holograms for loaded chunks - ChunkLoadEvent handles the rest
                if (loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
                    initializeShopHologram(shop);
                }
            }
        }
    }

    /**
     * Removes all holograms for all shops.
     */
    public static void removeAllHolograms() {
        for (UUID uuid : shops.keySet()) {
            for (Shop shop : shops.get(uuid)) {
                removeShopHologram(shop);
            }
        }
    }

    /**
     * Computes the "leave one per shulker slot" adjusted sell quantity for a bulk sale,
     * aligned down to the nearest multiple of the original shop unit. Used for preview messages.
     *
     * @param bulkShop The bulk shop returned by getBulkShop.
     * @param originalUnit The original shop's base quantity per transaction.
     * @param player The player selling.
     * @return The aligned quantity to display, or the bulk quantity if no adjustment applies.
     */
    public static int computeLeaveOneAdjustedQuantity(Shop bulkShop, int originalUnit, Player player) {
        if (isShulkerBox(bulkShop.getItem())) {
            return bulkShop.getQuantity();
        }

        int bulkQuantity = bulkShop.getQuantity();

        // Calculate how much shulker slots can contribute (amount - 1 per slot for maxStackSize > 1)
        int shulkerContribution = 0;
        for (ItemStack invItem : player.getInventory().getStorageContents()) {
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
                boolean isSameCropSeed = CropUtils.isSameSeasonalItem(shulkerItem, bulkShop.getItem());
                if (shulkerItem.isSimilar(bulkShop.getItem()) || isSameCropSeed) {
                    shulkerContribution += shulkerItem.getMaxStackSize() > 1
                            ? shulkerItem.getAmount() - 1
                            : 1;
                }
            }
        }

        // Count regular inventory contribution: clear all when shulkers contribute so the
        // preview matches the "clear inventory first" behaviour; otherwise cap at bulkQuantity.
        int regularContribution = 0;
        for (ItemStack invItem : player.getInventory().getStorageContents()) {
            if (Objects.isNull(invItem) || isShulkerBox(invItem)) {
                continue;
            }
            boolean isSameCropSeed = CropUtils.isSameSeasonalItem(invItem, bulkShop.getItem());
            if (invItem.isSimilar(bulkShop.getItem()) || isSameCropSeed) {
                regularContribution += invItem.getAmount();
                if (shulkerContribution == 0 && regularContribution >= bulkQuantity) {
                    regularContribution = bulkQuantity;
                    break;
                }
            }
        }

        int effectiveShulkerContribution = Math.min(shulkerContribution, Math.max(0, bulkQuantity - regularContribution));
        int actualQuantity = regularContribution + effectiveShulkerContribution;
        return (actualQuantity / originalUnit) * originalUnit;
    }

    /**
     * Computes the player's free inventory space for the given shop's item.
     */
    public static int computePlayerFreeSpaceForItem(Player player, Shop shop) {
        boolean shopItemIsShulker = isShulkerBox(shop.getItem());
        int free = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (Objects.isNull(item) || item.getType() == Material.AIR) {
                free += 64;
                continue;
            }
            boolean isSameCropSeed = CropUtils.isSameSeasonalItem(item, shop.getItem());
            if (item.isSimilar(shop.getItem()) || isSameCropSeed) {
                free += item.getMaxStackSize() - item.getAmount();
            }
        }
        if (!shopItemIsShulker && player.hasPermission("aranarth.shulker")) {
            for (ItemStack item : player.getInventory().getStorageContents()) {
                if (!isShulkerBox(item)) {
                    continue;
                }
                BlockStateMeta bsm = (BlockStateMeta) item.getItemMeta();
                ShulkerBox shulker = (ShulkerBox) bsm.getBlockState();
                for (ItemStack shulkerItem : shulker.getInventory().getContents()) {
                    if (Objects.isNull(shulkerItem)) {
                        continue;
                    }
                    boolean isSameCropSeed = CropUtils.isSameSeasonalItem(shulkerItem, shop.getItem());
                    if (shulkerItem.isSimilar(shop.getItem()) || isSameCropSeed) {
                        free += shulkerItem.getMaxStackSize() - shulkerItem.getAmount();
                    }
                }
            }
        }
        return free;
    }

    /**
     * Computes the player's total quantity of the given shop's item across their inventory and shulker boxes.
     */
    public static int computePlayerQuantityOfItem(Player player, Shop shop) {
        boolean shopItemIsShulker = isShulkerBox(shop.getItem());
        int quantity = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (Objects.isNull(item) || item.getType() == Material.AIR) {
                continue;
            }
            boolean isSameCropSeed = CropUtils.isSameSeasonalItem(item, shop.getItem());
            if (item.isSimilar(shop.getItem()) || isSameCropSeed) {
                quantity += item.getAmount();
            }
        }
        if (!shopItemIsShulker) {
            for (ItemStack item : player.getInventory().getStorageContents()) {
                if (!isShulkerBox(item)) {
                    continue;
                }
                BlockStateMeta bsm = (BlockStateMeta) item.getItemMeta();
                ShulkerBox shulker = (ShulkerBox) bsm.getBlockState();
                for (ItemStack shulkerItem : shulker.getInventory().getContents()) {
                    if (Objects.isNull(shulkerItem)) {
                        continue;
                    }
                    boolean isSameCropSeed = CropUtils.isSameSeasonalItem(shulkerItem, shop.getItem());
                    if (shulkerItem.isSimilar(shop.getItem()) || isSameCropSeed) {
                        quantity += shulkerItem.getAmount();
                    }
                }
            }
        }
        return quantity;
    }

    /**
     * Provides the full inventory of the shop's chest, including both halves of a double chest.
     *
     * @param shop The player shop.
     * @return The chest inventory, or null if the shop has no container.
     */
    public static Inventory getShopChestInventory(Shop shop) {
        Block chestBlock = getChestBlockForSign(shop.getLocation().getBlock());
        if (Objects.isNull(chestBlock) || !(chestBlock.getState() instanceof Container container)) {
            return null;
        }
        Inventory chestInventory = container.getInventory();
        if (chestInventory.getHolder() instanceof DoubleChest doubleChest) {
            chestInventory = doubleChest.getInventory();
        }
        return chestInventory;
    }

    /**
     * Determines whether customers can transact with the shop item inside shulker boxes in the shop chest.
     *
     * @param shop The player shop.
     * @return True if shulker box contents in the shop chest count toward the shop.
     */
    public static boolean isChestShulkerStockEnabled(Shop shop) {
        return Objects.nonNull(shop.getUuid()) && !isShulkerBox(shop.getItem()) && PermissionUtils.hasShulkerAssist(shop.getUuid());
    }

    /**
     * Computes the quantity of the shop's item currently in the shop chest.
     */
    public static int computeChestQuantityOfItem(Shop shop) {
        Inventory chestInventory = getShopChestInventory(shop);
        if (Objects.isNull(chestInventory)) {
            return 0;
        }
        int quantity = 0;
        for (ItemStack item : chestInventory.getContents()) {
            if (Objects.isNull(item) || item.getType() == Material.AIR) {
                continue;
            }
            boolean isSameCropSeed = CropUtils.isSameSeasonalItem(item, shop.getItem());
            if (item.isSimilar(shop.getItem()) || isSameCropSeed) {
                quantity += item.getAmount();
            }
        }
        if (isChestShulkerStockEnabled(shop)) {
            quantity += countShopItemInShulkers(chestInventory, shop);
        }
        return quantity;
    }

    /**
     * Counts the shop's item stored inside shulker boxes in the given inventory.
     *
     * @param inventory The inventory holding the shulker boxes.
     * @param shop The shop.
     * @return The quantity of the shop item inside shulker boxes.
     */
    private static int countShopItemInShulkers(Inventory inventory, Shop shop) {
        int quantity = 0;
        for (ItemStack item : inventory.getContents()) {
            if (!isShulkerBox(item)) {
                continue;
            }
            BlockStateMeta bsm = (BlockStateMeta) item.getItemMeta();
            ShulkerBox shulker = (ShulkerBox) bsm.getBlockState();
            for (ItemStack shulkerItem : shulker.getInventory().getContents()) {
                if (Objects.isNull(shulkerItem)) {
                    continue;
                }
                boolean isSameCropSeed = CropUtils.isSameSeasonalItem(shulkerItem, shop.getItem());
                if (shulkerItem.isSimilar(shop.getItem()) || isSameCropSeed) {
                    quantity += shulkerItem.getAmount();
                }
            }
        }
        return quantity;
    }

    /**
     * Determines whether the shop chest holds the shop item inside shulker boxes.
     *
     * @param shop The player shop.
     * @return True if any shulker box in the shop chest contains the shop item.
     */
    public static boolean hasShopItemInChestShulkers(Shop shop) {
        if (isShulkerBox(shop.getItem())) {
            return false;
        }
        Inventory chestInventory = getShopChestInventory(shop);
        return Objects.nonNull(chestInventory) && countShopItemInShulkers(chestInventory, shop) > 0;
    }

    /**
     * Computes the free space for the shop's item in the shop chest.
     * Sold items are only ever placed in loose chest slots, never inside shulker boxes.
     */
    public static int computeChestFreeSpaceForItem(Shop shop) {
        Inventory chestInventory = getShopChestInventory(shop);
        if (Objects.isNull(chestInventory)) {
            return 0;
        }
        int maxStackSize = shop.getItem().getMaxStackSize();
        int free = 0;
        for (ItemStack item : chestInventory.getStorageContents()) {
            if (Objects.isNull(item) || item.getType() == Material.AIR) {
                free += maxStackSize;
                continue;
            }
            boolean isSameCropSeed = CropUtils.isSameSeasonalItem(item, shop.getItem());
            if (item.isSimilar(shop.getItem()) || isSameCropSeed) {
                free += Math.max(0, item.getMaxStackSize() - item.getAmount());
            }
        }
        return free;
    }

    /**
     * Recounts the cached stock and free space of a player shop on the shops world, so the shop search stays accurate.
     *
     * @param shop The shop.
     */
    public static void refreshShopStock(Shop shop) {
        if (Objects.isNull(shop) || Objects.isNull(shop.getUuid()) || !ShopIslandUtils.SHOPS_WORLD.equals(shop.getWorldName())) {
            return;
        }
        Location loc = shop.getLocation();
        if (Objects.isNull(loc.getWorld()) || !loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
            return;
        }
        if (Objects.isNull(getShopChestInventory(shop))) {
            return;
        }
        int stock = computeChestQuantityOfItem(shop);
        int freeSpace = computeChestFreeSpaceForItem(shop);
        if (stock == shop.getStock() && freeSpace == shop.getFreeSpace()) {
            return;
        }
        shop.setStock(stock);
        shop.setFreeSpace(freeSpace);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishShopStockUpdate(shop);
        }
    }

    /**
     * Recounts the cached stock of every player shop on the shops world that is in a loaded chunk.
     */
    public static void refreshAllShopStock() {
        for (Map.Entry<UUID, List<Shop>> entry : shops.entrySet()) {
            if (Objects.isNull(entry.getKey())) {
                continue;
            }
            for (Shop shop : entry.getValue()) {
                refreshShopStock(shop);
            }
        }
    }

    /**
     * Recounts the cached stock of the registered shop at the given sign location.
     *
     * @param signLocation The location of the shop sign.
     */
    public static void refreshShopStockAt(Location signLocation) {
        refreshShopStock(getShopFromLocation(signLocation));
    }

    /**
     * Provides the shop with its quantities and prices maxed out, tailored to the player making the transaction.
     *
     * @param shop The original shop object.
     * @param player The player that is interacting with the shop.
     * @param isBuying Whether the player is buying or not from the shop.
     * @return The bulk variant of the shop.
     */
    public static Shop getBulkShop(Shop shop, Player player, boolean isBuying) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

        int playerFreeInventorySpace = 0;
        int playerQuantityOfShopItem = 0;

        // Calculates the available space for the item, and the quantity already in the player's inventory
        boolean shopItemIsShulker = isShulkerBox(shop.getItem());
        for (ItemStack inventoryItem : player.getInventory().getStorageContents().clone()) {
            if (Objects.isNull(inventoryItem) || inventoryItem.getType() == Material.AIR) {
                playerFreeInventorySpace += 64;
                continue;
            }

            // Each month changes the lore of crop seeds, must consider that
            boolean isSameCropSeed = CropUtils.isSameSeasonalItem(inventoryItem, shop.getItem());
            if (inventoryItem.isSimilar(shop.getItem()) || isSameCropSeed) {
                playerQuantityOfShopItem += inventoryItem.getAmount();
                int extraSpaceInStack = inventoryItem.getMaxStackSize() - inventoryItem.getAmount();
                if (extraSpaceInStack > 0) {
                    playerFreeInventorySpace += extraSpaceInStack;
                }
            }
        }

        // Also count items inside shulker boxes in the player's inventory
        if (!shopItemIsShulker) {
            for (ItemStack inventoryItem : player.getInventory().getStorageContents().clone()) {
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
                        playerQuantityOfShopItem += shulkerItem.getAmount();
                    }
                }
            }
            // Also count non-full stacks inside shulker boxes as additional space for players with aranarth.shulker
            if (player.hasPermission("aranarth.shulker")) {
                for (ItemStack inventoryItem : player.getInventory().getStorageContents().clone()) {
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
                            playerFreeInventorySpace += shulkerItem.getMaxStackSize() - shulkerItem.getAmount();
                        }
                    }
                }
            }
        }

        int chestFreeInventorySpace = 0;
        int chestQuantityOfShopItem = 0;

        // Calculates the available space for the item, and the quantity already in the chest's inventory
        // Only for player shops
        if (Objects.nonNull(shop.getUuid())) {
            chestFreeInventorySpace = computeChestFreeSpaceForItem(shop);
            chestQuantityOfShopItem = computeChestQuantityOfItem(shop);
        }

        // Buying
        if (isBuying) {
            int bulkQuantity = shop.getQuantity();
            double bulkBuyPrice = shop.getBuyPrice();
            boolean canPurchaseMore = true;
            int multiplier = 2;

            // Calculate if the quantity can be purchased with the new multiplier
            while (canPurchaseMore) {
                int newQuantity = shop.getQuantity() * multiplier;
                double newBuyPrice = shop.getBuyPrice() * multiplier;

                // Verifies the player will have enough balance
                if (aranarthPlayer.getBalance() < newBuyPrice) {
                    canPurchaseMore = false;
                }

                // Verifies the player will have enough inventory space
                if (playerFreeInventorySpace < newQuantity) {
                    canPurchaseMore = false;
                }

                // If a player shop, verify the chest has enough of the item
                if (Objects.nonNull(shop.getUuid())) {
                    if (chestQuantityOfShopItem < newQuantity) {
                        canPurchaseMore = false;
                    }
                }

                // Increase to the next multiplier to see if it can be purchased
                if (canPurchaseMore) {
                    bulkBuyPrice = newBuyPrice;
                    bulkQuantity = newQuantity;
                    multiplier++;
                }
            }
            return new Shop(shop.getUuid(), shop.getLocation(), shop.getItem().clone(), bulkQuantity, bulkBuyPrice, 0);
        } else {
            // Selling
            int bulkQuantity = shop.getQuantity();
            double bulkSellPrice = shop.getSellPrice();
            boolean canSellMore = true;
            int multiplier = 2;

            // Calculate if the quantity can be sold with the new multiplier
            while (canSellMore) {
                int newQuantity = shop.getQuantity() * multiplier;
                double newSellPrice = shop.getSellPrice() * multiplier;

                // Verifies the player has enough of the item to sell
                if (playerQuantityOfShopItem < newQuantity) {
                    canSellMore = false;
                }

                // If a player shop
                if (Objects.nonNull(shop.getUuid())) {
                    // Verifies there is enough space in the chest for the items to be sold
                    if (chestFreeInventorySpace < newQuantity) {
                        canSellMore = false;
                    }

                    // Verifies the owner of the shop will have enough balance
                    if (AranarthUtils.getPlayer(shop.getUuid()).getBalance() < newSellPrice) {
                        canSellMore = false;
                    }
                }

                // Increase to the next multiplier to see if it can be sold
                if (canSellMore) {
                    bulkSellPrice = newSellPrice;
                    bulkQuantity = newQuantity;
                    multiplier++;
                }
            }
            return new Shop(shop.getUuid(), shop.getLocation(), shop.getItem().clone(), bulkQuantity, 0, bulkSellPrice);
        }
    }
}
