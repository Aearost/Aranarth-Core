package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.NightstalkerUtils;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of a Nightstalker, worn by an enderman: it creeps along hunched over, tears its jaw open and trembles
 * while somebody stares at it, runs with its claws ahead, and falls on its side when it dies. The core in its chest flares
 * up while it hunts.
 */
public class NightstalkerBody extends CreatureBody {

    private static final String MODEL_PATH = "creature/nightstalker/";
    private static final String LIT_VARIANT = "lit";
    private static final int SEAT_COUNT = 1;
    /**
     * What clients see it as. An enderman still shows its glowing eyes while it is invisible, and a skeleton of the same
     * height is as wide as its shoulders.
     */
    private static final StandIn STAND_IN = new StandIn(EntityTypes.SKELETON, 1.9);
    /** The width of the skeleton in blocks. */
    private static final double HIT_WIDTH = 0.6 * STAND_IN.scale();
    /** The only seat of the skeleton, which is on top of its 1.99 blocks. */
    private static final Vector3f SEAT = new Vector3f(0, (float) (1.99 * 8 * STAND_IN.scale()), 0);
    private static final float NAME_HEIGHT = 36;
    private static final float DEATH_LIFT = 4;

    /** How far the legs turn in their swing per block it creeps, and per block it runs. */
    private static final double SWING_PER_BLOCK = 1.6;
    private static final double RUN_SWING_PER_BLOCK = 1.08;
    /** The furthest the legs can swing between two poses while it still looks like walking. */
    private static final double MAX_SWING = 1.5;
    private static final double STILL_SPEED = 0.01;
    /** The blocks per tick from which it runs instead of creeping. */
    private static final double RUN_SPEED = 0.3;
    private static final double STRIDE = 30;
    private static final double RUN_STRIDE = 46;
    private static final double MAX_HEAD_YAW = 50;
    private static final double CLOSED_JAW = -17;
    private static final double OPEN_JAW = 17;
    private static final int CLAW_TICKS = 7;
    /** The blocks from which it raises its claw for a hit. */
    private static final double READY_DISTANCE = 3.5;
    /** The blocks from which it still sees whoever it is after. */
    private static final double HUNT_DISTANCE = 70;

    private final Joint body;
    private final Joint head;
    private final Joint jaw;
    /** Each of its limbs, first the left one and then the right one. */
    private final Joint[] arms = new Joint[2];
    private final Joint[] claws = new Joint[2];
    private final Joint[] legs = new Joint[2];
    private final Joint[] shins = new Joint[2];
    /** Keeps several of them from moving in step. */
    private final int ageOffset = ThreadLocalRandom.current().nextInt(10000);
    /** The age until which its claw comes down. */
    private int clawUntil;
    /** The arm of its next hit, 0 for the left one and 1 for the right one. */
    private int clawArm = 1;
    private double walk;
    private double walkShare;

