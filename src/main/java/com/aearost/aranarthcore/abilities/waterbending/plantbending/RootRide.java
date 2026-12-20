package com.aearost.aranarthcore.abilities.waterbending.plantbending;

import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.PlantAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents RootRide, a Plant ability that gathers the roots of nearby trees beneath the player and then surges them
 * through the air on the bundle of roots in whichever direction they look, upwards included, rooting anyone they
 * ride over in place.
 */
public class RootRide extends PlantAbility implements AddonAbility {

    private static final long LANDING_GRACE = 3000; // milliseconds
    /** Furthest below the rider's feet the bundle of roots is drawn when the ground is further down. */
    private static final double MAX_BUNDLE_LENGTH = 4.5;
    private static final double BUNDLE_POINT_STEP = 0.3;
    private static final double BUNDLE_SPIN = 0.35; // radians per tick
    /** How many times the roots of the bundle wind around each other from the ground up to the rider. */
    private static final double BUNDLE_TWIST = 2.0;
    /** Height of the knot the gathered roots form at the player's feet while waiting for sneak to be released. */
    private static final double KNOT_HEIGHT = 0.6;
    /** How far above the rider's feet an entity can reach and still count as being ridden over. */
    private static final double ROOT_REACH_ABOVE = 0.5;

    /** Player UUID - their active RootRide. */
    private static final Map<UUID, RootRide> activeInstances = new HashMap<>();
    /** Player UUID - when the roots holding them in place let go, in milliseconds. */
    private static final Map<UUID, Long> rootedPlayers = new HashMap<>();

