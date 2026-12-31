package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.JuggernautUtils;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import org.bukkit.Sound;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.LivingEntity;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of a Juggernaut, worn by a creeper: it stomps along on four heavy feet, crouches and pounces, swells
 * and flashes white while its fuse burns, glows once lightning charged it, and falls on its side when it dies.
 */
public class JuggernautBody extends CreatureBody {

    private static final String MODEL_PATH = "creature/juggernaut/";
    private static final int SEAT_COUNT = 1;
    /**
     * What clients see it as. A creeper is thinner than this body and keeps its blue glow while it is invisible, and an
     * iron golem of the same height is as wide as its feet.
     */
    private static final StandIn STAND_IN = new StandIn(EntityTypes.IRON_GOLEM, 1.1);
    /** The width of the iron golem in blocks. */
    private static final double HIT_WIDTH = 1.4 * STAND_IN.scale();
    /** The only seat of the iron golem, which is on top of its 2.7 blocks. */
    private static final Vector3f SEAT = new Vector3f(0, (float) (2.7 * 8 * STAND_IN.scale()), 0);
    private static final float NAME_HEIGHT = 28;
    private static final float DEATH_LIFT = 6;

    /** How far the legs turn in their swing per block it walks. */
    private static final double SWING_PER_BLOCK = 2.2;
    /** The furthest the legs can swing between two poses while it still looks like walking. */
    private static final double MAX_SWING = 1.5;
    private static final double STILL_SPEED = 0.01;
    private static final double STRIDE = 32;
    private static final double MAX_HEAD_YAW = 50;
    private static final int POUNCE_TICKS = 24;
    private static final int LANDED_TICKS = 8;

    /** How many times it changes color while its fuse burns down, like a vanilla creeper. */
    private static final int FLASH_STEPS = 10;
    /** How much wider and taller it is right before it explodes. */
    private static final double SWOLLEN_WIDTH = 0.4;
    private static final double SWOLLEN_HEIGHT = 0.1;

    private final Joint body;
    private final Joint head;
    /** Its legs: front left, front right, back left and back right. */
    private final Joint[] legs = new Joint[4];
    /** Keeps several of them from moving in step. */
    private final int ageOffset = ThreadLocalRandom.current().nextInt(10000);
    /** The ages until which it crouches, pounces and catches itself after the landing. */
    private int crouchUntil;
    private int pounceUntil;
    private int landedUntil;
    private double walk;
    private double walkShare;

