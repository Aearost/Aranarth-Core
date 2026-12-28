package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.RootDisplayUtils;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/**
 * Represents a plantbending root creeping beneath the ground, drawn as little tufts of Hanging Roots that poke up out
 * of the ground as it passes and sink back down as it recedes.
 */
public class RootStrand {

    /** Points of the path between two tufts. */
    private static final int POINTS_PER_TUFT = 2;
    /** Furthest a tuft sits to either side of the path, in blocks. */
    private static final double TUFT_JITTER = 0.15;
    private static final float MIN_TUFT_SCALE = 0.4f;
    private static final float MAX_TUFT_SCALE = 0.6f;
    /** Least and most the tips of a tuft stick out of the ground, in blocks. */
    private static final float MIN_TUFT_EXPOSURE = 0.05f;
    private static final float MAX_TUFT_EXPOSURE = 0.15f;
    private static final int RISE_TICKS = 4;
    /** Chance that the root is heard ripping through the ground each time it grows new tufts. */
    private static final double RIP_SOUND_CHANCE = 0.4;

    private final World world;
    private final List<double[]> points;
    /** Which players may see the root, or null for everyone. */
    private final Predicate<Player> viewerFilter;
    private final List<Tuft> tufts = new ArrayList<>();
    /** Tufts spawned last time the root grew, still buried until the client has them and they can rise. */
    private final List<Tuft> buriedTufts = new ArrayList<>();

    /**
     * Creates a root along the given path that everyone can see. Nothing is shown until it grows.
     *
     * @param world The world the root is in.
     * @param points The points of the root from its origin outwards, each as {@code {x, y, z}}.
     */
    public RootStrand(World world, List<double[]> points) {
        this(world, points, null);
    }

    /**
     * Creates a root along the given path that only some players can see. Nothing is shown until it grows.
     *
     * @param world The world the root is in.
     * @param points The points of the root from its origin outwards, each as {@code {x, y, z}}.
     * @param viewerFilter Which players may see the root, or null for everyone.
     */
    public RootStrand(World world, List<double[]> points, Predicate<Player> viewerFilter) {
        this.world = world;
        this.points = points;
        this.viewerFilter = viewerFilter;
    }

    /**
     * Grows or shrinks the root so it reaches the given point of its path. New tufts rise out of the ground the next
     * time this is called, so it is meant to be called every tick while the root is shown.
     *
     * @param endIndex The last point of the path the root reaches.
     */
    public void reachTo(int endIndex) {
        if (points.isEmpty()) {
            return;
        }

        for (Tuft tuft : buriedTufts) {
            if (tuft.display.isValid()) {
                tuft.display.setInterpolationDelay(0);
                tuft.display.setInterpolationDuration(RISE_TICKS);
                tuft.display.setTransformation(RootDisplayUtils.getTuftTransformation(tuft.scale, tuft.exposure));
            }
        }
        buriedTufts.clear();

        int clampedEnd = Math.max(0, Math.min(endIndex, points.size() - 1));
        int tuftCount = clampedEnd / POINTS_PER_TUFT + 1;
        Tuft newestTuft = null;
        while (tufts.size() < tuftCount) {
            newestTuft = spawnTuft(points.get(tufts.size() * POINTS_PER_TUFT));
            tufts.add(newestTuft);
            buriedTufts.add(newestTuft);
        }
        // Only some of the new tufts rip through the ground out loud, so several roots creeping at once do not drown each other out
        if (Objects.nonNull(newestTuft) && ThreadLocalRandom.current().nextDouble() < RIP_SOUND_CHANCE) {
            RootDisplayUtils.playRipSound(newestTuft.display.getLocation(), RootDisplayUtils.CREEP_RIP_VOLUME, viewerFilter);
        }
        while (tufts.size() > tuftCount) {
            Tuft tuft = tufts.removeLast();
            buriedTufts.remove(tuft);
            RootDisplayUtils.sinkRoots(List.of(tuft.display));
        }
    }

    private Tuft spawnTuft(double[] point) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        float scale = MIN_TUFT_SCALE + random.nextFloat() * (MAX_TUFT_SCALE - MIN_TUFT_SCALE);
        float exposure = MIN_TUFT_EXPOSURE + random.nextFloat() * (MAX_TUFT_EXPOSURE - MIN_TUFT_EXPOSURE);
        // The path's points sit just above the ground, so the tuft is lowered to the ground's surface
        Location location = new Location(world, point[0] + (random.nextDouble() * 2 - 1) * TUFT_JITTER, point[1] - 0.1,
                point[2] + (random.nextDouble() * 2 - 1) * TUFT_JITTER, random.nextFloat() * 360f, 0f);
        ItemDisplay display = RootDisplayUtils.spawnRoot(location, RootDisplayUtils.getTuftTransformation(scale, 0f), viewerFilter);
        return new Tuft(display, scale, exposure);
    }

    /**
     * Removes every tuft of the root at once.
     */
    public void remove() {
        tufts.forEach(tuft -> tuft.display.remove());
        tufts.clear();
        buriedTufts.clear();
    }

    public int getPointCount() {
        return points.size();
    }

    /**
     * Represents one tuft of the root and how far it rises out of the ground.
     *
     * @param display The tuft's display.
     * @param scale The size of the tuft.
     * @param exposure How far the tuft sticks out of the ground once risen, in blocks.
     */
    private record Tuft(ItemDisplay display, float scale, float exposure) {
    }
}
