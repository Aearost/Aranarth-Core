package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.gmail.nossr50.datatypes.database.PlayerStat;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class GuiMctop {

    private final Player player;
    private final Inventory initializedGui;

    public GuiMctop(Player player, @Nullable PrimarySkillType skill, int pageNum,
            List<PlayerStat> leaderboard, Map<String, PlayerProfile> profiles) {
        this.player = player;
        this.initializedGui = initializeGui(player, skill, leaderboard, profiles);
    }

    public void openGui() {
        player.closeInventory();
        if (Objects.nonNull(initializedGui)) {
            player.openInventory(initializedGui);
        }
    }

    public static void populate(Player player, Inventory gui, @Nullable PrimarySkillType skill,
            List<PlayerStat> leaderboard, Map<String, PlayerProfile> profiles) {
        ItemStack blank = new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        ItemMeta blankMeta = blank.getItemMeta();
        if (Objects.nonNull(blankMeta)) {
            blankMeta.setDisplayName(ChatUtils.translateToColor("&f"));
            blank.setItemMeta(blankMeta);
        }

        for (int i = 0; i < 45; i++) {
            if (i >= leaderboard.size()) {
                gui.setItem(i, blank);
                continue;
            }

            PlayerStat stat = leaderboard.get(i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();

            PlayerProfile profile = profiles.get(stat.playerName());
            if (Objects.nonNull(profile)) {
                skullMeta.setPlayerProfile(profile);
            }

            UUID uuid = Objects.nonNull(profile) && Objects.nonNull(profile.getId()) ? profile.getId() : null;
            AranarthPlayer aranarthPlayer = Objects.nonNull(uuid) ? AranarthUtils.getPlayer(uuid) : null;
            String displayName = Objects.nonNull(aranarthPlayer) ? aranarthPlayer.getNickname() : stat.playerName();
            if (Objects.isNull(displayName)) {
                displayName = Objects.nonNull(stat.playerName()) ? stat.playerName() : Lang.getFor(player, "info.unknown");
            }
            skullMeta.setDisplayName(ChatUtils.translateToColor(displayName));

            List<String> lore = new ArrayList<>();
            lore.add(Lang.getFor(player, "gui.mctop.skull_lore", "value", String.valueOf(stat.value())));
            skullMeta.setLore(lore);
            head.setItemMeta(skullMeta);
            gui.setItem(i, head);
        }
    }

    private Inventory initializeGui(Player player, @Nullable PrimarySkillType skill,
            List<PlayerStat> leaderboard, Map<String, PlayerProfile> profiles) {
        String skillDisplayName = Objects.isNull(skill) ? Lang.getFor(player, "mcmmo.overall") :
                skill.name().charAt(0) + skill.name().substring(1).toLowerCase();
        Inventory gui = GuiHolder.create(player, 54, Lang.getFor(player, "gui.mctop.title", "skill", skillDisplayName));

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
            if (i >= leaderboard.size()) {
                gui.setItem(i, blank);
                continue;
            }

            PlayerStat stat = leaderboard.get(i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();

            // Set the pre-loaded profile
            PlayerProfile profile = profiles.get(stat.playerName());
            if (Objects.nonNull(profile)) {
                skullMeta.setPlayerProfile(profile);
            }

            UUID uuid = Objects.nonNull(profile) && Objects.nonNull(profile.getId()) ? profile.getId() : null;
            AranarthPlayer aranarthPlayer = Objects.nonNull(uuid) ? AranarthUtils.getPlayer(uuid) : null;
            String displayName = Objects.nonNull(aranarthPlayer) ? aranarthPlayer.getNickname() : stat.playerName();
            if (Objects.isNull(displayName)) {
                displayName = Objects.nonNull(stat.playerName()) ? stat.playerName() : Lang.getFor(player, "info.unknown");
            }
            skullMeta.setDisplayName(ChatUtils.translateToColor(displayName));

            List<String> lore = new ArrayList<>();
            lore.add(Lang.getFor(player, "gui.mctop.skull_lore", "value", String.valueOf(stat.value())));
            skullMeta.setLore(lore);
            head.setItemMeta(skullMeta);
            gui.setItem(i, head);
        }
        return gui;
    }
}
