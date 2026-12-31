package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.objects.NightstalkerBody;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the Nightstalker: its body, the rift from which it steps out behind its target, how it vanishes after a hit to
 * stalk back from another side, and whom it goes after.
 */
public class NightstalkerUtils {

    /** The frog variant of the marker that shows it on minimaps. */
    public static final String MARKER_NAME = "nightstalker";

    private static final double MAX_BLINK_DISTANCE = 16;
    /** The blocks behind its target where it steps out. */
    private static final double BLINK_GAP = 2.5;
    private static final int BLINK_COOLDOWN = 180; // ticks
    /** Ticks a rift is open before it steps out, so that nobody is hit from behind without any warning. */
    private static final int RIFT_TICKS = 15;
    private static final int RIFT_PERIOD = 3; // ticks
    private static final int DARKNESS_DURATION = 50; // ticks

    /** Ticks after a hit until it vanishes, in which its claw comes down. */
    private static final int VANISH_DELAY = 8;
    private static final int VANISH_COOLDOWN = 40; // ticks
    private static final double VANISH_DISTANCE = 7;
    private static final int VANISH_TRIES = 8;
    /** Ticks it creeps back at the pace of a calm one, and how much of its speed that takes. */
    private static final int STALK_TICKS = 40;
    private static final double STALK_SLOWNESS = -0.15;
    private static final NamespacedKey STALK_KEY = new NamespacedKey(AranarthCore.getInstance(), "nightstalker_stalking");

    /** How far above and below its target it may step out. */
    private static final double MAX_CLIMB = 1.5;
    private static final double MAX_DROP = 3;
    /** Slightly above the ground, so that the block below does not count. */
    private static final double GROUND_GAP = 0.1;

    /** The blocks from which it notices somebody who stares at it, like a vanilla enderman. */
    private static final double STARE_DISTANCE = 64;
    /** How far its face is ahead of its middle, where the game expects the eyes. */
    private static final double FACE_REACH = 0.85;
    /** How exactly somebody has to look at it from one block away, like for a vanilla enderman. */
    private static final double STARE_PRECISION = 0.025;

    /** The blocks from which it notices somebody ahead of it, and how far to its sides it looks as the cosine of 60 degrees. */
    private static final double SIGHT_DISTANCE = 16;
    private static final double SIGHT_ANGLE = 0.5;
    /** The blocks from which it comes to the aid of another enderman. */
    private static final double AID_DISTANCE = 24;

    /** The Nightstalkers that are about to step out of a rift. */
    private static final Set<UUID> openRifts = new HashSet<>();
    /** The Nightstalkers that already screamed at whoever they are after. */
    private static final Set<UUID> screamed = new HashSet<>();
    /** Nightstalker UUID - the server tick from which it can vanish again. */
    private static final Map<UUID, Integer> nextVanishTicks = new HashMap<>();

    /**
     * Checks whether an entity is a Nightstalker.
     *
     * @param entity The entity.
     * @return True if it is one.
     */
    public static boolean isNightstalker(Entity entity) {
        return entity instanceof Enderman && CustomMobUtils.getType(entity) == CustomMobType.NIGHTSTALKER;
    }

    /**
     * Gives it the body, or leaves it looking like a big enderman for as long as there are too many bodies around.
     *
     * @param enderman The Nightstalker.
     */
    static void updateBody(Enderman enderman) {
        if (!CreatureBodyUtils.attachIfRoom(enderman, NightstalkerBody::new) && enderman.isInvisible()) {
            // It may have been saved while it wore its body
            enderman.setInvisible(false);
        }
    }

    /**
     * Closes every rift and forgets who screamed.
     */
    static void disable() {
        openRifts.clear();
        screamed.clear();
        nextVanishTicks.clear();
    }

    /**
     * Forgets a Nightstalker that died or unloaded.
     *
     * @param enderman The Nightstalker.
     */
    static void forget(Enderman enderman) {
        openRifts.remove(enderman.getUniqueId());
        screamed.remove(enderman.getUniqueId());
        nextVanishTicks.remove(enderman.getUniqueId());
    }