    /** The roots creeping in towards the player while they gather, each as points from its origin outwards. */
    private final List<List<double[]>> gatherPaths = new ArrayList<>();
    /** The entities already rooted by this ride, so each is only rooted once. */
    private final Set<UUID> rootedEntities = new HashSet<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.DURATION)
    private long duration;
    @Attribute(Attribute.SPEED)
    private double speed;
    @Attribute("SourceRange")
    private double sourceRange;

    private int minWoodPillars;
    private int rootCount;
    private long gatherDuration;
    private long gatheredTimeout;
    private double gatherRadius;
    private double fallDamageReduction;
    @Attribute("RootDuration")
    private long rootDuration;
    @Attribute(Attribute.RADIUS)
    private double rootRadius;

    private Phase phase;
    private long phaseStartTime;
    /** How far the bundle of roots has spun, in radians. */
    private double bundleAngle;
    private Location location;

    /**
     * Starts drawing roots in towards the player from the nearest trees, as long as the player stands in a forest.
     * Roots that no tree can give come from the ground around the player instead.
     *
     * @param player The player using the ability.
     */
    public RootRide(Player player) {
        super(player);
        if (!bPlayer.canBend(this)) {
            return;
        }
        if (player.isInsideVehicle() || player.isGliding()) {
            return;
        }

        cooldown = AbilityConfig.getLong("RootRide.Cooldown");
        duration = AbilityConfig.getLong("RootRide.Duration");
        speed = AbilityConfig.getDouble("RootRide.Speed");
        sourceRange = AbilityConfig.getDouble("RootRide.SourceRange");
        minWoodPillars = AbilityConfig.getInt("RootRide.MinWoodPillars");
        rootCount = AbilityConfig.getInt("RootRide.Roots");
        gatherDuration = AbilityConfig.getLong("RootRide.GatherDuration");
        gatheredTimeout = AbilityConfig.getLong("RootRide.GatheredTimeout");
        gatherRadius = AbilityConfig.getDouble("RootRide.GatherRadius");
        fallDamageReduction = AbilityConfig.getDouble("RootRide.FallDamageReduction");
        rootDuration = AbilityConfig.getLong("RootRide.RootDuration");
        rootRadius = AbilityConfig.getDouble("RootRide.RootRadius");

        location = player.getLocation();
        List<Block> trunks = AranarthBendingUtils.findTreeTrunks(location, sourceRange);
        if (trunks.size() < minWoodPillars) {
            return;
        }

        Location playerLocation = location.clone();
        trunks.sort(Comparator.comparingDouble(block -> block.getLocation().distanceSquared(playerLocation)));
        buildGatherPaths(trunks);
        phase = Phase.GATHERING;
        phaseStartTime = System.currentTimeMillis();

        start();
        if (!isStarted()) {
            return;
        }

        activeInstances.put(player.getUniqueId(), this);
        player.getWorld().playSound(location, Sound.BLOCK_ROOTED_DIRT_BREAK, 1.0f, 0.6f);
    }

    /**
     * Builds one root per tree, nearest first, creeping from the tree's base to the player. When there are fewer
     * trees than roots, the rest start from the ground in a ring around the player.
     *
     * @param trunks The trees around the player, nearest first.
     */
    private void buildGatherPaths(List<Block> trunks) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < rootCount; i++) {
            Location origin;
            if (i < trunks.size()) {
                origin = trunks.get(i).getLocation().add(0.5, 0, 0.5);
            } else {
                double angle = 2 * Math.PI * i / rootCount + (random.nextDouble() - 0.5) * 0.6;
                origin = location.clone().add(Math.cos(angle) * gatherRadius, 0, Math.sin(angle) * gatherRadius);
            }
            gatherPaths.add(AranarthBendingUtils.buildRootPath(origin, location, sourceRange));
        }
    }

    /**
     * Draws the roots in while the player sneaks, waits for sneak to be released once they have gathered, and then
     * carries the rider until the ride runs out.
     */
    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead() || !bPlayer.canBendIgnoreCooldowns(this)
                || player.isInsideVehicle() || player.isGliding()) {
            remove();
            return;
        }

        location = player.getLocation();
        switch (phase) {
            case GATHERING -> progressGathering();
            case GATHERED -> progressGathered();
            case RIDING -> progressRiding();
        }
    }

    private void progressGathering() {
        // Letting go before the roots arrive scatters them without a cooldown
        if (!player.isSneaking()) {
            remove();
            return;
        }

        long elapsed = System.currentTimeMillis() - phaseStartTime;
        double fraction = Math.min(1.0, (double) elapsed / gatherDuration);
        World world = location.getWorld();
        for (List<double[]> path : gatherPaths) {
            AranarthBendingUtils.renderRootPath(world, path, (int) Math.round(fraction * (path.size() - 1)));
        }
        if (ThreadLocalRandom.current().nextInt(4) == 0) {
            world.playSound(location, Sound.BLOCK_ROOTED_DIRT_STEP, 0.6f, 0.7f);
        }
        if (elapsed < gatherDuration) {
            return;
        }

        phase = Phase.GATHERED;
        phaseStartTime = System.currentTimeMillis();
        world.playSound(location, Sound.BLOCK_ROOTED_DIRT_PLACE, 1.0f, 0.5f);
        world.playSound(location, Sound.BLOCK_WOOD_PLACE, 0.8f, 0.6f);
        AranarthBendingUtils.spawnParticle(world, Particle.DUST, location.clone().add(0, 0.2, 0), 16, 0.4, 0.15, 0.4, 0,
                AranarthBendingUtils.ROOT_DUST);
    }

    private void progressGathered() {
        if (System.currentTimeMillis() - phaseStartTime >= gatheredTimeout) {
            remove();
            return;
        }
        if (!player.isSneaking()) {
            startRiding();
            return;
        }

        renderBundle(location.getWorld(), location.getY(), location.getY() + KNOT_HEIGHT);
    }

    /**
     * Surges the player up onto the gathered roots and starts carrying them in the direction they look.
     */
    private void startRiding() {
        phase = Phase.RIDING;
        phaseStartTime = System.currentTimeMillis();
        flightHandler.createInstance(player, getName());
        player.setAllowFlight(true);
        player.setFlying(false);

        World world = location.getWorld();
        world.playSound(location, Sound.BLOCK_ROOTED_DIRT_BREAK, 1.2f, 0.5f);
        world.playSound(location, Sound.BLOCK_WOOD_BREAK, 1.0f, 0.6f);
        AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, location.clone().add(0, 0.1, 0), 20, 0.5, 0.2, 0.5, 0,
                location.clone().subtract(0, 0.5, 0).getBlock().getBlockData());
    }

    /**
     * Carries the rider along wherever they look, upwards and downwards included, the way WaterSpout's wave does. The
     * roots surge hardest at the start and slow to a stop as the ride runs out.
     */
    private void progressRiding() {
        long elapsed = System.currentTimeMillis() - phaseStartTime;
        if (elapsed >= duration) {
            remove();
            return;
        }

        player.setFlying(false);
        double currentSpeed = speed * (1.0 - (double) elapsed / duration);
        GeneralMethods.setVelocity(this, player, player.getEyeLocation().getDirection().normalize().multiply(currentSpeed));
        player.setFallDistance(0);

        World world = location.getWorld();
        double feetY = location.getY() + 0.1;
        Double groundBelow = AranarthBendingUtils.findGroundSurface(world, location.getX(), location.getZ(), feetY, MAX_BUNDLE_LENGTH);
        double bundleBottom = Objects.isNull(groundBelow) ? feetY - MAX_BUNDLE_LENGTH : groundBelow;
        renderBundle(world, bundleBottom, feetY);
        rootEntitiesBelow(world, bundleBottom);
        playRideSound();
    }

    /**
     * Roots every entity the rider passes over, from the ground up to their feet, holding it in place for the root
     * duration. Each entity is only rooted once per ride.
     *
     * @param world The world the ride is in.
     * @param bundleBottom The lowest point of the bundle of roots beneath the rider.
     */
    private void rootEntitiesBelow(World world, double bundleBottom) {
        double searchRadius = rootRadius + (location.getY() - bundleBottom) + ROOT_REACH_ABOVE;
        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(location, searchRadius)) {
            if (!(entity instanceof LivingEntity living) || living instanceof ArmorStand || !canRoot(living)) {
                continue;
            }

            Location entityLocation = living.getLocation();
            double horizontalDistance = Math.hypot(entityLocation.getX() - location.getX(), entityLocation.getZ() - location.getZ());
            boolean isBelowRider = entityLocation.getY() <= location.getY() + ROOT_REACH_ABOVE
                    && entityLocation.getY() + living.getHeight() >= bundleBottom;
            if (horizontalDistance <= rootRadius && isBelowRider) {
                root(world, living);
            }
        }
    }

    private boolean canRoot(LivingEntity living) {
        if (living.getUniqueId().equals(player.getUniqueId()) || rootedEntities.contains(living.getUniqueId())) {
            return false;
        }
        return !(living instanceof Player targetPlayer) || DominionUtils.canAttackPlayer(player, targetPlayer);
    }

    /**
     * Holds the entity in place with roots. Players are locked where they stand by the rooted move check, while mobs
     * are stopped and slowed so they cannot walk off.
     *
     * @param world The world the entity is in.
     * @param living The entity to root.
     */
    private void root(World world, LivingEntity living) {
        rootedEntities.add(living.getUniqueId());
        if (living instanceof Player rootedPlayer) {
            rootedPlayers.put(rootedPlayer.getUniqueId(), System.currentTimeMillis() + rootDuration);
            rootedPlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(rootedPlayer, "bending.rooted")));
        } else {
            living.setVelocity(new Vector(0, Math.min(0, living.getVelocity().getY()), 0));
            int ticks = (int) Math.max(1, rootDuration / 50);
            living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 254, false, false));
        }

        Location feet = living.getLocation().add(0, 0.1, 0);
        AranarthBendingUtils.spawnParticle(world, Particle.DUST, feet, 20, 0.4, 0.15, 0.4, 0, AranarthBendingUtils.ROOT_DUST);
        AranarthBendingUtils.spawnParticle(world, Particle.DUST, feet, 10, 0.3, 0.4, 0.3, 0, AranarthBendingUtils.ROOT_DUST_DARK);
        world.playSound(feet, Sound.BLOCK_ROOTED_DIRT_BREAK, 1.0f, 0.6f);
        world.playSound(feet, Sound.BLOCK_WOOD_PLACE, 0.8f, 0.5f);
    }

    /**
     * Draws the roots as strands winding around each other from the ground up to the rider's feet, spread apart at the
     * ground and drawn tight beneath the rider.
     *
     * @param world The world to draw in.
     * @param bottomY Where the strands start.
     * @param topY Where the strands meet beneath the rider.
     */
    private void renderBundle(World world, double bottomY, double topY) {
        double height = Math.max(BUNDLE_POINT_STEP, topY - bottomY);
        for (int strand = 0; strand < rootCount; strand++) {
            double baseAngle = bundleAngle + 2 * Math.PI * strand / rootCount;
            for (double along = 0; along <= height; along += BUNDLE_POINT_STEP) {
                double progress = along / height;
                double radius = 0.25 + 0.55 * (1 - progress);
                double angle = baseAngle + progress * BUNDLE_TWIST;
                double x = location.getX() + Math.cos(angle) * radius;
                double z = location.getZ() + Math.sin(angle) * radius;
                Particle.DustOptions dust = (strand + (int) (along / BUNDLE_POINT_STEP)) % 3 == 0
                        ? AranarthBendingUtils.ROOT_DUST_DARK
                        : AranarthBendingUtils.ROOT_DUST;
                AranarthBendingUtils.spawnParticle(world, Particle.DUST, x, bottomY + along, z, 1, 0, 0, 0, 0, dust);
            }
        }

        // The dense knot the strands come together in beneath the rider
        AranarthBendingUtils.spawnParticle(world, Particle.DUST, location.getX(), topY, location.getZ(), 4, 0.3, 0.08, 0.3, 0,
                AranarthBendingUtils.ROOT_DUST_DARK);
        bundleAngle += BUNDLE_SPIN;
    }

    private void playRideSound() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextInt(3) != 0) {
            return;
        }

        Sound sound = random.nextBoolean() ? Sound.BLOCK_ROOTED_DIRT_STEP : Sound.BLOCK_WOOD_STEP;
        location.getWorld().playSound(location, sound, 0.6f, 0.6f + random.nextFloat() * 0.3f);
    }

    /**
     * Ends the ability. A ride that started returns the player's flight state, starts the cooldown and softens the
     * landing, while roots that never carried the player fall apart without a cooldown.
     */
    @Override
    public void remove() {
        activeInstances.remove(player.getUniqueId());
        if (phase == Phase.RIDING) {
            flightHandler.removeInstance(player, getName());
            if (player.isOnline()) {
                bPlayer.addCooldown(this);
                AranarthBendingUtils.grantLandingGrace(player, fallDamageReduction, LANDING_GRACE);
                player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ROOTED_DIRT_PLACE, 1.0f, 0.7f);
            }
        }
        super.remove();
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return activeInstances.containsKey(uuid);
    }

    public static RootRide getActiveInstance(UUID uuid) {
        return activeInstances.get(uuid);
    }

    /**
     * Determines whether a RootRide passed over the player recently enough that its roots still hold them in place.
     *
     * @param uuid The player's UUID.
     * @return True if the player is rooted.
     */
    public static boolean isRootedPlayer(UUID uuid) {
        Long rootedUntil = rootedPlayers.get(uuid);
        if (Objects.isNull(rootedUntil)) {
            return false;
        }
        if (System.currentTimeMillis() >= rootedUntil) {
            rootedPlayers.remove(uuid);
            return false;
        }
        return true;
    }

    /**
     * Frees a player who left or died from any roots holding them.
     *
     * @param uuid The player's UUID.
     */
    public static void clearRooted(UUID uuid) {
        rootedPlayers.remove(uuid);
    }

    public boolean isRiding() {
        return phase == Phase.RIDING;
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
        return "RootRide";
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
        return "Draw the roots of the forest together beneath you, then surge forward riding them in the direction you look. "
                + "Look up to climb high into the air or down to dive, as the roots surge hardest at first and slow as the ride runs out. "
                + "Anyone you ride over is caught by the roots and held in place for a moment.\n"
                + ChatUtils.translateToColor("&fUsage: Hold Sneak (near trees, until the roots gather) > Release Sneak");
    }

    /**
     * Represents the stages of RootRide, from the roots creeping in to the player riding them.
     */
    private enum Phase {
        GATHERING,
        GATHERED,
        RIDING
    }
}
