package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DiscordUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PermissionUtils;
import com.aearost.aranarthcore.utils.PunishmentUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.awt.Color;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Allows for the manual assignment of a player's rank.
 * Functions for the rank, saint rank, and council rank.
 */
@SuppressWarnings({"IfCanBeSwitch", "SingleStatementInBlock"})
public class CommandRankSet {

    /**
     * @param sender The user that entered the command.
     * @param args The arguments of the command.
     */
    public static boolean onCommand(CommandSender sender, String[] args) {
        if (sender instanceof Player player) {
            if (!player.hasPermission("aranarth.rankset")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                return true;
            }
        }

        if (args.length == 4 || args.length == 5) {
            if (args[1].equalsIgnoreCase("rank") || args[1].equalsIgnoreCase("saint")
                    || args[1].equalsIgnoreCase("council") || args[1].equalsIgnoreCase("architect")
                    || args[1].equalsIgnoreCase("saintmonth")) {
                boolean silent = args.length == 5 && args[4].equalsIgnoreCase("silent");
                OfflinePlayer player = null;

                // Does the player exist
                UUID targetUuid;
                try {
                    targetUuid = UUID.fromString(args[2]);
                } catch (IllegalArgumentException e) {
                    targetUuid = AranarthUtils.getUUIDFromUsername(args[2]);
                }
                if (Objects.nonNull(targetUuid) && Objects.nonNull(AranarthUtils.getPlayer(targetUuid))) {
                    player = Bukkit.getOfflinePlayer(targetUuid);
                }

                // Staff can only change the ranks of players below them, or their own
                if (Objects.nonNull(player) && sender instanceof Player senderPlayer
                        && !senderPlayer.getUniqueId().equals(player.getUniqueId())
                        && !PunishmentUtils.outranks(sender, player.getUniqueId())) {
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "rankset.cannot_modify")));
                    return true;
                }

