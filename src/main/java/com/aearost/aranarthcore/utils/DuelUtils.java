package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the 1v1 lock started via /countdown, which stops both players from fighting or being fought by anyone else.
 */
public class DuelUtils {

    /** The 5-second countdown plus 5 full minutes of fighting, in ticks. */
    private static final long DUEL_DURATION_TICKS = (5 + 5 * 60) * 20L;

    private static final Map<UUID, UUID> partners = new HashMap<>();
    private static final Map<UUID, BukkitTask> expiryTasks = new HashMap<>();
    /** Players that asked their partner to end the 1v1 early. */
    private static final Set<UUID> endRequests = new HashSet<>();

    /**
     * Locks the two players into a 1v1 with each other until it expires, one of them dies or leaves, or both agree to end it.
     *
     * @param playerA The first player.
     * @param playerB The second player.
     */
    public static void startDuel(Player playerA, Player playerB) {
        clearDuel(playerA.getUniqueId());
        clearDuel(playerB.getUniqueId());

        UUID uuidA = playerA.getUniqueId();
        UUID uuidB = playerB.getUniqueId();
        partners.put(uuidA, uuidB);
        partners.put(uuidB, uuidA);

        BukkitTask task = Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (!uuidB.equals(partners.get(uuidA))) {
                return;
            }
            clearDuel(uuidA);
            notifyEnded(uuidA, uuidB, "countdown.duel_expired");
            notifyEnded(uuidB, uuidA, "countdown.duel_expired");
        }, DUEL_DURATION_TICKS);
        expiryTasks.put(uuidA, task);
        expiryTasks.put(uuidB, task);
    }

    /**
     * Ends the player's 1v1, if any, and tells their partner it is over.
     *
     * @param uuid The player's UUID.
     */
    public static void endDuel(UUID uuid) {
        UUID partner = partners.get(uuid);
        if (Objects.isNull(partner)) {
            return;
        }

        clearDuel(uuid);
        notifyEnded(partner, uuid, "countdown.duel_ended");
    }

    /**
     * Ends the 1v1 of a player that died to their partner and announces the partner as the victor. Called before the
     * arena restores the killer's health, so the hearts shown are the ones they actually had left.
     *
     * @param e The event.
     */
    public static void handleDeath(PlayerDeathEvent e) {
        Player loser = e.getEntity();
        UUID partnerUuid = partners.get(loser.getUniqueId());
        if (Objects.isNull(partnerUuid)) {
            return;
        }
        Player winner = AranarthUtils.getKillingPlayer(e);
        if (Objects.isNull(winner) || !partnerUuid.equals(winner.getUniqueId()) || winner.isDead()) {
            return;
        }

        declareVictor(winner, loser);
    }

    /**
     * Ends the loser's 1v1, if any, without the usual ended message and tells both players who won the battle and with
     * how many hearts.
     *
     * @param winner The player that won the battle.
     * @param loser The player that lost the battle.
     */
    public static void declareVictor(Player winner, Player loser) {
        clearDuel(loser.getUniqueId());

        String hearts = formatHearts(winner.getHealth());
        winner.sendMessage(ChatUtils.chatMessage(Lang.getFor(winner, "countdown.victor_self", "hearts", hearts)));
        loser.sendMessage(ChatUtils.chatMessage(Lang.getFor(loser, "countdown.victor_other", "player", AranarthUtils.getNickname(winner),
                "hearts", hearts)));
    }

    /**
     * Formats health as hearts, rounded up to the nearest half heart like the health bar shows it.
     */
    private static String formatHearts(double health) {
        int halfHearts = (int) Math.ceil(health);
        return (halfHearts / 2) + (halfHearts % 2 == 1 ? ".5" : "");
    }

    /**
     * Registers the player's wish to end their 1v1 early, ending it once both players have asked.
     *
     * @param player The player asking to end the 1v1.
     * @return True if the 1v1 was ended, false if the request is now waiting on the partner.
     */
    public static boolean requestEnd(Player player) {
        UUID uuid = player.getUniqueId();
        UUID partner = partners.get(uuid);
        if (Objects.isNull(partner)) {
            return false;
        }

        if (!endRequests.contains(partner)) {
            endRequests.add(uuid);
            return false;
        }

        clearDuel(uuid);
        notifyEnded(uuid, partner, "countdown.duel_ended");
        notifyEnded(partner, uuid, "countdown.duel_ended");
        return true;
    }

    /**
     * Removes the 1v1 of the player and their partner without sending any messages.
     */
    private static void clearDuel(UUID uuid) {
        UUID partner = partners.remove(uuid);
        endRequests.remove(uuid);
        BukkitTask task = expiryTasks.remove(uuid);
        if (Objects.nonNull(task)) {
            task.cancel();
        }
        if (Objects.nonNull(partner)) {
            partners.remove(partner);
            endRequests.remove(partner);
            expiryTasks.remove(partner);
        }
    }

    /**
     * Tells the recipient, if online, that their 1v1 with the other player is over.
     */
    private static void notifyEnded(UUID recipientUuid, UUID otherUuid, String langKey) {
        Player recipient = Bukkit.getPlayer(recipientUuid);
        if (Objects.isNull(recipient)) {
            return;
        }

        Player other = Bukkit.getPlayer(otherUuid);
        String otherName = Objects.nonNull(other) ? AranarthUtils.getNickname(other) : "?";
        recipient.sendMessage(ChatUtils.chatMessage(Lang.getFor(recipient, langKey, "player", otherName)));
    }

    /**
     * Determines if the player is in a 1v1.
     *
     * @param uuid The player's UUID.
     * @return True if the player has a 1v1 partner.
     */
    public static boolean isInDuel(UUID uuid) {
        return partners.containsKey(uuid);
    }

    /**
     * Checks whether the two players may hurt or affect each other, which is never the case across a 1v1.
     *
     * @param first The first player's UUID.
     * @param second The second player's UUID.
     * @return True if neither player is in a 1v1 with someone other than the other player.
     */
    public static boolean canInteract(UUID first, UUID second) {
        if (first.equals(second)) {
            return true;
        }

        UUID firstPartner = partners.get(first);
        if (Objects.nonNull(firstPartner) && !firstPartner.equals(second)) {
            return false;
        }
        UUID secondPartner = partners.get(second);
        return Objects.isNull(secondPartner) || secondPartner.equals(first);
    }

    /**
     * Gets the player responsible for the entity, such as the shooter of a projectile or the owner of a tamed pet.
     *
     * @param entity The entity that caused the damage or effect.
     * @return The responsible player, or null if no online player is responsible.
     */
    public static Player getResponsiblePlayer(Entity entity) {
        UUID uuid = SparUtils.getAttackerUuid(entity);
        if (Objects.isNull(uuid)) {
            return null;
        }
        return Bukkit.getPlayer(uuid);
    }

    /**
     * Tells the attacker in their action bar why their hit on the victim was blocked.
     *
     * @param attacker The player whose hit was blocked.
     * @param victim The player that was hit.
     */
    public static void sendBlockedMessage(Player attacker, Player victim) {
        UUID attackerPartner = partners.get(attacker.getUniqueId());
        String message;
        if (Objects.nonNull(attackerPartner) && !attackerPartner.equals(victim.getUniqueId())) {
            Player partner = Bukkit.getPlayer(attackerPartner);
            String partnerName = Objects.nonNull(partner) ? AranarthUtils.getNickname(partner) : "?";
            message = Lang.getFor(attacker, "countdown.duel_blocked_self", "player", partnerName);
        } else {
            message = Lang.getFor(attacker, "countdown.duel_blocked_other", "player", AranarthUtils.getNickname(victim));
        }
        attacker.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(message)));
    }

    /**
     * Clears every 1v1, used when the plugin is disabled.
     */
    public static void clearAllDuels() {
        for (BukkitTask task : expiryTasks.values()) {
            task.cancel();
        }
        expiryTasks.clear();
        partners.clear();
        endRequests.clear();
    }

    /**
     * Gets the player's 1v1 partner.
     *
     * @param uuid The player's UUID.
     * @return The UUID of the partner, or null if the player is not in a 1v1.
     */
    public static UUID getPartner(UUID uuid) {
        return partners.get(uuid);
    }
}
