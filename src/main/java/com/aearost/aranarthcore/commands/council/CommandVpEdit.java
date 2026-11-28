package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.AranarthVote;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Allows for the manual addition or removal of vote points.
 */
public class CommandVpEdit {

    /**
     * @param sender The user that entered the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    public static boolean onCommand(CommandSender sender, String[] args) {
        if (sender instanceof Player player) {
            if (!player.hasPermission("aranarth.vpedit")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                return true;
            }
        }

        if (args.length != 3) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "ac vpedit <username> <+amount|-amount>")));
            return true;
        }

        String amountArg = args[2];
        if (!amountArg.startsWith("+") && !amountArg.startsWith("-")) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "vpedit.must_be_signed")));
            return true;
        }

        int amount;
        try {
            amount = Integer.parseInt(amountArg);
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_number")));
            return true;
        }

        if (amount == 0) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.amount_zero")));
            return true;
        }

        OfflinePlayer target = null;
        for (OfflinePlayer offlinePlayer : Bukkit.getOfflinePlayers()) {
            if (Objects.nonNull(offlinePlayer.getName()) && offlinePlayer.getName().equalsIgnoreCase(args[1])) {
                target = offlinePlayer;
                break;
            }
        }

        if (Objects.isNull(target)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", args[1])));
            return true;
        }

        AranarthPlayer targetPlayer = AranarthUtils.getPlayer(target.getUniqueId());
        String displayName = targetPlayer.getNickname();

        if (amount < 0) {
            int available = AranarthUtils.getAvailableVotePoints(target.getUniqueId());
            if (-amount > available) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "vpedit.not_enough_points", "player", displayName)));
                return true;
            }
        }

        long timestamp = System.currentTimeMillis();
        AranarthUtils.addVote(new AranarthVote(target.getUniqueId(), amount, timestamp));
        // Relays the edit so the other server's vote point totals stay in sync, and notifies the player if they are there
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishVoteAward(target.getUniqueId(), amount, timestamp,
                    amount > 0 ? "vpedit.points_increased" : "vpedit.points_decreased");
        }

        int total = AranarthUtils.getAvailableVotePoints(target.getUniqueId());
        sender.sendMessage(ChatUtils.chatMessage(
                Lang.getFor(sender, "vpedit.success", "player", displayName, "amount", String.valueOf(amount), "total", String.valueOf(total))));

        if (target.isOnline()) {
            Player onlineTarget = target.getPlayer();
            if (Objects.nonNull(onlineTarget)) {
                onlineTarget.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlineTarget,
                        amount > 0 ? "vpedit.points_increased" : "vpedit.points_decreased", "amount", amount)));
            }
        }
        return true;
    }
}
