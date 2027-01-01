package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.FlyingBisonUtils;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.joml.Vector3f;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of the Flying Bison mount, worn by a Happy Ghast: it paddles its six legs and beats its tail to
 * fly, walks when it is on the ground, and opens its mouth wide to bellow.
 */
public class FlyingBisonBody extends CreatureBody {

    private static final String MODEL_PATH = "creature/flying_bison/";
    /** The Happy Ghast's last seat is on its left, 1.7 blocks out and 4 blocks up. */
    private static final int SEAT_COUNT = 4;
    private static final Vector3f LAST_SEAT = new Vector3f(13.6F, 32, 0);
    private static final float NAME_HEIGHT = 44;

    /** Blocks per tick from which the bison looks like it is flying as fast as it can. */
    private static final double FULL_EFFORT_SPEED = 0.9;
    /** Blocks per tick below which the bison stands still. */
    private static final double STILL_SPEED = 0.02;
    private static final double MAX_LEAN = 8;
    /** Any further and the back of the head would poke through the saddle. */
    private static final double MAX_HEAD_YAW = 14;
    private static final int BELLOW_TICKS = 26;
    private static final int BLINK_TICKS = 5;
    private static final String BLINK_VARIANT = "blink";

    private final Piece head;
    private final Piece jaw;
    private final Piece leftEar;
    private final Piece rightEar;
    private final Piece tail;
    private final Piece tailTip;
    /** The legs from front to back, a left one followed by a right one. */
    private final Piece[] legs = new Piece[6];
    /** How far along the tail beat and the walk are, in radians. */
    private double beat;
    private double walk;
    /** How much the bison is flying instead of standing, from 0 to 1. */
    private double flight = 1;
    private double headYaw;
    private double headPitch;
    private int bellowTicks;
    private int nextBlinkAge = 60;

