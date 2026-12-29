package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.items.produce.FruitSapling;
import com.aearost.aranarthcore.objects.TapirBody;
import com.aearost.aranarthcore.trees.CustomTrees.Variant;
import com.destroystokyo.paper.entity.Pathfinder;
import com.destroystokyo.paper.entity.ai.VanillaGoal;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the Tapirs: their body, their shyness and the things they dig up.
 */
public class TapirUtils {

    /** The name of the pig variant with the see-through skin, which is saved with every Tapir in the world. */
    public static final String VARIANT_NAME = "tapir";

    private static final double SHY_DISTANCE = 6;
    private static final double SHY_DISTANCE_SNEAKING = 3;
    /** How far a Tapir walks away from a player, and how close to the player it may end up at least. */
    private static final double FLEE_DISTANCE = 10;
    private static final double SAFE_DISTANCE = 8;
    private static final double FLEE_SPEED = 1.15;
    private static final int FLEE_ATTEMPTS = 6;

    private static final int MIN_DIG_WAIT = 1200; // ticks
    private static final int MAX_DIG_WAIT = 3600; // ticks
    private static final int DIG_DURATION = 60; // ticks
    private static final int DIG_STEP = 5; // ticks
    /** How close a player who is not AFK has to be for a Tapir to dig. */
    private static final double DIG_PLAYER_DISTANCE = 24;
    private static final double FIND_CHANCE = 0.25;
    /** Blocks between the middle of a Tapir and the tip of its trunk. */
    private static final double TRUNK_REACH = 1.3;
    private static final Set<Material> DIGGABLE = Set.of(Material.GRASS_BLOCK, Material.PODZOL, Material.DIRT, Material.COARSE_DIRT,
            Material.ROOTED_DIRT);

    /**
     * Gets a pig that just spawned or loaded ready to be a Tapir.
     *
     * @param pig The pig.
     */
    public static void prepare(Pig pig) {
        // A shy animal does not follow players who hold food, and wild animals cannot be bred
        Bukkit.getMobGoals().removeGoal(pig, VanillaGoal.TEMPT);
        Bukkit.getMobGoals().removeGoal(pig, VanillaGoal.BREED);
        updateBody(pig);
    }

    /**
     * Hides a pig under its Tapir body with the see-through skin. The server only knows that skin once it restarted with
     * the datapack, so the pig is made invisible until then.
     *
     * @param pig The pig.
     */
    public static void hidePig(Pig pig) {
        Pig.Variant variant = getVariant();
        if (Objects.nonNull(variant)) {
            pig.setVariant(variant);
        }
        pig.setInvisible(Objects.isNull(variant));
    }

    /**
     * Makes a Tapir without a body look like a regular pig.
     *
     * @param pig The pig.
     */
    public static void showPig(Pig pig) {
        pig.setInvisible(false);
        if (pig.getVariant().equals(getVariant())) {
            pig.setVariant(Pig.Variant.WARM);
        }
    }

