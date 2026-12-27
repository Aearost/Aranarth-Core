package com.aearost.aranarthcore.abilities.waterbending.healing;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.FaeArmorUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.HealingAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.waterbending.util.WaterReturn;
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
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class MendingWaters extends HealingAbility implements AddonAbility {

    public enum Phase {CHARGING, READY}

    private long chargeDuration;
    private long shotCooldown;
    private double speed;
    private static final double STEP = 0.25;
    private double hitRadius;
    private double baseHeal; // 1 heart = 2 HP

    private static final double[] RANK_MULTIPLIERS = {
            1.0, 1.05, 1.15, 1.3, 1.5, 1.75, 2.0, 2.25, 2.5
    };

    private static final Particle.DustOptions AQUA_DUST =
            new Particle.DustOptions(Color.fromRGB(72, 209, 204), 1.1f);
    private static final Particle.DustOptions AQUA_DUST_BRIGHT =
            new Particle.DustOptions(Color.fromRGB(140, 235, 225), 0.9f);

    private static final Set<Material> VALID_SOURCES = Set.of(
            Material.WATER,
            Material.ICE,
            Material.PACKED_ICE,
            Material.BLUE_ICE,
            Material.SNOW,
            Material.SNOW_BLOCK,
            Material.POWDER_SNOW
    );

    private static final Map<UUID, MendingWaters> ACTIVE_INSTANCES = new HashMap<>();
    // Without a selected block source, the user's water bottle is used as the source instead
    private static final Map<UUID, Block> PENDING_SOURCES = new HashMap<>();
    private static final Map<UUID, BukkitRunnable> PENDING_SOURCE_TASKS = new HashMap<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.RANGE)
    private double range;
    @Attribute("MaxShots")
    private int maxShots;

    private Phase phase;
    private long chargeStart;
    private int shotsRemaining;
    private long lastShotTime;
    private double healAmount;
    private boolean usesBottle;
    /** The potion Fae Aranarthium's Potion-infused healing passes on to the first entity hit, or null. */
    private ItemStack infusingPotion;
    private final List<WaterShot> shots = new ArrayList<>();

    /**
     * A single in-flight water projectile.
     */
    private static final class WaterShot {

        Location location;
        double distanceTraveled;

        WaterShot(Location origin) {
            this.location = origin.clone();
            this.distanceTraveled = 0.0;
        }
    }

    public MendingWaters(Player player) {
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

        this.cooldown = AbilityConfig.getLong("MendingWaters.Cooldown");
        this.range = AbilityConfig.getDouble("MendingWaters.Range");
        this.maxShots = AbilityConfig.getInt("MendingWaters.Shots");
        this.chargeDuration = AbilityConfig.getLong("MendingWaters.ChargeDuration");
        this.shotCooldown = AbilityConfig.getLong("MendingWaters.ShotCooldown");
        this.speed = AbilityConfig.getDouble("MendingWaters.Speed");
        this.hitRadius = AbilityConfig.getDouble("MendingWaters.HitRadius");
        this.baseHeal = AbilityConfig.getDouble("MendingWaters.BaseHeal");
        this.phase = Phase.CHARGING;
        this.chargeStart = System.currentTimeMillis();
        this.shotsRemaining = this.maxShots;
        this.lastShotTime = 0L;
        this.healAmount = computeHealAmount();

        if (bottleSource && Objects.isNull(potionSource)) {
            WaterReturn.emptyWaterBottle(player);
            this.usesBottle = true;
        }
        this.infusingPotion = potionSource;

        ACTIVE_INSTANCES.put(player.getUniqueId(), this);
        start();
    }

    /**
     * Returns the per-hit heal amount for this cast, scaled by the user's rank outside of the arena.
     */
    private double computeHealAmount() {
        // Every rank heals the same in the arena so fights stay even
        if (player.getWorld().getName().equalsIgnoreCase("arena")) {
            return baseHeal;
        }

        AranarthPlayer ap = AranarthUtils.getAranarthPlayers().get(player.getUniqueId());
        int rank = (Objects.nonNull(ap)) ? ap.getRank() : 0;
        return baseHeal * RANK_MULTIPLIERS[Math.min(rank, RANK_MULTIPLIERS.length - 1)];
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

        switch (phase) {
            case CHARGING -> progressCharging();
            case READY -> progressReady();
        }

        progressShots();

        if (shotsRemaining <= 0 && shots.isEmpty()) {
            bPlayer.addCooldown(this);
            remove();
        }
    }

    private void progressCharging() {
        if (!player.isSneaking()) {
            bPlayer.addCooldown(this);
            remove();
            return;
        }

        spawnHandParticles(false);

        if (System.currentTimeMillis() - chargeStart >= chargeDuration) {
            phase = Phase.READY;
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_WATER_AMBIENT, 0.6f, 1.3f);
        }
    }

    private void progressReady() {
        if (shotsRemaining > 0) {
            spawnHandParticles(true);
        }
    }

    private void progressShots() {
        Vector lookDir = player.getEyeLocation().getDirection().normalize();

        for (int i = shots.size() - 1; i >= 0; i--) {
            WaterShot shot = shots.get(i);
            boolean remove = false;
            LivingEntity hitEntity = null;
            Location hitPos = null;

            double remaining = speed;
            while (remaining > 0 && !remove) {
                double step = Math.min(STEP, remaining);
                shot.location.add(lookDir.clone().multiply(step));
                shot.distanceTraveled += step;
                remaining -= step;

                double fraction = Math.min(shot.distanceTraveled / range, 1.0);

                spawnShotParticle(shot.location, fraction);

                if (shot.distanceTraveled > range) {
                    remove = true;
                    break;
                }

                if (shot.location.getBlock().getType().isSolid()
                        && !shot.location.getBlock().isPassable()) {
                    remove = true;
                    break;
                }

                for (Entity entity : shot.location.getWorld().getNearbyEntities(
                        shot.location, hitRadius, hitRadius, hitRadius)) {
                    if (!(entity instanceof LivingEntity living)) {
                        continue;
                    }
                    if (entity.equals(player)) {
                        continue;
                    }
                    hitEntity = living;
                    hitPos = shot.location.clone();
                    remove = true;
                    break;
                }
            }

            if (Objects.nonNull(hitEntity)) {
                applyHealingHit(hitEntity, hitPos);
            }
            if (remove) {
                shots.remove(i);
            }
        }
    }

    /**
     * Heals the struck entity up to its maximum health, then returns half the total heal to the user.
     *
     * @param target The entity that was struck.
     * @param hitPos The world position of the collision.
     */
    private void applyHealingHit(LivingEntity target, Location hitPos) {
        FaeArmorUtils.heal(player, target, healAmount);
        FaeArmorUtils.heal(player, player, healAmount / 2.0);
        if (Objects.nonNull(infusingPotion)) {
            FaeArmorUtils.deliverInfusedPotion(player, target, infusingPotion, false);
            infusingPotion = null;
        }

        AranarthBendingUtils.spawnParticle(hitPos.getWorld(), Particle.DUST, hitPos, 12, 0.25, 0.25, 0.25, 0, AQUA_DUST_BRIGHT);
        Location heartPos = target.getLocation().clone().add(0, target.getEyeHeight() * 0.5, 0);
        AranarthBendingUtils.spawnParticle(heartPos.getWorld(), Particle.HEART, heartPos, 3, 0.2, 0.3, 0.2, 0);
        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 0.5f, 1.8f);
    }

    /**
     * Spawns particles at the user's right hand.
     *
     * @param ready {@code true} once the charge is complete and shots can be fired.
     */
    private void spawnHandParticles(boolean ready) {
        Location hand = GeneralMethods.getRightSide(player.getLocation(), 0.55)
                .add(0, player.getEyeHeight() - 0.5, 0);

        if (ready) {
            double time = System.currentTimeMillis() / 800.0;
            for (int i = 0; i < 4; i++) {
                double angle = time + (i * Math.PI / 2.0);
                Location p = hand.clone().add(0.22 * Math.cos(angle), 0.0, 0.22 * Math.sin(angle));
                Particle.DustOptions dust = (i % 2 == 0)
                        ? AranarthBendingUtils.WATER_DUST : AranarthBendingUtils.WATER_DUST_DARK;
                AranarthBendingUtils.spawnParticle(p.getWorld(), Particle.DUST, p, 1, 0, 0, 0, 0, dust);
            }
        } else {
            if (Math.random() < 0.5) {
                AranarthBendingUtils.spawnParticle(hand.getWorld(), Particle.DRIPPING_WATER, hand, 1, 0.1, 0.1, 0.1, 0.02);
            }
        }
    }

    /**
     * Spawns a single trail particle whose colour blends from dark blue to aqua.
     *
     * @param pos World position of the particle.
     * @param fraction Distance travelled as a fraction of maximum range [0, 1].
     */
    private void spawnShotParticle(Location pos, double fraction) {
        Particle.DustOptions dust;
        if (Math.random() < fraction) {
            dust = (Math.random() < 0.35) ? AQUA_DUST_BRIGHT : AQUA_DUST;
        } else {
            dust = (Math.random() < 0.35)
                    ? AranarthBendingUtils.WATER_DUST : AranarthBendingUtils.WATER_DUST_DARK;
        }
        AranarthBendingUtils.spawnParticle(pos.getWorld(), Particle.DUST, pos, 1, 0.04, 0.04, 0.04, 0, dust);
        if (Math.random() < 0.12) {
            AranarthBendingUtils.spawnParticle(pos.getWorld(), Particle.SPLASH, pos, 1, 0.04, 0.04, 0.04, 0.01);
        }
    }

    /**
     * Fires one water projectile toward the player's look direction.
     */
    public void onLeftClick() {
        if (phase != Phase.READY || shotsRemaining <= 0) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastShotTime < shotCooldown) {
            return;
        }
        lastShotTime = now;

        Location origin = GeneralMethods.getRightSide(player.getLocation(), 0.55)
                .add(0, player.getEyeHeight() - 0.5, 0);

        shots.add(new WaterShot(origin));
        shotsRemaining--;

        player.getWorld().playSound(origin, Sound.BLOCK_WATER_AMBIENT, 0.5f, 1.4f);
        BendingMotionUtils.play(this);
    }

    /**
     * Applies the cooldown and immediately removes the ability, discarding all in-flight shots.
     */
    public void endWithCooldown() {
        bPlayer.addCooldown(this);
        remove();
    }

    /**
     * Attempts to register the block as the pending water or plant source for the player.
     * Must be a water, ice, snow, or plant block within range (plant requires canPlantbend).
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
        if (block.getLocation().distance(player.getLocation()) > AbilityConfig.getDouble("MendingWaters.SourceRange")) {
            return;
        }

        if (Objects.nonNull(bp) && bp.isOnCooldown("MendingWaters")) {
            return;
        }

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
        shots.clear();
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

    public static MendingWaters getActiveInstance(UUID uuid) {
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
        return player.getLocation();
    }

    @Override
    public String getName() {
        return "MendingWaters";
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
        return "Channel your healing abilities to launchable streams of water, allowing you to heal your allies " +
                "from a distance. You also benefit from half of the heal!\n" +
                ChatUtils.translateToColor("&fUsage: Left-click (water source, or skip with a water bottle) > Hold Sneak (charge) > Left-click (up to 5x)");
    }
}
