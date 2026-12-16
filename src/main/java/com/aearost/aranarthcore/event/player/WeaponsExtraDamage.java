package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AquaticArmorUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ArdentArmorUtils;
import com.aearost.aranarthcore.utils.DwarvenArmorUtils;
import com.aearost.aranarthcore.utils.ElvenArmorUtils;
import com.aearost.aranarthcore.utils.ScorchedArmorUtils;
import org.bukkit.OfflinePlayer;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Increases damage for various weapons depending on the Aranarthium armor set that is worn.
 */
public class WeaponsExtraDamage {

    public void execute(EntityDamageEvent e) {
        Entity entity = e.getEntity();
        if (isPlayerCausedDamage(e)) {
            if (Objects.nonNull(e.getDamageSource().getCausingEntity())) {
                if (e.getDamageSource().getCausingEntity() instanceof Player attacker) {
                    // Skip extra damage effects on tamed pets when the attacker is the owner and pethurt is disabled
                    if (entity instanceof Tameable tameable && tameable.isTamed()) {
                        if (tameable.getOwner() instanceof OfflinePlayer owner) {
                            if (owner.getUniqueId().equals(attacker.getUniqueId())) {
                                AranarthPlayer aranarthAttacker = AranarthUtils.getPlayer(attacker.getUniqueId());
                                if (!aranarthAttacker.isHurtingOwnPets()) {
                                    return;
                                }
                            }
                        }
                    }
                    ItemStack weapon = attacker.getInventory().getItemInMainHand();
                    if (AquaticArmorUtils.isWearer(attacker)) {
                        AquaticArmorUtils.applyTridentDamage(e, attacker);
                    } else if (ArdentArmorUtils.isWearer(attacker)) {
                        ArdentArmorUtils.applyWeaponDamage(e, attacker);
                    } else if (DwarvenArmorUtils.isWearer(attacker)) {
                        DwarvenArmorUtils.applyWeaponDamage(e, attacker);
                    } else if (ElvenArmorUtils.isWearer(attacker)) {
                        ElvenArmorUtils.applyWeaponDamage(e, attacker);
                    } else if (ScorchedArmorUtils.isWearer(attacker)) {
                        // An ally or an armor stand also skips the essence below
                        if (ScorchedArmorUtils.applyFireStrike(e, attacker)) {
                            return;
                        }
                    }

                    // If there's an essence
                    String essenceType = AranarthUtils.getEssenceType(weapon);
                    if (Objects.nonNull(essenceType)) {
                        int level = AranarthUtils.getEssenceLevel(weapon);
                        if (essenceType.equals("essence_lifesteal")) {
                            // Undead mobs have no life to steal
                            DamageType damageType = e.getDamageSource().getDamageType();
                            if ((damageType == DamageType.PLAYER_ATTACK || damageType == DamageType.SPEAR)
                                    && !Tag.ENTITY_TYPES_UNDEAD.isTagged(entity.getType())) {
                                double healAmount = 0;
                                if (level == 1) {
                                    healAmount = e.getDamage() * 0.15;
                                } else if (level == 2) {
                                    healAmount = e.getDamage() * 0.3;
                                } else if (level == 3) {
                                    healAmount = e.getDamage() * 0.5;
                                }
                                Player player = (Player) e.getDamageSource().getCausingEntity();
                                double maxHealth = player.getAttribute(Attribute.MAX_HEALTH).getValue();
                                if ((player.getHealth() + healAmount) <= maxHealth) {
                                    player.setHealth(player.getHealth() + healAmount);
                                } else {
                                    player.setHealth(maxHealth);
                                }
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
}
