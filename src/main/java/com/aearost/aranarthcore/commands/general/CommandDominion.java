package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.PrefixStyle;
import com.aearost.aranarthcore.gui.GuiDefenders;
import com.aearost.aranarthcore.gui.GuiDominionFood;
import com.aearost.aranarthcore.gui.GuiDominionPermissions;
import com.aearost.aranarthcore.gui.GuiDominionRegions;
import com.aearost.aranarthcore.gui.GuiDominionResources;
import com.aearost.aranarthcore.gui.GuiOutposts;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.PendingTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.DominionRank;
import com.aearost.aranarthcore.objects.Outpost;
import com.aearost.aranarthcore.utils.AfkUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DiscordUtils;
import com.aearost.aranarthcore.utils.DominionLevelUtils;
import com.aearost.aranarthcore.utils.DominionSiegeUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.IllagerOnslaughtUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.OutpostUtils;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.aearost.aranarthcore.utils.PrefixUtils;
import com.aearost.aranarthcore.utils.RelicMissionUtils;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.awt.Color;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Centralizes all functionality relating to dominions.
 */
public class CommandDominion implements CommandExecutor {

    /** How long a pending {@code /d leave} confirmation stays valid, in ticks (30 seconds). */
    private static final long LEAVE_CONFIRM_TICKS = 30 * 20L;
    private static final Map<UUID, Integer> pendingChunkPurchases = new HashMap<>();
    private static final Map<UUID, Map.Entry<UUID, Integer>> pendingOutpostChunkPurchases = new HashMap<>();
    private static final Map<UUID, String> pendingConfirmations = new HashMap<>();
    private static final int[] REGION_LIMITS_BY_LEVEL = {0, 4, 12, 25, Integer.MAX_VALUE};

