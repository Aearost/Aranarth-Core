package com.aearost.aranarthcore.abilities.waterbending.plantbending;

import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.PlantAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class RootSnare extends PlantAbility implements AddonAbility {

    public enum Phase {CHARGING, CHARGED, SPREADING, SNARING, RECEDING}

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.RANGE)
    private double range;
    @Attribute(Attribute.DAMAGE)
    private double damage;
    @Attribute("SnareDuration")
    private long snareDuration;
    @Attribute("SpreadDuration")
    private long spreadDuration;

    private Phase phase;
    private long chargeStartTime;
    private long chargedStartTime;
    private long spreadStartTime;
    private long snareStartTime;
    private long recedeStartTime;

    private final List<RootPath> rootPaths = new ArrayList<>();
    private final Set<UUID> snaredEntities = new HashSet<>();
    private final Map<UUID, LivingEntity> snaredEntityRefs = new HashMap<>();

    private long chargeDuration;
    private long chargedTimeout;
    private int minWoodPillars;
    private int maxTargets;
    private static final int DECORATIVE_PATHS = 3;

    private static final Map<UUID, RootSnare> activeInstances = new HashMap<>();
    private static final Set<UUID> snaredPlayers = new HashSet<>();

    private final Random random = new Random();

    /**
     * A single root path from a tree trunk origin to a destination (target or open ground).
     */
    private static class RootPath {

        final List<double[]> points;
        final LivingEntity target;
        final int targetReachIndex;
        boolean targetSnared;

        RootPath(List<double[]> points, LivingEntity target, int targetReachIndex) {
            this.points = points;
            this.target = target;
            this.targetReachIndex = targetReachIndex;
            this.targetSnared = false;
        }
    }

    public RootSnare(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) {
            return;
        }

        cooldown = AbilityConfig.getLong("RootSnare.Cooldown");
        range = AbilityConfig.getDouble("RootSnare.Range");
        damage = AbilityConfig.getDouble("RootSnare.Damage");
        snareDuration = AbilityConfig.getLong("RootSnare.SnareDuration");
        spreadDuration = AbilityConfig.getLong("RootSnare.SpreadDuration");
        chargeDuration = AbilityConfig.getLong("RootSnare.ChargeDuration");
        chargedTimeout = AbilityConfig.getLong("RootSnare.ChargedTimeout");
        minWoodPillars = AbilityConfig.getInt("RootSnare.MinWoodPillars");
        maxTargets = AbilityConfig.getInt("RootSnare.MaxTargets");

        phase = Phase.CHARGING;
        chargeStartTime = System.currentTimeMillis();
        activeInstances.put(player.getUniqueId(), this);
        start();
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }
        switch (phase) {
            case CHARGING -> progressCharging();
            case CHARGED -> progressCharged();
            case SPREADING -> progressSpreading();
            case SNARING -> progressSnaring();
            case RECEDING -> progressReceding();
        }
    }

    private void progressCharging() {
        if (!player.isSneaking()) {
            remove();
            return;
        }
        long elapsed = System.currentTimeMillis() - chargeStartTime;
        spawnChargeParticles(Math.min(1.0, (double) elapsed / chargeDuration));
        if (elapsed < chargeDuration) {
            return;
        }
        if (!hasForestNearby()) {
            remove();
            return;
        }
        phase = Phase.CHARGED;
        chargedStartTime = System.currentTimeMillis();
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_GRASS_BREAK, 0.8f, 0.45f);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_GRASS_STEP, 1.0f, 0.5f);
    }

    private void progressCharged() {
        if (System.currentTimeMillis() - chargedStartTime >= chargedTimeout) {
            remove();
            return;
        }
        spawnChargeParticles(1.0);
    }

    public void onSneakRelease() {
        if (phase == Phase.CHARGING) {
            remove();
            return;
        }
        if (phase != Phase.CHARGED) {
            return;
        }
        buildRootPaths();
        phase = Phase.SPREADING;
        spreadStartTime = System.currentTimeMillis();
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_GRASS_BREAK, 1.2f, 0.35f);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_GRASS_STEP, 1.0f, 0.3f);
    }

    public void cancelFromSlotChange() {
        if (phase == Phase.CHARGING || phase == Phase.CHARGED) {
            remove();
        }
    }

    private void progressSpreading() {
        long elapsed = System.currentTimeMillis() - spreadStartTime;
        double travelFraction = Math.min(1.0, (double) elapsed / spreadDuration);

        for (RootPath path : rootPaths) {
            int frontIndex = Math.min(path.points.size() - 1,
                    (int) (travelFraction * path.points.size()));
            AranarthBendingUtils.renderRootPath(player.getWorld(), path.points, frontIndex);
            checkPathHit(path, frontIndex);
        }

        if (elapsed >= spreadDuration) {
            // Force-snare any target path whose front didn't quite trigger during tick sampling
            for (RootPath path : rootPaths) {
                if (Objects.nonNull(path.target) && !path.targetSnared) {
                    snareEntity(path.target);
                    path.targetSnared = true;
                }
            }
            phase = Phase.SNARING;
            snareStartTime = System.currentTimeMillis();
        }
    }

    private void progressSnaring() {
        for (RootPath path : rootPaths) {
            AranarthBendingUtils.renderRootPath(player.getWorld(), path.points, path.points.size() - 1);
        }
        tickSnaredMobVelocity();
        if (System.currentTimeMillis() - snareStartTime >= snareDuration) {
            phase = Phase.RECEDING;
            recedeStartTime = System.currentTimeMillis();
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_GRASS_BREAK, 0.8f, 0.6f);
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_GRASS_STEP, 0.6f, 0.65f);
        }
    }

    private void progressReceding() {
        long elapsed = System.currentTimeMillis() - recedeStartTime;
        double recedeFraction = Math.min(1.0, (double) elapsed / spreadDuration);

        // Tips retract back toward the tree origins
        for (RootPath path : rootPaths) {
            int frontIndex = Math.max(0,
                    (int) ((1.0 - recedeFraction) * path.points.size()) - 1);
            if (frontIndex > 0) {
                AranarthBendingUtils.renderRootPath(player.getWorld(), path.points, frontIndex);
            }
        }

        if (elapsed >= spreadDuration) {
            bPlayer.addCooldown(this);
            remove();
        }
    }

    private void checkPathHit(RootPath path, int frontIndex) {
        if (Objects.isNull(path.target) || path.targetSnared) {
            return;
        }
        if (!path.target.isValid() || path.target.isDead()) {
            path.targetSnared = true;
            return;
        }
        if (frontIndex >= path.targetReachIndex) {
            snareEntity(path.target);
            path.targetSnared = true;
        }
    }

    private void snareEntity(LivingEntity entity) {
        if (snaredEntities.contains(entity.getUniqueId())) {
            return;
        }
        UUID id = entity.getUniqueId();
        snaredEntities.add(id);
        snaredEntityRefs.put(id, entity);
        entity.damage(damage, player);
        if (entity instanceof Player snaredPlayer) {
            snaredPlayers.add(snaredPlayer.getUniqueId());
        }
        AranarthBendingUtils.spawnParticle(entity.getWorld(), Particle.DUST,
                entity.getLocation().add(0, 0.1, 0), 20, 0.5, 0.15, 0.5, 0, AranarthBendingUtils.ROOT_DUST);
        entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_GRASS_BREAK, 0.8f, 0.45f);
        entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_GRASS_STEP, 0.6f, 0.4f);
    }

    private void tickSnaredMobVelocity() {
        for (LivingEntity entity : snaredEntityRefs.values()) {
            if (entity.isValid() && !(entity instanceof Player)) {
                double vy = entity.getVelocity().getY();
                entity.setVelocity(new Vector(0, Math.min(0, vy), 0));
                entity.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 10, 254, false, false));
            }
        }
    }

    private void buildRootPaths() {
        List<Location> treeOrigins = findTreeOrigins();
        List<LivingEntity> targets = findGroundTargets();

        int targetCount = Math.min(targets.size(), maxTargets);
        for (int i = 0; i < targetCount; i++) {
            LivingEntity target = targets.get(i);
            Location origin = nearestOrigin(treeOrigins, target.getLocation());
            rootPaths.add(buildPath(origin, target.getLocation(), target));
        }

        for (int i = 0; i < DECORATIVE_PATHS; i++) {
            Location origin = treeOrigins.get(i % treeOrigins.size());
            double angle = (2.0 * Math.PI * i / DECORATIVE_PATHS) + (random.nextDouble() - 0.5) * 0.7;
            double dist = range * (0.65 + random.nextDouble() * 0.35);
            Location dest = origin.clone().add(Math.cos(angle) * dist, 0, Math.sin(angle) * dist);
            rootPaths.add(buildPath(origin, dest, null));
        }
    }

    private RootPath buildPath(Location origin, Location destination, LivingEntity target) {
        List<double[]> points = AranarthBendingUtils.buildRootPath(origin, destination, range);
        if (Objects.isNull(target)) {
            return new RootPath(points, null, points.size() - 1);
        }

        // The root reaches its target one step before the point level with it
        double targetDistance = Math.hypot(destination.getX() - origin.getX(), destination.getZ() - origin.getZ());
        double step = AranarthBendingUtils.getRootPathStep();
        int targetReachIndex = (int) Math.max(0, Math.ceil((targetDistance - step) / step));
        return new RootPath(points, target, Math.min(targetReachIndex, points.size() - 1));
    }

    private List<Location> findTreeOrigins() {
        List<Location> origins = new ArrayList<>();
        for (Block trunk : AranarthBendingUtils.findTreeTrunks(player.getLocation(), range)) {
            origins.add(trunk.getLocation().add(0.5, 0, 0.5));
        }

        if (origins.isEmpty()) {
            return List.of(player.getLocation());
        }
        return origins;
    }

    private List<LivingEntity> findGroundTargets() {
        List<LivingEntity> result = new ArrayList<>();
        Location center = player.getLocation();
        for (Entity entity : center.getWorld().getNearbyEntities(center, range, range, range)) {
            if (!(entity instanceof LivingEntity living) || living.equals(player)) {
                continue;
            }
            if (isNearGround(living)) {
                result.add(living);
            }
        }
        return result;
    }

    private static boolean isNearGround(LivingEntity entity) {
        Location loc = entity.getLocation();
        for (int dy = 0; dy >= -2; dy--) {
            if (entity.getWorld()
                    .getBlockAt(loc.getBlockX(), loc.getBlockY() + dy, loc.getBlockZ())
                    .getType().isSolid()) {
                return true;
            }
        }
        return false;
    }

    private static Location nearestOrigin(List<Location> origins, Location target) {
        Location nearest = origins.get(0);
        double nearestDist = nearest.distanceSquared(target);
        for (Location origin : origins) {
            double dist = origin.distanceSquared(target);
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = origin;
            }
        }
        return nearest;
    }

    private void spawnChargeParticles(double chargeFraction) {
        Location base = player.getLocation().add(0, 0.1, 0);
        World world = player.getWorld();
        int pointCount = (int) (8 * chargeFraction) + 4;
        double radius = 1.5 * (1.0 - chargeFraction * 0.8);
        for (int i = 0; i < pointCount; i++) {
            double angle = 2.0 * Math.PI * i / pointCount;
            AranarthBendingUtils.spawnParticle(world, Particle.DUST,
                    base.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius),
                    1, 0, 0, 0, 0, AranarthBendingUtils.ROOT_DUST);
        }
    }

    private boolean hasForestNearby() {
        return AranarthBendingUtils.findTreeTrunks(player.getLocation(), range).size() >= minWoodPillars;
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return activeInstances.containsKey(uuid);
    }

    public static RootSnare getActiveInstance(UUID uuid) {
        return activeInstances.get(uuid);
    }

    public static boolean isSnaredPlayer(UUID uuid) {
        return snaredPlayers.contains(uuid);
    }

    public Phase getPhase() {
        return phase;
    }

    @Override
    public void remove() {
        snaredPlayers.removeAll(snaredEntities);
        for (LivingEntity entity : snaredEntityRefs.values()) {
            if (entity.isValid() && !(entity instanceof Player)) {
                entity.removePotionEffect(PotionEffectType.SLOWNESS);
            }
        }
        snaredEntities.clear();
        snaredEntityRefs.clear();
        activeInstances.remove(player.getUniqueId());
        super.remove();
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
        return "RootSnare";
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
        return "Draw power from the roots of nearby trees, and snare any nearby enemies.\n" +
                ChatUtils.translateToColor("&fUsage: Hold Sneak (charge when nearby trees) > Sneak (release)");
    }
}