    /**
     * Notices whoever stares at its face or stands ahead of it, and screams at them.
     *
     * @param enderman The Nightstalker.
     */
    static void tick(Enderman enderman) {
        if (Objects.isNull(enderman.getTarget())) {
            // The game itself only counts a look at the middle of the mob, which the hunched head is ahead of
            for (Player player : enderman.getLocation().getNearbyPlayers(STARE_DISTANCE)) {
                boolean isStaring = isStaring(player, enderman);
                if (!isStaring && !isAhead(enderman, player) || !CustomMobUtils.isValidTarget(enderman, player)) {
                    continue;
                }
                if (goAfter(enderman, player)) {
                    if (isStaring) {
                        enderman.setHasBeenStaredAt(true);
                        callForAid(enderman, player);
                    }
                    break;
                }
            }
        }

        if (!(enderman.getTarget() instanceof Player)) {
            screamed.remove(enderman.getUniqueId());
        } else if (screamed.add(enderman.getUniqueId())
                && (Objects.nonNull(CreatureBodyUtils.getBody(enderman)) || !enderman.hasBeenStaredAt())) {
            // Clients only play this by themselves for a mob that they see as an enderman and that was stared at
            CustomMobUtils.playSound(enderman.getEyeLocation(), Sound.ENTITY_ENDERMAN_STARE, 2.5F, 0.8F);
        }
    }

    /**
     * Sends every Nightstalker nearby after a player who angered an enderman.
     *
     * @param e The event.
     */
    public static void handleTarget(EntityTargetEvent e) {
        // The ones that only came to help, or that only saw somebody, do not call for others in turn
        if (!e.isCancelled() && e.getReason() != EntityTargetEvent.TargetReason.CUSTOM && e.getEntity() instanceof Enderman enderman
                && e.getTarget() instanceof Player player) {
            callForAid(enderman, player);
        }
    }

    private static void callForAid(Enderman enderman, Player player) {
        for (Enderman other : enderman.getLocation().getNearbyEntitiesByType(Enderman.class, AID_DISTANCE)) {
            if (!other.equals(enderman) && isNightstalker(other) && Objects.isNull(other.getTarget())) {
                goAfter(other, player);
            }
        }
    }

    /**
     * Makes it go after a player, unless something hides that player from mobs.
     *
     * @return True if the player is its target now.
     */
    private static boolean goAfter(Enderman enderman, Player player) {
        // The game does not ask anybody when a plugin sets the target
        if (!new EntityTargetLivingEntityEvent(enderman, player, EntityTargetEvent.TargetReason.CUSTOM).callEvent()) {
            return false;
        }
        enderman.setTarget(player);
        return player.equals(enderman.getTarget());
    }

    /**
     * Checks whether a player is close enough and roughly where the Nightstalker looks.
     */
    private static boolean isAhead(Enderman enderman, Player player) {
        Vector way = player.getEyeLocation().toVector().subtract(enderman.getEyeLocation().toVector());
        return way.length() <= SIGHT_DISTANCE && isInView(AranarthBendingUtils.getHorizontalDirection(enderman.getEyeLocation()), way);
    }

    /**
     * Checks whether something is ahead of a look, no matter how high or low it is.
     *
     * @param look The horizontal direction of the look, with a length of 1.
     * @param way The way from the eyes to what they may see.
     * @return True if it is in view.
     */
    static boolean isInView(Vector look, Vector way) {
        Vector flatWay = way.clone().setY(0);
        double distance = flatWay.length();
        return distance > 0 && look.dot(flatWay) / distance >= SIGHT_ANGLE;
    }

    /**
     * Checks whether its target looks it in the eyes.
     *
     * @param mob The Nightstalker.
     * @return True if the target is a player who stares at it.
     */
    public static boolean isStaredAtByTarget(LivingEntity mob) {
        return mob instanceof Mob enderman && enderman.getTarget() instanceof Player player && player.getWorld().equals(mob.getWorld())
                && isStaring(player, mob);
    }

    /**
     * Checks whether a player looks at the face of a Nightstalker, without something like a Carved Pumpkin on their head.
     */
    private static boolean isStaring(Player player, LivingEntity mob) {
        if (Tag.ITEMS_GAZE_DISGUISE_EQUIPMENT.isTagged(player.getInventory().getItem(EquipmentSlot.HEAD).getType())) {
            return false;
        }
        Location eyes = mob.getEyeLocation();
        eyes.setPitch(0);
        Vector way = eyes.add(eyes.getDirection().multiply(FACE_REACH)).toVector().subtract(player.getEyeLocation().toVector());
        return isLookingAlong(player.getEyeLocation().getDirection(), way);
    }

