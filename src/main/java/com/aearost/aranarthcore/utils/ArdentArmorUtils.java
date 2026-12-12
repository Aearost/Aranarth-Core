package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.abilities.earthbending.metalbending.MagneticField;
import com.aearost.aranarthcore.abilities.earthbending.metalbending.MetalStrips;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.MetalAbility;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the effects of Ardent Aranarthium armor, whose signature weapons are swords and crossbows: Shrapnel bolts,
 * and for metalbenders the Shrapnel technique, Spiked strikes and Momentum.
 */
public class ArdentArmorUtils {

    /** Ingots Shrapnel can fire - the nugget each one bursts into. Netherite and quartz are deliberately left out. */
    private static final Map<Material, Material> AMMO_NUGGETS = Map.of(
            Material.IRON_INGOT, Material.IRON_NUGGET,
            Material.GOLD_INGOT, Material.GOLD_NUGGET,
            Material.COPPER_INGOT, Material.COPPER_NUGGET
    );
    /** Nuggets in one ingot, the most a shot may ever drop so the ammo is never multiplied. */
    private static final int NUGGETS_PER_INGOT = 9;
    /** Distance each projectile moves between collision checks, in blocks. */
    private static final double STEP = 0.3;
    private static final double NUGGET_HIT_MARGIN = 0.15;

    private static final Set<UUID> wearers = new HashSet<>();
    /** Wearer UUID - their Shrapnel charge in progress. */
    private static final Map<UUID, Charge> charges = new HashMap<>();
    /** Wearer UUID - when their Shrapnel cooldown ends, in epoch milliseconds. */
    private static final Map<UUID, Long> shrapnelCooldowns = new HashMap<>();
    private static final List<Projectile> projectiles = new ArrayList<>();
    /** Crossbow bolts that already burst, so a piercing bolt only bursts on its first hit. */
    private static final Set<AbstractArrow> burstBolts = Collections.newSetFromMap(new WeakHashMap<>());
    /** Metal ability instances that already triggered Momentum, so a multi-hit cast only triggers it once. */
    private static final Set<Ability> momentumCasts = Collections.newSetFromMap(new WeakHashMap<>());
    private static BukkitTask shrapnelTask;

    /**
     * Updates who is wearing Ardent Aranarthium, and drops the Shrapnel charge of anyone who took it off.
     */
    public static void refreshWearers() {
        Set<UUID> current = AranarthiumUtils.findWearers("ardent");
        for (UUID uuid : List.copyOf(wearers)) {
            if (!current.contains(uuid)) {
                wearers.remove(uuid);
                charges.remove(uuid);
            }
        }
        wearers.addAll(current);
    }

    /**
     * Forgets every wearer and charge, and drops every Shrapnel projectile still in flight where it is, used when the
     * plugin is disabled.
     */
    public static void disable() {
        if (Objects.nonNull(shrapnelTask)) {
            shrapnelTask.cancel();
            shrapnelTask = null;
        }
        for (Projectile projectile : projectiles) {
            projectile.display.remove();
            if (projectile.isNugget && !projectile.isBoltShard && projectile.location.isChunkLoaded()) {
                dropNugget(projectile, projectile.location);
            }
        }
        projectiles.clear();
        wearers.clear();
        charges.clear();
        shrapnelCooldowns.clear();
        momentumCasts.clear();
        burstBolts.clear();
    }

    /**
     * Provides whether the player is currently wearing a full set of Ardent Aranarthium.
     *
     * @param player The player.
     * @return True if the player is wearing Ardent Aranarthium.
     */
    public static boolean isWearer(Player player) {
        return wearers.contains(player.getUniqueId());
    }

