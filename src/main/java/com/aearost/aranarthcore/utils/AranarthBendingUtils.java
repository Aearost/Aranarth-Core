package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.Outpost;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.AirAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.LightningAbility;
import com.projectkorra.projectkorra.ability.SandAbility;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import com.projectkorra.projectkorra.util.Cooldown;
import com.projectkorra.projectkorra.util.DamageHandler;
import com.projectkorra.projectkorra.util.TempBlock;
import com.projectkorra.projectkorra.waterbending.util.WaterReturn;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.Vibration;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pig;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Witch;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

public class AranarthBendingUtils {

    /**
     * Ordered block progression used by lava warm-up abilities.
     */
    public static final Material[] LAVA_WARMUP_SEQUENCE = {
            Material.STONE,
            Material.GRANITE,
            Material.NETHERRACK,
            Material.MAGMA_BLOCK,
    };

    /**
     * The four spirit colours used by spirit abilities.
     */
    public static final Color[] SPIRIT_COLORS = {
            Color.fromRGB(220, 30, 30),   // Red - Weakness
            Color.fromRGB(30, 100, 220),  // Blue - Slowness
            Color.fromRGB(140, 30, 200),  // Purple - Blindness
            Color.fromRGB(220, 200, 30),   // Yellow - Nausea
    };

    /** Bending damage multiplier per rank, from Peasant (rank 0) to Emperor (rank 8). */
    private static final double[] RANK_DAMAGE_MULTIPLIERS = {1.0, 1.05, 1.15, 1.3, 1.5, 1.75, 2.0, 2.25, 2.5};

    /** Raw ability damage from which a sneaking shield block no longer stops a hit. */
    private static final double SHIELD_BLOCK_MAX_DAMAGE = 10.0; // 5 hearts

    /**
     * Matching potion effects for each entry in the spirit colors.
     */
    public static final PotionEffectType[] SPIRIT_EFFECT_TYPES = {
            PotionEffectType.WEAKNESS,
            PotionEffectType.SLOWNESS,
            PotionEffectType.BLINDNESS,
            PotionEffectType.NAUSEA,
    };

    public static final int SPIRIT_EFFECT_DURATION = 100;
    public static final int SPIRIT_EFFECT_AMPLIFIER = 0;

    /**
     * Turquoise colour used by soundbending abilities.
     */
    public static final Color SOUND_COLOR_TURQUOISE = Color.fromRGB(72, 209, 204);
    /**
     * Dark teal colour used by soundbending abilities.
     */
    public static final Color SOUND_COLOR_TEAL = Color.fromRGB(0, 128, 128);
    /**
     * Sky-blue colour used by soundbending abilities.
     */
    public static final Color SOUND_COLOR_PULSE = Color.fromRGB(100, 210, 255);

    /**
     * Primary petal colour of every flower recognized by AranarthUtils.isFlower().
     */
    public static final Map<Material, Color> FLOWER_PETAL_COLORS = Map.ofEntries(
            Map.entry(Material.DANDELION, Color.fromRGB(0xF5D63A)),
            Map.entry(Material.POPPY, Color.fromRGB(0xED302C)),
            Map.entry(Material.BLUE_ORCHID, Color.fromRGB(0x2ABFFD)),
            Map.entry(Material.ALLIUM, Color.fromRGB(0xB878ED)),
            Map.entry(Material.AZURE_BLUET, Color.fromRGB(0xE6EBEC)),
            Map.entry(Material.RED_TULIP, Color.fromRGB(0xEB4A3F)),
            Map.entry(Material.ORANGE_TULIP, Color.fromRGB(0xF0862F)),
            Map.entry(Material.WHITE_TULIP, Color.fromRGB(0xF2F2F2)),
            Map.entry(Material.PINK_TULIP, Color.fromRGB(0xF4B8D9)),
            Map.entry(Material.OXEYE_DAISY, Color.fromRGB(0xF5F2E8)),
            Map.entry(Material.CORNFLOWER, Color.fromRGB(0x466AEB)),
            Map.entry(Material.LILY_OF_THE_VALLEY, Color.fromRGB(0xFFFFFF)),
            Map.entry(Material.TORCHFLOWER, Color.fromRGB(0xE8752C)),
            Map.entry(Material.PITCHER_PLANT, Color.fromRGB(0x6C8FD3)),
            Map.entry(Material.CACTUS_FLOWER, Color.fromRGB(0xF07EB4)),
            Map.entry(Material.OPEN_EYEBLOSSOM, Color.fromRGB(0xF59A3A)),
            Map.entry(Material.CLOSED_EYEBLOSSOM, Color.fromRGB(0x8A8A9C)),
            Map.entry(Material.WITHER_ROSE, Color.fromRGB(0x2B2B2B)),
            Map.entry(Material.PINK_PETALS, Color.fromRGB(0xF5A9C8)),
            Map.entry(Material.WILDFLOWERS, Color.fromRGB(0xF2D64B)),
            Map.entry(Material.SPORE_BLOSSOM, Color.fromRGB(0xE06FA8)),
            Map.entry(Material.SUNFLOWER, Color.fromRGB(0xFFCA2A)),
            Map.entry(Material.LILAC, Color.fromRGB(0xD29BE6)),
            Map.entry(Material.ROSE_BUSH, Color.fromRGB(0xD3262C)),
            Map.entry(Material.PEONY, Color.fromRGB(0xEBB5E5)),
            Map.entry(Material.CHORUS_FLOWER, Color.fromRGB(0x9D7FAE))
    );

    /**
     * Gets the primary petal colour of the given flower.
     *
     * @param type The flower material.
     * @return The petal colour, or white if the material is not a known flower.
     */
    public static Color getFlowerPetalColor(Material type) {
        return FLOWER_PETAL_COLORS.getOrDefault(type, Color.WHITE);
    }

    /**
     * Hex colour used for the action bar electrocution message, matching LIGHTNING_DUST.
     */
    private static final TextColor ELECTROCUTION_COLOR = TextColor.fromHexString("#FFF050");

    /**
     * Dark crimson dust used for bloodbending particle effects.
     */
    public static final Particle.DustOptions BLOOD_DUST =
            new Particle.DustOptions(Color.fromRGB(170, 8, 8), 1.3f);
    /**
     * Bright red dust used for bursts and impacts in bloodbending abilities.
     */
    public static final Particle.DustOptions BLOOD_DUST_BRIGHT =
            new Particle.DustOptions(Color.fromRGB(230, 35, 35), 0.9f);

    /**
     * Bright blue water dust shared by healing waterbending abilities during their water phase.
     */
    public static final Particle.DustOptions WATER_DUST =
            new Particle.DustOptions(Color.fromRGB(40, 120, 255), 1.0f);
    /**
     * Darker blue water dust shared by healing waterbending abilities during their water phase.
     */
    public static final Particle.DustOptions WATER_DUST_DARK =
            new Particle.DustOptions(Color.fromRGB(20, 75, 225), 0.8f);

