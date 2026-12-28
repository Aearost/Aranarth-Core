package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.objects.ChatGameStat;
import com.aearost.aranarthcore.utils.ChatGameStatsUtils;
import com.aearost.aranarthcore.utils.ChatGameUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Displays the Top Guesses GUI, which ranks players by their chat game wins overall or in one game, and shows the
 * network totals of each game on its filter buttons.
 */
public class GuiTopGuesses {

    public static final String TITLE_KEY = "gui.topguesses.title";
    public static final int PAGE_SIZE = 45;
    public static final int PREVIOUS_SLOT = 45;
    public static final int ALL_GAMES_SLOT = 46;
    public static final int EXIT_SLOT = 49;
    public static final int NEXT_SLOT = 53;

    private static final ExecutorService skinExecutor = Executors.newFixedThreadPool(8);
    /** Viewer UUID - what their board currently shows, for the click handler. */
    private static final Map<UUID, BoardView> boardViews = new ConcurrentHashMap<>();

    private GuiTopGuesses() {
    }

    /**
     * Loads the leaderboard and the skins of the page async, then shows the board to the player, updating it in place
     * if the player already has it open.
     *
     * @param player The player viewing the GUI.
     * @param requestedPage The page, starting at 0.
     * @param filter The game to rank by, or null to rank by the overall totals.
     */
    public static void open(Player player, int requestedPage, ChatGameType filter) {
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            ChatGameStatsUtils.Leaderboard leaderboard = ChatGameStatsUtils.loadLeaderboard();
            List<UUID> sortedUuids = leaderboard.getSortedPlayers(filter);
            BoardView boardView = new BoardView(filter, sortedUuids, 0);
            // The board may have shrunk since the page was picked
            int pageNum = Math.max(0, Math.min(requestedPage, boardView.getPageCount() - 1));
            int startIndex = pageNum * PAGE_SIZE;
            List<UUID> pageUuids = sortedUuids.subList(Math.min(startIndex, sortedUuids.size()), Math.min(startIndex + PAGE_SIZE, sortedUuids.size()));

            loadProfiles(pageUuids).thenAccept(profiles -> Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                if (!player.isOnline()) {
                    return;
                }
                boardViews.put(player.getUniqueId(), new BoardView(filter, sortedUuids, pageNum));

                if (isOpen(player)) {
                    populate(player, player.getOpenInventory().getTopInventory(), leaderboard, sortedUuids, pageNum, filter, profiles);
                } else {
                    Inventory gui = GuiHolder.create(player, 54, Lang.getFor(player, TITLE_KEY));
                    populate(player, gui, leaderboard, sortedUuids, pageNum, filter, profiles);
                    player.openInventory(gui);
                }
            }));
        });
    }

    /**
     * Fetches the skins of the given players on a separate pool, as each one can take a web request.
     *
     * @param uuids The UUIDs of the players.
     * @return The completed profiles of each player, once all are fetched.
     */
    static CompletableFuture<Map<UUID, PlayerProfile>> loadProfiles(List<UUID> uuids) {
        List<CompletableFuture<PlayerProfile>> futures = new ArrayList<>();
        for (UUID uuid : uuids) {
            futures.add(CompletableFuture.supplyAsync(() -> {
                PlayerProfile profile = Bukkit.createProfile(uuid, Bukkit.getOfflinePlayer(uuid).getName());
                profile.complete(true);
                return profile;
            }, skinExecutor));
        }
        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).thenApply(ignored -> {
            Map<UUID, PlayerProfile> profiles = new HashMap<>();
            for (int i = 0; i < uuids.size(); i++) {
                profiles.put(uuids.get(i), futures.get(i).join());
            }
            return profiles;
        });
    }

    private static boolean isOpen(Player player) {
        String openTitle = ChatUtils.stripColorFormatting(player.getOpenInventory().getTitle());
        return GuiHolder.isGui(player.getOpenInventory()) && openTitle.equals(ChatUtils.stripColorFormatting(Lang.getFor(player, TITLE_KEY)));
    }

    private static void populate(Player player, Inventory gui, ChatGameStatsUtils.Leaderboard leaderboard, List<UUID> sortedUuids, int pageNum,
            ChatGameType filter, Map<UUID, PlayerProfile> profiles) {
        ItemStack blank = createItem(Material.LIGHT_GRAY_STAINED_GLASS_PANE, ChatUtils.translateToColor("&f"), List.of());
        int startIndex = pageNum * PAGE_SIZE;
        for (int slot = 0; slot < PAGE_SIZE; slot++) {
            if (startIndex + slot >= sortedUuids.size()) {
                gui.setItem(slot, blank);
                continue;
            }
            UUID uuid = sortedUuids.get(startIndex + slot);
            gui.setItem(slot, createHead(player, leaderboard, uuid, filter, profiles.get(uuid)));
        }

        for (int slot = PAGE_SIZE; slot < 54; slot++) {
            gui.setItem(slot, blank);
        }
        gui.setItem(PREVIOUS_SLOT, createItem(Material.RED_WOOL, Lang.getFor(player, "gui.page_prev"), List.of()));
        gui.setItem(EXIT_SLOT, createItem(Material.BARRIER, Lang.getFor(player, "gui.exit"), List.of()));
        gui.setItem(NEXT_SLOT, createItem(Material.LIME_WOOL, Lang.getFor(player, "gui.page_next"), List.of()));
        gui.setItem(ALL_GAMES_SLOT, createFilterButton(player, leaderboard, null, Objects.isNull(filter)));
        for (ChatGameType type : ChatGameType.values()) {
            gui.setItem(getGameSlot(type), createFilterButton(player, leaderboard, type, type == filter));
        }
    }

    private static ItemStack createHead(Player player, ChatGameStatsUtils.Leaderboard leaderboard, UUID uuid, ChatGameType filter, PlayerProfile profile) {
        List<String> lore = new ArrayList<>();
        if (Objects.isNull(filter)) {
            DatabaseManager.ChatGameEntry totals = leaderboard.getTotals(uuid);
            int highestStreak = Objects.nonNull(totals) ? totals.highestStreak() : 0;
            lore.add(Lang.getFor(player, "gui.topguesses.correct", "count", String.valueOf(Objects.nonNull(totals) ? totals.guessCount() : 0)));
            lore.add(Lang.getFor(player, "gui.topguesses.streak", "streak", highestStreak > 0 ? highestStreak + "x" : "N/A"));
            lore.add(Lang.getFor(player, "gui.topguesses.earned", "earnings", ChatGameUtils.formatMoney(Objects.nonNull(totals) ? totals.totalEarnings() : 0)));
            lore.add("");
            for (ChatGameType type : ChatGameType.values()) {
                ChatGameStat stat = leaderboard.getStat(uuid, type);
                lore.add(Lang.getFor(player, "gui.topguesses.game_line", "game", Lang.getFor(player, type.getNameLangKey()),
                        "wins", String.valueOf(stat.wins()), "time", formatTime(stat.bestTime())));
            }
        } else {
            ChatGameStat stat = leaderboard.getStat(uuid, filter);
            lore.add(Lang.getFor(player, "gui.topguesses.correct", "count", String.valueOf(stat.wins())));
            lore.add(Lang.getFor(player, "gui.topguesses.fastest", "time", formatTime(stat.bestTime())));
            lore.add(Lang.getFor(player, "gui.topguesses.earned", "earnings", ChatGameUtils.formatMoney(stat.earnings())));
        }
        lore.add("");
        lore.add(Lang.getFor(player, "gui.topguesses.view_stats"));

        ItemStack head = createItem(Material.PLAYER_HEAD, ChatUtils.translateToColor("&e" + leaderboard.getDisplayName(uuid)), lore);
        if (Objects.nonNull(profile) && head.getItemMeta() instanceof SkullMeta skullMeta) {
            skullMeta.setPlayerProfile(profile);
            head.setItemMeta(skullMeta);
        }
        return head;
    }

    /**
     * Creates the button that ranks the board by a game, showing that game's network totals.
     *
     * @param player The player viewing the GUI.
     * @param leaderboard The leaderboard.
     * @param type The game, or null for every game.
     * @param isSelected True if the board is ranked by this button's game.
     * @return The button.
     */
    private static ItemStack createFilterButton(Player player, ChatGameStatsUtils.Leaderboard leaderboard, ChatGameType type, boolean isSelected) {
        String gameName = Lang.getFor(player, Objects.isNull(type) ? "gui.topguesses.all_games" : type.getNameLangKey());
        List<String> lore = new ArrayList<>();
        lore.add(Lang.getFor(player, "gui.topguesses.rounds_won", "count", String.valueOf(leaderboard.getRoundsWon(type))));
        lore.add(Lang.getFor(player, "gui.topguesses.paid_out", "earnings", ChatGameUtils.formatMoney(leaderboard.getPaidOut(type))));
        if (Objects.nonNull(type)) {
            UUID holder = leaderboard.getRecordHolder(type);
            if (Objects.nonNull(holder)) {
                lore.add(Lang.getFor(player, "gui.topguesses.record", "time", formatTime(leaderboard.getStat(holder, type).bestTime()),
                        "player", leaderboard.getDisplayName(holder)));
            }
        }
        lore.add("");
        lore.add(Lang.getFor(player, isSelected ? "gui.topguesses.showing" : "gui.topguesses.click_sort"));

        ItemStack button = createItem(getIcon(type), Lang.getFor(player, "gui.topguesses.button", "game", gameName), lore);
        ItemMeta meta = button.getItemMeta();
        if (Objects.nonNull(meta)) {
            meta.setEnchantmentGlintOverride(isSelected);
            button.setItemMeta(meta);
        }
        return button;
    }

    /**
     * Provides the icon of a game, used on the board's buttons and in the player stats GUI.
     *
     * @param type The game, or null for every game.
     * @return The icon.
     */
    static Material getIcon(ChatGameType type) {
        if (Objects.isNull(type)) {
            return Material.NETHER_STAR;
        }
        return switch (type) {
            case UNSCRAMBLE -> Material.PAPER;
            case MISSING_LETTERS -> Material.NAME_TAG;
            case QUICK_MATH -> Material.CLOCK;
            case TRIVIA -> Material.BOOK;
            case SIMON_SAYS -> Material.NOTE_BLOCK;
        };
    }

    /**
     * Provides the bottom row slot of a game's button.
     *
     * @param type The game.
     * @return The slot.
     */
    public static int getGameSlot(ChatGameType type) {
        return switch (type) {
            case UNSCRAMBLE -> 47;
            case MISSING_LETTERS -> 48;
            case QUICK_MATH -> 50;
            case TRIVIA -> 51;
            case SIMON_SAYS -> 52;
        };
    }

    /**
     * Creates a GUI item with a name and lore.
     *
     * @param material The item's material.
     * @param name The translated name.
     * @param lore The translated lore lines.
     * @return The item.
     */
    static ItemStack createItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }
        meta.setDisplayName(name);
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Formats a chat game time to two decimals, such as {@code 2.31s}.
     *
     * @param seconds The time in seconds, or 0 if there is none.
     * @return The formatted time, or {@code N/A} if there is none.
     */
    static String formatTime(double seconds) {
        return seconds > 0 ? String.format("%.2f", seconds) + "s" : "N/A";
    }

    /**
     * Provides what the player's board currently shows.
     *
     * @param viewerUuid The UUID of the player.
     * @return The view, or null if the player has not opened the board.
     */
    public static BoardView getBoardView(UUID viewerUuid) {
        return boardViews.get(viewerUuid);
    }

    /**
     * Represents what a player's board shows.
     *
     * @param filter The game the board is ranked by, or null for the overall totals.
     * @param sortedUuids Every ranked player in order, across all pages.
     * @param pageNum The page shown, starting at 0.
     */
    public record BoardView(ChatGameType filter, List<UUID> sortedUuids, int pageNum) {

        /**
         * Provides how many pages the board has.
         *
         * @return The page count, at least 1.
         */
        public int getPageCount() {
            return Math.max(1, (sortedUuids.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        }
    }
}
