package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.listener.misc.PotionEffectListener;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.waterbending.healing.HealingWaters;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Biome;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.LingeringPotionSplashEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Handles the effects of Fae Aranarthium armor, which is paired with healing: Potion-infused healing, Grove healing,
 * Lasting care, Mutual mending, Shared blessings, Fairy ring and Healer's splash.
 */
public class FaeArmorUtils {

    /** Ticks each Aranarthium set effect is re-applied for, so a set effect never has more than this left. */
    private static final int ARMOR_EFFECT_TICKS = 320;
    /** Furthest a wearer may drift between two Fairy ring checks and still count as standing still, squared. */
    private static final double STILL_DISTANCE_SQUARED = 0.01;
    /** Ticks of Fairy ring Regeneration left at which it is renewed, so its heal timer is not reset every check. */
    private static final int FAIRY_RING_RENEW_TICKS = 20;
    /** Effects Shared blessings never copies, as they are rewards or come from armor and the environment. */
    private static final Set<PotionEffectType> UNSHAREABLE_EFFECTS = Set.of(
            PotionEffectType.HEALTH_BOOST,
            PotionEffectType.HERO_OF_THE_VILLAGE,
            PotionEffectType.CONDUIT_POWER,
            PotionEffectType.DOLPHINS_GRACE,
            PotionEffectType.INSTANT_HEALTH,
            PotionEffectType.SATURATION
    );
    /** Effects some Aranarthium set grants, which cannot be told apart from the same potion once the set's time is left. */
    private static final Set<PotionEffectType> SET_EFFECTS = Set.of(
            PotionEffectType.SPEED,
            PotionEffectType.STRENGTH,
            PotionEffectType.RESISTANCE,
            PotionEffectType.NIGHT_VISION,
            PotionEffectType.JUMP_BOOST,
            PotionEffectType.FIRE_RESISTANCE,
            PotionEffectType.REGENERATION
    );

    private static final Set<UUID> wearers = new HashSet<>();
    /** Healed target UUID - the effect Shared blessings copied onto them. */
    private static final Map<UUID, Blessing> blessings = new HashMap<>();
    /** Wearer UUID - where they have been standing still since when, for the Fairy ring. */
    private static final Map<UUID, Stillness> stillness = new HashMap<>();
    /** Instant Health potions thrown by a wearer standing in a Fae biome, still in flight. */
    private static final Set<ThrownPotion> healerPotions = Collections.newSetFromMap(new WeakHashMap<>());
    /** Lingering clouds left by a Healer's splash potion. */
    private static final Set<AreaEffectCloud> healerClouds = Collections.newSetFromMap(new WeakHashMap<>());
    /** Entities a Healer's splash potion or cloud is healing this tick. */
    private static final Set<UUID> pendingSplashHeals = new HashSet<>();

    /**
     * Updates who is wearing Fae Aranarthium, and forgets the Fairy ring of anyone who took it off.
     */
    public static void refreshWearers() {
        Set<UUID> current = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (AranarthUtils.isWearingArmorType(player, "fae")) {
                current.add(player.getUniqueId());
            }
        }

