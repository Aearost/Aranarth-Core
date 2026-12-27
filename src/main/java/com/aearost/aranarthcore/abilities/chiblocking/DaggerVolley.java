package com.aearost.aranarthcore.abilities.chiblocking;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ArrowModelUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.KnivesRelicUtils;
import com.aearost.aranarthcore.utils.SpecialArrowUtils;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.ChiAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.region.RegionProtection;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.SpectralArrow;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class DaggerVolley extends ChiAbility implements AddonAbility {

    private static final double SPREAD_RADIUS = 0.24;
    private static final double NOISE = 0.03;
    private static final int[] ARROW_COUNTS = {3, 6, 9};
    private static final Map<UUID, Integer> STAGE_MAP = new HashMap<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    /** Below 0 deals the damage of the fired arrow as if shot from a fully charged bow. */
    @Attribute("MinDamage")
    private double minDamage;
    /** Below 0 deals the damage of the fired arrow as if shot from a fully charged bow. */
    @Attribute("MaxDamage")
    private double maxDamage;
    private final List<AbstractArrow> arrows = new ArrayList<>();

    public DaggerVolley(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) {
            return;
        }
        if (bPlayer.isOnCooldown(this)) {
            return;
        }

        this.minDamage = AbilityConfig.getDouble("DaggerVolley.MinDamage");
        this.maxDamage = AbilityConfig.getDouble("DaggerVolley.MaxDamage");
        start();
        if (!isRemoved()) {
            if (fire()) {
                bPlayer.addCooldown(this);
                BendingMotionUtils.play(this);
            } else {
                remove();
            }
        }
    }

    /**
     * Determines the arrow count for this stage, consumes arrows from the quiver and inventory,
     * and launches them in a diverging circular spread.
     *
     * @return {@code true} if at least one arrow was launched; {@code false} otherwise.
     */
    private boolean fire() {
        int stage = STAGE_MAP.getOrDefault(player.getUniqueId(), 0);
        int arrowCount = ARROW_COUNTS[stage];

        // Held Mai's Knives supply the whole volley instead of arrows, each knife counting as several daggers
        int heldKnives = KnivesRelicUtils.getSuppliableKnives(player);
        UUID knifeVolleyId = null;
        int toFire;
        List<ItemStack> arrowTemplates = null;
        if (heldKnives > 0) {
            toFire = Math.min(arrowCount, heldKnives * KnivesRelicUtils.DAGGERS_PER_KNIFE);
            int knivesNeeded = (toFire + KnivesRelicUtils.DAGGERS_PER_KNIFE - 1) / KnivesRelicUtils.DAGGERS_PER_KNIFE;
            int knivesTaken = KnivesRelicUtils.takeDaggerKnives(player, knivesNeeded);
            toFire = Math.min(toFire, knivesTaken * KnivesRelicUtils.DAGGERS_PER_KNIFE);
            if (toFire == 0) {
                return false;
            }
            knifeVolleyId = UUID.randomUUID();
        } else {
            List<ItemStack> typeOrder = buildArrowTypeOrder();
            if (typeOrder.isEmpty()) {
                return false;
            }

            int totalAvailable = 0;
            for (ItemStack template : typeOrder) {
                totalAvailable += countInventoryArrows(template) + countQuiverArrows(template);
            }

            toFire = Math.min(arrowCount, totalAvailable);
            if (toFire == 0) {
                return false;
            }

            // Snapshot per-arrow templates before consuming so counts are accurate
            arrowTemplates = assignArrowTemplates(typeOrder, toFire);
            consumeArrowsMultiType(typeOrder, toFire);
        }

        this.cooldown = toFire * AbilityConfig.getLong("DaggerVolley.CooldownPerArrow");
        STAGE_MAP.put(player.getUniqueId(), (stage + 1) % ARROW_COUNTS.length);

        Location eyeLoc = player.getEyeLocation();
        Vector forward = eyeLoc.getDirection().normalize();

        // Build two orthogonal axes spanning the plane perpendicular to forward so that
        // arrows can be arranged in a circle around the firing direction
        Vector right = forward.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 1e-6) {
            right = new Vector(1, 0, 0);
        }
        right.normalize();
        Vector up = right.clone().crossProduct(forward).normalize();

        ThreadLocalRandom rng = ThreadLocalRandom.current();

        for (int i = 0; i < toFire; i++) {
            double arrowDamage = rng.nextBoolean() ? maxDamage : minDamage;

            // Random point inside a disk
            double angle = rng.nextDouble(2.0 * Math.PI);
            double radius = SPREAD_RADIUS * Math.sqrt(rng.nextDouble());
            Vector perp = right.clone().multiply(Math.cos(angle))
                    .add(up.clone().multiply(Math.sin(angle)))
                    .multiply(radius);

            Vector velocity = forward.clone().multiply(AbilityConfig.getDouble("DaggerVolley.Speed"))
                    .add(perp)
                    .add(new Vector(
                            rng.nextDouble(-NOISE, NOISE),
                            rng.nextDouble(-NOISE, NOISE),
                            rng.nextDouble(-NOISE, NOISE)));

            float pitch = 1.5F + rng.nextFloat() * 0.5F;
            player.getWorld().playSound(eyeLoc, Sound.ENTITY_BREEZE_LAND, 1.0F, pitch);
            if (Objects.nonNull(knifeVolleyId)) {
                KnivesRelicUtils.throwDaggerKnife(player, velocity, knifeVolleyId, this, arrowDamage);
                continue;
            }

            ItemStack template = arrowTemplates.get(i);
            String arrowType = Objects.nonNull(template.getItemMeta())
                    ? template.getItemMeta().getPersistentDataContainer().get(CustomKeys.ARROW, PersistentDataType.STRING)
                    : null;
            AbstractArrow arrow = launchTypedArrow(template);
            arrow.setVelocity(velocity);
            arrow.setPickupStatus(AbstractArrow.PickupStatus.ALLOWED);
            arrow.setMetadata("daggervolley", new FixedMetadataValue(AranarthCore.getInstance(), arrowDamage));

            // Propagate the Aranarth arrow type so ArrowHit can apply any custom effects
            if (Objects.nonNull(arrowType)) {
                arrow.getPersistentDataContainer().set(CustomKeys.ARROW, PersistentDataType.STRING, arrowType);
                ArrowModelUtils.attach(arrow);
            }

            arrows.add(arrow);
        }

        return true;
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }

        // Remove arrows that have been picked up, hit an entity, or exceeded their flight time.
        // Ground arrows are intentionally kept tracked so remove() doesn't clean them up early.
        arrows.removeIf(arrow -> !arrow.isValid() || arrow.getTicksLived() > 200);
        if (arrows.isEmpty()) {
            remove();
        }
    }

    /**
     * Launches the correct arrow entity type for the consumed template and, for tipped arrows,
     * copies the potion effects from the item meta onto the entity so they apply on hit.
     */
    private AbstractArrow launchTypedArrow(ItemStack template) {
        if (template.getType() == Material.SPECTRAL_ARROW) {
            SpectralArrow arrow = player.launchProjectile(SpectralArrow.class);
            arrow.setItemStack(template.clone());
            return arrow;
        }
        Arrow arrow = player.launchProjectile(Arrow.class);
        arrow.setItemStack(template.clone());
        if (template.getType() == Material.TIPPED_ARROW
                && template.getItemMeta() instanceof PotionMeta meta) {
            if (Objects.nonNull(meta.getBasePotionType())) {
                arrow.setBasePotionType(meta.getBasePotionType());
            }
            for (PotionEffect effect : meta.getCustomEffects()) {
                arrow.addCustomEffect(effect, true);
            }
        }
        return arrow;
    }

    /**
     * Cancels vanilla arrow damage, resets invincibility frames, and applies the rolled damage
     * value for this arrow through ProjectKorra's damage pipeline.
     *
     * @param entity The living entity struck by the arrow.
     * @param arrow The DaggerVolley arrow projectile.
     */
    public void damageEntityFromArrow(LivingEntity entity, AbstractArrow arrow) {
        if (!(arrow.getShooter() instanceof Player shooter)) {
            return;
        }
        if (RegionProtection.isRegionProtected(shooter, arrow.getLocation(), "DaggerVolley")) {
            return;
        }

        double arrowDamage = (double) arrow.getMetadata("daggervolley").get(0).value();
        if (arrowDamage < 0) {
            arrowDamage = SpecialArrowUtils.getFullBowDamage(arrow, entity);
        }
        arrow.remove();
        arrows.remove(arrow);
        if (arrowDamage <= 0) {
            return;
        }

        entity.setNoDamageTicks(0);
        DamageHandler.damageEntity(entity, arrowDamage, this);
    }

    /**
     * Returns arrow type templates in priority order.
     */
    private List<ItemStack> buildArrowTypeOrder() {
        List<ItemStack> order = new ArrayList<>();

        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (Objects.nonNull(item) && isArrowMaterial(item.getType())) {
                ItemStack template = item.clone();
                template.setAmount(1);
                if (order.stream().noneMatch(t -> t.isSimilar(template))) {
                    order.add(template);
                }
            }
        }

        if (AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
            List<ItemStack> quiverArrows = ap.getArrows();
            if (Objects.nonNull(quiverArrows)) {
                for (ItemStack item : quiverArrows) {
                    if (Objects.nonNull(item) && item.getAmount() > 0 && isArrowMaterial(item.getType())) {
                        ItemStack template = item.clone();
                        template.setAmount(1);
                        if (order.stream().noneMatch(t -> t.isSimilar(template))) {
                            order.add(template);
                        }
                    }
                }
            }
        }

        return order;
    }

    /**
     * Counts arrows matching the template in the player's inventory.
     */
    private int countInventoryArrows(ItemStack template) {
        int count = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (Objects.nonNull(item) && item.isSimilar(template)) {
                count += item.getAmount();
            }
        }
        return count;
    }

    /**
     * Counts arrows matching the template in the player's quiver.
     */
    private int countQuiverArrows(ItemStack template) {
        if (!AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            return 0;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        List<ItemStack> quiverArrows = ap.getArrows();
        if (Objects.isNull(quiverArrows)) {
            return 0;
        }
        int count = 0;
        for (ItemStack item : quiverArrows) {
            if (Objects.nonNull(item) && item.isSimilar(template)) {
                count += item.getAmount();
            }
        }
        return count;
    }

    /**
     * Builds a per-arrow template list.
     */
    private List<ItemStack> assignArrowTemplates(List<ItemStack> typeOrder, int toFire) {
        List<ItemStack> result = new ArrayList<>(toFire);
        int remaining = toFire;

        for (ItemStack template : typeOrder) {
            if (remaining <= 0) {
                break;
            }
            int fromQuiver = Math.min(countQuiverArrows(template), remaining);
            for (int i = 0; i < fromQuiver; i++) {
                result.add(template);
            }
            remaining -= fromQuiver;

            if (remaining <= 0) {
                break;
            }
            int fromInv = Math.min(countInventoryArrows(template), remaining);
            for (int i = 0; i < fromInv; i++) {
                result.add(template);
            }
            remaining -= fromInv;
        }

        return result;
    }

    /**
     * Consumes the needed amount of arrows across all types in priority order.
     */
    private void consumeArrowsMultiType(List<ItemStack> typeOrder, int needed) {
        boolean survivalWorld = AranarthUtils.isSurvivalWorld(player.getWorld().getName());
        AranarthPlayer ap = survivalWorld ? AranarthUtils.getPlayer(player.getUniqueId()) : null;
        List<ItemStack> quiverArrows = (Objects.nonNull(ap)) ? ap.getArrows() : null;
        boolean quiverModified = false;

        ItemStack[] contents = player.getInventory().getStorageContents();

        for (ItemStack template : typeOrder) {
            if (needed <= 0) {
                break;
            }

            // Quiver first
            if (Objects.nonNull(quiverArrows)) {
                for (ItemStack item : quiverArrows) {
                    if (needed <= 0) {
                        break;
                    }
                    if (Objects.nonNull(item) && item.isSimilar(template)) {
                        int take = Math.min(item.getAmount(), needed);
                        item.setAmount(item.getAmount() - take);
                        needed -= take;
                        quiverModified = true;
                    }
                }
            }

            // Then inventory
            for (ItemStack item : contents) {
                if (needed <= 0) {
                    break;
                }
                if (Objects.nonNull(item) && item.isSimilar(template)) {
                    int take = Math.min(item.getAmount(), needed);
                    item.setAmount(item.getAmount() - take);
                    needed -= take;
                }
            }
        }

        player.getInventory().setStorageContents(contents);

        if (quiverModified && Objects.nonNull(ap) && Objects.nonNull(quiverArrows)) {
            quiverArrows.removeIf(item -> Objects.isNull(item) || item.getAmount() <= 0);
            ap.setArrows(quiverArrows);
            AranarthUtils.setPlayer(player.getUniqueId(), ap);
        }
    }

    private boolean isArrowMaterial(Material material) {
        return material == Material.ARROW
                || material == Material.TIPPED_ARROW
                || material == Material.SPECTRAL_ARROW;
    }

    public static void resetStage(UUID uuid) {
        STAGE_MAP.remove(uuid);
    }

    @Override
    public void remove() {
        for (AbstractArrow arrow : arrows) {
            if (arrow.isValid() && !arrow.isOnGround()) {
                arrow.remove();
            }
        }
        super.remove();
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
        return cooldown;
    }

    @Override
    public Location getLocation() {
        return player.getLocation();
    }

    @Override
    public String getName() {
        return "DaggerVolley";
    }

    @Override
    public String getDescription() {
        return "Throw a volley of daggers from your hand, firing 3 arrows "
                + "projectiles in a tight spread that fans out with distance; each dagger deals "
                + "either a half or a full heart of damage. Every successive use fires three more "
                + "daggers than the last (up to nine), then the cycle resets.\n"
                + ChatUtils.translateToColor("&fUsage: Left-click");
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
        STAGE_MAP.clear();
    }

    @Override
    public String getAuthor() {
        return "Aearost";
    }

    @Override
    public String getVersion() {
        return "1.0";
    }
}
