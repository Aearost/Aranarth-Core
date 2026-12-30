package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.objects.TurtleDuckBody;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.VanillaGoal;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the Turtle Ducks: families that paddle around, dabble for food, rest on the shore, follow whoever feeds them and protect their
 * ducklings.
 */
public class TurtleDuckUtils {

    /** The name of the chicken variant with the see-through skin, which is saved with every Turtle Duck in the world. */
    public static final String VARIANT_NAME = "turtle_duck";

    /** Everything a chicken does that a Turtle Duck does too. The rest of its life is up to this class. */
    private static final Set<GoalKey<?>> KEPT_GOALS = Set.of(VanillaGoal.LOOK_AT_PLAYER, VanillaGoal.RANDOM_LOOK_AROUND);
    /** High enough that the egg never comes, as this is set again all the time. */
    private static final int EGG_TIME = 6000; // ticks

    /** Blocks from which the members of a family notice each other, and past which a duckling lost its mother. */
    private static final double FAMILY_DISTANCE = 16;
    private static final double LOST_DISTANCE = 24;
    /** Blocks around its mother in which a duckling keeps itself busy while she stays in one place. */
    private static final double PLAY_DISTANCE = 2;

    private static final double SWIM_SPEED = 0.07; // blocks per tick
    private static final double FAST_SWIM_SPEED = 0.2;
    private static final double MIN_SWIM_DISTANCE = 4;
    private static final double MAX_SWIM_DISTANCE = 12;
    private static final int SWIM_ATTEMPTS = 8;
    private static final double WAY_STEP = 0.75;
    /** Blocks from which it finds its way back to the water, and the number of places it looks at each time. */
    private static final int WATER_DISTANCE = 12;
    private static final int WATER_ATTEMPTS = 24;
    private static final double SHORE_DISTANCE = 1.5;

    private static final double DABBLE_CHANCE = 0.25;
    private static final double DRIFT_CHANCE = 0.15;
    private static final double SHORE_CHANCE = 0.04;
    private static final int MIN_DABBLE_TIME = 50; // ticks
    private static final int MAX_DABBLE_TIME = 100; // ticks
    private static final int MIN_REST_TIME = 400; // ticks
    private static final int MAX_REST_TIME = 1000; // ticks
    /** Ticks after which it gives up on getting somewhere. */
    private static final int WAY_TIMEOUT = 240;

    private static final double FOOD_DISTANCE = 10;
    private static final double REACH_DISTANCE = 2.2;
    private static final double FOLLOW_WALK_SPEED = 1.3;
    private static final int FOLLOW_TIME = 600; // ticks
    /** Ticks after a meal in which it takes no other one from the same player. */
    private static final int MEAL_TIME = 100;

    private static final int SCARED_TIME = 60; // ticks
    private static final double FLEE_DISTANCE = 10;
    private static final double SAFE_DISTANCE = 8;
    private static final double FLEE_WALK_SPEED = 1.5;
    private static final int ANGER_TIME = 200; // ticks
    private static final double ANGER_DISTANCE = 24;
    private static final double CHASE_WALK_SPEED = 1.7;
    private static final double NIP_DISTANCE = 1.7;
    private static final int NIP_COOLDOWN = 20; // ticks
    private static final int MAX_NIP_DAMAGE = 2; // half hearts

    /** One in this many ticks of the custom mobs it quacks. */
    private static final int QUACK_CHANCE = 40;
    private static final float ADULT_PITCH = 0.7F;
    private static final float BABY_PITCH = 1.1F;
    /** One in this many adults killed by a player drops a scute. */
    private static final int SCUTE_CHANCE = 20;

    /** Turtle Duck UUID - what it is up to. */
    private static final Map<UUID, Mind> minds = new HashMap<>();

    /**
     * Makes every Turtle Duck forget what it was up to.
     */
    public static void disable() {
        TurtleDuckSwimUtils.disable();
        minds.clear();
    }

