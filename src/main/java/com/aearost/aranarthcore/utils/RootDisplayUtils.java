package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Provides the displays that plantbending roots are drawn with: Hanging Roots tufts that poke out of the ground and
 * bind a creature's legs, strands of Hanging Roots, and solid roots of wood.
 */
public class RootDisplayUtils {

    /** Size of a tuft of roots poking out of the ground. */
    public static final float TUFT_SCALE = 0.6f;
    /** Size of the roots once they have wrapped up around a creature's legs. */
    public static final float BIND_SCALE = 0.9f;
    /** How far the tips of a tuft that is only starting to break the ground stick out of it, in blocks. */
    public static final float BURIED_EXPOSURE = 0.12f;
    /** How far the roots wrapped around a creature's legs reach up out of the ground, in blocks. */
    public static final float BIND_EXPOSURE = 0.5f;
    /** How long roots take to spring up around a creature's legs or sink back down, in ticks. */
    public static final int SPRING_TICKS = 3;
    /** How loud roots ripping through the ground are while they creep in as an ability charges. */
    public static final float CREEP_RIP_VOLUME = 0.3f;
    /** Quietest rip that splinters wood, and how loud the splintering is next to the rest of the rip. */
    private static final float SPLINTER_MIN_VOLUME = 0.6f;
    private static final float SPLINTER_VOLUME_SHARE = 0.35f;
    /** How often a retracting root is heard dragging back into the ground, in ticks. */
    private static final int RETRACT_SOUND_INTERVAL = 3;
    /** How long popped up roots stay up before settling back down, and how long they take to settle, in ticks. */
    private static final int POP_HOLD_TICKS = 4;
    private static final int SETTLE_TICKS = 5;
    /** Share of the Hanging Roots texture past its longest tips that is see-through, which sits on top of a flipped tuft. */
    private static final float EMPTY_TEXTURE_SHARE = 5f / 16f;
    private static final int BIND_ROOT_COUNT = 4;
    /** Players further than this from a root that only some may see are not shown it. */
    private static final double VIEWER_RANGE_SQUARED = 64 * 64;
    private static final BlockData ROOT_BLOCK_DATA = Material.HANGING_ROOTS.createBlockData();

    /**
     * Spawns a Hanging Roots display. It is never saved with its chunk, and moves smoothly when it is teleported.
     *
     * @param location Where the display stands. Its yaw turns the roots around.
     * @param transformation The transformation of the roots.
     * @param viewerFilter Which players may see the roots, or null for everyone.
     * @return The display.
     */
    public static ItemDisplay spawnRoot(Location location, Transformation transformation, Predicate<Player> viewerFilter) {
        World world = location.getWorld();
        Block block = location.getBlock();
        Display.Brightness brightness = new Display.Brightness(block.getLightFromBlocks(), block.getLightFromSky());
        ItemDisplay display = world.spawn(location, ItemDisplay.class, spawned -> {
            spawned.setItemStack(new ItemStack(Material.HANGING_ROOTS));
            spawned.setTransformation(transformation);
            spawned.setBrightness(brightness);
            spawned.setTeleportDuration(1);
            spawned.setPersistent(false);
            spawned.setVisibleByDefault(Objects.isNull(viewerFilter));
        });

        if (Objects.nonNull(viewerFilter)) {
            for (Player viewer : world.getPlayers()) {
                if (viewer.getLocation().distanceSquared(location) <= VIEWER_RANGE_SQUARED && viewerFilter.test(viewer)) {
                    viewer.showEntity(AranarthCore.getInstance(), display);
                }
            }
        }
        return display;
    }

    /**
     * Spawns a solid root of wood. It is never saved with its chunk, and moves smoothly when it is teleported.
     *
     * @param location The middle of the root.
     * @param wood The wood the root is made of.
     * @param transformation The transformation of the root, such as from {@link #getBeamTransformation}.
     * @return The display.
     */
    public static BlockDisplay spawnWoodRoot(Location location, BlockData wood, Transformation transformation) {
        Block block = location.getBlock();
        Display.Brightness brightness = new Display.Brightness(block.getLightFromBlocks(), block.getLightFromSky());
        return location.getWorld().spawn(location, BlockDisplay.class, spawned -> {
            spawned.setBlock(wood);
            spawned.setTransformation(transformation);
            spawned.setBrightness(brightness);
            spawned.setTeleportDuration(1);
            spawned.setPersistent(false);
        });
    }