    /**
     * Warm yellow dust used for lightning abilities.
     */
    public static final Particle.DustOptions LIGHTNING_DUST =
            new Particle.DustOptions(Color.fromRGB(255, 240, 80), 0.8f);
    /**
     * Pale yellow-white dust used for lightning abilities.
     */
    public static final Particle.DustOptions LIGHTNING_DUST_BRIGHT =
            new Particle.DustOptions(Color.fromRGB(255, 255, 180), 1.0f);
    /**
     * Light blue dust used for the lightning abilities.
     */
    public static final Particle.DustOptions LIGHTNING_DUST_BLUE =
            new Particle.DustOptions(Color.fromRGB(100, 200, 255), 1.0f);
    /** Brown dust that plantbending roots are drawn with. */
    public static final Particle.DustOptions ROOT_DUST = new Particle.DustOptions(Color.fromRGB(89, 52, 9), 0.75f);
    /** Darker brown dust mixed into plantbending roots so they read as bark. */
    public static final Particle.DustOptions ROOT_DUST_DARK = new Particle.DustOptions(Color.fromRGB(52, 28, 5), 0.65f);
    /**
     * The dust of ProjectKorra's Lightningbending particle.
     */
    private static final Particle.DustOptions LIGHTNING_PARTICLE_DUST =
            new Particle.DustOptions(Color.fromRGB(0x01, 0xE1, 0xFF), 1.0f);

    /**
     * The squared distances that particles reach viewers, matching World#spawnParticle.
     */
    private static final double PARTICLE_RANGE_SQUARED = 32 * 32;
    private static final double PARTICLE_FORCED_RANGE_SQUARED = 512 * 512;

    public static final Particle.DustOptions SOUND_RING_DUST = new Particle.DustOptions(SOUND_COLOR_TURQUOISE, 0.8f);
    public static final Particle.DustOptions SOUND_CHARGE_DUST = new Particle.DustOptions(SOUND_COLOR_TEAL, 0.5f);
    public static final Particle.DustOptions SOUND_PULSE_DUST = new Particle.DustOptions(SOUND_COLOR_PULSE, 1.1f);

    private static final Particle.DustOptions[] YELLOW_SAND_PALETTE = {
            new Particle.DustOptions(Color.fromRGB(0xC2, 0xB2, 0x80), 1.2f),
            new Particle.DustOptions(Color.fromRGB(0xD2, 0xB4, 0x8C), 1.0f),
            new Particle.DustOptions(Color.fromRGB(0xE8, 0xD5, 0xA0), 0.8f),
            new Particle.DustOptions(Color.fromRGB(0xC1, 0x9A, 0x6B), 1.1f),
            new Particle.DustOptions(Color.fromRGB(0xA8, 0x96, 0x60), 0.9f),
    };
    private static final Particle.DustOptions[] RED_SAND_PALETTE = {
            new Particle.DustOptions(Color.fromRGB(0xC8, 0x5A, 0x32), 1.2f),
            new Particle.DustOptions(Color.fromRGB(0xD4, 0x6A, 0x3E), 1.0f),
            new Particle.DustOptions(Color.fromRGB(0xB8, 0x4A, 0x28), 1.1f),
            new Particle.DustOptions(Color.fromRGB(0xDC, 0x7A, 0x50), 0.9f),
            new Particle.DustOptions(Color.fromRGB(0xA0, 0x3C, 0x1E), 0.8f),
    };
    private static final Particle.DustOptions[] SOUL_SAND_PALETTE = {
            new Particle.DustOptions(Color.fromRGB(0x6B, 0x4A, 0x2E), 1.2f),
            new Particle.DustOptions(Color.fromRGB(0x7A, 0x56, 0x38), 1.0f),
            new Particle.DustOptions(Color.fromRGB(0x5C, 0x3E, 0x28), 1.1f),
            new Particle.DustOptions(Color.fromRGB(0x8A, 0x64, 0x46), 0.9f),
            new Particle.DustOptions(Color.fromRGB(0x4A, 0x32, 0x1E), 0.8f),
    };
    private static final Particle.DustOptions[] GRAVEL_PALETTE = {
            new Particle.DustOptions(Color.fromRGB(0x80, 0x80, 0x80), 1.2f),
            new Particle.DustOptions(Color.fromRGB(0x6E, 0x6E, 0x6E), 1.0f),
            new Particle.DustOptions(Color.fromRGB(0x96, 0x90, 0x8A), 1.1f),
            new Particle.DustOptions(Color.fromRGB(0x5A, 0x56, 0x52), 0.9f),
            new Particle.DustOptions(Color.fromRGB(0xAA, 0xA4, 0x9C), 0.8f),
    };
    /** Brightness multipliers and sizes of the shades each concrete powder palette is built from. */
    private static final float[] CONCRETE_POWDER_SHADES = {1.0f, 1.12f, 0.88f, 1.22f, 0.76f};
    private static final float[] CONCRETE_POWDER_SIZES = {1.2f, 1.0f, 1.1f, 0.8f, 0.9f};
    /** The dust palette of each vanilla concrete powder, built from the color of its texture. */
    private static final Map<Material, Particle.DustOptions[]> CONCRETE_POWDER_PALETTES = Map.ofEntries(
            Map.entry(Material.WHITE_CONCRETE_POWDER, createConcretePowderPalette(0xE1E3E4)),
            Map.entry(Material.LIGHT_GRAY_CONCRETE_POWDER, createConcretePowderPalette(0x9A9A94)),
            Map.entry(Material.GRAY_CONCRETE_POWDER, createConcretePowderPalette(0x4C5154)),
            Map.entry(Material.BLACK_CONCRETE_POWDER, createConcretePowderPalette(0x191A1F)),
            Map.entry(Material.BROWN_CONCRETE_POWDER, createConcretePowderPalette(0x7D5435)),
            Map.entry(Material.RED_CONCRETE_POWDER, createConcretePowderPalette(0xA83633)),
            Map.entry(Material.ORANGE_CONCRETE_POWDER, createConcretePowderPalette(0xE3831F)),
            Map.entry(Material.YELLOW_CONCRETE_POWDER, createConcretePowderPalette(0xE8C736)),
            Map.entry(Material.LIME_CONCRETE_POWDER, createConcretePowderPalette(0x7DBD29)),
            Map.entry(Material.GREEN_CONCRETE_POWDER, createConcretePowderPalette(0x61772C)),
            Map.entry(Material.CYAN_CONCRETE_POWDER, createConcretePowderPalette(0x24939D)),
            Map.entry(Material.LIGHT_BLUE_CONCRETE_POWDER, createConcretePowderPalette(0x4AB4D5)),
            Map.entry(Material.BLUE_CONCRETE_POWDER, createConcretePowderPalette(0x4649A7)),
            Map.entry(Material.PURPLE_CONCRETE_POWDER, createConcretePowderPalette(0x8337B1)),
            Map.entry(Material.MAGENTA_CONCRETE_POWDER, createConcretePowderPalette(0xC053B8)),
            Map.entry(Material.PINK_CONCRETE_POWDER, createConcretePowderPalette(0xE499B5))
    );

    private static final Map<UUID, Long> ELECTROCUTED_ENTITIES = new HashMap<>();
    /** Distance between the points of a swivelling root path along the ground. */
    private static final double ROOT_PATH_STEP = 0.4;
    /** Furthest a root path may swivel to either side of its straight line. */
    private static final double ROOT_PATH_MAX_JITTER = 0.6;
    /** How far above the origin a root path looks for the ground it creeps along. */
    private static final double ROOT_PATH_GROUND_SEARCH_UP = 3;
    private static final int ROOT_PATH_GROUND_SEARCH_DEPTH = 15;