    /**
     * Gets a chicken that just spawned or loaded ready to be a Turtle Duck.
     *
     * @param chicken The chicken.
     */
    public static void prepare(Chicken chicken) {
        CustomMobUtils.keepOnlyGoals(chicken, KEPT_GOALS);
        chicken.setEggLayTime(EGG_TIME);
        TurtleDuckSwimUtils.track(chicken);
        updateBody(chicken);
    }

    /**
     * Forgets what a Turtle Duck was up to, as it is gone.
     *
     * @param duck The Turtle Duck.
     */
    public static void forget(Chicken duck) {
        minds.remove(duck.getUniqueId());
        TurtleDuckSwimUtils.forget(duck);
    }

    /**
     * Hides a chicken under its body with the see-through skin. The server only knows that skin once it restarted with
     * the datapack, so the chicken is made invisible until then.
     *
     * @param chicken The chicken.
     */
    public static void hideChicken(Chicken chicken) {
        Chicken.Variant variant = getVariant();
        if (Objects.nonNull(variant)) {
            chicken.setVariant(variant);
        }
        chicken.setInvisible(Objects.isNull(variant));
        chicken.setSilent(true);
    }

    /**
     * Makes a Turtle Duck without a body look and sound like a regular chicken.
     *
     * @param chicken The chicken.
     */
    public static void showChicken(Chicken chicken) {
        chicken.setInvisible(false);
        chicken.setSilent(false);
        if (chicken.getVariant().equals(getVariant())) {
            chicken.setVariant(Chicken.Variant.WARM);
        }
    }

