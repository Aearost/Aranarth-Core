package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.objects.CustomKeys;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the extra wildlife of the jungles. It spawns around players and despawns once they are far away, like
 * monsters do, as vanilla animals never despawn and would pile up.
 */
public class WildAnimalUtils {

    private static final long SPAWN_PERIOD = 1200L; // ticks
    private static final long DESPAWN_PERIOD = 40L; // ticks
    /** The most extra animals there can be around a player. */
    private static final int MAX_NEARBY = 12;
    private static final double NEARBY_DISTANCE = 64;
    private static final double MIN_SPAWN_DISTANCE = 24;
    private static final double MAX_SPAWN_DISTANCE = 48;
    private static final double DESPAWN_DISTANCE = 128;
    private static final int SPAWN_ATTEMPTS = 10;
    /** How far the animals of a group are apart at most, on each axis. */
    private static final int GROUP_SPREAD = 4;
    private static final double DART_FROG_CHANCE = 0.4;
    private static final double TAPIR_CHANCE = 0.2;
    private static final Set<Material> GROUND = Set.of(Material.GRASS_BLOCK, Material.PODZOL);

    /** The loaded animals that despawn. */
    private static final Set<Animals> wildAnimals = new HashSet<>();
    private static BukkitTask spawnTask;
    private static BukkitTask despawnTask;

    /**
     * Picks up the extra animals that are already loaded, and starts spawning and despawning them.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        disable();
        for (World world : Bukkit.getWorlds()) {
            trackAll(world.getEntitiesByClass(Animals.class));
        }
        spawnTask = Bukkit.getScheduler().runTaskTimer(plugin, WildAnimalUtils::spawnAroundPlayers, SPAWN_PERIOD, SPAWN_PERIOD);
        despawnTask = Bukkit.getScheduler().runTaskTimer(plugin, WildAnimalUtils::despawnFarAnimals, DESPAWN_PERIOD, DESPAWN_PERIOD);
    }

    /**
     * Stops spawning and despawning. The animals themselves stay in the world.
     */
    public static void disable() {
        if (Objects.nonNull(spawnTask)) {
            spawnTask.cancel();
            spawnTask = null;
        }
        if (Objects.nonNull(despawnTask)) {
            despawnTask.cancel();
            despawnTask = null;
        }
        wildAnimals.clear();
    }

    /**
     * Tracks the extra animals among entities that were just loaded, so they can despawn.
     *
     * @param entities The entities.
     */
    public static void trackAll(Collection<? extends Entity> entities) {
        for (Entity entity : entities) {
            if (entity instanceof Animals animal && isWild(animal)) {
                wildAnimals.add(animal);
            }
        }
    }

    /**
     * Lets an animal despawn once every player is far away.
     *
     * @param animal The animal.
     */
    public static void makeWild(Animals animal) {
        animal.getPersistentDataContainer().set(CustomKeys.WILD_ANIMAL, PersistentDataType.BYTE, (byte) 1);
        wildAnimals.add(animal);
    }

    /**
     * Checks whether an entity is an extra animal that nobody has made their own.
     *
     * @param entity The entity.
     * @return True if the entity despawns once every player is far away.
     */
    public static boolean isWild(Entity entity) {
        return entity.getPersistentDataContainer().has(CustomKeys.WILD_ANIMAL, PersistentDataType.BYTE);
    }

