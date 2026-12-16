package com.aearost.aranarthcore.abilities.earthbending.metalbending;

import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.ElementalAbility;
import com.projectkorra.projectkorra.ability.MetalAbility;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Represents the MagneticField metal passive, started by double-tapping sneak while looking up and held for as long as the
 * player keeps sneaking. In Pull mode it draws nearby metal items to the player, and in Repel mode it pushes away metal
 * items, metal falling blocks, arrows, entities carrying metal and other players' metal projectiles. Left-clicking while
 * looking down swaps the mode.
 */
public class MagneticField extends MetalAbility implements AddonAbility, PassiveAbility {

    /** Parts of a material's name that make it a metal item, such as {@code IRON} in {@code IRON_SWORD}. */
    private static final Set<String> METAL_NAME_TOKENS = Set.of("ANVIL", "BUCKET", "CAULDRON", "CHAIN", "CHAINMAIL", "COPPER", "GOLD", "GOLDEN",
            "HOPPER", "IRON", "LANTERN", "MINECART", "NETHERITE", "RAIL");
    /** Parts of a material's name that rule it out even with a metal part, such as golden apples and spawn eggs. */
    private static final Set<String> NON_METAL_NAME_TOKENS = Set.of("APPLE", "CARROT", "COMMAND", "EGG", "JACK", "SEA", "TEMPLATE");
    /** Metal items whose names have no metal part. */
    private static final Set<Material> UNNAMED_METAL_ITEMS = Set.of(Material.CLOCK, Material.COMPASS, Material.FLINT_AND_STEEL,
            Material.HEAVY_WEIGHTED_PRESSURE_PLATE, Material.LIGHT_WEIGHTED_PRESSURE_PLATE, Material.LIGHTNING_ROD, Material.MACE, Material.QUARTZ,
            Material.RECOVERY_COMPASS, Material.SHEARS, Material.SHIELD, Material.SPYGLASS, Material.TRIDENT);
    private static final Set<Material> NAMED_METAL_ITEMS = findNamedMetalItems();
    private static final Particle.DustOptions PULL_DUST = new Particle.DustOptions(Color.fromRGB(70, 160, 255), 0.9f);
    private static final Particle.DustOptions REPEL_DUST = new Particle.DustOptions(Color.fromRGB(230, 50, 50), 0.9f);
    private static final double ORBIT_RADIUS = 0.8;
    private static final double ORBIT_STEP = Math.PI / 10; // radians per tick
    private static final int RING_POINTS = 16;
    private static final int RING_INTERVAL = 4; // ticks

    private static final Map<UUID, MagneticField> activeFields = new HashMap<>();
    /** Player UUID - mode of their field, kept while the field is off so it comes back in the same mode. */
    private static final Map<UUID, Mode> modes = new HashMap<>();
    /** Item UUID - UUID of the player pulling it, so two fields never fight over the same item. */
    private static final Map<UUID, UUID> pullClaims = new HashMap<>();
    /** Player UUID - time of their last sneak tap while looking up, for detecting double-taps. */
    private static final Map<UUID, Long> lastTaps = new HashMap<>();

    /** Items this field pulled on its last tick. */
    private Set<UUID> claimedItems = new HashSet<>();

    @Attribute(Attribute.RANGE)
    private double pullRange;
    @Attribute(Attribute.SPEED)
    private double pullSpeed;
    private double pickupRadius;
    @Attribute("RepelRange")
    private double repelRange;
    private double repelSpeed;
    private double repelEntitySpeed;
    private boolean isPaused;
    private double orbitAngle;
    private int ticks;

    /**
     * Starts the field for the player, in the mode it was last left in.
     *
     * @param player The player.
     */
    public MagneticField(Player player) {
        super(player);

        if (Objects.isNull(bPlayer) || !canUseField(bPlayer, this)) {
            return;
        }

        pullRange = AbilityConfig.getDouble("MagneticField.PullRange");
        pullSpeed = AbilityConfig.getDouble("MagneticField.PullSpeed");
        pickupRadius = AbilityConfig.getDouble("MagneticField.PickupRadius");
        repelRange = AbilityConfig.getDouble("MagneticField.RepelRange");
        repelSpeed = AbilityConfig.getDouble("MagneticField.RepelSpeed");
        repelEntitySpeed = AbilityConfig.getDouble("MagneticField.RepelEntitySpeed");
        activeFields.put(player.getUniqueId(), this);
        start();

        player.getWorld().playSound(player, Sound.BLOCK_CONDUIT_ACTIVATE, SoundCategory.PLAYERS, 1.0F, 1.5F);
        showModeRing(getMode(player.getUniqueId()));
    }

