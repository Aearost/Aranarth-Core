package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.objects.ChatGameStat;
import com.aearost.aranarthcore.utils.AranarthUtils;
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
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Displays the Chat Game Stats GUI, which lets the player see one player's wins, fastest time and earnings in every
 * chat game, along with their overall totals.
 */
public class GuiChatGameStats {

    public static final String TITLE_KEY = "gui.chatgamestats.title";
    public static final int BACK_SLOT = 18;
    public static final int EXIT_SLOT = 22;
    private static final int HEAD_SLOT = 4;
    private static final int FIRST_GAME_SLOT = 11;

    private GuiChatGameStats() {
    }

    /**
     * Looks up a player by username or nickname and shows their stats, or tells the viewer if nobody has that name.
     *
     * @param viewer The player viewing the GUI.
     * @param name The username or nickname to look up.
     */
    public static void openByName(Player viewer, String name) {
        UUID target = AranarthUtils.getUUIDFromUsernameOrNickname(name);
        if (Objects.isNull(target)) {
            viewer.sendMessage(ChatUtils.chatMessage(Lang.getFor(viewer, "topguesses.not_found", "input", name)));
            return;
        }
        open(viewer, target);
    }

    /**
     * Loads the leaderboard and the target's skin async, then shows the target's stats to the viewer.
     *
     * @param viewer The player viewing the GUI.
     * @param target The UUID of the player whose stats are shown.
     */
    public static void open(Player viewer, UUID target) {
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            ChatGameStatsUtils.Leaderboard leaderboard = ChatGameStatsUtils.loadLeaderboard();
            GuiTopGuesses.loadProfiles(List.of(target)).thenAccept(profiles -> Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                if (viewer.isOnline()) {
                    viewer.openInventory(initializeGui(viewer, target, leaderboard, profiles));
                }
            }));
        });
    }

    private static Inventory initializeGui(Player viewer, UUID target, ChatGameStatsUtils.Leaderboard leaderboard, Map<UUID, PlayerProfile> profiles) {
        Inventory gui = GuiHolder.create(viewer, 27, Lang.getFor(viewer, TITLE_KEY));
        ItemStack blank = GuiTopGuesses.createItem(Material.LIGHT_GRAY_STAINED_GLASS_PANE, ChatUtils.translateToColor("&f"), List.of());
        for (int slot = 0; slot < gui.getSize(); slot++) {
            gui.setItem(slot, blank);
        }

        DatabaseManager.ChatGameEntry totals = leaderboard.getTotals(target);
        int highestStreak = Objects.nonNull(totals) ? totals.highestStreak() : 0;
        List<String> headLore = new ArrayList<>();
        headLore.add(Lang.getFor(viewer, "gui.topguesses.correct", "count", String.valueOf(Objects.nonNull(totals) ? totals.guessCount() : 0)));
        headLore.add(Lang.getFor(viewer, "gui.topguesses.streak", "streak", highestStreak > 0 ? highestStreak + "x" : "N/A"));
        headLore.add(Lang.getFor(viewer, "gui.topguesses.earned", "earnings", ChatGameUtils.formatMoney(Objects.nonNull(totals) ? totals.totalEarnings() : 0)));
        ItemStack head = GuiTopGuesses.createItem(Material.PLAYER_HEAD, ChatUtils.translateToColor("&e" + leaderboard.getDisplayName(target)), headLore);
        PlayerProfile profile = profiles.get(target);
        if (Objects.nonNull(profile) && head.getItemMeta() instanceof SkullMeta skullMeta) {
            skullMeta.setPlayerProfile(profile);
            head.setItemMeta(skullMeta);
        }
        gui.setItem(HEAD_SLOT, head);

        for (ChatGameType type : ChatGameType.values()) {
            ChatGameStat stat = leaderboard.getStat(target, type);
            List<String> lore = new ArrayList<>();
            lore.add(Lang.getFor(viewer, "gui.topguesses.correct", "count", String.valueOf(stat.wins())));
            lore.add(Lang.getFor(viewer, "gui.topguesses.fastest", "time", GuiTopGuesses.formatTime(stat.bestTime())));
            lore.add(Lang.getFor(viewer, "gui.topguesses.earned", "earnings", ChatGameUtils.formatMoney(stat.earnings())));
            String name = Lang.getFor(viewer, "gui.topguesses.button", "game", Lang.getFor(viewer, type.getNameLangKey()));
            gui.setItem(FIRST_GAME_SLOT + type.ordinal(), GuiTopGuesses.createItem(GuiTopGuesses.getIcon(type), name, lore));
        }

        gui.setItem(BACK_SLOT, GuiTopGuesses.createItem(Material.RED_WOOL, Lang.getFor(viewer, "gui.back_red"), List.of()));
        gui.setItem(EXIT_SLOT, GuiTopGuesses.createItem(Material.BARRIER, Lang.getFor(viewer, "gui.exit"), List.of()));
        return gui;
    }
}