    /** Players who just came off a riding ability, mapped to how much of their next fall is softened and until when. */
    private static final Map<UUID, LandingGrace> landingGraces = new HashMap<>();

    private static final Set<Material> METAL_ARMOR_PIECES = EnumSet.of(
            Material.IRON_HELMET, Material.IRON_CHESTPLATE, Material.IRON_LEGGINGS, Material.IRON_BOOTS,
            Material.GOLDEN_HELMET, Material.GOLDEN_CHESTPLATE, Material.GOLDEN_LEGGINGS, Material.GOLDEN_BOOTS,
            Material.CHAINMAIL_HELMET, Material.CHAINMAIL_CHESTPLATE, Material.CHAINMAIL_LEGGINGS, Material.CHAINMAIL_BOOTS,
            Material.NETHERITE_HELMET, Material.NETHERITE_CHESTPLATE, Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS
    );

    private static final Set<Material> METAL_INGOTS = EnumSet.of(
            Material.IRON_INGOT, Material.COPPER_INGOT, Material.GOLD_INGOT, Material.NETHERITE_INGOT
    );

    /**
     * Returns the appropriate sand dust particle palette for the given block material. Each concrete powder gets a
     * palette in its own color.
     *
     * @param material The material of the sand source.
     * @return The dust palette.
     */
    public static Particle.DustOptions[] pickSandDustPalette(Material material) {
        Particle.DustOptions[] concretePowderPalette = CONCRETE_POWDER_PALETTES.get(material);
        if (Objects.nonNull(concretePowderPalette)) {
            return concretePowderPalette;
        }

        return switch (material) {
            case RED_SAND,
                 RED_SANDSTONE, RED_SANDSTONE_SLAB, RED_SANDSTONE_STAIRS, RED_SANDSTONE_WALL,
                 CHISELED_RED_SANDSTONE, CUT_RED_SANDSTONE, CUT_RED_SANDSTONE_SLAB,
                 SMOOTH_RED_SANDSTONE, SMOOTH_RED_SANDSTONE_STAIRS, SMOOTH_RED_SANDSTONE_SLAB -> RED_SAND_PALETTE;
            case SOUL_SAND, SOUL_SOIL -> SOUL_SAND_PALETTE;
            case GRAVEL, SUSPICIOUS_GRAVEL -> GRAVEL_PALETTE;
            default -> YELLOW_SAND_PALETTE;
        };
    }

    /**
     * Builds a concrete powder dust palette of lighter and darker shades around the given base color.
     *
     * @param rgb The base color, as {@code 0xRRGGBB}.
     * @return The dust palette.
     */
    private static Particle.DustOptions[] createConcretePowderPalette(int rgb) {
        Color base = Color.fromRGB(rgb);
        Particle.DustOptions[] palette = new Particle.DustOptions[CONCRETE_POWDER_SHADES.length];
        for (int i = 0; i < palette.length; i++) {
            float shade = CONCRETE_POWDER_SHADES[i];
            Color color = Color.fromRGB(Math.min(255, Math.round(base.getRed() * shade)),
                    Math.min(255, Math.round(base.getGreen() * shade)), Math.min(255, Math.round(base.getBlue() * shade)));
            palette[i] = new Particle.DustOptions(color, CONCRETE_POWDER_SIZES[i]);
        }
        return palette;
    }

    /**
     * Gives the entity hit by any lightningbending ability, including those of other plugins, a chance to be
     * electrocuted. The chance and duration come from the ability's own {@code StunChance} and {@code StunDuration} in
     * abilities.yml, falling back to the shared {@code LightningStun} defaults when the ability has none.
     *
     * @param e The event.
     */
    public static void applyLightningStun(AbilityDamageEntityEvent e) {
        Ability ability = e.getAbility();
        if (!(ability instanceof LightningAbility)) {
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity target) || target.isDead()) {
            return;
        }
        // Some abilities call the damage handler with 0 damage just to tag a target, which is not a real hit
        if (e.getDamage() <= 0) {
            return;
        }

        double chance = getAbilityValueOrDefault(ability, "StunChance", "LightningStun.DefaultChance");
        long durationMs = (long) getAbilityValueOrDefault(ability, "StunDuration", "LightningStun.DefaultDuration");

