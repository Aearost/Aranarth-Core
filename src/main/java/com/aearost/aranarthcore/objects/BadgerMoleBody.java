package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.BadgerMoleUtils;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Sniffer;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of the Badger Mole mount, worn by a sniffer: it waddles, runs, swims, claws its way through rock
 * with its huge hands, and lies down for a nap while it waits for its rider.
 */
public class BadgerMoleBody extends CreatureBody {

    /** How much larger it is than a normal sniffer. */
    public static final double SCALE = 2;
    /** Ticks between two strokes of its claws while it digs, one hand after the other. */
    public static final int CLAW_STROKE_TICKS = 9;

    private static final String MODEL_PATH = "creature/badger_mole/";
    private static final int SEAT_COUNT = 1;
    /** The only seat of a sniffer, which is 2.09 blocks up at its normal size. */
    private static final Vector3f SEAT = new Vector3f(0, (float) (2.09 * 8 * SCALE), 0);
    private static final float NAME_HEIGHT = 44;
    /** How far the body is in front of the seat, which lets its rider lean against the back of the saddle. */
    private static final float SADDLE_SHIFT = 1.5F;

    /** Blocks per tick below which it stands still, and from which it runs. */
    private static final double STILL_SPEED = 0.02;
    private static final double RUN_SPEED = 0.2;
    /** Ticks it stands around without a rider before it lies down. */
    private static final int NAP_DELAY = 30;
    /** The share of a hop that is left with a rider, who does not move along with the saddle. */
    private static final double RIDDEN_HOP_SHARE = 0.4;
    private static final double MAX_HEAD_YAW = 35;
    /** How far its body hangs down in deep water without a rider, as sniffers float with only their feet in it. */
    private static final double SWIM_DROP = 7.6;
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
    private final Joint leftArm;
    private final Joint rightArm;
    private final Joint leftHand;
    private final Joint rightHand;
    private final Joint leftLeg;
    private final Joint rightLeg;
    private final Joint[] joints;

    private Stance stance = Stance.STAND;
    private boolean isDigging;
    /** How far along the walk is, in radians. */
    private double walk;
    private double lift;
    private double headYaw;
    private double headPitch;
    private int lastBusyAge;
    private int nextBlinkAge = 60;

