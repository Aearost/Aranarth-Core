package com.aearost.aranarthcore.abilities;

import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.command.Commands;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Handles the ring shared by SandRing and WaterRing: the element is pulled from its source into a tilted ring that
 * spins around the bender, and each shot fired out of it thins the ring until it is spent.
 */
public class BendingRing {

    /** How far the ring tilts from flat, raised behind the bender and lowered in front of them. */
    private static final double TILT = Math.toRadians(45);
    private static final double CENTER_HEIGHT = 1.2; // blocks above the feet
    /** How many points along the ring are drawn each tick at full density. */
    private static final int RING_POINTS = 40;
    /** How many dense bands chase each other around the ring, so the spin is easy to follow. */
    private static final int BANDS = 3;
    /** How long each flowing particle travels along the ring before fading, in ticks. */
    private static final int FLOW_TICKS = 3;
    /** Furthest angle in radians a flowing particle travels, as it moves in a straight line and would cut inside the ring. */
    private static final double MAX_FLOW_ANGLE = 0.6;
    /** Density the ring is drawn at with one shot left, so a nearly spent ring stays visible. */
    private static final double MIN_DENSITY = 0.25;
    /** Density the ring starts forming at before it fills up. */
    private static final double FORMING_DENSITY = 0.4;
    private static final double STEP = 0.3; // blocks between each collision check of a shot
    private static final long FORM_SOUND_INTERVAL = 200; // milliseconds
    /** How far from the bender's line of sight an entity can be and still be aimed at, in blocks. */
    private static final double AIM_RAY_SIZE = 0.3;

    private final Random random = new Random();
    private final List<Shot> shots = new ArrayList<>();
    private final CoreAbility ability;
    private final Player player;
    private final BendingPlayer bendingPlayer;
    private final Visuals visuals;
    private final Settings settings;
    private final Location sourceLocation;
    private final String formAbilityName;
    private final String fireAbilityName;
    private final long startTime;
    /** Angle in radians the ring spins per millisecond, completing a rotation every half of the forming time. */
    private final double angularSpeed;
    /** The ring angle closest to the source, where the element first joins the ring. */
    private final double entryAngle;
    private Phase phase;
    private long readyTime;
    private long lastShotTime;
    private long lastSoundTime;
    private int shotsFired;
    /** True once the bender switched to the slot bound to the firing ability, after which any switch ends the ring. */
    private boolean isOnFireSlot;
    /** True once the bender let go of sneak after the ring formed, after which it fires no more shots. */
    private boolean isReleased;
    private boolean isEnded;

    /**
     * Creates the ring and starts pulling the element out of the source.
     *
     * @param ability The ability that owns the ring.
     * @param source The block the element is pulled from.
     * @param formAbilityName The ability held while the ring forms, which cannot start while the ring is out.
     * @param fireAbilityName The ability whose left-click fires the shots, which cannot start while the ring is out.
     * @param settings The ring's tunable values, read after the ability started so world overrides apply.
     * @param visuals The particles and sounds of the element.
     */
    public BendingRing(CoreAbility ability, Block source, String formAbilityName, String fireAbilityName, Settings settings, Visuals visuals) {
        this.ability = ability;
        this.player = ability.getPlayer();
        this.bendingPlayer = BendingPlayer.getBendingPlayer(player);
        this.visuals = visuals;
        this.settings = settings;
        this.sourceLocation = source.getLocation().add(0.5, 0.5, 0.5);
        this.formAbilityName = formAbilityName;
        this.fireAbilityName = fireAbilityName;
        this.startTime = System.currentTimeMillis();
        this.angularSpeed = (2 * Math.PI) / Math.max(1, settings.formDuration() / 2.0);
        this.phase = Phase.FORMING;

        Vector toSource = sourceLocation.toVector().subtract(getCenter().toVector());
        this.entryAngle = Math.atan2(toSource.dot(getTiltedForward()), toSource.dot(getRight()));
    }

