package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.JobType;
import com.aearost.aranarthcore.enums.QuestTrigger;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.JobData;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.JobUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.QuestUtils;
import com.dre.brewery.Brew;
import com.dre.brewery.api.events.brew.BrewModifyEvent;
import com.gmail.nossr50.mcMMO;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.type.CaveVines;
import org.bukkit.block.data.type.CaveVinesPlant;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Goat;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.MushroomCow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionType;
import org.bukkit.projectiles.ProjectileSource;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class JobEventListener implements Listener {

    // Materials that count as logs for lumberjack
    private static final Set<Material> LOG_MATERIALS = Set.of(
            Material.OAK_LOG, Material.SPRUCE_LOG, Material.BIRCH_LOG,
            Material.JUNGLE_LOG, Material.ACACIA_LOG, Material.DARK_OAK_LOG,
            Material.MANGROVE_LOG, Material.CHERRY_LOG,
            Material.OAK_WOOD, Material.SPRUCE_WOOD, Material.BIRCH_WOOD,
            Material.JUNGLE_WOOD, Material.ACACIA_WOOD, Material.DARK_OAK_WOOD,
            Material.MANGROVE_WOOD, Material.CHERRY_WOOD,
            Material.PALE_OAK_LOG, Material.PALE_OAK_WOOD,
            Material.POPLAR_LOG, Material.POPLAR_WOOD,
            Material.CRIMSON_STEM, Material.WARPED_STEM
    );

    private static final Set<Material> STRIPPED_LOG_MATERIALS = Set.of(
            Material.STRIPPED_OAK_LOG, Material.STRIPPED_SPRUCE_LOG, Material.STRIPPED_BIRCH_LOG,
            Material.STRIPPED_JUNGLE_LOG, Material.STRIPPED_ACACIA_LOG, Material.STRIPPED_DARK_OAK_LOG,
            Material.STRIPPED_MANGROVE_LOG, Material.STRIPPED_CHERRY_LOG,
            Material.STRIPPED_OAK_WOOD, Material.STRIPPED_SPRUCE_WOOD, Material.STRIPPED_BIRCH_WOOD,
            Material.STRIPPED_JUNGLE_WOOD, Material.STRIPPED_ACACIA_WOOD, Material.STRIPPED_DARK_OAK_WOOD,
            Material.STRIPPED_MANGROVE_WOOD, Material.STRIPPED_CHERRY_WOOD,
            Material.STRIPPED_PALE_OAK_LOG, Material.STRIPPED_PALE_OAK_WOOD,
            Material.STRIPPED_POPLAR_LOG, Material.STRIPPED_POPLAR_WOOD,
            Material.STRIPPED_CRIMSON_STEM, Material.STRIPPED_WARPED_STEM,
            Material.STRIPPED_BAMBOO_BLOCK
    );

    private static final Set<Material> LEAF_MATERIALS = Set.of(
            Material.OAK_LEAVES, Material.SPRUCE_LEAVES, Material.BIRCH_LEAVES,
            Material.JUNGLE_LEAVES, Material.ACACIA_LEAVES, Material.DARK_OAK_LEAVES,
            Material.MANGROVE_LEAVES, Material.CHERRY_LEAVES, Material.AZALEA_LEAVES,
            Material.FLOWERING_AZALEA_LEAVES, Material.PALE_OAK_LEAVES,
            Material.RED_POPLAR_LEAVES, Material.ORANGE_POPLAR_LEAVES, Material.YELLOW_POPLAR_LEAVES
    );

    private static final Set<Material> MUSHROOM_BLOCK_MATERIALS = Set.of(
            Material.BROWN_MUSHROOM_BLOCK, Material.RED_MUSHROOM_BLOCK, Material.MUSHROOM_STEM
    );

    // Passive mob types for farmer/hunter
    private static final Set<EntityType> PASSIVE_MOB_TYPES = Set.of(
            EntityType.COW, EntityType.MOOSHROOM, EntityType.PIG, EntityType.SHEEP,
            EntityType.CHICKEN, EntityType.RABBIT, EntityType.HORSE, EntityType.DONKEY,
            EntityType.MULE, EntityType.LLAMA, EntityType.TRADER_LLAMA, EntityType.FOX,
            EntityType.GOAT, EntityType.CAMEL, EntityType.AXOLOTL, EntityType.CAT,
            EntityType.WOLF, EntityType.OCELOT, EntityType.PARROT, EntityType.STRIDER,
            EntityType.FROG, EntityType.SNIFFER, EntityType.ALLAY, EntityType.BEE,
            EntityType.TURTLE, EntityType.GLOW_SQUID, EntityType.SQUID, EntityType.PANDA,
            EntityType.POLAR_BEAR, EntityType.ARMADILLO, EntityType.BOGGED
    );

    // Farmer: per-entity cooldown for infinitely-repeatable animal interactions (milking, stew)
    private static final Map<UUID, Long> milkingCooldowns = new HashMap<>();
    private static final long MILKING_COOLDOWN_MS = 10 * 1000L; // 10 seconds

    // Alchemist: track brewing stand ownership
    private static final Map<Location, UUID> activeBrewing = new HashMap<>();

    // Excavator: track suspicious blocks that have already been rewarded this session
    // Key = block location key, Value = expiry time (ms). Cleared when the block changes type.
    private static final Map<Long, Long> rewardedSuspiciousBlocks = new HashMap<>();
    private static final long SUSPICIOUS_REWARD_COOLDOWN_MS = 60_000L; // 1 minute TTL

    // Explorer: track last position for travel rewards
    private static final Map<UUID, Location> lastTravelPos = new HashMap<>();

    private static final double WALKING_PAY_PER_BLOCK = 0.25;
    private static final double WALKING_SPEED_BLOCKS_PER_SECOND = 4.317;
    public static final double MOUNT_PAY_PER_SECOND = WALKING_PAY_PER_BLOCK * WALKING_SPEED_BLOCKS_PER_SECOND / 2;
    // The mount must cover at least this many blocks over the last MOUNT_STALL_WINDOW_SECONDS to keep earning
    private static final double MOUNT_STALL_MIN_DISTANCE = 3.0;
    private static final int MOUNT_STALL_WINDOW_SECONDS = 5;
    // A single-tick jump larger than this is a teleport, never travel
    private static final double MOUNT_MAX_TICK_DISTANCE = 4.0;
    private static final Map<UUID, MountTravelState> mountTravelStates = new HashMap<>();

    private static final class MountTravelState {

        private Location lastLocation;
        private long lastTick;
        private int ticksSinceSample;
        private int activeTicks;
        private final Deque<Location> samples = new ArrayDeque<>();
    }

    // Explorer: PDC key for claimed chests
    private static final NamespacedKey EXPLORER_CHEST_CLAIMED_KEY =
            new NamespacedKey(AranarthCore.getInstance(), "explorer_chest_claimed");

    public JobEventListener(AranarthCore plugin) {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        // Pays Builders for blocks that stayed in place, checked every 30 seconds
        plugin.getServer().getScheduler().runTaskTimer(plugin, JobUtils::processPendingBuilderPay, 600L, 600L);
        // Shows each player their recent job earnings, checked every second
        plugin.getServer().getScheduler().runTaskTimer(plugin, JobUtils::processEarningsSummaries, 20L, 20L);
    }

    private boolean hasChunkPermission(Player player, Chunk chunk, DominionPermission permission) {
        Dominion dominion = DominionUtils.getDominionOfChunk(chunk);
        if (Objects.isNull(dominion)) {
            return true;
        }
        return DominionUtils.hasPermission(player, dominion, permission);
    }

    // -------------------------------------------------------------------------
    // MINER
    // -------------------------------------------------------------------------

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onBlockBreakMiner(BlockBreakEvent e) {
        Player player = e.getPlayer();
        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }
        if (!hasChunkPermission(player, e.getBlock().getChunk(), DominionPermission.BUILD)) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap)) {
            return;
        }
        if (ap.getPlentifulBlocksToDestroy() > 0) {
            return;
        }

        JobData jobData = ap.getJobData();
        Material type = e.getBlock().getType();

        // MINER rewards
        if (jobData.hasJob(JobType.MINER)) {
            boolean eligible = mcMMO.getChunkManager().isEligible(e.getBlock());
            if (eligible) {
                double pay = getMinerPay(type);
                if (pay > 0) {
                    JobUtils.awardJob(player, JobType.MINER, pay);
                }
            }
        }

        // EXCAVATOR rewards
        if (jobData.hasJob(JobType.EXCAVATOR)) {
            boolean eligible = mcMMO.getChunkManager().isEligible(e.getBlock());
            if (eligible) {
                double pay = getExcavatorBlockBreakPay(type);
                if (pay > 0) {
                    JobUtils.awardJob(player, JobType.EXCAVATOR, pay);
                }
            }
        }

        // LUMBERJACK rewards (block break)
        if (jobData.hasJob(JobType.LUMBERJACK)) {
            boolean eligible = mcMMO.getChunkManager().isEligible(e.getBlock());
            if (eligible) {
                double pay = getLumberjackBreakPay(type);
                if (pay > 0) {
                    JobUtils.awardJob(player, JobType.LUMBERJACK, pay);
                }
            }
        }

        // FARMER rewards (block break - crops)
        // Note: mcMMO eligibility is NOT used here because crops are always planted by players,
        // causing isEligible() to return false for every crop block. Maturity checks in
        // getFarmerBreakPay() and the isRecentlyPlaced() check for sugar cane/cactus handle anti-exploit.
        if (jobData.hasJob(JobType.FARMER)) {
            double pay = getFarmerBreakPay(e.getBlock());
            if (pay > 0) {
                JobUtils.awardJob(player, JobType.FARMER, pay);
            }
        }
    }

    private double getMinerPay(Material type) {
        return switch (type) {
            case STONE, DEEPSLATE, COBBLESTONE, COBBLED_DEEPSLATE -> 0.05;
            case ANDESITE, DIORITE, GRANITE, TUFF, CALCITE, DRIPSTONE_BLOCK,
                 BASALT, SMOOTH_BASALT, BLACKSTONE, END_STONE, SULFUR, CINNABAR -> 0.07;
            case NETHERRACK -> 0.03;
            case COPPER_ORE, DEEPSLATE_COPPER_ORE -> 1.90;
            case COAL_ORE, DEEPSLATE_COAL_ORE -> 1.90;
            case IRON_ORE, DEEPSLATE_IRON_ORE -> 3.85;
            case GOLD_ORE, DEEPSLATE_GOLD_ORE, NETHER_GOLD_ORE -> 5.75;
            case LAPIS_ORE, DEEPSLATE_LAPIS_ORE -> 2.90;
            case REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE -> 2.40;
            case NETHER_QUARTZ_ORE -> 2.40;
            case EMERALD_ORE, DEEPSLATE_EMERALD_ORE -> 38.00;
            case DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE -> 24.00;
            case ANCIENT_DEBRIS -> 75.00;
            case LARGE_AMETHYST_BUD -> 4.80;
            default -> 0;
        };
    }

    private double getExcavatorBlockBreakPay(Material type) {
        return switch (type) {
            case DIRT, COARSE_DIRT, ROOTED_DIRT, PODZOL, MYCELIUM -> 0.05;
            case SAND, RED_SAND -> 0.05;
            case GRAVEL -> 0.05;
            case CLAY -> 0.10;
            case MUD, MUDDY_MANGROVE_ROOTS -> 0.05;
            case SOUL_SAND, SOUL_SOIL -> 0.07;
            case SNOW_BLOCK -> 0.05;
            default -> 0;
        };
    }

    private double getLumberjackBreakPay(Material type) {
        if (LOG_MATERIALS.contains(type)) {
            return 2.90;
        }
        if (STRIPPED_LOG_MATERIALS.contains(type)) {
            return 1.90;
        }
        if (type == Material.BAMBOO_BLOCK) {
            return 1.45;
        }
        if (MUSHROOM_BLOCK_MATERIALS.contains(type)) {
            return 1.90;
        }
        if (LEAF_MATERIALS.contains(type)) {
            return 0.08;
        }
        return 0;
    }

    private double getFarmerBreakPay(Block block) {
        Material type = block.getType();
        return switch (type) {
            case WHEAT -> isMature(block) ? 1.20 : 0;
            case CARROTS -> isMature(block) ? 0.60 : 0;
            case POTATOES -> isMature(block) ? 0.60 : 0;
            case BEETROOTS -> isMature(block) ? 1.45 : 0;
            case NETHER_WART -> isMature(block) ? 1.80 : 0;
            case COCOA -> isMature(block) ? 1.20 : 0;
            // mcMMO marks player-placed blocks, so a placed pumpkin or melon pays nothing when broken
            case MELON, PUMPKIN -> mcMMO.getChunkManager().isEligible(block) ? 2.40 : 0;
            case SWEET_BERRY_BUSH -> isMature(block) ? 0.95 : 0;
            case CAVE_VINES, CAVE_VINES_PLANT -> hasGlowBerries(block) ? 0.73 : 0;
            case SUGAR_CANE -> !JobUtils.isRecentlyPlaced(JobUtils.toLocationKey(block.getX(), block.getY(), block.getZ())) ? 1.90 : 0;
            case CACTUS -> !JobUtils.isRecentlyPlaced(JobUtils.toLocationKey(block.getX(), block.getY(), block.getZ())) ? 1.90 : 0;
            case HAY_BLOCK -> mcMMO.getChunkManager().isEligible(block) ? 1.20 : 0;
            default -> 0;
        };
    }

    private boolean isMature(Block block) {
        if (block.getType() == Material.MELON || block.getType() == Material.PUMPKIN) {
            return true;
        }
        if (block.getBlockData() instanceof Ageable ageable) {
            return ageable.getAge() >= ageable.getMaximumAge();
        }
        return false;
    }

    private boolean hasGlowBerries(Block block) {
        if (block.getBlockData() instanceof CaveVinesPlant cvp) {
            return cvp.isBerries();
        }
        if (block.getBlockData() instanceof CaveVines cv) {
            return cv.isBerries();
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // BUILDER
    // -------------------------------------------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent e) {
        Player player = e.getPlayer();
        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }

        Block block = e.getBlockPlaced();
        if (!hasChunkPermission(player, block.getChunk(), DominionPermission.BUILD)) {
            return;
        }
        long locationKey = JobUtils.toLocationKey(block.getX(), block.getY(), block.getZ());

        // Check BEFORE tracking whether this location was recently placed by anyone
        boolean wasRecentlyPlaced = JobUtils.isRecentlyPlaced(locationKey);
        // Track for all players (needed for anti-exploit regardless of job)
        JobUtils.trackPlacedBlock(player.getUniqueId(), locationKey);

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap)) {
            return;
        }
        if (!ap.getJobData().hasJob(JobType.BUILDER)) {
            return;
        }
        if (wasRecentlyPlaced) {
            return;
        }

        Material mat = block.getType();
        if (isBuildableBlock(mat)) {
            JobUtils.queueBuilderPay(player, block, mat, 1.00);
        }
    }

    /**
     * Pays Builders for using a shovel to turn a natural block into a dirt path.
     * The event fires before the block changes, so the pay is held against DIRT_PATH rather than the current type.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onDirtPathCreate(EntityChangeBlockEvent e) {
        if (e.getTo() != Material.DIRT_PATH || !(e.getEntity() instanceof Player player)) {
            return;
        }
        if (!AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            return;
        }

        Block block = e.getBlock();
        if (!hasChunkPermission(player, block.getChunk(), DominionPermission.BUILD)) {
            return;
        }
        // Player-placed blocks already pay when placed
        if (!mcMMO.getChunkManager().isEligible(block)) {
            return;
        }
        // Marked for all players so that tilling and trampling the path back into dirt cannot pay again
        mcMMO.getChunkManager().setIneligible(block);
        QuestUtils.progress(player, QuestTrigger.DIRT_PATH, Material.DIRT_PATH.name(), 1);

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.BUILDER)) {
            return;
        }
        JobUtils.queueBuilderPay(player, block, Material.DIRT_PATH, 0.25);
    }

    private boolean isBuildableBlock(Material mat) {
        return mat.isBlock() && mat.isSolid() && !mat.isAir()
                && mat != Material.BEDROCK
                && mat != Material.BARRIER
                && mat != Material.STRUCTURE_BLOCK
                && mat != Material.STRUCTURE_VOID
                && mat != Material.COMMAND_BLOCK
                && mat != Material.CHAIN_COMMAND_BLOCK
                && mat != Material.REPEATING_COMMAND_BLOCK
                && mat != Material.JIGSAW;
    }

    // -------------------------------------------------------------------------
    // FARMER - PlayerInteract (honey)
    // -------------------------------------------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent e) {
        Player player = e.getPlayer();
        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }
        if (Objects.isNull(e.getClickedBlock())) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap)) {
            return;
        }

        Block clickedBlock = e.getClickedBlock();
        Material blockType = clickedBlock.getType();
        ItemStack inHand = e.getItem();
        if (Objects.isNull(inHand)) {
            return;
        }

        // Farmer: collect honey (bottle) or honeycomb (shears) from beehives
        if ((blockType == Material.BEEHIVE || blockType == Material.BEE_NEST)
                && mcMMO.getChunkManager().isEligible(clickedBlock)
                && ap.getJobData().hasJob(JobType.FARMER)
                && hasChunkPermission(player, clickedBlock.getChunk(), DominionPermission.MISC_INTERACT)) {
            if (inHand.getType() == Material.GLASS_BOTTLE) {
                JobUtils.awardJob(player, JobType.FARMER, 12.00);
            } else if (inHand.getType() == Material.SHEARS) {
                JobUtils.awardJob(player, JobType.FARMER, 9.60);
            }
        }

        // Excavator: brushing suspicious blocks (one reward per block, 60s cooldown)
        if ((blockType == Material.SUSPICIOUS_SAND || blockType == Material.SUSPICIOUS_GRAVEL)
                && inHand.getType() == Material.BRUSH
                && mcMMO.getChunkManager().isEligible(clickedBlock)
                && ap.getJobData().hasJob(JobType.EXCAVATOR)
                && hasChunkPermission(player, clickedBlock.getChunk(), DominionPermission.MISC_INTERACT)) {
            long key = JobUtils.toLocationKey(clickedBlock.getX(), clickedBlock.getY(), clickedBlock.getZ());
            long now = System.currentTimeMillis();
            Long lastRewarded = rewardedSuspiciousBlocks.get(key);
            if (Objects.isNull(lastRewarded) || now - lastRewarded >= SUSPICIOUS_REWARD_COOLDOWN_MS) {
                rewardedSuspiciousBlocks.put(key, now);
                JobUtils.awardJob(player, JobType.EXCAVATOR, 2.50);
            }
        }
    }

    // -------------------------------------------------------------------------
    // FARMER - Animal husbandry (milking, mushroom stew)
    // -------------------------------------------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void onPlayerInteractEntityFarmer(PlayerInteractEntityEvent e) {
        Player player = e.getPlayer();
        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.FARMER)) {
            return;
        }

        Entity entity = e.getRightClicked();
        ItemStack inHand = player.getInventory().getItem(e.getHand());
        if (Objects.isNull(inHand)) {
            return;
        }

        double pay = 0;
        // Milking: cow, mooshroom (Cow subclass), or goat with empty bucket
        if ((entity instanceof Cow || entity instanceof Goat) && inHand.getType() == Material.BUCKET) {
            pay = 4.80;
        } else if (entity instanceof MushroomCow && inHand.getType() == Material.BOWL) {
            // Mushroom stew: mooshroom with empty bowl
            pay = 9.60;
        }

        if (pay <= 0) {
            return;
        }

        if (!hasChunkPermission(player, entity.getLocation().getChunk(), DominionPermission.MISC_INTERACT)) {
            return;
        }

        // Per-entity cooldown to prevent repeatedly milking the same animal
        UUID entityId = entity.getUniqueId();
        long now = System.currentTimeMillis();
        Long last = milkingCooldowns.get(entityId);
        if (Objects.nonNull(last) && now - last < MILKING_COOLDOWN_MS) {
            return;
        }
        milkingCooldowns.put(entityId, now);

        JobUtils.awardJob(player, JobType.FARMER, pay);
    }

    // -------------------------------------------------------------------------
    // FARMER - Shearing (sheep, mooshroom)
    // -------------------------------------------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void onPlayerShearFarmer(PlayerShearEntityEvent e) {
        Player player = e.getPlayer();
        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.FARMER)) {
            return;
        }

        Entity entity = e.getEntity();
        double pay;

        if (entity instanceof Sheep sheep) {
            // isSheared() means it has no wool yet - skip
            if (sheep.isSheared()) {
                return;
            }
            pay = 6.00;
        } else if (entity instanceof MushroomCow) {
            pay = 12.00;
        } else {
            return;
        }

        if (!hasChunkPermission(player, entity.getLocation().getChunk(), DominionPermission.MISC_INTERACT)) {
            return;
        }

        JobUtils.awardJob(player, JobType.FARMER, pay);
    }

    // -------------------------------------------------------------------------
    // FARMER / HUNTER - Entity Death
    // -------------------------------------------------------------------------

    @EventHandler
    public void onEntityDeath(EntityDeathEvent e) {
        LivingEntity entity = e.getEntity();
        Player killer = getPlayerKiller(entity);
        if (Objects.isNull(killer)) {
            return;
        }

        String worldName = killer.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(killer.getUniqueId());
        if (Objects.isNull(ap)) {
            return;
        }
        JobData jobData = ap.getJobData();

        boolean fromSpawner = entity.getEntitySpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER;

        // Passive mob: both FARMER and HUNTER
        if (entity instanceof Animals || PASSIVE_MOB_TYPES.contains(entity.getType())) {
            if (jobData.hasJob(JobType.FARMER)) {
                double pay = fromSpawner ? 1.20 * 0.25 : 1.20;
                JobUtils.awardJob(killer, JobType.FARMER, pay);
            }
            if (jobData.hasJob(JobType.HUNTER)) {
                double pay = fromSpawner ? 2.40 * 0.25 : 2.40;
                JobUtils.awardJob(killer, JobType.HUNTER, pay);
            }
            return;
        }

        // Player kill
        if (entity instanceof Player) {
            if (jobData.hasJob(JobType.HUNTER)) {
                JobUtils.awardJob(killer, JobType.HUNTER, 120.00);
            }
            return;
        }

        // Hostile mobs - HUNTER
        if (!jobData.hasJob(JobType.HUNTER)) {
            return;
        }

        double pay = getHunterMobPay(entity.getType());
        if (pay > 0) {
            double finalPay = fromSpawner ? pay * 0.25 : pay;
            JobUtils.awardJob(killer, JobType.HUNTER, finalPay);
        }
    }

    private double getHunterMobPay(EntityType type) {
        return switch (type) {
            case ZOMBIE, ZOMBIE_VILLAGER, HUSK, DROWNED -> 4.80;
            case SKELETON, STRAY -> 6.00;
            case SPIDER, CAVE_SPIDER -> 4.80;
            case CREEPER -> 8.40;
            case WITCH -> 12.00;
            case BLAZE -> 19.20;
            case GHAST -> 24.00;
            case ENDERMAN -> 3.60;
            case PIGLIN, ZOMBIFIED_PIGLIN, PIGLIN_BRUTE -> 4.80;
            case WITHER_SKELETON -> 36.00;
            case GUARDIAN -> 18.00;
            case ELDER_GUARDIAN -> 250.00;
            case SHULKER -> 14.40;
            case BREEZE -> 28.80;
            case WARDEN -> 100.00;
            default -> 0;
        };
    }

    private Player getPlayerKiller(LivingEntity entity) {
        Player directKiller = entity.getKiller();
        if (Objects.nonNull(directKiller)) {
            return directKiller;
        }
        EntityDamageEvent lastDamage = entity.getLastDamageCause();
        if (lastDamage instanceof EntityDamageByEntityEvent dmgByEntity) {
            Entity damager = dmgByEntity.getDamager();
            if (damager instanceof Player p) {
                return p;
            }
            if (damager instanceof Projectile proj) {
                ProjectileSource shooter = proj.getShooter();
                if (shooter instanceof Player p) {
                    return p;
                }
            }
        }
        // Spear lunges fire EntityDamageEvent (not ByEntity) with the player as causingEntity
        if (Objects.nonNull(lastDamage) && lastDamage.getDamageSource().getCausingEntity() instanceof Player p) {
            return p;
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // HUNTER - Fishing
    // -------------------------------------------------------------------------

    @EventHandler
    public void onPlayerFish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.CAUGHT_FISH) {
            return;
        }
        Player player = e.getPlayer();
        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.HUNTER)) {
            return;
        }

        if (!(e.getCaught() instanceof Item item)) {
            return;
        }

        ItemStack caught = item.getItemStack();
        Material mat = caught.getType();

        if (isTreasureItem(mat)) {
            JobUtils.awardJob(player, JobType.HUNTER, 36.00);
        } else if (mat == Material.COD || mat == Material.SALMON) {
            JobUtils.awardJob(player, JobType.HUNTER, 4.80);
        } else if (mat == Material.PUFFERFISH) {
            JobUtils.awardJob(player, JobType.HUNTER, 8.40);
        } else if (mat == Material.TROPICAL_FISH) {
            JobUtils.awardJob(player, JobType.HUNTER, 6.00);
        }
    }

    private boolean isTreasureItem(Material mat) {
        return mat == Material.ENCHANTED_BOOK
                || mat == Material.BOW
                || mat == Material.FISHING_ROD
                || mat == Material.SADDLE
                || mat == Material.NAME_TAG;
    }

    // -------------------------------------------------------------------------
    // LUMBERJACK - Crafting
    // -------------------------------------------------------------------------

    @EventHandler
    public void onCraftItem(CraftItemEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap)) {
            return;
        }
        JobData jobData = ap.getJobData();

        ItemStack result = e.getRecipe().getResult();
        if (Objects.isNull(result) || result.getType() == Material.AIR) {
            return;
        }
        Material mat = result.getType();
        int amount = result.getAmount();

        // LUMBERJACK crafting
        if (jobData.hasJob(JobType.LUMBERJACK)) {
            double pay = getLumberjackCraftPay(mat, amount);
            if (pay > 0) {
                JobUtils.awardJob(player, JobType.LUMBERJACK, pay);
            }
        }
    }

    @EventHandler
    public void onStonecutterResultTaken(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (e.getView().getType() != InventoryType.STONECUTTER) {
            return;
        }
        // Only award for Sawmill (stonecutter placed on wood block), identified by title
        String title = ChatColor.stripColor(e.getView().getTitle());
        if (!title.equals(ChatColor.stripColor(Lang.getFor(player, "gui.recipes.station_sawmill")))) {
            return;
        }
        if (e.getRawSlot() != 1) {
            return; // slot 1 is the output slot in stonecutter
        }
        ItemStack result = e.getCurrentItem();
        if (Objects.isNull(result) || result.getType() == Material.AIR) {
            return;
        }
        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.LUMBERJACK)) {
            return;
        }
        Material mat = result.getType();
        int amount = result.getAmount();
        double pay = getLumberjackCraftPay(mat, amount);
        if (pay > 0) {
            JobUtils.awardJob(player, JobType.LUMBERJACK, pay);
        }
    }

    private double getLumberjackCraftPay(Material mat, int amount) {
        if (isWoodenPlanks(mat)) {
            return 1.20 * amount;
        }
        if (isWoodenStairs(mat)) {
            return 2.40 * amount;
        }
        if (isWoodenSlab(mat)) {
            return 1.20 * amount;
        }
        if (isWoodenDoor(mat)) {
            return 4.80;
        }
        if (isWoodenTrapdoor(mat)) {
            return 3.60;
        }
        if (isFence(mat)) {
            return 2.90;
        }
        if (isFenceGate(mat)) {
            return 2.90;
        }
        if (isWoodenPressurePlate(mat)) {
            return 2.40;
        }
        if (isWoodenButton(mat)) {
            return 1.90;
        }
        if (mat == Material.CHISELED_BOOKSHELF) {
            return 6.00;
        }
        return 0;
    }

    private boolean isWoodenPlanks(Material mat) {
        return mat.name().endsWith("_PLANKS");
    }

    private boolean isWoodenStairs(Material mat) {
        String name = mat.name();
        return name.endsWith("_STAIRS") && isWoodType(name);
    }

    private boolean isWoodenSlab(Material mat) {
        String name = mat.name();
        return name.endsWith("_SLAB") && isWoodType(name);
    }

    private boolean isWoodenDoor(Material mat) {
        String name = mat.name();
        return name.endsWith("_DOOR") && isWoodType(name);
    }

    private boolean isWoodenTrapdoor(Material mat) {
        String name = mat.name();
        return name.endsWith("_TRAPDOOR") && isWoodType(name);
    }

    private boolean isFence(Material mat) {
        String name = mat.name();
        return name.endsWith("_FENCE") && !name.endsWith("_FENCE_GATE");
    }

    private boolean isFenceGate(Material mat) {
        return mat.name().endsWith("_FENCE_GATE");
    }

    private boolean isWoodenPressurePlate(Material mat) {
        String name = mat.name();
        return name.endsWith("_PRESSURE_PLATE") && isWoodType(name);
    }

    private boolean isWoodenButton(Material mat) {
        String name = mat.name();
        return name.endsWith("_BUTTON") && isWoodType(name);
    }

    private boolean isWoodType(String name) {
        return name.startsWith("OAK") || name.startsWith("SPRUCE") || name.startsWith("BIRCH")
                || name.startsWith("JUNGLE") || name.startsWith("ACACIA") || name.startsWith("DARK_OAK")
                || name.startsWith("MANGROVE") || name.startsWith("CHERRY") || name.startsWith("BAMBOO")
                || name.startsWith("CRIMSON") || name.startsWith("WARPED");
    }

    // -------------------------------------------------------------------------
    // ALCHEMIST - Smithing table, Grindstone, Anvil (InventoryClickEvent)
    // -------------------------------------------------------------------------

    @EventHandler
    public void onInventoryClickSmith(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap)) {
            return;
        }
        JobData jobData = ap.getJobData();

        // ALCHEMIST - Grindstone
        if (e.getView().getType() == InventoryType.GRINDSTONE && e.getRawSlot() == 2) {
            ItemStack result = e.getCurrentItem();
            if (Objects.isNull(result) || result.getType() == Material.AIR) {
                return;
            }
            if (jobData.hasJob(JobType.ALCHEMIST)) {
                // Check if any input item had enchantments
                ItemStack input1 = e.getView().getTopInventory().getItem(0);
                ItemStack input2 = e.getView().getTopInventory().getItem(1);
                boolean hadEnchants = (Objects.nonNull(input1) && !input1.getEnchantments().isEmpty())
                        || (Objects.nonNull(input2) && !input2.getEnchantments().isEmpty());
                if (hadEnchants) {
                    JobUtils.awardJob(player, JobType.ALCHEMIST, 14.40);
                }
            }
        }

        // ALCHEMIST - Anvil
        if (e.getView().getType() == InventoryType.ANVIL && e.getRawSlot() == 2) {
            ItemStack result = e.getCurrentItem();
            if (Objects.isNull(result) || result.getType() == Material.AIR) {
                return;
            }
            if (jobData.hasJob(JobType.ALCHEMIST)) {
                ItemStack sacrifice = e.getView().getTopInventory().getItem(1);
                if (Objects.nonNull(sacrifice) && sacrifice.getType() == Material.ENCHANTED_BOOK) {
                    JobUtils.awardJob(player, JobType.ALCHEMIST, 19.20);
                } else if (!result.getEnchantments().isEmpty()) {
                    JobUtils.awardJob(player, JobType.ALCHEMIST, 19.20);
                } else {
                    // Rename only
                    JobUtils.awardJob(player, JobType.ALCHEMIST, 4.80);
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // ALCHEMIST - Enchanting table
    // -------------------------------------------------------------------------

    @EventHandler
    public void onEnchantItem(EnchantItemEvent e) {
        Player player = e.getEnchanter();
        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.ALCHEMIST)) {
            return;
        }

        JobUtils.awardJob(player, JobType.ALCHEMIST, 24.00);
    }

    // -------------------------------------------------------------------------
    // ALCHEMIST - Brewing stand tracking
    // -------------------------------------------------------------------------

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player player)) {
            return;
        }
        if (e.getInventory().getType() != InventoryType.BREWING) {
            return;
        }

        Location loc = e.getInventory().getLocation();
        if (Objects.isNull(loc)) {
            return;
        }
        activeBrewing.put(loc, player.getUniqueId());
    }

    @EventHandler
    public void onBrew(BrewEvent e) {
        BrewerInventory brewer = e.getContents();
        Location loc = brewer.getLocation();
        if (Objects.isNull(loc)) {
            return;
        }
        if (Objects.isNull(loc.getWorld()) || !AranarthUtils.isSurvivalWorld(loc.getWorld().getName())) {
            return;
        }

        UUID brewerUuid = activeBrewing.remove(loc);
        if (Objects.isNull(brewerUuid)) {
            return;
        }

        Player player = Bukkit.getPlayer(brewerUuid);
        if (Objects.isNull(player)) {
            return;
        }

        ItemStack ingredient = brewer.getIngredient();
        QuestEventListener.onBrewed(player, Objects.isNull(ingredient) ? Material.AIR : ingredient.getType(), e.getResults());

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.ALCHEMIST)) {
            return;
        }

        // Count filled output slots (slots 0-2)
        int bottles = 0;
        for (int slot = 0; slot <= 2; slot++) {
            ItemStack item = brewer.getItem(slot);
            if (Objects.nonNull(item) && item.getType() != Material.AIR) {
                bottles++;
            }
        }
        for (int i = 0; i < bottles; i++) {
            JobUtils.awardJob(player, JobType.ALCHEMIST, 19.20);
        }
    }

    // -------------------------------------------------------------------------
    // ALCHEMIST - BreweryX brewed alcohol
    // -------------------------------------------------------------------------

    @EventHandler
    public void onBrewModify(BrewModifyEvent e) {
        if (e.getType() != BrewModifyEvent.Type.FILL) {
            return;
        }

        Player player = e.getPlayer();
        if (Objects.isNull(player)) {
            return;
        }
        if (!AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.ALCHEMIST)) {
            return;
        }

        JobUtils.awardJob(player, JobType.ALCHEMIST, 48.00);
    }

    // -------------------------------------------------------------------------
    // ALCHEMIST - Using potions (drinking, throwing splash and lingering)
    // -------------------------------------------------------------------------

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPotionDrink(PlayerItemConsumeEvent e) {
        ItemStack item = e.getItem();
        if (item.getType() != Material.POTION) {
            return;
        }
        awardPotionUse(e.getPlayer(), item, 4.80);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPotionThrow(ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof ThrownPotion thrownPotion)) {
            return;
        }
        if (!(thrownPotion.getShooter() instanceof Player player)) {
            return;
        }
        ItemStack item = thrownPotion.getItem();
        double pay = item.getType() == Material.LINGERING_POTION ? 9.60 : 4.80;
        awardPotionUse(player, item, pay);
    }

    private void awardPotionUse(Player player, ItemStack item, double pay) {
        // Creative potions are free, so they never pay
        if (player.getGameMode() != GameMode.SURVIVAL) {
            return;
        }
        if (!AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            return;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.ALCHEMIST)) {
            return;
        }
        if (!isBrewedPotion(item)) {
            return;
        }
        JobUtils.awardJob(player, JobType.ALCHEMIST, pay);
    }

    /**
     * Determines whether the potion is a vanilla brewed potion with an effect.
     *
     * @param item The potion item.
     * @return Whether using the potion should pay Alchemists.
     */
    private boolean isBrewedPotion(ItemStack item) {
        if (Objects.isNull(item) || !(item.getItemMeta() instanceof PotionMeta meta)) {
            return false;
        }
        if (meta.hasCustomEffects() || Objects.nonNull(Brew.get(item))) {
            return false;
        }
        PotionType baseType = meta.getBasePotionType();
        return Objects.nonNull(baseType) && !baseType.getPotionEffects().isEmpty();
    }

    // -------------------------------------------------------------------------
    // EXPLORER - Travel
    // -------------------------------------------------------------------------

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent e) {
        if (e.getFrom().getBlockX() == e.getTo().getBlockX()
                && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) {
            return;
        }

        Player player = e.getPlayer();
        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }
        // Teleports only pay for actively moving, never for the distance jumped
        if (!AranarthUtils.isActiveTravel(player, e.getFrom(), e.getTo())) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.EXPLORER)) {
            return;
        }

        // Must be on ground, not in water, not flying
        // A rider's own ground state is never updated while mounted, so the mount's is used instead
        Entity vehicle = player.getVehicle();
        Entity grounded = Objects.nonNull(vehicle) ? vehicle : player;
        if (!grounded.isOnGround()) {
            return;
        }
        if (grounded.isInWater()) {
            return;
        }
        if (player.isFlying() || player.isGliding()) {
            return;
        }

        if (vehicle instanceof AbstractHorse) {
            JobUtils.awardJob(player, JobType.EXPLORER, 0.50);
        } else if (Objects.isNull(vehicle)) {
            JobUtils.awardJob(player, JobType.EXPLORER, 0.25);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent e) {
        AranarthUtils.markTeleported(e.getPlayer().getUniqueId());
    }

    /**
     * Pays Explorers for time spent actively moving on their /mount, called every tick by the mount movement loop.
     *
     * @param rider The player riding the mount.
     * @param mount The mount entity.
     * @param hasInput Whether the rider is currently pressing a movement key.
     */
    public static void trackMountTravel(Player rider, LivingEntity mount, boolean hasInput) {
        UUID riderId = rider.getUniqueId();
        AranarthPlayer ap = AranarthUtils.getPlayer(riderId);
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.EXPLORER)
                || !AranarthUtils.isSurvivalWorld(mount.getWorld().getName())) {
            mountTravelStates.remove(riderId);
            return;
        }

        long tick = mount.getWorld().getGameTime();
        Location current = mount.getLocation();
        MountTravelState state = mountTravelStates.get(riderId);

        // Start fresh after dismounting, changing worlds or teleporting
        if (Objects.isNull(state) || tick - state.lastTick != 1
                || state.lastLocation.getWorld() != current.getWorld()
                || horizontalDistanceSquared(state.lastLocation, current) > MOUNT_MAX_TICK_DISTANCE * MOUNT_MAX_TICK_DISTANCE) {
            state = new MountTravelState();
            state.samples.addLast(current);
            state.lastLocation = current;
            state.lastTick = tick;
            mountTravelStates.put(riderId, state);
            return;
        }

        if (hasInput && horizontalDistanceSquared(state.lastLocation, current) > 0.0001) {
            state.activeTicks++;
        }
        state.lastLocation = current;
        state.lastTick = tick;

        // Once per second, check the mount covered enough ground over the window and pay for the active time
        state.ticksSinceSample++;
        if (state.ticksSinceSample < 20) {
            return;
        }
        state.ticksSinceSample = 0;
        state.samples.addLast(current);
        if (state.samples.size() > MOUNT_STALL_WINDOW_SECONDS + 1) {
            state.samples.removeFirst();
        }
        // Not enough history yet, keep accumulating so the first few seconds are paid once the window fills
        if (state.samples.size() <= MOUNT_STALL_WINDOW_SECONDS) {
            return;
        }
        if (horizontalDistanceSquared(state.samples.peekFirst(), current) < MOUNT_STALL_MIN_DISTANCE * MOUNT_STALL_MIN_DISTANCE) {
            state.activeTicks = 0;
            return;
        }
        if (state.activeTicks > 0) {
            JobUtils.awardJob(rider, JobType.EXPLORER, MOUNT_PAY_PER_SECOND * state.activeTicks / 20.0);
            state.activeTicks = 0;
        }
    }

    /**
     * Clears the player's /mount travel tracking.
     *
     * @param uuid The player's UUID.
     */
    public static void clearMountTravel(UUID uuid) {
        mountTravelStates.remove(uuid);
    }

    private static double horizontalDistanceSquared(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    // -------------------------------------------------------------------------
    // EXPLORER - Chest opening
    // -------------------------------------------------------------------------

    @EventHandler
    public void onInventoryOpenExplorer(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player player)) {
            return;
        }
        if (e.getInventory().getType() != InventoryType.CHEST
                && e.getInventory().getType() != InventoryType.BARREL) {
            return;
        }

        String worldName = player.getWorld().getName();
        if (!AranarthUtils.isSurvivalWorld(worldName)) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || !ap.getJobData().hasJob(JobType.EXPLORER)) {
            return;
        }

        Location loc = e.getInventory().getLocation();
        if (Objects.isNull(loc)) {
            return;
        }

        Block block = loc.getBlock();
        if (!mcMMO.getChunkManager().isEligible(block)) {
            return;
        }
        if (!hasChunkPermission(player, block.getChunk(), DominionPermission.CONTAINER)) {
            return;
        }
        BlockState state = block.getState();

        // Check if claimed already via PDC
        if (state instanceof TileState tileState) {
            if (tileState.getPersistentDataContainer().has(EXPLORER_CHEST_CLAIMED_KEY, PersistentDataType.BYTE)) {
                return;
            }
            // Tag as claimed
            tileState.getPersistentDataContainer().set(EXPLORER_CHEST_CLAIMED_KEY, PersistentDataType.BYTE, (byte) 1);
            tileState.update();
        } else {
            return;
        }

        // Determine dimension for pay
        String world = worldName.toLowerCase();
        double pay;
        if (world.contains("nether")) {
            pay = 150.00;
        } else if (world.contains("end") || world.contains("the_end")) {
            pay = 250.00;
        } else {
            pay = 100.00;
        }

        JobUtils.awardJob(player, JobType.EXPLORER, pay);
    }
}
