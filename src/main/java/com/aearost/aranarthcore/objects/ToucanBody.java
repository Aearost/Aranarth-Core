package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.enums.ToucanColor;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.ToucanUtils;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Parrot;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the body of a Toucan, worn by a parrot: it perches with folded wings, looks around, bobs its beak, and
 * leans forward and flaps to fly.
 */
public class ToucanBody extends CreatureBody {

    private static final String MODEL_PATH = "creature/toucan/";
    private static final int SEAT_COUNT = 1;
    /** The only seat of a parrot, which is 0.4625 blocks up at its normal size. */
    private static final Vector3f SEAT = new Vector3f(0, (float) (0.4625 * 8 * CustomMobType.TOUCAN.getScale()), 0);
    private static final float NAME_HEIGHT = 11;

    /** Blocks per tick below which the Toucan stands still. */
    private static final double STILL_SPEED = 0.01;
    /** How far the body leans forward in the air. */
    private static final double FLY_LEAN = 42;
    /** Ticks a wing takes to go up and down again, which has to be several poses long. */
    private static final int FLAP_TICKS = 12;
    private static final double FLAP_ANGLE = 36;
    /** Ticks between two glides, and for how many of those the wings beat. */
    private static final int GLIDE_PERIOD = 84;
    private static final int BEAT_TICKS = 60;
    /** Blocks climbed per tick from which the wings never rest. */
    private static final double CLIMB_SPEED = 0.03;
    /** Ticks between two beak bobs, and how long one lasts. */
    private static final int BOB_PERIOD = 110;
    private static final int BOB_TICKS = 24;
    private static final double MAX_HEAD_YAW = 60;
    /** How far a folded wing points down to the back in the model. */
    private static final double WING_SLOPE = Math.toRadians(37);
    private static final Quaternionf LEFT_SPREAD = createSpread(1);
    private static final Quaternionf RIGHT_SPREAD = createSpread(-1);

    private final Piece body;
    private final Piece head;
    private final Piece leftWing;
    private final Piece rightWing;
    private final Piece tail;
    /** Keeps the two birds of a pair from moving in step. */
    private final int ageOffset = ThreadLocalRandom.current().nextInt(GLIDE_PERIOD * BOB_PERIOD);
    private ToucanColor color;
    /** How far the Toucan is from perching to flying, from 0 to 1. */
    private double flyShare;
    private double beatShare;
    private double headYaw;
    private double headPitch;

    /**
     * Creates the body of a Toucan.
     *
     * @param mob The parrot that wears the body.
     */
    public ToucanBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, SEAT, NAME_HEIGHT);
        body = addPiece(MODEL_PATH + "body", null, 0, 3.5F, 0);
        head = addPiece(MODEL_PATH + "head", body, 0, 5.5F, 0.75F);
        leftWing = addPiece(MODEL_PATH + "wing_left", body, 1.6F, 5, 0.5F);
        rightWing = addPiece(MODEL_PATH + "wing_right", body, -1.6F, 5, 0.5F);
        tail = addPiece(MODEL_PATH + "tail", body, 0, 3, -2);
        setColor(ToucanUtils.getColor(mob));
    }

    /**
     * Works out how a folded wing turns to be spread: its tip to the side, and its lower edge to the front.
     *
     * @param side 1 for the left wing, -1 for the right wing.
     */
    static Quaternionf createSpread(int side) {
        Vector3f tip = new Vector3f(0, (float) -Math.sin(WING_SLOPE), (float) -Math.cos(WING_SLOPE));
        Vector3f outside = new Vector3f(side, 0, 0);
        Vector3f lowerEdge = tip.cross(outside, new Vector3f()).mul(side);
        Matrix3f folded = new Matrix3f(tip, outside, lowerEdge);
        Matrix3f spread = new Matrix3f(new Vector3f(side, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1));
        return new Quaternionf().setFromNormalized(spread.mul(folded.transpose()));
    }

    /**
     * Gives every piece the color of the Toucan.
     *
     * @param color The color.
     */
    public void setColor(ToucanColor color) {
        this.color = color;
        for (Piece piece : new Piece[]{body, head, leftWing, rightWing, tail}) {
            piece.variant = color.getModelName();
        }
    }

    /**
     * Hides the parrot, and keeps it from talking and copying the sounds of monsters.
     */
    @Override
    protected void hideMob() {
        super.hideMob();
        mob.setSilent(true);
    }

    @Override
    protected void showMob() {
        ToucanUtils.showParrot((Parrot) mob);
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new ToucanBody(newMob);
    }

    @Override
    protected boolean canTurnHead() {
        return true;
    }

    @Override
    protected String getMarkerVariant() {
        return color.getMarkerName();
    }

    @Override
    protected String getMarkerName() {
        return CustomMobType.TOUCAN.getDisplayName();
    }

    /**
     * Plays the sounds of a hurt or dying parrot, which it does not make itself as it is silent.
     */
    @Override
    protected void handleHurt() {
        Sound sound = mob.isDead() ? Sound.ENTITY_PARROT_DEATH : Sound.ENTITY_PARROT_HURT;
        CustomMobUtils.playSound(mob.getLocation(), sound, 1F, 0.8F);
    }

    /**
     * Folds the wings to perch and look around, or spreads and flaps them to fly.
     */
    @Override
    protected void pose() {
        int time = age + ageOffset;
        boolean isFlying = !mob.isOnGround() && !mob.isInsideVehicle() && !mob.isDead();
        flyShare += ((isFlying ? 1 : 0) - flyShare) * 0.4;
        double perchShare = 1 - flyShare;

        // A few beats and then a glide, the way toucans fly
        boolean isBeating = time % GLIDE_PERIOD < BEAT_TICKS || climbSpeed > CLIMB_SPEED;
        beatShare += ((isBeating ? 1 : 0) - beatShare) * 0.55;
        double beat = Math.sin(time * 2 * Math.PI / FLAP_TICKS) * beatShare;
        double flap = (beat * FLAP_ANGLE + 8) * flyShare;
        double lean = FLY_LEAN * flyShare;
        // Rocks from side to side when it walks
        double waddle = !isFlying && speed > STILL_SPEED ? Math.sin(time * 0.8) * 7 * perchShare : 0;

        double wantedPitch = Math.clamp(lookPitch, -30, 30) * perchShare;
        int bobTime = time % BOB_PERIOD;
        if (bobTime < BOB_TICKS) {
            wantedPitch += Math.sin((double) bobTime / BOB_TICKS * Math.PI * 4) * 13 * perchShare;
        }
        headYaw += (Math.clamp(-lookYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW) - headYaw) * 0.6;
        headPitch += (wantedPitch - headPitch) * 0.7;

        body.turn(lean, 0, waddle);
        head.turn(headPitch - lean, headYaw, -waddle);
        // The tail balances the head
        tail.turn(-18 * flyShare + 4 * beat * flyShare - headPitch * 0.4 * perchShare, 0, 0);
        turnWing(leftWing, LEFT_SPREAD, lean, flap);
        turnWing(rightWing, RIGHT_SPREAD, lean, -flap);
    }

    private void turnWing(Piece wing, Quaternionf spread, double lean, double flap) {
        // The wings stay level while the body they are attached to leans forward
        wing.rotation.rotationX((float) Math.toRadians(-lean))
                .rotateZ((float) Math.toRadians(flap))
                .mul(new Quaternionf().slerp(spread, (float) flyShare));
    }
}
