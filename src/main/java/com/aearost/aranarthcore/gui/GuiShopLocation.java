package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Shop;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.aearost.aranarthcore.utils.ShopIslandUtils;
import com.aearost.aranarthcore.utils.ShopUtils;
import com.aearost.aranarthcore.utils.TradeMarketUtils;
import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GuiShopLocation {

    public static final String TITLE_KEY = "gui.shoplocation.title";
    public static final int ITEMS_START = 9;
    public static final int ITEMS_END = 44; // Inclusive
    public static final int ITEMS_PER_PAGE = ITEMS_END - ITEMS_START + 1; // 36
    public static final int SLOT_SEARCH = 4;
    public static final int SLOT_PREV = 45;
    public static final int SLOT_CLOSE = 49;
    public static final int SLOT_NEXT = 53;

    public static final Map<UUID, Integer> playerPage = new HashMap<>();
    private static final Set<UUID> awaitingSearch = new HashSet<>();
    private static final Map<UUID, String> activeFilters = new HashMap<>();
    // The shop order each viewer was shown, so clicks resolve to the same shop even if earnings change meanwhile
    private static final Map<UUID, List<UUID>> playerShopOrder = new HashMap<>();
    // The search results each viewer was shown, so clicks resolve to the same shop even if stock changes meanwhile
    private static final Map<UUID, List<Shop>> playerSearchResults = new HashMap<>();

    // Thread pool for parallel skin fetches - keeps fetches concurrent without spawning unbounded threads
    private static final ExecutorService SKIN_EXECUTOR = Executors.newFixedThreadPool(8);

    private final Player player;
    private final Inventory gui;

    private GuiShopLocation(Player player, int pageNum, String filter, List<UUID> shopOrder, Map<UUID, PlayerProfile> profiles) {
        this.player = player;
        this.gui = build(pageNum, filter, shopOrder, profiles);
    }

    public void openGui() {
        player.closeInventory();
        if (Objects.nonNull(gui)) {
            player.openInventory(gui);
        }
    }

    public void populateInto(Inventory inv) {
        if (Objects.isNull(gui)) {
            return;
        }
        for (int i = 0; i < gui.getSize(); i++) {
            inv.setItem(i, gui.getItem(i));
        }
    }

    /**
     * Opens the shop location GUI. If a filter is active, builds synchronously (no skulls needed).
     * Otherwise, loads shop earnings from the database so the most profitable shops are listed first,
     * then fetches all skull profiles in parallel before opening so the delay is
     * one request latency instead of N * request latency.
     */
    public static void open(Player player, int pageNum) {
        String filter = activeFilters.get(player.getUniqueId());
        if (Objects.nonNull(filter)) {
            playerPage.put(player.getUniqueId(), pageNum);
            new GuiShopLocation(player, pageNum, filter, Collections.emptyList(), Collections.emptyMap()).openGui();
            return;
        }

        // Earnings are read from the database so sales made on both servers are reflected
        CompletableFuture.supplyAsync(PersistenceUtils::loadShopEarningsFromDatabase, SKIN_EXECUTOR).thenAccept(earnings ->
                Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () ->
                        fetchProfilesAndOpen(player, pageNum, getShopOwnersByEarnings(earnings))));
    }

    /**
     * Provides every shop island owner, sorted by highest net shop earnings, then by nickname.
     *
     * @param earnings The net shop earnings of each shop owner.
     * @return The sorted shop island owners.
     */
    private static List<UUID> getShopOwnersByEarnings(Map<UUID, Double> earnings) {
        List<UUID> uuidList = new ArrayList<>(AranarthUtils.getShopLocations().keySet());
        uuidList.removeIf(Objects::isNull);
        uuidList.sort(Comparator.comparingDouble((UUID uuid) -> earnings.getOrDefault(uuid, 0.0)).reversed()
                .thenComparing(uuid -> {
                    AranarthPlayer owner = AranarthUtils.getPlayer(uuid);
                    return Objects.nonNull(owner) ? ChatUtils.stripColorFormatting(owner.getNickname()).toLowerCase() : "";
                }));
        return uuidList;
    }

    /**
     * Provides the shop order the player was last shown in the default view.
     *
     * @param uuid The player's UUID.
     * @return The shop owners in the order they were displayed.
     */
    public static List<UUID> getShopOrder(UUID uuid) {
        return playerShopOrder.getOrDefault(uuid, Collections.emptyList());
    }

    private static void fetchProfilesAndOpen(Player player, int pageNum, List<UUID> shopOrder) {
        int startIndex = pageNum * ITEMS_PER_PAGE;
        List<UUID> pageUuids = new ArrayList<>();
        for (int i = startIndex; i < Math.min(startIndex + ITEMS_PER_PAGE, shopOrder.size()); i++) {
            pageUuids.add(shopOrder.get(i));
        }

        // Kick off all skin fetches in parallel, then open the GUI once all are ready
        List<CompletableFuture<Map.Entry<UUID, PlayerProfile>>> futures = new ArrayList<>();
        for (UUID uuid : pageUuids) {
            futures.add(CompletableFuture.supplyAsync(() -> {
                OfflinePlayer op = Bukkit.getOfflinePlayer(uuid);
                PlayerProfile profile = Bukkit.createProfile(uuid, op.getName());
                profile.complete(true);
                return Map.entry(uuid, profile);
            }, SKIN_EXECUTOR));
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).thenRun(() -> {
            Map<UUID, PlayerProfile> profiles = new LinkedHashMap<>();
            for (CompletableFuture<Map.Entry<UUID, PlayerProfile>> f : futures) {
                Map.Entry<UUID, PlayerProfile> entry = f.join();
                profiles.put(entry.getKey(), entry.getValue());
            }
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                playerPage.put(player.getUniqueId(), pageNum);
                playerShopOrder.put(player.getUniqueId(), shopOrder);
                new GuiShopLocation(player, pageNum, null, shopOrder, profiles).openGui();
            });
        });
    }

    /**
     * Rebuilds the GUI in-place into an already-open inventory (filter mode only, no async needed).
     */
    public static void refreshInPlace(Player player, int pageNum, String filter, Inventory inv) {
        playerPage.put(player.getUniqueId(), pageNum);
        new GuiShopLocation(player, pageNum, filter, Collections.emptyList(), Collections.emptyMap()).populateInto(inv);
    }

    private Inventory build(int pageNum, String filter, List<UUID> shopOrder, Map<UUID, PlayerProfile> profiles) {
        Inventory inv = GuiHolder.create(player, 54, Lang.getFor(player, TITLE_KEY));

        ItemStack grayPane = makeGlass(Material.GRAY_STAINED_GLASS_PANE);

        // Top border row
        for (int i = 0; i < 9; i++) {
            inv.setItem(i, grayPane);
        }

        // Search or back button at slot 4
        if (Objects.nonNull(filter)) {
            ItemStack back = new ItemStack(Material.ARROW);
            ItemMeta backMeta = back.getItemMeta();
            backMeta.setDisplayName(Lang.getFor(player, "gui.shoplocation.back"));
            List<String> backLore = new ArrayList<>();
            backLore.add(Lang.getFor(player, "gui.shoplocation.searching", "filter", filter));
            backLore.add(Lang.getFor(player, "gui.shoplocation.return_all"));
            backMeta.setLore(backLore);
            back.setItemMeta(backMeta);
            inv.setItem(SLOT_SEARCH, back);
        } else {
            ItemStack search = new ItemStack(Material.SPYGLASS);
            ItemMeta searchMeta = search.getItemMeta();
            searchMeta.setDisplayName(Lang.getFor(player, "gui.shoplocation.search"));
            List<String> searchLore = new ArrayList<>();
            searchLore.add(Lang.getFor(player, "gui.shoplocation.search_lore"));
            searchMeta.setLore(searchLore);
            search.setItemMeta(searchMeta);
            inv.setItem(SLOT_SEARCH, search);
        }

        // Compute total pages
        List<Shop> results = Collections.emptyList();
        if (Objects.nonNull(filter)) {
            results = getFilteredShops(filter);
            playerSearchResults.put(player.getUniqueId(), results);
        }
        int totalEntries = (Objects.nonNull(filter))
                ? results.size()
                : shopOrder.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalEntries / ITEMS_PER_PAGE));
        int safePage = Math.min(pageNum, totalPages - 1);

        // Bottom border row
        for (int i = 45; i < 54; i++) {
            inv.setItem(i, grayPane);
        }

        // Prev button
        if (safePage > 0) {
            inv.setItem(SLOT_PREV, makeNavButton(Material.ARROW,
                    Lang.getFor(player, "gui.shoplocation.prev"),
                    Lang.getFor(player, "gui.shoplocation.page", "n", String.valueOf(safePage), "total", String.valueOf(totalPages))));
        } else {
            inv.setItem(SLOT_PREV, makeGlass(Material.RED_STAINED_GLASS_PANE));
        }

        // Close / page indicator button
        ItemStack closeBtn = new ItemStack(Material.BARRIER);
        ItemMeta closeMeta = closeBtn.getItemMeta();
        closeMeta.setDisplayName(Lang.getFor(player, "gui.shoplocation.close"));
        closeMeta.setLore(Collections.singletonList(
                Lang.getFor(player, "gui.shoplocation.page", "n", String.valueOf(safePage + 1), "total", String.valueOf(totalPages))));
        closeBtn.setItemMeta(closeMeta);
        inv.setItem(SLOT_CLOSE, closeBtn);

        // Next button
        if (safePage < totalPages - 1) {
            inv.setItem(SLOT_NEXT, makeNavButton(Material.ARROW,
                    Lang.getFor(player, "gui.shoplocation.next"),
                    Lang.getFor(player, "gui.shoplocation.page", "n", String.valueOf(safePage + 2), "total", String.valueOf(totalPages))));
        } else {
            inv.setItem(SLOT_NEXT, makeGlass(Material.RED_STAINED_GLASS_PANE));
        }

        // Fill content area
        int guiSlot = ITEMS_START;
        if (Objects.nonNull(filter)) {
            // Search results: show shop items matching the filter
            int start = safePage * ITEMS_PER_PAGE;
            int end = Math.min(start + ITEMS_PER_PAGE, results.size());
            for (int i = start; i < end; i++) {
                Shop shop = results.get(i);
                AranarthPlayer owner = AranarthUtils.getPlayer(shop.getUuid());
                String defaultName = owner.getNickname() + "&7's Shop";
                String shopName = AranarthUtils.getShopName(shop.getUuid(), defaultName);

                ItemStack displayItem = shop.getItem().clone();
                ItemMeta meta = displayItem.getItemMeta();
                if (Objects.isNull(meta)) {
                    meta = Bukkit.getItemFactory().getItemMeta(displayItem.getType());
                }
                if (Objects.nonNull(meta)) {
                    List<String> lore = new ArrayList<>();
                    lore.add(Lang.getFor(player, "gui.shoplocation.result_seller", "name", ChatUtils.translateToColor(shopName)));
                    if (shop.getBuyPrice() > 0) {
                        lore.add(Lang.getFor(player, "gui.shoplocation.result_buy",
                                "price", TradeMarketUtils.formatPrice(shop.getBuyPrice()),
                                "qty", String.valueOf(shop.getQuantity())));
                        // Shops that have not been counted yet show no stock line
                        if (shop.getStock() >= 0) {
                            if (shop.getStock() >= shop.getQuantity()) {
                                lore.add(Lang.getFor(player, "gui.shoplocation.result_stock",
                                        "amount", String.valueOf(shop.getStock())));
                            } else {
                                lore.add(Lang.getFor(player, "gui.shoplocation.result_out_of_stock"));
                            }
                        }
                    }
                    if (shop.getSellPrice() > 0) {
                        lore.add(Lang.getFor(player, "gui.shoplocation.result_sell",
                                "price", TradeMarketUtils.formatPrice(shop.getSellPrice()),
                                "qty", String.valueOf(shop.getQuantity())));
                        double ownerBalance = owner.getBalance();
                        if (shop.getFreeSpace() >= 0 && shop.getFreeSpace() < shop.getQuantity()) {
                            lore.add(Lang.getFor(player, "gui.shoplocation.result_container_full"));
                        } else if (ownerBalance < shop.getSellPrice()) {
                            lore.add(Lang.getFor(player, "gui.shoplocation.result_owner_broke"));
                        } else if (shop.getFreeSpace() >= 0) {
                            // Limited by both the chest space and how many sales the owner can pay for
                            int transactions = Math.min(shop.getFreeSpace() / shop.getQuantity(), (int) (ownerBalance / shop.getSellPrice()));
                            lore.add(Lang.getFor(player, "gui.shoplocation.result_capacity",
                                    "amount", String.valueOf(transactions * shop.getQuantity())));
                        }
                    }
                    lore.add(Lang.getFor(player, "gui.shoplocation.result_click"));
                    meta.setLore(lore);
                    displayItem.setItemMeta(meta);
                }
                inv.setItem(guiSlot++, displayItem);
            }
        } else {
            // Default view: show player shop owner heads, most profitable first
            int start = safePage * ITEMS_PER_PAGE;
            int end = Math.min(start + ITEMS_PER_PAGE, shopOrder.size());
            for (int i = start; i < end; i++) {
                UUID uuid = shopOrder.get(i);
                AranarthPlayer shopOwnerPlayer = AranarthUtils.getPlayer(uuid);
                ItemStack shopItem = new ItemStack(Material.PLAYER_HEAD);
                SkullMeta shopItemMeta = (SkullMeta) shopItem.getItemMeta();

                PlayerProfile profile = profiles.get(uuid);
                if (Objects.nonNull(profile)) {
                    shopItemMeta.setPlayerProfile(profile);
                }

                String defaultName = shopOwnerPlayer.getNickname() + "'s Shop";
                String shopDisplayName = AranarthUtils.getShopName(uuid, defaultName);
                shopItemMeta.setDisplayName(Lang.getFor(player, "gui.shoplocation.shop_name", "name", shopDisplayName));
                shopItem.setItemMeta(shopItemMeta);
                inv.setItem(guiSlot++, shopItem);
            }
        }

        // Fill remaining content slots with gray pane
        while (guiSlot <= ITEMS_END) {
            inv.setItem(guiSlot++, grayPane);
        }

        return inv;
    }

    /**
     * Returns all shops in the shops world matching the given filter (case-insensitive item name match)
     * that can currently be bought from or sold to, sorted alphabetically by item name then by shop owner name.
     */
    public static List<Shop> getFilteredShops(String filter) {
        String lowerFilter = filter.toLowerCase();
        List<Shop> results = new ArrayList<>();
        for (Map.Entry<UUID, List<Shop>> entry : ShopUtils.getShops().entrySet()) {
            if (Objects.isNull(entry.getKey())) {
                continue; // skip server shops
            }
            AranarthPlayer owner = AranarthUtils.getPlayer(entry.getKey());
            if (Objects.isNull(owner)) {
                continue;
            }
            for (Shop shop : entry.getValue()) {
                if (!ShopIslandUtils.SHOPS_WORLD.equals(shop.getWorldName())) {
                    continue;
                }
                if (!canBuyFrom(shop) && !canSellTo(shop, owner)) {
                    continue;
                }
                ItemStack item = shop.getItem();
                if (Objects.isNull(item)) {
                    continue;
                }
                String itemName;
                if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
                    itemName = ChatUtils.stripColorFormatting(item.getItemMeta().getDisplayName()).toLowerCase();
                } else {
                    itemName = item.getType().name().replace("_", " ").toLowerCase();
                }
                if (itemName.contains(lowerFilter)) {
                    results.add(shop);
                }
            }
        }
        results.sort(Comparator.comparing((Shop s) -> {
            ItemStack item = s.getItem();
            if (Objects.nonNull(item) && item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
                return ChatUtils.stripColorFormatting(item.getItemMeta().getDisplayName()).toLowerCase();
            }
            return Objects.nonNull(item) ? item.getType().name().toLowerCase() : "";
        }).thenComparing(s -> {
            AranarthPlayer owner = AranarthUtils.getPlayer(s.getUuid());
            return Objects.nonNull(owner) ? owner.getNickname().toLowerCase() : "";
        }));
        return results;
    }

    /**
     * Determines whether a customer can buy at least one full transaction from the shop.
     *
     * @param shop The player shop.
     * @return True if the shop can be bought from.
     */
    private static boolean canBuyFrom(Shop shop) {
        return shop.getBuyPrice() > 0 && (shop.getStock() < 0 || shop.getStock() >= shop.getQuantity());
    }

    /**
     * Determines whether a customer can sell at least one full transaction to the shop.
     *
     * @param shop The player shop.
     * @param owner The shop owner, who pays for each sale.
     * @return True if the shop can be sold to.
     */
    private static boolean canSellTo(Shop shop, AranarthPlayer owner) {
        if (shop.getSellPrice() <= 0) {
            return false;
        }
        if (shop.getFreeSpace() >= 0 && shop.getFreeSpace() < shop.getQuantity()) {
            return false;
        }
        return owner.getBalance() >= shop.getSellPrice();
    }

    /**
     * Provides the search results the player was last shown.
     *
     * @param uuid The player's UUID.
     * @return The shops in the order they were displayed.
     */
    public static List<Shop> getSearchResults(UUID uuid) {
        return playerSearchResults.getOrDefault(uuid, Collections.emptyList());
    }

    public static void initiateSearch(Player player) {
        awaitingSearch.add(player.getUniqueId());
        player.closeInventory();
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shoplocation.search_prompt")));
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.type_cancel_abort")));
    }

    public static boolean isAwaitingSearch(UUID uuid) {
        return awaitingSearch.contains(uuid);
    }

    public static void handleSearchInput(Player player, String query) {
        awaitingSearch.remove(player.getUniqueId());
        if (query.equalsIgnoreCase("cancel")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.search_cancelled")));
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> open(player, 0));
            return;
        }
        activeFilters.put(player.getUniqueId(), query);
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            playerPage.put(player.getUniqueId(), 0);
            new GuiShopLocation(player, 0, query, Collections.emptyList(), Collections.emptyMap()).openGui();
        });
    }

    public static void clearFilter(UUID uuid) {
        activeFilters.remove(uuid);
        playerSearchResults.remove(uuid);
    }

    public static String getActiveFilter(UUID uuid) {
        return activeFilters.get(uuid);
    }

    private static ItemStack makeGlass(Material mat) {
        ItemStack pane = new ItemStack(mat);
        ItemMeta meta = pane.getItemMeta();
        meta.setDisplayName(" ");
        pane.setItemMeta(meta);
        return pane;
    }

    private static ItemStack makeNavButton(Material mat, String name, String loreText) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Collections.singletonList(loreText));
        item.setItemMeta(meta);
        return item;
    }
}
