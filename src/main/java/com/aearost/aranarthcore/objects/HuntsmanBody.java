package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.CreatureBodyUtils;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.HuntsmanUtils;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.joml.Vector3f;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of a Huntsman, worn by a skeleton: it walks with its bone bow lowered, lifts it to draw one
 * or three arrows, sits on whatever it rides, and falls on its side when it dies.
 */
public class HuntsmanBody extends CreatureBody {

    private static final String MODEL_PATH = "creature/huntsman/";
    private static final int SEAT_COUNT = 1;
    /** The only seat of the skeleton, which is as high as its hitbox at 1.25 times its size. */
    private static final Vector3f SEAT = new Vector3f(0, 19.9F, 0);
    private static final float NAME_HEIGHT = 25;

    /** The variants of the bow and of the right hand, of which the usual ones are drawn and hold three arrows. */
    private static final String LOOSE = "loose";
    private static final String ONE_ARROW = "one";
    private static final String NO_ARROWS = "none";

    /** How far the legs turn in their swing per block it walks. */
    private static final double SWING_PER_BLOCK = 2.4;
    /** The steps after which its bones rattle, which is about every two seconds while it runs. */
    private static final int STEPS_PER_RATTLE = 5;
    /** The furthest the legs can swing between two poses while it still looks like walking. */
    private static final double MAX_SWING = 1.5;
    private static final double STILL_SPEED = 0.01;
    private static final double STRIDE = 32;
    private static final double MAX_HEAD_YAW = 50;
    /** How far the upper body of a rider turns to its target, as its legs stay around what it rides. */
    private static final double MAX_WAIST_YAW = 60;

    /** Where its hips are on the back of a Broodmother, compared to standing in her place. */
    private static final float RIDING_HEIGHT = 3.2F;
    private static final float RIDING_FORWARD = 0.9F;
    private static final float DEATH_LIFT = 2.6F;

    private final Piece body;
    private final Piece head;
    private final Piece leftArm;
    private final Piece bow;
    private final Piece rightArm;
    private final Piece hand;
    private final Piece leftThigh;
    private final Piece leftShin;
    private final Piece rightThigh;
    private final Piece rightShin;
    /** Keeps several of them from moving in step. */
    private final int ageOffset = ThreadLocalRandom.current().nextInt(10000);
    /** The age until which it holds three arrows ready. */
    private int volleyUntil;
    private boolean wasAiming;
    private double walk;
    private int stepsSinceRattle;
    private double walkShare;
    private double headYaw;
    private double headPitch;
    private double waistYaw;
    /** How far the bow is lifted, from 0 to 1. */
    private double aimShare;
    /** How hard the last shot still pushes it back, from 1 to 0. */
    private double recoil;

