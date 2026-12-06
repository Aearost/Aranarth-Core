package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.objects.DefenderMode;
import com.aearost.aranarthcore.objects.DefenderType;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.DominionRank;
import com.aearost.aranarthcore.objects.Outpost;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.BreezeWindCharge;
import org.bukkit.entity.ElderGuardian;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.SmallFireball;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Manages all Defender data, spawning, entity tracking, and behaviour modes for Dominions.
 */
public class DefenderUtils {

    private static final int[] DEFENDER_LIMITS = {5, 15, 30, 60, 100};
    private static final Random RANDOM = new Random();

    // Core tracking
    private static final Map<UUID, Map<DefenderType, Integer>> counts = new HashMap<>();
    private static final Map<UUID, UUID> entityToDominion = new HashMap<>();
    private static final Map<UUID, DefenderType> entityToType = new HashMap<>();
    private static final Map<UUID, List<UUID>> dominionToEntities = new HashMap<>();
    private static final Map<UUID, Location> entityToLastLocation = new HashMap<>();

    // Mode tracking
    private static final Map<UUID, DefenderMode> entityToMode = new HashMap<>();
    private static final Map<UUID, Location> entityToGuardPosition = new HashMap<>();
    private static final Map<UUID, UUID> entityToFollowPlayer = new HashMap<>();
    private static final Map<UUID, List<UUID>> playerToFollowers = new HashMap<>();

    // Location assignment where non-null is the outpost UUID
    private static final Map<UUID, UUID> entityToAssignedOutpost = new HashMap<>();

    // Stuck detection
    private static final Map<UUID, Location> entityToStuckCheckLoc = new HashMap<>();
    private static final Map<UUID, Integer> entityToStuckCount = new HashMap<>();

    public static int getDefenderCount(UUID dominionId, DefenderType type) {
        Map<DefenderType, Integer> typeCounts = counts.get(dominionId);
        if (Objects.isNull(typeCounts)) {
            return 0;
        }
        return typeCounts.getOrDefault(type, 0);
    }

    public static int getTotalDefenderCount(UUID dominionId) {
        Map<DefenderType, Integer> typeCounts = counts.get(dominionId);
        if (Objects.isNull(typeCounts)) {
            return 0;
        }
        return typeCounts.values().stream().mapToInt(Integer::intValue).sum();
    }

    public static int getDefenderLimit(int dominionLevel) {
        if (dominionLevel < 1) {
            return DEFENDER_LIMITS[0];
        }
        if (dominionLevel > 5) {
            return DEFENDER_LIMITS[4];
        }
        return DEFENDER_LIMITS[dominionLevel - 1];
    }

    public static boolean isDefender(UUID entityUUID) {
        return entityToDominion.containsKey(entityUUID);
    }

    public static UUID getDefenderDominionId(UUID entityUUID) {
        return entityToDominion.get(entityUUID);
    }

    public static DefenderType getDefenderType(UUID entityUUID) {
        return entityToType.get(entityUUID);
    }

    public static DefenderMode getDefenderMode(UUID entityUUID) {
        return entityToMode.getOrDefault(entityUUID, DefenderMode.PATROL);
    }

    public static Location getGuardPosition(UUID entityUUID) {
        return entityToGuardPosition.get(entityUUID);
    }

    public static UUID getFollowPlayerId(UUID entityUUID) {
        return entityToFollowPlayer.get(entityUUID);
    }

    public static List<UUID> getFollowDefenders(UUID playerUUID) {
        return playerToFollowers.getOrDefault(playerUUID, new ArrayList<>());
    }

    /**
     * Returns true if this defender is in FOLLOW mode and the given player is NOT the one
     * being followed. The dominion leader is always exempt from the lock.
     */
    public static boolean isFollowLockedFor(UUID entityUUID, UUID requestingPlayer, UUID dominionLeader) {
        if (getDefenderMode(entityUUID) != DefenderMode.FOLLOW) {
            return false;
        }
        UUID followPlayer = entityToFollowPlayer.get(entityUUID);
        if (Objects.isNull(followPlayer)) {
            return false;
        }
        return !requestingPlayer.equals(followPlayer) && !requestingPlayer.equals(dominionLeader);
    }

    public static UUID getAssignedOutpostId(UUID entityUUID) {
        return entityToAssignedOutpost.get(entityUUID);
    }

    /**
     * Assigns a defender to a specific outpost.
     */
    public static void setAssignedOutpost(UUID entityUUID, UUID outpostId) {
        if (Objects.isNull(outpostId)) {
            entityToAssignedOutpost.remove(entityUUID);
        } else {
            entityToAssignedOutpost.put(entityUUID, outpostId);
        }
        Entity entity = Bukkit.getEntity(entityUUID);
        if (Objects.nonNull(entity)) {
            if (Objects.nonNull(outpostId)) {
                entity.getPersistentDataContainer().set(
                        CustomKeys.DEFENDER_ASSIGNED_OUTPOST, PersistentDataType.STRING, outpostId.toString());
            } else {
                entity.getPersistentDataContainer().remove(CustomKeys.DEFENDER_ASSIGNED_OUTPOST);
            }
        }
    }

    public static List<UUID> getDefendersInDominion(UUID dominionId) {
        List<UUID> entities = dominionToEntities.get(dominionId);
        return Objects.nonNull(entities) ? new ArrayList<>(entities) : new ArrayList<>();
    }

    // Persistence accessors (used by PersistenceUtils.saveDefenders)
    public static Map<UUID, UUID> getEntityToDominion() {
        return entityToDominion;
    }

    public static Map<UUID, Location> getEntityToLastLocation() {
        return entityToLastLocation;
    }

    public static Map<UUID, UUID> getEntityToAssignedOutpost() {
        return entityToAssignedOutpost;
    }

