package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.AranarthVote;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GuiVoteTop {

    private static final ExecutorService SKIN_EXECUTOR = Executors.newFixedThreadPool(8);

    /**
     * The filter of the most recently opened top voters GUI per player, so clicks never need to parse the localized title.
     */
    public record VoteTopFilter(Integer year, Integer month, String title) {

    }

    private static final Map<UUID, VoteTopFilter> openFilters = new HashMap<>();

    /**
     * Provides the filter of the top voters GUI that the player most recently opened.
     *
     * @param uuid The player's UUID.
     * @return The filter, or null if the player has not opened the GUI.
     */
    public static VoteTopFilter getOpenFilter(UUID uuid) {
        return openFilters.get(uuid);
    }

    /**
     * Determines whether the color-stripped title is the top voters GUI that the player most recently opened.
     */
    public static boolean isVoteTopTitle(Player player, String title) {
        VoteTopFilter filter = openFilters.get(player.getUniqueId());
        return Objects.nonNull(filter) && filter.title().equals(title);
    }

    private final Player player;
    private final Inventory initializedGui;

    private GuiVoteTop(Player player, String title, List<Map.Entry<UUID, Integer>> pageEntries,
            Map<UUID, PlayerProfile> profiles) {
        this.player = player;
        this.initializedGui = initializeGui(title, pageEntries, profiles);
    }

    public void openGui() {
        player.closeInventory();
        if (Objects.nonNull(initializedGui)) {
            player.openInventory(initializedGui);
        }
    }

    /**
     * Computes the sorted voter list for the given filter and opens the GUI at the requested page.
     *
     * @param player The player opening the GUI.
     * @param year Year filter, or null for all-time.
     * @param month Month filter (1-12), or null.
     * @param pageNum Zero-based page number.
     */
    public static void open(Player player, Integer year, Integer month, int pageNum) {
        List<AranarthVote> allVotes = AranarthUtils.getVotes();

        long startTime;
        long endTime;
        String title;

        if (Objects.nonNull(year) && Objects.nonNull(month)) {
            YearMonth yearMonth = YearMonth.of(year, month);
            startTime = yearMonth.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            endTime = yearMonth.atEndOfMonth().atTime(23, 59, 59, 999_000_000)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            title = Lang.getFor(player, "gui.votetop.title_month", "month", String.format("%02d", month), "year", String.valueOf(year));
        } else if (Objects.nonNull(year)) {
            startTime = LocalDate.of(year, 1, 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            endTime = LocalDate.of(year, 12, 31).atTime(23, 59, 59, 999_000_000)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            title = Lang.getFor(player, "gui.votetop.title_year", "year", String.valueOf(year));
        } else {
            startTime = Long.MIN_VALUE;
            endTime = Long.MAX_VALUE;
            title = Lang.getFor(player, "gui.votetop.title_all");
        }
        openFilters.put(player.getUniqueId(), new VoteTopFilter(year, month, ChatUtils.stripColorFormatting(title)));

        Map<UUID, Integer> voteCounts = new HashMap<>();
        for (AranarthVote vote : allVotes) {
            if (vote.getTimestamp() >= startTime && vote.getTimestamp() <= endTime) {
                voteCounts.merge(vote.getUuid(), 1, Integer::sum);
            }
        }

        List<Map.Entry<UUID, Integer>> sorted = voteCounts.entrySet().stream()
                .sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed())
                .toList();

        if (sorted.isEmpty()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "votetop.no_votes")));
            return;
        }

        int startIndex = pageNum * 45;
        List<Map.Entry<UUID, Integer>> pageEntries = new ArrayList<>();
        for (int i = startIndex; i < Math.min(startIndex + 45, sorted.size()); i++) {
            pageEntries.add(sorted.get(i));
        }

        // If the requested page is empty and it's not page 0, wrap to page 0
        if (pageEntries.isEmpty() && pageNum > 0) {
            open(player, year, month, 0);
            return;
        }

        String finalTitle = title;

        List<CompletableFuture<Map.Entry<UUID, PlayerProfile>>> futures = new ArrayList<>();
        for (Map.Entry<UUID, Integer> entry : pageEntries) {
            UUID uuid = entry.getKey();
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
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                aranarthPlayer.setCurrentGuiPageNum(pageNum);
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                String openTitle = ChatUtils.stripColorFormatting(player.getOpenInventory().getTitle());
                if (player.isOnline() && GuiHolder.isGui(player.getOpenInventory()) &&
                        openTitle.equals(ChatUtils.stripColorFormatting(finalTitle))) {
                    populate(player, player.getOpenInventory().getTopInventory(), pageEntries, profiles);
                } else {
                    new GuiVoteTop(player, finalTitle, pageEntries, profiles).openGui();
                }
            });
        });
    }

    private static void populate(Player player, Inventory gui, List<Map.Entry<UUID, Integer>> pageEntries,
            Map<UUID, PlayerProfile> profiles) {
        ItemStack blank = new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        ItemMeta blankMeta = blank.getItemMeta();
        if (Objects.nonNull(blankMeta)) {
            blankMeta.setDisplayName(ChatUtils.translateToColor("&f"));
            blank.setItemMeta(blankMeta);
        }

        for (int i = 0; i < 45; i++) {
            if (i >= pageEntries.size()) {
                gui.setItem(i, blank);
                continue;
            }

            Map.Entry<UUID, Integer> entry = pageEntries.get(i);
            UUID uuid = entry.getKey();
            int voteCount = entry.getValue();

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();

            PlayerProfile profile = profiles.get(uuid);
            if (Objects.nonNull(profile)) {
                skullMeta.setPlayerProfile(profile);
            }

            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
            String displayName = Objects.nonNull(aranarthPlayer)
                    ? aranarthPlayer.getNickname()
                    : (Objects.nonNull(profile) && Objects.nonNull(profile.getName()) ? profile.getName() : uuid.toString());
            skullMeta.setDisplayName(ChatUtils.translateToColor("&e" + displayName));

            List<String> lore = new ArrayList<>();
            String voteKey = voteCount == 1 ? "gui.votetop.vote_singular" : "gui.votetop.vote_plural";
            lore.add(Lang.getFor(player, voteKey, "count", String.valueOf(voteCount)));
            skullMeta.setLore(lore);
            head.setItemMeta(skullMeta);
            gui.setItem(i, head);
        }
    }

    private Inventory initializeGui(String title, List<Map.Entry<UUID, Integer>> pageEntries,
            Map<UUID, PlayerProfile> profiles) {
        Inventory gui = GuiHolder.create(player, 54, title);

        ItemStack previous = new ItemStack(Material.RED_WOOL);
        ItemStack barrier = new ItemStack(Material.BARRIER);
        ItemStack next = new ItemStack(Material.LIME_WOOL);
        ItemStack blank = new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE);

        ItemMeta previousMeta = previous.getItemMeta();
        if (Objects.nonNull(previousMeta)) {
            previousMeta.setDisplayName(Lang.getFor(player, "gui.page_prev"));
            previous.setItemMeta(previousMeta);
        }

        ItemMeta barrierMeta = barrier.getItemMeta();
        if (Objects.nonNull(barrierMeta)) {
            barrierMeta.setDisplayName(Lang.getFor(player, "gui.exit"));
            barrier.setItemMeta(barrierMeta);
        }

        ItemMeta nextMeta = next.getItemMeta();
        if (Objects.nonNull(nextMeta)) {
            nextMeta.setDisplayName(Lang.getFor(player, "gui.page_next"));
            next.setItemMeta(nextMeta);
        }

        ItemMeta blankMeta = blank.getItemMeta();
        if (Objects.nonNull(blankMeta)) {
            blankMeta.setDisplayName(ChatUtils.translateToColor("&f"));
            blank.setItemMeta(blankMeta);
        }

        gui.setItem(45, previous);
        gui.setItem(46, blank);
        gui.setItem(47, blank);
        gui.setItem(48, blank);
        gui.setItem(49, barrier);
        gui.setItem(50, blank);
        gui.setItem(51, blank);
        gui.setItem(52, blank);
        gui.setItem(53, next);

        for (int i = 0; i < 45; i++) {
            if (i >= pageEntries.size()) {
                gui.setItem(i, blank);
                continue;
            }

            Map.Entry<UUID, Integer> entry = pageEntries.get(i);
            UUID uuid = entry.getKey();
            int voteCount = entry.getValue();

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();

            PlayerProfile profile = profiles.get(uuid);
            if (Objects.nonNull(profile)) {
                skullMeta.setPlayerProfile(profile);
            }

            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
            String displayName = Objects.nonNull(aranarthPlayer)
                    ? aranarthPlayer.getNickname()
                    : (Objects.nonNull(profile) && Objects.nonNull(profile.getName()) ? profile.getName() : uuid.toString());
            skullMeta.setDisplayName(ChatUtils.translateToColor("&e" + displayName));

            List<String> lore = new ArrayList<>();
            String voteKey = voteCount == 1 ? "gui.votetop.vote_singular" : "gui.votetop.vote_plural";
            lore.add(Lang.getFor(player, voteKey, "count", String.valueOf(voteCount)));
            skullMeta.setLore(lore);
            head.setItemMeta(skullMeta);
            gui.setItem(i, head);
        }
        return gui;
    }
}
