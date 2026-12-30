package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.enums.WildHabitat;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.destroystokyo.paper.entity.Pathfinder;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiFunction;

/**
 * Handles the extra wildlife of the habitats that should feel alive. It spawns around players and despawns once they are far away, like
 * monsters do, as vanilla animals never despawn and would pile up.
 */
public class WildAnimalUtils {

    private static final long SPAWN_PERIOD = 300L; // ticks
    private static final long DESPAWN_PERIOD = 100L; // ticks
    /** The share of the regular number of animals in the months with the fewest and with the most animals. */
    private static final double LOWEST_SHARE = 2 / 3.0;
    private static final double HIGHEST_SHARE = 2;
    private static final double LOWEST_MULTIPLIER = 0.25;
    private static final double HIGHEST_MULTIPLIER = 3;
    /** How many groups spawn at once while less than half of those are there, so that a habitat comes alive soon after somebody enters it. */
    private static final int FILL_GROUPS = 3;
    private static final double NEARBY_DISTANCE = 64;
    private static final double MIN_SPAWN_DISTANCE = 24;
    private static final double MAX_SPAWN_DISTANCE = 48;
    /** Blocks from which an animal may appear in plain sight on open water, and how far to the side of a player's view is out of sight. */
    private static final double FAR_DISTANCE = 40;
    private static final double VIEW_ANGLE = Math.toRadians(80);
    private static final double DESPAWN_DISTANCE = 128;
    private static final int SPAWN_ATTEMPTS = 10;
    /** How far the animals of a group are apart at most, on each axis. */
    private static final int GROUP_SPREAD = 4;
    private static final double DART_FROG_CHANCE = 0.35;
    private static final double TAPIR_CHANCE = 0.15;
    private static final double TOUCAN_CHANCE = 0.15;

    private static final double MONKEY_CHANCE = 0.15;
    /** One in this many troops of Monkeys has a baby. */
    private static final int MONKEY_BABY_CHANCE = 2;
    /** The share of the groups in swamps that are Turtle Ducks, and how many of their groups have ducklings. */
    private static final double SWAMP_TURTLE_DUCK_CHANCE = 1 / 3.0;
    private static final double TURTLE_DUCK_FAMILY_CHANCE = 0.75;
    /** Blocks from which a river attracts animals for a player on its banks. */
    private static final int RIVER_DISTANCE = 20;
    /** How many Flying Boars a family has, and the share of the families in which one of them is a piglet. */
    private static final int MIN_FLYING_BOARS = 2;
    private static final int MAX_FLYING_BOARS = 3;
    private static final double PIGLET_CHANCE = 0.5;
    private static final int FLEE_ATTEMPTS = 6;
    /** How far an animal wanders off at most, on each axis. */
    private static final double WANDER_DISTANCE = 6;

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

    /**
     * Checks whether nobody keeps an extra animal.
     *
     * @param animal The animal.
     * @return True if the animal roams freely.
     */
    public static boolean isFree(Animals animal) {
        return isWild(animal) && !animal.isLeashed() && !animal.isInsideVehicle();
    }

    /**
     * Finds a player who is close enough to scare an animal. One that somebody keeps is used to people.
     *
     * @param animal The animal.
     * @param distance How close a player may come.
     * @param sneakingDistance How close a sneaking player may come.
     * @return The player, or null if there is none.
     */
    public static Player findScaryPlayer(Animals animal, double distance, double sneakingDistance) {
        if (!isFree(animal)) {
            return null;
        }
        for (Player player : animal.getTrackedBy()) {
            if (player.getGameMode() != GameMode.SPECTATOR && isWithin(player, animal, player.isSneaking() ? sneakingDistance : distance)
                    && !AranarthUtils.getPlayer(player.getUniqueId()).isVanished()) {
                return player;
            }
        }
        return null;
    }