    private static Pig.Variant getVariant() {
        NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), VARIANT_NAME);
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.PIG_VARIANT).get(key);
    }

    /**
     * Lets a Tapir run away, dig or do whatever else it is up to.
     *
     * @param pig The Tapir.
     * @param nextDigTick The server tick from which it may dig again, or 0 if that was not decided yet.
     * @return The new server tick from which it may dig again.
     */
    public static int tick(Pig pig, int nextDigTick) {
        updateBody(pig);
        removeSaddle(pig);
        showGivenName(pig);
        if (flee(pig)) {
            return nextDigTick;
        }

        int now = Bukkit.getCurrentTick();
        if (nextDigTick == 0) {
            return now + rollDigWait();
        }
        if (now < nextDigTick || !canDig(pig)) {
            return nextDigTick;
        }
        startDigging(pig);
        return now + DIG_DURATION + rollDigWait();
    }

    /**
     * Gives the Tapir its body, or leaves it looking like a pig for as long as there are too many bodies around.
     */
    private static void updateBody(Pig pig) {
        if (Objects.nonNull(CreatureBodyUtils.getBody(pig))) {
            return;
        }
        if (CreatureBodyUtils.hasRoom(pig.getLocation())) {
            CreatureBodyUtils.attach(new TapirBody(pig));
        } else {
            // It may have been saved while it wore its body
            showPig(pig);
        }
    }

    /**
     * Drops a saddle that a dispenser put on the Tapir.
     */
    private static void removeSaddle(Pig pig) {
        if (pig.hasSaddle()) {
            pig.setSaddle(false);
            pig.getWorld().dropItemNaturally(pig.getLocation(), new ItemStack(Material.SADDLE));
        }
    }

    /**
     * Shows the name that a player gave the Tapir, which the client would hide with the pig.
     */
    private static void showGivenName(Pig pig) {
        if (pig.isInvisible() && !pig.isCustomNameVisible() && Objects.nonNull(pig.customName())
                && !Component.text(CustomMobType.TAPIR.getDisplayName()).equals(pig.customName())) {
            pig.setCustomNameVisible(true);
        }
    }

    /**
     * Makes the Tapir walk away from a player who is too close.
     *
     * @return True if a player is too close.
     */
    private static boolean flee(Pig pig) {
        Player player = findScaryPlayer(pig);
        if (Objects.isNull(player)) {
            return false;
        }

        Pathfinder pathfinder = pig.getPathfinder();
        Pathfinder.PathResult path = pathfinder.getCurrentPath();
        Location goal = Objects.isNull(path) ? null : path.getFinalPoint();
        if (Objects.nonNull(goal) && goal.distanceSquared(player.getLocation()) > SAFE_DISTANCE * SAFE_DISTANCE) {
            return true;
        }

        Vector away = pig.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 0.01) {
            away = player.getLocation().getDirection().setY(0).add(new Vector(0.01, 0, 0));
        }
        away.normalize().multiply(FLEE_DISTANCE);
        for (int attempt = 0; attempt < FLEE_ATTEMPTS; attempt++) {
            double angle = ThreadLocalRandom.current().nextDouble(-Math.PI / 3, Math.PI / 3);
            Location destination = findGround(pig.getLocation().add(away.clone().rotateAroundY(angle)));
            if (Objects.nonNull(destination) && pathfinder.moveTo(destination, FLEE_SPEED)) {
                break;
            }
        }
        return true;
    }

    /**
     * Finds a player who is close enough to scare the Tapir. One that somebody keeps is used to people.
     *
     * @return The player, or null if there is none.
     */
    private static Player findScaryPlayer(Pig pig) {
        if (!isFree(pig)) {
            return null;
        }
        for (Player player : pig.getTrackedBy()) {
            double distance = player.isSneaking() ? SHY_DISTANCE_SNEAKING : SHY_DISTANCE;
            if (player.getGameMode() != GameMode.SPECTATOR && isWithin(player, pig, distance)
                    && !AranarthUtils.getPlayer(player.getUniqueId()).isVanished()) {
                return player;
            }
        }
        return null;
    }

    /**
     * Finds a place to stand close to the height of a location, without loading any chunk.
     *
     * @return The place, or null if there is none.
     */
    private static Location findGround(Location location) {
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

    private static int rollDigWait() {
        return ThreadLocalRandom.current().nextInt(MIN_DIG_WAIT, MAX_DIG_WAIT + 1);
    }

    private static boolean canDig(Pig pig) {
        return pig.isOnGround() && !pig.isInsideVehicle() && DIGGABLE.contains(getGround(pig).getType()) && hasActivePlayer(pig);
    }

    private static Block getGround(Pig pig) {
        // Slightly below the feet, as some ground is lower than a full block
        return pig.getLocation().subtract(0, 0.2, 0).getBlock();
    }

    private static boolean hasActivePlayer(Pig pig) {
        for (Player player : pig.getTrackedBy()) {
            if (player.getGameMode() != GameMode.SPECTATOR && isWithin(player, pig, DIG_PLAYER_DISTANCE)
                    && !AfkUtils.isAfk(AranarthUtils.getPlayer(player.getUniqueId()))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWithin(Player player, Pig pig, double distance) {
        return player.getWorld().equals(pig.getWorld()) && player.getLocation().distanceSquared(pig.getLocation()) < distance * distance;
    }

    /**
     * Checks whether nobody keeps the Tapir.
     */
    private static boolean isFree(Pig pig) {
        return WildAnimalUtils.isWild(pig) && !pig.isLeashed() && !pig.isInsideVehicle();
    }

    /**
     * Lets the Tapir sniff and dig for a moment, which it stops when it gets hurt, scared or moved. No blocks change.
     */
    private static void startDigging(Pig pig) {
        Location start = pig.getLocation();
        double health = pig.getHealth();
        setDigging(pig, true);
        new BukkitRunnable() {
            private int ticks;

            @Override
            public void run() {
                ticks += DIG_STEP;
                if (!pig.isValid() || !pig.getWorld().equals(start.getWorld()) || pig.getHealth() < health || !canDig(pig)
                        || pig.getLocation().distanceSquared(start) > 0.5 || Objects.nonNull(findScaryPlayer(pig))) {
                    setDigging(pig, false);
                    cancel();
                    return;
                }

                pig.getPathfinder().stopPathfinding();
                Location trunk = getTrunkLocation(pig);
                Block ground = getGround(pig);
                pig.getWorld().spawnParticle(Particle.BLOCK, trunk, 6, 0.15, 0.05, 0.15, ground.getBlockData());
                pig.getWorld().playSound(trunk, ground.getBlockSoundGroup().getHitSound(), 0.4F, 0.9F);
                if (ticks < DIG_DURATION) {
                    return;
                }

                setDigging(pig, false);
                cancel();
                if (isFree(pig) && ThreadLocalRandom.current().nextDouble() < FIND_CHANCE) {
                    pig.getWorld().dropItemNaturally(trunk, rollFind());
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), DIG_STEP, DIG_STEP);
    }

    private static void setDigging(Pig pig, boolean isDigging) {
        if (CreatureBodyUtils.getBody(pig) instanceof TapirBody body) {
            body.setDigging(isDigging);
        }
    }

    /**
     * Provides where the tip of the trunk touches the ground, or the middle of the Tapir if its trunk is in a wall.
     */
    private static Location getTrunkLocation(Pig pig) {
        Location location = pig.getLocation().add(0, 0.1, 0);
        double yaw = Math.toRadians(pig.getBodyYaw());
        Location trunk = location.clone().add(-Math.sin(yaw) * TRUNK_REACH, 0, Math.cos(yaw) * TRUNK_REACH);
        return trunk.getBlock().isPassable() ? trunk : location;
    }

    /**
     * Rolls what the Tapir digs up: mostly seeds, sometimes a sapling. The rare trees are left out, as their fruit has
     * to be found where they grow.
     */
    private static ItemStack rollFind() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int roll = random.nextInt(100);
        if (roll < 30) {
            return new ItemStack(Material.WHEAT_SEEDS);
        } else if (roll < 48) {
            return new ItemStack(Material.MELON_SEEDS);
        } else if (roll < 66) {
            return new ItemStack(Material.PUMPKIN_SEEDS);
        } else if (roll < 84) {
            return new ItemStack(Material.COCOA_BEANS);
        } else if (roll < 92) {
            return new ItemStack(Material.JUNGLE_SAPLING);
        }
        List<Variant> fruitTrees = Variant.fruit();
        return new FruitSapling(fruitTrees.get(random.nextInt(fruitTrees.size()))).getItem();
    }
}
