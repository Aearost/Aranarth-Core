package com.aearost.aranarthcore.abilities.waterbending.combo;

import com.aearost.aranarthcore.abilities.BendingRing;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.ComboAbility;
import com.projectkorra.projectkorra.ability.IceAbility;
import com.projectkorra.projectkorra.ability.WaterAbility;
import com.projectkorra.projectkorra.ability.util.ComboManager.AbilityInformation;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.util.ClickType;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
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
 * Represents WaterRing, a waterbending combo that pulls water from a source into a tilted ring spinning around the
 * bender, which then fires up to a set number of ice spears, each one thinning the ring.
 */
public class WaterRing extends IceAbility implements AddonAbility, ComboAbility, BendingRing.Visuals {

    private static final Particle.DustOptions[] WATER_PALETTE = {
            AranarthBendingUtils.WATER_DUST,
            AranarthBendingUtils.WATER_DUST_DARK,
            new Particle.DustOptions(Color.fromRGB(110, 175, 255), 0.8f)
    };

    private static final Particle.DustOptions ICE_DUST = new Particle.DustOptions(Color.fromRGB(190, 230, 255), 0.7f);
    private static final BlockData ICE_DATA = Material.ICE.createBlockData();
    private static final BlockData SPEAR_DATA = Material.PACKED_ICE.createBlockData();
    private static final float SPEAR_WIDTH = 0.16f;
    private static final float SPEAR_LENGTH = 1.3f;
    private static final long LOOP_SOUND_INTERVAL = 450; // milliseconds

    private static final Map<UUID, WaterRing> activeInstances = new HashMap<>();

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
    /** The plant the water is drawn out of, or null when the source is not a plant. */
    private BlockData plantData;
    private BendingRing ring;

    /**
     * Starts pulling water from the block the player is looking at into a ring around them.
     *
     * @param player The player.
     */
    public WaterRing(Player player) {
        super(player);
        if (!bPlayer.canBendIgnoreBindsCooldowns(this) || bPlayer.isOnCooldown(this)) {
            return;
        }
        if (activeInstances.containsKey(player.getUniqueId())) {
            return;
        }

        cooldown = AbilityConfig.getLong("WaterRing.Cooldown");
        damage = AbilityConfig.getDouble("WaterRing.Damage");
        range = AbilityConfig.getDouble("WaterRing.Range");
        speed = AbilityConfig.getDouble("WaterRing.Speed");
        radius = AbilityConfig.getDouble("WaterRing.Radius");
        duration = AbilityConfig.getLong("WaterRing.Duration");
        selectRange = AbilityConfig.getDouble("WaterRing.SelectRange");
        hitRadius = AbilityConfig.getDouble("WaterRing.HitRadius");
        formDuration = AbilityConfig.getLong("WaterRing.FormDuration");
        shotInterval = AbilityConfig.getLong("WaterRing.ShotInterval");
        maxShots = AbilityConfig.getInt("WaterRing.MaxShots");
        AranarthBendingUtils.calculateAttributesEarly(this);

        Block source = findSource(player);
        if (Objects.isNull(source)) {
            return;
        }

        if (isPlant(source)) {
            plantData = source.getBlockData();
        }

        start();
        if (!isStarted()) {
            return;
        }

        BendingRing.removeComboInputs(player, "IceSpike", "Torrent");
        BendingRing.Settings settings = new BendingRing.Settings(radius, damage, range, speed, hitRadius, formDuration, shotInterval,
                duration, maxShots);
        ring = new BendingRing(this, source, "Torrent", "IceSpike", settings, this);
        activeInstances.put(player.getUniqueId(), this);
    }

    /**
     * Finds the waterbendable block the player is looking at, which may be water, ice, snow or a plant. Plants can be
     * drawn from by every waterbender, not only plantbenders.
     *
     * @param player The player.
     * @return The block, or null if the player is not looking at a waterbendable block within range.
     */
    private Block findSource(Player player) {
        RayTraceResult result = player.getWorld().rayTraceBlocks(player.getEyeLocation(), player.getEyeLocation().getDirection(),
                selectRange, FluidCollisionMode.ALWAYS, false);
        if (Objects.isNull(result) || Objects.isNull(result.getHitBlock())) {
            return null;
        }

        Block block = result.getHitBlock();
        if (!isPlant(block) && !WaterAbility.isWaterbendable(player, getName(), block)) {
            return null;
        }
        if (GeneralMethods.isRegionProtectedFromBuild(this, block.getLocation())) {
            return null;
        }
        return block;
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
        Particle.DustOptions dust = WATER_PALETTE[random.nextInt(WATER_PALETTE.length)];
        AranarthBendingUtils.spawnParticle(world, Particle.TRAIL, from, 1, 0, 0, 0, 0, new Particle.Trail(to, dust.getColor(), ticks));
        AranarthBendingUtils.spawnParticle(world, Particle.DUST, from, 1, 0.04, 0.04, 0.04, 0, dust);
    }

    @Override
    public void spawnRingAccent(World world, Location location) {
        AranarthBendingUtils.spawnParticle(world, Particle.SPLASH, location, 2, 0.08, 0.08, 0.08, 0);
        if (random.nextInt(4) == 0) {
            AranarthBendingUtils.spawnParticle(world, Particle.FALLING_WATER, location, 1, 0.05, 0.05, 0.05, 0);
        }
    }

