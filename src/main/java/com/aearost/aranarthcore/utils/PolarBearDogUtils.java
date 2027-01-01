package com.aearost.aranarthcore.utils;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;

/**
 * Handles how deep a ridden Polar Bear Dog lies in the water.
 */
public class PolarBearDogUtils {

    /** The frog variant of its minimap marker, and the name of its icon. */
    public static final String MARKER_NAME = "polar_bear_dog";

    /** Blocks from its feet to the surface while it swims, which leaves its back and its rider dry. */
    private static final double SWIM_DRAUGHT = 1.4;
    /** The same close to the shore, from where the game itself lets it hop onto land. */
    private static final double SHORE_DRAUGHT = 0.5;
    private static final double MAX_SINK_SPEED = 0.2;
    private static final double MAX_RISE_SPEED = 0.35;
    /** Blocks ahead of its middle where it looks for the shore, and to either side of that, which is just inside its shoulders. */
    private static final double SHORE_LOOK_START = 1.2;
    private static final double SHORE_LOOK_END = 5.2;
    private static final double SHORE_LOOK_STEP = 0.8;
    private static final double SHOULDER_WIDTH = 0.9;

    /**
     * Provides how fast a Polar Bear Dog in the water has to rise or sink to swim at the right depth.
     *
     * @param mount The polar bear under the body.
     * @param heading The direction it swims in, with a length of 1, or 0 if it stays where it is.
     * @return The blocks to rise per tick, which is what it already does if its feet are above the water or it climbs out.
     */
    public static double getVerticalSpeed(LivingEntity mount, Vector heading) {
        Location location = mount.getLocation();
        double surface = WaterUtils.findSurface(location);
        if (Double.isNaN(surface)) {
            return mount.getVelocity().getY();
        }
        double draught = SWIM_DRAUGHT;
        if (isShoreAhead(location, surface, heading)) {
            if (surface - location.getY() <= SHORE_DRAUGHT) {
                return mount.getVelocity().getY();
            }
            // Always rises, as it would never quite reach the right depth otherwise
            draught = 0;
        }
        return Math.clamp((surface - draught - location.getY()) * 0.5, -MAX_SINK_SPEED, MAX_RISE_SPEED);
    }

    private static boolean isShoreAhead(Location location, double surface, Vector heading) {
        if (heading.isZero()) {
            return false;
        }

        Vector side = new Vector(-heading.getZ(), 0, heading.getX());
        for (double distance = SHORE_LOOK_START; distance <= SHORE_LOOK_END; distance += SHORE_LOOK_STEP) {
            for (double offset = -SHOULDER_WIDTH; offset <= SHOULDER_WIDTH; offset += SHOULDER_WIDTH) {
                Location ahead = location.clone().add(heading.clone().multiply(distance)).add(side.clone().multiply(offset));
                ahead.setY(surface - 0.05);
                Block waterline = ahead.getBlock();
                // Lily pads and ice lie on top of the water
                if (!waterline.isPassable() || !waterline.getRelative(0, 1, 0).isPassable()) {
                    return true;
                }
            }
        }
        return false;
    }
}
