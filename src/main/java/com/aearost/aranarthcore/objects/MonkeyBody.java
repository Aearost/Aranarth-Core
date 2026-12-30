package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.MonkeyUtils;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Fox;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of a Monkey, worn by a fox: it walks on all fours, sits, climbs, swings from hold to hold and holds
 * out gifts. A baby has models of its own, and clings to the back of the adult that carries it.
 */
public class MonkeyBody extends CreatureBody {

    /** Blocks between two holds while it swings, which is how far its arm reaches at {@link #SWING_ARC}. */
    public static final double HOLD_DISTANCE = 2 * 5.35 * Math.sin(Math.toRadians(50)) / 8;
    /** Blocks between the feet of the fox and the leaves that the Monkey hangs from. */
    public static final double HANG_HEIGHT = 1.25;

    private static final String MODEL_PATH = "creature/monkey/";
    private static final int SEAT_COUNT = 1;
    /** The only seat of a fox in blocks at its normal size, for an adult and for a baby. */
    private static final double ADULT_SEAT = 0.6375;
    private static final double BABY_SEAT = 0.375;
    private static final float ADULT_NAME_HEIGHT = 12;
    private static final float BABY_NAME_HEIGHT = 7.5F;

    /** Blocks per tick below which the Monkey stands still, and for how many poses it does so before it sits down. */
    private static final double STILL_SPEED = 0.01;
    private static final int SIT_DELAY = 12;
    private static final double MAX_HEAD_YAW = 60;
    /** The length of an arm, and the degrees it points to the front at rest. */
    private static final double ARM_LENGTH = 5.35;
    private static final double ARM_REST = 21;
    /** Degrees the body swings to each side of the hand that holds on. */
    private static final double SWING_ARC = 50;
    /** The point the body turns around, and where the shoulders are compared to it. */
    private static final Vector3f BODY_PIVOT = new Vector3f(0, 3.25F, -0.75F);
    private static final double SHOULDER_Y = 2.25;
    private static final double SHOULDER_Z = 1.45;
    /** Where a carried baby sits compared to the point the adult's body turns around, and how far it leans. */
    private static final Vector3f BACK = new Vector3f(0, 1.2F, -2.7F);
    private static final float BACK_LEAN = (float) Math.toRadians(10);
    /** Degrees the tail of an adult hangs at while it carries a baby, which is out of the way of the baby. */
    private static final double CARRYING_TAIL = -20;
    /** Degrees it swings its arms to the side while it carries a baby, so they go around the baby. */
    private static final double CARRYING_ARM_ROLL = 20;
    private static final Vector3f BABY_BODY_PIVOT = new Vector3f(0, 1.3F, -0.25F);
    /** Poses over which it changes from one way of moving to another. */
    private static final double BLEND_POSES = 4;

    private final boolean isBaby;
    private final Piece body;
    private final Piece head;
    private final Piece leftArm;
    private final Piece rightArm;
    private final Piece leftLeg;
    private final Piece rightLeg;
    private final Piece tail;
    /** What an adult holds in its right hand, or null for a baby. */
    private final Piece gift;
    /** Keeps the Monkeys of a troop from moving in step. */
    private final int ageOffset = ThreadLocalRandom.current().nextInt(1000);
    private Stance stance = Stance.GROUND;
    private MonkeyBody carrier;
    private boolean isCarrying;
    /** How many holds it has passed while swinging. */
    private double holds;
    private double walk;
    private double climb;
    private int stillPoses;
    /** How far it is in changing to its current stance, from 0 to 1. */
    private double blend = 1;
    private double lean;
    private int lastRootTick;

    /**
     * Represents the ways a Monkey can hold itself.
     */
    public enum Stance {
        GROUND, SIT, CLIMB, SWING, GIVE
    }