    /**
     * Creates the body of a Juggernaut.
     *
     * @param mob The creeper that wears the body.
     */
    public JuggernautBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, SEAT, NAME_HEIGHT);
        Piece bodyPiece = addPiece(MODEL_PATH + "body", null, 0, 4.46F, -0.3F);
        body = new Joint(bodyPiece);
        head = new Joint(addPiece(MODEL_PATH + "head", bodyPiece, 0, 15.61F, 1.93F));
        for (int i = 0; i < legs.length; i++) {
            String name = (i < 2 ? "leg_front" : "leg_back") + (i % 2 == 0 ? "_left" : "_right");
            legs[i] = new Joint(addPiece(MODEL_PATH + name, null, i % 2 == 0 ? 3.72F : -3.72F, 4.16F, i < 2 ? 3.81F : -3.57F));
        }
    }

    /**
     * Crouches and then pounces with its front feet ahead.
     *
     * @param ticks The ticks until it jumps.
     */
    public void pounce(int ticks) {
        crouchUntil = age + ticks;
        pounceUntil = crouchUntil + POUNCE_TICKS;
    }

    /**
     * Catches itself on its feet, as it landed.
     */
    public void land() {
        pounceUntil = age;
        landedUntil = age + LANDED_TICKS;
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new JuggernautBody(newMob);
    }

    @Override
    protected boolean canTurnHead() {
        return true;
    }

    @Override
    protected String getMarkerVariant() {
        return JuggernautUtils.MARKER_NAME;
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
     * Shows the flashes of its fuse on the very tick that they start, and moves the body along.
     */
    @Override
    public void tick() {
        boolean isWhite = (int) (getFuseShare() * FLASH_STEPS) % 2 == 1;
        boolean isCharged = mob instanceof Creeper creeper && creeper.isPowered();
        String variant = null;
        if (isCharged) {
            variant = isWhite ? "charged_white" : "charged";
        } else if (isWhite) {
            variant = "white";
        }
        body.piece.variant = variant;
        head.piece.variant = variant;
        for (Joint leg : legs) {
            leg.piece.variant = variant;
        }
        super.tick();
    }

    /**
     * Provides how far its fuse has burned down, from 0 to 1.
     */
    private double getFuseShare() {
        if (mob.isDead() || !(mob instanceof Creeper creeper)) {
            return 0;
        }
        // The client of a vanilla creeper also counts it as done two ticks early
        return Math.clamp((double) creeper.getFuseTicks() / Math.max(1, creeper.getMaxFuseTicks() - 2), 0, 1);
    }

    /**
     * Picks what it does at this moment and moves every joint towards that.
     */
    @Override
    protected void pose() {
        boolean isMoving = speed > STILL_SPEED && !mob.isDead();
        walk += isMoving ? Math.min(speed * SWING_PER_BLOCK * POSE_TICKS, MAX_SWING) : 0;
        playStep(walk, Sound.ENTITY_RAVAGER_STEP, 0.5F, 0.9F);
        walkShare += ((isMoving ? 1 : 0) - walkShare) * 0.6;

        double fuse = getFuseShare();
        double height = Math.abs(Math.cos(walk)) * 0.6 * walkShare;
        double share = 0.65;
        if (mob.isDead()) {
            poseDead();
            height = 0;
            share = 0.5;
        } else if (age < crouchUntil) {
            poseCrouching();
            height = -1.5;
        } else if (age < pounceUntil && !mob.isOnGround()) {
            posePouncing();
            height = 0;
            share = 0.8;
        } else if (age < landedUntil) {
            poseLanded();
            height = -1;
            share = 0.9;
        } else {
            poseStanding();
            if (fuse > 0) {
                poseTrembling(fuse);
            }
        }

        body.move(share);
        head.move(share);
        for (Joint leg : legs) {
            leg.move(share);
        }
        body.piece.offset.y += (float) ((height - body.piece.offset.y) * share);
        swell(fuse);
    }

    /**
     * Swells and wobbles exactly like a vanilla creeper, which is wider right before it explodes and hardly taller.
     */
    private void swell(double fuse) {
        double wobble = 1 + Math.sin(fuse * 100) * fuse * 0.01;
        double growth = Math.pow(fuse, 4);
        float width = (float) ((1 + growth * SWOLLEN_WIDTH) * wobble);
        stretch.set(width, (float) ((1 + growth * SWOLLEN_HEIGHT) / wobble), width);
    }

    private void poseStanding() {
        double breath = Math.sin((age + ageOffset) * 0.08);
        double step = Math.sin(walk) * walkShare;
        body.aim(breath * 0.8 + walkShare, step * 4, step * 4);
        head.aim(-breath * 0.8 - walkShare + Math.clamp(lookPitch, -30, 30), Math.clamp(-lookYaw - step * 4, -MAX_HEAD_YAW, MAX_HEAD_YAW), -step * 3);
        for (int i = 0; i < legs.length; i++) {
            // Two feet that are across from each other move together
            int side = i == 0 || i == 3 ? 1 : -1;
            legs[i].aim(step * side * STRIDE, 0, 0);
        }
    }

    /**
     * Shakes its head more and more, the shorter the fuse gets.
     */
    private void poseTrembling(double fuse) {
        head.wantedYaw += Math.sin(age * 2.6) * fuse * 3;
        head.wantedRoll += Math.sin(age * 3.1) * fuse * 2;
    }

    private void poseCrouching() {
        body.aim(12, Math.sin(age * 2.4) * 1.5, 0);
        head.aim(-14, 0, 0);
        aimLegs(0, 0);
    }

    private void posePouncing() {
        // Its nose goes up with the jump and down with the fall
        double tilt = Math.clamp(-climbSpeed * 45, -20, 16);
        body.aim(tilt, 0, 0);
        head.aim(-tilt * 0.7, 0, 0);
        aimLegs(-46, 44);
    }

    private void poseLanded() {
        body.aim(9, 0, 0);
        head.aim(-6, 0, 0);
        aimLegs(-14, 14);
    }

    private void poseDead() {
        body.aim(0, 0, 0);
        head.aim(10, 0, 12);
        for (int i = 0; i < legs.length; i++) {
            legs[i].aim(i == 0 || i == 3 ? 12 : -12, 0, 0);
        }
    }

    private void aimLegs(double front, double back) {
        for (int i = 0; i < legs.length; i++) {
            legs[i].aim(i < 2 ? front : back, 0, 0);
        }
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