    /**
     * Sets the behaviour mode for a defender.
     *
     * @param entityUUID The defender entity UUID.
     * @param mode The new mode.
     * @param followPlayerId Player UUID to follow (ignored if not following).
     * @param guardPosition Location to guard (ignored if not guarding).
     */
    public static void setDefenderMode(UUID entityUUID, DefenderMode mode,
            UUID followPlayerId, Location guardPosition) {
        // Clean up old follow tracking when leaving follow mode
        if (mode != DefenderMode.FOLLOW) {
            UUID oldFollow = entityToFollowPlayer.remove(entityUUID);
            if (Objects.nonNull(oldFollow)) {
                List<UUID> followers = playerToFollowers.get(oldFollow);
                if (Objects.nonNull(followers)) {
                    followers.remove(entityUUID);
                }
            }
        }

        entityToMode.put(entityUUID, mode);

        Entity entity = Bukkit.getEntity(entityUUID);
        if (entity instanceof Mob mob) {
            mob.setAI(true);
            if (mode == DefenderMode.IDLE) {
                mob.setTarget(null);
            }
            entity.getPersistentDataContainer().set(
                    CustomKeys.DEFENDER_MODE, PersistentDataType.STRING, mode.name());
        }

        if (mode == DefenderMode.FOLLOW && Objects.nonNull(followPlayerId)) {
            // Avoid duplicate registration
            UUID existing = entityToFollowPlayer.get(entityUUID);
            if (!followPlayerId.equals(existing)) {
                if (Objects.nonNull(existing)) {
                    List<UUID> old = playerToFollowers.get(existing);
                    if (Objects.nonNull(old)) {
                        old.remove(entityUUID);
                    }
                }
                entityToFollowPlayer.put(entityUUID, followPlayerId);
                playerToFollowers.computeIfAbsent(followPlayerId, k -> new ArrayList<>()).add(entityUUID);
            }
            if (Objects.nonNull(entity)) {
                entity.getPersistentDataContainer().set(
                        CustomKeys.DEFENDER_FOLLOW_PLAYER, PersistentDataType.STRING, followPlayerId.toString());
            }
        }

        if (mode == DefenderMode.GUARD && Objects.nonNull(guardPosition)) {
            entityToGuardPosition.put(entityUUID, guardPosition);
        }

        // Reset stuck state whenever mode changes
        entityToStuckCheckLoc.remove(entityUUID);
        entityToStuckCount.remove(entityUUID);
    }

    /**
     * Returns the home location for a defender.
     */
    public static Location getDefenderHomeLocation(UUID entityUUID) {
        UUID dominionId = entityToDominion.get(entityUUID);
        if (Objects.isNull(dominionId)) {
            return null;
        }
        UUID assignedOutpostId = entityToAssignedOutpost.get(entityUUID);
        if (Objects.nonNull(assignedOutpostId)) {
            Outpost outpost = OutpostUtils.getOutpostById(assignedOutpostId);
            if (Objects.nonNull(outpost)) {
                return outpost.getHome();
            }
        }
        Dominion dominion = DominionUtils.getDominionById(dominionId);
        return Objects.nonNull(dominion) ? dominion.getDominionHome() : null;
    }

    /**
     * Teleports all follow-mode defenders assigned to the given player to that player's location.
     */
    public static void teleportFollowersToPlayer(Player player) {
        List<UUID> followers = new ArrayList<>(
                playerToFollowers.getOrDefault(player.getUniqueId(), new ArrayList<>()));
        for (UUID followerUUID : followers) {
            if (getDefenderMode(followerUUID) != DefenderMode.FOLLOW) {
                continue;
            }
            Entity entity = Bukkit.getEntity(followerUUID);
            if (entity instanceof LivingEntity le && !le.isDead()) {
                entity.teleport(player.getLocation());
            }
        }
    }

    /**
     * Loads a defender from persistence with default PATROL mode.
     */
    public static void loadAndSpawnAt(UUID dominionId, DefenderType type, Location location) {
        loadAndSpawnAt(dominionId, type, location, DefenderMode.PATROL, null, null);
    }

    /**
     * Loads a defender from persistence with an explicit mode.
     * For follow mode, the location should already be the dominion home (set by PersistenceUtils).
     */
    public static void loadAndSpawnAt(UUID dominionId, DefenderType type, Location location,
            DefenderMode mode, UUID followPlayerId, Location guardPos) {
        loadAndSpawnAt(dominionId, type, location, mode, followPlayerId, guardPos, null);
    }

    /**
     * Loads a defender from persistence with an explicit mode and territory assignment.
     */
    public static void loadAndSpawnAt(UUID dominionId, DefenderType type, Location location,
            DefenderMode mode, UUID followPlayerId, Location guardPos,
            UUID assignedOutpostId) {
        if (Objects.isNull(location) || Objects.isNull(location.getWorld())) {
            return;
        }
        Entity entity = location.getWorld().spawnEntity(location, type.getEntityType());
        applyDefenderStats(entity, dominionId, type);
        counts.computeIfAbsent(dominionId, k -> new EnumMap<>(DefenderType.class))
                .merge(type, 1, Integer::sum);
        setDefenderMode(entity.getUniqueId(), mode, followPlayerId, guardPos);
        if (Objects.nonNull(assignedOutpostId)) {
            entityToAssignedOutpost.put(entity.getUniqueId(), assignedOutpostId);
        }
    }

