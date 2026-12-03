package com.aearost.aranarthcore.event.mob;

import com.aearost.aranarthcore.utils.AranarthUtils;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntitySpawnEvent;

import java.util.Random;

/**
 * Spawns Breezes at low chances during the month of Ventivor.
 */
public class VentivorBreezeSpawn {

    /** One in this many eligible natural spawns becomes a Breeze. */
    private static final int BREEZE_CHANCE = 50;

    /**
     * Replaces a natural hostile mob spawn with a Breeze at a low chance.
     *
     * @param e The event.
     */
    public void execute(EntitySpawnEvent e) {
        if (!isMobForBreezeReplacement(e)) {
            return;
        }
        if (new Random().nextInt(BREEZE_CHANCE) != 0) {
            return;
        }

        Location location = e.getLocation().clone();
        e.setCancelled(true);
        location.getWorld().spawnEntity(location, EntityType.BREEZE);
    }

    /**
     * Determines if the mob can be replaced by a Breeze.
     *
     * @param e The event.
     * @return True if the mob can be replaced by a Breeze.
     */
    private boolean isMobForBreezeReplacement(EntitySpawnEvent e) {
        // A spawn already blocked by a protection (e.g. Dominion mob spawning off) must not come back as a Breeze
        if (e.isCancelled()) {
            return false;
        }
        // The Breeze is spawned with a CUSTOM reason that protections let through, so only natural spawns may be replaced
        if (!(e instanceof CreatureSpawnEvent creatureSpawnEvent) || creatureSpawnEvent.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) {
            return false;
        }

        String worldName = e.getLocation().getWorld().getName();
        if (!worldName.equals("world") && !AranarthUtils.isSmpWorld(worldName) && !worldName.equals("resource")) {
            return false;
        }

        EntityType entityType = e.getEntityType();
        return entityType == EntityType.ZOMBIE || entityType == EntityType.SKELETON || entityType == EntityType.SPIDER
                || entityType == EntityType.CREEPER || entityType == EntityType.ENDERMAN;
    }
}
