package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.commands.council.CommandUser;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.SpecialDay;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AfkUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.AvatarUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.CreativeSwapUtils;
import com.aearost.aranarthcore.utils.DateUtils;
import com.aearost.aranarthcore.utils.GauntletRelicUtils;
import com.aearost.aranarthcore.utils.GliderRelicUtils;
import com.aearost.aranarthcore.utils.HookSwordsRelicUtils;
import com.aearost.aranarthcore.utils.ItemUtils;
import com.aearost.aranarthcore.utils.KnivesRelicUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.LoginStreakUtils;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.NametagUtils;
import com.aearost.aranarthcore.utils.PermissionUtils;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.aearost.aranarthcore.utils.QuestUtils;
import com.aearost.aranarthcore.utils.RandomizerUtils;
import com.aearost.aranarthcore.utils.RelicPairSwingUtils;
import com.aearost.aranarthcore.utils.RelicTwinUtils;
import com.aearost.aranarthcore.utils.RelicUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.aearost.aranarthcore.utils.TabLayoutUtils;
import com.aearost.aranarthcore.utils.TradeManager;
import com.aearost.aranarthcore.voice.VoiceChatManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Adds a new entry to the players HashMap if the player is not being tracked.
 * Additionally, customizes the join/leave server message format.
 */
public class PlayerServerQuitListener implements Listener {

