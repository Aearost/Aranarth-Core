package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.RootDisplayUtils;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents a solid plantbending root of a tree's wood, laid piece by piece along a path. Each piece is uneven and
 * turned at random so the root reads as gnarled wood, and it thins from its base to its tip, with knots, thin side roots
 * and, when it hangs in the air, Hanging Roots dangling below it.
 */
public class GnarledRoot {

    /** Distance between two points of the root, in blocks. */
    private static final double SPACING = 0.75;
    /** How much longer each piece is than the stretch it spans, so neighbouring pieces overlap without gaps. */
    private static final float OVERLAP = 1.15f;
    /** How much thicker or thinner than the taper each piece can be, as a fraction of its thickness. */
    private static final float THICKNESS_JITTER = 0.15f;
    /** Chances of a knot bulging at a joint, a side root branching off and Hanging Roots dangling below each piece. */
    private static final double KNOT_CHANCE = 0.35;
    private static final double SIDE_ROOT_CHANCE = 0.3;
    private static final double DANGLE_CHANCE = 0.55;
    /** How much larger a knot is than the root it bulges from. */
    private static final float KNOT_BULGE = 1.3f;
    private static final float SIDE_ROOT_MIN_THICKNESS = 0.12f;
    private static final float SIDE_ROOT_MAX_THICKNESS = 0.2f;
    private static final double SIDE_ROOT_MIN_LENGTH = 0.6;
    private static final double SIDE_ROOT_MAX_LENGTH = 1.1;
    private static final float DANGLE_MIN_SCALE = 0.5f;
    private static final float DANGLE_MAX_SCALE = 0.85f;

    private final World world;
    private final BlockData wood;
    private final float baseThickness;
    private final float tipThickness;
    /** How much thinner each piece is than the one before it, in blocks. */
    private final float taper;
    /** Whether Hanging Roots dangle below the root, which only shows on a root in the air. */
    private final boolean dangling;
    /** Every display of the root from its base outwards, each piece followed by its knot, side root and dangle. */
    private final List<Display> displays = new ArrayList<>();
    private int pieces;
    private Vector lastPoint;

    /**
     * Creates a root with nothing laid yet.
     *
     * @param world The world the root is in.
     * @param wood The wood the root is made of.
     * @param baseThickness How thick the root is at its base, in blocks.
     * @param tipThickness The thinnest the root gets towards its tip, in blocks.
     * @param taper How much thinner each piece is than the one before it, in blocks.
     * @param dangling Whether Hanging Roots dangle below the root.
     */
    public GnarledRoot(World world, BlockData wood, float baseThickness, float tipThickness, float taper, boolean dangling) {
        this.world = world;
        this.wood = wood;
        this.baseThickness = baseThickness;
        this.tipThickness = tipThickness;
        this.taper = taper;
        this.dangling = dangling;
    }

    /**
     * Grows the root towards the given point, laying a piece once the point is far enough from the last one. The first
     * point given is where the root starts.
     *
     * @param point The point the root has reached.
     */
    public void extendTo(Vector point) {
        if (Objects.isNull(lastPoint)) {
            lastPoint = point.clone();
            return;
        }
        if (point.distance(lastPoint) < SPACING) {
            return;
        }

        layPiece(lastPoint, point);
        lastPoint = point.clone();
    }

    /**
     * Lays the last piece of the root up to the given point, however short, so the root ends right where it struck.
     *
     * @param point The point the root ends at.
     */
    public void finishAt(Vector point) {
        if (Objects.isNull(lastPoint) || point.distance(lastPoint) < 0.1) {
            return;
        }

        layPiece(lastPoint, point);
        lastPoint = point.clone();
    }

    /**
     * Lays a piece of the root between two points, sometimes with a knot bulging at its start, a thin root branching
     * off its side and Hanging Roots dangling below it.
     */
    private void layPiece(Vector from, Vector to) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Vector direction = to.clone().subtract(from);
        double length = direction.length();
        Vector middle = from.clone().add(to).multiply(0.5);
        float thickness = getCurrentThickness() * (1 + (random.nextFloat() * 2 - 1) * THICKNESS_JITTER);
        pieces++;

        if (random.nextDouble() < KNOT_CHANCE) {
            Vector knotDirection = direction.clone().add(Vector.getRandom().subtract(new Vector(0.5, 0.5, 0.5)));
            float knotSize = thickness * KNOT_BULGE;
            displays.add(RootDisplayUtils.spawnWoodRoot(from.toLocation(world), wood,
                    RootDisplayUtils.getBeamTransformation(knotDirection, knotSize, knotSize * 0.9f, random.nextFloat() * (float) Math.PI)));
        }

