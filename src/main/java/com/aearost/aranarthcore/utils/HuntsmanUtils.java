package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.objects.HuntsmanBody;
import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.GoalType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Skeleton;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.Objects;

/**
 * Handles the Huntsman: its body, its volley of three arrows, and how it shoots from the back of a Broodmother.
 */
public class HuntsmanUtils {

    /** The frog variant of the marker that shows it on minimaps. */
    public static final String MARKER_NAME = "huntsman";

    private static final double MAX_VOLLEY_DISTANCE = 16;
    /** Ticks it aims three arrows before it shoots them, so that its target can get ready. */
    private static final int VOLLEY_WINDUP = 16;
    private static final int VOLLEY_COOLDOWN = 140; // ticks
    private static final double VOLLEY_SPREAD = Math.toRadians(9);

    private static final GoalKey<Skeleton> RIDING_GOAL =
            GoalKey.of(Skeleton.class, new NamespacedKey(AranarthCore.getInstance(), "shoot_from_broodmother"));
    /** Comes before the goals of a vanilla skeleton that would steer what it rides. */
    private static final int RIDING_GOAL_PRIORITY = 1;
    private static final double MAX_RIDING_SHOT_DISTANCE = 20;
    private static final int RIDING_DRAW_TICKS = 20;
    private static final int RIDING_SHOT_PAUSE = 30; // ticks

    /**
     * Checks whether an entity is a Huntsman.
     *
     * @param entity The entity.
     * @return True if it is one.
     */
    public static boolean isHuntsman(Entity entity) {
        return entity instanceof Skeleton && CustomMobUtils.getType(entity) == CustomMobType.HUNTSMAN;
    }

    /**
     * Teaches a Huntsman to shoot from the back of a Broodmother without steering her, and gives it its body.
     *
     * @param skeleton The Huntsman.
     */
    static void prepare(Skeleton skeleton) {
        if (!Bukkit.getMobGoals().hasGoal(skeleton, RIDING_GOAL)) {
            Bukkit.getMobGoals().addGoal(skeleton, RIDING_GOAL_PRIORITY, new RidingGoal(skeleton));
        }
        updateBody(skeleton);
    }

    /**
     * Gives it the body, or leaves it looking like a big skeleton for as long as there are too many bodies around.
     *
     * @param skeleton The Huntsman.
     */
    static void updateBody(Skeleton skeleton) {
        if (!CreatureBodyUtils.attachIfRoom(skeleton, HuntsmanBody::new) && skeleton.isInvisible()) {
            // It may have been saved while it wore its body
            skeleton.setInvisible(false);
        }
    }

    /**
     * Aims three arrows at a target in range, and shoots them a moment later.
     *
     * @param skeleton The Huntsman.
     * @param target Its target.
     * @return The ticks until its next volley, or 0 if the target is out of range.
     */
    static int useSpecialMove(Skeleton skeleton, LivingEntity target) {
        if (skeleton.getLocation().distance(target.getLocation()) > MAX_VOLLEY_DISTANCE) {
            return 0;
        }

        if (CreatureBodyUtils.getBody(skeleton) instanceof HuntsmanBody body) {
            body.drawVolley(VOLLEY_WINDUP);
        }
        CustomMobUtils.playSound(skeleton.getLocation(), Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 1F, 0.6F);
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (skeleton.isValid() && CustomMobUtils.isValidTarget(skeleton, target)) {
                shootVolley(skeleton, target);
            }
        }, VOLLEY_WINDUP);
        return VOLLEY_COOLDOWN;
    }

    /**
     * Shoots three arrows side by side, which cannot be picked up. Each is only as strong as that of a vanilla skeleton.
     */
    private static void shootVolley(Skeleton skeleton, LivingEntity target) {
        Vector aim = target.getLocation().add(0, target.getHeight() / 3, 0).subtract(skeleton.getEyeLocation()).toVector();
        // Aims higher the further away the target is, as arrows drop. The numbers are those of a vanilla skeleton
        aim.setY(aim.getY() + Math.hypot(aim.getX(), aim.getZ()) * 0.2);
        aim.normalize().multiply(1.6);
        for (int offset = -1; offset <= 1; offset++) {
            Arrow arrow = skeleton.launchProjectile(Arrow.class, aim.clone().rotateAroundY(offset * VOLLEY_SPREAD));
            arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            arrow.getPersistentDataContainer().set(CustomKeys.VOLLEY_ARROW, PersistentDataType.BYTE, (byte) 1);
        }
        CustomMobUtils.playSound(skeleton.getLocation(), Sound.ENTITY_SKELETON_SHOOT, 1F, 0.7F);
    }

    /**
     * Lets a Huntsman draw and shoot its bow while a Broodmother carries it. A vanilla skeleton steers the spider
     * under it to keep its distance, which would stop her from ever charging or biting.
     */
    private static class RidingGoal implements Goal<Skeleton> {

        private final Skeleton skeleton;
        private int nextDraw;
        private int releaseAt;

        private RidingGoal(Skeleton skeleton) {
            this.skeleton = skeleton;
        }

        @Override
        public boolean shouldActivate() {
            return BroodmotherUtils.isBroodmother(skeleton.getVehicle()) && Objects.nonNull(skeleton.getTarget())
                    && skeleton.getEquipment().getItemInMainHand().getType() == Material.BOW;
        }

        @Override
        public void start() {
            releaseAt = 0;
            nextDraw = Bukkit.getCurrentTick() + RIDING_DRAW_TICKS;
        }

        @Override
        public void stop() {
            skeleton.clearActiveItem();
        }

        /**
         * Keeps an eye on the target, and draws or shoots the bow when it is time.
         */
        @Override
        public void tick() {
            LivingEntity target = skeleton.getTarget();
            if (Objects.isNull(target)) {
                return;
            }
            skeleton.lookAt(target);

            int now = Bukkit.getCurrentTick();
            if (skeleton.isHandRaised()) {
                if (now < releaseAt) {
                    return;
                }
                skeleton.clearActiveItem();
                nextDraw = now + RIDING_SHOT_PAUSE;
                if (CustomMobUtils.isValidTarget(skeleton, target)) {
                    skeleton.rangedAttack(target, 1F);
                }
                return;
            }
            boolean isInRange = skeleton.getLocation().distance(target.getLocation()) <= MAX_RIDING_SHOT_DISTANCE;
            if (now >= nextDraw && isInRange && CustomMobUtils.isValidTarget(skeleton, target)) {
                skeleton.startUsingItem(EquipmentSlot.HAND);
                releaseAt = now + RIDING_DRAW_TICKS;
            }
        }

        @Override
        public GoalKey<Skeleton> getKey() {
            return RIDING_GOAL;
        }

        @Override
        public EnumSet<GoalType> getTypes() {
            return EnumSet.of(GoalType.MOVE, GoalType.LOOK);
        }
    }
}
