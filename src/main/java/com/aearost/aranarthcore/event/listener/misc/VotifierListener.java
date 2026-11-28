package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.items.key.KeyVote;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthVote;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.vexsoftware.votifier.model.Vote;
import com.vexsoftware.votifier.model.VotifierEvent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the logic behind a player vote being received by the server.
 */
public class VotifierListener implements Listener {

    public VotifierListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onPlayerVote(VotifierEvent e) {
        String username = e.getVote().getUsername();
        UUID uuid = AranarthUtils.getUUIDFromUsername(username);
        if (Objects.nonNull(uuid)) {
            Vote vote = e.getVote();

            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(uuid);
            ItemStack key = new KeyVote().getItem();
            int amount = 1;
            int random = new Random().nextInt(1000);
            // 0.1% chance
            if (random == 0) {
                amount = 25;
            } else if (random == 5) {
                // 0.5% chance
                amount = 10;
            } else if (random < 12) {
                // 1.2% chance
                amount = 5;
            } else if (random < 50) {
                // 5% chance
                amount = 3;
            } else if (random < 150) {
                // 15% chance
                amount = 2;
            }

            String voterNickname = AranarthUtils.getPlayer(offlinePlayer.getUniqueId()).getNickname();

            // Announce to all locally-online players
            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                if (onlinePlayer.getUniqueId().equals(offlinePlayer.getUniqueId())) {
                    onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "vote.received_points", "amount", amount)));
                } else {
                    onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "vote.announced", "player", voterNickname, "amount", amount)));
                }
                int voteVol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getVoteSoundVolume();
                if (voteVol > 0) {
                    onlinePlayer.playSound(onlinePlayer, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, voteVol / 100f, ThreadLocalRandom.current().nextFloat(1.4F, 1.7F));
                }
            }

            // Relay announcement and sound to other servers so SMP players are notified.
            // publishBroadcast only delivers to remote servers (originServer guard in handleBroadcast),
            // so local players won't see a duplicate.
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishLangBroadcast("vote.announced", "player", voterNickname, "amount", amount);
                NetworkManager.getInstance().publishSoundAll("minecraft:entity.experience_orb.pickup", 1F, 1.55F);
            }

            // Adds their vote
            long voteTimestamp = System.currentTimeMillis();
            AranarthUtils.addVote(new AranarthVote(offlinePlayer.getUniqueId(), amount, voteTimestamp));
            int totalVotePoints = AranarthUtils.getVotePoints(uuid);
            int totalVoteNum = AranarthUtils.getVoteNum(uuid);
            AranarthCore.getInstance().getLogger().info("[VOTE] Vote recorded for " + username + " (" + uuid + "): +"
                    + amount + " points. In-memory totals - votes: " + totalVoteNum + ", points: " + totalVotePoints);

            // Relay the vote to the other server so its in-memory vote list stays in sync
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishVoteAward(offlinePlayer.getUniqueId(), amount, voteTimestamp);
            }

            if (!offlinePlayer.isOnline()) {
                // Check if the player is on the remote server (e.g. SMP) before marking as pending
                if (NetworkManager.isActive() && NetworkManager.getInstance().getRemoteRoster().containsKey(uuid)) {
                    NetworkManager.getInstance().publishVoteKey(uuid);
                    AranarthCore.getInstance().getLogger().info("[VOTE] " + username + " is on remote server - key delivery published cross-server");
                    return;
                }
                // Player is truly offline - store as pending and immediately persist
                // to DB so that /keyclaim on any server picks it up without waiting 30 minutes.
                AranarthUtils.addPendingVoteKeys(uuid, 1);
                AranarthCore.getInstance().getLogger().info("[VOTE] " + username + " is offline - storing pending key and syncing to DB");
                if (DatabaseManager.isActive()) {
                    Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(),
                            () -> PersistenceUtils.syncVoteKeysForPlayerToDatabase(uuid));
                } else {
                    AranarthCore.getInstance().getLogger().warning(
                            "[VOTE] DB is not active - vote for " + username + " will only persist on next scheduled save");
                }
                return;
            } else {
                Player player = Bukkit.getPlayer(uuid);
                // Give the key if the player is online and in a valid world, otherwise store it as pending
                String worldName = player.getWorld().getName();
                boolean validWorld = worldName.startsWith("world") || AranarthUtils.isSmpWorld(worldName)
                        || worldName.startsWith("resource") || worldName.startsWith("spawn");
                if (offlinePlayer.isOnline() && validWorld) {
                    HashMap<Integer, ItemStack> remainder = player.getInventory().addItem(key);
                    if (!remainder.isEmpty()) {
                        AranarthUtils.addPendingVoteKeys(uuid, 1);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crate.inventory_full_keyclaim")));
                        AranarthCore.getInstance().getLogger().info("[VOTE] " + username + " inventory full - key stored as pending");
                    } else {
                        AranarthCore.getInstance().getLogger().info(
                                "[VOTE] " + username + " is online in valid world (" + worldName + ") - key given directly");
                    }
                    if (DatabaseManager.isActive()) {
                        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(),
                                () -> PersistenceUtils.syncVoteKeysForPlayerToDatabase(uuid));
                    } else {
                        AranarthCore.getInstance().getLogger().warning(
                                "[VOTE] DB is not active - vote for " + username + " will only persist on next scheduled save");
                    }
                } else {
                    AranarthUtils.addPendingVoteKeys(uuid, 1);
                    AranarthCore.getInstance().getLogger().info(
                            "[VOTE] " + username + " is online in invalid world (" + worldName + ") - key stored as pending");
                    if (Objects.nonNull(player)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crate.cannot_receive_here")));
                    }
                    if (DatabaseManager.isActive()) {
                        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(),
                                () -> PersistenceUtils.syncVoteKeysForPlayerToDatabase(uuid));
                    } else {
                        AranarthCore.getInstance().getLogger().warning(
                                "[VOTE] DB is not active - vote for " + username + " will only persist on next scheduled save");
                    }
                }
            }
        } else {
            AranarthCore.getInstance().getLogger().info("Player " + username + " voted but has never joined the server before");
        }
    }
}
