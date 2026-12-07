package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.WorldEvent;
import com.aearost.aranarthcore.objects.Boost;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import com.gmail.nossr50.events.experience.McMMOPlayerXpGainEvent;
import com.gmail.nossr50.mcMMO;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.AirAbility;
import com.projectkorra.projectkorra.ability.EarthAbility;
import com.projectkorra.projectkorra.ability.FireAbility;
import com.projectkorra.projectkorra.ability.WaterAbility;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import com.projectkorra.projectkorra.event.AbilityEndEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Handles all logic involving extra effects with server boosts that are not required to be addressed within another event.
 */
public class BoostEffectsListener implements Listener {

    public BoostEffectsListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles the additional mcMMO EXP gain while server boosts are applied.
     */
    @EventHandler
    public void onExpGain(McMMOPlayerXpGainEvent e) {
        String name = e.getPlayer().getLocation().getWorld().getName();
        if (name.startsWith("world") || AranarthUtils.isSmpWorld(name) || name.startsWith("resource")) {
            if (AranarthUtils.getServerBoosts().containsKey(Boost.MINER)) {
                if (e.getSkill() == PrimarySkillType.MINING) {
                    e.setRawXpGained((float) (e.getRawXpGained() * 1.5));
                }
            }
            if (AranarthUtils.getServerBoosts().containsKey(Boost.HARVEST)) {
                if (e.getSkill() == PrimarySkillType.HERBALISM || e.getSkill() == PrimarySkillType.EXCAVATION
                        || e.getSkill() == PrimarySkillType.WOODCUTTING) {
                    e.setRawXpGained((float) (e.getRawXpGained() * 1.5));
                }
            }
            if (AranarthUtils.getServerBoosts().containsKey(Boost.HUNTER)) {
                if (e.getSkill() == PrimarySkillType.SWORDS || e.getSkill() == PrimarySkillType.AXES
                        || e.getSkill() == PrimarySkillType.TRIDENTS || e.getSkill() == PrimarySkillType.MACES
                        || e.getSkill() == PrimarySkillType.ARCHERY || e.getSkill() == PrimarySkillType.CROSSBOWS
                        || e.getSkill() == PrimarySkillType.FISHING || e.getSkill() == PrimarySkillType.SPEARS) {
                    e.setRawXpGained((float) (e.getRawXpGained() * 1.5));
                }
            }
            if (AranarthUtils.getServerBoosts().containsKey(Boost.CHI)) {
                if (e.getSkill() == PrimarySkillType.UNARMED || e.getSkill() == PrimarySkillType.ACROBATICS) {
                    e.setRawXpGained((float) (e.getRawXpGained() * 1.5));
                }
            }
        }
    }

    /**
     * Handles additional functionality relating to breaking blocks while server boosts are applied.
     */
    @EventHandler
    public void onBlockBreak(BlockBreakEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            return;
        }

        if (e.getPlayer().getGameMode() != GameMode.SURVIVAL) {
            return;
        }

