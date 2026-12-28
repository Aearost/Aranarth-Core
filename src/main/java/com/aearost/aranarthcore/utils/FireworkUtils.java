package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Provides the decorative fireworks launched for celebrations, which never damage anything they burst beside.
 */
public class FireworkUtils {

    /** Marks a decorative firework so its burst deals no damage. */
    private static final String HARMLESS_METADATA = "newYearFirework";

    /**
     * Launches a decorative firework with a random shape, two random colors and a random fade from the palette.
     *
     * @param location Where the firework is launched from.
     * @param colors The palette to pick from.
     * @param power How long it flies before bursting, where 0 bursts it straight away.
     */
    public static void launchHarmless(Location location, Color[] colors, int power) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        FireworkEffect.Type[] types = FireworkEffect.Type.values();
        Firework firework = location.getWorld().spawn(location, Firework.class);
        FireworkMeta meta = firework.getFireworkMeta();
        FireworkEffect effect = FireworkEffect.builder()
                .with(types[random.nextInt(types.length)])
                .withColor(colors[random.nextInt(colors.length)], colors[random.nextInt(colors.length)])
                .withFade(colors[random.nextInt(colors.length)])
                .trail(random.nextBoolean())
                .flicker(random.nextBoolean())
                .build();
        meta.addEffect(effect);
        meta.setPower(power);
        firework.setFireworkMeta(meta);
        firework.setMetadata(HARMLESS_METADATA, new FixedMetadataValue(AranarthCore.getInstance(), true));
        if (power == 0) {
            firework.detonate();
        }
    }

    /**
     * Checks whether the entity is a decorative firework.
     *
     * @param entity The entity.
     * @return True if it is a firework launched by {@code launchHarmless}.
     */
    public static boolean isHarmless(Entity entity) {
        return entity instanceof Firework && entity.hasMetadata(HARMLESS_METADATA);
    }
}
