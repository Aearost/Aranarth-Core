package com.aearost.aranarthcore.abilities.earthbending.lavabending;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.LavaAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class MagmaWave extends LavaAbility implements AddonAbility {

    private static final double HALF_LENGTH = 4.0;
    private static final double HALF_WIDTH = 2.5;
    private static final double HALF_HEIGHT = 0.75;
    private static final double SAMPLE_STEP = 0.5;
    private static final int MAX_HEIGHT_ABOVE_GROUND = 7;
    private static final int GROW_TICKS = 10;

    private double speed;
    private static final double STEER_LERP = 0.35;
    /** Share of the gap to the hold point closed each tick while the wave is held. */
    private static final double HOLD_FOLLOW_LERP = 0.5;
    private double hitRadius;
    private double range;
    /** Space kept free of wave blocks around the caster's body, measured from the body to block centers. */
    private double selfClearance;
    private long duration;

    private static final Particle.DustOptions SELECT_DUST =
            new Particle.DustOptions(Color.fromRGB(220, 65, 10), 1.2f);

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.DAMAGE)
    private double damage;

    private Vector steerDir;
    private Location waveCenter;
    private int tickCount;
    private final long startTime = System.currentTimeMillis();

    private final Map<Block, BlockData> originalData = new HashMap<>();
    private final Set<Block> waveBlocks = new HashSet<>();
    private final Set<UUID> hitEntities = new HashSet<>();
    private final Random random = new Random();

    private static final Map<UUID, Block> pendingSources = new HashMap<>();
    private static final Map<UUID, BukkitTask> pendingSourceTasks = new HashMap<>();
    private static final Map<UUID, MagmaWave> activeInstances = new HashMap<>();

    public MagmaWave(Player player) {
        super(player);
        if (!bPlayer.canBend(this)) {
            return;
        }

        cooldown = AbilityConfig.getLong("MagmaWave.Cooldown");
        damage = AbilityConfig.getDouble("MagmaWave.Damage");
        speed = AbilityConfig.getDouble("MagmaWave.Speed");
        hitRadius = AbilityConfig.getDouble("MagmaWave.HitRadius");
        range = AbilityConfig.getDouble("MagmaWave.Range");
        duration = AbilityConfig.getLong("MagmaWave.Duration");
        selfClearance = AbilityConfig.getDouble("MagmaWave.SelfClearance");

        Block source = pendingSources.remove(player.getUniqueId());
        cancelPendingSourceTask(player.getUniqueId());
        if (Objects.isNull(source) || source.getType() != Material.LAVA) {
            return;
        }

        steerDir = player.getEyeLocation().getDirection().clone().normalize();

        // Start the wave centre 1 block ahead of the source so it clears the lava block itself
        waveCenter = source.getLocation().add(0.5, 0.5, 0.5).add(steerDir.clone());
        tickCount = 0;

        activeInstances.put(player.getUniqueId(), this);

        Location sl = source.getLocation().add(0.5, 0.5, 0.5);
        World slw = sl.getWorld();
        slw.playSound(sl, Sound.BLOCK_LAVA_AMBIENT, 2.5f, 0.3f);
        slw.playSound(sl, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 0.45f);
        slw.playSound(sl, Sound.BLOCK_BASALT_BREAK, 1.0f, 0.25f);

        start();
        BendingMotionUtils.play(this);
    }

    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead()) {
            cancelInstantly();
            return;
        }
        if (System.currentTimeMillis() - startTime >= duration) {
            finishAbility();
            return;
        }
        if (waveCenter.distanceSquared(player.getLocation()) >= range * range) {
            finishAbility();
            return;
        }

        // Steering the wave, which always faces where the caster is looking
        Vector lookDir = player.getEyeLocation().getDirection().clone().normalize();
        steerDir = steerDir.clone()
                .add(lookDir.clone().subtract(steerDir).multiply(STEER_LERP))
                .normalize();

        if (player.isSneaking()) {
            holdInFrontOfCaster(lookDir);
        } else {
            waveCenter = waveCenter.clone().add(steerDir.clone().multiply(speed));
        }

        // Applies the height limit
        int groundY = groundYBelow(waveCenter);
        if (groundY != Integer.MIN_VALUE) {
            double maxCenterY = groundY + MAX_HEIGHT_ABOVE_GROUND;
            if (waveCenter.getY() > maxCenterY) {
                waveCenter.setY(maxCenterY);
                // Flatten steerDir so the wave stops climbing and travels horizontally
                if (steerDir.getY() > 0) {
                    Vector flat = steerDir.clone().setY(0);
                    steerDir = flat.lengthSquared() > 0.001 ? flat.normalize()
                            : new Vector(1, 0, 0);
                }
            }
        }

        tickCount++;

        // Rebuild blocks
        Set<Block> desired = computeWaveBlocks();

        Iterator<Block> it = waveBlocks.iterator();
        while (it.hasNext()) {
            Block b = it.next();
            if (!desired.contains(b)) {
                restoreBlock(b);
                it.remove();
            }
        }
        for (Block b : desired) {
            if (!waveBlocks.contains(b)) {
                originalData.putIfAbsent(b, b.getBlockData().clone());
                Levelled lava = (Levelled) Material.LAVA.createBlockData();
                lava.setLevel(0); // full source lava - consistent, opaque
                b.setBlockData(lava, false);
                waveBlocks.add(b);
            }
        }

        checkDamage();
        playTravelSound();
    }

    /**
     * Fills an axis-aligned ellipsoid in the wave's local coordinate frame.
     */
    private Set<Block> computeWaveBlocks() {
        Set<Block> blocks = new HashSet<>();

        // Uniform grow-in
        double grow = Math.min(1.0, (double) tickCount / GROW_TICKS);
        double hl = HALF_LENGTH * grow;
        double hw = HALF_WIDTH * grow;
        double hh = HALF_HEIGHT * grow;
        if (hl < 0.1) {
            return blocks; // too Small to show
        }

        // Always horizontal, perpendicular to the horizontal component of steerDir
        Vector horizFwd = steerDir.clone().setY(0);
        Vector sideAxis;
        if (horizFwd.lengthSquared() < 0.01) {
            // Wave is aimed nearly straight up or down
            sideAxis = new Vector(1, 0, 0);
        } else {
            horizFwd.normalize();
            // Rotate 90 degrees in the horizontal plane
            sideAxis = new Vector(-horizFwd.getZ(), 0, horizFwd.getX());
        }

        Location casterFeet = player.getLocation();
        double casterHeight = player.getHeight();

        // Sample the ellipsoidal volume
        for (double fl = -hl; fl <= hl; fl += SAMPLE_STEP) {
            for (double fs = -hw; fs <= hw; fs += SAMPLE_STEP) {
                for (double fh = -hh; fh <= hh; fh += SAMPLE_STEP) {
                    double e = sq(fl / hl) + sq(fs / hw) + sq(fh / hh);
                    if (e > 1.0) {
                        continue;
                    }

                    Location pos = waveCenter.clone()
                            .add(steerDir.clone().multiply(fl)) // Along travel axis
                            .add(sideAxis.clone().multiply(fs)) // Horizontal width
                            .add(0, fh, 0); // Vertical height (world Y)

                    Block block = pos.getBlock();
                    if (isWithinCasterClearance(block, casterFeet, casterHeight)) {
                        continue;
                    }
                    addIfOpen(block, blocks);
                }
            }
        }

        return blocks;
    }

    /**
     * Pulls a recalled wave to a point in front of the caster and keeps it there, following their aim as they look
     * around. The wave reaches {@code HALF_LENGTH} ahead of its center, so the center is held that far plus the self
     * clearance away from the caster's eyes.
     *
     * @param lookDir The normalized direction the caster is looking.
     */
    private void holdInFrontOfCaster(Vector lookDir) {
        Location eye = player.getEyeLocation();
        if (!eye.getWorld().equals(waveCenter.getWorld())) {
            return;
        }

        double holdDistance = HALF_LENGTH + selfClearance;
        Vector holdPoint = eye.toVector().add(lookDir.clone().multiply(holdDistance));
        Vector toHoldPoint = holdPoint.clone().subtract(waveCenter.toVector());
        double gap = toHoldPoint.length();
        if (gap < 0.001) {
            return;
        }

        // Travels back at normal speed, but snaps along quickly once held so it keeps up with the caster's aim
        double step = Math.min(gap, Math.max(speed, gap * HOLD_FOLLOW_LERP));
        waveCenter = waveCenter.clone().add(toHoldPoint.multiply(step / gap));
    }

    /**
     * Checks whether a block's center lies within the self clearance of the caster's body, so the wave can never
     * form on or right next to the caster and trap them in their own lava.
     *
     * @param block The block to check.
     * @param casterFeet The caster's feet location.
     * @param casterHeight The caster's hitbox height.
     * @return True if the block is too close to the caster to become part of the wave.
     */
    private boolean isWithinCasterClearance(Block block, Location casterFeet, double casterHeight) {
        if (!block.getWorld().equals(casterFeet.getWorld())) {
            return false;
        }

        double dx = block.getX() + 0.5 - casterFeet.getX();
        double dz = block.getZ() + 0.5 - casterFeet.getZ();
        double blockCenterY = block.getY() + 0.5;
        double bodyTopY = casterFeet.getY() + casterHeight;
        // Vertical gap to the body segment between feet and head, 0 when level with it
        double dy = 0;
        if (blockCenterY < casterFeet.getY()) {
            dy = casterFeet.getY() - blockCenterY;
        } else if (blockCenterY > bodyTopY) {
            dy = blockCenterY - bodyTopY;
        }
        return dx * dx + dy * dy + dz * dz <= selfClearance * selfClearance;
    }

    private static double sq(double v) {
        return v * v;
    }

    private void addIfOpen(Block b, Set<Block> out) {
        // Keep blocks we already placed so they don't flicker every tick
        if (waveBlocks.contains(b) || (!b.getType().isSolid() && b.getType() != Material.LAVA)) {
            out.add(b);
        }
    }

    private void checkDamage() {
        double radSq = hitRadius * hitRadius;
        Location center = waveCenter.clone().add(0, 1, 0);
        for (LivingEntity entity : waveCenter.getWorld().getLivingEntities()) {
            if (entity.equals(player) || hitEntities.contains(entity.getUniqueId())) {
                continue;
            }
            if (entity.getLocation().add(0, entity.getHeight() / 2.0, 0)
                    .distanceSquared(center) > radSq) {
                continue;
            }
            hitEntities.add(entity.getUniqueId());
            DamageHandler.damageEntity(entity, damage, this);
            entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_LAVA_EXTINGUISH, 1.0f, 0.85f);
        }
    }

    public static void trySelectSource(Player player) {
        Block source = scanLavaSource(player);
        if (Objects.isNull(source)) {
            return;
        }
        cancelPendingSourceTask(player.getUniqueId());
        pendingSources.put(player.getUniqueId(), source);
        source.getWorld().playSound(source.getLocation().add(0.5, 0.5, 0.5),
                Sound.BLOCK_LAVA_AMBIENT, 0.8f, 1.4f);

        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                Block current = pendingSources.get(player.getUniqueId());
                if (Objects.isNull(current)) {
                    cancel();
                    return;
                }
                if (current.getType() != Material.LAVA) {
                    pendingSources.remove(player.getUniqueId());
                    pendingSourceTasks.remove(player.getUniqueId());
                    cancel();
                    return;
                }
                Location sourceCenter = current.getLocation().add(0.5, 0.5, 0.5);
                if (!player.isOnline()
                        || !player.getWorld().equals(sourceCenter.getWorld())
                        || player.getLocation().distanceSquared(sourceCenter) > 64.0) {
                    pendingSources.remove(player.getUniqueId());
                    pendingSourceTasks.remove(player.getUniqueId());
                    cancel();
                    return;
                }
                spawnSelectionParticles(current);
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0L, 2L);
        pendingSourceTasks.put(player.getUniqueId(), task);
    }

    private static void cancelPendingSourceTask(UUID uuid) {
        BukkitTask task = pendingSourceTasks.remove(uuid);
        if (Objects.nonNull(task)) {
            task.cancel();
        }
    }

    private static void spawnSelectionParticles(Block source) {
        Location center = source.getLocation().add(0.5, 1.1, 0.5);
        Random rng = new Random();
        for (int i = 0; i < 12; i++) {
            double angle = rng.nextDouble() * Math.PI * 2;
            double r = 0.15 + rng.nextDouble() * 0.45;
            AranarthBendingUtils.spawnParticle(center.getWorld(), Particle.DUST,
                    center.clone().add(Math.cos(angle) * r, rng.nextDouble() * 0.2, Math.sin(angle) * r),
                    1, 0, 0, 0, 0, SELECT_DUST);
        }
        AranarthBendingUtils.spawnParticle(center.getWorld(), Particle.LAVA, center, 4, 0.2, 0.1, 0.2, 0);
    }

    public static boolean hasPendingSource(UUID uuid) {
        return pendingSources.containsKey(uuid);
    }

    public static void clearPendingSource(UUID uuid) {
        pendingSources.remove(uuid);
        cancelPendingSourceTask(uuid);
    }

    private static int groundYBelow(Location loc) {
        World world = loc.getWorld();
        int x = loc.getBlockX(), z = loc.getBlockZ();
        int startY = Math.min(loc.getBlockY(), world.getMaxHeight() - 1);
        for (int y = startY; y >= world.getMinHeight(); y--) {
            if (world.getBlockAt(x, y, z).getType().isSolid()) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private void restoreBlock(Block b) {
        BlockData orig = originalData.remove(b);
        if (Objects.nonNull(orig)) {
            b.setBlockData(orig, false);
        } else {
            b.setType(Material.AIR, false);
        }
    }

    private void playTravelSound() {
        World world = waveCenter.getWorld();
        world.playSound(waveCenter, Sound.ENTITY_BOAT_PADDLE_WATER,
                1.1f, 0.5f);
        world.playSound(waveCenter, Sound.ENTITY_BOAT_PADDLE_LAND,
                1.1f, 0.5f);
        if (tickCount % 2 == 0) {
            world.playSound(waveCenter, Sound.BLOCK_LAVA_POP,
                    0.85f, 0.5f + (float) (random.nextDouble() * 0.15));
        }
        if (tickCount % 3 == 0) {
            world.playSound(waveCenter, Sound.BLOCK_BASALT_BREAK,
                    0.55f, 0.3f + (float) (random.nextDouble() * 0.1));
        }
    }

    private static Block scanLavaSource(Player player) {
        Location loc = player.getLocation();
        World world = loc.getWorld();
        int px = loc.getBlockX(), py = loc.getBlockY(), pz = loc.getBlockZ();
        Block closest = null;
        double closestDSq = Double.MAX_VALUE;
        for (int dx = -AbilityConfig.getInt("MagmaWave.SourceRange"); dx <= AbilityConfig.getInt("MagmaWave.SourceRange"); dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -AbilityConfig.getInt("MagmaWave.SourceRange"); dz <= AbilityConfig.getInt("MagmaWave.SourceRange"); dz++) {
                    Block b = world.getBlockAt(px + dx, py + dy, pz + dz);
                    if (b.getType() != Material.LAVA) {
                        continue;
                    }
                    if (!(b.getBlockData() instanceof Levelled lev) || lev.getLevel() != 0) {
                        continue;
                    }
                    double dSq = b.getLocation().distanceSquared(loc);
                    if (dSq < closestDSq) {
                        closestDSq = dSq;
                        closest = b;
                    }
                }
            }
        }
        return closest;
    }

    private void restoreAllBlocks() {
        if (Objects.isNull(waveBlocks)) {
            return;
        }
        for (Block b : new HashSet<>(waveBlocks)) {
            restoreBlock(b);
        }
        waveBlocks.clear();
        for (Map.Entry<Block, BlockData> e : new HashMap<>(originalData).entrySet()) {
            e.getKey().setBlockData(e.getValue(), false);
        }
        originalData.clear();
    }

    private void finishAbility() {
        restoreAllBlocks();
        bPlayer.addCooldown(this);
        remove();
    }

    public void cancelInstantly() {
        restoreAllBlocks();
        remove();
    }

    public void endWithCooldown() {
        restoreAllBlocks();
        bPlayer.addCooldown(this);
        remove();
    }

    public boolean isLavaProtected(LivingEntity entity) {
        if (entity.equals(player)) {
            return true;
        }
        if (Objects.isNull(waveCenter)) {
            return false;
        }
        double protRadSq = (hitRadius + 1.0) * (hitRadius + 1.0);
        return waveCenter.distanceSquared(
                entity.getLocation().add(0, entity.getHeight() / 2.0, 0)) <= protRadSq;
    }

    public static boolean isWaveBlock(Block block) {
        for (MagmaWave w : activeInstances.values()) {
            if (w.originalData.containsKey(block)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return activeInstances.containsKey(uuid);
    }

    public static MagmaWave getActiveInstance(UUID uuid) {
        return activeInstances.get(uuid);
    }

    public static Map<UUID, MagmaWave> getActiveInstances() {
        return Collections.unmodifiableMap(activeInstances);
    }

    @Override
    public void remove() {
        restoreAllBlocks();
        super.remove();
        activeInstances.remove(player.getUniqueId());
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
        return Objects.nonNull(waveCenter) ? waveCenter : player.getLocation();
    }

    @Override
    public String getName() {
        return "MagmaWave";
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
        restoreAllBlocks();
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
        return "Control a heavy wave of molten lava and unleash it onto your enemies.\n" +
                ChatUtils.translateToColor("&fUsage: Tap Sneak (on lava) > Left-click (controllable) > " +
                        "Hold Sneak (pull back the wave)");
    }
}