    private static void spawnAroundPlayers() {
        boolean hasDartFrogs = DartFrogUtils.isAvailable();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (canAttractAnimals(player)) {
                spawnGroup(player, hasDartFrogs);
            }
        }
    }

    private static boolean canAttractAnimals(Player player) {
        World world = player.getWorld();
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR || !AranarthUtils.isSurvivalWorld(world.getName())) {
            return false;
        }
        if (!Boolean.TRUE.equals(world.getGameRuleValue(GameRules.SPAWN_MOBS)) || !isInJungle(player.getLocation())) {
            return false;
        }
        return !AfkUtils.isAfk(AranarthUtils.getPlayer(player.getUniqueId()));
    }

    private static boolean isInJungle(Location location) {
        return BiomeUtils.JUNGLES.contains(location.getWorld().getBiome(location));
    }

    /**
     * Spawns a small group of one animal around the player, unless there are enough extra animals there already.
     */
    private static void spawnGroup(Player player, boolean hasDartFrogs) {
        int room = MAX_NEARBY - countNearby(player.getLocation());
        if (room <= 0) {
            return;
        }
        Location center = findGroupLocation(player);
        if (Objects.isNull(center)) {
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        CustomMobType customType = rollCustomAnimal(center, hasDartFrogs);
        EntityType type = Objects.isNull(customType) ? rollAnimal() : customType.getBaseType();
        int maxSize = type == EntityType.PANDA ? 1 : customType == CustomMobType.TAPIR ? 2 : 3;
        int size = Math.min(room, random.nextInt(1, maxSize + 1));
        for (int i = 0; i < size; i++) {
            Location location = i == 0 ? center : findGround(center.getWorld(),
                    center.getBlockX() + random.nextInt(-GROUP_SPREAD, GROUP_SPREAD + 1),
                    center.getBlockZ() + random.nextInt(-GROUP_SPREAD, GROUP_SPREAD + 1));
            if (Objects.isNull(location)) {
                continue;
            }
            // A natural spawn, so that everything that reacts to or blocks those does the same here
            if (Objects.nonNull(customType)) {
                CustomMobUtils.spawn(location, customType, CreatureSpawnEvent.SpawnReason.NATURAL);
                continue;
            }
            Entity entity = location.getWorld().spawnEntity(location, type, CreatureSpawnEvent.SpawnReason.NATURAL);
            if (entity.isValid()) {
                makeWild((Animals) entity);
            }
        }
    }

    /**
     * Rolls which custom animal a group consists of.
     *
     * @return The type of custom animal, or null for one of the vanilla animals.
     */
    private static CustomMobType rollCustomAnimal(Location location, boolean hasDartFrogs) {
        double roll = ThreadLocalRandom.current().nextDouble();
        if (roll < DART_FROG_CHANCE) {
            return hasDartFrogs ? CustomMobType.DART_FROG : null;
        }
        return roll < DART_FROG_CHANCE + TAPIR_CHANCE && CreatureBodyUtils.hasRoom(location) ? CustomMobType.TAPIR : null;
    }

    private static int countNearby(Location location) {
        int count = 0;
        for (Animals animal : wildAnimals) {
            if (animal.isValid() && animal.getWorld().equals(location.getWorld())
                    && animal.getLocation().distanceSquared(location) <= NEARBY_DISTANCE * NEARBY_DISTANCE) {
                count++;
            }
        }
        return count;
    }

    /**
     * Rolls one of the animals that live in jungles, about as often as vanilla picks them.
     */
    private static EntityType rollAnimal() {
        int roll = ThreadLocalRandom.current().nextInt(100);
        if (roll < 40) {
            return EntityType.PARROT;
        } else if (roll < 60) {
            return EntityType.CHICKEN;
        } else if (roll < 72) {
            return EntityType.SHEEP;
        } else if (roll < 82) {
            return EntityType.PIG;
        } else if (roll < 90) {
            return EntityType.COW;
        }
        return EntityType.PANDA;
    }

    /**
     * Finds a place around the player that no player is close to and that the player cannot see.
     *
     * @return The location, or null if there is none.
     */
    private static Location findGroupLocation(Player player) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location origin = player.getLocation();
        for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
            double angle = random.nextDouble(2 * Math.PI);
            double distance = random.nextDouble(MIN_SPAWN_DISTANCE, MAX_SPAWN_DISTANCE);
            Location location = findGround(origin.getWorld(), (int) Math.floor(origin.getX() + Math.cos(angle) * distance),
                    (int) Math.floor(origin.getZ() + Math.sin(angle) * distance));
            if (Objects.nonNull(location) && !isPlayerWithin(location, MIN_SPAWN_DISTANCE)
                    && !player.hasLineOfSight(location.clone().add(0, 0.5, 0))) {
                return location;
            }
        }
        return null;
    }

    /**
     * Finds the jungle ground of a column where an animal may spawn, without loading any chunk.
     *
     * @return The location on top of the ground, or null if no animal may spawn there.
     */
    private static Location findGround(World world, int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        Block ground = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        Block feet = ground.getRelative(BlockFace.UP);
        Block head = feet.getRelative(BlockFace.UP);
        if (!GROUND.contains(ground.getType()) || !feet.isPassable() || feet.isLiquid() || !head.isPassable() || head.isLiquid()) {
            return null;
        }

        Location location = feet.getLocation().add(0.5, 0, 0.5);
        if (!isInJungle(location) || AranarthUtils.isProtectedSpawnLocation(location) || !DominionUtils.isMobSpawningAllowed(ground.getChunk())) {
            return null;
        }
        return location;
    }

    private static boolean isPlayerWithin(Location location, double distance) {
        for (Player player : location.getWorld().getPlayers()) {
            if (player.getGameMode() != GameMode.SPECTATOR && player.getLocation().distanceSquared(location) < distance * distance) {
                return true;
            }
        }
        return false;
    }

    /**
     * Removes the extra animals that no player is near, and leaves the ones that somebody made their own alone for good.
     */
    private static void despawnFarAnimals() {
        wildAnimals.removeIf(animal -> {
            if (!animal.isValid()) {
                return true;
            }
            if (isKept(animal)) {
                animal.getPersistentDataContainer().remove(CustomKeys.WILD_ANIMAL);
                return true;
            }
            if (isPlayerWithin(animal.getLocation(), DESPAWN_DISTANCE)) {
                return false;
            }
            animal.remove();
            return true;
        });
    }

    /**
     * Checks whether somebody named, leashed, fed, tamed or transported the animal.
     */
    private static boolean isKept(Animals animal) {
        // A name tag makes the game keep the animal
        return !animal.getRemoveWhenFarAway() || animal.isLeashed() || animal.isLoveMode() || animal.isInsideVehicle()
                || !animal.getPassengers().isEmpty() || animal instanceof Tameable tameable && tameable.isTamed();
    }
}
