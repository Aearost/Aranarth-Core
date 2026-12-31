package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.objects.Dominion;
import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Frog;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Spider;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * Handles the custom mobs of Aranarth: turning natural spawns into them, their special moves and their extra drops.
 */
public class CustomMobUtils {

    /** Ticks after a mob appears in which the game may still add goals to it. */
    static final int GOAL_SETUP_TICKS = 40;
    /** The hearts or blocks of a health bar of mcMMO, with or without color codes. */
    private static final Pattern HEALTH_BAR = Pattern.compile("(?:\\u00A7.|[\\u2764\\u25A0])+");
    private static final int MONSTER_CHANCE = 30;
    /** The rank of an Esquire, from which a player can meet the monsters. */
    private static final int MIN_MONSTER_RANK = 1;
    /** The level of a Dominion from which its members can meet the monsters, no matter their own rank. */
    private static final int MIN_MONSTER_DOMINION_LEVEL = 2;
    /** The blocks around a new monster in which every player has to be ready for it, from where the game despawns monsters. */
    private static final double MONSTER_PLAYER_DISTANCE = 128;
    private static final long TICK_PERIOD = 10L;
    /** Out of how many ticks of this class a monster growls in one, which is about every 10 seconds. */
    private static final int IDLE_SOUND_CHANCE = 20;
    /** The blocks from which a Zombie notices players, which is the furthest that monsters may see by the doubling of their range. */
    private static final double MAX_DOUBLED_FOLLOW_RANGE = 35;
    /**
     * A block with two more layers of snow than the ground before it, the most there is in winter, is 1.25 blocks high. The
     * pathfinder gives up above 1.125 blocks otherwise. Walls and fences stay too high.
     */
    private static final double STEP_HEIGHT = 1.26;
    /**
     * The movement speeds, where a vanilla Zombie has 0.23, a Spider 0.3, a Skeleton 0.25 and a Creeper 0.25. The first two
     * are slightly slower than a walking player, who can outrun them but not stroll away.
     */
    private static final double HULKLING_SPEED = 0.29;
    private static final double JUGGERNAUT_SPEED = 0.29;
    private static final double BROODMOTHER_SPEED = 0.345;
    private static final double HUNTSMAN_SPEED = 0.29;
    /** The types that some saved monsters still have, without which a Huntsman would even stay invisible. */
    private static final Map<String, CustomMobType> OLD_TYPE_NAMES = Map.of("ALPHA_SKELETON", CustomMobType.HUNTSMAN,
            "ALPHA_CREEPER", CustomMobType.JUGGERNAUT, "ALPHA_ENDERMAN", CustomMobType.NIGHTSTALKER,
            "HULKING_ZOMBIE", CustomMobType.HULKLING);
    /**
     * Ticks between two hits of a Hulkling or a Nightstalker. Their vanilla mobs sometimes hit twice in a row, which would kill
     * at this strength.
     */
    private static final int HIT_COOLDOWN = 20;
    private static final int JUGGERNAUT_RADIUS = 4;
    /** How much harder the single arrows of a Huntsman hit than those of a Skeleton, which take about 4 hearts without armor on Hard. */
    private static final double HUNTSMAN_DAMAGE_MULTIPLIER = 4 / 3.0;
    /**
     * The same for the explosion of a Juggernaut, on top of its bigger radius. At 3 blocks it takes about 8 hearts from a player
     * in Netherite with Protection IV on Hard. A charged one is only as strong as any charged Creeper.
     */
    private static final double JUGGERNAUT_DAMAGE_MULTIPLIER = 1.4;
    /** The wild animals that wear a body of several pieces, of which there can only be so many. */
    private static final Set<CustomMobType> BODY_WEARERS = Set.of(CustomMobType.TAPIR, CustomMobType.TOUCAN, CustomMobType.MONKEY,
            CustomMobType.TURTLE_DUCK, CustomMobType.FLYING_BOAR);
    /** The radius of a charged Juggernaut, which the game doubles, so it ends up as strong as any charged Creeper. */
    private static final int CHARGED_JUGGERNAUT_RADIUS = 3;

