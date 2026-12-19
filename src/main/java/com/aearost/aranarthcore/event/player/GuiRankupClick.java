package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiHolder;
import com.aearost.aranarthcore.gui.GuiRankup;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DiscordUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PermissionUtils;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.aearost.aranarthcore.utils.RankUtils;
import com.gmail.nossr50.datatypes.player.McMMOPlayer;
import com.gmail.nossr50.util.EventUtils;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Objects;

/**
 * Handles logic for clicking in the Rank-Up GUI.
 */
public class GuiRankupClick {

    /**
     * Handles a click in the Rank-Up GUI, either confirming the rankup or cancelling it.
     *
     * @param e The event.
     */
    public void execute(InventoryClickEvent e) {
        // If the user did not click a slot
        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }

        e.setCancelled(true);

        // Only the buttons of the GUI itself count, never the player's own inventory
        if (e.getClickedInventory() != e.getView().getTopInventory()) {
            return;
        }
        GuiHolder holder = GuiHolder.of(e.getView().getTopInventory());
        if (Objects.isNull(holder) || !(holder.getData() instanceof GuiRankup.RankupOffer(int fromRank, String nextRankId))) {
            return;
        }

        Player player = (Player) e.getWhoClicked();
        int slot = e.getSlot();
        if (slot == 14) {
            rankUp(player, fromRank, nextRankId);
        } else if (slot == 12) {
            player.playSound(player, Sound.ENTITY_ENDER_EYE_DEATH, 0.8F, 0.5F);
            player.closeInventory();
        }
    }

    /**
     * Ranks the player up if they still hold the rank the GUI was opened for and meet every requirement.
     *
     * @param player The player ranking up.
     * @param fromRank The rank the player had when the GUI was opened.
     * @param nextRankId The lang key suffix of the next rank.
     */
    private void rankUp(Player player, int fromRank, String nextRankId) {
        player.closeInventory();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

        // The rank must not have changed since the GUI was opened, otherwise a stale GUI could rank up twice
        int currentRank = aranarthPlayer.getRank();
        double price = RankUtils.getRankupCost(currentRank);
        if (currentRank != fromRank || price < 0) {
            return;
        }

        double balance = aranarthPlayer.getBalance();
        if (balance < price) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "rank.not_enough_money")));
            return;
        }
        McMMOPlayer mcMMOPlayer = EventUtils.getMcMMOPlayer(player);
        if (!RankUtils.hasRequiredPowerLevel(mcMMOPlayer, currentRank)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "rank.missing_mcmmo")));
            return;
        }
        if (!RankUtils.hasRequiredCategoryLevels(mcMMOPlayer, currentRank)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "rank.missing_mcmmo_category")));
            return;
        }

        aranarthPlayer.setBalance(balance - price);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishBalanceAdjust(player.getUniqueId(), -price);
        }
        aranarthPlayer.setRank(currentRank + 1);
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        PersistenceUtils.saveAranarthPlayerImmediately(player.getUniqueId());

        DiscordUtils.updateRank(player, aranarthPlayer.getRank(), true);
        Lang.broadcast("rank.ranked_up", "player", aranarthPlayer.getNickname(), "article", Lang.key("rank.article_" + nextRankId), "rank",
                Lang.key("rank.title_" + nextRankId));
        PermissionUtils.evaluatePlayerPermissions(player);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishRankUpdate(player.getUniqueId(), aranarthPlayer.getRank(), aranarthPlayer.getCouncilRank(),
                    aranarthPlayer.getSaintRank(), aranarthPlayer.getArchitectRank());
        }
        player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.0F);
    }
}
