package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.objects.HulklingBody;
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
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the Hulkling: its body, its bare fists that throw whoever they hit, its leap and its ground slam.
 */
public class HulklingUtils {

    /** The frog variant of the marker that shows it on minimaps. */
    public static final String MARKER_NAME = "hulkling";

    /** The blocks around it in which the ground slam hits everyone. */
    private static final double SLAM_RADIUS = 4;
    /** How far above or below its feet the ground slam still hits. */
    private static final double SLAM_HEIGHT = 2.5;
    /** Takes 3 hearts without armor on Hard, where players take half as much again. */
    private static final double SLAM_DAMAGE = 4;
    /** Ticks it lifts its fists before they hit the ground, so that everyone can get away. */
    private static final int SLAM_WINDUP = 18;
    private static final int SLAM_REST = 14; // ticks
    private static final int SLAM_COOLDOWN = 140; // ticks
    private static final int SLAM_DUST_SPOTS = 24;

    private static final double MAX_LEAP_DISTANCE = 12;
    private static final int LEAP_WINDUP = 15; // ticks
    private static final int LEAP_COOLDOWN = 160; // ticks

    /** How fast a hit throws its target away and up, in blocks per tick. */
    private static final double HIT_PUSH = 0.5;
    private static final double HIT_LIFT = 0.45;
    private static final double SLAM_PUSH = 0.7;
    private static final double SLAM_LIFT = 0.6;
    /** The blocks from which it hauls out its arm for a hit. */
    private static final double READY_DISTANCE = 4.5;
    /** Ticks between two hits. A vanilla zombie sometimes hits twice in a row, which would kill at this strength. */
    private static final int HIT_COOLDOWN = 20;
    /** The drop chance from which a mob picked an item up instead of spawning with it. */
    private static final float PICKED_UP_DROP_CHANCE = 1;

    private static final GoalKey<Zombie> SLAM_GOAL = GoalKey.of(Zombie.class, new NamespacedKey(AranarthCore.getInstance(), "ground_slam"));
    /** Comes before the attack of a vanilla zombie, which would run and hit in the middle of a slam. */
    private static final int SLAM_GOAL_PRIORITY = 1;

    /** Hulkling UUID - the server tick from which it can hit again. */
    private static final Map<UUID, Integer> nextHitTicks = new HashMap<>();
    /** The Hulklings that are busy with a ground slam. */
    private static final Set<UUID> slammingZombies = new HashSet<>();
    /** The one whose fists hit the ground at this moment, or null. */
    private static Zombie landingZombie;

    /**
     * Checks whether an entity is a Hulkling.
     *
     * @param entity The entity.
     * @return True if it is one.
     */
    public static boolean isHulkling(Entity entity) {
        return entity instanceof Zombie && CustomMobUtils.getType(entity) == CustomMobType.HULKLING;
    }

    /**
     * Teaches a Hulkling to stand still for its ground slam, empties its hands and gives it its body.
     *
     * @param zombie The Hulkling.
     */
    static void prepare(Zombie zombie) {
        if (!Bukkit.getMobGoals().hasGoal(zombie, SLAM_GOAL)) {
            Bukkit.getMobGoals().addGoal(zombie, SLAM_GOAL_PRIORITY, new SlamGoal(zombie));
        }
        zombie.setCanPickupItems(false);
        removeEquipment(zombie);
        updateBody(zombie);
    }