    /** Loaded custom mob - the server tick from which it may use its special move again. */
    private static final Map<Mob, Integer> activeMobs = new HashMap<>();
    /** Mob UUID - the server tick from which it can hit again. */
    private static final Map<UUID, Integer> nextHitTicks = new HashMap<>();
    private static BukkitTask tickTask;

    /**
     * Picks up the custom mobs that are already loaded and starts the tick of their special moves.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        disable();
        for (World world : Bukkit.getWorlds()) {
            trackAll(world.getEntitiesByClass(Mob.class));
        }
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, CustomMobUtils::tick, TICK_PERIOD, TICK_PERIOD);
        TurtleDuckSwimUtils.initialize(plugin);
        FlyingBoarUtils.initialize(plugin);
    }

    /**
     * Stops the tick of the special moves. The mobs themselves stay in the world.
     */
    public static void disable() {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
            tickTask = null;
        }
        activeMobs.clear();
        nextHitTicks.clear();
        MonkeyUtils.disable();
        TurtleDuckUtils.disable();
        FlyingBoarUtils.disable();
        HulklingUtils.disable();
        JuggernautUtils.disable();
        NightstalkerUtils.disable();
    }

    /**
     * Takes everything out of a mob's behavior that a custom mob does not do.
     *
     * @param mob The mob.
     * @param keptGoals The goals that stay.
     */
    static <T extends Mob> void keepOnlyGoals(T mob, Set<GoalKey<?>> keptGoals) {
        for (Goal<T> goal : Bukkit.getMobGoals().getAllGoals(mob)) {
            if (!keptGoals.contains(goal.getKey())) {
                Bukkit.getMobGoals().removeGoal(mob, goal);
            }
        }
    }

    /**
     * Provides which custom mob the entity is.
     *
     * @param entity The entity.
     * @return The type of custom mob, or null if it is a regular entity.
     */
    public static CustomMobType getType(Entity entity) {
        String typeName = entity.getPersistentDataContainer().get(CustomKeys.CUSTOM_MOB_TYPE, PersistentDataType.STRING);
        if (Objects.isNull(typeName)) {
            return null;
        }
        if (OLD_TYPE_NAMES.containsKey(typeName)) {
            return OLD_TYPE_NAMES.get(typeName);
        }

        try {
            return CustomMobType.valueOf(typeName);
        } catch (IllegalArgumentException ignored) {
            // A type that no longer exists behaves as the mob it was built on
            return null;
        }
    }

    /**
     * Provides how many times the Hunter pay of its vanilla mob a mob is worth.
     *
     * @param entity The mob.
     * @return The multiplier, which is 1 for regular mobs.
     */
    public static double getHunterPayMultiplier(Entity entity) {
        CustomMobType type = getType(entity);
        return Objects.isNull(type) ? 1 : type.getHunterPayMultiplier();
    }

    /**
     * Checks whether an entity is the baby of a custom animal, which is worth nothing to somebody who kills it.
     *
     * @param entity The entity.
     * @return True if it is one.
     */
    public static boolean isBabyAnimal(Entity entity) {
        return entity instanceof Animals animal && !animal.isAdult() && Objects.nonNull(getType(animal));
    }

    /**
     * Turns a natural monster spawn into the custom version of that monster at a low chance, unless a new player is nearby. The mob keeps its place in
     * the mob cap, and spawners, eggs and other sources never count, so they cannot be used to farm custom mobs.
     *
     * @param e The event.
     */
    public static void handleSpawn(EntitySpawnEvent e) {
        if (e.isCancelled() || !(e instanceof CreatureSpawnEvent creatureSpawnEvent)
                || creatureSpawnEvent.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) {
            return;
        }
        if (!(e.getEntity() instanceof Mob mob) || !AranarthUtils.isSurvivalWorld(e.getLocation().getWorld().getName())) {
            return;
        }

        CustomMobType type = getMonsterFor(mob.getType());
        if (Objects.isNull(type) || ThreadLocalRandom.current().nextInt(MONSTER_CHANCE) != 0) {
            return;
        }
        if (mob instanceof Ageable ageable && !ageable.isAdult()) {
            return;
        }
        if (mob instanceof Creeper creeper && creeper.isPowered()) {
            return;
        }
        if (!hasSpace(mob, type.getScale()) || !areNearbyPlayersReady(e.getLocation())) {
            return;
        }

        apply(mob, type);
        if (type == CustomMobType.BROODMOTHER) {
            BroodmotherUtils.giveRider((Spider) mob);
        }
    }

    /**
     * Checks whether nobody near a place is too new for the monsters.
     */
    private static boolean areNearbyPlayersReady(Location location) {
        for (Player player : location.getNearbyPlayers(MONSTER_PLAYER_DISTANCE)) {
            if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
                continue;
            }
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
            int rank = Objects.isNull(aranarthPlayer) ? 0 : aranarthPlayer.getRank();
            if (!isReadyForMonsters(rank, Objects.isNull(dominion) ? 0 : dominion.getDominionLevel())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks whether a player got far enough to meet the monsters.
     *
     * @param rank The rank of the player.
     * @param dominionLevel The level of their Dominion, or 0 if they are in none.
     * @return True if either is high enough.
     */
    static boolean isReadyForMonsters(int rank, int dominionLevel) {
        return rank >= MIN_MONSTER_RANK || dominionLevel >= MIN_MONSTER_DOMINION_LEVEL;
    }

    /**
     * Spawns a custom mob.
     *
     * @param location The location.
     * @param type The type of custom mob.
     * @param reason The reason of the spawn, which decides what may block it.
     * @return The mob, or null if something blocked it.
     */
    public static Mob spawn(Location location, CustomMobType type, CreatureSpawnEvent.SpawnReason reason) {
        return spawn(location, type, reason, false);
    }

    /**
     * Spawns a custom mob of a certain age.
     *
     * @param location The location.
     * @param type The type of custom mob.
     * @param reason The reason of the spawn, which decides what may block it.
     * @param isBaby True for a baby, which grows up like any other.
     * @return The mob, or null if something blocked it.
     */
    public static Mob spawn(Location location, CustomMobType type, CreatureSpawnEvent.SpawnReason reason, boolean isBaby) {
        if (type == CustomMobType.DART_FROG && !DartFrogUtils.isAvailable()) {
            return null;
        }
        boolean isNatural = reason == CreatureSpawnEvent.SpawnReason.NATURAL;
        if (BODY_WEARERS.contains(type) && isNatural && !CreatureBodyUtils.hasRoom(location, false)) {
            return null;
        }

        Entity entity = location.getWorld().spawnEntity(location, type.getBaseType(), reason, spawned -> {
            if (spawned instanceof Ageable ageable) {
                if (isBaby) {
                    ageable.setBaby();
                } else {
                    ageable.setAdult();
                }
            }
            apply((Mob) spawned, type);
        });
        if (!entity.isValid()) {
            return null;
        }
        if (type == CustomMobType.BROODMOTHER) {
            BroodmotherUtils.giveRider((Spider) entity);
        }
        return (Mob) entity;
    }

    /**
     * Tracks the custom mobs among entities that were just loaded, so they can use their special moves.
     *
     * @param entities The entities.
     */
    public static void trackAll(Collection<? extends Entity> entities) {
        for (Entity entity : entities) {
            if (entity instanceof Mob mob && Objects.nonNull(getType(mob))) {
                activeMobs.putIfAbsent(mob, 0);
                removeOldName(mob);
                applyMovement(mob, getType(mob));
                if (mob instanceof Frog frog) {
                    DartFrogUtils.restoreColor(frog);
                } else if (getType(mob) == CustomMobType.TAPIR) {
                    TapirUtils.prepare((Pig) mob);
                } else if (getType(mob) == CustomMobType.TOUCAN) {
                    ToucanUtils.prepare((Parrot) mob);
                } else if (getType(mob) == CustomMobType.MONKEY) {
                    MonkeyUtils.prepare((Fox) mob);
                } else if (getType(mob) == CustomMobType.TURTLE_DUCK) {
                    TurtleDuckUtils.prepare((Chicken) mob);
                } else if (getType(mob) == CustomMobType.FLYING_BOAR) {
                    FlyingBoarUtils.prepare((Pig) mob);
                } else if (getType(mob) == CustomMobType.BROODMOTHER) {
                    BroodmotherUtils.prepare((Spider) mob);
                } else if (HulklingUtils.isHulkling(mob)) {
                    HulklingUtils.prepare((Zombie) mob);
                } else if (JuggernautUtils.isJuggernaut(mob)) {
                    JuggernautUtils.prepare((Creeper) mob);
                } else if (HuntsmanUtils.isHuntsman(mob)) {
                    HuntsmanUtils.prepare((Skeleton) mob);
                } else if (NightstalkerUtils.isNightstalker(mob)) {
                    NightstalkerUtils.updateBody((Enderman) mob);
                }
            }
        }
    }

    /**
     * Removes the name that every custom mob used to have, and leaves the names that players gave them.
     */
    private static void removeOldName(Mob mob) {
        if (Component.text(getType(mob).getDisplayName()).equals(mob.customName())) {
            mob.customName(null);
            mob.setCustomNameVisible(false);
        }
    }

    /**
     * Shows the name that a player gave a custom animal, which the client would hide with the mob under its body.
     *
     * @param mob The custom animal.
     */
    public static void showGivenName(Mob mob) {
        if (mob.isInvisible() && !mob.isCustomNameVisible() && Objects.nonNull(mob.customName())) {
            mob.setCustomNameVisible(true);
        }
    }

    /**
     * Provides the name of a custom mob in the death message of its victim, as the mob itself does not have that name.
     *
     * @param e The event.
     */
    public static void nameKillerInDeathMessage(PlayerDeathEvent e) {
        Entity killer = e.getDamageSource().getCausingEntity();
        if (Objects.isNull(killer) || !(e.deathMessage() instanceof TranslatableComponent message)) {
            return;
        }
        CustomMobType type = getType(killer);
        if (Objects.nonNull(type)) {
            e.deathMessage(nameKiller(message, killer.getType().translationKey(), type.getDisplayName()));
        }
    }

    /**
     * Replaces the name of a vanilla mob in a death message, or the health bar that mcMMO shows as its name after a hit.
     *
     * @param message The death message.
     * @param killerKey The translation key of the vanilla mob.
     * @param name The name of the custom mob.
     * @return The new death message. Names that players gave a mob stay.
     */
    static Component nameKiller(TranslatableComponent message, String killerKey, String name) {
        List<Component> arguments = new ArrayList<>();
        for (TranslationArgument argument : message.arguments()) {
            Component component = argument.asComponent();
            boolean isKiller = component instanceof TranslatableComponent killer && killer.key().equals(killerKey)
                    || HEALTH_BAR.matcher(PlainTextComponentSerializer.plainText().serialize(component)).matches();
            arguments.add(isKiller ? Component.text(name) : component);
        }
        return message.arguments(arguments);
    }

    /**
     * Stops a player from breeding, taming, poisoning or saddling a custom animal, as they only live in the wild.
     *
     * @param e The event.
     * @return True if the player was stopped.
     */
    public static boolean preventTaming(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Animals animal) || Objects.isNull(getType(animal))) {
            return false;
        }
        ItemStack item = e.getPlayer().getInventory().getItem(e.getHand());
        // Parrots have no breeding food, but seeds tame them and cookies kill them
        boolean isParrotFood = animal instanceof Parrot
                && (Tag.ITEMS_PARROT_FOOD.isTagged(item.getType()) || Tag.ITEMS_PARROT_POISONOUS_FOOD.isTagged(item.getType()));
        if (!animal.isBreedItem(item) && !isParrotFood && item.getType() != Material.SADDLE) {
            return false;
        }
        e.setCancelled(true);
        return true;
    }

    /**
     * Changes the drops of a custom mob where it has its own, and releases the brood of a Broodmother.
     *
     * @param e The event.
     */
    public static void handleDeath(EntityDeathEvent e) {
        CustomMobType type = getType(e.getEntity());
        if (type == CustomMobType.TURTLE_DUCK) {
            TurtleDuckUtils.handleDeath(e);
            return;
        }
        if (type == CustomMobType.FLYING_BOAR) {
            FlyingBoarUtils.handleDeath(e);
            return;
        }
        if (Objects.isNull(type) || !type.isMonster()) {
            return;
        }

        if (type == CustomMobType.BROODMOTHER) {
            BroodmotherUtils.releaseBrood(e.getEntity());
            // Her rider fights on, instead of sitting on her until she is gone
            e.getEntity().eject();
        } else if (type == CustomMobType.HUNTSMAN) {
            // Falls off what it rode
            e.getEntity().leaveVehicle();
        }
        if (Objects.isNull(e.getEntity().getKiller())) {
            return;
        }

        e.setDroppedExp(e.getDroppedExp() * 3);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<ItemStack> drops = e.getDrops();
        switch (type) {
            case HULKLING -> {
                drops.add(new ItemStack(Material.ROTTEN_FLESH, random.nextInt(1, 4)));
                if (random.nextInt(3) == 0) {
                    drops.add(new ItemStack(Material.IRON_INGOT, random.nextInt(1, 3)));
                }
            }
            case BROODMOTHER -> {
                drops.add(new ItemStack(Material.STRING, random.nextInt(2, 5)));
                drops.add(new ItemStack(Material.COBWEB, 1));
            }
            case JUGGERNAUT -> drops.add(new ItemStack(Material.GUNPOWDER, random.nextInt(2, 5)));
            case NIGHTSTALKER -> drops.add(new ItemStack(Material.ENDER_PEARL, random.nextInt(1, 3)));
            case HUNTSMAN -> {
                drops.add(new ItemStack(Material.BONE, random.nextInt(1, 4)));
                drops.add(new ItemStack(Material.ARROW, random.nextInt(4, 9)));
            }
        }
    }

    private static CustomMobType getMonsterFor(EntityType entityType) {
        for (CustomMobType type : CustomMobType.values()) {
            if (type.isMonster() && type.getBaseType() == entityType) {
                return type;
            }
        }
        return null;
    }

    /**
     * Checks that a mob still fits where it stands once it has grown, as it would suffocate otherwise.
     */
    private static boolean hasSpace(Mob mob, double scale) {
        double halfWidth = mob.getWidth() * scale / 2;
        Location location = mob.getLocation();
        // Slightly above the ground, so the block below does not count
        BoundingBox box = new BoundingBox(location.getX() - halfWidth, location.getY() + 0.1, location.getZ() - halfWidth,
                location.getX() + halfWidth, location.getY() + mob.getHeight() * scale, location.getZ() + halfWidth);
        return !mob.getWorld().hasCollisionsIn(box);
    }

    /**
     * Turns a mob into a custom one.
     *
     * @param mob The mob, which has to be the vanilla mob that the custom one is built on.
     * @param type The type of custom mob.
     */
    static void apply(Mob mob, CustomMobType type) {
        mob.getPersistentDataContainer().set(CustomKeys.CUSTOM_MOB_TYPE, PersistentDataType.STRING, type.name());
        setBase(mob, Attribute.SCALE, type.getScale());
        setBase(mob, Attribute.MAX_HEALTH, type.getHealth());
        mob.setHealth(type.getHealth());
        if (type.getAttackDamage() > 0) {
            setBase(mob, Attribute.ATTACK_DAMAGE, type.getAttackDamage());
        }

        if (type.isMonster()) {
            doubleFollowRange(mob);
        }
        applyMovement(mob, type);
        if (type == CustomMobType.HULKLING) {
            setBase(mob, Attribute.KNOCKBACK_RESISTANCE, 0.8);
            HulklingUtils.prepare((Zombie) mob);
        } else if (mob instanceof Creeper creeper) {
            setBase(mob, Attribute.KNOCKBACK_RESISTANCE, 0.5);
            creeper.setMaxFuseTicks(40);
            creeper.setExplosionRadius(JUGGERNAUT_RADIUS);
            JuggernautUtils.prepare(creeper);
        } else if (mob instanceof Frog frog) {
            DartFrogUtils.applyRandomColor(frog);
        } else if (type == CustomMobType.TAPIR) {
            TapirUtils.prepare((Pig) mob);
        } else if (type == CustomMobType.TOUCAN) {
            ToucanUtils.applyRandomColor((Parrot) mob);
            ToucanUtils.prepare((Parrot) mob);
        } else if (type == CustomMobType.MONKEY) {
            MonkeyUtils.prepare((Fox) mob);
        } else if (type == CustomMobType.TURTLE_DUCK) {
            TurtleDuckUtils.prepare((Chicken) mob);
        } else if (type == CustomMobType.FLYING_BOAR) {
            FlyingBoarUtils.prepare((Pig) mob);
        } else if (type == CustomMobType.BROODMOTHER) {
            setBase(mob, Attribute.MOVEMENT_SPEED, BROODMOTHER_SPEED);
            BroodmotherUtils.prepare((Spider) mob);
        } else if (type == CustomMobType.HUNTSMAN) {
            setBase(mob, Attribute.MOVEMENT_SPEED, HUNTSMAN_SPEED);
            HuntsmanUtils.prepare((Skeleton) mob);
        } else if (type == CustomMobType.NIGHTSTALKER) {
            NightstalkerUtils.updateBody((Enderman) mob);
        }
        if (mob instanceof Animals animal) {
            WildAnimalUtils.makeWild(animal);
        }
        activeMobs.put(mob, 0);
    }

    /**
     * Lets a monster notice players from twice as far, up to the range of a Zombie. One that already sees further, like an
     * Enderman, keeps its range.
     */
    private static void doubleFollowRange(Mob mob) {
        AttributeInstance range = mob.getAttribute(Attribute.FOLLOW_RANGE);
        if (Objects.nonNull(range) && range.getBaseValue() < MAX_DOUBLED_FOLLOW_RANGE) {
            range.setBaseValue(Math.min(range.getBaseValue() * 2, MAX_DOUBLED_FOLLOW_RANGE));
        }
    }

    /**
     * Lets a mob step onto hills with snow on them, gives a Hulkling and a Juggernaut their speed and the latter its size, and
     * gives a Nightstalker its strength. Mobs from before any of these still have to get it.
     */
    private static void applyMovement(Mob mob, CustomMobType type) {
        setBase(mob, Attribute.STEP_HEIGHT, STEP_HEIGHT);
        if (type == CustomMobType.HULKLING) {
            setBase(mob, Attribute.MOVEMENT_SPEED, HULKLING_SPEED);
        } else if (type == CustomMobType.JUGGERNAUT) {
            setBase(mob, Attribute.MOVEMENT_SPEED, JUGGERNAUT_SPEED);
            setBase(mob, Attribute.SCALE, type.getScale());
        } else if (type == CustomMobType.NIGHTSTALKER) {
            setBase(mob, Attribute.MAX_HEALTH, type.getHealth());
            setBase(mob, Attribute.ATTACK_DAMAGE, type.getAttackDamage());
        }
    }

    private static void setBase(Mob mob, Attribute attribute, double value) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (Objects.nonNull(instance)) {
            instance.setBaseValue(value);
        }
    }

    /**
     * Lets every custom mob in a fight use its special move, and forgets the ones that died or unloaded.
     */
    private static void tick() {
        int now = Bukkit.getCurrentTick();
        Iterator<Map.Entry<Mob, Integer>> iterator = activeMobs.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Mob, Integer> entry = iterator.next();
            Mob mob = entry.getKey();
            CustomMobType type = getType(mob);
            if (!mob.isValid() || Objects.isNull(type)) {
                iterator.remove();
                nextHitTicks.remove(mob.getUniqueId());
                if (mob instanceof Fox fox) {
                    MonkeyUtils.forget(fox);
                } else if (mob instanceof Chicken chicken) {
                    TurtleDuckUtils.forget(chicken);
                } else if (type == CustomMobType.FLYING_BOAR) {
                    FlyingBoarUtils.forget((Pig) mob);
                } else if (type == CustomMobType.HULKLING) {
                    HulklingUtils.forget((Zombie) mob);
                } else if (mob instanceof Creeper creeper) {
                    JuggernautUtils.forget(creeper);
                } else if (mob instanceof Enderman enderman) {
                    NightstalkerUtils.forget(enderman);
                }
                continue;
            }

            if (mob instanceof Frog frog) {
                DartFrogUtils.poisonTouchingPlayers(frog);
                continue;
            }
            if (type == CustomMobType.TAPIR) {
                entry.setValue(TapirUtils.tick((Pig) mob, entry.getValue()));
                continue;
            }
            if (type == CustomMobType.TOUCAN) {
                ToucanUtils.tick((Parrot) mob);
                continue;
            }
            if (type == CustomMobType.MONKEY) {
                MonkeyUtils.tick((Fox) mob);
                continue;
            }
            if (type == CustomMobType.TURTLE_DUCK) {
                TurtleDuckUtils.tick((Chicken) mob);
                continue;
            }
            if (type == CustomMobType.FLYING_BOAR) {
                FlyingBoarUtils.tick((Pig) mob);
                continue;
            }
            if (type == CustomMobType.BROODMOTHER) {
                BroodmotherUtils.updateBody((Spider) mob);
                BroodmotherUtils.shareTarget((Spider) mob);
                playIdleSound(mob, Sound.ENTITY_SPIDER_AMBIENT, 0.5F);
                showGivenName(mob);
            } else if (type == CustomMobType.HULKLING) {
                HulklingUtils.updateBody((Zombie) mob);
                HulklingUtils.preventDrowning((Zombie) mob);
                playIdleSound(mob, Sound.ENTITY_RAVAGER_AMBIENT, 0.7F);
                showGivenName(mob);
            } else if (mob instanceof Creeper creeper) {
                if (creeper.isPowered() && creeper.getExplosionRadius() > CHARGED_JUGGERNAUT_RADIUS) {
                    creeper.setExplosionRadius(CHARGED_JUGGERNAUT_RADIUS);
                }
                JuggernautUtils.updateBody(creeper);
                playIdleSound(mob, Sound.ENTITY_HOGLIN_AMBIENT, 0.5F);
                showGivenName(mob);
            } else if (HuntsmanUtils.isHuntsman(mob)) {
                HuntsmanUtils.updateBody((Skeleton) mob);
                showGivenName(mob);
            } else if (mob instanceof Enderman enderman) {
                NightstalkerUtils.updateBody(enderman);
                NightstalkerUtils.tick(enderman);
                playIdleSound(mob, Sound.ENTITY_ENDERMAN_AMBIENT, 0.5F);
                showGivenName(mob);
            }
            if (now < entry.getValue()) {
                continue;
            }

            LivingEntity target = mob.getTarget();
            if (!isValidTarget(mob, target)) {
                continue;
            }
            int cooldown = useSpecialMove(mob, type, target);
            if (cooldown > 0) {
                entry.setValue(now + cooldown);
            }
        }
    }

    /**
     * Checks whether a mob can see its target, and whether that target can be attacked.
     *
     * @param mob The mob.
     * @param target Its target, or null if it has none.
     * @return True if it can use a move against it.
     */
    static boolean isValidTarget(Mob mob, LivingEntity target) {
        if (Objects.isNull(target) || !target.isValid() || !target.getWorld().equals(mob.getWorld())) {
            return false;
        }
        if (target instanceof Player player && player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
            return false;
        }
        return mob.hasLineOfSight(target);
    }

    /**
     * Uses the special move of a mob if its target is in range for it.
     *
     * @return The ticks until the next move, or 0 if the move was not used.
     */
    private static int useSpecialMove(Mob mob, CustomMobType type, LivingEntity target) {
        return switch (type) {
            case HULKLING -> HulklingUtils.useSpecialMove((Zombie) mob, target);
            case BROODMOTHER -> BroodmotherUtils.useSpecialMove((Spider) mob, target);
            case NIGHTSTALKER -> NightstalkerUtils.useSpecialMove((Enderman) mob, target);
            // One that froze into a Stray only has its bow left
            case HUNTSMAN -> mob instanceof Skeleton skeleton ? HuntsmanUtils.useSpecialMove(skeleton, target) : 0;
            case JUGGERNAUT -> JuggernautUtils.useSpecialMove((Creeper) mob, target);
            case DART_FROG, TAPIR, TOUCAN, MONKEY, TURTLE_DUCK, FLYING_BOAR -> 0;
        };
    }

    /**
     * Lets a monster growl now and then, on top of the sounds of its vanilla mob.
     */
    private static void playIdleSound(Mob mob, Sound sound, float pitch) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextInt(IDLE_SOUND_CHANCE) == 0) {
            playSound(mob.getLocation(), sound, 0.7F, pitch * random.nextFloat(0.9F, 1.1F));
        }
    }

    /**
     * Plays a sound of a custom mob to everyone in earshot, at their Custom Mobs volume from {@code /sounds}.
     *
     * @param at Where the sound plays.
     * @param sound The sound.
     * @param volume The volume before the players' own setting.
     * @param pitch The pitch.
     */
    public static void playSound(Location at, Sound sound, float volume, float pitch) {
        SoundUtils.playNearbySound(at, sound, volume, pitch, AranarthPlayer::getCustomMobSoundVolume);
    }

    /**
     * Stops a Hulkling or a Nightstalker from hitting again before it could swing its arm once more. A ground slam always
     * counts.
     *
     * @param e The event.
     */
    public static void preventRapidHit(EntityDamageByEntityEvent e) {
        Entity damager = e.getDamager();
        if (!HulklingUtils.isHulkling(damager) && !NightstalkerUtils.isNightstalker(damager) || HulklingUtils.isLanding(damager)) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (now < nextHitTicks.getOrDefault(damager.getUniqueId(), 0)) {
            e.setCancelled(true);
            return;
        }
        nextHitTicks.put(damager.getUniqueId(), now + HIT_COOLDOWN);
    }

    /**
     * Checks whether a mob has a target that is close enough.
     *
     * @param entity The mob.
     * @param distance The distance in blocks.
     * @return True if its target is within that distance.
     */
    public static boolean isTargetWithin(LivingEntity entity, double distance) {
        LivingEntity target = entity instanceof Mob mob ? mob.getTarget() : null;
        return Objects.nonNull(target) && target.getWorld().equals(entity.getWorld())
                && target.getLocation().distanceSquared(entity.getLocation()) < distance * distance;
    }

    /**
     * Strengthens the single arrows of a Huntsman and the explosion of a Juggernaut, which do not follow the attack
     * damage of the mob. The spikes of a Juggernaut have a damage of their own.
     *
     * @param e The event.
     */
    public static void strengthenHit(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof AbstractArrow arrow && arrow.getShooter() instanceof Skeleton skeleton
                && getType(skeleton) == CustomMobType.HUNTSMAN && !arrow.getPersistentDataContainer().has(CustomKeys.VOLLEY_ARROW)) {
            e.setDamage(e.getDamage() * HUNTSMAN_DAMAGE_MULTIPLIER);
        } else if (e.getDamager() instanceof Creeper creeper && getType(creeper) == CustomMobType.JUGGERNAUT
                && !creeper.isPowered() && !JuggernautUtils.isBursting(creeper)) {
            e.setDamage(e.getDamage() * JUGGERNAUT_DAMAGE_MULTIPLIER);
        }
    }

    /**
     * Provides the direction from one place to another, without going up or down.
     *
     * @param from The first place.
     * @param to The second place.
     * @return The direction with a length of 1, or of 0 if one is right above the other.
     */
    static Vector getFlatDirection(Location from, Location to) {
        Vector direction = to.toVector().subtract(from.toVector()).setY(0);
        return direction.lengthSquared() == 0 ? direction : direction.normalize();
    }
}
