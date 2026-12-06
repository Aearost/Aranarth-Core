package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.JobType;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.JobData;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class JobUtils {

    private static final double[] LEVEL_MULTIPLIERS = {
            1.00, 1.05, 1.12, 1.25, 1.50, 2.00, 3.00, 5.00, 7.50, 10.00
    };

    private static final long[] XP_REQUIRED = {
            200000, 275000, 375000, 515000, 700000, 950000, 1300000, 1800000, 2500000
    };

    // Builder anti-exploit: Map<playerUUID, Set<blockLocationKey>>
    private static final Map<UUID, Set<Long>> placedBlockLocations = new HashMap<>();
    // Builder pay is only given for blocks that are still in place after this delay
    public static final long BUILDER_PAY_DELAY_MS = 3 * 60 * 1000L;
    private static final ArrayDeque<PendingBuild> pendingBuilds = new ArrayDeque<>();
    public static final long EARNINGS_SUMMARY_INTERVAL_MS = 10 * 1000L;
    private static final Map<UUID, Double> recentEarnings = new HashMap<>();
    private static final Map<UUID, Long> earningsWindowStart = new HashMap<>();
    private static final Set<UUID> afkEarningsWindow = new HashSet<>();
    public static final double AFK_PAY_MULTIPLIER = 0.25;

    /**
     * A placed block whose Builder pay is held until it has stayed in place long enough.
     */
    private record PendingBuild(UUID playerUuid, UUID worldUuid, int x, int y, int z, Material material,
            double basePay, long placedAt, boolean isAfk) {
    }

    private static final long JOIN_COOLDOWN_MS = 3_600_000L; // 1 hour

    /**
     * Players can leave a job at any time, but must wait after leaving one before joining another.
     *
     * @param ap The player.
     * @return The time left before the player can join a job, or 0 if they can join now.
     */
    public static long getJoinCooldownRemaining(AranarthPlayer ap) {
        if (ap.isInAdminMode()) {
            return 0;
        }
        long remaining = JOIN_COOLDOWN_MS - (System.currentTimeMillis() - ap.getJobData().getLastLeftAt());
        return Math.max(0, remaining);
    }

    /**
     * @param remaining The cooldown left, in milliseconds.
     * @return The cooldown formatted as "1h 5m" or "12m".
     */
    public static String formatCooldown(long remaining) {
        long totalMinutes = Math.max(1, (remaining + 59_999L) / 60_000L);
        long hours = totalMinutes / 60;
        long minutes = totalMinutes % 60;
        return hours > 0 ? hours + "h " + minutes + "m" : minutes + "m";
    }

    public static int getMaxJobs(int rank) {
        if (rank >= 8) {
            return 5;
        }
        if (rank >= 6) {
            return 4;
        }
        if (rank >= 4) {
            return 3;
        }
        if (rank >= 2) {
            return 2;
        }
        return 1;
    }

    public static double getLevelMultiplier(int level) {
        int idx = Math.max(0, Math.min(level - 1, LEVEL_MULTIPLIERS.length - 1));
        return LEVEL_MULTIPLIERS[idx];
    }

    public static int computeLevel(double totalXp) {
        int level = 1;
        double remaining = totalXp;
        for (long threshold : XP_REQUIRED) {
            if (remaining < threshold) {
                break;
            }
            remaining -= threshold;
            level++;
            if (level >= 10) {
                return 10;
            }
        }
        return level;
    }

    public static double computeWithinLevelXp(double totalXp) {
        double remaining = totalXp;
        for (long threshold : XP_REQUIRED) {
            if (remaining < threshold) {
                return remaining;
            }
            remaining -= threshold;
        }
        return 0;
    }

    public static long getXpRequired(int level) {
        if (level <= 0 || level > 9) {
            return -1;
        }
        return XP_REQUIRED[level - 1];
    }

    public static double getRankPayMultiplier(int rank) {
        return switch (rank) {
            case 0 -> 1.00;
            case 1 -> 1.05;
            case 2 -> 1.15;
            case 3 -> 1.30;
            case 4 -> 1.50;
            case 5 -> 1.75;
            case 6 -> 2.00;
            case 7 -> 2.25;
            default -> 2.50;
        };
    }

    public static void awardJob(Player player, JobType job, double basePay) {
        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap)) {
            return;
        }
        awardJob(player, ap, job, basePay, AranarthUtils.isAfk(ap));
    }

    /**
     * Awards job pay and XP, reducing both if the player is AFK.
     *
     * @param player The player.
     * @param ap The player's AranarthPlayer.
     * @param job The job being paid.
     * @param basePay The base pay before multipliers.
     * @param isAfk Whether the player was AFK when they performed the action.
     */
    private static void awardJob(Player player, AranarthPlayer ap, JobType job, double basePay, boolean isAfk) {
        // Jobs only pay in the survival worlds, never in the arena, creative or other worlds
        if (!AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            return;
        }
        JobData jobData = ap.getJobData();
        if (!jobData.hasJob(job)) {
            return;
        }

        int level = jobData.getLevel(job);
        double levelMultiplier = getLevelMultiplier(level);
        double rankMultiplier = getRankPayMultiplier(ap.getRank());
        double actualPay = basePay * levelMultiplier * rankMultiplier;
        // The Aquinvor rainbow increases job earnings, but not job XP
        if (AranarthUtils.isRainbowActive()) {
            actualPay *= AranarthUtils.RAINBOW_MULTIPLIER;
        }
        if (isAfk) {
            actualPay *= AFK_PAY_MULTIPLIER;
        }

        ap.setBalance(ap.getBalance() + actualPay);
        PersistenceUtils.saveAranarthPlayerImmediately(player.getUniqueId());
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishBalanceAdjust(player.getUniqueId(), actualPay);
        }
        trackEarnings(player.getUniqueId(), actualPay, isAfk);

        if (level < 10) {
            double xpGain = basePay * 100;
            if (isAfk) {
                xpGain *= AFK_PAY_MULTIPLIER;
            }
            jobData.addTotalXp(job, xpGain);
            int newLevel = jobData.getLevel(job);
            for (int lvl = level + 1; lvl <= newLevel; lvl++) {
                handleLevelUp(player, ap, job, lvl);
            }
        }

        AranarthUtils.setPlayer(player.getUniqueId(), ap);
    }

    public static void handleLevelUp(Player player, AranarthPlayer ap, JobType job, int newLevel) {
        String nickname = ap.getNickname();

        player.sendTitle(
                ChatUtils.translateToColor(Lang.getFor(player, "jobs.level_up_title")),
                ChatUtils.translateToColor(Lang.getFor(player, "jobs.level_up_subtitle", "job", Lang.key(job.getNameKey()), "level", newLevel)),
                10, 60, 20
        );

        Lang.broadcast("jobs.level_up_broadcast", "player", nickname, "level", newLevel, "job", Lang.key(job.getNameKey()));
    }

    /**
     * Holds the Builder pay for a block until it has stayed as the expected material for BUILDER_PAY_DELAY_MS.
     */
    public static void queueBuilderPay(Player player, Block block, Material expectedMaterial, double basePay) {
        // Whether they were AFK is decided when the block is placed, not when the delayed pay is given
        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        boolean isAfk = AranarthUtils.isAfk(ap);
        pendingBuilds.addLast(new PendingBuild(player.getUniqueId(), block.getWorld().getUID(), block.getX(), block.getY(),
                block.getZ(), expectedMaterial, basePay, System.currentTimeMillis(), isAfk));
    }

    /**
     * Pays Builders for every held block that is still in place after the delay.
     */
    public static void processPendingBuilderPay() {
        long now = System.currentTimeMillis();
        Map<UUID, Double> payByPlayer = new HashMap<>();
        Map<UUID, Double> afkPayByPlayer = new HashMap<>();
        while (!pendingBuilds.isEmpty() && now - pendingBuilds.peekFirst().placedAt() >= BUILDER_PAY_DELAY_MS) {
            PendingBuild build = pendingBuilds.pollFirst();
            World world = Bukkit.getWorld(build.worldUuid());
            if (Objects.isNull(world)) {
                continue;
            }
            // An unloaded chunk cannot have been changed since it unloaded, so only loaded chunks are checked
            if (world.isChunkLoaded(build.x() >> 4, build.z() >> 4)
                    && world.getBlockAt(build.x(), build.y(), build.z()).getType() != build.material()) {
                continue;
            }
            (build.isAfk() ? afkPayByPlayer : payByPlayer).merge(build.playerUuid(), build.basePay(), Double::sum);
        }
        payPendingBuilders(payByPlayer, false);
        payPendingBuilders(afkPayByPlayer, true);
    }

    private static void payPendingBuilders(Map<UUID, Double> payByPlayer, boolean isAfk) {
        for (Map.Entry<UUID, Double> entry : payByPlayer.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            AranarthPlayer ap = AranarthUtils.getPlayer(entry.getKey());
            if (Objects.nonNull(player) && Objects.nonNull(ap)) {
                awardJob(player, ap, JobType.BUILDER, entry.getValue(), isAfk);
            }
        }
    }

    /**
     * Adds job pay to the player's running total, starting a new summary window if one is not already running.
     */
    private static void trackEarnings(UUID playerUuid, double amount, boolean isAfk) {
        if (amount <= 0) {
            return;
        }
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(playerUuid);
        if (Objects.nonNull(aranarthPlayer) && aranarthPlayer.isJobsMessageDisabled()) {
            return;
        }
        recentEarnings.merge(playerUuid, amount, Double::sum);
        earningsWindowStart.putIfAbsent(playerUuid, System.currentTimeMillis());
        if (isAfk) {
            afkEarningsWindow.add(playerUuid);
        }
    }

    /**
     * Shows each player how much they earned from jobs once their summary window has elapsed.
     */
    public static void processEarningsSummaries() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Long>> iterator = earningsWindowStart.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Long> entry = iterator.next();
            UUID uuid = entry.getKey();
            Player player = Bukkit.getPlayer(uuid);
            if (Objects.isNull(player)) {
                iterator.remove();
                recentEarnings.remove(uuid);
                afkEarningsWindow.remove(uuid);
                continue;
            }
            if (now - entry.getValue() < EARNINGS_SUMMARY_INTERVAL_MS) {
                continue;
            }
            double earned = recentEarnings.getOrDefault(uuid, 0.0);
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
            boolean isMessageDisabled = Objects.nonNull(aranarthPlayer) && aranarthPlayer.isJobsMessageDisabled();
            if (earned < 0.005 || isMessageDisabled) {
                iterator.remove();
                recentEarnings.remove(uuid);
                afkEarningsWindow.remove(uuid);
                continue;
            }
            String langKey = afkEarningsWindow.remove(uuid) ? "jobs.earned_recently_afk" : "jobs.earned_recently";
            player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(
                    Lang.getFor(player, langKey, "amount", String.format(Locale.US, "%,.2f", earned)))));
            recentEarnings.put(uuid, 0.0);
            entry.setValue(now);
        }
    }

    public static void trackPlacedBlock(UUID playerUuid, long locationKey) {
        placedBlockLocations.computeIfAbsent(playerUuid, k -> new HashSet<>()).add(locationKey);
    }

    public static boolean isRecentlyPlaced(long locationKey) {
        for (Set<Long> blocks : placedBlockLocations.values()) {
            if (blocks.contains(locationKey)) {
                return true;
            }
        }
        return false;
    }

    public static void clearBuilderPlacedBlocks() {
        placedBlockLocations.clear();
    }

    public static long toLocationKey(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (long) (y & 0xFFF);
    }

    /**
     * Awards the Farmer job pay for a harvested crop block. Called by the harvest handlers that cancel the event or pick
     * by right-click, so JobEventListener never sees the harvest.
     *
     * @param player The player who harvested it.
     * @param cropType The type of the crop block.
     */
    public static void awardFarmerCropHarvest(Player player, Material cropType) {
        double pay = switch (cropType) {
            case WHEAT -> 1.20;
            case CARROTS -> 0.60;
            case POTATOES -> 0.60;
            case BEETROOTS -> 1.45;
            case NETHER_WART -> 1.80;
            case COCOA -> 1.20;
            case MELON -> 2.40;
            case PUMPKIN -> 2.40;
            case SWEET_BERRY_BUSH -> 0.95;
            case CAVE_VINES, CAVE_VINES_PLANT -> 0.73;
            case SUGAR_CANE -> 1.90;
            case CACTUS -> 1.90;
            default -> 0;
        };
        if (pay > 0) {
            awardJob(player, JobType.FARMER, pay);
        }
    }

    public static String getJobColor(JobType job) {
        return switch (job) {
            case BUILDER -> "&f&l";
            case MINER -> "&8&l";
            case EXCAVATOR -> "&6&l";
            case LUMBERJACK -> "&4&l";
            case FARMER -> "&e&l";
            case HUNTER -> "&c&l";
            case ALCHEMIST -> "&5&l";
            case EXPLORER -> "&b&l";
        };
    }

    public static Material getJobIcon(JobType job) {
        return switch (job) {
            case BUILDER -> Material.BRICKS;
            case FARMER -> Material.WHEAT;
            case MINER -> Material.IRON_PICKAXE;
            case EXCAVATOR -> Material.IRON_SHOVEL;
            case LUMBERJACK -> Material.OAK_LOG;
            case EXPLORER -> Material.COMPASS;
            case ALCHEMIST -> Material.BREWING_STAND;
            case HUNTER -> Material.BOW;
        };
    }
}