        // The damage is only dealt once this event finishes, so wait a tick to skip targets the hit killed
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            if (target.isValid()) {
                applyElectrocution(target, durationMs, chance);
            }
        });
    }

    /**
     * Applies electrocution effects to a living entity.
     *
     * @param target The entity to electrocute.
     * @param durationMs How long the stun lasts in milliseconds, if it triggers.
     * @param chance Probability [0.0-1.0] that the stun is applied.
     */
    private static void applyElectrocution(LivingEntity target, long durationMs, double chance) {
        if (!target.isDead()) {
            if (target instanceof Pig pig) {
                pig.getWorld().spawn(pig.getLocation(), PigZombie.class);
                pig.remove();
                return;
            } else if (target instanceof Villager villager) {
                villager.getWorld().spawn(villager.getLocation(), Witch.class);
                villager.remove();
                return;
            } else if (target instanceof Creeper creeper) {
                creeper.setPowered(true);
            }
        }

        // If it will not electrocute, skip rest of logic
        if (Math.random() >= chance) {
            return;
        }

        UUID uuid = target.getUniqueId();
        ELECTROCUTED_ENTITIES.put(uuid, System.currentTimeMillis() + durationMs);
        int stunTicks = (int) (durationMs / 50L);

        if (target instanceof Player p) {
            p.sendActionBar(Component.text(Lang.getFor(p, "bending.electrocuted")).color(ELECTROCUTION_COLOR));
        }

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (ticks >= stunTicks || !ELECTROCUTED_ENTITIES.containsKey(uuid)) {
                    ELECTROCUTED_ENTITIES.remove(uuid);
                    cancel();
                    return;
                }
                if (target.isDead() || (target instanceof Player p && !p.isOnline())) {
                    ELECTROCUTED_ENTITIES.remove(uuid);
                    cancel();
                    return;
                }
                target.setVelocity(new Vector(0, target.getVelocity().getY(), 0));
                ticks++;
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0L, 1L);
    }

    /**
     * Returns whether the entity with the given UUID is currently electrocuted.
     *
     * @param uuid The UUID to check.
     * @return Whether the entity is electrocuted.
     */
    public static boolean isElectrocuted(UUID uuid) {
        Long expiry = ELECTROCUTED_ENTITIES.get(uuid);
        if (Objects.isNull(expiry)) {
            return false;
        }
        if (System.currentTimeMillis() >= expiry) {
            ELECTROCUTED_ENTITIES.remove(uuid);
            return false;
        }
        return true;
    }

    /**
     * Gives the entity hit by any sandbending ability, including those of other plugins, a chance to be blinded with
     * Blindness I. The chance and duration come from the ability's own {@code BlindChance} and {@code BlindDuration} in
     * abilities.yml, falling back to the shared {@code SandBlindness} defaults when the ability has none.
     *
     * @param e The event.
     */
    public static void applySandBlindness(AbilityDamageEntityEvent e) {
        Ability ability = e.getAbility();
        if (!(ability instanceof SandAbility)) {
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity target) || target.isDead()) {
            return;
        }
        // Some abilities call the damage handler with 0 damage just to tag a target, which is not a real hit
        if (e.getDamage() <= 0) {
            return;
        }

        double chance = getAbilityValueOrDefault(ability, "BlindChance", "SandBlindness.DefaultChance");
        long durationMs = (long) getAbilityValueOrDefault(ability, "BlindDuration", "SandBlindness.DefaultDuration");
        if (Math.random() >= chance) {
            return;
        }

        int blindTicks = (int) (durationMs / 50L);
        target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, blindTicks, 0, false, true));
    }

    /**
     * Reads an ability's own value from abilities.yml, or the shared default when the ability does not set one, which is
     * always the case for abilities from other plugins.
     *
     * @param ability The ability.
     * @param key The key under the ability's section.
     * @param defaultPath The full path of the shared default.
     * @return The ability's value, or the shared default.
     */
    private static double getAbilityValueOrDefault(Ability ability, String key, String defaultPath) {
        String path = ability.getName() + "." + key;
        return AbilityConfig.contains(path) ? AbilityConfig.getDouble(path) : AbilityConfig.getDouble(defaultPath);
    }

    /**
     * Blocks a bending hit on a player who is sneaking with a raised shield facing the caster, as long as the hit's raw
     * damage, before the rank and other damage multipliers, is under 5 hearts. The shield takes durability like a
     * vanilla block. Never applies in the arena or to the caster's own abilities.
     *
     * @param e The event.
     */
    public static void applyShieldBlock(AbilityDamageEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim) || !victim.isSneaking() || !victim.isBlocking()) {
            return;
        }
        if (AranarthiumUtils.isInArena(victim)) {
            return;
        }
        // Some abilities call the damage handler with 0 damage just to tag a target, which is not a real hit
        double damage = e.getDamage();
        if (damage <= 0 || damage >= SHIELD_BLOCK_MAX_DAMAGE) {
            return;
        }

        Player caster = Objects.nonNull(e.getSource()) ? e.getSource() : e.getAbility().getPlayer();
        if (Objects.isNull(caster) || caster.equals(victim) || !isShieldFacing(victim, caster.getLocation())) {
            return;
        }

        e.setCancelled(true);
        victim.damageItemStack(victim.getActiveItemHand(), 1 + (int) Math.floor(damage));
        victim.getWorld().playSound(victim.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.0f, 0.8f + ThreadLocalRandom.current().nextFloat() * 0.4f);
    }

    /**
     * Checks whether a source location is in front of the player, using the same horizontal half-circle as vanilla
     * shields.
     *
     * @param player The blocking player.
     * @param source Where the hit comes from.
     * @return True if the source is in front of the player.
     */
    private static boolean isShieldFacing(Player player, Location source) {
        Vector toSource = source.toVector().subtract(player.getLocation().toVector()).setY(0);
        // A source right on top of the player has no direction, so the shield covers it
        if (toSource.lengthSquared() < 1.0E-4) {
            return true;
        }

        double yawRadians = Math.toRadians(player.getLocation().getYaw());
        Vector facing = new Vector(-Math.sin(yawRadians), 0, Math.cos(yawRadians));
        return toSource.dot(facing) > 0;
    }

    /**
     * Applies one randomly chosen spirit curse to the target entity using the standard duration and amplifier shared
     * across spiritual abilities, lengthened by Soulbound Aranarthium's Lingering curses.
     *
     * @param caster The player who cast the Spiritual ability.
     * @param entity The entity to curse.
     */
    public static void applyRandomSpiritEffect(Player caster, LivingEntity entity) {
        int index = (int) (Math.random() * SPIRIT_EFFECT_TYPES.length);
        int durationTicks = SoulboundArmorUtils.extendCurse(caster, SPIRIT_EFFECT_DURATION);
        entity.addPotionEffect(new PotionEffect(SPIRIT_EFFECT_TYPES[index], durationTicks, SPIRIT_EFFECT_AMPLIFIER, false, true, true));
    }

    /**
     * Returns true if bending should be blocked for the player at the given location.
     *
     * @param player The player to check.
     * @param location The location whose chunk is checked.
     * @return Whether bending should be blocked at that location.
     */
    public static boolean isBendingBlockedAtLocation(Player player, Location location) {
        Chunk chunk = location.getChunk();
        Outpost outpost = OutpostUtils.getOutpostOfChunk(chunk);
        // A nearby enemy bypasses the bending flag for everyone in that area
        if (Objects.nonNull(outpost)) {
            return !outpost.isBendingEnabled() && !EnemyProximityUtils.isEnemyNear(outpost);
        }
        Dominion dominion = DominionUtils.getDominionOfChunk(chunk);
        if (Objects.isNull(dominion)) {
            return false;
        }
        return !dominion.isBendingEnabled() && !EnemyProximityUtils.isEnemyNear(dominion);
    }

    /**
     * Returns true if the player may permanently change the block with an ability.
     *
     * @param player The player using the ability.
     * @param block The block being changed.
     * @return Whether the block may be changed.
     */
    public static boolean canBendBlock(Player player, Block block) {
        if (AranarthUtils.getPlayer(player.getUniqueId()).isInAdminMode()) {
            return true;
        }
        Location location = block.getLocation();
        if (AranarthUtils.isProtectedSpawnLocation(location)) {
            return false;
        }
        if (block.getWorld().getName().equals(ShopIslandUtils.SHOPS_WORLD)) {
            UUID owner = ShopIslandUtils.getIslandOwnerAtLocation(location);
            return Objects.nonNull(owner) && (owner.equals(player.getUniqueId())
                    || AranarthUtils.isShopCollaborator(owner, player.getUniqueId()));
        }
        if (PlotUtils.isPlotWorld(block.getWorld())) {
            return PlotUtils.canBuild(player, location);
        }
        Dominion dominion = DominionUtils.getDominionOfChunkAnywhere(block.getChunk());
        return Objects.isNull(dominion) || DominionUtils.hasPermission(player, dominion, DominionPermission.BUILD);
    }

    /**
     * Deals ability damage that ignores armor and invulnerability frames without knocking the target
     * back. Unlike setting health directly, this fires the damage events, so protection, combat tagging
     * and kill attribution all apply.
     *
     * @param target The entity being damaged.
     * @param damage The amount of damage.
     * @param ability The ability dealing the damage.
     * @return Whether the damage landed, which is false when a protection listener cancelled it.
     */
    public static boolean damageIgnoringArmor(LivingEntity target, double damage, Ability ability) {
        double healthBefore = target.getHealth() + target.getAbsorptionAmount();
        Vector velocity = target.getVelocity();
        target.setNoDamageTicks(0);
        DamageHandler.damageEntity(target, damage, ability, true);
        target.setVelocity(velocity);
        return target.isDead() || target.getHealth() + target.getAbsorptionAmount() < healthBefore;
    }

    /**
     * Returns true if the player's ability should be prevented near a Dominion where they
     * do not have the Build permission.
     *
     * @param player The player using the ability.
     * @return Whether the ability should be cancelled.
     */
    public static boolean preventAbilityNearDominion(Player player) {
        int chunkX = player.getLocation().getChunk().getX();
        int chunkZ = player.getLocation().getChunk().getZ();
        for (int x = chunkX - 1; x <= chunkX + 1; x++) {
            for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
                Chunk chunk = player.getWorld().getChunkAt(x, z);
                Dominion dominion = DominionUtils.getDominionOfChunkAnywhere(chunk);
                if (Objects.isNull(dominion)) {
                    continue;
                }
                if (!DominionUtils.hasPermissionOrAdmin(player, dominion, DominionPermission.BUILD)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Removes an ability instance that fires as part of a combo's input sequence.
     *
     * @param bPlayer The BendingPlayer whose cooldown should be cleared.
     * @param player The Player whose active ability instances are searched.
     * @param abilityName The exact ability name to remove (case-sensitive).
     */
    public static void suppressComboTrigger(BendingPlayer bPlayer, Player player, String abilityName) {
        CoreAbility prototype = CoreAbility.getAbility(abilityName);
        if (Objects.isNull(prototype)) {
            return;
        }
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            for (CoreAbility ability : new ArrayList<>(CoreAbility.getAbilities(prototype.getClass()))) {
                if (ability.getPlayer().equals(player)) {
                    ability.remove();
                    bPlayer.removeCooldown(abilityName);
                }
            }
        });
    }

    /**
     * Determines if the player is wearing at least 1 piece of metal armor.
     *
     * @param player The player.
     * @return Whether the player is wearing at least 1 piece of metal armor.
     */
    public static boolean hasMetalArmor(Player player) {
        int count = 0;
        for (ItemStack piece : player.getInventory().getArmorContents()) {
            if (Objects.nonNull(piece) && METAL_ARMOR_PIECES.contains(piece.getType())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Determines if the player has at least 1 metal ingot in their inventory.
     * Accepted ingots: iron, copper, gold, netherite.
     *
     * @param player The player.
     * @return Whether the player has at least 1 metal ingot.
     */
    public static boolean hasMetalIngot(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (Objects.nonNull(item) && METAL_INGOTS.contains(item.getType())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Determines if the player meets the metal requirement: wearing metal armor or carrying a metal ingot.
     *
     * @param player The player.
     * @return Whether the player has metal armor or a metal ingot.
     */
    public static boolean hasMetalRequirement(Player player) {
        return hasMetalArmor(player) || hasMetalIngot(player);
    }

    /**
     * Refills one empty glass bottle in the player's inventory with water.
     */
    public static void fillWaterBottle(Player player) {
        PlayerInventory inventory = player.getInventory();
        int index = inventory.first(Material.GLASS_BOTTLE);
        if (index < 0) {
            return;
        }

        ItemStack item = inventory.getItem(index);
        ItemStack water = WaterReturn.waterBottleItem();
        if (item.getAmount() == 1) {
            inventory.setItem(index, water);
        } else {
            item.setAmount(item.getAmount() - 1);
            inventory.setItem(index, item);
            Map<Integer, ItemStack> leftover = inventory.addItem(water);
            leftover.values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }
    }

    /**
     * Returns true if the material is a valid plant-bending source block.
     * Mirrors the categories that ProjectKorra considers plant-bendable.
     */
    public static boolean isPlantSource(Material mat) {
        if (mat.name().endsWith("_LEAVES")) {
            return true;
        }
        return switch (mat) {
            case GRASS_BLOCK, SHORT_GRASS, TALL_GRASS, FERN, LARGE_FERN,
                 VINE, GLOW_LICHEN, LILY_PAD, SEAGRASS, TALL_SEAGRASS,
                 HANGING_ROOTS, BIG_DRIPLEAF, SMALL_DRIPLEAF -> true;
            default -> AranarthUtils.isFlower(mat);
        };
    }

    /**
     * Determines whether the material is a log or wood block that still has its bark, which plantbenders draw on as a
     * tree.
     *
     * @param material The material.
     * @return True if the material is an unstripped log or wood block.
     */
    public static boolean isUnstrippedLog(Material material) {
        return switch (material) {
            case OAK_LOG, SPRUCE_LOG, BIRCH_LOG, JUNGLE_LOG,
                 ACACIA_LOG, DARK_OAK_LOG, MANGROVE_LOG, CHERRY_LOG,
                 OAK_WOOD, SPRUCE_WOOD, BIRCH_WOOD, JUNGLE_WOOD,
                 ACACIA_WOOD, DARK_OAK_WOOD, MANGROVE_WOOD, CHERRY_WOOD -> true;
            default -> false;
        };
    }

    /**
     * Finds the trunks of the trees around a location, taken as the lowest unstripped log of every block column within
     * the range. Plant abilities that draw on nearby trees count these trunks to decide whether the player is in a
     * forest.
     *
     * @param center The location to search around.
     * @param range The horizontal radius of the search, also used as its reach up and down.
     * @return The lowest log of each column, empty when there are no trees nearby.
     */
    public static List<Block> findTreeTrunks(Location center, double range) {
        Block centerBlock = center.getBlock();
        int reach = (int) Math.ceil(range);
        double rangeSquared = range * range;
        Map<Long, Block> lowestLogInColumn = new HashMap<>();

        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                if (x * x + z * z > rangeSquared) {
                    continue;
                }

                // Scanning upwards means the first log found in a column is its lowest
                for (int y = -reach; y <= reach; y++) {
                    Block block = centerBlock.getRelative(x, y, z);
                    if (isUnstrippedLog(block.getType())) {
                        lowestLogInColumn.put(BlockPositionUtils.pack(block.getX(), 0, block.getZ()), block);
                        break;
                    }
                }
            }
        }
        return new ArrayList<>(lowestLogInColumn.values());
    }

    /**
     * Builds a root that creeps along the ground from an origin towards a destination, swivelling randomly from side to
     * side so it reads as a living root rather than a straight line.
     *
     * @param origin Where the root starts.
     * @param destination Where the root creeps towards.
     * @param maxLength The longest the root can grow horizontally.
     * @return The points of the root from its origin outwards, each as {@code {x, y, z}} just above the ground.
     */
    public static List<double[]> buildRootPath(Location origin, Location destination, double maxLength) {
        double dx = destination.getX() - origin.getX();
        double dz = destination.getZ() - origin.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        double length = Math.max(0.5, Math.min(distance, maxLength));
        Vector direction = distance > 0.01 ? new Vector(dx, 0, dz).normalize() : new Vector(1, 0, 0);
        Vector side = new Vector(-direction.getZ(), 0, direction.getX());

        ThreadLocalRandom random = ThreadLocalRandom.current();
        World world = origin.getWorld();
        List<double[]> points = new ArrayList<>();
        double lateralOffset = 0;
        double lateralVelocity = 0;
        for (double along = 0; along <= length; along += ROOT_PATH_STEP) {
            // A damped random walk, so the root curves smoothly instead of zigzagging
            lateralVelocity += (random.nextDouble() - 0.5) * 0.65;
            lateralVelocity = Math.max(-0.38, Math.min(0.38, lateralVelocity)) * 0.72;
            lateralOffset = Math.max(-ROOT_PATH_MAX_JITTER, Math.min(ROOT_PATH_MAX_JITTER, lateralOffset + lateralVelocity));

            double x = origin.getX() + direction.getX() * along + side.getX() * lateralOffset;
            double z = origin.getZ() + direction.getZ() * along + side.getZ() * lateralOffset;
            Double groundY = findRootGroundLevel(world, x, origin.getY() + ROOT_PATH_GROUND_SEARCH_UP, z);
            points.add(new double[]{x, (Objects.nonNull(groundY) ? groundY : origin.getY()) + 0.1, z});
        }
        return points;
    }

    /**
     * Provides how far apart the points of a root path from {@link #buildRootPath} are.
     *
     * @return The distance between two points, in blocks.
     */
    public static double getRootPathStep() {
        return ROOT_PATH_STEP;
    }

    /**
     * Finds the top of the ground a root creeps along, skipping tree trunks and leaves so roots run beneath trees
     * rather than over them.
     *
     * @return The Y of the ground's top, or null if there is no ground within the search depth.
     */
    private static Double findRootGroundLevel(World world, double x, double startY, double z) {
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        for (int y = (int) startY; y >= (int) startY - ROOT_PATH_GROUND_SEARCH_DEPTH; y--) {
            Material material = world.getBlockAt(blockX, y, blockZ).getType();
            if (material.isSolid() && !isUnstrippedLog(material) && !Tag.LEAVES.isTagged(material)) {
                return y + 1.0;
            }
        }
        return null;
    }

    /**
     * Draws a root path from its origin up to the given point, with a few loose fibres at its tip.
     *
     * @param world The world to draw in.
     * @param points The points of the root, from {@link #buildRootPath}.
     * @param endIndex The last point to draw.
     */
    public static void renderRootPath(World world, List<double[]> points, int endIndex) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i <= endIndex && i < points.size(); i++) {
            double[] point = points.get(i);
            Particle.DustOptions dust = (i % 3 == 0) ? ROOT_DUST_DARK : ROOT_DUST;
            spawnParticle(world, Particle.DUST, point[0], point[1], point[2], 1, 0, 0, 0, 0, dust);
            if (i >= endIndex - 1) {
                spawnParticle(world, Particle.DUST, point[0] + (random.nextDouble() - 0.5) * 0.12,
                        point[1] + 0.05 + random.nextDouble() * 0.14, point[2] + (random.nextDouble() - 0.5) * 0.12,
                        1, 0, 0, 0, 0, ROOT_DUST);
            }
        }
    }

    /**
     * Returns the top of the first ground block, solid or liquid, found scanning down from a height. Riding abilities
     * use it to keep their rider a set height above the ground.
     *
     * @param world The world to scan in.
     * @param x The X coordinate.
     * @param z The Z coordinate.
     * @param fromY The height to start scanning down from.
     * @param depth How far down to scan.
     * @return The Y of the ground's top surface, or null if there is no ground within the depth.
     */
    public static Double findGroundSurface(World world, double x, double z, double fromY, double depth) {
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        int startY = Math.min((int) Math.floor(fromY), world.getMaxHeight() - 1);
        int endY = Math.max((int) Math.floor(fromY - depth), world.getMinHeight());
        for (int y = startY; y >= endY; y--) {
            Block block = world.getBlockAt(blockX, y, blockZ);
            if (block.isLiquid()) {
                return y + 1.0;
            }
            if (!block.isPassable()) {
                BoundingBox box = block.getBoundingBox();
                return box.getHeight() > 0 ? box.getMaxY() : y + 1.0;
            }
        }
        return null;
    }

    /**
     * Provides the direction a location faces, flattened onto the horizontal plane.
     *
     * @param location The location.
     * @return The horizontal unit direction.
     */
    public static Vector getHorizontalDirection(Location location) {
        Location level = location.clone();
        level.setPitch(0);
        return level.getDirection().setY(0).normalize();
    }

    /**
     * Softens the next fall of a player who just came off a riding ability, so ending a ride in the air is not punished.
     *
     * @param player The player who came off the ride.
     * @param reduction How much fall damage is taken off their next fall.
     * @param duration How long the softened landing lasts, in milliseconds.
     */
    public static void grantLandingGrace(Player player, double reduction, long duration) {
        landingGraces.put(player.getUniqueId(), new LandingGrace(System.currentTimeMillis() + duration, reduction));
    }

    /**
     * Takes the landing grace off the fall damage of a player who just came off a riding ability, so ending a ride
     * high up is not punished while bigger falls still hurt.
     *
     * @param e The event.
     */
    public static void softenLanding(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL || !(e.getEntity() instanceof Player player)) {
            return;
        }

        LandingGrace grace = landingGraces.remove(player.getUniqueId());
        if (Objects.isNull(grace) || System.currentTimeMillis() > grace.expiry()) {
            return;
        }

        double damage = e.getDamage() - grace.reduction();
        if (damage <= 0) {
            e.setCancelled(true);
        } else {
            e.setDamage(damage);
        }
    }

    /**
     * Drops the softened landing of a player who left or died.
     *
     * @param uuid The player's UUID.
     */
    public static void clearLandingGrace(UUID uuid) {
        landingGraces.remove(uuid);
    }

    /**
     * Finds the sourceable flower closest to the player's look direction.
     *
     * @param ability The ability sourcing the flower.
     * @param player The player sourcing the flower.
     * @param range How far away the flower can be.
     * @param angle How far (in degrees) the flower can be from the look direction.
     * @return The flower, or null if there is none.
     */
    public static Block findTargetedFlower(Ability ability, Player player, double range, double angle) {
        Location eye = player.getEyeLocation();
        Vector look = eye.getDirection().normalize();
        double minDot = Math.cos(Math.toRadians(angle));
        double rangeSq = range * range;
        int r = (int) Math.ceil(range);
        Block eyeBlock = eye.getBlock();

        Block best = null;
        double bestDot = minDot;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    Block candidate = eyeBlock.getRelative(x, y, z);
                    if (!AranarthUtils.isFlower(candidate.getType())) {
                        continue;
                    }
                    Location candidateCenter = candidate.getLocation().add(0.5, 0.5, 0.5);
                    Vector toFlower = candidateCenter.toVector().subtract(eye.toVector());
                    double distSq = toFlower.lengthSquared();
                    if (distSq > rangeSq || distSq < 0.01) {
                        continue;
                    }
                    double dot = toFlower.clone().normalize().dot(look);
                    if (dot <= bestDot) {
                        continue;
                    }
                    if (TempBlock.isTempBlock(candidate) || !isPathClear(eye, candidateCenter)
                            || !canBendBlock(player, candidate)
                            || GeneralMethods.isRegionProtectedFromBuild(ability, candidate.getLocation())) {
                        continue;
                    }
                    best = candidate;
                    bestDot = dot;
                }
            }
        }
        return best;
    }

    /**
     * Checks that no solid block sits between the two locations.
     *
     * @param from The starting location.
     * @param to The ending location.
     * @return Whether the path between the locations is clear.
     */
    public static boolean isPathClear(Location from, Location to) {
        Vector path = to.toVector().subtract(from.toVector());
        double length = path.length();
        if (length < 0.01) {
            return true;
        }
        Block target = to.getBlock();
        Vector step = path.normalize().multiply(0.25);
        Location point = from.clone();
        for (double d = 0; d < length; d += 0.25) {
            Block block = point.getBlock();
            if (block.equals(target)) {
                return true;
            }
            if (block.getType().isSolid()) {
                return false;
            }
            point.add(step);
        }
        return true;
    }

    /**
     * Temporarily turns a flower to air. Tall flowers are cleared as a whole so no floating half is left behind.
     *
     * @param block The flower.
     * @return The temporary blocks, to be given to revertFlower() when the ability ends.
     */
    public static List<TempBlock> breakFlower(Block block) {
        List<TempBlock> tempBlocks = new ArrayList<>();
        if (block.getBlockData() instanceof Bisected bisected) {
            Block lower = bisected.getHalf() == Bisected.Half.TOP ? block.getRelative(BlockFace.DOWN) : block;
            Block upper = lower.getRelative(BlockFace.UP);
            Material flowerType = block.getType();
            if (lower.getType() == flowerType && !TempBlock.isTempBlock(lower)) {
                tempBlocks.add(new TempBlock(lower, Material.AIR.createBlockData()));
            }
            if (upper.getType() == flowerType && !TempBlock.isTempBlock(upper)) {
                tempBlocks.add(new TempBlock(upper, Material.AIR.createBlockData()));
            }
        } else {
            tempBlocks.add(new TempBlock(block, Material.AIR.createBlockData()));
        }
        return tempBlocks;
    }

    /**
     * Restores a flower that was broken with breakFlower().
     *
     * @param tempBlocks The temporary blocks of the flower.
     */
    public static void revertFlower(List<TempBlock> tempBlocks) {
        // Revert in reverse order so the upper half of a tall flower is restored first
        for (int i = tempBlocks.size() - 1; i >= 0; i--) {
            TempBlock tempBlock = tempBlocks.get(i);
            // A block placed in the flower's spot removes the TempBlock, and must not be overwritten by the flower
            if (!tempBlock.isReverted() && TempBlock.isTempBlock(tempBlock.getBlock())) {
                tempBlock.revertBlock();
            }
        }
        tempBlocks.clear();
    }

    /**
     * Spawns a bending particle, scaled per viewer by their /particles value.
     *
     * @param world The world to spawn the particle in.
     * @param particle The particle to spawn.
     * @param location The location to spawn the particle at.
     * @param count The base number of particles, before scaling.
     * @param offsetX The X offset.
     * @param offsetY The Y offset.
     * @param offsetZ The Z offset.
     * @param extra The extra particle data, typically the speed.
     */
    public static void spawnParticle(World world, Particle particle, Location location, int count,
            double offsetX, double offsetY, double offsetZ, double extra) {
        spawnParticle(world, particle, location, count, offsetX, offsetY, offsetZ, extra, null, false);
    }

    /**
     * Spawns a bending particle with data, scaled per viewer by their /particles value.
     *
     * @param world The world to spawn the particle in.
     * @param particle The particle to spawn.
     * @param location The location to spawn the particle at.
     * @param count The base number of particles, before scaling.
     * @param offsetX The X offset.
     * @param offsetY The Y offset.
     * @param offsetZ The Z offset.
     * @param extra The extra particle data, typically the speed.
     * @param data The particle data.
     */
    public static <T> void spawnParticle(World world, Particle particle, Location location, int count,
            double offsetX, double offsetY, double offsetZ, double extra, T data) {
        spawnParticle(world, particle, location, count, offsetX, offsetY, offsetZ, extra, data, false);
    }

    /**
     * Spawns a bending particle with data, scaled per viewer by their /particles value.
     *
     * @param world The world to spawn the particle in.
     * @param particle The particle to spawn.
     * @param location The location to spawn the particle at.
     * @param count The base number of particles, before scaling.
     * @param offsetX The X offset.
     * @param offsetY The Y offset.
     * @param offsetZ The Z offset.
     * @param extra The extra particle data, typically the speed.
     * @param data The particle data.
     * @param force Whether the particle is sent to viewers at the extended range.
     */
    public static <T> void spawnParticle(World world, Particle particle, Location location, int count,
            double offsetX, double offsetY, double offsetZ, double extra, T data, boolean force) {
        spawnParticle(world, particle, location.getX(), location.getY(), location.getZ(), count,
                offsetX, offsetY, offsetZ, extra, data, force);
    }

    /**
     * Spawns a bending particle, scaled per viewer by their /particles value.
     *
     * @param world The world to spawn the particle in.
     * @param particle The particle to spawn.
     * @param x The X coordinate.
     * @param y The Y coordinate.
     * @param z The Z coordinate.
     * @param count The base number of particles, before scaling.
     * @param offsetX The X offset.
     * @param offsetY The Y offset.
     * @param offsetZ The Z offset.
     * @param extra The extra particle data, typically the speed.
     */
    public static void spawnParticle(World world, Particle particle, double x, double y, double z, int count,
            double offsetX, double offsetY, double offsetZ, double extra) {
        spawnParticle(world, particle, x, y, z, count, offsetX, offsetY, offsetZ, extra, null, false);
    }

    /**
     * Spawns a bending particle with data, scaled per viewer by their /particles value.
     *
     * @param world The world to spawn the particle in.
     * @param particle The particle to spawn.
     * @param x The X coordinate.
     * @param y The Y coordinate.
     * @param z The Z coordinate.
     * @param count The base number of particles, before scaling.
     * @param offsetX The X offset.
     * @param offsetY The Y offset.
     * @param offsetZ The Z offset.
     * @param extra The extra particle data, typically the speed.
     * @param data The particle data.
     */
    public static <T> void spawnParticle(World world, Particle particle, double x, double y, double z, int count,
            double offsetX, double offsetY, double offsetZ, double extra, T data) {
        spawnParticle(world, particle, x, y, z, count, offsetX, offsetY, offsetZ, extra, data, false);
    }

    /**
     * Spawns a bending particle with data for only the viewers that pass the filter, scaled per viewer by their
     * /particles value. Used for effects that only some players may see, such as a hidden trap.
     *
     * @param world The world to spawn the particle in.
     * @param particle The particle to spawn.
     * @param location The location to spawn the particle at.
     * @param count The base number of particles, before scaling.
     * @param offsetX The X offset.
     * @param offsetY The Y offset.
     * @param offsetZ The Z offset.
     * @param extra The extra particle data, typically the speed.
     * @param data The particle data.
     * @param viewerFilter Decides which players see the particle.
     */
    public static <T> void spawnParticle(World world, Particle particle, Location location, int count,
            double offsetX, double offsetY, double offsetZ, double extra, T data, Predicate<Player> viewerFilter) {
        spawnParticle(world, particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra, data, false,
                viewerFilter);
    }

    private static <T> void spawnParticle(World world, Particle particle, double x, double y, double z, int count,
            double offsetX, double offsetY, double offsetZ, double extra, T data, boolean force) {
        spawnParticle(world, particle, x, y, z, count, offsetX, offsetY, offsetZ, extra, data, force, null);
    }

    /**
     * Sends a bending particle to each viewer in range, matching the reach of World#spawnParticle.
     * A count of 0 is a single directional particle using the offsets as its velocity, so the
     * packet is repeated or skipped rather than having its count changed.
     *
     * @param world The world to spawn the particle in.
     * @param particle The particle to spawn.
     * @param x The X coordinate.
     * @param y The Y coordinate.
     * @param z The Z coordinate.
     * @param count The base number of particles, before scaling.
     * @param offsetX The X offset.
     * @param offsetY The Y offset.
     * @param offsetZ The Z offset.
     * @param extra The extra particle data, typically the speed.
     * @param data The particle data.
     * @param force Whether the particle is sent to viewers at the extended range.
     * @param viewerFilter Decides which players see the particle, or null for every player in range.
     */
    private static <T> void spawnParticle(World world, Particle particle, double x, double y, double z, int count,
            double offsetX, double offsetY, double offsetZ, double extra, T data, boolean force, Predicate<Player> viewerFilter) {
        double maxDistanceSquared = force ? PARTICLE_FORCED_RANGE_SQUARED : PARTICLE_RANGE_SQUARED;
        for (Player viewer : world.getPlayers()) {
            if (Objects.nonNull(viewerFilter) && !viewerFilter.test(viewer)) {
                continue;
            }
            Location viewerLocation = viewer.getLocation();
            double distanceX = viewerLocation.getX() - x;
            double distanceY = viewerLocation.getY() - y;
            double distanceZ = viewerLocation.getZ() - z;
            if (distanceX * distanceX + distanceY * distanceY + distanceZ * distanceZ > maxDistanceSquared) {
                continue;
            }

            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(viewer.getUniqueId());
            int percent = Objects.isNull(aranarthPlayer) ? 100 : aranarthPlayer.getParticleNum();
            int amount = scaleParticleCount(Math.max(count, 1), percent);
            if (amount == 0) {
                continue;
            }

            if (count == 0) {
                for (int i = 0; i < amount; i++) {
                    viewer.spawnParticle(particle, x, y, z, 0, offsetX, offsetY, offsetZ, extra, data, force);
                }
            } else {
                viewer.spawnParticle(particle, x, y, z, amount, offsetX, offsetY, offsetZ, extra, data, force);
            }
        }
    }

    /**
     * Scales a particle count, rolling the fractional remainder so that the single particles
     * most abilities spawn in loops still thin out evenly at low percentages.
     *
     * @param count The base number of particles.
     * @param percent The viewer's /particles value.
     * @return The number of particles to show the viewer.
     */
    private static int scaleParticleCount(int count, int percent) {
        if (percent == 100) {
            return count;
        }
        double scaled = count * (percent / 100.0);
        int whole = (int) scaled;
        return ThreadLocalRandom.current().nextDouble() < scaled - whole ? whole + 1 : whole;
    }

    /**
     * Plays the configured Airbending particle, scaled per viewer by their /particles value.
     * Mirrors AirAbility#playAirbendingParticles, which would broadcast to every viewer.
     *
     * @param location The location to spawn the particle at.
     * @param amount The base number of particles, before scaling.
     * @param offsetX The X offset.
     * @param offsetY The Y offset.
     * @param offsetZ The Z offset.
     */
    public static void playAirbendingParticles(Location location, int amount, double offsetX, double offsetY, double offsetZ) {
        Particle particle = getAirbendingParticle();
        Object data = switch (particle.getDataType().getSimpleName()) {
            case "Color" -> Color.WHITE;
            case "BlockData" -> Material.WHITE_WOOL.createBlockData();
            case "DustOptions" -> new Particle.DustOptions(Color.WHITE, 1.0f);
            case "DustTransition" -> new Particle.DustTransition(Color.WHITE, Color.WHITE, 1.0f);
            case "Float" -> 1.0f;
            case "Integer" -> 1;
            case "ItemStack" -> new ItemStack(Material.WHITE_WOOL);
            case "Spell" -> new Particle.Spell(Color.WHITE, 1.0f);
            case "Trail" -> new Particle.Trail(location, Color.WHITE, 1);
            case "Vibration" -> new Vibration(new Vibration.Destination.BlockDestination(location.getBlock()), 0);
            default -> null;
        };
        spawnParticle(location.getWorld(), particle, location, amount, offsetX, offsetY, offsetZ, 0, data, true);
    }

    /**
     * Gets the configured Air particle directly from the ProjectKorra config.
     * AirAbility#getAirbendingParticles has a different return type between the compile and server versions of
     * ProjectKorra, so calling it throws a NoSuchMethodError at runtime.
     *
     * @return The configured Air particle, or EFFECT if it is not a valid particle.
     */
    private static Particle getAirbendingParticle() {
        try {
            return Particle.valueOf(AirAbility.getConfig().getString("Properties.Air.Particles", "EFFECT").toUpperCase());
        } catch (IllegalArgumentException e) {
            return Particle.EFFECT;
        }
    }

    /**
     * Plays the Lightningbending particle, scaled per viewer by their /particles value.
     * Mirrors FireAbility#playLightningbendingParticle, which would broadcast to every viewer.
     *
     * @param location The location to spawn the particle at.
     * @param offsetX The X offset.
     * @param offsetY The Y offset.
     * @param offsetZ The Z offset.
     */
    public static void playLightningbendingParticle(Location location, double offsetX, double offsetY, double offsetZ) {
        spawnParticle(location.getWorld(), Particle.DUST, location, 1, offsetX, offsetY, offsetZ, 0, LIGHTNING_PARTICLE_DUST, true);
    }

    /**
     * Provides the bending damage multiplier of the player's rank, from 1x at Peasant up to 2.5x at Emperor.
     *
     * @param player The player.
     * @return The multiplier, 1 if the player has no data.
     */
    public static double getRankDamageMultiplier(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getAranarthPlayers().get(player.getUniqueId());
        if (Objects.isNull(aranarthPlayer) || aranarthPlayer.getRank() <= 0) {
            return 1.0;
        }
        return RANK_DAMAGE_MULTIPLIERS[Math.min(aranarthPlayer.getRank(), RANK_DAMAGE_MULTIPLIERS.length - 1)];
    }

    /**
     * Takes time off the player's current cooldowns of every ability of an element, removing each one that runs out.
     * An element also matches its sub-elements, so Earth covers Metal, Lava and Sand.
     *
     * @param player The player whose cooldowns are shortened.
     * @param element The element or sub-element whose cooldowns are shortened.
     * @param amount How much to take off each cooldown, in milliseconds.
     * @param skippedAbility The name of an ability whose cooldown is left alone, or null to shorten all of them.
     * @return True if at least one cooldown was shortened.
     */
    public static boolean shortenCooldowns(Player player, Element element, long amount, String skippedAbility) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bendingPlayer) || amount <= 0) {
            return false;
        }

        boolean isShortened = false;
        long now = System.currentTimeMillis();
        for (Map.Entry<String, Cooldown> entry : List.copyOf(bendingPlayer.getCooldowns().entrySet())) {
            String abilityName = entry.getKey();
            if (abilityName.equalsIgnoreCase(skippedAbility) || !isOfElement(CoreAbility.getAbility(abilityName), element)) {
                continue;
            }

            isShortened = true;
            long end = entry.getValue().getCooldown() - amount;
            if (end <= now) {
                bendingPlayer.removeCooldown(abilityName);
            } else {
                // Written to the map directly, as addCooldown would fire PlayerCooldownChangeEvent and let the per-world
                // and relic cooldown changes apply a second time. The board and move preview read the end time live
                bendingPlayer.getCooldowns().put(abilityName, new Cooldown(end, entry.getValue().isDatabase()));
            }
        }
        return isShortened;
    }

    /**
     * Provides whether an ability belongs to the element, or to one of its sub-elements.
     */
    private static boolean isOfElement(CoreAbility ability, Element element) {
        if (Objects.isNull(ability)) {
            return false;
        }
        Element abilityElement = ability.getElement();
        return abilityElement.equals(element)
                || (abilityElement instanceof Element.SubElement subElement && subElement.getParentElement().equals(element));
    }

    /**
     * Stores when a player's softened landing expires and how much fall damage it takes off.
     */
    private record LandingGrace(long expiry, double reduction) {
    }
}
