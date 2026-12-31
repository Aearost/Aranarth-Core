package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.objects.BroodmotherBody;
import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.GoalType;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.CaveSpider;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Spider;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the Broodmother: her body, webs and charge, the Huntsman that rides some of them, and the Cave
 * Spiders she leaves behind.
 */
public class BroodmotherUtils {

    /** The frog variant of the marker that shows her on minimaps. */
    public static final String MARKER_NAME = "broodmother";

    private static final double MIN_WEB_DISTANCE = 3;
    private static final double MAX_WEB_DISTANCE = 10;
    private static final int WEB_COOLDOWN = 140; // ticks
    private static final int WEB_DURATION = 50; // ticks
    private static final int WEB_FANG_TICKS = 24;

    private static final double MIN_CHARGE_DISTANCE = 5;
    private static final double MAX_CHARGE_DISTANCE = 16;
    /** Ticks she rears up before she charges, so that her target can get ready. */
    private static final int CHARGE_WINDUP = 14;
    private static final int CHARGE_DURATION = 45; // ticks
    private static final int CHARGE_COOLDOWN = 160; // ticks
    /** Makes her clearly faster than a sprinting player while she charges, as mobs speed up more than their attribute does. */
    private static final double CHARGE_SPEED_BONUS = 0.25;

    private static final int BITE_FANG_TICKS = 9;
    private static final int BROOD_SIZE = 3;

    /** One in this many has a Huntsman on her back. */
    private static final int RIDER_CHANCE = 5;
    /** The blocks between her feet and those of her rider. */
    private static final double RIDER_HEIGHT = 0.65;
    /** The blocks from which she and her rider lose a target, which is a little further than they notice one. */
    private static final double MAX_SHARED_TARGET_DISTANCE = 40;
    private static final GoalKey<Spider> RIDDEN_GOAL =
            GoalKey.of(Spider.class, new NamespacedKey(AranarthCore.getInstance(), "hunt_with_rider"));
    private static final int RIDDEN_GOAL_PRIORITY = 3;
    private static final int PATH_PERIOD = 10; // ticks
    private static final int BITE_COOLDOWN = 20; // ticks
    /** The blocks around her from which she can bite, like any other mob. */
    private static final double BITE_REACH = 0.83;

    /**
     * Checks whether an entity is a Broodmother.
     *
     * @param entity The entity.
     * @return True if it is one.
     */
    public static boolean isBroodmother(Entity entity) {
        return entity instanceof Spider && CustomMobUtils.getType(entity) == CustomMobType.BROODMOTHER;
    }

    /**
     * Teaches a Broodmother to hunt with a rider on her back, and gives her the body.
     *
     * @param spider The Broodmother.
     */
    static void prepare(Spider spider) {
        if (!Bukkit.getMobGoals().hasGoal(spider, RIDDEN_GOAL)) {
            Bukkit.getMobGoals().addGoal(spider, RIDDEN_GOAL_PRIORITY, new RiddenGoal(spider));
        }
        updateBody(spider);
    }