    /**
     * Advances the ring by one tick: forming it, spinning it and moving its shots.
     *
     * @return True if the ring is still active, false once it has ended and the cooldown should start.
     */
    public boolean progress() {
        if (isEnded || player.isDead() || !player.isOnline()) {
            return false;
        }
        if (!player.getWorld().equals(sourceLocation.getWorld())) {
            return false;
        }

        long now = System.currentTimeMillis();
        long elapsed = now - startTime;
        double rotation = angularSpeed * elapsed;

        // The ring is only held together while sneaking, but shots already fired still finish their flight
        if (!player.isSneaking()) {
            if (phase == Phase.FORMING) {
                return false;
            }
            isReleased = true;
        }

        if (phase == Phase.FORMING) {
            if (elapsed >= settings.formDuration()) {
                phase = Phase.READY;
                readyTime = now;
                visuals.playReadySound(player.getLocation());
            } else {
                progressForming(elapsed, rotation, now);
                return true;
            }
        }

        if (now - readyTime >= settings.duration() && shotsFired < settings.maxShots()) {
            return false;
        }

        progressShots();
        if (isReleased || shotsFired >= settings.maxShots()) {
            return !shots.isEmpty();
        }

        drawRing(rotation, getDensity(), 1.0);
        if (now - lastSoundTime >= visuals.getLoopSoundInterval()) {
            lastSoundTime = now;
            visuals.playLoopSound(getCenter());
        }
        return true;
    }

    /**
     * Draws the ring growing out of the source over its first rotation, then filling up over the second.
     */
    private void progressForming(long elapsed, double rotation, long now) {
        double halfDuration = settings.formDuration() / 2.0;
        double arcFraction = Math.min(1.0, elapsed / halfDuration);
        double density = FORMING_DENSITY + (1.0 - FORMING_DENSITY) * (elapsed / (double) settings.formDuration());

        drawRing(rotation, density, arcFraction);
        drawStream(arcFraction < 1.0 ? 4 : 2);

        if (now - lastSoundTime >= FORM_SOUND_INTERVAL) {
            lastSoundTime = now;
            visuals.playFormSound(sourceLocation, (float) (0.8 + 0.6 * (elapsed / (double) settings.formDuration())));
        }
    }

    /**
     * Fires a shot out of the ring towards where the bender is looking, thinning the ring.
     *
     * @return True if a shot was fired.
     */
    public boolean fire() {
        if (phase != Phase.READY || isReleased || shotsFired >= settings.maxShots()) {
            return false;
        }
        if (!bendingPlayer.getBoundAbilityName().equalsIgnoreCase(fireAbilityName)) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - lastShotTime < settings.shotInterval()) {
            return false;
        }

        lastShotTime = now;
        shotsFired++;

        // Shots alternate between the bender's right and left side of the ring
        double angle = shotsFired % 2 == 1 ? 0 : Math.PI;
        Location origin = getRingPoint(angle);
        Vector direction = getTarget().subtract(origin.toVector());
        if (direction.lengthSquared() < 0.01) {
            direction = player.getEyeLocation().getDirection();
        }

