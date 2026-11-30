package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.metadata.MetadataValue;

/**
 * Provides the handling that stops mcMMO from modifying bending damage, such as the flat Steel Arm Style bonus that
 * mcMMO adds to every bending hit because ProjectKorra deals it with the caster as the damager.
 */
public class McmmoBendingUtils {

    /** Metadata key that makes mcMMO skip all of its combat processing for a damage event on the entity. */
    private static final String MCMMO_IGNORE_DAMAGE_KEY = "mcMMO: Custom Damage";

    /**
     * Marks the entity so that mcMMO ignores the bending damage event that follows. The mark is removed once that
     * event finishes, and on the next tick at the latest in case no damage event follows.
     *
     * @param entity The entity about to take bending damage.
     */
    public static void ignoreNextDamage(Entity entity) {
        if (isMarked(entity)) {
            return;
        }

        entity.setMetadata(MCMMO_IGNORE_DAMAGE_KEY, new FixedMetadataValue(AranarthCore.getInstance(), true));
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> clear(entity));
    }

    /**
     * Removes the mark placed by {@link #ignoreNextDamage(Entity)}. A mark that mcMMO placed itself is left alone.
     *
     * @param entity The entity to clear.
     */
    public static void clear(Entity entity) {
        if (isMarked(entity)) {
            entity.removeMetadata(MCMMO_IGNORE_DAMAGE_KEY, AranarthCore.getInstance());
        }
    }

    private static boolean isMarked(Entity entity) {
        for (MetadataValue value : entity.getMetadata(MCMMO_IGNORE_DAMAGE_KEY)) {
            if (value.getOwningPlugin() == AranarthCore.getInstance()) {
                return true;
            }
        }
        return false;
    }
}
