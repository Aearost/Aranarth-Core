package com.aearost.aranarthcore.utils;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;

/**
 * Handles how deep the ridden mounts with a custom body lie in the water, as the game would let them stand on it.
 */
public class MountSwimUtils {

    /** Blocks from the feet to the surface close to the shore, from where the game itself lets a mount hop onto land. */
    private static final double SHORE_DRAUGHT = 0.5;
    private static final double MAX_SINK_SPEED = 0.2;
    private static final double MAX_RISE_SPEED = 0.35;
    /** Blocks past the front of the mount where it starts to look for the shore, and how far and often it looks from there. */
    private static final double SHORE_LOOK_START = 0.15;
    private static final int SHORE_LOOK_STEPS = 5;
    private static final double SHORE_LOOK_STEP = 0.8;
    /** Blocks that it looks inside of its own width, and the most between two looks next to each other. */
    private static final double SHOULDER_INSET = 0.15;
    private static final double SHOULDER_STEP = 0.9;

    /**
     * Provides how fast a mount in the water has to rise or sink to swim at the right depth.
     *
     * @param mount The mob under the body.
     * @param heading The direction it swims in, with a length of 1, or 0 if it stays where it is.
     * @param draught The blocks from its feet to the surface while it swims.
     * @return The blocks to rise per tick, which is what it already does if its feet are above the water or it climbs out.
     */
    public static double getVerticalSpeed(LivingEntity mount, Vector heading, double draught) {
        Location location = mount.getLocation();
        double surface = WaterUtils.findSurface(location);
        if (Double.isNaN(surface)) {
            return mount.getVelocity().getY();
        }

        double wantedDraught = draught;
        if (isShoreAhead(location, surface, heading, mount.getWidth() / 2)) {
            if (surface - location.getY() <= SHORE_DRAUGHT) {
                return mount.getVelocity().getY();
            }
            // Always rises, as it would never quite reach the right depth otherwise
            wantedDraught = 0;
        }
        return Math.clamp((surface - wantedDraught - location.getY()) * 0.5, -MAX_SINK_SPEED, MAX_RISE_SPEED);
    }

    private static boolean isShoreAhead(Location location, double surface, Vector heading, double halfWidth) {
        if (heading.isZero()) {
            return false;
        }

        Vector side = new Vector(-heading.getZ(), 0, heading.getX());
        double shoulder = halfWidth - SHOULDER_INSET;
        int looksPerSide = Math.max(1, (int) Math.ceil(shoulder / SHOULDER_STEP - 0.01));
        for (int step = 0; step <= SHORE_LOOK_STEPS; step++) {
            double distance = halfWidth + SHORE_LOOK_START + step * SHORE_LOOK_STEP;
            for (int look = -looksPerSide; look <= looksPerSide; look++) {
                Location ahead = location.clone().add(heading.clone().multiply(distance)).add(side.clone().multiply(shoulder * look / looksPerSide));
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
