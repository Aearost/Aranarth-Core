package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.event.mob.BabyZombiePreventVillagerDamage;
import com.aearost.aranarthcore.event.mob.DefenderCombat;
import com.aearost.aranarthcore.event.mob.DefenderFollowAssist;
import com.aearost.aranarthcore.event.player.CombatLog;
import com.aearost.aranarthcore.event.player.FaunivorExtraAttackDamage;
import com.aearost.aranarthcore.event.player.InvisibilityBreakOnDamage;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.BroodmotherUtils;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.DartFrogUtils;
import com.aearost.aranarthcore.utils.DwarvenArmorUtils;
import com.aearost.aranarthcore.utils.ElvenArmorUtils;
import com.aearost.aranarthcore.utils.FlyingBoarUtils;
import com.aearost.aranarthcore.utils.GauntletRelicUtils;
import com.aearost.aranarthcore.utils.GliderRelicUtils;
import com.aearost.aranarthcore.utils.HulklingUtils;
import com.aearost.aranarthcore.utils.KnivesRelicUtils;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.NightstalkerUtils;
import com.aearost.aranarthcore.utils.RelicMissionUtils;
import com.aearost.aranarthcore.utils.RelicPairSwingUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.aearost.aranarthcore.utils.StanceUtils;
import com.aearost.aranarthcore.utils.TurtleDuckUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public class EntityDamageByEntityEventListener implements Listener {

    public EntityDamageByEntityEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Centralizes all logic to be called by an entity being damaged by another entity.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityDamageEntity(EntityDamageByEntityEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.involvesVisitor(e)) {
            return;
        }

        if (!e.getDamager().getWorld().getName().equalsIgnoreCase("arena")) {
            if (e.getEntity() instanceof Villager villager) {
                new BabyZombiePreventVillagerDamage().execute(e);
            }

            if (AranarthUtils.getMonth() == Month.FAUNIVOR) {
                new FaunivorExtraAttackDamage().execute(e);
            }
        }

        new DefenderCombat().execute(e);
        new DefenderFollowAssist().execute(e);

        // Regardless of world
        new InvisibilityBreakOnDamage().execute(e);
        new CombatLog().execute(e);
        // A hit that starts a fight already gets the Shadow form's bonus, which the combat tag starts
        StanceUtils.applyDealtDamage(e);
        RelicMissionUtils.handleProjectileDamage(e);
    }

    /**
     * Handles the logic that must see an entity being damaged by another entity before any other plugin changes it.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityDamageEntityEarly(EntityDamageByEntityEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.involvesVisitor(e)) {
            return;
        }

        // A target stunned by the Equalist Gauntlet cannot attack, which no other handler needs to see
        GauntletRelicUtils.handleStunnedAttack(e);
        if (e.isCancelled()) {
            return;
        }
        CustomMobUtils.preventRapidHit(e);
        if (e.isCancelled()) {
            return;
        }
        CustomMobUtils.strengthenHit(e);
        // Bees never sting an Elven wearer
        ElvenArmorUtils.preventBeeSting(e);
        if (e.isCancelled()) {
            return;
        }
        // A left-click with Kyoshi's Fans or Jet's Hook Swords is a swing of the off-hand twin, which has its own cooldown
        RelicPairSwingUtils.handleAttack(e);
        if (e.isCancelled()) {
            return;
        }
        // A left-click by the Blue Spirit with a sword in each hand is a swing of the off-hand sword, for a share of its damage
        MaskRelicUtils.handleAttack(e);
        if (e.isCancelled()) {
            return;
        }
        // ProjectKorra chiblocks on the hit, so the target's chi must be read before it does
        RelicMissionUtils.watchMeleeChiblock(e);
    }

    /**
     * Handles the logic that must only see an entity being damaged by another entity once the damage is certain to go
     * through.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamageEntityMonitor(EntityDamageByEntityEvent e) {
        KnivesRelicUtils.handleDamageMonitor(e);
        GliderRelicUtils.handleHit(e);
        GauntletRelicUtils.handleHit(e);
        RelicPairSwingUtils.handleHitMonitor(e);
        MaskRelicUtils.handleHitMonitor(e);
        DwarvenArmorUtils.applySmithsStrikes(e);
        DartFrogUtils.handleHit(e);
        TurtleDuckUtils.handleHit(e);
        FlyingBoarUtils.handleHit(e);
        BroodmotherUtils.handleHit(e);
        HulklingUtils.handleHit(e);
        NightstalkerUtils.handleHit(e);
    }
}
