package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.HulklingUtils;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of a Hulkling, worn by a zombie: it stands on its knuckles, hauls out an arm when somebody
 * comes close and swings it around, leaps with both fists ahead, smashes the ground, and falls on its side when it dies.
 */
public class HulklingBody extends CreatureBody {

    private static final String MODEL_PATH = "creature/hulkling/";
    private static final int SEAT_COUNT = 1;
    /**
     * What clients see it as. A zombie is far thinner than this body, and a cow of the same height is as wide as its
     * chest, so that players can hit it there.
     */
    private static final StandIn STAND_IN = new StandIn(EntityTypes.COW, 1.7 * 1.95 / 1.4);
    /** The width of the cow in blocks. */
    private static final double HIT_WIDTH = 0.9 * STAND_IN.scale();
    /** The only seat of the cow, which is 1.36875 blocks up at its normal size. */
    private static final Vector3f SEAT = new Vector3f(0, (float) (1.36875 * 8 * STAND_IN.scale()), 0);
    private static final float NAME_HEIGHT = 31;
    private static final float DEATH_LIFT = 15.5F;

    /** How far the legs turn in their swing per block it walks. */
    private static final double SWING_PER_BLOCK = 2.6;
    /** The furthest the legs can swing between two poses while it still looks like walking. */
    private static final double MAX_SWING = 1.5;
    private static final double STILL_SPEED = 0.01;
    private static final double STRIDE = 27;
    private static final double MAX_HEAD_YAW = 45;
    private static final int SWING_TICKS = 9;
    /** Ticks its fists stay in the ground. */
    private static final int LANDED_TICKS = 14;
    private static final int LEAP_TICKS = 16;

    private final Joint body;
    private final Joint head;
    private final Joint[] arms = new Joint[2];
    private final Joint[] fists = new Joint[2];
    private final Joint[] legs = new Joint[2];
    /** Keeps several of them from moving in step. */
    private final int ageOffset = ThreadLocalRandom.current().nextInt(10000);
    /** The ages until which it swings its arm, rears up, leaps and leans on its fists after they hit the ground. */
    private int swingUntil;
    private int rearUntil;
    private int crouchUntil;
    private int leapUntil;
    private int landedUntil;
    /** The arm of its next swing, 0 for the left one and 1 for the right one. */
    private int swingArm;
    private double walk;
    private double walkShare;

