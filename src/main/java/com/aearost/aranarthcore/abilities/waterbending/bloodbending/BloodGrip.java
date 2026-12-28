package com.aearost.aranarthcore.abilities.waterbending.bloodbending;

import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AquaticArmorUtils;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.BloodbendingUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.BloodAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class BloodGrip extends BloodAbility implements AddonAbility {

    /** Drag speed of a target whose heaviest armor is iron. */
    private static final double IRON_DRAG_SPEED = 0.3;
    /** Armor weight of a full set of iron armor. */
    private static final double FULL_IRON_ARMOR_WEIGHT = 4.0;

    public enum Phase {CHARGING, CONTROLLING}

    private double flingStrength;
    private double maxFlingHorizontal;
    private double maxFlingVertical;
    private double flingArmorDrag;
    private static final double DRAG_DEAD_ZONE = 1.2;
    private double hitRadius;

    private static final Set<EntityType> UNDEAD_TYPES = EnumSet.of(
            EntityType.ZOMBIE,
            EntityType.ZOMBIE_VILLAGER,
            EntityType.ZOMBIE_HORSE,
            EntityType.HUSK,
            EntityType.DROWNED,
            EntityType.SKELETON,
            EntityType.SKELETON_HORSE,
            EntityType.STRAY,
            EntityType.WITHER_SKELETON,
            EntityType.WITHER,
            EntityType.PHANTOM,
            EntityType.ZOGLIN,
            EntityType.ZOMBIFIED_PIGLIN
    );

    private static final Map<UUID, BloodGrip> ACTIVE_INSTANCES = new HashMap<>();
    private static final Set<UUID> CONTROLLED_PLAYERS = new HashSet<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.RANGE)
    private double range;
    @Attribute(Attribute.CHARGE_DURATION)
    private long chargeDuration;
    @Attribute("ControlDuration")
    private long controlDuration;

    private Phase phase;
    private long chargeStartTime;
    private long controlStartTime;
    private LivingEntity target;
    private boolean targetAiDisabled;
    private final Set<Element> suppressedElements = new HashSet<>();

    public BloodGrip(Player player) {
        super(player);

        if (!bPlayer.canBend(this) || !BloodbendingUtils.canBloodbendNow(bPlayer)) {
            return;
        }

        this.cooldown = AbilityConfig.getLong("BloodGrip.Cooldown");
        this.range = AbilityConfig.getDouble("BloodGrip.Range");
        this.flingStrength = AbilityConfig.getDouble("BloodGrip.FlingStrength");
        this.maxFlingHorizontal = AbilityConfig.getDouble("BloodGrip.MaxFlingHorizontal");
        this.maxFlingVertical = AbilityConfig.getDouble("BloodGrip.MaxFlingVertical");
        this.flingArmorDrag = AbilityConfig.getDouble("BloodGrip.FlingArmorDrag");
        this.hitRadius = AbilityConfig.getDouble("BloodGrip.HitRadius");
        this.chargeDuration = AbilityConfig.getLong("BloodGrip.ChargeDuration");
        this.controlDuration = AbilityConfig.getLong("BloodGrip.Duration");
        AranarthBendingUtils.calculateAttributesEarly(this);

        LivingEntity found = findTarget();
        if (Objects.isNull(found)) {
            return;
        }

        this.target = found;
        this.phase = Phase.CHARGING;
        this.chargeStartTime = System.currentTimeMillis();
        this.targetAiDisabled = false;

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PHANTOM_AMBIENT, 0.4f, 1.3f);

        ACTIVE_INSTANCES.put(player.getUniqueId(), this);
        start();

        // A Bleeding tide mark from this caster's Aquatic trident lets them skip the charge-up
        if (isStarted() && AquaticArmorUtils.consumeMark(player, target)) {
            chargeStartTime -= chargeDuration;
        }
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

        // Mirrors ProjectKorra's Bloodbending, which ends without a cooldown once night is over
        if (!BloodbendingUtils.canBloodbendNow(bPlayer)) {
            remove();
            return;
        }

        if (!target.isValid()) {
            finishWithCooldown(true);
            return;
        }

        switch (phase) {
            case CHARGING -> progressCharging();
            case CONTROLLING -> progressControlling();
        }
    }

    private void progressCharging() {
        if (!player.isSneaking()) {
            finishWithCooldown();
            return;
        }

        spawnChargingParticles();

        if (System.currentTimeMillis() - chargeStartTime >= chargeDuration) {
            acquireGrip();
        }
    }

    private void acquireGrip() {
        phase = Phase.CONTROLLING;
        controlStartTime = System.currentTimeMillis();

        if (target instanceof Mob mob) {
            mob.setAI(false);
            targetAiDisabled = true;
        }

        if (target instanceof Player targetPlayer) {
            CONTROLLED_PLAYERS.add(targetPlayer.getUniqueId());
            BendingPlayer targetBP = BendingPlayer.getBendingPlayer(targetPlayer);
            if (Objects.nonNull(targetBP)) {
                for (Element element : targetBP.getElements()) {
                    if (element != Element.CHI && targetBP.isElementToggled(element)) {
                        targetBP.toggleElement(element);
                        suppressedElements.add(element);
                    }
                }
                for (Element element : targetBP.getSubElements()) {
                    if (targetBP.isElementToggled(element)) {
                        targetBP.toggleElement(element);
                        suppressedElements.add(element);
                    }
                }
            }
        }

        spawnGripBurst();
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_CONDUIT_AMBIENT, 0.9f, 0.5f);
    }

    private void progressControlling() {
        if (!player.isSneaking()) {
            finishWithCooldown();
            return;
        }

        if (System.currentTimeMillis() - controlStartTime >= controlDuration) {
            finishWithCooldown();
            return;
        }

        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, false, true, true), true);
        spawnControlParticles();
        dragTarget();
    }

    private void dragTarget() {
        Location victimLocation = target.getLocation();
        Location aimTarget = GeneralMethods.getTargetedLocation(player, 10);
        double gap = aimTarget.distance(victimLocation);
        if (gap > DRAG_DEAD_ZONE) {
            double speed = computeDragSpeed(target);
            if (target instanceof Mob) {
                // Mobs with AI disabled ignore setVelocity, so teleport them smoothly instead
                Vector toTarget = aimTarget.toVector().subtract(victimLocation.toVector()).normalize();
                Location newLoc = victimLocation.clone().add(toTarget.multiply(Math.min(speed, gap)));
                newLoc.setYaw(victimLocation.getYaw());
                newLoc.setPitch(victimLocation.getPitch());
                target.teleport(newLoc);
            } else {
                Vector v = GeneralMethods.getDirection(victimLocation, aimTarget);
                target.setVelocity(v.normalize().multiply(speed));
            }
        } else {
            if (!(target instanceof Mob)) {
                target.setVelocity(new Vector(0, 0, 0));
            }
        }
        target.setFallDistance(0.0F);
    }

    /**
     * Returns the drag speed for the target based on the heaviest armor tier worn.
     */
    private double computeDragSpeed(LivingEntity entity) {
        if (isArenaPlayer(entity)) {
            return IRON_DRAG_SPEED;
        }

        ItemStack[] pieces;
        if (entity instanceof Player p) {
            pieces = p.getInventory().getArmorContents();
        } else {
            EntityEquipment eq = entity.getEquipment();
            if (Objects.isNull(eq)) {
                return 0.4;
            }
            pieces = new ItemStack[]{eq.getHelmet(), eq.getChestplate(), eq.getLeggings(), eq.getBoots()};
        }
        int maxTier = 0;
        for (ItemStack piece : pieces) {
            if (Objects.isNull(piece) || piece.getType() == Material.AIR) {
                continue;
            }
            String name = piece.getType().name();
            int tier;
            if (name.startsWith("NETHERITE_")) {
                tier = 4;
            } else if (name.startsWith("DIAMOND_")) {
                tier = 3;
            } else if (name.startsWith("IRON_") || name.startsWith("GOLDEN_")) {
                tier = 2;
            } else if (name.startsWith("LEATHER_") || name.startsWith("CHAINMAIL_")) {
                tier = 1;
            } else {
                tier = 0;
            }
            if (tier > maxTier) {
                maxTier = tier;
            }
        }
        return switch (maxTier) {
            case 4 -> 0.1;
            case 3 -> 0.2;
            case 2 -> IRON_DRAG_SPEED;
            case 1 -> 0.4;
            default -> 0.5;
        };
    }

    private void spawnChargingParticles() {
        Location center = target.getLocation().add(0, target.getHeight() / 2.0, 0);
        double elapsed = (System.currentTimeMillis() - chargeStartTime) / 1000.0;
        int points = 8;

        for (int i = 0; i < points; i++) {
            double angle = (2.0 * Math.PI / points) * i + elapsed * 3.0;
            double radius = 0.55;
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            double y = Math.sin(elapsed * 4.0 + i) * 0.35;
            AranarthBendingUtils.spawnParticle(center.getWorld(), Particle.DUST, center.clone().add(x, y, z), 1, 0, 0, 0, 0, AranarthBendingUtils.BLOOD_DUST);
        }
    }

    private void spawnGripBurst() {
        Location center = target.getLocation().add(0, target.getHeight() / 2.0, 0);
        int burstPoints = 24;

        for (int i = 0; i < burstPoints; i++) {
            double yaw = (2.0 * Math.PI / burstPoints) * i;
            double pitch = Math.PI * (i % 3) / 3.0 - Math.PI / 2.0;
            double x = Math.cos(pitch) * Math.cos(yaw);
            double y = Math.sin(pitch);
            double z = Math.cos(pitch) * Math.sin(yaw);
            AranarthBendingUtils.spawnParticle(center.getWorld(), Particle.DUST, center.clone().add(x, y, z), 1, 0, 0, 0, 0,
                    AranarthBendingUtils.BLOOD_DUST_BRIGHT);
        }
    }

    private void spawnControlParticles() {
        Location center = target.getLocation().add(0, target.getHeight() / 2.0, 0);
        long tick = System.currentTimeMillis() / 50L;
        double baseAngle = (tick % 72) * (2.0 * Math.PI / 72.0);
        int points = 10;

        for (int i = 0; i < points; i++) {
            double angle = baseAngle + (2.0 * Math.PI / points) * i;
            double x = Math.cos(angle) * 0.6;
            double z = Math.sin(angle) * 0.6;
            AranarthBendingUtils.spawnParticle(center.getWorld(), Particle.DUST, center.clone().add(x, 0, z), 1, 0, 0, 0, 0, AranarthBendingUtils.BLOOD_DUST);
        }
    }

    /**
     * Determines whether the entity is a player in the arena, where everyone is treated as wearing a full set of iron
     * armor since arena kits have no armor.
     */
    private boolean isArenaPlayer(LivingEntity entity) {
        return entity instanceof Player && entity.getWorld().getName().equalsIgnoreCase("arena");
    }

    /**
     * Returns the armor weight contribution of a single armor piece used to scale drag.
     */
    private double getArmorPieceWeight(ItemStack piece) {
        if (Objects.isNull(piece) || piece.getType() == Material.AIR) {
            return 0;
        }
        String name = piece.getType().name();
        if (name.startsWith("NETHERITE_")) {
            return 2.0;
        }
        if (name.startsWith("DIAMOND_") || piece.getType() == Material.ELYTRA) {
            return 1.5;
        }
        if (name.startsWith("IRON_") || name.startsWith("GOLDEN_")) {
            return 1.0;
        }
        if (name.startsWith("LEATHER_") || name.startsWith("CHAINMAIL_")) {
            return 0.5;
        }
        return 0;
    }

    /**
     * Returns the total armor weight for an entity across all four equipment slots.
     */
    private double getArmorWeight(LivingEntity entity) {
        if (isArenaPlayer(entity)) {
            return FULL_IRON_ARMOR_WEIGHT;
        }

        double weight = 0;
        if (entity instanceof Player p) {
            for (ItemStack piece : p.getInventory().getArmorContents()) {
                weight += getArmorPieceWeight(piece);
            }
        } else {
            EntityEquipment eq = entity.getEquipment();
            if (Objects.nonNull(eq)) {
                weight += getArmorPieceWeight(eq.getHelmet());
                weight += getArmorPieceWeight(eq.getChestplate());
                weight += getArmorPieceWeight(eq.getLeggings());
                weight += getArmorPieceWeight(eq.getBoots());
            }
        }
        return weight;
    }

    /**
     * Performs a ray trace from the caster's eye outward to find the nearest valid target within range.
     */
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
            if (UNDEAD_TYPES.contains(entity.getType())) {
                continue;
            }
            if (!entity.isValid()) {
                continue;
            }
            if (entity instanceof Player targetPlayer && CONTROLLED_PLAYERS.contains(targetPlayer.getUniqueId())) {
                continue;
            }
            if (entity instanceof Player targetPlayer && !DominionUtils.canAttackPlayer(player, targetPlayer)) {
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

    /**
     * Flings the target in the caster's current look direction with strong knockback.
     */
    public void onLeftClick() {
        if (phase != Phase.CONTROLLING) {
            return;
        }

        Vector flingDir = player.getEyeLocation().getDirection().normalize();
        Vector velocity = flingDir.multiply(flingStrength);

        // Reduce throw caps by armor weight (heavier armor = shorter throw)
        double weight = getArmorWeight(target);
        double flingFactor = 1.0 / (1.0 + weight * flingArmorDrag);
        double effectiveMaxH = maxFlingHorizontal * flingFactor;
        double effectiveMaxV = maxFlingVertical * flingFactor;

        double hLen = Math.sqrt(velocity.getX() * velocity.getX() + velocity.getZ() * velocity.getZ());
        if (hLen > effectiveMaxH) {
            double scale = effectiveMaxH / hLen;
            velocity.setX(velocity.getX() * scale);
            velocity.setZ(velocity.getZ() * scale);
        }
        if (velocity.getY() > effectiveMaxV) {
            velocity.setY(effectiveMaxV);
        }

        target.setVelocity(velocity);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1.0f, 0.8f);
        BendingMotionUtils.play(this);

        finishWithCooldown();
    }

    /**
     * Ends the ability immediately with the cooldown applied.
     */
    public void cancelFromDamage() {
        finishWithCooldown();
    }

    public void endWithCooldown() {
        finishWithCooldown();
    }

    private void finishWithCooldown() {
        finishWithCooldown(false);
    }

    /**
     * Applies the cooldown and ends the ability, refunding part of the cooldown with Aquatic Ebb if the target broke free.
     *
     * @param brokeFree True if the target died or escaped before the ability finished on its own.
     */
    private void finishWithCooldown(boolean brokeFree) {
        bPlayer.addCooldown(this, AquaticArmorUtils.getEbbCooldown(player, cooldown, brokeFree));
        remove();
    }

    private void restoreTarget() {
        if (Objects.isNull(target)) {
            return;
        }
        if (targetAiDisabled && target instanceof Mob mob) {
            mob.setAI(true);
            targetAiDisabled = false;
        }
        if (target instanceof Player targetPlayer) {
            CONTROLLED_PLAYERS.remove(targetPlayer.getUniqueId());
            if (!suppressedElements.isEmpty()) {
                BendingPlayer targetBP = BendingPlayer.getBendingPlayer(targetPlayer);
                if (Objects.nonNull(targetBP)) {
                    for (Element element : suppressedElements) {
                        if (!targetBP.isElementToggled(element)) {
                            targetBP.toggleElement(element);
                        }
                    }
                }
                suppressedElements.clear();
            }
        }
    }

    @Override
    public void remove() {
        if (!isRemoved() && phase == Phase.CONTROLLING) {
            AquaticArmorUtils.slowToRecover(player, target);
        }
        restoreTarget();
        ACTIVE_INSTANCES.remove(player.getUniqueId());
        super.remove();
    }

    @Override
    public void stop() {
        restoreTarget();
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.containsKey(uuid);
    }

    public static BloodGrip getActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.get(uuid);
    }

    public static boolean isControlled(UUID targetUuid) {
        return CONTROLLED_PLAYERS.contains(targetUuid);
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
        return "BloodGrip";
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
        return "Seize control of a target's body, and control their movements as you wish. " +
                "Once gripped, the target is frozen in place and dragged wherever you look - " +
                "though heavier armor slows how quickly they can be moved.\n" +
                ChatUtils.translateToColor("&fUsage: Sneak (on target) > Drag Mouse (controlling) > Left-Click (throw)");
    }
}
