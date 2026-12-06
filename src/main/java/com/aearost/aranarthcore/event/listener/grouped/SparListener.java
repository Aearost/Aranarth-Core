package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.DuelUtils;
import com.aearost.aranarthcore.utils.SparUtils;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.event.AbilityStartEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Objects;
import java.util.UUID;

/**
 * Handles spars and 1v1s started via /countdown, preventing either player from killing the other or fighting anyone else.
 */
public class SparListener implements Listener {

    public SparListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Makes stunned players invulnerable, and prevents them from dealing any damage.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onStunnedDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player victim && SparUtils.isStunned(victim) && !SparUtils.isUnpreventable(e.getCause())) {
            e.setCancelled(true);
            return;
        }
        if (e.getDamageSource().getCausingEntity() instanceof Player attacker && SparUtils.isStunned(attacker)) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents damage between a player in a 1v1 and anyone other than their partner.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDuelDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = DuelUtils.getResponsiblePlayer(e.getDamageSource().getCausingEntity());
        if (Objects.isNull(attacker) || DuelUtils.canInteract(attacker.getUniqueId(), victim.getUniqueId())) {
            return;
        }

        e.setCancelled(true);
        DuelUtils.sendBlockedMessage(attacker, victim);
    }

    /**
     * Prevents splash potions thrown across a 1v1 from affecting the other side, so nobody can harm or heal into it.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDuelPotionSplash(PotionSplashEvent e) {
        Player thrower = DuelUtils.getResponsiblePlayer(e.getEntity());
        if (Objects.isNull(thrower)) {
            return;
        }

        for (LivingEntity affected : e.getAffectedEntities()) {
            if (affected instanceof Player target && !DuelUtils.canInteract(thrower.getUniqueId(), target.getUniqueId())) {
                e.setIntensity(affected, 0);
            }
        }
    }

    /**
     * Prevents lingering potion clouds placed across a 1v1 from affecting the other side.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDuelCloudApply(AreaEffectCloudApplyEvent e) {
        if (!(e.getEntity().getSource() instanceof Player thrower)) {
            return;
        }

        e.getAffectedEntities().removeIf(affected -> affected instanceof Player target
                && !DuelUtils.canInteract(thrower.getUniqueId(), target.getUniqueId()));
    }

    /**
     * Cancels the killing blow between two sparring players and stuns the loser instead.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSparDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player victim) || !SparUtils.isInSparWorld(victim)) {
            return;
        }
        UUID partnerUuid = SparUtils.getPartner(victim.getUniqueId());
        if (Objects.isNull(partnerUuid)) {
            return;
        }

        UUID attackerUuid = SparUtils.getAttackerUuid(e.getDamageSource().getCausingEntity());
        boolean isFromPartner = partnerUuid.equals(attackerUuid);
        // Damage from anyone or anything else that has a source is not part of the spar
        if (Objects.nonNull(attackerUuid) && !isFromPartner) {
            return;
        }

        boolean isLethal = e.getFinalDamage() >= victim.getHealth();
        if (isLethal && !SparUtils.isUnpreventable(e.getCause())) {
            // Sourceless damage (fire ticks, wither, falling after being knocked, etc.) counts if the partner hit them recently
            if (isFromPartner || SparUtils.wasRecentlyHitByPartner(victim.getUniqueId())) {
                e.setCancelled(true);
                SparUtils.loseSpar(victim, Bukkit.getPlayer(partnerUuid));
                // Losing the spar counts as dying for the 1v1
                DuelUtils.endDuel(victim.getUniqueId());
                return;
            }
        }

        if (isFromPartner) {
            SparUtils.recordPartnerHit(victim.getUniqueId());
        }
    }

    /**
     * Prevents stunned players from moving, other than falling down to the ground.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onStunnedMove(PlayerMoveEvent e) {
        Player player = e.getPlayer();
        if (!SparUtils.isStunned(player) || player.isInsideVehicle()) {
            return;
        }
        Location from = e.getFrom();
        Location to = e.getTo();
        if (Objects.isNull(to)) {
            return;
        }
        if (from.getX() == to.getX() && from.getZ() == to.getZ() && to.getY() <= from.getY()) {
            return;
        }
        Location frozen = from.clone();
        frozen.setY(Math.min(from.getY(), to.getY()));
        frozen.setYaw(to.getYaw());
        frozen.setPitch(to.getPitch());
        e.setTo(frozen);
    }

    /**
     * Prevents stunned players from using items, such as ender pearls, potions and food.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onStunnedInteract(PlayerInteractEvent e) {
        if (SparUtils.isStunned(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents stunned players from eating or drinking.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onStunnedConsume(PlayerItemConsumeEvent e) {
        if (SparUtils.isStunned(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents stunned players from using bending abilities. Passive abilities are always exempt.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onStunnedAbilityStart(AbilityStartEvent e) {
        if (e.getAbility() instanceof PassiveAbility) {
            return;
        }
        Player player = e.getAbility().getPlayer();
        if (Objects.nonNull(player) && SparUtils.isStunned(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Ends the spar, 1v1 and stun of a player that dies.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        DuelUtils.endDuel(e.getEntity().getUniqueId());
        SparUtils.endSpar(e.getEntity().getUniqueId());
        SparUtils.clearStun(e.getEntity());
    }

    /**
     * Ends the spar, 1v1 and stun of a player that leaves the server.
     *
     * @param e The event.
     */
    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        DuelUtils.endDuel(e.getPlayer().getUniqueId());
        SparUtils.endSpar(e.getPlayer().getUniqueId());
        SparUtils.clearStun(e.getPlayer());
    }
}
