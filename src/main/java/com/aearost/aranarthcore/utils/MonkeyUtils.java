package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.items.produce.FruitSapling;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import com.aearost.aranarthcore.objects.MonkeyBody;
import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.VanillaGoal;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the Monkeys: their body, their shyness, the treats they like and the gifts they bring back for those.
 */
public class MonkeyUtils {

    /** The name of the frog variant that marks Monkeys on minimaps. */
    public static final String MARKER_NAME = "monkey";

    /** Everything a fox does that a Monkey does too. It never hunts, steals, sleeps, breeds or trusts anyone. */
    private static final Set<GoalKey<?>> KEPT_GOALS = Set.of(VanillaGoal.FOX_FLOAT, VanillaGoal.FOX_PANIC, VanillaGoal.FOX_FOLLOW_PARENT,
            VanillaGoal.WATER_AVOIDING_RANDOM_STROLL, VanillaGoal.FOX_LOOK_AT_PLAYER);
    /** Ticks after a fox appears in which the game may still add goals to it. */
    private static final int GOAL_SETUP_TICKS = 40;

    /** Blocks a Monkey can fall without getting hurt, as it jumps down from trees. */
    private static final double SAFE_FALL_HEIGHT = 64;

    private static final double SHY_DISTANCE = 8;
    private static final double FLEE_DISTANCE = 12;
    private static final double SAFE_DISTANCE = 10;
    private static final double FLEE_SPEED = 1.5;
    /** Ticks before it looks for a tree to flee to again when there was none. */
    private static final int FLEE_RETRY = 100;
    private static final int MIN_CLIMB_WAIT = 600; // ticks
    private static final int MAX_CLIMB_WAIT = 1800; // ticks
    private static final int CLIMB_RETRY = 200; // ticks

    /** Blocks from which a baby and an adult notice each other. */
    private static final double FAMILY_DISTANCE = 16;
    private static final double BABY_SPEED = 1.4;
    /** Ticks a baby plays on the ground before it wants a ride again. */
    private static final int MIN_PLAY_TIME = 300;
    private static final int MAX_PLAY_TIME = 900;
    /** Ticks an adult waits for a baby before it climbs without it. */
    private static final int BABY_WAIT = 200;

    private static final double TREAT_DISTANCE = 14;
    /** How close it comes to a player. */
    private static final double REACH_DISTANCE = 2.5;
    private static final double TEMPT_SPEED = 1.1;
    private static final int FULL_TIME = 24000; // ticks
    private static final int MIN_GIFT_WAIT = 2400; // ticks
    private static final int MAX_GIFT_WAIT = 4800; // ticks
    /** Ticks it tries to reach the player for, and how close the player has to be for it to try. */
    private static final int GIFT_TIMEOUT = 1200;
    private static final double GIFT_DISTANCE = 48;
    private static final int GIVE_DURATION = 40; // ticks
    private static final int MAX_DAILY_GIFTS = 5;
    private static final int GIFT_COUNT_TTL = 172800; // seconds
    /** One in this many ticks of the custom mobs a Monkey chatters. */
    private static final int CHATTER_CHANCE = 50;

    private static final List<ProduceType> FRUIT = List.of(ProduceType.BANANA, ProduceType.MANGO, ProduceType.AVOCADO, ProduceType.LYCHEE,
            ProduceType.PINEAPPLE);

    /** Monkey UUID - what it is up to. */
    private static final Map<UUID, Mind> minds = new HashMap<>();
    /** The key of a player and day - the gifts of that day. Used by asynchronous tasks, one at a time. */
    private static final Map<String, Integer> giftCounts = new HashMap<>();

    /**
     * Makes every Monkey let go of its tree and forget what it was up to.
     */
    public static void disable() {
        MonkeyRideUtils.disable();
        MonkeyClimbUtils.disable();
        minds.clear();
    }

    /**
     * Gets a fox that just spawned or loaded ready to be a Monkey.
     *
     * @param fox The fox.
     */
    public static void prepare(Fox fox) {
        // It may have been saved while it was up in a tree
        MonkeyClimbUtils.restoreMovement(fox);
        fox.setCanPickupItems(false);
        fox.getAttribute(Attribute.SAFE_FALL_DISTANCE).setBaseValue(SAFE_FALL_HEIGHT);
        fox.setSleeping(false);
        fox.setSitting(false);
        removeFoxGoals(fox);
        updateBody(fox);
    }