    /**
     * Creates the body of a Badger Mole.
     *
     * @param mob The sniffer that wears the body.
     */
    public BadgerMoleBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, SEAT, NAME_HEIGHT);
        stretch.set((float) SCALE);
        torso = addPiece(MODEL_PATH + "body", null, 0, 10, 0);
        torso.offset.z = SADDLE_SHIFT;
        headPiece = addPiece(MODEL_PATH + "head", torso, 0, 10, 8.5F);
        body = new Joint(torso);
        head = new Joint(headPiece);
        jaw = new Joint(addPiece(MODEL_PATH + "jaw", headPiece, 0, 6.8F, 12));
        leftEar = new Joint(addPiece(MODEL_PATH + "ear_left", headPiece, 3.2F, 12.3F, 11.3F));
        rightEar = new Joint(addPiece(MODEL_PATH + "ear_right", headPiece, -3.2F, 12.3F, 11.3F));
        tail = new Joint(addPiece(MODEL_PATH + "tail", torso, 0, 11, -10.5F));
        Piece leftArmPiece = addPiece(MODEL_PATH + "arm_left", torso, 5.75F, 10, 6);
        Piece rightArmPiece = addPiece(MODEL_PATH + "arm_right", torso, -5.75F, 10, 6);
        leftArm = new Joint(leftArmPiece);
        rightArm = new Joint(rightArmPiece);
        leftHand = new Joint(addPiece(MODEL_PATH + "hand_left", leftArmPiece, 6, 2, 6.5F));
        rightHand = new Joint(addPiece(MODEL_PATH + "hand_right", rightArmPiece, -6, 2, 6.5F));
        leftLeg = new Joint(addPiece(MODEL_PATH + "leg_left", torso, 4.3F, 7, -6.5F));
        rightLeg = new Joint(addPiece(MODEL_PATH + "leg_right", torso, -4.3F, 7, -6.5F));
        joints = new Joint[]{body, head, jaw, leftEar, rightEar, tail, leftArm, rightArm, leftHand, rightHand, leftLeg, rightLeg};
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new BadgerMoleBody(newMob);
    }

    @Override
    protected String getMarkerVariant() {
        return BadgerMoleUtils.MARKER_NAME;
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
        return 7.4F * share;
    }

    /**
     * Makes it claw at whatever is in front of it, or stop doing so.
     *
     * @param isDigging True while it digs a tunnel.
     */
    public void setDigging(boolean isDigging) {
        this.isDigging = isDigging;
    }

    /**
     * Moves the arms, hands, legs, tail, head, ears and jaw to match what the Badger Mole is doing.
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
            case RUN -> poseRun();
            case SWIM -> poseSwim();
            case DIG -> poseDig();
            case SNIFF -> poseSniff();
            case NAP -> poseNap();
            case FALL -> poseFall();
            default -> {
                // Stands still already
            }
        }

        // Takes a moment longer to get up, lie down or start to run
        double share = stance == previousStance ? 1 : 0.5;
        for (Joint joint : joints) {
            joint.move(share);
        }
        torso.offset.y += (float) ((lift * (isRidden ? RIDDEN_HOP_SHARE : 1) - torso.offset.y) * share);

        if (age >= nextBlinkAge + BLINK_TICKS) {
            nextBlinkAge = age + ThreadLocalRandom.current().nextInt(50, 140);
        }
        headPiece.variant = age >= nextBlinkAge || stance == Stance.NAP || stance == Stance.FALL ? BLINK_VARIANT : null;
    }

    private Stance findStance() {
        if (mob.isDead()) {
            return Stance.FALL;
        }
        boolean isSniffing = isSniffing();
        if (isRidden || isSniffing || speed > STILL_SPEED || mob.isInWater()) {
            lastBusyAge = age;
        }
        if (isDigging) {
            return Stance.DIG;
        }
        if (mob.isInWater() && !mob.isOnGround()) {
            return Stance.SWIM;
        }
        if (speed > STILL_SPEED) {
            return speed > RUN_SPEED ? Stance.RUN : Stance.WALK;
        }
        if (isSniffing) {
            return Stance.SNIFF;
        }
        return age - lastBusyAge > NAP_DELAY ? Stance.NAP : Stance.STAND;
    }

    /**
     * Provides whether the sniffer is looking for seeds by itself, which it never does with a rider.
     */
    private boolean isSniffing() {
        if (isRidden || !(mob instanceof Sniffer sniffer)) {
            return false;
        }
        return sniffer.getState() == Sniffer.State.SNIFFING || sniffer.getState() == Sniffer.State.DIGGING;
    }

    /**
     * Turns its head by itself, or a little up and down along with its rider.
     */
    private void turnHead() {
        double wantedYaw = isRidden ? 0 : Math.clamp(-lookYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW);
        double wantedPitch = isRidden ? Math.clamp(mob.getPassengers().getFirst().getPitch() * 0.25, -10, 12) : Math.clamp(lookPitch * 0.5, -15, 15);
        headYaw += (wantedYaw - headYaw) * 0.5;
        headPitch += (wantedPitch - headPitch) * 0.5;
    }

    /**
     * Turns the arms and legs compared to the ground, although they are attached to a body that may lean. The hands turn
     * back by almost as much as the arms, so that they stay flat.
     */
    private void aimLimbs(double lean, double leftArmPitch, double rightArmPitch, double leftLegPitch, double rightLegPitch) {
        leftArm.aim(leftArmPitch - lean, 0, 0);
        rightArm.aim(rightArmPitch - lean, 0, 0);
        leftHand.aim(-leftArmPitch * 0.8, 0, 0);
        rightHand.aim(-rightArmPitch * 0.8, 0, 0);
        leftLeg.aim(leftLegPitch - lean, 0, 0);
        rightLeg.aim(rightLegPitch - lean, 0, 0);
    }

    private void aimEars(double pitch, double spread) {
        leftEar.aim(pitch, 0, -spread);
        rightEar.aim(pitch, 0, spread);
    }

    private void poseStanding() {
        double breath = Math.sin(age * 0.07);
        body.aim(0, 0, 0);
        head.aim(headPitch + breath * 1.5, headYaw, 0);
        jaw.aim(1 + breath, 0, 0);
        tail.aim(breath * 3, Math.sin(age * 0.1) * 12, 0);
        aimEars(0, breath * 2);
        aimLimbs(0, 0, 0, 0, 0);
    }

    /**
     * Waddles, with its whole body rolling from one side to the other.
     */
    private void poseWalk() {
        walk += POSE_TICKS * Math.min(0.3, speed * 2.5);
        double swing = Math.sin(walk) * Math.min(1, speed / 0.08);
        body.aim(0, swing * 2, swing * 2.6);
        head.aim(headPitch + 5 + Math.abs(swing) * 3, headYaw - swing * 4, -swing * 2.6);
        tail.aim(6, -swing * 18, 0);
        aimLimbs(0, -swing * 20, swing * 20, swing * 18, -swing * 18);
        lift = Math.abs(Math.cos(walk)) * 0.3;
    }

    private void poseRun() {
        walk += POSE_TICKS * Math.clamp(0.28 + speed * 0.3, 0.34, 0.5);
        double front = Math.sin(walk);
        double lean = Math.sin(walk + 0.6) * 4;
        body.aim(lean, 0, 0);
        head.aim(headPitch + 4 - lean * 1.3, headYaw, 0);
        jaw.aim(8 + front * 3, 0, 0);
        tail.aim(34 + Math.sin(walk - 0.8) * 10, 0, 0);
        aimEars(-22 - front * 8, -6 - front * 6);
        aimLimbs(lean, -front * 42 - 4, -Math.sin(walk - 0.6) * 42 - 4, Math.sin(walk - 0.9) * 36, Math.sin(walk - 1.4) * 36);
        lift = 0.8 + Math.cos(walk + 2.6) * 0.8;
    }

    private void poseSwim() {
        double paddle = Math.sin(age * 0.3);
        double sway = Math.sin(age * 0.15);
        double lean = -4 + sway * 1.5;
        body.aim(lean, 0, 0);
        head.aim(headPitch - 7, headYaw, 0);
        tail.aim(40, sway * 18, 0);
        aimEars(-12, -8);
        aimLimbs(lean, -34 + paddle * 34, -34 - paddle * 34, 24 - paddle * 24, 24 + paddle * 24);
        boolean isDeep = mob.getLocation().subtract(0, 2, 0).getBlock().isPassable();
        lift = sway * 0.3 - (isRidden || !isDeep ? 0 : SWIM_DROP);
    }

    /**
     * Rakes its hands down one after the other, with its nose low and its ears out of the dirt.
     */
    private void poseDig() {
        double stroke = age * Math.PI / CLAW_STROKE_TICKS;
        double reach = Math.cos(stroke) * 42;
        double pull = Math.sin(stroke);
        double lean = 3;
        body.aim(lean, pull * 3, pull * 2);
        head.aim(9 + Math.abs(pull) * 4, -pull * 6, 0);
        jaw.aim(0, 0, 0);
        tail.aim(26, pull * 16, 0);
        aimEars(-30, -8);
        aimLimbs(lean, -42 - reach, -42 + reach, 8, -8);
        leftHand.aim(-12 + pull * 38, 0, 0);
        rightHand.aim(-12 - pull * 38, 0, 0);
        lift = -0.5;
    }

    private void poseSniff() {
        head.aim(25 + Math.sin(age * 1.05) * 2.2, Math.sin(age * 0.07) * 20, 0);
        tail.aim(8, Math.sin(age * 0.14) * 14, 0);
        aimEars(6, 2);
    }

    /**
     * Lies flat on its belly with its eyes closed and its chin near its claws.
     */
    private void poseNap() {
        double breath = Math.sin(age * 0.09);
        head.aim(11 - breath * 1.2, 0, 3);
        jaw.aim(0, 0, 0);
        tail.aim(-4, 16, 0);
        // An ear twitches now and then
        boolean isTwitching = age % 130 > 122;
        aimEars(-14, -12);
        if (isTwitching) {
            leftEar.aim(-14, 0, -4);
        }
        aimLimbs(0, -55, -55, -86, -86);
        leftHand.aim(33, 0, 0);
        rightHand.aim(33, 0, 0);
        lift = -3.5 + breath * 0.18;
    }

    private void poseFall() {
        head.aim(8, 0, 10);
        jaw.aim(12, 0, 0);
        aimEars(-20, -10);
        aimLimbs(0, -14, 10, 10, -14);
    }

    /**
     * Represents what the Badger Mole is doing.
     */
    private enum Stance {
        STAND, WALK, RUN, SWIM, DIG, SNIFF, NAP, FALL
    }
}
