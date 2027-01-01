package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.PolarBearDogUtils;
import org.bukkit.entity.LivingEntity;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of the Polar Bear Dog mount, worn by a polar bear: it walks, gallops, swims, leaps with its mouth
 * wide open to bite, and sits down wagging its tail while it waits for its rider.
 */
public class PolarBearDogBody extends CreatureBody {

    /** How much larger it is than a normal polar bear. */
    public static final double SCALE = 1.5;

    private static final String MODEL_PATH = "creature/polar_bear_dog/";
    private static final int SEAT_COUNT = 1;
    /** The only seat of a polar bear, which is 1.4 blocks up at its normal size. */
    private static final Vector3f SEAT = new Vector3f(0, (float) (1.4 * 8 * SCALE), 0);
    private static final float NAME_HEIGHT = 25;
    /** How far the body is in front of the seat, which lets its rider lean against the back of the saddle. */
    private static final float SADDLE_SHIFT = 1.5F;

    /** Blocks per tick below which it stands still, and from which it gallops. */
    private static final double STILL_SPEED = 0.02;
    private static final double GALLOP_SPEED = 0.2;
    /** Ticks it stands around without a rider before it sits down. */
    private static final int SIT_DELAY = 30;
    /** The share of a hop that is left with a rider, who does not move along with the saddle. */
    private static final double RIDDEN_HOP_SHARE = 0.4;
    private static final double MAX_HEAD_YAW = 40;
    /** How far its body hangs down in deep water without a rider, as polar bears float with only their feet in it. */
    private static final double SWIM_DROP = 5.3;
    /** The longest a leap can take, and how long the jaws hold on after it. */
    private static final int LEAP_TICKS = 14;
    private static final int SNAP_TICKS = 9;
    private static final int BLINK_TICKS = 5;
    private static final String BLINK_VARIANT = "blink";

    private final Piece torso;
    private final Joint body;
    private final Piece headPiece;
    private final Joint head;
    private final Joint jaw;
    private final Joint leftEar;
    private final Joint rightEar;
    private final Joint tail;
    /** The front legs followed by the back legs, a left one before a right one. */
    private final Joint[] legs = new Joint[4];
    private final Joint[] joints;

    private Stance stance = Stance.STAND;
    /** How far along the walk is, in radians. */
    private double walk;
    private double lift;
    private double headYaw;
    private double headPitch;
    private int leapTicks;
    private int snapTicks;
    private int lastBusyAge;
    private int nextBlinkAge = 60;

