package com.aearost.aranarthcore.abilities.waterbending.healing;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.FaeArmorUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.HealingAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.waterbending.util.WaterReturn;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static org.bukkit.attribute.Attribute.MAX_ABSORPTION;

/**
 * Channels the healing essence of water around a target as a spiraling double helix.
 * The player must first left-click a water, ice, or snow source within range to select it,
 * then hold sneak while looking at a target to begin casting.
 * The water phase (0-4 s) restores health every 0.5 s; the golden phase (4-8 s) grants
 * absorption every 0.5 s. A full cast also clears all negative effects from the target.
 * Releasing sneak early applies the cooldown and disperses the particles outward.
 */
public class HealingHelix extends HealingAbility implements AddonAbility {

    public enum Phase {WATER, GOLDEN}

    private long healInterval;
    private double heal;
    private double maxAbsorption;
    private long absorptionExpiryTicks;
    private static final double HELIX_RADIUS = 0.6;
    private double hitRadius;

    private static final Set<Material> VALID_SOURCES = Set.of(
            Material.WATER,
            Material.ICE,
            Material.PACKED_ICE,
            Material.BLUE_ICE,
            Material.SNOW,
            Material.SNOW_BLOCK,
            Material.POWDER_SNOW
    );

    private static final Set<PotionEffectType> NEGATIVE_EFFECTS = Set.of(
            PotionEffectType.BLINDNESS,
            PotionEffectType.DARKNESS,
            PotionEffectType.HUNGER,
            PotionEffectType.LEVITATION,
            PotionEffectType.MINING_FATIGUE,
            PotionEffectType.NAUSEA,
            PotionEffectType.POISON,
            PotionEffectType.SLOWNESS,
            PotionEffectType.WEAKNESS,
            PotionEffectType.WITHER,
            PotionEffectType.BAD_OMEN
    );

    private static final Particle.DustOptions GOLDEN_DUST = new Particle.DustOptions(Color.fromRGB(255, 215, 50), 1.1f);
    private static final Particle.DustOptions GOLDEN_DUST_PALE = new Particle.DustOptions(Color.fromRGB(255, 245, 130), 0.8f);