    /**
     * Teleports the player to their dominion's home.
     *
     * @param player The player.
     */
    private static void teleportToDominionHome(Player player) {
        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        if (Objects.nonNull(dominion)) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            if (!aranarthPlayer.isInAdminMode()
                    && !dominion.getLeader().equals(player.getUniqueId())
                    && !DominionUtils.hasPermission(player, dominion, DominionPermission.HOME)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_permission_home")));
                return;
            }
            AranarthUtils.teleportPlayer(player, player.getLocation(), dominion.getDominionHome(), aranarthPlayer.isInAdminMode(), dominion.getName(),
                    Lang.getFor(player, "dominion.teleported_to", "name", dominion.getName()), success -> {
                        if (success) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.teleported_to", "name", dominion.getName())));
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.could_not_teleport", "name", dominion.getName())));
                        }
                    });
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
        }
    }

    /**
     * Teleports the player to an allied dominion's home if that dominion has HOME enabled for allies.
     *
     * @param player The player.
     * @param targetDominionName The name of the allied dominion.
     */
    private static void teleportToAllyDominionHome(Player player, String targetDominionName) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        boolean isAdmin = aranarthPlayer.isInAdminMode();

        Dominion playerDominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        if (Objects.isNull(playerDominion) && !isAdmin) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }

        Dominion target = DominionUtils.getDominions().stream().filter(
                d -> ChatUtils.stripColorFormatting(d.getName()).equalsIgnoreCase(targetDominionName)).findFirst().orElse(null);

        if (Objects.isNull(target)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_found", "name", targetDominionName)));
            return;
        }

        if (!canUseOtherDominionHome(player, target, false)) {
            return;
        }

        AranarthUtils.teleportPlayer(player, player.getLocation(), target.getDominionHome(), isAdmin, target.getName(),
                Lang.getFor(player, "dominion.teleported_to", "name", target.getName()), success -> {
                    if (success) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.teleported_to", "name", target.getName())));
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.could_not_teleport", "name", target.getName())));
                    }
                });
    }

    /**
     * Teleports the player to a specific outpost home of another dominion.
     */
    private static void teleportToAllyOutpostHome(Player player, Dominion target, String outpostName) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        boolean isAdmin = aranarthPlayer.isInAdminMode();

        if (!canUseOtherDominionHome(player, target, true)) {
            return;
        }

        Outpost outpost = OutpostUtils.getDominionOutposts(target.getId()).stream()
                .filter(o -> ChatUtils.stripColorFormatting(o.getName()).equalsIgnoreCase(outpostName))
                .findFirst().orElse(null);

        if (Objects.isNull(outpost)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_outpost_named", "name", target.getName(), "outpost", outpostName)));
            return;
        }

        AranarthUtils.teleportPlayer(player, player.getLocation(), outpost.getHome(), isAdmin, outpost.getName(),
                Lang.getFor(player, "dominion.teleported_to_outpost", "name", target.getName(), "outpost", outpost.getName()), success -> {
                    if (success) {
                        player.sendMessage(ChatUtils.chatMessage(
                                Lang.getFor(player, "dominion.teleported_to_outpost", "name", target.getName(), "outpost", outpost.getName())));
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(
                                Lang.getFor(player, "dominion.could_not_teleport_outpost", "name", target.getName(), "outpost", outpost.getName())));
                    }
                });
    }

    /**
     * Whether the player may use another dominion's home or outpost homes, based on that dominion's
     * relation permissions. Sends the reason to the player when they may not.
     */
    private static boolean canUseOtherDominionHome(Player player, Dominion target, boolean isOutpost) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (aranarthPlayer.isInAdminMode()) {
            return true;
        }
        Dominion playerDominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        if (Objects.isNull(playerDominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return false;
        }
        if (playerDominion.getConquered().contains(target.getLeader())) {
            return true;
        }
        DominionRank relationRank = DominionUtils.getRelationKey(playerDominion, target);
        DominionPermission permission = isOutpost ? DominionPermission.OUTPOST_HOME : DominionPermission.HOME;
        if (!target.getDominionPermissions().hasPermission(relationRank, permission)) {
            String key = isOutpost ? "dominion.outpost_home_access_disabled" : "dominion.home_access_disabled";
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, key, "name", target.getName())));
            return false;
        }
        return true;
    }

    /**
     * Finds the dominion named by the longest leading run of the arguments, and the outpost name made of
     * the rest. Returns null when no dominion matches.
     */
    private static HomeTarget resolveHomeTarget(String[] remaining) {
        for (int split = remaining.length; split >= 1; split--) {
            String dominionPart = String.join(" ", Arrays.copyOfRange(remaining, 0, split));
            Dominion match = DominionUtils.getDominions().stream()
                    .filter(d -> ChatUtils.stripColorFormatting(d.getName()).equalsIgnoreCase(dominionPart))
                    .findFirst().orElse(null);
            if (Objects.nonNull(match)) {
                String outpostPart = split < remaining.length
                        ? String.join(" ", Arrays.copyOfRange(remaining, split, remaining.length)) : null;
                return new HomeTarget(match, outpostPart);
            }
        }
        return null;
    }

    private record HomeTarget(Dominion dominion, String outpostPart) {

    }

    /**
     * Creates a new dominion.
     *
     * @param args The arguments of the command.
     * @param player The player that executed the command.
     */
    private static void createDominion(String[] args, Player player) {
        double dominionCost = AranarthCore.getInstance().getConfig().getDouble("economy.dominion-creation-cost", 5000.0);
        if (player.hasPermission("aranarth.dominion.create")) {
            if (args.length >= 2) {
                String dominionName = verifyDominionName(args, player);
                if (Objects.isNull(dominionName)) {
                    return;
                }

                // Ensures the player is not in a dominion
                if (Objects.isNull(DominionUtils.getPlayerDominion(player.getUniqueId()))) {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    long cooldownEnd = aranarthPlayer.getConquestDisbandCooldownEnd();
                    if (cooldownEnd > System.currentTimeMillis()) {
                        long daysLeft = (cooldownEnd - System.currentTimeMillis()) / (1000 * 60 * 60 * 24) + 1;
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.create_cooldown_conquered", "days", String.valueOf(daysLeft))));
                        return;
                    }
                    Dominion dominionOfChunk = DominionUtils.getDominionOfChunk(player.getLocation().getChunk());
                    // Ensures the chunk is not already claimed
                    if (Objects.isNull(dominionOfChunk)) {
                        if (aranarthPlayer.getBalance() >= dominionCost) {
                            if (isGameplayWorld(player.getWorld().getName())) {
                                if (AranarthUtils.isSpawnLocation(player.getLocation())) {
                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.cannot_create_here")));
                                    return;
                                }
                                if (isInEndSpawnProtectedZone(player.getLocation())) {
                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.cannot_create_end")));
                                    return;
                                }

                                List<UUID> members = new ArrayList<>();
                                members.add(player.getUniqueId());
                                List<UUID> allies = new ArrayList<>();
                                List<UUID> truced = new ArrayList<>();
                                List<UUID> enemies = new ArrayList<>();

                                Location loc = AranarthUtils.getSafeTeleportLocation(player.getLocation());
                                if (Objects.isNull(loc)) {
                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.home_unsafe")));
                                    return;
                                }
                                List<Chunk> chunks = new ArrayList<>();
                                chunks.add(player.getLocation().getChunk());
                                aranarthPlayer.setBalance(aranarthPlayer.getBalance() - dominionCost);
                                if (NetworkManager.isActive()) {
                                    NetworkManager.getInstance().publishBalanceAdjust(player.getUniqueId(), -dominionCost);
                                }

                                List<UUID> conquered = new ArrayList<>();

                                Map<UUID, DominionRank> memberRanks = new HashMap<>();
                                memberRanks.put(player.getUniqueId(), DominionRank.LEADER);

                                Dominion dominion = new Dominion(
                                        null, dominionName, player.getUniqueId(), members, memberRanks, allies, truced, enemies,
                                        AranarthUtils.toStoredDominionWorldName(loc.getWorld().getName()), chunks,
                                        loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch(), new ItemStack[18], 0,
                                        conquered, null,
                                        // Keep the balance at the end
                                        dominionCost);
                                dominion.setFoundedTimestamp(DominionLevelUtils.getCurrentInGameDayTotal());
                                DominionUtils.createDominion(dominion);
                                UUID newDominionId = dominion.getId();
                                PersistenceUtils.saveSingleDominionToDatabase(dominion, () -> {
                                    if (NetworkManager.isActive()) {
                                        NetworkManager.getInstance().publishDominionCreate(newDominionId);
                                    }
                                });
                                Lang.broadcast("dominion.created_broadcast", "player", AranarthUtils.getNickname(player), "name", dominionName);
                                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                                    onlinePlayer.playSound(onlinePlayer, Sound.ENTITY_PLAYER_LEVELUP, 1.2F, 1.5F);
                                }
                                DiscordUtils.dominionMessage(dominion, AranarthUtils.getNickname(player) + " has founded " + dominionName, Color.GREEN);
                                RelicMissionUtils.handleDominionJoin(player);
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_be_gameplay_world")));
                            }
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.cannot_afford_create", "cost",
                                    NumberFormat.getNumberInstance().format((long) dominionCost))));
                        }
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.chunk_already_owned", "name", dominionOfChunk.getName())));
                    }
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.already_in")));
                }
            } else {
                player.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion create [gradient|gradientbold] <name>")));
            }
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_permission_create")));
        }
    }

    /**
     * Disbands an existing dominion.
     *
     * @param dominion The dominion of the executing player, if any.
     * @param player The player attempting to disband the dominion.
     * @param args The full command arguments.
     */
    private static void disbandDominion(Dominion dominion, Player player, String[] args) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

        // Admin path of /d disband <name>
        if (args.length >= 2 && aranarthPlayer.isInAdminMode() && player.hasPermission("aranarth.dominion.admin")) {
            String targetName = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
            Dominion target = DominionUtils.getDominions().stream()
                    .filter(d -> ChatUtils.stripColorFormatting(d.getName()).equalsIgnoreCase(targetName))
                    .findFirst().orElse(null);
            if (Objects.isNull(target)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.named_not_found", "name", targetName)));
                return;
            }
            String key = "admin-disband:" + target.getId();
            if (key.equals(pendingConfirmations.get(player.getUniqueId()))) {
                pendingConfirmations.remove(player.getUniqueId());
                DominionUtils.disbandDominion(target);
            } else {
                pendingConfirmations.put(player.getUniqueId(), key);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.disband_confirm", "name", target.getName())));
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.disband_confirm_hint", "name", targetName)));
            }
            return;
        }

        // Regular leader path
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }
        if (!dominion.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.only_owner_disband")));
            return;
        }
        if (Objects.nonNull(dominion.getConqueredRequest()) || Objects.nonNull(dominion.getSiege())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.disband_conquest_active")));
            return;
        }
        long oneWeekMs = 7L * 24 * 60 * 60 * 1000;
        boolean wasConquered = Objects.nonNull(DominionUtils.getConquerorOfDominion(dominion));
        if (wasConquered) {
            long timeElapsed = System.currentTimeMillis() - dominion.getConqueredTimestamp();
            if (timeElapsed < oneWeekMs) {
                long daysLeft = (oneWeekMs - timeElapsed) / (1000 * 60 * 60 * 24) + 1;
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.disband_cooldown_conquered", "days", String.valueOf(daysLeft))));
                return;
            }
        }
        if ("disband".equals(pendingConfirmations.get(player.getUniqueId()))) {
            pendingConfirmations.remove(player.getUniqueId());
            if (wasConquered) {
                // Past the 7-day lock, apply a 1-week creation/join cooldown on confirmed disband
                aranarthPlayer.setConquestDisbandCooldownEnd(System.currentTimeMillis() + oneWeekMs);
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
            }
            // Must update the relations between Dominions, and then will disband
            DominionUtils.updateDominionLeader(dominion, null, true);
        } else {
            pendingConfirmations.put(player.getUniqueId(), "disband");
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.disband_self_confirm")));
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.disband_self_confirm_hint")));
        }
    }

    /**
     * Tells the player which Dominion the searched player is in and the rank they hold there.
     *
     * @param args The arguments of the command.
     * @param player The player who executed the command.
     */
    private static void getDominionWho(String[] args, Player player) {
        if (args.length == 1) {
            sendOwnDominionWho(player);
            return;
        }
        if (args[1].isEmpty()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion who <player>")));
            return;
        }

        UUID uuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[1]);
        if (Objects.isNull(uuid)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", args[1])));
            return;
        }
        if (uuid.equals(player.getUniqueId())) {
            sendOwnDominionWho(player);
            return;
        }

        String nickname = AranarthUtils.getPlayer(uuid).getNickname();
        Dominion searchedPlayerDominion = DominionUtils.getPlayerDominion(uuid);
        if (Objects.isNull(searchedPlayerDominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.player_not_in", "player", nickname)));
            return;
        }

        DominionRank rank = getWhoRank(searchedPlayerDominion, uuid);
        String key = rank == DominionRank.LEADER ? "dominion.player_is_leader" : "dominion.player_is_in";
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, key, "player", nickname, "rank", DominionUtils.getFormattedRankName(player, rank),
                "name", searchedPlayerDominion.getName())));
    }

    /**
     * Tells the player which Dominion they are in and the rank they hold there.
     *
     * @param player The player who executed the command.
     */
    private static void sendOwnDominionWho(Player player) {
        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }

        DominionRank rank = getWhoRank(dominion, player.getUniqueId());
        String key = rank == DominionRank.LEADER ? "dominion.you_are_leader" : "dominion.you_are_in";
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, key, "rank", DominionUtils.getFormattedRankName(player, rank), "name",
                dominion.getName())));
    }

    /**
     * Provides the rank a member holds in their Dominion, treating the leader as LEADER and an unset rank as NEWCOMER.
     *
     * @param dominion The member's Dominion.
     * @param uuid The UUID of the member.
     * @return The member's rank.
     */
    private static DominionRank getWhoRank(Dominion dominion, UUID uuid) {
        if (dominion.getLeader().equals(uuid)) {
            return DominionRank.LEADER;
        }

        DominionRank rank = dominion.getMemberRank(uuid);
        if (Objects.isNull(rank)) {
            return DominionRank.NEWCOMER;
        }
        return rank;
    }

    /**
     * Updates the home of the dominion to the player's current location.
     *
     * @param dominion The dominion of the player.
     * @param player The player executing the command.
     */
    private static void updateDominionHome(Dominion dominion, Player player) {
        List<Chunk> chunks = dominion.getChunks();
        if (chunks.contains(player.getLocation().getChunk())) {
            Location loc = AranarthUtils.getSafeTeleportLocation(player.getLocation());
            if (Objects.isNull(loc)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.home_unsafe")));
                return;
            }
            dominion.setDominionHome(loc);
            DominionUtils.updateDominion(dominion);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.home_updated")));
            player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 0.5F);
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_be_in_land")));
        }
    }

    /**
     * Adds the input player to the dominion.
     *
     * @param args The arguments of the command.
     * @param dominion The dominion of the player executing the command.
     * @param player The player executing the command.
     */
    private static void invitePlayerToDominion(String[] args, Dominion dominion, Player player) {
        if (args.length == 1) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion invite <player>")));
            return;
        } else {
            if (Objects.isNull(dominion)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
                return;
            }

            if (DominionUtils.hasPermission(player, dominion, DominionPermission.INVITE)) {
                UUID inputUuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[1]);
                if (Objects.isNull(inputUuid)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", args[1])));
                    return;
                }
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(inputUuid);
                Dominion inputDominion = DominionUtils.getPlayerDominion(inputUuid);

                // If the player is not already in a Dominion
                if (Objects.isNull(inputDominion)) {
                    aranarthPlayer.setPendingDominion(dominion);
                    AranarthUtils.setPlayer(inputUuid, aranarthPlayer);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.invite_sent", "player", aranarthPlayer.getNickname())));
                    Player invitedPlayer = Bukkit.getPlayer(inputUuid);
                    if (Objects.nonNull(invitedPlayer)) {
                        if (invitedPlayer.isOnline()) {
                            invitedPlayer.sendMessage(
                                    ChatUtils.chatMessage(Lang.getFor(invitedPlayer, "dominion.invite_received", "name", dominion.getName())));
                            invitedPlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(invitedPlayer, "dominion.invite_hint")));
                        }
                    }
                    AfkUtils.warnIfTargetAfk(player, inputUuid);
                } else {
                    if (inputDominion.isSameDominion(dominion)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.already_member", "player", aranarthPlayer.getNickname())));
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(
                                Lang.getFor(player, "dominion.already_in_other", "player", aranarthPlayer.getNickname(), "name", inputDominion.getName())));
                    }
                }
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.only_leader")));
            }
        }
    }

    /**
     * Allows the player to accept a pending Dominion invitation.
     *
     * @param player The player executing the command.
     */
    private static void acceptDominionInvite(Player player) {
        Dominion playerDominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        // Trying to join a Dominion when already in one
        if (Objects.nonNull(playerDominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_leave_first")));
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        long cooldownEnd = aranarthPlayer.getConquestDisbandCooldownEnd();
        if (cooldownEnd > System.currentTimeMillis()) {
            long daysLeft = (cooldownEnd - System.currentTimeMillis()) / (1000 * 60 * 60 * 24) + 1;
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.join_cooldown_conquered", "days", String.valueOf(daysLeft))));
            return;
        }
        Dominion dominion = aranarthPlayer.getPendingDominion();
        // Always clear the pending invite so stale accepts can't resurrect disbanded dominions
        aranarthPlayer.setPendingDominion(null);
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        // If the player has a pending Dominion invitation
        if (Objects.nonNull(dominion)) {
            // Guard against stale invites where the dominion was disbanded before acceptance
            if (Objects.isNull(DominionUtils.getDominionById(dominion.getId()))) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_longer_exists")));
                return;
            }
            dominion.getMembers().add(player.getUniqueId());
            dominion.setMemberRank(player.getUniqueId(), DominionRank.NEWCOMER);
            DominionUtils.updateDominion(dominion);
            DominionLevelUtils.reevaluateDominion(dominion);

            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                if (dominion.getMembers().contains(onlinePlayer.getUniqueId())) {
                    onlinePlayer.sendMessage(
                            ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.member_joined", "player", aranarthPlayer.getNickname())));
                    onlinePlayer.playSound(onlinePlayer, Sound.ENTITY_PLAYER_LEVELUP, 1F, 1.2F);
                }
            }
            RelicMissionUtils.handleDominionJoin(player);
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_invitation")));
        }
    }

    /**
     * Starts an Illager Onslaught against a Dominion near the admin, as if a patrol had triggered it. Requires admin
     * mode and {@code aranarth.dominion.admin}. Without a name, the Dominion whose land the admin stands in is used.
     *
     * @param args The arguments of the command, as {@code onslaught [dominion]}.
     * @param player The admin executing the command.
     */
    private static void adminStartOnslaught(String[] args, Player player) {
        if (!player.hasPermission("aranarth.dominion.admin")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            return;
        }
        if (!AranarthUtils.getPlayer(player.getUniqueId()).isInAdminMode()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "admin.must_be_admin")));
            return;
        }

        Dominion target;
        if (args.length >= 2) {
            String dominionName = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
            target = DominionUtils.getDominions().stream()
                    .filter(d -> ChatUtils.stripColorFormatting(d.getName()).equalsIgnoreCase(dominionName))
                    .findFirst().orElse(null);
            if (Objects.isNull(target)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.named_not_found", "name", dominionName)));
                return;
            }
        } else {
            target = DominionUtils.getDominionOfChunkAnywhere(player.getLocation().getChunk());
            if (Objects.isNull(target)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_be_in_land")));
                return;
            }
        }
        if (IllagerOnslaughtUtils.isUnderOnslaught(target)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "onslaught.already_active", "dominion", target.getName())));
            return;
        }
        // An onslaught with no defender actively playing on this server would only end in a loss of balance
        if (IllagerOnslaughtUtils.getActiveMembers(target).isEmpty()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "onslaught.no_members_online", "dominion", target.getName())));
            return;
        }

        IllagerOnslaughtUtils.startOnslaught(target, player.getLocation());
        AranarthCore.getInstance().getLogger().info(player.getName() + " started an Illager Onslaught against " + target.getName());
    }

    /**
     * Adds a player straight into a Dominion as a Newcomer without an invitation. Requires admin mode and
     * {@code aranarth.dominion.admin}, and skips the conquest join cooldown.
     *
     * @param args The arguments of the command, as {@code add <player> <dominion>}.
     * @param player The admin executing the command.
     */
    private static void adminAddPlayer(String[] args, Player player) {
        AranarthPlayer adminAranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (!player.hasPermission("aranarth.dominion.admin")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            return;
        }
        if (!adminAranarthPlayer.isInAdminMode()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "admin.must_be_admin")));
            return;
        }
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion add <player> <dominion>")));
            return;
        }

        UUID targetUuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[1]);
        if (Objects.isNull(targetUuid)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", args[1])));
            return;
        }

        String dominionName = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        Dominion target = DominionUtils.getDominions().stream()
                .filter(d -> ChatUtils.stripColorFormatting(d.getName()).equalsIgnoreCase(dominionName))
                .findFirst().orElse(null);
        if (Objects.isNull(target)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.named_not_found", "name", dominionName)));
            return;
        }

        AranarthPlayer targetAranarthPlayer = AranarthUtils.getPlayer(targetUuid);
        Dominion currentDominion = DominionUtils.getPlayerDominion(targetUuid);
        if (Objects.nonNull(currentDominion)) {
            if (currentDominion.isSameDominion(target)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.already_member", "player", targetAranarthPlayer.getNickname())));
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.already_in_other", "player", targetAranarthPlayer.getNickname(),
                        "name", currentDominion.getName())));
            }
            return;
        }

        // A leftover invitation would otherwise let them accept into a second Dominion later
        targetAranarthPlayer.setPendingDominion(null);
        AranarthUtils.setPlayer(targetUuid, targetAranarthPlayer);

        target.getMembers().add(targetUuid);
        target.setMemberRank(targetUuid, DominionRank.NEWCOMER);
        DominionUtils.updateDominion(target);
        DominionLevelUtils.reevaluateDominion(target);

        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.admin_added", "player", targetAranarthPlayer.getNickname(),
                "name", target.getName())));
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            if (target.getMembers().contains(onlinePlayer.getUniqueId())) {
                onlinePlayer.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.member_joined", "player", targetAranarthPlayer.getNickname())));
                onlinePlayer.playSound(onlinePlayer, Sound.ENTITY_PLAYER_LEVELUP, 1F, 1.2F);
            }
        }

        Player addedPlayer = Bukkit.getPlayer(targetUuid);
        if (Objects.nonNull(addedPlayer)) {
            RelicMissionUtils.handleDominionJoin(addedPlayer);
        }
    }

    /**
     * Forces a farmland recount for a dominion. Op-only.
     * Usage: /d rescan [dominion name]
     */
    private static void rescanDominion(String[] args, Player player) {
        if (!player.isOp()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            return;
        }
        Dominion target;
        if (args.length >= 2) {
            String name = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
            target = DominionUtils.getDominions().stream()
                    .filter(d -> d.getName().equalsIgnoreCase(name))
                    .findFirst().orElse(null);
            if (Objects.isNull(target)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.named_not_found", "name", name)));
                return;
            }
        } else {
            target = DominionUtils.getPlayerDominion(player.getUniqueId());
            if (Objects.isNull(target)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
                return;
            }
        }
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.rescan_start", "name", target.getName())));
        DominionLevelUtils.rescanFarmland(target, count ->
                player.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(player, "dominion.rescan_complete", "count", String.valueOf(count), "name", target.getName()))));
    }

    /**
     * Dispatches /d region sub-commands.
     */
    private static void handleRegion(String[] args, Dominion dominion, Player player) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }

        if (!DominionUtils.hasPermission(player, dominion, DominionPermission.MANAGE_REGIONS)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_permission_regions")));
            return;
        }

        // No sub-command opens the region management GUI
        if (args.length < 2) {
            GuiDominionRegions.open(player);
            player.playSound(player, Sound.BLOCK_CHEST_OPEN, 1F, 1F);
            return;
        }

        String sub = args[1].toLowerCase();
        switch (sub) {
            case "create" -> regionCreate(args, dominion, player);
            case "claim" -> regionClaim(args, dominion, player);
            case "unclaim" -> regionUnclaim(dominion, player);
            case "rename" -> regionRename(args, dominion, player);
            case "add" -> regionAdd(args, dominion, player);
            case "remove" -> regionRemove(args, dominion, player);
            case "public" -> regionSetPublic(dominion, player, true);
            case "private" -> regionSetPublic(dominion, player, false);
            case "mapcolor" -> regionSetMapColor(args, dominion, player);
            default -> player.sendMessage(ChatUtils.chatMessage(
                    Lang.getFor(player, "general.invalid_syntax", "usage", "d region <create|claim|unclaim|rename|add|remove|public|private|mapcolor>")));
        }
    }

    private static void regionCreate(String[] args, Dominion dominion, Player player) {
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "d region create <name>")));
            return;
        }

        int level = dominion.getDominionLevel();
        int maxRegions = REGION_LIMITS_BY_LEVEL[level - 1];
        if (maxRegions == 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_level_required")));
            return;
        }
        int currentRegions = dominion.getRegionMembers().size();
        if (maxRegions != Integer.MAX_VALUE && currentRegions >= maxRegions) {
            player.sendMessage(ChatUtils.chatMessage(
                    Lang.getFor(player, "dominion.region_limit_reached", "limit", String.valueOf(maxRegions), "level", String.valueOf(level))));
            return;
        }

        String regionName = DominionUtils.parseRegionName(args, 2);
        if (Objects.isNull(regionName)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_name_invalid")));
            return;
        }

        Chunk currentChunk = player.getLocation().getChunk();
        Dominion chunkDominion = DominionUtils.getDominionOfChunk(currentChunk);
        if (Objects.isNull(chunkDominion) || !chunkDominion.isSameDominion(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_stand_in_chunk")));
            return;
        }

        String chunkKey = DominionUtils.getChunkKey(currentChunk);
        String existingRegion = dominion.getRegionChunkNames().get(chunkKey);
        if (Objects.nonNull(existingRegion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.chunk_already_in_region", "region", existingRegion)));
            return;
        }

        if (Objects.nonNull(DominionUtils.findRegionName(dominion, regionName))) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_already_exists", "region", regionName)));
            return;
        }

        dominion.getRegionChunkNames().put(chunkKey, regionName);
        dominion.getRegionMembers().put(regionName, new HashSet<>());
        DominionUtils.updateDominion(dominion);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_created", "region", regionName)));
    }

    private static void regionClaim(String[] args, Dominion dominion, Player player) {
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "d region claim <name>")));
            return;
        }

        String inputName = String.join(" ", Arrays.copyOfRange(args, 2, args.length)).trim().replaceAll("\\s+", " ");
        String regionName = DominionUtils.findRegionName(dominion, inputName);
        if (Objects.isNull(regionName)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_not_found", "region", inputName)));
            return;
        }

        Chunk currentChunk = player.getLocation().getChunk();
        Dominion chunkDominion = DominionUtils.getDominionOfChunk(currentChunk);
        if (Objects.isNull(chunkDominion) || !chunkDominion.isSameDominion(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_stand_in_chunk")));
            return;
        }

        String chunkKey = DominionUtils.getChunkKey(currentChunk);
        String existingRegion = dominion.getRegionChunkNames().get(chunkKey);
        if (Objects.nonNull(existingRegion)) {
            if (existingRegion.equals(regionName)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.chunk_already_in_region", "region", regionName)));
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.chunk_already_in_region", "region", existingRegion)));
            }
            return;
        }

        dominion.getRegionChunkNames().put(chunkKey, regionName);
        DominionUtils.updateDominion(dominion);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_chunk_added", "region", regionName)));
    }

    /**
     * Removes the chunk the player is standing in from its region. The region is kept even when it has no
     * chunks left, so it can be claimed into again or deleted from the GUI.
     *
     * @param dominion The player's dominion.
     * @param player The player.
     */
    private static void regionUnclaim(Dominion dominion, Player player) {
        Chunk currentChunk = player.getLocation().getChunk();
        Dominion chunkDominion = DominionUtils.getDominionOfChunk(currentChunk);
        if (Objects.isNull(chunkDominion) || !chunkDominion.isSameDominion(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_stand_in_chunk")));
            return;
        }

        String regionName = dominion.getRegionChunkNames().remove(DominionUtils.getChunkKey(currentChunk));
        if (Objects.isNull(regionName)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_region")));
            return;
        }

        DominionUtils.updateDominion(dominion);
        AranarthCore.refreshSquaremap();
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_chunk_removed", "region", regionName)));
    }

    /**
     * Sets the map color of a region, using the same colors as /d mapcolor. The region is the one that
     * is named, or the one the player is standing in when no name is given. Resetting it makes the
     * region use the Dominion's color again.
     *
     * @param args The command arguments (args[2] is the color, and any arguments after it are the region name).
     * @param dominion The player's dominion.
     * @param player The player.
     */
    private static void regionSetMapColor(String[] args, Dominion dominion, Player player) {
        // Hex map colors are restricted to Saints with gradient access
        boolean canUseHex = player.hasPermission("aranarth.chat.gradient");
        if (args.length < 3) {
            player.sendMessage(
                    ChatUtils.chatMessage(Lang.getFor(player, canUseHex ? "dominion.region_mapcolor_usage" : "dominion.region_mapcolor_usage_no_hex")));
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.mapcolor_colors")));
            return;
        }

        String regionName;
        if (args.length > 3) {
            String inputName = String.join(" ", Arrays.copyOfRange(args, 3, args.length)).trim().replaceAll("\\s+", " ");
            regionName = DominionUtils.findRegionName(dominion, inputName);
            if (Objects.isNull(regionName)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_not_found", "region", inputName)));
                return;
            }
        } else {
            Chunk currentChunk = player.getLocation().getChunk();
            Dominion chunkDominion = DominionUtils.getDominionOfChunk(currentChunk);
            if (Objects.isNull(chunkDominion) || !chunkDominion.isSameDominion(dominion)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_stand_in_chunk")));
                return;
            }

            regionName = dominion.getRegionChunkNames().get(DominionUtils.getChunkKey(currentChunk));
            if (Objects.isNull(regionName)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_region")));
                return;
            }
        }

        String input = args[2].toLowerCase();
        String colorCode = parseMapColor(input);
        if (Objects.isNull(colorCode)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, canUseHex ? "dominion.mapcolor_invalid" : "dominion.mapcolor_invalid_no_hex")));
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.mapcolor_colors")));
            return;
        }
        if (colorCode.startsWith("&#") && !canUseHex) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.mapcolor_no_hex_perm")));
            return;
        }

        DominionUtils.setRegionMapColor(player, dominion, regionName, colorCode, input);
    }

    private static void regionRename(String[] args, Dominion dominion, Player player) {
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "d region rename <new name>")));
            return;
        }

        Chunk currentChunk = player.getLocation().getChunk();
        Dominion chunkDominion = DominionUtils.getDominionOfChunk(currentChunk);
        if (Objects.isNull(chunkDominion) || !chunkDominion.isSameDominion(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_stand_in_chunk")));
            return;
        }

        String chunkKey = DominionUtils.getChunkKey(currentChunk);
        String regionName = dominion.getRegionChunkNames().get(chunkKey);
        if (Objects.isNull(regionName)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_region")));
            return;
        }

        String newName = DominionUtils.parseRegionName(args, 2);
        if (Objects.isNull(newName)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_name_invalid")));
            return;
        }
        // Changing only the capitalization of the region's own name is allowed
        String existingName = DominionUtils.findRegionName(dominion, newName);
        if (Objects.nonNull(existingName) && !existingName.equals(regionName)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_already_exists", "region", newName)));
            return;
        }

        dominion.getRegionChunkNames().replaceAll((k, v) -> v.equals(regionName) ? newName : v);
        Set<UUID> members = dominion.getRegionMembers().remove(regionName);
        dominion.getRegionMembers().put(newName, Objects.nonNull(members) ? members : new HashSet<>());
        if (dominion.getPublicRegions().remove(regionName)) {
            dominion.getPublicRegions().add(newName);
        }
        String mapColor = dominion.getRegionMapColors().remove(regionName);
        if (Objects.nonNull(mapColor)) {
            dominion.getRegionMapColors().put(newName, mapColor);
        }
        Material icon = dominion.getRegionIcons().remove(regionName);
        if (Objects.nonNull(icon)) {
            dominion.getRegionIcons().put(newName, icon);
        }
        DominionUtils.updateDominion(dominion);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_renamed", "region", regionName, "name", newName)));
    }

    private static void regionAdd(String[] args, Dominion dominion, Player player) {
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "d region add <player>")));
            return;
        }

        Chunk currentChunk = player.getLocation().getChunk();
        Dominion chunkDominion = DominionUtils.getDominionOfChunk(currentChunk);
        if (Objects.isNull(chunkDominion) || !chunkDominion.isSameDominion(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_stand_in_chunk")));
            return;
        }

        String chunkKey = DominionUtils.getChunkKey(currentChunk);
        String regionName = dominion.getRegionChunkNames().get(chunkKey);
        if (Objects.isNull(regionName)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_region")));
            return;
        }

        UUID inputUuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[2]);
        if (Objects.isNull(inputUuid)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", args[2])));
            return;
        }

        AranarthPlayer targetAranarthPlayer = AranarthUtils.getPlayer(inputUuid);
        // In the SMP anyone can be added as a guest of the region, which only lets them use its doors, buttons and the like
        if (!dominion.getMembers().contains(inputUuid) && !AranarthUtils.isSmpWorld(currentChunk.getWorld().getName())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.player_not_member", "player", targetAranarthPlayer.getNickname())));
            return;
        }

        Set<UUID> members = dominion.getRegionMembers().computeIfAbsent(regionName, k -> new HashSet<>());
        if (members.contains(inputUuid)) {
            player.sendMessage(ChatUtils.chatMessage(
                    Lang.getFor(player, "dominion.region_already_member", "player", targetAranarthPlayer.getNickname(), "region", regionName)));
            return;
        }
        members.add(inputUuid);
        DominionUtils.updateDominion(dominion);
        player.sendMessage(
                ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_member_added", "player", targetAranarthPlayer.getNickname(), "region", regionName)));
        Player targetPlayer = Bukkit.getPlayer(inputUuid);
        if (Objects.nonNull(targetPlayer)) {
            targetPlayer.sendMessage(
                    ChatUtils.chatMessage(Lang.getFor(targetPlayer, "dominion.region_you_were_added", "region", regionName, "name", dominion.getName())));
        }
    }

    private static void regionRemove(String[] args, Dominion dominion, Player player) {
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "d region remove <player>")));
            return;
        }

        Chunk currentChunk = player.getLocation().getChunk();
        Dominion chunkDominion = DominionUtils.getDominionOfChunk(currentChunk);
        if (Objects.isNull(chunkDominion) || !chunkDominion.isSameDominion(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_stand_in_chunk")));
            return;
        }

        String chunkKey = DominionUtils.getChunkKey(currentChunk);
        String regionName = dominion.getRegionChunkNames().get(chunkKey);
        if (Objects.isNull(regionName)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_region")));
            return;
        }

        UUID inputUuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[2]);
        if (Objects.isNull(inputUuid)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", args[2])));
            return;
        }

        AranarthPlayer targetAranarthPlayer = AranarthUtils.getPlayer(inputUuid);
        Set<UUID> members = dominion.getRegionMembers().getOrDefault(regionName, new HashSet<>());
        if (!members.contains(inputUuid)) {
            player.sendMessage(ChatUtils.chatMessage(
                    Lang.getFor(player, "dominion.region_not_member", "player", targetAranarthPlayer.getNickname(), "region", regionName)));
            return;
        }
        members.remove(inputUuid);
        DominionUtils.updateDominion(dominion);
        player.sendMessage(ChatUtils.chatMessage(
                Lang.getFor(player, "dominion.region_member_removed", "player", targetAranarthPlayer.getNickname(), "region", regionName)));
    }

    /**
     * Makes the region the player is standing in public or private. A public region uses the normal
     * Dominion permissions, while a private region can only be used by its members.
     *
     * @param dominion The player's dominion.
     * @param player The player.
     * @param makePublic Whether the region is being made public.
     */
    private static void regionSetPublic(Dominion dominion, Player player, boolean makePublic) {
        Chunk currentChunk = player.getLocation().getChunk();
        Dominion chunkDominion = DominionUtils.getDominionOfChunk(currentChunk);
        if (Objects.isNull(chunkDominion) || !chunkDominion.isSameDominion(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_stand_in_chunk")));
            return;
        }

        String regionName = dominion.getRegionChunkNames().get(DominionUtils.getChunkKey(currentChunk));
        if (Objects.isNull(regionName)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_region")));
            return;
        }

        if (dominion.isRegionPublic(regionName) == makePublic) {
            player.sendMessage(ChatUtils.chatMessage(
                    Lang.getFor(player, makePublic ? "dominion.region_already_public" : "dominion.region_already_private", "region", regionName)));
            return;
        }

        DominionUtils.setRegionPublic(dominion, regionName, makePublic);
        DominionUtils.updateDominion(dominion);
        player.sendMessage(
                ChatUtils.chatMessage(Lang.getFor(player, makePublic ? "dominion.region_now_public" : "dominion.region_now_private", "region", regionName)));
    }

    /**
     * Removes the player from their Dominion once they confirm by entering {@code /d leave} a second time within 30 seconds.
     *
     * @param dominion The Dominion of the player, or null if they are not in one.
     * @param player The player leaving.
     */
    private static void leaveDominion(Dominion dominion, Player player) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }
        if (dominion.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.cannot_leave_own")));
            return;
        }

        UUID uuid = player.getUniqueId();
        if (!"leave".equals(pendingConfirmations.get(uuid))) {
            pendingConfirmations.put(uuid, "leave");
            // Expires so an accidental /d leave long after the first one never counts as the confirmation
            Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> pendingConfirmations.remove(uuid, "leave"), LEAVE_CONFIRM_TICKS);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.leave_confirm", "name", dominion.getName())));
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.leave_confirm_hint")));
            return;
        }

        pendingConfirmations.remove(uuid);
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
        DominionUtils.removePlayerFromDominion(uuid);
        dominion.getMembers().remove(uuid);
        dominion.getMemberRanks().remove(uuid);
        dominion.getRegionMembers().values().forEach(members -> members.remove(uuid));
        DominionUtils.updateDominion(dominion);
        DominionLevelUtils.reevaluateDominion(dominion);
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            if (dominion.getMembers().contains(onlinePlayer.getUniqueId())) {
                onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.member_left", "player", aranarthPlayer.getNickname())));
            }
        }
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.you_left", "name", dominion.getName())));
    }

    /**
     * Removes the specified Player from the Dominion.
     *
     * @param args The command arguments.
     * @param dominion The Dominion of the player executing the command.
     * @param player The player executing the command.
     */
    private static void removePlayer(String[] args, Dominion dominion, Player player) {
        if (args.length == 1) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion remove <player>")));
            return;
        }

        if (Objects.nonNull(dominion)) {
            if (DominionUtils.hasPermission(player, dominion, DominionPermission.REMOVE_MEMBER)) {
                if (player.getName().equalsIgnoreCase(args[1])) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.cannot_remove_self")));
                    return;
                }

                UUID inputUuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[1]);
                if (Objects.nonNull(inputUuid)) {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(inputUuid);
                    if (!dominion.getMembers().contains(inputUuid)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.player_not_member", "player", aranarthPlayer.getNickname())));
                        return;
                    }

                    DominionUtils.removePlayerFromDominion(inputUuid);
                    dominion.getMembers().remove(inputUuid);
                    dominion.getMemberRanks().remove(inputUuid);
                    dominion.getRegionMembers().values().forEach(members -> members.remove(inputUuid));
                    DominionUtils.updateDominion(dominion);
                    DominionLevelUtils.reevaluateDominion(dominion);
                    for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                        if (dominion.getMembers().contains(onlinePlayer.getUniqueId())) {
                            onlinePlayer.sendMessage(ChatUtils.chatMessage(
                                    Lang.getFor(onlinePlayer, "dominion.member_removed_broadcast", "player", aranarthPlayer.getNickname())));
                        }
                    }

                    OfflinePlayer removedPlayer = Bukkit.getOfflinePlayer(inputUuid);
                    if (removedPlayer.isOnline()) {
                        removedPlayer.getPlayer().sendMessage(
                                ChatUtils.chatMessage(Lang.getFor(removedPlayer.getPlayer(), "dominion.you_were_removed", "name", dominion.getName())));
                    }
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", args[1])));
                }
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_permission_remove")));
            }
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
        }
    }

    /**
     * Handles sending or accepting an alliance request with another Dominion.
     *
     * @param args The arguments of the command.
     * @param dominion The dominion of the player executing the command.
     * @param player The player executing the command.
     */
    private static void allyDominion(String[] args, Dominion dominion, Player player) {
        if (Objects.nonNull(dominion)) {
            StringBuilder dominionNameBuilder = new StringBuilder();
            for (int i = 1; i < args.length; i++) {
                dominionNameBuilder.append(args[i]);
                if (i < args.length - 1) {
                    dominionNameBuilder.append(" ");
                }
            }

            List<Dominion> dominions = DominionUtils.getDominions();
            boolean wasDominionFound = false;
            for (Dominion dominionFromList : dominions) {
                if (ChatUtils.stripColorFormatting(dominionFromList.getName()).equalsIgnoreCase(dominionNameBuilder.toString())) {
                    if (dominion.isSameDominion(dominionFromList)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.ally_self")));
                        return;
                    }

                    if (isInConquestRelation(dominion, dominionFromList)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.relation_conquest_locked", "name", dominionFromList.getName())));
                        return;
                    }

                    wasDominionFound = true;
                    if (dominion.getLeader().equals(player.getUniqueId())) {
                        if (dominionFromList.getAllianceRequests().contains(dominion.getLeader())) {
                            player.sendMessage(
                                    ChatUtils.chatMessage(Lang.getFor(player, "dominion.ally_request_already_sent", "name", dominionFromList.getName())));
                            return;
                        }

                        boolean wasAllied = dominion.isAllied(dominionFromList);
                        boolean wasTruced = dominion.isTruced(dominionFromList);
                        boolean wasEnemied = dominion.isEnemied(dominionFromList);

                        if (wasAllied) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.already_allied", "name", dominionFromList.getName())));
                            return;
                        }

                        // If accepting a request for an alliance
                        if (dominion.getAllianceRequests().contains(dominionFromList.getLeader())) {
                            resetDominionRelations(dominion, dominionFromList);

                            dominion.getAllied().add(dominionFromList.getLeader());
                            dominionFromList.getAllied().add(dominion.getLeader());
                            DominionUtils.updateDominion(dominion);
                            DominionUtils.updateDominion(dominionFromList);

                            for (Player online : Bukkit.getOnlinePlayers()) {
                                online.sendMessage(ChatUtils.chatMessage(
                                        Lang.getFor(online, "dominion.now_allied", "name", dominion.getName(), "other", dominionFromList.getName())));
                            }
                            Bukkit.getConsoleSender().sendMessage(ChatUtils.chatMessage(
                                    Lang.getDefault("dominion.now_allied", "name", dominion.getName(), "other", dominionFromList.getName())));
                            DiscordUtils.dominionMessage(dominion, dominion.getName() + " is now allied with " + dominionFromList.getName(),
                                    new Color(170, 0, 170));
                            if (NetworkManager.isActive()) {
                                NetworkManager.getInstance().publishLangBroadcast("dominion.now_allied", "name", dominion.getName(), "other",
                                        dominionFromList.getName());
                                NetworkManager.getInstance().publishDominionRelationUpdate(dominion.getId(), dominionFromList.getId(), "ally");
                            }
                        } else {
                            // If sending a new request for an alliance
                            List<UUID> allianceRequests = dominionFromList.getAllianceRequests();
                            allianceRequests.add(dominion.getLeader());
                            dominionFromList.setAllianceRequests(allianceRequests);

                            DominionUtils.updateDominion(dominionFromList);

                            if (wasAllied) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.already_allied", "name", dominionFromList.getName())));
                            } else {
                                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                                    int domVol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getDominionSoundVolume();
                                    if (dominion.getMembers().contains(onlinePlayer.getUniqueId())) {
                                        if (domVol > 0) {
                                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_0, domVol / 100f, 0.9F);
                                        }
                                        onlinePlayer.sendMessage(ChatUtils.chatMessage(
                                                Lang.getFor(onlinePlayer, "dominion.ally_request_sent_notify", "name", dominionFromList.getName())));
                                    } else if (dominionFromList.getMembers().contains(onlinePlayer.getUniqueId())) {
                                        if (domVol > 0) {
                                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_0, domVol / 100f, 0.9F);
                                        }
                                        onlinePlayer.sendMessage(ChatUtils.chatMessage(
                                                Lang.getFor(onlinePlayer, "dominion.ally_request_received_notify", "name", dominion.getName())));
                                    }
                                }
                                if (NetworkManager.isActive()) {
                                    NetworkManager.getInstance().publishDominionDiploRequest(dominionFromList.getId(), dominion.getLeader(), "ally");
                                }
                            }
                        }
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return;
                    }
                    break;
                }
            }

            if (!wasDominionFound) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_found", "name", dominionNameBuilder.toString())));
            }
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
        }
    }

    /**
     * Handles sending or accepting a truce request with another Dominion.
     *
     * @param args The arguments of the command.
     * @param dominion The dominion of the player executing the command.
     * @param player The player executing the command.
     */
    private static void truceDominion(String[] args, Dominion dominion, Player player) {
        if (Objects.nonNull(dominion)) {
            StringBuilder dominionNameBuilder = new StringBuilder();
            for (int i = 1; i < args.length; i++) {
                dominionNameBuilder.append(args[i]);
                if (i < args.length - 1) {
                    dominionNameBuilder.append(" ");
                }
            }

            List<Dominion> dominions = DominionUtils.getDominions();
            boolean wasDominionFound = false;
            for (Dominion dominionFromList : dominions) {
                if (ChatUtils.stripColorFormatting(dominionFromList.getName()).equalsIgnoreCase(dominionNameBuilder.toString())) {
                    if (dominion.isSameDominion(dominionFromList)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.truce_self")));
                        return;
                    }

                    if (isInConquestRelation(dominion, dominionFromList)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.relation_conquest_locked", "name", dominionFromList.getName())));
                        return;
                    }

                    wasDominionFound = true;
                    if (dominion.getLeader().equals(player.getUniqueId())) {
                        if (dominionFromList.getTruceRequests().contains(dominion.getLeader())) {
                            player.sendMessage(
                                    ChatUtils.chatMessage(Lang.getFor(player, "dominion.truce_request_already_sent", "name", dominionFromList.getName())));
                            return;
                        }

                        boolean wasAllied = dominion.isAllied(dominionFromList);
                        boolean wasTruced = dominion.isTruced(dominionFromList);
                        boolean wasEnemied = dominion.isEnemied(dominionFromList);

                        if (wasTruced) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.already_truced", "name", dominionFromList.getName())));
                            return;
                        }

                        // If accepting a request for a truce
                        if (dominion.getTruceRequests().contains(dominionFromList.getLeader())) {
                            resetDominionRelations(dominion, dominionFromList);

                            dominion.getTruced().add(dominionFromList.getLeader());
                            dominionFromList.getTruced().add(dominion.getLeader());
                            DominionUtils.updateDominion(dominion);
                            DominionUtils.updateDominion(dominionFromList);

                            for (Player online : Bukkit.getOnlinePlayers()) {
                                online.sendMessage(ChatUtils.chatMessage(
                                        Lang.getFor(online, "dominion.now_truced", "name", dominion.getName(), "other", dominionFromList.getName())));
                            }
                            Bukkit.getConsoleSender().sendMessage(ChatUtils.chatMessage(
                                    Lang.getDefault("dominion.now_truced", "name", dominion.getName(), "other", dominionFromList.getName())));
                            DiscordUtils.dominionMessage(dominion, dominion.getName() + " is now truced with " + dominionFromList.getName(),
                                    new Color(255, 85, 255));
                            if (NetworkManager.isActive()) {
                                NetworkManager.getInstance().publishLangBroadcast("dominion.now_truced", "name", dominion.getName(), "other",
                                        dominionFromList.getName());
                                NetworkManager.getInstance().publishDominionRelationUpdate(dominion.getId(), dominionFromList.getId(), "truce");
                            }
                        } else {
                            // If sending a new request for a truce
                            List<UUID> truceRequests = dominionFromList.getTruceRequests();
                            truceRequests.add(dominion.getLeader());
                            dominionFromList.setTruceRequests(truceRequests);

                            DominionUtils.updateDominion(dominionFromList);

                            if (wasTruced) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.already_truced", "name", dominionFromList.getName())));
                            } else {
                                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                                    int domVol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getDominionSoundVolume();
                                    if (dominion.getMembers().contains(onlinePlayer.getUniqueId())) {
                                        if (domVol > 0) {
                                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_0, domVol / 100f, 0.9F);
                                        }
                                        onlinePlayer.sendMessage(ChatUtils.chatMessage(
                                                Lang.getFor(onlinePlayer, "dominion.truce_request_sent_notify", "name", dominionFromList.getName())));
                                    } else if (dominionFromList.getMembers().contains(onlinePlayer.getUniqueId())) {
                                        if (domVol > 0) {
                                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_0, domVol / 100f, 0.9F);
                                        }
                                        onlinePlayer.sendMessage(ChatUtils.chatMessage(
                                                Lang.getFor(onlinePlayer, "dominion.truce_request_received_notify", "name", dominion.getName())));
                                    }
                                }
                                if (NetworkManager.isActive()) {
                                    NetworkManager.getInstance().publishDominionDiploRequest(dominionFromList.getId(), dominion.getLeader(), "truce");
                                }
                            }
                        }
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return;
                    }
                    break;
                }
            }

            if (!wasDominionFound) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_found", "name", dominionNameBuilder.toString())));
            }
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
        }
    }

    /**
     * Handles setting another Dominion as an enemy.
     *
     * @param args The arguments of the command.
     * @param dominion The dominion of the player executing the command.
     * @param player The player executing the command.
     */
    private static void enemyDominion(String[] args, Dominion dominion, Player player) {
        if (Objects.nonNull(dominion)) {
            StringBuilder dominionNameBuilder = new StringBuilder();
            for (int i = 1; i < args.length; i++) {
                dominionNameBuilder.append(args[i]);
                if (i < args.length - 1) {
                    dominionNameBuilder.append(" ");
                }
            }

            List<Dominion> dominions = DominionUtils.getDominions();
            boolean wasDominionFound = false;
            for (Dominion dominionFromList : dominions) {
                if (ChatUtils.stripColorFormatting(dominionFromList.getName()).equalsIgnoreCase(dominionNameBuilder.toString())) {
                    if (dominion.isSameDominion(dominionFromList)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.enemy_self")));
                        return;
                    }

                    if (isInConquestRelation(dominion, dominionFromList)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.relation_conquest_locked", "name", dominionFromList.getName())));
                        return;
                    }

                    wasDominionFound = true;
                    if (dominion.getLeader().equals(player.getUniqueId())) {
                        // Enemy the opposing Dominion
                        if (!dominion.getEnemied().contains(dominionFromList.getLeader())) {
                            dominion.getEnemied().add(dominionFromList.getLeader());
                            dominion.getAllied().remove(dominionFromList.getLeader());
                            dominion.getTruced().remove(dominionFromList.getLeader());

                            DominionUtils.updateDominion(dominion);
                            // Only add to the other dominion if they are not already enemies
                            if (!dominionFromList.getEnemied().contains(dominion.getLeader())) {
                                dominionFromList.getEnemied().add(dominion.getLeader());
                                dominionFromList.getAllied().remove(dominion.getLeader());
                                dominionFromList.getTruced().remove(dominion.getLeader());
                                DominionUtils.updateDominion(dominionFromList);
                            }

                            for (Player online : Bukkit.getOnlinePlayers()) {
                                online.sendMessage(ChatUtils.chatMessage(
                                        Lang.getFor(online, "dominion.now_enemied", "name", dominion.getName(), "other", dominionFromList.getName())));
                            }
                            Bukkit.getConsoleSender().sendMessage(ChatUtils.chatMessage(
                                    Lang.getDefault("dominion.now_enemied", "name", dominion.getName(), "other", dominionFromList.getName())));
                            DiscordUtils.dominionMessage(dominion, dominion.getName() + " has enemied " + dominionFromList.getName(), new Color(255, 85, 85));
                            if (NetworkManager.isActive()) {
                                NetworkManager.getInstance().publishLangBroadcast("dominion.now_enemied", "name", dominion.getName(), "other",
                                        dominionFromList.getName());
                                NetworkManager.getInstance().publishDominionRelationUpdate(dominion.getId(), dominionFromList.getId(), "enemy");
                            }
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.already_enemied", "name", dominionFromList.getName())));
                            return;
                        }
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return;
                    }
                    break;
                }
            }

            if (!wasDominionFound) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_found", "name", dominionNameBuilder.toString())));
            }
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
        }
    }

    /**
     * Handles setting another Dominion as neutral.
     *
     * @param args The arguments of the command.
     * @param dominion The dominion of the player executing the command.
     * @param player The player executing the command.
     */
    private static void neutralDominion(String[] args, Dominion dominion, Player player) {
        if (Objects.nonNull(dominion)) {
            StringBuilder dominionNameBuilder = new StringBuilder();
            for (int i = 1; i < args.length; i++) {
                dominionNameBuilder.append(args[i]);
                if (i < args.length - 1) {
                    dominionNameBuilder.append(" ");
                }
            }

            List<Dominion> dominions = DominionUtils.getDominions();
            boolean wasDominionFound = false;
            for (Dominion dominionFromList : dominions) {
                if (ChatUtils.stripColorFormatting(dominionFromList.getName()).equalsIgnoreCase(dominionNameBuilder.toString())) {
                    if (dominion.isSameDominion(dominionFromList)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.neutral_self")));
                        return;
                    }

                    if (isInConquestRelation(dominion, dominionFromList)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.relation_conquest_locked", "name", dominionFromList.getName())));
                        return;
                    }

                    wasDominionFound = true;
                    if (dominion.getLeader().equals(player.getUniqueId())) {
                        if (dominionFromList.getNeutralRequests().contains(dominion.getLeader())) {
                            player.sendMessage(
                                    ChatUtils.chatMessage(Lang.getFor(player, "dominion.neutral_request_already_sent", "name", dominionFromList.getName())));
                            return;
                        }

                        boolean wasAllied = dominion.isAllied(dominionFromList);
                        boolean wasTruced = dominion.isTruced(dominionFromList);
                        boolean wasEnemied = dominion.isEnemied(dominionFromList);

                        // If accepting a request for neutrality (only when currently enemied)
                        if (wasEnemied && dominion.getNeutralRequests().contains(dominionFromList.getLeader())) {
                            resetDominionRelations(dominion, dominionFromList);

                            for (Player online : Bukkit.getOnlinePlayers()) {
                                online.sendMessage(ChatUtils.chatMessage(
                                        Lang.getFor(online, "dominion.now_neutral", "name", dominion.getName(), "other", dominionFromList.getName())));
                            }
                            Bukkit.getConsoleSender().sendMessage(ChatUtils.chatMessage(
                                    Lang.getDefault("dominion.now_neutral", "name", dominion.getName(), "other", dominionFromList.getName())));
                            DiscordUtils.dominionMessage(dominion,
                                    "The Dominions " + dominion.getName() + " and " + dominionFromList.getName() + " are now neutral", Color.WHITE);
                            if (NetworkManager.isActive()) {
                                NetworkManager.getInstance().publishLangBroadcast("dominion.now_neutral", "name", dominion.getName(), "other",
                                        dominionFromList.getName());
                                NetworkManager.getInstance().publishDominionRelationUpdate(dominion.getId(), dominionFromList.getId(), "neutral");
                            }
                        } else {
                            // If sending a new request for neutrality
                            if (wasEnemied) {
                                List<UUID> neutralRequests = dominionFromList.getNeutralRequests();
                                neutralRequests.add(dominion.getLeader());
                                dominionFromList.setNeutralRequests(neutralRequests);

                                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                                    int domVol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getDominionSoundVolume();
                                    if (dominion.getMembers().contains(onlinePlayer.getUniqueId())) {
                                        if (domVol > 0) {
                                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_0, domVol / 100f, 0.9F);
                                        }
                                        onlinePlayer.sendMessage(ChatUtils.chatMessage(
                                                Lang.getFor(onlinePlayer, "dominion.neutral_request_sent_notify", "name", dominionFromList.getName())));
                                    } else if (dominionFromList.getMembers().contains(onlinePlayer.getUniqueId())) {
                                        if (domVol > 0) {
                                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_0, domVol / 100f, 0.9F);
                                        }
                                        onlinePlayer.sendMessage(ChatUtils.chatMessage(
                                                Lang.getFor(onlinePlayer, "dominion.neutral_request_received_notify", "name", dominion.getName())));
                                    }
                                }
                                if (NetworkManager.isActive()) {
                                    NetworkManager.getInstance().publishDominionDiploRequest(dominionFromList.getId(), dominion.getLeader(), "neutral");
                                }
                            } else if (wasAllied || wasTruced) {
                                resetDominionRelations(dominion, dominionFromList);

                                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                                    int domVol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getDominionSoundVolume();
                                    if (dominion.getMembers().contains(onlinePlayer.getUniqueId())) {
                                        if (domVol > 0) {
                                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_0, domVol / 100f, 0.9F);
                                        }
                                        onlinePlayer.sendMessage(ChatUtils.chatMessage(
                                                Lang.getFor(onlinePlayer, "dominion.now_neutral_with", "name", dominionFromList.getName())));
                                    } else if (dominionFromList.getMembers().contains(onlinePlayer.getUniqueId())) {
                                        if (domVol > 0) {
                                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_0, domVol / 100f, 0.9F);
                                        }
                                        onlinePlayer.sendMessage(
                                                ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.now_neutral_with", "name", dominion.getName())));
                                    }
                                }
                                if (NetworkManager.isActive()) {
                                    NetworkManager.getInstance().publishDominionRelationUpdate(dominion.getId(), dominionFromList.getId(), "neutral_members");
                                }
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.already_neutral", "name", dominionFromList.getName())));
                                return;
                            }

                            DominionUtils.updateDominion(dominion);
                            DominionUtils.updateDominion(dominionFromList);
                        }
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return;
                    }
                    break;
                }
            }

            if (!wasDominionFound) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_found", "name", dominionNameBuilder.toString())));
            }
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
        }
    }

    /**
     * Returns true if the two Dominions are involved in a conquest relationship.
     */
    private static boolean isInConquestRelation(Dominion a, Dominion b) {
        if (a.getConquered().contains(b.getLeader())) {
            return true;
        }
        if (b.getConquered().contains(a.getLeader())) {
            return true;
        }
        if (Objects.nonNull(a.getConqueredRequest()) && a.getConqueredRequest().equals(b.getLeader())) {
            return true;
        }
        if (Objects.nonNull(b.getConqueredRequest()) && b.getConqueredRequest().equals(a.getLeader())) {
            return true;
        }
        return DominionSiegeUtils.isSiegeBetween(a, b);
    }

    /**
     * Resets the relations between the two Dominions.
     *
     * @param dominion1 The first Dominion.
     * @param dominion2 The second Dominion.
     */
    private static void resetDominionRelations(Dominion dominion1, Dominion dominion2) {
        dominion1.getAllianceRequests().remove(dominion2.getLeader());
        dominion1.getTruceRequests().remove(dominion2.getLeader());
        dominion1.getNeutralRequests().remove(dominion2.getLeader());
        dominion1.getAllied().remove(dominion2.getLeader());
        dominion1.getTruced().remove(dominion2.getLeader());
        dominion1.getEnemied().remove(dominion2.getLeader());

        dominion2.getAllianceRequests().remove(dominion1.getLeader());
        dominion2.getTruceRequests().remove(dominion1.getLeader());
        dominion2.getNeutralRequests().remove(dominion1.getLeader());
        dominion2.getAllied().remove(dominion1.getLeader());
        dominion2.getTruced().remove(dominion1.getLeader());
        dominion2.getEnemied().remove(dominion1.getLeader());

        DominionUtils.updateDominion(dominion1);
        DominionUtils.updateDominion(dominion2);
    }

    /**
     * Handles updating the leader of the Dominion.
     *
     * @param args The arguments of the command.
     * @param dominion The dominion of the player executing the command.
     * @param player The player executing the command.
     */
    private static void setLeader(String[] args, Dominion dominion, Player player) {
        if (args.length >= 2) {
            if (Objects.nonNull(dominion)) {
                if (dominion.getLeader().equals(player.getUniqueId())) {
                    UUID uuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[1]);
                    if (Objects.nonNull(uuid)) {
                        Dominion offlinePlayerDominion = DominionUtils.getPlayerDominion(uuid);
                        if (Objects.nonNull(offlinePlayerDominion) && dominion.isSameDominion(offlinePlayerDominion)) {
                            if (!uuid.equals(dominion.getLeader())) {
                                String key = "setleader:" + uuid;
                                if (key.equals(pendingConfirmations.get(player.getUniqueId()))) {
                                    pendingConfirmations.remove(player.getUniqueId());
                                    AranarthPlayer newLeader = AranarthUtils.getPlayer(uuid);
                                    Lang.broadcast("dominion.new_leader_broadcast", "player", newLeader.getNickname(), "name", dominion.getName());
                                    DominionUtils.updateDominionLeader(dominion, uuid, false);
                                    DiscordUtils.dominionMessage(dominion, newLeader.getNickname() + " is the new leader of " + dominion.getName(), Color.CYAN);
                                } else {
                                    pendingConfirmations.put(player.getUniqueId(), key);
                                    AranarthPlayer newLeader = AranarthUtils.getPlayer(uuid);
                                    player.sendMessage(
                                            ChatUtils.chatMessage(Lang.getFor(player, "dominion.setleader_confirm", "player", newLeader.getNickname())));
                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.setleader_confirm_hint", "name", args[1])));
                                }
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.setleader_self")));
                            }
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.setleader_not_member")));
                        }
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", args[1])));
                    }
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                }
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            }
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion setleader <username>")));
        }
    }

    /**
     * Handles all /dominion outpost subcommands.
     */
    private static void handleOutpost(String[] args, Dominion dominion, Player player) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }
        if (args.length < 2) {
            GuiOutposts.open(player);
            return;
        }

        String sub = args[1].toLowerCase();
        switch (sub) {
            case "create" -> outpostCreate(args, dominion, player);
            case "rename" -> outpostRename(args, dominion, player);
            case "sethome" -> outpostSethome(dominion, player);
            case "home" -> outpostHome(args, dominion, player);
            case "buychunks" -> outpostBuyChunks(args, dominion, player);
            case "disband" -> outpostDisband(args, dominion, player);
            default -> player.sendMessage(ChatUtils.chatMessage(
                    Lang.getFor(player, "general.invalid_syntax", "usage", "dominion outpost <create|disband|rename|sethome|home|buychunks>")));
        }
    }

    /**
     * Opens the Defenders GUI.
     */
    private static void handleDefender(Dominion dominion, Player player) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }
        GuiDefenders.open(player);
    }

    private static void outpostCreate(String[] args, Dominion dominion, Player player) {
        if (!dominion.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_only_leader_create")));
            return;
        }
        String dominionServer = getServerForWorld(dominion.getDominionHomeWorldName());
        String playerServer = getServerForWorld(AranarthUtils.toStoredDominionWorldName(player.getWorld().getName()));
        if (Objects.isNull(dominionServer) || !dominionServer.equals(playerServer)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_same_server")));
            return;
        }
        if (AranarthUtils.isSpawnLocation(player.getLocation())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_cannot_create_here")));
            return;
        }
        if (isInEndSpawnProtectedZone(player.getLocation())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_cannot_create_end")));
            return;
        }
        String lockMessage = DominionUtils.getClaimLockMessage(player, dominion, true);
        if (Objects.nonNull(lockMessage)) {
            player.sendMessage(ChatUtils.chatMessage(lockMessage));
            return;
        }
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion outpost create <name>")));
            return;
        }

        // Build outpost name from remaining args
        String[] nameArgs = Arrays.copyOfRange(args, 2, args.length);
        String outpostName = verifyOutpostName(String.join(" ", nameArgs), player);
        if (Objects.isNull(outpostName)) {
            return;
        }

        int nextIndex = OutpostUtils.getNextOutpostIndex(dominion);
        if (nextIndex == -1) {
            player.sendMessage(
                    ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_limit_reached", "level", String.valueOf(dominion.getDominionLevel()))));
            return;
        }

        double cost = OutpostUtils.OUTPOST_COSTS[nextIndex - 1];
        if (dominion.getBalance() < cost) {
            NumberFormat formatter = NumberFormat.getCurrencyInstance();
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_cannot_afford", "cost", formatter.format(cost))));
            return;
        }

        Chunk chunk = player.getLocation().getChunk();
        if (Objects.nonNull(DominionUtils.getDominionOfChunk(chunk))) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_chunk_claimed_dominion")));
            return;
        }
        if (Objects.nonNull(OutpostUtils.getOutpostOfChunk(chunk))) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_chunk_claimed_outpost")));
            return;
        }

        Location loc = AranarthUtils.getSafeTeleportLocation(player.getLocation());
        if (Objects.isNull(loc)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.home_unsafe")));
            return;
        }

        dominion.setBalance(dominion.getBalance() - cost);
        PersistenceUtils.saveSingleDominionToDatabase(dominion);
        DominionUtils.updateDominion(dominion);

        List<Chunk> outpostChunks = new ArrayList<>();
        outpostChunks.add(chunk);

        Outpost outpost = new Outpost(null, outpostName, dominion.getId(), nextIndex,
                AranarthUtils.toStoredDominionWorldName(loc.getWorld().getName()), loc.getX(), loc.getY(), loc.getZ(),
                loc.getYaw(), loc.getPitch(), outpostChunks, 0, System.currentTimeMillis());
        OutpostUtils.registerOutpost(outpost);
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), PersistenceUtils::saveOutposts);
        DominionSiegeUtils.tryStartSiege(dominion, chunk.getWorld());

        Lang.broadcast("dominion.outpost_founded", "name", dominion.getName(), "outpost", outpostName);
        DiscordUtils.dominionMessage(dominion, dominion.getName() + " has founded the outpost, " + outpostName, new Color(245, 197, 66));
        NetworkManager nm = NetworkManager.getInstance();
        if (Objects.nonNull(nm)) {
            nm.publishOutpostCreate(outpost);
            nm.publishDominionBalanceAdjust(dominion.getId(), -cost);
        }
        player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 1.2F, 1.5F);
    }

    private static void outpostRename(String[] args, Dominion dominion, Player player) {
        if (!dominion.getLeader().equals(player.getUniqueId())
                && !DominionUtils.hasPermission(player, dominion, DominionPermission.MANAGE_OUTPOSTS)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_no_permission_manage")));
            return;
        }
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion outpost rename <name>")));
            return;
        }

        Outpost outpost = OutpostUtils.getOutpostPlayerIsIn(player);
        if (Objects.isNull(outpost) || !outpost.getDominionId().equals(dominion.getId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_not_standing_rename")));
            return;
        }

        String[] nameArgs = Arrays.copyOfRange(args, 2, args.length);
        String newName = verifyOutpostName(String.join(" ", nameArgs), player);
        if (Objects.isNull(newName)) {
            return;
        }
        String oldName = outpost.getName();
        outpost.setName(newName);
        OutpostUtils.updateOutpost(outpost);
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), PersistenceUtils::saveOutposts);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_renamed", "name", newName)));
        Lang.broadcast("dominion.outpost_renamed_broadcast", "dominionName", dominion.getName(), "old", oldName, "name", newName);
        DiscordUtils.dominionMessage(dominion, dominion.getName() + "'s outpost, " + oldName + ", has been renamed to " + newName, new Color(135, 245, 220));
        NetworkManager nm = NetworkManager.getInstance();
        if (Objects.nonNull(nm)) {
            nm.publishOutpostUpdate(outpost);
        }
    }

    private static void outpostSethome(Dominion dominion, Player player) {
        if (!dominion.getLeader().equals(player.getUniqueId())
                && !DominionUtils.hasPermission(player, dominion, DominionPermission.MANAGE_OUTPOSTS)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_no_permission_manage")));
            return;
        }

        Outpost outpost = OutpostUtils.getOutpostPlayerIsIn(player);
        if (Objects.isNull(outpost) || !outpost.getDominionId().equals(dominion.getId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_not_standing_sethome")));
            return;
        }

        Location loc = AranarthUtils.getSafeTeleportLocation(player.getLocation());
        if (Objects.isNull(loc)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.home_unsafe")));
            return;
        }
        outpost.setHome(loc);
        OutpostUtils.updateOutpost(outpost);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_home_updated", "name", outpost.getName())));
        player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 0.5F);
    }

    private static void outpostHome(String[] args, Dominion dominion, Player player) {
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion outpost home <name>")));
            return;
        }

        AranarthPlayer aranarthPlayerCheck = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.nonNull(aranarthPlayerCheck) && !aranarthPlayerCheck.isInAdminMode()
                && !dominion.getLeader().equals(player.getUniqueId())
                && !DominionUtils.hasPermission(player, dominion, DominionPermission.OUTPOST_HOME)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_no_permission_home")));
            return;
        }

        String targetName = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        List<Outpost> outposts = OutpostUtils.getDominionOutposts(dominion.getId());
        Outpost outpost = outposts.stream()
                .filter(o -> ChatUtils.stripColorFormatting(o.getName()).equalsIgnoreCase(targetName))
                .findFirst().orElse(null);

        if (Objects.isNull(outpost)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_not_found", "name", targetName)));
            return;
        }

        // Cross-server: if the outpost lives on a different server, transfer there first.
        if (NetworkManager.isActive()) {
            String currentServer = AranarthCore.getInstance().getConfig().getString("network.this-server", "survival");
            // Use the dominion's world name rather than the outpost's homeWorldName
            String targetServer = getServerForWorld(dominion.getDominionHomeWorldName());
            if (Objects.nonNull(targetServer) && !targetServer.equals(currentServer)) {
                AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
                String cmd = "dominion outpost home " + targetName;
                AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                        ap.isInAdminMode(), Lang.getFor(player, "teleport.title_dominion"), Lang.getFor(player, "teleport.transferring_outpost"), success -> {
                            if (success) {
                                NetworkManager.getInstance().saveInventoryAndTransfer(player, targetServer,
                                        PendingTeleport.forCommand(cmd, Lang.getFor(player, "teleport.title_dominion"),
                                                Lang.getFor(player, "teleport.to_outpost")));
                            }
                        });
                return;
            }
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        AranarthUtils.teleportPlayer(player, player.getLocation(), outpost.getHome(), aranarthPlayer.isInAdminMode(), outpost.getName(),
                Lang.getFor(player, "outpost.teleported", "name", outpost.getName()), success -> {
                    if (success) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_teleported", "name", outpost.getName())));
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_could_not_teleport", "name", outpost.getName())));
                    }
                });
    }

    private static void outpostBuyChunks(String[] args, Dominion dominion, Player player) {
        if (!dominion.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_only_leader_buychunks")));
            return;
        }
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion outpost buychunks <amount>")));
            return;
        }

        Outpost outpost = OutpostUtils.getOutpostPlayerIsIn(player);
        if (Objects.isNull(outpost) || !outpost.getDominionId().equals(dominion.getId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_must_stand_for_buychunks")));
            return;
        }

        int amount;
        try {
            amount = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_number")));
            return;
        }
        if (amount <= 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.amount_must_be_positive")));
            return;
        }

        int currentBought = outpost.getBoughtChunks();
        double totalCost = OutpostUtils.calculateBuyOutpostChunksCost(currentBought, amount, dominion);

        Map.Entry<UUID, Integer> pending = pendingOutpostChunkPurchases.get(player.getUniqueId());
        if (Objects.nonNull(pending) && pending.getKey().equals(outpost.getId()) && pending.getValue() == amount) {
            pendingOutpostChunkPurchases.remove(player.getUniqueId());
            if (dominion.getBalance() < totalCost) {
                NumberFormat formatter = NumberFormat.getCurrencyInstance();
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.cannot_afford_need", "cost", formatter.format(totalCost))));
                return;
            }
            dominion.setBalance(dominion.getBalance() - totalCost);
            PersistenceUtils.saveSingleDominionToDatabase(dominion);
            outpost.setBoughtChunks(currentBought + amount);
            OutpostUtils.updateOutpost(outpost);
            DominionUtils.updateDominion(dominion);
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishDominionBalanceAdjust(dominion.getId(), -totalCost);
            }
            NumberFormat formatter = NumberFormat.getCurrencyInstance();
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_chunks_purchased",
                    "amount", Lang.getFor(player, amount > 1 ? "dominion.chunk_count_many" : "dominion.chunk_count_one", "count", amount),
                    "outpost", outpost.getName(), "cost", formatter.format(totalCost))));
        } else {
            pendingOutpostChunkPurchases.put(player.getUniqueId(), new AbstractMap.SimpleEntry<>(outpost.getId(), amount));
            String formattedCost = String.format("%,d", Math.round(totalCost));
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_chunks_confirm",
                    "amount", String.valueOf(amount), "chunks", amount + " chunk" + (amount > 1 ? "s" : ""),
                    "outpost", outpost.getName(), "cost", formattedCost)));
        }
    }

    private static void outpostDisband(String[] args, Dominion dominion, Player player) {
        if (!dominion.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_only_leader_disband")));
            return;
        }
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion outpost disband <name>")));
            return;
        }

        String targetName = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        List<Outpost> outposts = OutpostUtils.getDominionOutposts(dominion.getId());
        Outpost outpost = outposts.stream()
                .filter(o -> ChatUtils.stripColorFormatting(o.getName()).equalsIgnoreCase(targetName))
                .findFirst().orElse(null);

        if (Objects.isNull(outpost)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_not_found", "name", targetName)));
            return;
        }

        int disbandedIndex = outpost.getOutpostIndex();
        OutpostUtils.disbandOutpost(dominion, outpost);
        OutpostUtils.shiftOutpostIndicesDown(dominion.getId(), disbandedIndex);
        DominionLevelUtils.reevaluateDominion(dominion);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_disbanded", "name", targetName)));
    }

    /**
     * Verifies and returns a sanitized outpost name from a raw string.
     * Returns null and sends an error message if invalid.
     */
    private static String verifyOutpostName(String rawName, Player player) {
        if (Objects.isNull(rawName) || rawName.isBlank()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_name_required")));
            return null;
        }
        String cleaned = ChatUtils.removeSpecialCharacters(rawName).trim();
        // Color codes are a perk, so they are removed for everyone else
        if (!player.hasPermission("aranarth.chat.hex") && !player.hasPermission("aranarth.chat.color")) {
            cleaned = ChatUtils.stripColorFormatting(cleaned).trim();
        } else if (player.hasPermission("aranarth.chat.gradient")) {
            cleaned = ChatUtils.expandExtendedColorCodes(cleaned);
        }
        if (cleaned.isEmpty()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_name_invalid")));
            return null;
        }
        if (ChatUtils.stripColorFormatting(cleaned).length() > 30) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_name_too_long")));
            return null;
        }
        return cleaned;
    }

    /**
     * Calculates the total cost of buying extra chunks. Each chunk costs {@code $10,000} compounded by a multiplier that
     * eases from 1.02 down to 1.0 as the Dominion ages, so a Dominion of 6 or more Aranarth years pays a flat
     * {@code $10,000} per chunk.
     *
     * @param currentBought The number of chunks the Dominion has already bought.
     * @param amount The number of chunks being bought.
     * @param dominion The Dominion buying the chunks.
     * @return The total cost of the chunks.
     */
    private static double calculateBuyChunksCost(int currentBought, int amount, Dominion dominion) {
        // April 2, 2026 00:00:00 UTC - 17th of Solarvor, Year 109 (founding date for ancient/legacy dominions)
        long ancientFoundedMs = 1775088000000L;
        long foundedTimestamp = dominion.getFoundedTimestamp() == 0L ? ancientFoundedMs : dominion.getFoundedTimestamp();
        long ageMs = System.currentTimeMillis() - foundedTimestamp;
        long msPerAranarthYear = 30L * 24 * 60 * 60 * 1000;
        long threeYears = 3 * msPerAranarthYear;
        long sixYears = 6 * msPerAranarthYear;
        if (ageMs >= sixYears) {
            return 10000.0 * amount;
        }

        double multiplier;
        if (ageMs >= threeYears) {
            double progress = (double) (ageMs - threeYears) / threeYears;
            multiplier = 1.01 - progress * 0.01;
        } else {
            double progress = (double) ageMs / threeYears;
            multiplier = 1.02 - progress * (1.02 - 1.01);
        }
        double total = 0;
        for (int i = 0; i < amount; i++) {
            total += 10000 * Math.pow(multiplier, currentBought + i);
        }
        return total;
    }

    /**
     * Allows the Dominion leader to purchase extra chunks beyond the member-based limit.
     *
     * @param args The command arguments.
     * @param dominion The player's Dominion.
     * @param player The player executing the command.
     */
    private static void buyChunks(String[] args, Dominion dominion, Player player) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }
        if (!dominion.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.only_leader_buychunks")));
            return;
        }
        if (args.length < 2) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion buychunks <amount>")));
            return;
        }

        int amount;
        try {
            amount = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_number")));
            return;
        }
        if (amount <= 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.amount_must_be_positive")));
            return;
        }

        int currentMax = dominion.getMaxChunks();
        if (currentMax >= 25000) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.max_chunks_reached")));
            return;
        }
        int canBuy = 25000 - currentMax;
        if (amount > canBuy) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.chunk_cap_limit", "limit", String.valueOf(canBuy))));
            return;
        }

        int currentBought = dominion.getBoughtChunks();
        double totalCost = calculateBuyChunksCost(currentBought, amount, dominion);

        Integer pending = pendingChunkPurchases.get(player.getUniqueId());
        if (Objects.nonNull(pending) && pending == amount) {
            // Confirmed entry, complete the purchase of the extra chunks
            pendingChunkPurchases.remove(player.getUniqueId());
            if (dominion.getBalance() < totalCost) {
                NumberFormat formatter = NumberFormat.getCurrencyInstance();
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.cannot_afford_need", "cost", formatter.format(totalCost))));
                return;
            }
            dominion.setBalance(dominion.getBalance() - totalCost);
            dominion.setBoughtChunks(currentBought + amount);
            DominionUtils.updateDominion(dominion);
            int newLimit = dominion.getMaxChunks();
            NumberFormat formatter = NumberFormat.getCurrencyInstance();
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.chunks_purchased",
                    "amount", Lang.getFor(player, amount > 1 ? "dominion.chunk_count_many" : "dominion.chunk_count_one", "count", amount),
                    "cost", formatter.format(totalCost), "limit", String.valueOf(newLimit))));
        } else {
            // First entry, show confirmation prompt
            pendingChunkPurchases.put(player.getUniqueId(), amount);
            String formattedCost = String.format("%,d", Math.round(totalCost));
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.chunks_confirm",
                    "amount", String.valueOf(amount), "chunks",
                    Lang.getFor(player, amount > 1 ? "dominion.chunk_count_many" : "dominion.chunk_count_one", "count", amount), "cost", formattedCost)));
        }
    }

    /**
     * Provides the player's nickname preceded by their Saint, Architect, and Council badges.
     *
     * @param aranarthPlayer The AranarthPlayer whose name is being formatted.
     * @param viewer The player viewing the name, whose prefix styles are used.
     * @return The player's nickname with their badges.
     */
    private static String formatBadgedName(AranarthPlayer aranarthPlayer, Player viewer) {
        PrefixStyle[] styles = PrefixUtils.getPrefixStyles(viewer);
        return PrefixUtils.getSaintPrefix(aranarthPlayer.getSaintRank(), styles[1])
                + PrefixUtils.getArchitectPrefix(aranarthPlayer)
                + PrefixUtils.getCouncilPrefix(aranarthPlayer.getCouncilRank(), styles[0])
                + aranarthPlayer.getNickname();
    }

    /**
     * Displays the info for the input dominion.
     *
     * @param player The player who executed the command.
     * @param dominion The dominion to display the info for.
     */
    private static void displayInfoForDominion(Player player, Dominion dominion) {
        player.sendMessage(ChatUtils.translateToColor("&6&l---------------------------------"));
        String dominionName = "&e" + dominion.getName();

        AranarthPlayer leader = AranarthUtils.getPlayer(dominion.getLeader());
        String leaderDisplayedName = formatBadgedName(leader, player);

        dominionName = Lang.getFor(player, "dominion.info_header", "name", dominion.getName(), "leader", leaderDisplayedName);
        player.sendMessage(ChatUtils.translateToColor(dominionName));

        if (Objects.nonNull(DominionUtils.getConquerorOfDominion(dominion))) {
            Dominion conqueror = DominionUtils.getPlayerDominion(DominionUtils.getConquerorOfDominion(dominion));
            AranarthPlayer conquerorLeader = AranarthUtils.getPlayer(conqueror.getLeader());
            player.sendMessage(ChatUtils.translateToColor(
                    Lang.getFor(player, "dominion.info_conqueror", "name", conqueror.getName(), "leader", conquerorLeader.getNickname())));
        } else if (!dominion.getConquered().isEmpty()) {
            String conquered = "";

            for (int i = 0; i < dominion.getConquered().size(); i++) {
                Dominion conqueredDominion = DominionUtils.getPlayerDominion(dominion.getConquered().get(i));
                conquered += "&e" + conqueredDominion.getName();
                if (i < dominion.getConquered().size() - 1) {
                    conquered += "&7, ";
                }
            }
            player.sendMessage(ChatUtils.translateToColor(
                    Lang.getFor(player, dominion.getConquered().size() > 1 ? "dominion.info_ruling_many" : "dominion.info_ruling_one", "list", conquered)));
        }

        if (Objects.nonNull(dominion.getSiege())) {
            Dominion besieger = DominionUtils.getDominionById(dominion.getSiege().getConquerorId());
            if (Objects.nonNull(besieger)) {
                player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.info_besieged_by", "name", besieger.getName())));
            }
        }
        Dominion besiegedDominion = DominionSiegeUtils.getBesiegedBy(dominion);
        if (Objects.nonNull(besiegedDominion)) {
            Outpost besiegedOutpost = Objects.nonNull(besiegedDominion.getSiege().getOutpostId())
                    ? OutpostUtils.getOutpostById(besiegedDominion.getSiege().getOutpostId()) : null;
            player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.info_besieging", "name",
                    DominionSiegeUtils.getLandName(besiegedDominion, besiegedOutpost))));
        }

        String foundedDate = DominionLevelUtils.formatFoundedDate(player, dominion.getFoundedTimestamp());
        if (Objects.nonNull(foundedDate)) {
            player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.info_founded", "date", foundedDate)));
        } else {
            // Legacy dominions were founded before founding dates were recorded
            player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.info_founded_ancient")));
        }

        List<Outpost> dominionOutposts = OutpostUtils.getDominionOutposts(dominion.getId());
        StringBuilder outpostsBuilder = new StringBuilder(Lang.getFor(player, "dominion.info_outposts"));
        if (dominionOutposts.isEmpty()) {
            outpostsBuilder.append(Lang.getFor(player, "general.none_italic"));
        } else {
            for (int i = 0; i < dominionOutposts.size(); i++) {
                Outpost op = dominionOutposts.get(i);
                int maxChunks = OutpostUtils.getOutpostMaxChunks(op);
                outpostsBuilder.append("&e").append(op.getName())
                        .append(Lang.getFor(player, "dominion.info_outpost_chunks", "count", op.getChunkCount(), "max", maxChunks));
                if (i < dominionOutposts.size() - 1) {
                    outpostsBuilder.append("&7, ");
                }
            }
        }
        player.sendMessage(ChatUtils.translateToColor(outpostsBuilder.toString()));

        StringBuilder membersBuilder = new StringBuilder();
        membersBuilder.append(Lang.getFor(player, "dominion.info_members"));
        // If the only member is the ruler
        if (dominion.getMembers().size() == 1) {
            membersBuilder.append(Lang.getFor(player, "general.none_italic"));
        } else {
            for (int i = 0; i < dominion.getMembers().size(); i++) {
                if (dominion.getMembers().get(i).equals(dominion.getLeader())) {
                    continue;
                }

                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(dominion.getMembers().get(i));
                // Fixes issue where old players don't have entries and haven't joined since
                if (Objects.isNull(aranarthPlayer)) {
                    continue;
                }
                membersBuilder.append(formatBadgedName(aranarthPlayer, player));
                if (i < dominion.getMembers().size() - 1) {
                    membersBuilder.append("&e, ");
                }
            }
        }
        player.sendMessage(ChatUtils.translateToColor(membersBuilder.toString()));

        StringBuilder alliesBuilder = new StringBuilder();
        alliesBuilder.append(Lang.getFor(player, "dominion.info_allies"));
        if (dominion.getAllied().isEmpty()) {
            alliesBuilder.append(Lang.getFor(player, "general.none_italic"));
        } else {
            for (int i = 0; i < dominion.getAllied().size(); i++) {
                UUID uuid = dominion.getAllied().get(i);
                Dominion alliedDominion = DominionUtils.getPlayerDominion(uuid);
                if (dominion.isAllied(alliedDominion)) {
                    alliesBuilder.append("&5").append(alliedDominion.getName());
                    if (i < dominion.getAllied().size() - 1) {
                        alliesBuilder.append("&5, ");
                    }
                }
            }
        }
        player.sendMessage(ChatUtils.translateToColor(alliesBuilder.toString()));

        StringBuilder trucedBuilder = new StringBuilder();
        trucedBuilder.append(Lang.getFor(player, "dominion.info_truced"));
        if (dominion.getTruced().isEmpty()) {
            trucedBuilder.append(Lang.getFor(player, "general.none_italic"));
        } else {
            for (int i = 0; i < dominion.getTruced().size(); i++) {
                UUID uuid = dominion.getTruced().get(i);
                Dominion trucedDominion = DominionUtils.getPlayerDominion(uuid);
                if (dominion.isTruced(trucedDominion)) {
                    trucedBuilder.append("&d").append(trucedDominion.getName());
                    if (i < dominion.getTruced().size() - 1) {
                        trucedBuilder.append("&d, ");
                    }
                }
            }
        }
        player.sendMessage(ChatUtils.translateToColor(trucedBuilder.toString()));

        StringBuilder enemyBuilder = new StringBuilder();
        enemyBuilder.append(Lang.getFor(player, "dominion.info_enemies"));
        // Must search all Dominions as it is based on others as well
        List<UUID> leadersEnemiedToThisDominion = new ArrayList<>();
        for (Dominion otherDominion : DominionUtils.getDominions()) {
            if (otherDominion.getEnemied().contains(dominion.getLeader())) {
                leadersEnemiedToThisDominion.add(otherDominion.getLeader());
            }
        }
        for (UUID enemied : dominion.getEnemied()) {
            if (!leadersEnemiedToThisDominion.contains(enemied)) {
                leadersEnemiedToThisDominion.add(enemied);
            }
        }

        if (leadersEnemiedToThisDominion.isEmpty()) {
            enemyBuilder.append(Lang.getFor(player, "general.none_italic"));
        } else {
            for (int i = 0; i < leadersEnemiedToThisDominion.size(); i++) {
                Dominion enemiedDominion = DominionUtils.getPlayerDominion(leadersEnemiedToThisDominion.get(i));
                enemyBuilder.append("&c").append(enemiedDominion.getName());
                if (i < dominion.getEnemied().size() - 1) {
                    enemyBuilder.append("&c, ");
                }
            }
        }
        player.sendMessage(ChatUtils.translateToColor(enemyBuilder.toString()));

        NumberFormat formatter = NumberFormat.getCurrencyInstance();
        String valueWithTwoDecimals = formatter.format(dominion.getBalance());
        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.info_balance", "balance", valueWithTwoDecimals)));
        int outpostChunkTotal = OutpostUtils.getTotalOutpostChunkCount(dominion.getId());
        String outpostChunkSuffix = outpostChunkTotal > 0 ? Lang.getFor(player, "dominion.info_size_outposts", "count", outpostChunkTotal) : "";
        player.sendMessage(ChatUtils.translateToColor(
                Lang.getFor(player, "dominion.info_size", "count", dominion.getChunkCount(), "max", dominion.getMaxChunks(), "outposts", outpostChunkSuffix)));
        player.sendMessage(ChatUtils.translateToColor("&6&l---------------------------------"));
    }

    /**
     * Deposit money from the player's balance to the Dominion.
     *
     * @param args The command arguments.
     * @param dominion The Dominion of the player executing the command.
     * @param player The player executing the command.
     */
    private static void depositToDominion(String[] args, Dominion dominion, Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (args.length >= 2) {
            double amount = 0;
            try {
                DecimalFormat df = new DecimalFormat("0.00");
                amount = Double.parseDouble(args[1]);
                String valueWithTwoDecimals = df.format(amount);
                double trimmedAmount = Double.parseDouble(valueWithTwoDecimals);
                NumberFormat formatter = NumberFormat.getCurrencyInstance();

                if (trimmedAmount == 0) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.deposit_zero")));
                    return;
                }

                if (aranarthPlayer.getBalance() >= trimmedAmount) {
                    dominion.setBalance(dominion.getBalance() + trimmedAmount);
                    DominionUtils.updateDominion(dominion);
                    PersistenceUtils.saveSingleDominionToDatabase(dominion);
                    aranarthPlayer.setBalance(aranarthPlayer.getBalance() - trimmedAmount);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    if (NetworkManager.isActive()) {
                        NetworkManager.getInstance().publishBalanceAdjust(player.getUniqueId(), -trimmedAmount);
                        NetworkManager.getInstance().publishDominionBalanceAdjust(dominion.getId(), trimmedAmount);
                    }
                    DominionLevelUtils.reevaluateDominion(dominion);

                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.deposited", "amount", formatter.format(trimmedAmount))));
                    for (UUID uuid : dominion.getMembers()) {
                        if (!uuid.equals(player.getUniqueId())) {
                            if (Bukkit.getOfflinePlayer(uuid).isOnline()) {
                                Player member = Bukkit.getPlayer(uuid);
                                member.sendMessage(ChatUtils.chatMessage(
                                        Lang.getFor(member, "dominion.deposited_notify", "player", aranarthPlayer.getNickname(), "amount",
                                                formatter.format(trimmedAmount))));
                            }
                        }
                    }
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.deposit_insufficient", "amount", formatter.format(trimmedAmount))));
                }
            } catch (NumberFormatException e) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_number")));
            }
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion deposit <amount>")));
        }
    }

    /**
     * Withdraw money from the dominion's balance.
     *
     * @param args The command arguments.
     * @param dominion The Dominion of the player executing the command.
     * @param player The player executing the command.
     */
    private static void withdrawFromDominion(String[] args, Dominion dominion, Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (args.length >= 2) {
            double amount = 0;
            if (DominionUtils.hasPermission(player, dominion, DominionPermission.WITHDRAW)) {
                try {
                    DecimalFormat df = new DecimalFormat("0.00");
                    amount = Double.parseDouble(args[1]);
                    String valueWithTwoDecimals = df.format(amount);
                    double trimmedAmount = Double.parseDouble(valueWithTwoDecimals);
                    NumberFormat formatter = NumberFormat.getCurrencyInstance();

                    if (trimmedAmount == 0) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.withdraw_zero")));
                        return;
                    }

                    if (dominion.getBalance() >= trimmedAmount) {
                        dominion.setBalance(dominion.getBalance() - trimmedAmount);
                        DominionUtils.updateDominion(dominion);
                        PersistenceUtils.saveSingleDominionToDatabase(dominion);
                        aranarthPlayer.setBalance(aranarthPlayer.getBalance() + trimmedAmount);
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                        if (NetworkManager.isActive()) {
                            NetworkManager.getInstance().publishBalanceAdjust(player.getUniqueId(), trimmedAmount);
                            NetworkManager.getInstance().publishDominionBalanceAdjust(dominion.getId(), -trimmedAmount);
                        }

                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.withdrawn", "amount", formatter.format(trimmedAmount))));
                        for (UUID uuid : dominion.getMembers()) {
                            if (!uuid.equals(player.getUniqueId())) {
                                if (Bukkit.getOfflinePlayer(uuid).isOnline()) {
                                    Player member = Bukkit.getPlayer(uuid);
                                    member.sendMessage(ChatUtils.chatMessage(
                                            Lang.getFor(member, "dominion.withdrawn_notify", "player", aranarthPlayer.getNickname(), "amount",
                                                    formatter.format(trimmedAmount))));
                                }
                            }
                        }
                    } else {
                        player.sendMessage(
                                ChatUtils.chatMessage(Lang.getFor(player, "dominion.withdraw_insufficient", "amount", formatter.format(trimmedAmount))));
                    }
                } catch (NumberFormatException e) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_number")));
                }
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.only_leader_withdraw")));
            }
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion withdraw <amount>")));
        }
    }

    /**
     * Verifies that the input Dominion name is valid.
     *
     * @param args The arguments of the command.
     * @param player The player executing the command.
     * @return The Dominion's name.
     */
    private static String verifyDominionName(String[] args, Player player) {
        return verifyDominionName(args, player, null);
    }

    private static String verifyDominionName(String[] args, Player player, Dominion dominionToSkip) {
        if (args.length <= 1) {
            return null;
        }
        boolean isGradient = args[1].equalsIgnoreCase("gradient") || args[1].equalsIgnoreCase("gradientbold");
        boolean isBold = args[1].equalsIgnoreCase("gradientbold");
        int nameStart = isGradient ? 2 : 1;

        if (isGradient && args.length <= 2) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.gradient_name_required")));
            return null;
        }

        StringBuilder parts = new StringBuilder();
        for (int i = nameStart; i < args.length; i++) {
            if (i == args.length - 1) {
                parts.append(args[i]);
            } else {
                parts.append(args[i]).append(" ");
            }
        }
        String dominionName = parts.toString();
        if (ChatUtils.stripColorFormatting(dominionName).length() > 30) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.name_too_long")));
            return null;
        }

        if (isGradient) {
            String requiredPerm = isBold ? "aranarth.chat.gradientbold" : "aranarth.chat.gradient";
            if (!player.hasPermission(requiredPerm)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_gradient_perm")));
                return null;
            }
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            if (Objects.isNull(aranarthPlayer) || aranarthPlayer.getGradientChatColors().isEmpty()) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_gradient_colors")));
                return null;
            }
            String gradientName = ChatUtils.translateToGradient(aranarthPlayer.getGradientChatColors(), dominionName, isBold);
            if (Objects.isNull(gradientName)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.gradient_no_color_codes")));
                return null;
            }
            dominionName = gradientName;
        } else if (player.hasPermission("aranarth.chat.hex")) {
            dominionName = ChatUtils.translateHexPlayerColor(player, dominionName, "aranarth.chat.gradient");
        } else if (player.hasPermission("aranarth.chat.color")) {
            dominionName = ChatUtils.playerColorChat(dominionName);
            if (Objects.isNull(dominionName)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.invalid_formatting")));
                return null;
            }
        } else {
            // Color codes are a perk, so they are removed for everyone else
            dominionName = ChatUtils.stripColorFormatting(dominionName);
        }

        dominionName = ChatUtils.removeSpecialCharacters(dominionName);

        for (Dominion dominionInList : DominionUtils.getDominions()) {
            if (Objects.nonNull(dominionToSkip) && dominionInList.getId().equals(dominionToSkip.getId())) {
                continue;
            }
            if (ChatUtils.stripColorFormatting(dominionInList.getName()).equalsIgnoreCase(ChatUtils.stripColorFormatting(dominionName))) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.name_already_used")));
                return null;
            }
        }
        return dominionName;
    }

    /**
     * Displays a map of the chunks nearby the player, highlighting Dominion Chunks.
     *
     * @param player The player executing the command.
     */
    private static void showDominionMap(Player player) {
        Dominion playerDominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        Chunk playerChunk = player.getLocation().getChunk();

        // Creates base empty map
        String[][] map = new String[15][15];
        for (int i = 0; i < 15; i++) {
            for (int j = 0; j < 15; j++) {
                map[i][j] = "&7[] ";
            }
        }

        // To track what Dominions are in which chunks
        Chunk[][] chunks = new Chunk[15][15];
        int topX = playerChunk.getX() - 7;
        int topZ = playerChunk.getZ() - 7;
        List<Dominion> dominionsNearby = new ArrayList<>();
        Map<Outpost, Dominion> outpostsNearby = new LinkedHashMap<>();
        boolean hasSpawnChunks = false;

        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.map_header")));
        // Iterate row by row, instead of by column
        for (int z = 0; z < 15; z++) {
            String[] line = map[z];
            StringBuilder lineBuilder = new StringBuilder();
            for (int x = 0; x < 15; x++) {
                // Verifies if the chunk is owned by a Dominion and colors it based on the relation with the Dominion
                Chunk chunk = player.getWorld().getChunkAt(topX + x, topZ + z);
                Dominion chunkDominion = DominionUtils.getDominionOfChunk(chunk);
                if (Objects.nonNull(chunkDominion)) {
                    if (!dominionsNearby.contains(chunkDominion)) {
                        dominionsNearby.add(chunkDominion);
                    }

                    if (Objects.nonNull(playerDominion)) {
                        if (playerDominion.isAllied(chunkDominion)) {
                            line[x] = "&5[] ";
                        } else if (playerDominion.isTruced(chunkDominion)) {
                            line[x] = "&d[] ";
                        } else if (playerDominion.isEnemied(chunkDominion)) {
                            line[x] = "&c[] ";
                        } else if (playerDominion.isSameDominion(chunkDominion)) {
                            line[x] = "&a[] ";
                        } else {
                            line[x] = "&f[] ";
                        }
                    } else {
                        line[x] = "&f[] ";
                    }
                } else {
                    Outpost chunkOutpost = OutpostUtils.getOutpostOfChunk(chunk);
                    if (Objects.nonNull(chunkOutpost)) {
                        Dominion outpostOwner = DominionUtils.getDominionById(chunkOutpost.getDominionId());
                        if (Objects.nonNull(outpostOwner)) {
                            outpostsNearby.putIfAbsent(chunkOutpost, outpostOwner);
                            if (Objects.nonNull(playerDominion) && playerDominion.isSameDominion(outpostOwner)) {
                                line[x] = "&b[] ";
                            } else if (Objects.nonNull(playerDominion)) {
                                if (playerDominion.isAllied(outpostOwner)) {
                                    line[x] = "&5[] ";
                                } else if (playerDominion.isTruced(outpostOwner)) {
                                    line[x] = "&d[] ";
                                } else if (playerDominion.isEnemied(outpostOwner)) {
                                    line[x] = "&c[] ";
                                } else {
                                    line[x] = "&f[] ";
                                }
                            } else {
                                line[x] = "&f[] ";
                            }
                        }
                    } else {
                        int chunkBaseX = chunk.getX() * 16;
                        int chunkBaseZ = chunk.getZ() * 16;
                        if (AranarthUtils.isSpawnLocation(new Location(player.getWorld(), chunkBaseX, player.getY(), chunkBaseZ))) {
                            hasSpawnChunks = true;
                            line[x] = "&6[] ";
                        }
                    }
                }

                // Highlights the chunk the player is currently in
                if (x == 7 && z == 7) {
                    map[7][7] = "&e[] ";
                }

                lineBuilder.append(line[x]);

                if (x == 14) {
                    lineBuilder.append("\n");
                }
            }
            player.sendMessage(ChatUtils.translateToColor(lineBuilder.toString()));
        }
        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.map_you")));
        if (hasSpawnChunks) {
            player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.map_spawn")));
        }

        if (Objects.nonNull(playerDominion) && dominionsNearby.contains(playerDominion)) {
            player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.map_yours")));
            dominionsNearby.remove(playerDominion);
        }

        for (Dominion nearbyDominion : dominionsNearby) {
            if (Objects.nonNull(playerDominion)) {
                if (playerDominion.isAllied(nearbyDominion)) {
                    player.sendMessage(ChatUtils.translateToColor("&5[] &7- &e" + nearbyDominion.getName()));
                } else if (playerDominion.isTruced(nearbyDominion)) {
                    player.sendMessage(ChatUtils.translateToColor("&d[] &7- &e" + nearbyDominion.getName()));
                } else if (playerDominion.isEnemied(nearbyDominion)) {
                    player.sendMessage(ChatUtils.translateToColor("&c[] &7- &e" + nearbyDominion.getName()));
                } else {
                    player.sendMessage(ChatUtils.translateToColor("&f[] &7- &e" + nearbyDominion.getName()));
                }
            } else {
                player.sendMessage(ChatUtils.translateToColor("&f[] &7- &e" + nearbyDominion.getName()));
            }
        }

        for (Map.Entry<Outpost, Dominion> entry : outpostsNearby.entrySet()) {
            Outpost outpost = entry.getKey();
            Dominion outpostOwner = entry.getValue();
            String desc = Lang.getFor(player, "dominion.map_outpost", "outpost", outpost.getName(), "name", outpostOwner.getName());
            String color;
            if (Objects.nonNull(playerDominion) && playerDominion.isSameDominion(outpostOwner)) {
                color = "&b";
            } else if (Objects.nonNull(playerDominion) && playerDominion.isAllied(outpostOwner)) {
                color = "&5";
            } else if (Objects.nonNull(playerDominion) && playerDominion.isTruced(outpostOwner)) {
                color = "&d";
            } else if (Objects.nonNull(playerDominion) && playerDominion.isEnemied(outpostOwner)) {
                color = "&c";
            } else {
                color = "&f";
            }
            player.sendMessage(ChatUtils.translateToColor(color + "[] &7- " + desc));
        }
    }

    /**
     * Sets the map color used to display this dominion on /dominion map.
     * Only the dominion leader may change this.
     * Accepts named colors (e.g. "red", "blue") or, with gradient access, hex codes (e.g. "#FF5500").
     * Use "reset" or "none" to restore the default white color.
     *
     * @param args The command arguments (args[1] is the color).
     * @param dominion The player's dominion.
     * @param player The player.
     */
    private static void setMapColor(String[] args, Dominion dominion, Player player) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }
        if (!dominion.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.mapcolor_only_leader")));
            return;
        }
        // Hex map colors are restricted to Saints with gradient access
        boolean canUseHex = player.hasPermission("aranarth.chat.gradient");
        if (args.length < 2) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, canUseHex ? "dominion.mapcolor_usage" : "dominion.mapcolor_usage_no_hex")));
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.mapcolor_colors")));
            return;
        }
        String input = args[1].toLowerCase();
        String colorCode = parseMapColor(input);
        if (Objects.isNull(colorCode)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, canUseHex ? "dominion.mapcolor_invalid" : "dominion.mapcolor_invalid_no_hex")));
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.mapcolor_colors")));
            return;
        }
        if (colorCode.startsWith("&#") && !canUseHex) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.mapcolor_no_hex_perm")));
            return;
        }
        dominion.setMapColor(colorCode);
        DominionUtils.updateDominion(dominion);
        AranarthCore.refreshSquaremap();
        if (colorCode.isEmpty()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.mapcolor_reset")));
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.mapcolor_set", "color", colorCode + input)));
        }
    }

    /**
     * Parses a color input string into a Minecraft color code (e.g. "&a") or hex code (e.g. "&#FF5500").
     * Returns an empty string for "reset"/"none", or null if the input is invalid.
     *
     * @param input The color name or hex code (lowercase, no leading &).
     * @return The color code string, empty string to reset, or null if invalid.
     */
    public static String parseMapColor(String input) {
        return switch (input) {
            case "reset", "none", "default" -> "";
            case "white" -> "&f";
            case "black" -> "&0";
            case "dark_blue", "navy" -> "&1";
            case "dark_green" -> "&2";
            case "dark_aqua", "teal", "dark_cyan" -> "&3";
            case "dark_red", "maroon" -> "&4";
            case "dark_purple", "purple" -> "&5";
            case "gold", "orange" -> "&6";
            case "gray", "grey" -> "&7";
            case "dark_gray", "dark_grey" -> "&8";
            case "blue" -> "&9";
            case "green" -> "&a";
            case "aqua", "cyan" -> "&b";
            case "red" -> "&c";
            case "light_purple", "magenta", "pink" -> "&d";
            case "yellow" -> "&e";
            default -> {
                if (input.startsWith("#") && input.length() == 7 && input.substring(1).matches("[0-9a-fA-F]{6}")) {
                    yield "&#" + input.substring(1).toUpperCase();
                }
                yield null;
            }
        };
    }

    /**
     * Toggles whether the player will automatically be claiming chunks as they enter them.
     * Usage: /d autoclaim [region &lt;name&gt;]
     *
     * @param args The command arguments.
     * @param dominion The player's dominion.
     * @param player The player.
     */
    private static void claimToggle(String[] args, Dominion dominion, Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

        if (args.length >= 2) {
            if (!args[1].equalsIgnoreCase("region") || args.length < 3) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "d autoclaim [region <name>]")));
                return;
            }
            if (Objects.isNull(dominion)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
                return;
            }
            if (!DominionUtils.hasPermission(player, dominion, DominionPermission.MANAGE_REGIONS)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_permission_regions")));
                return;
            }
            String inputName = String.join(" ", Arrays.copyOfRange(args, 2, args.length)).trim().replaceAll("\\s+", " ");
            String regionName = DominionUtils.findRegionName(dominion, inputName);
            if (Objects.isNull(regionName)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_not_found", "region", inputName)));
                return;
            }
            // Running it again for the same region turns it off
            if (regionName.equals(aranarthPlayer.getAutoClaimRegion())) {
                aranarthPlayer.setAutoClaimRegion(null);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.autoclaim_disabled")));
            } else {
                aranarthPlayer.setAutoClaimEnabled(false);
                aranarthPlayer.setAutoClaimRegion(regionName);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.autoclaim_region_enabled", "region", regionName)));
            }
            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
            return;
        }

        if (Objects.nonNull(aranarthPlayer.getAutoClaimRegion())) {
            aranarthPlayer.setAutoClaimRegion(null);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.autoclaim_disabled")));
        } else if (aranarthPlayer.isAutoClaimEnabled()) {
            aranarthPlayer.setAutoClaimEnabled(false);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.autoclaim_disabled")));
        } else {
            aranarthPlayer.setAutoClaimEnabled(true);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.autoclaim_enabled")));
        }
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
    }

    /**
     * Opens the Dominion's food storage.
     *
     * @param player The player.
     */
    private static void foodStorage(Player player) {
        if (!AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.survival_only")));
            return;
        }
        Dominion playerDominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        if (Objects.isNull(playerDominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }
        if (!DominionUtils.hasPermission(player, playerDominion, DominionPermission.FOOD)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.food_no_permission")));
            return;
        }
        // The food storage only exists on the server hosting the dominion's land
        if (!DominionUtils.isHostedHere(playerDominion)) {
            player.sendMessage(ChatUtils.chatMessage(
                    Lang.getFor(player, "dominion.home_server_only", "server", DominionUtils.getHostingServerDisplayName(playerDominion))));
            return;
        }
        if (DominionUtils.isFoodInventoryLockedByOther(playerDominion.getId(), player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.food_in_use")));
            return;
        }
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        aranarthPlayer.setCurrentGuiPageNum(0);
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        DominionUtils.lockFoodInventory(playerDominion.getId(), player.getUniqueId());
        GuiDominionFood gui = new GuiDominionFood(player, 0);
        gui.openGui();
        player.playSound(player, Sound.BLOCK_CHEST_OPEN, 1F, 1F);
    }

    /**
     * Opens the Dominion's resource claim options.
     *
     * @param dominion The player's Dominion.
     * @param player The player.
     */
    private static void resources(Dominion dominion, Player player) {
        String worldName = player.getWorld().getName();
        if (!isGameplayWorld(worldName)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.resources_gameplay_world")));
            return;
        }
        if (Objects.nonNull(dominion)) {
            // Resources are claimed only on the server hosting the dominion's land
            if (!DominionUtils.isHostedHere(dominion)) {
                player.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(player, "dominion.home_server_only", "server", DominionUtils.getHostingServerDisplayName(dominion))));
                return;
            }
            if (DominionUtils.hasPermission(player, dominion, DominionPermission.RESOURCES)) {
                if (dominion.getClaimableResources() > 0) {
                    GuiDominionResources gui = new GuiDominionResources(player);
                    gui.openGui();
                    player.playSound(player, Sound.BLOCK_CHEST_OPEN, 1F, 1F);
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.resources_none")));
                }
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.resources_no_permission")));
            }
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.must_be_leader_resources")));
        }
    }

    /**
     * Attempts to send a conquer request to a target Dominion
     *
     * @param args The arguments of the parameter.
     * @param dominion The player's Dominion.
     * @param player The player.
     */
    private static void conquer(String[] args, Dominion dominion, Player player) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }

        // Only the leader can initiate a conquest
        if (!dominion.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.conquer_only_leader")));
            return;
        }

        if (Objects.nonNull(DominionUtils.getConquerorOfDominion(dominion))) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.conquered_cannot_conquer")));
            return;
        }

        if (AranarthUtils.isSmpWorld(dominion.getDominionHomeWorldName())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.smp_no_conquest")));
            return;
        }

        // Block if there is already an active conquest attempt or siege from this dominion
        if (DominionUtils.isConquering(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.conquest_already_active")));
            return;
        }

        // If on cooldown for conquering again
        long lastAttempt = dominion.getLastConquerAttemptTimestamp();
        if (lastAttempt > 0 && System.currentTimeMillis() - lastAttempt < DominionUtils.CONQUER_COOLDOWN_MS) {
            long remainingMs = DominionUtils.CONQUER_COOLDOWN_MS - (System.currentTimeMillis() - lastAttempt);
            long remainingHours = remainingMs / (1000 * 60 * 60);
            long remainingDays = remainingHours / 24;
            long leftoverHours = remainingHours % 24;
            String timeLeft = remainingDays > 0 ? remainingDays + "d " + leftoverHours + "h" : leftoverHours + "h";
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.conquer_cooldown", "time", timeLeft)));
            return;
        }

        StringBuilder dominionNameBuilder = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            dominionNameBuilder.append(args[i]);
            if (i < args.length - 1) {
                dominionNameBuilder.append(" ");
            }
        }

        List<Dominion> dominions = DominionUtils.getDominions();
        boolean wasDominionFound = false;
        for (Dominion dominionFromList : dominions) {
            if (ChatUtils.stripColorFormatting(dominionFromList.getName()).equalsIgnoreCase(dominionNameBuilder.toString())) {
                wasDominionFound = true;
                if (dominion.isSameDominion(dominionFromList)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.conquer_self")));
                    return;
                }
                if (!dominion.isEnemied(dominionFromList)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.conquer_must_be_enemy")));
                    return;
                }
                if (dominion.getConquered().contains(dominionFromList.getLeader())) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.already_conquered", "name", dominionFromList.getName())));
                    return;
                }
                if (AranarthUtils.isSmpWorld(dominionFromList.getDominionHomeWorldName())) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.smp_no_conquest")));
                    return;
                }
                UUID conquerorUuid = DominionUtils.getConquerorOfDominion(dominionFromList);
                if (Objects.nonNull(conquerorUuid)) {
                    player.sendMessage(ChatUtils.chatMessage(
                            Lang.getFor(player, "dominion.target_already_conquered", "name", DominionUtils.getPlayerDominion(conquerorUuid).getName())));
                    return;
                }
                if (Objects.nonNull(dominionFromList.getConqueredRequest()) || Objects.nonNull(dominionFromList.getSiege())) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.target_conquest_request_active")));
                    return;
                }

                long now = System.currentTimeMillis();
                dominionFromList.setConqueredRequest(dominion.getLeader());
                dominionFromList.setConqueredRequestTimestamp(now);
                dominionFromList.setConqueredRequestDefenderLastSeen(now);
                DominionUtils.updateDominion(dominionFromList);

                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                    int domVol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getDominionSoundVolume();
                    if (dominion.getMembers().contains(onlinePlayer.getUniqueId())) {
                        if (domVol > 0) {
                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_2, 2F * (domVol / 100f), 1F);
                        }
                        onlinePlayer.sendMessage(
                                ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.conquer_attempt_notify", "name", dominionFromList.getName())));
                    } else if (dominionFromList.getMembers().contains(onlinePlayer.getUniqueId())) {
                        if (domVol > 0) {
                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_4, 2F * (domVol / 100f), 1F);
                        }
                        onlinePlayer.sendMessage(
                                ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.being_conquered_notify", "name", dominion.getName())));
                        onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.conquest_auto_warning")));
                    }
                }
                if (NetworkManager.isActive()) {
                    // a=conqueror, b=defender
                    NetworkManager.getInstance().publishDominionConquestUpdate("conquer_request", dominion, dominionFromList);
                }
                DominionUtils.announceConquestStart(dominion, dominionFromList.getName(), dominionFromList);
                break;
            }
        }

        if (!wasDominionFound) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_found", "name", dominionNameBuilder.toString())));
        }
    }

    /**
     * Attempts to surrender a Dominion to a target Dominion
     *
     * @param args The arguments of the parameter.
     * @param dominion The player's Dominion.
     * @param player The player.
     */
    private static void surrender(String[] args, Dominion dominion, Player player) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }

        DominionRank rank = dominion.getMemberRank(player.getUniqueId());
        if (!dominion.getDominionPermissions().hasPermission(rank, DominionPermission.SURRENDER)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.surrender_no_permission")));
            return;
        }

        StringBuilder dominionNameBuilder = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            dominionNameBuilder.append(args[i]);
            if (i < args.length - 1) {
                dominionNameBuilder.append(" ");
            }
        }

        List<Dominion> dominions = DominionUtils.getDominions();
        boolean wasDominionFound = false;
        for (Dominion dominionFromList : dominions) {
            if (ChatUtils.stripColorFormatting(dominionFromList.getName()).equalsIgnoreCase(dominionNameBuilder.toString())) {
                wasDominionFound = true;
                if (dominion.isSameDominion(dominionFromList)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.surrender_self")));
                    return;
                }

                if (Objects.nonNull(dominion.getConqueredRequest()) && dominion.getConqueredRequest().equals(dominionFromList.getLeader())) {
                    DominionUtils.makeVassal(dominion, dominionFromList, "surrender");
                } else if (Objects.nonNull(dominion.getSiege()) && dominion.getSiege().getConquerorId().equals(dominionFromList.getId())) {
                    DominionSiegeUtils.surrender(dominionFromList, dominion);
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_conquest_to_surrender")));
                }
                break;
            }
        }

        if (!wasDominionFound) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_found", "name", dominionNameBuilder.toString())));
        }
    }

    /**
     * Attempts to rebel against the conquering Dominion.
     *
     * @param args The arguments of the parameter.
     * @param dominion The player's Dominion.
     * @param player The player.
     */
    private static void rebel(String[] args, Dominion dominion, Player player) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }

        DominionRank rank = dominion.getMemberRank(player.getUniqueId());
        if (!dominion.getDominionPermissions().hasPermission(rank, DominionPermission.REBEL)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.rebel_no_permission")));
            return;
        }

        long lastRebel = dominion.getLastRebelAttemptTimestamp();
        if (lastRebel > 0 && System.currentTimeMillis() - lastRebel < DominionUtils.REBEL_COOLDOWN_MS) {
            long remainingMs = DominionUtils.REBEL_COOLDOWN_MS - (System.currentTimeMillis() - lastRebel);
            long remainingHours = remainingMs / (1000 * 60 * 60);
            long remainingDays = remainingHours / 24;
            long leftoverHours = remainingHours % 24;
            String timeLeft = remainingDays > 0 ? remainingDays + "d " + leftoverHours + "h" : leftoverHours + "h";
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.rebel_cooldown", "time", timeLeft)));
            return;
        }

        StringBuilder dominionNameBuilder = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            dominionNameBuilder.append(args[i]);
            if (i < args.length - 1) {
                dominionNameBuilder.append(" ");
            }
        }

        List<Dominion> dominions = DominionUtils.getDominions();
        boolean wasDominionFound = false;
        for (Dominion dominionFromList : dominions) {
            if (ChatUtils.stripColorFormatting(dominionFromList.getName()).equalsIgnoreCase(dominionNameBuilder.toString())) {
                wasDominionFound = true;
                if (dominion.isSameDominion(dominionFromList)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.rebel_self")));
                    return;
                }

                if (!dominionFromList.getConquered().contains(dominion.getLeader())) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_conquered_by", "name", dominionFromList.getName())));
                    return;
                }

                if (Objects.nonNull(dominionFromList.getRebelRequest())) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.rebellion_already_active", "name", dominionFromList.getName())));
                    return;
                }

                long now = System.currentTimeMillis();
                dominionFromList.setRebelRequest(dominion.getLeader());
                dominionFromList.setRebelRequestTimestamp(now);
                dominionFromList.setRebelRequestConquerorLastSeen(now);
                DominionUtils.updateDominion(dominionFromList);

                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                    int domVol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getDominionSoundVolume();
                    if (dominion.getMembers().contains(onlinePlayer.getUniqueId())) {
                        if (domVol > 0) {
                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_1, 2F * (domVol / 100f), 1F);
                        }
                        onlinePlayer.sendMessage(
                                ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.rebel_started_notify", "name", dominionFromList.getName())));
                    } else if (dominionFromList.getMembers().contains(onlinePlayer.getUniqueId())) {
                        if (domVol > 0) {
                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_1, 2F * (domVol / 100f), 1F);
                        }
                        onlinePlayer.sendMessage(
                                ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.rebellion_received_notify", "name", dominion.getName())));
                        onlinePlayer.sendMessage(ChatUtils.chatMessage(
                                Lang.getFor(onlinePlayer, "dominion.rebellion_retreat_hint", "name", ChatUtils.stripColorFormatting(dominion.getName()))));
                        onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "dominion.rebellion_freedom_warning")));
                    }
                }
                if (NetworkManager.isActive()) {
                    // a=rebel, b=conqueror
                    NetworkManager.getInstance().publishDominionConquestUpdate("rebel_request", dominion, dominionFromList);
                }
                break;
            }
        }

        if (!wasDominionFound) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_found", "name", dominionNameBuilder.toString())));
        }
    }

    /**
     * Attempts to retreat from the conquered Dominion.
     *
     * @param args The arguments of the parameter.
     * @param dominion The player's Dominion.
     * @param player The player.
     */
    private static void retreat(String[] args, Dominion dominion, Player player) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }

        DominionRank rank = dominion.getMemberRank(player.getUniqueId());
        if (!dominion.getDominionPermissions().hasPermission(rank, DominionPermission.RETREAT)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.retreat_no_permission")));
            return;
        }

        StringBuilder dominionNameBuilder = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            dominionNameBuilder.append(args[i]);
            if (i < args.length - 1) {
                dominionNameBuilder.append(" ");
            }
        }

        List<Dominion> dominions = DominionUtils.getDominions();
        boolean wasDominionFound = false;
        for (Dominion dominionFromList : dominions) {
            if (ChatUtils.stripColorFormatting(dominionFromList.getName()).equalsIgnoreCase(dominionNameBuilder.toString())) {
                wasDominionFound = true;
                if (dominion.isSameDominion(dominionFromList)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.retreat_self")));
                    return;
                }

                long now = System.currentTimeMillis();

                // Case 1: Retreating from an active conquest attempt (before surrender)
                if (Objects.nonNull(dominionFromList.getConqueredRequest())
                        && dominionFromList.getConqueredRequest().equals(dominion.getLeader())) {
                    dominionFromList.setConqueredRequest(null);
                    dominionFromList.setConqueredRequestTimestamp(0L);
                    dominionFromList.setConqueredRequestDefenderLastSeen(0L);
                    dominion.setLastConquerAttemptTimestamp(now);
                    DominionUtils.updateDominion(dominion);
                    DominionUtils.updateDominion(dominionFromList);
                    DominionUtils.announceConquestRetreat(dominion, dominionFromList);
                    return;
                }

                // Retreating from an active siege
                if (Objects.nonNull(dominionFromList.getSiege()) && dominionFromList.getSiege().getConquerorId().equals(dominion.getId())) {
                    dominionFromList.setSiege(null);
                    dominion.setLastConquerAttemptTimestamp(now);
                    DominionUtils.updateDominion(dominion);
                    DominionUtils.updateDominion(dominionFromList);
                    DominionUtils.announceConquestRetreat(dominion, dominionFromList);
                    return;
                }

                // Case 2: Voluntarily releasing an already-conquered dominion
                if (dominion.getConquered().contains(dominionFromList.getLeader())) {
                    // Clear any active rebellion too
                    if (Objects.nonNull(dominion.getRebelRequest()) && dominion.getRebelRequest().equals(dominionFromList.getLeader())) {
                        dominion.setRebelRequest(null);
                        dominion.setRebelRequestTimestamp(0L);
                        dominion.setRebelRequestConquerorLastSeen(0L);
                        dominionFromList.setLastRebelAttemptTimestamp(now);
                    }
                    List<UUID> conquered = dominion.getConquered();
                    conquered.remove(dominionFromList.getLeader());
                    dominion.setConquered(conquered);
                    dominion.setLastConquerAttemptTimestamp(now);
                    DominionUtils.updateDominion(dominion);
                    DominionUtils.updateDominion(dominionFromList);

                    for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                        int domVol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getDominionSoundVolume();
                        if (domVol > 0) {
                            onlinePlayer.playSound(onlinePlayer, Sound.ITEM_GOAT_HORN_SOUND_0, domVol / 100f, 1F);
                        }
                        onlinePlayer.sendMessage(ChatUtils.chatMessage(
                                Lang.getFor(onlinePlayer, "dominion.retreated_release", "name", dominion.getName(), "other", dominionFromList.getName())));
                    }
                    DiscordUtils.dominionMessage(dominion, dominion.getName() + " has retreated from " + dominionFromList.getName(), new Color(135, 245, 220));
                    if (NetworkManager.isActive()) {
                        NetworkManager.getInstance().publishLangBroadcast("dominion.retreated_release", "name", dominion.getName(), "other",
                                dominionFromList.getName());
                        // a=conqueror, b=released
                        NetworkManager.getInstance().publishDominionConquestUpdate("retreat_release", dominion, dominionFromList);
                    }
                    return;
                }

                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_conquering", "name", dominionFromList.getName())));
                break;
            }
        }

        if (!wasDominionFound) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_found", "name", dominionNameBuilder.toString())));
        }
    }

    /**
     * /**
     * Displays the dominion's current level, progress toward the next level across all 6
     * criteria, and the global leaderboard placement summary.
     * Usage: /dominion rank
     *
     * @param player The player running the command.
     * @param dominion The player's dominion.
     */
    private static void showDominionLevel(Player player, Dominion dominion) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }

        NumberFormat formatter = NumberFormat.getCurrencyInstance();
        int currentLevel = dominion.getDominionLevel();

        // --- Header ---
        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.level_header", "name", dominion.getName(), "level", currentLevel)));

        // --- Level progress section ---
        // At max level, the criteria are still shown against the max level thresholds
        int nextLevel = Math.min(currentLevel + 1, DominionLevelUtils.MAX_LEVEL);
        boolean[] criteria = DominionLevelUtils.getCriteriaStatus(dominion, nextLevel);

        if (currentLevel < DominionLevelUtils.MAX_LEVEL) {
            player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.level_criteria", "name", dominion.getName(),
                    "required", DominionLevelUtils.CRITERIA_REQUIRED, "count", DominionLevelUtils.CRITERIA_COUNT)));
        } else {
            player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.level_max")));
        }

        // Members
        int membThresh = DominionLevelUtils.getMembersThreshold(nextLevel);
        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.level_members", "mark", criteria[0] ? "&a✔" : "&cX",
                "current", dominion.getMembers().size(), "target", membThresh)));

        // Balance
        double balThresh = DominionLevelUtils.getBalanceThreshold(nextLevel);
        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.level_balance", "mark", criteria[1] ? "&a✔" : "&cX",
                "current", formatter.format(dominion.getBalance()), "target", formatter.format(balThresh))));

        // Farmland
        int farmThresh = DominionLevelUtils.getFarmlandThreshold(nextLevel);
        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.level_farmland", "mark", criteria[2] ? "&a✔" : "&cX",
                "current", dominion.getCachedFarmlandCount(), "target", farmThresh)));

        // Livestock
        int liveThresh = DominionLevelUtils.getLivestockThreshold(nextLevel);
        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.level_livestock", "mark", criteria[3] ? "&a✔" : "&cX",
                "current", dominion.getCachedLivestockCount(), "target", liveThresh)));

        // Chunks
        int chunkThresh = DominionLevelUtils.getChunksThreshold(nextLevel);
        int totalChunks = dominion.getChunks().size() + OutpostUtils.getTotalOutpostChunkCount(dominion.getId());
        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.level_chunks", "mark", criteria[4] ? "&a✔" : "&cX",
                "current", totalChunks, "target", chunkThresh)));

        // Age
        int ageThresh = DominionLevelUtils.getAgeThreshold(nextLevel);
        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.level_age", "mark", criteria[5] ? "&a✔" : "&cX",
                "current", DominionLevelUtils.getFormattedAge(dominion), "target", ageThresh)));
    }

    /**
     * Sets the rank of a Dominion member. Only the leader can do this.
     * Usage: /dominion setrank <player> <rank>
     *
     * @param args The command arguments.
     * @param dominion The player's dominion.
     * @param player The player.
     */
    private static void setMemberRank(String[] args, Dominion dominion, Player player) {
        if (Objects.isNull(dominion)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
            return;
        }
        if (!dominion.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.setrank_only_leader")));
            return;
        }
        if (args.length < 3) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion setrank <player> <rank>")));
            return;
        }

        UUID targetUuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[1]);
        if (Objects.isNull(targetUuid)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", args[1])));
            return;
        }

        if (!dominion.getMembers().contains(targetUuid)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.setrank_not_member", "player", args[1])));
            return;
        }

        if (targetUuid.equals(dominion.getLeader())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.setrank_leader_not_allowed")));
            return;
        }

        DominionRank newRank;
        try {
            newRank = DominionRank.valueOf(args[2].toUpperCase());
        } catch (IllegalArgumentException e) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.rank_not_found")));
            return;
        }

        if (newRank == DominionRank.LEADER) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.use_setleader_instead")));
            return;
        }

        dominion.setMemberRank(targetUuid, newRank);
        DominionUtils.updateDominion(dominion);

        AranarthPlayer targetAranarthPlayer = AranarthUtils.getPlayer(targetUuid);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.rank_set", "player", targetAranarthPlayer.getNickname(), "rank",
                DominionUtils.getFormattedRankName(player, newRank))));

        Player targetOnline = Bukkit.getPlayer(targetUuid);
        if (Objects.nonNull(targetOnline) && targetOnline.isOnline()) {
            targetOnline.sendMessage(ChatUtils.chatMessage(Lang.getFor(targetOnline, "dominion.your_rank_changed", "name", dominion.getName(), "rank",
                    DominionUtils.getFormattedRankName(targetOnline, newRank))));
        }
    }

    private static boolean isGameplayWorld(String worldName) {
        return worldName.startsWith("world") || worldName.startsWith("smp");
    }

    // Radius (in blocks) from (0, 0) in the Survival End world that cannot be claimed.
    // Covers the main End island (~60 blocks) and the surrounding void before outer islands (~1000+ blocks).
    private static final double END_SPAWN_PROTECTED_RADIUS = 1000.0;

    /**
     * Returns true if the location is within the protected End spawn zone on the Survival server.
     * The zone covers the main island and surrounding void; outer End islands beyond this radius can be claimed.
     * This restriction does not apply to the SMP server.
     */
    private static boolean isInEndSpawnProtectedZone(Location location) {
        if (AranarthCore.isSmpServer()) {
            return false;
        }
        if (!"world_the_end".equals(location.getWorld().getName())) {
            return false;
        }
        double dx = location.getX();
        double dz = location.getZ();
        return dx * dx + dz * dz <= END_SPAWN_PROTECTED_RADIUS * END_SPAWN_PROTECTED_RADIUS;
    }

    private static String getServerForWorld(String worldName) {
        if (Objects.isNull(worldName)) {
            return null;
        }
        String survivalServer = AranarthCore.getInstance().getConfig().getString("network.servers.survival", "survival");
        String smpServer = AranarthCore.getInstance().getConfig().getString("network.servers.smp", "smp");
        // Use stored-name logic, NOT isSmpWorld(), which is server-aware and would misidentify
        // survival's "world" as SMP when running on the SMP server.
        // Stored names: "smp*" / "smp:*" = SMP; "world*" = survival.
        if (worldName.startsWith("smp")) {
            return smpServer;
        }
        if (worldName.startsWith("world")) {
            return survivalServer;
        }
        return null;
    }

    private static String getHomeTargetServer(String[] args, Dominion playerDominion) {
        if (args.length < 2) {
            if (Objects.isNull(playerDominion)) {
                return null;
            }
            return getServerForWorld(playerDominion.getDominionHomeWorldName());
        }
        HomeTarget homeTarget = resolveHomeTarget(Arrays.copyOfRange(args, 1, args.length));
        if (Objects.isNull(homeTarget)) {
            return null;
        }
        Dominion targetDominion = homeTarget.dominion();
        String outpostPart = homeTarget.outpostPart();
        if (Objects.nonNull(outpostPart)) {
            Outpost outpost = OutpostUtils.getDominionOutposts(targetDominion.getId()).stream()
                    .filter(o -> ChatUtils.stripColorFormatting(o.getName()).equalsIgnoreCase(outpostPart))
                    .findFirst().orElse(null);
            if (Objects.nonNull(outpost) && Objects.nonNull(outpost.getHomeWorldName())) {
                return getServerForWorld(outpost.getHomeWorldName());
            }
        }
        return getServerForWorld(targetDominion.getDominionHomeWorldName());
    }

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        // No-args: open the Dominion Hub GUI
        if (args.length == 0) {
            if (sender instanceof Player player) {
                Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
                if (Objects.nonNull(dominion)) {
                    new GuiDominionPermissions(player).openGui();
                    player.playSound(player, Sound.BLOCK_CHEST_OPEN, 1F, 1F);
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
                }
                return true;
            } else {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
                return false;
            }
        } else {
            if (sender instanceof Player player) {
                Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());

                if (args[0].equalsIgnoreCase("create")) {
                    if (!player.hasPermission("aranarth.dominion.create")) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return true;
                    }
                    createDominion(args, player);
                } else if (args[0].equalsIgnoreCase("invite")) {
                    invitePlayerToDominion(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("add")) {
                    adminAddPlayer(args, player);
                } else if (args[0].equalsIgnoreCase("onslaught")) {
                    adminStartOnslaught(args, player);
                } else if (args[0].equalsIgnoreCase("accept")) {
                    acceptDominionInvite(player);
                } else if (args[0].equalsIgnoreCase("leave")) {
                    leaveDominion(dominion, player);
                } else if (args[0].equalsIgnoreCase("remove")) {
                    removePlayer(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("disband")) {
                    disbandDominion(dominion, player, args);
                } else if (args[0].equalsIgnoreCase("claim")) {
                    player.sendMessage(ChatUtils.chatMessage(DominionUtils.claimChunk(player, player.getChunk())));
                } else if (args[0].equalsIgnoreCase("unclaim")) {
                    player.sendMessage(ChatUtils.chatMessage(DominionUtils.unclaimChunk(player)));
                } else if (args[0].equalsIgnoreCase("balance")) {
                    if (Objects.nonNull(dominion)) {
                        NumberFormat formatter = NumberFormat.getCurrencyInstance();
                        String valueWithTwoDecimals = formatter.format(dominion.getBalance());
                        player.sendMessage(ChatUtils.chatMessage(
                                Lang.getFor(player, "dominion.balance_display", "name", dominion.getName(), "amount", valueWithTwoDecimals)));
                        return true;
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
                        return false;
                    }
                } else if (args[0].equalsIgnoreCase("deposit")) {
                    if (Objects.nonNull(dominion)) {
                        depositToDominion(args, dominion, player);
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
                    }
                } else if (args[0].equalsIgnoreCase("withdraw")) {
                    if (Objects.nonNull(dominion)) {
                        withdrawFromDominion(args, dominion, player);
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
                    }
                } else if (args[0].equalsIgnoreCase("home")) {
                    HomeTarget homeTarget = args.length >= 2 ? resolveHomeTarget(Arrays.copyOfRange(args, 1, args.length)) : null;
                    // Check access to another dominion's home before any transfer, so the destination
                    // server is never asked to teleport a player who is not allowed there
                    if (Objects.nonNull(homeTarget) && !canUseOtherDominionHome(player, homeTarget.dominion(), Objects.nonNull(homeTarget.outpostPart()))) {
                        return true;
                    }
                    // Cross-server: transfer to whichever server the target dominion/outpost lives on.
                    if (NetworkManager.isActive()) {
                        String currentServer = AranarthCore.getInstance().getConfig()
                                .getString("network.this-server", "survival");
                        String targetServer = getHomeTargetServer(args, dominion);
                        if (Objects.nonNull(targetServer) && !targetServer.equals(currentServer)) {
                            AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
                            String cmd = args.length >= 2
                                    ? "dominion home " + String.join(" ", Arrays.copyOfRange(args, 1, args.length))
                                    : "dominion home";
                            AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                                    ap.isInAdminMode(), Lang.getFor(player, "teleport.title_dominion"), Lang.getFor(player, "teleport.transferring_dominion"),
                                    success -> {
                                        if (success) {
                                            NetworkManager.getInstance().saveInventoryAndTransfer(player, targetServer,
                                                    PendingTeleport.forCommand(cmd, Lang.getFor(player, "teleport.title_dominion"),
                                                            Lang.getFor(player, "teleport.to_dominion")));
                                        }
                                    });
                            return true;
                        }
                    }
                    if (args.length >= 2) {
                        String[] remaining = Arrays.copyOfRange(args, 1, args.length);
                        if (Objects.nonNull(homeTarget) && Objects.nonNull(homeTarget.outpostPart())) {
                            teleportToAllyOutpostHome(player, homeTarget.dominion(), homeTarget.outpostPart());
                        } else {
                            teleportToAllyDominionHome(player, String.join(" ", remaining));
                        }
                    } else {
                        teleportToDominionHome(player);
                    }
                } else if (args[0].equalsIgnoreCase("sethome")) {
                    updateDominionHome(dominion, player);
                } else if (args[0].equalsIgnoreCase("who")) {
                    getDominionWho(args, player);
                } else if (args[0].equalsIgnoreCase("list")) {
                    List<Dominion> sortedDominions = DominionLevelUtils.getDominionsSortedByPlacement();
                    if (sortedDominions.isEmpty()) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_dominions_yet")));
                    } else {
                        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.leaderboard_header")));
                        NumberFormat formatter = NumberFormat.getCurrencyInstance();
                        for (int i = 0; i < sortedDominions.size(); i++) {
                            Dominion dominionFromList = sortedDominions.get(i);
                            String valueWithTwoDecimals = formatter.format(dominionFromList.getBalance());
                            player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "dominion.leaderboard_entry", "rank", i + 1,
                                    "name", dominionFromList.getName(),
                                    "leader", AranarthUtils.getNickname(Bukkit.getOfflinePlayer(dominionFromList.getLeader())),
                                    "chunks", dominionFromList.getChunkCount(), "balance", valueWithTwoDecimals)));
                        }
                    }
                } else if (args[0].equalsIgnoreCase("info")) {
                    if (args.length == 1) {
                        if (Objects.nonNull(dominion)) {
                            displayInfoForDominion(player, dominion);
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_in_dominion")));
                        }
                    } else {
                        StringBuilder dominionNameBuilder = new StringBuilder();
                        for (int i = 1; i < args.length; i++) {
                            dominionNameBuilder.append(args[i]);
                            if (i < args.length - 1) {
                                dominionNameBuilder.append(" ");
                            }
                        }

                        List<Dominion> dominions = DominionUtils.getDominions();
                        boolean wasDominionFound = false;
                        for (Dominion dominionFromList : dominions) {
                            if (ChatUtils.stripColorFormatting(dominionFromList.getName()).equalsIgnoreCase(dominionNameBuilder.toString())) {
                                displayInfoForDominion(player, dominionFromList);
                                wasDominionFound = true;
                                return true;
                            }
                        }

                        if (!wasDominionFound) {
                            // Fall back to a player search so /d info <player> shows that player's Dominion
                            UUID searchedUuid = args.length == 2 ? AranarthUtils.getUUIDFromUsernameOrNickname(args[1]) : null;
                            if (Objects.nonNull(searchedUuid)) {
                                Dominion searchedPlayerDominion = DominionUtils.getPlayerDominion(searchedUuid);
                                if (Objects.nonNull(searchedPlayerDominion)) {
                                    displayInfoForDominion(player, searchedPlayerDominion);
                                } else {
                                    player.sendMessage(ChatUtils.chatMessage(
                                            Lang.getFor(player, "dominion.player_not_in", "player", AranarthUtils.getPlayer(searchedUuid).getNickname())));
                                }
                                return true;
                            }
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.not_found", "name", dominionNameBuilder.toString())));
                        }
                    }
                } else if (args[0].equalsIgnoreCase("rename")) {
                    if (Objects.nonNull(dominion)) {
                        if (dominion.getLeader().equals(player.getUniqueId())) {
                            String dominionName = verifyDominionName(args, player, dominion);
                            if (Objects.nonNull(dominionName)) {
                                String oldName = dominion.getName();
                                boolean colorOnly = ChatUtils.stripColorFormatting(oldName).equalsIgnoreCase(ChatUtils.stripColorFormatting(dominionName));
                                dominion.setName(dominionName);
                                DominionUtils.updateDominion(dominion);
                                Lang.broadcast("dominion.renamed_broadcast", "old", oldName, "name", dominionName);
                                if (!colorOnly) {
                                    DiscordUtils.dominionMessage(dominion, "&e" + oldName + " &7has been renamed to &e" + dominionName, Color.CYAN);
                                }
                                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                                    onlinePlayer.playSound(onlinePlayer, Sound.ENTITY_PLAYER_LEVELUP, 1.2F, 1.5F);
                                }
                            }
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.rename_no_permission")));
                        }
                    }
                } else if (args[0].equalsIgnoreCase("ally")) {
                    allyDominion(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("truce")) {
                    truceDominion(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("enemy")) {
                    enemyDominion(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("neutral")) {
                    neutralDominion(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("setleader")) {
                    setLeader(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("map")) {
                    showDominionMap(player);
                } else if (args[0].equalsIgnoreCase("mapcolor")) {
                    setMapColor(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("autoclaim")) {
                    claimToggle(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("food")) {
                    foodStorage(player);
                } else if (args[0].equalsIgnoreCase("resources")) {
                    resources(dominion, player);
                } else if (args[0].equalsIgnoreCase("conquer")) {
                    conquer(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("surrender")) {
                    surrender(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("rebel")) {
                    rebel(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("retreat")) {
                    retreat(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("msg")) {
                    ChatUtils.evaluateDominionMessage(player, args, true);
                } else if (args[0].equalsIgnoreCase("guide")) {
                    CommandDominions.giveBook(player);
                } else if (args[0].equalsIgnoreCase("rank")) {
                    if (args.length >= 2 && args[1].equalsIgnoreCase("scan")) {
                        if (player.hasPermission("aranarth.dominion.admin")) {
                            DominionLevelUtils.runPeriodicScan();
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.scan_triggered")));
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        }
                    } else {
                        showDominionLevel(player, dominion);
                    }
                } else if (args[0].equalsIgnoreCase("setrank")) {
                    setMemberRank(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("buychunks")) {
                    buyChunks(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("outpost")) {
                    handleOutpost(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("defender")) {
                    handleDefender(dominion, player);
                } else if (args[0].equalsIgnoreCase("region") || args[0].equalsIgnoreCase("r")) {
                    handleRegion(args, dominion, player);
                } else if (args[0].equalsIgnoreCase("rescan")) {
                    rescanDominion(args, player);
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "dominion <command>")));
                    return false;
                }
                return true;
            } else {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
                return false;
            }
        }
    }
}