    /**
     * Creates the body of a Monkey.
     *
     * @param mob The fox that wears the body.
     */
    public MonkeyBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, createSeat(mob), isBaby(mob) ? BABY_NAME_HEIGHT : ADULT_NAME_HEIGHT);
        isBaby = isBaby(mob);
        if (isBaby) {
            String path = MODEL_PATH + "baby_";
            body = addPiece(path + "body", null, BABY_BODY_PIVOT.x, BABY_BODY_PIVOT.y, BABY_BODY_PIVOT.z);
            head = addPiece(path + "head", body, 0, 2.2F, 0.05F);
            leftArm = addPiece(path + "arm_left", body, 0.8F, 2.05F, 0.2F);
            rightArm = addPiece(path + "arm_right", body, -0.8F, 2.05F, 0.2F);
            leftLeg = addPiece(path + "leg_left", body, 0.55F, 1, -0.4F);
            rightLeg = addPiece(path + "leg_right", body, -0.55F, 1, -0.4F);
            tail = addPiece(path + "tail", body, 0, 1.2F, -0.7F);
            gift = null;
            return;
        }
        body = addPiece(MODEL_PATH + "body", null, BODY_PIVOT.x, BODY_PIVOT.y, BODY_PIVOT.z);
        head = addPiece(MODEL_PATH + "head", body, 0, 6, 1);
        leftArm = addPiece(MODEL_PATH + "arm_left", body, 1.35F, 5.5F, 0.7F);
        rightArm = addPiece(MODEL_PATH + "arm_right", body, -1.35F, 5.5F, 0.7F);
        leftLeg = addPiece(MODEL_PATH + "leg_left", body, 1.25F, 3, -0.6F);
        rightLeg = addPiece(MODEL_PATH + "leg_right", body, -1.25F, 3, -0.6F);
        tail = addPiece(MODEL_PATH + "tail", body, 0, 3.5F, -1.5F);
        gift = addItemPiece(rightArm, -1.75F, 1.2F, 4.1F, 0.45F);
    }

    private static boolean isBaby(LivingEntity mob) {
        return !((Fox) mob).isAdult();
    }

    private static Vector3f createSeat(LivingEntity mob) {
        double height = isBaby(mob) ? BABY_SEAT : ADULT_SEAT;
        return new Vector3f(0, (float) (height * 8 * CustomMobType.MONKEY.getScale()), 0);
    }

    /**
     * Provides whether this is the body of a baby, which has to be replaced once it grows up.
     *
     * @return True if it is.
     */
    public boolean isBaby() {
        return isBaby;
    }

    /**
     * Makes the Monkey hold itself in another way.
     *
     * @param stance The way it holds itself.
     */
    public void setStance(Stance stance) {
        if (this.stance != stance) {
            this.stance = stance;
            blend = 0;
            stillPoses = 0;
        }
    }

    /**
     * Moves the Monkey along while it swings.
     *
     * @param holds How many holds it has passed in total.
     */
    public void setHolds(double holds) {
        this.holds = holds;
    }

    /**
     * Makes the baby cling to the back of an adult, or get off it again.
     *
     * @param carrier The body of the adult, or null to get off.
     */
    public void setCarrier(MonkeyBody carrier) {
        if (this.carrier == carrier) {
            return;
        }
        if (Objects.nonNull(this.carrier)) {
            // Straightens up from the way it was carried
            lean = this.carrier.lean + Math.toDegrees(BACK_LEAN);
        }
        this.carrier = carrier;
        blend = 0;
        setHost(carrier);
        if (Objects.nonNull(carrier)) {
            // Both have to change their pose in the same tick
            age = carrier.age;
        }
    }

    /**
     * Makes an adult keep its tail out of the way of the baby on its back.
     *
     * @param isCarrying True if it carries a baby.
     */
    public void setCarrying(boolean isCarrying) {
        this.isCarrying = isCarrying;
    }

    /**
     * Puts something in the hand of an adult.
     *
     * @param item The item, or an empty one.
     */
    public void setGift(ItemStack item) {
        if (Objects.nonNull(gift)) {
            gift.item = item;
        }
    }

    @Override
    protected void hideMob() {
        super.hideMob();
        mob.setSilent(true);
    }

    @Override
    protected void showMob() {
        MonkeyUtils.showFox((Fox) mob);
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new MonkeyBody(newMob);
    }

    @Override
    protected boolean canTurnHead() {
        return true;
    }

    @Override
    protected String getMarkerVariant() {
        return MonkeyUtils.MARKER_NAME;
    }

    /**
     * Plays the squeal of a hurt or dying Monkey, as the fox under it is silent.
     */
    @Override
    protected void handleHurt() {
        Sound sound = mob.isDead() ? Sound.ENTITY_DOLPHIN_DEATH : Sound.ENTITY_DOLPHIN_HURT;
        CustomMobUtils.playSound(mob.getLocation(), sound, 1F, isBaby ? 1.9F : 1.5F);
    }

    /**
     * Moves the arms, legs, head and tail the way that belongs to what the Monkey is doing.
     */
    @Override
    protected void pose() {
        if (Objects.nonNull(carrier)) {
            poseCarried();
            return;
        }

        updateRoot();
        switch (stance) {
            case GROUND -> poseOnGround();
            case SIT, GIVE -> poseSitting();
            case CLIMB -> poseClimbing();
            case SWING -> poseSwinging();
        }
        if (isCarrying) {
            aim(tail, CARRYING_TAIL, 0, 0);
        }
    }

    /**
     * Works out how far the body leans and moves from its usual place. A carried baby may ask for it before the adult
     * itself had its turn this tick.
     */
    private void updateRoot() {
        int now = Bukkit.getCurrentTick();
        if (now == lastRootTick) {
            return;
        }
        lastRootTick = now;
        blend = Math.min(1, blend + 1 / BLEND_POSES);
        stillPoses = speed > STILL_SPEED || !mob.isOnGround() ? 0 : stillPoses + 1;

        double wantedLean = 0;
        double offsetY = 0;
        double offsetZ = 0;
        switch (stance) {
            case SWING -> {
                double angle = getSwingAngle();
                wantedLean = -32 + angle * 0.45;
                double radians = Math.toRadians(wantedLean);
                // The shoulder hangs below the hold by the length of the arm
                offsetY = HANG_HEIGHT * 8 - 0.4 - ARM_LENGTH * Math.cos(Math.toRadians(angle)) - BODY_PIVOT.y
                        - (SHOULDER_Y * Math.cos(radians) - SHOULDER_Z * Math.sin(radians));
                offsetZ = -BODY_PIVOT.z - (SHOULDER_Y * Math.sin(radians) + SHOULDER_Z * Math.cos(radians));
            }
            case CLIMB -> {
                wantedLean = -38;
                offsetZ = -0.7;
            }
            case SIT, GIVE -> {
                wantedLean = -22;
                offsetY = isBaby ? -0.4 : -1.15;
            }
            case GROUND -> {
                if (isSitting()) {
                    wantedLean = -22;
                    offsetY = isBaby ? -0.4 : -1.15;
                }
            }
        }
        double share = stance == Stance.SWING ? blend : 0.45;
        lean += (wantedLean - lean) * share;
        body.offset.lerp(new Vector3f(0, (float) offsetY, (float) offsetZ), (float) share);
    }

    private boolean isSitting() {
        return stance == Stance.SIT || stance == Stance.GIVE || stance == Stance.GROUND && stillPoses > SIT_DELAY;
    }

    /**
     * Provides how far the body is swung from below the hand that holds on, from behind it to in front of it.
     */
    private double getSwingAngle() {
        double share = holds - Math.floor(holds);
        return Math.toDegrees(Math.asin(Math.sin(Math.toRadians(SWING_ARC)) * (2 * share - 1)));
    }

    private void poseOnGround() {
        if (isSitting()) {
            poseSitting();
            return;
        }
        double pace = speed > STILL_SPEED ? Math.min(1, speed * 5) : 0;
        walk += pace * (isBaby ? 0.9 : 0.7) * POSE_TICKS;
        double step = Math.sin(walk) * pace * 34;
        aim(body, lean, 0, 0);
        aim(head, Math.clamp(lookPitch, -25, 25) - lean, Math.clamp(-lookYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW), 0);
        aim(leftArm, step, 0, 0);
        aim(rightArm, -step, 0, 0);
        aim(leftLeg, -step, 0, 0);
        aim(rightLeg, step, 0, 0);
        aim(tail, 0, Math.sin((age + ageOffset) * 0.12) * 14, 0);
    }

    private void poseSitting() {
        int time = age + ageOffset;
        double breath = Math.sin(time * 0.09) * 1.2;
        boolean isGiving = stance == Stance.GIVE;
        aim(body, lean + breath, 0, 0);
        aim(head, Math.clamp(lookPitch, -25, 25) - lean - breath, getIdleHeadYaw(time), 0);
        aim(leftArm, -8 - breath, 0, 0);
        aim(rightArm, isGiving ? -34 + Math.sin(time * 0.18) * 5 : -8 - breath, isGiving ? 14 : 0, 0);
        aim(leftLeg, -52, 16, 0);
        aim(rightLeg, -52, -16, 0);
        aim(tail, 26 + Math.sin(time * 0.07) * 4, Math.sin(time * 0.1) * 16, 0);

        // Scratches its head now and then
        int scratchTime = time % 260;
        if (!isGiving && scratchTime < 36) {
            double share = Math.sin(scratchTime / 36.0 * Math.PI);
            aim(leftArm, -8 - 118 * share + Math.sin(time * 1.1) * 9 * share, 0, -10 * share);
        }
    }

    /**
     * Looks around while it sits in a tree, where the fox itself does not move its head.
     */
    private double getIdleHeadYaw(int time) {
        if (stance != Stance.SIT) {
            return Math.clamp(-lookYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW);
        }
        return switch (time / 24 % 8) {
            case 2, 3 -> 35;
            case 5, 6 -> -40;
            case 7 -> 10;
            default -> 0;
        };
    }

    private void poseClimbing() {
        // Never so fast that the pose skips a step
        climb += Math.min(1.2, Math.abs(climbSpeed) * 5 * POSE_TICKS) * Math.signum(climbSpeed);
        double step = Math.sin(climb);
        aim(body, lean, 0, 0);
        aim(head, 8, 0, 0);
        aim(leftArm, -72 + step * 30, 0, 0);
        aim(rightArm, -72 - step * 30, 0, 0);
        aim(leftLeg, -62 + step * 22, 0, 0);
        aim(rightLeg, -62 - step * 22, 0, 0);
        aim(tail, 52, Math.sin(age * 0.12) * 18, 0);
    }

    /**
     * Hangs from one hand while the other one reaches for the next hold.
     */
    private void poseSwinging() {
        double share = holds - Math.floor(holds);
        double angle = getSwingAngle();
        double holding = ARM_REST - 180 - angle - lean;
        double reaching = ARM_REST + 180 - SWING_ARC - (360 - 2 * SWING_ARC) * (share * share * (3 - 2 * share)) - lean;
        double roll = isCarrying ? CARRYING_ARM_ROLL * Math.sin(Math.PI * share) : 0;
        boolean isLeft = (long) Math.floor(holds) % 2 != 0;
        aim(body, lean, 0, 0);
        aim(head, -lean - 6, 0, 0);
        aim(leftArm, isLeft ? holding : reaching, 0, isLeft ? 0 : roll);
        aim(rightArm, isLeft ? reaching : holding, 0, isLeft ? -roll : 0);
        aim(leftLeg, -26 - angle * 0.5 + (isLeft ? 10 : 0), 0, 0);
        aim(rightLeg, -26 - angle * 0.5 + (isLeft ? 0 : 10), 0, 0);
        aim(tail, 18 - angle * 0.5, isLeft ? 6 : -6, 0);
    }

    /**
     * Clings to the back of the adult, wherever its own body is at this moment.
     */
    private void poseCarried() {
        carrier.updateRoot();
        blend = Math.min(1, blend + 1 / BLEND_POSES);
        Quaternionf back = new Quaternionf().rotationX((float) Math.toRadians(carrier.lean));
        Vector3f place = new Vector3f(BABY_BODY_PIVOT).rotateX(BACK_LEAN).add(BACK).rotate(back).add(BODY_PIVOT).add(carrier.body.offset);
        body.offset.lerp(place.sub(BABY_BODY_PIVOT), (float) blend);
        int time = age + ageOffset;
        aim(body, carrier.lean + Math.toDegrees(BACK_LEAN), 0, 0);
        aim(head, -6 + Math.sin(time * 0.1) * 5, Math.sin(time * 0.05) * 30, 0);
        aim(leftArm, -72, -12, 0);
        aim(rightArm, -72, 12, 0);
        aim(leftLeg, -55, 20, 0);
        aim(rightLeg, -55, -20, 0);
        aim(tail, 10 + Math.sin(time * 0.2) * 10, Math.sin(time * 0.13) * 20, 0);
    }

    /**
     * Turns a piece, more gently right after the Monkey started to do something else.
     */
    private void aim(Piece piece, double pitchDegrees, double yawDegrees, double rollDegrees) {
        Quaternionf previous = new Quaternionf(piece.rotation);
        piece.turn(pitchDegrees, yawDegrees, rollDegrees);
        // The lean is gentle by itself, and a carried baby that lags behind its adult would end up inside it
        boolean isExact = Objects.nonNull(carrier) || stance == Stance.SWING || stance == Stance.CLIMB;
        double share = piece == body ? 1 : isExact ? blend : Math.max(0.35, blend * 0.7);
        if (share < 1) {
            previous.slerp(piece.rotation, (float) share, piece.rotation);
        }
    }
}
