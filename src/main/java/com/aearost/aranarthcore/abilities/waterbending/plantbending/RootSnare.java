package com.aearost.aranarthcore.abilities.waterbending.plantbending;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.GnarledRoot;
import com.aearost.aranarthcore.objects.RootStrand;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.AranarthiumUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.BlockPositionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.RootDisplayUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.PlantAbility;
import com.projectkorra.projectkorra.ability.WaterAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/**
 * Represents RootSnare, which draws on the roots of nearby trees to snare every enemy around the plantbender, or lays a
 * hidden root trap on ground connected to a tree that roots and wounds the first creature to step on it.
 */
public class RootSnare extends PlantAbility implements AddonAbility {

    private static final int DECORATIVE_PATHS = 3;
    /** Number of root displays poking out of the ground of a trap. */
    private static final int TRAP_ROOT_COUNT = 4;
    /** Most ground blocks searched when checking that a trap's source block is connected to a tree. */
    private static final int MAX_CONNECTION_SEARCH = 2048;
    /** Blocks above and below the source block that the search for a connected tree may wander. */
    private static final int CONNECTION_VERTICAL_REACH = 2;
    /** How thick a root sent at a target is where it leaves its tree, thinning by the taper with every piece. */
    private static final float TARGET_ROOT_BASE_THICKNESS = 0.45f;
    private static final float TARGET_ROOT_TIP_THICKNESS = 0.25f;
    private static final float TARGET_ROOT_TAPER = 0.015f;
    /** How far the tips of a trap's roots pop up out of the ground as it is picked or laid, before settling back down. */
    private static final float TRAP_POP_EXPOSURE = 0.35f;
    /** How loud the roots of a picked trap source are as they rip up out of the ground. */
    private static final float TRAP_RIP_VOLUME = 0.6f;
    /** Most roots that creep in from the trees while a snare or trap charges. */
    private static final int CHARGE_ROOT_COUNT = 4;
    /** Shortest time between two trap source searches of one player, as each search scans the trees around the block. */
    private static final long SOURCE_SEARCH_INTERVAL = 250; // milliseconds
    /** How often a trap checks who may see it, as PvP rules change with where players stand. */
    private static final long VISIBILITY_REFRESH_INTERVAL = 1000; // milliseconds
    /** Players further than this from a trap are not checked when its visibility is refreshed. */
    private static final double VISIBILITY_RANGE_SQUARED = 64 * 64;
    private static final BlockFace[] NEIGHBOURS = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN};

    private static final Map<UUID, RootSnare> activeInstances = new HashMap<>();
    private static final Set<UUID> snaredPlayers = new HashSet<>();
    /** Armed and springing traps of each player, oldest first. */
    private static final Map<UUID, List<RootSnare>> activeTraps = new HashMap<>();
    private static final Map<UUID, Block> pendingTrapSources = new HashMap<>();
    /** Player UUID - the roots marking their picked trap source. */
    private static final Map<UUID, List<ItemDisplay>> pendingTrapMarkers = new HashMap<>();
    private static final Map<UUID, BukkitTask> pendingTrapSourceTasks = new HashMap<>();
    private static final Map<UUID, Long> lastSourceSearchTimes = new HashMap<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.RANGE)
    private double range;
    /** Damage of the one crush the snare deals on left-click. The arena lowers it through world-bending.yml. */
    @Attribute(Attribute.DAMAGE)
    private double crushDamage;
    /** Longest the snare holds its targets, as it otherwise holds them for as long as sneak is held. */
    @Attribute("SnareDuration")
    private long snareDuration;
    @Attribute("SpreadDuration")
    private long spreadDuration;
    @Attribute("TrapDamage")
    private double trapDamage;
    @Attribute("TrapRootDuration")
    private long trapRootDuration;
    @Attribute("MaxTraps")
    private int maxTraps;

    private Phase phase;
    private long chargeStartTime;
    private long spreadStartTime;
    private long snareStartTime;
    private long recedeStartTime;

    private final List<RootPath> rootPaths = new ArrayList<>();
    private final Set<UUID> snaredEntities = new HashSet<>();
    private final Map<UUID, LivingEntity> snaredEntityRefs = new HashMap<>();
    /** The roots creeping in from the trees while the snare or trap charges. */
    private final List<RootStrand> chargeRoots = new ArrayList<>();
    /** The roots wrapped around the legs of everything the snare holds. */
    private final List<ItemDisplay> boundRoots = new ArrayList<>();
    /** Whether the snare has already crushed what it holds, which it only does once. */
    private boolean crushed;

    private long chargeDuration;
    private int minWoodPillars;
    private int maxTargets;
    private long trapDuration;
    private long trapDamageInterval;

    /** The ground block the trap is laid on, or null when this is a normal snare. */
    private Block trapBlock;
    private long armedStartTime;
    private long lastTrapDamageTime;
    private long lastVisibilityRefreshTime;
    private LivingEntity trapTarget;
    private final List<ItemDisplay> trapRoots = new ArrayList<>();

    private final Random random = new Random();

    /**
     * Starts charging the snare, or charging a trap when the player has picked a trap source.
     *
     * @param player The plantbender.
     */
    public RootSnare(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) {
            return;
        }

        cooldown = AbilityConfig.getLong("RootSnare.Cooldown");
        range = AbilityConfig.getDouble("RootSnare.Range");
        crushDamage = AbilityConfig.getDouble("RootSnare.CrushDamage");
        snareDuration = AbilityConfig.getLong("RootSnare.MaxSnareDuration");
        spreadDuration = AbilityConfig.getLong("RootSnare.SpreadDuration");
        chargeDuration = AbilityConfig.getLong("RootSnare.ChargeDuration");
        minWoodPillars = AbilityConfig.getInt("RootSnare.MinWoodPillars");
        maxTargets = AbilityConfig.getInt("RootSnare.MaxTargets");
        trapDamage = AbilityConfig.getDouble("RootSnare.TrapDamage");
        trapRootDuration = AbilityConfig.getLong("RootSnare.TrapRootDuration");
        maxTraps = AbilityConfig.getInt("RootSnare.MaxTraps");
        trapDuration = AbilityConfig.getLong("RootSnare.TrapDuration");
        trapDamageInterval = AbilityConfig.getLong("RootSnare.TrapDamageInterval");
        AranarthBendingUtils.calculateAttributesEarly(this);

        // The source stays picked until the trap forms, so a cancelled charge can be tried again
        trapBlock = pendingTrapSources.get(player.getUniqueId());
        if (Objects.isNull(trapBlock)) {
            buildChargeRoots(player.getLocation(), null);
        } else {
            buildChargeRoots(trapBlock.getLocation().add(0.5, 1.0, 0.5), viewer -> canSeeTrap(player, viewer));
        }

        phase = Phase.CHARGING;
        chargeStartTime = System.currentTimeMillis();
        activeInstances.put(player.getUniqueId(), this);
        start();
    }

    /**
     * Picks the ground block the player is looking at as the source of their next trap, as long as it is solid, cannot
     * be waterbent, has room above it and is connected through the ground to a tree in a forest.
     *
     * @param player The plantbender.
     */
    public static void trySelectTrapSource(Player player) {
        UUID uuid = player.getUniqueId();
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bendingPlayer) || bendingPlayer.isOnCooldown("RootSnare") || hasActiveInstance(uuid)) {
            return;
        }
        long now = System.currentTimeMillis();
        Long lastSearchTime = lastSourceSearchTimes.get(uuid);
        if (Objects.nonNull(lastSearchTime) && now - lastSearchTime < SOURCE_SEARCH_INTERVAL) {
            return;
        }
        lastSourceSearchTimes.put(uuid, now);

        double selectRange = AbilityConfig.getDouble("RootSnare.Range");
        Block block = player.getTargetBlockExact((int) Math.ceil(selectRange), FluidCollisionMode.NEVER);
        if (Objects.isNull(block) || block.equals(pendingTrapSources.get(uuid)) || !isTrapGround(player, block) || isTrapBlock(block)) {
            return;
        }
        if (!AranarthBendingUtils.canBendBlock(player, block) || AranarthBendingUtils.isBendingBlockedAtLocation(player, block.getLocation())) {
            return;
        }
        int minPillars = AbilityConfig.getInt("RootSnare.MinWoodPillars");
        if (AranarthBendingUtils.findTreeTrunks(block.getLocation(), selectRange).size() < minPillars || !isConnectedToTree(block, selectRange)) {
            return;
        }

        clearPendingTrapSource(uuid);
        pendingTrapSources.put(uuid, block);
        pendingTrapMarkers.put(uuid, spawnTrapMarker(player, block));
        Location top = block.getLocation().add(0.5, 1.0, 0.5);
        RootDisplayUtils.playRipSound(top, TRAP_RIP_VOLUME, viewer -> canSeeTrap(player, viewer));

        long timeout = AbilityConfig.getLong("RootSnare.TrapSourceTimeout");
        long selectedAt = System.currentTimeMillis();
        double maxDistanceSquared = (selectRange + 4) * (selectRange + 4);
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!block.equals(pendingTrapSources.get(uuid))) {
                    cancel();
                    return;
                }

                boolean expired = System.currentTimeMillis() - selectedAt >= timeout;
                boolean tooFar = !player.isOnline() || !player.getWorld().equals(block.getWorld())
                        || player.getLocation().distanceSquared(top) > maxDistanceSquared;
                if (expired || tooFar || !isTrapGround(player, block)) {
                    pendingTrapSources.remove(uuid);
                    pendingTrapSourceTasks.remove(uuid);
                    removeTrapMarker(uuid);
                    cancel();
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0L, 2L);
        pendingTrapSourceTasks.put(uuid, task);
    }

    /**
     * Forgets the player's picked trap source.
     *
     * @param uuid The player's UUID.
     */
    public static void clearPendingTrapSource(UUID uuid) {
        pendingTrapSources.remove(uuid);
        lastSourceSearchTimes.remove(uuid);
        removeTrapMarker(uuid);
        BukkitTask task = pendingTrapSourceTasks.remove(uuid);
        if (Objects.nonNull(task)) {
            task.cancel();
        }
    }

    /**
     * Determines if a block can hold a trap: it is solid, cannot be waterbent and has room above it for the roots.
     */
    private static boolean isTrapGround(Player player, Block block) {
        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            return false;
        }
        if (!block.getType().isSolid() || WaterAbility.isWaterbendable(player, "RootSnare", block)) {
            return false;
        }
        return BlockPositionUtils.isOpenSpace(block.getRelative(BlockFace.UP));
    }

    /**
     * Determines if a chain of solid ground blocks leads from the block to the log of a tree, searching only near the
     * block's own height so the roots run along the ground rather than deep underneath it.
     */
    private static boolean isConnectedToTree(Block start, double reach) {
        double reachSquared = reach * reach;
        Set<Long> visited = new HashSet<>();
        Deque<Block> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(BlockPositionUtils.pack(start));

        while (!queue.isEmpty() && visited.size() <= MAX_CONNECTION_SEARCH) {
            Block current = queue.poll();
            for (BlockFace face : NEIGHBOURS) {
                Block neighbour = current.getRelative(face);
                if (AranarthBendingUtils.isUnstrippedLog(neighbour.getType())) {
                    return true;
                }

                int offsetX = neighbour.getX() - start.getX();
                int offsetZ = neighbour.getZ() - start.getZ();
                if (offsetX * offsetX + offsetZ * offsetZ > reachSquared || Math.abs(neighbour.getY() - start.getY()) > CONNECTION_VERTICAL_REACH) {
                    continue;
                }
                if (!neighbour.getType().isSolid() || !visited.add(BlockPositionUtils.pack(neighbour))) {
                    continue;
                }
                queue.add(neighbour);
            }
        }
        return false;
    }

    /**
     * Determines if any player's trap is already laid on the block.
     */
    private static boolean isTrapBlock(Block block) {
        for (List<RootSnare> traps : activeTraps.values()) {
            for (RootSnare trap : traps) {
                if (block.equals(trap.trapBlock)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Marks a picked trap source with the tips of roots just breaking its ground, seen only by those who may see the
     * caster's traps.
     *
     * @param caster The player who picked the source.
     * @param block The source block.
     * @return The roots of the marker.
     */
    private static List<ItemDisplay> spawnTrapMarker(Player caster, Block block) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<ItemDisplay> marker = new ArrayList<>();
        for (int i = 0; i < TRAP_ROOT_COUNT; i++) {
            Location location = block.getLocation().add(0.15 + random.nextDouble() * 0.7, 1.0, 0.15 + random.nextDouble() * 0.7);
            location.setYaw(random.nextFloat() * 360f);
            marker.add(RootDisplayUtils.spawnRoot(location, RootDisplayUtils.getTuftTransformation(RootDisplayUtils.TUFT_SCALE, 0f),
                    viewer -> canSeeTrap(caster, viewer)));
        }
        RootDisplayUtils.popAndSettle(marker, RootDisplayUtils.TUFT_SCALE, TRAP_POP_EXPOSURE, RootDisplayUtils.BURIED_EXPOSURE, () -> true);
        return marker;
    }

    private static void removeTrapMarker(UUID uuid) {
        List<ItemDisplay> marker = pendingTrapMarkers.remove(uuid);
        if (Objects.nonNull(marker)) {
            marker.forEach(ItemDisplay::remove);
        }
    }

    /**
     * Determines if the viewer may see the caster's traps: the caster always can, and anyone else only if the caster
     * could not hurt them under the PvP rules. In the arena only the caster sees them.
     *
     * @param caster The player who laid the trap.
     * @param viewer The player looking at it.
     * @return True if the viewer may see the trap.
     */
    public static boolean canSeeTrap(Player caster, Player viewer) {
        if (viewer.equals(caster)) {
            return true;
        }
        if (AranarthiumUtils.isInArena(viewer)) {
            return false;
        }
        return !DominionUtils.canAttackPlayer(caster, viewer);
    }

    /**
     * Advances the snare or the trap through its current phase. A laid trap only ends early when its caster logs off,
     * so it keeps waiting while they die or travel.
     */
    @Override
    public void progress() {
        boolean placedTrap = isPlacedTrap();
        if (!player.isOnline() || (!placedTrap && player.isDead())) {
            remove();
            return;
        }

        switch (phase) {
            case CHARGING -> progressCharging();
            case SPREADING -> progressSpreading();
            case SNARING -> progressSnaring();
            case RECEDING -> progressReceding();
            case ARMED -> progressArmed();
            case SPRUNG -> progressSprung();
        }
    }

    private void progressCharging() {
        if (!player.isSneaking()) {
            remove();
            return;
        }

        long elapsed = System.currentTimeMillis() - chargeStartTime;
        double chargeFraction = Math.min(1.0, (double) elapsed / chargeDuration);
        if (Objects.nonNull(trapBlock)) {
            progressTrapCharging(chargeFraction);
            return;
        }

        growChargeRoots(chargeFraction);
        if (elapsed < chargeDuration) {
            return;
        }
        if (!hasForestNearby()) {
            remove();
            return;
        }
        sendOutRoots();
    }

    /**
     * Creeps roots in from the trees to the trap's source block while the player holds sneak, then forms the trap once
     * fully charged.
     */
    private void progressTrapCharging(double chargeFraction) {
        if (!trapBlock.equals(pendingTrapSources.get(player.getUniqueId())) || !isTrapGround(player, trapBlock) || isTrapBlock(trapBlock)) {
            remove();
            return;
        }

        growChargeRoots(chargeFraction);

        if (chargeFraction >= 1.0) {
            formTrap();
        }
    }

    /**
     * Lays the trap on its source block, removing the player's oldest trap in this world when they are over their limit.
     */
    private void formTrap() {
        UUID uuid = player.getUniqueId();
        clearPendingTrapSource(uuid);
        clearChargeRoots();
        activeInstances.remove(uuid, this);

        List<RootSnare> traps = activeTraps.computeIfAbsent(uuid, key -> new ArrayList<>());
        traps.add(this);
        List<RootSnare> sameWorldTraps = new ArrayList<>();
        for (RootSnare trap : traps) {
            if (trap.trapBlock.getWorld().equals(trapBlock.getWorld())) {
                sameWorldTraps.add(trap);
            }
        }
        for (int i = 0; i < sameWorldTraps.size() - Math.max(1, maxTraps); i++) {
            sameWorldTraps.get(i).remove();
        }

        phase = Phase.ARMED;
        armedStartTime = System.currentTimeMillis();
        spawnTrapRoots();
        bPlayer.addCooldown(this);

        RootDisplayUtils.playRipSound(trapBlock.getLocation().add(0.5, 1.0, 0.5), 1.0f, viewer -> canSeeTrap(player, viewer));
    }

    /**
     * Spawns the roots of the trap, flipped so they grow upwards and sunk so only their tips poke out of the ground.
     */
    private void spawnTrapRoots() {
        for (int i = 0; i < TRAP_ROOT_COUNT; i++) {
            double offsetX = 0.15 + random.nextDouble() * 0.7;
            double offsetZ = 0.15 + random.nextDouble() * 0.7;
            Location location = trapBlock.getLocation().add(offsetX, 1.0, offsetZ);
            location.setYaw(random.nextFloat() * 360f);
            trapRoots.add(RootDisplayUtils.spawnRoot(location,
                    RootDisplayUtils.getTuftTransformation(RootDisplayUtils.TUFT_SCALE, 0f), viewer -> false));
        }
        refreshTrapVisibility();
        // A creature springing the trap straight away moves the roots itself, so they only settle while still armed
        RootDisplayUtils.popAndSettle(trapRoots, RootDisplayUtils.TUFT_SCALE, TRAP_POP_EXPOSURE, RootDisplayUtils.BURIED_EXPOSURE,
                () -> phase == Phase.ARMED);
    }

    /**
     * Shows the trap's roots to the nearby players who may see them and hides them from the rest.
     */
    private void refreshTrapVisibility() {
        lastVisibilityRefreshTime = System.currentTimeMillis();
        Location top = trapBlock.getLocation().add(0.5, 1.0, 0.5);
        for (Player viewer : trapBlock.getWorld().getPlayers()) {
            if (viewer.getLocation().distanceSquared(top) > VISIBILITY_RANGE_SQUARED) {
                continue;
            }

            boolean visible = canSeeTrap(player, viewer);
            for (ItemDisplay root : trapRoots) {
                if (visible && !viewer.canSee(root)) {
                    viewer.showEntity(AranarthCore.getInstance(), root);
                } else if (!visible && viewer.canSee(root)) {
                    viewer.hideEntity(AranarthCore.getInstance(), root);
                }
            }
        }
    }

    /**
     * Waits for a creature to step on the trap, ending it once it has been laid for its full duration or its ground is
     * gone.
     */
    private void progressArmed() {
        if (System.currentTimeMillis() - armedStartTime >= trapDuration || !isTrapIntact()) {
            remove();
            return;
        }

        if (System.currentTimeMillis() - lastVisibilityRefreshTime >= VISIBILITY_REFRESH_INTERVAL) {
            refreshTrapVisibility();
        }

        LivingEntity target = findTrapVictim();
        if (Objects.isNull(target)) {
            return;
        }

        // A hit that is cancelled, such as against a player with PvP off, leaves the trap armed
        if (!damageHeldTarget(target, trapDamage)) {
            return;
        }
        trapTarget = target;
        snaredEntities.add(target.getUniqueId());
        snaredEntityRefs.put(target.getUniqueId(), target);
        if (target instanceof Player snaredPlayer) {
            snaredPlayers.add(snaredPlayer.getUniqueId());
        }

        phase = Phase.SPRUNG;
        snareStartTime = System.currentTimeMillis();
        lastTrapDamageTime = snareStartTime;
        springTrapRoots();

        Location location = target.getLocation();
        RootDisplayUtils.playRipSound(location, 1.0f);
        RootDisplayUtils.spawnRootBits(location.clone().add(0, 0.2, 0), 16, 0.4);
    }

    /**
     * Determines if the trap's chunk is still loaded with its roots and ground in place.
     */
    private boolean isTrapIntact() {
        if (!trapBlock.getWorld().isChunkLoaded(trapBlock.getX() >> 4, trapBlock.getZ() >> 4)) {
            return false;
        }
        for (ItemDisplay root : trapRoots) {
            if (!root.isValid()) {
                return false;
            }
        }
        return trapBlock.getType().isSolid() && BlockPositionUtils.isOpenSpace(trapBlock.getRelative(BlockFace.UP));
    }

    /**
     * Finds a creature standing on the trap, other than its caster, players who cannot be hurt and anything already
     * snared.
     *
     * @return The creature, or null when nothing is standing on the trap.
     */
    private LivingEntity findTrapVictim() {
        double top = trapBlock.getY() + 1.0;
        BoundingBox area = new BoundingBox(trapBlock.getX(), top - 0.1, trapBlock.getZ(), trapBlock.getX() + 1.0, top + 0.6, trapBlock.getZ() + 1.0);
        for (Entity entity : trapBlock.getWorld().getNearbyEntities(area)) {
            if (!(entity instanceof LivingEntity living) || living instanceof ArmorStand || living.equals(player) || living.isDead()) {
                continue;
            }
            double feetY = living.getLocation().getY();
            if (feetY < top - 0.1 || feetY > top + 0.6 || isSnaredByAnyone(living.getUniqueId())) {
                continue;
            }
            if (living instanceof Player target && (target.getGameMode() == GameMode.CREATIVE || target.getGameMode() == GameMode.SPECTATOR)) {
                continue;
            }
            return living;
        }
        return null;
    }

    /**
     * Wraps the roots up around the snared creature's legs, revealing them to everyone.
     */
    private void springTrapRoots() {
        for (ItemDisplay root : trapRoots) {
            for (Player viewer : trapBlock.getWorld().getPlayers()) {
                viewer.showEntity(AranarthCore.getInstance(), root);
            }
            root.setInterpolationDelay(0);
            root.setInterpolationDuration(RootDisplayUtils.SPRING_TICKS);
            root.setTransformation(RootDisplayUtils.getTuftTransformation(RootDisplayUtils.BIND_SCALE, RootDisplayUtils.BIND_EXPOSURE));
        }
    }

    /**
     * Holds the snared creature in place, wounding it every damage interval until the root ends.
     */
    private void progressSprung() {
        long now = System.currentTimeMillis();
        if (!trapTarget.isValid() || trapTarget.isDead() || now - snareStartTime >= trapRootDuration) {
            remove();
            return;
        }

        tickSnaredMobVelocity();
        if (now - lastTrapDamageTime < trapDamageInterval) {
            return;
        }
        lastTrapDamageTime += trapDamageInterval;
        damageHeldTarget(trapTarget, trapDamage);
        RootDisplayUtils.spawnRootBits(trapTarget.getLocation().add(0, 0.3, 0), 8, 0.3);
        trapTarget.getWorld().playSound(trapTarget.getLocation(), Sound.BLOCK_ROOTED_DIRT_HIT, 0.8f, 0.6f);
    }

    /**
     * Deals one hit to a creature held by the roots without knocking it out of them. Damage goes through ProjectKorra
     * so it scales with the caster's rank outside the arena.
     *
     * @return True if the hit landed.
     */
    private boolean damageHeldTarget(LivingEntity target, double amount) {
        double healthBefore = target.getHealth() + target.getAbsorptionAmount();
        // The hits come faster than the target's invulnerability frames wear off
        target.setNoDamageTicks(0);
        DamageHandler.damageEntity(target, amount, this);
        target.setVelocity(new Vector(0, Math.min(0, target.getVelocity().getY()), 0));
        return target.isDead() || target.getHealth() + target.getAbsorptionAmount() < healthBefore;
    }

    /**
     * Sends the roots out from the trees at every enemy around the player once the snare is charged.
     */
    private void sendOutRoots() {
        clearChargeRoots();
        buildRootPaths();
        phase = Phase.SPREADING;
        spreadStartTime = System.currentTimeMillis();
        RootDisplayUtils.playRipSound(player.getLocation(), 1.0f);
        for (RootPath path : rootPaths) {
            if (Objects.nonNull(path.target)) {
                double[] origin = path.points.getFirst();
                RootDisplayUtils.playRipSound(new Location(player.getWorld(), origin[0], origin[1], origin[2]), 1.0f);
            }
        }
    }

    /**
     * Lets go of the snare once the player stops sneaking. Letting go before it is charged cancels it without a
     * cooldown, while letting go of roots already sent out pulls them back into the ground.
     */
    public void onSneakRelease() {
        if (phase == Phase.CHARGING) {
            remove();
        } else if (phase == Phase.SPREADING || phase == Phase.SNARING) {
            startReceding();
        }
    }

    /**
     * Cancels the snare when the player switches slots, pulling back any roots already sent out.
     */
    public void cancelFromSlotChange() {
        onSneakRelease();
    }

    /**
     * Crushes everything the snare holds with its roots, once per snare. Clicking before the roots have caught anything
     * does not use up the crush.
     */
    public void onLeftClick() {
        if (crushed || (phase != Phase.SPREADING && phase != Phase.SNARING)) {
            return;
        }

        List<LivingEntity> held = new ArrayList<>();
        for (LivingEntity entity : snaredEntityRefs.values()) {
            if (entity.isValid() && !entity.isDead()) {
                held.add(entity);
            }
        }
        if (held.isEmpty()) {
            return;
        }

        crushed = true;
        BendingMotionUtils.play(this);
        for (LivingEntity entity : held) {
            damageHeldTarget(entity, crushDamage);
            Location location = entity.getLocation();
            RootDisplayUtils.spawnRootBits(location.clone().add(0, 0.4, 0), 16, 0.4);
            entity.getWorld().playSound(location, Sound.BLOCK_WOOD_BREAK, 1.0f, 0.6f);
            entity.getWorld().playSound(location, Sound.BLOCK_ROOTED_DIRT_HIT, 1.0f, 0.5f);
        }
    }

    private void progressSpreading() {
        if (!player.isSneaking()) {
            startReceding();
            return;
        }

        long elapsed = System.currentTimeMillis() - spreadStartTime;
        double travelFraction = Math.min(1.0, (double) elapsed / spreadDuration);

        for (RootPath path : rootPaths) {
            int frontIndex = Math.min(path.pointCount - 1,
                    (int) (travelFraction * path.pointCount));
            path.reachTo(frontIndex);
            checkPathHit(path, frontIndex);
        }

        if (elapsed >= spreadDuration) {
            // Force-snare any target path whose front didn't quite trigger during tick sampling
            for (RootPath path : rootPaths) {
                if (Objects.nonNull(path.target) && !path.targetSnared) {
                    snareEntity(path.target);
                    path.targetSnared = true;
                }
            }
            phase = Phase.SNARING;
            snareStartTime = System.currentTimeMillis();
        }
    }

    /**
     * Holds everything the roots caught for as long as the player keeps sneaking, up to the snare duration.
     */
    private void progressSnaring() {
        if (!player.isSneaking() || System.currentTimeMillis() - snareStartTime >= snareDuration) {
            startReceding();
            return;
        }

        for (RootPath path : rootPaths) {
            path.reachTo(path.pointCount - 1);
        }
        tickSnaredMobVelocity();
    }

    /**
     * Lets go of everything the snare holds and starts pulling its roots back to their trees.
     */
    private void startReceding() {
        phase = Phase.RECEDING;
        recedeStartTime = System.currentTimeMillis();
        RootDisplayUtils.sinkRoots(boundRoots);
        boundRoots.clear();
        releaseSnared();
        for (RootPath path : rootPaths) {
            path.startReceding(spreadDuration);
        }
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ROOTED_DIRT_PLACE, 0.8f, 0.6f);
    }

    private void progressReceding() {
        long elapsed = System.currentTimeMillis() - recedeStartTime;
        double recedeFraction = Math.min(1.0, (double) elapsed / spreadDuration);

        // Tips retract back toward the tree origins, from as far as each root had grown
        for (RootPath path : rootPaths) {
            path.reachTo((int) ((1.0 - recedeFraction) * (path.recedeFromIndex + 1)) - 1);
        }

        if (elapsed >= spreadDuration) {
            bPlayer.addCooldown(this);
            remove();
        }
    }

    private void checkPathHit(RootPath path, int frontIndex) {
        if (Objects.isNull(path.target) || path.targetSnared) {
            return;
        }
        if (!path.target.isValid() || path.target.isDead()) {
            path.targetSnared = true;
            return;
        }
        if (frontIndex >= path.targetReachIndex) {
            snareEntity(path.target);
            path.targetSnared = true;
        }
    }

    private void snareEntity(LivingEntity entity) {
        if (snaredEntities.contains(entity.getUniqueId())) {
            return;
        }
        UUID id = entity.getUniqueId();
        snaredEntities.add(id);
        snaredEntityRefs.put(id, entity);
        if (entity instanceof Player snaredPlayer) {
            snaredPlayers.add(snaredPlayer.getUniqueId());
        }
        // The roots hold until the snare starts to recede, which sinks them sooner if it comes first
        long holdDuration = spreadStartTime + spreadDuration + snareDuration - System.currentTimeMillis();
        boundRoots.addAll(RootDisplayUtils.bindLegs(entity, holdDuration));
    }

    private void tickSnaredMobVelocity() {
        for (LivingEntity entity : snaredEntityRefs.values()) {
            if (entity.isValid() && !(entity instanceof Player)) {
                double vy = entity.getVelocity().getY();
                entity.setVelocity(new Vector(0, Math.min(0, vy), 0));
                entity.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 10, 254, false, false));
            }
        }
    }

    private void buildRootPaths() {
        List<Location> treeOrigins = findTreeOrigins();
        List<LivingEntity> targets = findGroundTargets();

        int targetCount = Math.min(targets.size(), maxTargets);
        for (int i = 0; i < targetCount; i++) {
            LivingEntity target = targets.get(i);
            Location origin = nearestOrigin(treeOrigins, target.getLocation());
            rootPaths.add(buildPath(origin, target.getLocation(), target));
        }

        for (int i = 0; i < DECORATIVE_PATHS; i++) {
            Location origin = treeOrigins.get(i % treeOrigins.size());
            double angle = (2.0 * Math.PI * i / DECORATIVE_PATHS) + (random.nextDouble() - 0.5) * 0.7;
            double dist = range * (0.65 + random.nextDouble() * 0.35);
            Location dest = origin.clone().add(Math.cos(angle) * dist, 0, Math.sin(angle) * dist);
            rootPaths.add(buildPath(origin, dest, null));
        }
    }

    private RootPath buildPath(Location origin, Location destination, LivingEntity target) {
        List<double[]> points = AranarthBendingUtils.buildRootPath(origin, destination, range);
        if (Objects.isNull(target)) {
            return new RootPath(points, new RootStrand(origin.getWorld(), points), null, null, points.size() - 1);
        }

        // The root reaches its target one step before the point level with it
        double targetDistance = Math.hypot(destination.getX() - origin.getX(), destination.getZ() - origin.getZ());
        double step = AranarthBendingUtils.getRootPathStep();
        int targetReachIndex = (int) Math.max(0, Math.ceil((targetDistance - step) / step));
        // A root sent at a target is solid wood of the tree it came from, rising out of the ground as it creeps
        Material trunkType = origin.getBlock().getType();
        Material wood = AranarthBendingUtils.isUnstrippedLog(trunkType) ? AranarthBendingUtils.getRootWood(trunkType) : Material.OAK_WOOD;
        GnarledRoot body = new GnarledRoot(origin.getWorld(), wood.createBlockData(), TARGET_ROOT_BASE_THICKNESS, TARGET_ROOT_TIP_THICKNESS,
                TARGET_ROOT_TAPER, false);
        return new RootPath(points, null, body, target, Math.min(targetReachIndex, points.size() - 1));
    }

    private List<Location> findTreeOrigins() {
        List<Location> origins = new ArrayList<>();
        for (Block trunk : AranarthBendingUtils.findTreeTrunks(player.getLocation(), range)) {
            origins.add(trunk.getLocation().add(0.5, 0, 0.5));
        }

        if (origins.isEmpty()) {
            return List.of(player.getLocation());
        }
        return origins;
    }

    private List<LivingEntity> findGroundTargets() {
        List<LivingEntity> result = new ArrayList<>();
        Location center = player.getLocation();
        for (Entity entity : center.getWorld().getNearbyEntities(center, range, range, range)) {
            if (!(entity instanceof LivingEntity living) || living.equals(player)) {
                continue;
            }
            if (isNearGround(living)) {
                result.add(living);
            }
        }
        return result;
    }

    private static boolean isNearGround(LivingEntity entity) {
        Location loc = entity.getLocation();
        for (int dy = 0; dy >= -2; dy--) {
            if (entity.getWorld()
                    .getBlockAt(loc.getBlockX(), loc.getBlockY() + dy, loc.getBlockZ())
                    .getType().isSolid()) {
                return true;
            }
        }
        return false;
    }

    private static Location nearestOrigin(List<Location> origins, Location target) {
        Location nearest = origins.get(0);
        double nearestDist = nearest.distanceSquared(target);
        for (Location origin : origins) {
            double dist = origin.distanceSquared(target);
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = origin;
            }
        }
        return nearest;
    }

    /**
     * Starts a root creeping from each of the nearest trees towards the given location.
     *
     * @param destination Where the roots creep towards.
     * @param viewerFilter Which players may see the roots, or null for everyone.
     */
    private void buildChargeRoots(Location destination, Predicate<Player> viewerFilter) {
        List<Block> trunks = AranarthBendingUtils.findTreeTrunks(destination, range);
        trunks.sort(Comparator.comparingDouble(block -> block.getLocation().distanceSquared(destination)));
        for (Block trunk : trunks.subList(0, Math.min(CHARGE_ROOT_COUNT, trunks.size()))) {
            Location origin = trunk.getLocation().add(0.5, 0, 0.5);
            chargeRoots.add(new RootStrand(destination.getWorld(), AranarthBendingUtils.buildRootPath(origin, destination, range), viewerFilter));
        }
    }

    private void growChargeRoots(double chargeFraction) {
        for (RootStrand root : chargeRoots) {
            root.reachTo((int) Math.round(chargeFraction * (root.getPointCount() - 1)));
        }
    }

    private void clearChargeRoots() {
        chargeRoots.forEach(RootStrand::remove);
        chargeRoots.clear();
    }

    private boolean hasForestNearby() {
        return AranarthBendingUtils.findTreeTrunks(player.getLocation(), range).size() >= minWoodPillars;
    }

    /**
     * Determines if the entity is held by any RootSnare, from a snare or a trap.
     */
    private static boolean isSnaredByAnyone(UUID uuid) {
        for (RootSnare rootSnare : CoreAbility.getAbilities(RootSnare.class)) {
            if (rootSnare.snaredEntities.contains(uuid)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Determines if the entity is held by a RootSnare other than this one.
     */
    private boolean isSnaredByAnother(UUID uuid) {
        for (RootSnare rootSnare : CoreAbility.getAbilities(RootSnare.class)) {
            if (rootSnare != this && rootSnare.snaredEntities.contains(uuid)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Frees everything this RootSnare holds, unless another RootSnare holds it too.
     */
    private void releaseSnared() {
        for (UUID uuid : snaredEntities) {
            if (isSnaredByAnother(uuid)) {
                continue;
            }
            snaredPlayers.remove(uuid);
            LivingEntity entity = snaredEntityRefs.get(uuid);
            if (Objects.nonNull(entity) && entity.isValid() && !(entity instanceof Player)) {
                entity.removePotionEffect(PotionEffectType.SLOWNESS);
            }
        }
        snaredEntities.clear();
        snaredEntityRefs.clear();
    }

    /**
     * Determines if the player has a RootSnare charging or sending out roots. Laid traps do not count.
     *
     * @param uuid The player's UUID.
     * @return True if the player has an active RootSnare.
     */
    public static boolean hasActiveInstance(UUID uuid) {
        return activeInstances.containsKey(uuid);
    }

    /**
     * Provides the player's RootSnare that is charging or sending out roots. Laid traps are not returned.
     *
     * @param uuid The player's UUID.
     * @return The RootSnare, or null when the player has none active.
     */
    public static RootSnare getActiveInstance(UUID uuid) {
        return activeInstances.get(uuid);
    }

    /**
     * Determines if the player is held in place by a RootSnare.
     *
     * @param uuid The player's UUID.
     * @return True if the player is snared.
     */
    public static boolean isSnaredPlayer(UUID uuid) {
        return snaredPlayers.contains(uuid);
    }

    /**
     * Determines if this RootSnare is a trap that has been laid on the ground, which stays put wherever its caster goes.
     *
     * @return True if this is a laid trap.
     */
    public boolean isPlacedTrap() {
        return phase == Phase.ARMED || phase == Phase.SPRUNG;
    }

    /**
     * Releases everything this RootSnare holds, unless another RootSnare holds it too, and clears away a trap's roots.
     */
    @Override
    public void remove() {
        releaseSnared();
        for (ItemDisplay root : trapRoots) {
            root.remove();
        }
        trapRoots.clear();
        clearChargeRoots();
        RootDisplayUtils.sinkRoots(boundRoots);
        boundRoots.clear();
        for (RootPath path : rootPaths) {
            path.remove();
        }

        List<RootSnare> traps = activeTraps.get(player.getUniqueId());
        if (Objects.nonNull(traps)) {
            traps.remove(this);
            if (traps.isEmpty()) {
                activeTraps.remove(player.getUniqueId());
            }
        }
        activeInstances.remove(player.getUniqueId(), this);
        super.remove();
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
    public String getName() {
        return "RootSnare";
    }

    @Override
    public Location getLocation() {
        if (isPlacedTrap()) {
            return trapBlock.getLocation().add(0.5, 1.0, 0.5);
        }
        return player.getLocation();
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
        return "Draw power from the roots of nearby trees, and snare any nearby enemies. You can also hide a root trap in the ground beside a tree, "
                + "which roots and wounds the first creature to step on it.\n"
                + ChatUtils.translateToColor("&fUsage: Hold Sneak (near trees, keep holding to root) > Left-click (crush)\n")
                + ChatUtils.translateToColor("&fTrap: Left-click ground connected to a tree > Hold Sneak");
    }

    public Phase getPhase() {
        return phase;
    }

    /**
     * Represents the stages of a RootSnare. A snare charges, spreads, holds and recedes, while a trap charges, waits
     * armed on the ground and then springs on its victim.
     */
    public enum Phase {
        CHARGING, SPREADING, SNARING, RECEDING, ARMED, SPRUNG
    }

    /**
     * Represents a single root path from a tree trunk origin to a destination, either a target or open ground.
     */
    private static class RootPath {

        final List<double[]> points;
        final int pointCount;
        /** The tufts the root is drawn as, or null when it is drawn as solid wood. */
        final RootStrand strand;
        /** The solid wood the root is drawn as, or null when it is drawn as tufts. */
        final GnarledRoot body;
        final LivingEntity target;
        final int targetReachIndex;
        boolean targetSnared;
        /** The last point of the path the solid root has grown to. */
        int grownIndex = -1;
        /** The last point of the path the root reached, and the point it reached when it started receding. */
        int reachedIndex = -1;
        int recedeFromIndex = -1;
        boolean receding;

        RootPath(List<double[]> points, RootStrand strand, GnarledRoot body, LivingEntity target, int targetReachIndex) {
            this.points = points;
            this.pointCount = points.size();
            this.strand = strand;
            this.body = body;
            this.target = target;
            this.targetReachIndex = targetReachIndex;
            this.targetSnared = false;
        }

        /**
         * Grows or shrinks the root to the given point of its path. A solid root only grows, as it retracts on its own
         * once it starts receding.
         *
         * @param endIndex The last point of the path the root reaches.
         */
        void reachTo(int endIndex) {
            if (!receding) {
                reachedIndex = Math.max(reachedIndex, Math.min(endIndex, pointCount - 1));
            }
            if (Objects.nonNull(strand)) {
                strand.reachTo(endIndex);
                return;
            }
            if (receding) {
                return;
            }

            for (int i = grownIndex + 1; i <= endIndex && i < pointCount; i++) {
                double[] point = points.get(i);
                body.extendTo(new Vector(point[0], point[1], point[2]));
                grownIndex = i;
            }
        }

        /**
         * Starts the root pulling back to its tree from as far as it grew. A solid root is first finished right up to
         * the furthest point it grew to.
         *
         * @param duration How long the root takes to retract, in milliseconds.
         */
        void startReceding(long duration) {
            if (receding) {
                return;
            }

            receding = true;
            recedeFromIndex = reachedIndex;
            if (Objects.isNull(body)) {
                return;
            }
            if (grownIndex >= 0) {
                double[] point = points.get(grownIndex);
                body.finishAt(new Vector(point[0], point[1], point[2]));
            }
            body.retract(duration);
        }

        void remove() {
            if (Objects.nonNull(strand)) {
                strand.remove();
            } else {
                body.remove();
            }
        }
    }
}
