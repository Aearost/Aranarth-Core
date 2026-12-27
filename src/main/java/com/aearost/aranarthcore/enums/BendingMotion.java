package com.aearost.aranarthcore.enums;

import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemSwingAnimation;

/**
 * Represents the arm motions a player can make while bending. The names are the values of the {@code Motion} and
 * {@code ChannelMotion} keys of abilities.yml.
 */
public enum BendingMotion {

    /** No motion of its own, which leaves the normal punch of a left-click as it is. */
    NONE(ItemSwingAnimation.Type.NONE, 0, HandOrder.MAIN),
    PUNCH(ItemSwingAnimation.Type.WHACK, 6, HandOrder.MAIN),
    ALTERNATING_PUNCHES(ItemSwingAnimation.Type.WHACK, 6, HandOrder.ALTERNATING),
    DOUBLE_PUNCH(ItemSwingAnimation.Type.WHACK, 6, HandOrder.BOTH),
    /** A punch at half the speed, which reads as a heavy overhead swing. */
    SLAM(ItemSwingAnimation.Type.WHACK, 12, HandOrder.MAIN),
    /** Both arms are raised overhead and brought down together. The duration is that of the slow punch the player sees. */
    DOUBLE_SLAM(ItemSwingAnimation.Type.WHACK, 10, HandOrder.TOGETHER),
    /** The arms wave one after the other, slowly enough to flow when repeated. */
    WEAVE(ItemSwingAnimation.Type.WHACK, 20, HandOrder.ALTERNATING),
    /** The torso twists with both arms at the side, which the game calls a swing of no type. */
    THRUST(ItemSwingAnimation.Type.NONE, 10, HandOrder.MAIN);

    private final ItemSwingAnimation.Type type;
    private final int durationTicks;
    private final HandOrder handOrder;

    BendingMotion(ItemSwingAnimation.Type type, int durationTicks, HandOrder handOrder) {
        this.type = type;
        this.durationTicks = durationTicks;
        this.handOrder = handOrder;
    }

    public ItemSwingAnimation.Type getType() {
        return type;
    }

    public int getDurationTicks() {
        return durationTicks;
    }

    public HandOrder getHandOrder() {
        return handOrder;
    }

    /**
     * Represents which hand makes the motion.
     */
    public enum HandOrder {

        MAIN,
        /** One hand each time, starting with the main hand and then switching on every use in quick succession. */
        ALTERNATING,
        /** The main hand, followed right away by the off-hand. */
        BOTH,
        /** Both hands at the same time, which the game has no swing for. */
        TOGETHER
    }
}