    private static void spawnEntity(Dominion dominion, DefenderType type, Outpost outpost) {
        Location spawnLoc = (Objects.nonNull(outpost) && Objects.nonNull(outpost.getHome()) && Objects.nonNull(outpost.getHome().getWorld()))
                ? outpost.getHome()
                : dominion.getDominionHome();
        if (Objects.isNull(spawnLoc) || Objects.isNull(spawnLoc.getWorld())) {
            return;
        }
        // Force-load the chunk so the entity can be placed even if the player is elsewhere
        if (!spawnLoc.getChunk().isLoaded()) {
            spawnLoc.getChunk().load(true);
        }
        Entity entity = spawnLoc.getWorld().spawnEntity(spawnLoc, type.getEntityType());
        applyDefenderStats(entity, dominion.getId(), type);
        // New purchases default to patrol
        entityToMode.put(entity.getUniqueId(), DefenderMode.PATROL);
        if (Objects.nonNull(outpost)) {
            setAssignedOutpost(entity.getUniqueId(), outpost.getId());
        }
    }

    /**
     * Applies custom stats and tags to a freshly spawned defender entity.
     */
    public static void applyDefenderStats(Entity entity, UUID dominionId, DefenderType type) {
        if (!(entity instanceof LivingEntity living)) {
            return;
        }

        entity.getPersistentDataContainer().set(
                CustomKeys.DEFENDER_DOMINION_ID, PersistentDataType.STRING, dominionId.toString());
        entity.getPersistentDataContainer().set(
                CustomKeys.DEFENDER_TYPE, PersistentDataType.STRING, type.name());

        Dominion nameDominion = DominionUtils.getDominionById(dominionId);
        String defenderName = Objects.nonNull(nameDominion)
                ? "&7Defender of &e" + nameDominion.getName()
                : "&7Defender";
        living.setCustomName(ChatUtils.translateToColor(defenderName));
        living.setCustomNameVisible(true);

        if (Objects.nonNull(living.getAttribute(Attribute.MAX_HEALTH))) {
            living.getAttribute(Attribute.MAX_HEALTH).setBaseValue(type.getMaxHealth());
        }
        living.setHealth(type.getMaxHealth());

        for (PotionEffect effect : type.getPermanentEffects()) {
            living.addPotionEffect(effect);
        }

        if (living instanceof Ageable ageable) {
            ageable.setAdult();
        }

        if (living instanceof Mob mob) {
            mob.setRemoveWhenFarAway(false);
            mob.setCanPickupItems(false);
            if (Objects.nonNull(mob.getEquipment())) {
                mob.getEquipment().clear();
                if (type == DefenderType.SKELETON) {
                    mob.getEquipment().setItemInMainHand(new ItemStack(Material.BOW));
                }
            }
        }

        UUID entityUUID = entity.getUniqueId();
        entityToDominion.put(entityUUID, dominionId);
        entityToType.put(entityUUID, type);
        dominionToEntities.computeIfAbsent(dominionId, k -> new ArrayList<>()).add(entityUUID);
        entityToLastLocation.put(entityUUID, entity.getLocation());
    }