    /**
     * Creates the body of a Huntsman.
     *
     * @param mob The skeleton that wears the body.
     */
    public HuntsmanBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, SEAT, NAME_HEIGHT);
        body = addPiece(MODEL_PATH + "body", null, 0, 8.66F, -0.61F);
        head = addPiece(MODEL_PATH + "head", body, 0, 17.06F, 1.04F);
        leftArm = addPiece(MODEL_PATH + "arm_left", body, 3.64F, 16.19F, 0);
        bow = addPiece(MODEL_PATH + "bow", leftArm, 4.16F, 12.47F, 2.08F);
        rightArm = addPiece(MODEL_PATH + "arm_right", body, -3.64F, 16.19F, 0);
        hand = addPiece(MODEL_PATH + "arrows", rightArm, -5.02F, 13.51F, 0.65F);
        leftThigh = addPiece(MODEL_PATH + "thigh_left", null, 1.04F, 8.57F, -0.35F);
        leftShin = addPiece(MODEL_PATH + "shin_left", leftThigh, 1.47F, 4.94F, 1.13F);
        rightThigh = addPiece(MODEL_PATH + "thigh_right", null, -1.04F, 8.57F, -0.35F);
        rightShin = addPiece(MODEL_PATH + "shin_right", rightThigh, -1.47F, 4.94F, 1.13F);
    }

    /**
     * Lifts the bow with three arrows on it.
     *
     * @param ticks The ticks until it shoots them.
     */
    public void drawVolley(int ticks) {
        volleyUntil = age + ticks;
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new HuntsmanBody(newMob);
    }

    @Override
    protected boolean canTurnHead() {
        return true;
    }

    @Override
    protected String getMarkerVariant() {
        return HuntsmanUtils.MARKER_NAME;
    }

    @Override
    public boolean hidesEquipment() {
        return true;
    }

    @Override
    protected float getDeathLift(float share) {
        return DEATH_LIFT * share;
    }

    /**
     * Moves its legs, turns it to its target, and lifts, draws or lowers its bow.
     */
    @Override
    protected void pose() {
        boolean isDead = mob.isDead();
        boolean isRiding = !isDead && mob.isInsideVehicle();
        BroodmotherBody mother = isRiding ? findBroodmother(mob.getVehicle()) : null;
        setHost(mother);

        boolean hasVolley = age < volleyUntil && !isDead;
        boolean isAiming = hasVolley || mob.isHandRaised() && !isDead;
        recoil = wasAiming && !isAiming && !isDead ? 1 : Math.max(0, recoil - 0.4);
        wasAiming = isAiming;
        aimShare += ((isAiming || recoil > 0 ? 1 : 0) - aimShare) * (isAiming ? 0.65 : 0.45);
        boolean isDrawn = isAiming && aimShare > 0.6;
        bow.variant = isDrawn ? null : LOOSE;
        hand.variant = !isDrawn ? NO_ARROWS : hasVolley ? null : ONE_ARROW;

        boolean isMoving = speed > STILL_SPEED && !isDead && !isRiding;
        walk += isMoving ? Math.min(speed * SWING_PER_BLOCK * POSE_TICKS, MAX_SWING) : 0;
        if (playStep(walk, Sound.ENTITY_SKELETON_STEP, 0.5F, 0.75F) && ++stepsSinceRattle >= STEPS_PER_RATTLE) {
            stepsSinceRattle = 0;
            CustomMobUtils.playSound(mob.getLocation(), Sound.ENTITY_SKELETON_AMBIENT, 0.6F, 0.7F);
        }
        walkShare += ((isMoving ? 1 : 0) - walkShare) * 0.6;
        poseUpperBody(isRiding, isDead);

        poseLeg(1, isRiding, leftThigh, leftShin);
        poseLeg(-1, isRiding, rightThigh, rightShin);
        float height = Objects.isNull(mother) ? 0 : RIDING_HEIGHT;
        float forward = Objects.isNull(mother) ? 0 : RIDING_FORWARD;
        body.offset.set(0, height + (float) (Math.abs(Math.cos(walk)) * 0.35 * walkShare), forward);
        leftThigh.offset.set(0, height, forward);
        rightThigh.offset.set(leftThigh.offset);
    }

    private static BroodmotherBody findBroodmother(Entity vehicle) {
        return !vehicle.isDead() && CreatureBodyUtils.getBody(vehicle) instanceof BroodmotherBody mother ? mother : null;
    }

    private void poseUpperBody(boolean isRiding, boolean isDead) {
        double breath = isDead ? 0 : Math.sin((age + ageOffset) * 0.07);
        double swing = Math.sin(walk) * walkShare;
        double lowered = 1 - aimShare;

        // A rider turns at its waist, so that its bow points where it looks
        double wantedWaistYaw = isRiding ? Math.clamp(-lookYaw, -MAX_WAIST_YAW, MAX_WAIST_YAW) * aimShare : 0;
        waistYaw += (wantedWaistYaw - waistYaw) * 0.6;
        body.turn(breath * 0.8 + walkShare * 5 - recoil * 5, waistYaw + swing * 4, 0);
        headYaw += (Math.clamp(-lookYaw - waistYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW) - headYaw) * 0.6;
        headPitch += (Math.clamp(lookPitch, -40, 40) - headPitch) * 0.7;
        head.turn(headPitch - walkShare * 4 - breath * 0.5, headYaw, 0);

        // The model itself has the bow drawn, so every turn fades out while it aims
        double aim = Math.clamp(lookPitch, -40, 40) * aimShare;
        double seated = isRiding ? lowered : 0;
        double tremble = aimShare > 0.9 ? Math.sin(age * 2.1) * 0.5 : 0;
        leftArm.turn(aim + lowered * (24 - swing * 20 + breath * 1.5) - seated * 14 + tremble, 0, lowered * 6);
        bow.turn(lowered * 48 - seated * 30, lowered * 12, 0);
        rightArm.turn(aim + lowered * (12 + swing * 22 - breath * 1.5) - seated * 20 + recoil * 16, 0, lowered * -14);
        hand.turn(lowered * 38 - seated * 8, lowered * -48 - recoil * 24, 0);
    }

    private void poseLeg(int side, boolean isRiding, Piece thigh, Piece shin) {
        if (isRiding) {
            thigh.turn(-58, side * 50, 0);
            shin.turn(62, 0, 0);
            return;
        }

        double phase = walk + (side > 0 ? 0 : Math.PI);
        double lift = Math.max(0, Math.cos(phase)) * walkShare;
        thigh.turn(-Math.sin(phase) * walkShare * STRIDE - lift * 10, 0, 0);
        shin.turn(lift * 38, 0, 0);
    }
}