    /**
     * Creates the body of a Polar Bear Dog.
     *
     * @param mob The polar bear that wears the body.
     */
    public PolarBearDogBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, SEAT, NAME_HEIGHT);
        stretch.set((float) SCALE);
        torso = addPiece(MODEL_PATH + "body", null, 0, 8, 0);
        torso.offset.z = SADDLE_SHIFT;
        headPiece = addPiece(MODEL_PATH + "head", torso, 0, 9, 6);
        body = new Joint(torso);
        head = new Joint(headPiece);
        jaw = new Joint(addPiece(MODEL_PATH + "jaw", headPiece, 0, 8.8F, 10));
        leftEar = new Joint(addPiece(MODEL_PATH + "ear_left", headPiece, 2.3F, 12.7F, 9.2F));
        rightEar = new Joint(addPiece(MODEL_PATH + "ear_right", headPiece, -2.3F, 12.7F, 9.2F));
        tail = new Joint(addPiece(MODEL_PATH + "tail", torso, 0, 9.2F, -8.2F));
        legs[0] = new Joint(addPiece(MODEL_PATH + "leg_front_left", torso, 2.6F, 6.5F, 4.2F));
        legs[1] = new Joint(addPiece(MODEL_PATH + "leg_front_right", torso, -2.6F, 6.5F, 4.2F));
        legs[2] = new Joint(addPiece(MODEL_PATH + "leg_back_left", torso, 2.5F, 6.5F, -5.5F));
        legs[3] = new Joint(addPiece(MODEL_PATH + "leg_back_right", torso, -2.5F, 6.5F, -5.5F));
        joints = new Joint[]{body, head, jaw, leftEar, rightEar, tail, legs[0], legs[1], legs[2], legs[3]};
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new PolarBearDogBody(newMob);
    }

    @Override
    protected String getMarkerVariant() {
        return PolarBearDogUtils.MARKER_NAME;
    }

    @Override
    protected boolean canTurnHead() {
        return true;
    }

    /**
     * Lifts the body by half its width, as it would sink into the ground on its side otherwise.
     */
    @Override
    protected float getDeathLift(float share) {
        return 3.6F * share;
    }

    /**
     * Makes it leap with its mouth wide open.
     */
    public void leap() {
        leapTicks = LEAP_TICKS;
    }

    /**
     * Ends the leap, as it ran out of reach or hit something.
     */
    public void land() {
        leapTicks = 0;
    }

    /**
     * Makes it snap its jaws shut and shake its head.
     */
    public void snap() {
        leapTicks = 0;
        snapTicks = SNAP_TICKS;
    }

    /**
     * Moves the legs, tail, head, ears and jaw to match what the Polar Bear Dog is doing.
     */
    @Override
    protected void pose() {
        Stance previousStance = stance;
        stance = findStance();
        turnHead();
        lift = 0;
        poseStanding();
        switch (stance) {
            case WALK -> poseWalk();
            case GALLOP -> poseGallop();
            case SWIM -> poseSwim();
            case SIT -> poseSit();
            case LEAP -> poseLeap();
            case SNAP -> poseSnap();
            case FALL -> poseFall();
            default -> {
                // Stands still already
            }
        }
        leapTicks = Math.max(0, leapTicks - POSE_TICKS);
        snapTicks = Math.max(0, snapTicks - POSE_TICKS);

        // Takes a moment longer to get up, sit down or start to run
        boolean isQuick = stance == previousStance || stance == Stance.LEAP || stance == Stance.SNAP;
        double share = isQuick ? 1 : 0.5;
        for (Joint joint : joints) {
            joint.move(share);
        }
        torso.offset.y += (float) ((lift * (isRidden ? RIDDEN_HOP_SHARE : 1) - torso.offset.y) * share);

        if (age >= nextBlinkAge + BLINK_TICKS) {
            nextBlinkAge = age + ThreadLocalRandom.current().nextInt(50, 140);
        }
        headPiece.variant = age >= nextBlinkAge || mob.isDead() ? BLINK_VARIANT : null;
    }

    private Stance findStance() {
        if (mob.isDead()) {
            return Stance.FALL;
        }
        if (isRidden || speed > STILL_SPEED || mob.isInWater()) {
            lastBusyAge = age;
        }
        if (snapTicks > 0) {
            return Stance.SNAP;
        }
        if (leapTicks > 0) {
            return Stance.LEAP;
        }
        if (mob.isInWater() && !mob.isOnGround()) {
            return Stance.SWIM;
        }
        if (speed > STILL_SPEED) {
            return speed > GALLOP_SPEED ? Stance.GALLOP : Stance.WALK;
        }
        return age - lastBusyAge > SIT_DELAY ? Stance.SIT : Stance.STAND;
    }

    /**
     * Looks around by itself, or a little up and down along with its rider.
     */
    private void turnHead() {
        double wantedYaw = isRidden ? 0 : Math.clamp(-lookYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW);
        double wantedPitch = isRidden ? Math.clamp(mob.getPassengers().getFirst().getPitch() * 0.25, -10, 12) : Math.clamp(lookPitch * 0.5, -15, 15);
        headYaw += (wantedYaw - headYaw) * 0.5;
        headPitch += (wantedPitch - headPitch) * 0.5;
    }

    /**
     * Turns the legs compared to the ground, although they are attached to a body that may lean.
     */
    private void aimLegs(double lean, double frontLeft, double frontRight, double backLeft, double backRight) {
        legs[0].aim(frontLeft - lean, 0, 0);
        legs[1].aim(frontRight - lean, 0, 0);
        legs[2].aim(backLeft - lean, 0, 0);
        legs[3].aim(backRight - lean, 0, 0);
    }

    private void aimEars(double pitch, double spread) {
        leftEar.aim(pitch, 0, spread);
        rightEar.aim(pitch, 0, -spread);
    }

    private void poseStanding() {
        double breath = Math.sin(age * 0.07);
        body.aim(0, 0, 0);
        head.aim(headPitch + breath * 1.4, headYaw, 0);
        jaw.aim(2 + breath, 0, 0);
        tail.aim(4, Math.sin(age * 0.12) * 9, 0);
        aimEars(0, 1 + breath);
        aimLegs(0, 0, 0, 0, 0);
    }

    private void poseWalk() {
        walk += POSE_TICKS * Math.min(0.42, speed * 3);
        double swing = Math.sin(walk) * Math.min(1, speed / 0.08);
        body.aim(0, 0, swing * 1.4);
        head.aim(headPitch + 4 + Math.abs(swing) * 3, headYaw, -swing * 1.4);
        tail.aim(8, -swing * 12, 0);
        aimLegs(0, -swing * 20, swing * 20, swing * 20, -swing * 20);
        lift = Math.abs(Math.cos(walk)) * 0.25;
    }

    private void poseGallop() {
        walk += POSE_TICKS * Math.clamp(0.38 + speed * 0.2, 0.42, 0.6);
        double front = Math.sin(walk);
        double lean = Math.sin(walk + 0.6) * 6;
        body.aim(lean, 0, 0);
        head.aim(headPitch + 8 - lean * 1.3, headYaw, 0);
        jaw.aim(11 + front * 3, 0, 0);
        tail.aim(52 + Math.sin(walk - 0.8) * 12, 0, 0);
        aimEars(-26 - front * 10, 26 + front * 16);
        aimLegs(lean, -front * 46 - 6, -Math.sin(walk - 0.55) * 46 - 6, -Math.sin(walk + 2.2) * 44 + 6, -Math.sin(walk + 1.65) * 44 + 6);
        lift = 1.1 + Math.cos(walk + 2.6) * 1.1;
    }

    private void poseSwim() {
        double paddle = Math.sin(age * 0.32);
        double sway = Math.sin(age * 0.16);
        double lean = -5 + sway * 1.5;
        body.aim(lean, 0, 0);
        head.aim(headPitch - 9, headYaw, 0);
        tail.aim(44, sway * 16, 0);
        aimEars(0, 14);
        aimLegs(lean, -28 + paddle * 34, -28 - paddle * 34, 26 - paddle * 26, 26 + paddle * 26);
        boolean isDeep = mob.getLocation().subtract(0, 1, 0).getBlock().isPassable();
        lift = sway * 0.3 - (isRidden || !isDeep ? 0 : SWIM_DROP);
    }

    /**
     * Sits on its back legs, panting and wagging its tail.
     */
    private void poseSit() {
        double lean = -24;
        body.aim(lean, 0, 0);
        head.aim(headPitch + 20 + Math.sin(age * 0.07), headYaw, 0);
        jaw.aim(11 + Math.sin(age * 0.8) * 3, 0, 0);
        tail.aim(88, Math.sin(age * 0.55) * 30, 0);
        aimLegs(lean, 0, 0, -82, -82);
        lift = -1.85;
    }

    private void poseLeap() {
        double lean = -9;
        body.aim(lean, 0, 0);
        head.aim(-14, 0, 0);
        jaw.aim(38, 0, 0);
        tail.aim(46, 0, 0);
        aimEars(-34, 30);
        aimLegs(lean, -62, -54, 50, 42);
        lift = 2.4;
    }

    private void poseSnap() {
        double lean = 5;
        boolean isFirstHalf = snapTicks > SNAP_TICKS / 2;
        double shake = isFirstHalf ? 1 : -1;
        body.aim(lean, 0, 0);
        head.aim(13, shake * 14, shake * 8);
        jaw.aim(snapTicks == SNAP_TICKS ? 26 : 0, 0, 0);
        tail.aim(30, 0, 0);
        aimEars(-8, 20);
        aimLegs(lean, -22, -16, 12, 8);
    }

    private void poseFall() {
        head.aim(8, 0, 10);
        jaw.aim(12, 0, 0);
        aimLegs(0, -12, 8, 10, -14);
    }

    /**
     * Represents what the Polar Bear Dog is doing.
     */
    private enum Stance {
        STAND, WALK, GALLOP, SWIM, SIT, LEAP, SNAP, FALL
    }
}
