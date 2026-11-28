package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.AranarthCore;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GuiTopDeaths {

    public static final String TITLE_KEY = "gui.topdeaths.title";

    private static final ExecutorService SKIN_EXECUTOR = Executors.newFixedThreadPool(8);

    private final Player player;
    private final Inventory initializedGui;

    private GuiTopDeaths(Player player, int pageNum, Map<UUID, PlayerProfile> profiles) {
        this.player = player;
        this.initializedGui = initializeGui(player, pageNum, profiles);
    }

    public void openGui() {
        player.closeInventory();
        if (Objects.nonNull(initializedGui)) {
            player.openInventory(initializedGui);
        }
    }

    /**
     * Opens the GUI and shows the player heads with the top deaths.
     */
    public static void open(Player player, int pageNum) {
        List<UUID> uuidList = AranarthUtils.getTopDeaths(player.getWorld());
        int startIndex = pageNum * 45;
        List<UUID> pageUuids = new ArrayList<>();
        for (int i = startIndex; i < Math.min(startIndex + 45, uuidList.size()); i++) {
            pageUuids.add(uuidList.get(i));
        }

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
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                aranarthPlayer.setCurrentGuiPageNum(pageNum);
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                String openTitle = ChatUtils.stripColorFormatting(player.getOpenInventory().getTitle());
                if (player.isOnline() && GuiHolder.isGui(player.getOpenInventory()) &&
                        openTitle.equals(ChatUtils.stripColorFormatting(Lang.getFor(player, TITLE_KEY)))) {
                    populate(player.getOpenInventory().getTopInventory(), player, pageNum, profiles);
                } else {
                    new GuiTopDeaths(player, pageNum, profiles).openGui();
                }
            });
        });
    }

    private static void populate(Inventory gui, Player player, int pageNum, Map<UUID, PlayerProfile> profiles) {
        List<UUID> uuidList = AranarthUtils.getTopDeaths(player.getWorld());
        int startIndex = pageNum * 45;

        ItemStack blank = new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        ItemMeta blankMeta = blank.getItemMeta();
        if (Objects.nonNull(blankMeta)) {
            blankMeta.setDisplayName(ChatUtils.translateToColor("&f"));
            blank.setItemMeta(blankMeta);
        }

        for (int i = 0; i < 45; i++) {
            if (i >= uuidList.size()) {
                gui.setItem(i, blank);
                continue;
            }

            UUID uuid = uuidList.get(startIndex + i);
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();

            PlayerProfile profile = profiles.get(uuid);
            if (Objects.nonNull(profile)) {
                skullMeta.setPlayerProfile(profile);
            }

            skullMeta.setDisplayName(ChatUtils.translateToColor("&e" + aranarthPlayer.getNickname()));
            List<String> lore = new ArrayList<>();
            int deathCount = AranarthUtils.getKillsOrDeathsInWorld(uuid, player.getWorld(), false);
            lore.add(Lang.getFor(player, "gui.topdeaths.skull_lore", "count", String.valueOf(deathCount)));
            skullMeta.setLore(lore);
            head.setItemMeta(skullMeta);
            gui.setItem(i, head);
        }
    }

    private Inventory initializeGui(Player player, int pageNum, Map<UUID, PlayerProfile> profiles) {
        List<UUID> uuidList = AranarthUtils.getTopDeaths(player.getWorld());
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

        for (int i = 0; i < 45; i++) {
            if (i >= uuidList.size()) {
                gui.setItem(i, blank);
                continue;
            }

            UUID uuid = uuidList.get(startIndex + i);
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();

            PlayerProfile profile = profiles.get(uuid);
            if (Objects.nonNull(profile)) {
                skullMeta.setPlayerProfile(profile);
            }

            skullMeta.setDisplayName(ChatUtils.translateToColor("&e" + aranarthPlayer.getNickname()));
            List<String> lore = new ArrayList<>();
            int deathCount = AranarthUtils.getKillsOrDeathsInWorld(uuid, player.getWorld(), false);
            lore.add(Lang.getFor(player, "gui.topdeaths.skull_lore", "count", String.valueOf(deathCount)));
            skullMeta.setLore(lore);
            head.setItemMeta(skullMeta);
            gui.setItem(i, head);
        }
        return gui;
    }
}
