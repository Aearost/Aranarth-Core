package com.aearost.aranarthcore.abilities.avatar;

import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.DominionRank;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.AvatarAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class LightOfRaava extends AvatarAbility implements AddonAbility {

    private static final Set<EntityType> UNDEAD_TYPES = EnumSet.of(
            EntityType.ZOMBIE, EntityType.ZOMBIE_VILLAGER, EntityType.ZOMBIE_HORSE,
            EntityType.HUSK, EntityType.DROWNED, EntityType.SKELETON,
            EntityType.SKELETON_HORSE, EntityType.STRAY, EntityType.WITHER_SKELETON,
            EntityType.WITHER, EntityType.PHANTOM, EntityType.ZOGLIN,
            EntityType.ZOMBIFIED_PIGLIN
    );

    private static final Particle.DustOptions READY_WHITE_DUST = new Particle.DustOptions(Color.WHITE, 1.3f);
    private static final Particle.DustOptions READY_BLUE_DUST = new Particle.DustOptions(Color.fromRGB(85, 255, 255), 1.1f);
    private static final Particle.DustOptions BURST_WHITE_DUST = new Particle.DustOptions(Color.WHITE, 1.2f);
    private static final Particle.DustOptions BURST_BLUE_DUST = new Particle.DustOptions(Color.fromRGB(85, 255, 255), 1.1f);

    private final double avatarRange;
    private final long burstDuration;
    private final int witherDurationTicks;
    private final int regenerationDurationTicks;

    @Attribute(Attribute.CHARGE_DURATION)
    private long chargeDuration;
    @Attribute(Attribute.RANGE)
    private double range;
    @Attribute(Attribute.COOLDOWN)
    private long cooldown;

    private enum State {CHARGING, READY, BURSTING}

    private State state;
    private final int heldSlot;
    private Location burstCenter;
    private double burstRange;
    private long burstStart;
    private final Set<UUID> hitEntities = new HashSet<>();

    public LightOfRaava(Player player) {
        super(player);

        this.chargeDuration = AbilityConfig.getLong("LightOfRaava.ChargeDuration");
        this.range = AbilityConfig.getDouble("LightOfRaava.Range");
        this.cooldown = AbilityConfig.getLong("LightOfRaava.Cooldown");
        this.avatarRange = AbilityConfig.getDouble("LightOfRaava.AvatarRange");
        this.burstDuration = AbilityConfig.getLong("LightOfRaava.BurstDuration");
        this.witherDurationTicks = AbilityConfig.getInt("LightOfRaava.WitherDurationTicks");
        this.regenerationDurationTicks = AbilityConfig.getInt("LightOfRaava.RegenerationDurationTicks");
        this.state = State.CHARGING;
        this.heldSlot = player.getInventory().getHeldItemSlot();

        if (!bPlayer.canBend(this)) {
            return;
        }

        start();
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }
        switch (state) {
            case CHARGING -> {
                if (player.getInventory().getHeldItemSlot() != heldSlot) {
                    remove();
                    return;
                }
                if (!bPlayer.canBend(this)) {
                    remove();
                    return;
                }
                handleCharging();
            }
            case READY -> {
                if (player.getInventory().getHeldItemSlot() != heldSlot) {
                    remove();
                    return;
                }
                if (!bPlayer.canBend(this)) {
                    remove();
                    return;
                }
                handleReady();
            }
            case BURSTING -> handleBursting();
        }
    }

    private void handleCharging() {
        if (!player.isSneaking()) {
            remove(); // Sneak released before charge completed
            return;
        }
        if (System.currentTimeMillis() - getStartTime() >= chargeDuration) {
            state = State.READY;
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.8f);
        }
    }

    private void handleReady() {
        spawnReadyParticles();
        if (!player.isSneaking()) {
            activate();
        }
    }

    private void activate() {
        burstRange = bPlayer.isAvatarState() ? avatarRange : range;
        burstCenter = player.getLocation().add(0, 1, 0);
        burstStart = System.currentTimeMillis();
        state = State.BURSTING;

        player.getWorld().playSound(burstCenter, Sound.ENTITY_ALLAY_AMBIENT_WITH_ITEM, 1.0f, 0.4f);
        player.getWorld().playSound(burstCenter, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 0.7f, 2.0f);
        BendingMotionUtils.play(this);

        player.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_HEALTH, 1, 2));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, regenerationDurationTicks, 4));

        bPlayer.addCooldown(this);
    }

    private void handleBursting() {
        long elapsed = System.currentTimeMillis() - burstStart;
        if (elapsed >= burstDuration) {
            remove();
            return;
        }

        double progress = (double) elapsed / burstDuration;
        double currentRadius = burstRange * progress;

        spawnBurstShell(burstCenter, currentRadius);

        for (LivingEntity entity : player.getWorld().getLivingEntities()) {
            if (entity.equals(player)) {
                continue;
            }
            if (hitEntities.contains(entity.getUniqueId())) {
                continue;
            }
            if (GeneralMethods.isRegionProtectedFromBuild(this, entity.getLocation())) {
                continue;
            }

            Location entityCenter = entity.getLocation().add(0, entity.getHeight() / 2.0, 0);
            if (entityCenter.distance(burstCenter) > currentRadius) {
                continue;
            }

            hitEntities.add(entity.getUniqueId());
            boolean isHostile = isHostileTarget(entity);
            // Only the user is healed in the arena
            if (!isHostile && entity instanceof Player && entity.getWorld().getName().equalsIgnoreCase("arena")) {
                continue;
            }
            if (isHostile) {
                entity.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, witherDurationTicks, 1));
                entity.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_DAMAGE, 1, 1));
            } else {
                // Undead mobs (zombies, skeletons, etc.) are harmed by instant health - use instant damage instead
                if (UNDEAD_TYPES.contains(entity.getType())) {
                    entity.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_DAMAGE, 1, 2));
                } else {
                    entity.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_HEALTH, 1, 2));
                }
                entity.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, regenerationDurationTicks, 4));
            }
        }
    }

    private boolean isHostileTarget(LivingEntity entity) {
        if (entity instanceof Player target) {
            return canDamagePlayer(target);
        }
        if (DefenderUtils.isDefender(entity.getUniqueId())) {
            return canDamageDefender(entity.getUniqueId());
        }
        return entity instanceof Monster;
    }

    private boolean canDamagePlayer(Player target) {
        return DominionUtils.canAttackPlayer(player, target);
    }

    private boolean canDamageDefender(UUID defenderEntityId) {
        UUID defenderDominionId = DefenderUtils.getDefenderDominionId(defenderEntityId);
        Dominion defenderDominion = DominionUtils.getDominionById(defenderDominionId);
        return canDamageByDominion(defenderDominion, null);
    }

    private boolean canDamageByDominion(Dominion targetDominion, Location targetLocation) {
        Dominion casterDominion = DominionUtils.getPlayerDominion(player.getUniqueId());

        // Same dominion, check PvP flag
        if (Objects.nonNull(casterDominion) && Objects.nonNull(targetDominion) && casterDominion.isSameDominion(targetDominion)) {
            return casterDominion.isMemberPvpEnabled();
        }

        // Both belong to different dominions
        if (Objects.nonNull(casterDominion) && Objects.nonNull(targetDominion)) {
            DominionRank relation = DominionUtils.getRelationKey(casterDominion, targetDominion);
            if (relation == DominionRank.ALLIED || relation == DominionRank.TRUCED) {
                boolean casterPvp = casterDominion.getDominionPermissions().hasPermission(relation, DominionPermission.PVP);
                boolean targetPvp = targetDominion.getDominionPermissions().hasPermission(relation, DominionPermission.PVP);
                return casterPvp && targetPvp;
            }
            if (relation == DominionRank.NEUTRAL && Objects.nonNull(targetLocation)) {
                Dominion chunkDominion = DominionUtils.getDominionOfChunk(targetLocation.getChunk());
                return Objects.isNull(chunkDominion) || !chunkDominion.isSameDominion(targetDominion);
            }
            // Enemied or neutral without a location, always allowed
            return true;
        }

        // Caster has a dominion, target is a wanderer, always allowed
        if (Objects.nonNull(casterDominion)) {
            return true;
        }

        // Caster is a wanderer, target has a dominion, blocked if target is in their own land
        if (Objects.nonNull(targetDominion) && Objects.nonNull(targetLocation)) {
            Dominion chunkDominion = DominionUtils.getDominionOfChunk(targetLocation.getChunk());
            return Objects.isNull(chunkDominion) || !chunkDominion.isSameDominion(targetDominion);
        }

        // Both wanderers, always allowed
        return true;
    }

    private void spawnReadyParticles() {
        Location center = player.getLocation().add(0, 1.5, 0);
        int ringPoints = 24;
        double ringRadius = 0.65;
        for (int i = 0; i < ringPoints; i++) {
            double angle = (2.0 * Math.PI / ringPoints) * i;
            double x = Math.cos(angle) * ringRadius;
            double z = Math.sin(angle) * ringRadius;
            Location loc = center.clone().add(x, 0, z);
            Particle.DustOptions dust = (i % 2 == 0) ? READY_WHITE_DUST : READY_BLUE_DUST;
            AranarthBendingUtils.spawnParticle(loc.getWorld(), Particle.DUST, loc, 1, 0, 0, 0, 0, dust);
        }
    }

    private void spawnBurstShell(Location center, double radius) {
        if (radius <= 0) {
            return;
        }

        int dustPoints = (int) Math.max(16, radius * 18);
        for (int i = 0; i < dustPoints; i++) {
            double theta = Math.random() * 2 * Math.PI;
            double cosPhi = 2 * Math.random() - 1;
            double sinPhi = Math.sqrt(1.0 - cosPhi * cosPhi);
            double x = radius * sinPhi * Math.cos(theta);
            double y = radius * cosPhi;
            double z = radius * sinPhi * Math.sin(theta);
            Particle.DustOptions dust = (Math.random() < 0.65) ? BURST_WHITE_DUST : BURST_BLUE_DUST;
            AranarthBendingUtils.spawnParticle(center.getWorld(), Particle.DUST, center.clone().add(x, y, z), 1, 0, 0, 0, 0, dust);
        }

        int rodPoints = (int) Math.max(6, radius * 6);
        for (int i = 0; i < rodPoints; i++) {
            double theta = Math.random() * 2 * Math.PI;
            double cosPhi = 2 * Math.random() - 1;
            double sinPhi = Math.sqrt(1.0 - cosPhi * cosPhi);
            double x = radius * sinPhi * Math.cos(theta);
            double y = radius * cosPhi;
            double z = radius * sinPhi * Math.sin(theta);
            AranarthBendingUtils.spawnParticle(center.getWorld(), Particle.END_ROD, center.clone().add(x, y, z), 1, 0, 0, 0, 0);
        }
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
        return state == State.BURSTING ? burstCenter : player.getLocation();
    }

    @Override
    public String getName() {
        return "LightOfRaava";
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
        return "Channel the boundless energy of Raava in a great sphere of light. " +
                "Passive mobs and players protected from your harm are healed and provided with sharp Regeneration, " +
                "while hostile mobs and players take damage and are affected by the Wither effect.\n" +
                ChatUtils.translateToColor("&fUsage: Hold Sneak (Charge) > Release Sneak");
    }
}
