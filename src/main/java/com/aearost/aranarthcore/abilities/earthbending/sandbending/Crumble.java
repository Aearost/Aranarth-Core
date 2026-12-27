package com.aearost.aranarthcore.abilities.earthbending.sandbending;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.SandAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.region.RegionProtection;
import com.projectkorra.projectkorra.util.TempBlock;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundGroup;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventException;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.RegisteredListener;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents Crumble, which stomps the earth and, once sneak is held and released, crumbles the earth around the source
 * into the sand, gravel or concrete powder closest to its color until it reverts.
 */
public class Crumble extends SandAbility implements AddonAbility {

    /** Ticks between each ring of the crumbling wave. */
    private static final int RING_STEP_TICKS = 2;
    /** Ticks between each charge indicator ring. */
    private static final int INDICATOR_INTERVAL_TICKS = 4;
    /** How far above or below the source a surface block may sit and still crumble. */
    private static final int SURFACE_SEARCH_RANGE = 2;
    /** Most plant blocks stacked on a surface block, such as both halves of tall grass. */
    private static final int MAX_PLANT_HEIGHT = 2;
    /** Waves around the edge of each harmonic that bends the crumbled area out of a perfect circle. */
    private static final int[] EDGE_HARMONICS = {2, 3, 5};
    /** Share of {@code EdgeVariation} each harmonic gets, adding up to 1. */
    private static final double[] EDGE_WEIGHTS = {0.45, 0.35, 0.2};
    /** Blocks softer than this, such as dirt, clay and mud, grind with muffled sounds instead of crumbling rubble. */
    private static final float SOFT_HARDNESS = 1.0f;
    /** Partial blocks that still crumble, as they are ground blocks with a nearly full shape. */
    private static final Set<Material> PARTIAL_CRUMBLE_TYPES = EnumSet.of(Material.FARMLAND, Material.DIRT_PATH);
    /** Earthbendable blocks that never crumble, as removing them for a moment would break redstone, spawn points or compasses. */
    private static final Set<Material> EXCLUDED_TYPES = EnumSet.of(Material.OBSERVER, Material.REDSTONE_LAMP, Material.REDSTONE_BLOCK,
            Material.RESPAWN_ANCHOR, Material.LODESTONE);
    /** The hand-picked sand each common earth block crumbles into. Colored terracotta, concrete and ores follow name rules instead. */
    private static final Map<Material, Material> CURATED_TYPES = buildCuratedTypes();
    /** Every material Crumble can create, compared by map color for blocks without a hand-picked sand. */
    private static final List<Material> FALLBACK_TYPES = buildFallbackTypes();
    /** Abilities of AranarthCore that ProjectAddons has a disabled ability of the same name for. */
    private static final Set<String> PROJECT_ADDONS_SHARED_NAMES = Set.of("BloodGrip", "Crumble");
    private static final String PROJECT_ADDONS_LISTENER = "me.simplicitee.project.addons.MainListener";