    /**
     * Creates the body of a Flying Bison.
     *
     * @param mob The Happy Ghast that wears the body.
     */
    public FlyingBisonBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, LAST_SEAT, NAME_HEIGHT);
        addPiece(MODEL_PATH + "body", null, 0, 20, -2);
        head = addPiece(MODEL_PATH + "head", null, 0, 17.9F, 18.1F);
        jaw = addPiece(MODEL_PATH + "jaw", head, 0, 9.1F, 21.3F);
        leftEar = addPiece(MODEL_PATH + "ear_left", head, 11.6F, 19.9F, 22.1F);
        rightEar = addPiece(MODEL_PATH + "ear_right", head, -11.6F, 19.9F, 22.1F);
        tail = addPiece(MODEL_PATH + "tail", null, 0, 21, -21);
        tailTip = addPiece(MODEL_PATH + "tail_tip", tail, 0, 20.6F, -33);

        String[] rows = {"front", "middle", "back"};
        for (int i = 0; i < rows.length; i++) {
            float z = 8 - 11 * i;
            legs[i * 2] = addPiece(MODEL_PATH + "leg_" + rows[i] + "_left", null, 10.2F, 14, z);
            legs[i * 2 + 1] = addPiece(MODEL_PATH + "leg_" + rows[i] + "_right", null, -10.2F, 14, z);
        }
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new FlyingBisonBody(newMob);
    }

    @Override
    protected String getMarkerVariant() {
        return FlyingBisonUtils.MARKER_NAME;
    }

    /**
     * Makes the bison throw its head back and open its mouth.
     */
    public void bellow() {
        bellowTicks = BELLOW_TICKS;
    }

    /**
     * Provides the color of the saddle blanket, which is that of the harness the Happy Ghast wears.
     *
     * @return The color.
     */
    @Override
    protected Color getDyeColor() {
        EntityEquipment equipment = mob.getEquipment();
        if (Objects.isNull(equipment)) {
            return DyeColor.BROWN.getColor();
        }
        try {
            return DyeColor.valueOf(equipment.getItem(EquipmentSlot.BODY).getType().name().replace("_HARNESS", "")).getColor();
        } catch (IllegalArgumentException ignored) {
            // The bison wears no harness
            return DyeColor.BROWN.getColor();
        }
    }

    @Override
    protected float getLean() {
        return (float) Math.clamp(-climbSpeed / FULL_EFFORT_SPEED * MAX_LEAN, -MAX_LEAN, MAX_LEAN);
    }

    /**
     * Moves the legs, tail, head, ears and jaw to match what the bison is doing.
     */
    @Override
    protected void pose() {
        double effort = Math.min(1, speed / FULL_EFFORT_SPEED);
        // A ridden bison that skims the ground still flies
        boolean isOnGround = (!isRidden || FlyingBisonUtils.isWalking(mob.getUniqueId())) && FlyingBisonUtils.isNearGround(mob);
        flight += ((isOnGround ? 0 : 1) - flight) * 0.35;
        beat += POSE_TICKS * (0.1 + 0.16 * effort);
        if (speed > STILL_SPEED) {
            walk += Math.min(speed * 1.5 * POSE_TICKS, 0.9);
        }

        poseLegs(effort);
        poseTail(effort);
        poseHead(effort);
    }

    /**
     * Walks with three legs on the ground at a time, and trails the legs behind the bison in the air.
     */
    private void poseLegs(double effort) {
        double stride = speed > STILL_SPEED ? 22 * Math.min(1, speed / 0.25) : 0;
        for (int i = 0; i < legs.length; i++) {
            int row = i / 2;
            boolean isFirstTripod = (row + i) % 2 == 0;
            double step = Math.sin(walk + (isFirstTripod ? 0 : Math.PI)) * stride;
            double trail = 10 + 38 * effort + Math.sin(beat * 0.5 - row * 0.9 + (i % 2) * 0.5) * 5;
            legs[i].turn(step + (trail - step) * flight, 0, 0);
        }
    }

    /**
     * Beats the tail up and down in the air with its tip trailing behind, and lets it hang and sway on the ground.
     */
    private void poseTail(double effort) {
        double strength = 7 + 13 * effort;
        double sway = Math.sin(age * 0.05) * 6 * (1 - flight);
        tail.turn(-16 * (1 - flight) + (Math.sin(beat) * strength + 3) * flight, sway, 0);
        tailTip.turn(-8 * (1 - flight) + Math.sin(beat - 1) * strength * 1.3 * flight, sway, 0);
    }

    private void poseHead(double effort) {
        double bellowShare = bellowTicks > 0 ? Math.sin(Math.PI * bellowTicks / BELLOW_TICKS) : 0;
        bellowTicks = Math.max(0, bellowTicks - POSE_TICKS);
        // Looks around by itself while nobody rides it
        double wantedYaw = isRidden ? -lookYaw * 0.6 : Math.sin(age * 0.021) * Math.sin(age * 0.0083) * MAX_HEAD_YAW;
        headYaw += (Math.clamp(wantedYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW) - headYaw) * 0.4;
        headPitch += (Math.clamp(lookPitch * 0.25, -10, 12) - headPitch) * 0.4;
        double breath = Math.sin(age * 0.07);
        head.turn(headPitch + breath * 1.2 - 15 * bellowShare, headYaw, 0);
        jaw.turn(1 + breath + 30 * bellowShare, 0, 0);

        double flap = -14 + 14 * effort * flight + Math.sin(beat * 1.3) * (3 + 6 * effort) + 16 * bellowShare;
        double sweep = 26 * effort * flight;
        leftEar.turn(0, sweep, flap);
        rightEar.turn(0, -sweep, -flap);

        if (age >= nextBlinkAge + BLINK_TICKS) {
            nextBlinkAge = age + ThreadLocalRandom.current().nextInt(50, 140);
        }
        head.variant = age >= nextBlinkAge ? BLINK_VARIANT : null;
    }
}
