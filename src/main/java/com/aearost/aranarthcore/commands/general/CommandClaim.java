package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.items.key.KeyEpic;
import com.aearost.aranarthcore.items.key.KeyGodly;
import com.aearost.aranarthcore.items.key.KeyRare;
import com.aearost.aranarthcore.items.key.KeyVote;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.aearost.aranarthcore.utils.RelicMissionUtils;
import com.aearost.aranarthcore.utils.RelicUtils;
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
 * Allows the player to claim everything waiting for them: crate keys that could not be delivered when they were earned
 * and the Avatar relics they unlocked. Also runs as {@code /keyclaim}.
 */
public class CommandClaim implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
        if (!AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.survival_only")));
            return true;
        }

        UUID uuid = player.getUniqueId();
        // Pull fresh counts from the shared DB so keys awarded on another server (e.g. via
        // Votifier firing on Survival while the player is on SMP) are always visible here
        PersistenceUtils.reloadVoteKeysForPlayerFromDatabase(uuid);

        boolean hasPendingKeys = hasPending(AranarthUtils.getPendingVoteKeys().get(uuid)) || hasPending(AranarthUtils.getPendingRareKeys().get(uuid))
                || hasPending(AranarthUtils.getPendingEpicKeys().get(uuid)) || hasPending(AranarthUtils.getPendingGodlyKeys().get(uuid));
        boolean hasPendingRelics = RelicMissionUtils.getWaitingCount(uuid) > 0;
        if (!hasPendingKeys && !hasPendingRelics) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "claim.nothing")));
            return true;
        }

        if (hasPendingKeys) {
            claimAllKeys(player);
        }
        if (hasPendingRelics) {
            claimAllRelics(player);
        }
        return true;
    }

    private static boolean hasPending(Integer count) {
        return Objects.nonNull(count) && count > 0;
    }

    /**
     * Gives the player every pending crate key that fits in their inventory and saves the rest for later.
     */
    private void claimAllKeys(Player player) {
        UUID uuid = player.getUniqueId();
        Integer pendingVote = AranarthUtils.getPendingVoteKeys().get(uuid);
        Integer pendingRare = AranarthUtils.getPendingRareKeys().get(uuid);
        Integer pendingEpic = AranarthUtils.getPendingEpicKeys().get(uuid);
        Integer pendingGodly = AranarthUtils.getPendingGodlyKeys().get(uuid);

        int totalClaimed = 0;
        int totalRemaining = 0;

        if (hasPending(pendingVote)) {
            int[] result = claimKeys(player, pendingVote, new KeyVote().getItem());
            totalClaimed += result[0];
            totalRemaining += result[1];
            if (result[1] == 0) {
                AranarthUtils.removePendingVoteKeys(uuid);
            } else {
                AranarthUtils.setPendingVoteKeys(uuid, result[1]);
            }
        }

        if (hasPending(pendingRare)) {
            int[] result = claimKeys(player, pendingRare, new KeyRare().getItem());
            totalClaimed += result[0];
            totalRemaining += result[1];
            if (result[1] == 0) {
                AranarthUtils.removePendingRareKeys(uuid);
            } else {
                AranarthUtils.setPendingRareKeys(uuid, result[1]);
            }
        }

        if (hasPending(pendingEpic)) {
            int[] result = claimKeys(player, pendingEpic, new KeyEpic().getItem());
            totalClaimed += result[0];
            totalRemaining += result[1];
            if (result[1] == 0) {
                AranarthUtils.removePendingEpicKeys(uuid);
            } else {
                AranarthUtils.setPendingEpicKeys(uuid, result[1]);
            }
        }

        if (hasPending(pendingGodly)) {
            int[] result = claimKeys(player, pendingGodly, new KeyGodly().getItem());
            totalClaimed += result[0];
            totalRemaining += result[1];
            if (result[1] == 0) {
                AranarthUtils.removePendingGodlyKeys(uuid);
            } else {
                AranarthUtils.setPendingGodlyKeys(uuid, result[1]);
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
        // give the same keys twice if the player switches servers before the 30-minute save
        if (totalClaimed > 0 && DatabaseManager.isActive()) {
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(),
                    () -> PersistenceUtils.syncVoteKeysForPlayerToDatabase(uuid));
        }
    }

    /**
     * Tries to give {@code pending} copies of {@code template} to the player one at a time.
     *
     * @return The number claimed, then the number remaining.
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

    /**
     * Gives the player every unlocked relic waiting for them that fits in their inventory.
     */
    private void claimAllRelics(Player player) {
        if (!RelicUtils.isInventoryAvailable(player)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "relic.claim_retry")));
            return;
        }

        RelicMissionUtils.ClaimResult result = RelicMissionUtils.claimRelics(player);
        for (RelicType type : result.claimed()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "relic.claimed", "relic", Lang.getFor(player, type.getNameKey()))));
        }
        if (result.remaining() > 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "relic.claim_full", "count", result.remaining())));
        }
        if (result.shouldRetry()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "relic.claim_retry")));
        }
        if (!result.claimed().isEmpty()) {
            AranarthUtils.playPingSound(player);
        }
    }
}
