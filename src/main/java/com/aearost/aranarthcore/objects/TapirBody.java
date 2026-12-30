package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.utils.TapirUtils;
import com.aearost.aranarthcore.utils.WildPigUtils;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pig;
import org.joml.Vector3f;

/**
 * Represents the body of a Tapir, worn by a pig: it walks, looks around, and puts its trunk to the ground to dig.
 */
public class TapirBody extends CreatureBody {

    private static final String MODEL_PATH = "creature/tapir/";
    private static final int SEAT_COUNT = 1;
    /** The only seat of a pig, which is 0.86875 blocks up at its normal size. */
    private static final Vector3f SEAT = new Vector3f(0, (float) (0.86875 * 8 * CustomMobType.TAPIR.getScale()), 0);
    private static final float NAME_HEIGHT = 14;

    /** Blocks per tick below which the Tapir stands still. */
    private static final double STILL_SPEED = 0.01;
    private static final double MAX_STRIDE = 38;
    private static final double MAX_HEAD_YAW = 45;
    /** How far the head goes down for the trunk to touch the ground. */
    private static final double DIG_PITCH = 35;

    private final Piece head;
    /** The front legs and then the back legs, a left one followed by a right one. */
    private final Piece[] legs = new Piece[4];
    private double walk;
    private double headYaw;
    private double headPitch;
    private boolean isDigging;
    /** How far the trunk is on its way to the ground, from 0 to 1. */
    private double digShare;

    /**
     * Creates the body of a Tapir.
     *
     * @param mob The pig that wears the body.
     */
    public TapirBody(LivingEntity mob) {
        super(mob, SEAT_COUNT, SEAT, NAME_HEIGHT);
        addPiece(MODEL_PATH + "body", null, 0, 6.5F, 0);
        head = addPiece(MODEL_PATH + "head", null, 0, 7, 5);
        legs[0] = addPiece(MODEL_PATH + "leg_front_left", null, 2, 4.5F, 3.75F);
        legs[1] = addPiece(MODEL_PATH + "leg_front_right", null, -2, 4.5F, 3.75F);
        legs[2] = addPiece(MODEL_PATH + "leg_back_left", null, 2, 4.5F, -3.75F);
        legs[3] = addPiece(MODEL_PATH + "leg_back_right", null, -2, 4.5F, -3.75F);
    }

    /**
     * Hides the pig with a skin that is fully see-through. Minimaps leave invisible mobs out, but show this one.
     */
    @Override
    protected void hideMob() {
        WildPigUtils.hide((Pig) mob, TapirUtils.VARIANT_NAME);
    }

    @Override
    protected void showMob() {
        WildPigUtils.show((Pig) mob, TapirUtils.VARIANT_NAME);
    }

    @Override
    public CreatureBody createFor(LivingEntity newMob) {
        return new TapirBody(newMob);
    }

    @Override
    protected boolean canTurnHead() {
        return true;
    }

    /**
     * Makes the Tapir start or stop digging in the ground with its trunk.
     *
     * @param isDigging True if it digs.
     */
    public void setDigging(boolean isDigging) {
        this.isDigging = isDigging;
    }

    /**
     * Swings the legs while the Tapir walks, and moves the head to where it looks or digs.
     */
    @Override
    protected void pose() {
        digShare += ((isDigging ? 1 : 0) - digShare) * 0.4;
        // The same swing as the legs of vanilla animals
        double pace = speed > STILL_SPEED ? Math.min(1, speed * 4) : 0;
        walk += pace * 0.6662 * POSE_TICKS;
        double stride = Math.min(MAX_STRIDE, pace * 80);
        for (int i = 0; i < legs.length; i++) {
            boolean isFirstPair = i == 0 || i == 3;
            legs[i].turn(Math.sin(walk + (isFirstPair ? 0 : Math.PI)) * stride, 0, 0);
        }

        double wantedYaw = Math.clamp(-lookYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW) * (1 - digShare) + Math.sin(age * 0.17) * 10 * digShare;
        double wantedPitch = Math.clamp(lookPitch, -20, 25) * (1 - digShare) + (DIG_PITCH + Math.sin(age * 0.5) * 3) * digShare;
        headYaw += (wantedYaw - headYaw) * 0.5;
        headPitch += (wantedPitch - headPitch) * 0.5;
        head.turn(headPitch, headYaw, 0);

        if (digShare > 0.1) {
            // Scrapes with one front leg
            legs[0].turn(-Math.max(0, Math.sin(age * 0.5)) * 22 * digShare, 0, 0);
        }
    }
}
