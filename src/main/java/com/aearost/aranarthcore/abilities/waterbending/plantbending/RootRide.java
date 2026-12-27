package com.aearost.aranarthcore.abilities.waterbending.plantbending;

import com.aearost.aranarthcore.objects.GnarledRoot;
import com.aearost.aranarthcore.objects.RootStrand;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.RootDisplayUtils;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.PlantAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiFunction;

/**
 * Represents RootRide, a Plant ability that gathers the roots of nearby trees beneath the player and then surges them
 * through the air on the roots in whichever direction they look, upwards included, rooting anyone they ride over
 * in place. Roots of the trees' wood rise from the trees along the way to carry the rider in turns, each pulling back
 * into the ground once a new one takes over or the ride ends.
 */
public class RootRide extends PlantAbility implements AddonAbility {

    private static final long LANDING_GRACE = 3000; // milliseconds
    /** Furthest below the rider's feet the roots still reach entities. */
    private static final double MAX_ROOT_REACH = 4.5;
    /** Roots in the knot that coils around the player's ankles while they wait to ride. */
    private static final int KNOT_ROOTS = 4;
    private static final double KNOT_LENGTH = 0.7;
    private static final double KNOT_RADIUS = 0.35;
    private static final float KNOT_WIDTH = 0.5f;
    /** How far the bottom of the knot's roots sways in and out, in blocks. */
    private static final double KNOT_SWAY = 0.1;
    private static final double KNOT_SWAY_SPEED = 0.3; // radians per tick
    /** How thick the root is where it comes out of the ground, thinning by the taper with every piece up to the tip. */
    private static final float TRAIL_BASE_THICKNESS = 0.6f;
    private static final float TRAIL_TIP_THICKNESS = 0.3f;
    private static final float TRAIL_TAPER = 0.01f;
    /** How much longer the head of the root is than the stretch it spans, so it overlaps the last piece without a gap. */
    private static final float HEAD_OVERLAP = 1.15f;
    /** How far below the rider's feet the trail runs, in blocks. */
    private static final double TRAIL_DROP = 0.35;
    /** How far below the ground the trail starts, so the roots come up out of it. */
    private static final double TRAIL_ROOT_DEPTH = 0.5;
    /** How long the root stays standing along the path of the ride once it ends, before it retracts. */
    private static final long TRAIL_LINGER_DURATION = 1500; // milliseconds
    private static final long TRAIL_RETRACT_DURATION = 1200; // milliseconds
    /** Most displays the trail keeps, about 50 blocks of root, with the oldest at its base shrinking away beyond it. */
    private static final int MAX_TRAIL_DISPLAYS = 200;
    /** Shortest and longest stretch a root carries the rider before a new one rises from a nearby tree to take over, in blocks. */
    private static final double MIN_BRANCH_DISTANCE = 6;
    private static final double MAX_BRANCH_DISTANCE = 12;
    /** How long a new root takes to rise from its tree up to the rider, in ticks. */
    private static final int BRANCH_GROW_TICKS = 5;
    /** How far around the rider the tree of a new root is looked for, kept small as it is searched for every new root. */
    private static final double BRANCH_SOURCE_RANGE = 8;
    /** How many of the nearest trees a new root may rise from, picked at random so the roots do not all share one tree. */
    private static final int BRANCH_TREE_CHOICES = 3;
    /** How far from the middle of its trunk a new root comes out of the ground, so it rises beside the tree, not inside it. */
    private static final double BRANCH_TRUNK_OFFSET = 0.6;
    /** How high above the higher of its two ends a new root arches as it rises to the rider, in blocks. */
    private static final double BRANCH_ARCH = 1.0;
    /** How long a root that a new one has taken over from stays before it pulls back, in milliseconds. */
    private static final long BRANCH_HANDOFF_LINGER = 250;
    /** How far around the rider, past how far they travel in the next two ticks, the blocks that would slow them are cleared. */
    private static final double CLEAR_MARGIN = 1.0;
    private static final BlockData AIR_DATA = Material.AIR.createBlockData();
    /** How far above the rider's feet an entity can reach and still count as being ridden over. */
    private static final double ROOT_REACH_ABOVE = 0.5;

