package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.DrinkwareType;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.items.Drinkware;
import com.aearost.aranarthcore.items.brew.BrewRecipe;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.LockedContainer;
import com.destroystokyo.paper.entity.ai.VanillaGoal;
import com.dre.brewery.api.BreweryApi;
import com.dre.brewery.recipe.BRecipe;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Illusioner;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Raider;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.OminousBottleMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles Illager Onslaughts: once three to five captains of pillager patrols sent after a Dominion have died, the
 * next patrol is replaced by waves of illagers that the Dominion's members must fight off. A win counts towards the Blue Spirit Mask and pays out
 * rewards scaled by the Dominion's level, while a loss costs the Dominion part of its balance.
 */
public class IllagerOnslaughtUtils {

    private static final int MIN_PATROLS = 3;
    private static final int MAX_PATROLS = 5;
    private static final int PLAYER_SEARCH_RADIUS = 64;
    private static final int ORIGIN_DISTANCE = 40;
    private static final int MIN_ORIGIN_DISTANCE = 24;
    private static final int ORIGIN_ATTEMPTS = 32;
    private static final int SPAWN_ATTEMPTS = 6;
    private static final int SPAWN_SPREAD = 6;
    /** Mobs per wave for each online member and each Dominion level, so one member of a level 5 Dominion faces 50. */
    private static final int MOBS_PER_MEMBER_LEVEL = 10;
    private static final int MAX_MOBS_PER_WAVE = 120;
    /** Waves on top of the Dominion's level, so a level 1 Dominion faces 3 and a level 5 Dominion faces 7. */
    private static final int EXTRA_WAVES = 2;
    private static final int SPAWNS_PER_STEP = 8;
    private static final long STEP_TICKS = 10L;
    private static final int WAVE_TIMEOUT_TICKS = 7200; // 6 minutes
    private static final int BREAK_TICKS = 200; // 10 seconds
    private static final int NO_MEMBER_TIMEOUT_TICKS = 1200; // 1 minute
    private static final int GLOW_THRESHOLD = 5;
    private static final double BALANCE_LOSS_RATIO = 0.1;
    private static final double MAX_BALANCE_LOSS = 500000;
    /** Money added to the Dominion's balance, by Dominion level from 1 to 5. */
    private static final List<Integer> DOMINION_REWARDS = List.of(25000, 50000, 100000, 250000, 1000000);
    /** Money each defender earns, by Dominion level from 1 to 5. */
    private static final List<Integer> DEFENDER_REWARDS = List.of(5000, 10000, 25000, 50000, 100000);
    private static final int HERO_DURATION_TICKS = 48000; // 40 minutes, as a vanilla raid win
    /** Share of a defender's money that a helper from an allied or truced Dominion earns. */
    private static final double HELPER_REWARD_RATIO = 0.66;
    /** Random ore clusters in the spoils for each Dominion level. */
    private static final int CLUSTERS_PER_LEVEL = 2;
    /** Diamonds and emeralds each at the max Dominion level, as one stack unless the roll turns them into blocks. */
    private static final int MAX_GEMS = 64;
    private static final int MAX_GEM_BLOCKS = 16;
    /** Chance for each Dominion level that a gem comes as blocks, so 20% at the max level. */
    private static final double GEM_BLOCK_CHANCE_PER_LEVEL = 0.04;
    /** Chance for each Dominion level that the netherite comes as a whole block, so 10% at the max level. */
    private static final double NETHERITE_BLOCK_CHANCE_PER_LEVEL = 0.02;
    /** Totems and Enchanted Golden Apples each for every defender at the max Dominion level. */
    private static final int PER_DEFENDER_AT_MAX = 2;
    /** Chance at the max Dominion level that one over-leveled book is two levels past the vanilla maximum. */
    private static final double PLUS_TWO_BOOK_CHANCE = 0.25;
    private static final int MAX_OMINOUS_BOTTLES = 3;
    private static final int MAX_DRINKS = 3;
    private static final int BREW_QUALITY = 10;
    /** Trims that are hard to come by, offered as spoils. */
    private static final List<Material> RARE_TRIMS = List.of(Material.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE,
            Material.WARD_ARMOR_TRIM_SMITHING_TEMPLATE, Material.EYE_ARMOR_TRIM_SMITHING_TEMPLATE, Material.VEX_ARMOR_TRIM_SMITHING_TEMPLATE,
            Material.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE, Material.RIB_ARMOR_TRIM_SMITHING_TEMPLATE, Material.SNOUT_ARMOR_TRIM_SMITHING_TEMPLATE,
            Material.TIDE_ARMOR_TRIM_SMITHING_TEMPLATE, Material.FLOW_ARMOR_TRIM_SMITHING_TEMPLATE, Material.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE);
    /** Cups that suit an illager hoard, either grungy or gilded. */
    private static final List<DrinkwareType> LOOT_CUPS = List.of(DrinkwareType.GILDED_CHALICE, DrinkwareType.GOBLET,
            DrinkwareType.GOLDEN_ALE_HORN, DrinkwareType.IRON_ALE_HORN, DrinkwareType.COPPER_ALE_HORN, DrinkwareType.SKULL_MUG);
    /** Dark, smoky and strong brews that suit an illager hoard. */
    private static final List<BrewRecipe> LOOT_BREWS = List.of(BrewRecipe.DARK_BEER, BrewRecipe.RAUCHBIER, BrewRecipe.MULLED_MEAD,
            BrewRecipe.MULLED_WINE, BrewRecipe.RUM, BrewRecipe.BRANDY, BrewRecipe.WHISKEY);
    private static final int CHEST_SIZE = 27;
    private static final int CELEBRATION_TICKS = 1200; // 60 seconds
    /** Chance each step that a firework goes up near each player celebrating in the Dominion's land. */
    private static final double CELEBRATION_FIREWORK_CHANCE = 0.6;
    /** How far from a celebrating player a firework may be launched, in blocks. */
    private static final int CELEBRATION_SPREAD = 32;
    private static final int CELEBRATION_SPOT_ATTEMPTS = 6;
    /** How far outside the defending Dominion's land a fighter still counts as part of the battle. */
    private static final int BATTLE_RANGE_CHUNKS = 2;
    private static final int VIEWER_RADIUS = 128;
    private static final int HORN_OFFSET = 13;
    private static final String PATROL_FILE = "onslaught_patrols.yml";
    private static final java.awt.Color DISCORD_START_COLOR = new java.awt.Color(101, 0, 0);
    private static final java.awt.Color DISCORD_VICTORY_COLOR = new java.awt.Color(66, 245, 108);