        displays.add(RootDisplayUtils.spawnWoodRoot(middle.toLocation(world), wood, RootDisplayUtils.getBeamTransformation(direction,
                thickness, (float) length * OVERLAP, random.nextFloat() * (float) Math.PI)));

        if (random.nextDouble() < SIDE_ROOT_CHANCE) {
            spawnSideRoot(middle, direction.clone().multiply(1 / length), thickness);
        }
        if (dangling && random.nextDouble() < DANGLE_CHANCE) {
            float scale = DANGLE_MIN_SCALE + random.nextFloat() * (DANGLE_MAX_SCALE - DANGLE_MIN_SCALE);
            // The roots hang from the underside of the piece, somewhere along its length
            Vector along = direction.clone().multiply((random.nextDouble() - 0.5) * 0.8);
            Location dangleLocation = middle.clone().add(along).subtract(new Vector(0, thickness / 2 + scale * 0.45, 0)).toLocation(world);
            dangleLocation.setYaw(random.nextFloat() * 360f);
            displays.add(RootDisplayUtils.spawnRoot(dangleLocation,
                    new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()), null));
        }
    }

    /**
     * Branches a thin root off the side of a piece, angled back towards the root's base and down.
     *
     * @param middle The middle of the piece it branches from.
     * @param axis The direction the piece runs along, normalized.
     * @param thickness How thick the piece is.
     */
    private void spawnSideRoot(Vector middle, Vector axis, float thickness) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Vector reference = Math.abs(axis.getY()) < 0.9 ? new Vector(0, 1, 0) : new Vector(1, 0, 0);
        Vector sideA = axis.getCrossProduct(reference).normalize();
        Vector sideB = sideA.getCrossProduct(axis).normalize();
        double angle = random.nextDouble() * Math.PI * 2;
        Vector outward = sideA.multiply(Math.cos(angle)).add(sideB.multiply(Math.sin(angle)));
        Vector branchDirection = outward.add(axis.clone().multiply(-0.4)).add(new Vector(0, -0.3, 0)).normalize();

        double branchLength = SIDE_ROOT_MIN_LENGTH + random.nextDouble() * (SIDE_ROOT_MAX_LENGTH - SIDE_ROOT_MIN_LENGTH);
        float branchThickness = SIDE_ROOT_MIN_THICKNESS + random.nextFloat() * (SIDE_ROOT_MAX_THICKNESS - SIDE_ROOT_MIN_THICKNESS);
        // The branch starts inside the main root so it looks grown out of it
        Vector branchMiddle = middle.clone().add(branchDirection.clone().multiply(thickness * 0.3 + branchLength / 2));
        displays.add(RootDisplayUtils.spawnWoodRoot(branchMiddle.toLocation(world), wood, RootDisplayUtils.getBeamTransformation(branchDirection,
                branchThickness, (float) branchLength, random.nextFloat() * (float) Math.PI)));
    }

    /**
     * Provides how thick the next piece of the root is, as the root thins from its base out to its tip.
     *
     * @return The thickness, in blocks.
     */
    public float getCurrentThickness() {
        return Math.max(tipThickness, baseThickness - pieces * taper);
    }

    /**
     * Pulls the root back from its tip to its base, each piece shrinking away before it is removed.
     *
     * @param duration How long the whole root takes to retract, in milliseconds.
     */
    public void retract(long duration) {
        retract(0, duration);
    }

    /**
     * Leaves the root standing for a while, then pulls it back from its tip to its base, each piece shrinking away
     * before it is removed.
     *
     * @param delay How long the root stays standing before it retracts, in milliseconds.
     * @param duration How long the whole root takes to retract, in milliseconds.
     */
    public void retract(long delay, long duration) {
        RootDisplayUtils.retractRoots(displays, delay, duration);
        displays.clear();
    }

    /**
     * Shrinks away the oldest displays at the base of the root until it has no more than the given number left, so a
     * root that keeps growing does not pile up displays without end.
     *
     * @param maxDisplays The most displays the root keeps.
     */
    public void trimBase(int maxDisplays) {
        while (displays.size() > maxDisplays) {
            RootDisplayUtils.shrinkAway(displays.removeFirst());
        }
    }

    /**
     * Removes the whole root at once.
     */
    public void remove() {
        displays.forEach(Display::remove);
        displays.clear();
    }

    public Vector getLastPoint() {
        return lastPoint;
    }

    public BlockData getWood() {
        return wood;
    }
}