    @Override
    public void spawnSourceAccent(World world, Location location) {
        if (Objects.nonNull(plantData)) {
            AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, location, 2, 0.3, 0.05, 0.3, 0.05, plantData);
            AranarthBendingUtils.spawnParticle(world, Particle.SPLASH, location, 2, 0.3, 0.05, 0.3, 0.05);
            return;
        }
        AranarthBendingUtils.spawnParticle(world, Particle.SPLASH, location, 4, 0.3, 0.05, 0.3, 0.05);
    }

    @Override
    public void spawnShotBurst(Location location) {
        // The water freezes into a spear as it leaves the ring
        AranarthBendingUtils.spawnParticle(location.getWorld(), Particle.SNOWFLAKE, location, 8, 0.2, 0.2, 0.2, 0.04);
        AranarthBendingUtils.spawnParticle(location.getWorld(), Particle.SPLASH, location, 6, 0.2, 0.2, 0.2, 0.1);
        AranarthBendingUtils.spawnParticle(location.getWorld(), Particle.BLOCK, location, 6, 0.2, 0.2, 0.2, 0.1, ICE_DATA);
    }

    @Override
    public Entity spawnShotEntity(Location origin, Vector direction) {
        return BendingRing.spawnBlockProjectile(origin, direction, SPEAR_DATA, SPEAR_WIDTH, SPEAR_LENGTH);
    }

    @Override
    public void spawnShotTrail(Location location) {
        World world = location.getWorld();
        AranarthBendingUtils.spawnParticle(world, Particle.SNOWFLAKE, location, 2, 0.08, 0.08, 0.08, 0.01);
        AranarthBendingUtils.spawnParticle(world, Particle.DUST, location, 2, 0.1, 0.1, 0.1, 0, ICE_DUST);
        if (random.nextInt(2) == 0) {
            AranarthBendingUtils.spawnParticle(world, Particle.BLOCK, location, 1, 0.08, 0.08, 0.08, 0, ICE_DATA);
        }
    }

    @Override
    public void spawnImpact(Location location) {
        AranarthBendingUtils.spawnParticle(location.getWorld(), Particle.BLOCK, location, 14, 0.25, 0.25, 0.25, 0.1, ICE_DATA);
        AranarthBendingUtils.spawnParticle(location.getWorld(), Particle.SNOWFLAKE, location, 10, 0.25, 0.25, 0.25, 0.05);
    }

    @Override
    public void playFormSound(Location location, float pitch) {
        location.getWorld().playSound(location, Sound.BLOCK_WATER_AMBIENT, 0.5f, pitch);
        location.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_SWIM, 0.35f, pitch);
    }

    @Override
    public void playReadySound(Location location) {
        location.getWorld().playSound(location, Sound.ITEM_BUCKET_FILL, 0.9f, 0.9f);
        location.getWorld().playSound(location, Sound.ENTITY_PLAYER_SPLASH, 0.4f, 1.2f);
    }

    @Override
    public void playLoopSound(Location location) {
        location.getWorld().playSound(location, Sound.ENTITY_PLAYER_SWIM, 0.25f, 0.8f + random.nextFloat() * 0.3f);
    }

    @Override
    public long getLoopSoundInterval() {
        return LOOP_SOUND_INTERVAL;
    }

    @Override
    public void playShotSound(Location location) {
        location.getWorld().playSound(location, Sound.BLOCK_GLASS_PLACE, 0.8f, 1.6f + random.nextFloat() * 0.2f);
        location.getWorld().playSound(location, Sound.ITEM_TRIDENT_THROW, 0.7f, 1.4f + random.nextFloat() * 0.2f);
    }

    @Override
    public void playImpactSound(Location location) {
        location.getWorld().playSound(location, Sound.BLOCK_GLASS_BREAK, 0.9f, 1.15f + random.nextFloat() * 0.2f);
    }

    /**
     * Provides the player's active WaterRing.
     *
     * @param uuid The player's UUID.
     * @return The WaterRing, or null if the player has none active.
     */
    public static WaterRing getActiveInstance(UUID uuid) {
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
        return "WaterRing";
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
        return new WaterRing(player);
    }

    @Override
    public ArrayList<AbilityInformation> getCombination() {
        ArrayList<AbilityInformation> combo = new ArrayList<>();
        combo.add(new AbilityInformation("IceSpike", ClickType.SHIFT_DOWN));
        combo.add(new AbilityInformation("Torrent", ClickType.SHIFT_UP));
        combo.add(new AbilityInformation("Torrent", ClickType.SHIFT_DOWN));
        return combo;
    }

    @Override
    public String getDescription() {
        return "Form a ring of water that spirals around you from any water, ice, or plant bendable source. " +
                "Once fully formed, you can fire shots of sand from the ring by left-clicking, thinning the ring until it is fully consumed.\n" +
                ChatUtils.translateToColor("&fUsage: IceSpike (Hold Sneak) > Torrent (Release Sneak) > Torrent (Hold Sneak looking at a source) > "
                        + "IceSpike (Left-click while sneaking, up to 6 times)");
    }
}