    public PlayerServerQuitListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Grants discordsrv.silentquit before DiscordSRV's LOW-priority listener fires so that
     * cross-server transfers don't produce a Discord leave message.
     * DiscordSRV explicitly checks this permission and returns early when it's present.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerQuitEarly(PlayerQuitEvent e) {
        if (!NetworkManager.isActive()) {
            return;
        }
        if (!NetworkManager.getInstance().isTransferring(e.getPlayer().getUniqueId())) {
            return;
        }
        e.getPlayer().addAttachment(AranarthCore.getInstance(), "discordsrv.silentquit", true);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent e) {
        Player player = e.getPlayer();
        AranarthCore.getInstance().getFireParticleListener().clearPlayer(player.getUniqueId());
        DateUtils.clearOutdoorExposure(player.getUniqueId());
        SmpVisitorUtils.clearPlayer(player.getUniqueId());

        // Cancel any active trade when a player disconnects
        TradeManager.handleQuit(player);
        CommandUser.clear(player.getUniqueId());
        RelicUtils.handleQuit(player.getUniqueId());
        // The twin is display-only, so it is taken away before the inventory snapshot below
        RelicTwinUtils.removeTwins(player);
        // An open Glider is folded and linked Hook Swords come apart for the same reason
        GliderRelicUtils.handleQuit(player);
        HookSwordsRelicUtils.handleQuit(player);
        MaskRelicUtils.handleQuit(player);
        NametagUtils.handleQuit(player);
        GauntletRelicUtils.handleQuit(player);
        RelicPairSwingUtils.handleQuit(player);
        BendingMotionUtils.handleQuit(player);
        KnivesRelicUtils.handleQuit(player);
        RandomizerUtils.handleQuit(player.getUniqueId());
        // Anyone still editing this player's ender chest would be changing a copy that was already saved
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.equals(player) && viewer.getOpenInventory().getTopInventory().equals(player.getEnderChest())) {
                viewer.closeInventory();
            }
        }

        // Must run before consumeTransferring() so transferring players keep their voice channel on the other server
        VoiceChatManager.onPlayerQuit(player, NetworkManager.isActive()
                && NetworkManager.getInstance().isTransferring(player.getUniqueId()));

        boolean isCrossServerTransfer = NetworkManager.isActive()
                && NetworkManager.getInstance().consumeTransferring(player.getUniqueId());
        // The player landed on the wrong server and left before being routed: this server's copy of
        // their inventory and location is not theirs, so nothing about it may be saved
        boolean isNonAuthoritative = NetworkManager.isActive()
                && NetworkManager.getInstance().isNonAuthoritative(player.getUniqueId());

        // getLastPlayed() only covers this server, so this is how the other server knows when they were last seen.
        // Saved synchronously for the same reason as the logout location below
        if (DatabaseManager.isActive()) {
            DatabaseManager.getInstance().savePlayerLastSeen(Map.of(player.getUniqueId(), System.currentTimeMillis()));
        }

        // Persist the player's logout location so they are returned here on next login.
        // Skipped for cross-server transfers; the receiving server will track their location.
        // Saved synchronously (not async) to prevent a race with DatabaseManager.shutdown():
        // an async task queued here may never run if the connection pool closes first, leaving
        // a stale location in MySQL that causes the player to spawn at the wrong position.
        if (!isCrossServerTransfer && !isNonAuthoritative && DatabaseManager.isActive()) {
            String server = NetworkManager.isActive() ? NetworkManager.getInstance().getThisServer() : "survival";
            Location loc = player.getLocation();
            String world = loc.getWorld().getName();
            double x = loc.getX(), y = loc.getY(), z = loc.getZ();
            float yaw = loc.getYaw(), pitch = loc.getPitch();
            AranarthCore.getInstance().getLogger().info("[Quit] " + player.getName()
                    + " - saving last location: server=" + server + " world=" + world
                    + " pos=(" + String.format("%.1f", x) + "," + String.format("%.1f", y) + "," + String.format("%.1f", z) + ")");
            DatabaseManager.getInstance().saveLastLocation(player.getUniqueId(), server, world, x, y, z, yaw, pitch);
            AranarthCore.getInstance().getLogger().info("[Quit] " + player.getName() + " - last location saved to MySQL.");
        }

        if (NetworkManager.isActive()) {
            // Pass the formatted quit message so the other server can display it.
            // Cross-server transfers suppress the message (null - empty string in the JSON).
            AranarthPlayer apForQuit = AranarthUtils.getPlayer(player.getUniqueId());
            boolean isVanished = Objects.nonNull(apForQuit) && apForQuit.isVanished();
            String crossServerQuitMsg = null;
            if (!isCrossServerTransfer && !isNonAuthoritative && !isVanished) {
                DateUtils dateUtils = new DateUtils();
                String nameToDisplay = "&7" + AranarthUtils.getNickname(player);
                if (dateUtils.isValentinesDay()) {
                    crossServerQuitMsg = ChatUtils.getSpecialQuitMessage(nameToDisplay, SpecialDay.VALENTINES);
                } else if (dateUtils.isEaster()) {
                    crossServerQuitMsg = ChatUtils.getSpecialQuitMessage(nameToDisplay, SpecialDay.EASTER);
                } else if (dateUtils.isHalloween()) {
                    crossServerQuitMsg = ChatUtils.getSpecialQuitMessage(nameToDisplay, SpecialDay.HALLOWEEN);
                } else if (dateUtils.isChristmas()) {
                    crossServerQuitMsg = ChatUtils.getSpecialQuitMessage(nameToDisplay, SpecialDay.CHRISTMAS);
                } else {
                    crossServerQuitMsg = ChatUtils.translateToColor("&8[&c-&8] &7" + nameToDisplay);
                }
            }
            NetworkManager.getInstance().publishPlayerQuit(player.getUniqueId(), crossServerQuitMsg, isVanished);
        }
        PersistenceUtils.saveQuestProgress();
        // For cross-server transfers, also write the quest progress synchronously so the receiving
        // server's reloadQuestProgressForPlayer() call sees the current data immediately.
        // The async write inside saveQuestProgress() may not complete before the other server reads.
        if (isCrossServerTransfer && DatabaseManager.isActive()) {
            PersistenceUtils.syncQuestProgressForPlayerSync(player.getUniqueId());
        }
        // Use synchronous save to avoid racing with DatabaseManager.shutdown(), which can close
        // the connection pool before an async-dispatched save task gets a chance to execute.
        PersistenceUtils.saveJobDataSync(player.getUniqueId());
        // Prevent this player's stale in-memory quest data from being written to the shared DB
        // after they leave - the other server owns their quest state from this point on.
        QuestUtils.getLocallyModifiedUuids().remove(player.getUniqueId());
        // Also remove from sessionModifiedUuids so that if THIS server restarts while the player
        // is on the other server, onDisable()'s syncAllQuestDataToDatabase() doesn't overwrite
        // the other server's more recent DB data with this server's stale in-memory snapshot.
        if (isCrossServerTransfer) {
            QuestUtils.getSessionModifiedUuids().remove(player.getUniqueId());
        }
        // Record today as the player's last login day before saving. This ensures that if the
        // player crashes before claiming their streak, the saved data captures that they were
        // online today, preventing a false reset when they reconnect after midnight.
        LoginStreakUtils.refreshLastLogin(player.getUniqueId());
        PersistenceUtils.saveLoginStreaks();
        PermissionUtils.clearPlayerAttachments(player.getUniqueId());
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        AfkUtils.clearAfkState(aranarthPlayer);
        // The inventory was already handed to the other server, so dying here would drop a second copy of it
        if (!isCrossServerTransfer && !isNonAuthoritative && !aranarthPlayer.getCombatLogTime().isEmpty()) {
            player.setHealth(0);
        }

        aranarthPlayer.setCombatLogTime(new HashMap<>());
        // Snapshot survival inventory so MySQL is current at logout time.
        // The same-server login path uses this as a fallback if player.dat is stale
        // (e.g. the server crashed on the previous session without saving player.dat).
        if (!isCrossServerTransfer && !isNonAuthoritative) {
            String quitWorld = Objects.nonNull(player.getWorld()) ? player.getWorld().getName() : "";
            if (AranarthUtils.isSurvivalWorld(quitWorld)) {
                try {
                    aranarthPlayer.setSurvivalInventory(CreativeSwapUtils.getSurvivalInventory(player));
                } catch (Exception ignored) {
                }
                try {
                    aranarthPlayer.setSurvivalEnderChest(ItemUtils.itemStackArrayToBase64(player.getEnderChest().getContents()));
                } catch (Exception ignored) {
                }
                aranarthPlayer.setSurvivalHealth(player.getHealth());
                aranarthPlayer.setSurvivalFoodLevel(player.getFoodLevel());
                aranarthPlayer.setSurvivalSaturation(player.getSaturation());
                aranarthPlayer.setSurvivalExpLevel(player.getLevel());
                aranarthPlayer.setSurvivalExpProgress(player.getExp());
                aranarthPlayer.setSurvivalEffects(AranarthUtils.serializePotionEffects(player));
                int nonNullItems = 0;
                for (ItemStack is : player.getInventory().getContents()) {
                    if (Objects.nonNull(is)) {
                        nonNullItems++;
                    }
                }
                AranarthCore.getInstance().getLogger().info("[Quit] " + player.getName()
                        + " - inventory snapshot taken: " + nonNullItems + " item(s) in world=" + quitWorld);
            } else {
                AranarthCore.getInstance().getLogger().info("[Quit] " + player.getName()
                        + " - world=" + quitWorld + " is not a survival world; inventory snapshot skipped.");
            }
        }
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        // Flush the updated player row to MySQL so the snapshot is durable before the next periodic save.
        // Saved synchronously (matching saveJobDataSync above) to prevent the same shutdown race:
        // if this were async, the connection pool could close before the task executes, leaving
        // a stale inventory snapshot that causes inventory rollbacks on next login.
        if (!isCrossServerTransfer && !isNonAuthoritative && DatabaseManager.isActive()) {
            String rawRow = PersistenceUtils.buildPlayerRowForTransfer(player.getUniqueId());
            if (Objects.nonNull(rawRow)) {
                DatabaseManager.getInstance().saveAranarthPlayerRaw(player.getUniqueId(), player.getName(), rawRow);
                AranarthCore.getInstance().getLogger().info("[Quit] " + player.getName()
                        + " - player row (inventory/stats) flushed to MySQL (raw_data length=" + rawRow.length() + ").");
            } else {
                AranarthCore.getInstance().getLogger().warning("[Quit] " + player.getName() + " - WARNING: rawRow was null, player row NOT flushed to MySQL.");
            }
        }
        // The SMP fallback snapshot is only meant for players pushed off SMP by a restart or crash.
        // On a normal logout or server switch, remove it so their next login is routed back to SMP
        // instead of keeping them on Survival. A restart kicks players, so keep it fresh in that case.
        if (AranarthCore.isSmpServer() && NetworkManager.isActive()) {
            if (e.getReason() == PlayerQuitEvent.QuitReason.DISCONNECTED) {
                DatabaseManager.getInstance().deleteTempData(NetworkManager.KEY_SMP_RESTART_INV + player.getUniqueId());
            } else {
                NetworkManager.getInstance().writeSmpFallbackSnapshot(player, false);
            }
        }

        // Called to save the Avatar's abilities to prevent loss of avatar abilities
        if (Objects.nonNull(AvatarUtils.getCurrentAvatar())) {
            if (AvatarUtils.getCurrentAvatar().getUuid().equals(player.getUniqueId())) {
                AvatarUtils.logInfo("The Avatar " + AvatarUtils.describe(player.getUniqueId()) + " left this server, reason=" + e.getReason());
                PersistenceUtils.saveAvatarBinds();
            }
        }

        // A wrong-server landing never announced a join, so its quit is not announced either
        if (isCrossServerTransfer || isNonAuthoritative) {
            e.setQuitMessage(null);
            // Suppress DiscordSRV leave announcement for server-switch departures
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().markCrossServerQuit(player.getUniqueId());
            }
        } else {
            DateUtils dateUtils = new DateUtils();
            String nameToDisplay;
            nameToDisplay = "&7" + AranarthUtils.getNickname(player);

            if (dateUtils.isValentinesDay()) {
                e.setQuitMessage(null);
                Lang.sendToAll(ChatUtils.getSpecialQuitMessage(nameToDisplay, SpecialDay.VALENTINES));
            } else if (dateUtils.isEaster()) {
                e.setQuitMessage(null);
                Lang.sendToAll(ChatUtils.getSpecialQuitMessage(nameToDisplay, SpecialDay.EASTER));
            } else if (dateUtils.isHalloween()) {
                e.setQuitMessage(null);
                Lang.sendToAll(ChatUtils.getSpecialQuitMessage(nameToDisplay, SpecialDay.HALLOWEEN));
            } else if (dateUtils.isChristmas()) {
                e.setQuitMessage(null);
                Lang.sendToAll(ChatUtils.getSpecialQuitMessage(nameToDisplay, SpecialDay.CHRISTMAS));
            } else {
                e.setQuitMessage(ChatUtils.translateToColor("&8[&c-&8] &7" + nameToDisplay));
            }

            playQuitSound();
        }

        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().clearTransferState(player.getUniqueId());
        }

        AranarthUtils.updateTab();
        TabLayoutUtils.clearViewer(player.getUniqueId());
    }

    /**
     * Plays a sound effect when a player quits the server.
     */
    private void playQuitSound() {
        new BukkitRunnable() {
            int runs = 0;

            @Override
            public void run() {
                if (runs == 0) {
                    for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                        int vol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getLeaveSoundVolume();
                        if (vol > 0) {
                            onlinePlayer.playSound(onlinePlayer, Sound.BLOCK_NOTE_BLOCK_IRON_XYLOPHONE, vol / 100f, 1.6F);
                        }
                    }
                    runs++;
                } else if (runs == 1) {
                    for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                        int vol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getLeaveSoundVolume();
                        if (vol > 0) {
                            onlinePlayer.playSound(onlinePlayer, Sound.BLOCK_NOTE_BLOCK_IRON_XYLOPHONE, vol / 100f, 1.2F);
                        }
                    }
                    runs++;
                } else {
                    for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                        int vol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getLeaveSoundVolume();
                        if (vol > 0) {
                            onlinePlayer.playSound(onlinePlayer, Sound.BLOCK_NOTE_BLOCK_IRON_XYLOPHONE, vol / 100f, 0.8F);
                        }
                    }
                    cancel();
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0, 5); // Runs every 5 ticks
    }
}
