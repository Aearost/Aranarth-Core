package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.objects.JuggernautBody;
import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.GoalType;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the Juggernaut: its body, its pounce and the back spikes that fly off and burst when it explodes.
 */
public class JuggernautUtils {

    /** The frog variant of the marker that shows it on minimaps. */
    public static final String MARKER_NAME = "juggernaut";

    private static final double MIN_POUNCE_DISTANCE = 5;
    private static final double MAX_POUNCE_DISTANCE = 10;
    /** How far above or below it a target may be for a pounce. */
    private static final double MAX_POUNCE_HEIGHT = 3;
    /**
     * The blocks between its middle and its target within which it has to land to light its fuse, which leaves about 2 blocks
     * next to its body. The vanilla fuse lights at the same distance, so it never rests first and lights it after all.
     */
    private static final double POUNCE_HIT_DISTANCE = 3;
    /** The fuse it lands with, as it still burns back for up to 3 ticks until the vanilla fuse takes over. */
    private static final int LANDING_FUSE = 4;
    private static final int POUNCE_WINDUP = 14; // ticks
    private static final int POUNCE_COOLDOWN = 160; // ticks
    /** Ticks it catches its breath after it missed, in which its fuse stays off. */
    private static final int MISS_REST = 20;
    private static final double POUNCE_LIFT = 0.55; // blocks per tick
    /** Ticks after which a pounce counts as over, even if it never landed. */
    private static final int MAX_POUNCE_TICKS = 60;
    /** What the game leaves of the speed of a mob in the air on every tick, sideways and up. */
    private static final double SIDE_DRAG = 0.91;
    private static final double FALL_DRAG = 0.98;
    private static final double GRAVITY = 0.08;
    /** How much its speed may differ from that of its own jump before something else must have thrown it. */
    private static final double THROWN_DIFFERENCE = 0.3;

    private static final int SPIKE_COUNT = 6;
    private static final double SPIKE_START_HEIGHT = 1.6;
    private static final double SPIKE_SPEED = 0.41; // blocks per tick
    private static final double SPIKE_LIFT = 0.33; // blocks per tick
    private static final double SPIKE_GRAVITY = 0.035;
    private static final double SPIKE_SIZE = 0.3;
    private static final int MAX_SPIKE_TICKS = 40;
    private static final float SPIKE_SCALE = 2;
    private static final double BURST_RADIUS = 2.5;
    /** Takes 3 hearts without armor on Hard, where players take half as much again. */
    private static final double BURST_DAMAGE = 4;
    /** The share of that at the edge of a burst. */
    private static final double BURST_EDGE_SHARE = 0.35;

    private static final GoalKey<Creeper> POUNCE_GOAL = GoalKey.of(Creeper.class, new NamespacedKey(AranarthCore.getInstance(), "pounce"));
    /** Comes before the fuse of a vanilla creeper, which would light up in the middle of a pounce or right after a miss. */
    private static final int POUNCE_GOAL_PRIORITY = 1;

    /** The Juggernauts that are busy with a pounce or that catch their breath after one. */
    private static final Set<UUID> pouncingCreepers = new HashSet<>();
    /** The spikes that are in the air. */
    private static final Set<ItemDisplay> flyingSpikes = new HashSet<>();
    /** The one whose spike bursts at this moment, or null. */
    private static Creeper burstingCreeper;

    /**
     * Checks whether an entity is a Juggernaut.
     *
     * @param entity The entity.
     * @return True if it is one.
     */
    public static boolean isJuggernaut(Entity entity) {
        return entity instanceof Creeper && CustomMobUtils.getType(entity) == CustomMobType.JUGGERNAUT;
    }

    /**
     * Checks whether a hit comes from a spike of a Juggernaut instead of from its own explosion.
     *
     * @param creeper The Juggernaut.
     * @return True if one of its spikes bursts at this moment.
     */
    static boolean isBursting(Creeper creeper) {
        return creeper.equals(burstingCreeper);
    }

    /**
     * Teaches a Juggernaut to pounce and gives it its body.
     *
     * @param creeper The Juggernaut.
     */
    static void prepare(Creeper creeper) {
        if (!Bukkit.getMobGoals().hasGoal(creeper, POUNCE_GOAL)) {
            Bukkit.getMobGoals().addGoal(creeper, POUNCE_GOAL_PRIORITY, new PounceGoal(creeper));
        }
        updateBody(creeper);
    }

