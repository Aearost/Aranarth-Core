package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.event.mob.PetHurtPrevent;
import com.aearost.aranarthcore.event.player.EssenceResilienceProtect;
import com.aearost.aranarthcore.event.player.HornSeekExtraDamage;
import com.aearost.aranarthcore.event.player.PetAutoEat;
import com.aearost.aranarthcore.event.player.ResourceWorldDamagePrevent;
import com.aearost.aranarthcore.event.player.SpecialArrowDamageEffects;
import com.aearost.aranarthcore.event.player.TippedArrowDamagePrevent;
import com.aearost.aranarthcore.event.player.WeaponsExtraDamage;
import com.aearost.aranarthcore.event.world.FireDamageIncrease;
import com.aearost.aranarthcore.objects.BadgerMoleBody;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ArdentArmorUtils;
import com.aearost.aranarthcore.utils.CreatureBodyUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.FireworkUtils;
import com.aearost.aranarthcore.utils.HookSwordsRelicUtils;
import com.aearost.aranarthcore.utils.ShipUtils;
import com.aearost.aranarthcore.utils.StanceUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

public class EntityDamageEventListener implements Listener {

    public EntityDamageEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Centralizes all logic to be called by an entity being damaged.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent e) {
        // Ships can never be broken, not even by a player in Creative
        if (ShipUtils.isShipPart(e.getEntity())) {
            e.setCancelled(true);
            return;
        }

        new EssenceResilienceProtect().executeFireLava(e);
        AranarthBendingUtils.softenLanding(e);
        if (e.isCancelled()) {
            return;
        }

        // Cancel suffocation for players riding Fang (Roku PastLives form)
        if (e.getEntity() instanceof Player player
                && e.getCause() == EntityDamageEvent.DamageCause.SUFFOCATION
                && player.getVehicle() instanceof EnderDragon dragon
                && dragon.getPersistentDataContainer().has(CustomKeys.FANG_OWNER, PersistentDataType.STRING)) {
            e.setCancelled(true);
            return;
        }

        // The rider of a Badger Mole sits so high that caves and tunnels would suffocate them
        if (e.getEntity() instanceof Player player
                && e.getCause() == EntityDamageEvent.DamageCause.SUFFOCATION
                && Objects.nonNull(player.getVehicle())
                && CreatureBodyUtils.getBody(player.getVehicle()) instanceof BadgerMoleBody) {
            e.setCancelled(true);
            return;
        }

        if (DefenderUtils.isDefender(e.getEntity().getUniqueId())
                && e.getCause() == EntityDamageEvent.DamageCause.FALL) {
            e.setCancelled(true);
            return;
        }

        if (FireworkUtils.isHarmless(e.getDamageSource().getDirectEntity())) {
            e.setCancelled(true);
            return;
        }

        if (e.getDamageSource().getDirectEntity() instanceof Arrow arrow) {
            new TippedArrowDamagePrevent().execute(e);
            new SpecialArrowDamageEffects().execute(e);
        }

        if (e.getEntity() instanceof Tameable tameable && tameable.isTamed()) {
            new PetHurtPrevent().execute(e);
        } else {
            // Do not affect tamed mobs
            new WeaponsExtraDamage().execute(e);
        }

        new HornSeekExtraDamage().execute(e);
        StanceUtils.applyTakenDamage(e);
        new ResourceWorldDamagePrevent().execute(e);

        ArdentArmorUtils.playHurtSound(e);

        if (AranarthUtils.getMonth() == Month.ARDORVOR) {
            new FireDamageIncrease().execute(e);
        }
    }

    /**
     * Handles damage that is certain to be dealt, once every other handler has had its say.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamageMonitor(EntityDamageEvent e) {
        new PetAutoEat().execute(e);
        HookSwordsRelicUtils.handleDamage(e);
        StanceUtils.handleEnduredDamage(e);
    }
}
