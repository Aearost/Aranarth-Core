package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.utils.SpecialArrowUtils;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.persistence.PersistentDataType;

import static com.aearost.aranarthcore.objects.CustomKeys.ARROW;

/**
 * Applies the bonus damage of Aranarth arrow types, and prevents Grapple arrows from dealing damage.
 */
public class SpecialArrowDamageEffects {

    /**
     * Adjusts the damage of an arrow hit based on the Aranarth arrow type it carries.
     *
     * @param e The event.
     */
    public void execute(EntityDamageEvent e) {
        if (!(e.getDamageSource().getDirectEntity() instanceof Arrow arrow)) {
            return;
        }
        if (e.getDamageSource().getDamageType() != DamageType.ARROW || !arrow.getPersistentDataContainer().has(ARROW)) {
            return;
        }

        String arrowType = arrow.getPersistentDataContainer().get(ARROW, PersistentDataType.STRING);
        if ("grapple".equals(arrowType)) {
            e.setCancelled(true);
            return;
        }
        e.setDamage(SpecialArrowUtils.applyArrowTypeDamage(arrowType, e.getEntity(), e.getDamage()));
    }
}
