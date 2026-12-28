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
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

public class DaggerThrow extends ChiAbility implements AddonAbility {

    /** Damage per dagger, or below 0 to deal the damage of the thrown arrow as if shot from a fully charged bow. */
    @Attribute(Attribute.DAMAGE)
    private double damage;
    private int maxShots;
    private long shotCooldown;
    private long window;

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;

    private final List<AbstractArrow> arrows = new ArrayList<>();
    private int shots = 0;
    private long endTime;

    public DaggerThrow(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) {
            return;
        }

        cooldown = AbilityConfig.getLong("DaggerThrow.Cooldown");
        damage = AbilityConfig.getDouble("DaggerThrow.Damage");
        maxShots = AbilityConfig.getInt("DaggerThrow.Shots");
        shotCooldown = AbilityConfig.getLong("DaggerThrow.ShotCooldown");
        window = AbilityConfig.getLong("DaggerThrow.ShotWindow");

        // If an active instance exists, route the click to it for a follow-up throw
        if (hasAbility(player, DaggerThrow.class)) {
            DaggerThrow dt = getAbility(player, DaggerThrow.class);
            if (!dt.bPlayer.isOnCooldown("DaggerThrowShot") && dt.shots < dt.maxShots) {
                dt.shootArrow();
            }
            return;
        }

        if (bPlayer.isOnCooldown(this)) {
            return;
        }

        start();
        if (!isRemoved()) {
            shootArrow();
        }
    }

    private void shootArrow() {
        // Held Mai's Knives throw their own knives before any arrow is used
        boolean isKnife = KnivesRelicUtils.takeDaggerKnives(player, 1) > 0;
        ItemStack template = isKnife ? null : consumeArrow();
        if (!isKnife && Objects.isNull(template)) {
            bPlayer.addCooldown(this);
            remove();
            return;
        }

        shots++;
        endTime = System.currentTimeMillis() + window;
        bPlayer.addCooldown("DaggerThrowShot", shotCooldown);

        Location eyeLoc = player.getEyeLocation();
        Vector velocity = eyeLoc.getDirection().normalize().multiply(4.0);
        float pitch = 1.5F + ThreadLocalRandom.current().nextFloat() * 0.5F;
        player.getWorld().playSound(eyeLoc, Sound.ENTITY_BREEZE_LAND, 1.0F, pitch);
        BendingMotionUtils.play(this);
        if (isKnife) {
            KnivesRelicUtils.throwDaggerKnife(player, velocity, UUID.randomUUID(), this, damage);
            return;
        }

        AbstractArrow arrow = launchTypedArrow(template);
        arrow.setVelocity(velocity);
        arrow.setPickupStatus(AbstractArrow.PickupStatus.ALLOWED);
        arrow.setMetadata("daggerthrow", new FixedMetadataValue(AranarthCore.getInstance(), damage));

        String arrowType = Objects.nonNull(template.getItemMeta())
                ? template.getItemMeta().getPersistentDataContainer().get(CustomKeys.ARROW, PersistentDataType.STRING)
                : null;
        if (Objects.nonNull(arrowType)) {
            arrow.getPersistentDataContainer().set(CustomKeys.ARROW, PersistentDataType.STRING, arrowType);
            ArrowModelUtils.attach(arrow);
        }

        arrows.add(arrow);
    }

    /**
     * Consumes one arrow from the player's quiver (survival worlds) or inventory.
     *
     * @return a clone of the consumed arrow (amount=1), or {@code null} if none found.
     */
    private ItemStack consumeArrow() {
        if (AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
            List<ItemStack> quiverArrows = ap.getArrows();
            if (Objects.nonNull(quiverArrows)) {
                for (ItemStack item : quiverArrows) {
                    if (Objects.nonNull(item) && item.getAmount() > 0 && isArrowMaterial(item.getType())) {
                        ItemStack template = item.clone();
                        template.setAmount(1);
                        item.setAmount(item.getAmount() - 1);
                        quiverArrows.removeIf(i -> Objects.isNull(i) || i.getAmount() <= 0);
                        ap.setArrows(quiverArrows);
                        AranarthUtils.setPlayer(player.getUniqueId(), ap);
                        return template;
                    }
                }
            }
        }

        ItemStack[] contents = player.getInventory().getStorageContents();
        for (ItemStack item : contents) {
            if (Objects.nonNull(item) && isArrowMaterial(item.getType())) {
                ItemStack template = item.clone();
                template.setAmount(1);
                item.setAmount(item.getAmount() - 1);
                player.getInventory().setStorageContents(contents);
                return template;
            }
        }

        return null;
    }

    private boolean isArrowMaterial(Material material) {
        return material == Material.ARROW
                || material == Material.TIPPED_ARROW
                || material == Material.SPECTRAL_ARROW;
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
     * Cancels vanilla arrow damage and applies DaggerThrow damage through ProjectKorra's pipeline.
     *
     * @param entity The living entity struck by the arrow.
     * @param arrow The DaggerThrow arrow projectile.
     */
    public void damageEntityFromArrow(LivingEntity entity, AbstractArrow arrow) {
        if (!(arrow.getShooter() instanceof Player shooter)) {
            return;
        }
        if (RegionProtection.isRegionProtected(shooter, arrow.getLocation(), "DaggerThrow")) {
            return;
        }

        double arrowDamage = damage < 0 ? SpecialArrowUtils.getFullBowDamage(arrow, entity) : damage;
        arrow.remove();
        arrows.remove(arrow);
        if (arrowDamage <= 0) {
            return;
        }

        entity.setNoDamageTicks(0);
        DamageHandler.damageEntity(entity, arrowDamage, this);
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }

        if (System.currentTimeMillis() > endTime || shots >= maxShots) {
            bPlayer.addCooldown(this);
            remove();
            return;
        }

        arrows.removeIf(arrow -> !arrow.isValid() || arrow.getTicksLived() > 200);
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
    public List<Location> getLocations() {
        return arrows.stream().map(AbstractArrow::getLocation).collect(Collectors.toList());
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
        return "DaggerThrow";
    }

    @Override
    public String getDescription() {
        return "Left-click in rapid succession to shoot daggers (arrows) from your inventory at your target. "
                + "The arrows can be sourced either from your inventory, or from your Quiver.\n"
                + ChatUtils.translateToColor("&fUsage: Left-click (up to 5 times)");
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
    }

    @Override
    public String getAuthor() {
        return "jedk1, Cozmyc (Maintainer), Aearost (Maintainer)";
    }

    @Override
    public String getVersion() {
        return "1.0";
    }
}
