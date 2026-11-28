package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.objects.AranarthPlayer;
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

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GuiTopGuesses {

    private static final ExecutorService SKIN_EXECUTOR = Executors.newFixedThreadPool(8);

    public static final String TITLE_KEY = "gui.topguesses.title";

    // Caches the most recent total player count per viewer
    private static final Map<UUID, Integer> totalCountCache = new HashMap<>();

    public static int getCachedTotalCount(UUID viewerUuid) {
        return totalCountCache.getOrDefault(viewerUuid, AranarthUtils.getTopGuesses().size());
    }

    private final Player player;
    private final Inventory initializedGui;

    private GuiTopGuesses(Player player, int pageNum, List<UUID> sortedUuids,
            Map<UUID, DatabaseManager.ChatGameEntry> dbData,
            Map<UUID, PlayerProfile> profiles) {
        this.player = player;
        this.initializedGui = initializeGui(pageNum, sortedUuids, dbData, profiles);
    }

    public void openGui() {
        player.closeInventory();
        if (Objects.nonNull(initializedGui)) {
            player.openInventory(initializedGui);
        }
    }

    /**
     * Opens the GUI showing player heads sorted by most chat game guesses.
     */
    public static void open(Player player, int pageNum) {
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            // Fetch cross-server data from DB when available
            Map<UUID, DatabaseManager.ChatGameEntry> dbData;
            List<UUID> sortedUuids;
            if (DatabaseManager.isActive()) {
                dbData = DatabaseManager.getInstance().loadAllChatGameGuesses();
                sortedUuids = dbData.entrySet().stream()
                        .filter(e -> e.getValue().guessCount() > 0)
                        .sorted((a, b) -> Integer.compare(b.getValue().guessCount(), a.getValue().guessCount()))
                        .map(Map.Entry::getKey)
                        .toList();
            } else {
                dbData = Collections.emptyMap();
                sortedUuids = AranarthUtils.getTopGuesses();
            }

            int startIndex = pageNum * 45;
            List<UUID> pageUuids = new ArrayList<>();
            for (int i = startIndex; i < Math.min(startIndex + 45, sortedUuids.size()); i++) {
                pageUuids.add(sortedUuids.get(i));
            }

            int totalCount = sortedUuids.size();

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
                    totalCountCache.put(player.getUniqueId(), totalCount);
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    aranarthPlayer.setCurrentGuiPageNum(pageNum);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    String openTitle = ChatUtils.stripColorFormatting(player.getOpenInventory().getTitle());
                    if (player.isOnline() && GuiHolder.isGui(player.getOpenInventory()) &&
                            openTitle.equals(ChatUtils.stripColorFormatting(Lang.getFor(player, TITLE_KEY)))) {
                        populate(player, player.getOpenInventory().getTopInventory(), pageNum, sortedUuids, dbData, profiles);
                    } else {
                        new GuiTopGuesses(player, pageNum, sortedUuids, dbData, profiles).openGui();
                    }
                });
            });
        });
    }

    private static void populate(Player player, Inventory gui, int pageNum, List<UUID> sortedUuids,
            Map<UUID, DatabaseManager.ChatGameEntry> dbData,
            Map<UUID, PlayerProfile> profiles) {
        int startIndex = pageNum * 45;

        ItemStack blank = new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        ItemMeta blankMeta = blank.getItemMeta();
        if (Objects.nonNull(blankMeta)) {
            blankMeta.setDisplayName(ChatUtils.translateToColor("&f"));
            blank.setItemMeta(blankMeta);
        }

        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMaximumFractionDigits(0);

        for (int i = 0; i < 45; i++) {
            if (startIndex + i >= sortedUuids.size()) {
                gui.setItem(i, blank);
                continue;
            }

            UUID uuid = sortedUuids.get(startIndex + i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();

            PlayerProfile profile = profiles.get(uuid);
            if (Objects.nonNull(profile)) {
                skullMeta.setPlayerProfile(profile);
            }

            String displayName;
            AranarthPlayer localPlayer = AranarthUtils.getPlayer(uuid);
            if (Objects.nonNull(localPlayer)) {
                displayName = localPlayer.getNickname();
            } else {
                NetworkPlayer remote = NetworkManager.isActive()
                        ? NetworkManager.getInstance().getRemotePlayer(uuid) : null;
                if (Objects.nonNull(remote) && !remote.getNickname().isEmpty()) {
                    displayName = remote.getNickname();
                } else {
                    DatabaseManager.ChatGameEntry entry = dbData.get(uuid);
                    if (Objects.nonNull(entry) && !entry.nickname().isEmpty()) {
                        displayName = ChatUtils.stripColorFormatting(entry.nickname());
                    } else if (Objects.nonNull(entry) && !entry.username().isEmpty()) {
                        displayName = entry.username();
                    } else {
                        displayName = uuid.toString();
                    }
                }
            }

            int guessCount;
            double earnings;
            double bestTime;
            int highestStreak;
            if (!dbData.isEmpty()) {
                DatabaseManager.ChatGameEntry entry = dbData.get(uuid);
                guessCount = Objects.nonNull(entry) ? entry.guessCount() : 0;
                earnings = Objects.nonNull(entry) ? entry.totalEarnings() : 0.0;
                bestTime = Objects.nonNull(entry) ? entry.bestTime() : 0.0;
                highestStreak = Objects.nonNull(entry) ? entry.highestStreak() : 0;
            } else {
                guessCount = AranarthUtils.getChatGameGuesses().getOrDefault(uuid, 0);
                earnings = AranarthUtils.getChatGameEarnings().getOrDefault(uuid, 0.0);
                bestTime = AranarthUtils.getChatGameBestTimes().getOrDefault(uuid, 0.0);
                highestStreak = AranarthUtils.getChatGameHighestStreak(uuid);
            }

            skullMeta.setDisplayName(ChatUtils.translateToColor("&e" + displayName));
            List<String> lore = new ArrayList<>();
            lore.add(Lang.getFor(player, "gui.topguesses.correct", "count", String.valueOf(guessCount)));
            lore.add(Lang.getFor(player, "gui.topguesses.fastest", "time", bestTime > 0 ? String.format("%.2f", bestTime) + "s" : "N/A"));
            lore.add(Lang.getFor(player, "gui.topguesses.streak", "streak", highestStreak > 0 ? highestStreak + "x" : "N/A"));
            lore.add(Lang.getFor(player, "gui.topguesses.earned", "earnings", nf.format(Math.round(earnings))));
            skullMeta.setLore(lore);
            head.setItemMeta(skullMeta);
            gui.setItem(i, head);
        }
    }

    private Inventory initializeGui(int pageNum, List<UUID> sortedUuids,
            Map<UUID, DatabaseManager.ChatGameEntry> dbData,
            Map<UUID, PlayerProfile> profiles) {
        int startIndex = pageNum * 45;
        Inventory gui = GuiHolder.create(player, 54, Lang.getFor(player, TITLE_KEY));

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

        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMaximumFractionDigits(0);

        for (int i = 0; i < 45; i++) {
            if (startIndex + i >= sortedUuids.size()) {
                gui.setItem(i, blank);
                continue;
            }

            UUID uuid = sortedUuids.get(startIndex + i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();

            PlayerProfile profile = profiles.get(uuid);
            if (Objects.nonNull(profile)) {
                skullMeta.setPlayerProfile(profile);
            }

            // Resolve display name
            String displayName;
            AranarthPlayer localPlayer = AranarthUtils.getPlayer(uuid);
            if (Objects.nonNull(localPlayer)) {
                displayName = localPlayer.getNickname();
            } else {
                NetworkPlayer remote = NetworkManager.isActive()
                        ? NetworkManager.getInstance().getRemotePlayer(uuid) : null;
                if (Objects.nonNull(remote) && !remote.getNickname().isEmpty()) {
                    displayName = remote.getNickname();
                } else {
                    DatabaseManager.ChatGameEntry entry = dbData.get(uuid);
                    if (Objects.nonNull(entry) && !entry.nickname().isEmpty()) {
                        displayName = ChatUtils.stripColorFormatting(entry.nickname());
                    } else if (Objects.nonNull(entry) && !entry.username().isEmpty()) {
                        displayName = entry.username();
                    } else {
                        displayName = uuid.toString();
                    }
                }
            }

            // Resolve stats
            int guessCount;
            double earnings;
            double bestTime;
            int highestStreak;
            if (!dbData.isEmpty()) {
                DatabaseManager.ChatGameEntry entry = dbData.get(uuid);
                guessCount = Objects.nonNull(entry) ? entry.guessCount() : 0;
                earnings = Objects.nonNull(entry) ? entry.totalEarnings() : 0.0;
                bestTime = Objects.nonNull(entry) ? entry.bestTime() : 0.0;
                highestStreak = Objects.nonNull(entry) ? entry.highestStreak() : 0;
            } else {
                guessCount = AranarthUtils.getChatGameGuesses().getOrDefault(uuid, 0);
                earnings = AranarthUtils.getChatGameEarnings().getOrDefault(uuid, 0.0);
                bestTime = AranarthUtils.getChatGameBestTimes().getOrDefault(uuid, 0.0);
                highestStreak = AranarthUtils.getChatGameHighestStreak(uuid);
            }

            skullMeta.setDisplayName(ChatUtils.translateToColor("&e" + displayName));
            List<String> lore = new ArrayList<>();
            lore.add(Lang.getFor(player, "gui.topguesses.correct", "count", String.valueOf(guessCount)));
            lore.add(Lang.getFor(player, "gui.topguesses.fastest", "time", bestTime > 0 ? String.format("%.2f", bestTime) + "s" : "N/A"));
            lore.add(Lang.getFor(player, "gui.topguesses.streak", "streak", highestStreak > 0 ? highestStreak + "x" : "N/A"));
            lore.add(Lang.getFor(player, "gui.topguesses.earned", "earnings", nf.format(Math.round(earnings))));
            skullMeta.setLore(lore);
            head.setItemMeta(skullMeta);
            gui.setItem(i, head);
        }
        return gui;
    }
}
