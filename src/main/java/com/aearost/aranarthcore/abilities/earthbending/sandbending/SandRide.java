package com.aearost.aranarthcore.abilities.earthbending.sandbending;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.EarthAbility;
import com.projectkorra.projectkorra.ability.SandAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/**
 * Represents SandRide, which lets a sandbender ride a wave of sand in the direction they face, rising up to a few
 * blocks above the ground as long as they travel far enough to build the wave up.
 */
public class SandRide extends SandAbility implements AddonAbility {

    /** Pitch in degrees within which the rider holds their current height. */
    private static final double LEVEL_PITCH = 8.0;
    /** Pitch in degrees at which looking up or down reaches the full climb or descent rate. */
    private static final double FULL_PITCH = 35.0;
    /** Lowest the rider's feet may sit above the ground before the wave counts as having hit it. */
    private static final double MIN_CLEARANCE = 0.4;
    private static final double MAX_VERTICAL_SPEED = 0.8; // blocks per tick
    /**
     * How far the rider may drift from the wave's height before being nudged back. The server sees the player's
     * position a ping behind the client, so correcting every small difference makes the ride bob.
     */
    private static final double DRIFT_TOLERANCE = 0.35;
    /** Share of the drift corrected each tick once past the tolerance. */
    private static final double DRIFT_CORRECTION = 0.15;
    private static final double MAX_DRIFT_CORRECTION = 0.2; // blocks per tick
    /** How far past the next step the collision check reaches, so walls are caught before the rider is inside them. */
    private static final double COLLISION_MARGIN = 0.4;
    private static final double[] COLLISION_HEIGHTS = {0.1, 1.0, 1.7};
    private static final double WAVE_BACK_LENGTH = 6.0;
    private static final double WAVE_FRONT_LENGTH = 1.5;
    private static final double WAVE_HALF_WIDTH = 1.6;
    private static final double WAVE_SAMPLE_STEP = 0.45;
    /** How far below the wave the rider may fall behind before the ride ends. */
    private static final double MAX_LAG = 3.0;
    private static final long LANDING_GRACE = 3000; // milliseconds

    private static final Map<UUID, SandRide> activeInstances = new HashMap<>();
    private static final Map<UUID, Block> pendingSources = new HashMap<>();
    private static final Map<UUID, BukkitTask> indicatorTasks = new HashMap<>();
    /** Players who just came off a ride, mapped to when their softened landing expires. */
    private static final Map<UUID, Long> landingGraces = new HashMap<>();

