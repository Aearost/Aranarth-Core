package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.objects.FlyingBoarBody;
import com.destroystokyo.paper.entity.Pathfinder;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.VanillaGoal;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the Flying Boars: families that roam the meadows, glide down from ledges, and charge at whoever hurts them or their piglets.
 */
public class FlyingBoarUtils {

    /** The name of the pig variant with the see-through skin, which is saved with every Flying Boar in the world. */
    public static final String VARIANT_NAME = "flying_boar";

    /** Everything a pig does that a Flying Boar does too. The rest of its life is up to this class. */
    private static final Set<GoalKey<?>> KEPT_GOALS = Set.of(VanillaGoal.FLOAT, VanillaGoal.LOOK_AT_PLAYER, VanillaGoal.RANDOM_LOOK_AROUND);

    /** Blocks from which the members of a family notice each other. */
    private static final double FAMILY_DISTANCE = 16;
    /** Blocks from which a piglet goes back to the nearest adult, and how close it gets. */
    private static final double FOLLOW_DISTANCE = 6;
    private static final double REACH_DISTANCE = 2.5;
    private static final double FOLLOW_SPEED = 1.2;
    /** One in this many ticks of the custom mobs it wanders off, or oinks. */
    private static final int WANDER_CHANCE = 14;
    private static final int OINK_CHANCE = 30;

    private static final int SCARED_TIME = 80; // ticks
    private static final double FLEE_SPEED = 1.6;

    private static final int ANGER_TIME = 200; // ticks
    private static final double ANGER_DISTANCE = 16;
    /** Ticks it snorts and scrapes its hoof before its first charge, and between two charges. */
    private static final int WINDUP_TIME = 30;
    private static final int REST_TIME = 45;
    private static final double CHARGE_SPEED = 1.75;
    private static final int PATH_PERIOD = 4; // ticks
    private static final double HIT_DISTANCE = 1.9;
    private static final double HIT_HEIGHT = 1.6;
    private static final double KNOCKBACK = 0.7;
    private static final double MAX_TURN = 25; // degrees

