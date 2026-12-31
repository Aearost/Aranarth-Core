package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.utils.TurtleDuckUtils;
import org.bukkit.Sound;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.LivingEntity;
import org.joml.Vector3f;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of a Turtle Duck or its duckling, worn by a chicken: it waddles, paddles, dabbles for food, sits down to rest and
 * nips whoever hurt its young.
 */
public class TurtleDuckBody extends CreatureBody {

    private static final String MODEL_PATH = "creature/turtle_duck/";
    private static final int SEAT_COUNT = 1;
    /** The only seat of a chicken in blocks at its normal size, for an adult and for a baby. */
    private static final double ADULT_SEAT = 0.7;
    private static final double BABY_SEAT = 0.375;
    private static final float ADULT_NAME_HEIGHT = 10;
    private static final float BABY_NAME_HEIGHT = 6.5F;
    /** The share of the room for bodies that a duckling takes up, as it has far fewer pieces than other creatures. */
    private static final double BABY_ROOM_SHARE = 0.5;

    /** Blocks per tick below which it stands still. */
    private static final double STILL_SPEED = 0.01;
    private static final double MAX_STRIDE = 38;
    private static final double MAX_HEAD_YAW = 60;
    /** Degrees the legs point back in the water, and how far they paddle. */
    private static final double PADDLE_REST = 30;
    private static final double PADDLE_STRIDE = 34;
    /** Degrees the body and the head tip down to look for food under water. */
    private static final double DABBLE_BODY_PITCH = 64;
    private static final double DABBLE_HEAD_PITCH = 28;
    /** Degrees the legs are folded back at while it sits, and how far the body is lowered for that. */
    private static final double SIT_LEG_PITCH = -78;
    private static final float ADULT_SIT_DROP = 1.05F;
    private static final float BABY_SIT_DROP = 0.35F;
    /** Degrees the head turns to lie on its own back. */
    private static final double NAP_YAW = 150;
    private static final int NIP_POSES = 3;
    /** The share of the way to a new stance that it moves every pose. */
    private static final double STANCE_CHANGE = 0.3;

    private final boolean isBaby;
    private final Piece body;
    private final Piece head;
    /** The legs of an adult, or null for a baby, whose feet are part of its body. */
    private final Piece leftLeg;
    private final Piece rightLeg;
    /** Keeps the ducks of a family from moving in step. */
    private final int ageOffset = ThreadLocalRandom.current().nextInt(1000);
    private Stance stance = Stance.LAND;
    private boolean isAngry;
    private int nipPoses;
    private double walk;
    private double headYaw;
    private double headPitch;
    /** How far it is in each of these, from 0 to 1. */
    private double swimShare;
    private double dabbleShare;
    private double restShare;
    private double angerShare;

    /**
     * Represents the ways a Turtle Duck can hold itself.
     */
    public enum Stance {
        LAND, SWIM, DABBLE, REST
    }