        for (UUID uuid : List.copyOf(wearers)) {
            if (!current.contains(uuid)) {
                wearers.remove(uuid);
                stillness.remove(uuid);
            }
        }
        wearers.addAll(current);
    }

    /**
     * Forgets every wearer, Shared blessing, Fairy ring and Healer's splash potion, used when the plugin is disabled.
     */
    public static void disable() {
        wearers.clear();
        blessings.clear();
        stillness.clear();
        healerPotions.clear();
        healerClouds.clear();
        pendingSplashHeals.clear();
    }

    /**
     * Provides whether the player is currently wearing a full set of Fae Aranarthium.
     *
     * @param player The player.
     * @return True if the player is wearing Fae Aranarthium.
     */
    public static boolean isWearer(Player player) {
        return wearers.contains(player.getUniqueId());
    }

    /**
     * Provides whether the player is standing in a Fae biome, Mushroom Fields included.
     *
     * @param player The player.
     * @return True if the player is in a Fae biome.
     */
    public static boolean isInFaeBiome(Player player) {
        Biome biome = player.getLocation().getBlock().getBiome();
        return DateUtils.isFaeBiome(biome) || DateUtils.isMushroomFieldsBiome(biome);
    }

    /**
     * Finds the potion a healing wearer's Healing ability uses as its source with Potion-infused healing, when there is
     * no selected block and no water bottle. It is the first drinkable potion in the inventory with at least one effect
     * the ability may pass on: positive and neutral ones for a healing ability, negative and neutral ones for a harmful
     * one. The potion is left in the inventory until the effect lands.
     *
     * @param caster The player casting the Healing ability.
     * @param isHarmful Whether the ability harms its target, like CorruptingHelix.
     * @return A single copy of the potion, or null if the caster cannot use Potion-infused healing or has no such potion.
     */
    public static ItemStack findInfusingPotion(Player caster, boolean isHarmful) {
        if (!isWearer(caster) || !canHealbend(caster)) {
            return null;
        }

        for (ItemStack item : caster.getInventory().getContents()) {
            if (Objects.nonNull(item) && !getInfusedEffects(item, isHarmful).isEmpty()) {
                return item.asOne();
            }
        }
        return null;
    }

    /**
     * Provides whether a helix ability has been focused on its target long enough to pass on its Potion-infused potion.
     *
     * @param castStart When the helix was cast, in epoch milliseconds.
     * @return True if the focus time has passed.
     */
    public static boolean hasInfusionFocus(long castStart) {
        return System.currentTimeMillis() - castStart >= AbilityConfig.getLong("FaeArmor.PotionInfusedFocusTime");
    }

    /**
     * Passes a Potion-infused potion's effects on to the target and turns the potion into an empty glass bottle. Only
     * the effects matching the ability are passed on, for part of the potion's duration, stacking onto the target's
     * existing effects like a drunk potion does. Nothing happens if the potion is no longer in the caster's inventory,
     * so it can never be both kept and used.
     *
     * @param caster The player who cast the Healing ability.
     * @param target The entity the ability landed on.
     * @param potion The potion from {@link #findInfusingPotion(Player, boolean)}.
     * @param isHarmful Whether the ability harms its target, like CorruptingHelix.
     */
    public static void deliverInfusedPotion(Player caster, LivingEntity target, ItemStack potion, boolean isHarmful) {
        if (!caster.isOnline() || !target.isValid() || target.isDead()) {
            return;
        }
        List<PotionEffect> effects = getInfusedEffects(potion, isHarmful);
        if (effects.isEmpty() || !consumePotion(caster, potion)) {
            return;
        }

        double durationMultiplier = AbilityConfig.getDouble("FaeArmor.PotionInfusedDurationMultiplier");
        for (PotionEffect effect : effects) {
            PotionEffectType type = effect.getType();
            long duration = effect.getDuration();
            if (!type.isInstant()) {
                duration = Math.max(1, Math.round(duration * durationMultiplier));
                if (type == PotionEffectType.ABSORPTION || type == PotionEffectType.REGENERATION) {
                    duration = getLastingCareTicks(caster, duration);
                }
            }
            PotionEffect infused = new PotionEffect(type, (int) duration, effect.getAmplifier());
            target.addPotionEffect(stackOnto(target, infused));
        }

        Location at = target.getLocation().add(0, target.getHeight() * 0.6, 0);
        Particle particle = isHarmful ? Particle.WITCH : Particle.HAPPY_VILLAGER;
        AranarthiumEffectsUtils.spawn(caster, particle, at, 10, 0.3, 0.4, 0.3, 0, null);
        AranarthiumEffectsUtils.playSound(caster, at, Sound.ITEM_BOTTLE_EMPTY, 0.6f, 1.3f);
    }

    /**
     * Stacks a passed-on effect onto the same effect the target already has, the way drinking a potion does: the
     * amplifiers add up to the target's limit, and past that limit the duration is extended instead. A plugin-applied
     * effect skips that stacking in PotionEffectListener, so it is worked out here. Nothing stacks in the Arena.
     */
    private static PotionEffect stackOnto(LivingEntity target, PotionEffect infused) {
        PotionEffectType type = infused.getType();
        PotionEffect existing = target.getPotionEffect(type);
        if (Objects.isNull(existing) || type.isInstant() || target.getWorld().getName().startsWith("arena")) {
            int amplifier = PotionEffectListener.determineEffectAmplifierRestriction(infused.getAmplifier(), type, target);
            return new PotionEffect(type, infused.getDuration(), amplifier);
        }

        int stackedAmplifier = PotionEffectListener.getStackedAmplifier(existing, infused);
        int amplifier = PotionEffectListener.determineEffectAmplifierRestriction(stackedAmplifier, type, target);
        int duration = PotionEffectListener.getExtendedDuration(existing, infused, stackedAmplifier, amplifier);
        return new PotionEffect(type, duration, amplifier);
    }

    /**
     * Provides the effects of a drinkable potion, base and custom, that an ability of the given polarity passes on.
     */
    private static List<PotionEffect> getInfusedEffects(ItemStack item, boolean isHarmful) {
        List<PotionEffect> matching = new ArrayList<>();
        if (item.getType() != Material.POTION || !(item.getItemMeta() instanceof PotionMeta meta)) {
            return matching;
        }

        List<PotionEffect> effects = new ArrayList<>(meta.getCustomEffects());
        PotionType baseType = meta.getBasePotionType();
        if (Objects.nonNull(baseType)) {
            effects.addAll(baseType.getPotionEffects());
        }
        PotionEffectTypeCategory wanted = isHarmful ? PotionEffectTypeCategory.HARMFUL : PotionEffectTypeCategory.BENEFICIAL;
        for (PotionEffect effect : effects) {
            PotionEffectTypeCategory category = effect.getType().getCategory();
            if (category == wanted || category == PotionEffectTypeCategory.NEUTRAL) {
                matching.add(effect);
            }
        }
        return matching;
    }

    /**
     * Turns one copy of the potion in the caster's inventory into an empty glass bottle.
     *
     * @return True if the potion was found and used up.
     */
    private static boolean consumePotion(Player caster, ItemStack potion) {
        PlayerInventory inventory = caster.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (Objects.isNull(item) || !item.isSimilar(potion)) {
                continue;
            }

            if (item.getAmount() == 1) {
                inventory.setItem(slot, new ItemStack(Material.GLASS_BOTTLE));
            } else {
                item.setAmount(item.getAmount() - 1);
                inventory.setItem(slot, item);
                for (ItemStack leftover : inventory.addItem(new ItemStack(Material.GLASS_BOTTLE)).values()) {
                    caster.getWorld().dropItemNaturally(caster.getLocation(), leftover);
                }
            }
            return true;
        }
        return false;
    }

    /**
     * Heals the target with a Healing ability. In a Fae biome a healing wearer's heal is multiplied by Grove healing,
     * after the rank multiplier already in the amount. A heal given to someone else then also returns part of the HP
     * actually restored to the caster with Mutual mending, and copies one of the caster's positive effects onto the
     * target with Shared blessings.
     *
     * @param caster The player casting the Healing ability.
     * @param target The entity being healed, which may be the caster.
     * @param amount The HP the ability heals.
     * @return The HP actually restored, after the maximum health cap.
     */
    public static double heal(Player caster, LivingEntity target, double amount) {
        if (!target.isValid() || target.isDead()) {
            return 0;
        }

        boolean hasBoost = hasHealingBoost(caster);
        double restored = restoreHealth(target, hasBoost ? amount * AbilityConfig.getDouble("FaeArmor.GroveHealMultiplier") : amount);
        if (hasBoost && !target.equals(caster)) {
            applyMutualMending(caster, restored);
            applySharedBlessing(caster, target);
        }
        return restored;
    }

    /**
     * Provides how long Absorption or Regeneration from a Healing ability lasts, stretched by Lasting care for a healing
     * wearer in a Fae biome.
     *
     * @param caster The player who cast the Healing ability.
     * @param ticks The ability's own duration, in ticks.
     * @return The duration to use, in ticks.
     */
    public static long getLastingCareTicks(Player caster, long ticks) {
        if (!hasHealingBoost(caster)) {
            return ticks;
        }
        return Math.round(ticks * AbilityConfig.getDouble("FaeArmor.LastingCareMultiplier"));
    }

    /**
     * Boosts each Regeneration heal from ProjectKorra's HealingWaters cast by a healing wearer in a Fae biome. It heals
     * through its own short Regeneration instead of setting health, so Grove healing multiplies each heal, and a heal
     * given to someone else counts for Mutual mending and Shared blessings like the other Healing abilities. Lasting care
     * does not apply, as the ability keeps renewing that Regeneration for only 1.5 seconds while it is channelled.
     *
     * @param e The event.
     */
    public static void applyHealingWatersBoost(EntityRegainHealthEvent e) {
        if (e.isCancelled() || e.getRegainReason() != EntityRegainHealthEvent.RegainReason.MAGIC_REGEN) {
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity target)) {
            return;
        }
        Player caster = findHealingWatersCaster(target);
        if (Objects.isNull(caster)) {
            return;
        }

        e.setAmount(e.getAmount() * AbilityConfig.getDouble("FaeArmor.GroveHealMultiplier"));
        if (target.equals(caster)) {
            return;
        }

        double restored = Math.max(0, Math.min(e.getAmount(), getMaxHealth(target) - target.getHealth()));
        applyMutualMending(caster, restored);
        applySharedBlessing(caster, target);
    }

    /**
     * Provides the healing wearer in a Fae biome whose charged HealingWaters is currently healing the target. The
     * ability's water settles on whoever it is healing, the caster included.
     */
    private static Player findHealingWatersCaster(LivingEntity target) {
        Location center = target.getLocation().add(0, 1, 0);
        for (HealingWaters healingWaters : CoreAbility.getAbilities(HealingWaters.class)) {
            Player caster = healingWaters.getPlayer();
            Location water = healingWaters.getLocation();
            if (!healingWaters.charged || Objects.isNull(water) || !water.getWorld().equals(center.getWorld())) {
                continue;
            }
            if (water.distanceSquared(center) <= 0.75 * 0.75 && hasHealingBoost(caster)) {
                return caster;
            }
        }
        return null;
    }

    /**
     * Gives the caster their Mutual mending share of the HP they restored to someone else. The share is not itself a
     * Healing heal, so Grove healing never multiplies it.
     */
    private static void applyMutualMending(Player caster, double restored) {
        if (restored <= 0 || caster.isDead()) {
            return;
        }
        restoreHealth(caster, restored * AbilityConfig.getDouble("FaeArmor.MutualMendingShare"));
    }

    /**
     * Copies the caster's longest-lasting shareable positive effect onto the healed target with Shared blessings, at the
     * caster's amplifier capped by the target's stacking limits. Each target holds one shared effect at a time, which
     * later heals renew once half of it has run out, and hostile mobs are never blessed.
     */
    private static void applySharedBlessing(Player caster, LivingEntity target) {
        if (target instanceof Enemy) {
            return;
        }

        long now = System.currentTimeMillis();
        int durationTicks = AbilityConfig.getInt("FaeArmor.SharedBlessingDuration");
        long durationMillis = durationTicks * 50L;
        Blessing current = blessings.get(target.getUniqueId());
        PotionEffect source;
        if (Objects.nonNull(current) && current.expiresAt > now && target.hasPotionEffect(current.type)) {
            if (current.expiresAt - now > durationMillis / 2) {
                return;
            }
            source = caster.getPotionEffect(current.type);
            if (!isShareable(source)) {
                return;
            }
        } else {
            source = findLongestShareable(caster);
            if (Objects.isNull(source)) {
                return;
            }
        }

        PotionEffectType type = source.getType();
        int amplifier = PotionEffectListener.determineEffectAmplifierRestriction(source.getAmplifier(), type, target);
        target.addPotionEffect(new PotionEffect(type, durationTicks, amplifier));
        blessings.put(target.getUniqueId(), new Blessing(type, now + durationMillis));

        Location at = target.getLocation().add(0, target.getHeight() * 0.8, 0);
        AranarthiumEffectsUtils.spawn(caster, Particle.WAX_ON, at, 6, 0.3, 0.3, 0.3, 0, null);
    }

    /**
     * Provides the caster's shareable positive effect with the most time left, or null if they have none.
     */
    private static PotionEffect findLongestShareable(Player caster) {
        PotionEffect longest = null;
        for (PotionEffect effect : caster.getActivePotionEffects()) {
            if (isShareable(effect) && (Objects.isNull(longest) || effect.getDuration() > longest.getDuration())) {
                longest = effect;
            }
        }
        return longest;
    }

    /**
     * Provides whether Shared blessings may copy the effect. Aranarthium set effects are re-applied every 320 ticks, so
     * an effect a set grants with no more than that left is treated as the set's and never copied, which keeps armor
     * perks on the armor's wearer. Beacon (ambient) and endless plugin effects are never copied either.
     */
    private static boolean isShareable(PotionEffect effect) {
        if (Objects.isNull(effect) || effect.isInfinite() || effect.isAmbient()) {
            return false;
        }
        PotionEffectType type = effect.getType();
        if (type.getCategory() != PotionEffectTypeCategory.BENEFICIAL || UNSHAREABLE_EFFECTS.contains(type)) {
            return false;
        }
        return !SET_EFFECTS.contains(type) || effect.getDuration() > ARMOR_EFFECT_TICKS;
    }

    /**
     * Gives Regeneration I to each wearer who has stood still for a while near flowers or mushrooms in a Fae biome, with
     * the Fairy ring. It is only renewed when nearly run out, so its heal timer keeps ticking, and never replaces a
     * stronger Regeneration. Also forgets Shared blessings that have run out.
     */
    public static void tickFairyRings() {
        long now = System.currentTimeMillis();
        blessings.values().removeIf(blessing -> blessing.expiresAt <= now);

        for (UUID uuid : wearers) {
            Player player = Bukkit.getPlayer(uuid);
            if (Objects.isNull(player) || !canUseFairyRing(player)) {
                stillness.remove(uuid);
                continue;
            }

            Location location = player.getLocation();
            Stillness still = stillness.get(uuid);
            boolean hasMoved = Objects.isNull(still) || !still.location.getWorld().equals(location.getWorld())
                    || still.location.distanceSquared(location) > STILL_DISTANCE_SQUARED;
            if (hasMoved) {
                stillness.put(uuid, new Stillness(location, now, false));
                continue;
            }
            if (now - still.since < AbilityConfig.getLong("FaeArmor.FairyRingStillTime") || !isNearFairyRingPlant(location)) {
                continue;
            }

            applyFairyRingRegeneration(player);
            if (!still.isActive) {
                stillness.put(uuid, new Stillness(still.location, still.since, true));
                AranarthiumEffectsUtils.spawn(player, Particle.HAPPY_VILLAGER, location.clone().add(0, 0.3, 0), 8, 0.5, 0.2, 0.5, 0, null);
            }
        }
    }

    /**
     * Provides whether the wearer is somewhere the Fairy ring works: alive, not spectating, in a Fae biome and not in
     * the Arena.
     */
    private static boolean canUseFairyRing(Player player) {
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        return !isInArena(player) && isInFaeBiome(player);
    }

    /**
     * Provides whether any flower or mushroom is within the Fairy ring radius of the location.
     */
    private static boolean isNearFairyRingPlant(Location location) {
        int radius = AbilityConfig.getInt("FaeArmor.FairyRingRadius");
        for (int offsetX = -radius; offsetX <= radius; offsetX++) {
            for (int offsetY = -radius; offsetY <= radius; offsetY++) {
                for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
                    Location check = location.clone().add(offsetX, offsetY, offsetZ);
                    if (check.isChunkLoaded() && isFairyRingPlant(check.getBlock().getType())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Provides whether the block is a flower, a mushroom, a mushroom block or one of them potted.
     */
    private static boolean isFairyRingPlant(Material material) {
        if (Tag.FLOWERS.isTagged(material)) {
            return true;
        }
        return switch (material) {
            case BROWN_MUSHROOM, RED_MUSHROOM, BROWN_MUSHROOM_BLOCK, RED_MUSHROOM_BLOCK, MUSHROOM_STEM, POTTED_BROWN_MUSHROOM,
                 POTTED_RED_MUSHROOM -> true;
            default -> isPottedFlower(material);
        };
    }

    /**
     * Provides whether the block is a flower pot holding a flower.
     */
    private static boolean isPottedFlower(Material material) {
        if (!Tag.FLOWER_POTS.isTagged(material) || !material.name().startsWith("POTTED_")) {
            return false;
        }
        Material plant = Material.getMaterial(material.name().substring("POTTED_".length()));
        return Objects.nonNull(plant) && Tag.FLOWERS.isTagged(plant);
    }

    /**
     * Gives the wearer Fairy ring Regeneration unless they already have a stronger one or theirs still has time left.
     */
    private static void applyFairyRingRegeneration(Player player) {
        PotionEffect regeneration = player.getPotionEffect(PotionEffectType.REGENERATION);
        if (Objects.nonNull(regeneration) && (regeneration.getAmplifier() > 0 || regeneration.isInfinite()
                || regeneration.getDuration() >= FAIRY_RING_RENEW_TICKS)) {
            return;
        }

        int amplifier = PotionEffectListener.determineEffectAmplifierRestriction(0, PotionEffectType.REGENERATION, player);
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, AbilityConfig.getInt("FaeArmor.FairyRingDuration"), amplifier));
    }

    /**
     * Marks an Instant Health splash or lingering potion thrown by a wearer standing in a Fae biome, so its heal is
     * boosted with Healer's splash wherever it lands. A potion that also holds Instant Damage is never marked, as that
     * would heal undead mobs more.
     *
     * @param e The event.
     */
    public static void markHealerPotion(ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof ThrownPotion potion) || !(potion.getShooter() instanceof Player thrower)) {
            return;
        }
        if (!isWearer(thrower) || isInArena(thrower) || !isInFaeBiome(thrower)) {
            return;
        }

        boolean hasInstantHealth = false;
        for (PotionEffect effect : potion.getEffects()) {
            if (effect.getType() == PotionEffectType.INSTANT_DAMAGE) {
                return;
            }
            if (effect.getType() == PotionEffectType.INSTANT_HEALTH) {
                hasInstantHealth = true;
            }
        }
        if (hasInstantHealth) {
            healerPotions.add(potion);
        }
    }

    /**
     * Marks the entities a Healer's splash potion is about to heal, as the heal follows right after this event.
     *
     * @param e The event.
     */
    public static void markSplashHeals(PotionSplashEvent e) {
        if (!healerPotions.remove(e.getPotion())) {
            return;
        }
        markPendingHeals(e.getAffectedEntities());
    }

    /**
     * Carries a Healer's splash lingering potion over to the cloud it leaves.
     *
     * @param e The event.
     */
    public static void markHealerCloud(LingeringPotionSplashEvent e) {
        if (healerPotions.remove(e.getEntity())) {
            healerClouds.add(e.getAreaEffectCloud());
        }
    }

    /**
     * Marks the entities a Healer's splash cloud is about to heal, as the heal follows right after this event.
     *
     * @param e The event.
     */
    public static void markCloudHeals(AreaEffectCloudApplyEvent e) {
        if (!healerClouds.contains(e.getEntity())) {
            return;
        }
        markPendingHeals(e.getAffectedEntities());
    }

    /**
     * Marks the entities for one Healer's splash heal this tick.
     */
    private static void markPendingHeals(Collection<LivingEntity> affected) {
        if (affected.isEmpty()) {
            return;
        }
        for (LivingEntity entity : affected) {
            pendingSplashHeals.add(entity.getUniqueId());
        }
        // Anything not healed this tick, like an undead mob hurt by the potion instead, is forgotten
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), pendingSplashHeals::clear);
    }

    /**
     * Multiplies the Instant Health heal of a Healer's splash potion or cloud.
     *
     * @param e The event.
     */
    public static void applySplashBoost(EntityRegainHealthEvent e) {
        if (e.getRegainReason() != EntityRegainHealthEvent.RegainReason.MAGIC) {
            return;
        }
        if (pendingSplashHeals.remove(e.getEntity().getUniqueId())) {
            e.setAmount(e.getAmount() * AbilityConfig.getDouble("FaeArmor.SplashHealMultiplier"));
        }
    }

    /**
     * Provides whether the caster gets the Fae biome Healing boosts: a healing wearer standing in a Fae biome, outside
     * the Arena so fights there stay even.
     */
    private static boolean hasHealingBoost(Player caster) {
        return isWearer(caster) && !isInArena(caster) && canHealbend(caster) && isInFaeBiome(caster);
    }

    /**
     * Restores health to the entity up to its maximum.
     *
     * @return The HP actually restored.
     */
    private static double restoreHealth(LivingEntity entity, double amount) {
        double health = entity.getHealth();
        double maxHealth = getMaxHealth(entity);
        if (amount <= 0 || health >= maxHealth) {
            return 0;
        }

        double newHealth = Math.min(health + amount, maxHealth);
        entity.setHealth(newHealth);
        return newHealth - health;
    }

    private static double getMaxHealth(LivingEntity entity) {
        AttributeInstance maxHealth = entity.getAttribute(Attribute.MAX_HEALTH);
        return Objects.isNull(maxHealth) ? 20.0 : maxHealth.getValue();
    }

    private static boolean isInArena(Player player) {
        return player.getWorld().getName().startsWith("arena");
    }

    /**
     * Provides whether the player can currently use healing.
     */
    private static boolean canHealbend(Player player) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        return Objects.nonNull(bendingPlayer) && bendingPlayer.hasSubElement(Element.HEALING);
    }

    /**
     * Represents the effect Shared blessings copied onto a target.
     *
     * @param type The copied effect.
     * @param expiresAt When it runs out, in epoch milliseconds.
     */
    private record Blessing(PotionEffectType type, long expiresAt) {
    }

    /**
     * Represents where a wearer has been standing still, for the Fairy ring.
     *
     * @param location Where they stopped.
     * @param since When they stopped, in epoch milliseconds.
     * @param isActive Whether the Fairy ring has started for this stop.
     */
    private record Stillness(Location location, long since, boolean isActive) {
    }
}