    private static final Map<UUID, Crumble> activeInstances = new HashMap<>();
    /** Source material - the sand it crumbles into, filled the first time each material crumbles. */
    private static final Map<Material, Material> crumbledTypes = new EnumMap<>(Material.class);

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.SELECT_RANGE)
    private double selectRange;
    @Attribute(Attribute.RADIUS)
    private double maxRadius;
    @Attribute(Attribute.CHARGE_DURATION)
    private long chargeTime;
    @Attribute("RevertTime")
    private long revertTime;
    private double minRadius;
    private long stompDelay;
    private long sneakWindow;
    /** Most the edge strays from the circle, as a share of the radius. */
    private double edgeVariation;

    private Phase phase;
    private Block center;
    private long chargeStartTime;
    private boolean isFullyCharged;
    private int lastWholeRadius;
    /** Random phase of each edge harmonic, rolled once per cast so the preview matches the crumbled shape. */
    private final double[] edgePhases = new double[EDGE_HARMONICS.length];
    private double finalRadius;
    private int ringRadius;
    private int tickCount;

    /**
     * Stomps the earth source the player clicked, or the one under their feet, starting the charge.
     *
     * @param player The player using the ability.
     */
    public Crumble(Player player) {
        super(player);
        if (!bPlayer.canBend(this) || !isGrounded()) {
            return;
        }

        cooldown = AbilityConfig.getLong("Crumble.Cooldown");
        selectRange = AbilityConfig.getDouble("Crumble.SelectRange");
        minRadius = AbilityConfig.getDouble("Crumble.MinRadius");
        maxRadius = AbilityConfig.getDouble("Crumble.MaxRadius");
        chargeTime = AbilityConfig.getLong("Crumble.ChargeTime");
        revertTime = AbilityConfig.getLong("Crumble.RevertTime");
        stompDelay = AbilityConfig.getLong("Crumble.StompDelay");
        sneakWindow = AbilityConfig.getLong("Crumble.SneakWindow");
        edgeVariation = AbilityConfig.getDouble("Crumble.EdgeVariation");
        AranarthBendingUtils.calculateAttributesEarly(this);

        Block source = findSource();
        if (Objects.isNull(source)) {
            return;
        }

        center = source;
        phase = Phase.STOMPING;
        playStomp(source);
        activeInstances.put(player.getUniqueId(), this);
        start();
    }

    /**
     * Finds the block the player is looking at within the select range, falling back to the block under their feet.
     *
     * @return The source block, or null if neither can crumble.
     */
    private Block findSource() {
        Block targetBlock = player.getTargetBlockExact((int) Math.ceil(selectRange));
        if (Objects.nonNull(targetBlock) && canCrumble(targetBlock)) {
            return targetBlock;
        }

        Block underFeet = player.getLocation().subtract(0, 0.1, 0).getBlock();
        return canCrumble(underFeet) ? underFeet : null;
    }

    /**
     * Shows the stomp under the player's feet, using the block they stand on.
     *
     * @param source The source block, used for the particles when the player stands on something that is not earth.
     */
    private void playStomp(Block source) {
        Location feet = player.getLocation();
        World world = feet.getWorld();
        Block underFeet = feet.clone().subtract(0, 0.1, 0).getBlock();
        BlockData stompData = isEarth(underFeet) ? underFeet.getBlockData() : source.getBlockData();

        AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, feet.clone().add(0, 0.1, 0), 30, 0.4, 0.05, 0.4, 0.1, stompData);
        for (int angle = 0; angle < 360; angle += 30) {
            double radians = Math.toRadians(angle);
            Location ringPoint = feet.clone().add(Math.cos(radians), 0.1, Math.sin(radians));
            AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, ringPoint, 3, 0.05, 0.05, 0.05, 0, stompData);
        }

        world.playSound(feet, Sound.ENTITY_PLAYER_BIG_FALL, 1.0f, 0.7f);
        world.playSound(feet, stompData.getSoundGroup().getBreakSound(), 1.0f, 0.6f);
    }

    /**
     * Waits out the stomp, then charges while sneak is held and crumbles the ground once sneak is released.
     */
    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead()) {
            remove();
            return;
        }

        switch (phase) {
            case STOMPING -> progressStomping();
            case CHARGING -> progressCharging();
            case CRUMBLING -> progressCrumbling();
        }
    }

    private void progressStomping() {
        if (!isGrounded()) {
            remove();
            return;
        }

        long elapsed = System.currentTimeMillis() - getStartTime();
        if (elapsed < stompDelay) {
            return;
        }

        if (player.isSneaking()) {
            startCharging();
        } else if (elapsed >= stompDelay + sneakWindow) {
            remove();
        }
    }

    /**
     * Rolls this cast's edge shape and starts grinding the ground.
     */
    private void startCharging() {
        phase = Phase.CHARGING;
        chargeStartTime = System.currentTimeMillis();
        lastWholeRadius = (int) minRadius;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < edgePhases.length; i++) {
            edgePhases[i] = random.nextDouble(2 * Math.PI);
        }

        playBreak(center.getLocation().add(0.5, 1, 0.5), center.getBlockData(), 0.8f, 0.6f);
    }

    private void progressCharging() {
        if (!isGrounded()) {
            remove();
            return;
        }

        double chargeFraction = Math.min(1.0, (double) (System.currentTimeMillis() - chargeStartTime) / chargeTime);
        double radius = minRadius + (maxRadius - minRadius) * chargeFraction;
        if (!player.isSneaking()) {
            finalRadius = radius;
            ringRadius = 0;
            tickCount = 0;
            phase = Phase.CRUMBLING;
            BendingMotionUtils.play(this);
            return;
        }

        playChargeSounds(radius, chargeFraction);
        tickCount++;
        if (tickCount % INDICATOR_INTERVAL_TICKS == 0) {
            showChargeRing(radius);
        }
    }

    /**
     * Plays a grinding rumble rising in pitch with the charge, a crack each time the radius grows by a whole block and a
     * final crunch at full charge, all in the sound of the source block.
     *
     * @param radius The current radius.
     * @param chargeFraction How far the charge is, from 0 to 1.
     */
    private void playChargeSounds(double radius, double chargeFraction) {
        Location middle = center.getLocation().add(0.5, 1, 0.5);
        BlockData sourceData = center.getBlockData();
        if (tickCount % INDICATOR_INTERVAL_TICKS == 0 && !isFullyCharged) {
            playGrind(middle, sourceData, 0.7f, (float) (0.6 + 0.6 * chargeFraction));
        }

        int wholeRadius = (int) radius;
        if (wholeRadius > lastWholeRadius) {
            lastWholeRadius = wholeRadius;
            playBreak(middle, sourceData, 0.8f, (float) (0.7 + 0.3 * chargeFraction));
        }

        if (chargeFraction >= 1.0 && !isFullyCharged) {
            isFullyCharged = true;
            playBreak(middle, sourceData, 1.0f, 1.2f);
        }
    }

    /**
     * Plays a short grinding sound of the block wearing down: muffled thuds for soft blocks like dirt, and scraping
     * rubble for hard ones like stone, over the hiss of forming sand.
     *
     * @param location Where the sound plays.
     * @param data The block being ground.
     * @param volume The volume.
     * @param pitch The pitch.
     */
    private void playGrind(Location location, BlockData data, float volume, float pitch) {
        World world = location.getWorld();
        SoundGroup soundGroup = data.getSoundGroup();
        if (isSoft(data)) {
            world.playSound(location, soundGroup.getStepSound(), volume * 0.6f, pitch * 0.8f);
            world.playSound(location, Sound.BLOCK_ROOTED_DIRT_STEP, volume * 0.6f, pitch * 0.8f);
            world.playSound(location, Sound.BLOCK_SAND_STEP, volume * 0.4f, pitch);
        } else {
            world.playSound(location, soundGroup.getHitSound(), volume, pitch);
            world.playSound(location, Sound.BLOCK_GRAVEL_HIT, volume * 0.8f, pitch * 0.9f);
            world.playSound(location, Sound.BLOCK_SUSPICIOUS_GRAVEL_STEP, volume * 0.5f, pitch);
            world.playSound(location, Sound.BLOCK_SAND_STEP, volume * 0.4f, pitch);
        }
    }

    /**
     * Plays the block giving way: a soft, crumbling collapse for soft blocks like dirt, and a cracking rubble crunch for
     * hard ones like stone, over the pour of fresh sand.
     *
     * @param location Where the sound plays.
     * @param data The block giving way.
     * @param volume The volume.
     * @param pitch The pitch.
     */
    private void playBreak(Location location, BlockData data, float volume, float pitch) {
        World world = location.getWorld();
        SoundGroup soundGroup = data.getSoundGroup();
        if (isSoft(data)) {
            world.playSound(location, soundGroup.getBreakSound(), volume * 0.7f, pitch * 0.8f);
            world.playSound(location, Sound.BLOCK_ROOTED_DIRT_BREAK, volume * 0.7f, pitch * 0.8f);
            world.playSound(location, Sound.BLOCK_SAND_BREAK, volume * 0.5f, pitch * 0.9f);
        } else {
            world.playSound(location, soundGroup.getBreakSound(), volume, pitch);
            world.playSound(location, Sound.BLOCK_GRAVEL_BREAK, volume * 0.9f, pitch * 0.8f);
            world.playSound(location, Sound.BLOCK_SUSPICIOUS_GRAVEL_BREAK, volume * 0.6f, pitch);
            world.playSound(location, Sound.BLOCK_SAND_BREAK, volume * 0.5f, pitch);
        }
    }

    private static boolean isSoft(BlockData data) {
        return data.getMaterial().getHardness() < SOFT_HARDNESS;
    }

    /**
     * Outlines the area that would crumble if sneak were released now.
     *
     * @param radius The current radius.
     */
    private void showChargeRing(double radius) {
        World world = center.getWorld();
        Location middle = center.getLocation().add(0.5, 1.1, 0.5);
        BlockData data = center.getBlockData();
        int points = Math.max(8, (int) (radius * 10));
        for (int i = 0; i < points; i++) {
            double radians = 2 * Math.PI * i / points;
            double edgeRadius = getEdgeRadius(radius, radians);
            Location ringPoint = middle.clone().add(Math.cos(radians) * edgeRadius, 0, Math.sin(radians) * edgeRadius);
            AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, ringPoint, 1, 0.05, 0.05, 0.05, 0, data);
        }
    }

    private void progressCrumbling() {
        tickCount++;
        if (tickCount % RING_STEP_TICKS != 0) {
            return;
        }

        crumbleRing(ringRadius);
        ringRadius++;
        if (ringRadius > Math.ceil(finalRadius * (1 + edgeVariation))) {
            remove();
        }
    }

    /**
     * Crumbles every surface block inside the edge whose distance from the center rounds up to the given ring, sounding
     * like the block most of the ring was made of.
     *
     * @param ring The ring, where 0 is the center block itself.
     */
    private void crumbleRing(int ring) {
        Map<Material, Integer> crumbledCounts = new HashMap<>();
        Map<Material, BlockData> crumbledData = new HashMap<>();
        for (int offsetX = -ring; offsetX <= ring; offsetX++) {
            for (int offsetZ = -ring; offsetZ <= ring; offsetZ++) {
                double distance = Math.sqrt(offsetX * offsetX + offsetZ * offsetZ);
                if (distance > ring || (ring > 0 && distance <= ring - 1)) {
                    continue;
                }
                if (ring > 0 && distance > getEdgeRadius(finalRadius, Math.atan2(offsetZ, offsetX))) {
                    continue;
                }

                Block surface = findSurface(center.getLocation().add(offsetX, 0, offsetZ));
                BlockData originalData = Objects.nonNull(surface) ? crumbleBlock(surface) : null;
                if (Objects.nonNull(originalData)) {
                    crumbledCounts.merge(originalData.getMaterial(), 1, Integer::sum);
                    crumbledData.putIfAbsent(originalData.getMaterial(), originalData);
                }
            }
        }

        if (crumbledCounts.isEmpty()) {
            return;
        }

        Material mostCrumbled = crumbledCounts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElseThrow();
        playBreak(center.getLocation().add(0.5, 1, 0.5), crumbledData.get(mostCrumbled), 1.0f, 0.8f);
    }

    /**
     * Provides how far the edge of the crumbled area reaches at the given angle, wobbling around the radius so the area
     * is a rounded blob rather than a perfect circle or a square.
     *
     * @param radius The radius the edge wobbles around.
     * @param angle The angle from the center, in radians.
     * @return The edge distance at that angle.
     */
    private double getEdgeRadius(double radius, double angle) {
        double wobble = 0;
        for (int i = 0; i < EDGE_HARMONICS.length; i++) {
            wobble += EDGE_WEIGHTS[i] * Math.sin(EDGE_HARMONICS[i] * angle + edgePhases[i]);
        }
        return radius * (1 + edgeVariation * wobble);
    }

    /**
     * Finds the ground block at the given column, looking through any plants growing on it.
     *
     * @param location A location in the column, at the center's height.
     * @return The ground block, or null if the column holds no ground near the center's height.
     */
    private Block findSurface(Location location) {
        Block surface = GeneralMethods.getTopBlock(location, SURFACE_SEARCH_RANGE);
        for (int i = 0; i < MAX_PLANT_HEIGHT && !isAir(surface.getType()) && surface.isPassable(); i++) {
            surface = surface.getRelative(BlockFace.DOWN);
        }
        return isAir(surface.getType()) || surface.isPassable() ? null : surface;
    }

    /**
     * Turns the block into its sand for the revert time, clearing the plants on top of it for as long.
     *
     * @param block The ground block.
     * @return The block's data from before it crumbled, or null if it did not crumble.
     */
    private BlockData crumbleBlock(Block block) {
        if (!canCrumble(block)) {
            return null;
        }

        // Anything other than plants or snow on top, such as a torch or a rail, leaves the block alone so it never pops off
        List<Block> plants = new ArrayList<>();
        Block above = block.getRelative(BlockFace.UP);
        while (!isAir(above.getType())) {
            if (plants.size() >= MAX_PLANT_HEIGHT || !isClearable(above)) {
                return null;
            }
            plants.add(above);
            above = above.getRelative(BlockFace.UP);
        }

        BlockData originalData = block.getBlockData();
        Material crumbledType = getCrumbledType(block.getType());
        for (Block plant : plants) {
            new TempBlock(plant, Material.AIR.createBlockData(), revertTime, this);
        }
        new TempBlock(block, crumbledType.createBlockData(), revertTime, this);

        World world = block.getWorld();
        Location top = block.getLocation().add(0.5, 1.05, 0.5);
        Particle.DustOptions[] palette = AranarthBendingUtils.pickSandDustPalette(crumbledType);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 3; i++) {
            AranarthBendingUtils.spawnParticle(world, Particle.DUST, top, 1, 0.3, 0.1, 0.3, 0, palette[random.nextInt(palette.length)]);
        }
        AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, top, 4, 0.3, 0.1, 0.3, 0, originalData);
        return originalData;
    }

    /**
     * Provides whether the block sitting on a crumbling block can be cleared for the revert time: a plant, snow layer,
     * vine or other replaceable cover, but never a liquid.
     *
     * @param block The block on top.
     * @return True if the block can be cleared.
     */
    private boolean isClearable(Block block) {
        if (!block.isPassable() || block.isLiquid() || TempBlock.isTempBlock(block)) {
            return false;
        }
        return isPlant(block) || Tag.REPLACEABLE.isTagged(block.getType());
    }

    /**
     * Provides whether the block is whole, non-sand earth that the player may change.
     *
     * @param block The block.
     * @return True if the block can crumble.
     */
    private boolean canCrumble(Block block) {
        Material type = block.getType();
        // Iron, copper and gold ores count as metal, but crumble like the stone around them so ore veins leave no holes
        boolean isEarthOrOre = isEarth(type) || (isMetal(type) && type.name().endsWith("_ORE"));
        if (!isEarthOrOre || isSand(type) || TempBlock.isTempBlock(block) || EXCLUDED_TYPES.contains(type)) {
            return false;
        }
        if (!type.isOccluding() && !PARTIAL_CRUMBLE_TYPES.contains(type)) {
            return false;
        }
        if (block.getState(false) instanceof TileState) {
            return false;
        }
        return AranarthBendingUtils.canBendBlock(player, block) && !RegionProtection.isRegionProtected(player, block.getLocation(), this);
    }

    private boolean isGrounded() {
        return player.getLocation().subtract(0, 0.1, 0).getBlock().getType().isSolid();
    }

    /**
     * Provides the sand a material crumbles into: its hand-picked sand, the concrete powder of its dye color, the sand of
     * its ore's stone, or else the sand closest to its map color.
     *
     * @param material The material of the earth block.
     * @return The sandbendable material it crumbles into.
     */
    public static Material getCrumbledType(Material material) {
        return crumbledTypes.computeIfAbsent(material, Crumble::findCrumbledType);
    }

    private static Material findCrumbledType(Material material) {
        Material curatedType = CURATED_TYPES.get(material);
        if (Objects.nonNull(curatedType)) {
            return curatedType;
        }

        String name = material.name();
        if (name.endsWith("_TERRACOTTA") || name.endsWith("_CONCRETE")) {
            for (DyeColor dyeColor : DyeColor.values()) {
                if (name.startsWith(dyeColor.name() + "_")) {
                    return Material.valueOf(dyeColor.name() + "_CONCRETE_POWDER");
                }
            }
        }
        if (name.endsWith("_ORE")) {
            if (name.startsWith("DEEPSLATE_")) {
                return Material.GRAY_CONCRETE_POWDER;
            }
            return name.startsWith("NETHER_") ? Material.RED_SAND : Material.GRAVEL;
        }

        return findClosestByMapColor(material);
    }

    /**
     * Finds the material Crumble can create whose map color is closest to the given material's.
     *
     * @param material The material of the earth block.
     * @return The closest sandbendable material.
     */
    private static Material findClosestByMapColor(Material material) {
        Color color = material.createBlockData().getMapColor();
        Material closest = Material.GRAVEL;
        int closestDistance = Integer.MAX_VALUE;
        for (Material fallbackType : FALLBACK_TYPES) {
            Color fallbackColor = fallbackType.createBlockData().getMapColor();
            int red = color.getRed() - fallbackColor.getRed();
            int green = color.getGreen() - fallbackColor.getGreen();
            int blue = color.getBlue() - fallbackColor.getBlue();
            int distance = red * red + green * green + blue * blue;
            if (distance < closestDistance) {
                closestDistance = distance;
                closest = fallbackType;
            }
        }
        return closest;
    }

    private static Map<Material, Material> buildCuratedTypes() {
        Map<Material, Material> types = new EnumMap<>(Material.class);
        putAll(types, Material.GRAVEL, Material.STONE, Material.COBBLESTONE, Material.MOSSY_COBBLESTONE, Material.SMOOTH_STONE,
                Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS, Material.CHISELED_STONE_BRICKS,
                Material.ANDESITE, Material.POLISHED_ANDESITE, Material.TUFF, Material.POLISHED_TUFF, Material.CHISELED_TUFF,
                Material.TUFF_BRICKS, Material.CHISELED_TUFF_BRICKS);
        putAll(types, Material.RED_SAND, Material.GRANITE, Material.POLISHED_GRANITE, Material.DRIPSTONE_BLOCK, Material.NETHERRACK,
                Material.CRIMSON_NYLIUM, Material.BRICKS, Material.TERRACOTTA, Material.MAGMA_BLOCK);
        putAll(types, Material.SAND, Material.END_STONE, Material.END_STONE_BRICKS);
        putAll(types, Material.SOUL_SAND, Material.SOUL_SOIL);
        putAll(types, Material.WHITE_CONCRETE_POWDER, Material.DIORITE, Material.POLISHED_DIORITE, Material.CALCITE);
        putAll(types, Material.LIGHT_GRAY_CONCRETE_POWDER, Material.CLAY);
        putAll(types, Material.GRAY_CONCRETE_POWDER, Material.DEEPSLATE, Material.COBBLED_DEEPSLATE, Material.POLISHED_DEEPSLATE,
                Material.DEEPSLATE_BRICKS, Material.CRACKED_DEEPSLATE_BRICKS, Material.DEEPSLATE_TILES, Material.CRACKED_DEEPSLATE_TILES,
                Material.CHISELED_DEEPSLATE, Material.BASALT, Material.POLISHED_BASALT, Material.SMOOTH_BASALT);
        putAll(types, Material.BLACK_CONCRETE_POWDER, Material.BLACKSTONE, Material.GILDED_BLACKSTONE, Material.POLISHED_BLACKSTONE,
                Material.POLISHED_BLACKSTONE_BRICKS, Material.CRACKED_POLISHED_BLACKSTONE_BRICKS, Material.CHISELED_POLISHED_BLACKSTONE,
                Material.OBSIDIAN, Material.CRYING_OBSIDIAN, Material.COAL_BLOCK);
        putAll(types, Material.BROWN_CONCRETE_POWDER, Material.DIRT, Material.COARSE_DIRT, Material.ROOTED_DIRT, Material.GRASS_BLOCK,
                Material.PODZOL, Material.MYCELIUM, Material.DIRT_PATH, Material.FARMLAND, Material.MUD, Material.PACKED_MUD,
                Material.MUD_BRICKS, Material.ANCIENT_DEBRIS);
        putAll(types, Material.RED_CONCRETE_POWDER, Material.NETHER_BRICKS, Material.CRACKED_NETHER_BRICKS, Material.CHISELED_NETHER_BRICKS,
                Material.RED_NETHER_BRICKS);
        putAll(types, Material.CYAN_CONCRETE_POWDER, Material.PRISMARINE, Material.PRISMARINE_BRICKS, Material.DARK_PRISMARINE,
                Material.WARPED_NYLIUM);
        putAll(types, Material.PURPLE_CONCRETE_POWDER, Material.AMETHYST_BLOCK, Material.BUDDING_AMETHYST);
        putAll(types, Material.YELLOW_CONCRETE_POWDER, Material.GLOWSTONE);
        putAll(types, Material.LIGHT_BLUE_CONCRETE_POWDER, Material.DIAMOND_BLOCK);
        putAll(types, Material.LIME_CONCRETE_POWDER, Material.EMERALD_BLOCK);
        putAll(types, Material.BLUE_CONCRETE_POWDER, Material.LAPIS_BLOCK);
        return Map.copyOf(types);
    }

    private static void putAll(Map<Material, Material> types, Material crumbledType, Material... sources) {
        for (Material source : sources) {
            types.put(source, crumbledType);
        }
    }

    private static List<Material> buildFallbackTypes() {
        List<Material> types = new ArrayList<>(List.of(Material.SAND, Material.RED_SAND, Material.GRAVEL, Material.SOUL_SAND));
        for (DyeColor dyeColor : DyeColor.values()) {
            types.add(Material.valueOf(dyeColor.name() + "_CONCRETE_POWDER"));
        }
        return List.copyOf(types);
    }

    /**
     * Provides whether the block is currently crumbled by Crumble, so it can be kept from falling or exploding into
     * items while its original block waits to return.
     *
     * @param block The block.
     * @return True if the block is a crumbled block or a plant cleared off one.
     */
    public static boolean isCrumbledBlock(Block block) {
        TempBlock tempBlock = TempBlock.get(block);
        return Objects.nonNull(tempBlock) && tempBlock.getAbility().filter(ability -> ability instanceof Crumble).isPresent();
    }

    /**
     * Wraps ProjectAddons' click and sneak handlers so they skip players with an ability bound that both plugins
     * have. ProjectAddons looks the ability up by name, finds the one of AranarthCore and then fails to start its own disabled
     * one, logging an error every time.
     */
    public static void blockProjectAddonsTrigger() {
        wrapProjectAddonsHandlers(PlayerInteractEvent.getHandlerList());
        wrapProjectAddonsHandlers(PlayerToggleSneakEvent.getHandlerList());
    }

    private static void wrapProjectAddonsHandlers(HandlerList handlerList) {
        for (RegisteredListener registered : handlerList.getRegisteredListeners()) {
            if (!registered.getListener().getClass().getName().equals(PROJECT_ADDONS_LISTENER)) {
                continue;
            }

            EventExecutor executor = (listener, event) -> {
                if (event instanceof PlayerEvent playerEvent && isSharedAbilityBound(playerEvent.getPlayer())) {
                    return;
                }
                try {
                    registered.callEvent(event);
                } catch (EventException e) {
                    AranarthCore.getInstance().getLogger().warning("ProjectAddons failed to handle " + event.getEventName() + ": " + e.getMessage());
                }
            };
            handlerList.unregister(registered);
            handlerList.register(new RegisteredListener(registered.getListener(), executor, registered.getPriority(), registered.getPlugin(),
                    registered.isIgnoringCancelled()));
        }
    }

    private static boolean isSharedAbilityBound(Player player) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        return Objects.nonNull(bendingPlayer) && PROJECT_ADDONS_SHARED_NAMES.contains(bendingPlayer.getBoundAbilityName());
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return activeInstances.containsKey(uuid);
    }

    /**
     * Ends the ability, starting the cooldown only if the ground crumbled.
     */
    @Override
    public void remove() {
        super.remove();
        activeInstances.remove(player.getUniqueId());
        if (phase == Phase.CRUMBLING) {
            bPlayer.addCooldown(this);
        }
    }

    @Override
    public boolean isSneakAbility() {
        return true;
    }

    @Override
    public boolean isHarmlessAbility() {
        return true;
    }

    @Override
    public long getCooldown() {
        return cooldown;
    }

    @Override
    public Location getLocation() {
        return Objects.nonNull(center) ? center.getLocation() : player.getLocation();
    }

    @Override
    public String getName() {
        return "Crumble";
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
    }

    @Override
    public String getAuthor() {
        return "Simplicitee, Aearost (Maintainer)";
    }

    @Override
    public String getVersion() {
        return "1.0";
    }

    @Override
    public String getDescription() {
        return "Stomp the earth and crumble it into a sandbendable source, making sendbending accessible nearly anywhere! " +
                "Hold sneak longer to crumble a wider area. The ground returns to normal after a short while.\n"
                + ChatUtils.translateToColor("&fUsage: Left-click (earth source) > Hold Sneak > Release Sneak");
    }

    /**
     * Represents the stages of Crumble: the stomp, the sneak charge and the crumbling wave.
     */
    private enum Phase {
        STOMPING, CHARGING, CRUMBLING
    }
}