    /**
     * Creates the body of a Turtle Duck.
     *
     * @param mob The chicken that wears the body.
     */
    public TurtleDuckBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, createSeat(mob), isBaby(mob) ? BABY_NAME_HEIGHT : ADULT_NAME_HEIGHT);
        isBaby = isBaby(mob);
        if (isBaby) {
            body = addPiece(MODEL_PATH + "baby_body", null, 0, 1, 0);
            head = addPiece(MODEL_PATH + "baby_head", body, 0, 1.7F, 0.6F);
            leftLeg = null;
            rightLeg = null;
            return;
        }
        body = addPiece(MODEL_PATH + "body", null, 0, 2.5F, 0);
        head = addPiece(MODEL_PATH + "head", body, 0, 5, 2.5F);
        leftLeg = addPiece(MODEL_PATH + "leg_left", body, 1, 1.3F, 0.25F);
        rightLeg = addPiece(MODEL_PATH + "leg_right", body, -1, 1.3F, 0.25F);
    }

    private static boolean isBaby(LivingEntity mob) {
        return !((Chicken) mob).isAdult();
    }

    private static Vector3f createSeat(LivingEntity mob) {
        double height = isBaby(mob) ? BABY_SEAT : ADULT_SEAT;
        return new Vector3f(0, (float) (height * 8 * CustomMobType.TURTLE_DUCK.getScale()), 0);
    }

    /**
     * Makes the Turtle Duck hold itself in another way.
     *
     * @param stance The way it holds itself.
     */
    public void setStance(Stance stance) {
        this.stance = stance;
    }

    /**
     * Makes a mother stretch her neck to chase somebody, or calm down again.
     *
     * @param isAngry True if she is angry.
     */
    public void setAngry(boolean isAngry) {
        this.isAngry = isAngry;
    }

    /**
     * Makes the head snap at something once.
     */
    public void nip() {
        nipPoses = NIP_POSES;
    }

    /**
     * Provides whether this is the body of a baby, which has to be replaced once it grows up.
     *
     * @return True if it is.
     */
    public boolean isBaby() {
        return isBaby;
    }

    @Override
    public double getRoomShare() {
        return isBaby ? BABY_ROOM_SHARE : super.getRoomShare();
    }

    /**
     * Hides the chicken with a skin that is fully see-through. Minimaps leave invisible mobs out, but show this one.
     */
    @Override
    protected void hideMob() {
        TurtleDuckUtils.hideChicken((Chicken) mob);
    }

    @Override
    protected void showMob() {
        TurtleDuckUtils.showChicken((Chicken) mob);
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new TurtleDuckBody(newMob);
    }

    @Override
    protected boolean canTurnHead() {
        return true;
    }

    /**
     * Plays the squawk of a hurt or dying Turtle Duck, as the chicken under it is silent.
     */
    @Override
    protected void handleHurt() {
        TurtleDuckUtils.playHurtSound((Chicken) mob);
    }

    /**
     * Moves the body, head and legs the way that belongs to what the Turtle Duck is doing.
     */
    @Override
    protected void pose() {
        int time = age + ageOffset;
        boolean isInWater = stance == Stance.SWIM || stance == Stance.DABBLE;
        swimShare = approach(swimShare, isInWater);
        dabbleShare = approach(dabbleShare, stance == Stance.DABBLE);
        restShare = approach(restShare, stance == Stance.REST);
        angerShare = approach(angerShare, isAngry);
        double landShare = Math.max(0, 1 - swimShare - restShare);

        double pace = speed > STILL_SPEED ? Math.min(1, speed * (isBaby ? 9 : 6)) : 0;
        walk += pace * (isBaby ? 0.95 : 0.7) * POSE_TICKS;
        playStep(walk, Sound.ENTITY_CHICKEN_STEP, isBaby ? 0.1F : 0.2F, isBaby ? 1.5F : 1F);
        double step = Math.sin(walk);

        double waddle = step * pace * (isBaby ? 8 : 5) * landShare + Math.sin(time * 0.3) * (isBaby ? 3 : 1.5) * swimShare
                + Math.sin(time * 0.9) * 4 * dabbleShare;
        double lean = DABBLE_BODY_PITCH * dabbleShare + 12 * angerShare * (1 - dabbleShare) + Math.sin(time * 0.1) * 1.5;
        body.turn(lean, 0, waddle);
        body.offset.y = (float) (-(isBaby ? BABY_SIT_DROP : ADULT_SIT_DROP) * restShare + Math.abs(Math.cos(walk)) * pace * 0.2 * landShare);

        double wantedYaw = Math.clamp(-lookYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW) * (1 - dabbleShare) * (1 - restShare);
        double wantedPitch = Math.clamp(lookPitch, -20, 25) * (1 - dabbleShare) * (1 - restShare) + DABBLE_HEAD_PITCH * dabbleShare
                + 15 * restShare - lean * (1 - dabbleShare) * 0.5;
        if (!isBaby) {
            // Ducklings are too round to lay their head on their own back
            wantedYaw += NAP_YAW * restShare;
        }
        if (nipPoses > 0) {
            nipPoses--;
            wantedPitch += 40;
        }
        headYaw += (wantedYaw - headYaw) * 0.5;
        headPitch += (wantedPitch - headPitch) * 0.6;
        head.turn(headPitch, headYaw, -waddle * 0.5);

        if (Objects.nonNull(leftLeg)) {
            double stride = step * pace * MAX_STRIDE * landShare;
            double paddle = Math.sin(time * 0.6) * PADDLE_STRIDE * (0.3 + 0.7 * pace) * swimShare;
            double rest = PADDLE_REST * swimShare + SIT_LEG_PITCH * restShare;
            leftLeg.turn(rest + stride + paddle, 0, 0);
            rightLeg.turn(rest - stride - paddle, 0, 0);
        }
    }

    private static double approach(double share, boolean isActive) {
        return share + ((isActive ? 1 : 0) - share) * STANCE_CHANGE;
    }
}
