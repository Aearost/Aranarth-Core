package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.listener.misc.PotionEffectListener;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.util.TempBlock;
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
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.LingeringPotionSplashEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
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
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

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
    /** Blocks the Fae flower trail may grow on. */
    private static final Set<Material> VALID_TRAIL_SOIL = EnumSet.of(
            Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
            Material.PODZOL, Material.ROOTED_DIRT, Material.MUD,
            Material.MUDDY_MANGROVE_ROOTS, Material.MYCELIUM
    );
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
    /** Player UUID - whether they were in a Fae biome at the last ambience check. */
    private static final Map<UUID, Boolean> playerInFaeBiome = new HashMap<>();
    /** Player UUID - where the flower trail last checked them, so flowers only scatter after a move. */
    private static final Map<UUID, Location> playerLastFlowerLocation = new HashMap<>();
    /** Target UUID - the wearer who threw the splash potion or owns the cloud affecting them this tick. */
    private static final Map<UUID, UUID> faeThrowerByTarget = new HashMap<>();

    /**
     * Updates who is wearing Fae Aranarthium, and forgets the Fairy ring of anyone who took it off.
     */
    public static void refreshWearers() {
        Set<UUID> current = AranarthiumUtils.findWearers("fae");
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
     * Applies the Fae set effects: Health Boost, Speed and Strength, stronger in a Fae biome and stronger still in
     * Mushroom Fields, with stacking Regeneration at night in either.
     *
     * @param player The wearer.
     */
    public static void applySetEffects(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 0));
        Biome biome = player.getLocation().getBlock().getBiome();
        boolean isNight = player.getWorld().getTime() >= 13000 && player.getWorld().getTime() <= 23000;
        if (DateUtils.isFaeBiome(biome)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 2));
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 1));
            if (isNight) {
                applyNightRegeneration(player);
            }
        } else if (DateUtils.isMushroomFieldsBiome(biome)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 4));
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 2));
            if (isNight) {
                applyNightRegeneration(player);
            }
        }
    }

    /**
     * Raises the wearer's Regeneration by one level, within their caps.
     */
    private static void applyNightRegeneration(Player player) {
        PotionEffect existingRegen = player.getPotionEffect(PotionEffectType.REGENERATION);
        int regenAmp = (Objects.nonNull(existingRegen)) ? existingRegen.getAmplifier() + 1 : 0;
        regenAmp = PotionEffectListener.determineEffectAmplifierRestriction(regenAmp, PotionEffectType.REGENERATION, player);
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 320, regenAmp), true);
    }

    /**
     * Plays a magical sound to a wearer entering a Fae biome, and a dimming one when they leave it.
     *
     * @param player The player.
     */
    public static void playAmbience(Player player) {
        if (!isWearer(player)) {
            return;
        }
        Location location = player.getLocation();
        Biome biome = location.getBlock().getBiome();
        boolean inFaeBiome = DateUtils.isFaeBiome(biome) || DateUtils.isMushroomFieldsBiome(biome);
        Boolean wasInFaeBiome = playerInFaeBiome.get(player.getUniqueId());
        if (Objects.nonNull(wasInFaeBiome) && wasInFaeBiome == inFaeBiome) {
            return;
        }

        playerInFaeBiome.put(player.getUniqueId(), inFaeBiome);
        if (inFaeBiome) {
            AranarthiumUtils.playWearerSound(player, location, Sound.ENTITY_ALLAY_AMBIENT_WITHOUT_ITEM, 0.9f, 1.2f);
        } else if (Objects.nonNull(wasInFaeBiome)) {
            AranarthiumUtils.playWearerSound(player, location, Sound.ENTITY_ALLAY_AMBIENT_WITH_ITEM, 0.9f, 0.6f);
        }
    }

    /**
     * Starts the Fae flower trail, which scatters short-lived flowers around each wearer moving through a Fae biome.
     * It reschedules itself every 1 to 10 ticks.
     */
    public static void startFlowerTrail() {
        int delay = ThreadLocalRandom.current().nextInt(10) + 1;
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                // Visitors on the SMP cannot change the world, even for a moment
                if (!isWearer(player) || SmpVisitorUtils.isVisitor(player)) {
                    continue;
                }
                scatterFlowers(player);
            }
            startFlowerTrail();
        }, delay);
    }

    /**
     * Scatters trail flowers around the wearer if they moved to a new block in a Fae biome, more along the way they face.
     */
    private static void scatterFlowers(Player player) {
        Location location = player.getLocation();
        // Only scatter flowers if the player has moved since the last check
        Location lastLocation = playerLastFlowerLocation.get(player.getUniqueId());
        playerLastFlowerLocation.put(player.getUniqueId(), location.clone());
        if (Objects.nonNull(lastLocation)
                && location.getBlockX() == lastLocation.getBlockX()
                && location.getBlockY() == lastLocation.getBlockY()
                && location.getBlockZ() == lastLocation.getBlockZ()) {
            return;
        }
        Biome biome = location.getBlock().getBiome();
        if (!DateUtils.isFaeBiome(biome) && !DateUtils.isMushroomFieldsBiome(biome)) {
            return;
        }
        Material flower = getTrailFlower(biome);
        if (Objects.isNull(flower)) {
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        int originX = location.getBlockX();
        int originY = location.getBlockY();
        int originZ = location.getBlockZ();
        double radians = Math.toRadians(location.getYaw());
        double perpX = Math.cos(radians);
        double perpZ = Math.sin(radians);
        for (int offsetX = -3; offsetX <= 3; offsetX++) {
            for (int offsetZ = -3; offsetZ <= 3; offsetZ++) {
                if (offsetX * offsetX + offsetZ * offsetZ > 9) {
                    continue;
                }
                // Perpendicular distance from the player's movement axis
                double perpDist = Math.abs(offsetX * perpX + offsetZ * perpZ);
                float spawnChance;
                if (perpDist < 0.5) {
                    spawnChance = 0.25f; // Center
                } else if (perpDist < 1.5) {
                    spawnChance = 0.14f; // 1 block off
                } else if (perpDist < 2.5) {
                    spawnChance = 0.07f; // 2 blocks off
                } else {
                    spawnChance = 0.03f; // 3 blocks off
                }
                if (random.nextFloat() >= spawnChance) {
                    continue;
                }
                Block candidate = location.getWorld().getBlockAt(originX + offsetX, originY, originZ + offsetZ);
                if (!isValidTrailSpot(candidate) || TempBlock.isTempBlock(candidate)) {
                    continue;
                }
                new TempBlock(candidate, flower.createBlockData(), 5000L);
            }
        }
    }

    /**
     * Provides a random trail flower that grows in the biome, or null if the biome has none.
     */
    private static Material getTrailFlower(Biome biome) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (biome == Biome.FLOWER_FOREST) {
            Material[] flowers = {
                    Material.DANDELION, Material.POPPY, Material.OXEYE_DAISY, Material.AZURE_BLUET,
                    Material.CORNFLOWER, Material.ORANGE_TULIP, Material.RED_TULIP, Material.WHITE_TULIP,
                    Material.PINK_TULIP, Material.ALLIUM, Material.BLUE_ORCHID, Material.LILY_OF_THE_VALLEY
            };
            return flowers[random.nextInt(flowers.length)];
        } else if (biome == Biome.FOREST
                || biome == Biome.BIRCH_FOREST
                || biome == Biome.OLD_GROWTH_BIRCH_FOREST) {
            Material[] flowers = {
                    Material.DANDELION, Material.POPPY, Material.OXEYE_DAISY, Material.AZURE_BLUET,
                    Material.CORNFLOWER, Material.ORANGE_TULIP, Material.RED_TULIP, Material.WHITE_TULIP,
                    Material.PINK_TULIP, Material.ALLIUM
            };
            return flowers[random.nextInt(flowers.length)];
        } else if (biome == Biome.DARK_FOREST) {
            Material[] flowers = {Material.DANDELION, Material.POPPY, Material.ALLIUM, Material.AZURE_BLUET};
            return flowers[random.nextInt(flowers.length)];
        } else if (biome == Biome.CHERRY_GROVE) {
            return Material.PINK_PETALS;
        } else if (biome == Biome.MEADOW) {
            Material[] flowers = {
                    Material.DANDELION, Material.POPPY, Material.ALLIUM,
                    Material.AZURE_BLUET, Material.CORNFLOWER, Material.OXEYE_DAISY
            };
            return flowers[random.nextInt(flowers.length)];
        } else if (biome == Biome.MUSHROOM_FIELDS) {
            return random.nextBoolean() ? Material.BROWN_MUSHROOM : Material.RED_MUSHROOM;
        }
        return null;
    }

    /**
     * Provides whether the block is a valid spot for the flower trail: air sitting on valid soil.
     */
    private static boolean isValidTrailSpot(Block feetBlock) {
        Block ground = feetBlock.getRelative(BlockFace.DOWN);
        return VALID_TRAIL_SOIL.contains(ground.getType()) && feetBlock.getType() == Material.AIR;
    }

    /**
     * Lets a wearer eat a mushroom or fungus from their hand when not full, restoring a little hunger and giving a
     * stacking buff for the kind eaten.
     *
     * @param e The event.
     */
    public static void eatMushroom(PlayerInteractEvent e) {
        // Only right-click actions
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        // Only main hand to avoid double-fire
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Player player = e.getPlayer();
        if (!isWearer(player)) {
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();
        Material type = item.getType();
        if (type != Material.BROWN_MUSHROOM && type != Material.RED_MUSHROOM
                && type != Material.CRIMSON_FUNGUS && type != Material.WARPED_FUNGUS) {
            return;
        }

        // Only eat if not full hunger
        if (player.getFoodLevel() >= 20 && player.getSaturation() >= 5.0f) {
            return;
        }

        e.setCancelled(true);

        // Consume one mushroom
        if (item.getAmount() > 1) {
            item.setAmount(item.getAmount() - 1);
        } else {
            player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        }

        // Restore a small amount of hunger
        int newFood = Math.min(player.getFoodLevel() + 3, 20);
        player.setFoodLevel(newFood);
        player.setSaturation(Math.min(player.getSaturation() + 1.5f, 20.0f));

        // An eating sound like any food, heard by everyone nearby
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_GENERIC_EAT, 0.8f, 1.0f + (float) (Math.random() * 0.2 - 0.1));

        // Apply mushroom-specific buffs
        switch (type) {
            case BROWN_MUSHROOM -> applyStacking(player, PotionEffectType.HASTE, 1200, 1);
            case RED_MUSHROOM -> {
                applyStacking(player, PotionEffectType.STRENGTH, 800, 0);
                applyStacking(player, PotionEffectType.REGENERATION, 400, 0);
            }
            case CRIMSON_FUNGUS -> {
                applyStacking(player, PotionEffectType.FIRE_RESISTANCE, 1600, 0);
                applyStacking(player, PotionEffectType.ABSORPTION, 1200, 0);
            }
            case WARPED_FUNGUS -> {
                applyStacking(player, PotionEffectType.NIGHT_VISION, 2400, 0);
                applyStacking(player, PotionEffectType.INVISIBILITY, 1200, 0);
            }
            default -> {
            }
        }
    }

    /**
     * Applies a potion effect that stacks amplifier with each successive application.
     */
    private static void applyStacking(Player player, PotionEffectType type, int baseDuration, int baseAmplifier) {
        PotionEffect existing = player.getPotionEffect(type);
        int newAmplifier = (Objects.nonNull(existing)) ? existing.getAmplifier() + 1 : baseAmplifier;
        newAmplifier = PotionEffectListener.determineEffectAmplifierRestriction(newAmplifier, type, player);
        player.addPotionEffect(new PotionEffect(type, baseDuration, newAmplifier), true);
    }

    /**
     * Gives a wearer drinking mushroom stew Regeneration III for 8 seconds, and suspicious or mushroom stew one random
     * bonus: Haste, Fire Resistance or Absorption.
     *
     * @param e The event.
     */
    public static void applyStewBonus(PlayerItemConsumeEvent e) {
        Player player = e.getPlayer();
        if (!isWearer(player)) {
            return;
        }

        Material type = e.getItem().getType();
        if (type != Material.MUSHROOM_STEW && type != Material.SUSPICIOUS_STEW) {
            return;
        }

        // Always grant Regeneration III for 8s
        if (type == Material.MUSHROOM_STEW) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 160, 2));
        }

        // Random bonus effect
        int roll = ThreadLocalRandom.current().nextInt(3);
        switch (roll) {
            case 0 -> player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 600, 0));
            case 1 -> player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 600, 0));
            case 2 -> player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 600, 0));
            default -> {
            }
        }
    }

    /**
     * Stops a Phantom from targeting a wearer.
     *
     * @param e The event.
     */
    public static void preventPhantomTarget(EntityTargetEvent e) {
        if (e.getEntity() instanceof Phantom && e.getTarget() instanceof Player player && isWearer(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Records the wearer who threw a splash potion against each entity it affects for this tick, so the Fae elevated
     * caps and Dominion alignment rules can be applied to each one.
     *
     * @param e The event.
     */
    public static void recordSplashThrower(PotionSplashEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player thrower)) {
            return;
        }
        if (!AranarthiumUtils.isWearingArmorType(thrower, "fae")) {
            return;
        }
        UUID throwerUUID = thrower.getUniqueId();
        for (LivingEntity affected : e.getAffectedEntities()) {
            faeThrowerByTarget.put(affected.getUniqueId(), throwerUUID);
        }
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () ->
                e.getAffectedEntities().forEach(entity -> faeThrowerByTarget.remove(entity.getUniqueId())), 1L);
    }

    /**
     * Records the wearer who owns a lingering potion cloud against each entity it affects, refreshed each cloud tick.
     *
     * @param e The event.
     */
    public static void recordCloudOwner(AreaEffectCloudApplyEvent e) {
        UUID ownerUUID = e.getEntity().getOwnerUniqueId();
        if (Objects.isNull(ownerUUID)) {
            return;
        }
        Player owner = Bukkit.getPlayer(ownerUUID);
        if (Objects.isNull(owner) || !AranarthiumUtils.isWearingArmorType(owner, "fae")) {
            return;
        }
        for (LivingEntity affected : e.getAffectedEntities()) {
            faeThrowerByTarget.put(affected.getUniqueId(), ownerUUID);
        }
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () ->
                e.getAffectedEntities().forEach(entity -> faeThrowerByTarget.remove(entity.getUniqueId())), 1L);
    }

    /**
     * Determines whether the Fae Aranarthium elevated cap applies for this effect application. A splash or cloud
     * effect from a wearer only lands on players aligned with it (beneficial on allies, harmful on enemies and mobs)
     * and is cancelled otherwise.
     *
     * @param e The event.
     * @param entity The entity receiving the effect.
     * @param newEffect The effect being applied, or null.
     * @return True if the Fae Aranarthium elevated cap should be applied.
     */
    public static boolean hasElevatedCap(EntityPotionEffectEvent e, LivingEntity entity, PotionEffect newEffect) {
        EntityPotionEffectEvent.Cause cause = e.getCause();

        if (cause == EntityPotionEffectEvent.Cause.POTION_SPLASH || cause == EntityPotionEffectEvent.Cause.AREA_EFFECT_CLOUD) {
            UUID throwerUUID = faeThrowerByTarget.get(entity.getUniqueId());
            if (Objects.isNull(throwerUUID)) {
                return false;
            }
            Player faePlayer = Bukkit.getPlayer(throwerUUID);
            if (Objects.isNull(faePlayer) || !AranarthiumUtils.isWearingArmorType(faePlayer, "fae")) {
                return false;
            }
            if (Objects.isNull(newEffect)) {
                return false;
            }

            PotionEffectTypeCategory category = newEffect.getType().getCategory();
            if (category == PotionEffectTypeCategory.BENEFICIAL) {
                if (entity instanceof Player targetPlayer) {
                    if (DominionUtils.isNegativelyAligned(faePlayer, targetPlayer)) {
                        e.setCancelled(true);
                        return false;
                    }
                    return DominionUtils.isPositivelyAligned(faePlayer, targetPlayer);
                }
                // Mobs are always negatively-aligned - cancel beneficial effects
                e.setCancelled(true);
                return false;
            } else if (category == PotionEffectTypeCategory.HARMFUL) {
                if (entity instanceof Player targetPlayer) {
                    if (DominionUtils.isPositivelyAligned(faePlayer, targetPlayer)) {
                        e.setCancelled(true);
                        return false;
                    }
                    return DominionUtils.isNegativelyAligned(faePlayer, targetPlayer);
                }
                // Mobs are always negatively-aligned - apply Fae harmful boost
                return true;
            }
            return false;
        }

        // For direct application (i.e drinking potion, beacons, etc)
        return entity instanceof Player player && AranarthiumUtils.isWearingArmorType(player, "fae");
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
        if (!isWearer(caster) || !AranarthiumUtils.hasSubElement(caster, Element.HEALING)) {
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
        AranarthiumUtils.spawn(caster, particle, at, 10, 0.3, 0.4, 0.3, 0, null);
        AranarthiumUtils.playSound(caster, at, Sound.ITEM_BOTTLE_EMPTY, 0.6f, 1.3f);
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
        AranarthiumUtils.spawn(caster, Particle.WAX_ON, at, 6, 0.3, 0.3, 0.3, 0, null);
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
                AranarthiumUtils.spawn(player, Particle.HAPPY_VILLAGER, location.clone().add(0, 0.3, 0), 8, 0.5, 0.2, 0.5, 0, null);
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
        return !AranarthiumUtils.isInArena(player) && isInFaeBiome(player);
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
        if (!isWearer(thrower) || AranarthiumUtils.isInArena(thrower) || !isInFaeBiome(thrower)) {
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
        return isWearer(caster) && !AranarthiumUtils.isInArena(caster) && AranarthiumUtils.hasSubElement(caster, Element.HEALING)
                && isInFaeBiome(caster);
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
