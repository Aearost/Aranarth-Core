package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.items.key.KeyEpic;
import com.aearost.aranarthcore.items.key.KeyGodly;
import com.aearost.aranarthcore.items.key.KeyRare;
import com.aearost.aranarthcore.items.key.KeyVote;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Objects;
import java.util.UUID;

/**
 * Allows players to claim any pending crate keys that could not be
 * delivered at the time they were earned (e.g. player was in a non-survival world).
 */
public class CommandKeyClaim implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }

        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.survival_only")));
            return true;
        }

        UUID uuid = player.getUniqueId();

        // Pull fresh counts from the shared DB so keys awarded on another server (e.g. via
        // Votifier firing on Survival while the player is on SMP) are always visible here.
        PersistenceUtils.reloadVoteKeysForPlayerFromDatabase(uuid);

        Integer pendingVote = AranarthUtils.getPendingVoteKeys().get(uuid);
        Integer pendingRare = AranarthUtils.getPendingRareKeys().get(uuid);
        Integer pendingEpic = AranarthUtils.getPendingEpicKeys().get(uuid);
        Integer pendingGodly = AranarthUtils.getPendingGodlyKeys().get(uuid);

        boolean hasPending = (Objects.nonNull(pendingVote) && pendingVote > 0)
                || (Objects.nonNull(pendingRare) && pendingRare > 0)
                || (Objects.nonNull(pendingEpic) && pendingEpic > 0)
                || (Objects.nonNull(pendingGodly) && pendingGodly > 0);

        if (!hasPending) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crate.no_keys")));
            return true;
        }

        int totalClaimed = 0;
        int totalRemaining = 0;

        if (Objects.nonNull(pendingVote) && pendingVote > 0) {
            int[] r = claimKeys(player, pendingVote, new KeyVote().getItem());
            totalClaimed += r[0];
            totalRemaining += r[1];
            if (r[1] == 0) {
                AranarthUtils.removePendingVoteKeys(uuid);
            } else {
                AranarthUtils.setPendingVoteKeys(uuid, r[1]);
            }
        }

        if (Objects.nonNull(pendingRare) && pendingRare > 0) {
            int[] r = claimKeys(player, pendingRare, new KeyRare().getItem());
            totalClaimed += r[0];
            totalRemaining += r[1];
            if (r[1] == 0) {
                AranarthUtils.removePendingRareKeys(uuid);
            } else {
                AranarthUtils.setPendingRareKeys(uuid, r[1]);
            }
        }

        if (Objects.nonNull(pendingEpic) && pendingEpic > 0) {
            int[] r = claimKeys(player, pendingEpic, new KeyEpic().getItem());
            totalClaimed += r[0];
            totalRemaining += r[1];
            if (r[1] == 0) {
                AranarthUtils.removePendingEpicKeys(uuid);
            } else {
                AranarthUtils.setPendingEpicKeys(uuid, r[1]);
            }
        }

        if (Objects.nonNull(pendingGodly) && pendingGodly > 0) {
            int[] r = claimKeys(player, pendingGodly, new KeyGodly().getItem());
            totalClaimed += r[0];
            totalRemaining += r[1];
            if (r[1] == 0) {
                AranarthUtils.removePendingGodlyKeys(uuid);
            } else {
                AranarthUtils.setPendingGodlyKeys(uuid, r[1]);
            }
        }

        if (totalClaimed == 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crate.claim_inventory_full")));
        } else if (totalRemaining > 0) {
            String keyWordClaimed = totalClaimed > 1 ? "keys" : "key";
            String keyWordRemaining = totalRemaining > 1 ? "keys" : "key";
            player.sendMessage(
                    ChatUtils.chatMessage(Lang.getFor(player, "crate.claimed_partial", "count", String.valueOf(totalClaimed), "word", keyWordClaimed)));
            player.sendMessage(
                    ChatUtils.chatMessage(Lang.getFor(player, "crate.claim_partial_full", "count", String.valueOf(totalRemaining), "word", keyWordRemaining)));
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crate.claimed_all")));
        }

        // Immediately persist the updated (reduced) key counts so the other server can't
        // give the same keys twice if the player switches servers before the 30-minute save.
        if (totalClaimed > 0 && DatabaseManager.isActive()) {
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(),
                    () -> PersistenceUtils.syncVoteKeysForPlayerToDatabase(uuid));
        }

        return true;
    }

    /**
     * Tries to give {@code pending} copies of {@code template} to the player one at a time.
     * Returns [claimed, remaining].
     */
    private int[] claimKeys(Player player, int pending, ItemStack template) {
        int claimed = 0;
        int remaining = pending;
        while (remaining > 0) {
            HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(template.clone());
            if (!leftover.isEmpty()) {
                break;
            }
            claimed++;
            remaining--;
        }
        return new int[]{claimed, remaining};
    }
}