    private static Chicken.Variant getVariant() {
        NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), VARIANT_NAME);
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.CHICKEN_VARIANT).get(key);
    }

    /**
     * Gives the Turtle Duck its body, or leaves it looking like a chicken for as long as there are too many bodies around.
     *
     * @return The body, or null if it has none.
     */
    private static TurtleDuckBody updateBody(Chicken duck) {
        // A duckling that grew up needs the body of an adult
        if (CreatureBodyUtils.getBody(duck) instanceof TurtleDuckBody body && body.isBaby() == duck.isAdult()) {
            CreatureBodyUtils.detach(duck);
        }
        if (!CreatureBodyUtils.attachIfRoom(duck, TurtleDuckBody::new)) {
            // It may have been saved while it wore its body
            showChicken(duck);
        }
        return CreatureBodyUtils.getBody(duck) instanceof TurtleDuckBody body ? body : null;
    }

    /**
     * Lets a Turtle Duck protect its young, flee, follow somebody with food or do whatever else it is up to.
     *
     * @param duck The Turtle Duck.
     */
    public static void tick(Chicken duck) {
        TurtleDuckBody body = updateBody(duck);
        CustomMobUtils.showGivenName(duck);
        if (duck.getTicksLived() < CustomMobUtils.GOAL_SETUP_TICKS) {
            CustomMobUtils.keepOnlyGoals(duck, KEPT_GOALS);
        }
        duck.setEggLayTime(EGG_TIME);
        throwOffZombies(duck);
        if (ThreadLocalRandom.current().nextInt(QUACK_CHANCE) == 0) {
            playSound(duck, Sound.ENTITY_CHICKEN_AMBIENT, Sound.ENTITY_BABY_CHICKEN_AMBIENT, 0.7F);
        }

        int now = Bukkit.getCurrentTick();
        Mind mind = minds.computeIfAbsent(duck.getUniqueId(), uuid -> new Mind(duck.getHealth()));
        if (duck.getHealth() < mind.health) {
            mind.scaredUntil = now + SCARED_TIME;
            mind.stopResting();
        }
        mind.health = duck.getHealth();

        if (duck.isLeashed() || duck.isInsideVehicle()) {
            TurtleDuckSwimUtils.swimTo(duck, null, 0);
            mind.stopResting();
        } else {
            if (TurtleDuckSwimUtils.isSwimming(duck)) {
                mind.water = duck.getLocation();
                mind.wasSwimming = true;
                if (duck.getPathfinder().hasPath()) {
                    duck.getPathfinder().stopPathfinding();
                }
            }
            act(duck, body, mind, now);
        }
        if (Objects.nonNull(body)) {
            body.setAngry(Objects.nonNull(mind.enemy));
            body.setStance(getStance(duck, mind, now));
        }
    }

    /**
     * Throws off a baby zombie that turned the Turtle Duck into its mount.
     */
    private static void throwOffZombies(Chicken duck) {
        duck.setIsChickenJockey(false);
        for (Entity passenger : duck.getPassengers()) {
            if (passenger instanceof Zombie) {
                duck.removePassenger(passenger);
            }
        }
    }

    private static TurtleDuckBody.Stance getStance(Chicken duck, Mind mind, int now) {
        if (TurtleDuckSwimUtils.isSwimming(duck)) {
            boolean isDabbling = now < mind.dabbleUntil && !TurtleDuckSwimUtils.isPaddling(duck);
            return isDabbling ? TurtleDuckBody.Stance.DABBLE : TurtleDuckBody.Stance.SWIM;
        }
        boolean isResting = now < mind.restUntil && !duck.getPathfinder().hasPath();
        return isResting ? TurtleDuckBody.Stance.REST : TurtleDuckBody.Stance.LAND;
    }

    private static void act(Chicken duck, TurtleDuckBody body, Mind mind, int now) {
        if (chase(duck, body, mind, now)) {
            return;
        }
        if (now < mind.scaredUntil) {
            flee(duck, mind);
            return;
        }

        Chicken mother = duck.isAdult() ? null : findMother(duck, mind);
        if (Objects.nonNull(mother)) {
            followMother(duck, mind, mother, now);
            return;
        }
        Player friend = findFriend(duck, mind, now);
        if (Objects.nonNull(friend)) {
            mind.stopResting();
            if (approach(duck, friend.getLocation(), REACH_DISTANCE, FOLLOW_WALK_SPEED, FAST_SWIM_SPEED / 2)) {
                duck.lookAt(friend);
            }
            return;
        }
        if (TurtleDuckSwimUtils.isSwimming(duck)) {
            wanderOnWater(duck, mind, now);
        } else {
            wanderOnLand(duck, mind, now);
        }
    }

    /**
     * Makes a Turtle Duck swim or walk to a place.
     *
     * @return True if it is there.
     */
    private static boolean approach(Chicken duck, Location destination, double distance, double walkSpeed, double swimSpeed) {
        if (duck.getLocation().distanceSquared(destination) < distance * distance) {
            TurtleDuckSwimUtils.swimTo(duck, null, 0);
            duck.getPathfinder().stopPathfinding();
            return true;
        }
        if (TurtleDuckSwimUtils.isSwimming(duck)) {
            // It hops onto the shore by itself when it bumps into it
            TurtleDuckSwimUtils.swimTo(duck, destination, swimSpeed);
        } else {
            duck.getPathfinder().moveTo(destination, walkSpeed);
        }
        return false;
    }

    /**
     * Makes a mother go after the player who hurt a duckling, and nip them.
     *
     * @return True if she is after somebody.
     */
    private static boolean chase(Chicken duck, TurtleDuckBody body, Mind mind, int now) {
        if (Objects.isNull(mind.enemy)) {
            return false;
        }
        Player enemy = Bukkit.getPlayer(mind.enemy);
        if (now >= mind.enemyUntil || Objects.isNull(enemy) || !isVulnerable(enemy) || !WildAnimalUtils.isWithin(enemy, duck, ANGER_DISTANCE)) {
            mind.enemy = null;
            TurtleDuckSwimUtils.swimTo(duck, null, 0);
            return false;
        }

        if (!approach(duck, enemy.getLocation(), NIP_DISTANCE, CHASE_WALK_SPEED, FAST_SWIM_SPEED)) {
            return true;
        }
        duck.lookAt(enemy);
        if (now >= mind.nextNipTick && duck.hasLineOfSight(enemy)) {
            mind.nextNipTick = now + NIP_COOLDOWN;
            if (Objects.nonNull(body)) {
                body.nip();
            }
            playSound(duck, Sound.ENTITY_CHICKEN_HURT, Sound.ENTITY_BABY_CHICKEN_HURT, 1F);
            enemy.damage(ThreadLocalRandom.current().nextInt(1, MAX_NIP_DAMAGE + 1), duck);
        }
        return true;
    }

    private static boolean isVulnerable(Player player) {
        return WildAnimalUtils.isApproachable(player) && player.getGameMode() != GameMode.CREATIVE;
    }

    /**
     * Makes a hurt Turtle Duck get away from the player who hurt it, or from wherever it is.
     */
    private static void flee(Chicken duck, Mind mind) {
        Player scarer = Objects.isNull(mind.scarer) ? null : Bukkit.getPlayer(mind.scarer);
        boolean isScarerNear = Objects.nonNull(scarer) && WildAnimalUtils.isWithin(scarer, duck, ANGER_DISTANCE);
        if (!TurtleDuckSwimUtils.isSwimming(duck)) {
            if (isScarerNear) {
                WildAnimalUtils.runAway(duck, scarer, FLEE_DISTANCE, SAFE_DISTANCE, FLEE_WALK_SPEED);
            } else if (!duck.getPathfinder().hasPath()) {
                walkSomewhere(duck, FLEE_WALK_SPEED);
            }
            return;
        }

        if (mind.isFleeing && TurtleDuckSwimUtils.isPaddling(duck)) {
            return;
        }
        mind.isFleeing = true;
        Location location = duck.getLocation();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Vector away = isScarerNear ? location.toVector().subtract(scarer.getLocation().toVector()) : Vector.getRandom().subtract(new Vector(0.5, 0, 0.5));
        double angle = Math.atan2(away.getZ(), away.getX());
        for (int attempt = 0; attempt < SWIM_ATTEMPTS; attempt++) {
            // Looks further to the sides the longer it takes
            double turn = random.nextDouble(-1, 1) * Math.PI * (attempt + 1) / SWIM_ATTEMPTS;
            Location goal = findWay(location, angle + turn, FLEE_DISTANCE);
            if (Objects.nonNull(goal)) {
                TurtleDuckSwimUtils.swimTo(duck, goal, FAST_SWIM_SPEED);
                return;
            }
        }
    }

    /**
     * Finds the mother of a duckling, which is the nearest adult for one that has none.
     *
     * @return The mother, or null if there is no adult around.
     */
    private static Chicken findMother(Chicken duckling, Mind mind) {
        if (Objects.nonNull(mind.mother) && mind.mother.isValid() && WildAnimalUtils.isWithin(mind.mother, duckling, LOST_DISTANCE)) {
            return mind.mother;
        }
        mind.mother = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Chicken other : duckling.getLocation().getNearbyEntitiesByType(Chicken.class, FAMILY_DISTANCE)) {
            double distance = other.getLocation().distanceSquared(duckling.getLocation());
            if (distance < nearestDistance && other.isAdult() && isTurtleDuck(other)) {
                mind.mother = other;
                nearestDistance = distance;
            }
        }
        return mind.mother;
    }

    private static boolean isTurtleDuck(Entity entity) {
        return CustomMobUtils.getType(entity) == CustomMobType.TURTLE_DUCK;
    }

    /**
     * Counts the ducklings of a mother that go in front of this one.
     */
    private static int getPlaceInRow(Chicken duckling, Chicken mother) {
        int place = 0;
        for (Map.Entry<UUID, Mind> entry : minds.entrySet()) {
            if (mother.equals(entry.getValue().mother) && entry.getKey().compareTo(duckling.getUniqueId()) < 0) {
                place++;
            }
        }
        return place;
    }

    /**
     * Makes a duckling swim or walk behind its mother, or do what she does while she stays in one place.
     */
    private static void followMother(Chicken duckling, Mind mind, Chicken mother, int now) {
        boolean isSwimming = TurtleDuckSwimUtils.isSwimming(duckling);
        double distance = duckling.getLocation().distance(mother.getLocation());
        Mind motherMind = minds.get(mother.getUniqueId());
        if (isSwimming && TurtleDuckSwimUtils.isSwimming(mother)) {
            if (distance > FAMILY_DISTANCE / 2) {
                TurtleDuckSwimUtils.swimTo(duckling, mother.getLocation(), FAST_SWIM_SPEED);
            } else if (TurtleDuckSwimUtils.isPaddling(mother)) {
                mind.dabbleUntil = 0;
                TurtleDuckSwimUtils.follow(duckling, mother, getPlaceInRow(duckling, mother));
            } else {
                playOnWater(duckling, mind, mother, now);
            }
            return;
        }

        boolean isMotherResting = Objects.nonNull(motherMind) && now < motherMind.restUntil;
        if (approach(duckling, mother.getLocation(), 1.1 + 0.3 * getPlaceInRow(duckling, mother), FOLLOW_WALK_SPEED, FAST_SWIM_SPEED)) {
            mind.restUntil = isMotherResting ? motherMind.restUntil : 0;
        } else {
            mind.restUntil = 0;
        }
    }

    /**
     * Keeps a duckling busy around its mother while she drifts or looks for food.
     */
    private static void playOnWater(Chicken duckling, Mind mind, Chicken mother, int now) {
        if (now < mind.nextChoiceTick) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        mind.nextChoiceTick = now + random.nextInt(30, 70);
        if (random.nextDouble() < DABBLE_CHANCE) {
            TurtleDuckSwimUtils.swimTo(duckling, null, 0);
            mind.dabbleUntil = mind.nextChoiceTick;
            return;
        }

        double angle = random.nextDouble(2 * Math.PI);
        double distance = random.nextDouble(PLAY_DISTANCE / 2, PLAY_DISTANCE);
        Location goal = mother.getLocation().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        if (isOpenWater(goal.getBlock())) {
            TurtleDuckSwimUtils.swimTo(duckling, goal, SWIM_SPEED);
        }
    }

    /**
     * Finds the player who fed the Turtle Duck, or one who holds food for it.
     */
    private static Player findFriend(Chicken duck, Mind mind, int now) {
        Player friend = Objects.isNull(mind.friend) || now >= mind.friendUntil ? null : Bukkit.getPlayer(mind.friend);
        if (Objects.nonNull(friend) && WildAnimalUtils.isApproachable(friend) && WildAnimalUtils.isWithin(friend, duck, LOST_DISTANCE)) {
            return friend;
        }
        mind.friend = null;
        for (Player player : duck.getTrackedBy()) {
            if (isFood(duck, player.getInventory().getItemInMainHand()) && WildAnimalUtils.isApproachable(player)
                    && WildAnimalUtils.isWithin(player, duck, FOOD_DISTANCE)) {
                return player;
            }
        }
        return null;
    }

    /**
     * Checks for bread or any kind of plain seeds, as the seeds of some custom crops are made from those.
     */
    private static boolean isFood(Chicken duck, ItemStack item) {
        return (item.getType() == Material.BREAD || duck.isBreedItem(item)) && !item.hasItemMeta();
    }

    private static void wanderOnWater(Chicken duck, Mind mind, int now) {
        if (now < mind.dabbleUntil) {
            Location location = duck.getLocation();
            duck.getWorld().spawnParticle(Particle.SPLASH, location.add(location.getDirection().setY(0).multiply(0.4)).add(0, 0.3, 0), 3, 0.15, 0, 0.15);
            return;
        }
        boolean isUnderway = TurtleDuckSwimUtils.isPaddling(duck) && !mind.isFleeing;
        if (now < mind.nextChoiceTick && (isUnderway || mind.isDrifting)) {
            return;
        }

        mind.isFleeing = false;
        mind.isDrifting = false;
        mind.shore = null;
        TurtleDuckSwimUtils.swimTo(duck, null, 0);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double roll = random.nextDouble();
        if (roll < DABBLE_CHANCE) {
            mind.dabbleUntil = now + random.nextInt(MIN_DABBLE_TIME, MAX_DABBLE_TIME + 1);
            return;
        }
        if (roll < DABBLE_CHANCE + DRIFT_CHANCE) {
            mind.isDrifting = true;
            mind.nextChoiceTick = now + random.nextInt(MIN_DABBLE_TIME, MAX_DABBLE_TIME + 1);
            return;
        }

        mind.nextChoiceTick = now + WAY_TIMEOUT;
        Location location = duck.getLocation();
        boolean isGoingAshore = roll < DABBLE_CHANCE + DRIFT_CHANCE + SHORE_CHANCE;
        for (int attempt = 0; attempt < SWIM_ATTEMPTS; attempt++) {
            double angle = random.nextDouble(2 * Math.PI);
            Location goal = isGoingAshore ? findShore(location, angle) : findWay(location, angle, random.nextDouble(MIN_SWIM_DISTANCE, MAX_SWIM_DISTANCE));
            if (Objects.nonNull(goal)) {
                mind.shore = isGoingAshore ? goal : null;
                TurtleDuckSwimUtils.swimTo(duck, goal, SWIM_SPEED);
                return;
            }
        }
    }

    /**
     * Lets a Turtle Duck rest on the shore for a while and go back to the water afterwards.
     */
    private static void wanderOnLand(Chicken duck, Mind mind, int now) {
        if (now < mind.restUntil) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (Objects.nonNull(mind.shore)) {
            boolean isThere = mind.shore.getWorld().equals(duck.getWorld()) && approach(duck, mind.shore, SHORE_DISTANCE, 1, SWIM_SPEED);
            if (isThere) {
                mind.restUntil = now + random.nextInt(MIN_REST_TIME, MAX_REST_TIME + 1);
            }
            if (isThere || now >= mind.nextChoiceTick) {
                mind.shore = null;
                mind.nextChoiceTick = 0;
            }
            return;
        }
        if (mind.wasSwimming) {
            // Hopped out by accident, so it goes right back
            mind.wasSwimming = false;
            mind.nextChoiceTick = 0;
        }
        if (now < mind.nextChoiceTick || duck.getPathfinder().hasPath()) {
            return;
        }

        mind.nextChoiceTick = now + random.nextInt(MIN_DABBLE_TIME, MAX_DABBLE_TIME + 1);
        Location water = findWater(duck.getLocation());
        if (Objects.isNull(water) && Objects.nonNull(mind.water) && mind.water.getWorld().equals(duck.getWorld())) {
            water = mind.water;
        }
        if (Objects.isNull(water) || !duck.getPathfinder().moveTo(water, 1)) {
            walkSomewhere(duck, 1);
        }
    }

    private static void walkSomewhere(Chicken duck, double walkSpeed) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location destination = WildAnimalUtils.findPlaceToStand(duck.getLocation().add(random.nextDouble(-6, 6), 0, random.nextDouble(-6, 6)));
        if (Objects.nonNull(destination)) {
            duck.getPathfinder().moveTo(destination, walkSpeed);
        }
    }

    /**
     * Checks whether a block is the top of the water with room for a Turtle Duck above it, without loading any chunk.
     *
     * @param block The block.
     * @return True if a Turtle Duck can swim there.
     */
    static boolean isOpenWater(Block block) {
        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            return false;
        }
        Block above = block.getRelative(BlockFace.UP);
        return block.getType() == Material.WATER && above.isPassable() && !above.isLiquid();
    }

    /**
     * Finds how far a Turtle Duck can swim in a straight line.
     *
     * @return The end of the line, or null if there is hardly any room that way.
     */
    private static Location findWay(Location start, double angle, double distance) {
        Vector step = new Vector(Math.cos(angle), 0, Math.sin(angle)).multiply(WAY_STEP);
        Location end = start.clone();
        double length = 0;
        while (length < distance && isOpenWater(end.clone().add(step).getBlock())) {
            end.add(step);
            length += WAY_STEP;
        }
        return length < MIN_SWIM_DISTANCE / 2 ? null : end;
    }

    /**
     * Finds a place to rest on the shore that a Turtle Duck can reach in a straight line.
     *
     * @return The place, or null if there is none that way.
     */
    private static Location findShore(Location start, double angle) {
        Vector step = new Vector(Math.cos(angle), 0, Math.sin(angle)).multiply(WAY_STEP);
        Location end = start.clone();
        for (double length = 0; length < MAX_SWIM_DISTANCE; length += WAY_STEP) {
            end.add(step);
            if (isOpenWater(end.getBlock())) {
                continue;
            }
            Location place = WildAnimalUtils.findPlaceToStand(end.add(step));
            boolean isLevel = Objects.nonNull(place) && Math.abs(place.getY() - start.getBlockY() - 0.5) < 1;
            return isLevel ? place : null;
        }
        return null;
    }

    private static Location findWater(Location location) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < WATER_ATTEMPTS; attempt++) {
            Location column = location.clone().add(random.nextInt(-WATER_DISTANCE, WATER_DISTANCE + 1), 0,
                    random.nextInt(-WATER_DISTANCE, WATER_DISTANCE + 1));
            for (int offsetY = 1; offsetY >= -4; offsetY--) {
                Block block = column.clone().add(0, offsetY, 0).getBlock();
                if (isOpenWater(block)) {
                    return block.getLocation().add(0.5, 0.5, 0.5);
                }
            }
        }
        return null;
    }

    /**
     * Lets a player feed a Turtle Duck, after which the whole family follows them for a while.
     *
     * @param e The event.
     * @return True if the player tried to feed a Turtle Duck.
     */
    public static boolean handleFeeding(PlayerInteractEntityEvent e) {
        if (e.isCancelled() || !(e.getRightClicked() instanceof Chicken duck) || !isTurtleDuck(duck)) {
            return false;
        }
        Player player = e.getPlayer();
        ItemStack food = player.getInventory().getItem(e.getHand());
        if (!isFood(duck, food)) {
            return false;
        }

        e.setCancelled(true);
        int now = Bukkit.getCurrentTick();
        Mind mind = minds.get(duck.getUniqueId());
        boolean isEating = Objects.nonNull(mind) && player.getUniqueId().equals(mind.friend) && mind.friendUntil - now > FOLLOW_TIME - MEAL_TIME;
        if (e.getHand() != EquipmentSlot.HAND || Objects.isNull(mind) || isEating) {
            return true;
        }

        duck.getWorld().spawnParticle(Particle.ITEM, duck.getEyeLocation(), 8, 0.1, 0.1, 0.1, 0.04, food.asOne());
        CustomMobUtils.playSound(duck.getLocation(), Sound.ENTITY_PARROT_EAT, 0.8F, 1F);
        if (player.getGameMode() != GameMode.CREATIVE) {
            food.subtract();
        }
        for (Chicken member : duck.getLocation().getNearbyEntitiesByType(Chicken.class, FAMILY_DISTANCE)) {
            Mind memberMind = isTurtleDuck(member) ? minds.get(member.getUniqueId()) : null;
            if (Objects.nonNull(memberMind)) {
                memberMind.friend = player.getUniqueId();
                memberMind.friendUntil = now + FOLLOW_TIME;
                memberMind.enemy = null;
                member.getWorld().spawnParticle(Particle.HEART, member.getEyeLocation().add(0, 0.3, 0), 2, 0.2, 0.1, 0.2);
            }
        }
        return true;
    }

    /**
     * Makes a Turtle Duck flee from the player who hurt it, and the adults around a duckling go after that player.
     *
     * @param e The event, already known to go through.
     */
    public static void handleHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Chicken duck) || !(e.getDamageSource().getCausingEntity() instanceof Player player) || !isTurtleDuck(duck)) {
            return;
        }
        Mind mind = minds.get(duck.getUniqueId());
        if (Objects.nonNull(mind)) {
            mind.scarer = player.getUniqueId();
            mind.friend = null;
        }
        if (duck.isAdult() || !isVulnerable(player)) {
            return;
        }

        for (Chicken adult : duck.getLocation().getNearbyEntitiesByType(Chicken.class, FAMILY_DISTANCE)) {
            Mind adultMind = adult.isAdult() && isTurtleDuck(adult) ? minds.get(adult.getUniqueId()) : null;
            if (Objects.nonNull(adultMind)) {
                adultMind.enemy = player.getUniqueId();
                adultMind.enemyUntil = Bukkit.getCurrentTick() + ANGER_TIME;
                adultMind.friend = null;
                adultMind.stopResting();
            }
        }
    }

    /**
     * Stops foxes and ocelots from hunting Turtle Ducks like chickens.
     *
     * @param e The event.
     */
    public static void preventHunting(EntityTargetEvent e) {
        if (e.getTarget() instanceof Chicken chicken && isTurtleDuck(chicken)) {
            e.setCancelled(true);
        }
    }

    /**
     * Replaces the meat of the chicken under a Turtle Duck with a small chance of a scute. Runs after everything that
     * multiplies drops.
     *
     * @param e The event.
     */
    static void handleDeath(EntityDeathEvent e) {
        e.getDrops().removeIf(drop -> drop.getType() == Material.CHICKEN || drop.getType() == Material.COOKED_CHICKEN);
        boolean isAdult = ((Chicken) e.getEntity()).isAdult();
        if (isAdult && Objects.nonNull(e.getEntity().getKiller()) && ThreadLocalRandom.current().nextInt(SCUTE_CHANCE) == 0) {
            e.getDrops().add(new ItemStack(Material.TURTLE_SCUTE));
        }
    }

    /**
     * Plays the squawk of a Turtle Duck that got hurt or died.
     *
     * @param duck The Turtle Duck.
     */
    public static void playHurtSound(Chicken duck) {
        if (duck.isDead()) {
            playSound(duck, Sound.ENTITY_CHICKEN_DEATH, Sound.ENTITY_BABY_CHICKEN_DEATH, 1F);
        } else {
            playSound(duck, Sound.ENTITY_CHICKEN_HURT, Sound.ENTITY_BABY_CHICKEN_HURT, 1F);
        }
    }

    private static void playSound(Chicken duck, Sound adultSound, Sound babySound, float volume) {
        float pitch = (duck.isAdult() ? ADULT_PITCH : BABY_PITCH) + ThreadLocalRandom.current().nextFloat(-0.05F, 0.05F);
        CustomMobUtils.playSound(duck.getLocation(), duck.isAdult() ? adultSound : babySound, volume, pitch);
    }

    /**
     * Represents what a Turtle Duck is up to while it is loaded.
     */
    private static class Mind {

        private double health;
        /** The adult that a duckling follows, or null. */
        private Chicken mother;
        /** The player who fed it last, and until when it follows them. */
        private UUID friend;
        private int friendUntil;
        /** The player that it chases, and until when. */
        private UUID enemy;
        private int enemyUntil;
        private int nextNipTick;
        /** The player who hurt it last. */
        private UUID scarer;
        private int scaredUntil;
        private boolean isFleeing;
        private boolean isDrifting;
        private int nextChoiceTick;
        private int dabbleUntil;
        private int restUntil;
        private boolean wasSwimming;
        /** Where it was on the water last, and where it wants to go ashore. */
        private Location water;
        private Location shore;

        private Mind(double health) {
            this.health = health;
        }

        private void stopResting() {
            dabbleUntil = 0;
            restUntil = 0;
            shore = null;
        }
    }
}