    /**
     * Makes an animal walk away from a player, unless it is already on its way to a safe place.
     *
     * @param animal The animal.
     * @param player The player.
     * @param distance How far the animal goes.
     * @param safeDistance How far from the player it has to end up for it to keep going there.
     * @param pathSpeed How fast it goes compared to walking.
     */
    public static void runAway(Animals animal, Player player, double distance, double safeDistance, double pathSpeed) {
        Pathfinder pathfinder = animal.getPathfinder();
        Pathfinder.PathResult path = pathfinder.getCurrentPath();
        Location goal = Objects.isNull(path) ? null : path.getFinalPoint();
        if (Objects.nonNull(goal) && goal.distanceSquared(player.getLocation()) > safeDistance * safeDistance) {
            return;
        }

        Vector away = animal.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 0.01) {
            away = player.getLocation().getDirection().setY(0).add(new Vector(0.01, 0, 0));
        }
        away.normalize().multiply(distance);
        for (int attempt = 0; attempt < FLEE_ATTEMPTS; attempt++) {
            double angle = ThreadLocalRandom.current().nextDouble(-Math.PI / 3, Math.PI / 3);
            Location destination = findPlaceToStand(animal.getLocation().add(away.clone().rotateAroundY(angle)));
            if (Objects.nonNull(destination) && pathfinder.moveTo(destination, pathSpeed)) {
                return;
            }
        }
    }

    /**
     * Finds a place to stand close to the height of a location, without loading any chunk.
     *
     * @param location The location.
     * @return The place, or null if there is none.
     */
    static Location findPlaceToStand(Location location) {
        if (!location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return null;
        }
        Block feet = location.getBlock().getRelative(BlockFace.UP, 3);
        for (int i = 0; i < 7; i++) {
            Block ground = feet.getRelative(BlockFace.DOWN);
            if (feet.isPassable() && !feet.isLiquid() && ground.isSolid()) {
                return feet.getLocation().add(0.5, 0, 0.5);
            }
            feet = ground;
        }
        return null;
    }

    /**
     * Checks whether an animal can come to a player.
     *
     * @param player The player.
     * @return True if the player is there and can be seen.
     */
    public static boolean isApproachable(Player player) {
        return player.isOnline() && !player.isDead() && player.getGameMode() != GameMode.SPECTATOR
                && !AranarthUtils.getPlayer(player.getUniqueId()).isVanished();
    }

    /**
     * Checks whether an animal can go after a player and hurt them.
     *
     * @param player The player.
     * @return True if the player is there and not in creative mode.
     */
    static boolean isVulnerable(Player player) {
        return isApproachable(player) && player.getGameMode() != GameMode.CREATIVE;
    }

    /**
     * Makes an animal walk to a random place nearby.
     *
     * @param animal The animal.
     * @param walkSpeed How fast it goes compared to walking.
     */
    static void walkSomewhere(Animals animal, double walkSpeed) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location destination = findPlaceToStand(animal.getLocation().add(random.nextDouble(-WANDER_DISTANCE, WANDER_DISTANCE), 0,
                random.nextDouble(-WANDER_DISTANCE, WANDER_DISTANCE)));
        if (Objects.nonNull(destination)) {
            animal.getPathfinder().moveTo(destination, walkSpeed);
        }
    }

    /**
     * Turns the whole body of an animal towards a yaw, which it only does by itself while it walks.
     *
     * @param animal The animal.
     * @param wantedYaw The yaw.
     * @param maxTurn The most degrees that it turns at once.
     */
    static void turnTowards(Animals animal, float wantedYaw, double maxTurn) {
        float bodyYaw = animal.getBodyYaw();
        double turn = Math.clamp(Location.normalizeYaw(wantedYaw - bodyYaw), -maxTurn, maxTurn);
        float yaw = Location.normalizeYaw(bodyYaw + (float) turn);
        animal.setBodyYaw(yaw);
        animal.setRotation(yaw, animal.getLocation().getPitch());
    }

    /**
     * Checks whether two entities are close to each other.
     *
     * @param first The first entity.
     * @param second The second entity.
     * @param distance The distance.
     * @return True if they are in the same world and closer than the distance.
     */
    public static boolean isWithin(Entity first, Entity second, double distance) {
        return first.getWorld().equals(second.getWorld()) && first.getLocation().distanceSquared(second.getLocation()) < distance * distance;
    }

    private static void spawnAroundPlayers() {
        boolean hasDartFrogs = DartFrogUtils.isAvailable();
        double multiplier = AranarthUtils.getMonth().getAnimalSpawnMultiplier();
        for (Player player : Bukkit.getOnlinePlayers()) {
            WildHabitat habitat = canAttractAnimals(player) ? findHabitat(player.getLocation()) : null;
            if (Objects.isNull(habitat)) {
                continue;
            }
            int maxNearby = getMaxNearby(habitat.getAnimalLimit(), multiplier);
            int groups = countNearby(player.getLocation()) < maxNearby / 2 ? FILL_GROUPS : 1;
            for (int i = 0; i < groups; i++) {
                spawnGroup(player, habitat, hasDartFrogs, maxNearby);
            }
        }
    }

    /**
     * Works out the most extra animals there can be around a player, which follows the seasons more gently than the
     * regular animals do, as these habitats are never empty.
     *
     * @param regularLimit The most animals in a regular month.
     * @param multiplier How many animals there are this month compared to a regular one.
     */
    static int getMaxNearby(int regularLimit, double multiplier) {
        double share = multiplier < 1
                ? 1 - (1 - LOWEST_SHARE) * (1 - multiplier) / (1 - LOWEST_MULTIPLIER)
                : 1 + (multiplier - 1) / (HIGHEST_MULTIPLIER - 1);
        return (int) Math.round(regularLimit * Math.clamp(share, LOWEST_SHARE, HIGHEST_SHARE));
    }

    private static boolean canAttractAnimals(Player player) {
        World world = player.getWorld();
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR || !AranarthUtils.isSurvivalWorld(world.getName())) {
            return false;
        }
        if (!Boolean.TRUE.equals(world.getGameRuleValue(GameRules.SPAWN_MOBS))) {
            return false;
        }
        return !AfkUtils.isAfk(AranarthUtils.getPlayer(player.getUniqueId()));
    }

    /**
     * Finds the habitat a player is in, or the river next to them, as those are too narrow to stand in most of the time.
     */
    private static WildHabitat findHabitat(Location location) {
        WildHabitat habitat = getHabitat(location);
        for (int offsetX = -RIVER_DISTANCE; offsetX <= RIVER_DISTANCE && Objects.isNull(habitat); offsetX += RIVER_DISTANCE / 2) {
            for (int offsetZ = -RIVER_DISTANCE; offsetZ <= RIVER_DISTANCE; offsetZ += RIVER_DISTANCE / 2) {
                if (getHabitat(location.clone().add(offsetX, 0, offsetZ)) == WildHabitat.RIVER) {
                    return WildHabitat.RIVER;
                }
            }
        }
        return habitat;
    }

    private static WildHabitat getHabitat(Location location) {
        return WildHabitat.of(location.getWorld().getBiome(location));
    }

    /**
     * Spawns a small group of one animal around the player, unless there are enough extra animals there already.
     */
    private static void spawnGroup(Player player, WildHabitat habitat, boolean hasDartFrogs, int maxNearby) {
        int room = maxNearby - countNearby(player.getLocation());
        if (room <= 0) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (habitat == WildHabitat.RIVER || habitat == WildHabitat.SWAMP && random.nextDouble() < SWAMP_TURTLE_DUCK_CHANCE) {
            spawnTurtleDucks(player, habitat, room);
            return;
        }
        if (habitat == WildHabitat.MEADOW) {
            spawnFlyingBoars(player, room);
            return;
        }
        World world = player.getWorld();
        Location center = findGroupLocation(player, (x, z) -> findGround(world, habitat, x, z), false);
        if (Objects.isNull(center)) {
            return;
        }

        CustomMobType customType = habitat == WildHabitat.JUNGLE ? rollCustomAnimal(center, hasDartFrogs) : null;
        if (customType == CustomMobType.TOUCAN) {
            spawnToucans(player, room);
            return;
        }
        EntityType type = Objects.isNull(customType) ? rollAnimal(habitat) : customType.getBaseType();
        int size = Math.min(room, customType == CustomMobType.TAPIR ? random.nextInt(1, 3) : rollGroupSize(type));
        boolean hasBaby = customType == CustomMobType.MONKEY && size > 1 && random.nextInt(MONKEY_BABY_CHANCE) == 0;
        if (hasBaby) {
            size = Math.min(room, size + 1);
        }
        for (int i = 0; i < size; i++) {
            Location location = i == 0 ? center : findGround(center.getWorld(), habitat,
                    center.getBlockX() + random.nextInt(-GROUP_SPREAD, GROUP_SPREAD + 1),
                    center.getBlockZ() + random.nextInt(-GROUP_SPREAD, GROUP_SPREAD + 1));
            if (Objects.isNull(location)) {
                continue;
            }
            // A natural spawn, so that everything that reacts to or blocks those does the same here
            if (Objects.nonNull(customType)) {
                CustomMobUtils.spawn(location, customType, CreatureSpawnEvent.SpawnReason.NATURAL, hasBaby && i == size - 1);
                continue;
            }
            location.getWorld().spawnEntity(location, type, CreatureSpawnEvent.SpawnReason.NATURAL, spawned -> makeWild((Animals) spawned));
        }
    }

    /**
     * Spawns a pair of Toucans in the trees around the player.
     */
    private static void spawnToucans(Player player, int room) {
        World world = player.getWorld();
        Location location = findGroupLocation(player, (x, z) -> findTreetop(world, x, z), false);
        if (Objects.isNull(location) || !(CustomMobUtils.spawn(location, CustomMobType.TOUCAN, CreatureSpawnEvent.SpawnReason.NATURAL) instanceof Parrot first)
                || room < 2) {
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location mateLocation = findTreetop(location.getWorld(), location.getBlockX() + random.nextInt(1, GROUP_SPREAD + 1),
                location.getBlockZ() + random.nextInt(-GROUP_SPREAD, GROUP_SPREAD + 1));
        if (CustomMobUtils.spawn(Objects.isNull(mateLocation) ? location : mateLocation, CustomMobType.TOUCAN,
                CreatureSpawnEvent.SpawnReason.NATURAL) instanceof Parrot second) {
            ToucanUtils.pair(first, second);
        }
    }

    /**
     * Spawns a mother with her ducklings on the water around the player, or a pair of adults.
     */
    private static void spawnTurtleDucks(Player player, WildHabitat habitat, int room) {
        World world = player.getWorld();
        Location center = findGroupLocation(player, (x, z) -> findWater(world, habitat, x, z), true);
        if (Objects.isNull(center)) {
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        boolean isFamily = random.nextDouble() < TURTLE_DUCK_FAMILY_CHANCE;
        int size = Math.min(room, isFamily ? random.nextInt(3, 5) : 2);
        for (int i = 0; i < size; i++) {
            Location beside = i == 0 ? center : findWater(world, habitat, center.getBlockX() + random.nextInt(-1, 2),
                    center.getBlockZ() + random.nextInt(-1, 2));
            Mob duck = CustomMobUtils.spawn(Objects.isNull(beside) ? center : beside, CustomMobType.TURTLE_DUCK,
                    CreatureSpawnEvent.SpawnReason.NATURAL, isFamily && i > 0);
            if (Objects.isNull(duck)) {
                // Ducklings never spawn without their mother
                return;
            }
        }
    }

    /**
     * Spawns a small family of Flying Boars around the player.
     */
    private static void spawnFlyingBoars(Player player, int room) {
        if (room < MIN_FLYING_BOARS) {
            return;
        }
        World world = player.getWorld();
        Location center = findGroupLocation(player, (x, z) -> findGround(world, WildHabitat.MEADOW, x, z), false);
        if (Objects.isNull(center)) {
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        int size = Math.min(room, random.nextInt(MIN_FLYING_BOARS, MAX_FLYING_BOARS + 1));
        boolean hasPiglet = random.nextDouble() < PIGLET_CHANCE;
        for (int i = 0; i < size; i++) {
            Location beside = i == 0 ? center : findGround(world, WildHabitat.MEADOW, center.getBlockX() + random.nextInt(-GROUP_SPREAD, GROUP_SPREAD + 1),
                    center.getBlockZ() + random.nextInt(-GROUP_SPREAD, GROUP_SPREAD + 1));
            Mob boar = CustomMobUtils.spawn(Objects.isNull(beside) ? center : beside, CustomMobType.FLYING_BOAR,
                    CreatureSpawnEvent.SpawnReason.NATURAL, hasPiglet && i == size - 1);
            if (Objects.isNull(boar)) {
                // A piglet never spawns without its family
                return;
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
        roll -= DART_FROG_CHANCE;
        if (roll >= TAPIR_CHANCE + TOUCAN_CHANCE + MONKEY_CHANCE || !CreatureBodyUtils.hasRoom(location, false)) {
            return null;
        }
        if (roll < TAPIR_CHANCE) {
            return CustomMobType.TAPIR;
        }
        return roll < TAPIR_CHANCE + TOUCAN_CHANCE ? CustomMobType.TOUCAN : CustomMobType.MONKEY;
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

    private static int rollGroupSize(EntityType type) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return switch (type) {
            case PANDA -> 1;
            case DONKEY -> random.nextInt(1, 3);
            case HORSE, LLAMA -> random.nextInt(2, 5);
            // Only Monkeys are foxes here
            case FOX -> random.nextInt(2, 4);
            default -> random.nextInt(1, 4);
        };
    }

    private static EntityType rollAnimal(WildHabitat habitat) {
        return switch (habitat) {
            case JUNGLE -> rollJungleAnimal();
            case SWAMP -> EntityType.FROG;
            case SAVANNA -> rollSavannaAnimal();
            case RIVER, MEADOW -> throw new IllegalArgumentException("No vanilla animal is added to this habitat");
        };
    }

    /**
     * Rolls one of the animals that vanilla barely spawns in savannas, as it fills them with farm animals already.
     */
    private static EntityType rollSavannaAnimal() {
        int roll = ThreadLocalRandom.current().nextInt(100);
        if (roll < 30) {
            return EntityType.HORSE;
        } else if (roll < 45) {
            return EntityType.DONKEY;
        } else if (roll < 65) {
            return EntityType.LLAMA;
        }
        return EntityType.ARMADILLO;
    }

    /**
     * Rolls one of the animals that live in jungles, about as often as vanilla picks them.
     */
    private static EntityType rollJungleAnimal() {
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
     * Finds a place around the player that no player is close to and that the player does not see.
     *
     * @param player The player.
     * @param columnFinder Finds the place in the column of an X and a Z, or null if there is none.
     * @param isOpen True if the habitat has hardly anything to hide behind, so that behind the player or far away is enough.
     * @return The location, or null if there is none.
     */
    private static Location findGroupLocation(Player player, BiFunction<Integer, Integer, Location> columnFinder, boolean isOpen) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location origin = player.getLocation();
        for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
            double angle = random.nextDouble(2 * Math.PI);
            double distance = random.nextDouble(MIN_SPAWN_DISTANCE, MAX_SPAWN_DISTANCE);
            int x = (int) Math.floor(origin.getX() + Math.cos(angle) * distance);
            int z = (int) Math.floor(origin.getZ() + Math.sin(angle) * distance);
            Location location = columnFinder.apply(x, z);
            if (Objects.nonNull(location) && !isPlayerWithin(location, MIN_SPAWN_DISTANCE)
                    && (isOpen && isInconspicuous(origin, location) || !player.hasLineOfSight(location.clone().add(0, 0.5, 0)))) {
                return location;
            }
        }
        return null;
    }

    /**
     * Checks whether a player would hardly notice an animal appearing, even with nothing in between.
     */
    private static boolean isInconspicuous(Location player, Location location) {
        Vector way = location.toVector().subtract(player.toVector());
        return way.length() >= FAR_DISTANCE || way.angle(player.getDirection()) > VIEW_ANGLE;
    }

    /**
     * Finds the ground of a column in a habitat where an animal may spawn, without loading any chunk.
     *
     * @return The location on top of the ground, or null if no animal may spawn there.
     */
    private static Location findGround(World world, WildHabitat habitat, int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        Block ground = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        Block feet = ground.getRelative(BlockFace.UP);
        Block head = feet.getRelative(BlockFace.UP);
        if (!habitat.getGround().contains(ground.getType()) || !feet.isPassable() || feet.isLiquid() || !head.isPassable() || head.isLiquid()) {
            return null;
        }

        Location location = feet.getLocation().add(0.5, 0, 0.5);
        return isSpawnAllowed(location, habitat) ? location : null;
    }

    /**
     * Finds the surface of the water in a column of a habitat where an animal may spawn, without loading any chunk.
     *
     * @return The location on the water, or null if no animal may spawn there.
     */
    private static Location findWater(World world, WildHabitat habitat, int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        Block water = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        Location location = water.getLocation().add(0.5, 0.7, 0.5);
        return TurtleDuckUtils.isOpenWater(water) && isSpawnAllowed(location, habitat) ? location : null;
    }

    /**
     * Finds the top of a jungle tree in a column where an animal may spawn, without loading any chunk.
     *
     * @return The location on top of the leaves, or null if no animal may spawn there.
     */
    private static Location findTreetop(World world, int x, int z) {
        Location location = ToucanUtils.findTreetop(world, x, z);
        return Objects.nonNull(location) && isSpawnAllowed(location, WildHabitat.JUNGLE) ? location : null;
    }

    private static boolean isSpawnAllowed(Location location, WildHabitat habitat) {
        return getHabitat(location) == habitat && !AranarthUtils.isProtectedSpawnLocation(location) && DominionUtils.isMobSpawningAllowed(location.getChunk());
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
     * Checks whether somebody named, leashed, fed, tamed or transported the animal, or keeps it a baby.
     */
    private static boolean isKept(Animals animal) {
        // A name tag makes the game keep the animal
        // Anybody can sit on a wild horse for a moment, so only taming one counts
        boolean isTransporting = !animal.getPassengers().isEmpty() && !(animal instanceof AbstractHorse);
        return !animal.getRemoveWhenFarAway() || animal.isLeashed() || animal.isLoveMode() || animal.getAgeLock() || animal.isInsideVehicle()
                || isTransporting || animal instanceof Tameable tameable && tameable.isTamed();
    }
}
