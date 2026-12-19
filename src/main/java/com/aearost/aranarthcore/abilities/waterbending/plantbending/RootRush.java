package com.aearost.aranarthcore.abilities.waterbending.plantbending;

import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.PlantAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.util.DamageHandler;
import com.projectkorra.projectkorra.util.TempBlock;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents RootRush, a Plant ability that charges from the nearby trees and then lashes one root per tree out of the
 * ground at once, each striking a different target.
 */
public class RootRush extends PlantAbility implements AddonAbility {

    /** Distance between the points sampled along a root's curve. */
    private static final double PATH_STEP = 0.2;
    /** Random angles tried around the target before a root bursts out right beneath it. */
    private static final int EMERGE_ATTEMPTS = 8;
    /** How far above and below the aimed spot a root looks for ground to burst out of. */
    private static final int GROUND_SEARCH_UP = 3;
    private static final int GROUND_SEARCH_DOWN = 6;
    private static final int CHARGE_PARTICLES_PER_TREE = 4;
    private static final Particle.DustOptions ROOT_DUST = new Particle.DustOptions(Color.fromRGB(89, 52, 9), 0.75f);

    /** Player UUID - their active RootRush. */
    private static final Map<UUID, RootRush> activeInstances = new HashMap<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.DAMAGE)
    private double damage;
    @Attribute(Attribute.RANGE)
    private double range;
    @Attribute("SourceRange")
    private double sourceRange;
    @Attribute(Attribute.CHARGE_DURATION)
    private long chargeDuration;

    private long chargedTimeout;
    private int minWoodPillars;
    private int maxRoots;
    private double targetAngle;
    private double emergeDistance;
    private long strikeDuration;
    private long recedeDuration;
    private double hitRadius;

    private Phase phase;
    private long chargeStartTime;
    private long chargedStartTime;
    /** The trees the roots are drawn from, nearest first, one root each. */
    private List<Block> trunks;
    private int rootsFired;
    private final List<Root> roots = new ArrayList<>();

    /**
     * Starts charging RootRush from the nearest trees, as long as the player stands in a forest. Each tree column
     * nearby gives one root, up to the maximum.
     *
     * @param player The player using the ability.
     */
    public RootRush(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) {
            return;
        }

        cooldown = AbilityConfig.getLong("RootRush.Cooldown");
        damage = AbilityConfig.getDouble("RootRush.Damage");
        range = AbilityConfig.getDouble("RootRush.Range");
        sourceRange = AbilityConfig.getDouble("RootRush.SourceRange");
        chargeDuration = AbilityConfig.getLong("RootRush.ChargeDuration");
        chargedTimeout = AbilityConfig.getLong("RootRush.ChargedTimeout");
        minWoodPillars = AbilityConfig.getInt("RootRush.MinWoodPillars");
        maxRoots = AbilityConfig.getInt("RootRush.Roots");
        targetAngle = AbilityConfig.getDouble("RootRush.TargetAngle");
        emergeDistance = AbilityConfig.getDouble("RootRush.EmergeDistance");
        strikeDuration = AbilityConfig.getLong("RootRush.StrikeDuration");
        recedeDuration = AbilityConfig.getLong("RootRush.RecedeDuration");
        hitRadius = AbilityConfig.getDouble("RootRush.HitRadius");

        Location playerLocation = player.getLocation();
        List<Block> nearbyTrunks = AranarthBendingUtils.findTreeTrunks(playerLocation, sourceRange);
        if (nearbyTrunks.size() < minWoodPillars) {
            return;
        }

        nearbyTrunks.sort(Comparator.comparingDouble(block -> block.getLocation().distanceSquared(playerLocation)));
        trunks = new ArrayList<>(nearbyTrunks.subList(0, Math.min(maxRoots, nearbyTrunks.size())));
        phase = Phase.CHARGING;
        chargeStartTime = System.currentTimeMillis();
        activeInstances.put(player.getUniqueId(), this);
        start();
    }

    /**
     * Charges the roots while the player sneaks, then moves every fired root along and ends the ability once the last
     * root has sunk back into the ground.
     */
    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline() || !player.getWorld().equals(trunks.getFirst().getWorld())) {
            remove();
            return;
        }

        switch (phase) {
            case CHARGING -> progressCharging();
            case CHARGED -> progressCharged();
            case FINISHING -> {
                // Only the roots already in the ground are left to finish
            }
        }

        roots.removeIf(this::progressRoot);
        if (phase == Phase.FINISHING && roots.isEmpty()) {
            bPlayer.addCooldown(this);
            remove();
        }
    }

    private void progressCharging() {
        if (!player.isSneaking() || !bPlayer.canBendIgnoreCooldowns(this)) {
            remove();
            return;
        }

        long elapsed = System.currentTimeMillis() - chargeStartTime;
        spawnChargeParticles(Math.min(1.0, (double) elapsed / chargeDuration));
        if (elapsed < chargeDuration) {
            return;
        }

        phase = Phase.CHARGED;
        chargedStartTime = System.currentTimeMillis();
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ROOTED_DIRT_BREAK, 1.0f, 0.5f);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_WOOD_BREAK, 0.8f, 0.5f);
    }

    private void progressCharged() {
        if (!player.isSneaking() || !bPlayer.canBendIgnoreCooldowns(this)
                || System.currentTimeMillis() - chargedStartTime >= chargedTimeout) {
            stopFiring();
            return;
        }

        spawnChargeParticles(1.0);
    }

    /**
     * Fires one root from each sourced tree at a different target near the crosshair, all at once, which spends the
     * charge. When no target is in sight, a single root strikes the targeted spot instead.
     */
    public void onLeftClick() {
        if (phase != Phase.CHARGED) {
            return;
        }

        double reach = range + sourceRange;
        List<Block> freeTrunks = new ArrayList<>(trunks);
        for (LivingEntity target : findTargets(reach)) {
            Block trunk = takeTrunkInRange(freeTrunks, target.getLocation());
            if (Objects.nonNull(trunk)) {
                fireRoot(trunk, target, target.getLocation());
            }
            if (freeTrunks.isEmpty()) {
                break;
            }
        }

        if (rootsFired == 0) {
            Location aimLocation = GeneralMethods.getTargetedLocation(player, reach);
            Block trunk = takeTrunkInRange(freeTrunks, aimLocation);
            if (Objects.nonNull(trunk)) {
                fireRoot(trunk, null, aimLocation);
            }
        }

        if (rootsFired > 0) {
            phase = Phase.FINISHING;
        }
    }

    /**
     * Finds the entities a strike can hit, ordered from the one closest to the crosshair outwards. The entity the
     * player is aiming at always comes first, then any others within the target angle that the player can see.
     *
     * @param reach How far from the player a target can be.
     * @return The targets, closest to the crosshair first.
     */
    private List<LivingEntity> findTargets(double reach) {
        Location eye = player.getEyeLocation();
        Vector look = eye.getDirection().normalize();
        double minDot = Math.cos(Math.toRadians(targetAngle));
        Map<LivingEntity, Double> dotByTarget = new HashMap<>();

        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(eye, reach)) {
            if (!(entity instanceof LivingEntity living) || living instanceof ArmorStand || !canHit(living)) {
                continue;
            }

            Vector toTarget = living.getEyeLocation().toVector().subtract(eye.toVector());
            if (toTarget.lengthSquared() < 0.01) {
                continue;
            }
            double dot = toTarget.normalize().dot(look);
            if (dot >= minDot && player.hasLineOfSight(living)) {
                dotByTarget.put(living, dot);
            }
        }

        Entity aimed = GeneralMethods.getTargetedEntity(player, reach);
        if (aimed instanceof LivingEntity living && !(living instanceof ArmorStand) && canHit(living)) {
            dotByTarget.put(living, Double.MAX_VALUE);
        }

        List<LivingEntity> targets = new ArrayList<>(dotByTarget.keySet());
        targets.sort(Comparator.comparingDouble((LivingEntity living) -> dotByTarget.get(living)).reversed());
        return targets;
    }

    /**
     * Takes the nearest unused tree that is within range of the location.
     *
     * @param freeTrunks The trees that have not fired a root yet. The chosen tree is removed from it.
     * @param location The location the root will strike.
     * @return The tree, or null if no unused tree is within range.
     */
    private Block takeTrunkInRange(List<Block> freeTrunks, Location location) {
        Block nearest = null;
        double nearestDistance = range * range;
        for (Block trunk : freeTrunks) {
            double distance = trunk.getLocation().add(0.5, 0, 0.5).distanceSquared(location);
            if (distance <= nearestDistance) {
                nearest = trunk;
                nearestDistance = distance;
            }
        }

        if (Objects.nonNull(nearest)) {
            freeTrunks.remove(nearest);
        }
        return nearest;
    }

    private void fireRoot(Block trunk, LivingEntity target, Location aimLocation) {
        Location base = findEmergeLocation(aimLocation);
        if (Objects.isNull(base)) {
            return;
        }

        roots.add(new Root(base, target, aimLocation, getRootMaterial(trunk.getType()).createBlockData()));
        rootsFired++;
        World world = base.getWorld();
        world.playSound(base, Sound.BLOCK_ROOTED_DIRT_BREAK, 1.0f, 0.8f);
        world.playSound(base, Sound.BLOCK_WOOD_PLACE, 0.8f, 0.6f);
        spawnDirt(base, 16);
    }

    /**
     * Stops the player from firing any more roots, ending the ability without a cooldown if none were fired.
     */
    public void cancelFromSlotChange() {
        if (phase == Phase.CHARGING) {
            remove();
        } else if (phase == Phase.CHARGED) {
            stopFiring();
        }
    }

    private void stopFiring() {
        if (rootsFired == 0) {
            remove();
            return;
        }

        phase = Phase.FINISHING;
    }

    /**
     * Advances a root by one tick, growing it towards its target or sinking it back into the ground.
     *
     * @param root The root.
     * @return True if the root has fully sunk back into the ground.
     */
    private boolean progressRoot(Root root) {
        if (root.receding) {
            return progressReceding(root);
        }

        double fraction = Math.min(1.0, (double) (System.currentTimeMillis() - root.phaseStartTime) / strikeDuration);
        Location end = getStrikePoint(root);
        Location control = root.base.clone().add(0, Math.max(2.0, root.base.distance(end) * 0.5), 0);
        double length = estimateLength(root.base, control, end);
        double stepT = Math.min(1.0, PATH_STEP / Math.max(length, PATH_STEP));

        spawnDirt(root.base, 3);
        while (root.progress < fraction) {
            root.progress = Math.min(fraction, root.progress + stepT);
            Location point = getCurvePoint(root.base, control, end, root.progress);
            if (strikeNearby(root, point)) {
                startReceding(root);
                return false;
            }

            Block block = point.getBlock();
            if (!root.blocks.isEmpty() && block.equals(root.blocks.getLast().getBlock())) {
                continue;
            }

            // Roots stop against solid terrain instead of pushing through it
            if (!TempBlock.isTempBlock(block) && block.getType().isSolid()) {
                startReceding(root);
                return false;
            }
            if (canGrowInto(block)) {
                root.blocks.add(new TempBlock(block, root.data, this));
                if (ThreadLocalRandom.current().nextInt(3) == 0) {
                    block.getWorld().playSound(block.getLocation(), Sound.BLOCK_WOOD_STEP, 0.4f, 0.7f);
                }
            }
        }

        if (fraction >= 1.0) {
            startReceding(root);
        }
        return false;
    }

    private boolean progressReceding(Root root) {
        long elapsed = System.currentTimeMillis() - root.phaseStartTime;
        int targetRemoved = (int) Math.ceil((double) elapsed / recedeDuration * root.startingBlocks);

        // The tip sinks first, so the root pulls back into the ground it came from
        while (root.removed < targetRemoved && !root.blocks.isEmpty()) {
            TempBlock tempBlock = root.blocks.removeLast();
            revertRootBlock(tempBlock);
            root.removed++;
        }

        spawnDirt(root.base, 2);
        return root.blocks.isEmpty() && elapsed >= recedeDuration;
    }

    private void startReceding(Root root) {
        root.receding = true;
        root.phaseStartTime = System.currentTimeMillis();
        root.startingBlocks = root.blocks.size();
        root.removed = 0;
        root.base.getWorld().playSound(root.base, Sound.BLOCK_ROOTED_DIRT_PLACE, 0.8f, 0.9f);
    }

    /**
     * Damages the entity the root touches at the given point. A root fired at a target only strikes that target, so
     * that every root of a strike hits its own foe; a root fired at a spot strikes the first entity it touches.
     *
     * @param root The root.
     * @param point The point the root has reached.
     * @return True if an entity was struck.
     */
    private boolean strikeNearby(Root root, Location point) {
        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(point, hitRadius)) {
            if (!(entity instanceof LivingEntity living) || living instanceof ArmorStand || !canHit(living)) {
                continue;
            }
            if (Objects.nonNull(root.target) && !root.target.equals(living)) {
                continue;
            }

            DamageHandler.damageEntity(living, damage, this);
            World world = point.getWorld();
            world.playSound(point, Sound.BLOCK_WOOD_BREAK, 1.0f, 0.8f);
            world.playSound(point, Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.6f, 0.7f);
            AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, point, 10, 0.25, 0.25, 0.25, 0, root.data);
            return true;
        }
        return false;
    }

    private boolean canHit(LivingEntity living) {
        if (living.getUniqueId().equals(player.getUniqueId())) {
            return false;
        }
        return !(living instanceof Player targetPlayer) || DominionUtils.canAttackPlayer(player, targetPlayer);
    }

    /**
     * Provides where a root is aiming this tick: the middle of a living target that is still close by, otherwise the
     * spot it was fired at.
     *
     * @param root The root.
     * @return The point the root grows towards.
     */
    private Location getStrikePoint(Root root) {
        if (Objects.isNull(root.target) || !root.target.isValid() || !root.target.getWorld().equals(root.base.getWorld())) {
            return root.aimLocation;
        }

        Location targetCenter = root.target.getLocation().add(0, root.target.getHeight() * 0.5, 0);
        // A target that teleported or was flung far away is no longer followed
        double maxFollowDistance = emergeDistance * 2 + 3;
        if (targetCenter.distanceSquared(root.base) > maxFollowDistance * maxFollowDistance) {
            return root.aimLocation;
        }
        return targetCenter;
    }

    /**
     * Finds open ground around the aimed spot for a root to burst out of, at a random angle about the emerge distance
     * away, falling back to the ground right beneath the spot.
     *
     * @param aimLocation The spot the root is fired at.
     * @return The center of the block the root bursts out into, or null if there is no ground nearby.
     */
    private Location findEmergeLocation(Location aimLocation) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < EMERGE_ATTEMPTS; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = emergeDistance + (random.nextDouble() - 0.5) * 2;
            Location candidate = aimLocation.clone().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
            Location ground = findGround(candidate);
            if (Objects.nonNull(ground)) {
                return ground;
            }
        }
        return findGround(aimLocation);
    }

    /**
     * Finds the first open block resting on solid ground in the column of the given location.
     *
     * @param location The location whose column is searched.
     * @return The center of the open block, or null if the column has no usable ground.
     */
    private Location findGround(Location location) {
        World world = location.getWorld();
        int x = location.getBlockX();
        int z = location.getBlockZ();
        int startY = location.getBlockY() + GROUND_SEARCH_UP;
        for (int y = startY; y >= startY - GROUND_SEARCH_UP - GROUND_SEARCH_DOWN; y--) {
            Block ground = world.getBlockAt(x, y, z);
            Block above = ground.getRelative(0, 1, 0);
            if (!ground.getType().isSolid() || TempBlock.isTempBlock(ground) || !canGrowInto(above)) {
                continue;
            }

            Location emergeLocation = above.getLocation().add(0.5, 0, 0.5);
            if (GeneralMethods.isRegionProtectedFromBuild(this, emergeLocation)) {
                return null;
            }
            return emergeLocation;
        }
        return null;
    }

    private boolean canGrowInto(Block block) {
        return block.isReplaceable() && !block.isLiquid() && !TempBlock.isTempBlock(block);
    }

    private void revertRootBlock(TempBlock tempBlock) {
        // A block placed over the root removes the TempBlock, and must not be overwritten by what the root replaced
        if (!tempBlock.isReverted() && TempBlock.isTempBlock(tempBlock.getBlock())) {
            tempBlock.revertBlock();
        }
    }

    /**
     * Provides a point on the quadratic curve that bends a root up out of the ground and over to its target.
     *
     * @param start The ground the root comes out of.
     * @param control The point the curve is pulled towards, above the ground.
     * @param end The point the root strikes.
     * @param t How far along the curve the point is, from 0 to 1.
     * @return The point on the curve.
     */
    private static Location getCurvePoint(Location start, Location control, Location end, double t) {
        double inverse = 1 - t;
        Vector point = start.toVector().multiply(inverse * inverse)
                .add(control.toVector().multiply(2 * inverse * t))
                .add(end.toVector().multiply(t * t));
        return point.toLocation(start.getWorld());
    }

    private static double estimateLength(Location start, Location control, Location end) {
        return (start.distance(control) + control.distance(end) + start.distance(end)) / 2;
    }

    private void spawnDirt(Location base, int count) {
        BlockData groundData = base.clone().subtract(0, 1, 0).getBlock().getBlockData();
        AranarthBendingUtils.spawnParticle(base.getWorld(), Particle.BLOCK, base.clone().add(0, 0.1, 0), count, 0.3, 0.1, 0.3, 0, groundData);
    }

    /**
     * Draws roots creeping from the base of every sourced tree towards the player as the charge builds, showing how
     * many roots the strike will have.
     *
     * @param chargeFraction How far the charge has progressed, from 0 to 1.
     */
    private void spawnChargeParticles(double chargeFraction) {
        Location to = player.getLocation().add(0, 0.1, 0);
        for (Block trunk : trunks) {
            Location from = trunk.getLocation().add(0.5, 0.1, 0.5);
            Vector path = to.toVector().subtract(from.toVector());
            for (int i = 0; i < CHARGE_PARTICLES_PER_TREE; i++) {
                double along = ThreadLocalRandom.current().nextDouble() * chargeFraction;
                Location point = from.clone().add(path.clone().multiply(along));
                AranarthBendingUtils.spawnParticle(player.getWorld(), Particle.DUST, point, 1, 0.1, 0.05, 0.1, 0, ROOT_DUST);
            }
        }
    }

    /**
     * Provides the wood block of the tree's own type, so that a root has bark on every side.
     *
     * @param trunkType The material of the sourced trunk.
     * @return The matching wood block, or the trunk's own material when it is already wood.
     */
    private static Material getRootMaterial(Material trunkType) {
        String name = trunkType.name();
        if (!name.endsWith("_LOG")) {
            return trunkType;
        }

        Material wood = Material.matchMaterial(name.substring(0, name.length() - "_LOG".length()) + "_WOOD");
        return Objects.nonNull(wood) ? wood : trunkType;
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return activeInstances.containsKey(uuid);
    }

    public static RootRush getActiveInstance(UUID uuid) {
        return activeInstances.get(uuid);
    }

    /**
     * Sinks every root instantly and unregisters the instance.
     */
    @Override
    public void remove() {
        super.remove();
        for (Root root : roots) {
            root.blocks.forEach(this::revertRootBlock);
            root.blocks.clear();
        }
        roots.clear();
        activeInstances.remove(player.getUniqueId());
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
    public String getName() {
        return "RootRush";
    }

    @Override
    public Location getLocation() {
        return player.getLocation();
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
        return "Draw on the roots of a forest's floor, and lash them out of the ground all at once, each tree striking a " +
                "different foe before its root sinks back into the earth. The more trees around you, the more foes you hit, up to three.\n" +
                ChatUtils.translateToColor("&fUsage: Hold Sneak (near trees, until charged) > Left-click");
    }

    /**
     * Represents the stages of RootRush, from charging at the tree to the last fired root sinking back down.
     */
    private enum Phase {
        CHARGING,
        CHARGED,
        FINISHING
    }

    /**
     * Represents a single root lashing out of the ground at a target or spot, then sinking back into it.
     */
    private static class Root {

        private final Location base;
        private final LivingEntity target;
        private final Location aimLocation;
        /** The wood of the tree the root was drawn from. */
        private final BlockData data;
        private final List<TempBlock> blocks = new ArrayList<>();
        private long phaseStartTime;
        private double progress;
        private boolean receding;
        private int startingBlocks;
        private int removed;

        private Root(Location base, LivingEntity target, Location aimLocation, BlockData data) {
            this.base = base;
            this.target = target;
            this.aimLocation = aimLocation;
            this.data = data;
            this.phaseStartTime = System.currentTimeMillis();
        }
    }
}
