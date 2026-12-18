package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.Dominion;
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
import org.bukkit.block.data.Waterlogged;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Raider;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles Illager Onslaughts: after three to five pillager patrols spawn by a Dominion, the next one is replaced by
 * waves of illagers that the Dominion's members must fight off. A win counts towards the Blue Spirit Mask, while a loss
 * costs the Dominion part of its balance.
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
    private static final int VIEWER_RADIUS = 128;
    private static final int HORN_OFFSET = 13;
    private static final String PATROL_FILE = "onslaught_patrols.yml";
    private static final java.awt.Color DISCORD_START_COLOR = new java.awt.Color(101, 0, 0);
    private static final java.awt.Color DISCORD_VICTORY_COLOR = new java.awt.Color(66, 245, 108);

    private static final NamespacedKey ONSLAUGHT_KEY = new NamespacedKey(AranarthCore.getInstance(), "onslaught_dominion");
    private static final Map<UUID, Onslaught> activeOnslaughts = new HashMap<>();
    /** Dominion UUID - patrols counted since its last onslaught. */
    private static final Map<UUID, Integer> patrolCounts = new HashMap<>();
    private static boolean isPatrolCountLoaded = false;
    private static Location lastTriggerLocation;
    private static int lastTriggerTick = -1;

    /**
     * Counts a patrol spawning by a Dominion member standing in their own land, and replaces it with an Illager
     * Onslaught once enough patrols have come. Members of a replaced patrol that spawn after its leader are cancelled.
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
        int count = patrolCounts.merge(dominion.getId(), 1, Integer::sum);
        if (!shouldTrigger(count)) {
            savePatrolCounts();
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
     * Finds the nearest player in Survival who is standing in the land of their own Dominion.
     *
     * @param location The patrol's spawn location.
     * @return The player, or null if none is close by.
     */
    private static Player findDefender(Location location) {
        Player nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Player player : location.getNearbyPlayers(PLAYER_SEARCH_RADIUS)) {
            if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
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
     * Rolls whether this patrol becomes an onslaught, so the third, fourth and fifth patrol are each equally likely
     * to be the one replaced.
     *
     * @param count The number of patrols counted, this one included.
     * @return True if the patrol is replaced.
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
        int base = Math.max(1, dominion.getDominionLevel()) * MOBS_PER_MEMBER_LEVEL * Math.max(1, getOnlineMembers(dominion).size());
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
            for (Player viewer : getViewers(onslaught)) {
                viewer.sendMessage(ChatUtils.chatMessage(Lang.getFor(viewer, "onslaught.wave_cleared", "wave", onslaught.wave,
                        "total", onslaught.totalWaves)));
            }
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

    private static void victory(Onslaught onslaught, Dominion dominion) {
        endOnslaught(onslaught);
        Lang.broadcast("onslaught.victory_broadcast", "dominion", dominion.getName());
        DiscordUtils.dominionMessage(dominion, dominion.getName() + " has fought off an Illager Onslaught!", DISCORD_VICTORY_COLOR);
        AranarthCore.getInstance().getLogger().info(dominion.getName() + " won an Illager Onslaught");
        for (Player member : getOnlineMembers(dominion)) {
            if (member.getGameMode() == GameMode.SURVIVAL || member.getGameMode() == GameMode.ADVENTURE) {
                RelicMissionUtils.addProgress(member, RelicType.MASK, 1);
            }
        }
    }

    /**
     * Ends the onslaught as a loss, taking a share of the Dominion's balance.
     *
     * @param onslaught The onslaught.
     * @param dominion The defending Dominion.
     */
    private static void defeat(Onslaught onslaught, Dominion dominion) {
        endOnslaught(onslaught);
        double loss = Math.floor(dominion.getBalance() * BALANCE_LOSS_RATIO * 100) / 100;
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
     * Stops every running onslaught without a winner, for when the plugin is disabled.
     */
    public static void stopAll() {
        for (Onslaught onslaught : new ArrayList<>(activeOnslaughts.values())) {
            endOnslaught(onslaught);
        }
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
