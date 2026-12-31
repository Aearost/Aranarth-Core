package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.utils.FlyingBoarUtils;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pig;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of a Flying Boar or its piglet, worn by a pig: it walks, grazes, stretches its wings, glides, and lowers its tusks to
 * charge.
 */
public class FlyingBoarBody extends CreatureBody {

    private static final String MODEL_PATH = "creature/flying_boar/";
    private static final int SEAT_COUNT = 1;
    /** The only seat of a pig in blocks at its normal size, for an adult and for a baby. */
    private static final double ADULT_SEAT = 0.86875;
    private static final double BABY_SEAT = 0.5;
    private static final float ADULT_NAME_HEIGHT = 14;
    private static final float BABY_NAME_HEIGHT = 9;
    /** The share of the room for bodies that a piglet takes up, as it has fewer pieces than other creatures. */
    private static final double BABY_ROOM_SHARE = 0.75;

    /** Blocks per tick below which it stands still. */
    private static final double STILL_SPEED = 0.01;
    private static final double MAX_STRIDE = 42;
    private static final double MAX_HEAD_YAW = 45;
    /** Degrees the legs are stretched out in the air. */
    private static final double FRONT_LEG_GLIDE = -52;
    private static final double BACK_LEG_GLIDE = 58;

    /** Degrees a wing turns back and down to lie along the flank. */
    private static final double FOLD_YAW = 84;
    private static final double FOLD_ROLL = -24;
    /** Degrees the feathers turn back to glide, and to show the wings on the ground. */
    private static final double GLIDE_DROP = 82;
    private static final double STRETCH_DROP = 24;
    private static final double BABY_FOLD = 0.8;
    /** Ticks a wing takes to go up and down again, which has to be several poses long. */
    private static final double ADULT_FLAP_TICKS = 12;
    private static final double BABY_FLAP_TICKS = 9;
    /** Ticks between two series of wing beats in the air, and how long one lasts. */
    private static final int GLIDE_PERIOD = 96;
    private static final int BEAT_TICKS = 32;

    /** Ticks between two times it grazes or stretches its wings, and how long both take. */
    private static final int GRAZE_PERIOD = 420;
    private static final int GRAZE_TICKS = 110;
    private static final int STRETCH_PERIOD = 940;
    private static final int STRETCH_TICKS = 70;

    private final boolean isBaby;
    private final Piece body;
    private final Piece head;
    private final Piece leftWing;
    private final Piece rightWing;
    /** The front legs and then the back legs of an adult, a left one followed by a right one, or the two pairs of a baby. */
    private final Piece[] legs;
    /** Keeps the members of a family from moving in step. */
    private final int ageOffset = ThreadLocalRandom.current().nextInt(GRAZE_PERIOD * STRETCH_PERIOD);
    private Stance stance = Stance.CALM;
    private boolean isGliding;
    private double walk;
    private double headYaw;
    private double headPitch;
    /** How far it is on its way from standing to gliding, from 0 to 1. */
    private double glideShare;
    private double beatShare;
    /** How the wings are held right now. */
    private double fold = 1;
    private double drop;
    private double lift;

    /**
     * Represents the moods of a Flying Boar.
     */
    public enum Stance {
        CALM, WINDUP, CHARGE
    }