    /**
     * Puts a Huntsman on the back of some new Broodmothers. A normal skeleton that came with the spider always turns
     * into one.
     *
     * @param spider The Broodmother.
     */
    static void giveRider(Spider spider) {
        // The spider and its vanilla rider are only in the world from the next tick on
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (!spider.isValid()) {
                return;
            }
            if (!spider.getPassengers().isEmpty()) {
                if (spider.getPassengers().getFirst() instanceof Skeleton skeleton && Objects.isNull(CustomMobUtils.getType(skeleton))) {
                    CustomMobUtils.apply(skeleton, CustomMobType.HUNTSMAN);
                }
                return;
            }
            if (ThreadLocalRandom.current().nextInt(RIDER_CHANCE) != 0 || !hasSpaceForRider(spider)) {
                return;
            }

            Mob rider = CustomMobUtils.spawn(spider.getLocation(), CustomMobType.HUNTSMAN, CreatureSpawnEvent.SpawnReason.JOCKEY);
            if (Objects.nonNull(rider)) {
                spider.addPassenger(rider);
            }
        }, 1L);
    }

    private static boolean hasSpaceForRider(Spider spider) {
        Location location = spider.getLocation();
        double scale = CustomMobType.HUNTSMAN.getScale();
        double halfWidth = 0.3 * scale;
        double bottom = location.getY() + RIDER_HEIGHT;
        return !spider.getWorld().hasCollisionsIn(new BoundingBox(location.getX() - halfWidth, bottom, location.getZ() - halfWidth,
                location.getX() + halfWidth, bottom + 1.99 * scale, location.getZ() + halfWidth));
    }

    /**
     * Finds the Huntsman on the back of a Broodmother.
     *
     * @return The Huntsman, or null if she has none.
     */
    private static Skeleton getRider(Spider spider) {
        return !spider.getPassengers().isEmpty() && HuntsmanUtils.isHuntsman(spider.getPassengers().getFirst())
                ? (Skeleton) spider.getPassengers().getFirst() : null;
    }

    /**
     * Makes a Broodmother and her rider fight the same target, until it is far away.
     *
     * @param spider The Broodmother.
     */
    static void shareTarget(Spider spider) {
        Skeleton rider = getRider(spider);
        if (Objects.isNull(rider)) {
            return;
        }

        shareTarget(spider, rider);
        shareTarget(rider, spider);
    }

    private static void shareTarget(Mob from, Mob to) {
        LivingEntity target = from.getTarget();
        if (Objects.isNull(target)) {
            return;
        }
        boolean isFar = !target.getWorld().equals(from.getWorld()) || target.getLocation().distance(from.getLocation()) > MAX_SHARED_TARGET_DISTANCE;
        if (isFar || target.isDead()) {
            from.setTarget(null);
        } else if (Objects.isNull(to.getTarget()) && CustomMobUtils.isValidTarget(from, target)) {
            to.setTarget(target);
        }
    }

    /**
     * Gives her the body, or leaves her looking like a big spider for as long as there are too many bodies around.
     *
     * @param spider The Broodmother.
     */
    public static void updateBody(Spider spider) {
        if (!CreatureBodyUtils.attachIfRoom(spider, BroodmotherBody::new) && spider.isInvisible()) {
            // She may have been saved while she wore her body
            spider.setInvisible(false);
        }
    }

    /**
     * Charges at a target that is far away, and either charges or webs one that is closer.
     *
     * @param spider The Broodmother.
     * @param target Her target.
     * @return The ticks until her next move, or 0 if the target is out of range.
     */
    static int useSpecialMove(Spider spider, LivingEntity target) {
        double distance = spider.getLocation().distance(target.getLocation());
        boolean canWeb = distance >= MIN_WEB_DISTANCE && distance <= MAX_WEB_DISTANCE;
        boolean canCharge = distance >= MIN_CHARGE_DISTANCE && distance <= MAX_CHARGE_DISTANCE;
        if (canCharge && (!canWeb || ThreadLocalRandom.current().nextBoolean())) {
            startCharge(spider);
            return CHARGE_COOLDOWN;
        }
        if (canWeb) {
            shootWeb(spider, target);
            return WEB_COOLDOWN;
        }
        return 0;
    }

    /**
     * Hisses and rears up, and then runs faster than any other spider for a moment.
     */
    private static void startCharge(Spider spider) {
        CustomMobUtils.playSound(spider.getLocation(), Sound.ENTITY_SPIDER_AMBIENT, 1.6F, 0.5F);
        spreadFangs(spider, CHARGE_WINDUP);

        AttributeInstance speed = spider.getAttribute(Attribute.MOVEMENT_SPEED);
        if (Objects.isNull(speed)) {
            return;
        }
        NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), "broodmother_charge");
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (!spider.isValid()) {
                return;
            }
            speed.removeModifier(key);
            // Never saved with her, so she cannot stay this fast
            speed.addTransientModifier(new AttributeModifier(key, CHARGE_SPEED_BONUS, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }, CHARGE_WINDUP);
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> speed.removeModifier(key), CHARGE_WINDUP + CHARGE_DURATION);
    }

    /**
     * Webs the target in place for a moment. No blocks are placed, so claims and builds are never touched.
     */
    private static void shootWeb(Spider spider, LivingEntity target) {
        spreadFangs(spider, WEB_FANG_TICKS);
        Location start = spider.getEyeLocation();
        Vector path = target.getLocation().add(0, 1, 0).toVector().subtract(start.toVector());
        for (double progress = 0; progress <= 1; progress += 0.1) {
            spider.getWorld().spawnParticle(Particle.ITEM_COBWEB, start.clone().add(path.clone().multiply(progress)), 2, 0.05, 0.05, 0.05, 0);
        }
        spider.getWorld().spawnParticle(Particle.ITEM_COBWEB, target.getLocation().add(0, 0.5, 0), 25, 0.4, 0.5, 0.4, 0);
        CustomMobUtils.playSound(target.getLocation(), Sound.BLOCK_COBWEB_PLACE, 1.2F, 0.7F);
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, WEB_DURATION, 3));
    }

    /**
     * Lets a Broodmother snap her fangs at whoever she bites.
     *
     * @param e The event.
     */
    public static void handleHit(EntityDamageByEntityEvent e) {
        if (!e.isCancelled() && isBroodmother(e.getDamager())) {
            spreadFangs((Spider) e.getDamager(), BITE_FANG_TICKS);
        }
    }

    private static void spreadFangs(Spider spider, int ticks) {
        if (CreatureBodyUtils.getBody(spider) instanceof BroodmotherBody body) {
            body.spreadFangs(ticks);
        }
    }

    /**
     * Spawns the Cave Spiders of a dying Broodmother, unless she died in land where mobs may not spawn.
     *
     * @param broodmother The Broodmother.
     */
    static void releaseBrood(LivingEntity broodmother) {
        Location location = broodmother.getLocation();
        if (!DominionUtils.isMobSpawningAllowed(location.getChunk())) {
            return;
        }

        for (int i = 0; i < BROOD_SIZE; i++) {
            location.getWorld().spawn(location, CaveSpider.class);
        }
    }

    /**
     * Lets a Broodmother chase and bite her target while a Huntsman rides her, as the game stops the usual goals of a
     * mob that another one rides.
     */
    private static class RiddenGoal implements Goal<Spider> {

        private final Spider spider;
        private int nextPath;
        private int nextBite;

        private RiddenGoal(Spider spider) {
            this.spider = spider;
        }

        @Override
        public boolean shouldActivate() {
            return Objects.nonNull(spider.getTarget()) && Objects.nonNull(getRider(spider));
        }

        @Override
        public void stop() {
            spider.getPathfinder().stopPathfinding();
        }

        /**
         * Runs to the target, and bites it once it is close enough.
         */
        @Override
        public void tick() {
            LivingEntity target = spider.getTarget();
            if (Objects.isNull(target)) {
                return;
            }
            spider.lookAt(target);

            int now = Bukkit.getCurrentTick();
            if (now >= nextPath) {
                nextPath = now + PATH_PERIOD;
                spider.getPathfinder().moveTo(target, 1);
            }
            boolean isInReach = spider.getBoundingBox().expand(BITE_REACH, 0, BITE_REACH).overlaps(target.getBoundingBox());
            if (now >= nextBite && isInReach && CustomMobUtils.isValidTarget(spider, target)) {
                nextBite = now + BITE_COOLDOWN;
                spider.attack(target);
            }
        }

        @Override
        public GoalKey<Spider> getKey() {
            return RIDDEN_GOAL;
        }

        @Override
        public EnumSet<GoalType> getTypes() {
            // Any other type is switched off for as long as somebody rides her
            return EnumSet.of(GoalType.UNKNOWN_BEHAVIOR);
        }
    }
}