    /**
     * Creates the body of a Hulkling.
     *
     * @param mob The zombie that wears the body.
     */
    public HulklingBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, SEAT, NAME_HEIGHT);
        Piece bodyPiece = addPiece(MODEL_PATH + "body", null, 0, 10.85F, -0.43F);
        body = new Joint(bodyPiece);
        head = new Joint(addPiece(MODEL_PATH + "head", bodyPiece, 0, 22.43F, 4.63F));
        for (int i = 0; i < 2; i++) {
            String side = i == 0 ? "_left" : "_right";
            int sign = i == 0 ? 1 : -1;
            Piece arm = addPiece(MODEL_PATH + "arm" + side, bodyPiece, sign * 9.4F, 21.99F, 0.43F);
            arms[i] = new Joint(arm);
            fists[i] = new Joint(addPiece(MODEL_PATH + "fist" + side, arm, sign * 13.17F, 13.02F, 2.6F));
            legs[i] = new Joint(addPiece(MODEL_PATH + "leg" + side, null, sign * 3.33F, 8.68F, -0.29F));
        }
    }

    /**
     * Swings its arm around, the other one than last time.
     */
    public void swing() {
        if (age >= swingUntil) {
            swingArm = 1 - swingArm;
        }
        swingUntil = age + SWING_TICKS;
    }

    /**
     * Lifts both fists over its head and then smashes them into the ground.
     *
     * @param ticks The ticks until they hit the ground.
     */
    public void smash(int ticks) {
        rearUntil = age + ticks;
        landedUntil = rearUntil + LANDED_TICKS;
    }

    /**
     * Crouches and then leaps with both fists ahead.
     *
     * @param ticks The ticks until it leaps.
     */
    public void leap(int ticks) {
        crouchUntil = age + ticks;
        leapUntil = crouchUntil + LEAP_TICKS;
        landedUntil = leapUntil + LANDED_TICKS / 2;
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new HulklingBody(newMob);
    }

    @Override
    protected boolean canTurnHead() {
        return true;
    }

    @Override
    protected String getMarkerVariant() {
        return HulklingUtils.MARKER_NAME;
    }

    @Override
    public StandIn getStandIn() {
        return STAND_IN;
    }

    @Override
    public double getHitWidth() {
        return HIT_WIDTH;
    }

    @Override
    protected float getDeathLift(float share) {
        return DEATH_LIFT * share;
    }

    /**
     * Picks what it does at this moment and moves every joint towards that.
     */
    @Override
    protected void pose() {
        boolean isMoving = speed > STILL_SPEED && !mob.isDead();
        walk += isMoving ? Math.min(speed * SWING_PER_BLOCK * POSE_TICKS, MAX_SWING) : 0;
        playStep(walk, Sound.ENTITY_WARDEN_STEP, 0.8F, 0.85F);
        walkShare += ((isMoving ? 1 : 0) - walkShare) * 0.6;

        double share;
        if (mob.isDead()) {
            poseDead();
            share = 0.5;
        } else if (age < rearUntil) {
            poseRearing();
            share = 0.65;
        } else if (age < crouchUntil) {
            poseCrouching();
            share = 0.7;
        } else if (age < leapUntil && !mob.isOnGround()) {
            poseLeaping();
            share = 0.9;
        } else if (age < landedUntil) {
            poseLanded();
            share = 0.95;
        } else if (age < swingUntil) {
            poseSwing();
            share = 0.85;
        } else {
            poseStanding();
            if (HulklingUtils.isAboutToHit(mob)) {
                poseReady();
            }
            share = 0.65;
        }

        body.move(share);
        head.move(share);
        for (int i = 0; i < 2; i++) {
            arms[i].move(share);
            fists[i].move(share);
            legs[i].move(share);
        }
        body.piece.offset.y = (float) (Math.abs(Math.cos(walk)) * 0.8 * walkShare);
    }

    /**
     * Lumbers along on its legs, with its fists swinging just above the ground. They rest on it while it stands still.
     */
    private void poseStanding() {
        double breath = Math.sin((age + ageOffset) * 0.07);
        double step = Math.sin(walk) * walkShare;
        body.aim(breath * 1.2 + walkShare * 2, step * 8, step * 3);
        aimHead(-breath - walkShare * 2, step * 8);
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            arms[i].aim(step * side * 21 + walkShare * 3 - breath * 1.6, 0, side * (breath * 0.8 + walkShare * 3));
            fists[i].aim(-32 * walkShare - step * side * 10, 0, 0);
            legs[i].aim(-step * side * STRIDE, 0, 0);
        }
    }

    /**
     * Hauls one arm out to its side, while its legs keep walking.
     */
    private void poseReady() {
        int side = swingArm == 0 ? 1 : -1;
        body.aim(-2, side * 34, side * 6);
        aimHead(2, side * 34);
        arms[swingArm].aim(10, side * 34, side * 66);
        fists[swingArm].aim(-6, 0, 0);
    }

    private void poseSwing() {
        // The arm was already switched to the next one
        int arm = 1 - swingArm;
        int side = arm == 0 ? 1 : -1;
        body.aim(10, -side * 40, -side * 5);
        aimHead(-8, -side * 40);
        arms[arm].aim(-22, -side * 78, side * 74);
        fists[arm].aim(-10, 0, 0);
        arms[1 - arm].aim(20, 0, 0);
        fists[1 - arm].aim(-40, 0, 0);
        legs[arm].aim(10, 0, 0);
        legs[1 - arm].aim(-12, 0, 0);
    }

    private void poseRearing() {
        body.aim(-16, 0, 0);
        aimHead(4, 0);
        aimArms(-158, -8, -26);
        aimLegs(0, 0);
    }

    private void poseCrouching() {
        body.aim(12, Math.sin(age * 2.4) * 2, 0);
        head.aim(-28, Math.sin(age * 3) * 5, 0);
        aimArms(34, 14, -62);
        aimLegs(0, 0);
    }

    private void poseLeaping() {
        body.aim(26, 0, 0);
        head.aim(-26, 0, 0);
        aimArms(-76, -6, -10);
        aimLegs(34, 22);
    }

    private void poseLanded() {
        body.aim(26, 0, 0);
        head.aim(-16, 0, 0);
        aimArms(-35, -4, -8);
        aimLegs(0, 0);
    }

    private void poseDead() {
        body.aim(0, 0, 0);
        head.aim(14, 0, 10);
        aimArms(10, -9, -14);
        aimLegs(-8, 10);
    }

    /**
     * Turns the head to where it looks, which its body may be turned away from.
     */
    private void aimHead(double pitch, double bodyYaw) {
        head.aim(pitch + Math.clamp(lookPitch, -30, 30), Math.clamp(-lookYaw - bodyYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW), 0);
    }

    private void aimArms(double pitch, double outward, double elbow) {
        for (int i = 0; i < 2; i++) {
            arms[i].aim(pitch, 0, i == 0 ? outward : -outward);
            fists[i].aim(elbow, 0, 0);
        }
    }

    private void aimLegs(double left, double right) {
        legs[0].aim(left, 0, 0);
        legs[1].aim(right, 0, 0);
    }

    /**
     * Represents a piece that gradually turns to where it is aimed, in degrees.
     */
    private static class Joint {

        private final Piece piece;
        private double pitch;
        private double yaw;
        private double roll;
        private double wantedPitch;
        private double wantedYaw;
        private double wantedRoll;

        private Joint(Piece piece) {
            this.piece = piece;
        }

        private void aim(double pitch, double yaw, double roll) {
            wantedPitch = pitch;
            wantedYaw = yaw;
            wantedRoll = roll;
        }

        /**
         * Turns the piece a share of the way.
         */
        private void move(double share) {
            pitch += (wantedPitch - pitch) * share;
            yaw += (wantedYaw - yaw) * share;
            roll += (wantedRoll - roll) * share;
            piece.turn(pitch, yaw, roll);
        }
    }
}