    /**
     * Handles a sneak press. Two presses within {@code DoubleTapWindow} while looking up start the field, which then
     * lasts while the second press is held.
     *
     * @param player The player who started sneaking.
     */
    public static void handleSneakPress(Player player) {
        UUID uuid = player.getUniqueId();
        // Negative pitch is looking up
        if (player.getLocation().getPitch() > -AbilityConfig.getDouble("MagneticField.LookAngle")) {
            lastTaps.remove(uuid);
            return;
        }

        long now = System.currentTimeMillis();
        Long lastTap = lastTaps.get(uuid);
        if (Objects.isNull(lastTap) || now - lastTap > AbilityConfig.getLong("MagneticField.DoubleTapWindow")) {
            lastTaps.put(uuid, now);
            return;
        }

        lastTaps.remove(uuid);
        if (activeFields.containsKey(uuid)) {
            return;
        }
        CoreAbility abilityDef = CoreAbility.getAbility(MagneticField.class);
        if (Objects.isNull(abilityDef) || !abilityDef.isEnabled()) {
            return;
        }
        new MagneticField(player);
    }

    /**
     * Ends the player's field when they release sneak.
     *
     * @param player The player who stopped sneaking.
     */
    public static void handleSneakRelease(Player player) {
        MagneticField field = activeFields.get(player.getUniqueId());
        if (Objects.nonNull(field)) {
            field.remove();
        }
    }

    /**
     * Swaps an active field between Pull and Repel when the player left-clicks while looking down.
     *
     * @param player The player who left-clicked.
     * @return True if the click swapped the mode, so it should not do anything else.
     */
    public static boolean handleLeftClick(Player player) {
        MagneticField field = activeFields.get(player.getUniqueId());
        if (Objects.isNull(field) || player.getLocation().getPitch() < AbilityConfig.getDouble("MagneticField.LookAngle")) {
            return false;
        }

        Mode mode = getMode(player.getUniqueId()) == Mode.PULL ? Mode.REPEL : Mode.PULL;
        modes.put(player.getUniqueId(), mode);
        field.releaseClaims(new HashSet<>());
        player.getWorld().playSound(player, Sound.ITEM_LODESTONE_COMPASS_LOCK, SoundCategory.PLAYERS, 1.0F, mode == Mode.PULL ? 1.4F : 0.8F);
        field.showModeRing(mode);
        return true;
    }

    /**
     * Forgets the player's pending sneak tap.
     *
     * @param player The player.
     */
    public static void clearSneakTaps(Player player) {
        lastTaps.remove(player.getUniqueId());
    }

    /**
     * Deflects a metal projectile that has reached someone else's Repel field, playing the deflection cue. The caller
     * stops the projectile when this returns true.
     *
     * @param location Where the projectile is about to move.
     * @param shooter The UUID of the player who fired it, whose own field never deflects it.
     * @return True if the projectile was deflected.
     */
    public static boolean tryDeflect(Location location, UUID shooter) {
        if (activeFields.isEmpty()) {
            return false;
        }

        for (MagneticField field : activeFields.values()) {
            if (field.player.getUniqueId().equals(shooter) || field.isPaused || getMode(field.player.getUniqueId()) != Mode.REPEL) {
                continue;
            }
            Location center = field.getCenter();
            if (!center.getWorld().equals(location.getWorld()) || center.distanceSquared(location) > field.repelRange * field.repelRange) {
                continue;
            }

            playDeflectCue(location);
            return true;
        }
        return false;
    }

    /**
     * Checks whether an item counts as metal: any metalbendable block, plus ingots, nuggets, raw metals and metal gear.
     *
     * @param material The item's material.
     * @return True if the item is metal.
     */
    public static boolean isMetalItem(Material material) {
        return NAMED_METAL_ITEMS.contains(material) || UNNAMED_METAL_ITEMS.contains(material) || ElementalAbility.isMetal(material);
    }

    private static Set<Material> findNamedMetalItems() {
        Set<Material> materials = new HashSet<>();
        for (Material material : Material.values()) {
            if (material.name().startsWith("LEGACY_") || !material.isItem()) {
                continue;
            }

            Set<String> tokens = Set.copyOf(Arrays.asList(material.name().split("_")));
            if (tokens.stream().anyMatch(NON_METAL_NAME_TOKENS::contains)) {
                continue;
            }
            if (tokens.stream().anyMatch(METAL_NAME_TOKENS::contains)) {
                materials.add(material);
            }
        }
        return Set.copyOf(materials);
    }