        direction.normalize();
        shots.add(new Shot(origin, direction.clone().multiply(settings.speed()), visuals.spawnShotEntity(origin, direction)));
        visuals.spawnShotBurst(origin);
        visuals.playShotSound(origin);
        BendingMotionUtils.play(ability);
        return true;
    }

    /**
     * Provides the point the shots aim at: the centre of the entity the bender is looking at, or else the block they are
     * looking at. The shots leave from the side of the ring rather than from the bender's eyes, so aiming past a close
     * entity at whatever is behind it would make them fly by on either side of it.
     *
     * @return The point to aim at.
     */
    private Vector getTarget() {
        Location eye = player.getEyeLocation();
        Vector look = eye.getDirection().normalize();
        RayTraceResult result = player.getWorld().rayTrace(eye, look, settings.range(), FluidCollisionMode.NEVER, true, AIM_RAY_SIZE,
                entity -> entity instanceof LivingEntity && !(entity instanceof ArmorStand) && !entity.equals(player));
        if (Objects.isNull(result)) {
            return eye.toVector().add(look.multiply(settings.range()));
        }
        if (Objects.nonNull(result.getHitEntity())) {
            return result.getHitEntity().getBoundingBox().getCenter();
        }
        return result.getHitPosition();
    }

    /**
     * Handles the bender switching hotbar slots. Moving onto the slot bound to the firing ability is allowed once,
     * since the combo ends on another slot; any other switch ends the ring.
     *
     * @param newSlot The hotbar slot being switched to, starting at 0.
     */
    public void onSlotChange(int newSlot) {
        String boundAbility = bendingPlayer.getAbilities().get(newSlot + 1);
        if (!isOnFireSlot && Objects.nonNull(boundAbility) && boundAbility.equalsIgnoreCase(fireAbilityName)) {
            isOnFireSlot = true;
            return;
        }
        end();
    }

    /**
     * Ends the ring, so the owning ability is removed and goes on cooldown on its next tick.
     */
    public void end() {
        isEnded = true;
    }

    /**
     * Checks whether the ability with the given name is one the ring's own inputs would otherwise start.
     *
     * @param abilityName The name of the ability that is starting.
     * @return True if the ability should be blocked while the ring is out.
     */
    public boolean isBlockedAbility(String abilityName) {
        return abilityName.equalsIgnoreCase(fireAbilityName) || abilityName.equalsIgnoreCase(formAbilityName);
    }

    /**
     * Spawns a block stretched into a projectile pointing along its direction, centred on the origin. It is never saved
     * with the world, so it cannot be left behind by a restart.
     *
     * @param origin Where the projectile starts.
     * @param direction The normalized direction the projectile travels in.
     * @param blockData The block the projectile is made of.
     * @param radius The projectile's width and height in blocks.
     * @param length The projectile's length in blocks.
     * @return The block display.
     */
    public static BlockDisplay spawnBlockProjectile(Location origin, Vector direction, BlockData blockData, float radius, float length) {
        Location spawnLocation = origin.clone();
        spawnLocation.setYaw(0);
        spawnLocation.setPitch(0);

        Quaternionf rotation = new Quaternionf().rotationTo(new Vector3f(0, 0, 1),
                new Vector3f((float) direction.getX(), (float) direction.getY(), (float) direction.getZ()));
        // The block is square across its width and height, and stretched along its length
        Vector3f size = new Vector3f(radius, radius, length);
        Matrix4f transformation = new Matrix4f()
                .rotate(rotation)
                .translate(new Vector3f(size).mul(-0.5f))
                .scale(size);

        return origin.getWorld().spawn(spawnLocation, BlockDisplay.class, display -> {
            display.setBlock(blockData);
            display.setTransformationMatrix(transformation);
            display.setTeleportDuration(1);
            display.setPersistent(false);
        });
    }

    /**
     * Removes the instances started by the combo's own inputs, such as the source selected by its first step. Their
     * cooldowns are left alone, as none of them adds one before it is fired.
     *
     * @param player The bender.
     * @param abilityNames The names of the abilities used in the combo.
     */
    public static void removeComboInputs(Player player, String... abilityNames) {
        for (CoreAbility instance : new ArrayList<>(CoreAbility.getAbilitiesByInstances())) {
            if (!player.equals(instance.getPlayer())) {
                continue;
            }
            for (String abilityName : abilityNames) {
                if (instance.getName().equalsIgnoreCase(abilityName)) {
                    instance.remove();
                    break;
                }
            }
        }
    }

    /**
     * Draws the ring as a stream of the element flowing around it, denser in a few bands that chase each other.
     *
     * @param rotation The ring's current spin in radians.
     * @param density How full the ring is, from 0 to 1.
     * @param arcFraction How much of the ring has formed so far, from 0 to 1.
     */
    private void drawRing(double rotation, double density, double arcFraction) {
        World world = player.getWorld();
        double head = entryAngle + rotation;
        double arcLength = 2 * Math.PI * arcFraction;
        int points = Math.max(4, (int) Math.round(RING_POINTS * arcFraction));
        double flowAngle = Math.min(MAX_FLOW_ANGLE, angularSpeed * 50 * FLOW_TICKS);

        for (int i = 0; i < points; i++) {
            double angle = head - arcLength * i / points;
            // 1 at the head of each band, falling off towards the gaps between them
            double band = Math.pow((1 + Math.cos(BANDS * (angle - head))) / 2, 2);
            double weight = (0.3 + 0.7 * band) * density;
            if (random.nextDouble() > weight) {
                continue;
            }

            Location point = getRingPoint(angle);
            Location flowTarget = getRingPoint(angle + flowAngle);
            visuals.spawnRingFlow(world, point, flowTarget, FLOW_TICKS);
            if (band > 0.85 && random.nextDouble() < density) {
                visuals.spawnRingAccent(world, point);
            }
        }

        // The leading edge of the ring while it forms
        if (arcFraction < 1.0) {
            visuals.spawnRingAccent(world, getRingPoint(head));
        }
    }

    /**
     * Draws the element being pulled from the source towards the point where it joins the ring.
     *
     * @param count How many particles leave the source this tick.
     */
    private void drawStream(int count) {
        World world = player.getWorld();
        Location entry = getRingPoint(entryAngle);
        double distance = entry.distance(sourceLocation);
        int travelTicks = (int) Math.max(2, Math.min(12, distance / 0.8));

        for (int i = 0; i < count; i++) {
            Location start = sourceLocation.clone().add(random.nextDouble() - 0.5, 0.5, random.nextDouble() - 0.5);
            visuals.spawnRingFlow(world, start, entry, travelTicks);
        }
        visuals.spawnSourceAccent(world, sourceLocation.clone().add(0, 0.55, 0));
    }

    /**
     * Moves every shot forward, checking each step along its path so fast shots never skip over a target.
     */
    private void progressShots() {
        Iterator<Shot> iterator = shots.iterator();
        while (iterator.hasNext()) {
            Shot shot = iterator.next();
            if (moveShot(shot)) {
                shot.removeEntity();
                iterator.remove();
            } else if (Objects.nonNull(shot.entity)) {
                shot.entity.teleport(shot.location);
            }
        }
    }

    /**
     * Removes the entities of every shot still in flight, called when the owning ability is removed.
     */
    public void cleanup() {
        for (Shot shot : shots) {
            shot.removeEntity();
        }
        shots.clear();
    }

    /**
     * Moves the shot forward by one tick.
     *
     * @return True if the shot hit something or ran out of range.
     */
    private boolean moveShot(Shot shot) {
        Vector direction = shot.velocity.clone().normalize();
        double remaining = shot.velocity.length();

        while (remaining > 0) {
            double step = Math.min(STEP, remaining);
            remaining -= step;
            shot.location.add(direction.clone().multiply(step));

            if (shot.location.distanceSquared(shot.origin) >= settings.range() * settings.range()) {
                return true;
            }
            Block block = shot.location.getBlock();
            if (GeneralMethods.isRegionProtectedFromBuild(ability, shot.location) || (block.getType().isSolid() && !block.isPassable())) {
                visuals.spawnImpact(shot.location);
                visuals.playImpactSound(shot.location);
                return true;
            }

            for (Entity entity : GeneralMethods.getEntitiesAroundPoint(shot.location, settings.hitRadius())) {
                if (!(entity instanceof LivingEntity target) || entity instanceof ArmorStand || entity.equals(player) || target.isDead()) {
                    continue;
                }
                if (target instanceof Player targetPlayer && Commands.invincible.contains(targetPlayer.getName())) {
                    continue;
                }

                DamageHandler.damageEntity(target, settings.damage(), ability);
                visuals.spawnImpact(shot.location);
                visuals.playImpactSound(shot.location);
                return true;
            }
        }

        visuals.spawnShotTrail(shot.location);
        return false;
    }

    /**
     * Provides how full the ring is, which drops with every shot fired.
     *
     * @return The density from MIN_DENSITY with one shot left, up to 1 with every shot left.
     */
    private double getDensity() {
        int remaining = settings.maxShots() - shotsFired;
        if (settings.maxShots() <= 1) {
            return 1.0;
        }
        return MIN_DENSITY + (1.0 - MIN_DENSITY) * (remaining - 1) / (double) (settings.maxShots() - 1);
    }

    /**
     * Provides the point of the ring at the given angle. Angle 0 is on the bender's right, a quarter turn is in front of
     * and below them, and three quarters is behind and above them.
     */
    private Location getRingPoint(double angle) {
        Vector offset = getRight().multiply(Math.cos(angle) * settings.radius())
                .add(getTiltedForward().multiply(Math.sin(angle) * settings.radius()));
        return getCenter().add(offset);
    }

    private Location getCenter() {
        return player.getLocation().add(0, CENTER_HEIGHT, 0);
    }

    private Vector getRight() {
        double yaw = Math.toRadians(player.getLocation().getYaw());
        return new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));
    }

    /**
     * Provides the direction the bender faces, tilted downwards so the front of the ring sits low and the back high.
     */
    private Vector getTiltedForward() {
        double yaw = Math.toRadians(player.getLocation().getYaw());
        Vector forward = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        return forward.multiply(Math.cos(TILT)).add(new Vector(0, -Math.sin(TILT), 0));
    }

    /**
     * Represents the stage of the ring.
     */
    private enum Phase {
        FORMING, READY
    }

    /**
     * Stores the ring's tunable values from abilities.yml.
     *
     * @param radius The ring's radius in blocks.
     * @param damage The damage of each shot.
     * @param range How far each shot travels in blocks.
     * @param speed How far each shot travels per tick in blocks.
     * @param hitRadius How close a shot must pass to an entity to hit it.
     * @param formDuration How long the ring takes to form, in milliseconds.
     * @param shotInterval The least time between two shots, in milliseconds.
     * @param duration How long the formed ring lasts before it falls apart, in milliseconds.
     * @param maxShots How many shots the ring holds.
     */
    public record Settings(double radius, double damage, double range, double speed, double hitRadius, long formDuration,
            long shotInterval, long duration, int maxShots) {
    }

    /**
     * Provides the particles and sounds of the element a ring is made of.
     */
    public interface Visuals {

        /**
         * Spawns a particle that flows from one point of the ring towards the next.
         *
         * @param world The world.
         * @param from Where the particle starts.
         * @param to Where the particle flows to.
         * @param ticks How long the particle takes to get there.
         */
        void spawnRingFlow(World world, Location from, Location to, int ticks);

        /**
         * Spawns the heavier particles at the head of each band of the ring.
         *
         * @param world The world.
         * @param location The location.
         */
        void spawnRingAccent(World world, Location location);

        /**
         * Spawns the particles of the element leaving its source.
         *
         * @param world The world.
         * @param location The top of the source block.
         */
        void spawnSourceAccent(World world, Location location);

        /**
         * Spawns the burst of a shot leaving the ring.
         *
         * @param location The location.
         */
        void spawnShotBurst(Location location);

        /**
         * Spawns the entity that is carried along with a shot, such as a block display.
         *
         * @param origin Where the shot starts.
         * @param direction The normalized direction the shot travels in.
         * @return The entity, or null if the shot is made of particles only.
         */
        Entity spawnShotEntity(Location origin, Vector direction);

        /**
         * Spawns the trail of a shot in flight.
         *
         * @param location The location.
         */
        void spawnShotTrail(Location location);

        /**
         * Spawns the particles of a shot hitting something.
         *
         * @param location The location.
         */
        void spawnImpact(Location location);

        /**
         * Plays the sound of the element being pulled into the ring.
         *
         * @param location The location.
         * @param pitch The pitch, which rises as the ring fills up.
         */
        void playFormSound(Location location, float pitch);

        /**
         * Plays the sound of the ring finishing its forming.
         *
         * @param location The location.
         */
        void playReadySound(Location location);

        /**
         * Plays the sound of the formed ring spinning.
         *
         * @param location The location.
         */
        void playLoopSound(Location location);

        /**
         * Provides how often the formed ring's spinning sound plays.
         *
         * @return The interval in milliseconds.
         */
        long getLoopSoundInterval();

        /**
         * Plays the sound of a shot leaving the ring.
         *
         * @param location The location.
         */
        void playShotSound(Location location);

        /**
         * Plays the sound of a shot hitting something.
         *
         * @param location The location.
         */
        void playImpactSound(Location location);
    }

    /**
     * Stores a shot fired out of the ring.
     */
    private static final class Shot {

        private final Location origin;
        private final Location location;
        private final Vector velocity;
        private final Entity entity;

        private Shot(Location origin, Vector velocity, Entity entity) {
            this.origin = origin.clone();
            this.location = origin.clone();
            // A shot entity carries its own rotation, so the bender's facing must not be added on top of it
            this.location.setYaw(0);
            this.location.setPitch(0);
            this.velocity = velocity;
            this.entity = entity;
        }

        private void removeEntity() {
            if (Objects.nonNull(entity) && entity.isValid()) {
                entity.remove();
            }
        }
    }
}
