package com.aearost.aranarthcore.event.mob;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.OfflinePlayer;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sittable;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

import java.util.Objects;

/**
 * Prevents players from hurting pets (tamed animals).
 */
public class PetHurtPrevent {

    public void execute(EntityDamageEvent e) {
        Entity entity = e.getEntity();
        if (isPlayerCausedDamage(e)) {
            Tameable pet = (Tameable) entity;
            if (Objects.nonNull(pet.getOwner())) {
                if (pet.getOwner() instanceof OfflinePlayer) {
                    if (Objects.nonNull(e.getDamageSource().getCausingEntity())
                            && e.getDamageSource().getCausingEntity() instanceof Player attacker) {
                        OfflinePlayer owner = (OfflinePlayer) pet.getOwner();
                        // Prevent the player from attacking their own pet anywhere
                        if (owner.getUniqueId().equals(attacker.getUniqueId())) {
                            AranarthPlayer aranarthAttacker = AranarthUtils.getPlayer(attacker.getUniqueId());
                            if (!aranarthAttacker.isHurtingOwnPets()) {
                                e.setCancelled(true);
                                attacker.sendMessage(ChatUtils.chatMessage(
                                        Lang.getFor(attacker, "pet.cannot_hurt_own", "pet", ChatUtils.getFormattedItemName(pet.getType().name()))));
                                return;
                            }
                        } else {
                            // Prevent damage to pets that are sitting in the chunk of any Dominion
                            Dominion chunkDominion = DominionUtils.getDominionOfChunk(e.getEntity().getLocation().getChunk());
                            if (Objects.nonNull(chunkDominion)) {
                                if (pet instanceof Sittable sittable) {
                                    if (sittable.isSitting()) {
                                        e.setCancelled(true);
                                        attacker.sendMessage(ChatUtils.chatMessage(
                                                Lang.getFor(attacker, "pet.cannot_hurt_others", "owner", AranarthUtils.getNickname(owner), "pet",
                                                        ChatUtils.getFormattedItemName(pet.getType().name()))));
                                        return;
                                    }
                                }
                            }
                        }

                        // Un-sits the pet once they're attacked
                        if (pet instanceof Sittable sittable) {
                            if (sittable.isSitting()) {
                                sittable.setSitting(false);
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Determines if the damage came from a melee attack, sweep, projectile or spear lunge.
     *
     * @param e The event.
     * @return True if the damage was caused by an attack.
     */
    private boolean isPlayerCausedDamage(EntityDamageEvent e) {
        DamageCause cause = e.getCause();
        // Spear right-click lunges have no direct damager, so they arrive with a non-attack cause
        return cause == DamageCause.ENTITY_ATTACK || cause == DamageCause.ENTITY_SWEEP_ATTACK
                || cause == DamageCause.PROJECTILE || e.getDamageSource().getDamageType() == DamageType.SPEAR;
    }

    /**
     * Returns true if the given player would be blocked from attacking the target.
     */
    public static boolean wouldBeBlocked(Player attacker, LivingEntity target) {
        if (!(target instanceof Tameable pet) || !pet.isTamed()) {
            return false;
        }
        if (!(pet.getOwner() instanceof OfflinePlayer owner)) {
            return false;
        }
        if (owner.getUniqueId().equals(attacker.getUniqueId())) {
            AranarthPlayer aranarthAttacker = AranarthUtils.getPlayer(attacker.getUniqueId());
            return !aranarthAttacker.isHurtingOwnPets();
        } else {
            Dominion chunkDominion = DominionUtils.getDominionOfChunk(target.getLocation().getChunk());
            return Objects.nonNull(chunkDominion)
                    && target instanceof Sittable sittable
                    && sittable.isSitting();
        }
    }
}