    private final Random random = new Random();
    /** Recent wave crest points, newest first, that the trailing part of the wave is drawn along. */
    private final Deque<TrailPoint> trail = new ArrayDeque<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.SPEED)
    private double speed;
    @Attribute(Attribute.HEIGHT)
    private double maxRise;
    private double rideHeight;
    private double blocksPerRise;
    private double descentRate;
    private double maxDrop;
    private Particle.DustOptions[] dustPalette;
    private BlockData sandData;
    private Vector direction;
    /** The Y the rider's feet are being carried towards. */
    private double rideY;
    private Location location;

    /**
     * Raises a wave of sand from the source and starts carrying the player on it.
     *
     * @param player The player riding the wave.
     * @param source The sand block that was sourced.
     */
    public SandRide(Player player, Block source) {
        super(player);
        if (!bPlayer.canBend(this)) {
            return;
        }
        if (player.isInsideVehicle() || player.isGliding()) {
            return;
        }
        if (!EarthAbility.isSandbendable(player, source.getType()) || !isNearSource(player, source)) {
            return;
        }

        cooldown = AbilityConfig.getLong("SandRide.Cooldown");
        speed = AbilityConfig.getDouble("SandRide.Speed");
        maxRise = AbilityConfig.getDouble("SandRide.MaxRise");
        rideHeight = AbilityConfig.getDouble("SandRide.RideHeight");
        blocksPerRise = AbilityConfig.getDouble("SandRide.BlocksPerRise");
        descentRate = AbilityConfig.getDouble("SandRide.DescentRate");
        maxDrop = AbilityConfig.getDouble("SandRide.MaxDrop");

        location = player.getLocation();
        Double surface = findSurface(location.getWorld(), location.getX(), location.getZ(), location.getY() + 0.5,
                rideHeight + maxRise + 1);
        if (Objects.isNull(surface)) {
            return;
        }

        direction = getHorizontalDirection(location);
        // Starts at the rider's feet so the wave lifts them smoothly up to the ride height over the first few ticks
        rideY = Math.max(location.getY(), surface + MIN_CLEARANCE);
        dustPalette = AranarthBendingUtils.pickSandDustPalette(source.getType());
        sandData = source.getBlockData();

        start();
        if (!isStarted()) {
            return;
        }

        activeInstances.put(player.getUniqueId(), this);
        flightHandler.createInstance(player, getName());
        player.setAllowFlight(true);
        player.setFlying(false);

        World world = location.getWorld();
        world.playSound(location, Sound.BLOCK_SAND_BREAK, 1.2F, 0.6F);
        world.playSound(location, Sound.ENTITY_BREEZE_WIND_BURST, 0.6F, 0.7F);
        AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, source.getLocation().add(0.5, 1.0, 0.5), 30,
                0.5, 0.4, 0.5, 0.1, sandData);
    }

    /**
     * Carries the rider forward each tick, raising or lowering the wave from their pitch and the terrain ahead, and
     * ends the ride when it hits a wall, an incline too steep to climb, the ground or a drop too far below.
     */
    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead() || !bPlayer.canBendIgnoreCooldowns(this)
                || player.isInsideVehicle() || player.isGliding()) {
            remove();
            return;
        }

        player.setFlying(false);
        location = player.getLocation();
        direction = getHorizontalDirection(location);
        World world = location.getWorld();

        double maxHeight = rideHeight + maxRise + maxDrop;
        Double surfaceBelow = findSurface(world, location.getX(), location.getZ(), location.getY() + 0.5, maxHeight + 1);
        if (Objects.isNull(surfaceBelow) || location.getY() - surfaceBelow > maxHeight) {
            remove();
            return;
        }

        double climbRate = 1.0 / blocksPerRise;
        double terrainSlope = getTerrainSlope(world, climbRate);
        if (terrainSlope == Double.POSITIVE_INFINITY) {
            remove();
            return;
        }

        double slope = Math.max(getPitchSlope(location.getPitch(), climbRate), Math.min(terrainSlope, climbRate));
        double nextY = rideY + slope * speed;

        // The wave holds at most MaxRise above the ground, so when the ground falls away the rider glides down to it
        double ceiling = surfaceBelow + rideHeight + maxRise;
        if (nextY > ceiling) {
            nextY = Math.max(ceiling, rideY - descentRate * speed);
        }

        // Ground rising underneath lifts the rider back to the ride height, but only as fast as the wave can climb
        nextY = Math.max(nextY, Math.min(surfaceBelow + rideHeight, rideY + climbRate * speed));
        if (nextY < surfaceBelow + MIN_CLEARANCE || isColliding(world, nextY)) {
            remove();
            return;
        }

        // The rider fell well behind the wave, so something is holding them down
        if (nextY - location.getY() > MAX_LAG) {
            remove();
            return;
        }

        // Moves along the planned climb or descent like a jet, and only nudges the rider when they drift off the wave
        double verticalSpeed = nextY - rideY;
        double drift = nextY - location.getY();
        if (Math.abs(drift) > DRIFT_TOLERANCE) {
            double correction = (Math.abs(drift) - DRIFT_TOLERANCE) * DRIFT_CORRECTION;
            verticalSpeed += Math.copySign(Math.min(MAX_DRIFT_CORRECTION, correction), drift);
        }

        rideY = nextY;
        Vector velocity = direction.clone().multiply(speed);
        velocity.setY(Math.max(-MAX_VERTICAL_SPEED, Math.min(MAX_VERTICAL_SPEED, verticalSpeed)));
        player.setVelocity(velocity);
        player.setFallDistance(0);

        recordTrail(surfaceBelow);
        renderWave(world, surfaceBelow);
        playRideSound();
    }

    /**
     * Returns the vertical change per block travelled that the player's pitch asks for: rising while looking up,
     * sinking while looking down and holding steady while looking roughly level.
     */
    private double getPitchSlope(float pitch, double climbRate) {
        if (Math.abs(pitch) < LEVEL_PITCH) {
            return 0;
        }

        // Minecraft pitch is negative while looking up
        double strength = Math.min(1.0, (Math.abs(pitch) - LEVEL_PITCH) / (FULL_PITCH - LEVEL_PITCH));
        if (pitch < 0) {
            return climbRate * strength;
        }
        return -descentRate * strength;
    }

    /**
     * Reads the ground ahead and returns the vertical change per block the wave needs to clear it, so climbs start
     * early enough to meet a slope. Returns positive infinity when the next block is too high to rise over in time.
     */
    private double getTerrainSlope(World world, double climbRate) {
        double required = Double.NEGATIVE_INFINITY;
        int lookahead = (int) Math.ceil(maxRise * blocksPerRise);
        for (int distance = 1; distance <= lookahead; distance++) {
            double x = location.getX() + direction.getX() * distance;
            double z = location.getZ() + direction.getZ() * distance;
            double reachable = rideY + climbRate * distance;
            // Capped a block above the rider so tree canopies ahead are not mistaken for ground
            Double surface = findSurface(world, x, z, Math.min(reachable, rideY + 1), rideHeight + maxRise + 1);
            if (Objects.isNull(surface)) {
                continue;
            }
            if (distance == 1 && surface + MIN_CLEARANCE > reachable) {
                return Double.POSITIVE_INFINITY;
            }

            required = Math.max(required, (surface + rideHeight - rideY) / distance);
        }
        return required;
    }

    /**
     * Checks for a block or liquid in the rider's path just past where they move next.
     */
    private boolean isColliding(World world, double nextY) {
        double reach = speed + COLLISION_MARGIN;
        double x = location.getX() + direction.getX() * reach;
        double z = location.getZ() + direction.getZ() * reach;
        for (double offset : COLLISION_HEIGHTS) {
            double y = nextY + offset;
            Block block = world.getBlockAt((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
            if (block.isLiquid()) {
                return true;
            }
            if (!block.isPassable() && block.getBoundingBox().contains(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Adds the current crest under the rider to the trail and drops points that have fallen behind the wave.
     */
    private void recordTrail(double surfaceBelow) {
        trail.addFirst(new TrailPoint(location.getX(), location.getZ(), rideY - 0.1, surfaceBelow));
        int maxPoints = (int) Math.ceil(WAVE_BACK_LENGTH / Math.max(speed, 0.1)) + 1;
        while (trail.size() > maxPoints) {
            trail.removeLast();
        }
    }

    /**
     * Draws the wave as columns of sand dust from the ground up to a crest that peaks under the rider, curls a little
     * ahead of them and trails off behind along the path they took.
     */
    private void renderWave(World world, double surfaceBelow) {
        Vector side = new Vector(-direction.getZ(), 0, direction.getX());

        // Front lip, dipping towards the ground ahead of the rider
        for (double ahead = WAVE_SAMPLE_STEP; ahead <= WAVE_FRONT_LENGTH; ahead += WAVE_SAMPLE_STEP) {
            double progress = ahead / WAVE_FRONT_LENGTH;
            double crest = rideY - 0.1 - (rideY - 0.1 - surfaceBelow) * progress * 0.6;
            double x = location.getX() + direction.getX() * ahead;
            double z = location.getZ() + direction.getZ() * ahead;
            renderSlice(world, x, z, side, crest, surfaceBelow, 1.0 - progress * 0.4);
        }

        // Body and tail, following the path the rider took
        TrailPoint previous = null;
        double behind = 0;
        Iterator<TrailPoint> iterator = trail.iterator();
        while (iterator.hasNext() && behind <= WAVE_BACK_LENGTH) {
            TrailPoint point = iterator.next();
            if (Objects.isNull(previous)) {
                previous = point;
                renderTrailSlice(world, point, side, 0);
                continue;
            }

            double segmentLength = Math.hypot(point.x() - previous.x(), point.z() - previous.z());
            if (segmentLength < 0.01) {
                previous = point;
                continue;
            }

            Vector segmentSide = new Vector(-(previous.z() - point.z()), 0, previous.x() - point.x()).normalize();
            for (double along = WAVE_SAMPLE_STEP; along <= segmentLength; along += WAVE_SAMPLE_STEP) {
                double fraction = along / segmentLength;
                TrailPoint blended = new TrailPoint(
                        previous.x() + (point.x() - previous.x()) * fraction,
                        previous.z() + (point.z() - previous.z()) * fraction,
                        previous.crestY() + (point.crestY() - previous.crestY()) * fraction,
                        previous.groundY() + (point.groundY() - previous.groundY()) * fraction);
                double distance = behind + along;
                if (distance > WAVE_BACK_LENGTH) {
                    break;
                }
                renderTrailSlice(world, blended, segmentSide, distance);
            }
            behind += segmentLength;
            previous = point;
        }

        // Sand spraying off the lip and settling off the tail
        Location lip = location.clone().add(direction.clone().multiply(WAVE_FRONT_LENGTH));
        lip.setY(surfaceBelow + 0.3);
        AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, lip, 4, 0.6, 0.2, 0.6, 0.05, sandData);
        TrailPoint tail = trail.peekLast();
        if (Objects.nonNull(tail)) {
            AranarthBendingUtils.spawnParticle(world, Particle.FALLING_DUST, tail.x(), tail.crestY(), tail.z(), 3,
                    0.8, 0.3, 0.8, 0, sandData);
        }
    }

    /**
     * Draws one slice of the trailing wave, lower and narrower the further it is behind the rider.
     */
    private void renderTrailSlice(World world, TrailPoint point, Vector side, double distanceBehind) {
        double progress = distanceBehind / WAVE_BACK_LENGTH;
        double crest = point.groundY() + (point.crestY() - point.groundY()) * Math.pow(1.0 - progress, 1.5);
        renderSlice(world, point.x(), point.z(), side, crest, point.groundY(), 1.0 - progress * 0.5);
    }

    /**
     * Draws a row of sand dust columns across the wave, tallest in the middle and tapering at the edges.
     */
    private void renderSlice(World world, double centerX, double centerZ, Vector side, double crest, double ground,
            double widthScale) {
        double halfWidth = WAVE_HALF_WIDTH * widthScale;
        double height = Math.max(0.2, crest - ground);
        for (double offset = -halfWidth; offset <= halfWidth; offset += WAVE_SAMPLE_STEP) {
            double edge = offset / halfWidth;
            double columnHeight = height * (0.35 + 0.65 * (1.0 - edge * edge));
            double x = centerX + side.getX() * offset;
            double z = centerZ + side.getZ() * offset;
            double top = ground + columnHeight;
            if (!world.getBlockAt((int) Math.floor(x), (int) Math.floor(top), (int) Math.floor(z)).getType().isSolid()) {
                spawnDust(world, x, top, z);
            }

            int fillCount = Math.min(2, (int) Math.ceil(columnHeight / 1.5));
            for (int i = 0; i < fillCount; i++) {
                spawnDust(world, x, ground + random.nextDouble() * columnHeight, z);
            }
        }
    }

    private void spawnDust(World world, double x, double y, double z) {
        AranarthBendingUtils.spawnParticle(world, Particle.DUST, x, y, z, 1, 0.08, 0.08, 0.08, 0,
                dustPalette[random.nextInt(dustPalette.length)]);
    }

    /**
     * Plays the sandbending sound on about half of all ticks, the way SandBlast does, so the wave hisses like wind
     * blowing through sand instead of pulsing.
     */
    private void playRideSound() {
        if (random.nextBoolean()) {
            EarthAbility.playSandbendingSound(location);
        }
    }

    /**
     * Ends the ride, returns the player's flight state, starts the cooldown and softens the landing.
     */
    @Override
    public void remove() {
        activeInstances.remove(player.getUniqueId());
        if (isStarted()) {
            flightHandler.removeInstance(player, getName());
            if (player.isOnline()) {
                bPlayer.addCooldown(this);
                landingGraces.put(player.getUniqueId(), System.currentTimeMillis() + LANDING_GRACE);
                player.getWorld().playSound(player.getLocation(), Sound.BLOCK_SAND_BREAK, 1.0F, 0.5F);
            }
        }
        super.remove();
    }

    /**
     * Sources the sand block the player is looking at, marking it with sand particles until it is ridden or dropped.
     *
     * @param player The player sourcing the sand.
     */
    public static void selectSource(Player player) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bendingPlayer) || bendingPlayer.isOnCooldown("SandRide")) {
            return;
        }

        int range = (int) Math.ceil(AbilityConfig.getDouble("SandRide.SelectSourceRange"));
        Block target = player.getTargetBlockExact(range);
        if (Objects.isNull(target) || !EarthAbility.isSandbendable(player, target.getType())) {
            return;
        }

        clearPendingSource(player.getUniqueId());
        pendingSources.put(player.getUniqueId(), target);
        player.getWorld().playSound(target.getLocation(), Sound.BLOCK_SAND_HIT, 1.0F, 0.8F);

        Particle.DustOptions[] palette = AranarthBendingUtils.pickSandDustPalette(target.getType());
        Random random = new Random();
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), () -> {
            if (!player.isOnline() || !EarthAbility.isSandbendable(player, target.getType()) || !isNearSource(player, target)) {
                clearPendingSource(player.getUniqueId());
                return;
            }
            for (int i = 0; i < 6; i++) {
                AranarthBendingUtils.spawnParticle(target.getWorld(), Particle.DUST, getPointAroundBlock(target, random),
                        1, 0, 0, 0, 0, palette[random.nextInt(palette.length)]);
            }
        }, 0L, 2L);
        indicatorTasks.put(player.getUniqueId(), task);
    }

    /**
     * Returns a random point on the surface of a box slightly larger than the block, so the particles outline it.
     */
    private static Location getPointAroundBlock(Block block, Random random) {
        BoundingBox box = BoundingBox.of(block).expand(0.1);
        double x = box.getMinX() + random.nextDouble() * box.getWidthX();
        double y = box.getMinY() + random.nextDouble() * box.getHeight();
        double z = box.getMinZ() + random.nextDouble() * box.getWidthZ();
        boolean isMax = random.nextBoolean();
        switch (random.nextInt(3)) {
            case 0 -> x = isMax ? box.getMaxX() : box.getMinX();
            case 1 -> y = isMax ? box.getMaxY() : box.getMinY();
            default -> z = isMax ? box.getMaxZ() : box.getMinZ();
        }
        return new Location(block.getWorld(), x, y, z);
    }

    private static boolean isNearSource(Player player, Block source) {
        if (!player.getWorld().equals(source.getWorld())) {
            return false;
        }

        double range = AbilityConfig.getDouble("SandRide.SelectSourceRange") + 2;
        return player.getLocation().distanceSquared(source.getLocation().add(0.5, 0.5, 0.5)) <= range * range;
    }

    /**
     * Returns the top of the first ground block, solid or liquid, found scanning down from a height.
     *
     * @param world The world to scan in.
     * @param x The X coordinate.
     * @param z The Z coordinate.
     * @param fromY The height to start scanning down from.
     * @param depth How far down to scan.
     * @return The Y of the ground's top surface, or null if there is no ground within the depth.
     */
    private static Double findSurface(World world, double x, double z, double fromY, double depth) {
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        int startY = Math.min((int) Math.floor(fromY), world.getMaxHeight() - 1);
        int endY = Math.max((int) Math.floor(fromY - depth), world.getMinHeight());
        for (int y = startY; y >= endY; y--) {
            Block block = world.getBlockAt(blockX, y, blockZ);
            if (block.isLiquid()) {
                return y + 1.0;
            }
            if (!block.isPassable()) {
                BoundingBox box = block.getBoundingBox();
                return box.getHeight() > 0 ? box.getMaxY() : y + 1.0;
            }
        }
        return null;
    }

    private static Vector getHorizontalDirection(Location location) {
        Location level = location.clone();
        level.setPitch(0);
        return level.getDirection().setY(0).normalize();
    }

    /**
     * Takes up to the wave's full height off the fall damage of a player who just came off a ride, so ending a ride
     * high up is not punished while bigger falls still hurt.
     *
     * @param e The event.
     */
    public static void softenLanding(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL || !(e.getEntity() instanceof Player player)) {
            return;
        }

        Long expiry = landingGraces.remove(player.getUniqueId());
        if (Objects.isNull(expiry) || System.currentTimeMillis() > expiry) {
            return;
        }

        double reduction = AbilityConfig.getDouble("SandRide.RideHeight") + AbilityConfig.getDouble("SandRide.MaxRise");
        double damage = e.getDamage() - reduction;
        if (damage <= 0) {
            e.setCancelled(true);
        } else {
            e.setDamage(damage);
        }
    }

    /**
     * Drops the player's sourced sand block and stops its particles.
     *
     * @param uuid The player's UUID.
     */
    public static void clearPendingSource(UUID uuid) {
        pendingSources.remove(uuid);
        BukkitTask task = indicatorTasks.remove(uuid);
        if (Objects.nonNull(task)) {
            task.cancel();
        }
    }

    /**
     * Clears everything stored for a player who left or died.
     *
     * @param uuid The player's UUID.
     */
    public static void clearPlayer(UUID uuid) {
        clearPendingSource(uuid);
        landingGraces.remove(uuid);
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return activeInstances.containsKey(uuid);
    }

    public static SandRide getActiveInstance(UUID uuid) {
        return activeInstances.get(uuid);
    }

    public static boolean hasPendingSource(UUID uuid) {
        return pendingSources.containsKey(uuid);
    }

    public static Block getPendingSource(UUID uuid) {
        return pendingSources.get(uuid);
    }

    @Override
    public boolean isSneakAbility() {
        return true;
    }

    @Override
    public boolean isHarmlessAbility() {
        return false;
    }

    @Override
    public long getCooldown() {
        return cooldown;
    }

    @Override
    public Location getLocation() {
        return location;
    }

    @Override
    public String getName() {
        return "SandRide";
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
    }

    @Override
    public String getAuthor() {
        return "Aearost";
    }

    @Override
    public String getVersion() {
        return "1.0";
    }

    @Override
    public String getDescription() {
        return "Bend the sand beneath you into a rideable way, moving you in the direction you face. " +
                "The wave can be controlled with some freedom both upwards and downwards, ending if the wave hits a wall or a steep incline.\n"
                + ChatUtils.translateToColor("&fUsage: Tap Sneak (sand source) > Left-click to ride");
    }

    /**
     * Stores one point of the wave's crest along the rider's path.
     */
    private record TrailPoint(double x, double z, double crestY, double groundY) {
    }
}
