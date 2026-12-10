package com.aearost.aranarthcore.abilities.earthbending.metalbending;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.MetalAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class MetalStrips extends MetalAbility implements AddonAbility {

    private double speed;
    private static final double STEP = 0.3;
    private double hitRadius;

    /** Multiplier of the configured Damage for each metal, with iron dealing the configured Damage. */
    private static final Map<Material, Double> METAL_DAMAGE_MULTIPLIERS = Map.of(
            Material.QUARTZ, 0.5,
            Material.COPPER_INGOT, 0.5,
            Material.IRON_INGOT, 1.0,
            Material.GOLD_INGOT, 1.5,
            Material.NETHERITE_INGOT, 3.0
    );

    private static final Map<Material, Particle.DustOptions> METAL_PARTICLES = Map.of(
            Material.QUARTZ, new Particle.DustOptions(Color.fromRGB(240, 240, 240), 0.7f),
            Material.COPPER_INGOT, new Particle.DustOptions(Color.fromRGB(184, 115, 51), 0.7f),
            Material.IRON_INGOT, new Particle.DustOptions(Color.fromRGB(160, 160, 165), 0.7f),
            Material.GOLD_INGOT, new Particle.DustOptions(Color.fromRGB(255, 215, 0), 0.7f),
            Material.NETHERITE_INGOT, new Particle.DustOptions(Color.fromRGB(60, 50, 60), 0.7f)
    );

    private static final Set<Material> METAL_MATERIALS = Set.of(
            Material.IRON_INGOT,
            Material.IRON_NUGGET,
            Material.GOLD_INGOT,
            Material.GOLD_NUGGET,
            Material.COPPER_INGOT,
            Material.RAW_IRON,
            Material.RAW_GOLD,
            Material.RAW_COPPER,
            Material.NETHERITE_INGOT,
            Material.QUARTZ
    );

    private static final Set<UUID> pendingLeftClicks = new HashSet<>();

    private static final Map<UUID, List<Item>> trackedStrips = new HashMap<>();

    private static final Map<UUID, BukkitTask> recallTasks = new HashMap<>();

    private static final Map<UUID, BurstData> activeBursts = new HashMap<>();

    private static NamespacedKey stripOwnerKey;
    private static NamespacedKey instanceKey;
    private static NamespacedKey stripMaterialKey;

    private static class BurstData {

        int shotsFired = 0;
        BukkitTask endTask;
        MetalStrips lastInstance;
    }

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.DAMAGE)
    private double damage;
    private double metalDamageMultiplier;
    @Attribute(Attribute.RANGE)
    private double range;

    private Item firedItem;
    private Location startLocation;
    private Vector direction;
    private double distanceTraveled;
    private Material metalMaterial;
    private Particle.DustOptions trailParticle;

    /**
     * Must be called immediately before constructing a MetalStrips instance from the left-click
     * handler so that PK's own right-click activation is silently ignored.
     */
    public static void markLeftClick(UUID uuid) {
        pendingLeftClicks.add(uuid);
    }

    public MetalStrips(Player player) {
        super(player);

        UUID uuid = player.getUniqueId();

        // Only allow activation triggered explicitly by left-click, not PK's right-click handling
        if (!pendingLeftClicks.remove(uuid)) {
            return;
        }

        if (!bPlayer.canBend(this)) {
            return;
        }
        BurstData burst = activeBursts.get(uuid);

        if (Objects.nonNull(burst) && burst.shotsFired >= AbilityConfig.getInt("MetalStrips.BurstShots")) {
            return;
        }

        Material found = findMetalMaterial(player);
        if (Objects.isNull(found)) {
            return;
        }
        if (!consumeMetal(player, found)) {
            return;
        }

        this.metalMaterial = found;
        this.trailParticle = METAL_PARTICLES.getOrDefault(found, METAL_PARTICLES.get(Material.IRON_INGOT));

        // Start a new burst on the first shot
        if (Objects.isNull(burst)) {
            burst = new BurstData();
            activeBursts.put(uuid, burst);

            BurstData finalBurst = burst;
            burst.endTask = new BukkitRunnable() {
                @Override
                public void run() {
                    endBurst(player, uuid);
                }
            }.runTaskLater(AranarthCore.getInstance(), AbilityConfig.getLong("MetalStrips.BurstWindowTicks"));
        }

        burst.shotsFired++;
        burst.lastInstance = this;

        this.cooldown = AbilityConfig.getLong("MetalStrips.Cooldown");
        this.damage = AbilityConfig.getDouble("MetalStrips.Damage");
        this.metalDamageMultiplier = METAL_DAMAGE_MULTIPLIERS.getOrDefault(found, 1.0);
        this.range = AbilityConfig.getDouble("MetalStrips.Range");
        this.speed = AbilityConfig.getDouble("MetalStrips.Speed");
        this.hitRadius = AbilityConfig.getDouble("MetalStrips.HitRadius");

        fireShot();
        this.start();

        // If all shots used, end burst immediately instead of waiting for the timer
        if (burst.shotsFired >= AbilityConfig.getInt("MetalStrips.BurstShots")) {
            burst.endTask.cancel();
            endBurst(player, uuid);
        }
    }

    /**
     * Provides the damage multiplier of a fired metal, with iron dealing the configured damage.
     *
     * @param metal The fired metal.
     * @return The multiplier, or 1 for a metal MetalStrips cannot fire.
     */
    public static double getMetalDamageMultiplier(Material metal) {
        return METAL_DAMAGE_MULTIPLIERS.getOrDefault(metal, 1.0);
    }

    /**
     * Provides the trail dust of a fired metal.
     *
     * @param metal The fired metal.
     * @return The metal's dust, or iron's for a metal MetalStrips cannot fire.
     */
    public static Particle.DustOptions getMetalDust(Material metal) {
        return METAL_PARTICLES.getOrDefault(metal, METAL_PARTICLES.get(Material.IRON_INGOT));
    }

    private static void endBurst(Player player, UUID uuid) {
        BurstData burst = activeBursts.remove(uuid);
        if (Objects.nonNull(burst) && Objects.nonNull(burst.lastInstance)) {
            burst.lastInstance.bPlayer.addCooldown(burst.lastInstance);
        }
    }

    private void fireShot() {
        Location eyeLoc = player.getEyeLocation();
        this.direction = eyeLoc.getDirection().normalize();
        this.startLocation = eyeLoc.clone();

        // Build a unique ItemStack so the shot items never merge with each other
        ItemStack ingotStack = new ItemStack(this.metalMaterial, 1);
        ItemMeta meta = ingotStack.getItemMeta();
        if (Objects.nonNull(meta)) {
            meta.getPersistentDataContainer().set(
                    getInstanceKey(), PersistentDataType.STRING, UUID.randomUUID().toString());
            ingotStack.setItemMeta(meta);
        }

        // Spawn the ingot just ahead of the player's eye so it does not immediately collide
        this.distanceTraveled = 0.5;
        this.firedItem = player.getWorld().dropItem(
                eyeLoc.clone().add(this.direction.clone().multiply(this.distanceTraveled)),
                ingotStack
        );
        this.firedItem.setPickupDelay(Integer.MAX_VALUE); // Not able to be picked up by others
        this.firedItem.setCanMobPickup(false);
        this.firedItem.setCanPlayerPickup(false); // Only the owner can pick it up via recall
        this.firedItem.setGravity(false);
        this.firedItem.setVelocity(this.direction.clone().multiply(speed));

        // Tag the item so the recall system can verify it belongs to this player
        this.firedItem.getPersistentDataContainer().set(
                getStripOwnerKey(),
                PersistentDataType.STRING,
                player.getUniqueId().toString()
        );

        // Store the material so recall can return the correct item
        this.firedItem.getPersistentDataContainer().set(
                getStripMaterialKey(),
                PersistentDataType.STRING,
                this.metalMaterial.name()
        );

        // Register for potential recall
        trackedStrips.computeIfAbsent(player.getUniqueId(), k -> new ArrayList<>()).add(this.firedItem);

        World world = eyeLoc.getWorld();
        world.playSound(eyeLoc, Sound.ENTITY_IRON_GOLEM_ATTACK, 0.85f, 1.9f);
        world.playSound(eyeLoc, Sound.BLOCK_METAL_HIT, 0.55f, 1.7f);
    }

    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead()) {
            removeFiredItemFromWorld();
            this.remove();
            return;
        }

        // Item was removed externally (e.g. /kill, chunk unload)
        if (Objects.isNull(this.firedItem) || this.firedItem.isDead() || !this.firedItem.isValid()) {
            removeFromTracking();
            this.remove();
            return;
        }

        // Advance along the exact ray in sub-steps for precise collision detection
        double remaining = speed;
        while (remaining > 0) {
            double step = Math.min(STEP, remaining);
            this.distanceTraveled += step;

            Location checkPos = this.startLocation.clone()
                    .add(this.direction.clone().multiply(this.distanceTraveled));

            // Range exceeded - arc forward and down
            if (this.distanceTraveled > this.range) {
                this.firedItem.setVelocity(this.direction.clone().multiply(0.25).setY(-0.15));
                landItem();
                this.remove();
                return;
            }

            // Solid, non-passable block in the path - drop in place (no forward push into the wall)
            if (checkPos.getBlock().getType().isSolid() && !checkPos.getBlock().isPassable()) {
                this.firedItem.setVelocity(new Vector(0, -0.15, 0));
                landItem();
                this.remove();
                return;
            }

            // Living entity in the path - continue forward slightly and arc down after impact
            for (Entity entity : checkPos.getWorld().getNearbyEntities(checkPos, hitRadius, hitRadius, hitRadius)) {
                if (!(entity instanceof LivingEntity)) {
                    continue;
                }
                if (entity.equals(player)) {
                    continue;
                }

                DamageHandler.damageEntity(entity, this.damage * this.metalDamageMultiplier, this);

                entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_METAL_HIT, 1.1f, 0.7f);
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 0.6f, 1.4f);

                this.firedItem.setVelocity(this.direction.clone().multiply(0.3).setY(-0.15));
                landItem();
                this.remove();
                return;
            }

            remaining -= step;
        }

        // Steer the item entity onto the exact ray position each tick.
        // Using (exactPos - actualPos) as velocity means any physics drift is
        // corrected in the very next tick without needing a laggy teleport call.
        Location exactPos = this.startLocation.clone()
                .add(this.direction.clone().multiply(this.distanceTraveled));
        Vector correction = exactPos.toVector()
                .subtract(this.firedItem.getLocation().toVector());
        this.firedItem.setVelocity(correction);

        AranarthBendingUtils.spawnParticle(
                exactPos.getWorld(),
                Particle.DUST,
                exactPos,
                1, 0.05, 0.05, 0.05, 0,
                this.trailParticle
        );
    }

    private void landItem() {
        if (Objects.nonNull(this.firedItem) && !this.firedItem.isDead()) {
            this.firedItem.setGravity(true);
            this.firedItem.setPickupDelay(60); // 3 seconds before owner can walk-over pick up
            this.firedItem.setCanPlayerPickup(true); // Owner can retrieve by walking over (listener enforces ownership)
        }
        this.firedItem = null;
    }

    private void removeFiredItemFromWorld() {
        if (Objects.nonNull(this.firedItem) && !this.firedItem.isDead()) {
            removeFromTracking();
            this.firedItem.remove();
        }
        this.firedItem = null;
    }

    private void removeFromTracking() {
        if (Objects.isNull(this.firedItem)) {
            return;
        }
        List<Item> strips = trackedStrips.get(player.getUniqueId());
        if (Objects.nonNull(strips)) {
            strips.remove(this.firedItem);
        }
    }

    public static void startRecall(Player player) {
        if (recallTasks.containsKey(player.getUniqueId())) {
            return;
        }

        double recallRange = AbilityConfig.getDouble("MetalStrips.RecallRange");
        double recallSpeed = AbilityConfig.getDouble("MetalStrips.RecallSpeed");
        double pickupRadius = AbilityConfig.getDouble("MetalStrips.PickupRadius");

        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || player.isDead() || !player.isSneaking()) {
                    stopRecall(player);
                    return;
                }

                Location playerAnchor = player.getLocation().add(0, 1.0, 0);

                // Recall own fired strips (returns the correct metal type)
                List<Item> strips = trackedStrips.get(player.getUniqueId());
                if (Objects.nonNull(strips) && !strips.isEmpty()) {
                    Iterator<Item> iter = strips.iterator();
                    while (iter.hasNext()) {
                        Item item = iter.next();

                        if (item.isDead() || !item.isValid()) {
                            iter.remove();
                            continue;
                        }

                        double distSq = item.getLocation().distanceSquared(playerAnchor);

                        if (distSq > recallRange * recallRange) {
                            continue;
                        }

                        // Within pickup radius, return the correct material
                        if (distSq <= pickupRadius * pickupRadius) {
                            Material returnMaterial = getStoredMaterial(item);
                            HashMap<Integer, ItemStack> overflow =
                                    player.getInventory().addItem(new ItemStack(returnMaterial, 1));
                            if (!overflow.isEmpty()) {
                                player.getWorld().dropItemNaturally(
                                        player.getLocation(), new ItemStack(returnMaterial, 1));
                            }
                            item.remove();
                            iter.remove();
                            continue;
                        }

                        Particle.DustOptions particle = getParticleForItem(item);
                        Vector toPlayer = playerAnchor.toVector()
                                .subtract(item.getLocation().toVector())
                                .normalize()
                                .multiply(recallSpeed);
                        item.setGravity(false);
                        item.setVelocity(toPlayer);
                        AranarthBendingUtils.spawnParticle(
                                item.getWorld(),
                                Particle.DUST, item.getLocation(), 1, 0.05, 0.05, 0.05, 0, particle);
                    }
                }

                // Pull nearby ambient metal items
                for (Entity entity : player.getWorld().getNearbyEntities(
                        playerAnchor, recallRange, recallRange, recallRange)) {
                    if (!(entity instanceof Item item)) {
                        continue;
                    }
                    if (!METAL_MATERIALS.contains(item.getItemStack().getType())) {
                        continue;
                    }
                    // Skip items belonging to any player's MetalStrips
                    if (item.getPersistentDataContainer().has(
                            getStripOwnerKey(), PersistentDataType.STRING)) {
                        continue;
                    }
                    // Only pull items the player could pick up by hand, so ability projectiles (such as
                    // MetalShots) never become real items and protected land cannot be drained
                    if (!canRecallAmbientItem(player, item)) {
                        continue;
                    }

                    double distSq = item.getLocation().distanceSquared(playerAnchor);
                    if (distSq > recallRange * recallRange) {
                        continue;
                    }

                    // Within pickup radius, add the item's actual stack to inventory
                    if (distSq <= pickupRadius * pickupRadius) {
                        // Let other plugins and protections refuse the pickup like a normal one
                        PlayerAttemptPickupItemEvent attemptEvent =
                                new PlayerAttemptPickupItemEvent(player, item, 0);
                        Bukkit.getPluginManager().callEvent(attemptEvent);
                        if (attemptEvent.isCancelled()) {
                            continue;
                        }
                        ItemStack stack = item.getItemStack().clone();
                        HashMap<Integer, ItemStack> overflow =
                                player.getInventory().addItem(stack);
                        overflow.values().forEach(leftover ->
                                player.getWorld().dropItemNaturally(player.getLocation(), leftover));
                        item.remove();
                        continue;
                    }

                    Vector toPlayer = playerAnchor.toVector()
                            .subtract(item.getLocation().toVector())
                            .normalize()
                            .multiply(recallSpeed);
                    item.setVelocity(toPlayer);
                    AranarthBendingUtils.spawnParticle(
                            item.getWorld(),
                            Particle.DUST, item.getLocation(), 1, 0.05, 0.05, 0.05, 0,
                            METAL_PARTICLES.get(Material.IRON_INGOT));
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0L, 1L);

        recallTasks.put(player.getUniqueId(), task);
    }

    public static void stopRecall(Player player) {
        BukkitTask task = recallTasks.remove(player.getUniqueId());
        if (Objects.nonNull(task)) {
            task.cancel();
        }
        // Restore gravity on tracked strips - don't touch velocity so recall momentum arcs them naturally
        List<Item> strips = trackedStrips.get(player.getUniqueId());
        if (Objects.nonNull(strips)) {
            for (Item item : strips) {
                if (!item.isDead() && item.isValid()) {
                    item.setGravity(true);
                }
            }
        }
    }

    /**
     * Returns the first supported fireable metal found by scanning inventory slots in order.
     */
    private static Material findMetalMaterial(Player player) {
        for (ItemStack stack : player.getInventory().getContents()) {
            if (Objects.nonNull(stack) && METAL_DAMAGE_MULTIPLIERS.containsKey(stack.getType())) {
                return stack.getType();
            }
        }
        return null;
    }

    private static boolean consumeMetal(Player player, Material material) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack stack = contents[i];
            if (Objects.nonNull(stack) && stack.getType() == material) {
                if (stack.getAmount() > 1) {
                    stack.setAmount(stack.getAmount() - 1);
                } else {
                    player.getInventory().setItem(i, null);
                }
                return true;
            }
        }
        return false;
    }

    /**
     * Reads the stored material from a fired strip item.
     */
    public static Material getStoredMaterial(Item item) {
        String name = item.getPersistentDataContainer().get(
                getStripMaterialKey(), PersistentDataType.STRING);
        if (Objects.isNull(name)) {
            return Material.IRON_INGOT;
        }
        try {
            return Material.valueOf(name);
        } catch (IllegalArgumentException e) {
            return Material.IRON_INGOT;
        }
    }

    /**
     * Returns the trail particle for a fired strip item based on its stored material.
     */
    private static Particle.DustOptions getParticleForItem(Item item) {
        Material mat = getStoredMaterial(item);
        return METAL_PARTICLES.getOrDefault(mat, METAL_PARTICLES.get(Material.IRON_INGOT));
    }

    /**
     * Returns true if a dropped metal item may be recalled by the player.
     */
    private static boolean canRecallAmbientItem(Player player, Item item) {
        if (!item.canPlayerPickup() || item.getPickupDelay() == Integer.MAX_VALUE) {
            return false;
        }
        if (Objects.nonNull(item.getOwner()) && !item.getOwner().equals(player.getUniqueId())) {
            return false;
        }
        return AranarthBendingUtils.canBendBlock(player, item.getLocation().getBlock());
    }

    public static NamespacedKey getStripOwnerKey() {
        if (Objects.isNull(stripOwnerKey)) {
            stripOwnerKey = new NamespacedKey(AranarthCore.getInstance(), "metalstrips_owner");
        }
        return stripOwnerKey;
    }

    private static NamespacedKey getInstanceKey() {
        if (Objects.isNull(instanceKey)) {
            instanceKey = new NamespacedKey(AranarthCore.getInstance(), "metalstrips_instance");
        }
        return instanceKey;
    }

    public static NamespacedKey getStripMaterialKey() {
        if (Objects.isNull(stripMaterialKey)) {
            stripMaterialKey = new NamespacedKey(AranarthCore.getInstance(), "metalstrips_material");
        }
        return stripMaterialKey;
    }

    public static void removeTrackedItem(Item item, UUID playerUuid) {
        List<Item> strips = trackedStrips.get(playerUuid);
        if (Objects.nonNull(strips)) {
            strips.remove(item);
        }
    }

    @Override
    public void remove() {
        // If the item is still alive when the ability is removed unexpectedly, let it land
        if (Objects.nonNull(this.firedItem) && !this.firedItem.isDead()) {
            this.firedItem.setGravity(true);
            this.firedItem.setVelocity(new Vector(0, 0, 0));
        }
        this.firedItem = null;
        super.remove();
    }

    @Override
    public void stop() {
        // Clean up the in-flight item immediately
        if (Objects.nonNull(this.firedItem) && !this.firedItem.isDead()) {
            removeFromTracking();
            this.firedItem.remove();
        }
        this.firedItem = null;
    }

    @Override
    public boolean isSneakAbility() {
        return false;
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
    public String getName() {
        return "MetalStrips";
    }

    @Override
    public Location getLocation() {
        if (Objects.nonNull(this.firedItem) && !this.firedItem.isDead()) {
            return this.firedItem.getLocation();
        }
        return player.getLocation();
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
        return "Rapidly fire metal ingots from your inventory as harmful projectiles, "
                + "requiring one ingot per shot, and striking hit targets. "
                + "Different metals deal different damage: Quartz/Copper (0.5x), Iron (1x), Gold (1.5x), Netherite (3x). "
                + "Hold sneak to recall all nearby ingots you have fired back into your hand.\n"
                + ChatUtils.translateToColor("&fUsage: Left-click (Launch) | Hold Sneak (Pull)");
    }
}
