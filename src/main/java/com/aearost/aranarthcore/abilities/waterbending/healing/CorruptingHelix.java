package com.aearost.aranarthcore.abilities.waterbending.healing;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.FaeArmorUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.HealingAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.waterbending.util.WaterReturn;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class CorruptingHelix extends HealingAbility implements AddonAbility {

    public enum Phase {WATER, PURPLE}

    private long slownessInterval;
    private long damageInterval;
    @Attribute(Attribute.DAMAGE)
    private double damage;
    private int maxSlowness;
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

    private static final Particle.DustOptions PURPLE_DUST = new Particle.DustOptions(Color.fromRGB(120, 30, 175), 1.2f);
    private static final Particle.DustOptions PURPLE_DUST_PALE = new Particle.DustOptions(Color.fromRGB(160, 90, 220), 1.0f);

    private static final Map<UUID, CorruptingHelix> ACTIVE_INSTANCES = new HashMap<>();
    // Without a selected block source, the user's water bottle is used as the source instead
    private static final Map<UUID, Block> PENDING_SOURCES = new HashMap<>();
    private static final Map<UUID, BukkitRunnable> PENDING_SOURCE_TASKS = new HashMap<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.RANGE)
    private double range;
    @Attribute("WaterDuration")
    private long waterDuration;
    @Attribute("PurpleDuration")
    private long purpleDuration;

    private Phase phase;
    private LivingEntity target;
    private boolean usesBottle;
    /** The potion Fae Aranarthium's Potion-infused healing passes on once the helix is focused, or null. */
    private ItemStack infusingPotion;
    /** Whether the helix was focused long enough, so the infusing potion is passed on once the stun wears off. */
    private boolean isInfusionEarned;
    private long castStart;
    private long phaseStart;
    private long lastSlownessTime;
    private long lastDamageTime;
    private int slownessLevel;
    private boolean decayStarted;
    private boolean blindnessApplied;
    private boolean rootApplied;

    public CorruptingHelix(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) {
            return;
        }

        boolean bottleSource = !PENDING_SOURCES.containsKey(player.getUniqueId());
        ItemStack potionSource = null;
        if (bottleSource && !WaterReturn.hasWaterBottle(player)) {
            // Fae Aranarthium's Potion-infused healing lets a potion stand in for the water bottle
            potionSource = FaeArmorUtils.findInfusingPotion(player, true);
            if (Objects.isNull(potionSource)) {
                return;
            }
        }
        clearPendingSource(player.getUniqueId());

        this.cooldown = AbilityConfig.getLong("CorruptingHelix.Cooldown");
        this.range = AbilityConfig.getDouble("CorruptingHelix.Range");
        this.slownessInterval = AbilityConfig.getLong("CorruptingHelix.SlownessInterval");
        this.damageInterval = AbilityConfig.getLong("CorruptingHelix.DamageInterval");
        this.damage = AbilityConfig.getDouble("CorruptingHelix.Damage");
        this.maxSlowness = AbilityConfig.getInt("CorruptingHelix.MaxSlowness");
        this.hitRadius = AbilityConfig.getDouble("CorruptingHelix.HitRadius");
        this.waterDuration = AbilityConfig.getLong("CorruptingHelix.WaterDuration");
        this.purpleDuration = AbilityConfig.getLong("CorruptingHelix.CorruptedDuration");
        AranarthBendingUtils.calculateAttributesEarly(this);

        LivingEntity found = findTarget();
        if (Objects.isNull(found)) {
            return;
        }

        this.target = found;
        this.phase = Phase.WATER;
        this.castStart = System.currentTimeMillis();
        this.phaseStart = castStart;
        this.lastSlownessTime = System.currentTimeMillis();
        this.lastDamageTime = System.currentTimeMillis();
        this.slownessLevel = 0;
        this.decayStarted = false;
        this.blindnessApplied = false;
        this.rootApplied = false;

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

        if (Objects.nonNull(infusingPotion) && !isInfusionEarned && FaeArmorUtils.hasInfusionFocus(castStart)) {
            isInfusionEarned = true;
        }

        BendingMotionUtils.playChannel(this);
        switch (phase) {
            case WATER -> progressWater();
            case PURPLE -> progressPurple();
        }
    }

    private void progressWater() {
        long elapsed = System.currentTimeMillis() - phaseStart;
        if (elapsed >= waterDuration) {
            beginPurplePhase();
            return;
        }

        double progress = (double) elapsed / waterDuration;
        spawnWaterParticles(0.0, progress);

        if (Math.random() < 0.08) {
            target.getWorld().playSound(target.getLocation(), Sound.BLOCK_WATER_AMBIENT, 0.2f, 0.7f);
        }

        if (!blindnessApplied && elapsed >= 1000L) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 160, 0, false, true, true), true);
            blindnessApplied = true;
        }

        if (!rootApplied && elapsed >= 2000L) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 127, false, true, true), true);
            slownessLevel = maxSlowness;
            rootApplied = true;
        }

        if (!rootApplied && slownessLevel < maxSlowness
                && System.currentTimeMillis() - lastSlownessTime >= slownessInterval) {
            applySlownessTick();
            lastSlownessTime = System.currentTimeMillis();
        }
    }

    private void beginPurplePhase() {
        // Guarantee Slowness IV is active before the purple phase begins
        if (slownessLevel < maxSlowness) {
            slownessLevel = maxSlowness;
            if (target.isValid()) {
                target.addPotionEffect(new PotionEffect(
                        PotionEffectType.SLOWNESS, 40, slownessLevel - 1, false, true, true), true);
            }
        }
        phase = Phase.PURPLE;
        phaseStart = System.currentTimeMillis();
        lastDamageTime = System.currentTimeMillis();
        player.getWorld().playSound(target.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 0.5f, 0.6f);
    }

    private void progressPurple() {
        long elapsed = System.currentTimeMillis() - phaseStart;
        if (elapsed >= purpleDuration) {
            finishWithCooldown(true);
            return;
        }

        double progress = (double) elapsed / purpleDuration;
        spawnPurpleParticles(progress);
        spawnWaterParticles(progress, 1.0);

        if (Math.random() < 0.08) {
            target.getWorld().playSound(target.getLocation(), Sound.BLOCK_WATER_AMBIENT, 0.2f, 0.7f);
        }

        // Keep the target fully immobilized throughout the purple phase
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 127, false, true, true), true);

        if (System.currentTimeMillis() - lastDamageTime >= damageInterval) {
            applyDamageTick();
            lastDamageTime = System.currentTimeMillis();
        }
    }

    private void applySlownessTick() {
        if (!target.isValid()) {
            return;
        }
        slownessLevel++;
        target.addPotionEffect(new PotionEffect(
                PotionEffectType.SLOWNESS, 40, slownessLevel - 1, false, true, true), true);
    }

    /**
     * Deals one damage tick directly to the target's health, bypassing all protections.
     */
    private void applyDamageTick() {
        if (!target.isValid()) {
            finishWithCooldown(false);
            return;
        }
        target.setHealth(Math.max(0.0, target.getHealth() - damage));
        player.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_HURT, 0.4f, 1.2f);
    }

    /**
     * Schedules a per-second staircase decay of the Slowness effect applied to the target.
     * If the ability ended during the purple phase, the stun is removed immediately and
     * decay begins from the maximum water-phase level (Slowness IV).
     *
     * @return How many seconds the decay lasts, 0 if none was started.
     */
    private int scheduleSlownessDecay() {
        if (decayStarted || Objects.isNull(target) || Objects.isNull(phase) || !target.isValid()) {
            return 0;
        }

        target.removePotionEffect(PotionEffectType.BLINDNESS);
        int startLevel;
        if (phase == Phase.PURPLE) {
            target.removePotionEffect(PotionEffectType.SLOWNESS);
            startLevel = maxSlowness;
        } else {
            startLevel = slownessLevel;
        }

        if (startLevel <= 0) {
            return 0;
        }

        decayStarted = true;
        new SlownessDecayRunnable(target, startLevel).runTaskTimer(AranarthCore.getInstance(), 20L, 20L);
        return startLevel;
    }

    /**
     * Passes the Potion-infused potion on once the Slowness decay has ended, as the decay would otherwise clear a
     * passed-on Slowness or Blindness straight away.
     *
     * @param decaySeconds How many seconds the decay lasts.
     */
    private void scheduleInfusedPotion(int decaySeconds) {
        Player caster = player;
        LivingEntity infusedTarget = target;
        ItemStack potion = infusingPotion;
        infusingPotion = null;
        isInfusionEarned = false;
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(),
                () -> FaeArmorUtils.deliverInfusedPotion(caster, infusedTarget, potion, true), decaySeconds * 20L + 1);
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
     * Spawns the bold purple double helix from the target's feet up to their full height.
     *
     * @param progress Fraction [0, 1] of the target's height transformed to purple.
     */
    private void spawnPurpleParticles(double progress) {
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
                Particle.DustOptions dust = (i % 4 == 0) ? PURPLE_DUST_PALE : PURPLE_DUST;
                AranarthBendingUtils.spawnParticle(loc.getWorld(), Particle.DUST, loc, 1, 0, 0, 0, 0, dust);

                if (Math.random() < 0.06) {
                    AranarthBendingUtils.spawnParticle(loc.getWorld(), Particle.WITCH, loc, 1, 0.04, 0.04, 0.04, 0);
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

                Particle.DustOptions dust = (endPhase == Phase.PURPLE) ? PURPLE_DUST : AranarthBendingUtils.WATER_DUST;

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
        boolean inArena = player.getWorld().getName().startsWith("arena");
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

            if (!inArena && entity instanceof Player targetPlayer && !DominionUtils.canAttackPlayer(player, targetPlayer)) {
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
        long phaseDuration = (phase == Phase.WATER) ? waterDuration : purpleDuration;
        double endProgress = Math.min(1.0, (double) elapsed / phaseDuration);
        if (target.isValid()) {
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
        if (block.getLocation().distance(player.getLocation()) > AbilityConfig.getDouble("CorruptingHelix.SourceRange")) {
            return;
        }
        if (Objects.nonNull(bp) && bp.isOnCooldown("CorruptingHelix")) {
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
        int decaySeconds = scheduleSlownessDecay();
        if (isInfusionEarned) {
            scheduleInfusedPotion(decaySeconds);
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

    public static CorruptingHelix getActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.get(uuid);
    }

    public Phase getPhase() {
        return phase;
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
        return Objects.nonNull(target) && target.isValid() ? target.getLocation() : player.getLocation();
    }

    @Override
    public String getName() {
        return "CorruptingHelix";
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
        return "Channel a dark form of spiritual waterbending, and corrupt the soul of a target, " +
                "applying an increasing slow to a full stop, and draining the target's health.\n" +
                ChatUtils.translateToColor("&fUsage: Left-click (water source, or skip with a water bottle) > Sneak (Hold at target)");
    }

    private static final class SlownessDecayRunnable extends BukkitRunnable {

        private final LivingEntity target;
        private int level;

        private SlownessDecayRunnable(LivingEntity target, int startLevel) {
            this.target = target;
            this.level = startLevel;
        }

        @Override
        public void run() {
            level--;
            if (level <= 0 || !target.isValid()) {
                target.removePotionEffect(PotionEffectType.SLOWNESS);
                cancel();
                return;
            }
            target.removePotionEffect(PotionEffectType.SLOWNESS);
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.SLOWNESS,
                    level * 20,
                    level - 1,
                    false, true, true));
        }
    }
}