    /**
     * Takes away what it holds and wears, as neither fits on its body. Whatever it picked up belonged to somebody, so that
     * falls on the ground.
     */
    private static void removeEquipment(Zombie zombie) {
        EntityEquipment equipment = zombie.getEquipment();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!zombie.canUseEquipmentSlot(slot) || equipment.getItem(slot).isEmpty()) {
                continue;
            }
            ItemStack item = equipment.getItem(slot).clone();
            boolean isPickedUp = equipment.getDropChance(slot) >= PICKED_UP_DROP_CHANCE;
            equipment.setItem(slot, ItemStack.empty(), true);
            if (isPickedUp) {
                zombie.getWorld().dropItemNaturally(zombie.getLocation(), item);
            }
        }
    }

    /**
     * Gives it the body, or leaves it looking like a big zombie for as long as there are too many bodies around.
     *
     * @param zombie The Hulkling.
     */
    static void updateBody(Zombie zombie) {
        if (!CreatureBodyUtils.attachIfRoom(zombie, HulklingBody::new) && zombie.isInvisible()) {
            // It may have been saved while it wore its body
            zombie.setInvisible(false);
        }
    }

    /**
     * Keeps a Hulkling from turning into a Drowned, which would lose its size and its body.
     *
     * @param zombie The Hulkling.
     */
    static void preventDrowning(Zombie zombie) {
        if (zombie.isDrowning()) {
            zombie.stopDrowning();
        }
    }

    /**
     * Forgets every ground slam that is still going on.
     */
    static void disable() {
        slammingZombies.clear();
        nextHitTicks.clear();
        landingZombie = null;
    }

    /**
     * Forgets a Hulkling that died or unloaded.
     *
     * @param zombie The Hulkling.
     */
    static void forget(Zombie zombie) {
        nextHitTicks.remove(zombie.getUniqueId());
        slammingZombies.remove(zombie.getUniqueId());
    }

    /**
     * Checks whether a Hulkling is close enough to its target to hit it soon.
     *
     * @param mob The Hulkling.
     * @return True if it can haul out its arm.
     */
    public static boolean isAboutToHit(LivingEntity mob) {
        LivingEntity target = mob instanceof Mob zombie ? zombie.getTarget() : null;
        return Objects.nonNull(target) && target.getWorld().equals(mob.getWorld())
                && target.getLocation().distanceSquared(mob.getLocation()) < READY_DISTANCE * READY_DISTANCE;
    }

    /**
     * Slams the ground under a target that is close, and leaps at one that is further away.
     *
     * @param zombie The Hulkling.
     * @param target Its target.
     * @return The ticks until its next move, or 0 if the target is out of range.
     */
    static int useSpecialMove(Zombie zombie, LivingEntity target) {
        double distance = zombie.getLocation().distance(target.getLocation());
        if (distance > MAX_LEAP_DISTANCE || !zombie.isOnGround()) {
            return 0;
        }
        if (distance <= SLAM_RADIUS) {
            startSlam(zombie);
            return SLAM_COOLDOWN;
        }
        startLeap(zombie, target);
        return LEAP_COOLDOWN;
    }

    /**
     * Roars and then leaps at the target after a short windup, so the target has time to step aside.
     */
    private static void startLeap(Zombie zombie, LivingEntity target) {
        CustomMobUtils.playSound(zombie.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 0.8F, 1.2F);
        zombie.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, zombie.getEyeLocation(), 5, 0.4, 0.3, 0.4);
        if (CreatureBodyUtils.getBody(zombie) instanceof HulklingBody body) {
            body.leap(LEAP_WINDUP);
        }

        Vector direction = CustomMobUtils.getFlatDirection(zombie.getLocation(), target.getLocation());
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (zombie.isValid() && zombie.isOnGround()) {
                zombie.setVelocity(direction.multiply(1.3).setY(0.25));
            }
        }, LEAP_WINDUP);
    }

    /**
     * Lifts both fists and smashes them into the ground a moment later.
     */
    private static void startSlam(Zombie zombie) {
        UUID uuid = zombie.getUniqueId();
        slammingZombies.add(uuid);
        zombie.getPathfinder().stopPathfinding();
        CustomMobUtils.playSound(zombie.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 0.9F, 0.8F);
        if (CreatureBodyUtils.getBody(zombie) instanceof HulklingBody body) {
            body.smash(SLAM_WINDUP);
        }

        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (zombie.isValid()) {
                land(zombie);
            }
        }, SLAM_WINDUP);
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> slammingZombies.remove(uuid), SLAM_WINDUP + SLAM_REST);
    }

    /**
     * Hits everyone around a Hulkling. Only players and its target count, so that it never kills pets or livestock,
     * and no block is changed.
     */
    private static void land(Zombie zombie) {
        Location center = zombie.getLocation();
        CustomMobUtils.playSound(center, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.2F, 0.7F);
        showDust(center);

        landingZombie = zombie;
        try {
            for (LivingEntity victim : center.getNearbyLivingEntities(SLAM_RADIUS, SLAM_HEIGHT)) {
                boolean isVictim = victim instanceof Player || victim.equals(zombie.getTarget());
                double distance = Math.hypot(victim.getX() - center.getX(), victim.getZ() - center.getZ());
                if (isVictim && distance <= SLAM_RADIUS && CustomMobUtils.isValidTarget(zombie, victim)) {
                    victim.damage(SLAM_DAMAGE, zombie);
                }
            }
        } finally {
            landingZombie = null;
        }
    }

    /**
     * Throws up pieces of the ground in two circles around it.
     */
    private static void showDust(Location center) {
        for (int i = 0; i < SLAM_DUST_SPOTS; i++) {
            double angle = Math.PI * 2 * i / SLAM_DUST_SPOTS;
            double radius = i % 2 == 0 ? SLAM_RADIUS * 0.5 : SLAM_RADIUS;
            Location spot = center.clone().add(Math.cos(angle) * radius, 0.1, Math.sin(angle) * radius);
            Block ground = spot.getBlock().getRelative(BlockFace.DOWN);
            if (ground.getType().isBlock() && !ground.isEmpty()) {
                spot.getWorld().spawnParticle(Particle.BLOCK, spot, 8, 0.3, 0.1, 0.3, 0.1, ground.getBlockData());
            }
        }
    }

    /**
     * Stops a Hulkling from hitting again before it could swing its arm once more. Its ground slam always counts.
     *
     * @param e The event.
     */
    public static void preventRapidHit(EntityDamageByEntityEvent e) {
        if (!isHulkling(e.getDamager()) || e.getDamager().equals(landingZombie)) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (now < nextHitTicks.getOrDefault(e.getDamager().getUniqueId(), 0)) {
            e.setCancelled(true);
            return;
        }
        nextHitTicks.put(e.getDamager().getUniqueId(), now + HIT_COOLDOWN);
    }

    /**
     * Swings the arm of a Hulkling that hits somebody, and throws them back and up like an Iron Golem does. A blocked
     * hit throws nobody.
     *
     * @param e The event.
     */
    public static void handleHit(EntityDamageByEntityEvent e) {
        if (e.isCancelled() || !isHulkling(e.getDamager())) {
            return;
        }
        Zombie zombie = (Zombie) e.getDamager();
        boolean isSlam = zombie.equals(landingZombie);
        if (!isSlam) {
            CustomMobUtils.playSound(zombie.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1F, 0.7F);
            if (CreatureBodyUtils.getBody(zombie) instanceof HulklingBody body) {
                body.swing();
            }
        }
        if (e.getFinalDamage() <= 0 || !(e.getEntity() instanceof LivingEntity victim)) {
            return;
        }

        AttributeInstance resistance = victim.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        double share = Objects.isNull(resistance) ? 1 : Math.max(0, 1 - resistance.getValue());
        Vector push = CustomMobUtils.getFlatDirection(zombie.getLocation(), victim.getLocation()).multiply((isSlam ? SLAM_PUSH : HIT_PUSH) * share);
        push.setY((isSlam ? SLAM_LIFT : HIT_LIFT) * share);
        // The game still adds the knockback of a normal hit after this event
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            if (share > 0 && victim.isValid() && !victim.isInsideVehicle()) {
                victim.setVelocity(push);
            }
        });
    }

    /**
     * Keeps a Hulkling in its place during its ground slam.
     */
    private static class SlamGoal implements Goal<Zombie> {

        private final Zombie zombie;

        private SlamGoal(Zombie zombie) {
            this.zombie = zombie;
        }

        @Override
        public boolean shouldActivate() {
            return slammingZombies.contains(zombie.getUniqueId());
        }

        @Override
        public GoalKey<Zombie> getKey() {
            return SLAM_GOAL;
        }

        @Override
        public EnumSet<GoalType> getTypes() {
            return EnumSet.of(GoalType.MOVE, GoalType.LOOK);
        }
    }
}
