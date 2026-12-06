package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Objects;

/**
 * Prevents players from damaging each other in the Resource world.
 */
public class ResourceWorldDamagePrevent {

    public void execute(EntityDamageEvent e) {
        if (Objects.nonNull(e.getDamageSource().getCausingEntity()) && e.getDamageSource().getCausingEntity() instanceof Player attacker) {
            if (e.getEntity() instanceof Player target) {
                if (target.getWorld().getName().startsWith("resource")) {
                    e.setCancelled(true);
                    attacker.sendMessage(ChatUtils.chatMessage(Lang.getFor(attacker, "resource.cannot_attack")));
                }
            }
        }
    }
}