    private static final Map<UUID, HealingHelix> ACTIVE_INSTANCES = new HashMap<>();
    // Without a selected block source, the user's water bottle is used as the source instead
    private static final Map<UUID, Block> PENDING_SOURCES = new HashMap<>();
    private static final Map<UUID, BukkitRunnable> PENDING_SOURCE_TASKS = new HashMap<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.RANGE)
    private double range;
    @Attribute("WaterDuration")
    private long waterDuration;
    @Attribute("GoldenDuration")
    private long goldenDuration;

    private Phase phase;
    private LivingEntity target;
    private boolean usesBottle;
    /** The potion Fae Aranarthium's Potion-infused healing passes on once the helix is focused, or null. */
    private ItemStack infusingPotion;
    private long castStart;
    private long phaseStart;
    private long lastHealTime;
    private double absorptionGranted;

    public HealingHelix(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) {
            return;
        }

        boolean bottleSource = !PENDING_SOURCES.containsKey(player.getUniqueId());
        ItemStack potionSource = null;
        if (bottleSource && !WaterReturn.hasWaterBottle(player)) {
            // Fae Aranarthium's Potion-infused healing lets a potion stand in for the water bottle
            potionSource = FaeArmorUtils.findInfusingPotion(player, false);
            if (Objects.isNull(potionSource)) {
                return;
            }
        }
        clearPendingSource(player.getUniqueId());

        this.cooldown = AbilityConfig.getLong("HealingHelix.Cooldown");
        this.range = AbilityConfig.getDouble("HealingHelix.Range");
        this.healInterval = AbilityConfig.getLong("HealingHelix.HealInterval");
        this.heal = AbilityConfig.getDouble("HealingHelix.Heal");
        this.maxAbsorption = AbilityConfig.getDouble("HealingHelix.MaxAbsorption");
        this.absorptionExpiryTicks = AbilityConfig.getLong("HealingHelix.AbsorptionExpiryTicks");
        this.hitRadius = AbilityConfig.getDouble("HealingHelix.HitRadius");
        this.waterDuration = AbilityConfig.getLong("HealingHelix.WaterDuration");
        this.goldenDuration = AbilityConfig.getLong("HealingHelix.GoldenDuration");
        AranarthBendingUtils.calculateAttributesEarly(this);

        LivingEntity found = findTarget();
        if (Objects.isNull(found)) {
            return;
        }

        this.target = found;
        this.phase = Phase.WATER;
        this.castStart = System.currentTimeMillis();
        this.phaseStart = castStart;
        this.lastHealTime = System.currentTimeMillis();
        this.absorptionGranted = 0.0;

        if (bottleSource && Objects.isNull(potionSource)) {
            WaterReturn.emptyWaterBottle(player);
            this.usesBottle = true;
        }
        this.infusingPotion = potionSource;

        ACTIVE_INSTANCES.put(player.getUniqueId(), this);
        start();
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }

        if (!bPlayer.canBend(this)) {
            remove();
            return;
        }

        if (!target.isValid()) {
            finishWithCooldown(false);
            return;
        }

        if (!player.isSneaking()) {
            finishWithCooldown(false);
            return;
        }

        if (Objects.nonNull(infusingPotion) && FaeArmorUtils.hasInfusionFocus(castStart)) {
            FaeArmorUtils.deliverInfusedPotion(player, target, infusingPotion, false);
            infusingPotion = null;
        }

        BendingMotionUtils.playChannel(this);
        switch (phase) {
            case WATER -> progressWater();
            case GOLDEN -> progressGolden();
        }
    }

    private void progressWater() {
        long elapsed = System.currentTimeMillis() - phaseStart;
        if (elapsed >= waterDuration) {
            beginGoldenPhase();
            return;
        }

        double progress = (double) elapsed / waterDuration;
        spawnWaterParticles(0.0, progress);

        if (Math.random() < 0.08) {
            target.getWorld().playSound(target.getLocation(), Sound.BLOCK_WATER_AMBIENT, 0.2f, 0.7f);
        }

        if (System.currentTimeMillis() - lastHealTime >= healInterval) {
            applyHeal();
            lastHealTime = System.currentTimeMillis();
        }
    }

    private void beginGoldenPhase() {
        phase = Phase.GOLDEN;
        phaseStart = System.currentTimeMillis();
        lastHealTime = System.currentTimeMillis();
        player.getWorld().playSound(target.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 0.5f, 1.4f);
    }

    private void progressGolden() {
        long elapsed = System.currentTimeMillis() - phaseStart;
        if (elapsed >= goldenDuration) {
            // Fill any remaining absorption so a full cast always delivers the full amount.
            double remaining = maxAbsorption - absorptionGranted;
            if (remaining > 0) {
                grantAbsorption(remaining);
            }
            scheduleAbsorptionExpiry();
            finishWithCooldown(true);
            return;
        }

        double progress = (double) elapsed / goldenDuration;
        // Below the transformation front - golden
        // Above it - still water-coloured
        spawnGoldenParticles(progress);
        spawnWaterParticles(progress, 1.0);

        if (Math.random() < 0.08) {
            target.getWorld().playSound(target.getLocation(), Sound.BLOCK_WATER_AMBIENT, 0.2f, 0.7f);
        }

        if (absorptionGranted < maxAbsorption && System.currentTimeMillis() - lastHealTime >= healInterval) {
            grantAbsorption(1.0);
            lastHealTime = System.currentTimeMillis();
        }
    }

    private void grantAbsorption(double amount) {
        if (!target.isValid()) {
            return;
        }
        AttributeInstance attr = target.getAttribute(MAX_ABSORPTION);
        if (Objects.nonNull(attr)) {
            attr.setBaseValue(attr.getBaseValue() + amount);
        }
        target.setAbsorptionAmount(target.getAbsorptionAmount() + amount);
        absorptionGranted += amount;
    }

    private void scheduleAbsorptionExpiry() {
        if (absorptionGranted <= 0) {
            return;
        }
        LivingEntity expiryTarget = target;
        double toRemove = absorptionGranted;
        new BukkitRunnable() {
            @Override
            public void run() {
                if (expiryTarget.isValid()) {
                    AttributeInstance attr = expiryTarget.getAttribute(MAX_ABSORPTION);
                    if (Objects.nonNull(attr)) {
                        attr.setBaseValue(Math.max(0.0, attr.getBaseValue() - toRemove));
                    }
                    expiryTarget.setAbsorptionAmount(Math.max(0.0, expiryTarget.getAbsorptionAmount() - toRemove));
                }
            }
        }.runTaskLater(AranarthCore.getInstance(), FaeArmorUtils.getLastingCareTicks(player, absorptionExpiryTicks));
    }

    private void applyHeal() {
        if (!target.isValid()) {
            return;
        }
        FaeArmorUtils.heal(player, target, heal);
    }

    private void clearNegativeEffects() {
        if (!target.isValid()) {
            return;
        }
        for (PotionEffectType type : NEGATIVE_EFFECTS) {
            target.removePotionEffect(type);
        }
    }

    /**
     * Spawns the dark-blue double helix from the target's feet up to their full height.
     *
     * @param bottomFraction Fraction of height at which the visible band starts (0 = feet).
     * @param topFraction Fraction of height at which the visible band ends (1 = full height).
     */
    private void spawnWaterParticles(double bottomFraction, double topFraction) {
        if (topFraction <= bottomFraction) {
            return;
        }
        Location base = target.getLocation();
        double totalHeight = target.getHeight();
        double bandBottom = bottomFraction * totalHeight;
        double bandTop = topFraction * totalHeight;
        double bandHeight = bandTop - bandBottom;
        if (bandHeight <= 0) {
            return;
        }

        double time = System.currentTimeMillis() / 2000.0;
        int pointsPerBlock = 14;
        int totalPoints = Math.max(2, (int) (bandHeight * pointsPerBlock));
        int denom = Math.max(1, totalPoints - 1);

        for (int strand = 0; strand < 2; strand++) {
            double strandOffset = strand * Math.PI;
            for (int i = 0; i < totalPoints; i++) {
                double t = (double) i / denom;
                double y = bandBottom + t * bandHeight;
                double angle = (y / totalHeight) * 2.0 * Math.PI + strandOffset + time;
                double x = HELIX_RADIUS * Math.cos(angle);
                double z = HELIX_RADIUS * Math.sin(angle);

                Location loc = base.clone().add(x, y, z);
                Particle.DustOptions dust = (i % 3 == 0) ? AranarthBendingUtils.WATER_DUST_DARK : AranarthBendingUtils.WATER_DUST;
                AranarthBendingUtils.spawnParticle(loc.getWorld(), Particle.DUST, loc, 1, 0, 0, 0, 0, dust);

                if (Math.random() < 0.08) {
                    AranarthBendingUtils.spawnParticle(loc.getWorld(), Particle.SPLASH, loc, 1, 0.04, 0.04, 0.04, 0.01);
                }
            }
        }
    }

    /**
     * Spawns the golden double helix from the target's feet up to their full height.
     *
     * @param progress Fraction [0, 1] of the target's height transformed to golden.
     */
    private void spawnGoldenParticles(double progress) {
        if (progress <= 0) {
            return;
        }
        Location base = target.getLocation();
        double totalHeight = target.getHeight();
        double revealHeight = progress * totalHeight;

        double time = System.currentTimeMillis() / 2000.0;
        int pointsPerBlock = 14;
        int totalPoints = Math.max(2, (int) (revealHeight * pointsPerBlock));
        int denom = Math.max(1, totalPoints - 1);

        for (int strand = 0; strand < 2; strand++) {
            double strandOffset = strand * Math.PI;
            for (int i = 0; i < totalPoints; i++) {
                double t = (double) i / denom;
                double y = t * revealHeight;
                double angle = (y / totalHeight) * 2.0 * Math.PI + strandOffset + time;
                double x = HELIX_RADIUS * Math.cos(angle);
                double z = HELIX_RADIUS * Math.sin(angle);

                Location loc = base.clone().add(x, y, z);
                Particle.DustOptions dust = (i % 4 == 0) ? GOLDEN_DUST_PALE : GOLDEN_DUST;
                AranarthBendingUtils.spawnParticle(loc.getWorld(), Particle.DUST, loc, 1, 0, 0, 0, 0, dust);

                if (Math.random() < 0.06) {
                    AranarthBendingUtils.spawnParticle(loc.getWorld(), Particle.END_ROD, loc, 1, 0.04, 0.04, 0.04, 0.01);
                }
            }
        }
    }

    /**
     * Schedules a brief outward-dissipation burst after the ability ends.
     *
     * @param endPhase Phase the ability was in when it ended.
     * @param endProgress Fraction [0, 1] of the phase that was completed.
     * @param base Cloned base location of the target's feet.
     * @param totalHeight Height of the target entity.
     */
    private void scheduleDissipation(Phase endPhase, double endProgress,
            Location base, double totalHeight) {
        int[] iteration = {0};
        int maxIterations = 5;

        new BukkitRunnable() {
            @Override
            public void run() {
                if (iteration[0] >= maxIterations) {
                    cancel();
                    return;
                }

                double t = (iteration[0] + 1.0) / maxIterations;
                double radius = HELIX_RADIUS + t * 2.0;
                int count = Math.max(1, (int) (10 * (1.0 - t * 0.7)));

                Particle.DustOptions dust = (endPhase == Phase.GOLDEN) ? GOLDEN_DUST : AranarthBendingUtils.WATER_DUST;

                for (int i = 0; i < count; i++) {
                    double angle = Math.random() * 2.0 * Math.PI;
                    double yOffset = Math.random() * totalHeight * endProgress;
                    double x = radius * Math.cos(angle);
                    double z = radius * Math.sin(angle);
                    Location loc = base.clone().add(x, yOffset, z);
                    AranarthBendingUtils.spawnParticle(loc.getWorld(), Particle.DUST, loc, 1, 0.1, 0.1, 0.1, 0, dust);
                }

                if (endPhase == Phase.WATER) {
                    double angle = Math.random() * 2.0 * Math.PI;
                    double yOff = Math.random() * totalHeight * endProgress * 0.5;
                    AranarthBendingUtils.spawnParticle(base.getWorld(), Particle.SPLASH,
                            base.clone().add(radius * Math.cos(angle), yOff, radius * Math.sin(angle)),
                            2, 0.1, 0.1, 0.1, 0.04);
                }

                iteration[0]++;
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0L, 3L);
    }

    private LivingEntity findTarget() {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        LivingEntity closest = null;
        double closestDist = Double.MAX_VALUE;

        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!(entity instanceof LivingEntity living)) {
                continue;
            }
            if (entity.equals(player)) {
                continue;
            }
            if (!entity.isValid()) {
                continue;
            }

            double dist = entity.getLocation().distance(eye);
            if (dist > range) {
                continue;
            }

            if (Objects.isNull(entity.getBoundingBox().expand(hitRadius)
                    .rayTrace(eye.toVector(), direction, range))) {
                continue;
            }

            if (dist < closestDist) {
                closestDist = dist;
                closest = living;
            }
        }
        return closest;
    }

    private void finishWithCooldown(boolean completed) {
        long elapsed = System.currentTimeMillis() - phaseStart;
        long phaseDuration = (phase == Phase.WATER) ? waterDuration : goldenDuration;
        double endProgress = Math.min(1.0, (double) elapsed / phaseDuration);
        if (target.isValid()) {
            if (completed) {
                clearNegativeEffects();
            }
            // Schedule expiry for any absorption granted so far if not already scheduled
            if (!completed) {
                scheduleAbsorptionExpiry();
            }
            scheduleDissipation(phase, endProgress, target.getLocation().clone(), target.getHeight());
        }
        bPlayer.addCooldown(this);
        remove();
    }

    public void cancelFromDamage() {
        finishWithCooldown(false);
    }

    public void endWithCooldown() {
        finishWithCooldown(false);
    }

    /**
     * Attempts to register the block as the pending water or plant source for the player.
     * Must be water, ice, snow, or a plant material (if the player can plantbend).
     */
    public static void trySelectSource(Player player, Block block) {
        BendingPlayer bp = BendingPlayer.getBendingPlayer(player);
        boolean isWater = VALID_SOURCES.contains(block.getType());
        boolean isPlant = !isWater && Objects.nonNull(bp) && bp.canPlantbend()
                && AranarthBendingUtils.isPlantSource(block.getType());
        if (!isWater && !isPlant) {
            return;
        }
        if (!block.getWorld().equals(player.getWorld())) {
            return;
        }
        if (block.getLocation().distance(player.getLocation()) > AbilityConfig.getDouble("HealingHelix.SourceRange")) {
            return;
        }
        if (Objects.nonNull(bp) && bp.isOnCooldown("HealingHelix")) {
            return;
        }

        // Cancel any task from a previously-selected source.
        clearPendingSource(player.getUniqueId());

        PENDING_SOURCES.put(player.getUniqueId(), block);

        Location smokeLoc = block.getLocation().clone().add(0.5, 0.5, 0.5);
        BukkitRunnable smokeTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!PENDING_SOURCES.containsKey(player.getUniqueId())) {
                    cancel();
                    return;
                }
                AranarthBendingUtils.spawnParticle(block.getWorld(), Particle.SMOKE, smokeLoc, 4, 0, 0, 0, 0, null, true);
            }
        };
        smokeTask.runTaskTimer(AranarthCore.getInstance(), 0L, 1L);
        PENDING_SOURCE_TASKS.put(player.getUniqueId(), smokeTask);
    }

    /**
     * Clears any absorption hearts granted by HealingHelix that survived a server shutdown.
     */
    public static void cleanupOrphanedAbsorption(Player player) {
        if (player.getAbsorptionAmount() <= 0) {
            return;
        }
        if (player.hasPotionEffect(PotionEffectType.ABSORPTION)) {
            return;
        }
        AttributeInstance attr = player.getAttribute(MAX_ABSORPTION);
        if (Objects.nonNull(attr)) {
            attr.setBaseValue(0);
        }
        player.setAbsorptionAmount(0);
    }

    public static boolean hasPendingSource(UUID uuid) {
        return PENDING_SOURCES.containsKey(uuid);
    }

    public static void clearPendingSource(UUID uuid) {
        PENDING_SOURCES.remove(uuid);
        BukkitRunnable task = PENDING_SOURCE_TASKS.remove(uuid);
        if (Objects.nonNull(task)) {
            task.cancel();
        }
    }

    @Override
    public void remove() {
        // Return the water to the bottle, matching ProjectKorra's HealingWaters
        if (usesBottle) {
            usesBottle = false;
            AranarthBendingUtils.fillWaterBottle(player);
        }
        ACTIVE_INSTANCES.remove(player.getUniqueId());
        super.remove();
    }

    @Override
    public void stop() {
        if (Objects.nonNull(player)) {
            ACTIVE_INSTANCES.remove(player.getUniqueId());
        }
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.containsKey(uuid);
    }

    public static HealingHelix getActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.get(uuid);
    }

    @Override
    public boolean isSneakAbility() {
        return true;
    }

    @Override
    public boolean isHarmlessAbility() {
        return true;
    }

    @Override
    public long getCooldown() {
        return cooldown;
    }

    @Override
    public Location getLocation() {
        return Objects.nonNull(target) && target.isValid() ? target.getLocation() : player.getLocation();
    }

    @Override
    public String getName() {
        return "HealingHelix";
    }

    @Override
    public void load() {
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
        return "Cleanse a target of all of their impurities, rapidly healing their health, " +
                "providing them with additional absorption hearts, " +
                "and cleanse them of all negative status effects.\n" +
                ChatUtils.translateToColor("&fUsage: Left-click (water source, or skip with a water bottle) > Sneak (Hold at target)");
    }
}