    private static final NamespacedKey ONSLAUGHT_KEY = new NamespacedKey(AranarthCore.getInstance(), "onslaught_dominion");
    /** Marks a patrol captain with the UUID of the Dominion it was sent after, so its death counts towards an onslaught. */
    private static final NamespacedKey CAPTAIN_KEY = new NamespacedKey(AranarthCore.getInstance(), "onslaught_captain_dominion");
    private static final Map<UUID, Onslaught> activeOnslaughts = new HashMap<>();
    /** Dominion UUID - patrol captains that died since its last onslaught, where {@code MAX_PATROLS} means the next patrol is one. */
    private static final Map<UUID, Integer> patrolCounts = new HashMap<>();
    private static final Set<BukkitTask> celebrationTasks = new HashSet<>();
    private static boolean isPatrolCountLoaded = false;
    private static Location lastTriggerLocation;
    private static int lastTriggerTick = -1;

    /**
     * Marks the captain of a patrol spawning by a Dominion member standing in their own land, so its death counts
     * towards an onslaught, or replaces the patrol with an Illager Onslaught once enough captains have died. Members of
     * a replaced patrol that spawn after its leader are cancelled.
     *
     * @param e The event.
     */
    public static void handlePatrolSpawn(CreatureSpawnEvent e) {
        Location location = e.getLocation();
        if (isPartOfReplacedPatrol(location)) {
            e.setCancelled(true);
            return;
        }
        if (!(e.getEntity() instanceof Raider raider) || !raider.isPatrolLeader()) {
            return;
        }

        Player defender = findDefender(location);
        if (Objects.isNull(defender)) {
            return;
        }
        Dominion dominion = DominionUtils.getPlayerDominion(defender.getUniqueId());
        if (activeOnslaughts.containsKey(dominion.getId())) {
            cancelPatrol(e);
            return;
        }

        loadPatrolCounts();
        if (patrolCounts.getOrDefault(dominion.getId(), 0) < MAX_PATROLS) {
            raider.getPersistentDataContainer().set(CAPTAIN_KEY, PersistentDataType.STRING, dominion.getId().toString());
            return;
        }

        patrolCounts.remove(dominion.getId());
        savePatrolCounts();
        cancelPatrol(e);
        startOnslaught(dominion, defender.getLocation());
    }

    /**
     * Cancels the patrol leader's spawn and remembers it, so the rest of its patrol is cancelled as it spawns.
     *
     * @param e The event.
     */
    private static void cancelPatrol(CreatureSpawnEvent e) {
        e.setCancelled(true);
        lastTriggerLocation = e.getLocation();
        lastTriggerTick = Bukkit.getCurrentTick();
    }

    private static boolean isPartOfReplacedPatrol(Location location) {
        return lastTriggerTick == Bukkit.getCurrentTick() && Objects.nonNull(lastTriggerLocation)
                && Objects.equals(lastTriggerLocation.getWorld(), location.getWorld())
                && lastTriggerLocation.distanceSquared(location) <= PLAYER_SEARCH_RADIUS * PLAYER_SEARCH_RADIUS;
    }

    /**
     * Finds the nearest player in Survival who is standing in the land of their own Dominion and is not AFK, so an
     * onslaught never starts against a Dominion with nobody actively playing to defend it.
     *
     * @param location The patrol's spawn location.
     * @return The player, or null if none is close by.
     */
    private static Player findDefender(Location location) {
        Player nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Player player : location.getNearbyPlayers(PLAYER_SEARCH_RADIUS)) {
            if (!isActivelyPlaying(player)) {
                continue;
            }
            Dominion landDominion = DominionUtils.getDominionOfChunkAnywhere(player.getLocation().getChunk());
            if (Objects.isNull(landDominion) || !landDominion.getMembers().contains(player.getUniqueId())) {
                continue;
            }
            double distance = player.getLocation().distanceSquared(location);
            if (distance < nearestDistance) {
                nearest = player;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    /**
     * Counts the death of a marked patrol captain, however it died, towards an onslaught against the Dominion it was
     * sent after, and tells the Dominion's members how close the illagers are to striking back.
     *
     * @param e The event.
     */
    public static void handleCaptainDeath(EntityDeathEvent e) {
        String dominionId = e.getEntity().getPersistentDataContainer().get(CAPTAIN_KEY, PersistentDataType.STRING);
        if (Objects.isNull(dominionId)) {
            return;
        }
        Dominion dominion = DominionUtils.getDominionById(UUID.fromString(dominionId));
        if (Objects.isNull(dominion)) {
            return;
        }
        loadPatrolCounts();
        int count = patrolCounts.getOrDefault(dominion.getId(), 0) + 1;
        if (count > MAX_PATROLS) {
            return;
        }

        boolean isReady = shouldTrigger(count);
        patrolCounts.put(dominion.getId(), isReady ? MAX_PATROLS : count);
        savePatrolCounts();
        for (Player member : getOnlineMembers(dominion)) {
            if (isReady) {
                member.sendMessage(ChatUtils.chatMessage(Lang.getFor(member, "onslaught.captain_ready")));
                member.playSound(member.getLocation(), Sound.EVENT_MOB_EFFECT_BAD_OMEN, SoundCategory.HOSTILE, 1F, 1F);
            } else {
                member.sendMessage(ChatUtils.chatMessage(Lang.getFor(member, "onslaught.captain_slain", "count", count)));
            }
        }
    }

    /**
     * Rolls whether the captain that just died readies an onslaught, so the third, fourth and fifth captain are each
     * equally likely to be the last one needed.
     *
     * @param count The number of captains that died, this one included.
     * @return True if the next patrol is replaced by an onslaught.
     */
    private static boolean shouldTrigger(int count) {
        if (count < MIN_PATROLS) {
            return false;
        }
        if (count >= MAX_PATROLS) {
            return true;
        }
        return ThreadLocalRandom.current().nextInt(MAX_PATROLS - count + 1) == 0;
    }

    /**
     * Starts an Illager Onslaught against the Dominion, coming from a point near the given location.
     *
     * @param dominion The Dominion under attack.
     * @param anchor The location the onslaught starts near.
     */
    public static void startOnslaught(Dominion dominion, Location anchor) {
        Location origin = findOrigin(anchor);
        int originX = origin.getBlockX();
        int originZ = origin.getBlockZ();
        int totalWaves = Math.max(1, dominion.getDominionLevel()) + EXTRA_WAVES;

        Onslaught onslaught = new Onslaught(dominion.getId(), origin, totalWaves);
        activeOnslaughts.put(dominion.getId(), onslaught);
        onslaught.task = Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), () -> tick(onslaught), STEP_TICKS, STEP_TICKS);

        Lang.broadcast("onslaught.started_broadcast", "dominion", dominion.getName());
        for (Player member : getOnlineMembers(dominion)) {
            member.sendMessage(ChatUtils.chatMessage(Lang.getFor(member, "onslaught.started_notify", "x", originX, "z", originZ)));
        }
        DiscordUtils.dominionMessage(dominion, dominion.getName() + " is under an Illager Onslaught!", DISCORD_START_COLOR);
        AranarthCore.getInstance().getLogger().info("Illager Onslaught started against " + dominion.getName() + " at " + originX + ", " + originZ
                + " with " + totalWaves + " waves");
        startWave(onslaught, dominion);
    }