    /**
     * Provides the transformation of a block stretched into a beam centred on the display's location and running along
     * the given direction.
     *
     * @param direction The direction the beam runs along.
     * @param thickness How thick the beam is, in blocks.
     * @param length How long the beam is, in blocks.
     * @return The transformation.
     */
    public static Transformation getBeamTransformation(Vector direction, float thickness, float length) {
        return getBeamTransformation(direction, thickness, length, 0f);
    }

    /**
     * Provides the transformation of a block stretched into a beam centred on the display's location and running along
     * the given direction, turned around its own length so neighbouring beams do not line up.
     *
     * @param direction The direction the beam runs along.
     * @param thickness How thick the beam is, in blocks.
     * @param length How long the beam is, in blocks.
     * @param roll How far the beam is turned around its own length, in radians.
     * @return The transformation.
     */
    public static Transformation getBeamTransformation(Vector direction, float thickness, float length, float roll) {
        Vector3f axis = new Vector3f((float) direction.getX(), (float) direction.getY(), (float) direction.getZ()).normalize();
        Quaternionf rotation = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), axis).rotateY(roll);
        // A block is drawn from its corner, so its middle is moved back onto the display's location
        Vector3f translation = rotation.transform(new Vector3f(-thickness / 2f, -length / 2f, -thickness / 2f));
        return new Transformation(translation, rotation, new Vector3f(thickness, length, thickness), new Quaternionf());
    }

    /**
     * Provides the transformation of a tuft of roots of the given size, flipped so it grows upwards and sunk so only the
     * given height of its roots sticks out of the ground.
     *
     * @param scale The size of the roots.
     * @param exposure How far the tips of the roots stick out above the display's location, in blocks.
     * @return The transformation.
     */
    public static Transformation getTuftTransformation(float scale, float exposure) {
        // The item is centred on its origin, and the see-through top of the flipped texture is sunk along with the rest
        Vector3f translation = new Vector3f(0, exposure - scale / 2f + scale * EMPTY_TEXTURE_SHARE, 0);
        Quaternionf upsideDown = new Quaternionf().rotateZ((float) Math.PI);
        return new Transformation(translation, upsideDown, new Vector3f(scale, scale, scale), new Quaternionf());
    }

    /**
     * Provides the transformation of a strand of roots centred on the display's location, with the tips of the roots
     * pointing along the given direction.
     *
     * @param tipDirection The direction the tips of the roots point in.
     * @param faceNormal The direction the flat face of the roots turns towards, such as up for roots lying on the ground.
     * @param width How wide the strand is, in blocks.
     * @param length How long the strand is from its base to its tips, in blocks.
     * @return The transformation.
     */
    public static Transformation getStrandTransformation(Vector tipDirection, Vector faceNormal, float width, float length) {
        // The roots hang from the top of the item, so the item's down axis is where the tips point
        Vector3f axisY = new Vector3f((float) -tipDirection.getX(), (float) -tipDirection.getY(), (float) -tipDirection.getZ()).normalize();
        Vector3f axisZ = new Vector3f((float) faceNormal.getX(), (float) faceNormal.getY(), (float) faceNormal.getZ());
        axisZ.fma(-axisZ.dot(axisY), axisY);
        if (axisZ.lengthSquared() < 1.0E-4f) {
            // The face cannot turn towards a direction the strand runs along, so any side of it will do
            axisZ.set(Math.abs(axisY.y()) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0));
            axisZ.fma(-axisZ.dot(axisY), axisY);
        }
        axisZ.normalize();
        Vector3f axisX = new Vector3f(axisY).cross(axisZ);

        Quaternionf rotation = new Quaternionf().setFromNormalized(new Matrix3f(axisX, axisY, axisZ));
        return new Transformation(new Vector3f(), rotation, new Vector3f(width, length, width), new Quaternionf());
    }

    /**
     * Springs roots ripping up out of the ground around a creature's legs, holding until the given duration has passed and
     * then sinking back down.
     *
     * @param living The creature whose legs are bound.
     * @param duration How long the roots hold, in milliseconds.
     * @return The roots, which {@link #sinkRoots} can sink sooner.
     */
    public static List<ItemDisplay> bindLegs(LivingEntity living, long duration) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location feet = living.getLocation();
        double spread = living.getWidth() / 2 + 0.1;
        List<ItemDisplay> roots = new ArrayList<>();
        for (int i = 0; i < BIND_ROOT_COUNT; i++) {
            double angle = 2 * Math.PI * i / BIND_ROOT_COUNT + (random.nextDouble() - 0.5) * 0.8;
            Location location = new Location(feet.getWorld(), feet.getX() + Math.cos(angle) * spread, feet.getY(),
                    feet.getZ() + Math.sin(angle) * spread, random.nextFloat() * 360f, 0f);
            roots.add(spawnRoot(location, getTuftTransformation(TUFT_SCALE, BURIED_EXPOSURE), null));
        }

        riseThenSink(roots, getTuftTransformation(BIND_SCALE, BIND_EXPOSURE), duration);
        spawnRootBits(feet.clone().add(0, 0.2, 0), 12, 0.35);
        playRipSound(feet, 1.0f);
        return roots;
    }

    /**
     * Raises roots to their risen transformation and sinks them back down once the given duration has passed.
     */
    private static void riseThenSink(List<ItemDisplay> roots, Transformation risen, long duration) {
        // The roots need a tick on the client before they can grow, or they would appear fully grown
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> moveSmoothly(roots, risen, SPRING_TICKS), 1L);
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> sinkRoots(roots), Math.max(2L, duration / 50));
    }

    /**
     * Pops freshly spawned tufts up out of the ground and settles them back down to their resting height, so they catch
     * the eye as they appear. The tufts should be spawned fully sunk.
     *
     * @param roots The tufts.
     * @param scale The size of the tufts.
     * @param popExposure How far the tips of the tufts pop up out of the ground, in blocks.
     * @param restExposure How far the tips of the tufts stick out once settled, in blocks.
     * @param shouldSettle Whether the tufts may still settle, as something else may have moved them in the meantime.
     */
    public static void popAndSettle(List<? extends Display> roots, float scale, float popExposure, float restExposure, BooleanSupplier shouldSettle) {
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> moveSmoothly(roots, getTuftTransformation(scale, popExposure),
                SPRING_TICKS), 1L);
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (shouldSettle.getAsBoolean()) {
                moveSmoothly(roots, getTuftTransformation(scale, restExposure), SETTLE_TICKS);
            }
        }, 1L + SPRING_TICKS + POP_HOLD_TICKS);
    }

    /**
     * Moves roots that still exist to the given transformation over the given number of ticks.
     */
    private static void moveSmoothly(List<? extends Display> roots, Transformation transformation, int ticks) {
        for (Display root : roots) {
            if (root.isValid()) {
                root.setInterpolationDelay(0);
                root.setInterpolationDuration(ticks);
                root.setTransformation(transformation);
            }
        }
    }

    /**
     * Sinks roots back into the ground and removes them once they are gone. Roots already removed are skipped.
     *
     * @param roots The roots.
     */
    public static void sinkRoots(List<ItemDisplay> roots) {
        List<ItemDisplay> sinking = new ArrayList<>();
        for (ItemDisplay root : roots) {
            if (!root.isValid()) {
                continue;
            }
            root.setInterpolationDelay(0);
            root.setInterpolationDuration(SPRING_TICKS);
            root.setTransformation(getTuftTransformation(TUFT_SCALE, 0f));
            sinking.add(root);
        }
        if (sinking.isEmpty()) {
            return;
        }

        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> sinking.forEach(ItemDisplay::remove), SPRING_TICKS + 1L);
    }

    /**
     * Pulls roots back one after another from the last to the first, each shrinking away before it is removed, so a
     * root laid along a path retracts back to where it started. The roots are heard dragging back into the ground as
     * they go.
     *
     * @param roots The roots, from where they started to their tip.
     * @param delay How long the roots stay as they are before they start to retract, in milliseconds.
     * @param duration How long the whole root takes to retract, in milliseconds.
     */
    public static void retractRoots(List<? extends Display> roots, long delay, long duration) {
        List<Display> remaining = new ArrayList<>(roots);
        if (remaining.isEmpty()) {
            return;
        }

        long ticks = Math.max(1L, duration / 50);
        int perTick = (int) Math.ceil((double) remaining.size() / ticks);
        new BukkitRunnable() {
            private int elapsedTicks;

            @Override
            public void run() {
                Display retracting = null;
                for (int i = 0; i < perTick && !remaining.isEmpty(); i++) {
                    retracting = remaining.removeLast();
                    shrinkAway(retracting);
                }
                if (Objects.nonNull(retracting) && retracting.isValid() && elapsedTicks % RETRACT_SOUND_INTERVAL == 0) {
                    playRetractSound(retracting.getLocation());
                }
                elapsedTicks++;
                if (remaining.isEmpty()) {
                    cancel();
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), Math.max(0L, delay / 50), 1L);
    }

    private static void playRetractSound(Location location) {
        float pitchShift = ThreadLocalRandom.current().nextFloat() * 0.2f;
        World world = location.getWorld();
        world.playSound(location, Sound.BLOCK_ROOTED_DIRT_PLACE, 0.7f, 0.6f + pitchShift);
        world.playSound(location, Sound.BLOCK_HANGING_ROOTS_BREAK, 0.5f, 0.5f + pitchShift);
    }

    /**
     * Shrinks a root away to nothing and then removes it.
     *
     * @param root The root.
     */
    public static void shrinkAway(Display root) {
        if (!root.isValid()) {
            return;
        }

        Transformation current = root.getTransformation();
        root.setInterpolationDelay(0);
        root.setInterpolationDuration(SPRING_TICKS);
        // The roots shrink into their middle, to almost nothing as a scale of exactly zero cannot be drawn
        root.setTransformation(new Transformation(new Vector3f(), current.getLeftRotation(), new Vector3f(0.001f), current.getRightRotation()));
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), root::remove, SPRING_TICKS + 1L);
    }

    /**
     * Scatters broken bits of root, for the moment roots strike or tear out of the ground.
     *
     * @param location Where the bits scatter from.
     * @param count How many bits scatter.
     * @param spread How far the bits scatter, in blocks.
     */
    public static void spawnRootBits(Location location, int count, double spread) {
        AranarthBendingUtils.spawnParticle(location.getWorld(), Particle.BLOCK, location, count, spread, spread / 2, spread, 0, ROOT_BLOCK_DATA);
    }

    /**
     * Plays roots ripping up out of the ground for everyone nearby: earth tearing open, roots snapping free and wood
     * splintering.
     *
     * @param location Where the roots break the ground.
     * @param volume How loud the rip is, from {@link #CREEP_RIP_VOLUME} for roots creeping in to 1 for roots bursting out.
     */
    public static void playRipSound(Location location, float volume) {
        playRipSound(location, volume, null);
    }

    /**
     * Plays roots ripping up out of the ground, heard only by the given players: earth tearing open, roots snapping
     * free and wood splintering.
     *
     * @param location Where the roots break the ground.
     * @param volume How loud the rip is, from {@link #CREEP_RIP_VOLUME} for roots creeping in to 1 for roots bursting out.
     * @param listenerFilter Which players hear the rip, or null for everyone.
     */
    public static void playRipSound(Location location, float volume, Predicate<Player> listenerFilter) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        float pitchShift = random.nextFloat() * 0.15f;
        playSound(location, Sound.BLOCK_ROOTED_DIRT_BREAK, volume, 0.5f + pitchShift, listenerFilter);
        playSound(location, Sound.BLOCK_HANGING_ROOTS_BREAK, volume, 0.6f + pitchShift, listenerFilter);
        // The splintering only cracks through once the roots burst out with some force
        if (volume >= SPLINTER_MIN_VOLUME) {
            playSound(location, Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, volume * SPLINTER_VOLUME_SHARE, 1.3f + pitchShift, listenerFilter);
        }
    }

    /**
     * Plays a sound at the location, heard only by the given players when a filter is given.
     *
     * @param location Where the sound plays.
     * @param sound The sound.
     * @param volume How loud the sound is.
     * @param pitch The pitch of the sound.
     * @param listenerFilter Which players hear the sound, or null for everyone.
     */
    public static void playSound(Location location, Sound sound, float volume, float pitch, Predicate<Player> listenerFilter) {
        World world = location.getWorld();
        if (Objects.isNull(listenerFilter)) {
            world.playSound(location, sound, volume, pitch);
            return;
        }

        for (Player listener : world.getPlayers()) {
            if (listener.getLocation().distanceSquared(location) <= VIEWER_RANGE_SQUARED && listenerFilter.test(listener)) {
                listener.playSound(location, sound, volume, pitch);
            }
        }
    }
}