    /**
     * Gives it the body, or leaves it looking like a big creeper for as long as there are too many bodies around.
     *
     * @param creeper The Juggernaut.
     */
    static void updateBody(Creeper creeper) {
        if (!CreatureBodyUtils.attachIfRoom(creeper, JuggernautBody::new) && creeper.isInvisible()) {
            // It may have been saved while it wore its body
            creeper.setInvisible(false);
        }
    }

    /**
     * Forgets every pounce and removes the spikes that are still in the air.
     */
    static void disable() {
        pouncingCreepers.clear();
        flyingSpikes.forEach(Entity::remove);
        flyingSpikes.clear();
        burstingCreeper = null;
    }

    /**
     * Forgets a Juggernaut that died or unloaded.
     *
     * @param creeper The Juggernaut.
     */
    static void forget(Creeper creeper) {
        pouncingCreepers.remove(creeper.getUniqueId());
    }

    /**
     * Pounces at a target that is a few blocks away.
     *
     * @param creeper The Juggernaut.
     * @param target Its target.
     * @return The ticks until its next pounce, or 0 if it can not pounce now.
     */
    static int useSpecialMove(Creeper creeper, LivingEntity target) {
        if (pouncingCreepers.contains(creeper.getUniqueId())) {
            return 0;
        }
        if (!canPounce(creeper, target) || creeper.getFuseTicks() > 0 || creeper.isIgnited() || !creeper.isOnGround()) {
            return 0;
        }

        pouncingCreepers.add(creeper.getUniqueId());
        creeper.getPathfinder().stopPathfinding();
        CustomMobUtils.playSound(creeper.getLocation(), Sound.ENTITY_HOGLIN_ANGRY, 1F, 0.6F);
        if (CreatureBodyUtils.getBody(creeper) instanceof JuggernautBody body) {
            body.pounce(POUNCE_WINDUP);
        }
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> jump(creeper, target), POUNCE_WINDUP);
        return POUNCE_COOLDOWN;
    }

    private static boolean canPounce(Creeper creeper, LivingEntity target) {
        if (!CustomMobUtils.isValidTarget(creeper, target)) {
            return false;
        }
        double distance = creeper.getLocation().distance(target.getLocation());
        return distance >= MIN_POUNCE_DISTANCE && distance <= MAX_POUNCE_DISTANCE && Math.abs(target.getY() - creeper.getY()) <= MAX_POUNCE_HEIGHT;
    }

    /**
     * Jumps to where the target stands right now, so that whoever keeps moving gets away.
     */
    private static void jump(Creeper creeper, LivingEntity target) {
        UUID uuid = creeper.getUniqueId();
        // The target may have come closer in the meantime, but a jump that is too far would only fall short
        if (!pouncingCreepers.contains(uuid) || !creeper.isValid() || !creeper.isOnGround() || !CustomMobUtils.isValidTarget(creeper, target)
                || creeper.getLocation().distance(target.getLocation()) > MAX_POUNCE_DISTANCE * 1.5) {
            pouncingCreepers.remove(uuid);
            return;
        }

        Location goal = target.getLocation();
        int flightTicks = getFlightTicks(goal.getY() - creeper.getY());
        CustomMobUtils.playSound(creeper.getLocation(), Sound.ENTITY_GOAT_LONG_JUMP, 1F, 0.6F);
        creeper.setVelocity(new Vector(0, POUNCE_LIFT, 0));

        new BukkitRunnable() {
            private int ticks;

            @Override
            public void run() {
                ticks++;
                if (!creeper.isValid() || !pouncingCreepers.contains(uuid)) {
                    pouncingCreepers.remove(uuid);
                    cancel();
                    return;
                }
                // A fall burns down part of the fuse of a creeper, and it would hurt itself
                creeper.setFallDistance(0);
                if (ticks == 1) {
                    // The ground would take half of the speed away, so it only gets it once it is in the air
                    pushTowards(creeper, goal, flightTicks);
                } else if (creeper.isOnGround() || creeper.isInWater() || ticks > MAX_POUNCE_TICKS) {
                    cancel();
                    land(creeper, target);
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 1L, 1L);
    }

    /**
     * Gives a Juggernaut that just jumped the speed that takes it exactly to a place, unless something threw it already.
     */
    private static void pushTowards(Creeper creeper, Location goal, int flightTicks) {
        Vector velocity = creeper.getVelocity();
        if (Math.hypot(velocity.getX(), velocity.getZ()) > THROWN_DIFFERENCE || velocity.getY() > POUNCE_LIFT) {
            return;
        }
        double distance = Math.hypot(goal.getX() - creeper.getX(), goal.getZ() - creeper.getZ());
        Vector push = CustomMobUtils.getFlatDirection(creeper.getLocation(), goal).multiply(getPounceSpeed(distance, flightTicks));
        creeper.setVelocity(push.setY(velocity.getY()));
    }

    /**
     * Works out the speed that carries a mob a certain distance in the air.
     *
     * @param distance The distance in blocks.
     * @param flightTicks The ticks it is in the air.
     * @return The speed in blocks per tick at the start.
     */
    static double getPounceSpeed(double distance, int flightTicks) {
        return distance * (1 - SIDE_DRAG) / (1 - Math.pow(SIDE_DRAG, flightTicks));
    }

    /**
     * Works out how long a pounce takes.
     *
     * @param height How much higher the place is where it lands, which is negative for a lower one.
     * @return The ticks between the jump and the landing.
     */
    static int getFlightTicks(double height) {
        double y = 0;
        double velocity = POUNCE_LIFT;
        int ticks = 0;
        while (ticks < MAX_POUNCE_TICKS && (velocity > 0 || y > height)) {
            y += velocity;
            velocity = (velocity - GRAVITY) * FALL_DRAG;
            ticks++;
        }
        return ticks;
    }

    /**
     * Lets the fuse of a Juggernaut light if it landed next to its target, and makes it catch its breath otherwise.
     */
    private static void land(Creeper creeper, LivingEntity target) {
        UUID uuid = creeper.getUniqueId();
        Location location = creeper.getLocation();
        CustomMobUtils.playSound(location, Sound.ITEM_MACE_SMASH_GROUND, 1F, 0.7F);
        location.getWorld().spawnParticle(Particle.CLOUD, location, 14, 0.8, 0.1, 0.8, 0.03);
        if (CreatureBodyUtils.getBody(creeper) instanceof JuggernautBody body) {
            body.land();
        }

        boolean isHit = CustomMobUtils.isValidTarget(creeper, target) && location.distance(target.getLocation()) <= POUNCE_HIT_DISTANCE;
        // The fall already burned a bit of the fuse, which would make it shorter
        creeper.setFuseTicks(isHit ? LANDING_FUSE : 0);
        if (isHit) {
            // The game only hisses for a fuse that starts at 0
            CustomMobUtils.playSound(location, Sound.ENTITY_CREEPER_PRIMED, 1F, 0.5F);
            pouncingCreepers.remove(uuid);
            return;
        }
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> pouncingCreepers.remove(uuid), MISS_REST);
    }

    /**
     * Throws the six back spikes of a Juggernaut that exploded in all directions. One that was killed keeps them.
     *
     * @param creeper The Juggernaut, which is already gone.
     */
    public static void scatterSpikes(Creeper creeper) {
        Location start = creeper.getLocation().add(0, SPIKE_START_HEIGHT, 0);
        start.setPitch(0);
        double firstAngle = Math.toRadians(creeper.getYaw());
        // Nobody can be hurt by two bursts of the same Juggernaut
        Set<UUID> victims = new HashSet<>();
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            CustomMobUtils.playSound(start, Sound.ITEM_TRIDENT_THROW, 1F, 0.6F);
            for (int i = 0; i < SPIKE_COUNT; i++) {
                double angle = firstAngle + Math.PI * 2 * (i + 0.5) / SPIKE_COUNT;
                Vector velocity = new Vector(-Math.sin(angle) * SPIKE_SPEED, SPIKE_LIFT, Math.cos(angle) * SPIKE_SPEED);
                throwSpike(creeper, start, velocity, victims);
            }
        });
    }

    /**
     * Lets a spike fly until it touches a block or somebody it can hurt, where it bursts.
     */
    private static void throwSpike(Creeper creeper, Location start, Vector velocity, Set<UUID> victims) {
        ItemDisplay spike = start.getWorld().spawn(start.clone().setDirection(velocity.clone().setY(0)), ItemDisplay.class, display -> {
            display.setPersistent(false);
            display.setItemStack(createSpikeItem());
            display.setTeleportDuration(1);
            display.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(SPIKE_SCALE), new AxisAngle4f()));
        });
        flyingSpikes.add(spike);

        new BukkitRunnable() {
            private final Location location = start.clone();
            private int ticks;

            @Override
            public void run() {
                if (!spike.isValid()) {
                    flyingSpikes.remove(spike);
                    cancel();
                    return;
                }

                RayTraceResult hit = location.getWorld().rayTrace(location, velocity, velocity.length(), FluidCollisionMode.NEVER, true, SPIKE_SIZE,
                        entity -> entity instanceof LivingEntity living && isVictim(creeper, living));
                boolean isOver = Objects.nonNull(hit) || ++ticks > MAX_SPIKE_TICKS;
                if (isOver) {
                    if (Objects.nonNull(hit)) {
                        // Slightly in front of the block, as everyone would be behind it otherwise
                        Vector place = hit.getHitPosition().subtract(velocity.clone().normalize().multiply(0.2));
                        location.set(place.getX(), place.getY(), place.getZ());
                    }
                    cancel();
                    flyingSpikes.remove(spike);
                    spike.remove();
                    burst(creeper, location, victims);
                    return;
                }

                location.add(velocity);
                velocity.setY(velocity.getY() - SPIKE_GRAVITY);
                Location shown = location.clone().setDirection(velocity.clone().setY(0));
                spike.teleport(shown);
                spike.setInterpolationDelay(0);
                spike.setInterpolationDuration(1);
                spike.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotationX(ticks * 0.5F), new Vector3f(SPIKE_SCALE),
                        new Quaternionf()));
                location.getWorld().spawnParticle(Particle.SMOKE, location, 2, 0.05, 0.05, 0.05, 0);
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0L, 1L);
    }

    private static ItemStack createSpikeItem() {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), "creature/juggernaut/shard"));
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Checks whether a burst can hurt somebody. Only players and its target count, so that it never kills pets or livestock.
     */
    private static boolean isVictim(Creeper creeper, LivingEntity entity) {
        if (entity instanceof Player player) {
            return player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE;
        }
        return entity.equals(creeper.getTarget());
    }

    /**
     * Causes the small explosion of a spike, which changes no block.
     */
    private static void burst(Creeper creeper, Location location, Set<UUID> victims) {
        CustomMobUtils.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 0.8F, 1.5F);
        location.getWorld().spawnParticle(Particle.EXPLOSION, location, 4, 0.7, 0.4, 0.7, 0);
        location.getWorld().spawnParticle(Particle.FLAME, location, 14, 0.4, 0.3, 0.4, 0.08);

        burstingCreeper = creeper;
        try {
            for (LivingEntity victim : location.getNearbyLivingEntities(BURST_RADIUS)) {
                double distance = getDistance(location, victim.getBoundingBox());
                if (!isVictim(creeper, victim) || victims.contains(victim.getUniqueId()) || distance > BURST_RADIUS || !isExposed(location, victim)) {
                    continue;
                }
                victims.add(victim.getUniqueId());
                DamageSource source = DamageSource.builder(DamageType.EXPLOSION).withCausingEntity(creeper).withDirectEntity(creeper)
                        .withDamageLocation(location).build();
                victim.damage(getBurstDamage(distance), source);
            }
        } finally {
            burstingCreeper = null;
        }
    }

    /**
     * Works out the damage of a burst before the difficulty and armor.
     *
     * @param distance The blocks between the burst and the closest side of the victim.
     * @return The damage, which gets less towards the edge.
     */
    static double getBurstDamage(double distance) {
        double share = Math.clamp(distance / BURST_RADIUS, 0, 1);
        return BURST_DAMAGE * (1 - share * (1 - BURST_EDGE_SHARE));
    }

    private static double getDistance(Location location, BoundingBox box) {
        Vector closest = new Vector(Math.clamp(location.getX(), box.getMinX(), box.getMaxX()), Math.clamp(location.getY(), box.getMinY(), box.getMaxY()),
                Math.clamp(location.getZ(), box.getMinZ(), box.getMaxZ()));
        return closest.distance(location.toVector());
    }

    /**
     * Checks that no block is between a burst and the middle or the head of a victim.
     */
    private static boolean isExposed(Location location, LivingEntity victim) {
        for (Vector place : new Vector[]{victim.getBoundingBox().getCenter(), victim.getEyeLocation().toVector()}) {
            Vector path = place.subtract(location.toVector());
            if (path.isZero() || Objects.isNull(location.getWorld().rayTraceBlocks(location, path, path.length(), FluidCollisionMode.NEVER, true))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Keeps a Juggernaut from walking and from lighting its fuse during a pounce, and while it catches its breath after it.
     */
    private static class PounceGoal implements Goal<Creeper> {

        private final Creeper creeper;

        private PounceGoal(Creeper creeper) {
            this.creeper = creeper;
        }

        @Override
        public boolean shouldActivate() {
            return pouncingCreepers.contains(creeper.getUniqueId());
        }

        @Override
        public GoalKey<Creeper> getKey() {
            return POUNCE_GOAL;
        }

        @Override
        public EnumSet<GoalType> getTypes() {
            return EnumSet.of(GoalType.MOVE);
        }
    }
}