    private static void removeFoxGoals(Fox fox) {
        for (Goal<Fox> goal : Bukkit.getMobGoals().getAllGoals(fox)) {
            if (!KEPT_GOALS.contains(goal.getKey())) {
                Bukkit.getMobGoals().removeGoal(fox, goal);
            }
        }
    }

    /**
     * Makes a Monkey without a body look and sound like a regular fox.
     *
     * @param fox The fox.
     */
    public static void showFox(Fox fox) {
        fox.setInvisible(false);
        fox.setSilent(false);
    }

    /**
     * Gives the Monkey its body, or leaves it looking like a fox for as long as there are too many bodies around.
     *
     * @return The body, or null if it has none.
     */
    private static MonkeyBody updateBody(Fox fox) {
        // A baby that grew up needs the body of an adult
        if (CreatureBodyUtils.getBody(fox) instanceof MonkeyBody body && body.isBaby() == fox.isAdult()) {
            CreatureBodyUtils.detach(fox);
        }
        if (!CreatureBodyUtils.attachIfRoom(fox, MonkeyBody::new)) {
            // It may have been saved while it wore its body
            showFox(fox);
        }
        return CreatureBodyUtils.getBody(fox) instanceof MonkeyBody body ? body : null;
    }

    /**
     * Lets a Monkey flee, beg, climb, bring its gift or do whatever else it is up to.
     *
     * @param fox The Monkey.
     */
    public static void tick(Fox fox) {
        MonkeyBody body = updateBody(fox);
        CustomMobUtils.showGivenName(fox);
        if (fox.getTicksLived() < GOAL_SETUP_TICKS) {
            removeFoxGoals(fox);
        }
        // Some foxes spawn with something in their mouth, which would be a free drop
        fox.getEquipment().setItemInMainHand(null);
        if (Objects.isNull(body)) {
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextInt(CHATTER_CHANCE) == 0) {
            float pitch = random.nextFloat(1.4F, 1.6F) + (fox.isAdult() ? 0 : 0.4F);
            CustomMobUtils.playSound(fox.getLocation(), Sound.ENTITY_DOLPHIN_AMBIENT, 0.7F, pitch);
        }
        int now = Bukkit.getCurrentTick();
        Mind mind = minds.computeIfAbsent(fox.getUniqueId(), uuid -> new Mind(now + rollClimbWait(), fox.getHealth()));
        boolean isHurt = fox.getHealth() < mind.health;
        mind.health = fox.getHealth();
        if (fox.isLeashed() || fox.isInsideVehicle()) {
            return;
        }

        if (!MonkeyClimbUtils.isInTree(fox) && !MonkeyRideUtils.isRiding(fox)) {
            MonkeyClimbUtils.freeFromBlocks(fox);
        }
        if (!fox.isAdult()) {
            tickBaby(fox, mind, isHurt, now);
            return;
        }
        if (MonkeyClimbUtils.isClimbing(fox)) {
            if (mind.isGiftDue(now) || Objects.isNull(mind.giver) && Objects.nonNull(findTreatHolder(fox))) {
                MonkeyClimbUtils.callDown(fox);
            }
            return;
        }
        if (mind.isGiftDue(now)) {
            bringGift(fox, body, mind, now);
            return;
        }
        if (flee(fox, mind, isHurt, now)) {
            return;
        }
        if (Objects.nonNull(mind.giver)) {
            // Looks for something in the trees
            if (now >= mind.nextClimbTick && !waitForBaby(fox, mind, now)) {
                mind.nextClimbTick = now + CLIMB_RETRY;
                if (MonkeyClimbUtils.climbNearestTree(fox, false)) {
                    MonkeyClimbUtils.keepUp(fox);
                }
            }
            return;
        }
        if (beg(fox, mind, now) || now < mind.nextClimbTick || waitForBaby(fox, mind, now)) {
            return;
        }
        mind.nextClimbTick = now + (MonkeyClimbUtils.climbNearestTree(fox, false) ? rollClimbWait() : CLIMB_RETRY);
    }