    /** Ticks between two glides that a family sets out for by itself, and until it looks for a ledge again if there was none. */
    private static final int MIN_GLIDE_WAIT = 2400;
    private static final int MAX_GLIDE_WAIT = 6000;
    private static final int LEDGE_RETRY_TIME = 400;
    /** Ticks after which it gives up on getting to a ledge. */
    private static final int LEDGE_TIMEOUT = 300;
    private static final int LEDGE_ATTEMPTS = 12;
    private static final int MIN_LEDGE_DISTANCE = 3;
    private static final int MAX_LEDGE_DISTANCE = 14;
    /** Blocks next to a ledge that have to be free, and how deep they go down at least. */
    private static final int LEDGE_LENGTH = 4;
    private static final int LEDGE_DEPTH = 4;
    private static final double JUMP_DISTANCE = 1.4;
    /** Blocks past the edge that it aims for. */
    private static final double JUMP_REACH = 3;
    private static final int JUMP_COOLDOWN = 30; // ticks
    private static final double JUMP_SPEED = 0.45;
    private static final double JUMP_HEIGHT = 0.45;
    private static final BlockFace[] LEDGE_SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};

    private static final int MAX_FEATHERS = 2;

    /** Flying Boar UUID - what it is up to. */
    private static final Map<UUID, Mind> minds = new HashMap<>();
    private static BukkitTask moveTask;

    /**
     * Starts moving the Flying Boars that glide or charge.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        moveTask = Bukkit.getScheduler().runTaskTimer(plugin, FlyingBoarUtils::moveAll, 1L, 1L);
    }

    /**
     * Makes every Flying Boar forget what it was up to.
     */
    public static void disable() {
        if (Objects.nonNull(moveTask)) {
            moveTask.cancel();
            moveTask = null;
        }
        FlyingBoarGlideUtils.disable();
        minds.clear();
    }

    /**
     * Gets a pig that just spawned or loaded ready to be a Flying Boar.
     *
     * @param pig The pig.
     */
    public static void prepare(Pig pig) {
        CustomMobUtils.keepOnlyGoals(pig, KEPT_GOALS);
        FlyingBoarGlideUtils.track(pig);
        minds.computeIfAbsent(pig.getUniqueId(), uuid -> new Mind(pig));
        updateBody(pig);
    }

    /**
     * Forgets what a Flying Boar was up to, as it is gone.
     *
     * @param boar The Flying Boar.
     */
    public static void forget(Pig boar) {
        // One that went to another world is another entity with the same UUID
        minds.computeIfPresent(boar.getUniqueId(), (uuid, mind) -> mind.boar == boar ? null : mind);
    }

    /**
     * Hides a pig under its body, and keeps it from making the sounds of a regular pig.
     *
     * @param pig The pig.
     */
    public static void hidePig(Pig pig) {
        WildPigUtils.hide(pig, VARIANT_NAME);
        pig.setSilent(true);
    }

    /**
     * Makes a Flying Boar without a body look and sound like a regular pig.
     *
     * @param pig The pig.
     */
    public static void showPig(Pig pig) {
        WildPigUtils.show(pig, VARIANT_NAME);
        pig.setSilent(false);
    }

    /**
     * Gives the Flying Boar its body, or leaves it looking like a pig for as long as there are too many bodies around.
     *
     * @return The body, or null if it has none.
     */
    private static FlyingBoarBody updateBody(Pig boar) {
        // A piglet that grew up needs the body of an adult
        if (CreatureBodyUtils.getBody(boar) instanceof FlyingBoarBody body && body.isBaby() == boar.isAdult()) {
            CreatureBodyUtils.detach(boar);
        }
        if (!CreatureBodyUtils.attachIfRoom(boar, FlyingBoarBody::new)) {
            // It may have been saved while it wore its body
            showPig(boar);
        }
        return CreatureBodyUtils.getBody(boar) instanceof FlyingBoarBody body ? body : null;
    }

    /**
     * Lets a Flying Boar flee, stay with its family, go to a ledge or wander around.
     *
     * @param boar The Flying Boar.
     */
    public static void tick(Pig boar) {
        FlyingBoarBody body = updateBody(boar);
        WildPigUtils.dropSaddle(boar);
        CustomMobUtils.showGivenName(boar);
        if (boar.getTicksLived() < CustomMobUtils.GOAL_SETUP_TICKS) {
            CustomMobUtils.keepOnlyGoals(boar, KEPT_GOALS);
        }
        if (Objects.nonNull(body) && ThreadLocalRandom.current().nextInt(OINK_CHANCE) == 0) {
            playSound(boar, Sound.ENTITY_PIG_BIG_AMBIENT, Sound.ENTITY_BABY_PIG_AMBIENT, 0.8F);
        }

        int now = Bukkit.getCurrentTick();
        Mind mind = minds.computeIfAbsent(boar.getUniqueId(), uuid -> new Mind(boar));
        if (boar.getHealth() < mind.health) {
            mind.scaredUntil = now + SCARED_TIME;
            mind.ledge = null;
        }
        mind.health = boar.getHealth();
        if (Objects.nonNull(mind.enemy) || boar.isLeashed() || boar.isInsideVehicle() || FlyingBoarGlideUtils.isGliding(boar)) {
            return;
        }
        act(boar, mind, now);
    }

    private static void act(Pig boar, Mind mind, int now) {
        boolean isScared = now < mind.scaredUntil;
        Pig adult = boar.isAdult() ? null : findNearestAdult(boar);
        if (Objects.nonNull(adult) && !boar.getLocation().getNearbyEntitiesByType(Pig.class, isScared ? REACH_DISTANCE : FOLLOW_DISTANCE).contains(adult)) {
            // Unless it is about to jump after its family
            if (Objects.isNull(mind.ledge)) {
                boar.getPathfinder().moveTo(adult.getLocation(), isScared ? FLEE_SPEED : FOLLOW_SPEED);
                return;
            }
        }
        if (isScared) {
            if (Objects.isNull(adult) && !boar.getPathfinder().hasPath()) {
                WildAnimalUtils.walkSomewhere(boar, FLEE_SPEED);
            }
            return;
        }

        if (Objects.nonNull(mind.ledge)) {
            if (now >= mind.ledgeUntil) {
                mind.ledge = null;
            } else if (!boar.getPathfinder().hasPath()) {
                boar.getPathfinder().moveTo(mind.ledge.edge(), 1);
            }
            return;
        }
        if (boar.isAdult() && now >= mind.nextLedgeTick) {
            mind.nextLedgeTick = now + (setOutForLedge(boar, now) ? rollGlideWait() : LEDGE_RETRY_TIME);
            return;
        }
        if (!boar.getPathfinder().hasPath() && ThreadLocalRandom.current().nextInt(WANDER_CHANCE) == 0) {
            WildAnimalUtils.walkSomewhere(boar, 1);
        }
    }

    private static int rollGlideWait() {
        return ThreadLocalRandom.current().nextInt(MIN_GLIDE_WAIT, MAX_GLIDE_WAIT + 1);
    }

    private static boolean isFlyingBoar(Entity entity) {
        return CustomMobUtils.getType(entity) == CustomMobType.FLYING_BOAR;
    }

    private static Pig findNearestAdult(Pig piglet) {
        Pig nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Pig other : piglet.getLocation().getNearbyEntitiesByType(Pig.class, FAMILY_DISTANCE)) {
            double distance = other.getLocation().distanceSquared(piglet.getLocation());
            if (distance < nearestDistance && other.isAdult() && isFlyingBoar(other)) {
                nearest = other;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    /**
     * Sends a Flying Boar and its family to a ledge nearby to glide down from, if anybody is there to see it.
     *
     * @return True if there is a ledge that it can reach.
     */
    private static boolean setOutForLedge(Pig boar, int now) {
        if (boar.getTrackedBy().isEmpty() || !boar.isOnGround()) {
            return false;
        }
        Ledge ledge = findLedge(boar.getLocation());
        if (Objects.isNull(ledge)) {
            return false;
        }
        Pathfinder.PathResult path = boar.getPathfinder().findPath(ledge.edge());
        if (Objects.isNull(path) || !path.canReachFinalPoint()) {
            return false;
        }

        for (Pig member : boar.getLocation().getNearbyEntitiesByType(Pig.class, FAMILY_DISTANCE)) {
            Mind mind = isFlyingBoar(member) ? minds.get(member.getUniqueId()) : null;
            if (Objects.nonNull(mind) && Objects.isNull(mind.enemy)) {
                mind.ledge = ledge;
                mind.ledgeUntil = now + LEDGE_TIMEOUT;
                mind.nextLedgeTick = now + rollGlideWait();
            }
        }
        return true;
    }

    /**
     * Finds the edge of a cliff around a location.
     *
     * @return The ledge, or null if there is none.
     */
    private static Ledge findLedge(Location location) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < LEDGE_ATTEMPTS; attempt++) {
            double angle = random.nextDouble(2 * Math.PI);
            Vector direction = new Vector(Math.cos(angle), 0, Math.sin(angle));
            // Follows the ground away from it, as a random place is hardly ever right at an edge
            for (int distance = MIN_LEDGE_DISTANCE; distance <= MAX_LEDGE_DISTANCE; distance++) {
                Location edge = WildAnimalUtils.findPlaceToStand(location.clone().add(direction.clone().multiply(distance)));
                if (Objects.isNull(edge)) {
                    continue;
                }
                for (BlockFace side : LEDGE_SIDES) {
                    if (isDrop(edge.getBlock(), side)) {
                        return new Ledge(edge, side.getDirection());
                    }
                }
            }
        }
        return null;
    }

    /**
     * Checks that a side of a block goes down far enough to glide from, onto harmless ground, without loading any chunk.
     */
    private static boolean isDrop(Block feet, BlockFace side) {
        for (int i = 1; i <= LEDGE_LENGTH; i++) {
            Block block = feet.getRelative(side, i);
            if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                return false;
            }
            for (int offsetY = 1; offsetY >= -LEDGE_DEPTH; offsetY--) {
                Block free = block.getRelative(BlockFace.UP, offsetY);
                if (!free.isPassable() || free.isLiquid()) {
                    return false;
                }
            }
        }
        return FlyingBoarGlideUtils.isSafeLanding(feet.getRelative(side, LEDGE_LENGTH).getLocation());
    }

    private static void moveAll() {
        FlyingBoarGlideUtils.moveAll();
        int now = Bukkit.getCurrentTick();
        for (Mind mind : minds.values()) {
            if (!mind.boar.isValid()) {
                continue;
            }
            if (Objects.nonNull(mind.enemy)) {
                charge(mind.boar, mind, now);
            } else if (Objects.nonNull(mind.ledge)) {
                jump(mind.boar, mind);
            }
        }
    }

    /**
     * Makes a Flying Boar jump once it is at its ledge.
     */
    private static void jump(Pig boar, Mind mind) {
        Location edge = mind.ledge.edge();
        if (!edge.getWorld().equals(boar.getWorld())) {
            mind.ledge = null;
            return;
        }
        if (FlyingBoarGlideUtils.isGliding(boar)) {
            mind.ledge = null;
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (now < mind.nextJumpTick || !boar.isOnGround() || boar.isLeashed() || boar.isInsideVehicle()
                || edge.distanceSquared(boar.getLocation()) > JUMP_DISTANCE * JUMP_DISTANCE) {
            return;
        }

        // Tries again if it jumps short, as another one may be in its way
        mind.nextJumpTick = now + JUMP_COOLDOWN;
        Vector direction = edge.clone().add(mind.ledge.direction().clone().multiply(JUMP_REACH)).subtract(boar.getLocation()).toVector().setY(0).normalize();
        boar.getPathfinder().stopPathfinding();
        WildAnimalUtils.turnTowards(boar, FlyingBoarGlideUtils.getYaw(direction), 180);
        boar.setVelocity(direction.multiply(JUMP_SPEED).setY(JUMP_HEIGHT));
    }

    /**
     * Makes a Flying Boar snort at the player who hurt it or its family, and then run into them.
     */
    private static void charge(Pig boar, Mind mind, int now) {
        Player enemy = Bukkit.getPlayer(mind.enemy);
        if (now >= mind.enemyUntil || boar.isLeashed() || boar.isInsideVehicle() || Objects.isNull(enemy) || !WildAnimalUtils.isVulnerable(enemy)
                || !WildAnimalUtils.isWithin(enemy, boar, ANGER_DISTANCE)) {
            mind.enemy = null;
            boar.getPathfinder().stopPathfinding();
            setStance(boar, FlyingBoarBody.Stance.CALM);
            return;
        }
        if (FlyingBoarGlideUtils.isGliding(boar)) {
            return;
        }

        if (now < mind.chargeFrom) {
            boar.getPathfinder().stopPathfinding();
            boar.lookAt(enemy);
            WildAnimalUtils.turnTowards(boar, FlyingBoarGlideUtils.getYaw(enemy.getLocation().toVector().subtract(boar.getLocation().toVector())), MAX_TURN);
            setStance(boar, FlyingBoarBody.Stance.WINDUP);
            return;
        }
        setStance(boar, FlyingBoarBody.Stance.CHARGE);
        if (now >= mind.nextPathTick) {
            mind.nextPathTick = now + PATH_PERIOD;
            boar.getPathfinder().moveTo(enemy, CHARGE_SPEED);
        }

        Vector way = enemy.getLocation().toVector().subtract(boar.getLocation().toVector());
        if (Math.abs(way.getY()) < HIT_HEIGHT && way.setY(0).lengthSquared() < HIT_DISTANCE * HIT_DISTANCE && boar.hasLineOfSight(enemy)) {
            hit(boar, enemy, way);
            mind.chargeFrom = now + REST_TIME;
        }
    }

    private static void hit(Pig boar, Player enemy, Vector way) {
        playSound(boar, Sound.ENTITY_HOGLIN_ATTACK, Sound.ENTITY_BABY_PIG_AMBIENT, 0.8F);
        double health = enemy.getHealth() + enemy.getAbsorptionAmount();
        enemy.damage(CustomMobType.FLYING_BOAR.getAttackDamage(), boar);
        // Not if a shield or anything else stopped the hit
        if (enemy.getHealth() + enemy.getAbsorptionAmount() < health && !enemy.isDead()) {
            enemy.knockback(KNOCKBACK, -way.getX(), -way.getZ());
        }
    }

    private static void setStance(Pig boar, FlyingBoarBody.Stance stance) {
        if (CreatureBodyUtils.getBody(boar) instanceof FlyingBoarBody body) {
            body.setStance(stance);
        }
    }

    /**
     * Makes a Flying Boar go after the player who hurt it, and every adult around go after somebody who hurts a piglet.
     *
     * @param e The event, already known to go through.
     */
    public static void handleHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Pig boar) || !(e.getDamageSource().getCausingEntity() instanceof Player player) || !isFlyingBoar(boar)
                || !WildAnimalUtils.isVulnerable(player)) {
            return;
        }
        if (boar.isAdult()) {
            anger(boar, player);
            return;
        }
        for (Pig other : boar.getLocation().getNearbyEntitiesByType(Pig.class, FAMILY_DISTANCE)) {
            if (other.isAdult() && isFlyingBoar(other)) {
                anger(other, player);
            }
        }
    }

    private static void anger(Pig boar, Player player) {
        Mind mind = minds.get(boar.getUniqueId());
        if (Objects.isNull(mind) || boar.isLeashed()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (Objects.isNull(mind.enemy)) {
            mind.chargeFrom = now + WINDUP_TIME;
            playSound(boar, Sound.ENTITY_HOGLIN_ANGRY, Sound.ENTITY_BABY_PIG_AMBIENT, 0.8F);
            boar.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, boar.getEyeLocation().add(0, 0.4, 0), 3, 0.3, 0.2, 0.3);
        }
        mind.enemy = player.getUniqueId();
        mind.enemyUntil = now + ANGER_TIME;
        mind.ledge = null;
    }

    /**
     * Adds feathers to what an adult drops.
     *
     * @param e The event.
     */
    public static void handleDeath(EntityDeathEvent e) {
        int feathers = ((Pig) e.getEntity()).isAdult() ? ThreadLocalRandom.current().nextInt(MAX_FEATHERS + 1) : 0;
        if (feathers > 0) {
            e.getDrops().add(new ItemStack(Material.FEATHER, feathers));
        }
    }

    /**
     * Plays the squeal of a hurt or dying Flying Boar, as the pig under it is silent.
     *
     * @param boar The Flying Boar.
     */
    public static void playHurtSound(Pig boar) {
        if (boar.isDead()) {
            playSound(boar, Sound.ENTITY_PIG_BIG_DEATH, Sound.ENTITY_BABY_PIG_DEATH, 1F);
        } else {
            playSound(boar, Sound.ENTITY_PIG_BIG_HURT, Sound.ENTITY_BABY_PIG_HURT, 1F);
        }
    }

    private static void playSound(Pig boar, Sound adultSound, Sound babySound, float volume) {
        CustomMobUtils.playSound(boar.getLocation(), boar.isAdult() ? adultSound : babySound, volume, 1F);
    }

    /**
     * Represents a place to jump from.
     *
     * @param edge Where to stand.
     * @param direction The way down.
     */
    private record Ledge(Location edge, Vector direction) {

    }

    /**
     * Represents what a Flying Boar is up to while it is loaded.
     */
    private static class Mind {

        private final Pig boar;
        private double health;
        private int scaredUntil;
        /** The UUID of the player it is after, or null. */
        private UUID enemy;
        private int enemyUntil;
        private int chargeFrom;
        private int nextPathTick;
        /** The ledge it is on its way to, or null. */
        private Ledge ledge;
        private int ledgeUntil;
        private int nextJumpTick;
        private int nextLedgeTick;

        private Mind(Pig boar) {
            this.boar = boar;
            health = boar.getHealth();
            // Soon after it appears for the first time
            nextLedgeTick = Bukkit.getCurrentTick() + ThreadLocalRandom.current().nextInt(LEDGE_RETRY_TIME, MIN_GLIDE_WAIT);
        }
    }
}