    /**
     * Finds dry ground for the onslaught to come from, trying random directions and distances around the anchor.
     *
     * @param anchor The location the onslaught starts near.
     * @return The origin, or the anchor itself if no dry ground was found around it.
     */
    private static Location findOrigin(Location anchor) {
        World world = anchor.getWorld();
        for (int attempt = 0; attempt < ORIGIN_ATTEMPTS; attempt++) {
            double angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
            int distance = ThreadLocalRandom.current().nextInt(MIN_ORIGIN_DISTANCE, ORIGIN_DISTANCE + 1);
            int x = anchor.getBlockX() + (int) Math.round(Math.cos(angle) * distance);
            int z = anchor.getBlockZ() + (int) Math.round(Math.sin(angle) * distance);
            Location ground = getDryGround(world, x, z);
            if (Objects.nonNull(ground)) {
                return ground;
            }
        }
        return anchor.getBlock().getLocation().add(0.5, 0, 0.5);
    }

    /**
     * Provides the spot above the top block of the column, skipping leaves so mobs never land on tree canopies.
     *
     * @param world The world.
     * @param x The block X.
     * @param z The block Z.
     * @return The spot, or null if the top block is water, lava or waterlogged.
     */
    private static Location getDryGround(World world, int x, int z) {
        Block top = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if (top.isLiquid() || (top.getBlockData() instanceof Waterlogged waterlogged && waterlogged.isWaterlogged())) {
            return null;
        }
        return new Location(world, x + 0.5, top.getY() + 1, z + 0.5);
    }

    private static void startWave(Onslaught onslaught, Dominion dominion) {
        onslaught.wave++;
        onslaught.waveTicks = 0;
        onslaught.breakTicks = 0;
        // AFK members cannot fight, so they never make a wave bigger
        int base = Math.max(1, dominion.getDominionLevel()) * MOBS_PER_MEMBER_LEVEL * Math.max(1, getActiveMembers(dominion).size());
        // Later waves grow towards the full count
        double waveRatio = 0.6 + 0.4 * onslaught.wave / onslaught.totalWaves;
        onslaught.toSpawn = Math.min(MAX_MOBS_PER_WAVE, (int) Math.round(base * waveRatio));
        onslaught.waveSize = onslaught.toSpawn;

        playHorn(onslaught.origin);
        for (Player viewer : getViewers(onslaught)) {
            viewer.sendMessage(ChatUtils.chatMessage(Lang.getFor(viewer, "onslaught.wave_incoming", "wave", onslaught.wave,
                    "total", onslaught.totalWaves)));
        }
    }

    /**
     * Plays the raid horn to every player near the origin from the origin's direction, as a vanilla raid does.
     *
     * @param origin Where the onslaught comes from.
     */
    private static void playHorn(Location origin) {
        for (Player player : origin.getNearbyPlayers(VIEWER_RADIUS)) {
            Vector direction = origin.toVector().subtract(player.getLocation().toVector());
            if (direction.lengthSquared() > 0) {
                direction.normalize().multiply(HORN_OFFSET);
            }
            Location soundLocation = player.getLocation().add(direction);
            player.playSound(soundLocation, Sound.EVENT_RAID_HORN, SoundCategory.HOSTILE, 64F, 1F);
        }
    }

    /**
     * Advances the onslaught by one step: spawns the next mobs of the wave, keeps them on the defenders, refreshes the
     * boss bars and decides a win or loss.
     *
     * @param onslaught The onslaught.
     */
    private static void tick(Onslaught onslaught) {
        Dominion dominion = DominionUtils.getDominionById(onslaught.dominionId);
        if (Objects.isNull(dominion)) {
            endOnslaught(onslaught);
            return;
        }

        if (getOnlineMembers(dominion).isEmpty()) {
            onslaught.noMemberTicks += (int) STEP_TICKS;
            if (onslaught.noMemberTicks >= NO_MEMBER_TIMEOUT_TICKS) {
                defeat(onslaught, dominion);
                return;
            }
        } else {
            onslaught.noMemberTicks = 0;
        }

        if (onslaught.breakTicks > 0) {
            onslaught.breakTicks -= (int) STEP_TICKS;
            if (onslaught.breakTicks > 0 && onslaught.breakTicks % 20 == 0) {
                // War drums once a second that climb in pitch as the next wave draws near
                float pitch = 0.5F + (float) (BREAK_TICKS - onslaught.breakTicks) / BREAK_TICKS;
                playToViewers(onslaught, Sound.BLOCK_NOTE_BLOCK_BASEDRUM, pitch);
            }
            if (onslaught.breakTicks <= 0) {
                startWave(onslaught, dominion);
            }
            updateBossBars(onslaught);
            return;
        }

        onslaught.waveTicks += (int) STEP_TICKS;
        if (onslaught.waveTicks >= WAVE_TIMEOUT_TICKS) {
            defeat(onslaught, dominion);
            return;
        }

        spawnStep(onslaught);
        if (onslaught.waveTicks % 20 == 0) {
            guideMobs(onslaught);
            onslaught.origin.getWorld().spawnParticle(Particle.DUST, onslaught.origin.clone().add(0, 3, 0), 30, 0.2, 3, 0.2,
                    new Particle.DustOptions(org.bukkit.Color.RED, 2F));
        }
        updateBossBars(onslaught);

        if (onslaught.toSpawn == 0 && onslaught.mobs.isEmpty()) {
            if (onslaught.wave >= onslaught.totalWaves) {
                victory(onslaught, dominion);
                return;
            }
            onslaught.breakTicks = BREAK_TICKS;
            playToViewers(onslaught, Sound.ENTITY_PLAYER_LEVELUP, 1F);
            playToViewers(onslaught, Sound.BLOCK_BELL_USE, 0.8F);
            for (Player viewer : getViewers(onslaught)) {
                viewer.sendMessage(ChatUtils.chatMessage(Lang.getFor(viewer, "onslaught.wave_cleared", "wave", onslaught.wave,
                        "total", onslaught.totalWaves)));
            }
        }
    }

    /**
     * Plays a sound to every player following the onslaught, at their own location so everyone hears it alike.
     *
     * @param onslaught The onslaught.
     * @param sound The sound.
     * @param pitch The pitch.
     */
    private static void playToViewers(Onslaught onslaught, Sound sound, float pitch) {
        for (Player viewer : getViewers(onslaught)) {
            viewer.playSound(viewer.getLocation(), sound, SoundCategory.MASTER, 1F, pitch);
        }
    }

    private static void spawnStep(Onslaught onslaught) {
        int count = Math.min(SPAWNS_PER_STEP, onslaught.toSpawn);
        World world = onslaught.origin.getWorld();
        for (int i = 0; i < count; i++) {
            Location location = findSpawnLocation(onslaught.origin);
            LivingEntity mob = (LivingEntity) world.spawnEntity(location, rollMobType(), CreatureSpawnEvent.SpawnReason.CUSTOM);
            // A spawn blocked by protection would never die, so it must not hold up the wave
            if (!mob.isValid()) {
                continue;
            }
            prepareMob(mob, onslaught);
            onslaught.mobs.add(mob.getUniqueId());
        }
        onslaught.toSpawn -= count;
    }

