package com.aearost.aranarthcore.abilities.earthbending.combo;

import com.aearost.aranarthcore.abilities.BendingRing;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.ComboAbility;
import com.projectkorra.projectkorra.ability.EarthAbility;
import com.projectkorra.projectkorra.ability.SandAbility;
import com.projectkorra.projectkorra.ability.util.ComboManager.AbilityInformation;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.util.ClickType;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundGroup;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/**
 * Represents SandRing, a sandbending combo that pulls sand from a source into a tilted ring spinning around the
 * bender, which then fires up to a set number of sand shots, each one thinning the ring.
 */
public class SandRing extends SandAbility implements AddonAbility, ComboAbility, BendingRing.Visuals {

    private static final float PROJECTILE_WIDTH = 0.3f;
    private static final float PROJECTILE_LENGTH = 1.0f;
    /** How often the formed ring's spinning sound plays, short enough that the sounds overlap into one constant sound. */
    private static final long LOOP_SOUND_INTERVAL = 150; // milliseconds
    /** Every how many spinning sounds a gust plays underneath them. */
    private static final int GUST_EVERY = 4;

    private static final Map<UUID, SandRing> activeInstances = new HashMap<>();

    private final Random random = new Random();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.DAMAGE)
    private double damage;
    @Attribute(Attribute.RANGE)
    private double range;
    @Attribute(Attribute.SPEED)
    private double speed;
    @Attribute(Attribute.RADIUS)
    private double radius;
    @Attribute(Attribute.DURATION)
    private long duration;
    @Attribute(Attribute.SELECT_RANGE)
    private double selectRange;
    private double hitRadius;
    private long formDuration;
    private long shotInterval;
    private int maxShots;
    private Particle.DustOptions[] dustPalette;
    private BlockData sandData;
    /** The full block the shots are made of, matching the source even when it is a slab or stairs. */
    private BlockData projectileData;
    private SoundGroup soundGroup;
    private Sound brushSound;
    private int loopSoundCount;
    private BendingRing ring;

    /**
     * Starts pulling sand from the block the player is looking at into a ring around them.
     *
     * @param player The player.
     */
    public SandRing(Player player) {
        super(player);
        if (!bPlayer.canBendIgnoreBindsCooldowns(this) || bPlayer.isOnCooldown(this)) {
            return;
        }
        if (activeInstances.containsKey(player.getUniqueId())) {
            return;
        }

        cooldown = AbilityConfig.getLong("SandRing.Cooldown");
        damage = AbilityConfig.getDouble("SandRing.Damage");
        range = AbilityConfig.getDouble("SandRing.Range");
        speed = AbilityConfig.getDouble("SandRing.Speed");
        radius = AbilityConfig.getDouble("SandRing.Radius");
        duration = AbilityConfig.getLong("SandRing.Duration");
        selectRange = AbilityConfig.getDouble("SandRing.SelectRange");
        hitRadius = AbilityConfig.getDouble("SandRing.HitRadius");
        formDuration = AbilityConfig.getLong("SandRing.FormDuration");
        shotInterval = AbilityConfig.getLong("SandRing.ShotInterval");
        maxShots = AbilityConfig.getInt("SandRing.MaxShots");
        AranarthBendingUtils.calculateAttributesEarly(this);

        Block source = findSource(player);
        if (Objects.isNull(source)) {
            return;
        }

        dustPalette = AranarthBendingUtils.pickSandDustPalette(source.getType());
        sandData = source.getBlockData();
        soundGroup = sandData.getSoundGroup();
        projectileData = getProjectileData(source);
        brushSound = soundGroup.getBreakSound().equals(Sound.BLOCK_GRAVEL_BREAK) ? Sound.ITEM_BRUSH_BRUSHING_GRAVEL
                : Sound.ITEM_BRUSH_BRUSHING_SAND;

        start();
        if (!isStarted()) {
            return;
        }

        BendingRing.removeComboInputs(player, "SandBlast", "Sandstorm");
        BendingRing.Settings settings = new BendingRing.Settings(radius, damage, range, speed, hitRadius, formDuration, shotInterval,
                duration, maxShots);
        ring = new BendingRing(this, source, "Sandstorm", "SandBlast", settings, this);
        activeInstances.put(player.getUniqueId(), this);
    }

    /**
     * Finds the sandbendable block the player is looking at.
     *
     * @param player The player.
     * @return The block, or null if the player is not looking at a sandbendable block within range.
     */
    private Block findSource(Player player) {
        RayTraceResult result = player.getWorld().rayTraceBlocks(player.getEyeLocation(), player.getEyeLocation().getDirection(),
                selectRange, FluidCollisionMode.NEVER, true);
        if (Objects.isNull(result) || Objects.isNull(result.getHitBlock())) {
            return null;
        }

        Block block = result.getHitBlock();
        if (!EarthAbility.isSandbendable(player, block.getType())) {
            return null;
        }
        if (GeneralMethods.isRegionProtectedFromBuild(this, block.getLocation())) {
            return null;
        }
        return block;
    }

    /**
     * Provides the full block the shots are made of, so they match the source. Full blocks are used as they are, while
     * slabs, stairs and walls use the full block they are made from, falling back to the sand of the same color.
     *
     * @param source The source block.
     * @return The block data of the shots.
     */
    private BlockData getProjectileData(Block source) {
        Material material = source.getType();
        if (material.isOccluding()) {
            return source.getBlockData();
        }

        // Slabs, stairs and walls are named after their full block, e.g. CUT_RED_SANDSTONE_SLAB - CUT_RED_SANDSTONE
        String fullBlockName = material.name().replaceFirst("_(SLAB|STAIRS|WALL)$", "");
        Material fullBlock = Material.getMaterial(fullBlockName);
        if (Objects.nonNull(fullBlock) && fullBlock != material && fullBlock.isBlock() && fullBlock.isOccluding()) {
            return fullBlock.createBlockData();
        }

        if (material.name().contains("RED")) {
            return Material.RED_SAND.createBlockData();
        }
        if (material.name().contains("SOUL")) {
            return Material.SOUL_SAND.createBlockData();
        }
        return Material.SAND.createBlockData();
    }

    @Override
    public void progress() {
        if (Objects.isNull(ring) || !ring.progress()) {
            bPlayer.addCooldown(this);
            remove();
        }
    }

    @Override
    public void remove() {
        super.remove();
        if (Objects.nonNull(ring)) {
            ring.cleanup();
        }
        if (activeInstances.get(player.getUniqueId()) == this) {
            activeInstances.remove(player.getUniqueId());
        }
    }

    @Override
    public void spawnRingFlow(World world, Location from, Location to, int ticks) {
        Particle.DustOptions dust = dustPalette[random.nextInt(dustPalette.length)];
        AranarthBendingUtils.spawnParticle(world, Particle.TRAIL, from, 1, 0, 0, 0, 0, new Particle.Trail(to, dust.getColor(), ticks));
        AranarthBendingUtils.spawnParticle(world, Particle.DUST, from, 1, 0.04, 0.04, 0.04, 0, dust);
    }

    @Override
    public void spawnRingAccent(World world, Location location) {
        AranarthBendingUtils.spawnParticle(world, Particle.FALLING_DUST, location, 1, 0.08, 0.08, 0.08, 0, sandData);
        AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, location, 1, 0.08, 0.08, 0.08, 0, sandData);
    }

    @Override
    public void spawnSourceAccent(World world, Location location) {
        AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, location, 3, 0.3, 0.05, 0.3, 0.05, sandData);
    }

    @Override
    public void spawnShotBurst(Location location) {
        AranarthBendingUtils.spawnParticle(location.getWorld(), Particle.BLOCK, location, 8, 0.2, 0.2, 0.2, 0.1, sandData);
    }

    @Override
    public Entity spawnShotEntity(Location origin, Vector direction) {
        return BendingRing.spawnBlockProjectile(origin, direction, projectileData, PROJECTILE_WIDTH, PROJECTILE_LENGTH);
    }

    @Override
    public void spawnShotTrail(Location location) {
        World world = location.getWorld();
        for (int i = 0; i < 4; i++) {
            AranarthBendingUtils.spawnParticle(world, Particle.DUST, location, 1, 0.12, 0.12, 0.12, 0,
                    dustPalette[random.nextInt(dustPalette.length)]);
        }
        AranarthBendingUtils.spawnParticle(world, Particle.FALLING_DUST, location, 1, 0.1, 0.1, 0.1, 0, sandData);
    }

    @Override
    public void spawnImpact(Location location) {
        AranarthBendingUtils.spawnParticle(location.getWorld(), Particle.BLOCK, location, 14, 0.3, 0.3, 0.3, 0.1, sandData);
        AranarthBendingUtils.spawnParticle(location.getWorld(), Particle.DUST, location, 8, 0.3, 0.3, 0.3, 0, dustPalette[0]);
    }

    @Override
    public void playFormSound(Location location, float pitch) {
        location.getWorld().playSound(location, soundGroup.getBreakSound(), 0.9f, pitch);
        location.getWorld().playSound(player.getLocation(), brushSound, 1.0f, pitch);
    }

    @Override
    public void playReadySound(Location location) {
        location.getWorld().playSound(location, soundGroup.getPlaceSound(), 1.0f, 0.7f);
        location.getWorld().playSound(location, Sound.ENTITY_BREEZE_IDLE_GROUND, 0.9f, 0.8f);
    }

    @Override
    public void playLoopSound(Location location) {
        World world = location.getWorld();
        world.playSound(location, brushSound, 0.9f, 0.9f + random.nextFloat() * 0.2f);
        world.playSound(location, soundGroup.getHitSound(), 0.6f, 0.8f + random.nextFloat() * 0.2f);
        if (loopSoundCount++ % GUST_EVERY == 0) {
            world.playSound(location, Sound.ENTITY_BREEZE_IDLE_GROUND, 0.6f, 0.65f + random.nextFloat() * 0.15f);
        }
    }

    @Override
    public long getLoopSoundInterval() {
        return LOOP_SOUND_INTERVAL;
    }

    @Override
    public void playShotSound(Location location) {
        location.getWorld().playSound(location, Sound.ENTITY_BREEZE_SHOOT, 1.0f, 1.1f + random.nextFloat() * 0.2f);
        location.getWorld().playSound(location, soundGroup.getBreakSound(), 1.0f, 1.2f);
    }

    @Override
    public void playImpactSound(Location location) {
        location.getWorld().playSound(location, soundGroup.getBreakSound(), 1.0f, 0.9f);
        location.getWorld().playSound(location, soundGroup.getFallSound(), 0.8f, 0.8f);
    }

    /**
     * Provides the player's active SandRing.
     *
     * @param uuid The player's UUID.
     * @return The SandRing, or null if the player has none active.
     */
    public static SandRing getActiveInstance(UUID uuid) {
        return activeInstances.get(uuid);
    }

    public BendingRing getRing() {
        return ring;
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
        return player.getLocation();
    }

    @Override
    public String getName() {
        return "SandRing";
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
        activeInstances.clear();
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
    public Object createNewComboInstance(Player player) {
        return new SandRing(player);
    }

    @Override
    public ArrayList<AbilityInformation> getCombination() {
        ArrayList<AbilityInformation> combo = new ArrayList<>();
        combo.add(new AbilityInformation("SandBlast", ClickType.SHIFT_DOWN));
        combo.add(new AbilityInformation("Sandstorm", ClickType.SHIFT_UP));
        combo.add(new AbilityInformation("Sandstorm", ClickType.SHIFT_DOWN));
        return combo;
    }

    @Override
    public String getDescription() {
        return "Pull sand from the ground to shape a ring that spirals around you. " +
                "Once fully formed, you can fire shots of sand from the ring by left-clicking, thinning the ring until it is fully consumed.\n" +
                ChatUtils.translateToColor("&fUsage: SandBlast (Hold Sneak) > Sandstorm (Release Sneak) > Sandstorm (Hold Sneak looking at a source) > "
                        + "SandBlast (Left-click while sneaking, up to 6 times)");
    }
}