    /**
     * Attempts to purchase one defender of the given type for the dominion.
     *
     * @param player The player the result message is shown to.
     * @param dominion The owning dominion.
     * @param type The defender type to purchase.
     * @param outpost The outpost to assign the defender to, or {@code null} for the main dominion.
     */
    public static String purchaseDefender(Player player, Dominion dominion, DefenderType type, Outpost outpost) {
        int limit = getDefenderLimit(dominion.getDominionLevel());
        int current = getTotalDefenderCount(dominion.getId());
        if (current >= limit) {
            return Lang.getFor(player, "defender.limit_reached");
        }
        if (type.getPerRankLimit() > 0) {
            int typeMax = type.getPerRankLimit() * dominion.getDominionLevel();
            if (getDefenderCount(dominion.getId(), type) >= typeMax) {
                return Lang.getFor(player, "defender.elder_limit_reached");
            }
        }
        double price = type.getPurchasePrice();
        if (dominion.getBalance() < price) {
            return Lang.getFor(player, "defender.cannot_afford");
        }
        dominion.setBalance(dominion.getBalance() - price);
        PersistenceUtils.saveSingleDominionToDatabase(dominion);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishDominionBalanceAdjust(dominion.getId(), -price);
        }
        counts.computeIfAbsent(dominion.getId(), k -> new EnumMap<>(DefenderType.class))
                .merge(type, 1, Integer::sum);
        spawnEntity(dominion, type, outpost);
        DominionUtils.updateDominion(dominion);
        return Lang.getFor(player, "defender.purchased", "type", Lang.key(type.getNameKey()), "price", NumberFormat.getInstance().format((long) price));
    }

    /**
     * Sells a defender and refunds the dominion.
     *
     * @param player The player the result message is shown to.
     * @param dominion The owning dominion.
     * @param type The defender type to sell.
     * @param entityUUID The specific entity to sell, or {@code null} to pick an arbitrary one of {@code type}.
     */
    public static String sellDefender(Player player, Dominion dominion, DefenderType type, UUID entityUUID) {
        if (Objects.isNull(entityUUID)) {
            // Selling any tracked entity of this type
            if (getDefenderCount(dominion.getId(), type) <= 0) {
                return Lang.getFor(player, "defender.none_to_sell", "type", Lang.key(type.getNameKey()));
            }
            List<UUID> entities = dominionToEntities.get(dominion.getId());
            if (Objects.nonNull(entities)) {
                for (UUID eUUID : new ArrayList<>(entities)) {
                    if (type.equals(entityToType.get(eUUID))) {
                        entityUUID = eUUID;
                        break;
                    }
                }
            }
            // Only refund a defender that is actually tracked here
            if (Objects.isNull(entityUUID)) {
                return Lang.getFor(player, "defender.not_found");
            }
        } else {
            // Selling a specific defender via the manage defender GUI
            if (!entityToType.containsKey(entityUUID)) {
                return Lang.getFor(player, "defender.not_found");
            }
        }

        if (Objects.nonNull(entityUUID)) {
            removeEntityFromTracking(entityUUID);
            Entity entity = Bukkit.getEntity(entityUUID);
            if (Objects.nonNull(entity)) {
                entity.remove();
            }
        }

        decrementCount(dominion.getId(), type);

        double refund = type.getSellPrice();
        dominion.setBalance(dominion.getBalance() + refund);
        PersistenceUtils.saveSingleDominionToDatabase(dominion);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishDominionBalanceAdjust(dominion.getId(), refund);
        }
        DominionUtils.updateDominion(dominion);
        return Lang.getFor(player, "defender.sold", "type", Lang.key(type.getNameKey()), "price", NumberFormat.getInstance().format((long) refund));
    }

    /**
     * Removes references of the Defender upon their death.
     */
    public static void onDefenderDeath(UUID entityUUID) {
        UUID dominionId = entityToDominion.get(entityUUID);
        DefenderType type = entityToType.get(entityUUID);
        if (Objects.isNull(dominionId) || Objects.isNull(type)) {
            return;
        }

        removeEntityFromTracking(entityUUID);
        decrementCount(dominionId, type);
    }

    private static void removeEntityFromTracking(UUID entityUUID) {
        UUID dominionId = entityToDominion.remove(entityUUID);
        entityToType.remove(entityUUID);
        entityToLastLocation.remove(entityUUID);

        // Mode and location cleanup
        entityToMode.remove(entityUUID);
        entityToGuardPosition.remove(entityUUID);
        entityToAssignedOutpost.remove(entityUUID);
        UUID followPlayerId = entityToFollowPlayer.remove(entityUUID);
        if (Objects.nonNull(followPlayerId)) {
            List<UUID> followers = playerToFollowers.get(followPlayerId);
            if (Objects.nonNull(followers)) {
                followers.remove(entityUUID);
            }
        }
        entityToStuckCheckLoc.remove(entityUUID);
        entityToStuckCount.remove(entityUUID);

        if (Objects.nonNull(dominionId)) {
            List<UUID> entities = dominionToEntities.get(dominionId);
            if (Objects.nonNull(entities)) {
                entities.remove(entityUUID);
            }
        }
    }

    /**
     * Clears the outpost assignment for all defenders stationed there and teleports them to the dominion home.
     */
    public static void teleportOutpostDefendersToDominion(Dominion dominion, UUID outpostId) {
        List<UUID> entities = dominionToEntities.get(dominion.getId());
        if (Objects.isNull(entities)) {
            return;
        }
        Location dominionHome = dominion.getDominionHome();
        for (UUID entityUUID : new ArrayList<>(entities)) {
            if (outpostId.equals(entityToAssignedOutpost.get(entityUUID))) {
                setAssignedOutpost(entityUUID, null);
                Entity entity = Bukkit.getEntity(entityUUID);
                if (Objects.nonNull(entity) && Objects.nonNull(dominionHome)) {
                    entity.teleport(dominionHome);
                }
            }
        }
    }

    /**
     * Sells all defenders belonging to the dominion.
     */
    public static void sellAllDominionDefenders(Dominion dominion) {
        List<UUID> entities = dominionToEntities.get(dominion.getId());
        if (Objects.isNull(entities)) {
            return;
        }
        for (UUID entityUUID : new ArrayList<>(entities)) {
            DefenderType type = entityToType.get(entityUUID);
            if (Objects.nonNull(type)) {
                dominion.setBalance(dominion.getBalance() + type.getSellPrice());
            }
            Entity entity = Bukkit.getEntity(entityUUID);
            if (Objects.nonNull(entity)) {
                entity.remove();
            }
            removeEntityFromTracking(entityUUID);
        }
        counts.remove(dominion.getId());
        dominionToEntities.remove(dominion.getId());
    }

    /**
     * Determines whether a defender should target the given player, respecting PvP rules.
     */
    public static boolean shouldDefenderTarget(UUID defenderDominionId, Player target) {
        Dominion defenderDominion = DominionUtils.getDominionById(defenderDominionId);
        if (Objects.isNull(defenderDominion)) {
            return false;
        }

        Dominion targetDominion = DominionUtils.getPlayerDominion(target.getUniqueId());

        if (Objects.nonNull(targetDominion) && targetDominion.isSameDominion(defenderDominion)) {
            return defenderDominion.isMemberPvpEnabled();
        }

        DominionRank relation = (Objects.isNull(targetDominion))
                ? DominionRank.WANDERER
                : DominionUtils.getRelationKey(defenderDominion, targetDominion);

        if (Objects.nonNull(targetDominion)
                && (relation == DominionRank.ALLIED || relation == DominionRank.TRUCED)) {
            // Per-player override on the defender's dominion takes precedence over the relation-level flag
            Boolean perPlayerOverride = defenderDominion.getPlayerPermissionOverride(target.getUniqueId(), DominionPermission.PVP);
            if (Objects.nonNull(perPlayerOverride)) {
                return perPlayerOverride;
            }
            boolean defenderPvp = defenderDominion.getDominionPermissions()
                    .hasPermission(relation, DominionPermission.PVP);
            boolean targetPvp = targetDominion.getDominionPermissions()
                    .hasPermission(relation, DominionPermission.PVP);
            return defenderPvp && targetPvp;
        }
        return true;
    }

    /**
     * Implements boundary enforcement for patrolling defenders, handling stuck defenders by teleporting them home.
     */
    public static void startBoundaryTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Map.Entry<UUID, UUID> entry : new HashMap<>(entityToDominion).entrySet()) {
                    Entity entity = Bukkit.getEntity(entry.getKey());
                    if (!(entity instanceof LivingEntity living) || living.isDead()) {
                        continue;
                    }

                    UUID entityUUID = entry.getKey();
                    DefenderMode mode = getDefenderMode(entityUUID);

                    // Only patrolling defenders use territory boundary enforcement
                    if (mode != DefenderMode.PATROL) {
                        clearStuckState(entityUUID);
                        continue;
                    }

                    UUID dominionId = entry.getValue();
                    Dominion dominion = DominionUtils.getDominionById(dominionId);
                    if (Objects.isNull(dominion) || dominion.getChunks().isEmpty()) {
                        continue;
                    }

                    Chunk defenderChunk = entity.getLocation().getChunk();
                    UUID assignedOutpostId = getAssignedOutpostId(entityUUID);
                    List<Chunk> assignedChunks;
                    if (Objects.nonNull(assignedOutpostId)) {
                        Outpost assignedOutpost = OutpostUtils.getOutpostById(assignedOutpostId);
                        assignedChunks = Objects.nonNull(assignedOutpost) ? assignedOutpost.getChunks() : dominion.getChunks();
                    } else {
                        assignedChunks = dominion.getChunks();
                    }

                    boolean withinBounds = isWithinOneChebyshev(defenderChunk, assignedChunks);

                    if (withinBounds) {
                        clearStuckState(entityUUID);
                        continue;
                    }

                    // Out of bounds - pathfind back (or teleport for mobs with non-standard navigation)
                    if (entity instanceof Mob mob) {
                        DefenderType outOfBoundsType = getDefenderType(entityUUID);
                        if (outOfBoundsType == DefenderType.BREEZE) {
                            // Teleport directly as Breeze AI conflicts otherwise
                            Location home = getDefenderHomeLocation(entityUUID);
                            if (Objects.nonNull(home)) {
                                entity.teleport(home);
                                setDefenderMode(entityUUID, DefenderMode.PATROL, null, null);
                            }
                            clearStuckState(entityUUID);
                            continue;
                        }

                        // Teleport home if unable to pathfind back within 30 seconds
                        if (checkStuck(entityUUID, entity, 6)) {
                            Location home = getDefenderHomeLocation(entityUUID);
                            if (Objects.nonNull(home)) {
                                entity.teleport(home);
                                setDefenderMode(entityUUID, DefenderMode.PATROL, null, null);
                            }
                            continue;
                        }

                        Chunk nearest = findNearestChunk(defenderChunk, assignedChunks);
                        if (Objects.nonNull(nearest)) {
                            Location target = nearest.getWorld().getBlockAt(
                                    (nearest.getX() << 4) + 8,
                                    entity.getLocation().getBlockY(),
                                    (nearest.getZ() << 4) + 8).getLocation();
                            mob.getPathfinder().moveTo(target, 1.2);
                        }
                    }
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 100L, 100L);
    }

    public static void startTargetingTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Map.Entry<UUID, UUID> entry : new HashMap<>(entityToDominion).entrySet()) {
                    Entity entity = Bukkit.getEntity(entry.getKey());
                    if (!(entity instanceof Mob mob) || mob.isDead()) {
                        continue;
                    }

                    UUID entityUUID = entry.getKey();
                    UUID myDominionId = entry.getValue();
                    DefenderMode mode = getDefenderMode(entityUUID);

                    if (mode == DefenderMode.IDLE) {
                        continue;
                    }

                    // Validate and clear the current target
                    LivingEntity currentTarget = mob.getTarget();
                    if (Objects.nonNull(currentTarget) && !currentTarget.isDead()) {
                        if (currentTarget instanceof Player currentPlayerTarget) {
                            // Keep the existing player target unless it should no longer be targeted
                            UUID dominionId = entityToDominion.get(entityUUID);
                            if (Objects.nonNull(dominionId) && shouldDefenderTarget(dominionId, currentPlayerTarget)) {
                                if (mode == DefenderMode.GUARD) {
                                    Location guardPos = entityToGuardPosition.get(entityUUID);
                                    if (Objects.isNull(guardPos) || !guardPos.getWorld().equals(currentPlayerTarget.getLocation().getWorld())
                                            || guardPos.distanceSquared(currentPlayerTarget.getLocation()) <= 900) {
                                        continue;
                                    }
                                    mob.setTarget(null);
                                } else {
                                    continue;
                                }
                            } else {
                                mob.setTarget(null);
                            }
                        } else if (currentTarget instanceof Monster) {
                            UUID tUUID = currentTarget.getUniqueId();
                            boolean isSameDominionDefender = isDefender(tUUID)
                                    && myDominionId.equals(entityToDominion.get(tUUID));
                            if (!isSameDominionDefender) {
                                if (mode == DefenderMode.GUARD) {
                                    // Drop target if it has wandered outside the 30-block guard radius
                                    Location guardPos = entityToGuardPosition.get(entityUUID);
                                    if (Objects.nonNull(guardPos) && Objects.nonNull(guardPos.getWorld())
                                            && guardPos.getWorld().equals(currentTarget.getLocation().getWorld())
                                            && guardPos.distanceSquared(currentTarget.getLocation()) > 900) {
                                        mob.setTarget(null);
                                    } else {
                                        continue;
                                    }
                                } else {
                                    // Valid for patrol and follow modes
                                    continue;
                                }
                            }
                        }
                    }

                    Dominion dominion = DominionUtils.getDominionById(myDominionId);
                    DefenderType defType = getDefenderType(entityUUID);
                    LivingEntity priorityTarget = null;
                    double priorityDistSq = Double.MAX_VALUE;
                    LivingEntity fallbackTarget = null;
                    double fallbackDistSq = Double.MAX_VALUE;

                    // Guard mode will filter by 30-block guard distance
                    double scanRadius = 16;
                    double maxGuardDistSq = Double.MAX_VALUE;
                    Location guardPos = null;
                    if (mode == DefenderMode.GUARD) {
                        guardPos = entityToGuardPosition.get(entityUUID);
                        if (Objects.nonNull(guardPos)) {
                            scanRadius = 30;
                            maxGuardDistSq = 900; // 30^2
                        }
                    }

                    // Breeze AI only recognizes player targets and immediately clears any monster target set
                    // via setTarget(); skip the monster scan for Breeze so the player scan always runs
                    if (defType != DefenderType.BREEZE) {
                        for (Entity nearby : mob.getNearbyEntities(scanRadius, 8, scanRadius)) {
                            if (!(nearby instanceof Monster nearbyMonster)) {
                                continue;
                            }
                            UUID nUUID = nearby.getUniqueId();
                            if (isDefender(nUUID) && myDominionId.equals(entityToDominion.get(nUUID))) {
                                continue;
                            }

                            // Guard mode will reject targets outside 30 blocks of guard position
                            if (mode == DefenderMode.GUARD && Objects.nonNull(guardPos)
                                    && Objects.nonNull(guardPos.getWorld())
                                    && guardPos.getWorld().equals(nearby.getLocation().getWorld())
                                    && guardPos.distanceSquared(nearby.getLocation()) > maxGuardDistSq) {
                                continue;
                            }

                            double distSq = nearby.getLocation().distanceSquared(mob.getLocation());

                            if (nearbyMonster instanceof Mob nearbyMob
                                    && nearbyMob.getTarget() instanceof Player targetPlayer) {
                                boolean isPriority = false;
                                if (mode == DefenderMode.FOLLOW) {
                                    UUID followId = entityToFollowPlayer.get(entityUUID);
                                    isPriority = Objects.nonNull(followId)
                                            && targetPlayer.getUniqueId().equals(followId);
                                } else if (Objects.nonNull(dominion)) {
                                    isPriority = dominion.getMembers().contains(targetPlayer.getUniqueId());
                                }
                                if (isPriority && distSq < priorityDistSq) {
                                    priorityDistSq = distSq;
                                    priorityTarget = nearbyMonster;
                                }
                            }

                            if (distSq < fallbackDistSq) {
                                fallbackDistSq = distSq;
                                fallbackTarget = nearbyMonster;
                            }
                        }
                    }

                    LivingEntity chosen = Objects.nonNull(priorityTarget) ? priorityTarget : fallbackTarget;

                    // Breeze and Blaze don't reliably acquire player targets via vanilla AI,
                    // so actively scan for valid player targets when no monster target was found
                    if (Objects.isNull(chosen) && (defType == DefenderType.BREEZE || defType == DefenderType.BLAZE)) {
                        double closestPlayerDistSq = Double.MAX_VALUE;
                        for (Entity nearby : mob.getNearbyEntities(scanRadius, 8, scanRadius)) {
                            if (!(nearby instanceof Player nearbyPlayer)) {
                                continue;
                            }
                            if (mode == DefenderMode.GUARD && Objects.nonNull(guardPos)
                                    && Objects.nonNull(guardPos.getWorld())
                                    && guardPos.getWorld().equals(nearby.getLocation().getWorld())
                                    && guardPos.distanceSquared(nearby.getLocation()) > maxGuardDistSq) {
                                continue;
                            }
                            if (!shouldDefenderTarget(myDominionId, nearbyPlayer)) {
                                continue;
                            }
                            double distSq = nearby.getLocation().distanceSquared(mob.getLocation());
                            if (distSq < closestPlayerDistSq) {
                                closestPlayerDistSq = distSq;
                                chosen = nearbyPlayer;
                            }
                        }
                    }

                    if (Objects.nonNull(chosen)) {
                        mob.setTarget(chosen);
                    }
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 40L, 40L);
    }

    /**
     * Starts the follow task for defenders marked in follow mode.
     */
    public static void startFollowTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Map.Entry<UUID, UUID> entry : new HashMap<>(entityToFollowPlayer).entrySet()) {
                    UUID entityUUID = entry.getKey();
                    UUID followPlayerId = entry.getValue();

                    if (getDefenderMode(entityUUID) != DefenderMode.FOLLOW) {
                        continue;
                    }

                    Entity entity = Bukkit.getEntity(entityUUID);
                    if (!(entity instanceof Mob mob) || mob.isDead()) {
                        continue;
                    }

                    Player followPlayer = Bukkit.getPlayer(followPlayerId);
                    if (Objects.isNull(followPlayer) || !followPlayer.isOnline()) {
                        continue;
                    }

                    if (!followPlayer.getWorld().getName().startsWith("world")) {
                        continue;
                    }

                    // Cross-world teleport
                    if (!entity.getWorld().equals(followPlayer.getWorld())) {
                        entity.teleport(followPlayer.getLocation());
                        clearStuckState(entityUUID);
                        continue;
                    }

                    double distSq = entity.getLocation().distanceSquared(followPlayer.getLocation());

                    DefenderType followType = getDefenderType(entityUUID);
                    if (followType == DefenderType.BREEZE) {
                        // Teleport directly as Breeze AI conflicts otherwise
                        if (distSq > 25) {
                            entity.teleport(followPlayer.getLocation());
                        }
                        clearStuckState(entityUUID);
                    } else if (distSq > 1024) { // If more than 32 blocks, teleport immediately
                        entity.teleport(followPlayer.getLocation());
                        clearStuckState(entityUUID);
                    } else if (distSq > 25) { // 5-32 blocks, try to pathfind
                        mob.getPathfinder().moveTo(followPlayer.getLocation(), 1.3);
                        // Teleport to the player if exceeding 30 seconds
                        if (checkStuck(entityUUID, entity, 15)) {
                            entity.teleport(followPlayer.getLocation());
                        }
                    } else {
                        clearStuckState(entityUUID);
                    }
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 40L, 40L);
    }

    /**
     * Starts the guard-return task for defenders marked in guard mode.
     */
    public static void startGuardTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Map.Entry<UUID, Location> entry : new HashMap<>(entityToGuardPosition).entrySet()) {
                    UUID entityUUID = entry.getKey();

                    if (getDefenderMode(entityUUID) != DefenderMode.GUARD) {
                        continue;
                    }

                    Entity entity = Bukkit.getEntity(entityUUID);
                    if (!(entity instanceof Mob mob) || mob.isDead()) {
                        continue;
                    }

                    // If actively chasing a target, leave it alone
                    if (Objects.nonNull(mob.getTarget()) && !mob.getTarget().isDead()) {
                        continue;
                    }

                    // No target - stop any ongoing pathfinding so the defender stands still
                    mob.getPathfinder().stopPathfinding();
                    clearStuckState(entityUUID);
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 60L, 60L);
    }

    /**
     * Fires projectiles from BLAZE defenders toward their current target every 2 seconds,
     * and from BREEZE defenders every 3 seconds.
     */
    public static void startBlazeBreezeFiringTask() {
        // Blaze fires every 2 seconds
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Map.Entry<UUID, DefenderType> entry : new HashMap<>(entityToType).entrySet()) {
                    if (entry.getValue() != DefenderType.BLAZE) {
                        continue;
                    }
                    UUID entityUUID = entry.getKey();
                    Entity entity = Bukkit.getEntity(entityUUID);
                    if (!(entity instanceof Mob mob) || mob.isDead()) {
                        continue;
                    }
                    if (getDefenderMode(entityUUID) == DefenderMode.IDLE) {
                        continue;
                    }
                    LivingEntity fireTarget = mob.getTarget();
                    if (Objects.isNull(fireTarget) || fireTarget.isDead()) {
                        continue;
                    }
                    Location eyeLoc = mob.getLocation().add(0, 1, 0);
                    org.bukkit.util.Vector direction = fireTarget.getEyeLocation().toVector()
                            .subtract(eyeLoc.toVector()).normalize();
                    SmallFireball fireball = mob.getWorld().spawn(eyeLoc, SmallFireball.class);
                    fireball.setShooter(mob);
                    fireball.setDirection(direction);
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 40L, 40L);

        // Breeze fires every 3 seconds
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Map.Entry<UUID, DefenderType> entry : new HashMap<>(entityToType).entrySet()) {
                    if (entry.getValue() != DefenderType.BREEZE) {
                        continue;
                    }
                    UUID entityUUID = entry.getKey();
                    Entity entity = Bukkit.getEntity(entityUUID);
                    if (!(entity instanceof Mob mob) || mob.isDead()) {
                        continue;
                    }
                    if (getDefenderMode(entityUUID) == DefenderMode.IDLE) {
                        continue;
                    }
                    LivingEntity fireTarget = findBreezeFireTarget(mob, entityUUID);
                    if (Objects.isNull(fireTarget) || fireTarget.isDead()) {
                        continue;
                    }
                    Location eyeLoc = mob.getLocation().add(0, 1, 0);
                    org.bukkit.util.Vector direction = fireTarget.getEyeLocation().toVector()
                            .subtract(eyeLoc.toVector()).normalize();
                    BreezeWindCharge wc = mob.getWorld().spawn(eyeLoc, BreezeWindCharge.class);
                    wc.setShooter(mob);
                    wc.setVelocity(direction.multiply(1.5));
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 60L, 60L);
    }

    /**
     * Finds the nearest valid fire target for a Breeze defender.
     */
    private static LivingEntity findBreezeFireTarget(Mob breeze, UUID breezeUUID) {
        UUID dominionId = entityToDominion.get(breezeUUID);
        DefenderMode mode = getDefenderMode(breezeUUID);
        double scanRadius = mode == DefenderMode.GUARD ? 30 : 16;
        Location guardPos = mode == DefenderMode.GUARD ? entityToGuardPosition.get(breezeUUID) : null;

        LivingEntity best = null;
        double bestDistSq = Double.MAX_VALUE;

        for (Entity nearby : breeze.getNearbyEntities(scanRadius, 8, scanRadius)) {
            if (!(nearby instanceof LivingEntity nearbyLiving) || nearbyLiving.isDead()) {
                continue;
            }
            if (mode == DefenderMode.GUARD && Objects.nonNull(guardPos)
                    && Objects.nonNull(guardPos.getWorld())
                    && guardPos.getWorld().equals(nearby.getLocation().getWorld())
                    && guardPos.distanceSquared(nearby.getLocation()) > 900) {
                continue;
            }

            boolean valid = false;
            if (nearby instanceof Player nearbyPlayer) {
                valid = Objects.nonNull(dominionId) && shouldDefenderTarget(dominionId, nearbyPlayer);
            } else if (nearby instanceof Monster) {
                UUID nUUID = nearby.getUniqueId();
                // Skip same-dominion defenders
                if (isDefender(nUUID) && Objects.nonNull(dominionId) && dominionId.equals(entityToDominion.get(nUUID))) {
                    continue;
                }
                valid = true;
            }

            if (!valid) {
                continue;
            }

            double distSq = nearby.getLocation().distanceSquared(breeze.getLocation());
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = nearbyLiving;
            }
        }

        return best;
    }

    /**
     * Finds a random border chunk location (adjacent to but outside the dominion) to teleport a player to.
     *
     * @param dominion The owning dominion.
     * @return A Location on the edge of the dominion, or null if none could be found.
     */
    public static Location findEndermanTeleportLocation(Dominion dominion) {
        List<Chunk> dominionChunks = dominion.getChunks();
        if (Objects.isNull(dominionChunks) || dominionChunks.isEmpty()) {
            return null;
        }

        // Build a set of dominion chunk keys for fast lookup
        Set<String> dominionKeys = new HashSet<>();
        for (Chunk chunk : dominionChunks) {
            dominionKeys.add(chunk.getWorld().getName() + "," + chunk.getX() + "," + chunk.getZ());
        }

        // Collect border chunks - adjacent to dominion but not within it
        List<Chunk> borderChunks = new ArrayList<>();
        Set<String> seenBorder = new HashSet<>();
        for (Chunk chunk : dominionChunks) {
            World world = chunk.getWorld();
            int cx = chunk.getX();
            int cz = chunk.getZ();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    int nx = cx + dx;
                    int nz = cz + dz;
                    String key = world.getName() + "," + nx + "," + nz;
                    if (!dominionKeys.contains(key) && seenBorder.add(key)) {
                        borderChunks.add(world.getChunkAt(nx, nz));
                    }
                }
            }
        }

        if (borderChunks.isEmpty()) {
            return null;
        }

        Chunk chosen = borderChunks.get(RANDOM.nextInt(borderChunks.size()));
        int x = (chosen.getX() << 4) + RANDOM.nextInt(16);
        int z = (chosen.getZ() << 4) + RANDOM.nextInt(16);
        int y = chosen.getWorld().getHighestBlockYAt(x, z) + 1;
        return new Location(chosen.getWorld(), x + 0.5, y, z + 0.5);
    }

    /**
     * Periodically removes Mining Fatigue from players near an Elder Guardian defender who are
     * exempt - either positively aligned with the defender's dominion or wearing Aquatic Aranarthium.
     */
    public static void startElderGuardianMiningFatigueTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (!player.hasPotionEffect(PotionEffectType.MINING_FATIGUE)) {
                        continue;
                    }
                    UUID defenderDominionId = null;
                    for (Entity nearby : player.getNearbyEntities(60, 60, 60)) {
                        if (!(nearby instanceof ElderGuardian)) {
                            continue;
                        }
                        if (!isDefender(nearby.getUniqueId())) {
                            continue;
                        }
                        defenderDominionId = getDefenderDominionId(nearby.getUniqueId());
                        break;
                    }
                    if (Objects.isNull(defenderDominionId)) {
                        continue;
                    }
                    if (AranarthUtils.isWearingArmorType(player, "aquatic")
                            || !shouldDefenderTarget(defenderDominionId, player)) {
                        player.removePotionEffect(PotionEffectType.MINING_FATIGUE);
                    }
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 40L, 40L);
    }

    /**
     * Starts the slow health-regeneration task for all tracked defenders.
     */
    public static void startRegenTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Map.Entry<UUID, DefenderType> entry : new HashMap<>(entityToType).entrySet()) {
                    Entity entity = Bukkit.getEntity(entry.getKey());
                    if (entity instanceof LivingEntity living && !living.isDead()) {
                        entityToLastLocation.put(entry.getKey(), entity.getLocation());
                        double max = entry.getValue().getMaxHealth();
                        if (living.getHealth() < max) {
                            living.setHealth(Math.min(living.getHealth() + 1.0, max));
                        }
                    }
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 200L, 200L);
    }

    /**
     * Clears the stuck-detection state for an entity.
     */
    private static void clearStuckState(UUID entityUUID) {
        entityToStuckCheckLoc.remove(entityUUID);
        entityToStuckCount.remove(entityUUID);
    }

    /**
     * Checks whether an entity is stuck and increments its stuck counter.
     */
    private static boolean checkStuck(UUID entityUUID, Entity entity, int threshold) {
        Location lastLoc = entityToStuckCheckLoc.get(entityUUID);
        Location currentLoc = entity.getLocation();
        if (Objects.nonNull(lastLoc) && Objects.nonNull(lastLoc.getWorld())
                && lastLoc.getWorld().equals(currentLoc.getWorld())
                && lastLoc.distanceSquared(currentLoc) < 4.0) {
            if (entityToStuckCount.merge(entityUUID, 1, Integer::sum) >= threshold) {
                clearStuckState(entityUUID);
                return true;
            }
        } else {
            entityToStuckCount.remove(entityUUID);
        }
        entityToStuckCheckLoc.put(entityUUID, currentLoc);
        return false;
    }

    /**
     * Decrements the defender type count for a dominion, removing the entry entirely if it reaches zero.
     */
    private static void decrementCount(UUID dominionId, DefenderType type) {
        Map<DefenderType, Integer> typeCounts = counts.get(dominionId);
        if (Objects.isNull(typeCounts)) {
            return;
        }
        int newCount = typeCounts.getOrDefault(type, 1) - 1;
        if (newCount <= 0) {
            typeCounts.remove(type);
        } else {
            typeCounts.put(type, newCount);
        }
    }

    private static Chunk findNearestChunk(Chunk from, List<Chunk> candidates) {
        Chunk nearest = null;
        int bestDist = Integer.MAX_VALUE;
        for (Chunk c : candidates) {
            if (!c.getWorld().equals(from.getWorld())) {
                continue;
            }
            int dist = chunkDistance(from, c);
            if (dist < bestDist) {
                bestDist = dist;
                nearest = c;
            }
        }
        return nearest;
    }

    private static int chunkDistance(Chunk a, Chunk b) {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ()));
    }

    private static boolean isWithinOneChebyshev(Chunk defenderChunk, List<Chunk> claimedChunks) {
        for (Chunk claimed : claimedChunks) {
            if (!claimed.getWorld().equals(defenderChunk.getWorld())) {
                continue;
            }
            int dx = Math.abs(claimed.getX() - defenderChunk.getX());
            int dz = Math.abs(claimed.getZ() - defenderChunk.getZ());
            if (dx <= 1 && dz <= 1) {
                return true;
            }
        }
        return false;
    }
}
