package com.aearost.aranarthcore.abilities.earthbending.metalbending;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.MetalAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.util.DamageHandler;
import com.projectkorra.projectkorra.util.TempBlock;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class MetalShots extends MetalAbility implements AddonAbility {

    private int maxSources;
    private double sourceRange;
    private static final double ORBIT_RADIUS = 1.8;
    private static final double ORBIT_HEIGHT = 0.75;
    private double speed;
    private static final double STEP = 0.3;
    private double hitRadius;
    private long shotCooldown;
    private long duration;

    private static final Particle.DustOptions SOURCE_DUST =
            new Particle.DustOptions(Color.fromRGB(120, 120, 130), 0.6f);
    private static final Particle.DustOptions SHOT_TRAIL_DUST =
            new Particle.DustOptions(Color.fromRGB(160, 160, 165), 0.5f);

    private static final Map<UUID, MetalShots> ACTIVE_INSTANCES = new HashMap<>();

    private static NamespacedKey sourceKey;

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.DAMAGE)
    private double damage;
    @Attribute(Attribute.RANGE)
    private double range;

    private final List<SourceBlock> sources = new ArrayList<>();
    private final List<FlyingShot> shots = new ArrayList<>();
    private long startTime;
    private long lastShotTime;

    /**
     * A metal block that has been lifted into the air as a floating projectile source.
     */
    private static final class SourceBlock {

        final BlockDisplay entity;
        final TempBlock tempBlock;
        final Location originalLocation;
        final Material projectileMaterial;
        final double orbitAngle;
        int shotsRemaining;

        SourceBlock(BlockDisplay entity, TempBlock tempBlock,
                Location originalLocation, Material projectileMaterial,
                double orbitAngle) {
            this.entity = entity;
            this.tempBlock = tempBlock;
            this.originalLocation = originalLocation.clone();
            this.projectileMaterial = projectileMaterial;
            this.orbitAngle = orbitAngle;
            this.shotsRemaining = AbilityConfig.getInt("MetalShots.ShotsPerSource");
        }
    }

    /**
     * An item entity fired as a projectile from a floating source block.
     */
    private static final class FlyingShot {

        final Item entity;
        final Location startLocation;
        final Vector direction;
        double distanceTraveled;

        FlyingShot(Item entity, Location start, Vector direction) {
            this.entity = entity;
            this.startLocation = start.clone();
            this.direction = direction.clone();
            this.distanceTraveled = 0.0;
        }
    }

    public MetalShots(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) {
            return;
        }

        this.cooldown = AbilityConfig.getLong("MetalShots.Cooldown");
        this.damage = AbilityConfig.getDouble("MetalShots.Damage");
        this.range = AbilityConfig.getDouble("MetalShots.Range");
        this.maxSources = AbilityConfig.getInt("MetalShots.MaxSources");
        this.sourceRange = AbilityConfig.getDouble("MetalShots.SourceRange");
        this.speed = AbilityConfig.getDouble("MetalShots.Speed");
        this.hitRadius = AbilityConfig.getDouble("MetalShots.HitRadius");
        this.shotCooldown = AbilityConfig.getLong("MetalShots.ShotCooldown");
        this.duration = AbilityConfig.getLong("MetalShots.Duration");
        this.startTime = System.currentTimeMillis();
        this.lastShotTime = 0L;

        if (!trySourceBlock()) {
            return;
        }

        ACTIVE_INSTANCES.put(player.getUniqueId(), this);
        this.start();
    }

    /**
     * Attempts to source a metal block in the player's line of sight.
     *
     * @return true if a block was successfully sourced, false otherwise.
     */
    private boolean trySourceBlock() {
        if (sources.size() >= maxSources) {
            return false;
        }

        Block targetBlock = player.getTargetBlock(null, (int) sourceRange);
        if (Objects.isNull(targetBlock) || targetBlock.getType() == Material.AIR) {
            return false;
        }
        if (!this.isMetalbendable(targetBlock)) {
            return false;
        }
        if (GeneralMethods.isRegionProtectedFromBuild(this, targetBlock.getLocation())) {
            return false;
        }

        // Prevent the same block from being sourced more than once
        Location blockLoc = targetBlock.getLocation();
        for (SourceBlock existing : sources) {
            if (existing.originalLocation.equals(blockLoc)) {
                return false;
            }
        }

        // Assign a fixed orbit angle so the position persists even when other sources are removed
        double orbitAngle = Math.toRadians(sources.size() * (360.0 / maxSources));

        // Block data must be captured before TempBlock replaces the block with AIR
        BlockData originalBlockData = targetBlock.getBlockData();
        TempBlock tempBlock = new TempBlock(targetBlock, Material.AIR);
        Location displayLoc = orbitTarget(orbitAngle).subtract(0.25, 0.25, 0.25);
        BlockDisplay display = player.getWorld().spawn(displayLoc, BlockDisplay.class, d -> {
            d.setBlock(originalBlockData);
            d.setPersistent(false);
            d.setTransformation(new Transformation(
                    new Vector3f(0, 0, 0),
                    new Quaternionf(),
                    new Vector3f(0.5f, 0.5f, 0.5f),
                    new Quaternionf()
            ));
        });

        sources.add(new SourceBlock(display, tempBlock, blockLoc, resolveProjectileMaterial(targetBlock.getType()), orbitAngle));

        player.getWorld().playSound(blockLoc, Sound.BLOCK_METAL_HIT, 0.8f, 0.8f);
        player.getWorld().playSound(blockLoc, Sound.ENTITY_IRON_GOLEM_ATTACK, 0.5f, 1.2f);

        sendActionBarMessage();
        return true;
    }

    public void onSneak() {
        trySourceBlock();
    }

    /**
     * Fires one projectile from the first available floating source block.
     */
    public void onLeftClick() {
        if (sources.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastShotTime < shotCooldown) {
            return;
        }

        // Pick a random source block that still has shots remaining
        List<SourceBlock> available = new ArrayList<>();
        for (SourceBlock s : sources) {
            if (s.shotsRemaining > 0) {
                available.add(s);
            }
        }
        if (available.isEmpty()) {
            return;
        }
        SourceBlock source = available.get((int) (Math.random() * available.size()));

        lastShotTime = now;
        source.shotsRemaining--;

        Location fireFrom = source.entity.isValid()
                ? source.entity.getLocation().clone().add(0.25, 0.25, 0.25)
                : player.getEyeLocation();

        // Ray-trace from the player's eye to find the exact aim point in the world.
        // This corrects for the source block being offset from the player's eye, which would
        // cause shots fired with a raw eye-direction vector to miss close targets entirely.
        Location eyeLoc = player.getEyeLocation();
        RayTraceResult rayTrace = player.getWorld().rayTrace(
                eyeLoc, eyeLoc.getDirection(), this.range,
                FluidCollisionMode.NEVER, true, 0.3,
                e -> e instanceof LivingEntity && !e.equals(player));
        Location aimPoint;
        if (Objects.nonNull(rayTrace) && Objects.nonNull(rayTrace.getHitEntity())) {
            LivingEntity hit = (LivingEntity) rayTrace.getHitEntity();
            aimPoint = hit.getLocation().add(0, hit.getEyeHeight() * 0.5, 0);
        } else if (Objects.nonNull(rayTrace)) {
            aimPoint = rayTrace.getHitPosition().toLocation(player.getWorld());
        } else {
            aimPoint = eyeLoc.clone().add(eyeLoc.getDirection().clone().multiply(this.range));
        }
        Vector direction = aimPoint.toVector().subtract(fireFrom.toVector()).normalize();

        ItemStack shotStack = new ItemStack(source.projectileMaterial, 1);
        ItemMeta meta = shotStack.getItemMeta();
        if (Objects.nonNull(meta)) {
            // Unique per-shot tag prevents items from merging with each other on the ground
            meta.getPersistentDataContainer().set(
                    getSourceKey(), PersistentDataType.STRING, UUID.randomUUID().toString());
            shotStack.setItemMeta(meta);
        }

        Item shotItem = player.getWorld().dropItem(fireFrom, shotStack);
        shotItem.setPickupDelay(Integer.MAX_VALUE);
        shotItem.setCanMobPickup(false);
        shotItem.setCanPlayerPickup(false);
        shotItem.setGravity(false);
        shotItem.setVelocity(direction.clone().multiply(speed));

        shots.add(new FlyingShot(shotItem, fireFrom, direction));

        player.getWorld().playSound(fireFrom, Sound.BLOCK_METAL_HIT, 0.9f, 1.8f);
        player.getWorld().playSound(fireFrom, Sound.ENTITY_IRON_GOLEM_ATTACK, 0.6f, 2.0f);
        BendingMotionUtils.play(this);

        if (source.shotsRemaining <= 0) {
            returnSourceBlock(source);
            sources.remove(source);
        }

        sendActionBarMessage();
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }

        if (System.currentTimeMillis() - startTime >= duration) {
            endWithCooldown();
            return;
        }

        // Slowness III is applied every tick while floating blocks are present as a mobility nerf
        if (!sources.isEmpty()) {
            player.addPotionEffect(
                    new PotionEffect(PotionEffectType.SLOWNESS, 40, 2, false, false));
        }

        updateFloatingBlocks();
        progressShots();

        if (sources.isEmpty() && shots.isEmpty()) {
            endWithCooldown();
        }
    }

    private void updateFloatingBlocks() {
        for (int i = sources.size() - 1; i >= 0; i--) {
            SourceBlock source = sources.get(i);

            if (source.entity.isDead() || !source.entity.isValid()) {
                source.tempBlock.revertBlock();
                sources.remove(i);
                sendActionBarMessage();
                continue;
            }

            // Teleport the BlockDisplay directly to its orbit position each tick
            Location orbitPos = orbitTarget(source.orbitAngle).subtract(0.25, 0.25, 0.25);
            source.entity.teleport(orbitPos);

            AranarthBendingUtils.spawnParticle(
                    source.entity.getWorld(),
                    Particle.DUST,
                    source.entity.getLocation().clone().add(0.25, 0.25, 0.25),
                    1, 0.15, 0.15, 0.15, 0, SOURCE_DUST
            );
        }
    }

    private void progressShots() {
        for (int i = shots.size() - 1; i >= 0; i--) {
            FlyingShot shot = shots.get(i);

            if (shot.entity.isDead() || !shot.entity.isValid()) {
                shots.remove(i);
                continue;
            }

            double remaining = speed;
            boolean shouldRemove = false;
            boolean entityHit = false;
            Location hitLocation = null;

            // Sub-step scan anchored to the exact ray so drift never skews hit detection.
            // Particles are spawned at every sub-step so the trail is always visible,
            // including ticks where the shot is removed on the same tick it was detected.
            while (remaining > 0 && !shouldRemove) {
                double step = Math.min(STEP, remaining);
                shot.distanceTraveled += step;
                remaining -= step;

                Location checkPos = shot.startLocation.clone()
                        .add(shot.direction.clone().multiply(shot.distanceTraveled));

                AranarthBendingUtils.spawnParticle(
                        checkPos.getWorld(),
                        Particle.DUST, checkPos, 1, 0, 0, 0, 0, SHOT_TRAIL_DUST);

                if (shot.distanceTraveled > range) {
                    shouldRemove = true;
                    break;
                }

                // Another bender's Repel field turns the shot aside
                if (MagneticField.tryDeflect(checkPos, player.getUniqueId())) {
                    shouldRemove = true;
                    break;
                }

                // Passable blocks such as tall grass and flowers are intentionally not treated as hits
                if (checkPos.getBlock().getType().isSolid() && !checkPos.getBlock().isPassable()) {
                    shouldRemove = true;
                    break;
                }

                for (Entity entity : checkPos.getWorld().getNearbyEntities(
                        checkPos, hitRadius, hitRadius, hitRadius)) {
                    if (!(entity instanceof LivingEntity)) {
                        continue;
                    }
                    if (entity.equals(player)) {
                        continue;
                    }

                    DamageHandler.damageEntity(entity, damage, this);
                    entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_METAL_HIT, 1.0f, 0.8f);
                    entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 0.6f, 1.5f);
                    entityHit = true;
                    hitLocation = checkPos;
                    shouldRemove = true;
                    break;
                }
            }

            if (shouldRemove) {
                // Spawn an impact burst at the hit point so close-range hits have a clear visual
                if (entityHit && Objects.nonNull(hitLocation)) {
                    AranarthBendingUtils.spawnParticle(
                            hitLocation.getWorld(),
                            Particle.DUST, hitLocation, 8, 0.15, 0.15, 0.15, 0, SHOT_TRAIL_DUST);
                }
                shot.entity.remove();
                shots.remove(i);
            } else {
                // Constant velocity every tick: overrides drag and keeps movement smooth.
                // distanceTraveled is used solely for the range check and collision ray.
                shot.entity.setVelocity(shot.direction.clone().multiply(speed));
            }
        }
    }

    /**
     * Returns the world-space position this source block should float toward.
     */
    private Location orbitTarget(double angle) {
        Location base = player.getLocation();
        return base.clone().add(
                ORBIT_RADIUS * Math.cos(angle),
                player.getEyeHeight() + ORBIT_HEIGHT,
                ORBIT_RADIUS * Math.sin(angle)
        );
    }

    private void sendActionBarMessage() {
        int totalShots = sources.stream().mapToInt(s -> s.shotsRemaining).sum();
        if (totalShots > 0) {
            player.sendActionBar(Component.text(totalShots + " shot" + (totalShots == 1 ? "" : "s") + " remaining")
                    .color(NamedTextColor.GRAY));
        }
    }

    /**
     * Removes the entity and reverts the TempBlock to restore the original block.
     */
    private void returnSourceBlock(SourceBlock source) {
        if (source.entity.isValid()) {
            source.entity.remove();
        }
        source.tempBlock.revertBlock();
        player.getWorld().playSound(
                source.originalLocation.clone().add(0.5, 0.5, 0.5),
                Sound.BLOCK_METAL_HIT, 0.6f, 0.7f);
    }

    /**
     * Applies the ability cooldown and removes all floating blocks and in-flight shots.
     */
    public void endWithCooldown() {
        bPlayer.addCooldown(this);
        remove();
    }

    @Override
    public void remove() {
        ACTIVE_INSTANCES.remove(player.getUniqueId());
        player.removePotionEffect(PotionEffectType.SLOWNESS);

        for (SourceBlock source : sources) {
            if (source.entity.isValid()) {
                source.entity.remove();
            }
            source.tempBlock.revertBlock();
        }
        sources.clear();

        for (FlyingShot shot : shots) {
            if (shot.entity.isValid()) {
                shot.entity.remove();
            }
        }
        shots.clear();

        super.remove();
    }

    @Override
    public void stop() {
        ACTIVE_INSTANCES.clear();
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.containsKey(uuid);
    }

    public static MetalShots getActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.get(uuid);
    }

    public static NamespacedKey getSourceKey() {
        if (Objects.isNull(sourceKey)) {
            sourceKey = new NamespacedKey(AranarthCore.getInstance(), "metalshots_source");
        }
        return sourceKey;
    }

    /**
     * Maps a source block's material to the closest matching projectile item.
     * Defaults to iron ingots for any unrecognized metal type.
     */
    private static Material resolveProjectileMaterial(Material blockMaterial) {
        String name = blockMaterial.name().toLowerCase();
        if (name.contains("quartz")) {
            return Material.QUARTZ;
        }
        if (name.contains("copper") || blockMaterial == Material.LIGHTNING_ROD) {
            return Material.COPPER_INGOT;
        }
        if (name.contains("gold") || blockMaterial == Material.GILDED_BLACKSTONE) {
            return Material.GOLD_INGOT;
        }
        if (name.contains("netherite") || blockMaterial == Material.ANCIENT_DEBRIS) {
            return Material.NETHERITE_SCRAP;
        }
        return Material.IRON_INGOT;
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
        return this.cooldown;
    }

    @Override
    public Location getLocation() {
        return player.getLocation();
    }

    @Override
    public String getName() {
        return "MetalShots";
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
        return "Raise up to 3 metal blocks into the air around you, "
                + "and rapidly fire up to 4 metal projectiles from each floating block.\n"
                + ChatUtils.translateToColor("&fUsage: Tap Sneak (up to 3 blocks) > Left-click (multiple times)");
    }
}