    private static boolean canUseField(BendingPlayer bendingPlayer, CoreAbility ability) {
        return bendingPlayer.canBendPassive(ability) && bendingPlayer.canUsePassive(ability) && bendingPlayer.isElementToggled(Element.EARTH)
                && bendingPlayer.isPassiveToggled(Element.EARTH);
    }

    private static Mode getMode(UUID uuid) {
        return modes.getOrDefault(uuid, Mode.PULL);
    }

    /**
     * Pulls or repels metal around the player each tick, pausing while they cannot bend.
     */
    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead() || !player.isSneaking()) {
            remove();
            return;
        }

        isPaused = !canUseField(bPlayer, this) || player.getGameMode() == GameMode.SPECTATOR;
        if (isPaused) {
            releaseClaims(new HashSet<>());
            return;
        }

        Mode mode = getMode(player.getUniqueId());
        showIndicator(mode);
        if (mode == Mode.PULL) {
            pull();
        } else {
            repel();
        }
        ticks++;
    }

    /**
     * Draws metal items toward the player and puts those within {@code PickupRadius} into their inventory. Strips the
     * player fired with MetalStrips come back as clean ingots, and items another field is pulling are left alone.
     */
    private void pull() {
        Location center = getCenter();
        double rangeSquared = pullRange * pullRange;
        double pickupSquared = pickupRadius * pickupRadius;
        Set<UUID> pulledItems = new HashSet<>();

        for (Entity entity : player.getWorld().getNearbyEntities(center, pullRange, pullRange, pullRange)) {
            if (!(entity instanceof Item item)) {
                continue;
            }
            double distanceSquared = item.getLocation().distanceSquared(center);
            if (distanceSquared > rangeSquared || isClaimedByOther(item)) {
                continue;
            }

            boolean isStrip = item.getPersistentDataContainer().has(MetalStrips.getStripOwnerKey(), PersistentDataType.STRING);
            if (isStrip && !canPullStrip(item)) {
                continue;
            }
            if (!isStrip && (!isMetalItem(item.getItemStack().getType()) || !canPullItem(item))) {
                continue;
            }

            if (distanceSquared <= pickupSquared) {
                if (isStrip) {
                    collectStrip(item);
                } else {
                    collectItem(item);
                }
                if (!item.isValid()) {
                    continue;
                }
            }
            Vector toPlayer = center.toVector().subtract(item.getLocation().toVector());
            if (toPlayer.lengthSquared() == 0) {
                continue;
            }

            pulledItems.add(item.getUniqueId());
            pullClaims.put(item.getUniqueId(), player.getUniqueId());
            if (isStrip) {
                // Strips float straight back like a recall instead of dragging along the ground
                item.setGravity(false);
            }
            item.setVelocity(toPlayer.normalize().multiply(pullSpeed));
            Material dustMetal = isStrip ? MetalStrips.getStoredMaterial(item) : item.getItemStack().getType();
            AranarthBendingUtils.spawnParticle(item.getWorld(), Particle.DUST, item.getLocation(), 1, 0.05, 0.05, 0.05, 0,
                    MetalStrips.getMetalDust(dustMetal));
        }

        releaseClaims(pulledItems);
    }

    /**
     * Checks whether a MetalStrips strip may be pulled: it must be the player's own and must have landed, as a strip in
     * flight is still steered by MetalStrips.
     */
    private boolean canPullStrip(Item item) {
        String owner = item.getPersistentDataContainer().get(MetalStrips.getStripOwnerKey(), PersistentDataType.STRING);
        return player.getUniqueId().toString().equals(owner) && item.canPlayerPickup();
    }

    /**
     * Checks whether a dropped metal item may be pulled: only items the player could pick up by hand, so ability
     * projectiles such as MetalShots never become real items and protected land cannot be drained.
     */
    private boolean canPullItem(Item item) {
        if (!item.canPlayerPickup() || item.getPickupDelay() == Integer.MAX_VALUE) {
            return false;
        }
        if (Objects.nonNull(item.getOwner()) && !item.getOwner().equals(player.getUniqueId())) {
            return false;
        }
        return AranarthBendingUtils.canBendBlock(player, item.getLocation().getBlock());
    }

    private void collectStrip(Item item) {
        if (!player.getInventory().addItem(new ItemStack(MetalStrips.getStoredMaterial(item), 1)).isEmpty()) {
            // A full inventory leaves the strip hovering by the player rather than dropping it to be pulled again
            return;
        }
        MetalStrips.removeTrackedItem(item, player.getUniqueId());
        item.remove();
    }

    private void collectItem(Item item) {
        // Lets other plugins and protections refuse the pickup like a normal one
        PlayerAttemptPickupItemEvent attemptEvent = new PlayerAttemptPickupItemEvent(player, item, 0);
        Bukkit.getPluginManager().callEvent(attemptEvent);
        if (attemptEvent.isCancelled()) {
            return;
        }

        Map<Integer, ItemStack> overflow = player.getInventory().addItem(item.getItemStack().clone());
        if (overflow.isEmpty()) {
            item.remove();
            return;
        }
        // Whatever does not fit stays on the item instead of being dropped to be pulled straight back
        item.setItemStack(overflow.values().iterator().next());
    }

    private boolean isClaimedByOther(Item item) {
        UUID claimant = pullClaims.get(item.getUniqueId());
        return Objects.nonNull(claimant) && !claimant.equals(player.getUniqueId()) && activeFields.containsKey(claimant);
    }

    /**
     * Lets go of every item pulled last tick that is not in the new set, giving strips their gravity back.
     *
     * @param pulledItems The items pulled this tick.
     */
    private void releaseClaims(Set<UUID> pulledItems) {
        for (UUID itemUuid : claimedItems) {
            if (pulledItems.contains(itemUuid)) {
                continue;
            }
            if (player.getUniqueId().equals(pullClaims.get(itemUuid))) {
                pullClaims.remove(itemUuid);
            }
            Entity entity = Bukkit.getEntity(itemUuid);
            if (Objects.nonNull(entity) && entity.isValid()) {
                entity.setGravity(true);
            }
        }
        claimedItems = pulledItems;
    }

    /**
     * Pushes metal items, metal falling blocks and entities carrying metal out of the field, and turns back arrows flying
     * into it. Players are only pushed if the player could attack them.
     */
    private void repel() {
        Location center = getCenter();
        double rangeSquared = repelRange * repelRange;

        for (Entity entity : player.getWorld().getNearbyEntities(center, repelRange, repelRange, repelRange)) {
            if (entity.equals(player) || entity.getLocation().distanceSquared(center) > rangeSquared) {
                continue;
            }
            Vector away = entity.getLocation().toVector().subtract(player.getLocation().toVector());
            if (away.lengthSquared() == 0) {
                continue;
            }
            away.normalize();

            if (entity instanceof Item item) {
                // Items without gravity are ability projectiles in flight, which deflect through tryDeflect instead
                if (item.hasGravity() && isMetalItem(item.getItemStack().getType()) && !isClaimedByOther(item) && canRepelItem(item)) {
                    item.setVelocity(away.multiply(repelSpeed));
                }
            } else if (entity instanceof FallingBlock fallingBlock) {
                if (fallingBlock.hasGravity() && isMetalItem(fallingBlock.getBlockData().getMaterial())
                        && AranarthBendingUtils.canBendBlock(player, fallingBlock.getLocation().getBlock())) {
                    fallingBlock.setVelocity(away.multiply(repelSpeed));
                }
            } else if (entity instanceof AbstractArrow arrow) {
                repelArrow(arrow, center);
            } else if (entity instanceof LivingEntity living && canRepelEntity(living)) {
                // Keeps the entity's own vertical motion so the push never launches or grounds it
                Vector push = away.setY(0).normalize().multiply(repelEntitySpeed).setY(living.getVelocity().getY());
                living.setVelocity(push);
            }
        }
    }

    private boolean canRepelItem(Item item) {
        return item.getPickupDelay() != Integer.MAX_VALUE && AranarthBendingUtils.canBendBlock(player, item.getLocation().getBlock());
    }

    /**
     * Turns back an arrow or trident flying into the field. Only one heading toward the player is reversed, so it is never
     * flipped back and forth.
     */
    private void repelArrow(AbstractArrow arrow, Location center) {
        if (arrow.isInBlock() || player.equals(arrow.getShooter())) {
            return;
        }
        Vector velocity = arrow.getVelocity();
        if (velocity.dot(center.toVector().subtract(arrow.getLocation().toVector())) <= 0) {
            return;
        }

        arrow.setVelocity(velocity.multiply(-1));
        playDeflectCue(arrow.getLocation());
    }

    private boolean canRepelEntity(LivingEntity living) {
        if (living instanceof ArmorStand || living.hasMetadata("NPC") || !isCarryingMetal(living)) {
            return false;
        }
        if (living.equals(player.getVehicle()) || player.getPassengers().contains(living)) {
            return false;
        }
        if (living instanceof Player target) {
            return target.getGameMode() != GameMode.SPECTATOR && DominionUtils.canAttackPlayer(player, target);
        }
        return true;
    }

    private boolean isCarryingMetal(LivingEntity living) {
        EntityEquipment equipment = living.getEquipment();
        if (Objects.isNull(equipment)) {
            return false;
        }

        ItemStack[] carried = { equipment.getItemInMainHand(), equipment.getItemInOffHand(), equipment.getHelmet(), equipment.getChestplate(),
                equipment.getLeggings(), equipment.getBoots() };
        for (ItemStack item : carried) {
            if (Objects.nonNull(item) && isMetalItem(item.getType())) {
                return true;
            }
        }
        return false;
    }

    private static void playDeflectCue(Location location) {
        World world = location.getWorld();
        world.playSound(location, Sound.BLOCK_METAL_HIT, SoundCategory.PLAYERS, 0.8F, 1.6F);
        AranarthBendingUtils.spawnParticle(world, Particle.DUST, location, 6, 0.15, 0.15, 0.15, 0, REPEL_DUST);
    }

    /**
     * Shows which mode the field is in: two dots orbiting the player, blue for Pull and red for Repel, and in Repel a ring
     * marking the edge of the field.
     */
    private void showIndicator(Mode mode) {
        Particle.DustOptions dust = mode == Mode.PULL ? PULL_DUST : REPEL_DUST;
        Location center = getCenter();
        orbitAngle += ORBIT_STEP;
        for (int i = 0; i < 2; i++) {
            double angle = orbitAngle + Math.PI * i;
            Location dot = center.clone().add(Math.cos(angle) * ORBIT_RADIUS, 0, Math.sin(angle) * ORBIT_RADIUS);
            AranarthBendingUtils.spawnParticle(dot.getWorld(), Particle.DUST, dot, 1, 0, 0, 0, 0, dust);
        }

        if (mode == Mode.REPEL && ticks % RING_INTERVAL == 0) {
            drawRing(repelRange, dust);
        }
    }

    private void showModeRing(Mode mode) {
        drawRing(1.2, mode == Mode.PULL ? PULL_DUST : REPEL_DUST);
    }

    private void drawRing(double radius, Particle.DustOptions dust) {
        Location center = getCenter().subtract(0, 0.5, 0);
        for (int i = 0; i < RING_POINTS; i++) {
            double angle = 2 * Math.PI * i / RING_POINTS;
            Location point = center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            AranarthBendingUtils.spawnParticle(point.getWorld(), Particle.DUST, point, 1, 0, 0, 0, 0, dust);
        }
    }

    private Location getCenter() {
        return player.getLocation().add(0, 1, 0);
    }

    @Override
    public void remove() {
        super.remove();
        if (activeFields.get(player.getUniqueId()) == this) {
            activeFields.remove(player.getUniqueId());
        }
        releaseClaims(new HashSet<>());
        if (player.isOnline()) {
            player.getWorld().playSound(player, Sound.BLOCK_CONDUIT_DEACTIVATE, SoundCategory.PLAYERS, 1.0F, 1.5F);
        }
    }

    @Override
    public boolean isInstantiable() {
        return false;
    }

    @Override
    public boolean isProgressable() {
        return true;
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
        return 0;
    }

    @Override
    public Location getLocation() {
        return player.getLocation();
    }

    @Override
    public String getName() {
        return "MagneticField";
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
        return "Surround yourself with a magnetic field. Double-tap sneak while looking up and keep holding it to raise the field, "
                + "which lasts until you release sneak. While it is up, left-click while looking down to swap between Pull and Repel. "
                + "Pull (blue) draws nearby metal items, blocks, gear and your landed MetalStrips into your inventory. Repel (red) pushes "
                + "away metal items and falling blocks, turns back arrows, deflects other benders' metal projectiles and shoves away "
                + "anyone carrying metal.";
    }

    /**
     * Represents what an active field does to the metal around the player.
     */
    private enum Mode {
        PULL,
        REPEL
    }
}