                if (Objects.nonNull(player)) {
                    int rank = -1;
                    try {
                        rank = Integer.parseInt(args[3]);
                    } catch (NumberFormatException e) {
                        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_number")));
                        return true;
                    }

                    if (rank < 0) {
                        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.amount_positive")));
                        return true;
                    }

                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    String name = "";
                    if (sender instanceof Player senderPlayer) {
                        if (senderPlayer.getUniqueId().equals(player.getUniqueId())) {
                            PermissionUtils.evaluatePlayerPermissions(senderPlayer);
                        }
                    }

                    if (!aranarthPlayer.getNickname().isEmpty()) {
                        name = aranarthPlayer.getNickname();
                    } else {
                        name = aranarthPlayer.getUsername();
                    }

                    // Store purchases are run from console on both servers, so only Survival posts the Discord notifications
                    boolean canNotifyDiscord = sender instanceof Player || !AranarthCore.isSmpServer();

                    boolean isSuccessful = false;
                    // Limited from 0 to 8
                    if (args[1].equals("rank")) {
                        if (rank <= 8) {
                            aranarthPlayer.setRank(rank);
                            DiscordUtils.updateRank(player, rank, true);
                            isSuccessful = true;
                        } else {
                            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "rank.not_found")));
                        }
                    } else if (args[1].equals("saint")) {
                        // Limited from 0 to 3
                        if (rank <= 3) {
                            // Enables all materials to be compressed by default
                            if (rank == 3) {
                                AranarthUtils.compressAllMaterials(player.getUniqueId());
                            }

                            aranarthPlayer.setPermanentSaintRank(rank);
                            // Keep a monthly rank if still active and higher, otherwise apply permanent now
                            long now = Instant.now().toEpochMilli();
                            boolean monthlyActive = aranarthPlayer.getSaintExpireDate() != 0
                                    && aranarthPlayer.getSaintExpireDate() > now;
                            if (monthlyActive && aranarthPlayer.getSaintRank() > rank) {
                                // Monthly is higher - keep active rank as-is
                            } else {
                                // Clear monthly and apply permanent
                                aranarthPlayer.setSaintExpireDate(0);
                                aranarthPlayer.setSaintRank(rank);
                            }
                            DiscordUtils.updateSaint(player, rank, canNotifyDiscord);
                            isSuccessful = true;
                        } else {
                            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "rank.not_found")));
                        }
                    } else if (args[1].equals("council")) {
                        // Limited from 0 to 3
                        if (rank <= 3) {
                            // Enables all materials to be compressed by default
                            if (rank == 3) {
                                AranarthUtils.compressAllMaterials(player.getUniqueId());
                            }

                            aranarthPlayer.setCouncilRank(rank);
                            DiscordUtils.updateCouncil(player, rank, true);
                            isSuccessful = true;
                        } else {
                            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "rank.not_found")));
                        }
                    } else if (args[1].equals("architect")) {
                        // Limited from 0 to 1
                        if (rank <= 1) {
                            aranarthPlayer.setArchitectRank(rank);
                            DiscordUtils.updateArchitect(player, rank, true);
                            isSuccessful = true;
                        } else {
                            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "rank.not_found")));
                        }
                    } else if (args[1].equals("saintmonth")) {
                        // Limited from 0 to 3
                        if (rank <= 3) {
                            if (rank == 0) {
                                aranarthPlayer.setSaintExpireDate(0);
                                // Fall back to permanent rank when monthly is removed
                                aranarthPlayer.setSaintRank(aranarthPlayer.getPermanentSaintRank());
                            } else {
                                if (rank == 3) {
                                    AranarthUtils.compressAllMaterials(player.getUniqueId());
                                }
                                Instant end = Instant.now().plusSeconds(2592000);
                                aranarthPlayer.setSaintExpireDate(end.toEpochMilli());
                                // Active rank is the higher of the monthly or permanent rank
                                aranarthPlayer.setSaintRank(Math.max(rank, aranarthPlayer.getPermanentSaintRank()));
                                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                            }
                            DiscordUtils.updateSaint(player, rank, !silent && canNotifyDiscord);
                            // Vote shop purchases only run on the buyer's server, so unlike store purchases they must not be limited to Survival
                            if (silent && rank > 0) {
                                String[] saintRankNames = {"", "&5&lAcolyte", "&5&lDisciple", "&5&lSeraph"};
                                Lang.broadcast("rankset.voteshop_broadcast", "player", name, "rank", saintRankNames[rank]);
                                AranarthUtils.playNetworkDonationSound();
                                if (AranarthCore.isPublicServer()) {
                                    DiscordUtils.voteShopNotification(name + " used vote points to purchase " + saintRankNames[rank], player.getUniqueId(),
                                            Color.MAGENTA);
                                }
                            }
                            isSuccessful = true;
                        } else {
                            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "rank.not_found")));
                        }
                    }

                    if (sender instanceof Player senderPlayer) {
                        if (senderPlayer.getUniqueId().equals(player.getUniqueId())) {
                            PermissionUtils.evaluatePlayerPermissions(senderPlayer);
                        }
                    }

                    if (player.isOnline()) {
                        PermissionUtils.evaluatePlayerPermissions(player.getPlayer());
                        AranarthUtils.removeRevokedGameMode(player.getPlayer());
                    }

                    if (isSuccessful) {
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "rankset.success", "player", name, "type", args[1], "level", args[3])));
                        if (NetworkManager.isActive()) {
                            NetworkManager.getInstance().publishRankUpdate(player.getUniqueId(), aranarthPlayer.getRank(), aranarthPlayer.getCouncilRank(),
                                    aranarthPlayer.getSaintRank(), aranarthPlayer.getArchitectRank());
                        }
                        String rankName = Character.toUpperCase(args[1].charAt(0)) + args[1].substring(1);
                        if (rankName.equals("Saintmonth")) {
                            rankName = "Saint";
                        }

                        if (sender instanceof Player || !AranarthCore.isSmpServer()) {
                            if (args[1].equals("saint") && rank > 0) {
                                String[] saintRankNames = {"", "an &d&lAcolyte", "a &d&lDisciple", "a &d&lSeraph"};
                                Lang.broadcast("rankset.saint_broadcast", "player", player.getName(), "rank", saintRankNames[rank]);
                            } else if (args[1].equals("council")) {
                                if (args[3].equals("1")) {
                                    Lang.broadcast("rankset.council_helper_broadcast", "player", player.getName());
                                } else if (args[3].equals("2")) {
                                    Lang.broadcast("rankset.council_mod_broadcast", "player", player.getName());
                                } else if (args[3].equals("3")) {
                                    Lang.broadcast("rankset.council_admin_broadcast", "player", player.getName());
                                }
                            } else if (args[1].equals("architect")) {
                                Lang.broadcast("rankset.architect_broadcast", "player", player.getName());
                            }
                        }
                    }
                } else {
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", args[2])));
                }
            } else {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "rankset.invalid_type")));
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "ac rankset <rank type> <player name> <level>")));
        }
        return true;
    }
}
