package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.AquaticArmorUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.ElvenArmorUtils;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Increases damage for various weapons depending on the Aranarthium armor set that is worn.
 */
public class WeaponsExtraDamage {

    private static final Set<EntityType> NETHER_MOBS = Set.of(
            EntityType.BLAZE,
            EntityType.GHAST,
            EntityType.MAGMA_CUBE,
            EntityType.WITHER_SKELETON,
            EntityType.ZOMBIFIED_PIGLIN,
            EntityType.PIGLIN,
            EntityType.PIGLIN_BRUTE,
            EntityType.HOGLIN,
            EntityType.ZOGLIN,
            EntityType.STRIDER
    );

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
                    Random random = new Random();
                    ItemStack weapon = attacker.getInventory().getItemInMainHand();
                    Material weaponType = attacker.getInventory().getItemInMainHand().getType();
                    if (AranarthUtils.isWearingArmorType(attacker, "aquatic")) {
                        // Ranged trident throw
                        if (e.getDamageSource().getDamageType() == DamageType.TRIDENT) {
                            // 2 to 6 hearts of additional damage
                            e.setDamage(e.getDamage() + random.nextInt(6) + 4);
                            playAquaticTridentSound(attacker);
                            AquaticArmorUtils.markTarget(attacker, entity);
                        } else if (e.getDamageSource().getDamageType() == DamageType.PLAYER_ATTACK) {
                            // Melee trident attack
                            if (weaponType == Material.TRIDENT) {
                                e.setDamage(e.getDamage() + random.nextInt(6) + 4);
                                playAquaticTridentSound(attacker);
                                AquaticArmorUtils.markTarget(attacker, entity);
                            }
                        }
                    } else if (AranarthUtils.isWearingArmorType(attacker, "ardent")) {
                        // Sword damage
                        if (e.getDamageSource().getDamageType() == DamageType.PLAYER_ATTACK) {
                            if (weaponType.name().endsWith("_SWORD")) {
                                e.setDamage(e.getDamage() + random.nextInt(6) + 4);
                            }
                        }
                    } else if (AranarthUtils.isWearingArmorType(attacker, "dwarven")) {
                        // Axe and mace damage increase
                        if (e.getDamageSource().getDamageType() == DamageType.PLAYER_ATTACK) {
                            if (weaponType.name().endsWith("_AXE") || weaponType == Material.MACE) {
                                e.setDamage(e.getDamage() + random.nextInt(6) + 4);
                            }
                        }
                    } else if (AranarthUtils.isWearingArmorType(attacker, "elven")) {
                        // Arrow damage increase
                        if (e.getDamageSource().getDamageType() == DamageType.ARROW) {
                            e.setDamage(e.getDamage() + random.nextInt(6) + 4);
                        } else if (e.getDamageSource().getDamageType() == DamageType.SPEAR) {
                            e.setDamage(e.getDamage() + random.nextInt(6) + 4);
                            // Multiplies the whole hit, flat bonus included
                            ElvenArmorUtils.applyVaultingLance(e, attacker);
                        }
                    } else if (AranarthUtils.isWearingArmorType(attacker, "scorched")) {
                        if (e.getDamageSource().getDamageType() == DamageType.PLAYER_ATTACK) {
                            // Bypass fire ticks when in the same or allied/truced Dominion
                            if (entity instanceof Player target) {
                                Dominion targetDominion = DominionUtils.getPlayerDominion(target.getUniqueId());
                                if (Objects.nonNull(targetDominion)) {
                                    Dominion attackerDominion = DominionUtils.getPlayerDominion(attacker.getUniqueId());
                                    if (Objects.nonNull(attackerDominion)) {
                                        if (targetDominion.isSameDominion(attackerDominion)
                                                || targetDominion.isAllied(attackerDominion)
                                                || targetDominion.isTruced(attackerDominion)) {
                                            return;
                                        }
                                    }
                                }
                            }

                            if (entity instanceof ArmorStand armorStand) {
                                return;
                            }

                            // Applies fire ticks for any source of melee damage (skip nether mobs)
                            if (!NETHER_MOBS.contains(entity.getType())) {
                                entity.setFireTicks(60);
                                int arVol = AranarthUtils.getPlayer(attacker.getUniqueId()).getAranarthiumSoundVolume();
                                if (arVol > 0) {
                                    attacker.playSound(attacker.getLocation(), Sound.ITEM_FLINTANDSTEEL_USE, 0.5f * (arVol / 100f), 1.0f);
                                }
                                if (weapon.containsEnchantment(Enchantment.FIRE_ASPECT)) {
                                    // 140 ticks at Fire Aspect I, plus 100 per level above it so over-leveled swords keep scaling
                                    int fireAspectLevel = weapon.getEnchantmentLevel(Enchantment.FIRE_ASPECT);
                                    entity.setFireTicks(140 + 100 * (fireAspectLevel - 1));
                                } else if (weapon.containsEnchantment(Enchantment.FLAME)) {
                                    entity.setFireTicks(160);
                                }
                            }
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

    private void playAquaticTridentSound(Player attacker) {
        int arVol = AranarthUtils.getPlayer(attacker.getUniqueId()).getAranarthiumSoundVolume();
        if (arVol > 0) {
            attacker.playSound(attacker.getLocation(), Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 0.6f * (arVol / 100f), 0.8f);
            attacker.playSound(attacker.getLocation(), Sound.ENTITY_DOLPHIN_AMBIENT, 0.2f * (arVol / 100f), 1.2f);
        }
    }
}
