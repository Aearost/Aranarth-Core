package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DuelUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.SparUtils;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Allows two players to mutually start a shared countdown.
 */
public class CommandCountdown implements CommandExecutor {

    private static final Map<UUID, UUID> pendingRequests = new HashMap<>();

    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }

        if (args.length < 1) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "countdown <player>")));
            return true;
        }

        UUID targetUuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[0]);
        if (Objects.isNull(targetUuid)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", args[0])));
            return true;
        }

        Player target = Bukkit.getPlayer(targetUuid);
        if (Objects.isNull(target) || !target.isOnline()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.offline", "name", args[0])));
            return true;
        }

        if (target.equals(player)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "countdown.cannot_self")));
            return true;
        }

        String targetNickname = AranarthUtils.getNickname(target);
        String playerNickname = AranarthUtils.getNickname(player);

        // Repeating the command on a 1v1 partner asks to end the 1v1 early, it only ends once both have asked
        UUID duelPartner = DuelUtils.getPartner(player.getUniqueId());
        if (Objects.nonNull(duelPartner)) {
            if (!duelPartner.equals(targetUuid)) {
                Player partner = Bukkit.getPlayer(duelPartner);
                String partnerName = Objects.nonNull(partner) ? partner.getName() : "?";
                String partnerNickname = Objects.nonNull(partner) ? AranarthUtils.getNickname(partner) : "?";
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "countdown.duel_busy_self", "player", partnerNickname, "name", partnerName)));
                return true;
            }

            if (!DuelUtils.requestEnd(player)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "countdown.duel_end_sent", "player", targetNickname)));
                target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "countdown.duel_end_received", "player", playerNickname, "name",
                        player.getName())));
            }
            return true;
        }
        if (Objects.nonNull(DuelUtils.getPartner(targetUuid))) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "countdown.duel_busy_other", "player", targetNickname)));
            return true;
        }

        // If the target already sent a request to this player, start the countdown
        if (pendingRequests.containsKey(targetUuid) && pendingRequests.get(targetUuid).equals(player.getUniqueId())) {
            pendingRequests.remove(targetUuid);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "countdown.accepted", "player", targetNickname)));
            target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "countdown.accepted_by", "player", playerNickname)));
            // Neither player can kill the other until one of them loses the spar, only in Survival worlds
            if (SparUtils.isInSparWorld(player) && SparUtils.isInSparWorld(target)) {
                SparUtils.startSpar(player, target);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "countdown.spar_started", "player", targetNickname)));
                target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "countdown.spar_started", "player", playerNickname)));
            } else {
                // Clears any spar from earlier so it cannot carry over into this fight
                SparUtils.endSpar(player.getUniqueId());
                SparUtils.endSpar(target.getUniqueId());
            }
            // Nobody else can fight either player until the 1v1 ends
            DuelUtils.startDuel(player, target);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "countdown.duel_started", "player", targetNickname)));
            target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "countdown.duel_started", "player", playerNickname)));
            startCountdown(player, target);
            return true;
        }

        // Register a new request
        pendingRequests.put(player.getUniqueId(), targetUuid);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "countdown.request_sent", "player", targetNickname)));
        target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "countdown.request_received", "player", playerNickname)));
        target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "countdown.confirm_hint", "player", player.getName())));
        return true;
    }

    private static void startCountdown(Player playerA, Player playerB) {
        new BukkitRunnable() {
            int count = 5;

            @Override
            public void run() {
                if (!playerA.isOnline() || !playerB.isOnline()) {
                    cancel();
                    return;
                }

                if (count > 0) {
                    String color = count <= 2 ? "&e&l" : "&c&l";
                    String title = ChatUtils.translateToColor(color + count);
                    playerA.sendTitle(title, ChatUtils.translateToColor(Lang.getFor(playerA, "countdown.get_ready")), 3, 16, 5);
                    playerB.sendTitle(title, ChatUtils.translateToColor(Lang.getFor(playerB, "countdown.get_ready")), 3, 16, 5);
                    // Rising major chord (root, major third, perfect fifth)
                    float root = 0.8f + (0.1f * (5 - count));
                    float third = root * 1.2599f;
                    float fifth = root * 1.4983f;
                    for (Player p : new Player[]{playerA, playerB}) {
                        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, root);
                        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.85f, third);
                        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, fifth);
                    }
                    count--;
                } else {
                    String title = ChatUtils.translateToColor("&a&lGO!");
                    playerA.sendTitle(title, "", 2, 35, 15);
                    playerB.sendTitle(title, "", 2, 35, 15);
                    // Ascending arpeggio jingle: C E G C
                    float base = 1.0f;
                    long[] delays = {0L, 3L, 6L, 9L};
                    float[] pitches = {base, base * 1.2599f, base * 1.4983f, base * 2.0f};
                    for (int i = 0; i < pitches.length; i++) {
                        float pitch = pitches[i];
                        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
                            if (playerA.isOnline()) {
                                playerA.playSound(playerA.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, pitch);
                            }
                            if (playerB.isOnline()) {
                                playerB.playSound(playerB.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, pitch);
                            }
                        }, delays[i]);
                    }
                    cancel();
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0L, 20L);
    }
}