    /**
     * Applies the Ardent set effects: Strength, Resistance and Health Boost.
     *
     * @param player The wearer.
     */
    public static void applySetEffects(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 2));
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 320, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
    }

    /**
     * Adds the Ardent bonus of 2 to 6 hearts to a wearer's melee sword hit or crossbow bolt hit.
     *
     * @param e The event.
     * @param attacker The wearer.
     */
    public static void applyWeaponDamage(EntityDamageEvent e, Player attacker) {
        DamageType damageType = e.getDamageSource().getDamageType();
        if (damageType == DamageType.PLAYER_ATTACK) {
            if (attacker.getInventory().getItemInMainHand().getType().name().endsWith("_SWORD")) {
                e.setDamage(e.getDamage() + ThreadLocalRandom.current().nextInt(6) + 4);
            }
        } else if (damageType == DamageType.ARROW && isCrossbowBolt(e.getDamageSource().getDirectEntity())) {
            e.setDamage(e.getDamage() + ThreadLocalRandom.current().nextInt(6) + 4);
        }
    }

    /**
     * Provides whether the entity is an arrow fired from a crossbow.
     *
     * @param entity The entity, usually the direct entity of a damage source.
     * @return True if the entity is a crossbow bolt.
     */
    public static boolean isCrossbowBolt(Entity entity) {
        return entity instanceof AbstractArrow arrow && !(arrow instanceof Trident) && arrow.isShotFromCrossbow();
    }

    /**
     * Bursts a wearer's crossbow bolt into iron shards where it lands with Shrapnel bolt. On an entity the shards fly
     * on past it in a cone along the bolt's path, and on a block they glance off the surface. The target the bolt hit
     * is never struck by its own shards. Shards cost no ammo and never drop, and it never applies in the Arena.
     *
     * @param e The event, already known not to be cancelled.
     */
    public static void applyShrapnelBolt(ProjectileHitEvent e) {
        if (!isCrossbowBolt(e.getEntity()) || !(e.getEntity().getShooter() instanceof Player shooter)) {
            return;
        }
        AbstractArrow bolt = (AbstractArrow) e.getEntity();
        if (!isWearer(shooter) || AranarthiumUtils.isInArena(shooter) || !shooter.getWorld().equals(bolt.getWorld())) {
            return;
        }
        if (!burstBolts.add(bolt)) {
            return;
        }

        Vector forward = bolt.getVelocity();
        if (forward.lengthSquared() < 1.0E-6) {
            return;
        }
        forward.normalize();
        Location at = bolt.getLocation();
        UUID ignored = null;
        if (Objects.nonNull(e.getHitEntity())) {
            // A fast bolt can report its hit from a block or two short of the target, so the shards burst from inside it
            ignored = e.getHitEntity().getUniqueId();
            at = e.getHitEntity().getBoundingBox().getCenter().toLocation(bolt.getWorld());
        } else if (Objects.nonNull(e.getHitBlock()) && Objects.nonNull(e.getHitBlockFace())) {
            // Glances off the face it hit, starting just outside it so the shards are not stopped by that same block
            Vector normal = e.getHitBlockFace().getDirection();
            forward.subtract(normal.clone().multiply(2 * forward.dot(normal))).normalize();
            at = e.getHitBlock().getLocation().add(0.5, 0.5, 0.5).add(normal.multiply(0.65));
        }

        int shards = Math.max(1, AbilityConfig.getInt("ArdentArmor.ShrapnelBoltShards"));
        double speed = AbilityConfig.getDouble("ArdentArmor.ShrapnelBoltShardSpeed");
        double range = AbilityConfig.getDouble("ArdentArmor.ShrapnelBoltRange");
        double spread = Math.tan(Math.toRadians(AbilityConfig.getDouble("ArdentArmor.ShrapnelBoltSpread")));
        for (Vector direction : getConeDirections(forward, spread, shards)) {
            Location start = at.clone();
            projectiles.add(new Projectile(shooter.getUniqueId(), Material.IRON_INGOT, true, true, ignored, start,
                    direction.multiply(speed), range, spawnDisplay(start, Material.IRON_NUGGET, 0.3f)));
        }

        AranarthiumUtils.playSound(shooter, at, Sound.ENTITY_RAVAGER_STEP, 0.5f, 0.9f);
        AranarthiumUtils.spawn(shooter, Particle.CRIT, at, 8, 0.15, 0.15, 0.15, 0.2, null);
        AranarthiumUtils.spawn(shooter, Particle.DUST, at, 6, 0.2, 0.2, 0.2, 0, MetalStrips.getMetalDust(Material.IRON_INGOT));
        startTask();
    }

    /**
     * Plays a shield clang to a wearer whenever they take damage.
     *
     * @param e The event.
     */
    public static void playHurtSound(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player player && isWearer(player)) {
            AranarthiumUtils.playWearerSound(player, player.getLocation(), Sound.ITEM_SHIELD_BLOCK, 0.4f, 0.7f);
        }
    }

    /**
     * Multiplies the drops of a mob a wearer kills by 1.5, rounded up. Worn armor, held items, saddles, horse armor and
     * armor stands are never multiplied.
     *
     * @param e The event.
     */
    public static void applyExtraMobDrops(EntityDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (Objects.isNull(killer) || !isWearer(killer)) {
            return;
        }

        EntityEquipment equipment = e.getEntity().getEquipment();
        List<ItemStack> equipmentList = new ArrayList<>(Arrays.asList(equipment.getArmorContents()));
        equipmentList.add(equipment.getItemInMainHand());
        equipmentList.add(equipment.getItemInOffHand());

        for (ItemStack drop : e.getDrops()) {
            // Avoid duplicating worn armor or held items
            if (equipmentList.contains(drop)) {
                continue;
            }
            // Skip saddles, horse armor, and armor stands
            if (drop.getType() == Material.SADDLE
                    || drop.getType().name().contains("_ARMOR")
                    || drop.getType() == Material.ARMOR_STAND) {
                continue;
            }
            drop.setAmount((int) Math.ceil(drop.getAmount() * 1.5));
        }

        AranarthiumUtils.playWearerSound(killer, killer.getLocation(), Sound.ENTITY_RAVAGER_STEP, 0.5f, 0.9f);
    }

    /**
     * Starts or drops a wearer's Shrapnel charge when they start or stop sneaking.
     *
     * @param player The player who toggled sneak.
     * @param isSneaking True if the player started sneaking.
     */
    public static void handleShrapnelSneak(Player player, boolean isSneaking) {
        if (!isSneaking) {
            charges.remove(player.getUniqueId());
            return;
        }
        if (!canUseShrapnel(player) || findAmmoSlot(player.getInventory()) < 0) {
            return;
        }
        Long cooldownEnd = shrapnelCooldowns.get(player.getUniqueId());
        if (Objects.nonNull(cooldownEnd) && cooldownEnd > System.currentTimeMillis()) {
            return;
        }

        charges.put(player.getUniqueId(), new Charge(player.getInventory().getHeldItemSlot(), player.getWorld(), Bukkit.getCurrentTick()));
        startTask();
    }

    /**
     * Fires Shrapnel when a wearer with a full charge left-clicks. While sneaking with a sword in an unbound slot, the
     * click belongs to Shrapnel even before the charge is full, so sneak-click passives such as Tremorsense never take it.
     *
     * @param player The player who left-clicked.
     * @return True if the click was used by Shrapnel, so it should not do anything else.
     */
    public static boolean handleShrapnelClick(Player player) {
        Charge charge = charges.get(player.getUniqueId());
        if (Objects.isNull(charge) || !charge.isReady) {
            return Objects.nonNull(charge) || (player.isSneaking() && canUseShrapnel(player));
        }

        charges.remove(player.getUniqueId());
        if (!isChargeValid(player, charge)) {
            return false;
        }
        PlayerInventory inventory = player.getInventory();
        int ammoSlot = findAmmoSlot(inventory);
        if (ammoSlot < 0) {
            return false;
        }

        ItemStack ammo = inventory.getItem(ammoSlot);
        Material ingot = ammo.getType();
        ammo.setAmount(ammo.getAmount() - 1);
        inventory.setItem(ammoSlot, ammo.getAmount() > 0 ? ammo : null);
        shrapnelCooldowns.put(player.getUniqueId(), System.currentTimeMillis() + AbilityConfig.getLong("ArdentArmor.ShrapnelCooldown"));

        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        // Starts at the eye rather than ahead of it, so an ingot fired point blank at a wall cannot start past it
        Location start = eye.clone();
        double speed = AbilityConfig.getDouble("ArdentArmor.ShrapnelIngotSpeed");
        double splitDistance = AbilityConfig.getDouble("ArdentArmor.ShrapnelSplitDistance");
        projectiles.add(new Projectile(player.getUniqueId(), ingot, false, false, null, start, direction.multiply(speed), splitDistance,
                spawnDisplay(start, ingot, 0.45f)));

        AranarthiumUtils.playSound(player, eye, Sound.ENTITY_IRON_GOLEM_ATTACK, 0.8f, 1.9f);
        AranarthiumUtils.playSound(player, eye, Sound.ITEM_CROSSBOW_SHOOT, 0.8f, 1.5f);
        startTask();
        return true;
    }

    /**
     * Drops a player's Shrapnel charge and cooldown when they leave the server.
     *
     * @param player The player who left.
     */
    public static void clearShrapnel(Player player) {
        charges.remove(player.getUniqueId());
        shrapnelCooldowns.remove(player.getUniqueId());
    }

    /**
     * Provides whether every condition to charge or fire Shrapnel holds: a metalbending wearer able to bend, outside
     * the creative worlds and spectator mode, holding a sword in a slot with no ability bound.
     */
    private static boolean canUseShrapnel(Player player) {
        if (!isWearer(player) || !player.isOnline() || player.isDead()) {
            return false;
        }
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        World world = player.getWorld();
        if (world.getName().equalsIgnoreCase("creative") || BendingPlayer.isWorldDisabled(world)
                || AranarthBendingUtils.isBendingBlockedAtLocation(player, player.getLocation())) {
            return false;
        }
        if (!player.getInventory().getItemInMainHand().getType().name().endsWith("_SWORD")) {
            return false;
        }

        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bendingPlayer) || !bendingPlayer.hasSubElement(Element.METAL) || !bendingPlayer.isToggled()
                || !bendingPlayer.isElementToggled(Element.EARTH)) {
            return false;
        }
        if (bendingPlayer.isChiBlocked() || bendingPlayer.isParalyzed() || bendingPlayer.isBloodbent()
                || bendingPlayer.isControlledByMetalClips()) {
            return false;
        }
        String boundAbility = bendingPlayer.getAbilities().get(player.getInventory().getHeldItemSlot() + 1);
        return Objects.isNull(boundAbility) || boundAbility.isEmpty();
    }

    /**
     * Provides whether a charge still stands: the player is still sneaking on the same slot in the same world, with
     * ammo, and can still use Shrapnel.
     */
    private static boolean isChargeValid(Player player, Charge charge) {
        return player.isSneaking() && player.getInventory().getHeldItemSlot() == charge.slot
                && player.getWorld().equals(charge.world) && canUseShrapnel(player) && findAmmoSlot(player.getInventory()) >= 0;
    }

    /**
     * Provides the inventory slot of the ingot Shrapnel fires next: the first iron, gold or copper ingot, scanning the
     * hotbar from left to right and then the rest of the inventory.
     *
     * @return The slot, or -1 if the player carries no ammo.
     */
    private static int findAmmoSlot(PlayerInventory inventory) {
        ItemStack[] storage = inventory.getStorageContents();
        for (int slot = 0; slot < storage.length; slot++) {
            if (Objects.nonNull(storage[slot]) && AMMO_NUGGETS.containsKey(storage[slot].getType())) {
                return slot;
            }
        }
        return -1;
    }

    private static void startTask() {
        if (Objects.isNull(shrapnelTask)) {
            shrapnelTask = Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), ArdentArmorUtils::tickShrapnel, 1, 1);
        }
    }

    /**
     * Advances every Shrapnel charge and projectile by one tick, and stops itself once there is nothing left to tick.
     */
    private static void tickShrapnel() {
        tickCharges();
        tickProjectiles();
        if (charges.isEmpty() && projectiles.isEmpty() && Objects.nonNull(shrapnelTask)) {
            shrapnelTask.cancel();
            shrapnelTask = null;
        }
    }

    private static void tickCharges() {
        int now = Bukkit.getCurrentTick();
        int chargeTicks = (int) Math.max(1, AbilityConfig.getLong("ArdentArmor.ShrapnelChargeTime") / 50);
        for (Map.Entry<UUID, Charge> entry : List.copyOf(charges.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            Charge charge = entry.getValue();
            if (Objects.isNull(player) || !isChargeValid(player, charge)) {
                charges.remove(entry.getKey());
                continue;
            }

            int ammoSlot = findAmmoSlot(player.getInventory());
            Material ingot = player.getInventory().getStorageContents()[ammoSlot].getType();
            Location hand = getSwordHand(player);
            double progress = Math.min(1.0, (now - charge.startTick) / (double) chargeTicks);
            if (!charge.isReady && progress >= 1.0) {
                charge.isReady = true;
                playShrapnelReady(player, hand, ingot);
            } else if (!charge.isReady) {
                playShrapnelCharging(player, hand, ingot, progress);
            } else if ((now - charge.startTick) % 4 == 0) {
                AranarthiumUtils.spawn(player, Particle.DUST, hand, 1, 0.04, 0.04, 0.04, 0, MetalStrips.getMetalDust(ingot));
            }
        }
    }

    /**
     * Draws metal dust closing in on the sword hand as the charge fills.
     */
    private static void playShrapnelCharging(Player player, Location hand, Material ingot, double progress) {
        double radius = 0.7 * (1 - progress) + 0.08;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 2; i++) {
            double angle = random.nextDouble(Math.PI * 2);
            double elevation = random.nextDouble(-0.8, 0.8);
            Location at = hand.clone().add(Math.cos(angle) * Math.cos(elevation) * radius, Math.sin(elevation) * radius,
                    Math.sin(angle) * Math.cos(elevation) * radius);
            AranarthiumUtils.spawn(player, Particle.DUST, at, 1, 0, 0, 0, 0, MetalStrips.getMetalDust(ingot));
        }
    }

    /**
     * Shows a ring of metal and a ring of steel when the charge is full.
     */
    private static void playShrapnelReady(Player player, Location hand, Material ingot) {
        int points = 10;
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2 / points) * i;
            Location at = hand.clone().add(Math.cos(angle) * 0.3, 0, Math.sin(angle) * 0.3);
            AranarthiumUtils.spawn(player, Particle.DUST, at, 1, 0, 0, 0, 0, MetalStrips.getMetalDust(ingot));
        }
        AranarthiumUtils.spawn(player, Particle.CRIT, hand, 6, 0.1, 0.1, 0.1, 0.05, null);
        AranarthiumUtils.playSound(player, hand, Sound.BLOCK_SMITHING_TABLE_USE, 0.45f, 1.8f);
        AranarthiumUtils.playSound(player, hand, Sound.BLOCK_CHAIN_PLACE, 0.6f, 1.4f);
    }

    /**
     * Provides the position of the player's sword hand, just in front of their right side.
     */
    private static Location getSwordHand(Player player) {
        Vector facing = player.getLocation().getDirection().setY(0);
        if (facing.lengthSquared() < 1.0E-6) {
            facing = new Vector(0, 0, 1);
        }
        facing.normalize();
        Vector right = new Vector(-facing.getZ(), 0, facing.getX());
        double height = player.isSneaking() ? 0.85 : 1.0;
        return player.getLocation().add(0, height, 0).add(right.multiply(0.38)).add(facing.multiply(0.35));
    }

    private static void tickProjectiles() {
        if (projectiles.isEmpty()) {
            return;
        }

        List<Projectile> spawned = new ArrayList<>();
        Iterator<Projectile> iterator = projectiles.iterator();
        while (iterator.hasNext()) {
            Projectile projectile = iterator.next();
            if (!advance(projectile, spawned)) {
                projectile.display.remove();
                iterator.remove();
            }
        }
        projectiles.addAll(spawned);
    }

    /**
     * Moves a projectile by its speed in small steps, stopping at the first block or living entity in its way. An ingot
     * that stops bursts into nuggets, and a nugget that stops drops as an item.
     *
     * @return True if the projectile is still flying.
     */
    private static boolean advance(Projectile projectile, List<Projectile> spawned) {
        Location location = projectile.location;
        if (!location.isChunkLoaded()) {
            // Lost in unloaded chunks rather than loading them
            return false;
        }

        Vector velocity = projectile.velocity;
        double remaining = velocity.length();
        Vector stepVector = velocity.clone().normalize().multiply(STEP);
        Player owner = Bukkit.getPlayer(projectile.owner);
        while (remaining > 0) {
            double step = Math.min(STEP, remaining);
            Location next = location.clone().add(stepVector.clone().multiply(step / STEP));
            if (!next.isChunkLoaded()) {
                return false;
            }
            // Another bender's Repel field stops it like a wall, so an ingot bursts and a nugget drops before the field
            if (!next.getBlock().isPassable() || MagneticField.tryDeflect(next, projectile.owner)) {
                stop(projectile, owner, location, null, spawned);
                return false;
            }
            LivingEntity target = findTarget(next, projectile);
            if (Objects.nonNull(target)) {
                stop(projectile, owner, next, target, spawned);
                return false;
            }

            location.setX(next.getX());
            location.setY(next.getY());
            location.setZ(next.getZ());
            projectile.distance += step;
            if (projectile.distance >= projectile.maxDistance) {
                stop(projectile, owner, location, null, spawned);
                return false;
            }
            remaining -= step;
        }

        projectile.display.teleport(location);
        if (Objects.nonNull(owner) && owner.getWorld().equals(location.getWorld())) {
            AranarthiumUtils.spawn(owner, Particle.DUST, location, 1, 0.02, 0.02, 0.02, 0, MetalStrips.getMetalDust(projectile.ingot));
        }
        return true;
    }

    /**
     * Provides the first living entity a projectile at this position touches, other than its owner, their mount and
     * entities that cannot be hurt.
     */
    private static LivingEntity findTarget(Location at, Projectile projectile) {
        Vector point = at.toVector();
        for (Entity entity : at.getWorld().getNearbyEntities(at, 1.5, 1.5, 1.5)) {
            if (!(entity instanceof LivingEntity living) || entity.getUniqueId().equals(projectile.owner) || entity instanceof ArmorStand) {
                continue;
            }
            if (entity.getUniqueId().equals(projectile.ignored)) {
                continue;
            }
            if (living.isDead() || living.getPassengers().stream().anyMatch(passenger -> passenger.getUniqueId().equals(projectile.owner))) {
                continue;
            }
            if (living instanceof Player player && (player.getGameMode() == GameMode.SPECTATOR || player.getGameMode() == GameMode.CREATIVE)) {
                continue;
            }
            if (living.getBoundingBox().expand(NUGGET_HIT_MARGIN).contains(point)) {
                return living;
            }
        }
        return null;
    }

    /**
     * Ends a projectile's flight: an ingot bursts into nuggets, and a nugget damages what it hit and drops.
     */
    private static void stop(Projectile projectile, Player owner, Location at, LivingEntity target, List<Projectile> spawned) {
        if (!projectile.isNugget) {
            burst(projectile, owner, at, spawned);
            return;
        }

        if (Objects.nonNull(target) && Objects.nonNull(owner) && owner.getWorld().equals(target.getWorld())) {
            damage(owner, target, projectile, at);
        }
        // Crossbow shards cost no ammo, so they never drop
        if (!projectile.isBoltShard) {
            dropNugget(projectile, at);
        }
    }

    /**
     * Splits an ingot into its nuggets, sent out in a cone around the ingot's path.
     */
    private static void burst(Projectile ingot, Player owner, Location at, List<Projectile> spawned) {
        int nuggets = Math.clamp(AbilityConfig.getInt("ArdentArmor.ShrapnelNuggets"), 1, NUGGETS_PER_INGOT);
        double speed = AbilityConfig.getDouble("ArdentArmor.ShrapnelNuggetSpeed");
        double range = AbilityConfig.getDouble("ArdentArmor.ShrapnelRange");
        double spread = Math.tan(Math.toRadians(AbilityConfig.getDouble("ArdentArmor.ShrapnelSpread")));
        Material nugget = AMMO_NUGGETS.get(ingot.ingot);
        for (Vector direction : getConeDirections(ingot.velocity.clone().normalize(), spread, nuggets)) {
            Location start = at.clone();
            spawned.add(new Projectile(ingot.owner, ingot.ingot, true, false, null, start, direction.multiply(speed), range,
                    spawnDisplay(start, nugget, 0.3f)));
        }

        World world = at.getWorld();
        AranarthiumUtils.playSound(owner, at, Sound.BLOCK_CHAIN_BREAK, 0.9f, 1.3f);
        AranarthiumUtils.playSound(owner, at, Sound.ENTITY_ITEM_BREAK, 0.6f, 1.6f);
        if (Objects.nonNull(owner) && owner.getWorld().equals(world)) {
            AranarthiumUtils.spawn(owner, Particle.CRIT, at, 10, 0.15, 0.15, 0.15, 0.2, null);
            AranarthiumUtils.spawn(owner, Particle.DUST, at, 8, 0.2, 0.2, 0.2, 0, MetalStrips.getMetalDust(ingot.ingot));
        }
    }

    /**
     * Provides random directions spread evenly over a cone around the forward direction.
     *
     * @param forward The normalized direction at the cone's center.
     * @param spread The tangent of the cone's half angle.
     * @param count The number of directions.
     * @return The normalized directions.
     */
    private static List<Vector> getConeDirections(Vector forward, double spread, int count) {
        Vector right = forward.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 1.0E-6) {
            right = new Vector(1, 0, 0);
        }
        right.normalize();
        Vector up = right.clone().crossProduct(forward).normalize();

        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<Vector> directions = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble(Math.PI * 2);
            double offset = spread * Math.sqrt(random.nextDouble());
            directions.add(forward.clone().add(right.clone().multiply(Math.cos(angle) * offset))
                    .add(up.clone().multiply(Math.sin(angle) * offset)).normalize());
        }
        return directions;
    }

    /**
     * Damages the target as the shooter, so every protection rule for the shooter's attacks applies. Each nugget
     * ignores the target's hurt cooldown so every nugget of a burst counts. Metalbending nuggets also respect where
     * bending is blocked, while crossbow shards follow only the rules of a normal attack.
     */
    private static void damage(Player owner, LivingEntity target, Projectile projectile, Location at) {
        double damage;
        if (projectile.isBoltShard) {
            damage = AbilityConfig.getDouble("ArdentArmor.ShrapnelBoltShardDamage");
        } else {
            if (AranarthBendingUtils.isBendingBlockedAtLocation(owner, target.getLocation())) {
                return;
            }
            damage = AbilityConfig.getDouble("ArdentArmor.ShrapnelNuggetDamage") * MetalStrips.getMetalDamageMultiplier(projectile.ingot);
        }

        DamageSource source = DamageSource.builder(DamageType.THROWN).withCausingEntity(owner).withDirectEntity(owner)
                .withDamageLocation(at).build();
        target.setNoDamageTicks(0);
        target.damage(damage, source);
        AranarthiumUtils.playSound(owner, at, Sound.BLOCK_METAL_HIT, 0.5f, 1.8f);
    }

    /**
     * Drops a nugget as an item where it stopped, so the ammo can be picked back up.
     */
    private static void dropNugget(Projectile projectile, Location at) {
        Item item = at.getWorld().dropItem(at, new ItemStack(AMMO_NUGGETS.get(projectile.ingot)));
        item.setVelocity(new Vector(0, 0, 0));
    }

    /**
     * Spawns the item display that shows a projectile in flight. It is never an item, so it can never be picked up,
     * and it is not saved with the chunk.
     */
    private static ItemDisplay spawnDisplay(Location at, Material material, float scale) {
        return at.getWorld().spawn(at, ItemDisplay.class, display -> {
            display.setItemStack(new ItemStack(material));
            display.setPersistent(false);
            display.setTeleportDuration(1);
            display.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(scale, scale, scale),
                    new AxisAngle4f()));
        });
    }

    /**
     * Raises the damage of a wearer's Metal ability with Spiked strikes while they are below the health threshold.
     * Like the rank multiplier, it does not apply in the Arena.
     *
     * @param e The event.
     */
    public static void applySpikedStrikes(AbilityDamageEntityEvent e) {
        Player caster = getMetalbendingWearer(e);
        if (Objects.isNull(caster)) {
            return;
        }
        double maxHealth = caster.getAttribute(Attribute.MAX_HEALTH).getValue();
        if (caster.getHealth() >= maxHealth * AbilityConfig.getDouble("ArdentArmor.SpikedStrikesHealthThreshold")) {
            return;
        }

        e.setDamage(e.getDamage() * AbilityConfig.getDouble("ArdentArmor.SpikedStrikesMultiplier"));
    }

    /**
     * Takes time off a wearer's other Metal cooldowns with Momentum, on the first hit of each Metal ability cast.
     *
     * @param e The event.
     */
    public static void applyMomentum(AbilityDamageEntityEvent e) {
        Player caster = getMetalbendingWearer(e);
        if (Objects.isNull(caster) || !momentumCasts.add(e.getAbility())) {
            return;
        }

        long reduction = AbilityConfig.getLong("ArdentArmor.MomentumReduction");
        AranarthBendingUtils.shortenCooldowns(caster, Element.METAL, reduction, e.getAbility().getName());
    }

    /**
     * Provides the caster of a Metal ability hit if they are a metalbending Ardent wearer outside the Arena, where the
     * Ardent Metal boosts never apply so fights there stay even.
     *
     * @return The caster, or null if the hit is not from a metalbending wearer's Metal ability or is in the Arena.
     */
    private static Player getMetalbendingWearer(AbilityDamageEntityEvent e) {
        Ability ability = e.getAbility();
        if (Objects.isNull(ability) || !(ability instanceof MetalAbility || Element.METAL.equals(ability.getElement()))) {
            return null;
        }
        Player caster = ability.getPlayer();
        if (Objects.isNull(caster) || !isWearer(caster) || AranarthiumUtils.isInArena(caster)) {
            return null;
        }
        return AranarthiumUtils.hasSubElement(caster, Element.METAL) ? caster : null;
    }

    /**
     * Represents a wearer's Shrapnel charge.
     */
    private static class Charge {

        private final int slot;
        private final World world;
        private final int startTick;
        private boolean isReady;

        /**
         * Creates a charge that starts now.
         *
         * @param slot The hotbar slot of the sword being charged.
         * @param world The world the charge started in.
         * @param startTick The server tick the charge started on.
         */
        private Charge(int slot, World world, int startTick) {
            this.slot = slot;
            this.world = world;
            this.startTick = startTick;
        }
    }

    /**
     * Represents a Shrapnel ingot or nugget, or a crossbow bolt's shard, in flight.
     */
    private static class Projectile {

        private final UUID owner;
        private final Material ingot;
        private final boolean isNugget;
        /** True for a shard of a crossbow bolt, which costs no ammo and never drops. */
        private final boolean isBoltShard;
        /** The UUID of the entity this projectile passes through, or null. */
        private final UUID ignored;
        private final Location location;
        private final Vector velocity;
        private final double maxDistance;
        private final ItemDisplay display;
        private double distance;

        /**
         * Creates a projectile at its starting point.
         *
         * @param owner The UUID of the player who fired it.
         * @param ingot The ingot that was fired, also for its nuggets.
         * @param isNugget True for a nugget or shard, false for the ingot.
         * @param isBoltShard True for a shard of a crossbow bolt.
         * @param ignored The UUID of the entity it passes through, or null.
         * @param location Where it starts.
         * @param velocity Its velocity, in blocks per tick.
         * @param maxDistance How far it may fly before it stops.
         * @param display The item display that shows it.
         */
        private Projectile(UUID owner, Material ingot, boolean isNugget, boolean isBoltShard, UUID ignored, Location location,
                Vector velocity, double maxDistance, ItemDisplay display) {
            this.owner = owner;
            this.ingot = ingot;
            this.isNugget = isNugget;
            this.isBoltShard = isBoltShard;
            this.ignored = ignored;
            this.location = location;
            this.velocity = velocity;
            this.maxDistance = maxDistance;
            this.display = display;
        }
    }
}