    /**
     * Finds a dry spot near the origin for one mob, so a wave never lands in a river or lake beside it.
     *
     * @param origin Where the onslaught comes from.
     * @return The spot, or the origin itself if every nearby try was wet.
     */
    private static Location findSpawnLocation(Location origin) {
        for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
            int x = origin.getBlockX() + ThreadLocalRandom.current().nextInt(-SPAWN_SPREAD, SPAWN_SPREAD + 1);
            int z = origin.getBlockZ() + ThreadLocalRandom.current().nextInt(-SPAWN_SPREAD, SPAWN_SPREAD + 1);
            Location ground = getDryGround(origin.getWorld(), x, z);
            if (Objects.nonNull(ground)) {
                return ground;
            }
        }
        return origin;
    }

    /**
     * Picks the type of the next mob, weighted so the tougher illagers make up most of each wave.
     *
     * @return The mob type.
     */
    private static EntityType rollMobType() {
        int roll = ThreadLocalRandom.current().nextInt(100);
        if (roll < 25) {
            return EntityType.PILLAGER;
        } else if (roll < 45) {
            return EntityType.VINDICATOR;
        } else if (roll < 65) {
            return EntityType.RAVAGER;
        } else if (roll < 80) {
            return EntityType.ILLUSIONER;
        } else if (roll < 90) {
            return EntityType.EVOKER;
        } else {
            return EntityType.WITCH;
        }
    }

    /**
     * Tags the mob as part of the onslaught and arms it. Onslaught mobs are not saved with their chunk, so a mob left
     * behind in unloaded land is gone rather than lingering, and its wave runs out of time instead.
     *
     * @param mob The spawned mob.
     * @param onslaught The onslaught.
     */
    private static void prepareMob(LivingEntity mob, Onslaught onslaught) {
        mob.getPersistentDataContainer().set(ONSLAUGHT_KEY, PersistentDataType.STRING, onslaught.dominionId.toString());
        mob.setPersistent(false);
        mob.setRemoveWhenFarAway(false);
        if (mob instanceof Raider raider) {
            raider.setCanJoinRaid(false);
            raider.setPatrolLeader(false);
        }
        if (mob instanceof Illusioner illusioner) {
            // Blinding the whole defence makes onslaughts unplayable, so illusioners keep only their mirror images
            Bukkit.getMobGoals().removeGoal(illusioner, VanillaGoal.ILLUSIONER_BLINDNESS_SPELL);
        }

        EntityEquipment equipment = mob.getEquipment();
        if (Objects.isNull(equipment)) {
            return;
        }
        if (mob.getType() == EntityType.PILLAGER) {
            // Quick Charge makes pillagers draw their crossbows much faster than a patrol's
            ItemStack crossbow = new ItemStack(Material.CROSSBOW);
            crossbow.addUnsafeEnchantment(Enchantment.QUICK_CHARGE, 3);
            equipment.setItemInMainHand(crossbow);
        }
        equipment.setItemInMainHandDropChance(0F);
        equipment.setItemInOffHandDropChance(0F);
        equipment.setHelmetDropChance(0F);
    }

    /**
     * Sends every mob without a target after the nearest player, and makes the last few glow so they can be found.
     *
     * @param onslaught The onslaught.
     */
    private static void guideMobs(Onslaught onslaught) {
        boolean isGlowing = onslaught.toSpawn == 0 && onslaught.mobs.size() <= GLOW_THRESHOLD;
        for (UUID mobUuid : onslaught.mobs) {
            Entity entity = Bukkit.getEntity(mobUuid);
            if (!(entity instanceof Mob mob) || !mob.isValid()) {
                continue;
            }
            if (isGlowing) {
                mob.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 40, 0, false, false));
            }
            if (Objects.nonNull(mob.getTarget())) {
                continue;
            }
            Player target = findTarget(mob.getLocation());
            if (Objects.nonNull(target)) {
                mob.setTarget(target);
            }
        }
    }

    private static Player findTarget(Location location) {
        Player nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Player player : location.getNearbyPlayers(PLAYER_SEARCH_RADIUS)) {
            if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
                continue;
            }
            double distance = player.getLocation().distanceSquared(location);
            if (distance < nearestDistance) {
                nearest = player;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private static void updateBossBars(Onslaught onslaught) {
        List<Player> viewers = getViewers(onslaught);
        Set<UUID> viewerUuids = new HashSet<>();
        double progress = onslaught.breakTicks > 0 || onslaught.waveSize == 0 ? 1.0
                : (double) (onslaught.mobs.size() + onslaught.toSpawn) / onslaught.waveSize;
        for (Player viewer : viewers) {
            viewerUuids.add(viewer.getUniqueId());
            BossBar bossBar = onslaught.bossBars.computeIfAbsent(viewer.getUniqueId(), uuid -> {
                BossBar created = Bukkit.createBossBar("", BarColor.RED, BarStyle.SEGMENTED_10);
                created.addPlayer(viewer);
                return created;
            });
            bossBar.setTitle(ChatUtils.translateToColor(Lang.getFor(viewer, "onslaught.boss_bar", "wave", onslaught.wave, "total",
                    onslaught.totalWaves)));
            bossBar.setProgress(Math.clamp(progress, 0.0, 1.0));
        }
        onslaught.bossBars.entrySet().removeIf(entry -> {
            if (viewerUuids.contains(entry.getKey())) {
                return false;
            }
            entry.getValue().removeAll();
            return true;
        });
    }

    /**
     * Ends the onslaught as a win and hands out its rewards, all scaled by the Dominion's level: money for the
     * Dominion's balance, money and Hero of the Village for every defender, a share of that for every helper from an
     * allied or truced Dominion, and a chest of spoils. Fireworks in the Dominion's colors then go up over its land.
     *
     * @param onslaught The onslaught.
     * @param dominion The defending Dominion.
     */
    private static void victory(Onslaught onslaught, Dominion dominion) {
        endOnslaught(onslaught);
        int level = Math.clamp(dominion.getDominionLevel(), 1, DominionLevelUtils.MAX_LEVEL);
        List<Player> defenders = getDefenders(onslaught, dominion);
        List<Player> helpers = getHelpers(onslaught, dominion);
        NumberFormat formatter = NumberFormat.getCurrencyInstance();

        double dominionReward = DOMINION_REWARDS.get(level - 1);
        dominion.setBalance(dominion.getBalance() + dominionReward);
        DominionUtils.updateDominion(dominion);
        PersistenceUtils.saveSingleDominionToDatabase(dominion);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishDominionBalanceAdjust(dominion.getId(), dominionReward);
        }
        String formattedDominionReward = formatter.format(dominionReward);

        Lang.broadcast("onslaught.victory_broadcast", "dominion", dominion.getName());
        playToViewers(onslaught, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1F);
        playToViewers(onslaught, Sound.ENTITY_VILLAGER_CELEBRATE, 1F);
        for (Player member : getOnlineMembers(dominion)) {
            member.sendMessage(ChatUtils.chatMessage(Lang.getFor(member, "onslaught.reward_dominion", "amount", formattedDominionReward)));
            if (member.getGameMode() == GameMode.SURVIVAL || member.getGameMode() == GameMode.ADVENTURE) {
                RelicMissionUtils.addProgress(member, RelicType.MASK, 1);
            }
        }
        double defenderReward = DEFENDER_REWARDS.get(level - 1);
        rewardFighters(defenders, defenderReward, level, "onslaught.reward_defender", dominion, formatter);
        rewardFighters(helpers, Math.floor(defenderReward * HELPER_REWARD_RATIO), level, "onslaught.reward_helper", dominion, formatter);
        placeSpoilsChest(onslaught, dominion, defenders, level);
        startCelebration(onslaught, dominion);

        DiscordUtils.dominionMessage(dominion, dominion.getName() + " has fought off an Illager Onslaught and earned " + formattedDominionReward + "!",
                DISCORD_VICTORY_COLOR);
        AranarthCore.getInstance().getLogger().info(dominion.getName() + " won an Illager Onslaught with " + defenders.size() + " defenders and "
                + helpers.size() + " helpers");
    }

    /**
     * Provides the members who fought off the onslaught: actively playing and part of the battle.
     *
     * @param onslaught The onslaught.
     * @param dominion The defending Dominion.
     * @return The defenders.
     */
    private static List<Player> getDefenders(Onslaught onslaught, Dominion dominion) {
        List<Player> defenders = new ArrayList<>();
        for (Player member : getActiveMembers(dominion)) {
            if (isInBattle(member.getLocation(), onslaught, dominion)) {
                defenders.add(member);
            }
        }
        return defenders;
    }

    /**
     * Provides the players from Dominions allied or truced with the defending Dominion who came to help: actively
     * playing and part of the battle.
     *
     * @param onslaught The onslaught.
     * @param dominion The defending Dominion.
     * @return The helpers.
     */
    private static List<Player> getHelpers(Onslaught onslaught, Dominion dominion) {
        List<Player> helpers = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Dominion playerDominion = DominionUtils.getPlayerDominion(player.getUniqueId());
            if (Objects.isNull(playerDominion) || playerDominion.isSameDominion(dominion)) {
                continue;
            }
            if (!dominion.isAllied(playerDominion) && !dominion.isTruced(playerDominion)) {
                continue;
            }
            if (isActivelyPlaying(player) && isInBattle(player.getLocation(), onslaught, dominion)) {
                helpers.add(player);
            }
        }
        return helpers;
    }

    /**
     * Checks whether a location is part of the battle: near the onslaught's origin, or in or within
     * {@code BATTLE_RANGE_CHUNKS} chunks of the defending Dominion's land.
     *
     * @param location The location.
     * @param onslaught The onslaught.
     * @param dominion The defending Dominion.
     * @return True if the location is part of the battle.
     */
    private static boolean isInBattle(Location location, Onslaught onslaught, Dominion dominion) {
        World world = location.getWorld();
        if (!Objects.equals(world, onslaught.origin.getWorld())) {
            return false;
        }
        if (location.distanceSquared(onslaught.origin) <= VIEWER_RADIUS * VIEWER_RADIUS) {
            return true;
        }

        int chunkX = location.getBlockX() >> 4;
        int chunkZ = location.getBlockZ() >> 4;
        for (int offsetX = -BATTLE_RANGE_CHUNKS; offsetX <= BATTLE_RANGE_CHUNKS; offsetX++) {
            for (int offsetZ = -BATTLE_RANGE_CHUNKS; offsetZ <= BATTLE_RANGE_CHUNKS; offsetZ++) {
                String chunkKey = DominionUtils.getChunkKey(world.getName(), chunkX + offsetX, chunkZ + offsetZ);
                Dominion landDominion = DominionUtils.getDominionOfChunkKeyAnywhere(chunkKey);
                if (Objects.nonNull(landDominion) && landDominion.isSameDominion(dominion)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Pays every fighter the given amount and grants them Hero of the Village for the Dominion's level, as a vanilla raid
     * win does.
     *
     * @param fighters The players to reward.
     * @param amount The money each of them earns.
     * @param level The Dominion's level.
     * @param langKey The lang key of the message telling them what they earned.
     * @param dominion The defending Dominion.
     * @param formatter The currency formatter.
     */
    private static void rewardFighters(List<Player> fighters, double amount, int level, String langKey, Dominion dominion, NumberFormat formatter) {
        String formattedAmount = formatter.format(amount);
        for (Player fighter : fighters) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(fighter.getUniqueId());
            aranarthPlayer.setBalance(aranarthPlayer.getBalance() + amount);
            AranarthUtils.setPlayer(fighter.getUniqueId(), aranarthPlayer);
            PersistenceUtils.saveAranarthPlayerImmediately(fighter.getUniqueId());
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishBalanceAdjust(fighter.getUniqueId(), amount);
            }

            fighter.addPotionEffect(new PotionEffect(PotionEffectType.HERO_OF_THE_VILLAGE, HERO_DURATION_TICKS, level - 1));
            fighter.sendMessage(ChatUtils.chatMessage(Lang.getFor(fighter, langKey, "amount", formattedAmount, "dominion", dominion.getName())));
        }
    }

    /**
     * Places a chest of spoils where the illagers came from, locked to the Dominion's members, with the loot scattered
     * across its slots. A hoard too big for one chest gets a double chest when there is room beside it, and whatever
     * still does not fit goes to the defenders. When the spot is taken or lies in another Dominion's land, all of the
     * spoils go straight into the defenders' inventories instead.
     *
     * @param onslaught The onslaught.
     * @param dominion The defending Dominion.
     * @param defenders The defenders.
     * @param level The Dominion's level.
     */
    private static void placeSpoilsChest(Onslaught onslaught, Dominion dominion, List<Player> defenders, int level) {
        List<ItemStack> spoils = splitIntoStacks(rollSpoils(level, defenders.size()));
        Block block = onslaught.origin.getBlock();
        if (!isFreeChestSpot(block, dominion)) {
            giveSpoils(spoils, defenders);
            return;
        }

        Block partner = block.getRelative(BlockFace.EAST);
        boolean isDouble = spoils.size() > CHEST_SIZE && isFreeChestSpot(partner, dominion);
        if (isDouble) {
            // A left half joins the chest clockwise of where it faces, so facing north its partner sits to the east
            block.setBlockData(Bukkit.createBlockData("minecraft:chest[facing=north,type=left]"));
            partner.setBlockData(Bukkit.createBlockData("minecraft:chest[facing=north,type=right]"));
        } else {
            block.setType(Material.CHEST);
        }
        if (!(block.getState() instanceof Chest chest)) {
            giveSpoils(spoils, defenders);
            return;
        }
        giveSpoils(scatter(chest.getInventory(), spoils), defenders);

        UUID owner = defenders.isEmpty() ? dominion.getLeader() : defenders.getFirst().getUniqueId();
        List<UUID> trusted = new ArrayList<>(dominion.getMembers());
        Location partnerLocation = isDouble ? partner.getLocation() : null;
        AranarthUtils.addLockedContainer(new LockedContainer(owner, trusted, new Location[]{block.getLocation(), partnerLocation}));
        for (Player member : getOnlineMembers(dominion)) {
            member.sendMessage(ChatUtils.chatMessage(Lang.getFor(member, "onslaught.reward_chest", "x", block.getX(), "y", block.getY(),
                    "z", block.getZ())));
        }
    }

    private static boolean isFreeChestSpot(Block block, Dominion dominion) {
        Dominion landDominion = DominionUtils.getDominionOfChunkAnywhere(block.getChunk());
        return BlockPositionUtils.isOpenSpace(block) && (Objects.isNull(landDominion) || landDominion.isSameDominion(dominion));
    }

    /**
     * Splits every item into stacks no bigger than its maximum stack size, so each can fill a single slot.
     *
     * @param items The items, some of which may be larger than one stack.
     * @return The stacks.
     */
    private static List<ItemStack> splitIntoStacks(List<ItemStack> items) {
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack item : items) {
            int remaining = item.getAmount();
            while (remaining > 0) {
                ItemStack stack = item.clone();
                stack.setAmount(Math.min(remaining, item.getMaxStackSize()));
                remaining -= stack.getAmount();
                stacks.add(stack);
            }
        }
        return stacks;
    }

    /**
     * Puts each stack into a random empty slot, so the chest looks like a real hoard rather than a neat row.
     *
     * @param inventory The chest's inventory.
     * @param stacks The stacks.
     * @return The stacks that found no empty slot.
     */
    private static List<ItemStack> scatter(Inventory inventory, List<ItemStack> stacks) {
        List<Integer> emptySlots = new ArrayList<>();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (Objects.isNull(inventory.getItem(slot))) {
                emptySlots.add(slot);
            }
        }
        Collections.shuffle(emptySlots);

        List<ItemStack> overflow = new ArrayList<>();
        for (int i = 0; i < stacks.size(); i++) {
            if (i < emptySlots.size()) {
                inventory.setItem(emptySlots.get(i), stacks.get(i));
            } else {
                overflow.add(stacks.get(i));
            }
        }
        return overflow;
    }

    /**
     * Rolls the spoils of a won onslaught. The amounts and the chances of the best rolls grow with the Dominion's level,
     * reaching their full size at the max level, and totems and Enchanted Golden Apples also grow with the defenders.
     *
     * @param level The Dominion's level, from 1 to 5.
     * @param defenderCount The number of defenders.
     * @return The spoils, where an item may be larger than one stack.
     */
    private static List<ItemStack> rollSpoils(int level, int defenderCount) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double scale = (double) level / DominionLevelUtils.MAX_LEVEL;
        List<ItemStack> spoils = new ArrayList<>();
        addGems(spoils, Material.DIAMOND, Material.DIAMOND_BLOCK, level);
        addGems(spoils, Material.EMERALD, Material.EMERALD_BLOCK, level);
        if (random.nextDouble() < NETHERITE_BLOCK_CHANCE_PER_LEVEL * level) {
            spoils.add(new ItemStack(Material.NETHERITE_BLOCK));
        } else {
            spoils.add(new ItemStack(Material.NETHERITE_INGOT, Math.max(1, rollScaled(2, 5, scale))));
        }

        int[] clusterCounts = new int[ClusterUtils.CLUSTER_COUNT];
        for (int i = 0; i < CLUSTERS_PER_LEVEL * level; i++) {
            clusterCounts[random.nextInt(ClusterUtils.CLUSTER_COUNT)]++;
        }
        for (int index = 0; index < clusterCounts.length; index++) {
            if (clusterCounts[index] > 0) {
                ItemStack cluster = ClusterUtils.getCluster(index);
                cluster.setAmount(clusterCounts[index]);
                spoils.add(cluster);
            }
        }

        int defenderShare = Math.max(1, (int) Math.round(PER_DEFENDER_AT_MAX * Math.max(1, defenderCount) * scale));
        spoils.add(new ItemStack(Material.TOTEM_OF_UNDYING, defenderShare));
        spoils.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, defenderShare));

        for (int i = 0; i < level; i++) {
            // Level 1 books are around a level 14 enchant, level 5 books are always a full level 30 enchant
            int enchantLevels = Math.min(30, 10 + 4 * level + random.nextInt(5));
            spoils.add(Bukkit.getItemFactory().enchantWithLevels(new ItemStack(Material.BOOK), enchantLevels, false, random));
        }
        addOverLeveledBooks(spoils, scale);
        addOminousBottles(spoils, level, scale);

        List<Material> trims = new ArrayList<>(RARE_TRIMS);
        Collections.shuffle(trims, random);
        int trimCount = rollScaled(2, 3, scale);
        for (int i = 0; i < trimCount; i++) {
            spoils.add(new ItemStack(trims.get(i)));
        }
        int upgradeCount = rollScaled(2, 3, scale);
        if (upgradeCount > 0) {
            spoils.add(new ItemStack(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, upgradeCount));
        }
        addDrinks(spoils, scale);
        return spoils;
    }

    /**
     * Rolls a number between the two values and scales it down by the Dominion's level.
     *
     * @param min The lowest number at the max level.
     * @param max The highest number at the max level.
     * @param scale The Dominion's level as a share of the max level.
     * @return The scaled number, which may be 0 at low levels.
     */
    private static int rollScaled(int min, int max, double scale) {
        return (int) Math.round(ThreadLocalRandom.current().nextInt(min, max + 1) * scale);
    }

    /**
     * Adds a stack of the gem, or now and then a jackpot of its blocks spread over a few piles so they turn up all over
     * the chest.
     *
     * @param spoils The spoils.
     * @param gem The gem.
     * @param block The gem's block.
     * @param level The Dominion's level.
     */
    private static void addGems(List<ItemStack> spoils, Material gem, Material block, int level) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double scale = (double) level / DominionLevelUtils.MAX_LEVEL;
        if (random.nextDouble() >= GEM_BLOCK_CHANCE_PER_LEVEL * level) {
            spoils.add(new ItemStack(gem, Math.max(1, (int) Math.round(MAX_GEMS * scale))));
            return;
        }

        int blocks = Math.max(1, (int) Math.round(MAX_GEM_BLOCKS * scale));
        int piles = Math.min(blocks, 3 + random.nextInt(3));
        for (int pile = 0; pile < piles; pile++) {
            spoils.add(new ItemStack(block, blocks / piles + (pile < blocks % piles ? 1 : 0)));
        }
    }

    /**
     * Adds books one level past the vanilla maximum, as Arcane Ascension gives, each of a different enchantment. Now
     * and then one of them is two levels past it instead.
     *
     * @param spoils The spoils.
     * @param scale The Dominion's level as a share of the max level.
     */
    private static void addOverLeveledBooks(List<ItemStack> spoils, double scale) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<Enchantment> enchantments = new ArrayList<>(EnchantingUtils.OVER_LEVELED_ENCHANTS);
        Collections.shuffle(enchantments, random);
        int count = rollScaled(2, 3, scale);
        boolean hasPlusTwo = random.nextDouble() < PLUS_TWO_BOOK_CHANCE * scale;
        for (int i = 0; i < count; i++) {
            Enchantment enchantment = enchantments.get(i);
            int bookLevel = i == 0 && hasPlusTwo ? EnchantingUtils.getOverLeveledMax(enchantment) : enchantment.getMaxLevel() + 1;
            spoils.add(EnchantingUtils.createEnchantedBook(enchantment, bookLevel));
        }
    }

    /**
     * Adds a few Ominous Bottles of different strengths, taken from the top four strengths the Dominion's level reaches,
     * so the max level always holds a Bad Omen IV or V.
     *
     * @param spoils The spoils.
     * @param level The Dominion's level.
     * @param scale The Dominion's level as a share of the max level.
     */
    private static void addOminousBottles(List<ItemStack> spoils, int level, double scale) {
        List<Integer> amplifiers = new ArrayList<>();
        for (int amplifier = Math.max(0, level - 4); amplifier < level; amplifier++) {
            amplifiers.add(amplifier);
        }
        Collections.shuffle(amplifiers);
        int count = Math.min(amplifiers.size(), (int) Math.ceil(MAX_OMINOUS_BOTTLES * scale));
        for (int i = 0; i < count; i++) {
            ItemStack ominousBottle = new ItemStack(Material.OMINOUS_BOTTLE);
            if (ominousBottle.getItemMeta() instanceof OminousBottleMeta meta) {
                meta.setAmplifier(amplifiers.get(i));
                ominousBottle.setItemMeta(meta);
            }
            spoils.add(ominousBottle);
        }
    }

    /**
     * Adds cups from the illagers' stores, each holding a top quality brew. Skipped when BreweryX is not running.
     *
     * @param spoils The spoils.
     * @param scale The Dominion's level as a share of the max level.
     */
    private static void addDrinks(List<ItemStack> spoils, double scale) {
        if (!Bukkit.getPluginManager().isPluginEnabled("BreweryX")) {
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        int count = Math.max(1, (int) Math.round(MAX_DRINKS * scale));
        for (int i = 0; i < count; i++) {
            BRecipe recipe = BRecipe.getById(LOOT_BREWS.get(random.nextInt(LOOT_BREWS.size())).getId());
            if (Objects.isNull(recipe)) {
                continue;
            }
            ItemStack brew = BreweryApi.createBrewItem(recipe, BREW_QUALITY);
            DrinkwareType cup = LOOT_CUPS.get(random.nextInt(LOOT_CUPS.size()));
            spoils.add(new Drinkware(cup, brew).getItem());
        }
    }

    /**
     * Shares the spoils out between the defenders one stack at a time, dropping whatever does not fit at their feet.
     *
     * @param spoils The spoils.
     * @param defenders The defenders, of which none means the spoils are lost.
     */
    private static void giveSpoils(List<ItemStack> spoils, List<Player> defenders) {
        if (defenders.isEmpty()) {
            return;
        }

        for (int i = 0; i < spoils.size(); i++) {
            Player defender = defenders.get(i % defenders.size());
            for (ItemStack leftover : defender.getInventory().addItem(spoils.get(i)).values()) {
                defender.getWorld().dropItemNaturally(defender.getLocation(), leftover);
            }
        }
    }

    /**
     * Sends fireworks up over the Dominion's land for a minute after a win, in its map color with lighter, darker and
     * white accents. Fireworks only go up near players actively playing in or around that land.
     *
     * @param onslaught The won onslaught.
     * @param dominion The defending Dominion.
     */
    private static void startCelebration(Onslaught onslaught, Dominion dominion) {
        java.awt.Color mapColor = DominionUtils.getMapColor(dominion.getMapColor());
        org.bukkit.Color primary = toFireworkColor(mapColor);
        // The map color is listed three times so it leads the show
        org.bukkit.Color[] colors = {primary, primary, primary, toFireworkColor(mapColor.brighter()), toFireworkColor(mapColor.darker()),
                org.bukkit.Color.WHITE};

        BukkitTask task = new BukkitRunnable() {
            private int elapsedTicks = 0;

            @Override
            public void run() {
                elapsedTicks += (int) STEP_TICKS;
                if (elapsedTicks > CELEBRATION_TICKS) {
                    cancel();
                    celebrationTasks.removeIf(running -> running.getTaskId() == getTaskId());
                    return;
                }

                ThreadLocalRandom random = ThreadLocalRandom.current();
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (random.nextDouble() >= CELEBRATION_FIREWORK_CHANCE || !isActivelyPlaying(player)
                            || !isInBattle(player.getLocation(), onslaught, dominion)) {
                        continue;
                    }
                    Location launchSpot = findCelebrationSpot(player.getLocation(), dominion);
                    if (Objects.nonNull(launchSpot)) {
                        FireworkUtils.launchHarmless(launchSpot, colors, 1 + random.nextInt(2));
                    }
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), STEP_TICKS, STEP_TICKS);
        celebrationTasks.add(task);
    }

    private static org.bukkit.Color toFireworkColor(java.awt.Color color) {
        return org.bukkit.Color.fromRGB(color.getRed(), color.getGreen(), color.getBlue());
    }

    /**
     * Finds the ground of a loaded spot in the Dominion's land near the player to launch a firework from.
     *
     * @param near The player's location.
     * @param dominion The Dominion.
     * @return The spot, or null if none of the tries landed in its land.
     */
    private static Location findCelebrationSpot(Location near, Dominion dominion) {
        World world = near.getWorld();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < CELEBRATION_SPOT_ATTEMPTS; attempt++) {
            int x = near.getBlockX() + random.nextInt(-CELEBRATION_SPREAD, CELEBRATION_SPREAD + 1);
            int z = near.getBlockZ() + random.nextInt(-CELEBRATION_SPREAD, CELEBRATION_SPREAD + 1);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            Dominion landDominion = DominionUtils.getDominionOfChunkKeyAnywhere(DominionUtils.getChunkKey(world.getName(), x >> 4, z >> 4));
            if (Objects.nonNull(landDominion) && landDominion.isSameDominion(dominion)) {
                return new Location(world, x + 0.5, world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1, z + 0.5);
            }
        }
        return null;
    }

    /**
     * Ends the onslaught as a loss, taking a share of the Dominion's balance, never more than
     * {@code MAX_BALANCE_LOSS}.
     *
     * @param onslaught The onslaught.
     * @param dominion The defending Dominion.
     */
    private static void defeat(Onslaught onslaught, Dominion dominion) {
        endOnslaught(onslaught);
        double loss = Math.min(MAX_BALANCE_LOSS, Math.floor(dominion.getBalance() * BALANCE_LOSS_RATIO * 100) / 100);
        if (loss > 0) {
            dominion.setBalance(dominion.getBalance() - loss);
            DominionUtils.updateDominion(dominion);
            PersistenceUtils.saveSingleDominionToDatabase(dominion);
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishDominionBalanceAdjust(dominion.getId(), -loss);
            }
        }

        String formattedLoss = NumberFormat.getCurrencyInstance().format(loss);
        Lang.broadcast("onslaught.defeat_broadcast", "dominion", dominion.getName(), "amount", formattedLoss);
        playToViewers(onslaught, Sound.ENTITY_PILLAGER_CELEBRATE, 1F);
        playToViewers(onslaught, Sound.ENTITY_RAVAGER_ROAR, 0.8F);
        DiscordUtils.dominionMessage(dominion, dominion.getName() + " fell to an Illager Onslaught and lost " + formattedLoss, DISCORD_START_COLOR);
        AranarthCore.getInstance().getLogger().info(dominion.getName() + " lost an Illager Onslaught and " + formattedLoss);
    }

    /**
     * Stops the onslaught, removing its boss bars and every mob still standing.
     *
     * @param onslaught The onslaught.
     */
    private static void endOnslaught(Onslaught onslaught) {
        onslaught.task.cancel();
        activeOnslaughts.remove(onslaught.dominionId);
        for (BossBar bossBar : onslaught.bossBars.values()) {
            bossBar.removeAll();
        }
        for (UUID mobUuid : onslaught.mobs) {
            Entity entity = Bukkit.getEntity(mobUuid);
            if (Objects.nonNull(entity)) {
                entity.remove();
            }
        }
    }

    /**
     * Checks whether the Dominion is fighting an onslaught on this server.
     *
     * @param dominion The Dominion.
     * @return True if an onslaught is running against it.
     */
    public static boolean isUnderOnslaught(Dominion dominion) {
        return activeOnslaughts.containsKey(dominion.getId());
    }

    /**
     * Stops every running onslaught without a winner and every victory celebration, for when the plugin is disabled.
     */
    public static void stopAll() {
        for (Onslaught onslaught : new ArrayList<>(activeOnslaughts.values())) {
            endOnslaught(onslaught);
        }
        for (BukkitTask task : celebrationTasks) {
            task.cancel();
        }
        celebrationTasks.clear();
    }

    /**
     * Removes a killed onslaught mob from its wave. Its items are not dropped, so an onslaught cannot be farmed for
     * totems and gear.
     *
     * @param e The event.
     * @return True if the mob was part of an onslaught.
     */
    public static boolean handleMobDeath(EntityDeathEvent e) {
        String dominionId = e.getEntity().getPersistentDataContainer().get(ONSLAUGHT_KEY, PersistentDataType.STRING);
        if (Objects.isNull(dominionId)) {
            return false;
        }

        e.getDrops().clear();
        Onslaught onslaught = activeOnslaughts.get(UUID.fromString(dominionId));
        if (Objects.nonNull(onslaught)) {
            onslaught.mobs.remove(e.getEntity().getUniqueId());
        }
        return true;
    }

    /**
     * Provides the members of the Dominion who are online on this server.
     *
     * @param dominion The Dominion.
     * @return The online members.
     */
    public static List<Player> getOnlineMembers(Dominion dominion) {
        List<Player> members = new ArrayList<>();
        for (UUID memberUuid : dominion.getMembers()) {
            Player member = Bukkit.getPlayer(memberUuid);
            if (Objects.nonNull(member)) {
                members.add(member);
            }
        }
        return members;
    }

    /**
     * Provides the members of the Dominion who are actively playing on this server: online, not AFK and in Survival.
     *
     * @param dominion The Dominion.
     * @return The active members.
     */
    public static List<Player> getActiveMembers(Dominion dominion) {
        List<Player> members = new ArrayList<>();
        for (Player member : getOnlineMembers(dominion)) {
            if (isActivelyPlaying(member)) {
                members.add(member);
            }
        }
        return members;
    }

    private static boolean isActivelyPlaying(Player player) {
        return (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)
                && !AfkUtils.isAfk(AranarthUtils.getPlayer(player.getUniqueId()));
    }

    /**
     * Provides the players who follow the onslaught: everyone near its origin and every online member of the Dominion.
     *
     * @param onslaught The onslaught.
     * @return The players.
     */
    private static List<Player> getViewers(Onslaught onslaught) {
        List<Player> viewers = new ArrayList<>(onslaught.origin.getNearbyPlayers(VIEWER_RADIUS));
        Dominion dominion = DominionUtils.getDominionById(onslaught.dominionId);
        if (Objects.nonNull(dominion)) {
            for (Player member : getOnlineMembers(dominion)) {
                if (!viewers.contains(member)) {
                    viewers.add(member);
                }
            }
        }
        return viewers;
    }

    private static void loadPatrolCounts() {
        if (isPatrolCountLoaded) {
            return;
        }

        isPatrolCountLoaded = true;
        File file = new File(AranarthCore.getInstance().getDataFolder(), PATROL_FILE);
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        for (String key : config.getKeys(false)) {
            patrolCounts.put(UUID.fromString(key), config.getInt(key));
        }
    }

    private static void savePatrolCounts() {
        YamlConfiguration config = new YamlConfiguration();
        for (Map.Entry<UUID, Integer> entry : patrolCounts.entrySet()) {
            config.set(entry.getKey().toString(), entry.getValue());
        }
        try {
            config.save(new File(AranarthCore.getInstance().getDataFolder(), PATROL_FILE));
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Could not save " + PATROL_FILE + ": " + e.getMessage());
        }
    }

    /**
     * Represents one running onslaught and its progress.
     */
    private static class Onslaught {

        private final UUID dominionId;
        private final Location origin;
        private final int totalWaves;
        private final Set<UUID> mobs = new HashSet<>();
        /** Viewer UUID - their boss bar, so each viewer reads it in their own language. */
        private final Map<UUID, BossBar> bossBars = new HashMap<>();
        private BukkitTask task;
        private int wave;
        private int waveSize;
        private int toSpawn;
        private int waveTicks;
        private int breakTicks;
        private int noMemberTicks;

        private Onslaught(UUID dominionId, Location origin, int totalWaves) {
            this.dominionId = dominionId;
            this.origin = origin;
            this.totalWaves = totalWaves;
        }
    }
}