    /**
     * Creates the body of a Nightstalker.
     *
     * @param mob The enderman that wears the body.
     */
    public NightstalkerBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, SEAT, NAME_HEIGHT);
        Piece bodyPiece = addPiece(MODEL_PATH + "body", null, 0, 16, -1.5F);
        body = new Joint(bodyPiece);
        Piece headPiece = addPiece(MODEL_PATH + "head", bodyPiece, 0, 24, 2.5F);
        head = new Joint(headPiece);
        jaw = new Joint(addPiece(MODEL_PATH + "jaw", headPiece, 0, 23.5F, 3.3F));
        for (int i = 0; i < 2; i++) {
            String side = i == 0 ? "_left" : "_right";
            int sign = i == 0 ? 1 : -1;
            Piece arm = addPiece(MODEL_PATH + "arm" + side, bodyPiece, sign * 3.2F, 24, 2);
            arms[i] = new Joint(arm);
            claws[i] = new Joint(addPiece(MODEL_PATH + "claw" + side, arm, sign * 5.2F, 15.7F, 2.95F));
            Piece leg = addPiece(MODEL_PATH + "leg" + side, null, sign * 1.3F, 16, -1.5F);
            legs[i] = new Joint(leg);
            shins[i] = new Joint(addPiece(MODEL_PATH + "shin" + side, leg, sign * 2, 9.65F, 1.45F));
        }
    }

    /**
     * Brings a claw down, the other one than last time.
     */
    public void claw() {
        if (age >= clawUntil) {
            clawArm = 1 - clawArm;
        }
        clawUntil = age + CLAW_TICKS;
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new NightstalkerBody(newMob);
    }

    @Override
    protected boolean canTurnHead() {
        return true;
    }

    @Override
    protected String getMarkerVariant() {
        return NightstalkerUtils.MARKER_NAME;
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
        boolean isRunning = speed > RUN_SPEED;
        boolean isHunting = !mob.isDead() && CustomMobUtils.isTargetWithin(mob, HUNT_DISTANCE);
        walk += isMoving ? Math.min(speed * (isRunning ? RUN_SWING_PER_BLOCK : SWING_PER_BLOCK) * POSE_TICKS, MAX_SWING) : 0;
        playStep(walk, Sound.BLOCK_SCULK_STEP, 0.7F, 0.6F);
        walkShare += ((isMoving ? 1 : 0) - walkShare) * 0.6;

        double share = 0.65;
        if (mob.isDead()) {
            poseDead();
            share = 0.5;
        } else if (isRunning) {
            poseRunning();
            share = 0.85;
        } else {
            poseCreeping();
        }
        if (isHunting) {
            jaw.aim(OPEN_JAW + Math.sin(age * 1.7) * 4, 0, 0);
            if (age < clawUntil) {
                poseClaw();
                share = 0.9;
            } else if (NightstalkerUtils.isStaredAtByTarget(mob)) {
                poseTrembling();
            } else if (CustomMobUtils.isTargetWithin(mob, READY_DISTANCE)) {
                poseReady();
            }
        }

        body.piece.variant = isHunting ? LIT_VARIANT : null;
        body.move(share);
        head.move(share);
        jaw.move(share);
        for (int i = 0; i < 2; i++) {
            arms[i].move(share);
            claws[i].move(share);
            legs[i].move(share);
            shins[i].move(share);
        }
        body.piece.offset.y = (float) (Math.abs(Math.cos(walk)) * 0.8 * walkShare);
        showSpecks();
    }

    /**
     * Shows the purple specks around it, which the client only draws around a real enderman.
     */
    private void showSpecks() {
        if (!mob.isDead()) {
            Location middle = mob.getLocation().add(0, 1.8, 0);
            middle.getWorld().spawnParticle(Particle.PORTAL, middle, 2, 0.4, 0.8, 0.4, 0.6);
        }
    }

    /**
     * Creeps along on its bent legs with its arms hanging down, or only breathes while it stands still.
     */
    private void poseCreeping() {
        double breath = Math.sin((age + ageOffset) * 0.07);
        double step = Math.sin(walk) * walkShare;
        body.aim(breath * 1.2 + walkShare * 5, step * 5, -step * 2);
        aimHead(-breath * 1.2 - walkShare * 5, step * 5);
        jaw.aim(CLOSED_JAW + breath * 1.5, 0, 0);
        aimLegs(STRIDE, 8, 26);
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            arms[i].aim(step * side * 20 + breath * side * 2.5, 0, side * 2);
            claws[i].aim(-4 - 5 * walkShare - Math.max(0, -step * side) * 14, 0, 0);
        }
    }

    /**
     * Runs bent over, with both claws stretched out ahead.
     */
    private void poseRunning() {
        double step = Math.sin(walk);
        body.aim(16, step * 5, -step * 2);
        aimHead(-12, step * 5);
        jaw.aim(CLOSED_JAW, 0, 0);
        aimLegs(RUN_STRIDE, 16, 46);
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            arms[i].aim(-46 + step * side * 20, 0, side * 10);
            claws[i].aim(-46 - step * side * 12, 0, 0);
        }
    }

    /**
     * Swings its legs, each of which bends while it comes forward.
     */
    private void aimLegs(double stride, double hipLift, double kneeLift) {
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            double step = Math.sin(walk) * walkShare * side;
            double lift = Math.max(0, Math.cos(walk) * side) * walkShare;
            legs[i].aim(-step * stride - lift * hipLift, 0, 0);
            shins[i].aim(lift * kneeLift - Math.max(0, step) * 4, 0, 0);
        }
    }

    /**
     * Shakes all over with its arms spread, because its target looks it in the eyes.
     */
    private void poseTrembling() {
        body.wantedPitch -= 5;
        body.wantedYaw += Math.sin(age * 2.7) * 2.5;
        head.wantedPitch -= 8;
        head.wantedRoll += Math.sin(age * 2.1) * 4;
        for (int i = 0; i < 2; i++) {
            arms[i].aim(-10, 0, i == 0 ? 24 : -24);
            claws[i].aim(-36 + Math.sin(age * 2.3 + i) * 4, 0, 0);
        }
    }

    /**
     * Raises one claw over its head, while its legs keep walking.
     */
    private void poseReady() {
        int side = clawArm == 0 ? 1 : -1;
        body.aim(-6, side * 22, 0);
        aimHead(4, side * 22);
        arms[clawArm].aim(-150, 0, side * 22);
        claws[clawArm].aim(-40, 0, 0);
        arms[1 - clawArm].aim(26, 0, -side * 18);
        claws[1 - clawArm].aim(-40, 0, 0);
    }

    private void poseClaw() {
        // The arm was already switched to the next one
        int arm = 1 - clawArm;
        int side = arm == 0 ? 1 : -1;
        body.aim(20, -side * 30, 0);
        aimHead(-14, -side * 30);
        arms[arm].aim(-42, 0, -side * 34);
        claws[arm].aim(-8, 0, 0);
        arms[1 - arm].aim(26, 0, -side * 18);
        claws[1 - arm].aim(-40, 0, 0);
        legs[1 - arm].aim(-24, 0, 0);
        shins[1 - arm].aim(16, 0, 0);
        legs[arm].aim(16, 0, 0);
        shins[arm].aim(0, 0, 0);
    }

    private void poseDead() {
        body.aim(0, 0, 0);
        head.aim(14, 0, 14);
        jaw.aim(12, 0, 0);
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            arms[i].aim(side * 14, 0, side * 10);
            claws[i].aim(-10, 0, 0);
            legs[i].aim(side * 10, 0, 0);
            shins[i].aim(0, 0, 0);
        }
    }

    /**
     * Turns the head to where it looks, which its body may be turned away from.
     */
    private void aimHead(double pitch, double bodyYaw) {
        head.aim(pitch + Math.clamp(lookPitch, -35, 35), Math.clamp(-lookYaw - bodyYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW), 0);
    }
}
