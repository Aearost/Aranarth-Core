package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.BroodmotherUtils;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of a Broodmother, worn by a spider: she breathes, walks on alternating legs, turns upright to
 * climb, spreads her fangs to attack, and rolls onto her back when she dies.
 */
public class BroodmotherBody extends CreatureBody {

    private static final String MODEL_PATH = "creature/broodmother/";
    private static final int SEAT_COUNT = 1;
    /**
     * What clients see her as. They draw the glowing eyes of a spider even while it is invisible, and a silverfish of
     * this size has none, fits just inside her hitbox and carries its rider at nearly the same height.
     */
    private static final StandIn STAND_IN = new StandIn(EntityTypes.SILVERFISH, 6);
    /** The only seat of the silverfish, which is 0.2375 blocks up at its normal size. */
    private static final Vector3f SEAT = new Vector3f(0, (float) (0.2375 * 8 * STAND_IN.scale()), 0);
    private static final float NAME_HEIGHT = 19;

    private static final int LEG_PAIRS = 4;
    /** Where each pair of legs starts, from front to back. */
    private static final float[] LEG_Z = {5, 3.5F, 2, 0.5F};
    /** How far the legs turn in their swing per block she moves. */
    private static final double SWING_PER_BLOCK = 1.9;
    /** The furthest the legs can swing between two poses while it still looks like walking. */
    private static final double MAX_SWING = 1.7;
    private static final double STILL_SPEED = 0.01;
    private static final double STRIDE = 22;
    private static final double STEP_HEIGHT = 16;
    private static final double MAX_HEAD_YAW = 35;

    /** Blocks climbed per tick from which she is really going up a wall instead of only bumping into one. */
    private static final double CLIMB_SPEED = 0.05;
    private static final float CLIMB_LEAN = -78;
    /** How high she lies on her back, as the turn goes around her feet. */
    private static final float DEATH_LIFT = 16.5F;

    private final Piece body;
    private final Piece head;
    private final Piece leftFang;
    private final Piece rightFang;
    /** A left leg followed by the right leg across from it, from front to back. */
    private final Piece[] legs = new Piece[LEG_PAIRS * 2];
    /** Keeps several of them from moving in step. */
    private final int ageOffset = ThreadLocalRandom.current().nextInt(10000);
    /** The age until which the fangs are spread. */
    private int fangsUntil;
    private double walk;
    private double walkShare;
    private double headYaw;
    private double headPitch;
    private double fangShare;
    /** How far her legs are curled up in death, from 0 to 1. */
    private double curlShare;

    /**
     * Creates the body of a Broodmother.
     *
     * @param mob The spider that wears the body.
     */
    public BroodmotherBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, SEAT, NAME_HEIGHT);
        body = addPiece(MODEL_PATH + "body", null, 0, 8, 2);
        head = addPiece(MODEL_PATH + "head", body, 0, 8, 4.5F);
        leftFang = addPiece(MODEL_PATH + "fang_left", head, 1.9F, 6.25F, 10.5F);
        rightFang = addPiece(MODEL_PATH + "fang_right", head, -1.9F, 6.25F, 10.5F);
        for (int pair = 0; pair < LEG_PAIRS; pair++) {
            legs[pair * 2] = addPiece(MODEL_PATH + "leg_left_" + (pair + 1), null, 3, 8, LEG_Z[pair]);
            legs[pair * 2 + 1] = addPiece(MODEL_PATH + "leg_right_" + (pair + 1), null, -3, 8, LEG_Z[pair]);
        }
    }

    /**
     * Spreads her fangs and lifts her front legs for a moment.
     *
     * @param ticks How long it lasts.
     */
    public void spreadFangs(int ticks) {
        fangsUntil = age + ticks;
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new BroodmotherBody(newMob);
    }

    @Override
    protected boolean canTurnHead() {
        return true;
    }

    @Override
    protected String getMarkerVariant() {
        return BroodmotherUtils.MARKER_NAME;
    }

    @Override
    public StandIn getStandIn() {
        return STAND_IN;
    }

    /**
     * Turns her upright against the wall she climbs.
     */
    @Override
    protected float getLean() {
        return !mob.isDead() && mob.isClimbing() && climbSpeed > CLIMB_SPEED ? CLIMB_LEAN : 0;
    }

    @Override
    protected float getDeathRoll() {
        return 180;
    }

    /**
     * Keeps her on the ground while she rolls over, with some extra room for her width halfway.
     */
    @Override
    protected float getDeathLift(float share) {
        return DEATH_LIFT * share + 4 * (float) Math.sin(Math.PI * share);
    }

    /**
     * Moves her legs in two sets of four, turns her head, and spreads or closes her fangs.
     */
    @Override
    protected void pose() {
        int time = age + ageOffset;
        boolean isDead = mob.isDead();
        boolean isMoving = speed > STILL_SPEED && !isDead;
        boolean isAttacking = age < fangsUntil && !isDead;
        walk += isMoving ? Math.min(speed * SWING_PER_BLOCK * POSE_TICKS, MAX_SWING) : 0;
        playStep(walk, Sound.ENTITY_SPIDER_STEP, 0.5F, 0.6F);
        walkShare += ((isMoving ? 1 : 0) - walkShare) * 0.6;
        fangShare += ((isAttacking ? 1 : 0) - fangShare) * 0.75;
        curlShare += ((isDead ? 1 : 0) - curlShare) * 0.4;

        double breath = isDead ? 0 : Math.sin(time * 0.085);
        body.turn(breath * 1.1 - fangShare * 4, 0, 0);
        body.offset.y = (float) (breath * 0.12 + Math.abs(Math.sin(walk)) * 0.35 * walkShare);
        headYaw += (Math.clamp(-lookYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW) - headYaw) * 0.6;
        headPitch += (Math.clamp(lookPitch, -25, 25) - 12 * fangShare - headPitch) * 0.7;
        head.turn(headPitch, headYaw, 0);
        // The tips of the fangs move a little while she waits
        double twitch = isDead ? 0 : Math.max(0, Math.sin(time * 0.06)) * 3;
        leftFang.turn(-14 * fangShare, 0, 26 * fangShare + twitch);
        rightFang.turn(-14 * fangShare, 0, -26 * fangShare - twitch);

        for (int i = 0; i < legs.length; i++) {
            poseLeg(i / 2, i % 2 == 0 ? 1 : -1, legs[i]);
        }
    }

    private void poseLeg(int pair, int side, Piece leg) {
        // Legs next to and across from each other are never lifted together
        double phase = walk + (pair + (side > 0 ? 0 : 1)) % 2 * Math.PI;
        double reach = STRIDE * Math.sin(phase) * walkShare;
        double lift = STEP_HEIGHT * Math.max(0, Math.cos(phase)) * walkShare;
        if (pair == 0) {
            reach += 18 * fangShare;
            lift += 34 * fangShare;
        } else if (pair == 1) {
            lift += 10 * fangShare;
        }
        lift -= (38 + pair * 3) * curlShare;
        leg.turn(0, -side * reach, side * lift);
    }
}