    /** Player UUID - their active RootRide. */
    private static final Map<UUID, RootRide> activeInstances = new HashMap<>();
    /** Player UUID - when the roots holding them in place let go, in milliseconds. */
    private static final Map<UUID, Long> rootedPlayers = new HashMap<>();

    /** The roots creeping in towards the player while they gather. */
    private final List<RootStrand> gatherRoots = new ArrayList<>();
    /** The roots of the knot around the player's ankles. */
    private final List<Display> knotRoots = new ArrayList<>();
    /** The piece from the last point of the trail up to the rider, moved along with them every tick. */
    private final List<Display> headRoots = new ArrayList<>();
    /** The entities already rooted by this ride, so each is only rooted once. */
    private final Set<UUID> rootedEntities = new HashSet<>();
    /** The vines, cobwebs and other blocks around the rider that only they see as air, so nothing slows the ride. */
    private final Set<Block> clearedBlocks = new HashSet<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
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
    /** How often the ride checks that the rider is still near enough trees to keep going, in milliseconds. */
    private long treeCheckInterval;
    @Attribute("RootDuration")
    private long rootDuration;
    @Attribute(Attribute.RADIUS)
    private double rootRadius;

    private Phase phase;
    private long phaseStartTime;
    private long lastTreeCheckTime;
    /** Ticks the knot has been shown, which drive its sway. */
    private int knotTicks;
    /** The wood of the nearest tree, which the first root of the ride is made of. */
    private BlockData wood;
    /** The root carrying the rider, from the ground or tree it rose from outwards, or null before the ride. */
    private GnarledRoot trail;
    /** The new root rising from a nearby tree to take over from the trail, or null when none is rising. */
    private Branch branch;
    /** How far the trail has carried the rider, and how far it carries them before a new root takes over, in blocks. */
    private double trailDistance;
    private double nextBranchDistance;
    /** The trees found around the rider by the last forest check, which a new root falls back on when none are close. */
    private List<Block> nearbyTrunks = new ArrayList<>();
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
        speed = AbilityConfig.getDouble("RootRide.Speed");
        sourceRange = AbilityConfig.getDouble("RootRide.SourceRange");
        minWoodPillars = AbilityConfig.getInt("RootRide.MinWoodPillars");
        rootCount = AbilityConfig.getInt("RootRide.Roots");
        gatherDuration = AbilityConfig.getLong("RootRide.GatherDuration");
        gatheredTimeout = AbilityConfig.getLong("RootRide.GatheredTimeout");
        gatherRadius = AbilityConfig.getDouble("RootRide.GatherRadius");
        fallDamageReduction = AbilityConfig.getDouble("RootRide.FallDamageReduction");
        treeCheckInterval = AbilityConfig.getLong("RootRide.TreeCheckInterval");
        rootDuration = AbilityConfig.getLong("RootRide.RootDuration");
        rootRadius = AbilityConfig.getDouble("RootRide.RootRadius");
        AranarthBendingUtils.calculateAttributesEarly(this);

        location = player.getLocation();
        List<Block> trunks = AranarthBendingUtils.findTreeTrunks(location, sourceRange);
        if (trunks.size() < minWoodPillars) {
            return;
        }