    /**
     * Checks whether a look goes along the way to something, which has to be more exact the further away that is.
     *
     * @param look The direction of the look, with a length of 1.
     * @param way The way from the eyes to what they may look at.
     * @return True if they look at it.
     */
    static boolean isLookingAlong(Vector look, Vector way) {
        double distance = way.length();
        return distance > 0 && look.dot(way) / distance > 1 - STARE_PRECISION / distance;
    }

    /**
     * Opens a rift behind a target, from which it steps out a moment later.
     *
     * @param enderman The Nightstalker.
     * @param target Its target.
     * @return The ticks until its next move, or 0 if it can not get behind the target.
     */
    static int useSpecialMove(Enderman enderman, LivingEntity target) {
        if (openRifts.contains(enderman.getUniqueId()) || enderman.getLocation().distance(target.getLocation()) > MAX_BLINK_DISTANCE) {
            return 0;
        }
        Location behind = target.getLocation();
        behind.setPitch(0);
        Location spot = findSpot(enderman, behind.subtract(behind.getDirection().multiply(BLINK_GAP)));
        if (Objects.isNull(spot)) {
            return 0;
        }

        UUID uuid = enderman.getUniqueId();
        openRifts.add(uuid);
        CustomMobUtils.playSound(spot, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.2F, 0.5F);
        new BukkitRunnable() {
            private int ticks;

            @Override
            public void run() {
                if (!enderman.isValid() || !openRifts.contains(uuid)) {
                    openRifts.remove(uuid);
                    cancel();
                    return;
                }
                if (ticks < RIFT_TICKS) {
                    // These specks fly towards the place where they appear
                    spot.getWorld().spawnParticle(Particle.PORTAL, spot.clone().add(0, 1.2, 0), 25, 0.25, 0.9, 0.25, 0.9);
                    ticks += RIFT_PERIOD;
                    return;
                }
                cancel();
                openRifts.remove(uuid);
                stepOut(enderman, target, spot);
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0L, RIFT_PERIOD);
        return BLINK_COOLDOWN;
    }

    /**
     * Steps out of its rift and darkens the sight of its target, unless either of them is no longer there.
     */
    private static void stepOut(Enderman enderman, LivingEntity target, Location spot) {
        boolean isStillThere = target.equals(enderman.getTarget()) && target.isValid() && target.getWorld().equals(spot.getWorld())
                && target.getLocation().distance(spot) <= MAX_BLINK_DISTANCE;
        if (isStillThere && canStand(enderman, spot) && jump(enderman, target, spot)) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, DARKNESS_DURATION, 0));
        }
    }

    /**
     * Swings the claw of a Nightstalker that hits somebody, and lets it vanish right after.
     *
     * @param e The event.
     */
    public static void handleHit(EntityDamageByEntityEvent e) {
        if (e.isCancelled() || !isNightstalker(e.getDamager())) {
            return;
        }
        Enderman enderman = (Enderman) e.getDamager();
        CustomMobUtils.playSound(enderman.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1F, 0.6F);
        if (CreatureBodyUtils.getBody(enderman) instanceof NightstalkerBody body) {
            body.claw();
        }

        int now = Bukkit.getCurrentTick();
        if (e.getFinalDamage() <= 0 || !(e.getEntity() instanceof LivingEntity victim)
                || now < nextVanishTicks.getOrDefault(enderman.getUniqueId(), 0)) {
            return;
        }
        nextVanishTicks.put(enderman.getUniqueId(), now + VANISH_COOLDOWN);
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> vanish(enderman, victim), VANISH_DELAY);
    }

    /**
     * Vanishes and shows up again a few blocks away on another side of its target, from where it creeps back.
     */
    private static void vanish(Enderman enderman, LivingEntity target) {
        if (!enderman.isValid() || !target.isValid() || !target.equals(enderman.getTarget()) || openRifts.contains(enderman.getUniqueId())
                || !target.getWorld().equals(enderman.getWorld())) {
            return;
        }

        Vector away = CustomMobUtils.getFlatDirection(enderman.getLocation(), target.getLocation());
        for (int i = 0; i < VANISH_TRIES; i++) {
            // Anywhere in the half circle on the other side of the target
            double angle = ThreadLocalRandom.current().nextDouble(-Math.PI / 2, Math.PI / 2);
            Location spot = findSpot(enderman, target.getLocation().add(away.clone().rotateAroundY(angle).multiply(VANISH_DISTANCE)));
            if (Objects.nonNull(spot) && canSee(enderman, spot, target) && jump(enderman, target, spot)) {
                creep(enderman);
                return;
            }
        }
    }

    /**
     * Slows it down for a moment, so that whoever it hit can catch their breath.
     */
    private static void creep(Enderman enderman) {
        AttributeInstance speed = enderman.getAttribute(Attribute.MOVEMENT_SPEED);
        if (Objects.isNull(speed)) {
            return;
        }
        speed.removeModifier(STALK_KEY);
        speed.addTransientModifier(new AttributeModifier(STALK_KEY, STALK_SLOWNESS, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> speed.removeModifier(STALK_KEY), STALK_TICKS);
    }

    /**
     * Teleports it to a place and turns it towards its target.
     *
     * @return True if nothing stopped it.
     */
    private static boolean jump(Enderman enderman, LivingEntity target, Location spot) {
        Location origin = enderman.getLocation();
        Location destination = spot.clone().setDirection(CustomMobUtils.getFlatDirection(spot, target.getLocation()));
        if (!enderman.teleport(destination)) {
            return false;
        }
        CustomMobUtils.playSound(origin, Sound.ENTITY_ENDERMAN_TELEPORT, 1F, 0.7F);
        CustomMobUtils.playSound(destination, Sound.ENTITY_ENDERMAN_TELEPORT, 1F, 0.7F);
        for (Location place : new Location[]{origin, destination}) {
            place.getWorld().spawnParticle(Particle.REVERSE_PORTAL, place.clone().add(0, 1.8, 0), 40, 0.4, 0.9, 0.4, 0.05);
        }
        return true;
    }

    /**
     * Keeps a Nightstalker out of places where it could not have spawned, and lets its body jump along whenever it
     * teleports.
     *
     * @param e The event.
     */
    public static void handleTeleport(EntityTeleportEvent e) {
        if (!isNightstalker(e.getEntity()) || Objects.isNull(e.getTo()) || !e.getFrom().getWorld().equals(e.getTo().getWorld())) {
            return;
        }
        if (!isAllowedAt(e.getTo()) && isAllowedAt(e.getFrom())) {
            e.setCancelled(true);
            return;
        }
        CreatureBodyUtils.handleJump((Enderman) e.getEntity());
    }

    /**
     * Checks whether monsters belong at a place, which they do not at spawn and in Dominions without mob spawning.
     */
    private static boolean isAllowedAt(Location location) {
        return !AranarthUtils.isProtectedSpawnLocation(location) && DominionUtils.isMobSpawningAllowed(location.getChunk());
    }

    /**
     * Finds the ground at a place where it can step out.
     *
     * @return The place on the ground, or null if it does not fit or belong there.
     */
    private static Location findSpot(Enderman enderman, Location location) {
        World world = location.getWorld();
        if (!world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return null;
        }
        Double ground = AranarthBendingUtils.findGroundSurface(world, location.getX(), location.getZ(), location.getY() + MAX_CLIMB, MAX_CLIMB + MAX_DROP);
        if (Objects.isNull(ground)) {
            return null;
        }
        Location spot = location.clone();
        spot.setY(ground);
        return canStand(enderman, spot) && isAllowedAt(spot) ? spot : null;
    }

    private static boolean canStand(Enderman enderman, Location spot) {
        double halfWidth = enderman.getWidth() / 2;
        BoundingBox box = new BoundingBox(spot.getX() - halfWidth, spot.getY() + GROUND_GAP, spot.getZ() - halfWidth,
                spot.getX() + halfWidth, spot.getY() + enderman.getHeight(), spot.getZ() + halfWidth);
        boolean hasGround = !spot.clone().subtract(0, GROUND_GAP, 0).getBlock().isPassable();
        return hasGround && !spot.getBlock().isLiquid() && !spot.getWorld().hasCollisionsIn(box);
    }

    /**
     * Checks whether nothing would be between it and its target at a place, so that it never ends up behind a wall.
     */
    private static boolean canSee(Enderman enderman, Location spot, LivingEntity target) {
        Location eyes = spot.clone().add(0, enderman.getEyeHeight(), 0);
        Vector way = target.getEyeLocation().toVector().subtract(eyes.toVector());
        return Objects.isNull(spot.getWorld().rayTraceBlocks(eyes, way, way.length(), FluidCollisionMode.NEVER, true));
    }
}