        String name = e.getBlock().getLocation().getWorld().getName();
        if (name.startsWith("world") || AranarthUtils.isSmpWorld(name) || name.startsWith("resource")) {
            boolean isEligible = mcMMO.getChunkManager().isEligible(e.getBlock());
            if (isEligible) {
                if (AranarthUtils.getServerBoosts().containsKey(Boost.HARVEST)) {
                    Material type = e.getBlock().getType();
                    Location loc = e.getBlock().getLocation();
                    // Increase drops by 1.5x - use the block's actual loot table drops so blocks
                    // like grass (which drop dirt, not the block itself) are handled correctly.
                    if (AranarthUtils.isHarvestableWithShovel(type) || AranarthUtils.isHarvestableWithAxe(type)) {
                        if (new Random().nextInt(2) == 0) {
                            for (ItemStack drop : e.getBlock().getDrops(e.getPlayer().getInventory().getItemInMainHand())) {
                                loc.getWorld().dropItemNaturally(loc, drop);
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Handles extra mob drops.
     */
    @EventHandler
    public void onEntityDeath(EntityDeathEvent e) {
        if (Objects.nonNull(e.getDamageSource().getCausingEntity())) {
            if (e.getDamageSource().getCausingEntity() instanceof Player) {
                if (!(e.getEntity() instanceof Player)) {
                    if (AranarthUtils.getServerBoosts().containsKey(Boost.HUNTER)) {
                        EntityEquipment equipment = e.getEntity().getEquipment();
                        List<ItemStack> equipmentList = new ArrayList<>();
                        equipmentList.addAll(Arrays.asList(equipment.getArmorContents()));
                        equipmentList.add(equipment.getItemInMainHand());
                        equipmentList.add(equipment.getItemInOffHand());

                        for (ItemStack drop : e.getDrops()) {
                            // Avoid duplication of held items or worn armor
                            if (equipmentList.contains(drop)) {
                                continue;
                            }

                            // Avoids duplication of saddles and armor on mounts
                            if (drop.getType() == Material.SADDLE || drop.getType().name().contains("_ARMOR") || drop.getType() == Material.ARMOR_STAND) {
                                continue;
                            }

                            int rand = new Random().nextInt(2);
                            // 50% chance to double the drop
                            if (rand == 0) {
                                drop.setAmount(drop.getAmount() * 2);
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Handles increasing bending ability damage.
     */
    @EventHandler
    public void onBendAttack(AbilityDamageEntityEvent e) {
        if (Objects.nonNull(e.getAbility().getPlayer())) {
            String name = e.getAbility().getPlayer().getLocation().getWorld().getName();
            if (!AranarthUtils.isSurvivalWorld(name)) {
                return;
            }

            if (AranarthUtils.getServerBoosts().containsKey(Boost.CHI)) {
                e.setDamage(e.getDamage() * 1.5);
            }

            // Elemental world event damage boost
            WorldEvent activeEvent = AranarthUtils.getActiveWorldEvent();
            if (Objects.nonNull(activeEvent) && activeEvent.isElementalEvent()) {
                Ability ability = e.getAbility();
                boolean isMatchingElement = switch (activeEvent) {
                    case SEIKOS_COMET -> ability instanceof FireAbility;
                    case BLUE_MOON_OF_LEIKS -> ability instanceof WaterAbility;
                    case HARMONIC_CONVERGENCE_OF_SACHSI -> ability instanceof AirAbility;
                    case AEAROSTS_METEORITE -> ability instanceof EarthAbility;
                    default -> false;
                };
                if (isMatchingElement) {
                    double multiplier = switch (AranarthUtils.getActiveWorldEventIntensity()) {
                        case 0 -> 1.5;
                        case 2 -> 2.5;
                        default -> 2.0;
                    };
                    e.setDamage(e.getDamage() * multiplier);
                }
            }
        }
    }

    /**
     * Handles decreasing bending ability cooldowns.
     */
    @EventHandler
    public void onAbilityEnd(AbilityEndEvent e) {
        if (Objects.nonNull(e.getAbility().getPlayer())) {
            String name = e.getAbility().getPlayer().getLocation().getWorld().getName();
            if (!AranarthUtils.isSurvivalWorld(name)) {
                return;
            }

            if (AranarthUtils.getServerBoosts().containsKey(Boost.CHI)) {
                Ability ability = e.getAbility();
                Player player = ability.getPlayer();
                String abilityName = ability.getName();
                long halfCooldown = ability.getCooldown() / 2;
                // Delay 1 tick so PK has finished applying its full cooldown before we halve it.
                // Without the delay, PK's addCooldown fires after ours and stacks on top,
                // resulting in 1.5x the normal cooldown instead of 0.5x.
                Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
                    BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
                    if (Objects.nonNull(bendingPlayer)) {
                        bendingPlayer.removeCooldown(abilityName);
                        bendingPlayer.addCooldown(abilityName, halfCooldown);
                    }
                }, 1L);
            }
        }
    }
}