    /**
     * Creates the body of a Flying Boar.
     *
     * @param mob The pig that wears the body.
     */
    public FlyingBoarBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, createSeat(mob), isBaby(mob) ? BABY_NAME_HEIGHT : ADULT_NAME_HEIGHT);
        isBaby = isBaby(mob);
        if (isBaby) {
            body = addPiece(MODEL_PATH + "baby_body", null, 0, 2.75F, -0.5F);
            head = addPiece(MODEL_PATH + "baby_head", body, 0, 3.75F, 1);
            leftWing = addPiece(MODEL_PATH + "baby_wing_left", body, 1.75F, 3.8F, 0.5F);
            rightWing = addPiece(MODEL_PATH + "baby_wing_right", body, -1.75F, 3.8F, 0.5F);
            legs = new Piece[]{
                    addPiece(MODEL_PATH + "baby_legs_front", body, 0, 1.5F, 0.7F),
                    addPiece(MODEL_PATH + "baby_legs_back", body, 0, 1.5F, -1.7F)
            };
            return;
        }
        body = addPiece(MODEL_PATH + "body", null, 0, 6.5F, 0);
        head = addPiece(MODEL_PATH + "head", null, 0, 7, 4);
        leftWing = addPiece(MODEL_PATH + "wing_left", body, 3, 8.5F, 2);
        rightWing = addPiece(MODEL_PATH + "wing_right", body, -3, 8.5F, 2);
        legs = new Piece[]{
                addPiece(MODEL_PATH + "leg_front_left", null, 1.95F, 4.5F, 3),
                addPiece(MODEL_PATH + "leg_front_right", null, -1.95F, 4.5F, 3),
                addPiece(MODEL_PATH + "leg_back_left", null, 1.8F, 4.5F, -3.6F),
                addPiece(MODEL_PATH + "leg_back_right", null, -1.8F, 4.5F, -3.6F)
        };
    }

    private static boolean isBaby(LivingEntity mob) {
        return !((Pig) mob).isAdult();
    }

    private static Vector3f createSeat(LivingEntity mob) {
        double height = isBaby(mob) ? BABY_SEAT : ADULT_SEAT;
        return new Vector3f(0, (float) (height * 8 * CustomMobType.FLYING_BOAR.getScale()), 0);
    }

    public void setStance(Stance stance) {
        this.stance = stance;
    }

    public void setGliding(boolean isGliding) {
        this.isGliding = isGliding;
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
     * Hides the pig with a skin that is fully see-through. Minimaps leave invisible mobs out, but show this one.
     */
    @Override
    protected void hideMob() {
        FlyingBoarUtils.hidePig((Pig) mob);
    }

    @Override
    protected void showMob() {
        FlyingBoarUtils.showPig((Pig) mob);
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new FlyingBoarBody(newMob);
    }

    @Override
    protected boolean canTurnHead() {
        return true;
    }

    /**
     * Plays the squeal of a hurt or dying Flying Boar, as the pig under it is silent.
     */
    @Override
    protected void handleHurt() {
        FlyingBoarUtils.playHurtSound((Pig) mob);
    }

    /**
     * Moves the legs, head and wings the way that belongs to what the Flying Boar is doing.
     */
    @Override
    protected void pose() {
        int time = age + ageOffset;
        boolean isInAir = isGliding && !mob.isDead();
        glideShare += ((isInAir ? 1 : 0) - glideShare) * 0.4;
        double groundShare = 1 - glideShare;
        boolean isStill = speed <= STILL_SPEED;
        boolean isIdle = isStill && !isInAir && stance == Stance.CALM && !mob.isDead();
        boolean isGrazing = isIdle && time % GRAZE_PERIOD < GRAZE_TICKS;
        boolean isStretching = isIdle && !isGrazing && time % STRETCH_PERIOD < STRETCH_TICKS;

        // The same swing as the legs of vanilla animals
        double pace = isStill ? 0 : Math.min(1, speed * (isBaby ? 6 : 4));
        walk += pace * (isBaby ? 0.95 : 0.6662) * POSE_TICKS;
        playStep(walk, Sound.ENTITY_PIG_STEP, isBaby ? 0.12F : 0.25F, isBaby ? 1.4F : 0.8F);
        double stride = Math.sin(walk) * Math.min(MAX_STRIDE, pace * 80) * groundShare;

        // Piglets bounce along
        double tilt = isBaby ? -stride * 0.18 : 0;
        double pitch = 4 * glideShare + tilt;
        body.turn(pitch, 0, Math.sin(time * 0.05) * 5 * glideShare);
        body.offset.y = isBaby ? (float) (Math.max(0, Math.cos(walk)) * pace * 0.6 * groundShare) : 0;

        turnHead(time, isGrazing, isStretching, pitch);
        turnLegs(time, stride);
        turnWings(time, isInAir, isStretching);
    }

    private void turnHead(int time, boolean isGrazing, boolean isStretching, double bodyPitch) {
        double wantedYaw = Math.clamp(-lookYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW) * (1 - glideShare * 0.6);
        double wantedPitch = Math.clamp(lookPitch, -20, 25) * (1 - glideShare);
        if (isGrazing) {
            wantedYaw = Math.sin(time * 0.06) * 14;
            wantedPitch = (isBaby ? 16 : 30) + Math.sin(time * 0.45) * 4;
        } else if (isStretching) {
            wantedPitch = -10;
        } else if (stance == Stance.CHARGE) {
            wantedYaw = 0;
            wantedPitch = 24;
        } else if (stance == Stance.WINDUP) {
            wantedPitch = 16 + Math.sin(time * 0.5) * 5;
        }
        headYaw += (wantedYaw - headYaw) * 0.5;
        headPitch += (wantedPitch - headPitch) * 0.5;
        // The head of a piglet is attached to its body, that of an adult is not
        head.turn(headPitch - (isBaby ? bodyPitch : 4 * glideShare), headYaw, 0);
    }

    private void turnLegs(int time, double stride) {
        double front = FRONT_LEG_GLIDE * glideShare;
        double back = BACK_LEG_GLIDE * glideShare;
        if (isBaby) {
            legs[0].turn(front + stride, 0, 0);
            legs[1].turn(back - stride, 0, 0);
            return;
        }
        // Scrapes the ground with one hoof before it charges
        boolean isScraping = stance == Stance.WINDUP && speed <= STILL_SPEED && glideShare < 0.1;
        legs[0].turn(isScraping ? -10 - Math.sin(time * 0.6) * 30 : front + stride, 0, 0);
        legs[1].turn(front - stride, 0, 0);
        legs[2].turn(back - stride, 0, 0);
        legs[3].turn(back + stride, 0, 0);
    }

    private void turnWings(int time, boolean isInAir, boolean isStretching) {
        double wantedFold = isBaby ? BABY_FOLD : 1;
        double wantedDrop = 0;
        double wantedLift = 0;
        double wantedBeat = 0;
        if (isInAir) {
            wantedFold = 0;
            wantedDrop = GLIDE_DROP;
            wantedLift = 8;
            // Piglets have to work a lot harder to stay up
            wantedBeat = time % GLIDE_PERIOD < BEAT_TICKS ? 32 : isBaby ? 22 : 0;
        } else if (isStretching) {
            wantedFold = 0;
            wantedDrop = STRETCH_DROP;
            wantedLift = 6;
            wantedBeat = 10;
        } else if (stance == Stance.WINDUP) {
            wantedFold = 0.55;
            wantedDrop = 10;
            wantedLift = 22;
        } else if (stance == Stance.CHARGE) {
            wantedFold = 0.8;
            wantedLift = 14;
        }

        fold += (wantedFold - fold) * 0.5;
        drop += (wantedDrop - drop) * 0.5;
        lift += (wantedLift - lift) * 0.5;
        beatShare += (wantedBeat - beatShare) * 0.5;
        double flap = lift + Math.sin(time * 2 * Math.PI / (isBaby ? BABY_FLAP_TICKS : ADULT_FLAP_TICKS)) * beatShare;
        turnWing(leftWing, 1, flap);
        turnWing(rightWing, -1, flap);
    }

    private void turnWing(Piece wing, int side, double flap) {
        wing.rotation.rotationZ((float) Math.toRadians(flap * side))
                .rotateX((float) Math.toRadians(drop))
                .rotateY((float) Math.toRadians(FOLD_YAW * side * fold))
                .rotateZ((float) Math.toRadians(FOLD_ROLL * side * fold));
    }
}
