package com.aearost.aranarthcore.event.mob;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.DefenderType;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/**
 * Applies custom damage values when a Defender attacks a player, and enforces PvP permission rules.
 */
public class DefenderCombat {

    private static final Random RANDOM = new Random();

    public void execute(EntityDamageByEntityEvent e) {
        // Same-dominion defenders never damage each other
        UUID targetUUID = e.getEntity().getUniqueId();
        UUID sourceUUID = getDefenderSource(e);
        if (DefenderUtils.isDefender(targetUUID) && Objects.nonNull(sourceUUID)) {
            UUID sourceDominion = DefenderUtils.getDefenderDominionId(sourceUUID);
            UUID targetDominion = DefenderUtils.getDefenderDominionId(targetUUID);
            if (Objects.nonNull(sourceDominion) && sourceDominion.equals(targetDominion)) {
                e.setCancelled(true);
                return;
            }
            // Different-dominion defenders can damage each other (attacker system)
        }

        // Defender is the attacker and the target is a tamed pet
        if (e.getEntity() instanceof Tameable pet
                && pet.getOwner() instanceof Player petOwner) {
            UUID defenderUUID = getDefenderSource(e);
            if (Objects.nonNull(defenderUUID)) {
                UUID dominionId = DefenderUtils.getDefenderDominionId(defenderUUID);
                if (Objects.nonNull(dominionId) && !DefenderUtils.shouldDefenderTarget(dominionId, petOwner)) {
                    e.setCancelled(true);
                    return;
                }
            }
        }

        // Defender is the attacker and the target is a player
        if (e.getEntity() instanceof Player target) {
            UUID defenderUUID = getDefenderSource(e);
            if (Objects.nonNull(defenderUUID)) {
                UUID dominionId = DefenderUtils.getDefenderDominionId(defenderUUID);
                DefenderType defType = DefenderUtils.getDefenderType(defenderUUID);
                if (Objects.isNull(dominionId) || Objects.isNull(defType)) {
                    return;
                }

                if (!DefenderUtils.shouldDefenderTarget(dominionId, target)) {
                    e.setCancelled(true);
                    return;
                }
                // Apply random damage within the type's configured range
                double damage = defType.getMinDamage()
                        + RANDOM.nextDouble() * (defType.getMaxDamage() - defType.getMinDamage());
                e.setDamage(damage);

                // Spider: place a cobweb at the target's feet for 10 seconds
                if (defType == DefenderType.SPIDER) {
                    Block webBlock = target.getLocation().getBlock();
                    if (webBlock.getType().isAir() || webBlock.isPassable()) {
                        webBlock.setType(Material.COBWEB);
                        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
                            if (webBlock.getType() == Material.COBWEB) {
                                webBlock.setType(Material.AIR);
                            }
                        }, 200L);
                    }
                }

                // Enderman: 10% chance to teleport target to dominion border
                if (defType == DefenderType.ENDERMAN && RANDOM.nextInt(10) == 0) {
                    Dominion defDominion = DominionUtils.getDominionById(dominionId);
                    if (Objects.nonNull(defDominion)) {
                        Location teleportLoc = DefenderUtils.findEndermanTeleportLocation(defDominion);
                        if (Objects.nonNull(teleportLoc)) {
                            target.teleport(teleportLoc);
                        }
                    }
                }
            }
        } else if (DefenderUtils.isDefender(e.getEntity().getUniqueId())
                && e.getDamager() instanceof Player attacker) {
            // A player is attacking a Defender
            UUID dominionId = DefenderUtils.getDefenderDominionId(e.getEntity().getUniqueId());
            if (Objects.isNull(dominionId)) {
                return;
            }
            if (!DefenderUtils.shouldDefenderTarget(dominionId, attacker)) {
                e.setCancelled(true);
            }
        } else if (DefenderUtils.isDefender(e.getEntity().getUniqueId())
                && e.getDamager() instanceof Tameable pet
                && pet.getOwner() instanceof Player owner) {
            // A tamed pet is attacking a Defender
            UUID dominionId = DefenderUtils.getDefenderDominionId(e.getEntity().getUniqueId());
            if (Objects.isNull(dominionId)) {
                return;
            }
            if (!DefenderUtils.shouldDefenderTarget(dominionId, owner)) {
                e.setCancelled(true);
            }
        }
    }

    /**
     * Returns the UUID of the Defender responsible for the damage.
     */
    private UUID getDefenderSource(EntityDamageByEntityEvent e) {
        // Direct melee
        if (DefenderUtils.isDefender(e.getDamager().getUniqueId())) {
            return e.getDamager().getUniqueId();
        }
        // Arrow shot by a Defender skeleton
        if (e.getDamager() instanceof AbstractArrow arrow
                && arrow.getShooter() instanceof LivingEntity shooter
                && DefenderUtils.isDefender(shooter.getUniqueId())) {
            return shooter.getUniqueId();
        }
        // Projectile (fireball, wind charge) fired by a Defender
        if (e.getDamager() instanceof Projectile proj
                && proj.getShooter() instanceof LivingEntity shooter
                && DefenderUtils.isDefender(shooter.getUniqueId())) {
            return shooter.getUniqueId();
        }
        return null;
    }
}
