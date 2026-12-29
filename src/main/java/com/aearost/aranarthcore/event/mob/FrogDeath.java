package com.aearost.aranarthcore.event.mob;

import org.bukkit.Material;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the extra drops when a Frog is killed.
 */
public class FrogDeath {

    /** One in this many Frogs killed by a player drops a slimeball. */
    private static final int SLIMEBALL_CHANCE = 4;

    /**
     * Drops a slimeball at a low chance when a player kills a Frog.
     *
     * @param e The event.
     */
    public void execute(EntityDeathEvent e) {
        if (Objects.isNull(e.getEntity().getKiller()) || ThreadLocalRandom.current().nextInt(SLIMEBALL_CHANCE) != 0) {
            return;
        }

        e.getDrops().add(new ItemStack(Material.SLIME_BALL));
    }
}