        Location playerLocation = location.clone();
        trunks.sort(Comparator.comparingDouble(block -> block.getLocation().distanceSquared(playerLocation)));
        buildGatherRoots(trunks);
        wood = AranarthBendingUtils.getRootWood(trunks.getFirst().getType()).createBlockData();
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
    private void buildGatherRoots(List<Block> trunks) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < rootCount; i++) {
            Location origin;
            if (i < trunks.size()) {
                origin = trunks.get(i).getLocation().add(0.5, 0, 0.5);
            } else {
                double angle = 2 * Math.PI * i / rootCount + (random.nextDouble() - 0.5) * 0.6;
                origin = location.clone().add(Math.cos(angle) * gatherRadius, 0, Math.sin(angle) * gatherRadius);
            }
            gatherRoots.add(new RootStrand(location.getWorld(), AranarthBendingUtils.buildRootPath(origin, location, sourceRange)));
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
        for (RootStrand root : gatherRoots) {
            root.reachTo((int) Math.round(fraction * (root.getPointCount() - 1)));
        }
        if (elapsed < gatherDuration) {
            return;
        }

        phase = Phase.GATHERED;
        phaseStartTime = System.currentTimeMillis();
        world.playSound(location, Sound.BLOCK_ROOTED_DIRT_PLACE, 1.0f, 0.5f);
        world.playSound(location, Sound.BLOCK_WOOD_PLACE, 0.8f, 0.6f);
        // The roots that crept in now knot together around the player's feet
        gatherRoots.forEach(RootStrand::remove);
        gatherRoots.clear();
        RootDisplayUtils.spawnRootBits(location.clone().add(0, 0.2, 0), 16, 0.4);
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

        // The roots coil up around the player's ankles with their tips in the ground
        renderKnot();
    }

    /**
     * Surges the player up onto the gathered roots and starts carrying them in the direction they look.
     */
    private void startRiding() {
        phase = Phase.RIDING;
        phaseStartTime = System.currentTimeMillis();
        lastTreeCheckTime = phaseStartTime;
        flightHandler.createInstance(player, getName());
        player.setAllowFlight(true);
        player.setFlying(false);
        knotRoots.forEach(Display::remove);
        knotRoots.clear();
        trail = new GnarledRoot(location.getWorld(), wood, TRAIL_BASE_THICKNESS, TRAIL_TIP_THICKNESS, TRAIL_TAPER, true);
        trail.extendTo(new Vector(location.getX(), location.getY() - TRAIL_ROOT_DEPTH, location.getZ()));
        nextBranchDistance = rollBranchDistance();

        World world = location.getWorld();
        RootDisplayUtils.playRipSound(location, 1.0f);
        AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, location.clone().add(0, 0.1, 0), 20, 0.5, 0.2, 0.5, 0,
                location.clone().subtract(0, 0.5, 0).getBlock().getBlockData());
        BendingMotionUtils.play(this);
    }

    /**
     * Carries the rider along wherever they look, upwards and downwards included, the way WaterSpout's wave does. The
     * ride goes on for as long as the rider stays near enough trees, and ends when they sneak or leave the forest.
     */
    private void progressRiding() {
        if (player.isSneaking()) {
            remove();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastTreeCheckTime >= treeCheckInterval) {
            lastTreeCheckTime = now;
            nearbyTrunks = AranarthBendingUtils.findTreeTrunks(location, sourceRange);
            if (nearbyTrunks.size() < minWoodPillars) {
                remove();
                return;
            }
        }

        player.setFlying(false);
        Vector velocity = player.getEyeLocation().getDirection().normalize().multiply(speed);
        clearSlowingBlocks(velocity);
        GeneralMethods.setVelocity(this, player, velocity);
        player.setFallDistance(0);

        World world = location.getWorld();
        double feetY = location.getY() + 0.1;
        Double groundBelow = AranarthBendingUtils.findGroundSurface(world, location.getX(), location.getZ(), feetY, MAX_ROOT_REACH);
        double rootsBottom = Objects.isNull(groundBelow) ? feetY - MAX_ROOT_REACH : groundBelow;
        trailDistance += speed;
        if (Objects.isNull(branch) && trailDistance >= nextBranchDistance) {
            startBranch();
        }
        if (Objects.nonNull(branch)) {
            growBranch();
        }
        extendTrail(velocity);
        trail.trimBase(MAX_TRAIL_DISPLAYS);
        rootEntitiesBelow(rootsBottom);
        playRideSound();
    }

    /**
     * Shows the rider the vines, cobwebs and other blocks that would slow them as air, around them and along where they
     * are about to travel, so the ride carries straight through. The real blocks are untouched and come back into view
     * for the rider once they have passed. Blocks that can be bumped into, like ladders and scaffolding, are left alone
     * so the ride cannot pass through them.
     *
     * @param velocity The rider's velocity this tick.
     */
    private void clearSlowingBlocks(Vector velocity) {
        World world = player.getWorld();
        BoundingBox zone = player.getBoundingBox().expandDirectional(velocity.clone().multiply(2)).expand(CLEAR_MARGIN);
        Set<Block> inZone = new HashSet<>();
        for (int x = (int) Math.floor(zone.getMinX()); x <= (int) Math.floor(zone.getMaxX()); x++) {
            for (int y = (int) Math.floor(zone.getMinY()); y <= (int) Math.floor(zone.getMaxY()); y++) {
                for (int z = (int) Math.floor(zone.getMinZ()); z <= (int) Math.floor(zone.getMaxZ()); z++) {
                    Block block = world.getBlockAt(x, y, z);
                    // Only blocks that have nothing to bump into are cleared, so ladders and scaffolding still block the way
                    if (!isSlowingBlock(block.getType()) || !block.isPassable()) {
                        continue;
                    }
                    inZone.add(block);
                    if (clearedBlocks.add(block)) {
                        player.sendBlockChange(block.getLocation(), AIR_DATA);
                    }
                }
            }
        }

        Iterator<Block> iterator = clearedBlocks.iterator();
        while (iterator.hasNext()) {
            Block block = iterator.next();
            if (!inZone.contains(block)) {
                player.sendBlockChange(block.getLocation(), block.getBlockData());
                iterator.remove();
            }
        }
    }

    /**
     * Determines if a block slows whoever moves through it, by making them climb it or sticking to them.
     */
    private static boolean isSlowingBlock(Material type) {
        return Tag.CLIMBABLE.isTagged(type) || type == Material.COBWEB || type == Material.SWEET_BERRY_BUSH || type == Material.POWDER_SNOW;
    }

    private void restoreClearedBlocks() {
        if (player.isOnline()) {
            for (Block block : clearedBlocks) {
                player.sendBlockChange(block.getLocation(), block.getBlockData());
            }
        }
        clearedBlocks.clear();
    }

    /**
     * Raises a new root from one of the trees nearest the rider, which grows up to them and takes over carrying them.
     * When no tree is close enough, the current root carries on for another stretch instead.
     */
    private void startBranch() {
        trailDistance = 0;
        nextBranchDistance = rollBranchDistance();
        Block trunk = findBranchTrunk();
        if (Objects.isNull(trunk)) {
            return;
        }

        World world = location.getWorld();
        Vector riderPoint = getTrailPoint();
        Vector trunkCenter = trunk.getLocation().add(0.5, 0, 0.5).toVector();
        Vector outward = riderPoint.clone().subtract(trunkCenter).setY(0);
        if (outward.lengthSquared() > 0.01) {
            trunkCenter.add(outward.normalize().multiply(BRANCH_TRUNK_OFFSET));
        }
        Vector start = trunkCenter.subtract(new Vector(0, TRAIL_ROOT_DEPTH, 0));

        BlockData branchWood = AranarthBendingUtils.getRootWood(trunk.getType()).createBlockData();
        GnarledRoot body = new GnarledRoot(world, branchWood, TRAIL_BASE_THICKNESS, TRAIL_TIP_THICKNESS, TRAIL_TAPER, true);
        body.extendTo(start);
        branch = new Branch(body, start);

        Location ground = start.toLocation(world).add(0, TRAIL_ROOT_DEPTH, 0);
        RootDisplayUtils.playRipSound(ground, 0.8f);
        RootDisplayUtils.spawnRootBits(ground.clone().add(0, 0.2, 0), 10, 0.3);
    }

    /**
     * Picks one of the trees nearest the rider for a new root to rise from, looking close around the rider first and
     * falling back on the trees of the last forest check.
     *
     * @return The lowest log of the tree, or null when no tree is close enough.
     */
    private Block findBranchTrunk() {
        List<Block> candidates = AranarthBendingUtils.findTreeTrunks(location, BRANCH_SOURCE_RANGE);
        if (candidates.isEmpty()) {
            double maxDistanceSquared = sourceRange * sourceRange;
            candidates = new ArrayList<>();
            for (Block trunk : nearbyTrunks) {
                if (trunk.getWorld().equals(location.getWorld()) && trunk.getLocation().distanceSquared(location) <= maxDistanceSquared) {
                    candidates.add(trunk);
                }
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }

        candidates.sort(Comparator.comparingDouble(block -> block.getLocation().distanceSquared(location)));
        return candidates.get(ThreadLocalRandom.current().nextInt(Math.min(BRANCH_TREE_CHOICES, candidates.size())));
    }

    /**
     * Grows the rising root along an arch from its tree up to the rider, and once it reaches them hands the ride over
     * to it, letting the old root pull back into the ground.
     */
    private void growBranch() {
        branch.ticks++;
        double fraction = Math.min(1.0, (double) branch.ticks / BRANCH_GROW_TICKS);
        Vector end = getTrailPoint();
        Vector control = branch.start.clone().add(end).multiply(0.5);
        control.setY(Math.max(branch.start.getY(), end.getY()) + BRANCH_ARCH);
        double length = branch.start.distance(control) + control.distance(end);
        double step = Math.min(0.05, 0.5 / Math.max(length, 0.5));

        while (branch.progress < fraction) {
            branch.progress = Math.min(fraction, branch.progress + step);
            branch.body.extendTo(getArchPoint(branch.start, control, end, branch.progress));
        }
        if (fraction < 1.0) {
            return;
        }

        branch.body.finishAt(end);
        trail.finishAt(end);
        trail.retract(BRANCH_HANDOFF_LINGER, TRAIL_RETRACT_DURATION);
        trail = branch.body;
        branch = null;
        trailDistance = 0;
        // The head is drawn in the wood of the root it belongs to, so it is spawned afresh for the new root
        headRoots.forEach(Display::remove);
        headRoots.clear();
    }

    private static Vector getArchPoint(Vector start, Vector control, Vector end, double t) {
        double inverse = 1 - t;
        return start.clone().multiply(inverse * inverse).add(control.clone().multiply(2 * inverse * t)).add(end.clone().multiply(t * t));
    }

    private double rollBranchDistance() {
        return MIN_BRANCH_DISTANCE + ThreadLocalRandom.current().nextDouble() * (MAX_BRANCH_DISTANCE - MIN_BRANCH_DISTANCE);
    }

    private Vector getTrailPoint() {
        return new Vector(location.getX(), location.getY() - TRAIL_DROP, location.getZ());
    }

    /**
     * Roots every entity the rider passes over, from the ground up to their feet, holding it in place for the root
     * duration. Each entity is only rooted once per ride.
     *
     * @param rootsBottom The lowest point the roots beneath the rider reach.
     */
    private void rootEntitiesBelow(double rootsBottom) {
        double searchRadius = rootRadius + (location.getY() - rootsBottom) + ROOT_REACH_ABOVE;
        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(location, searchRadius)) {
            if (!(entity instanceof LivingEntity living) || living instanceof ArmorStand || !canRoot(living)) {
                continue;
            }

            Location entityLocation = living.getLocation();
            double horizontalDistance = Math.hypot(entityLocation.getX() - location.getX(), entityLocation.getZ() - location.getZ());
            boolean isBelowRider = entityLocation.getY() <= location.getY() + ROOT_REACH_ABOVE
                    && entityLocation.getY() + living.getHeight() >= rootsBottom;
            if (horizontalDistance <= rootRadius && isBelowRider) {
                root(living);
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
     * @param living The entity to root.
     */
    private void root(LivingEntity living) {
        rootedEntities.add(living.getUniqueId());
        if (living instanceof Player rootedPlayer) {
            rootedPlayers.put(rootedPlayer.getUniqueId(), System.currentTimeMillis() + rootDuration);
            rootedPlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(rootedPlayer, "bending.rooted")));
        } else {
            living.setVelocity(new Vector(0, Math.min(0, living.getVelocity().getY()), 0));
            int ticks = (int) Math.max(1, rootDuration / 50);
            living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 254, false, false));
        }

        RootDisplayUtils.bindLegs(living, rootDuration);
    }

    /**
     * Draws the knot of roots coiled around the player's ankles, with their tips spread slightly outwards into the
     * ground and swaying.
     */
    private void renderKnot() {
        World world = location.getWorld();
        double topY = location.getY() + KNOT_LENGTH;
        for (int i = 0; i < KNOT_ROOTS; i++) {
            double angle = 2 * Math.PI * i / KNOT_ROOTS;
            double bottomRadius = KNOT_RADIUS + KNOT_SWAY * Math.sin(knotTicks * KNOT_SWAY_SPEED + i);
            Vector top = new Vector(location.getX() + Math.cos(angle) * KNOT_RADIUS * 0.5, topY,
                    location.getZ() + Math.sin(angle) * KNOT_RADIUS * 0.5);
            Vector bottom = new Vector(location.getX() + Math.cos(angle) * bottomRadius, location.getY(),
                    location.getZ() + Math.sin(angle) * bottomRadius);
            Vector tipDirection = bottom.clone().subtract(top);
            Vector outward = new Vector(Math.cos(angle), 0, Math.sin(angle));
            Transformation transformation = RootDisplayUtils.getStrandTransformation(tipDirection, outward, KNOT_WIDTH,
                    (float) tipDirection.length());
            placeMovingRoot(knotRoots, i, top.add(bottom).multiply(0.5).toLocation(world), transformation,
                    (rootLocation, rootTransformation) -> RootDisplayUtils.spawnRoot(rootLocation, rootTransformation, null));
        }
        knotTicks++;
    }

    /**
     * Stretches the root out behind the rider along the path they travel. Each time the rider has gone far enough, a
     * piece is laid that stays where it is, and the head of the root between the last piece and the rider moves with
     * them.
     *
     * @param velocity The rider's velocity this tick, which the head is drawn ahead by so it keeps up on the client.
     */
    private void extendTrail(Vector velocity) {
        World world = location.getWorld();
        Vector current = getTrailPoint();
        trail.extendTo(current);
        Vector lastTrailPoint = trail.getLastPoint();

        Vector headEnd = current.clone().add(velocity);
        Vector head = headEnd.clone().subtract(lastTrailPoint);
        if (head.lengthSquared() < 0.0025) {
            return;
        }

        Location headLocation = lastTrailPoint.clone().add(headEnd).multiply(0.5).toLocation(world);
        Transformation transformation = RootDisplayUtils.getBeamTransformation(head, trail.getCurrentThickness(),
                (float) head.length() * HEAD_OVERLAP);
        placeMovingRoot(headRoots, 0, headLocation, transformation,
                (rootLocation, rootTransformation) -> RootDisplayUtils.spawnWoodRoot(rootLocation, trail.getWood(), rootTransformation));
    }

    /**
     * Moves a root that follows the player to its place for this tick, spawning it if it does not exist yet.
     *
     * @param roots The roots it belongs to.
     * @param index The root's place in the list.
     * @param displayLocation Where the root is this tick.
     * @param transformation The root's transformation this tick.
     * @param spawner Spawns the root when it does not exist yet.
     */
    private void placeMovingRoot(List<Display> roots, int index, Location displayLocation, Transformation transformation,
            BiFunction<Location, Transformation, Display> spawner) {
        if (index < roots.size() && roots.get(index).isValid()) {
            Display root = roots.get(index);
            root.teleport(displayLocation);
            root.setInterpolationDelay(0);
            root.setInterpolationDuration(1);
            root.setTransformation(transformation);
            return;
        }

        Display root = spawner.apply(displayLocation, transformation);
        if (index < roots.size()) {
            roots.set(index, root);
        } else {
            roots.add(root);
        }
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
        gatherRoots.forEach(RootStrand::remove);
        gatherRoots.clear();
        knotRoots.forEach(Display::remove);
        knotRoots.clear();
        headRoots.forEach(Display::remove);
        headRoots.clear();
        restoreClearedBlocks();
        if (Objects.nonNull(trail)) {
            // The root reaches right up to where the ride ended, stands there a moment and then pulls back along the
            // path of the ride into the ground it rose from
            trail.finishAt(getTrailPoint());
            trail.retract(TRAIL_LINGER_DURATION, TRAIL_RETRACT_DURATION);
        }
        if (Objects.nonNull(branch)) {
            branch.body.retract(TRAIL_LINGER_DURATION, TRAIL_RETRACT_DURATION);
            branch = null;
        }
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
                + "Look up to climb high into the air or down to dive. The roots carry you for as long as you stay near the trees, "
                + "and let go once you leave the forest. Anyone you ride over is caught by the roots and held in place for a moment.\n"
                + ChatUtils.translateToColor("&fUsage: Hold Sneak (near trees, until the roots gather) > Release Sneak > Sneak (stop)");
    }

    /**
     * Represents the stages of RootRide, from the roots creeping in to the player riding them.
     */
    private enum Phase {
        GATHERING,
        GATHERED,
        RIDING
    }

    /**
     * Represents a new root rising from a tree up to the rider, before it takes over carrying them.
     */
    private static class Branch {

        private final GnarledRoot body;
        /** Where the root comes out of the ground beside its tree. */
        private final Vector start;
        private int ticks;
        /** How far along its arch the root has grown, from 0 to 1. */
        private double progress;

        private Branch(GnarledRoot body, Vector start) {
            this.body = body;
            this.start = start;
        }
    }
}