    /**
     * Lets a baby ride an adult, play on the ground for a while, or run to an adult when it is scared.
     */
    private static void tickBaby(Fox baby, Mind mind, boolean isHurt, int now) {
        if (MonkeyRideUtils.isRiding(baby)) {
            mind.nextRideTick = now + ThreadLocalRandom.current().nextInt(MIN_PLAY_TIME, MAX_PLAY_TIME + 1);
            return;
        }

        Player player = WildAnimalUtils.findScaryPlayer(baby, SHY_DISTANCE, 0);
        boolean isScared = Objects.nonNull(player) && player.isSprinting();
        Fox adult = isScared || isHurt || now >= mind.nextRideTick ? findPartner(baby) : null;
        if (Objects.nonNull(adult)) {
            if (isHurt) {
                // Keeps running to it after the first moment
                mind.nextRideTick = now;
            }
            if (!MonkeyRideUtils.hopOn(adult, baby)) {
                baby.getPathfinder().moveTo(adult, isScared || isHurt ? FLEE_SPEED : BABY_SPEED);
            }
        } else if (isScared) {
            WildAnimalUtils.runAway(baby, player, FLEE_DISTANCE, SAFE_DISTANCE, FLEE_SPEED);
        }
    }

    /**
     * Finds the nearest adult that can carry a baby, or the nearest baby that an adult can carry.
     */
    private static Fox findPartner(Fox fox) {
        Fox nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Fox other : fox.getLocation().getNearbyEntitiesByType(Fox.class, FAMILY_DISTANCE)) {
            double distance = other.getLocation().distanceSquared(fox.getLocation());
            if (distance < nearestDistance && (fox.isAdult() ? MonkeyRideUtils.canRide(fox, other) : MonkeyRideUtils.canRide(other, fox))) {
                nearest = other;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    /**
     * Makes an adult that wants to climb wait for a baby around it, which comes to hop on.
     *
     * @return True if it still waits.
     */
    private static boolean waitForBaby(Fox adult, Mind mind, int now) {
        Fox baby = findPartner(adult);
        Mind babyMind = Objects.isNull(baby) ? null : minds.get(baby.getUniqueId());
        if (Objects.isNull(babyMind)) {
            mind.waitUntilTick = 0;
            return false;
        }
        if (mind.waitUntilTick == 0) {
            mind.waitUntilTick = now + BABY_WAIT;
        }
        if (now >= mind.waitUntilTick) {
            mind.waitUntilTick = 0;
            return false;
        }

        babyMind.nextRideTick = Math.min(babyMind.nextRideTick, now);
        adult.getPathfinder().stopPathfinding();
        adult.lookAt(baby);
        return true;
    }

    private static int rollClimbWait() {
        return ThreadLocalRandom.current().nextInt(MIN_CLIMB_WAIT, MAX_CLIMB_WAIT + 1);
    }

    /**
     * Forgets what a Monkey was up to, as it is gone.
     *
     * @param fox The Monkey.
     */
    public static void forget(Fox fox) {
        minds.remove(fox.getUniqueId());
    }

    /**
     * Makes the Monkey run up a tree when somebody runs at it or hurts it, or away if there is no tree.
     *
     * @return True if it flees.
     */
    private static boolean flee(Fox fox, Mind mind, boolean isHurt, int now) {
        Player player = WildAnimalUtils.findScaryPlayer(fox, SHY_DISTANCE, 0);
        boolean isScared = Objects.nonNull(player) && player.isSprinting();
        if (!isScared && !isHurt) {
            return false;
        }
        if (now >= mind.nextFleeTick) {
            mind.nextFleeTick = now + FLEE_RETRY;
            if (MonkeyClimbUtils.climbNearestTree(fox, true)) {
                return true;
            }
        }
        if (isScared) {
            WildAnimalUtils.runAway(fox, player, FLEE_DISTANCE, SAFE_DISTANCE, FLEE_SPEED);
        }
        return isScared;
    }

    /**
     * Makes a hungry Monkey come to a player who holds a treat.
     *
     * @return True if there is such a player.
     */
    private static boolean beg(Fox fox, Mind mind, int now) {
        Player player = now < mind.fullUntilTick ? null : findTreatHolder(fox);
        if (Objects.isNull(player)) {
            return false;
        }
        approach(fox, player);
        return true;
    }

    /**
     * Makes the Monkey walk up to a player.
     *
     * @return True if it is there.
     */
    private static boolean approach(Fox fox, Player player) {
        if (!WildAnimalUtils.isWithin(player, fox, REACH_DISTANCE)) {
            fox.getPathfinder().moveTo(player, TEMPT_SPEED);
            return false;
        }
        fox.getPathfinder().stopPathfinding();
        fox.lookAt(player);
        return true;
    }

    private static Player findTreatHolder(Fox fox) {
        for (Player player : fox.getTrackedBy()) {
            if (isTreat(player.getInventory().getItemInMainHand()) && isApproachable(player) && WildAnimalUtils.isWithin(player, fox, TREAT_DISTANCE)) {
                return player;
            }
        }
        return null;
    }

    private static boolean isApproachable(Player player) {
        return player.isOnline() && !player.isDead() && player.getGameMode() != GameMode.SPECTATOR
                && !AranarthUtils.getPlayer(player.getUniqueId()).isVanished();
    }

    /**
     * Checks for a plain Melon Slice or Cocoa Beans, as Cantaloupe and Coffee Beans are made from those.
     */
    private static boolean isTreat(ItemStack item) {
        return (item.getType() == Material.MELON_SLICE || item.getType() == Material.COCOA_BEANS) && !item.hasItemMeta();
    }

    /**
     * Lets a player give a treat to a Monkey, which goes to find something in return.
     *
     * @param e The event.
     * @return True if the player tried to feed a Monkey.
     */
    public static boolean handleFeeding(PlayerInteractEntityEvent e) {
        if (e.isCancelled() || !(e.getRightClicked() instanceof Fox fox) || CustomMobUtils.getType(fox) != CustomMobType.MONKEY) {
            return false;
        }
        Player player = e.getPlayer();
        if (!isTreat(player.getInventory().getItem(e.getHand()))) {
            return false;
        }

        e.setCancelled(true);
        Mind mind = minds.get(fox.getUniqueId());
        if (e.getHand() != EquipmentSlot.HAND || !fox.isAdult() || Objects.isNull(mind) || mind.isBeingFed) {
            return true;
        }
        if (Objects.nonNull(mind.giver) || Bukkit.getCurrentTick() < mind.fullUntilTick) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "custom_mob.monkey_full")));
            return true;
        }

        mind.isBeingFed = true;
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            boolean isAllowed = claimDailyGift(player.getUniqueId());
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                mind.isBeingFed = false;
                feed(fox, mind, player, isAllowed);
            });
        });
        return true;
    }

    private static void feed(Fox fox, Mind mind, Player player, boolean isAllowed) {
        ItemStack treat = player.getInventory().getItemInMainHand();
        if (!fox.isValid() || !player.isOnline() || !isTreat(treat)) {
            return;
        }
        if (!isAllowed) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "custom_mob.monkey_limit")));
            return;
        }

        Location mouth = fox.getLocation().add(0, 1, 0);
        fox.getWorld().spawnParticle(Particle.ITEM, mouth, 12, 0.15, 0.1, 0.15, 0.04, treat.asOne());
        fox.getWorld().spawnParticle(Particle.HEART, mouth.add(0, 0.4, 0), 4, 0.3, 0.2, 0.3);
        CustomMobUtils.playSound(fox.getLocation(), Sound.ENTITY_PANDA_EAT, 1F, 1.4F);
        if (player.getGameMode() != GameMode.CREATIVE) {
            treat.subtract();
        }
        int now = Bukkit.getCurrentTick();
        mind.giver = player.getUniqueId();
        mind.giftTick = now + ThreadLocalRandom.current().nextInt(MIN_GIFT_WAIT, MAX_GIFT_WAIT + 1);
        mind.fullUntilTick = now + FULL_TIME;
        mind.nextClimbTick = now + GIVE_DURATION;
    }

    /**
     * Counts a gift for a player, shared by both servers. Runs asynchronously, as it reads the database.
     *
     * @return True if the player may still get a gift today.
     */
    private static synchronized boolean claimDailyGift(UUID uuid) {
        String key = "monkeyGifts:" + uuid + ":" + LocalDate.now();
        int count = giftCounts.getOrDefault(key, 0);
        if (DatabaseManager.isActive()) {
            String saved = DatabaseManager.getInstance().loadTempData(key);
            count = Math.max(count, Objects.isNull(saved) ? 0 : Integer.parseInt(saved));
        }
        if (count >= MAX_DAILY_GIFTS) {
            return false;
        }

        count++;
        // Only the gifts of today matter
        giftCounts.keySet().removeIf(other -> !other.endsWith(LocalDate.now().toString()));
        giftCounts.put(key, count);
        if (DatabaseManager.isActive()) {
            DatabaseManager.getInstance().saveTempData(key, String.valueOf(count), GIFT_COUNT_TTL);
        }
        return true;
    }

    /**
     * Walks up to the player who fed the Monkey, holds out the gift for a moment and lets go of it.
     */
    private static void bringGift(Fox fox, MonkeyBody body, Mind mind, int now) {
        Player player = Bukkit.getPlayer(mind.giver);
        boolean isGone = Objects.isNull(player) || !isApproachable(player) || !WildAnimalUtils.isWithin(player, fox, GIFT_DISTANCE);
        if (isGone || now > mind.giftTick + GIFT_TIMEOUT) {
            finishGift(body, mind, now);
            return;
        }

        if (Objects.isNull(mind.gift)) {
            mind.gift = rollGift();
            body.setGift(mind.gift);
        }
        if (!approach(fox, player)) {
            body.setStance(MonkeyBody.Stance.GROUND);
            mind.giveTick = 0;
            return;
        }
        if (mind.giveTick == 0) {
            mind.giveTick = now + GIVE_DURATION;
            body.setStance(MonkeyBody.Stance.GIVE);
            CustomMobUtils.playSound(fox.getLocation(), Sound.ENTITY_DOLPHIN_PLAY, 0.8F, 1.5F);
        }
        if (now < mind.giveTick) {
            return;
        }

        Location hand = fox.getLocation().add(0, 0.6, 0);
        Item item = fox.getWorld().dropItem(hand, mind.gift);
        item.setOwner(player.getUniqueId());
        Vector toPlayer = player.getLocation().toVector().subtract(hand.toVector()).setY(0);
        item.setVelocity(toPlayer.multiply(0.1).setY(0.2));
        finishGift(body, mind, now);
    }

    private static void finishGift(MonkeyBody body, Mind mind, int now) {
        body.setGift(ItemStack.empty());
        body.setStance(MonkeyBody.Stance.GROUND);
        mind.giver = null;
        mind.gift = null;
        mind.giveTick = 0;
        mind.nextClimbTick = now + CLIMB_RETRY;
    }

    /**
     * Rolls what the Monkey found: mostly fruit, sometimes a sapling, and very rarely something shiny.
     */
    private static ItemStack rollGift() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int roll = random.nextInt(100);
        if (roll < 60) {
            return new Produce(FRUIT.get(random.nextInt(FRUIT.size()))).getItem();
        } else if (roll < 70) {
            return new ItemStack(Material.COCOA_BEANS, random.nextInt(2, 5));
        } else if (roll < 78) {
            return new ItemStack(Material.BAMBOO, random.nextInt(2, 5));
        } else if (roll < 85) {
            return new ItemStack(Material.VINE, random.nextInt(1, 4));
        } else if (roll < 97) {
            return FruitSapling.createRandom();
        }
        return new ItemStack(random.nextBoolean() ? Material.EMERALD : Material.GOLD_NUGGET);
    }

    /**
     * Represents what a Monkey is up to while it is loaded.
     */
    private static class Mind {

        private double health;
        private int nextClimbTick;
        private int nextFleeTick;
        /** The tick from which a baby wants a ride. */
        private int nextRideTick;
        /** The tick until which an adult waits for a baby before it climbs, or 0 if it does not. */
        private int waitUntilTick;
        /** The tick from which it is hungry again. */
        private int fullUntilTick;
        private boolean isBeingFed;
        /** The player it looks for a gift for, or null. */
        private UUID giver;
        private int giftTick;
        private ItemStack gift;
        /** The tick at which it lets go of the gift, or 0 while it does not hold it out yet. */
        private int giveTick;

        private Mind(int nextClimbTick, double health) {
            this.nextClimbTick = nextClimbTick;
            this.health = health;
        }

        private boolean isGiftDue(int now) {
            return Objects.nonNull(giver) && now >= giftTick;
        }
    }
}
