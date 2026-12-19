package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.gui.GuiRankup;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.RankUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Displays the Rankup GUI pertaining to the player.
 */
public class CommandRankup implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (sender instanceof Player player) {
            String[] rankupCosts = RankUtils.getRankupCostLabels(player);

            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            int currentRank = aranarthPlayer.getRank();

            // If the player is already an Emperor, there are no further ranks
            if (currentRank == RankUtils.MAX_RANK) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "rank.already_highest")));
                return true;
            }

            // Increase to display the next rank
            currentRank++;
            String rankId = aranarthPlayer.getPronouns().getRankId(currentRank);
            GuiRankup gui = new GuiRankup(player, rankId, rankupCosts[currentRank]);
            gui.openGui();
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
        }
        return true;
    }
}
