package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.FireType;
import com.aearost.aranarthcore.enums.JobType;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.enums.Pronouns;
import com.aearost.aranarthcore.enums.WorldEvent;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.AranarthVote;
import com.aearost.aranarthcore.objects.Avatar;
import com.aearost.aranarthcore.objects.BlacklistPreset;
import com.aearost.aranarthcore.objects.Boost;
import com.aearost.aranarthcore.objects.CreativePlot;
import com.aearost.aranarthcore.objects.DefenderMode;
import com.aearost.aranarthcore.objects.DefenderType;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.DominionPermissions;
import com.aearost.aranarthcore.objects.DominionRank;
import com.aearost.aranarthcore.objects.DominionResourceCategory;
import com.aearost.aranarthcore.objects.Gate;
import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.objects.JobData;
import com.aearost.aranarthcore.objects.LockedContainer;
import com.aearost.aranarthcore.objects.Mail;
import com.aearost.aranarthcore.objects.MarketDynamics;
import com.aearost.aranarthcore.objects.Mount;
import com.aearost.aranarthcore.objects.Outpost;
import com.aearost.aranarthcore.objects.Perk;
import com.aearost.aranarthcore.objects.PlayerKillDeathScore;
import com.aearost.aranarthcore.objects.PlayerQuestBoard;
import com.aearost.aranarthcore.objects.Punishment;
import com.aearost.aranarthcore.objects.Sentinel;
import com.aearost.aranarthcore.objects.Shop;
import com.aearost.aranarthcore.objects.TradeMarketData;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.OfflineBendingPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Scanner;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Provides utility methods to facilitate the reading and writing of json and
 * txt files stored in the AranarthCore plugin folder.
 */
public class PersistenceUtils {

    private static final Gson GSON = new Gson();
    private static final Gson JOB_GSON = new Gson();
    // Latest unsaved mount snapshot per player; only the newest is ever written
    private static final Map<UUID, String> pendingMountWrites = new ConcurrentHashMap<>();
    private static final Object MOUNT_WRITE_LOCK = new Object();
    // Shops saved before shops recorded their server, which this server found the sign for and saves as its own
    private static final Set<String> claimedLegacyShops = ConcurrentHashMap.newKeySet();
    // Used for one-time migration.
    private static final long[] OLD_CUMULATIVE_XP = {0, 500, 2500, 8500, 23500, 63500, 153500, 328500, 628500, 1128500};

    /**
     * Converts a stored homepad worldName (e.g. "smp:world") to the actual Bukkit world name
     * used on the current server (e.g. "world" on the SMP server).
     */
    private static String toBukkitWorldName(String storedWorldName) {
        if (AranarthCore.isSmpServer() && storedWorldName.startsWith("smp:")) {
            return storedWorldName.substring(4);
        }
        return storedWorldName;
    }

    /**
     * Runs a database sync task. If the plugin is still enabled, runs it asynchronously.
     * During shutdown (plugin disabled), runs it on the current thread to avoid the
     * "Plugin attempted to register task while disabled" error.
     */
    private static void runDbSync(Runnable task) {
        // Run synchronously when: plugin is disabled (onDisable path) OR we are in the JVM
        // shutdown hook (System.exit() path where isEnabled() may still return true but the
        // Bukkit scheduler cannot guarantee the async task will complete before JVM exit).
        if (AranarthCore.getInstance().isEnabled() && !AranarthCore.isShutdownHookMode()) {
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), task);
        } else {
            task.run();
        }
    }

    /**
     * Initializes the homes HashMap based on the contents of homes.txt.
     */
    public static void loadHomepads() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "homepads.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            String fieldName;
            String fieldValue;

            AranarthCore.getInstance().getLogger().info("Attempting to read the homepads file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();

                // Skip any commented out lines
                if (row.startsWith("#")) {
                    continue;
                }

                // homeName|worldName|x|y|z|yaw|pitch|icon
                String[] fields = row.split("\\|");

                String homeName = fields[0];
                String worldName = fields[1];
                double x = Double.parseDouble(fields[2]);
                double y = Double.parseDouble(fields[3]);
                double z = Double.parseDouble(fields[4]);
                float yaw = Float.parseFloat(fields[5]);
                float pitch = Float.parseFloat(fields[6]);
                Material icon = Material.valueOf(fields[7]);

                Location location = new Location(Bukkit.getWorld(toBukkitWorldName(worldName)), x, y, z, yaw, pitch);
                String effectiveName = (Objects.isNull(homeName) || homeName.equals("NEW")) ? "NEW" : homeName;
                AranarthUtils.getHomepads().add(new Home(effectiveName, location, icon, worldName));
            }

            AranarthCore.getInstance().getLogger().info("All homepads have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the homepads!");
        }
    }

    /**
     * Saves the contents of the homes HashMap to the homes.txt file.
     */
    public static void saveHomepads() {
        List<Home> homes = AranarthUtils.getHomepads();
        if (!homes.isEmpty()) {
            String currentPath = System.getProperty("user.dir");
            String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                    + File.separator + "homepads.txt";
            File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
            File file = new File(filePath);

            // If the directory exists
            boolean isDirectoryCreated = true;
            if (!pluginDirectory.isDirectory()) {
                isDirectoryCreated = pluginDirectory.mkdir();
            }
            if (isDirectoryCreated) {
                try {
                    // If the file isn't already there
                    if (file.createNewFile()) {
                        AranarthCore.getInstance().getLogger().info("A new homepads.txt file has been generated");
                    }
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().info("An error occurred in the creation of homepads.txt");
                }

                try {
                    FileWriter writer = new AtomicFileWriter(filePath);
                    writer.write("#homeName|worldName|x|y|z|yaw|pitch|icon\n");

                    for (Home homepad : homes) {
                        String homeName = homepad.getName();
                        String worldName = homepad.getWorldName();
                        String x = homepad.getLocation().getX() + "";
                        String y = homepad.getLocation().getY() + "";
                        String z = homepad.getLocation().getZ() + "";
                        String yaw = homepad.getLocation().getYaw() + "";
                        String pitch = homepad.getLocation().getPitch() + "";
                        String icon = homepad.getIcon().name();

                        String row = homeName + "|" + worldName + "|" + x + "|" + y + "|" + z
                                + "|" + yaw + "|" + pitch + "|" + icon + "\n";
                        writer.write(row);
                    }
                    writer.close();
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().info("There was an error in saving the homepads");
                }
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncHomepadsToDatabase);
        }
    }

    /**
     * Initializes the players HashMap based on the contents of aranarth_players.txt.
     */
    public static void loadAranarthPlayers() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "aranarth_players.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the aranarth_players file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();

                // Skip any commented out lines
                if (row.startsWith("#")) {
                    continue;
                }

                // uuid|nickname|survivalInventory|arenaInventory|creativeInventory|potions|arrows|blacklist|isDeletingBlacklistedItems|balance|rank|saint|council|architect|homes|muteEndDate|particles|perks|saintExpirationDate|isCompressingItems|votePointsSpent|firstJoinDate|pronouns
                String[] fields = row.split("\\|");
                try {
                    int lastIndex = fields.length - 1;

                    UUID uuid = UUID.fromString(fields[0]);
                    String nickname = fields[1];
                    String survivalInventory = fields[2];
                    String arenaInventory = fields[3];
                    String creativeInventory = fields[4];

                    HashMap<ItemStack, Integer> potions = new HashMap<>();
                    if (!fields[5].isEmpty()) {
                        String[] potionAsArray = fields[5].split("\\*\\*\\*");
                        for (String potionInArray : potionAsArray) {
                            String[] parts = potionInArray.split("\\*");
                            ItemStack[] potionType = new ItemStack[1];
                            try {
                                potionType = ItemUtils.itemStackArrayFromBase64(parts[0]);
                            } catch (IOException e) {
                                throw new RuntimeException("Could not decode player potions", e);
                            }
                            int amount = Integer.parseInt(parts[1]);
                            potions.put(potionType[0], amount);
                        }
                    }

                    List<ItemStack> arrows = null;
                    ItemStack[] arrowsAsItemStackArray;
                    if (!fields[6].isEmpty()) {
                        try {
                            arrowsAsItemStackArray = ItemUtils.itemStackArrayFromBase64(fields[6]);
                        } catch (IOException e) {
                            throw new RuntimeException("Could not decode player arrows", e);
                        }
                        arrows = new LinkedList<>(Arrays.asList(arrowsAsItemStackArray));
                    }

                    List<ItemStack> blacklist = null;
                    ItemStack[] blacklistAsItemStackArray;
                    if (!fields[7].isEmpty()) {
                        try {
                            blacklistAsItemStackArray = ItemUtils.itemStackArrayFromBase64(fields[7]);
                        } catch (IOException e) {
                            throw new RuntimeException("Could not decode player blacklist", e);
                        }
                        blacklist = new LinkedList<>(Arrays.asList(blacklistAsItemStackArray));
                    }

                    int blacklistingMethod = Integer.parseInt(fields[8]);
                    double balance = Double.parseDouble(fields[9]);
                    int rank = Integer.parseInt(fields[10]);
                    int saintRank = Integer.parseInt(fields[11]);
                    int councilRank = Integer.parseInt(fields[12]);
                    int architectRank = Integer.parseInt(fields[13]);

                    List<Home> homes = new ArrayList<>();
                    String[] homesStrings = null;
                    if (!fields[14].isEmpty()) {
                        homesStrings = fields[14].split("\\*\\*\\*");
                    }

                    // Only 1 empty index if no homes are set
                    if (Objects.nonNull(homesStrings)) {
                        for (String home : homesStrings) {
                            String[] homeParts = home.split("\\*");
                            if (homeParts.length < 8) {
                                AranarthCore.getInstance().getLogger().warning("Skipping malformed home entry: " + home);
                                continue;
                            }
                            String homeName = homeParts[0];
                            String fileWorldName = homeParts[1];
                            double x = Double.parseDouble(homeParts[2]);
                            double y = Double.parseDouble(homeParts[3]);
                            double z = Double.parseDouble(homeParts[4]);
                            float yaw = Float.parseFloat(homeParts[5]);
                            float pitch = Float.parseFloat(homeParts[6]);
                            Material icon = Material.valueOf(homeParts[7]);

                            // Translate old Survival-side "smp" world names to the "smp:" prefix format.
                            String savedWorldName;
                            if (fileWorldName.equals("smp")) {
                                savedWorldName = "smp:world";
                            } else if (fileWorldName.equals("smp_nether")) {
                                savedWorldName = "smp:world_nether";
                            } else if (fileWorldName.equals("smp_the_end")) {
                                savedWorldName = "smp:world_the_end";
                            } else if (fileWorldName.equals(PlotUtils.WORLD_NAME)) {
                                savedWorldName = "smp:" + PlotUtils.WORLD_NAME;
                            } else {
                                savedWorldName = fileWorldName;
                            }

                            // Resolve the Bukkit World for this server.
                            // SMP homes resolve to the local SMP world; survival homes resolve to
                            // null on the SMP server (they live on the other server).
                            World bukttiWorld;
                            if (savedWorldName.startsWith("smp:")) {
                                String smpPart = savedWorldName.substring(4);
                                String localName;
                                if (smpPart.equals("world")) {
                                    localName = AranarthCore.getSmpMainWorldName();
                                } else if (smpPart.equals("world_nether")) {
                                    localName = AranarthCore.getSmpNetherWorldName();
                                } else if (smpPart.equals("world_the_end")) {
                                    localName = AranarthCore.getSmpEndWorldName();
                                } else {
                                    localName = smpPart;
                                }
                                bukttiWorld = Bukkit.getWorld(localName);
                            } else if (AranarthCore.isSmpServer()) {
                                // Non-SMP world names don't exist on the SMP server.
                                // Keep null so CommandHome knows to cross-server transfer.
                                bukttiWorld = null;
                            } else {
                                bukttiWorld = Bukkit.getWorld(savedWorldName);
                            }

                            Location loc = new Location(bukttiWorld, x, y, z, yaw, pitch);
                            homes.add(new Home(homeName, loc, icon, savedWorldName));
                        }
                    }

                    String muteEndDate = fields[15];
                    int particles = Integer.parseInt(fields[16]);

                    String[] perksValues = fields[17].split("\\*");
                    Perk[] perkArray = Perk.values();
                    HashMap<Perk, Integer> perks = new HashMap<>();
                    for (int i = 0; i < perkArray.length && i < perksValues.length; i++) {
                        Perk perk = perkArray[i];
                        perks.put(perk, Integer.parseInt(perksValues[i]));
                    }

                    long saintExpireDate = Long.parseLong(fields[18]);
                    boolean isCompressingItems = false;
                    if (fields[19].equals("1")) {
                        isCompressingItems = true;
                    }

                    int votePointsSpent = Integer.parseInt(fields[20]);
                    int spawnBoostValue = Integer.parseInt(fields[21]);
                    boolean isUsingSpawnBoost = spawnBoostValue == 1;

                    String firstJoinDate = fields[22];

                    // Keep pronouns at the end and add before this
                    // No need to update the index as it will be dynamic
                    Pronouns pronouns = Pronouns.MALE;
                    if (fields[lastIndex].equals("F")) {
                        pronouns = Pronouns.FEMALE;
                    } else if (fields[lastIndex].equals("N")) {
                        pronouns = Pronouns.NEUTRAL;
                    }

                    AranarthUtils.addPlayer(uuid, new AranarthPlayer(Bukkit.getOfflinePlayer(uuid).getName(), nickname,
                            survivalInventory, arenaInventory, creativeInventory, potions, arrows, blacklist,
                            blacklistingMethod, balance, rank, saintRank, councilRank, architectRank, homes,
                            muteEndDate, particles, perks, saintExpireDate, isCompressingItems, votePointsSpent, isUsingSpawnBoost,
                            firstJoinDate,
                            pronouns)); // Keep pronouns at the end
                    long conquestDisbandCooldownEnd = fields.length > 24 ? Long.parseLong(fields[23]) : 0L;
                    String survivalEnderChest = fields.length > 25 ? fields[24] : "";
                    double survivalHealth = fields.length > 26 ? Double.parseDouble(fields[25]) : 20.0;
                    int survivalFoodLevel = fields.length > 27 ? Integer.parseInt(fields[26]) : 20;
                    float survivalSaturation = fields.length > 28 ? Float.parseFloat(fields[27]) : 5.0f;
                    int survivalExpLevel = fields.length > 29 ? Integer.parseInt(fields[28]) : 0;
                    float survivalExpProgress = fields.length > 30 ? Float.parseFloat(fields[29]) : 0.0f;
                    boolean isBarbarian = fields.length > 31 && fields[30].equals("1");
                    long barbarianCooldownEnd = fields.length > 32 ? Long.parseLong(fields[31]) : 0L;
                    int permanentSaintRank = fields.length > 33 ? Integer.parseInt(fields[32]) : 0;
                    String survivalEffects = fields.length > 34 ? fields[33] : "";
                    double lifeRipDrain = fields.length > 35 ? Double.parseDouble(fields[34]) : -1;
                    double lifeRipGain = fields.length > 36 ? Double.parseDouble(fields[35]) : -1;
                    AranarthUtils.getPlayer(uuid).setConquestDisbandCooldownEnd(conquestDisbandCooldownEnd);
                    AranarthUtils.getPlayer(uuid).setSurvivalEnderChest(survivalEnderChest);
                    AranarthUtils.getPlayer(uuid).setSurvivalHealth(survivalHealth);
                    AranarthUtils.getPlayer(uuid).setSurvivalFoodLevel(survivalFoodLevel);
                    AranarthUtils.getPlayer(uuid).setSurvivalSaturation(survivalSaturation);
                    AranarthUtils.getPlayer(uuid).setSurvivalExpLevel(survivalExpLevel);
                    AranarthUtils.getPlayer(uuid).setSurvivalExpProgress(survivalExpProgress);
                    AranarthUtils.getPlayer(uuid).setBarbarian(isBarbarian);
                    AranarthUtils.getPlayer(uuid).setBarbarianCooldownEnd(barbarianCooldownEnd);
                    AranarthUtils.getPlayer(uuid).setPermanentSaintRank(permanentSaintRank);
                    AranarthUtils.getPlayer(uuid).setSurvivalEffects(survivalEffects);
                    AranarthUtils.getPlayer(uuid).setLifeRipDrain(lifeRipDrain);
                    AranarthUtils.getPlayer(uuid).setLifeRipGain(lifeRipGain);
                } catch (Exception e) {
                    // Skip malformed rows without aborting the rest of the load
                    AranarthCore.getInstance().getLogger().warning("[Load] Skipping malformed player row (first 40 chars: "
                            + (row.length() > 40 ? row.substring(0, 40) : row) + "): " + e.getMessage());
                }
            }
            AranarthCore.getInstance().getLogger().info("All aranarth players have been initialized");
            reader.close();
            loadAllBlacklistPresetsFromDatabase();
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the aranarth players!");
        }
    }

    /**
     * Builds the pipe-delimited row string for a single AranarthPlayer (without trailing newline).
     * Extracted from saveAranarthPlayers() so it can be reused by syncAranarthPlayersToDatabase().
     */
    public static String buildAranarthPlayerRow(UUID uuid, AranarthPlayer aranarthPlayer) {
        String uuidStr = uuid.toString();
        String nickname = aranarthPlayer.getNickname();
        if (Objects.isNull(nickname)) {
            nickname = "";
        } else if (nickname.equals(aranarthPlayer.getUsername())) {
            nickname = "";
        }

        String survivalInventory = aranarthPlayer.getSurvivalInventory();
        String arenaInventory = aranarthPlayer.getArenaInventory();
        String creativeInventory = aranarthPlayer.getCreativeInventory();

        String potions = "";
        if (Objects.nonNull(aranarthPlayer.getPotions()) && !aranarthPlayer.getPotions().isEmpty()) {
            for (ItemStack potion : aranarthPlayer.getPotions().keySet()) {
                int amount = aranarthPlayer.getPotions().get(potion);
                String part = ItemUtils.itemStackArrayToBase64(new ItemStack[]{potion});
                part += "*" + amount + "***";
                potions += part;
            }
            if (potions.endsWith("***")) {
                potions = potions.substring(0, potions.length() - 2);
            }
        }

        String arrows = "";
        if (Objects.nonNull(aranarthPlayer.getArrows())) {
            arrows = ItemUtils.itemStackArrayToBase64(aranarthPlayer.getArrows().toArray(new ItemStack[0]));
        }
        String blacklist = "";
        if (Objects.nonNull(aranarthPlayer.getBlacklist())) {
            blacklist = ItemUtils.itemStackArrayToBase64(aranarthPlayer.getBlacklist().toArray(new ItemStack[0]));
        }
        String blacklistingMethod = "0";
        if (aranarthPlayer.getBlacklistingMethod() == -1) {
            blacklistingMethod = "-1";
        } else if (aranarthPlayer.getBlacklistingMethod() == 1) {
            blacklistingMethod = "1";
        }
        String balance = aranarthPlayer.getBalance() + "";
        String rank = aranarthPlayer.getRank() + "";
        String saint = aranarthPlayer.getSaintRank() + "";
        String council = aranarthPlayer.getCouncilRank() + "";
        String architect = aranarthPlayer.getArchitectRank() + "";
        List<String> homes = new ArrayList<>();
        if (Objects.nonNull(aranarthPlayer.getHomes())) {
            for (Home home : aranarthPlayer.getHomes()) {
                String name = home.getName();
                String worldName = home.getWorldName();
                double x = home.getLocation().getX();
                double y = home.getLocation().getY();
                double z = home.getLocation().getZ();
                float yaw = home.getLocation().getYaw();
                float pitch = home.getLocation().getPitch();
                Material type = home.getIcon();
                homes.add(name + "*" + worldName + "*" + x + "*" + y + "*" + z + "*" + yaw + "*" + pitch + "*" + type.name());
            }
        }
        String allHomes = String.join("***", homes);

        String muteEndDate = aranarthPlayer.getMuteEndDate();
        String particles = aranarthPlayer.getParticleNum() + "";

        String perks = serializePerks(aranarthPlayer.getPerks());

        long saintExpireDate = aranarthPlayer.getSaintExpireDate();
        String isCompressingItems = "0";
        if (aranarthPlayer.isCompressingItems()) {
            isCompressingItems = "1";
        }
        int votePointsSpent = aranarthPlayer.getVotePointsSpent();
        boolean isUsingSpawnBoost = aranarthPlayer.isUsingSpawnBoost();
        int spawnBoostValue = isUsingSpawnBoost ? 1 : 0;

        String firstJoinDate = aranarthPlayer.getFirstJoinDate();

        // Keep pronouns at the end and add before this
        String pronouns = "M";
        if (aranarthPlayer.getPronouns() == Pronouns.FEMALE) {
            pronouns = "F";
        } else if (aranarthPlayer.getPronouns() == Pronouns.NEUTRAL) {
            pronouns = "N";
        }

        long conquestDisbandCooldownEnd = aranarthPlayer.getConquestDisbandCooldownEnd();
        String survivalEnderChest = aranarthPlayer.getSurvivalEnderChest();
        double survivalHealth = aranarthPlayer.getSurvivalHealth();
        int survivalFoodLevel = aranarthPlayer.getSurvivalFoodLevel();
        float survivalSaturation = aranarthPlayer.getSurvivalSaturation();
        int survivalExpLevel = aranarthPlayer.getSurvivalExpLevel();
        float survivalExpProgress = aranarthPlayer.getSurvivalExpProgress();
        int barbarianValue = aranarthPlayer.isBarbarian() ? 1 : 0;
        long barbarianCooldownEnd = aranarthPlayer.getBarbarianCooldownEnd();
        int permanentSaintRank = aranarthPlayer.getPermanentSaintRank();
        String survivalEffects = aranarthPlayer.getSurvivalEffects();
        double lifeRipDrain = aranarthPlayer.getLifeRipDrain();
        double lifeRipGain = aranarthPlayer.getLifeRipGain();
        return uuidStr + "|" + nickname + "|" + survivalInventory + "|" + arenaInventory + "|"
                + creativeInventory + "|" + potions + "|" + arrows + "|" + blacklist + "|" + blacklistingMethod
                + "|" + balance + "|" + rank + "|" + saint + "|" + council + "|" + architect + "|"
                + allHomes + "|" + muteEndDate + "|" + particles + "|" + perks + "|" + saintExpireDate
                + "|" + isCompressingItems + "|" + votePointsSpent + "|" + spawnBoostValue + "|"
                + firstJoinDate + "|" + conquestDisbandCooldownEnd + "|" + survivalEnderChest + "|"
                + survivalHealth + "|" + survivalFoodLevel + "|" + survivalSaturation + "|"
                + survivalExpLevel + "|" + survivalExpProgress + "|"
                + barbarianValue + "|" + barbarianCooldownEnd + "|" + permanentSaintRank + "|"
                + survivalEffects + "|" + lifeRipDrain + "|" + lifeRipGain + "|"
                // Keep pronouns at the end and add before this
                + pronouns;
    }

    /**
     * Builds and returns the raw pipe-delimited DB row for the given player using their current
     * in-memory AranarthPlayer data. Safe to call on the main thread; the returned String can
     * then be written to the database on an async thread.
     *
     * @return The serialized row, or {@code null} if the player is not loaded in memory.
     */
    public static String buildPlayerRowForTransfer(UUID uuid) {
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(ap)) {
            return null;
        }
        return buildAranarthPlayerRow(uuid, ap);
    }

    /**
     * Saves the contents of the players HashMap to the aranarth_players.txt file.
     */
    public static void saveAranarthPlayers() {
        HashMap<UUID, AranarthPlayer> aranarthPlayers = AranarthUtils.getAranarthPlayers();
        if (!aranarthPlayers.isEmpty()) {
            String currentPath = System.getProperty("user.dir");
            String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                    + File.separator + "aranarth_players.txt";
            File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
            File file = new File(filePath);

            // If the directory exists
            boolean isDirectoryCreated = true;
            if (!pluginDirectory.isDirectory()) {
                isDirectoryCreated = pluginDirectory.mkdir();
            }
            if (isDirectoryCreated) {
                try {
                    // If the file isn't already there
                    if (file.createNewFile()) {
                        AranarthCore.getInstance().getLogger().info("A new aranarth_players.txt file has been generated");
                    }
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().info("An error occurred in the creation of aranarth_players.txt");
                }

                // Write to a temp file first; only replace the real file if the entire
                // write succeeds. This prevents a mid-write exception from truncating the
                // live file (e.g. a NullPointerException from a home in an unloaded world).
                // NOTE: Files.move() must be called AFTER the FileWriter is closed -
                // on Windows, renaming an open file throws an exception.
                File tempFile = new File(filePath + ".tmp");
                boolean writeSucceeded = false;
                try (FileWriter writer = new FileWriter(tempFile)) {
                    // Template line
                    writer.write(
                            "#uuid|nickname|survivalInventory|arenaInventory|creativeInventory|potions|arrows|blacklist|isDeletingBlacklistedItems|balance|rank|saint|council|architect|homes|muteEndDate|particles|perks|saintExpirationDate|isCompressingItems|votePointsSpent|spawnBoostValue|firstJoinDate|conquestDisbandCooldownEnd|survivalEnderChest|survivalHealth|survivalFoodLevel|survivalSaturation|survivalExpLevel|survivalExpProgress|barbarianValue|barbarianCooldownEnd|permanentSaintRank|survivalEffects|lifeRipDrain|lifeRipGain|pronouns\n");

                    for (Map.Entry<UUID, AranarthPlayer> entry : aranarthPlayers.entrySet()) {
                        String row = buildAranarthPlayerRow(entry.getKey(), entry.getValue()) + "\n";
                        writer.write(row);
                    }
                    writeSucceeded = true;
                } catch (Exception e) {
                    AranarthCore.getInstance().getLogger().severe("Error saving aranarth players (live file unchanged): " + e.getMessage());
                    if (!tempFile.delete()) {
                        AranarthCore.getInstance().getLogger().warning("Could not delete temp file: " + tempFile.getPath());
                    }
                }
                // Writer is now closed - safe to move on Windows.
                if (writeSucceeded) {
                    try {
                        Files.move(tempFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception e) {
                        AranarthCore.getInstance().getLogger().severe("Error replacing aranarth players file: " + e.getMessage());
                        if (!tempFile.delete()) {
                            AranarthCore.getInstance().getLogger().warning("Could not delete temp file: " + tempFile.getPath());
                        }
                    }
                }
            }
        }
        // MySQL sync (additive - runs after file save)
        if (DatabaseManager.isActive()) {
            runDbSync(
                    PersistenceUtils::syncAranarthPlayersToDatabase);
        }
    }

    /**
     * Initializes the toggled features based on the contents of toggled.txt.
     */
    public static void loadToggledFeatures() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "toggled.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the toggled file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();

                // Skip any commented out lines
                if (row.startsWith("#")) {
                    continue;
                }

                // uuid|chat|messages|teleport|spawnboost|changeclaim|inventory|shulker|blacklist|compressing|chestlock|ping|bluefire
                String[] fields = row.split("\\|");
                int lastIndex = fields.length - 1;

                UUID uuid = UUID.fromString(fields[0]);
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);

                if (Objects.isNull(aranarthPlayer)) {
                    continue;
                }

                // Chat
                if (fields[1].equals("0")) {
                    aranarthPlayer.setTogglingChat(false);
                } else {
                    aranarthPlayer.setTogglingChat(true);
                }

                // Messages
                if (fields[2].equals("0")) {
                    aranarthPlayer.setTogglingMessages(false);
                } else {
                    aranarthPlayer.setTogglingMessages(true);
                }

                // Teleport
                if (fields[3].equals("0")) {
                    aranarthPlayer.setTogglingTp(false);
                } else {
                    aranarthPlayer.setTogglingTp(true);
                }

                // Spawn Boost
                if (fields[4].equals("0")) {
                    aranarthPlayer.setUsingSpawnBoost(true);
                } else {
                    aranarthPlayer.setUsingSpawnBoost(false);
                }

                // Change Claim
                if (fields[5].equals("0")) {
                    aranarthPlayer.setTogglingChangeClaim(false);
                } else {
                    aranarthPlayer.setTogglingChangeClaim(true);
                }

                // Inventory
                if (fields[6].equals("0")) {
                    aranarthPlayer.setTogglingInventoryAssist(false);
                } else {
                    aranarthPlayer.setTogglingInventoryAssist(true);
                }

                // Shulker
                if (fields[7].equals("0")) {
                    aranarthPlayer.setAddingToShulker(true);
                } else {
                    aranarthPlayer.setAddingToShulker(false);
                }

                // Blacklist
                if (fields[8].equals("-1")) {
                    aranarthPlayer.setBlacklistingMethod(-1);
                } else if (fields[8].equals("1")) {
                    aranarthPlayer.setBlacklistingMethod(1);
                } else {
                    aranarthPlayer.setBlacklistingMethod(0);
                }

                // Compressing
                if (fields[9].equals("0")) {
                    aranarthPlayer.setCompressingItems(true);
                } else {
                    aranarthPlayer.setCompressingItems(false);
                }

                // Chest Lock
                if (fields[10].equals("0")) {
                    aranarthPlayer.setAutoLockingChests(true);
                } else {
                    aranarthPlayer.setAutoLockingChests(false);
                }

                // Fields from index 11 onward are optional - checked with fields.length > N so that
                // existing files without the field load fine and use the default from the constructor.

                // Fire Type (index 11) - old format: "0"=blue enabled, "1"=blue disabled
                if (fields.length > 11) {
                    String fireField = fields[11];
                    if (fireField.equals("0")) {
                        aranarthPlayer.setFireType(FireType.BLUE);
                    } else if (fireField.equals("1")) {
                        aranarthPlayer.setFireType(FireType.DEFAULT);
                    } else {
                        aranarthPlayer.setFireType(FireType.fromString(fireField));
                    }
                }

                // Gradient Chat Enabled (index 12)
                if (fields.length > 12) {
                    aranarthPlayer.setGradientChatEnabled(!fields[12].equals("0"));
                }

                // Gradient Chat Colors (index 13)
                if (fields.length > 13 && !fields[13].equals("none")) {
                    aranarthPlayer.setGradientChatColors(fields[13]);
                }

                // Day Message (index 14)
                if (fields.length > 14) {
                    aranarthPlayer.setDayMessageDisabled(!fields[14].equals("0"));
                }

                // Weather Message (index 15)
                if (fields.length > 15) {
                    aranarthPlayer.setWeatherMessageDisabled(!fields[15].equals("0"));
                }

                // Dominion Msg Compact (index 16)
                if (fields.length > 16) {
                    aranarthPlayer.setDominionMsgCompact(!fields[16].equals("0"));
                }

                // Join Sound volume (index 17)
                if (fields.length > 17) {
                    try {
                        aranarthPlayer.setJoinSoundVolume(Integer.parseInt(fields[17]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Leave Sound volume (index 18)
                if (fields.length > 18) {
                    try {
                        aranarthPlayer.setLeaveSoundVolume(Integer.parseInt(fields[18]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Vote Sound volume (index 19)
                if (fields.length > 19) {
                    try {
                        aranarthPlayer.setVoteSoundVolume(Integer.parseInt(fields[19]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Crate Sound volume (index 20)
                if (fields.length > 20) {
                    try {
                        aranarthPlayer.setCrateSoundVolume(Integer.parseInt(fields[20]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Weather Sound volume (index 21)
                if (fields.length > 21) {
                    try {
                        aranarthPlayer.setWeatherSoundVolume(Integer.parseInt(fields[21]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // New Day Sound volume (index 22)
                if (fields.length > 22) {
                    try {
                        aranarthPlayer.setNewDaySoundVolume(Integer.parseInt(fields[22]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // New Month Sound volume (index 23)
                if (fields.length > 23) {
                    try {
                        aranarthPlayer.setNewMonthSoundVolume(Integer.parseInt(fields[23]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Private Msg Sound volume (index 24)
                if (fields.length > 24) {
                    try {
                        aranarthPlayer.setPrivateMsgSoundVolume(Integer.parseInt(fields[24]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Teleport Sound volume (index 25)
                if (fields.length > 25) {
                    try {
                        aranarthPlayer.setTeleportSoundVolume(Integer.parseInt(fields[25]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Avatar Sound volume (index 26)
                if (fields.length > 26) {
                    try {
                        aranarthPlayer.setAvatarSoundVolume(Integer.parseInt(fields[26]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Dominion Sound volume (index 27)
                if (fields.length > 27) {
                    try {
                        aranarthPlayer.setDominionSoundVolume(Integer.parseInt(fields[27]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Aranarthium Sound volume (index 28)
                if (fields.length > 28) {
                    try {
                        aranarthPlayer.setAranarthiumSoundVolume(Integer.parseInt(fields[28]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Chat Game Sound volume (index 29)
                if (fields.length > 29) {
                    try {
                        aranarthPlayer.setChatGameSoundVolume(Integer.parseInt(fields[29]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Chest Sort Sound volume (index 30)
                if (fields.length > 30) {
                    try {
                        aranarthPlayer.setChestSortSoundVolume(Integer.parseInt(fields[30]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Jobs Sound volume (index 31)
                if (fields.length > 31) {
                    try {
                        aranarthPlayer.setJobsSoundVolume(Integer.parseInt(fields[31]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Exp Store Sound volume (index 32)
                if (fields.length > 32) {
                    try {
                        aranarthPlayer.setExpStoreSoundVolume(Integer.parseInt(fields[32]));
                    } catch (NumberFormatException ignored) {
                    }
                }

                // Interactive Chat (index 33)
                if (fields.length > 33) {
                    aranarthPlayer.setInteractiveChatEnabled(!fields[33].equals("0"));
                }

                // Emoji Enabled (index 34)
                if (fields.length > 34) {
                    aranarthPlayer.setEmojiEnabled(!fields[34].equals("0"));
                }

                // Size Scale Enabled
                if (fields.length > 35) {
                    aranarthPlayer.setSizeScaleEnabled(!fields[35].equals("0"));
                }

                // Server Tips Disabled (index 36)
                if (fields.length > 36) {
                    aranarthPlayer.setServerTipsDisabled(!fields[36].equals("0"));
                }

                // Sit Disabled (index 37)
                if (fields.length > 37) {
                    aranarthPlayer.setSitDisabled(!fields[37].equals("0"));
                }

                // Sit Cushion Color (index 38)
                if (fields.length > 38) {
                    aranarthPlayer.setSitCushionColor(fields[38]);
                }

                // Prefix Styles (index 39)
                if (fields.length > 39) {
                    aranarthPlayer.setEncodedPrefixStyles(fields[39]);
                }

                // Jobs Message Disabled (index 40)
                if (fields.length > 40) {
                    aranarthPlayer.setJobsMessageDisabled(!fields[40].equals("0"));
                }

                AranarthUtils.setPlayer(uuid, aranarthPlayer);
            }
            AranarthCore.getInstance().getLogger().info("All toggled features have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the toggled features!");
        }
    }

    /**
     * Saves the toggled features to the toggled.txt file.
     */
    public static void saveToggledFeatures() {
        HashMap<UUID, AranarthPlayer> aranarthPlayers = AranarthUtils.getAranarthPlayers();
        if (!aranarthPlayers.isEmpty()) {
            String currentPath = System.getProperty("user.dir");
            String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                    + File.separator + "toggled.txt";
            File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
            File file = new File(filePath);

            // If the directory exists
            boolean isDirectoryCreated = true;
            if (!pluginDirectory.isDirectory()) {
                isDirectoryCreated = pluginDirectory.mkdir();
            }
            if (isDirectoryCreated) {
                try {
                    // If the file isn't already there
                    if (file.createNewFile()) {
                        AranarthCore.getInstance().getLogger().info("A new toggled.txt file has been generated");
                    }
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().info("An error occurred in the creation of toggled.txt");
                }

                try {
                    FileWriter writer = new AtomicFileWriter(filePath);
                    // Template line
                    writer.write(
                            "#uuid|chat|messages|teleport|spawnboost|changeclaim|inventory|shulker|blacklist|compressing|chestlock|firetype|gradientchatenabled|gradientchatcolors|daymessage|weathermessage|dominionmsgcompact|joinsound|leavesound|votesound|cratesound|weathersound|newdaysound|newmonthsound|privatemsgsound|teleportsound|avatarsound|dominionSound|aranarthiumsound|chatgamesound|chestsortsound|jobssound|expstoresponud|interactivechat|emojienabled|sizescaleenabled|servertipsdisabled|sitdisabled|sitcushioncolor|prefixstyles\n");

                    for (Map.Entry<UUID, AranarthPlayer> entry : aranarthPlayers.entrySet()) {
                        AranarthPlayer aranarthPlayer = entry.getValue();

                        String uuid = entry.getKey().toString();
                        String chat = aranarthPlayer.isTogglingChat() ? "1" : "0";
                        String messages = aranarthPlayer.isTogglingMessages() ? "1" : "0";
                        String teleport = aranarthPlayer.isTogglingTp() ? "1" : "0";
                        String spawnboost = aranarthPlayer.isUsingSpawnBoost() ? "0" : "1";
                        String changeClaim = aranarthPlayer.isTogglingChangeClaim() ? "1" : "0";
                        String inventory = aranarthPlayer.isTogglingInventoryAssist() ? "1" : "0";
                        String shulker = aranarthPlayer.isAddingToShulker() ? "0" : "1";
                        String blacklist = aranarthPlayer.getBlacklistingMethod() + "";
                        String compressing = aranarthPlayer.isCompressingItems() ? "0" : "1";
                        String chestLock = aranarthPlayer.isAutoLockingChests() ? "0" : "1";
                        String bluefire = aranarthPlayer.getFireType().name();
                        String gradientEnabled = aranarthPlayer.isGradientChatEnabled() ? "1" : "0";
                        String gradientColors = aranarthPlayer.getGradientChatColors().isEmpty() ? "none" : aranarthPlayer.getGradientChatColors();
                        String dayMessage = aranarthPlayer.isDayMessageDisabled() ? "1" : "0";
                        String weatherMessage = aranarthPlayer.isWeatherMessageDisabled() ? "1" : "0";
                        String dominionMsgCompact = aranarthPlayer.isDominionMsgCompact() ? "1" : "0";

                        String joinSound = aranarthPlayer.getJoinSoundVolume() + "";
                        String leaveSound = aranarthPlayer.getLeaveSoundVolume() + "";
                        String voteSound = aranarthPlayer.getVoteSoundVolume() + "";
                        String crateSound = aranarthPlayer.getCrateSoundVolume() + "";
                        String weatherSound = aranarthPlayer.getWeatherSoundVolume() + "";
                        String newDaySound = aranarthPlayer.getNewDaySoundVolume() + "";
                        String newMonthSound = aranarthPlayer.getNewMonthSoundVolume() + "";
                        String privateMsgSound = aranarthPlayer.getPrivateMsgSoundVolume() + "";
                        String teleportSound = aranarthPlayer.getTeleportSoundVolume() + "";
                        String avatarSound = aranarthPlayer.getAvatarSoundVolume() + "";
                        String dominionSound = aranarthPlayer.getDominionSoundVolume() + "";
                        String aranarthiumSound = aranarthPlayer.getAranarthiumSoundVolume() + "";
                        String chatGameSound = aranarthPlayer.getChatGameSoundVolume() + "";
                        String chestSortSound = aranarthPlayer.getChestSortSoundVolume() + "";
                        String jobsSound = aranarthPlayer.getJobsSoundVolume() + "";
                        String expStoreSound = aranarthPlayer.getExpStoreSoundVolume() + "";

                        String interactiveChat = aranarthPlayer.isInteractiveChatEnabled() ? "1" : "0";
                        String emojiEnabled = aranarthPlayer.isEmojiEnabled() ? "1" : "0";
                        String sizeScaleEnabled = aranarthPlayer.isSizeScaleEnabled() ? "1" : "0";
                        String serverTipsDisabled = aranarthPlayer.isServerTipsDisabled() ? "1" : "0";
                        String sitDisabled = aranarthPlayer.isSitDisabled() ? "1" : "0";
                        String jobsMessageDisabled = aranarthPlayer.isJobsMessageDisabled() ? "1" : "0";
                        String row = uuid + "|" + chat + "|" + messages + "|" + teleport + "|" + spawnboost + "|" + changeClaim
                                + "|" + inventory + "|" + shulker + "|" + blacklist + "|" + compressing + "|" + chestLock + "|"
                                + bluefire + "|" + gradientEnabled + "|" + gradientColors + "|" + dayMessage + "|" + weatherMessage
                                + "|" + dominionMsgCompact + "|" + joinSound + "|" + leaveSound + "|" + voteSound + "|" + crateSound
                                + "|" + weatherSound + "|" + newDaySound + "|" + newMonthSound + "|" + privateMsgSound
                                + "|" + teleportSound + "|" + avatarSound + "|" + dominionSound + "|" + aranarthiumSound
                                + "|" + chatGameSound + "|" + chestSortSound + "|" + jobsSound + "|" + expStoreSound
                                + "|" + interactiveChat + "|" + emojiEnabled + "|" + sizeScaleEnabled + "|" + serverTipsDisabled
                                + "|" + sitDisabled + "|" + aranarthPlayer.getSitCushionColor()
                                + "|" + aranarthPlayer.getEncodedPrefixStyles() + "|" + jobsMessageDisabled + "\n";
                        writer.write(row);
                    }
                    writer.close();
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().info("There was an error in saving the toggled features!");
                }
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncToggledFeaturesToDatabase);
        }
    }

    /**
     * Initializes the shops HashMap based on the contents of shops.txt.
     */
    public static void loadShops() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "shops.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the shops file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();

                // Skip any commented out lines
                if (row.startsWith("#")) {
                    continue;
                }

                String[] fields = row.split("\\|");

                UUID uuid = null;
                if (!fields[0].isEmpty()) {
                    uuid = UUID.fromString(fields[0]);
                }
                String worldName = fields[1];
                int x = Integer.parseInt(fields[2]);
                int y = Integer.parseInt(fields[3]);
                int z = Integer.parseInt(fields[4]);
                ItemStack item = null;
                try {
                    item = ItemUtils.itemStackArrayFromBase64(fields[5])[0];
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().info("There was an issue initializing a shop item!");
                    item = new ItemStack(Material.AIR, 1);
                }
                int quantity = Integer.parseInt(fields[6]);
                double buyPrice = Double.parseDouble(fields[7]);
                double sellPrice = Double.parseDouble(fields[8]);

                Location location = new Location(Bukkit.getWorld(worldName), x, y, z);
                Shop playerShop = new Shop(uuid, location, item, quantity, buyPrice, sellPrice);
                playerShop.setWorldName(worldName);
                ShopUtils.addShop(uuid, playerShop);
            }
            AranarthCore.getInstance().getLogger().info("All shops have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the shops!");
        }
    }

    /**
     * Saves the contents of the shops HashMap to the shops.txt file.
     */
    public static void saveShops() {
        HashMap<UUID, List<Shop>> playerShops = ShopUtils.getShops();
        if (Objects.nonNull(playerShops)) {
            String currentPath = System.getProperty("user.dir");
            String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                    + File.separator + "shops.txt";
            File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
            File file = new File(filePath);

            // If the directory exists
            boolean isDirectoryCreated = true;
            if (!pluginDirectory.isDirectory()) {
                isDirectoryCreated = pluginDirectory.mkdir();
            }
            if (isDirectoryCreated) {
                try {
                    // If the file isn't already there
                    if (file.createNewFile()) {
                        AranarthCore.getInstance().getLogger().info("A new shops.txt file has been generated");
                    }
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().info("An error occurred in the creation of shops.txt");
                }

                try {
                    FileWriter writer = new AtomicFileWriter(filePath);
                    writer.write("#uuid|worldName|x|y|z|item|quantity|buyPrice|sellPrice\n");

                    for (UUID uuid : playerShops.keySet()) {
                        for (Shop shop : ShopUtils.getShops().get(uuid)) {
                            String uuidString = "";
                            if (Objects.nonNull(uuid)) {
                                uuidString = uuid.toString();
                            }
                            String worldName = shop.getWorldName();
                            String x = shop.getLocation().getBlockX() + "";
                            String y = shop.getLocation().getBlockY() + "";
                            String z = shop.getLocation().getBlockZ() + "";
                            String item = ItemUtils.itemStackArrayToBase64(new ItemStack[]{shop.getItem()});
                            String quantity = shop.getQuantity() + "";
                            String buyPrice = shop.getBuyPrice() + "";
                            String sellPrice = shop.getSellPrice() + "";

                            String row = uuidString + "|" + worldName + "|" + x + "|" + y + "|" + z + "|"
                                    + item + "|" + quantity + "|" + buyPrice + "|" + sellPrice + "\n";
                            writer.write(row);
                        }
                    }

                    writer.close();
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().info("There was an error in saving the shops");
                }
            }
        }
        // MySQL sync - each server only saves its own shops, since the other server's are not up to date here
        if (DatabaseManager.isActive()) {
            Map<UUID, JsonArray> ownShops = getOwnShopsJson();
            JsonArray ownServerShops = ownShops.remove(null);
            runDbSync(() -> syncShopsToDatabase(ownShops));
            runDbSync(() -> syncServerShopsToDatabase(Objects.nonNull(ownServerShops) ? ownServerShops : new JsonArray()));
        }
    }

    /**
     * Initializes the server date based on the contents of serverdate.txt.
     */
    public static void loadServerDate() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "serverdate.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            int fieldCount = 0;
            int day = 0;
            int weekday = 0;
            Month month = null;
            int year = 0;
            long worldEventStartTime = 0L;
            WorldEvent worldEventType = null;
            int worldEventIntensity = 1;

            AranarthCore.getInstance().getLogger().info("Attempting to read the serverdate file...");

            while (reader.hasNextLine()) {
                String line = reader.nextLine();
                String[] parts = line.split(":");

                switch (parts[0]) {
                    case "day" -> {
                        day = Integer.parseInt(parts[1]);
                        fieldCount++;
                    }
                    case "weekday" -> {
                        weekday = Integer.parseInt(parts[1]);
                        fieldCount++;
                    }
                    case "month" -> {
                        month = Month.valueOf(parts[1]);
                        fieldCount++;
                    }
                    case "year" -> {
                        year = Integer.parseInt(parts[1]);
                        fieldCount++;
                    }
                    case "lastResourceWorldResetTime" -> {
                        AranarthUtils.setLastResourceWorldResetTime(Long.parseLong(parts[1]));
                    }
                    case "worldEventStartTime" -> {
                        worldEventStartTime = Long.parseLong(parts[1]);
                    }
                    case "worldEventType" -> {
                        try {
                            worldEventType = WorldEvent.valueOf(parts[1]);
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    case "worldEventIntensity" -> {
                        worldEventIntensity = Integer.parseInt(parts[1]);
                    }
                }

                if (fieldCount == 4) {
                    AranarthUtils.setDay(day);
                    AranarthUtils.setWeekday(weekday);
                    AranarthUtils.setMonth(month);
                    AranarthUtils.setYear(year);
                }
            }
            AranarthUtils.setWorldEventStartTime(worldEventStartTime);
            if (Objects.nonNull(worldEventType) && worldEventStartTime > 0) {
                AranarthUtils.setActiveWorldEvent(worldEventType);
                AranarthUtils.setActiveWorldEventIntensity(worldEventIntensity);
            }
            AranarthCore.getInstance().getLogger().info("The server date has been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the server date!");
        }
    }

    /**
     * Saves the server date to the serverdate.txt file.
     */
    public static void saveServerDate() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "serverdate.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new serverdate.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of serverdate.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);

                writer.write("day:" + AranarthUtils.getDay() + "\n");
                writer.write("weekday:" + AranarthUtils.getWeekday() + "\n");
                writer.write("month:" + AranarthUtils.getMonth().name() + "\n");
                writer.write("year:" + AranarthUtils.getYear() + "\n");
                writer.write("lastResourceWorldResetTime:" + AranarthUtils.getLastResourceWorldResetTime() + "\n");
                writer.write("worldEventStartTime:" + AranarthUtils.getWorldEventStartTime() + "\n");
                WorldEvent activeEvent = AranarthUtils.getActiveWorldEvent();
                if (Objects.nonNull(activeEvent)) {
                    writer.write("worldEventType:" + activeEvent.name() + "\n");
                    writer.write("worldEventIntensity:" + AranarthUtils.getActiveWorldEventIntensity());
                }

                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the serverdate");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncServerDateToDatabase);
        }
    }

    /**
     * Initializes the server date based on the contents of lockedcontainers.txt.
     */
    public static void loadLockedContainers() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "lockedcontainers.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the lockedcontainers file...");

            while (reader.hasNextLine()) {
                String line = reader.nextLine();
                String[] fields = line.split("\\|");

                if (line.startsWith("#")) {
                    continue;
                }

                UUID owner = UUID.fromString(fields[0]);
                String[] trustedUuids = fields[1].split("\\*\\*\\*");
                List<UUID> trusted = new ArrayList<>();
                for (String trustedUuid : trustedUuids) {
                    trusted.add(UUID.fromString(trustedUuid));
                }
                String worldName = fields[2];
                int x1 = Integer.parseInt(fields[3]);
                int y1 = Integer.parseInt(fields[4]);
                int z1 = Integer.parseInt(fields[5]);
                Location loc1 = new Location(Bukkit.getWorld(worldName), x1, y1, z1);

                int x2 = 0;
                int y2 = 0;
                int z2 = 0;
                boolean isLoc2Null = false;
                try {
                    if (fields.length == 6) {
                        throw new NumberFormatException();
                    }
                    x2 = Integer.parseInt(fields[6]);
                    y2 = Integer.parseInt(fields[7]);
                    z2 = Integer.parseInt(fields[8]);
                } catch (NumberFormatException e) {
                    isLoc2Null = true;
                }
                Location loc2 = null;
                if (!isLoc2Null) {
                    loc2 = new Location(Bukkit.getWorld(worldName), x2, y2, z2);
                }

                LockedContainer lockedContainer = new LockedContainer(owner, trusted, new Location[]{loc1, loc2});
                lockedContainer.setWorldName(worldName);
                AranarthUtils.addLockedContainer(lockedContainer);
            }
            AranarthCore.getInstance().getLogger().info("All lockedcontainers have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the lockedcontainers!");
        }
    }

    /**
     * Saves the server date to the lockedcontainers.txt file.
     */
    public static void saveLockedContainers() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "lockedcontainers.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }

        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new lockedcontainers.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of lockedcontainers.txt");
            }

            List<LockedContainer> lockedContainers = AranarthUtils.getLockedContainers();

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                writer.write("#owner|trusted|worldName|x1|y1|z1|x2|y2|z2\n");

                if (Objects.nonNull(lockedContainers) && !lockedContainers.isEmpty()) {
                    for (LockedContainer container : lockedContainers) {
                        String owner = container.getOwner().toString();
                        StringBuilder trusted = new StringBuilder();
                        for (UUID trustedUuid : container.getTrusted()) {
                            if (trusted.isEmpty()) {
                                trusted = new StringBuilder(trustedUuid.toString());
                            } else {
                                trusted.append("***").append(trustedUuid.toString());
                            }
                        }
                        String trustedString = trusted.toString();
                        Location[] locations = container.getLocations();
                        String worldName = container.getWorldName();
                        if (Objects.isNull(worldName)) {
                            AranarthCore.getInstance().getLogger().warning("Skipping locked container save: unknown world");
                            continue;
                        }
                        String x1 = locations[0].getBlockX() + "";
                        String y1 = locations[0].getBlockY() + "";
                        String z1 = locations[0].getBlockZ() + "";
                        String x2 = "";
                        String y2 = "";
                        String z2 = "";
                        if (Objects.nonNull(locations[1])) {
                            x2 = locations[1].getBlockX() + "";
                            y2 = locations[1].getBlockY() + "";
                            z2 = locations[1].getBlockZ() + "";
                        }

                        String row = owner + "|" + trustedString + "|" + worldName + "|" + x1 + "|" + y1 + "|" + z1 + "|" + x2 + "|" + y2 + "|" + z2 + "\n";
                        writer.write(row);
                    }
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the lockedcontainers");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncLockedContainersToDatabase);
        }
    }

    /**
     * Initializes the dominions list based on the contents of dominions.txt.
     */
    public static void loadDominions() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "dominions.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the dominions file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();

                // Skip any commented out lines
                if (row.startsWith("#")) {
                    continue;
                }

                // #id|name|leader|members|allied|truced|enemied|world|chunks|x|y|z|yaw|pitch|food|claimableResources|conquered|balance|memberRanks|...|claimFoodYields(41)|disabledCategories(42)
                String[] fields = row.split("\\|");

                UUID id = null;
                if (!fields[0].isEmpty()) {
                    id = UUID.fromString(fields[0]);
                }

                String name = fields[1];
                UUID leader = UUID.fromString(fields[2]);
                List<UUID> members = new ArrayList<>();
                String[] memberParts = fields[3].split("\\*\\*\\*");
                for (String member : memberParts) {
                    members.add(UUID.fromString(member));
                }

                List<UUID> allies = new ArrayList<>();
                String[] alliesParts = fields[4].split("\\*\\*\\*");
                if (!alliesParts[0].isEmpty()) {
                    for (String ally : alliesParts) {
                        allies.add(UUID.fromString(ally));
                    }
                }

                List<UUID> truced = new ArrayList<>();
                String[] trucedParts = fields[5].split("\\*\\*\\*");
                if (!trucedParts[0].isEmpty()) {
                    for (String truce : trucedParts) {
                        truced.add(UUID.fromString(truce));
                    }
                }

                List<UUID> enemies = new ArrayList<>();
                String[] enemyParts = fields[6].split("\\*\\*\\*");
                if (!enemyParts[0].isEmpty()) {
                    for (String enemy : enemyParts) {
                        enemies.add(UUID.fromString(enemy));
                    }
                }

                String worldName = fields[7];
                // Strip "smp:" prefix only on the SMP server where those worlds actually exist as "world" etc.
                // On other servers, keep the raw name so Bukkit.getWorld() returns null and the dominion is skipped.
                String lookupName = (worldName.startsWith("smp:") && AranarthCore.isSmpServer())
                        ? worldName.substring(4) : worldName;
                World world = Bukkit.getWorld(lookupName);
                if (Objects.isNull(world)) {
                    // This dominion's home world does not exist on this server (e.g. SMP dominion on Survival server).
                    continue;
                }

                List<Chunk> chunks = new ArrayList<>();
                String[] claimedChunks = fields[8].split("\\*\\*\\*");
                for (String chunk : claimedChunks) {
                    String[] coordinates = chunk.split(",");
                    int x = Integer.parseInt(coordinates[0]);
                    int z = Integer.parseInt(coordinates[1]);
                    chunks.add(world.getChunkAt(x, z));
                }
                double x = Double.parseDouble(fields[9]);
                double y = Double.parseDouble(fields[10]);
                double z = Double.parseDouble(fields[11]);
                float yaw = Float.parseFloat(fields[12]);
                float pitch = Float.parseFloat(fields[13]);
                ItemStack[] food = new ItemStack[54];
                if (!fields[14].isEmpty()) {
                    food = ItemUtils.itemStackArrayFromBase64(fields[14]);
                }
                int claimableResources = Integer.parseInt(fields[15]);
                List<UUID> conquered = new ArrayList<>();
                String[] conqueredUuids = fields[16].split("_");
                for (String uuid : conqueredUuids) {
                    if (!uuid.isEmpty()) {
                        conquered.add(UUID.fromString(uuid));
                    }
                }

                // Keep balance at the end
                double balance = Double.parseDouble(fields[17]);

                Map<UUID, DominionRank> memberRanks = new HashMap<>();
                if (fields.length > 18 && !fields[18].isEmpty()) {
                    for (String entry : fields[18].split("\\*\\*\\*")) {
                        String[] parts = entry.split(":");
                        if (parts.length == 2) {
                            memberRanks.put(UUID.fromString(parts[0]), DominionRank.valueOf(parts[1]));
                        }
                    }
                }

                // Back-fill ranks for any members not found in the persisted map
                for (UUID memberUuid : members) {
                    if (!memberRanks.containsKey(memberUuid)) {
                        memberRanks.put(memberUuid, memberUuid.equals(leader) ? DominionRank.LEADER : DominionRank.CITIZEN);
                    }
                }

                boolean memberPvpEnabled = fields.length > 19 && fields[19].equals("1");
                boolean mobSpawningEnabled = fields.length > 20 && fields[20].equals("1");
                boolean explosionEnabled = fields.length > 40 && fields[40].equals("1");
                long conqueredRequestTimestamp = fields.length > 21 ? Long.parseLong(fields[21]) : 0L;
                long lastConquerAttemptTimestamp = fields.length > 22 ? Long.parseLong(fields[22]) : 0L;
                long rebelRequestTimestamp = fields.length > 23 ? Long.parseLong(fields[23]) : 0L;
                // Backward-compatible: old saves stored a boolean "0"/"1" for field 24; treat both as 0L (no timestamp)
                long conqueredRequestDefenderLastSeen = 0L;
                if (fields.length > 24) {
                    String f24 = fields[24];
                    if (!f24.equals("0") && !f24.equals("1")) {
                        conqueredRequestDefenderLastSeen = Long.parseLong(f24);
                    }
                }
                long rebelRequestConquerorLastSeen = fields.length > 25 ? Long.parseLong(fields[25]) : 0L;
                long lastRebelAttemptTimestamp = fields.length > 26 ? Long.parseLong(fields[26]) : 0L;
                long conqueredTimestamp = fields.length > 27 ? Long.parseLong(fields[27]) : 0L;
                int boughtChunks = fields.length > 28 ? Integer.parseInt(fields[28]) : 0;
                int dominionLevel = fields.length > 29 ? Integer.parseInt(fields[29]) : 1;
                int cachedFarmlandCount = fields.length > 30 ? Integer.parseInt(fields[30]) : 0;
                int cachedLivestockCount = fields.length > 31 ? Integer.parseInt(fields[31]) : 0;
                long foundedTimestamp = fields.length > 32 ? Long.parseLong(fields[32]) : 0L;
                // Migrate old real-time ms values (pre-calendar system) to 0 (Ancient)
                if (foundedTimestamp > 1_000_000_000L) {
                    foundedTimestamp = 0L;
                }
                long levelDropTimestamp = fields.length > 33 ? Long.parseLong(fields[33]) : 0L;
                int boughtOutpostChunks = fields.length > 34 ? Integer.parseInt(fields[34]) : 0;
                String cachedLivestockByWorldString = fields.length > 35 ? fields[35] : "";
                boolean bendingEnabled = fields.length <= 36 || !fields[36].equals("0");
                UUID conqueredRequest = fields.length > 37 && !fields[37].isEmpty() ? UUID.fromString(fields[37]) : null;
                UUID rebelRequest = fields.length > 38 && !fields[38].isEmpty() ? UUID.fromString(fields[38]) : null;
                String mapColor = fields.length > 39 ? fields[39] : "";

                Dominion dominion = new Dominion(id, name, leader, members, memberRanks, allies, truced, enemies, worldName, chunks,
                        x, y, z, yaw, pitch, food, claimableResources, conquered, null,
                        // Keep balance at the end
                        balance);
                if (fields.length > 41 && !fields[41].isEmpty()) {
                    for (String s : fields[41].split(",")) {
                        try {
                            dominion.getClaimFoodYields().add(Double.parseDouble(s));
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
                if (fields.length > 42 && !fields[42].isEmpty()) {
                    for (String s : fields[42].split(",")) {
                        try {
                            dominion.getDisabledResourceCategories().add(DominionResourceCategory.valueOf(s));
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                }
                if (fields.length > 43) {
                    try {
                        dominion.setCrumbleNotifiedChunks(Integer.parseInt(fields[43]));
                    } catch (NumberFormatException ignored) {
                    }
                }
                dominion.setMemberPvpEnabled(memberPvpEnabled);
                dominion.setMobSpawningEnabled(mobSpawningEnabled);
                dominion.setExplosionEnabled(explosionEnabled);
                dominion.setConqueredRequestTimestamp(conqueredRequestTimestamp);
                dominion.setLastConquerAttemptTimestamp(lastConquerAttemptTimestamp);
                dominion.setRebelRequestTimestamp(rebelRequestTimestamp);
                dominion.setConqueredRequestDefenderLastSeen(conqueredRequestDefenderLastSeen);
                dominion.setRebelRequestConquerorLastSeen(rebelRequestConquerorLastSeen);
                dominion.setLastRebelAttemptTimestamp(lastRebelAttemptTimestamp);
                dominion.setConqueredTimestamp(conqueredTimestamp);
                dominion.setBoughtChunks(boughtChunks);
                dominion.setDominionLevel(dominionLevel);
                dominion.setCachedFarmlandCount(cachedFarmlandCount);
                dominion.setCachedLivestockCount(cachedLivestockCount);
                dominion.setFoundedTimestamp(foundedTimestamp);
                dominion.setLevelDropTimestamp(levelDropTimestamp);
                if (boughtOutpostChunks > 0) {
                    double refund = OutpostUtils.calculateBuyOutpostChunksCost(0, boughtOutpostChunks, dominion);
                    dominion.setBalance(dominion.getBalance() + refund);
                    AranarthCore.getInstance().getLogger().info("Refunded " + boughtOutpostChunks + " legacy outpost chunks to dominion " + dominion.getName()
                            + " ($" + Math.round(refund) + ")");
                }
                dominion.setBoughtOutpostChunks(0);
                dominion.setBendingEnabled(bendingEnabled);
                dominion.setConqueredRequest(conqueredRequest);
                dominion.setRebelRequest(rebelRequest);
                dominion.setMapColor(mapColor);
                if (!cachedLivestockByWorldString.isEmpty()) {
                    for (String entry : cachedLivestockByWorldString.split(";")) {
                        String[] kv = entry.split("=", 2);
                        if (kv.length == 2) {
                            try {
                                dominion.getCachedLivestockByWorld().put(kv[0], Integer.parseInt(kv[1]));
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                }
                DominionUtils.resizeFoodArray(dominion);
                DominionUtils.createDominion(dominion);
            }
            AranarthCore.getInstance().getLogger().info("All dominions have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the dominions!");
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with instantiating a dominion's food");
        }
    }

    /**
     * Saves the contents of the dominions list to the dominions.txt file.
     */
    public static void saveDominions() {
        HashMap<UUID, AranarthPlayer> aranarthPlayers = AranarthUtils.getAranarthPlayers();
        if (!aranarthPlayers.isEmpty()) {
            String currentPath = System.getProperty("user.dir");
            String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                    + File.separator + "dominions.txt";
            File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
            File file = new File(filePath);

            // If the directory exists
            boolean isDirectoryCreated = true;
            if (!pluginDirectory.isDirectory()) {
                isDirectoryCreated = pluginDirectory.mkdir();
            }
            if (isDirectoryCreated) {
                try {
                    // If the file isn't already there
                    if (file.createNewFile()) {
                        AranarthCore.getInstance().getLogger().info("A new dominions.txt file has been generated");
                    }
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().info("An error occurred in the creation of dominions.txt");
                }

                List<Dominion> dominions = DominionUtils.getDominions();
                try (FileWriter writer = new AtomicFileWriter(filePath)) {
                    writer.write(
                            "#id|name|leader|members|allied|truced|enemied|world|chunks|x|y|z|yaw|pitch|food|claimableResources|conquered|balance|memberRanks|memberPvpEnabled|mobSpawningEnabled|conqueredRequestTimestamp|lastConquerAttemptTimestamp|rebelRequestTimestamp|conqueredRequestDefenderLastSeen|rebelRequestConquerorLastSeen|lastRebelAttemptTimestamp|conqueredTimestamp|boughtChunks|dominionLevel|cachedFarmlandCount|cachedLivestockCount|foundedTimestamp|levelDropTimestamp|boughtOutpostChunks|cachedLivestockByWorld|bendingEnabled|conqueredRequest|rebelRequest\n");

                    if (Objects.nonNull(dominions) && !dominions.isEmpty()) {
                        for (Dominion dominion : dominions) {
                            // Skip dominions that belong to the other server
                            if (dominion.getChunks().isEmpty()) {
                                continue;
                            }
                            try {
                                String row = buildDominionRow(dominion) + "\n";
                                writer.write(row);
                            } catch (Exception rowEx) {
                                AranarthCore.getInstance().getLogger().warning("Failed to serialize dominion "
                                        + dominion.getId() + " (" + dominion.getName() + ") to file: " + rowEx.getMessage());
                            }
                        }
                    }
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().warning("There was an error saving dominions.txt: " + e.getMessage());
                }
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncDominionsToDatabase);
        }
    }

    /**
     * Builds the pipe-delimited row string for a single Dominion (without trailing newline).
     * Extracted from saveDominions() so it can be reused by syncDominionsToDatabase().
     */
    private static String buildDominionRow(Dominion dominion) {
        String name = dominion.getName();
        String leader = dominion.getLeader().toString();
        StringBuilder members = new StringBuilder();
        for (UUID memberUuid : dominion.getMembers()) {
            if (members.isEmpty()) {
                members = new StringBuilder(memberUuid.toString());
            } else {
                members.append("***").append(memberUuid.toString());
            }
        }
        String membersString = members.toString();

        StringBuilder allies = new StringBuilder();
        for (UUID alliedUuid : dominion.getAllied()) {
            if (allies.isEmpty()) {
                allies = new StringBuilder(alliedUuid.toString());
            } else {
                allies.append("***").append(alliedUuid.toString());
            }
        }
        String alliesString = allies.toString();

        StringBuilder truced = new StringBuilder();
        for (UUID trucedUuid : dominion.getTruced()) {
            if (truced.isEmpty()) {
                truced = new StringBuilder(trucedUuid.toString());
            } else {
                truced.append("***").append(trucedUuid.toString());
            }
        }
        String trucedString = truced.toString();

        StringBuilder enemies = new StringBuilder();
        for (UUID enemiedUuid : dominion.getEnemied()) {
            if (enemies.isEmpty()) {
                enemies = new StringBuilder(enemiedUuid.toString());
            } else {
                enemies.append("***").append(enemiedUuid.toString());
            }
        }
        String enemiesString = enemies.toString();

        String worldName = dominion.getDominionHomeWorldName();

        StringBuilder chunks = new StringBuilder();
        for (Chunk chunk : dominion.getChunks()) {
            String chunkXZ = chunk.getX() + "," + chunk.getZ();
            if (chunks.isEmpty()) {
                chunks = new StringBuilder(chunkXZ);
            } else {
                chunks.append("***").append(chunkXZ);
            }
        }
        String chunksString = chunks.toString();

        Location dominionHome = dominion.getDominionHome();
        String x = dominionHome.getX() + "";
        String y = dominionHome.getY() + "";
        String z = dominionHome.getZ() + "";
        String yaw = dominionHome.getYaw() + "";
        String pitch = dominionHome.getPitch() + "";
        String foodString = ItemUtils.itemStackArrayToBase64(dominion.getFood());
        int claimableResources = dominion.getClaimableResources();

        String conquered = "";
        for (int i = 0; i < dominion.getConquered().size(); i++) {
            conquered += dominion.getConquered().get(i);
            if (i < dominion.getConquered().size() - 1) {
                conquered += "_";
            }
        }

        // Keep balance at the end
        String balance = dominion.getBalance() + "";

        String dominionId = dominion.getId().toString();

        StringBuilder memberRanksBuilder = new StringBuilder();
        for (Map.Entry<UUID, DominionRank> entry : dominion.getMemberRanks().entrySet()) {
            if (!memberRanksBuilder.isEmpty()) {
                memberRanksBuilder.append("***");
            }
            memberRanksBuilder.append(entry.getKey()).append(":").append(entry.getValue().name());
        }
        String memberRanksString = memberRanksBuilder.toString();

        return dominionId + "|" + name + "|" + leader + "|" + membersString + "|" + alliesString + "|" + trucedString + "|"
                + enemiesString + "|" + worldName + "|" + chunksString + "|"
                + x + "|" + y + "|" + z + "|" + yaw + "|" + pitch + "|" + foodString + "|" + claimableResources + "|"
                + conquered + "|"
                // Keep balance before memberRanks
                + balance + "|" + memberRanksString + "|" + (dominion.isMemberPvpEnabled() ? "1" : "0") + "|" + (dominion.isMobSpawningEnabled() ? "1" : "0")
                + "|" + dominion.getConqueredRequestTimestamp() + "|" + dominion.getLastConquerAttemptTimestamp()
                + "|" + dominion.getRebelRequestTimestamp()
                + "|" + dominion.getConqueredRequestDefenderLastSeen()
                + "|" + dominion.getRebelRequestConquerorLastSeen()
                + "|" + dominion.getLastRebelAttemptTimestamp()
                + "|" + dominion.getConqueredTimestamp()
                + "|" + dominion.getBoughtChunks()
                + "|" + dominion.getDominionLevel()
                + "|" + dominion.getCachedFarmlandCount()
                + "|" + dominion.getCachedLivestockCount()
                + "|" + dominion.getFoundedTimestamp()
                + "|" + dominion.getLevelDropTimestamp()
                + "|" + dominion.getBoughtOutpostChunks()
                + "|" + dominion.getCachedLivestockByWorld().entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining(";"))
                + "|" + (dominion.isBendingEnabled() ? "1" : "0")
                + "|" + (Objects.nonNull(dominion.getConqueredRequest()) ? dominion.getConqueredRequest().toString() : "")
                + "|" + (Objects.nonNull(dominion.getRebelRequest()) ? dominion.getRebelRequest().toString() : "")
                + "|" + dominion.getMapColor()
                + "|" + (dominion.isExplosionEnabled() ? "1" : "0")
                + "|" + dominion.getClaimFoodYields().stream()
                .map(v -> String.format("%.4f", v))
                .collect(Collectors.joining(","))
                + "|" + dominion.getDisabledResourceCategories().stream()
                .map(Enum::name)
                .collect(Collectors.joining(","))
                + "|" + dominion.getCrumbleNotifiedChunks();
    }

    /**
     * Initializes dominion permissions from dominions_permissions.txt.
     * Must be called after loadDominions().
     */
    public static void loadDominionPermissions() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "dominions_permissions.txt";
        File file = new File(filePath);

        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the dominions_permissions file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#")) {
                    continue;
                }

                // Format: dominionId|permissions
                // permissions: NEWCOMER:PERM1,PERM2;CITIZEN:PERM3;ALLIED:PERM4,...
                String[] fields = row.split("\\|", -1);
                if (fields.length < 2) {
                    continue;
                }

                UUID dominionId = UUID.fromString(fields[0]);
                Dominion dominion = DominionUtils.getDominionById(dominionId);
                if (Objects.isNull(dominion)) {
                    continue;
                }

                Map<DominionRank, Set<DominionPermission>> allPerms = new EnumMap<>(DominionRank.class);
                if (!fields[1].isEmpty()) {
                    for (String rankEntry : fields[1].split(";")) {
                        String[] parts = rankEntry.split(":", 2);
                        if (parts.length == 2) {
                            try {
                                DominionRank rank = DominionRank.valueOf(parts[0]);
                                Set<DominionPermission> perms = new HashSet<>();
                                if (!parts[1].isEmpty()) {
                                    for (String permName : parts[1].split(",")) {
                                        try {
                                            perms.add(DominionPermission.fromName(permName));
                                        } catch (IllegalArgumentException ignored) {
                                        }
                                    }
                                }
                                allPerms.put(rank, perms);
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                    }
                }

                // LEADER always has all permissions regardless of what was persisted,
                // since new permissions added to the enum would otherwise be missing.
                allPerms.put(DominionRank.LEADER, new HashSet<>(Arrays.asList(DominionPermission.values())));
                // For ranks with no stored permissions, fall back to defaults
                DominionPermissions defaults = DominionPermissions.createDefaults();
                for (DominionRank rank : DominionRank.values()) {
                    if (rank == DominionRank.LEADER) {
                        continue;
                    }
                    if (!allPerms.containsKey(rank)) {
                        allPerms.put(rank, new HashSet<>(defaults.getPermissions(rank)));
                    }
                }
                dominion.setDominionPermissions(new DominionPermissions(allPerms));
            }
            AranarthCore.getInstance().getLogger().info("All dominion permissions have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading dominion permissions!");
        }
    }

    /**
     * Saves dominion permissions to dominions_permissions.txt.
     */
    public static void saveDominionPermissions() {
        List<Dominion> dominions = DominionUtils.getDominions();
        if (Objects.isNull(dominions) || dominions.isEmpty()) {
            return;
        }

        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "dominions_permissions.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new dominions_permissions.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred creating dominions_permissions.txt");
                return;
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                writer.write("#dominionId|permissions\n");
                writer.write("#permissions format: RANK:PERM1,PERM2;RANK2:PERM3,...\n");

                for (Dominion dominion : dominions) {
                    DominionPermissions perms = dominion.getDominionPermissions();
                    if (Objects.isNull(perms)) {
                        continue;
                    }

                    // Serialize all permissions (ranks and relations) into one field
                    StringBuilder builder = new StringBuilder();
                    for (Map.Entry<DominionRank, Set<DominionPermission>> entry : perms.getPermissionsMap().entrySet()) {
                        if (!builder.isEmpty()) {
                            builder.append(";");
                        }
                        String permList = entry.getValue().stream()
                                .map(DominionPermission::name)
                                .collect(Collectors.joining(","));
                        builder.append(entry.getKey().name()).append(":").append(permList);
                    }

                    writer.write(dominion.getId().toString() + "|" + builder + "\n");
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error saving dominion permissions!");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncDominionPermissionsToDatabase);
        }
    }

    /**
     * Loads per-player dominion permission overrides from dominions_player_permissions.txt.
     */
    public static void loadDominionPlayerPermissions() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "dominions_player_permissions.txt";
        File file = new File(filePath);

        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the dominions_player_permissions file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#") || row.isBlank()) {
                    continue;
                }

                String[] fields = row.split("\\|", -1);
                if (fields.length < 2) {
                    continue;
                }

                UUID dominionId;
                try {
                    dominionId = UUID.fromString(fields[0]);
                } catch (IllegalArgumentException ignored) {
                    continue;
                }

                Dominion dominion = DominionUtils.getDominionById(dominionId);
                if (Objects.isNull(dominion)) {
                    continue;
                }

                Map<UUID, Map<DominionPermission, Boolean>> allOverrides = new HashMap<>();

                if (!fields[1].isEmpty()) {
                    for (String playerEntry : fields[1].split(";")) {
                        String[] parts = playerEntry.split(":", 2);
                        if (parts.length != 2) {
                            continue;
                        }

                        UUID playerUuid;
                        try {
                            playerUuid = UUID.fromString(parts[0]);
                        } catch (IllegalArgumentException ignored) {
                            continue;
                        }

                        Map<DominionPermission, Boolean> overrides = new HashMap<>();
                        if (!parts[1].isEmpty()) {
                            for (String permEntry : parts[1].split(",")) {
                                String[] kv = permEntry.split("=", 2);
                                if (kv.length != 2) {
                                    continue;
                                }
                                try {
                                    DominionPermission perm = DominionPermission.fromName(kv[0]);
                                    boolean value = Boolean.parseBoolean(kv[1]);
                                    overrides.put(perm, value);
                                } catch (IllegalArgumentException ignored) {
                                }
                            }
                        }
                        if (!overrides.isEmpty()) {
                            allOverrides.put(playerUuid, overrides);
                        }
                    }
                }

                dominion.setPlayerPermissionOverrides(allOverrides);
            }

            AranarthCore.getInstance().getLogger().info("All dominion player permissions have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading dominion player permissions!");
        }
    }

    /**
     * Saves per-player dominion permission overrides to dominions_player_permissions.txt.
     */
    public static void saveDominionPlayerPermissions() {
        List<Dominion> dominions = DominionUtils.getDominions();
        if (Objects.isNull(dominions) || dominions.isEmpty()) {
            return;
        }

        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "dominions_player_permissions.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new dominions_player_permissions.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred creating dominions_player_permissions.txt");
                return;
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                writer.write("#dominionId|playerOverrides\n");
                writer.write("#format: dominionId|playerUUID:PERM1=true,PERM2=false;playerUUID2:PERM3=true\n");

                for (Dominion dominion : dominions) {
                    Map<UUID, Map<DominionPermission, Boolean>> allOverrides =
                            dominion.getPlayerPermissionOverrides();
                    if (allOverrides.isEmpty()) {
                        continue;
                    }

                    StringBuilder builder = new StringBuilder();
                    for (Map.Entry<UUID, Map<DominionPermission, Boolean>> playerEntry
                            : allOverrides.entrySet()) {
                        if (playerEntry.getValue().isEmpty()) {
                            continue;
                        }

                        if (!builder.isEmpty()) {
                            builder.append(";");
                        }
                        builder.append(playerEntry.getKey().toString()).append(":");

                        String permStr = playerEntry.getValue().entrySet().stream()
                                .map(e -> e.getKey().name() + "=" + e.getValue())
                                .collect(Collectors.joining(","));
                        builder.append(permStr);
                    }

                    if (!builder.isEmpty()) {
                        writer.write(dominion.getId().toString() + "|" + builder + "\n");
                    }
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error saving dominion player permissions!");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncDominionPlayerPermissionsToDatabase);
        }
    }

    /**
     * Loads dominion region assignments from dominions_regions.txt.
     * Must be called after loadDominions().
     */
    public static void loadDominionRegions() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "dominions_regions.txt";
        File file = new File(filePath);

        // Regions were previously called plots, so an old file is renamed and used
        File legacyFile = new File(file.getParentFile(), "dominions_plots.txt");
        if (!file.exists() && legacyFile.exists() && legacyFile.renameTo(file)) {
            AranarthCore.getInstance().getLogger().info("Renamed dominions_plots.txt to dominions_regions.txt");
        }

        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the dominions_regions file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#") || row.isBlank()) {
                    continue;
                }

                String[] fields = row.split("\\|", -1);
                if (fields.length < 2) {
                    continue;
                }

                UUID dominionId;
                try {
                    dominionId = UUID.fromString(fields[0]);
                } catch (IllegalArgumentException ignored) {
                    continue;
                }

                Dominion dominion = DominionUtils.getDominionById(dominionId);
                if (Objects.isNull(dominion)) {
                    continue;
                }

                applyDominionRegionsString(fields[1], dominion);
            }

            reader.close();
            AranarthCore.getInstance().getLogger().info("Dominion regions initialized from file");
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("dominions_regions.txt not found, skipping");
        }
    }

    /**
     * Saves dominion region assignments to dominions_regions.txt.
     */
    public static void saveDominionRegions() {
        List<Dominion> dominions = DominionUtils.getDominions();
        if (Objects.isNull(dominions) || dominions.isEmpty()) {
            return;
        }

        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "dominions_regions.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new dominions_regions.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred creating dominions_regions.txt");
                return;
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                writer.write("#dominionId|regions\n");
                writer.write(
                        "#format: dominionId|regionName=uuid1,uuid2+world:chunkX:chunkZ,world:chunkX:chunkZ+public|private+mapColor+icon;regionName2=...\n");

                for (Dominion dominion : dominions) {
                    Map<String, Set<UUID>> regions = dominion.getRegionMembers();
                    if (regions.isEmpty()) {
                        continue;
                    }
                    String regionStr = buildDominionRegionsString(dominion);
                    writer.write(dominion.getId().toString() + "|" + regionStr + "\n");
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error saving dominion regions!");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncDominionRegionsToDatabase);
        }
    }

    /**
     * Syncs dominion region assignments to MySQL.
     */
    public static void syncDominionRegionsToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        List<Dominion> dominions = DominionUtils.getDominions();
        if (Objects.isNull(dominions)) {
            return;
        }
        for (Dominion dominion : dominions) {
            // The other server's copy is a stub, and its edits are saved when they are made
            if (!DominionUtils.isHostedHere(dominion)) {
                continue;
            }
            Map<String, Set<UUID>> regions = dominion.getRegionMembers();
            try {
                if (regions.isEmpty()) {
                    // Clear the stored row so a deleted final region does not come back on the next load
                    db.deleteDominionRegions(dominion.getId());
                } else {
                    db.saveDominionRegions(dominion.getId(), buildDominionRegionsString(dominion));
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync dominion regions for " + dominion.getId() + ": " + e.getMessage());
            }
        }
    }

    /**
     * Loads dominion region assignments from MySQL. Falls back to file if empty.
     */
    public static void loadDominionRegionsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllDominionRegions();
        if (all.isEmpty()) {
            loadDominionRegions();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading dominion regions from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID dominionId = entry.getKey();
            Dominion dominion = DominionUtils.getDominionById(dominionId);
            if (Objects.isNull(dominion)) {
                continue;
            }
            try {
                applyDominionRegionsString(entry.getValue(), dominion);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse dominion regions for " + dominionId + ": " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Dominion regions initialized from MySQL");
    }

    /**
     * Parses a dominion regions string and replaces the dominion's regions with it. Regions without the
     * public flag, including those saved before regions could be public, are private. Regions without
     * a map color use the Dominion's color.
     * Format: regionName=uuid1,uuid2+world:x:z,world:x:z+public+&a+STONE;regionName2=...
     */
    private static void applyDominionRegionsString(String raw, Dominion dominion) {
        Map<String, String> regionChunkNames = new HashMap<>();
        Map<String, Set<UUID>> regionMembers = new HashMap<>();
        Set<String> publicRegions = new HashSet<>();
        Map<String, String> regionMapColors = new HashMap<>();
        Map<String, Material> regionIcons = new HashMap<>();
        if (Objects.nonNull(raw) && !raw.isBlank()) {
            for (String regionEntry : raw.split(";")) {
                String[] nameParts = regionEntry.split("=", 2);
                if (nameParts.length != 2) {
                    continue;
                }
                String regionName = nameParts[0];
                String[] dataParts = nameParts[1].split("\\+", 5);
                if (dataParts.length < 2) {
                    continue;
                }
                Set<UUID> members = new HashSet<>();
                if (!dataParts[0].isBlank()) {
                    for (String uuidStr : dataParts[0].split(",")) {
                        try {
                            members.add(UUID.fromString(uuidStr.trim()));
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                }
                regionMembers.put(regionName, members);
                if (!dataParts[1].isBlank()) {
                    for (String chunkKey : dataParts[1].split(",")) {
                        regionChunkNames.put(chunkKey.trim(), regionName);
                    }
                }
                if (dataParts.length >= 3 && dataParts[2].equals("public")) {
                    publicRegions.add(regionName);
                }
                if (dataParts.length >= 4 && !dataParts[3].isBlank()) {
                    regionMapColors.put(regionName, dataParts[3]);
                }
                if (dataParts.length == 5 && !dataParts[4].isBlank()) {
                    Material icon = Material.matchMaterial(dataParts[4]);
                    if (Objects.nonNull(icon)) {
                        regionIcons.put(regionName, icon);
                    }
                }
            }
        }
        dominion.setRegionChunkNames(regionChunkNames);
        dominion.setRegionMembers(regionMembers);
        dominion.setPublicRegions(publicRegions);
        dominion.setRegionMapColors(regionMapColors);
        dominion.setRegionIcons(regionIcons);
    }

    /**
     * Serializes the dominion's regions into a string.
     * Format: regionName=uuid1,uuid2+world:x:z,world:x:z+public+&a+STONE;regionName2=...
     */
    private static String buildDominionRegionsString(Dominion dominion) {
        Map<String, String> regionChunkNames = dominion.getRegionChunkNames();
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Set<UUID>> entry : dominion.getRegionMembers().entrySet()) {
            String regionName = entry.getKey();
            Set<UUID> members = entry.getValue();
            if (!sb.isEmpty()) {
                sb.append(";");
            }
            sb.append(regionName).append("=");
            sb.append(members.stream().map(UUID::toString).collect(Collectors.joining(",")));
            sb.append("+");
            String chunks = regionChunkNames.entrySet().stream()
                    .filter(e -> e.getValue().equals(regionName))
                    .map(Map.Entry::getKey)
                    .collect(Collectors.joining(","));
            sb.append(chunks);
            sb.append("+").append(dominion.isRegionPublic(regionName) ? "public" : "private");
            // The map color and icon are left empty when the region has none of its own
            String mapColor = dominion.getRegionMapColors().get(regionName);
            sb.append("+").append(Objects.nonNull(mapColor) ? mapColor : "");
            Material icon = dominion.getRegionIcons().get(regionName);
            sb.append("+").append(Objects.nonNull(icon) ? icon.name() : "");
        }
        return sb.toString();
    }

    /**
     * Initializes the original players list from original_players.txt.
     * Each line contains a single UUID.
     */
    public static void loadOriginalPlayers() {
        // One-time migration: merge any UUIDs from the local file into the DB so both servers
        // contribute their lists regardless of startup order.
        if (DatabaseManager.isActive()) {
            String currentPath = System.getProperty("user.dir");
            String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                    + "original_players.txt";
            File file = new File(filePath);
            if (file.exists()) {
                List<UUID> fileUuids = new ArrayList<>();
                try (Scanner reader = new Scanner(file)) {
                    while (reader.hasNextLine()) {
                        String row = reader.nextLine().trim();
                        if (row.isEmpty() || row.startsWith("#")) {
                            continue;
                        }
                        try {
                            fileUuids.add(UUID.fromString(row));
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                } catch (FileNotFoundException ignored) {
                }
                if (!fileUuids.isEmpty()) {
                    DatabaseManager.getInstance().mergeOriginalPlayers(fileUuids);
                    AranarthCore.getInstance().getLogger().info("Merged " + fileUuids.size() + " original players from file into database");
                }
                // Retire the file so a later /ac og remove is not undone by re-merging it on the next startup
                File migratedFile = new File(filePath + ".migrated");
                if (!file.renameTo(migratedFile)) {
                    AranarthCore.getInstance().getLogger().warning("Could not rename original_players.txt after migrating it to the database");
                }
            }

            List<UUID> uuids = DatabaseManager.getInstance().loadAllOriginalPlayers();
            AranarthUtils.setOriginalPlayers(uuids);
            AranarthCore.getInstance().getLogger().info("All original players have been initialized from database (" + uuids.size() + " entries)");
        }
    }

    /**
     * Saves a single original player addition or removal to the database.
     */
    public static void saveOriginalPlayer(UUID uuid, boolean isOriginal) {
        if (DatabaseManager.isActive()) {
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(),
                    () -> DatabaseManager.getInstance().setOriginalPlayer(uuid, isOriginal));
        } else {
            AranarthCore.getInstance().getLogger().warning("Database is not active, original players could not be saved!");
        }
    }

    /**
     * Initializes the warps list based on the contents of warps.txt.
     */
    public static void loadWarps() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "warps.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the warps file...");
            List<Home> warps = new ArrayList<>();

            while (reader.hasNextLine()) {
                String row = reader.nextLine();

                // Skip any commented out lines
                if (row.startsWith("#")) {
                    continue;
                }

                // warpName|worldName|x|y|z|yaw|pitch|icon
                String[] fields = row.split("\\|");

                String warpName = fields[0];
                String worldName = fields[1];
                double x = Double.parseDouble(fields[2]);
                double y = Double.parseDouble(fields[3]);
                double z = Double.parseDouble(fields[4]);
                float yaw = Float.parseFloat(fields[5]);
                float pitch = Float.parseFloat(fields[6]);
                Material icon = Material.valueOf(fields[7]);

                Location location = new Location(Bukkit.getWorld(worldName), x, y, z, yaw, pitch);
                Home warp = new Home(warpName, location, icon, worldName);
                warps.add(warp);
            }
            AranarthUtils.setWarps(warps);
            AranarthCore.getInstance().getLogger().info("All warps have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the warps!");
        }
    }

    /**
     * Saves the contents of the warps list to the warps.txt file.
     */
    public static void saveWarps() {
        List<Home> warps = AranarthUtils.getWarps();
        if (Objects.nonNull(warps)) {
            String currentPath = System.getProperty("user.dir");
            String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                    + File.separator + "warps.txt";
            File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
            File file = new File(filePath);

            // If the directory exists
            boolean isDirectoryCreated = true;
            if (!pluginDirectory.isDirectory()) {
                isDirectoryCreated = pluginDirectory.mkdir();
            }
            if (isDirectoryCreated) {
                try {
                    // If the file isn't already there
                    if (file.createNewFile()) {
                        AranarthCore.getInstance().getLogger().info("A new warps.txt file has been generated");
                    }
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().info("An error occurred in the creation of warps.txt");
                }

                try {
                    FileWriter writer = new AtomicFileWriter(filePath);
                    writer.write("#warpName|worldName|x|y|z|yaw|pitch|icon\n");

                    for (Home warp : AranarthUtils.getWarps()) {
                        String warpName = warp.getName();
                        String worldName = warp.getWorldName();
                        String x = warp.getLocation().getX() + "";
                        String y = warp.getLocation().getY() + "";
                        String z = warp.getLocation().getZ() + "";
                        String yaw = warp.getLocation().getYaw() + "";
                        String pitch = warp.getLocation().getPitch() + "";
                        String icon = warp.getIcon().name();

                        String row = warpName + "|" + worldName + "|" + x + "|" + y + "|" + z
                                + "|" + yaw + "|" + pitch + "|" + icon + "\n";
                        writer.write(row);
                    }

                    writer.close();
                } catch (IOException e) {
                    AranarthCore.getInstance().getLogger().info("There was an error in saving the warps");
                }
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncWarpsToDatabase);
        }
    }

    /**
     * Initializes the punishments list based on the contents of punishments.txt.
     */
    public static void loadPunishments() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "punishments.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the punishments file...");
            HashMap<UUID, List<Punishment>> punishments = new HashMap<>();

            while (reader.hasNextLine()) {
                String row = reader.nextLine();

                // Skip any commented out lines
                if (row.startsWith("#")) {
                    continue;
                }

                // uuid|date|type|reason|appliedBy|category (the category is only written when there is one)
                String[] fields = row.split("\\|");

                UUID uuid = UUID.fromString(fields[0]);
                LocalDateTime date = LocalDateTime.ofInstant(Instant.ofEpochMilli(Long.parseLong(fields[1])), ZoneId.systemDefault());
                String type = fields[2];
                String reason = fields[3];
                UUID appliedBy = null;
                if (!fields[4].equals("CONSOLE")) {
                    appliedBy = UUID.fromString(fields[4]);
                }
                String category = fields.length > 5 ? fields[5] : null;
                Punishment punishment = new Punishment(uuid, date, type, reason, appliedBy, category);
                AranarthUtils.addPunishment(uuid, punishment, true);
            }
            AranarthCore.getInstance().getLogger().info("All punishments have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the punishments!");
        }
    }

    /**
     * Saves the contents of the punishments list to the punishments.txt file.
     */
    public static void savePunishments() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "punishments.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new punishments.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of punishments.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                writer.write("#uuid|date|type|reason|appliedBy\n");

                for (UUID uuid : AranarthUtils.getAllPunishments().keySet()) {
                    for (Punishment punishment : AranarthUtils.getPunishments(uuid)) {
                        String uuidString = uuid.toString();
                        String date = punishment.getDate().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + "";
                        String type = punishment.getType();
                        String reason = punishment.getReason();
                        UUID appliedByUuid = punishment.getAppliedBy();
                        String appliedBy = "";
                        if (Objects.isNull(appliedByUuid)) {
                            appliedBy = "CONSOLE";
                        } else {
                            appliedBy = appliedByUuid.toString();
                        }

                        String category = Objects.nonNull(punishment.getCategory()) ? "|" + punishment.getCategory() : "";
                        String row = uuidString + "|" + date + "|" + type + "|" + reason + "|" + appliedBy + category + "\n";
                        writer.write(row);
                    }
                }

                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the punishments");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(
                    PersistenceUtils::syncPunishmentsToDatabase);
        }
    }

    /**
     * Initializes the avatars list based on the contents of avatars.txt.
     */
    public static void loadAvatars() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "avatars.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the avatars file...");
            HashMap<UUID, List<Punishment>> punishments = new HashMap<>();

            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.equals("none")) {
                    AvatarUtils.addAvatar(null);
                    continue;
                }

                // Skip any commented out lines
                if (row.startsWith("#")) {
                    // Applies the avatar's binds to ensure they are not reset upon relogging
                    if (row.contains("*")) {
                        String noHashtag = row.substring(1);
                        String[] parts = noHashtag.split("\\*");

                        Avatar currentAvatar = AvatarUtils.getCurrentAvatar();
                        if (Objects.nonNull(currentAvatar)) {
                            OfflineBendingPlayer bendingPlayer = BendingPlayer.getOfflineBendingPlayer(
                                    Bukkit.getOfflinePlayer(currentAvatar.getUuid()).getName());
                            if (Objects.nonNull(bendingPlayer)) {
                                bendingPlayer.bindAbility(parts[1], Integer.parseInt(parts[0]));
                            }
                        }
                    }

                    continue;
                }

                // uuid|startInGame|endInGame|startInRealLife|endInRealLife|element|endedByInactivity
                String[] fields = row.split("\\|");

                UUID uuid = UUID.fromString(fields[0]);
                String startInGame = fields[1];
                String endInGame = fields[2];
                String startInRealLife = fields[3];
                String endInRealLife = fields[4];
                char element = fields[5].charAt(0);

                Avatar avatar = new Avatar(uuid, startInGame, endInGame, startInRealLife, endInRealLife, element);
                // Rows saved before this field was added do not have it
                avatar.setEndedByInactivity(fields.length > 6 && Boolean.parseBoolean(fields[6]));
                AvatarUtils.addAvatar(avatar);
            }
            AranarthCore.getInstance().getLogger().info("All avatars have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the avatars!");
        }
    }

    /**
     * Saves the contents of the avatars list to the avatars.txt file.
     */
    public static void saveAvatars() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "avatars.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new avatars.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of avatars.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);

                // Saving the avatar's binds to ensure they are not reset upon relogging
                Avatar currentAvatar = AvatarUtils.getCurrentAvatar();
                if (Objects.nonNull(currentAvatar)) {
                    OfflineBendingPlayer currentAvatarBendingPlayer = BendingPlayer.getBendingPlayer(Bukkit.getOfflinePlayer(currentAvatar.getUuid()));
                    if (Objects.nonNull(currentAvatarBendingPlayer)) {
                        for (int index : currentAvatarBendingPlayer.getAbilities().keySet()) {
                            writer.write("#" + index + "*" + currentAvatarBendingPlayer.getAbilities().get(index) + "\n");
                        }
                    }
                }

                writer.write("#uuid|startInGame|endInGame|startInRealLife|endInRealLife|element|endedByInactivity\n");

                for (Avatar avatar : AvatarUtils.getAvatars()) {
                    if (Objects.isNull(avatar)) {
                        writer.write("none\n");
                    } else {
                        String uuid = avatar.getUuid().toString();
                        String startInGame = avatar.getStartInGame();
                        String endInGame = avatar.getEndInGame();
                        String startInRealLife = avatar.getStartInRealLife();
                        String endInRealLife = avatar.getEndInRealLife();
                        char element = avatar.getElement();

                        writer.write(uuid + "|" + startInGame + "|" + endInGame + "|"
                                + startInRealLife + "|" + endInRealLife + "|" + element + "|" + avatar.isEndedByInactivity() + "\n");
                    }
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the avatars");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            syncAvatarsToDatabase();
        }
    }

    /**
     * Initializes the avatar's binds' based on the contents of avatar_binds.txt.
     */
    public static void loadAvatarBinds() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "avatar_binds.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the avatar_binds file...");
            HashMap<UUID, List<Punishment>> punishments = new HashMap<>();

            while (reader.hasNextLine()) {
                String row = reader.nextLine();

                // Applies the avatar's binds to ensure they are not reset upon relogging
                String[] parts = row.split("\\*");
                Avatar currentAvatar = AvatarUtils.getCurrentAvatar();
                if (Objects.nonNull(currentAvatar)) {
                    OfflineBendingPlayer bendingPlayer = BendingPlayer.getOfflineBendingPlayer(Bukkit.getOfflinePlayer(currentAvatar.getUuid()).getName());
                    if (Objects.nonNull(bendingPlayer)) {
                        bendingPlayer.bindAbility(parts[1], Integer.parseInt(parts[0]));
                    }
                }
            }
            AranarthCore.getInstance().getLogger().info("The avatar's binds have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the avatar's binds!");
        }
    }

    /**
     * Saves the avatar's binds to the avatar_binds.txt file.
     */
    public static void saveAvatarBinds() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "avatar_binds.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new avatar_binds.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of avatar_binds.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);

                // Saving the avatar's binds to ensure they are not reset upon relogging
                Avatar currentAvatar = AvatarUtils.getCurrentAvatar();
                if (Objects.nonNull(currentAvatar)) {
                    BendingPlayer currentAvatarBendingPlayer = BendingPlayer.getBendingPlayer(Bukkit.getOfflinePlayer(currentAvatar.getUuid()));
                    if (Objects.nonNull(currentAvatarBendingPlayer)) {
                        for (int index : currentAvatarBendingPlayer.getAbilities().keySet()) {
                            writer.write(index + "*" + currentAvatarBendingPlayer.getAbilities().get(index) + "\n");
                        }
                    }
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the avatar binds");
            }
        }
        // MySQL sync (updates the same server_avatars table)
        if (DatabaseManager.isActive()) {
            syncAvatarsToDatabase();
        }
    }

    /**
     * Initializes the active server boosts based on the contents of boosts.txt.
     */
    public static void loadBoosts() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "boosts.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the server boosts file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                String[] parts = row.split("\\|");

                Boost boost = Boost.valueOf(parts[0]);
                LocalDateTime end = LocalDateTime.ofInstant(Instant.ofEpochMilli(Long.parseLong(parts[1])), ZoneId.systemDefault());
                if (end.isBefore(LocalDateTime.now())) {
                    AranarthCore.getInstance().getLogger().info("Skipping expired boost on load: " + boost.name() + " (expired=" + end + ")");
                    continue;
                }
                AranarthCore.getInstance().getLogger().info("Loading boost from file: " + boost.name() + " expires=" + end);
                AranarthUtils.addServerBoost(boost, end, null, false);
            }
            AranarthCore.getInstance().getLogger().info("The server boosts have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the server boosts");
        }
    }

    /**
     * Saves the active server boosts to the boosts.txt file.
     */
    public static void saveBoosts() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "boosts.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new boosts.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of boosts.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);

                HashMap<Boost, LocalDateTime> boosts = AranarthUtils.getServerBoosts();
                if (!boosts.isEmpty()) {
                    for (Boost boost : boosts.keySet()) {
                        LocalDateTime ldt = boosts.get(boost);
                        writer.write(boost.name() + "|" + ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + "\n");
                    }
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the server boosts");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(
                    PersistenceUtils::syncBoostsToDatabase);
        }
    }

    /**
     * Initializes the compressible items lists based on the contents of compressible.txt.
     */
    public static void loadCompressible() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "compressible.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the compressible items lists file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                String[] parts = row.split("\\*");
                UUID uuid = UUID.fromString(parts[0]);
                for (int i = 1; i < parts.length; i++) {
                    Material material = Material.valueOf(parts[i]);
                    AranarthUtils.addCompressibleItem(uuid, material);
                }
            }
            AranarthCore.getInstance().getLogger().info("The compressible items lists have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the compressible items lists");
        }
    }

    /**
     * Saves the compressible items lists to the compressible.txt file.
     */
    public static void saveCompressible() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "compressible.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new compressible.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of compressible.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                HashMap<UUID, List<Material>> compressibleTypes = AranarthUtils.getCompressibleTypes();
                for (UUID uuid : compressibleTypes.keySet()) {
                    String line = uuid.toString() + "*";
                    List<Material> materials = compressibleTypes.get(uuid);
                    if (materials.isEmpty()) {
                        continue;
                    } else {
                        for (int i = 0; i < materials.size(); i++) {
                            Material material = materials.get(i);
                            line += material.name();
                            if (i < materials.size() - 1) {
                                line += "*";
                            }
                        }
                    }
                    writer.write(line + "\n");
                }

                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the compressible items lists");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncCompressibleToDatabase);
        }
    }

    /**
     * Loads the shop locations based on the contents of shop_locations.txt.
     */
    public static void loadShopLocations() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "shop_locations.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the shop locations file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#")) {
                    continue;
                }
                // Split off optional custom name (appended after '|')
                String customName = null;
                int pipeIdx = row.indexOf('|');
                if (pipeIdx >= 0) {
                    customName = row.substring(pipeIdx + 1);
                    row = row.substring(0, pipeIdx);
                }
                String[] parts = row.split("_");
                UUID uuid = UUID.fromString(parts[0]);
                String world = parts[1];
                double x = Double.parseDouble(parts[2]);
                double y = Double.parseDouble(parts[3]);
                double z = Double.parseDouble(parts[4]);
                float yaw = Float.parseFloat(parts[5]);
                float pitch = Float.parseFloat(parts[6]);
                Location location = new Location(Bukkit.getWorld(world), x, y, z, yaw, pitch);
                AranarthUtils.createShopLocation(uuid, location);

                // Extended format: includes island center coordinates (parts[7] and parts[8])
                if (parts.length >= 9) {
                    int centerX = Integer.parseInt(parts[7]);
                    int centerZ = Integer.parseInt(parts[8]);
                    AranarthUtils.addShopIslandCenter(uuid, centerX, centerZ);
                }

                if (Objects.nonNull(customName) && !customName.isEmpty()) {
                    AranarthUtils.setShopName(uuid, customName);
                }
            }
            AranarthCore.getInstance().getLogger().info("The shop locations have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the shop locations");
        }
    }

    /**
     * Saves the shop locations to the shop_locations.txt file.
     */
    public static void saveShopLocations() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "shop_locations.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new shop_locations.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of shop_locations.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                HashMap<UUID, Location> shopLocations = AranarthUtils.getShopLocations();
                HashMap<UUID, int[]> shopIslandCenters = AranarthUtils.getShopIslandCenters();
                for (UUID uuid : shopLocations.keySet()) {
                    Location location = shopLocations.get(uuid);
                    if (Objects.isNull(location.getWorld())) {
                        AranarthCore.getInstance().getLogger().warning("Skipping shop island location save for " + uuid + ": null world (shutdown race)");
                        continue;
                    }
                    String shopLocation = uuid + "_";
                    shopLocation += location.getWorld().getName() + "_";
                    shopLocation += location.getX() + "_";
                    shopLocation += location.getY() + "_";
                    shopLocation += location.getZ() + "_";
                    shopLocation += location.getYaw() + "_";
                    shopLocation += location.getPitch();
                    // Append island center if available
                    int[] center = shopIslandCenters.get(uuid);
                    if (Objects.nonNull(center)) {
                        shopLocation += "_" + center[0] + "_" + center[1];
                    }
                    // Append custom shop name if set
                    String customName = AranarthUtils.getShopNames().get(uuid);
                    if (Objects.nonNull(customName) && !customName.isEmpty()) {
                        shopLocation += "|" + customName;
                    }
                    writer.write(shopLocation + "\n");
                }

                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the shop locations");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncShopLocationsToDatabase);
        }
    }

    /**
     * Loads the shop island counter from config.yml (key: shop.island-counter).
     * Guards against a stale/missing counter (e.g. after a server migration) by
     * computing the minimum safe value from the already-loaded island centers and
     * using whichever is larger.
     */
    public static void loadShopIslandCounter() {
        int counter = AranarthCore.getInstance().getConfig().getInt("shop.island-counter", 0);

        // Derive the minimum safe counter from loaded island centers so we never
        // collide with an existing plot if config.yml was reset or not migrated.
        int minSafe = 0;
        for (int[] center : AranarthUtils.getShopIslandCenters().values()) {
            int col = (center[0] - ShopIslandUtils.GRID_SIZE / 2) / ShopIslandUtils.GRID_SIZE;
            int row = (center[1] - ShopIslandUtils.GRID_SIZE / 2) / ShopIslandUtils.GRID_SIZE;
            int index = row * ShopIslandUtils.GRID_ROW_WIDTH + col;
            if (index + 1 > minSafe) {
                minSafe = index + 1;
            }
        }

        if (minSafe > counter) {
            AranarthCore.getInstance().getLogger().warning(
                    "Shop island counter in config.yml (" + counter + ") is behind the highest known island index. Correcting to " + minSafe + ".");
            counter = minSafe;
        }

        AranarthUtils.setShopIslandCounter(counter);
        AranarthCore.getInstance().getLogger().info("Shop island counter loaded: " + counter);
    }

    /**
     * Saves the shop island counter to config.yml (key: shop.island-counter).
     */
    public static void saveShopIslandCounter() {
        AranarthCore.getInstance().getConfig().set("shop.island-counter", AranarthUtils.getShopIslandCounter());
        AranarthCore.getInstance().saveConfig();
    }

    /**
     * Loads shop collaborators from shop_collaborators.txt.
     */
    public static void loadShopCollaborators() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "shop_collaborators.txt";
        File file = new File(filePath);

        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the shop collaborators file...");
            while (reader.hasNextLine()) {
                String row = reader.nextLine().trim();
                if (row.isEmpty() || row.startsWith("#")) {
                    continue;
                }
                String[] parts = row.split(":");
                if (parts.length < 2) {
                    continue;
                }
                UUID ownerUuid = UUID.fromString(parts[0]);
                for (String collab : parts[1].split(",")) {
                    collab = collab.trim();
                    if (!collab.isEmpty()) {
                        AranarthUtils.addShopCollaborator(ownerUuid, UUID.fromString(collab));
                    }
                }
            }
            reader.close();
            AranarthCore.getInstance().getLogger().info("Shop collaborators have been initialized");
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading shop collaborators");
        }
    }

    /**
     * Saves shop collaborators to shop_collaborators.txt.
     */
    public static void saveShopCollaborators() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "shop_collaborators.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new shop_collaborators.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of shop_collaborators.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                for (Map.Entry<UUID, Set<UUID>> entry : AranarthUtils.getShopCollaborators().entrySet()) {
                    if (entry.getValue().isEmpty()) {
                        continue;
                    }
                    StringBuilder sb = new StringBuilder(entry.getKey().toString()).append(":");
                    sb.append(String.join(",", entry.getValue().stream().map(UUID::toString).toArray(String[]::new)));
                    writer.write(sb + "\n");
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving shop collaborators");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncShopCollaboratorsToDatabase);
        }
    }

    /**
     * Loads the votes on the contents of votes.txt.
     */
    public static void loadVotes() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "votes.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the votes file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#")) {
                    continue;
                }

                String[] parts = row.split("\\|");
                // #uuid|keyNum|timestamp
                UUID uuid = UUID.fromString(parts[0]);
                int keyNum = Integer.parseInt(parts[1]);
                long timestamp = Long.parseLong(parts[2]);
                AranarthUtils.addVote(new AranarthVote(uuid, keyNum, timestamp));
            }
            AranarthCore.getInstance().getLogger().info("The votes have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the votes");
        }
    }

    /**
     * Saves the votes to the votes.txt file.
     */
    public static void saveVotes() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "votes.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new votes.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of votes.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                writer.write("#uuid|keyNum|timestamp\n");
                for (AranarthVote vote : AranarthUtils.getVotes()) {
                    UUID uuid = vote.getUuid();
                    int keyNum = vote.getPointsRewarded();
                    long timestamp = vote.getTimestamp();
                    writer.write(uuid.toString() + "|" + keyNum + "|" + timestamp + "\n");
                }

                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the votes");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(
                    PersistenceUtils::syncVotesToDatabase);
        }
    }

    /**
     * Loads the sentinels based on the contents of sentinels.txt.
     */
    public static void loadSentinels() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "sentinels.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the sentinels file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                String[] playerParts = row.split("\\|");
                UUID playerUuid = UUID.fromString(playerParts[0]);
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(playerUuid);
                if (Objects.isNull(aranarthPlayer)) {
                    continue;
                }

                HashMap<EntityType, List<Sentinel>> sentinels = new HashMap<>();

                List<Sentinel> horse = new ArrayList<>();
                String[] horseParts = playerParts[1].split("___");
                for (int i = 1; i < horseParts.length; i++) {
                    String[] parts = horseParts[i].split("_");
                    UUID uuid = UUID.fromString(parts[0]);
                    World world = Bukkit.getWorld(parts[1]);
                    int x = Integer.parseInt(parts[2]);
                    int y = Integer.parseInt(parts[3]);
                    int z = Integer.parseInt(parts[4]);
                    Location loc = new Location(world, x, y, z);
                    Sentinel sentinel = new Sentinel(uuid, EntityType.HORSE, loc);
                    sentinel.setWorldName(parts[1]);
                    horse.add(sentinel);
                }

                List<Sentinel> ironGolems = new ArrayList<>();
                String[] golemParts = playerParts[2].split("___");
                for (int i = 1; i < golemParts.length; i++) {
                    String[] parts = golemParts[i].split("_");
                    UUID uuid = UUID.fromString(parts[0]);
                    World world = Bukkit.getWorld(parts[1]);
                    int x = Integer.parseInt(parts[2]);
                    int y = Integer.parseInt(parts[3]);
                    int z = Integer.parseInt(parts[4]);
                    Location loc = new Location(world, x, y, z);
                    Sentinel sentinel = new Sentinel(uuid, EntityType.IRON_GOLEM, loc);
                    sentinel.setWorldName(parts[1]);
                    ironGolems.add(sentinel);
                }

                List<Sentinel> wolves = new ArrayList<>();
                String[] wolfParts = playerParts[3].split("___");
                for (int i = 1; i < wolfParts.length; i++) {
                    String[] parts = wolfParts[i].split("_");
                    UUID uuid = UUID.fromString(parts[0]);
                    World world = Bukkit.getWorld(parts[1]);
                    int x = Integer.parseInt(parts[2]);
                    int y = Integer.parseInt(parts[3]);
                    int z = Integer.parseInt(parts[4]);
                    Location loc = new Location(world, x, y, z);
                    Sentinel sentinel = new Sentinel(uuid, EntityType.WOLF, loc);
                    sentinel.setWorldName(parts[1]);
                    wolves.add(sentinel);
                }

                sentinels.put(EntityType.HORSE, horse);
                sentinels.put(EntityType.IRON_GOLEM, ironGolems);
                sentinels.put(EntityType.WOLF, wolves);
                aranarthPlayer.setSentinels(sentinels);
                AranarthUtils.setPlayer(playerUuid, aranarthPlayer);
            }
            AranarthCore.getInstance().getLogger().info("The sentinels have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the sentinels");
        }
    }

    /**
     * Saves the sentinels to the sentinels.txt file.
     */
    public static void saveSentinels() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "sentinels.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new sentinels.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of sentinels.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                HashMap<UUID, AranarthPlayer> aranarthPlayers = AranarthUtils.getAranarthPlayers();
                for (UUID uuid : aranarthPlayers.keySet()) {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
                    HashMap<EntityType, List<Sentinel>> sentinels = aranarthPlayer.getSentinels();
                    if (Objects.isNull(sentinels) || sentinels.isEmpty()) {
                        continue;
                    }

                    String playerSentinels = uuid + "|";

                    // Ensures that all types of sentinels have been initialized
                    if (Objects.isNull(sentinels.get(EntityType.HORSE))) {
                        sentinels.put(EntityType.HORSE, new ArrayList<>());
                    }
                    playerSentinels += EntityType.HORSE.name() + "___";
                    for (Sentinel sentinel : sentinels.get(EntityType.HORSE)) {
                        playerSentinels += sentinel.getUuid() + "_";
                        Location loc = sentinel.getLocation();
                        playerSentinels += sentinel.getWorldName() + "_";
                        playerSentinels += loc.getBlockX() + "_";
                        playerSentinels += loc.getBlockY() + "_";
                        playerSentinels += loc.getBlockZ() + "___";
                    }
                    playerSentinels += "|";

                    if (Objects.isNull(sentinels.get(EntityType.IRON_GOLEM))) {
                        sentinels.put(EntityType.IRON_GOLEM, new ArrayList<>());
                    }
                    playerSentinels += EntityType.IRON_GOLEM.name() + "___";
                    for (Sentinel sentinel : sentinels.get(EntityType.IRON_GOLEM)) {
                        playerSentinels += sentinel.getUuid() + "_";
                        Location loc = sentinel.getLocation();
                        playerSentinels += sentinel.getWorldName() + "_";
                        playerSentinels += loc.getBlockX() + "_";
                        playerSentinels += loc.getBlockY() + "_";
                        playerSentinels += loc.getBlockZ() + "___";
                    }
                    playerSentinels += "|";

                    if (Objects.isNull(sentinels.get(EntityType.WOLF))) {
                        sentinels.put(EntityType.WOLF, new ArrayList<>());
                    }
                    playerSentinels += EntityType.WOLF.name() + "___";
                    for (Sentinel sentinel : sentinels.get(EntityType.WOLF)) {
                        playerSentinels += sentinel.getUuid() + "_";
                        Location loc = sentinel.getLocation();
                        playerSentinels += sentinel.getWorldName() + "_";
                        playerSentinels += loc.getBlockX() + "_";
                        playerSentinels += loc.getBlockY() + "_";
                        playerSentinels += loc.getBlockZ() + "___";
                    }

                    playerSentinels += "\n";
                    writer.write(playerSentinels);
                }

                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the sentinels");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncSentinelsToDatabase);
        }
    }

    /**
     * Initializes the kill and death counts based on the contents of kills_and_deaths.txt.
     */
    public static void loadKillDeathCount() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "kills_and_deaths.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);

            AranarthCore.getInstance().getLogger().info("Attempting to read the kills and deaths file...");
            HashMap<UUID, List<Punishment>> punishments = new HashMap<>();

            while (reader.hasNextLine()) {
                String row = reader.nextLine();

                // Skip any commented out lines
                if (row.startsWith("#")) {
                    continue;
                }

                // uuid|worldPrefix|kills|deaths
                String[] fields = row.split("\\|");

                UUID uuid = UUID.fromString(fields[0]);
                String worldPrefix = fields[1];
                int kills = Integer.parseInt(fields[2]);
                int deaths = Integer.parseInt(fields[3]);

                PlayerKillDeathScore pkds = new PlayerKillDeathScore(uuid, worldPrefix, kills, deaths);
                AranarthUtils.addPlayerKillDeathScore(pkds);
            }
            AranarthCore.getInstance().getLogger().info("All kills and deaths have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the kills and deaths!");
        }
    }

    /**
     * Saves the kill and death counts to the kills_and_deaths.txt file.
     */
    public static void saveKillDeathCount() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "kills_and_deaths.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new kills_and_deaths.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of kills_and_deaths.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);

                writer.write("#uuid|worldPrefix|kills|deaths\n");

                for (UUID uuid : AranarthUtils.getKillDeathScores().keySet()) {
                    for (PlayerKillDeathScore pkds : AranarthUtils.getKillDeathScores().get(uuid)) {
                        String world = pkds.getWorldPrefix();
                        int kills = pkds.getKills();
                        int deaths = pkds.getDeaths();

                        writer.write(uuid + "|" + world + "|" + kills + "|" + deaths + "\n");
                    }
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the kills and deaths");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(
                    PersistenceUtils::syncKillDeathToDatabase);
        }
    }

    /**
     * Loads chat game guess counts from chat_game_guesses.txt.
     */
    public static void loadChatGameGuesses() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "chat_game_guesses.txt";
        File file = new File(filePath);

        if (!file.exists()) {
            return;
        }

        try (Scanner reader = new Scanner(file)) {
            AranarthCore.getInstance().getLogger().info("Attempting to read the chat game guesses file...");
            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#")) {
                    continue;
                }
                // uuid|count|earnings|bestTime
                String[] fields = row.split("\\|");
                UUID uuid = UUID.fromString(fields[0]);
                int count = Integer.parseInt(fields[1]);
                for (int i = 0; i < count; i++) {
                    AranarthUtils.addChatGameGuess(uuid);
                }
                if (fields.length >= 3) {
                    double earnings = Double.parseDouble(fields[2]);
                    AranarthUtils.setChatGameEarnings(uuid, earnings);
                }
                if (fields.length >= 4) {
                    double bestTime = Double.parseDouble(fields[3]);
                    if (bestTime > 0) {
                        AranarthUtils.setChatGameBestTime(uuid, bestTime);
                    }
                }
                if (fields.length >= 5) {
                    int highestStreak = Integer.parseInt(fields[4]);
                    if (highestStreak > 0) {
                        AranarthUtils.setChatGameHighestStreak(uuid, highestStreak);
                    }
                }
            }
            AranarthCore.getInstance().getLogger().info("All chat game guesses have been initialized");
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the chat game guesses!");
        }
    }

    /**
     * Saves chat game guess counts to chat_game_guesses.txt.
     */
    public static void saveChatGameGuesses() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "chat_game_guesses.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new chat_game_guesses.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of chat_game_guesses.txt");
            }

            try (FileWriter writer = new AtomicFileWriter(filePath)) {
                writer.write("#uuid|count|earnings|bestTime|highestStreak\n");
                for (Map.Entry<UUID, Integer> entry : AranarthUtils.getChatGameGuesses().entrySet()) {
                    double earnings = AranarthUtils.getChatGameEarnings().getOrDefault(entry.getKey(), 0.0);
                    double bestTime = AranarthUtils.getChatGameBestTime(entry.getKey());
                    int highestStreak = AranarthUtils.getChatGameHighestStreak(entry.getKey());
                    writer.write(entry.getKey() + "|" + entry.getValue() + "|" + earnings + "|" + bestTime + "|" + highestStreak + "\n");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the chat game guesses");
            }
        }
    }

    /**
     * Loads the pending vote keys from vote_keys.txt.
     */
    public static void loadVoteKeys() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore" + File.separator
                + "vote_keys.txt";
        File file = new File(filePath);

        // First run of plugin
        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the vote keys file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#")) {
                    continue;
                }

                String[] parts = row.split("\\|");
                UUID uuid = UUID.fromString(parts[0]);
                int amount = Integer.parseInt(parts[1]);
                AranarthUtils.setPendingVoteKeys(uuid, amount);
            }
            AranarthCore.getInstance().getLogger().info("All pending vote keys have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the vote keys!");
        }
    }

    /**
     * Saves the pending vote keys to the vote_keys.txt file.
     */
    public static void saveVoteKeys() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "vote_keys.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        // If the directory exists
        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (isDirectoryCreated) {
            try {
                // If the file isn't already there
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new vote_keys.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of vote_keys.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                writer.write("#uuid|amount\n");
                for (Map.Entry<UUID, Integer> entry : AranarthUtils.getPendingVoteKeys().entrySet()) {
                    writer.write(entry.getKey().toString() + "|" + entry.getValue() + "\n");
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the vote keys");
            }
        }
    }

    public static void loadRareKeys() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "rare_keys.txt";
        File file = new File(filePath);
        if (!file.exists()) {
            return;
        }
        try {
            AranarthCore.getInstance().getLogger().info("Attempting to read the rare keys file...");
            Scanner reader = new Scanner(file);
            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#")) {
                    continue;
                }
                String[] parts = row.split("\\|");
                AranarthUtils.setPendingRareKeys(UUID.fromString(parts[0]), Integer.parseInt(parts[1]));
            }
            reader.close();
            AranarthCore.getInstance().getLogger().info("All pending rare keys have been initialized");
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the rare keys!");
        }
    }

    public static void saveRareKeys() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "rare_keys.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);
        boolean isDirectoryCreated = pluginDirectory.isDirectory() || pluginDirectory.mkdir();
        if (isDirectoryCreated) {
            try {
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new rare_keys.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of rare_keys.txt");
            }
            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                writer.write("#uuid|amount\n");
                for (Map.Entry<UUID, Integer> entry : AranarthUtils.getPendingRareKeys().entrySet()) {
                    writer.write(entry.getKey().toString() + "|" + entry.getValue() + "\n");
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the rare keys");
            }
        }
    }

    public static void loadEpicKeys() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "epic_keys.txt";
        File file = new File(filePath);
        if (!file.exists()) {
            return;
        }
        try {
            AranarthCore.getInstance().getLogger().info("Attempting to read the epic keys file...");
            Scanner reader = new Scanner(file);
            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#")) {
                    continue;
                }
                String[] parts = row.split("\\|");
                AranarthUtils.setPendingEpicKeys(UUID.fromString(parts[0]), Integer.parseInt(parts[1]));
            }
            reader.close();
            AranarthCore.getInstance().getLogger().info("All pending epic keys have been initialized");
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the epic keys!");
        }
    }

    public static void saveEpicKeys() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "epic_keys.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);
        boolean isDirectoryCreated = pluginDirectory.isDirectory() || pluginDirectory.mkdir();
        if (isDirectoryCreated) {
            try {
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new epic_keys.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of epic_keys.txt");
            }
            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                writer.write("#uuid|amount\n");
                for (Map.Entry<UUID, Integer> entry : AranarthUtils.getPendingEpicKeys().entrySet()) {
                    writer.write(entry.getKey().toString() + "|" + entry.getValue() + "\n");
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the epic keys");
            }
        }
    }

    // -------------------------------------------------------------------------
    // Quest State Persistence
    // -------------------------------------------------------------------------

    public static void loadGodlyKeys() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "godly_keys.txt";
        File file = new File(filePath);
        if (!file.exists()) {
            return;
        }
        try {
            AranarthCore.getInstance().getLogger().info("Attempting to read the godly keys file...");
            Scanner reader = new Scanner(file);
            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#")) {
                    continue;
                }
                String[] parts = row.split("\\|");
                AranarthUtils.setPendingGodlyKeys(UUID.fromString(parts[0]), Integer.parseInt(parts[1]));
            }
            reader.close();
            AranarthCore.getInstance().getLogger().info("All pending godly keys have been initialized");
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the godly keys!");
        }
    }

    public static void saveGodlyKeys() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "godly_keys.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);
        boolean isDirectoryCreated = pluginDirectory.isDirectory() || pluginDirectory.mkdir();
        if (isDirectoryCreated) {
            try {
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new godly_keys.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of godly_keys.txt");
            }
            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                writer.write("#uuid|amount\n");
                for (Map.Entry<UUID, Integer> entry : AranarthUtils.getPendingGodlyKeys().entrySet()) {
                    writer.write(entry.getKey().toString() + "|" + entry.getValue() + "\n");
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the godly keys");
            }
        }
        // MySQL sync (covers votes + all key types)
        if (DatabaseManager.isActive()) {
            runDbSync(
                    PersistenceUtils::syncVotesToDatabase);
        }
    }

    // -------------------------------------------------------------------------
    // Quest Progress Persistence
    // -------------------------------------------------------------------------

    /**
     * Loads reset timestamps from quest_state.txt.
     */
    public static void loadQuestState() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "quest_state.txt";
        File file = new File(filePath);

        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the quest_state file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine().trim();
                if (row.startsWith("#") || row.isEmpty()) {
                    continue;
                }

                if (row.startsWith("lastDailyReset|")) {
                    QuestUtils.setLastDailyReset(Long.parseLong(row.split("\\|")[1]));
                } else if (row.startsWith("lastWeeklyReset|")) {
                    QuestUtils.setLastWeeklyReset(Long.parseLong(row.split("\\|")[1]));
                }
            }

            AranarthCore.getInstance().getLogger().info("Quest state has been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the quest state!");
        }
    }

    /**
     * Saves reset timestamps to quest_state.txt.
     */
    public static void saveQuestState() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "quest_state.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (!isDirectoryCreated) {
            return;
        }

        try {
            // If the file isn't already there
            if (file.createNewFile()) {
                AranarthCore.getInstance().getLogger().info("A new quest_state.txt file has been generated");
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("An error occurred in the creation of quest_state.txt");
        }

        try {
            FileWriter writer = new AtomicFileWriter(filePath);
            writer.write("#Quest state - do not edit manually\n");
            writer.write("lastDailyReset|" + QuestUtils.getLastDailyReset() + "\n");
            writer.write("lastWeeklyReset|" + QuestUtils.getLastWeeklyReset() + "\n");
            writer.close();
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("There was an error in saving the quest state");
        }
        // MySQL sync is handled by saveQuestProgress() which runs immediately after this call
        // in every save path. Running it here too would cause duplicate DB writes for every
        // locally-modified UUID.
    }

    /**
     * Loads every player's quest board from quest_progress.txt.
     * Format per line: uuid|board JSON. Lines from the quest system before #450 are skipped, so those
     * players get a new board.
     */
    public static void loadQuestProgress() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "quest_progress.txt";
        File file = new File(filePath);

        if (!file.exists()) {
            return;
        }

        try (Scanner reader = new Scanner(file)) {
            AranarthCore.getInstance().getLogger().info("Attempting to read the quest_progress file...");
            int loaded = 0;
            while (reader.hasNextLine()) {
                String row = reader.nextLine().trim();
                if (row.startsWith("#") || row.isEmpty()) {
                    continue;
                }
                int separator = row.indexOf('|');
                if (separator <= 0) {
                    continue;
                }
                PlayerQuestBoard board = QuestBoardSerializer.fromJson(row.substring(separator + 1));
                if (Objects.isNull(board)) {
                    continue;
                }
                QuestUtils.setBoard(UUID.fromString(row.substring(0, separator)), board);
                loaded++;
            }
            AranarthCore.getInstance().getLogger().info("Quest progress has been initialized for " + loaded + " players");
        } catch (FileNotFoundException | IllegalArgumentException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading quest progress!");
        }
    }

    /**
     * Saves every player's quest board to quest_progress.txt, then syncs the boards changed on this server to MySQL.
     * Format per line: uuid|board JSON
     */
    public static void saveQuestProgress() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "quest_progress.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (!isDirectoryCreated) {
            return;
        }

        try {
            FileWriter writer = new AtomicFileWriter(filePath);
            writer.write("#uuid|quest board JSON\n");
            for (Map.Entry<UUID, PlayerQuestBoard> entry : QuestUtils.getBoards().entrySet()) {
                writer.write(entry.getKey() + "|" + QuestBoardSerializer.toJson(entry.getValue()) + "\n");
            }
            writer.close();
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("There was an error in saving quest progress");
        }
        // MySQL sync - snapshot UUIDs now so async dispatch doesn't miss any removed after this call
        if (DatabaseManager.isActive()) {
            Set<UUID> snapshot = new HashSet<>(QuestUtils.getLocallyModifiedUuids());
            runDbSync(() -> syncQuestDataToDatabase(snapshot));
        }
    }

    /**
     * Loads per-player login streak data from login_streaks.txt.
     * Format per line: uuid|currentDay|lastClaimEpochDay
     */
    public static void loadLoginStreaks() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "login_streaks.txt";
        File file = new File(filePath);

        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the login_streaks file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine().trim();
                if (row.startsWith("#") || row.isEmpty()) {
                    continue;
                }

                String[] fields = row.split("\\|");
                if (fields.length < 3) {
                    continue;
                }

                UUID uuid = UUID.fromString(fields[0]);
                int day = Integer.parseInt(fields[1]);
                long lastClaim = Long.parseLong(fields[2]);
                long lastLogin = fields.length >= 4 ? Long.parseLong(fields[3]) : lastClaim;

                LoginStreakUtils.setStreakDay(uuid, day);
                LoginStreakUtils.setLastClaimEpochDay(uuid, lastClaim);
                LoginStreakUtils.setLastLoginEpochDay(uuid, lastLogin);
            }

            AranarthCore.getInstance().getLogger().info("Login streaks have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading login streaks!");
        }
    }

    /**
     * Saves per-player login streak data to login_streaks.txt.
     * Format per line: uuid|currentDay|lastClaimEpochDay
     */
    public static void saveLoginStreaks() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "login_streaks.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (!isDirectoryCreated) {
            return;
        }

        try {
            if (file.createNewFile()) {
                AranarthCore.getInstance().getLogger().info("A new login_streaks.txt file has been generated");
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("An error occurred in the creation of login_streaks.txt");
        }

        try {
            FileWriter writer = new AtomicFileWriter(filePath);
            writer.write("#uuid|currentDay|lastClaimEpochDay|lastLoginEpochDay\n");

            HashMap<UUID, Integer> days = LoginStreakUtils.getCurrentStreakDayMap();
            HashMap<UUID, Long> claims = LoginStreakUtils.getLastClaimEpochDayMap();
            HashMap<UUID, Long> logins = LoginStreakUtils.getLastLoginEpochDayMap();

            for (UUID uuid : days.keySet()) {
                int day = days.get(uuid);
                long lastClaim = claims.getOrDefault(uuid, 0L);
                long lastLogin = logins.getOrDefault(uuid, lastClaim);
                writer.write(uuid + "|" + day + "|" + lastClaim + "|" + lastLogin + "\n");
            }

            // Also persist players who have a lastClaim but no explicit day entry
            for (UUID uuid : claims.keySet()) {
                if (!days.containsKey(uuid)) {
                    long lastClaim = claims.get(uuid);
                    long lastLogin = logins.getOrDefault(uuid, lastClaim);
                    writer.write(uuid + "|1|" + lastClaim + "|" + lastLogin + "\n");
                }
            }

            writer.close();
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("There was an error in saving login streaks");
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(
                    PersistenceUtils::syncLoginStreaksToDatabase);
        }
    }

    /**
     * Initializes gates from gates.txt.
     * Format: id|ownerUuid|type|isOpen|axis|world|x1:y1:z1,x2:y2:z2,...
     * axis is X, Z, or NONE (single-block gate with no axis determined yet).
     */
    public static void loadGates() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "gates.txt";
        File file = new File(filePath);

        if (!file.exists()) {
            return;
        }

        GateUtils.clearGates();

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the gates file...");

            while (reader.hasNextLine()) {
                String line = reader.nextLine();
                if (line.startsWith("#") || line.isBlank()) {
                    continue;
                }

                String[] fields = line.split("\\|");
                if (fields.length < 7) {
                    continue;
                }

                UUID id = UUID.fromString(fields[0]);
                UUID owner = UUID.fromString(fields[1]);
                // Backward compat: "true" - METAL, "false" - WOODEN; new saves use GateType names.
                Gate.GateType gateType = switch (fields[2]) {
                    case "true", "METAL" -> Gate.GateType.METAL;
                    case "NETHER_BRICK" -> Gate.GateType.NETHER_BRICK;
                    case "WALL" -> Gate.GateType.WALL;
                    default -> Gate.GateType.WOODEN;
                };
                boolean isOpen = Boolean.parseBoolean(fields[3]);
                String axisField = fields[4];
                String worldName = fields[5];
                String blocksField = fields[6];

                World world = Bukkit.getWorld(worldName);
                if (Objects.isNull(world)) {
                    continue;
                }

                Gate.Axis axis = null;
                if ("X".equals(axisField)) {
                    axis = Gate.Axis.X;
                } else if ("Z".equals(axisField)) {
                    axis = Gate.Axis.Z;
                }

                Map<Location, Material> blockMaterials = new HashMap<>();
                if (!blocksField.isEmpty()) {
                    for (String blockEntry : blocksField.split(",")) {
                        String[] parts = blockEntry.split(":");
                        if (parts.length < 3) {
                            continue;
                        }
                        int bx = Integer.parseInt(parts[0]);
                        int by = Integer.parseInt(parts[1]);
                        int bz = Integer.parseInt(parts[2]);
                        Location loc = new Location(world, bx, by, bz);
                        Material mat;
                        if (parts.length >= 4) {
                            mat = Material.matchMaterial(parts[3]);
                            if (Objects.isNull(mat)) {
                                mat = fallbackMaterial(gateType);
                            }
                        } else {
                            // Legacy entry without material - use a sensible default.
                            mat = fallbackMaterial(gateType);
                        }
                        blockMaterials.put(loc, mat);
                    }
                }

                if (blockMaterials.isEmpty()) {
                    continue;
                }
                Location firstBlock = blockMaterials.keySet().iterator().next();
                Gate gate = new Gate(id, owner, gateType, firstBlock, blockMaterials.get(firstBlock));
                gate.setBlockMaterials(blockMaterials);
                gate.setAxis(axis);
                gate.setOpen(isOpen);
                GateUtils.addGate(gate);
            }

            AranarthCore.getInstance().getLogger().info("All gates have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading the gates!");
        }
    }

    /**
     * Saves all gates to gates.txt.
     */
    public static void saveGates() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "gates.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }

        if (isDirectoryCreated) {
            try {
                if (file.createNewFile()) {
                    AranarthCore.getInstance().getLogger().info("A new gates.txt file has been generated");
                }
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("An error occurred in the creation of gates.txt");
            }

            try {
                FileWriter writer = new AtomicFileWriter(filePath);
                writer.write("#id|ownerUuid|gateType|isOpen|axis|world|x1:y1:z1:MAT1,x2:y2:z2:MAT2,...\n");

                for (Gate gate : GateUtils.getGates()) {
                    if (gate.getBlocks().isEmpty()) {
                        continue;
                    }
                    Location anyBlock = gate.getBlocks().iterator().next();
                    if (Objects.isNull(anyBlock.getWorld())) {
                        continue;
                    }

                    String id = gate.getId().toString();
                    String owner = gate.getOwner().toString();
                    String gateType = gate.getGateType().name();
                    String isOpen = String.valueOf(gate.isOpen());
                    String axis = Objects.isNull(gate.getAxis()) ? "NONE" : gate.getAxis().name();
                    String world = anyBlock.getWorld().getName();

                    StringBuilder blocksSB = new StringBuilder();
                    for (Location loc : gate.getBlocks()) {
                        if (!blocksSB.isEmpty()) {
                            blocksSB.append(",");
                        }
                        Material mat = gate.getMaterialAt(loc);
                        blocksSB.append(loc.getBlockX()).append(":").append(loc.getBlockY())
                                .append(":").append(loc.getBlockZ()).append(":").append(mat.name());
                    }

                    writer.write(id + "|" + owner + "|" + gateType + "|" + isOpen + "|" + axis
                            + "|" + world + "|" + blocksSB + "\n");
                }
                writer.close();
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().info("There was an error in saving the gates");
            }
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncGatesToDatabase);
        }
    }

    private static Material fallbackMaterial(Gate.GateType gateType) {
        return switch (gateType) {
            case METAL -> Material.IRON_BARS;
            case NETHER_BRICK -> Material.NETHER_BRICK_FENCE;
            case WALL -> Material.COBBLESTONE_WALL;
            default -> Material.OAK_FENCE;
        };
    }

    /**
     * Loads per-player per-element mount progress from petprogress.txt.
     * {@code playerUUID|element|healthLevel|healthXp|speedLevel|speedXp|thirdLevel|thirdXp|rechargeEndMs|currentHealth|nickname|harnessColor}
     */
    public static void loadMounts() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "petprogress.txt";
        File file = new File(filePath);
        if (!file.exists()) {
            return;
        }

        try {
            Scanner reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the petprogress file...");
            while (reader.hasNextLine()) {
                String row = reader.nextLine().trim();
                if (row.startsWith("#") || row.isEmpty()) {
                    continue;
                }
                String[] f = row.split("\\|");
                if (f.length < 10) {
                    continue;
                }
                try {
                    UUID uuid = UUID.fromString(f[0]);
                    String element = f[1];
                    int healthLevel = Integer.parseInt(f[2]);
                    long healthXp = Long.parseLong(f[3]);
                    int speedLevel = Integer.parseInt(f[4]);
                    long speedXp = Long.parseLong(f[5]);
                    int thirdLevel = Integer.parseInt(f[6]);
                    long thirdXp = Long.parseLong(f[7]);
                    long rechargeEnd = Long.parseLong(f[8]);
                    double curHealth = Double.parseDouble(f[9]);

                    Mount pm =
                            new Mount(
                                    healthLevel, healthXp,
                                    speedLevel, speedXp,
                                    thirdLevel, thirdXp,
                                    rechargeEnd, curHealth);
                    if (f.length >= 11 && !f[10].isEmpty()) {
                        pm.setNickname(f[10]);
                    }
                    if (f.length >= 12 && !f[11].isEmpty()) {
                        pm.setHarnessColor(f[11]);
                    }
                    MountUtils.put(uuid, element, pm);
                } catch (Exception ignored) {
                }
            }
            reader.close();
            AranarthCore.getInstance().getLogger().info("Mount progress has been initialised");
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading petprogress.txt!");
        }
    }

    /**
     * Saves all mount progress to petprogress.txt.
     * {@code playerUUID|element|healthLevel|healthXp|speedLevel|speedXp|thirdLevel|thirdXp|rechargeEndMs|currentHealth|nickname}
     */
    public static void saveMounts() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "petprogress.txt";
        File pluginDirectory = new File(
                currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = pluginDirectory.isDirectory() || pluginDirectory.mkdir();
        if (!isDirectoryCreated) {
            return;
        }

        try {
            if (file.createNewFile()) {
                AranarthCore.getInstance().getLogger().info("A new petprogress.txt file has been generated");
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("An error occurred in the creation of petprogress.txt");
        }

        try {
            FileWriter writer = new AtomicFileWriter(filePath);
            writer.write("#playerUUID|element|healthLevel|healthXp|speedLevel|speedXp|thirdLevel|thirdXp|rechargeEndMs|currentHealth|nickname|harnessColor\n");
            for (Map.Entry<UUID, Map<String, Mount>> playerEntry
                    : MountUtils.getAllMounts().entrySet()) {
                for (Map.Entry<String, Mount> elementEntry : playerEntry.getValue().entrySet()) {
                    Mount pm = elementEntry.getValue();
                    writer.write(
                            playerEntry.getKey() + "|"
                                    + elementEntry.getKey() + "|"
                                    + pm.getHealthLevel() + "|"
                                    + pm.getHealthXp() + "|"
                                    + pm.getSpeedLevel() + "|"
                                    + pm.getSpeedXp() + "|"
                                    + pm.getThirdLevel() + "|"
                                    + pm.getThirdXp() + "|"
                                    + pm.getRechargeEndMs() + "|"
                                    + pm.getCurrentHealth() + "|"
                                    + (pm.hasNickname() ? pm.getNickname() : "") + "|"
                                    + pm.getHarnessColor() + "\n");
                }
            }
            writer.close();
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("There was an error in saving mount progress");
        }
        // MySQL sync - snapshot on the main thread, write async
        if (DatabaseManager.isActive()) {
            pendingMountWrites.putAll(serializeOnlineMounts());
            runDbSync(PersistenceUtils::flushPendingMountWrites);
        }
    }

    /**
     * Loads player mail from mail.txt.
     * Format: {@code recipientUUID|senderUUID|timestamp|message}
     */
    public static void loadMail() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "mail.txt";
        File file = new File(filePath);
        if (!file.exists()) {
            return;
        }

        try {
            Scanner reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the mail file...");
            HashMap<UUID, List<Mail>> mailData = new HashMap<>();
            while (reader.hasNextLine()) {
                String row = reader.nextLine().trim();
                if (row.startsWith("#") || row.isEmpty()) {
                    continue;
                }
                String[] f = row.split("\\|", 4);
                if (f.length < 4) {
                    continue;
                }
                try {
                    UUID recipientUUID = UUID.fromString(f[0]);
                    UUID senderUUID = UUID.fromString(f[1]);
                    long timestamp = Long.parseLong(f[2]);
                    String message = f[3];
                    mailData.computeIfAbsent(recipientUUID, k -> new ArrayList<>())
                            .add(new Mail(senderUUID, recipientUUID, timestamp, message));
                } catch (Exception ignored) {
                }
            }
            reader.close();
            MailUtils.setAllMail(mailData);
            AranarthCore.getInstance().getLogger().info("Mail has been initialised");
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().info("Something went wrong with loading mail.txt");
        }
    }

    /**
     * Saves all player mail to mail.txt.
     * Format: {@code recipientUUID|senderUUID|timestamp|message}
     */
    public static void saveMail() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "mail.txt";
        File pluginDirectory = new File(
                currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (!isDirectoryCreated) {
            return;
        }

        try {
            if (file.createNewFile()) {
                AranarthCore.getInstance().getLogger().info("A new mail.txt file has been generated");
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("An error occurred in the creation of mail.txt");
        }

        try {
            FileWriter writer = new AtomicFileWriter(filePath);
            writer.write("#Mail data - do not edit manually\n");
            for (Map.Entry<UUID, List<Mail>> entry : MailUtils.getAllMail().entrySet()) {
                UUID recipientUUID = entry.getKey();
                for (Mail mail : entry.getValue()) {
                    writer.write(recipientUUID + "|" + mail.getSenderUUID() + "|"
                            + mail.getTimestamp() + "|" + mail.getMessage() + "\n");
                }
            }
            writer.close();
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("There was an error in saving mail data");
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(
                    PersistenceUtils::syncMailToDatabase);
        }
    }

    /**
     * Loads all outposts from outposts.txt and registers them with OutpostUtils.
     * Must be called after loadDominions().
     */
    public static void loadOutposts() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "outposts.txt";
        File file = new File(filePath);

        if (!file.exists()) {
            return;
        }

        Scanner reader;
        try {
            reader = new Scanner(file);
            AranarthCore.getInstance().getLogger().info("Attempting to read the outposts file...");

            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#")) {
                    continue;
                }

                // #id|dominionId|name|outpostIndex|worldName|homeX|homeY|homeZ|homeYaw|homePitch|chunks|createdTimestamp|boughtChunks|icon|mobSpawningEnabled|memberPvpEnabled|bendingEnabled|explosionEnabled
                String[] fields = row.split("\\|", -1);
                if (fields.length < 12) {
                    continue;
                }

                UUID id = UUID.fromString(fields[0]);
                UUID dominionId = UUID.fromString(fields[1]);
                String name = fields[2];
                int outpostIndex = Integer.parseInt(fields[3]);
                String worldName = fields[4];
                double homeX = Double.parseDouble(fields[5]);
                double homeY = Double.parseDouble(fields[6]);
                double homeZ = Double.parseDouble(fields[7]);
                float homeYaw = Float.parseFloat(fields[8]);
                float homePitch = Float.parseFloat(fields[9]);

                String outpostLookupName = (worldName.startsWith("smp:") && AranarthCore.isSmpServer())
                        ? worldName.substring(4) : worldName;
                World world = Bukkit.getWorld(outpostLookupName);

                // If world is null the outpost lives on a different server. Still register it
                // (with an empty chunk list) so tab-complete and cross-server teleport work.
                List<Chunk> chunks = new ArrayList<>();
                if (Objects.nonNull(world) && !fields[10].isEmpty()) {
                    for (String chunkEntry : fields[10].split("\\*\\*\\*")) {
                        String[] parts = chunkEntry.split(",");
                        int cx = Integer.parseInt(parts[0]);
                        int cz = Integer.parseInt(parts[1]);
                        chunks.add(world.getChunkAt(cx, cz));
                    }
                }

                long createdTimestamp = Long.parseLong(fields[11]);
                int boughtChunks = fields.length > 12 ? Integer.parseInt(fields[12]) : 0;
                Material icon = Material.OAK_LOG;
                if (fields.length > 13 && !fields[13].isEmpty()) {
                    try {
                        icon = Material.valueOf(fields[13]);
                    } catch (IllegalArgumentException ignored) {
                    }
                }

                boolean mobSpawningEnabled = fields.length > 14 && Boolean.parseBoolean(fields[14]);
                boolean memberPvpEnabled = fields.length > 15 && Boolean.parseBoolean(fields[15]);
                boolean bendingEnabled = fields.length > 16 && Boolean.parseBoolean(fields[16]);
                boolean explosionEnabled = fields.length > 17 && Boolean.parseBoolean(fields[17]);

                Outpost outpost = new Outpost(
                        id, name, dominionId, outpostIndex,
                        worldName, homeX, homeY, homeZ, homeYaw, homePitch,
                        chunks, boughtChunks, createdTimestamp
                );
                outpost.setIcon(icon);
                outpost.setMobSpawningEnabled(mobSpawningEnabled);
                outpost.setMemberPvpEnabled(memberPvpEnabled);
                outpost.setBendingEnabled(bendingEnabled);
                outpost.setExplosionEnabled(explosionEnabled);
                OutpostUtils.registerOutpost(outpost);
            }

            AranarthCore.getInstance().getLogger().info("All outposts have been initialized");
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().warning("outposts.txt not found - skipping outpost load.");
        }
    }

    /**
     * Saves all outposts to outposts.txt.
     */
    public static void saveOutposts() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "outposts.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (!isDirectoryCreated) {
            return;
        }

        try {
            if (file.createNewFile()) {
                AranarthCore.getInstance().getLogger().info("A new outposts.txt file has been generated");
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("An error occurred creating outposts.txt");
            return;
        }

        try {
            FileWriter writer = new AtomicFileWriter(filePath);
            writer.write(
                    "#id|dominionId|name|outpostIndex|worldName|homeX|homeY|homeZ|homeYaw|homePitch|chunks|createdTimestamp|boughtChunks|icon|mobSpawningEnabled|memberPvpEnabled|bendingEnabled|explosionEnabled\n");

            for (Dominion dominion : DominionUtils.getDominions()) {
                // Skip cross-server stubs to avoid overwriting valid outpost data
                if (dominion.getChunks().isEmpty()) {
                    continue;
                }
                for (Outpost outpost : OutpostUtils.getDominionOutposts(dominion.getId())) {
                    StringBuilder chunks = new StringBuilder();
                    for (Chunk chunk : outpost.getChunks()) {
                        if (!chunks.isEmpty()) {
                            chunks.append("***");
                        }
                        chunks.append(chunk.getX()).append(",").append(chunk.getZ());
                    }

                    Location home = outpost.getHome();
                    if (Objects.isNull(home.getWorld())) {
                        AranarthCore.getInstance().getLogger().warning("Skipping outpost save for " + outpost.getId() + ": null world (shutdown race)");
                        continue;
                    }
                    String row = outpost.getId() + "|"
                            + outpost.getDominionId() + "|"
                            + outpost.getName() + "|"
                            + outpost.getOutpostIndex() + "|"
                            + AranarthUtils.toStoredDominionWorldName(home.getWorld().getName()) + "|"
                            + home.getX() + "|"
                            + home.getY() + "|"
                            + home.getZ() + "|"
                            + home.getYaw() + "|"
                            + home.getPitch() + "|"
                            + chunks + "|"
                            + outpost.getCreatedTimestamp() + "|"
                            + outpost.getBoughtChunks() + "|"
                            + outpost.getIcon().name() + "|"
                            + outpost.isMobSpawningEnabled() + "|"
                            + outpost.isMemberPvpEnabled() + "|"
                            + outpost.isBendingEnabled() + "|"
                            + outpost.isExplosionEnabled() + "\n";
                    writer.write(row);
                }
            }
            writer.close();
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("There was an error saving outposts!");
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncOutpostsToDatabase);
        }
    }

    // =========================================================================
    // MySQL sync helpers - called from existing save/load methods when DB is active.
    // All MySQL operations run synchronously here; callers may wrap in async tasks.
    // The file-based code is always executed first; MySQL is purely supplemental.
    // =========================================================================

    /**
     * Loads defenders from defenders.txt and spawns each one at its saved location.
     */
    public static void loadDefenders() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "defenders.txt";
        File file = new File(filePath);

        if (!file.exists()) {
            return;
        }

        record DefenderEntry(
                UUID dominionId, DefenderType type,
                String worldName, double x, double y, double z,
                DefenderMode mode,
                UUID followPlayerId,
                String guardWorld, double guardX, double guardY, double guardZ,
                UUID assignedOutpostId) {
        }
        List<DefenderEntry> entries = new ArrayList<>();

        Scanner reader;
        try {
            reader = new Scanner(file);
            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#")) {
                    continue;
                }

                String[] fields = row.split("\\|", -1);
                if (fields.length < 6) {
                    continue;
                }

                try {
                    UUID dominionId = UUID.fromString(fields[0]);
                    DefenderType type = DefenderType.valueOf(fields[1]);
                    String worldName = fields[2];
                    double x = Double.parseDouble(fields[3]);
                    double y = Double.parseDouble(fields[4]);
                    double z = Double.parseDouble(fields[5]);

                    // Optional extended fields (backward compatible)
                    DefenderMode mode = DefenderMode.PATROL;
                    UUID followPlayerId = null;
                    String guardWorld = null;
                    double guardX = 0, guardY = 0, guardZ = 0;

                    if (fields.length > 6 && !fields[6].isEmpty()) {
                        try {
                            mode = DefenderMode.valueOf(fields[6]);
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    if (fields.length > 7 && !fields[7].isEmpty()) {
                        try {
                            followPlayerId = UUID.fromString(fields[7]);
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    if (fields.length > 11 && !fields[8].isEmpty()) {
                        guardWorld = fields[8];
                        guardX = Double.parseDouble(fields[9]);
                        guardY = Double.parseDouble(fields[10]);
                        guardZ = Double.parseDouble(fields[11]);
                    }

                    UUID assignedOutpostId = null;
                    if (fields.length > 12 && !fields[12].isEmpty()) {
                        try {
                            assignedOutpostId = UUID.fromString(fields[12]);
                        } catch (IllegalArgumentException ignored) {
                        }
                    }

                    entries.add(new DefenderEntry(dominionId, type, worldName, x, y, z,
                            mode, followPlayerId, guardWorld, guardX, guardY, guardZ, assignedOutpostId));
                } catch (IllegalArgumentException ignored) {
                }
            }
            reader.close();
        } catch (FileNotFoundException e) {
            AranarthCore.getInstance().getLogger().warning("Something went wrong with loading defenders.txt");
            return;
        }

        // Spawn defenders at their saved locations on the next tick
        new BukkitRunnable() {
            @Override
            public void run() {
                for (DefenderEntry entry : entries) {
                    Dominion dominion = DominionUtils.getDominionById(entry.dominionId());
                    if (Objects.isNull(dominion)) {
                        continue;
                    }

                    // Always spawn at dominion home when in follow mode
                    Location spawnLoc;
                    if (entry.mode() == DefenderMode.FOLLOW
                            && Objects.nonNull(dominion.getDominionHome())) {
                        spawnLoc = dominion.getDominionHome();
                    } else {
                        World world = Bukkit.getWorld(entry.worldName());
                        if (Objects.isNull(world)) {
                            continue;
                        }
                        spawnLoc = new Location(world, entry.x(), entry.y(), entry.z());
                    }

                    // Resolve guard position
                    Location guardPos = null;
                    if (Objects.nonNull(entry.guardWorld())) {
                        World gWorld = Bukkit.getWorld(entry.guardWorld());
                        if (Objects.nonNull(gWorld)) {
                            guardPos = new Location(gWorld, entry.guardX(), entry.guardY(), entry.guardZ());
                        }
                    }

                    DefenderUtils.loadAndSpawnAt(entry.dominionId(), entry.type(), spawnLoc,
                            entry.mode(), entry.followPlayerId(), guardPos, entry.assignedOutpostId());
                }
            }
        }.runTaskLater(AranarthCore.getInstance(), 1L);
    }

    /**
     * Saves all live defender entities to defenders.txt, one line per entity with location.
     */
    public static void saveDefenders() {
        String currentPath = System.getProperty("user.dir");
        String filePath = currentPath + File.separator + "plugins" + File.separator + "AranarthCore"
                + File.separator + "defenders.txt";
        File pluginDirectory = new File(currentPath + File.separator + "plugins" + File.separator + "AranarthCore");
        File file = new File(filePath);

        boolean isDirectoryCreated = true;
        if (!pluginDirectory.isDirectory()) {
            isDirectoryCreated = pluginDirectory.mkdir();
        }
        if (!isDirectoryCreated) {
            return;
        }

        try {
            if (file.createNewFile()) {
                AranarthCore.getInstance().getLogger().info("A new defenders.txt file has been generated");
            }
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("An error occurred creating defenders.txt");
            return;
        }

        try {
            FileWriter writer = new AtomicFileWriter(filePath);
            writer.write("#dominionId|type|world|x|y|z|mode|followPlayerId|guardWorld|guardX|guardY|guardZ|assignedOutpostId\n");

            for (Map.Entry<UUID, UUID> entry : DefenderUtils.getEntityToDominion().entrySet()) {
                UUID entityUUID = entry.getKey();
                UUID dominionId = entry.getValue();
                DefenderType type = DefenderUtils.getDefenderType(entityUUID);
                if (Objects.isNull(type)) {
                    continue;
                }
                Entity entity = Bukkit.getEntity(entityUUID);
                if (entity instanceof LivingEntity le && le.isDead()) {
                    continue;
                }
                // Use live location if the chunk is loaded, otherwise fall back to last known cached location
                Location loc = (Objects.nonNull(entity))
                        ? entity.getLocation()
                        : DefenderUtils.getEntityToLastLocation().get(entityUUID);
                if (Objects.isNull(loc) || Objects.isNull(loc.getWorld())) {
                    continue;
                }

                DefenderMode mode = DefenderUtils.getDefenderMode(entityUUID);
                UUID followPlayerId = DefenderUtils.getFollowPlayerId(entityUUID);
                Location guardPos = DefenderUtils.getGuardPosition(entityUUID);
                UUID assignedOutpostId = DefenderUtils.getAssignedOutpostId(entityUUID);

                String followStr = Objects.nonNull(followPlayerId) ? followPlayerId.toString() : "";
                String guardWorldStr = (Objects.nonNull(guardPos) && Objects.nonNull(guardPos.getWorld()))
                        ? guardPos.getWorld().getName() : "";
                String guardX = Objects.nonNull(guardPos) ? String.valueOf(guardPos.getX()) : "0";
                String guardY = Objects.nonNull(guardPos) ? String.valueOf(guardPos.getY()) : "0";
                String guardZ = Objects.nonNull(guardPos) ? String.valueOf(guardPos.getZ()) : "0";
                String assignedOutpostStr = Objects.nonNull(assignedOutpostId) ? assignedOutpostId.toString() : "";

                writer.write(dominionId + "|" + type.name() + "|"
                        + loc.getWorld().getName() + "|"
                        + loc.getX() + "|" + loc.getY() + "|" + loc.getZ() + "|"
                        + mode.name() + "|" + followStr + "|"
                        + guardWorldStr + "|" + guardX + "|" + guardY + "|" + guardZ + "|"
                        + assignedOutpostStr + "\n");
            }

            writer.close();
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().info("There was an error saving the defenders");
        }
        // MySQL sync
        if (DatabaseManager.isActive()) {
            runDbSync(PersistenceUtils::syncDefendersToDatabase);
        }
    }

    /**
     * Syncs all AranarthPlayer data to MySQL. Call after the file has been saved.
     * Each player's pipe-delimited row is stored as a plain text blob in data_json.
     * This preserves the existing serialization format without a full rewrite.
     */
    public static void syncAranarthPlayersToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        HashMap<UUID, AranarthPlayer> players = AranarthUtils.getAranarthPlayers();
        for (Map.Entry<UUID, AranarthPlayer> entry : players.entrySet()) {
            UUID uuid = entry.getKey();
            AranarthPlayer ap = entry.getValue();
            // Build a minimal JSON wrapper around the player's key fields.
            // We store a JSON snapshot that is sufficient for cross-server awareness
            // (rank, nickname, balance, etc.). The full pipe-delimited row is kept in files.
            String username = ap.getUsername();
            if (Objects.isNull(username)) {
                username = Bukkit.getOfflinePlayer(uuid).getName();
            }
            if (Objects.isNull(username)) {
                continue; // no name resolvable, skip
            }
            JsonObject json = new JsonObject();
            json.addProperty("username", username);
            json.addProperty("nickname", Objects.nonNull(ap.getNickname()) ? ap.getNickname() : "");
            json.addProperty("balance", ap.getBalance());
            json.addProperty("rank", ap.getRank());
            json.addProperty("saintRank", ap.getSaintRank());
            json.addProperty("councilRank", ap.getCouncilRank());
            json.addProperty("architectRank", ap.getArchitectRank());
            json.addProperty("muteEndDate", Objects.nonNull(ap.getMuteEndDate()) ? ap.getMuteEndDate() : "");
            json.addProperty("saintExpireDate", ap.getSaintExpireDate());
            json.addProperty("permanentSaintRank", ap.getPermanentSaintRank());
            json.addProperty("firstJoinDate", Objects.nonNull(ap.getFirstJoinDate()) ? ap.getFirstJoinDate() : "");
            json.addProperty("votePointsSpent", ap.getVotePointsSpent());
            json.addProperty("isCompressingItems", ap.isCompressingItems());
            json.addProperty("isUsingSpawnBoost", ap.isUsingSpawnBoost());
            json.addProperty("pronouns", Objects.nonNull(ap.getPronouns()) ? ap.getPronouns().name() : "MALE");
            json.addProperty("conquestDisbandCooldownEnd", ap.getConquestDisbandCooldownEnd());
            try {
                db.saveAranarthPlayer(uuid, username, GSON.toJson(json));
                // raw_data (inventory) is intentionally NOT written here
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync player " + uuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Saves a single player's AranarthPlayer data to MySQL immediately (async).
     * Called before a cross-server transfer so the destination server reads fresh data.
     */
    public static void saveAranarthPlayerImmediately(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(ap)) {
            return;
        }
        // Only the server the player is online on holds an up-to-date copy of their row. Writing the
        // full row from any other server would overwrite their homes, inventory, etc. with stale data,
        // so a non-authoritative server only persists its local balance change.
        if (NetworkManager.isActive() && Objects.isNull(Bukkit.getPlayer(uuid))) {
            double snapshot = ap.getBalanceSnapshot();
            double delta = snapshot >= 0.0 ? ap.getBalance() - snapshot : 0.0;
            ap.setBalanceSnapshot(ap.getBalance());
            // If they are online on the other server, that server persists the delta it receives
            // via publishBalanceAdjust; otherwise this server is responsible for it
            if (delta != 0.0 && Objects.isNull(NetworkManager.getInstance().getRemotePlayer(uuid))) {
                DatabaseManager db = DatabaseManager.getInstance();
                Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                        db.adjustRawBalance(uuid, delta)
                );
            }
            return;
        }
        String rawRow = buildAranarthPlayerRow(uuid, ap);
        // Advance the snapshot to reflect what we are about to write
        ap.setBalanceSnapshot(ap.getBalance());
        String apUsername = Objects.nonNull(ap.getUsername()) ? ap.getUsername() : "";
        DatabaseManager db = DatabaseManager.getInstance();
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                db.saveAranarthPlayerRaw(uuid, apUsername, rawRow)
        );
    }

    /**
     * Serializes a player's perks into the star-delimited format stored in field 17 of their row.
     *
     * @param perks The player's perks.
     * @return The serialized perks.
     */
    public static String serializePerks(HashMap<Perk, Integer> perks) {
        StringBuilder serialized = new StringBuilder();
        for (int i = 0; i < Perk.values().length; i++) {
            Integer value = Objects.isNull(perks) ? null : perks.get(Perk.values()[i]);
            serialized.append(Objects.isNull(value) ? 0 : value);
            if (i < Perk.values().length - 1) {
                serialized.append("*");
            }
        }
        return serialized.toString();
    }

    /**
     * Parses perks from the star-delimited format stored in field 17 of a player's row.
     *
     * @param serialized The serialized perks.
     * @return The player's perks.
     */
    public static HashMap<Perk, Integer> deserializePerks(String serialized) {
        HashMap<Perk, Integer> perks = new HashMap<>();
        if (Objects.isNull(serialized) || serialized.isEmpty()) {
            return perks;
        }
        String[] perksValues = serialized.split("\\*");
        Perk[] perkArray = Perk.values();
        for (int i = 0; i < perkArray.length && i < perksValues.length; i++) {
            perks.put(perkArray[i], Integer.parseInt(perksValues[i]));
        }
        return perks;
    }

    /**
     * Persists a perk change.
     *
     * @param uuid The UUID of the player whose perks changed.
     */
    public static void persistPerks(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        if (Objects.nonNull(Bukkit.getPlayer(uuid))) {
            saveAranarthPlayerImmediately(uuid);
            return;
        }
        // The other server saves it when the perk update arrives there
        if (NetworkManager.isActive() && Objects.nonNull(NetworkManager.getInstance().getRemotePlayer(uuid))) {
            return;
        }
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(aranarthPlayer)) {
            return;
        }
        String perks = serializePerks(aranarthPlayer.getPerks());
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                DatabaseManager.getInstance().setRawPlayerField(uuid, 17, perks));
    }

    /**
     * Reloads a single player's AranarthPlayer data from MySQL, replacing the in-memory entry.
     * Blocks briefly for a single-row DB read. Call on the main thread only.
     * Used when a player arrives via cross-server transfer to pick up data saved by the source server.
     */
    public static void reloadPlayerFromDatabase(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        try {
            String rawRow = DatabaseManager.getInstance().loadAranarthPlayerRaw(uuid);
            if (Objects.nonNull(rawRow)) {
                AranarthCore.getInstance().getLogger().info("[DB] reloadPlayerFromDatabase " + uuid
                        + " - raw_data length=" + rawRow.length() + " (non-null, will parse)");
                parseAndAddAranarthPlayer(rawRow);
            } else {
                AranarthCore.getInstance().getLogger().warning("[DB] reloadPlayerFromDatabase " + uuid
                        + " - raw_data is NULL in MySQL; in-memory snapshot unchanged");
            }
            loadBlacklistPresetsForPlayer(uuid);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to reload player " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Loads a player this server has never seen from MySQL.
     */
    public static void loadMissingPlayerFromDatabase(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        String rawRow = DatabaseManager.getInstance().loadAranarthPlayerRaw(uuid);
        if (Objects.nonNull(rawRow) && reloadPlayerFromRow(uuid, rawRow)) {
            AranarthCore.getInstance().getLogger().info("[DB] Loaded " + uuid + " from MySQL as they were missing on this server");
        }
    }

    /**
     * Saves a player who just joined the network for the first time to MySQL and sends their row to the
     * other server.
     */
    public static void shareNewPlayer(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(ap)) {
            return;
        }
        String rawRow = buildAranarthPlayerRow(uuid, ap);
        ap.setBalanceSnapshot(ap.getBalance());
        String apUsername = Objects.nonNull(ap.getUsername()) ? ap.getUsername() : "";
        DatabaseManager db = DatabaseManager.getInstance();
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                db.saveAranarthPlayerRaw(uuid, apUsername, rawRow)
        );
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishPlayerCreated(uuid, apUsername, rawRow);
        }
    }

    /**
     * Replaces a single player's in-memory AranarthPlayer with the given raw pipe-delimited row
     * (e.g. one carried inside the SMP fallback snapshot).
     *
     * @return true if the row was parsed and applied.
     */
    public static boolean reloadPlayerFromRow(UUID uuid, String rawRow) {
        return reloadPlayerFromRow(uuid, rawRow, null);
    }

    /**
     * Replaces a single player's in-memory AranarthPlayer with the given raw pipe-delimited row,
     * using the given username if neither Bukkit nor the network roster knows it.
     *
     * @return true if the row was parsed and applied.
     */
    public static boolean reloadPlayerFromRow(UUID uuid, String rawRow, String username) {
        try {
            parseAndAddAranarthPlayer(rawRow, username);
            loadBlacklistPresetsForPlayer(uuid);
            return true;
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to apply player row for " + uuid + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Reloads a single player's quest board from MySQL.
     * Call on the main thread when a player arrives via cross-server transfer.
     */
    public static void reloadQuestProgressForPlayer(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        try {
            String[] row = DatabaseManager.getInstance().loadQuestData(uuid);
            if (Objects.isNull(row) || Objects.isNull(row[1])) {
                return;
            }
            PlayerQuestBoard board = QuestBoardSerializer.fromJson(row[1]);
            if (Objects.isNull(board)) {
                return;
            }
            QuestUtils.setBoard(uuid, board);
            AranarthCore.getInstance().getLogger().info("[Quest] Reloaded quest board from DB for " + uuid);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to reload quest progress for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Syncs kill/death data to MySQL. Call after the file has been saved.
     */
    public static void syncKillDeathToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        for (Map.Entry<UUID, List<PlayerKillDeathScore>> entry : AranarthUtils.getKillDeathScores().entrySet()) {
            UUID uuid = entry.getKey();
            Map<String, int[]> data = new HashMap<>();
            for (PlayerKillDeathScore pkds : entry.getValue()) {
                data.put(pkds.getWorldPrefix(), new int[]{pkds.getKills(), pkds.getDeaths()});
            }
            try {
                db.saveKillDeathData(uuid, data);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync kill/death for " + uuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Syncs chat game guess counts to MySQL.
     */
    public static void syncChatGameGuessesToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        for (Map.Entry<UUID, Integer> entry : AranarthUtils.getChatGameGuesses().entrySet()) {
            try {
                double earnings = AranarthUtils.getChatGameEarnings().getOrDefault(entry.getKey(), 0.0);
                double bestTime = AranarthUtils.getChatGameBestTime(entry.getKey());
                int highestStreak = AranarthUtils.getChatGameHighestStreak(entry.getKey());
                db.saveChatGameGuessCount(entry.getKey(), entry.getValue(), earnings, bestTime, highestStreak);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync chat game guess for " + entry.getKey() + ": " + e.getMessage());
            }
        }
    }

    /**
     * Syncs vote and key data to MySQL. Call after the files have been saved.
     * Votes are stored per-player as an aggregate vote count + pending keys.
     */
    public static void syncVotesToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();

        // Aggregate in-memory vote counts per player
        Map<UUID, Integer> inMemoryCounts = new HashMap<>();
        for (AranarthVote vote : AranarthUtils.getVotes()) {
            inMemoryCounts.merge(vote.getUuid(), 1, Integer::sum);
        }

        if (inMemoryCounts.isEmpty()) {
            return;
        }

        // Load existing DB histories to merge against. This prevents a server with a stale
        // in-memory list from clobbering entries the other server already committed to the DB.
        Map<UUID, String> dbHistories = db.loadAllVoteHistories();
        if (Objects.isNull(dbHistories)) {
            dbHistories = new HashMap<>();
            AranarthCore.getInstance().getLogger().warning("[DB] syncVotesToDatabase: loadAllVoteHistories failed - writing in-memory only without merge");
        }

        // Only iterate players who have votes - key counts are intentionally excluded from
        // this periodic sync. Pending key counts are exclusively written by
        // syncVoteKeysForPlayerToDatabase (called on vote receipt and after /keyclaim),
        // which is the authoritative source. Writing in-memory key counts here would race
        // against a claim on the other server and silently restore claimed keys in the DB.
        for (UUID uuid : inMemoryCounts.keySet()) {
            try {
                // Merge: start from DB history (preserves entries the other server wrote),
                // then overlay in-memory entries (in-memory wins same-timestamp conflicts).
                Map<Long, Integer> merged = new LinkedHashMap<>();
                String dbJson = dbHistories.get(uuid);
                if (Objects.nonNull(dbJson) && !dbJson.isEmpty()) {
                    try {
                        JsonArray dbArr = GSON.fromJson(dbJson, JsonArray.class);
                        for (JsonElement el : dbArr) {
                            JsonObject v = el.getAsJsonObject();
                            merged.put(v.get("timestamp").getAsLong(), v.get("keyNum").getAsInt());
                        }
                    } catch (Exception parseEx) {
                        AranarthCore.getInstance().getLogger().warning(
                                "[DB] Failed to parse DB vote history for " + uuid + " during merge: " + parseEx.getMessage());
                    }
                }
                for (AranarthVote vote : AranarthUtils.getVotes()) {
                    if (!vote.getUuid().equals(uuid)) {
                        continue;
                    }
                    merged.put(vote.getTimestamp(), vote.getPointsRewarded());
                }
                int mergedTotal = merged.size();
                int inMemTotal = inMemoryCounts.get(uuid);
                if (mergedTotal > inMemTotal) {
                    AranarthCore.getInstance().getLogger().info("[VOTE] Merge preserved " + (mergedTotal - inMemTotal)
                            + " DB-only entry(s) for " + uuid + " (in-memory=" + inMemTotal + ", merged=" + mergedTotal + ")");
                }
                // Sort by timestamp for a stable, readable order
                List<Map.Entry<Long, Integer>> sorted = new ArrayList<>(merged.entrySet());
                sorted.sort(Map.Entry.comparingByKey());
                JsonArray history = new JsonArray();
                for (Map.Entry<Long, Integer> entry : sorted) {
                    JsonObject v = new JsonObject();
                    v.addProperty("keyNum", entry.getValue());
                    v.addProperty("timestamp", entry.getKey());
                    history.add(v);
                }
                db.saveVoteCountOnly(uuid, history.size());
                db.saveVoteHistory(uuid, GSON.toJson(history));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync vote data for " + uuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Immediately persists the current pending key counts for a single player to MySQL.
     * Called after a vote is received or after /keyclaim processes keys so that the other
     * server sees an up-to-date state without waiting for the 30-minute save cycle.
     * Must be called from an async thread.
     */
    public static void syncVoteKeysForPlayerToDatabase(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();

        // Merge: start from DB history (preserves entries the other server wrote),
        // then overlay in-memory entries (in-memory wins same-timestamp conflicts).
        Map<Long, Integer> merged = new LinkedHashMap<>();
        String dbHistoryJson = db.loadVoteHistoryForPlayer(uuid);
        if (Objects.nonNull(dbHistoryJson) && !dbHistoryJson.isEmpty()) {
            try {
                JsonArray dbArr = GSON.fromJson(dbHistoryJson, JsonArray.class);
                for (JsonElement el : dbArr) {
                    JsonObject v = el.getAsJsonObject();
                    merged.put(v.get("timestamp").getAsLong(), v.get("keyNum").getAsInt());
                }
            } catch (Exception parseEx) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to parse DB vote history for " + uuid + " during merge: " + parseEx.getMessage());
            }
        }
        for (AranarthVote vote : AranarthUtils.getVotes()) {
            if (vote.getUuid().equals(uuid)) {
                merged.put(vote.getTimestamp(), vote.getPointsRewarded());
            }
        }
        // Sort by timestamp for a stable, readable order
        List<Map.Entry<Long, Integer>> sorted = new ArrayList<>(merged.entrySet());
        sorted.sort(Map.Entry.comparingByKey());
        JsonArray history = new JsonArray();
        for (Map.Entry<Long, Integer> entry : sorted) {
            JsonObject v = new JsonObject();
            v.addProperty("keyNum", entry.getValue());
            v.addProperty("timestamp", entry.getKey());
            history.add(v);
        }
        int vc = history.size();
        int vk = AranarthUtils.getPendingVoteKeys().getOrDefault(uuid, 0);
        int rk = AranarthUtils.getPendingRareKeys().getOrDefault(uuid, 0);
        int ek = AranarthUtils.getPendingEpicKeys().getOrDefault(uuid, 0);
        int gk = AranarthUtils.getPendingGodlyKeys().getOrDefault(uuid, 0);
        AranarthCore.getInstance().getLogger().info("[VOTE] Syncing vote data to DB for " + uuid
                + " - vote_count=" + vc + ", history_entries=" + history.size()
                + ", pendingVoteKeys=" + vk + ", pendingRareKeys=" + rk
                + ", pendingEpicKeys=" + ek + ", pendingGodlyKeys=" + gk);
        try {
            db.saveVoteData(uuid, vc, vk, rk, ek, gk);
            db.saveVoteHistory(uuid, GSON.toJson(history));
            AranarthCore.getInstance().getLogger().info("[VOTE] DB sync complete for " + uuid);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync vote keys for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Reads the pending key counts for a single player from MySQL and updates the in-memory maps.
     * Called at the start of /keyclaim so the command always operates on authoritative DB state,
     * regardless of which server processed the vote.
     * May be called synchronously (blocks the calling thread briefly for the DB query).
     */
    public static void reloadVoteKeysForPlayerFromDatabase(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        int[] data = DatabaseManager.getInstance().loadVoteData(uuid);
        if (Objects.isNull(data)) {
            return;
        }
        // data[0]=voteCount, [1]=voteKeys, [2]=rareKeys, [3]=epicKeys, [4]=godlyKeys
        if (data[1] > 0) {
            AranarthUtils.setPendingVoteKeys(uuid, data[1]);
        } else {
            AranarthUtils.removePendingVoteKeys(uuid);
        }
        if (data[2] > 0) {
            AranarthUtils.setPendingRareKeys(uuid, data[2]);
        } else {
            AranarthUtils.removePendingRareKeys(uuid);
        }
        if (data[3] > 0) {
            AranarthUtils.setPendingEpicKeys(uuid, data[3]);
        } else {
            AranarthUtils.removePendingEpicKeys(uuid);
        }
        if (data[4] > 0) {
            AranarthUtils.setPendingGodlyKeys(uuid, data[4]);
        } else {
            AranarthUtils.removePendingGodlyKeys(uuid);
        }
    }

    /**
     * Syncs quest state + progress to MySQL. Call after the files have been saved.
     * Stores the raw pipe-delimited lines as JSON strings.
     */
    public static void syncQuestDataToDatabase() {
        syncQuestDataToDatabase(new HashSet<>(QuestUtils.getLocallyModifiedUuids()));
    }

    /**
     * Shutdown-safe DB sync. Uses sessionModifiedUuids - the set of players whose quest
     * data was touched on THIS server during this session - instead of locallyModifiedUuids,
     * which is cleared by quit events before onDisable() runs.
     * This avoids clobbering the other server's data for players it actively owns, while
     * still ensuring all locally-touched data is persisted.
     */
    public static void syncAllQuestDataToDatabase() {
        Set<UUID> uuids = new HashSet<>(QuestUtils.getSessionModifiedUuids());
        AranarthCore.getInstance().getLogger().info("[Quest] Shutdown DB sync: writing "
                + uuids.size() + " session-modified player(s) to MySQL.");
        syncQuestDataToDatabase(uuids);
    }

    /**
     * Synchronously writes a single player's quest progress to MySQL.
     * Call from cross-server transfer quit events so the receiving server can immediately
     * read the current progress - the async path in saveQuestProgress() may not complete
     * in time before reloadQuestProgressForPlayer() runs on the other server.
     */
    public static void syncQuestProgressForPlayerSync(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        AranarthCore.getInstance().getLogger().info("[Quest] Sync-writing quest progress for "
                + uuid + " (cross-server transfer)");
        syncQuestDataToDatabase(Set.of(uuid));
    }

    private static void syncQuestDataToDatabase(Set<UUID> uuidsToSync) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();

        // Quest state (global reset timestamps)
        String stateJson = "{\"lastDailyReset\":" + QuestUtils.getLastDailyReset()
                + ",\"lastWeeklyReset\":" + QuestUtils.getLastWeeklyReset() + "}";

        // Use a global uuid for the state row
        UUID stateUuid = new UUID(0L, 0L);
        try {
            db.saveQuestData(stateUuid, stateJson, null);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync quest state: " + e.getMessage());
        }

        // Per-player boards - only sync UUIDs that had quest actions on THIS server this session,
        // so we don't overwrite data for players active on the other server
        for (UUID uuid : uuidsToSync) {
            PlayerQuestBoard board = QuestUtils.getBoardIfPresent(uuid);
            if (Objects.isNull(board)) {
                continue;
            }
            try {
                db.saveQuestData(uuid, null, QuestBoardSerializer.toJson(board));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync quest progress for " + uuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Immediately persists a single player's login streak to MySQL.
     * Call this right after a successful claim so the data is durable even if the
     * server crashes or the player disconnects before the next periodic save.
     */
    public static void savePlayerLoginStreak(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        int day = LoginStreakUtils.getCurrentStreakDayMap().getOrDefault(uuid, 1);
        long lastClaim = LoginStreakUtils.getLastClaimEpochDayMap().getOrDefault(uuid, 0L);
        long lastLogin = LoginStreakUtils.getLastLoginEpochDayMap().getOrDefault(uuid, lastClaim);
        String json = "{\"day\":" + day + ",\"lastClaim\":" + lastClaim + ",\"lastLogin\":" + lastLogin + "}";
        runDbSync(() -> {
            try {
                DatabaseManager.getInstance().saveLoginStreak(uuid, json);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to save login streak for " + uuid + ": " + e.getMessage());
            }
        });
    }

    /**
     * Syncs login streak data to MySQL. Call after the file has been saved.
     */
    public static void syncLoginStreaksToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        HashMap<UUID, Integer> days = LoginStreakUtils.getCurrentStreakDayMap();
        HashMap<UUID, Long> claims = LoginStreakUtils.getLastClaimEpochDayMap();
        HashMap<UUID, Long> logins = LoginStreakUtils.getLastLoginEpochDayMap();
        // Only write back UUIDs that were actually modified on this server (quit/claim/reset).
        // Writing all loaded UUIDs would overwrite updates made by other network servers with
        // the stale data this server loaded at startup, corrupting cross-server streak tracking.
        Set<UUID> allUuids = LoginStreakUtils.getLocallyModifiedUuids();
        AranarthCore.getInstance().getLogger().info("[Streak] MySQL sync: " + allUuids.size() + " locally-modified record(s)");
        for (UUID uuid : allUuids) {
            int day = days.getOrDefault(uuid, 1);
            long lastClaim = claims.getOrDefault(uuid, 0L);
            long lastLogin = logins.getOrDefault(uuid, lastClaim);
            String json = "{\"day\":" + day + ",\"lastClaim\":" + lastClaim + ",\"lastLogin\":" + lastLogin + "}";
            AranarthCore.getInstance().getLogger().info("[Streak] MySQL sync: " + uuid
                    + " | day=" + day + " lastClaim=" + lastClaim + " lastLogin=" + lastLogin);
            try {
                db.saveLoginStreak(uuid, json);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync login streak for " + uuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Syncs mail data to MySQL. Only writes players whose mail was modified on this server
     * (added/removed/cleared), preventing stale in-memory data loaded at startup from
     * overwriting changes committed by another server in the network.
     */
    public static void syncMailToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        Set<UUID> modified = MailUtils.getLocallyModifiedMailUuids();
        AranarthCore.getInstance().getLogger().info("[Mail] MySQL sync: " + modified.size() + " locally-modified recipient(s)");
        for (UUID recipientUuid : modified) {
            List<Mail> mailList = MailUtils.getMail(recipientUuid);
            JsonArray arr = new JsonArray();
            for (Mail mail : mailList) {
                JsonObject m = new JsonObject();
                m.addProperty("sender", mail.getSenderUUID().toString());
                m.addProperty("recipient", recipientUuid.toString());
                m.addProperty("timestamp", mail.getTimestamp());
                m.addProperty("message", mail.getMessage());
                arr.add(m);
            }
            try {
                db.saveAllMail(recipientUuid, GSON.toJson(arr));
                AranarthCore.getInstance().getLogger().info("[Mail] MySQL sync: wrote " + mailList.size() + " message(s) for " + recipientUuid);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync mail for " + recipientUuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Writes a single player's mail to MySQL synchronously.
     */
    public static void syncPlayerMailToDatabaseNow(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        List<Mail> mailList = MailUtils.getMail(uuid);
        JsonArray arr = new JsonArray();
        for (Mail mail : mailList) {
            JsonObject m = new JsonObject();
            m.addProperty("sender", mail.getSenderUUID().toString());
            m.addProperty("recipient", uuid.toString());
            m.addProperty("timestamp", mail.getTimestamp());
            m.addProperty("message", mail.getMessage());
            arr.add(m);
        }
        try {
            DatabaseManager.getInstance().saveAllMail(uuid, GSON.toJson(arr));
            AranarthCore.getInstance().getLogger().info("[Mail] Immediate MySQL sync complete for " + uuid + " (" + mailList.size() + " message(s))");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync mail for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Immediately syncs a single player's mail to MySQL.
     * Call right after the player clears or removes mail so the change is durable
     * before the next periodic save, and is visible to other servers in the network.
     */
    public static void syncPlayerMailToDatabase(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        List<Mail> mailList = MailUtils.getMail(uuid);
        JsonArray arr = new JsonArray();
        for (Mail mail : mailList) {
            JsonObject m = new JsonObject();
            m.addProperty("sender", mail.getSenderUUID().toString());
            m.addProperty("recipient", uuid.toString());
            m.addProperty("timestamp", mail.getTimestamp());
            m.addProperty("message", mail.getMessage());
            arr.add(m);
        }
        String json = GSON.toJson(arr);
        int count = mailList.size();
        AranarthCore.getInstance().getLogger().info("[Mail] Queuing immediate MySQL sync for " + uuid + " (" + count + " message(s))");
        runDbSync(() -> {
            try {
                DatabaseManager.getInstance().saveAllMail(uuid, json);
                AranarthCore.getInstance().getLogger().info("[Mail] Immediate MySQL sync complete for " + uuid + " (" + count + " message(s))");
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync mail for " + uuid + ": " + e.getMessage());
            }
        });
    }

    /**
     * Reloads a single player's mail from MySQL, replacing the in-memory entry.
     * Call on cross-server arrival so this server has the authoritative mail state
     * rather than the potentially stale snapshot loaded at startup.
     */
    public static void reloadPlayerMailFromDatabase(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        int previousCount = MailUtils.getMail(uuid).size();
        String json = DatabaseManager.getInstance().loadAllMail(uuid);
        if (Objects.isNull(json)) {
            // No row in MySQL - player has no mail
            MailUtils.setMailForPlayer(uuid, new ArrayList<>());
            MailUtils.getLocallyModifiedMailUuids().remove(uuid);
            AranarthCore.getInstance().getLogger().info("[Mail] Reloaded from MySQL for " + uuid
                    + " | previousCount=" + previousCount + " newCount=0 (no row)");
            return;
        }
        try {
            JsonArray arr = GSON.fromJson(json, JsonArray.class);
            List<Mail> list = new ArrayList<>();
            for (JsonElement el : arr) {
                JsonObject m = el.getAsJsonObject();
                UUID sender = UUID.fromString(m.get("sender").getAsString());
                long timestamp = m.get("timestamp").getAsLong();
                String message = m.get("message").getAsString();
                list.add(new Mail(sender, uuid, timestamp, message));
            }
            MailUtils.setMailForPlayer(uuid, list);
            MailUtils.getLocallyModifiedMailUuids().remove(uuid);
            AranarthCore.getInstance().getLogger().info("[Mail] Reloaded from MySQL for " + uuid
                    + " | previousCount=" + previousCount + " newCount=" + list.size());
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to reload mail for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Reloads a single player's login streak from MySQL, replacing the in-memory entry.
     * Call on cross-server arrival so this server has the authoritative streak state
     * (e.g. the player already claimed on another server before switching here).
     */
    public static void reloadPlayerLoginStreakFromDatabase(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        String json = DatabaseManager.getInstance().loadLoginStreak(uuid);
        if (Objects.isNull(json)) {
            return;
        }
        try {
            JsonObject obj = GSON.fromJson(json, JsonObject.class);
            int day = obj.has("day") ? obj.get("day").getAsInt() : 1;
            long lastClaim = obj.has("lastClaim") ? obj.get("lastClaim").getAsLong() : 0L;
            long lastLogin = obj.has("lastLogin") ? obj.get("lastLogin").getAsLong() : 0L;
            LoginStreakUtils.setStreakDay(uuid, day);
            LoginStreakUtils.setLastClaimEpochDay(uuid, lastClaim);
            LoginStreakUtils.setLastLoginEpochDay(uuid, lastLogin);
            // Remove from locallyModified so this server doesn't write stale data back to MySQL
            // if the player quits before modifying their streak here
            LoginStreakUtils.getLocallyModifiedUuids().remove(uuid);
            AranarthCore.getInstance().getLogger().info("[Streak] Reloaded from MySQL for " + uuid
                    + " | day=" + day + " lastClaim=" + lastClaim + " lastLogin=" + lastLogin);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to reload streak for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Syncs every player's mount data to MySQL. Only used by the file-to-DB migration;
     * regular saves go through saveMounts(), which writes online players only.
     * Each player's mounts map is serialized as a JSON object.
     */
    public static void syncMountsToDatabase() {
        Map<UUID, String> serialized = new HashMap<>();
        for (Map.Entry<UUID, Map<String, Mount>> playerEntry : MountUtils.getAllMounts().entrySet()) {
            serialized.put(playerEntry.getKey(), serializePlayerMounts(playerEntry.getValue()));
        }
        writeMountsToDatabase(serialized);
    }

    private static void writeMountsToDatabase(Map<UUID, String> serialized) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        for (Map.Entry<UUID, String> entry : serialized.entrySet()) {
            try {
                db.saveMountData(entry.getKey(), entry.getValue());
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync mount data for " + entry.getKey() + ": " + e.getMessage());
            }
        }
    }

    /**
     * Serializes the mounts of every player online on this server.
     * Offline (or other-server) players are skipped, since this server's in-memory copy of their
     * mounts may be stale and would overwrite progress made on the other server.
     * Must be called on the main thread so the snapshot is consistent.
     */
    private static Map<UUID, String> serializeOnlineMounts() {
        Map<UUID, String> result = new HashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Map<String, Mount> playerMounts = MountUtils.getAllMounts().get(player.getUniqueId());
            if (Objects.nonNull(playerMounts) && !playerMounts.isEmpty()) {
                result.put(player.getUniqueId(), serializePlayerMounts(playerMounts));
            }
        }
        return result;
    }

    private static String serializePlayerMounts(Map<String, Mount> mounts) {
        JsonObject playerMounts = new JsonObject();
        for (Map.Entry<String, Mount> elementEntry : mounts.entrySet()) {
            Mount pm = elementEntry.getValue();
            JsonObject m = new JsonObject();
            m.addProperty("healthLevel", pm.getHealthLevel());
            m.addProperty("healthXp", pm.getHealthXp());
            m.addProperty("speedLevel", pm.getSpeedLevel());
            m.addProperty("speedXp", pm.getSpeedXp());
            m.addProperty("thirdLevel", pm.getThirdLevel());
            m.addProperty("thirdXp", pm.getThirdXp());
            m.addProperty("rechargeEnd", pm.getRechargeEndMs());
            m.addProperty("curHealth", pm.getCurrentHealth());
            m.addProperty("nickname", pm.hasNickname() ? pm.getNickname() : "");
            m.addProperty("harnessColor", Objects.nonNull(pm.getHarnessColor()) ? pm.getHarnessColor() : "");
            playerMounts.add(elementEntry.getKey(), m);
        }
        return GSON.toJson(playerMounts);
    }

    /**
     * Saves a single player's mounts to MySQL asynchronously.
     * Call whenever mount progress meaningfully changes (level up, death, dismiss, nickname, harness)
     * so a crash cannot lose it. Without MySQL, falls back to rewriting petprogress.txt.
     */
    public static void saveMountsForPlayer(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            saveMounts();
            return;
        }
        Map<String, Mount> playerMounts = MountUtils.getAllMounts().get(uuid);
        if (Objects.isNull(playerMounts) || playerMounts.isEmpty()) {
            return;
        }
        pendingMountWrites.put(uuid, serializePlayerMounts(playerMounts));
        runDbSync(PersistenceUtils::flushPendingMountWrites);
    }

    /**
     * Saves a single player's mounts to MySQL synchronously.
     * Used on quit so the row is up to date before the other server reloads it.
     */
    public static void saveMountsForPlayerSync(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        Map<String, Mount> playerMounts = MountUtils.getAllMounts().get(uuid);
        if (Objects.isNull(playerMounts) || playerMounts.isEmpty()) {
            return;
        }
        String json = serializePlayerMounts(playerMounts);
        synchronized (MOUNT_WRITE_LOCK) {
            // Drop any older queued snapshot so it can never land after this one
            pendingMountWrites.remove(uuid);
            writeMountRow(uuid, json);
        }
    }

    /**
     * Writes every queued mount snapshot. Each row is written under the lock so an older queued
     * snapshot can never overwrite a newer synchronous quit-time save.
     */
    private static void flushPendingMountWrites() {
        for (UUID uuid : new ArrayList<>(pendingMountWrites.keySet())) {
            synchronized (MOUNT_WRITE_LOCK) {
                String json = pendingMountWrites.remove(uuid);
                if (Objects.nonNull(json)) {
                    writeMountRow(uuid, json);
                }
            }
        }
    }

    private static void writeMountRow(UUID uuid, String json) {
        try {
            DatabaseManager.getInstance().saveMountData(uuid, json);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save mount data for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Reloads a single player's mounts from MySQL, replacing this server's in-memory copy.
     * The DB read runs async and the result is applied on the main thread.
     * Used on join and when the other server reports that the player's mounts changed.
     */
    public static void loadMountsForPlayer(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            String json = DatabaseManager.getInstance().loadMountData(uuid);
            if (Objects.isNull(json) || json.isEmpty()) {
                return;
            }
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> applyPlayerMountsJson(uuid, json));
        });
    }

    private static void applyPlayerMountsJson(UUID uuid, String json) {
        try {
            JsonObject playerMounts = GSON.fromJson(json, JsonObject.class);
            for (Map.Entry<String, JsonElement> me : playerMounts.entrySet()) {
                String element = me.getKey();
                JsonObject m = me.getValue().getAsJsonObject();
                Mount pm = new Mount(
                        m.get("healthLevel").getAsInt(), m.get("healthXp").getAsLong(),
                        m.get("speedLevel").getAsInt(), m.get("speedXp").getAsLong(),
                        m.get("thirdLevel").getAsInt(), m.get("thirdXp").getAsLong(),
                        m.get("rechargeEnd").getAsLong(), m.get("curHealth").getAsDouble());
                String nick = m.has("nickname") ? m.get("nickname").getAsString() : "";
                if (!nick.isEmpty()) {
                    pm.setNickname(nick);
                }
                String harness = m.has("harnessColor") ? m.get("harnessColor").getAsString() : "";
                if (!harness.isEmpty()) {
                    pm.setHarnessColor(harness);
                }
                MountUtils.put(uuid, element, pm);
            }
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to parse mounts for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Serializes one player's punishment history as stored in server_punishments.
     */
    public static String buildPunishmentsJson(UUID uuid) {
        JsonArray arr = new JsonArray();
        List<Punishment> punishments = AranarthUtils.getPunishments(uuid);
        if (Objects.nonNull(punishments)) {
            for (Punishment p : punishments) {
                JsonObject po = new JsonObject();
                po.addProperty("date", p.getDate().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
                po.addProperty("type", p.getType());
                po.addProperty("reason", p.getReason());
                po.addProperty("appliedBy", Objects.nonNull(p.getAppliedBy()) ? p.getAppliedBy().toString() : "CONSOLE");
                if (Objects.nonNull(p.getCategory())) {
                    po.addProperty("category", p.getCategory());
                }
                arr.add(po);
            }
        }
        return GSON.toJson(arr);
    }

    public static void syncPunishmentsToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        for (UUID uuid : AranarthUtils.getAllPunishments().keySet()) {
            try {
                db.savePunishments(uuid, buildPunishmentsJson(uuid));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync punishments for " + uuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Syncs server boost data to MySQL. Call after the file has been saved.
     * Only Survival writes to the DB - SMP must not overwrite Survival's state.
     */
    public static void syncBoostsToDatabase() {
        if (!DatabaseManager.isActive() || AranarthCore.isSmpServer()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        JsonArray arr = new JsonArray();
        for (Map.Entry<Boost, LocalDateTime> entry : AranarthUtils.getServerBoosts().entrySet()) {
            JsonObject bo = new JsonObject();
            bo.addProperty("boost", entry.getKey().name());
            bo.addProperty("end", entry.getValue().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
            arr.add(bo);
        }
        try {
            String json = GSON.toJson(arr);
            AranarthCore.getInstance().getLogger().info("[DB] Saving boosts to MySQL: " + json);
            db.saveBoosts(json);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync boosts: " + e.getMessage());
        }
    }

    /**
     * Syncs server homepads to MySQL.
     */
    public static void syncHomepadsToDatabase() {
        if (!DatabaseManager.isActive() || !AranarthCore.isSmpServer()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        JsonArray arr = new JsonArray();
        for (Home homepad : AranarthUtils.getHomepads()) {
            JsonObject h = new JsonObject();
            h.addProperty("name", homepad.getName());
            h.addProperty("worldName", homepad.getWorldName());
            h.addProperty("x", homepad.getLocation().getX());
            h.addProperty("y", homepad.getLocation().getY());
            h.addProperty("z", homepad.getLocation().getZ());
            h.addProperty("yaw", homepad.getLocation().getYaw());
            h.addProperty("pitch", homepad.getLocation().getPitch());
            h.addProperty("icon", homepad.getIcon().name());
            arr.add(h);
        }
        try {
            db.saveHomepads(GSON.toJson(arr));
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync homepads: " + e.getMessage());
        }
    }

    /**
     * Syncs per-player toggled features to MySQL.
     * Only saves data for players currently online on this server, so that a
     * stale in-memory copy of an offline player cannot overwrite the toggle data
     * already saved by the other server where that player is (or was) active.
     */
    public static void syncToggledFeaturesToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        for (Map.Entry<UUID, AranarthPlayer> entry : AranarthUtils.getAranarthPlayers().entrySet()) {
            UUID uuid = entry.getKey();
            if (Objects.isNull(Bukkit.getPlayer(uuid))) {
                continue;
            }
            AranarthPlayer ap = entry.getValue();
            JsonObject obj = new JsonObject();
            obj.addProperty("chat", ap.isTogglingChat());
            obj.addProperty("messages", ap.isTogglingMessages());
            obj.addProperty("teleport", ap.isTogglingTp());
            obj.addProperty("spawnBoost", ap.isUsingSpawnBoost());
            obj.addProperty("changeClaim", ap.isTogglingChangeClaim());
            obj.addProperty("inventory", ap.isTogglingInventoryAssist());
            obj.addProperty("shulker", ap.isAddingToShulker());
            obj.addProperty("blacklistMethod", ap.getBlacklistingMethod());
            obj.addProperty("blacklistLastMethod", ap.getLastActiveBlacklistingMethod());
            obj.addProperty("compressing", ap.isCompressingItems());
            obj.addProperty("chestLock", ap.isAutoLockingChests());
            obj.addProperty("fireType", ap.getFireType().name());
            obj.addProperty("gradientChatEnabled", ap.isGradientChatEnabled());
            obj.addProperty("gradientChatColors", ap.getGradientChatColors());
            obj.addProperty("dayMessageDisabled", ap.isDayMessageDisabled());
            obj.addProperty("weatherMessageDisabled", ap.isWeatherMessageDisabled());
            obj.addProperty("dominionMsgCompact", ap.isDominionMsgCompact());
            obj.addProperty("bulkSellShulker", ap.isBulkSellShulkerEnabled());
            obj.addProperty("joinSoundVolume", ap.getJoinSoundVolume());
            obj.addProperty("leaveSoundVolume", ap.getLeaveSoundVolume());
            obj.addProperty("voteSoundVolume", ap.getVoteSoundVolume());
            obj.addProperty("crateSoundVolume", ap.getCrateSoundVolume());
            obj.addProperty("weatherSoundVolume", ap.getWeatherSoundVolume());
            obj.addProperty("newDaySoundVolume", ap.getNewDaySoundVolume());
            obj.addProperty("newMonthSoundVolume", ap.getNewMonthSoundVolume());
            obj.addProperty("privateMsgSoundVolume", ap.getPrivateMsgSoundVolume());
            obj.addProperty("teleportSoundVolume", ap.getTeleportSoundVolume());
            obj.addProperty("avatarSoundVolume", ap.getAvatarSoundVolume());
            obj.addProperty("dominionSoundVolume", ap.getDominionSoundVolume());
            obj.addProperty("aranarthiumSoundVolume", ap.getAranarthiumSoundVolume());
            obj.addProperty("chatGameSoundVolume", ap.getChatGameSoundVolume());
            obj.addProperty("chestSortSoundVolume", ap.getChestSortSoundVolume());
            obj.addProperty("jobsSoundVolume", ap.getJobsSoundVolume());
            obj.addProperty("expStoreSoundVolume", ap.getExpStoreSoundVolume());
            obj.addProperty("infiniteLibraryCooldownEnd", ap.getInfiniteLibraryCooldownEnd());
            obj.addProperty("lowHealthSoundVolume", ap.getLowHealthSoundVolume());
            obj.addProperty("voiceChatSoundVolume", ap.getVoiceChatSoundVolume());
            obj.addProperty("interactiveChat", ap.isInteractiveChatEnabled());
            obj.addProperty("emojiEnabled", ap.isEmojiEnabled());
            obj.addProperty("sizeScaleEnabled", ap.isSizeScaleEnabled());
            obj.addProperty("reaperDisabled", ap.isReaperDisabled());
            obj.addProperty("serverTipsDisabled", ap.isServerTipsDisabled());
            obj.addProperty("sitDisabled", ap.isSitDisabled());
            obj.addProperty("jobsMessageDisabled", ap.isJobsMessageDisabled());
            obj.addProperty("bigTreeDisabled", ap.isBigTreeDisabled());
            obj.addProperty("aranarthiumParticlesDisabled", ap.isAranarthiumParticlesDisabled());
            obj.addProperty("disabledTrees", ap.getEncodedDisabledTrees());
            obj.addProperty("armorHidden", ap.isArmorHidden());
            obj.addProperty("sitCushionColor", ap.getSitCushionColor());
            obj.addProperty("prefixStyles", ap.getEncodedPrefixStyles());
            obj.addProperty("language", ap.getLanguage());
            RandomizerUtils.writeToJson(obj, ap);
            try {
                db.savePlayerToggles(uuid, GSON.toJson(obj));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync toggles for " + uuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Syncs this server's player shops to MySQL, keeping the other server's shops that are already saved.
     *
     * @param ownShops This server's shops by owner, from getOwnShopsJson().
     */
    private static void syncShopsToDatabase(Map<UUID, JsonArray> ownShops) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        Map<UUID, String> merged = DatabaseManager.getInstance().mergePlayerShops(stored -> {
            Set<UUID> uuids = new HashSet<>(stored.keySet());
            for (UUID uuid : ownShops.keySet()) {
                if (Objects.nonNull(uuid)) {
                    uuids.add(uuid);
                }
            }
            Map<UUID, String> result = new HashMap<>();
            for (UUID uuid : uuids) {
                result.put(uuid, GSON.toJson(mergeShopsJson(stored.get(uuid), ownShops.get(uuid))));
            }
            return result;
        });
        if (Objects.nonNull(merged)) {
            runOnMainThread(() -> merged.forEach(PersistenceUtils::refreshOtherServerShops));
        }
    }

    /**
     * Syncs this server's server shops to MySQL, keeping the other server's server shops that are already saved.
     *
     * @param ownShops This server's server shops, from getOwnShopsJson().
     */
    private static void syncServerShopsToDatabase(JsonArray ownShops) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        String merged = DatabaseManager.getInstance().mergeServerShops(stored -> GSON.toJson(mergeShopsJson(stored, ownShops)));
        if (Objects.nonNull(merged)) {
            runOnMainThread(() -> refreshOtherServerShops(null, merged));
        }
    }

    /**
     * Runs the task on the main thread, unless the plugin is shutting down.
     */
    private static void runOnMainThread(Runnable task) {
        if (AranarthCore.getInstance().isEnabled() && !AranarthCore.isShutdownHookMode()) {
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), task);
        }
    }

    private static String getThisServerName() {
        return AranarthCore.getInstance().getConfig().getString("network.this-server", "survival");
    }

    private static String getShopLocationKey(JsonObject s) {
        return s.get("worldName").getAsString() + "," + s.get("x").getAsInt() + "," + s.get("y").getAsInt() + "," + s.get("z").getAsInt();
    }

    private static JsonObject shopToJson(Shop shop) {
        JsonObject s = new JsonObject();
        s.addProperty("worldName", shop.getWorldName());
        s.addProperty("serverName", shop.getServerName());
        s.addProperty("x", shop.getLocation().getBlockX());
        s.addProperty("y", shop.getLocation().getBlockY());
        s.addProperty("z", shop.getLocation().getBlockZ());
        s.addProperty("item", ItemUtils.itemStackArrayToBase64(new ItemStack[]{shop.getItem()}));
        s.addProperty("quantity", shop.getQuantity());
        s.addProperty("buyPrice", shop.getBuyPrice());
        s.addProperty("sellPrice", shop.getSellPrice());
        s.addProperty("stock", shop.getStock());
        s.addProperty("freeSpace", shop.getFreeSpace());
        return s;
    }

    /**
     * Returns the shops on this server as JSON by owner, with server shops under the null key.
     * Built on the main thread so the async save does not read the shops while they change.
     */
    private static Map<UUID, JsonArray> getOwnShopsJson() {
        String thisServer = getThisServerName();
        Map<UUID, JsonArray> ownShops = new HashMap<>();
        for (Map.Entry<UUID, List<Shop>> entry : ShopUtils.getShops().entrySet()) {
            JsonArray arr = new JsonArray();
            for (Shop shop : entry.getValue()) {
                if (thisServer.equals(shop.getServerName())) {
                    arr.add(shopToJson(shop));
                }
            }
            ownShops.put(entry.getKey(), arr);
        }
        return ownShops;
    }

    /**
     * Keeps the other server's shops from the saved JSON and replaces this server's shops with the given ones.
     */
    private static JsonArray mergeShopsJson(String storedJson, JsonArray ownShops) {
        String thisServer = getThisServerName();
        JsonArray merged = new JsonArray();
        if (Objects.nonNull(storedJson) && !storedJson.isBlank()) {
            for (JsonElement el : GSON.fromJson(storedJson, JsonArray.class)) {
                JsonObject s = el.getAsJsonObject();
                boolean isOwnShop = s.has("serverName")
                        ? thisServer.equals(s.get("serverName").getAsString())
                        : claimedLegacyShops.contains(getShopLocationKey(s));
                if (!isOwnShop) {
                    merged.add(s);
                }
            }
        }
        if (Objects.nonNull(ownShops)) {
            merged.addAll(ownShops);
        }
        return merged;
    }

    /**
     * Builds a shop from its saved JSON.
     * Shops on the other server have no world, so they are not treated as a shop at the same spot on this server.
     *
     * @param uuid The owner, or null for a server shop.
     * @param s The saved shop.
     * @param resolveLegacy Whether a shop saved before shops recorded their server is checked for its sign on this server.
     */
    private static Shop shopFromJson(UUID uuid, JsonObject s, boolean resolveLegacy) {
        String thisServer = getThisServerName();
        String worldName = s.get("worldName").getAsString();
        int x = s.get("x").getAsInt();
        int y = s.get("y").getAsInt();
        int z = s.get("z").getAsInt();
        ItemStack item;
        try {
            item = ItemUtils.itemStackArrayFromBase64(s.get("item").getAsString())[0];
        } catch (Exception ex) {
            item = new ItemStack(Material.AIR, 1);
        }
        int quantity = s.get("quantity").getAsInt();
        double buyPrice = s.get("buyPrice").getAsDouble();
        double sellPrice = s.get("sellPrice").getAsDouble();

        String serverName = "";
        String locationKey = getShopLocationKey(s);
        if (s.has("serverName")) {
            serverName = s.get("serverName").getAsString();
        } else if (claimedLegacyShops.contains(locationKey)) {
            serverName = thisServer;
        } else if (resolveLegacy) {
            // Both servers have worlds with the same names, so the shop belongs to whichever server has its sign
            World world = Bukkit.getWorld(worldName);
            if (Objects.nonNull(world) && Tag.ALL_SIGNS.isTagged(world.getBlockAt(x, y, z).getType())) {
                serverName = thisServer;
                claimedLegacyShops.add(locationKey);
            }
        }

        World world = thisServer.equals(serverName) ? Bukkit.getWorld(worldName) : null;
        Shop shop = new Shop(uuid, new Location(world, x, y, z), item, quantity, buyPrice, sellPrice);
        shop.setWorldName(worldName);
        shop.setServerName(serverName);
        shop.setStock(s.has("stock") ? s.get("stock").getAsInt() : -1);
        shop.setFreeSpace(s.has("freeSpace") ? s.get("freeSpace").getAsInt() : -1);
        return shop;
    }

    /**
     * Replaces the other server's shops in memory with the latest saved ones, so shop limits and market values stay current.
     *
     * @param uuid The owner, or null for server shops.
     * @param json The saved shops of the owner.
     */
    private static void refreshOtherServerShops(UUID uuid, String json) {
        String thisServer = getThisServerName();
        List<Shop> shops = new ArrayList<>();
        List<Shop> current = ShopUtils.getShops().get(uuid);
        if (Objects.nonNull(current)) {
            for (Shop shop : current) {
                if (thisServer.equals(shop.getServerName())) {
                    shops.add(shop);
                }
            }
        }
        try {
            for (JsonElement el : GSON.fromJson(json, JsonArray.class)) {
                Shop shop = shopFromJson(uuid, el.getAsJsonObject(), false);
                if (!thisServer.equals(shop.getServerName())) {
                    shops.add(shop);
                }
            }
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to refresh shops for " + uuid + ": " + e.getMessage());
            return;
        }
        if (shops.isEmpty()) {
            ShopUtils.getShops().remove(uuid);
        } else {
            ShopUtils.getShops().put(uuid, shops);
        }
    }

    /**
     * Syncs server date to MySQL.
     */
    public static void syncServerDateToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        JsonObject obj = new JsonObject();
        obj.addProperty("day", AranarthUtils.getDay());
        obj.addProperty("weekday", AranarthUtils.getWeekday());
        obj.addProperty("month", AranarthUtils.getMonth().name());
        obj.addProperty("year", AranarthUtils.getYear());
        obj.addProperty("lastResourceWorldResetTime", AranarthUtils.getLastResourceWorldResetTime());
        obj.addProperty("worldEventStartTime", AranarthUtils.getWorldEventStartTime());
        WorldEvent activeEvent = AranarthUtils.getActiveWorldEvent();
        if (Objects.nonNull(activeEvent)) {
            obj.addProperty("worldEventType", activeEvent.name());
            obj.addProperty("worldEventIntensity", AranarthUtils.getActiveWorldEventIntensity());
        }
        try {
            db.saveServerDate(GSON.toJson(obj));
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync server date: " + e.getMessage());
        }
    }

    /**
     * Syncs locked containers to MySQL.
     */
    public static void syncLockedContainersToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        JsonArray arr = new JsonArray();
        List<LockedContainer> containers = AranarthUtils.getLockedContainers();
        if (Objects.nonNull(containers)) {
            for (LockedContainer container : containers) {
                Location[] locations = container.getLocations();
                String worldName = container.getWorldName();
                if (Objects.isNull(worldName)) {
                    continue;
                }
                JsonObject obj = new JsonObject();
                obj.addProperty("owner", container.getOwner().toString());
                JsonArray trusted = new JsonArray();
                for (UUID t : container.getTrusted()) {
                    trusted.add(t.toString());
                }
                obj.add("trusted", trusted);
                obj.addProperty("worldName", worldName);
                obj.addProperty("x1", locations[0].getBlockX());
                obj.addProperty("y1", locations[0].getBlockY());
                obj.addProperty("z1", locations[0].getBlockZ());
                if (Objects.nonNull(locations[1])) {
                    obj.addProperty("x2", locations[1].getBlockX());
                    obj.addProperty("y2", locations[1].getBlockY());
                    obj.addProperty("z2", locations[1].getBlockZ());
                }
                arr.add(obj);
            }
        }
        try {
            db.saveLockedContainers(GSON.toJson(arr));
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync locked containers: " + e.getMessage());
        }
    }

    /**
     * Syncs dominion data to MySQL using the same pipe-delimited row format.
     */
    public static void syncDominionsToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        List<Dominion> dominions = DominionUtils.getDominions();
        if (Objects.isNull(dominions)) {
            return;
        }
        for (Dominion dominion : dominions) {
            // Skip cross-server stubs (empty chunk list) - saving them would overwrite valid
            // chunk data in the DB with an empty string, corrupting the row on next load.
            if (dominion.getChunks().isEmpty()) {
                continue;
            }
            try {
                String row = buildDominionRow(dominion);
                db.saveDominion(dominion.getId(), row);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync dominion " + dominion.getId() + ": " + e.getMessage());
            }
        }
    }

    /**
     * Serializes a dominion's rank and relation permissions as stored in server_dominion_permissions.
     */
    public static String buildDominionPermissionsString(Dominion dominion) {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<DominionRank, Set<DominionPermission>> entry : dominion.getDominionPermissions().getPermissionsMap().entrySet()) {
            if (!builder.isEmpty()) {
                builder.append(";");
            }
            String permList = entry.getValue().stream()
                    .map(DominionPermission::name)
                    .collect(Collectors.joining(","));
            builder.append(entry.getKey().name()).append(":").append(permList);
        }
        return builder.toString();
    }

    /**
     * Serializes a dominion's per-player overrides as stored in server_dominion_player_perms.
     */
    public static String buildDominionPlayerPermsString(Dominion dominion) {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<UUID, Map<DominionPermission, Boolean>> playerEntry : dominion.getPlayerPermissionOverrides().entrySet()) {
            if (playerEntry.getValue().isEmpty()) {
                continue;
            }
            if (!builder.isEmpty()) {
                builder.append(";");
            }
            builder.append(playerEntry.getKey().toString()).append(":");
            String permStr = playerEntry.getValue().entrySet().stream()
                    .map(e -> e.getKey().name() + "=" + e.getValue())
                    .collect(Collectors.joining(","));
            builder.append(permStr);
        }
        return builder.toString();
    }

    private static DominionPermissions parseDominionPermissions(String permsData) {
        Map<DominionRank, Set<DominionPermission>> allPerms = new EnumMap<>(DominionRank.class);
        for (String rankEntry : permsData.split(";")) {
            String[] parts = rankEntry.split(":", 2);
            if (parts.length == 2) {
                try {
                    DominionRank rank = DominionRank.valueOf(parts[0]);
                    Set<DominionPermission> perms = new HashSet<>();
                    if (!parts[1].isEmpty()) {
                        for (String permName : parts[1].split(",")) {
                            try {
                                perms.add(DominionPermission.fromName(permName));
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                    }
                    allPerms.put(rank, perms);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        allPerms.put(DominionRank.LEADER, new HashSet<>(Arrays.asList(DominionPermission.values())));
        DominionPermissions defaults = DominionPermissions.createDefaults();
        for (DominionRank rank : DominionRank.values()) {
            if (rank != DominionRank.LEADER && !allPerms.containsKey(rank)) {
                allPerms.put(rank, new HashSet<>(defaults.getPermissions(rank)));
            }
        }
        return new DominionPermissions(allPerms);
    }

    private static Map<UUID, Map<DominionPermission, Boolean>> parseDominionPlayerPerms(String playerPermsData) {
        Map<UUID, Map<DominionPermission, Boolean>> allOverrides = new HashMap<>();
        for (String playerEntry : playerPermsData.split(";")) {
            String[] parts = playerEntry.split(":", 2);
            if (parts.length != 2) {
                continue;
            }
            try {
                UUID pUuid = UUID.fromString(parts[0]);
                Map<DominionPermission, Boolean> overrides = new HashMap<>();
                if (!parts[1].isEmpty()) {
                    for (String permEntry : parts[1].split(",")) {
                        String[] kv = permEntry.split("=", 2);
                        if (kv.length == 2) {
                            try {
                                overrides.put(DominionPermission.fromName(kv[0]), Boolean.parseBoolean(kv[1]));
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                    }
                }
                if (!overrides.isEmpty()) {
                    allOverrides.put(pUuid, overrides);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        return allOverrides;
    }

    /**
     * The row fields the server that is not hosting a dominion may change: name, leader, members,
     * member ranks, the member PvP, mob spawning, bending and explosion flags, map color and resource
     * filters. Everything else (land, food, resources, balance, conquest, levels) belongs to the
     * hosting server. Indexes follow buildDominionRow.
     */
    private static final int[] DOMINION_SETTINGS_FIELDS = {1, 2, 3, 18, 19, 20, 36, 39, 40, 42};

    /**
     * Saves a changed dominion and tells the other server to refresh its copy. The hosting server saves
     * the whole row. The other server only holds a stub without land, so it writes just the settings
     * fields into the stored row.
     */
    public static void saveDominionAndPublish(Dominion dominion) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        UUID id = dominion.getId();
        boolean hosted = DominionUtils.isHostedHere(dominion);
        String row = buildDominionRow(dominion);
        String perms = Objects.nonNull(dominion.getDominionPermissions()) ? buildDominionPermissionsString(dominion) : null;
        String playerPerms = buildDominionPlayerPermsString(dominion);
        String regions = buildDominionRegionsString(dominion);
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            DatabaseManager db = DatabaseManager.getInstance();
            boolean saved;
            if (hosted) {
                db.saveDominion(id, row);
                saved = true;
            } else {
                saved = db.mergeDominionFields(id, row, DOMINION_SETTINGS_FIELDS);
            }
            if (!saved) {
                return;
            }
            if (Objects.nonNull(perms)) {
                db.saveDominionPermissions(id, perms);
            }
            if (playerPerms.isEmpty()) {
                db.deleteDominionPlayerPerms(id);
            } else {
                db.saveDominionPlayerPerms(id, playerPerms);
            }
            // Regions can be managed through the GUI from either server, so they are always saved
            if (regions.isEmpty()) {
                db.deleteDominionRegions(id);
            } else {
                db.saveDominionRegions(id, regions);
            }
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishDominionUpdate(id);
                }
            });
        });
    }

    /**
     * Refreshes this server's copy of a dominion after the other server changed it. The hosting server
     * only takes the settings fields, while a stub takes everything except the land.
     */
    public static void reloadSyncedDominion(UUID dominionId) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            DatabaseManager db = DatabaseManager.getInstance();
            String raw = db.loadDominion(dominionId);
            if (Objects.isNull(raw)) {
                return;
            }
            String permsData = db.loadDominionPermissionsById(dominionId);
            String playerPermsData = db.loadDominionPlayerPermsById(dominionId);
            String regionsData = db.loadDominionRegionsById(dominionId);
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                Dominion live = DominionUtils.getDominionById(dominionId);
                if (Objects.isNull(live)) {
                    loadSingleDominionFromDatabase(dominionId);
                    return;
                }
                try {
                    Dominion loaded = parseDominionRow(raw, false);
                    loaded.setDominionPermissions(Objects.nonNull(permsData) && !permsData.isEmpty()
                            ? parseDominionPermissions(permsData) : live.getDominionPermissions());
                    loaded.setPlayerPermissionOverrides(Objects.nonNull(playerPermsData) && !playerPermsData.isEmpty()
                            ? parseDominionPlayerPerms(playerPermsData) : new HashMap<>());
                    applyDominionRegionsString(regionsData, loaded);
                    DominionUtils.applySyncedDominion(live, loaded, !DominionUtils.isHostedHere(live));
                } catch (Exception e) {
                    AranarthCore.getInstance().getLogger().warning("[DB] Failed to refresh dominion " + dominionId + ": " + e.getMessage());
                }
            });
        });
    }

    /**
     * Syncs dominion permissions to MySQL.
     */
    public static void syncDominionPermissionsToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        List<Dominion> dominions = DominionUtils.getDominions();
        if (Objects.isNull(dominions)) {
            return;
        }
        for (Dominion dominion : dominions) {
            // The other server's copy is a stub, and its edits are saved when they are made
            if (!DominionUtils.isHostedHere(dominion)) {
                continue;
            }
            if (Objects.isNull(dominion.getDominionPermissions())) {
                continue;
            }
            try {
                db.saveDominionPermissions(dominion.getId(), buildDominionPermissionsString(dominion));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync dominion permissions for " + dominion.getId() + ": " + e.getMessage());
            }
        }
    }

    /**
     * Syncs per-player dominion permission overrides to MySQL.
     */
    public static void syncDominionPlayerPermissionsToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        List<Dominion> dominions = DominionUtils.getDominions();
        if (Objects.isNull(dominions)) {
            return;
        }
        for (Dominion dominion : dominions) {
            // The other server's copy is a stub, and its edits are saved when they are made
            if (!DominionUtils.isHostedHere(dominion)) {
                continue;
            }
            String overrides = buildDominionPlayerPermsString(dominion);
            if (!overrides.isEmpty()) {
                try {
                    db.saveDominionPlayerPerms(dominion.getId(), overrides);
                } catch (Exception e) {
                    AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync dominion player perms for " + dominion.getId() + ": " + e.getMessage());
                }
            }
        }
    }

    /**
     * Syncs warps to MySQL.
     */
    public static void syncWarpsToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        List<Home> warps = AranarthUtils.getWarps();
        if (Objects.isNull(warps)) {
            return;
        }
        JsonArray arr = new JsonArray();
        for (Home warp : warps) {
            JsonObject w = new JsonObject();
            w.addProperty("name", warp.getName());
            w.addProperty("worldName", warp.getWorldName());
            w.addProperty("x", warp.getLocation().getX());
            w.addProperty("y", warp.getLocation().getY());
            w.addProperty("z", warp.getLocation().getZ());
            w.addProperty("yaw", warp.getLocation().getYaw());
            w.addProperty("pitch", warp.getLocation().getPitch());
            w.addProperty("icon", warp.getIcon().name());
            arr.add(w);
        }
        try {
            db.saveWarps(GSON.toJson(arr));
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync warps: " + e.getMessage());
        }
    }

    /**
     * Syncs avatar list and current avatar binds to MySQL.
     */
    public static void syncAvatarsToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        // Read before going async, as the BendingPlayer is removed shortly after the Avatar quits
        JsonArray avatarsArr = avatarsToJson();
        Avatar currentAvatar = AvatarUtils.getCurrentAvatar();
        UUID avatarUuid = Objects.nonNull(currentAvatar) ? currentAvatar.getUuid() : null;
        BendingPlayer bp = Objects.nonNull(avatarUuid) ? BendingPlayer.getBendingPlayer(Bukkit.getOfflinePlayer(avatarUuid)) : null;
        JsonArray onlineBinds = new JsonArray();
        if (Objects.nonNull(bp)) {
            for (Map.Entry<Integer, String> bindEntry : bp.getAbilities().entrySet()) {
                JsonObject bind = new JsonObject();
                bind.addProperty("slot", bindEntry.getKey());
                bind.addProperty("ability", bindEntry.getValue());
                onlineBinds.add(bind);
            }
        }
        boolean isAvatarHere = Objects.nonNull(bp);

        runDbSync(() -> {
            JsonArray bindsArr = onlineBinds;
            // The Avatar is not on this server, so the binds saved by the server they are on are kept
            if (Objects.nonNull(avatarUuid) && !isAvatarHere) {
                JsonArray storedBinds = loadStoredAvatarBinds(avatarUuid);
                if (Objects.nonNull(storedBinds)) {
                    bindsArr = storedBinds;
                }
            }
            JsonObject root = new JsonObject();
            root.add("avatars", avatarsArr);
            root.add("binds", bindsArr);
            try {
                DatabaseManager.getInstance().saveAvatars(GSON.toJson(root));
                AvatarUtils.logInfo("Saved to MySQL: entries=" + avatarsArr.size() + ", binds=" + bindsArr.size()
                        + (isAvatarHere ? " from this server" : " kept from the last save"));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync avatars: " + e.getMessage());
            }
        });
    }

    /**
     * Converts the list of all avatars to JSON, where a null entry is a period without an Avatar.
     *
     * @return The list of all avatars as a JSON array.
     */
    public static JsonArray avatarsToJson() {
        JsonArray avatarsArr = new JsonArray();
        for (Avatar avatar : AvatarUtils.getAvatars()) {
            if (Objects.isNull(avatar)) {
                avatarsArr.add((JsonElement) null);
            } else {
                JsonObject a = new JsonObject();
                a.addProperty("uuid", avatar.getUuid().toString());
                a.addProperty("startInGame", avatar.getStartInGame());
                a.addProperty("endInGame", avatar.getEndInGame());
                a.addProperty("startInRealLife", avatar.getStartInRealLife());
                a.addProperty("endInRealLife", avatar.getEndInRealLife());
                a.addProperty("element", String.valueOf(avatar.getElement()));
                a.addProperty("endedByInactivity", avatar.isEndedByInactivity());
                avatarsArr.add(a);
            }
        }
        return avatarsArr;
    }

    /**
     * Converts a JSON array created by avatarsToJson() back to a list of avatars.
     *
     * @param avatarsArr The JSON array of avatars.
     * @return The list of avatars.
     */
    public static List<Avatar> avatarsFromJson(JsonArray avatarsArr) {
        List<Avatar> avatars = new ArrayList<>();
        for (JsonElement el : avatarsArr) {
            if (el.isJsonNull()) {
                avatars.add(null);
            } else {
                JsonObject a = el.getAsJsonObject();
                UUID uuid = UUID.fromString(a.get("uuid").getAsString());
                String startInGame = a.get("startInGame").getAsString();
                String endInGame = a.get("endInGame").getAsString();
                String startInRealLife = a.get("startInRealLife").getAsString();
                String endInRealLife = a.get("endInRealLife").getAsString();
                char element = a.get("element").getAsString().charAt(0);
                Avatar avatar = new Avatar(uuid, startInGame, endInGame, startInRealLife, endInRealLife, element);
                // Entries saved before this field was added do not have it
                avatar.setEndedByInactivity(a.has("endedByInactivity") && a.get("endedByInactivity").getAsBoolean());
                avatars.add(avatar);
            }
        }
        return avatars;
    }

    /**
     * Provides the binds stored in MySQL if they belong to the input Avatar. Blocks on a DB read.
     *
     * @param avatarUuid The UUID of the current Avatar.
     * @return The stored binds, or null if there are none for this Avatar.
     */
    private static JsonArray loadStoredAvatarBinds(UUID avatarUuid) {
        try {
            String json = DatabaseManager.getInstance().loadAvatars();
            if (Objects.isNull(json) || json.isEmpty()) {
                return null;
            }
            JsonObject root = GSON.fromJson(json, JsonObject.class);
            if (!root.has("binds") || !root.has("avatars")) {
                return null;
            }
            List<Avatar> storedAvatars = avatarsFromJson(root.getAsJsonArray("avatars"));
            if (storedAvatars.isEmpty() || Objects.isNull(storedAvatars.getLast())
                    || !storedAvatars.getLast().getUuid().equals(avatarUuid)) {
                return null;
            }
            return root.getAsJsonArray("binds");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to read the stored avatar binds: " + e.getMessage());
            return null;
        }
    }

    /**
     * Re-applies the current Avatar's binds when they join, read from MySQL so that they are the same
     * on every server. Falls back to avatar_binds.txt when MySQL is not active.
     */
    public static void applyAvatarBindsOnJoin() {
        Avatar currentAvatar = AvatarUtils.getCurrentAvatar();
        if (Objects.isNull(currentAvatar)) {
            return;
        }
        UUID uuid = currentAvatar.getUuid();
        // Binds applied before ProjectKorra finishes loading the player would be overwritten by its load
        BendingPlayer.getOrLoadOfflineAsync(Bukkit.getOfflinePlayer(uuid)).thenAccept(loaded -> {
            if (!DatabaseManager.isActive()) {
                loadAvatarBinds();
                return;
            }
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
                JsonArray bindsArr = loadStoredAvatarBinds(uuid);
                if (Objects.isNull(bindsArr)) {
                    AvatarUtils.logInfo("No stored binds to apply for " + uuid + ", keeping their ProjectKorra binds");
                    return;
                }
                Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                    OfflineBendingPlayer bendingPlayer = BendingPlayer.getOfflineBendingPlayer(Bukkit.getOfflinePlayer(uuid).getName());
                    if (Objects.isNull(bendingPlayer)) {
                        AvatarUtils.logWarning("Could not apply the stored binds of " + uuid + ", they left or never loaded");
                        return;
                    }
                    for (JsonElement bindEl : bindsArr) {
                        JsonObject bind = bindEl.getAsJsonObject();
                        bendingPlayer.bindAbility(bind.get("ability").getAsString(), bind.get("slot").getAsInt());
                    }
                    AvatarUtils.logInfo("Applied " + bindsArr.size() + " stored bind(s) to " + AvatarUtils.describe(uuid));
                });
            });
        }).exceptionally(ex -> {
            AvatarUtils.logError("FAILED to apply the stored binds of " + uuid, ex);
            return null;
        });
    }

    /**
     * Syncs per-player compressible item types to MySQL.
     */
    public static void syncCompressibleToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        for (Map.Entry<UUID, List<Material>> entry : AranarthUtils.getCompressibleTypes().entrySet()) {
            UUID uuid = entry.getKey();
            JsonArray arr = new JsonArray();
            for (Material mat : entry.getValue()) {
                arr.add(mat.name());
            }
            try {
                db.savePlayerCompressible(uuid, GSON.toJson(arr));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync compressible for " + uuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Syncs per-player shop locations to MySQL.
     */
    public static void syncShopLocationsToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        HashMap<UUID, Location> shopLocations = AranarthUtils.getShopLocations();
        HashMap<UUID, int[]> shopIslandCenters = AranarthUtils.getShopIslandCenters();
        for (Map.Entry<UUID, Location> entry : shopLocations.entrySet()) {
            UUID uuid = entry.getKey();
            if (Objects.isNull(uuid)) {
                continue; // server shops have no island location
            }
            Location loc = entry.getValue();
            if (Objects.isNull(loc.getWorld())) {
                continue;
            }
            JsonObject obj = new JsonObject();
            obj.addProperty("worldName", loc.getWorld().getName());
            obj.addProperty("x", loc.getX());
            obj.addProperty("y", loc.getY());
            obj.addProperty("z", loc.getZ());
            obj.addProperty("yaw", loc.getYaw());
            obj.addProperty("pitch", loc.getPitch());
            int[] center = shopIslandCenters.get(uuid);
            if (Objects.nonNull(center)) {
                obj.addProperty("centerX", center[0]);
                obj.addProperty("centerZ", center[1]);
            }
            String shopName = AranarthUtils.getShopNames().get(uuid);
            if (Objects.nonNull(shopName)) {
                obj.addProperty("name", shopName);
            }
            try {
                db.savePlayerShopLocation(uuid, GSON.toJson(obj));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync shop location for " + uuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Immediately removes the shop location row for the given UUID from MySQL.
     */
    public static void deleteShopLocationFromDatabase(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        try {
            db.deletePlayerShopLocation(uuid);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete shop location for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Adds the amount to the shop owner's net shop earnings in MySQL.
     *
     * @param uuid The shop owner's UUID.
     * @param amount The amount earned (positive) or paid out (negative).
     */
    public static void addShopEarningsToDatabase(UUID uuid, double amount) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        runDbSync(() -> DatabaseManager.getInstance().addPlayerShopEarnings(uuid, amount));
    }

    /**
     * Loads every shop owner's net shop earnings from MySQL. Must not be called on the main thread.
     *
     * @return The earnings of each shop owner, or an empty map if the database is unavailable.
     */
    public static Map<UUID, Double> loadShopEarningsFromDatabase() {
        if (!DatabaseManager.isActive()) {
            return new HashMap<>();
        }
        return DatabaseManager.getInstance().loadAllPlayerShopEarnings();
    }

    /**
     * Syncs per-player shop collaborators to MySQL.
     */
    public static void syncShopCollaboratorsToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        for (Map.Entry<UUID, Set<UUID>> entry : AranarthUtils.getShopCollaborators().entrySet()) {
            UUID uuid = entry.getKey();
            if (entry.getValue().isEmpty()) {
                continue;
            }
            JsonArray arr = new JsonArray();
            for (UUID collab : entry.getValue()) {
                arr.add(collab.toString());
            }
            try {
                db.savePlayerShopCollaborators(uuid, GSON.toJson(arr));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync shop collaborators for " + uuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Syncs per-player sentinel data to MySQL.
     */
    public static void syncSentinelsToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        for (Map.Entry<UUID, AranarthPlayer> entry : AranarthUtils.getAranarthPlayers().entrySet()) {
            UUID uuid = entry.getKey();
            AranarthPlayer ap = entry.getValue();
            HashMap<EntityType, List<Sentinel>> sentinels = ap.getSentinels();
            if (Objects.isNull(sentinels) || sentinels.isEmpty()) {
                continue;
            }
            JsonObject obj = new JsonObject();
            for (Map.Entry<EntityType, List<Sentinel>> typeEntry : sentinels.entrySet()) {
                JsonArray arr = new JsonArray();
                for (Sentinel sentinel : typeEntry.getValue()) {
                    JsonObject s = new JsonObject();
                    s.addProperty("uuid", sentinel.getUuid().toString());
                    s.addProperty("worldName", sentinel.getWorldName());
                    s.addProperty("serverName", sentinel.getServerName());
                    Location loc = sentinel.getLocation();
                    s.addProperty("x", loc.getBlockX());
                    s.addProperty("y", loc.getBlockY());
                    s.addProperty("z", loc.getBlockZ());
                    arr.add(s);
                }
                obj.add(typeEntry.getKey().name(), arr);
            }
            try {
                db.savePlayerSentinels(uuid, GSON.toJson(obj));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync sentinels for " + uuid + ": " + e.getMessage());
            }
        }
    }

    /**
     * Syncs a single player's sentinel data to MySQL immediately (async).
     * Called after marking/unmarking a sentinel so cross-server data is up to date.
     */
    public static void syncPlayerSentinelsToDatabase(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(ap)) {
            return;
        }
        HashMap<EntityType, List<Sentinel>> sentinels = ap.getSentinels();
        if (Objects.isNull(sentinels) || sentinels.isEmpty()) {
            return;
        }
        JsonObject obj = new JsonObject();
        for (Map.Entry<EntityType, List<Sentinel>> typeEntry : sentinels.entrySet()) {
            JsonArray arr = new JsonArray();
            for (Sentinel sentinel : typeEntry.getValue()) {
                JsonObject s = new JsonObject();
                s.addProperty("uuid", sentinel.getUuid().toString());
                s.addProperty("worldName", sentinel.getWorldName());
                s.addProperty("serverName", sentinel.getServerName());
                Location loc = sentinel.getLocation();
                s.addProperty("x", loc.getBlockX());
                s.addProperty("y", loc.getBlockY());
                s.addProperty("z", loc.getBlockZ());
                arr.add(s);
            }
            obj.add(typeEntry.getKey().name(), arr);
        }
        String json = GSON.toJson(obj);
        runDbSync(() -> {
            try {
                DatabaseManager.getInstance().savePlayerSentinels(uuid, json);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync sentinels for " + uuid + ": " + e.getMessage());
            }
        });
    }

    /**
     * Reloads a single player's sentinel data from MySQL.
     * Called on cross-server arrival so the player's sentinels reflect what was saved on another server.
     */
    public static void reloadPlayerSentinelsFromDatabase(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        try {
            String raw = DatabaseManager.getInstance().loadPlayerSentinels(uuid);
            if (Objects.isNull(raw)) {
                return;
            }
            AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
            if (Objects.isNull(ap)) {
                return;
            }
            JsonObject obj = GSON.fromJson(raw, JsonObject.class);
            HashMap<EntityType, List<Sentinel>> sentinels = new HashMap<>();
            for (EntityType type : new EntityType[]{EntityType.HORSE, EntityType.IRON_GOLEM, EntityType.WOLF}) {
                List<Sentinel> list = new ArrayList<>();
                if (obj.has(type.name())) {
                    for (JsonElement el : obj.getAsJsonArray(type.name())) {
                        JsonObject s = el.getAsJsonObject();
                        UUID sentinelUuid = UUID.fromString(s.get("uuid").getAsString());
                        String worldName = s.get("worldName").getAsString();
                        int x = s.get("x").getAsInt();
                        int y = s.get("y").getAsInt();
                        int z = s.get("z").getAsInt();
                        World world = Bukkit.getWorld(worldName);
                        Location loc = new Location(world, x, y, z);
                        Sentinel sentinel = new Sentinel(sentinelUuid, type, loc);
                        sentinel.setWorldName(worldName);
                        if (s.has("serverName")) {
                            sentinel.setServerName(s.get("serverName").getAsString());
                        }
                        list.add(sentinel);
                    }
                }
                sentinels.put(type, list);
            }
            ap.setSentinels(sentinels);
            AranarthUtils.setPlayer(uuid, ap);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to reload sentinels for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Syncs gates to MySQL.
     */
    public static void syncGatesToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        JsonArray arr = new JsonArray();
        for (Gate gate : GateUtils.getGates()) {
            if (gate.getBlocks().isEmpty()) {
                continue;
            }
            Location anyBlock = gate.getBlocks().iterator().next();
            if (Objects.isNull(anyBlock.getWorld())) {
                continue;
            }
            JsonObject g = new JsonObject();
            g.addProperty("id", gate.getId().toString());
            g.addProperty("owner", gate.getOwner().toString());
            g.addProperty("gateType", gate.getGateType().name());
            g.addProperty("isOpen", gate.isOpen());
            g.addProperty("axis", Objects.isNull(gate.getAxis()) ? "NONE" : gate.getAxis().name());
            g.addProperty("world", anyBlock.getWorld().getName());
            JsonArray blocks = new JsonArray();
            for (Location loc : gate.getBlocks()) {
                JsonObject b = new JsonObject();
                b.addProperty("x", loc.getBlockX());
                b.addProperty("y", loc.getBlockY());
                b.addProperty("z", loc.getBlockZ());
                b.addProperty("mat", gate.getMaterialAt(loc).name());
                blocks.add(b);
            }
            g.add("blocks", blocks);
            arr.add(g);
        }
        try {
            db.saveGates(GSON.toJson(arr));
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync gates: " + e.getMessage());
        }
    }

    /**
     * Serialises an outpost to the JSON format used by the database and network messages.
     */
    public static JsonObject buildOutpostDataJson(Outpost outpost) {
        Location home = outpost.getHome();
        JsonObject obj = new JsonObject();
        obj.addProperty("id", outpost.getId().toString());
        obj.addProperty("dominionId", outpost.getDominionId().toString());
        obj.addProperty("name", outpost.getName());
        obj.addProperty("outpostIndex", outpost.getOutpostIndex());
        String worldName = outpost.getHomeWorldName();
        if (Objects.isNull(worldName) && Objects.nonNull(home) && Objects.nonNull(home.getWorld())) {
            worldName = AranarthUtils.toStoredDominionWorldName(home.getWorld().getName());
        }
        obj.addProperty("worldName", Objects.nonNull(worldName) ? worldName : "");
        if (Objects.nonNull(home)) {
            obj.addProperty("homeX", home.getX());
            obj.addProperty("homeY", home.getY());
            obj.addProperty("homeZ", home.getZ());
            obj.addProperty("homeYaw", (double) home.getYaw());
            obj.addProperty("homePitch", (double) home.getPitch());
        }
        obj.addProperty("createdTimestamp", outpost.getCreatedTimestamp());
        obj.addProperty("boughtChunks", outpost.getBoughtChunks());
        obj.addProperty("icon", outpost.getIcon().name());
        obj.addProperty("mobSpawningEnabled", outpost.isMobSpawningEnabled());
        obj.addProperty("memberPvpEnabled", outpost.isMemberPvpEnabled());
        obj.addProperty("bendingEnabled", outpost.isBendingEnabled());
        obj.addProperty("explosionEnabled", outpost.isExplosionEnabled());
        JsonArray chunks = new JsonArray();
        for (Chunk chunk : outpost.getChunks()) {
            JsonObject c = new JsonObject();
            c.addProperty("x", chunk.getX());
            c.addProperty("z", chunk.getZ());
            chunks.add(c);
        }
        obj.add("chunks", chunks);
        return obj;
    }

    /**
     * Parses a single outpost from a JSON object (network message or DB record) and registers
     * it in memory. Loads chunks only if the outpost's world exists on this server; otherwise
     * registers a stub with an empty chunk list so cross-server tab-complete and teleport work.
     * No-ops if an outpost with the same ID is already in memory.
     */
    public static void loadSingleOutpostFromJson(JsonObject obj) {
        try {
            UUID id = UUID.fromString(obj.get("id").getAsString());
            if (Objects.nonNull(OutpostUtils.getOutpostById(id))) {
                return;
            }
            UUID dominionId = UUID.fromString(obj.get("dominionId").getAsString());
            String name = obj.get("name").getAsString();
            int outpostIndex = obj.get("outpostIndex").getAsInt();
            String worldName = obj.get("worldName").getAsString();
            double homeX = obj.has("homeX") ? obj.get("homeX").getAsDouble() : 0;
            double homeY = obj.has("homeY") ? obj.get("homeY").getAsDouble() : 0;
            double homeZ = obj.has("homeZ") ? obj.get("homeZ").getAsDouble() : 0;
            float homeYaw = obj.has("homeYaw") ? obj.get("homeYaw").getAsFloat() : 0;
            float homePitch = obj.has("homePitch") ? obj.get("homePitch").getAsFloat() : 0;
            long createdTimestamp = obj.has("createdTimestamp") ? obj.get("createdTimestamp").getAsLong() : 0;
            int boughtChunks = obj.has("boughtChunks") ? obj.get("boughtChunks").getAsInt() : 0;
            Material icon = Material.OAK_LOG;
            if (obj.has("icon")) {
                try {
                    icon = Material.valueOf(obj.get("icon").getAsString());
                } catch (IllegalArgumentException ignored) {
                }
            }
            String outpostLookupName = (worldName.startsWith("smp:") && AranarthCore.isSmpServer())
                    ? worldName.substring(4) : worldName;
            World world = Bukkit.getWorld(outpostLookupName);
            List<Chunk> chunks = new ArrayList<>();
            int jsonChunkCount = 0;
            if (obj.has("chunks")) {
                JsonArray chunkArr = obj.getAsJsonArray("chunks");
                jsonChunkCount = chunkArr.size();
                if (Objects.nonNull(world)) {
                    for (JsonElement cEl : chunkArr) {
                        JsonObject c = cEl.getAsJsonObject();
                        chunks.add(world.getChunkAt(c.get("x").getAsInt(), c.get("z").getAsInt()));
                    }
                }
            }
            boolean mobSpawningEnabled = obj.has("mobSpawningEnabled") && obj.get("mobSpawningEnabled").getAsBoolean();
            boolean memberPvpEnabled = obj.has("memberPvpEnabled") && obj.get("memberPvpEnabled").getAsBoolean();
            boolean bendingEnabled = obj.has("bendingEnabled") && obj.get("bendingEnabled").getAsBoolean();
            boolean explosionEnabled = obj.has("explosionEnabled") && obj.get("explosionEnabled").getAsBoolean();
            Outpost outpost = new Outpost(id, name, dominionId, outpostIndex,
                    worldName, homeX, homeY, homeZ, homeYaw, homePitch, chunks, boughtChunks, createdTimestamp);
            outpost.setStoredChunkCount(jsonChunkCount);
            outpost.setIcon(icon);
            outpost.setMobSpawningEnabled(mobSpawningEnabled);
            outpost.setMemberPvpEnabled(memberPvpEnabled);
            outpost.setBendingEnabled(bendingEnabled);
            outpost.setExplosionEnabled(explosionEnabled);
            OutpostUtils.registerOutpost(outpost);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[Net] Failed to parse outpost from JSON: " + e.getMessage());
        }
    }

    // =========================================================================
    // DB-primary load methods (called from AranarthCore.initializeUtils when DB active)
    // =========================================================================

    public static void syncOutpostsToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();

        // Track which outpost UUIDs and dominion UUIDs are locally owned (non-stubs)
        // so we can reconcile stale DB records at the end.
        Set<UUID> localOutpostIds = new HashSet<>();
        Set<UUID> localDominionIds = new HashSet<>();

        for (Dominion dominion : DominionUtils.getDominions()) {
            // Skip cross-server stubs - their outposts have empty or wrong-server chunk lists
            if (dominion.getChunks().isEmpty()) {
                continue;
            }
            localDominionIds.add(dominion.getId());
            for (Outpost outpost : OutpostUtils.getDominionOutposts(dominion.getId())) {
                Location home = outpost.getHome();
                if (Objects.isNull(home.getWorld())) {
                    continue;
                }
                localOutpostIds.add(outpost.getId());
                try {
                    db.saveOutpost(outpost.getId(), GSON.toJson(buildOutpostDataJson(outpost)));
                } catch (Exception e) {
                    AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync outpost " + outpost.getId() + ": " + e.getMessage());
                }
            }
        }

        // Reconcile: delete any DB outpost records for locally-owned dominions that are no
        // longer in memory (e.g., an outpost disbanded whose async deleteOutpost task didn't
        // complete before a previous shutdown).
        if (!localDominionIds.isEmpty()) {
            try {
                Map<UUID, String> allDbOutposts = db.loadAllOutposts();
                for (Map.Entry<UUID, String> entry : allDbOutposts.entrySet()) {
                    UUID dbOutpostId = entry.getKey();
                    if (localOutpostIds.contains(dbOutpostId)) {
                        continue;
                    }
                    try {
                        JsonObject obj = GSON.fromJson(entry.getValue(), JsonObject.class);
                        UUID dominionId = UUID.fromString(obj.get("dominionId").getAsString());
                        if (localDominionIds.contains(dominionId)) {
                            db.deleteOutpost(dbOutpostId);
                        }
                    } catch (Exception ignored) {
                    }
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Outpost reconciliation failed: " + e.getMessage());
            }
        }
    }

    /**
     * Syncs defender data to MySQL, grouped per-dominion.
     */
    public static void syncDefendersToDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        DatabaseManager db = DatabaseManager.getInstance();
        // Group entries by dominion
        Map<UUID, JsonArray> byDominion = new HashMap<>();
        for (Map.Entry<UUID, UUID> entry : DefenderUtils.getEntityToDominion().entrySet()) {
            UUID entityUUID = entry.getKey();
            UUID dominionId = entry.getValue();
            DefenderType type = DefenderUtils.getDefenderType(entityUUID);
            if (Objects.isNull(type)) {
                continue;
            }
            Entity entity = Bukkit.getEntity(entityUUID);
            if (entity instanceof LivingEntity le && le.isDead()) {
                continue;
            }
            Location loc = (Objects.nonNull(entity))
                    ? entity.getLocation()
                    : DefenderUtils.getEntityToLastLocation().get(entityUUID);
            if (Objects.isNull(loc) || Objects.isNull(loc.getWorld())) {
                continue;
            }
            DefenderMode mode = DefenderUtils.getDefenderMode(entityUUID);
            UUID followPlayerId = DefenderUtils.getFollowPlayerId(entityUUID);
            Location guardPos = DefenderUtils.getGuardPosition(entityUUID);
            UUID assignedOutpostId = DefenderUtils.getAssignedOutpostId(entityUUID);
            JsonObject d = new JsonObject();
            d.addProperty("type", type.name());
            d.addProperty("world", loc.getWorld().getName());
            d.addProperty("x", loc.getX());
            d.addProperty("y", loc.getY());
            d.addProperty("z", loc.getZ());
            d.addProperty("mode", Objects.nonNull(mode) ? mode.name() : DefenderMode.PATROL.name());
            d.addProperty("followPlayerId", Objects.nonNull(followPlayerId) ? followPlayerId.toString() : "");
            if (Objects.nonNull(guardPos) && Objects.nonNull(guardPos.getWorld())) {
                d.addProperty("guardWorld", guardPos.getWorld().getName());
                d.addProperty("guardX", guardPos.getX());
                d.addProperty("guardY", guardPos.getY());
                d.addProperty("guardZ", guardPos.getZ());
            } else {
                d.addProperty("guardWorld", "");
            }
            d.addProperty("assignedOutpostId", Objects.nonNull(assignedOutpostId) ? assignedOutpostId.toString() : "");
            byDominion.computeIfAbsent(dominionId, k -> new JsonArray()).add(d);
        }
        for (Map.Entry<UUID, JsonArray> entry : byDominion.entrySet()) {
            try {
                db.saveDefendersForDominion(entry.getKey(), GSON.toJson(entry.getValue()));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to sync defenders for dominion " + entry.getKey() + ": " + e.getMessage());
            }
        }
    }

    /**
     * Resolves a player's username.
     *
     * @param storedUsername The username from the aranarth_players table, or null if it has not been looked up yet.
     * @return The username, or null if no source has it.
     */
    private static String resolveUsername(UUID uuid, String storedUsername) {
        // Only reads this server's playerdata file, which players who never joined this server do not have
        String username = Bukkit.getOfflinePlayer(uuid).getName();
        if (Objects.nonNull(username)) {
            return username;
        }
        // The server's usercache.json, without any web request
        PlayerProfile profile = Bukkit.createProfile(uuid);
        profile.completeFromCache();
        if (Objects.nonNull(profile.getName()) && !profile.getName().isEmpty()) {
            return profile.getName();
        }
        if (NetworkManager.isActive()) {
            NetworkPlayer remote = NetworkManager.getInstance().getRemotePlayer(uuid);
            if (Objects.nonNull(remote) && !remote.getUsername().isEmpty()) {
                return remote.getUsername();
            }
        }
        AranarthPlayer existing = AranarthUtils.getLoadedPlayer(uuid);
        if (Objects.nonNull(existing) && Objects.nonNull(existing.getUsername())) {
            return existing.getUsername();
        }
        if (Objects.isNull(storedUsername) && DatabaseManager.isActive()) {
            storedUsername = DatabaseManager.getInstance().loadPlayerUsername(uuid);
        }
        return Objects.isNull(storedUsername) || storedUsername.isEmpty() ? null : storedUsername;
    }

    /**
     * Shared parser - same logic as the while-loop body in loadAranarthPlayers().
     * Parses a single pipe-delimited row and registers the player via AranarthUtils.
     */
    static void parseAndAddAranarthPlayer(String row) throws Exception {
        parseAndAddAranarthPlayer(row, null);
    }

    /**
     * Shared parser - same logic as the while-loop body in loadAranarthPlayers().
     *
     * @param storedUsername The username from the aranarth_players table, or null to look it up if needed.
     */
    static void parseAndAddAranarthPlayer(String row, String storedUsername) throws Exception {
        String[] fields = row.split("\\|");
        int lastIndex = fields.length - 1;

        UUID uuid = UUID.fromString(fields[0]);
        String nickname = fields[1];
        String survivalInventory = fields[2];
        String arenaInventory = fields[3];
        String creativeInventory = fields[4];

        HashMap<ItemStack, Integer> potions = new HashMap<>();
        if (!fields[5].isEmpty()) {
            String[] potionAsArray = fields[5].split("\\*\\*\\*");
            for (String potionInArray : potionAsArray) {
                String[] parts = potionInArray.split("\\*");
                ItemStack[] potionType;
                potionType = ItemUtils.itemStackArrayFromBase64(parts[0]);
                int amount = Integer.parseInt(parts[1]);
                potions.put(potionType[0], amount);
            }
        }

        List<ItemStack> arrows = null;
        if (!fields[6].isEmpty()) {
            ItemStack[] arrowsAsItemStackArray = ItemUtils.itemStackArrayFromBase64(fields[6]);
            arrows = new LinkedList<>(Arrays.asList(arrowsAsItemStackArray));
        }

        List<ItemStack> blacklist = null;
        if (!fields[7].isEmpty()) {
            ItemStack[] blacklistAsItemStackArray = ItemUtils.itemStackArrayFromBase64(fields[7]);
            blacklist = new LinkedList<>(Arrays.asList(blacklistAsItemStackArray));
        }

        int blacklistingMethod = Integer.parseInt(fields[8]);
        double balance = Double.parseDouble(fields[9]);
        int rank = Integer.parseInt(fields[10]);
        int saintRank = Integer.parseInt(fields[11]);
        int councilRank = fields.length > 12 ? Integer.parseInt(fields[12]) : 0;
        int architectRank = fields.length > 13 ? Integer.parseInt(fields[13]) : 0;

        List<Home> homes = new ArrayList<>();
        String[] homesStrings = null;
        if (fields.length > 14 && !fields[14].isEmpty()) {
            homesStrings = fields[14].split("\\*\\*\\*");
        }

        if (Objects.nonNull(homesStrings)) {
            for (String home : homesStrings) {
                String[] homeParts = home.split("\\*");
                if (homeParts.length < 8) {
                    AranarthCore.getInstance().getLogger().warning("Skipping malformed home entry: " + home);
                    continue;
                }
                String homeName = homeParts[0];
                String fileWorldName = homeParts[1];
                double x = Double.parseDouble(homeParts[2]);
                double y = Double.parseDouble(homeParts[3]);
                double z = Double.parseDouble(homeParts[4]);
                float yaw = Float.parseFloat(homeParts[5]);
                float pitch = Float.parseFloat(homeParts[6]);
                Material icon = Material.valueOf(homeParts[7]);

                // Translate old Survival-side "smp" world names to the "smp:" prefix format.
                String savedWorldName;
                if (fileWorldName.equals("smp")) {
                    savedWorldName = "smp:world";
                } else if (fileWorldName.equals("smp_nether")) {
                    savedWorldName = "smp:world_nether";
                } else if (fileWorldName.equals("smp_the_end")) {
                    savedWorldName = "smp:world_the_end";
                } else if (fileWorldName.equals(PlotUtils.WORLD_NAME)) {
                    savedWorldName = "smp:" + PlotUtils.WORLD_NAME;
                } else {
                    savedWorldName = fileWorldName;
                }

                World bukttiWorld;
                if (savedWorldName.startsWith("smp:")) {
                    String smpPart = savedWorldName.substring(4);
                    String localName;
                    if (smpPart.equals("world")) {
                        localName = AranarthCore.getSmpMainWorldName();
                    } else if (smpPart.equals("world_nether")) {
                        localName = AranarthCore.getSmpNetherWorldName();
                    } else if (smpPart.equals("world_the_end")) {
                        localName = AranarthCore.getSmpEndWorldName();
                    } else {
                        localName = smpPart;
                    }
                    bukttiWorld = Bukkit.getWorld(localName);
                } else if (AranarthCore.isSmpServer()) {
                    bukttiWorld = null;
                } else {
                    bukttiWorld = Bukkit.getWorld(savedWorldName);
                }

                Location loc = new Location(bukttiWorld, x, y, z, yaw, pitch);
                homes.add(new Home(homeName, loc, icon, savedWorldName));
            }
        }

        String muteEndDate = fields.length > 15 ? fields[15] : "none";
        int particles = fields.length > 16 ? Integer.parseInt(fields[16]) : 0;

        HashMap<Perk, Integer> perks = deserializePerks(fields.length > 17 ? fields[17] : "");

        long saintExpireDate = fields.length > 18 ? Long.parseLong(fields[18]) : 0L;
        boolean isCompressingItems = fields.length > 19 && fields[19].equals("1");

        int votePointsSpent = fields.length > 20 ? Integer.parseInt(fields[20]) : 0;
        int spawnBoostValue = fields.length > 21 ? Integer.parseInt(fields[21]) : 0;
        boolean isUsingSpawnBoost = spawnBoostValue == 1;

        String firstJoinDate = fields.length > 22 ? fields[22] : "";

        Pronouns pronouns = Pronouns.MALE;
        if (fields[lastIndex].equals("F")) {
            pronouns = Pronouns.FEMALE;
        } else if (fields[lastIndex].equals("N")) {
            pronouns = Pronouns.NEUTRAL;
        }

        if (survivalInventory.isEmpty() && (!creativeInventory.isEmpty() || !arenaInventory.isEmpty())) {
            AranarthCore.getInstance().getLogger().warning("[Inv] Loaded " + uuid + " from DB with empty survivalInventory"
                    + " (creativeInventory=" + (creativeInventory.isEmpty() ? "empty" : "set")
                    + ", arenaInventory=" + (arenaInventory.isEmpty() ? "empty" : "set") + ")"
                    + " - will skip clear if they switch to survival");
        }
        // Vanish is not stored in MySQL, so the in-memory state (kept in sync between servers) must survive the reload
        AranarthPlayer previous = AranarthUtils.getLoadedPlayer(uuid);
        boolean wasVanished = Objects.nonNull(previous) && previous.isVanished();
        AranarthUtils.addPlayer(uuid, new AranarthPlayer(resolveUsername(uuid, storedUsername), nickname,
                survivalInventory, arenaInventory, creativeInventory, potions, arrows, blacklist,
                blacklistingMethod, balance, rank, saintRank, councilRank, architectRank, homes,
                muteEndDate, particles, perks, saintExpireDate, isCompressingItems, votePointsSpent, isUsingSpawnBoost,
                firstJoinDate,
                pronouns));
        AranarthUtils.getPlayer(uuid).setVanished(wasVanished);
        // Stamp the snapshot so cross-server delta logic knows what this server loaded from DB
        AranarthUtils.getPlayer(uuid).setBalanceSnapshot(balance);
        long conquestDisbandCooldownEnd = fields.length > 24 ? Long.parseLong(fields[23]) : 0L;
        String survivalEnderChest = fields.length > 25 ? fields[24] : "";
        double survivalHealth = fields.length > 26 ? Double.parseDouble(fields[25]) : 20.0;
        int survivalFoodLevel = fields.length > 27 ? Integer.parseInt(fields[26]) : 20;
        float survivalSaturation = fields.length > 28 ? Float.parseFloat(fields[27]) : 5.0f;
        int survivalExpLevel = fields.length > 29 ? Integer.parseInt(fields[28]) : 0;
        float survivalExpProgress = fields.length > 30 ? Float.parseFloat(fields[29]) : 0.0f;
        boolean isBarbarian = fields.length > 31 && fields[30].equals("1");
        long barbarianCooldownEnd = fields.length > 32 ? Long.parseLong(fields[31]) : 0L;
        int permanentSaintRank = fields.length > 33 ? Integer.parseInt(fields[32]) : 0;
        String survivalEffects = fields.length > 34 ? fields[33] : "";
        double lifeRipDrain = fields.length > 35 ? Double.parseDouble(fields[34]) : -1;
        double lifeRipGain = fields.length > 36 ? Double.parseDouble(fields[35]) : -1;
        AranarthUtils.getPlayer(uuid).setConquestDisbandCooldownEnd(conquestDisbandCooldownEnd);
        AranarthUtils.getPlayer(uuid).setSurvivalEnderChest(survivalEnderChest);
        AranarthUtils.getPlayer(uuid).setSurvivalHealth(survivalHealth);
        AranarthUtils.getPlayer(uuid).setSurvivalFoodLevel(survivalFoodLevel);
        AranarthUtils.getPlayer(uuid).setSurvivalSaturation(survivalSaturation);
        AranarthUtils.getPlayer(uuid).setSurvivalExpLevel(survivalExpLevel);
        AranarthUtils.getPlayer(uuid).setSurvivalExpProgress(survivalExpProgress);
        AranarthUtils.getPlayer(uuid).setBarbarian(isBarbarian);
        AranarthUtils.getPlayer(uuid).setBarbarianCooldownEnd(barbarianCooldownEnd);
        AranarthUtils.getPlayer(uuid).setPermanentSaintRank(permanentSaintRank);
        AranarthUtils.getPlayer(uuid).setSurvivalEffects(survivalEffects);
        AranarthUtils.getPlayer(uuid).setLifeRipDrain(lifeRipDrain);
        AranarthUtils.getPlayer(uuid).setLifeRipGain(lifeRipGain);
    }

    /**
     * Loads aranarth players from MySQL raw_data. Falls back gracefully if empty.
     */
    public static void loadAranarthPlayersFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> rawRows = db.loadAllAranarthPlayersRaw();
        if (rawRows.isEmpty()) {
            AranarthCore.getInstance().getLogger().info("No raw player data in DB, will load from file");
            loadAranarthPlayers();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading " + rawRows.size() + " players from MySQL...");
        // Loaded in one query, as Bukkit does not know the names of players who have never joined this server
        Map<UUID, String> usernames = db.loadAllPlayerUsernames();
        int failCount = 0;
        for (Map.Entry<UUID, String> entry : rawRows.entrySet()) {
            try {
                parseAndAddAranarthPlayer(entry.getValue(), usernames.getOrDefault(entry.getKey(), ""));
            } catch (Exception e) {
                failCount++;
                AranarthCore.getInstance().getLogger().warning("Failed to parse DB player row for " + entry.getKey() + ": " + e.getMessage());
            }
        }
        // If the majority of rows failed to parse, the raw_data is likely in an incompatible
        // format. Fall back to the flat file so startup isn't crippled.
        if (failCount > 0 && failCount >= rawRows.size() / 2) {
            AranarthCore.getInstance().getLogger().severe(failCount + "/" + rawRows.size()
                    + " player rows failed to parse - raw_data format is incompatible. Falling back to flat file.");
            AranarthUtils.getAranarthPlayers().clear();
            loadAranarthPlayers();
            return;
        }
        // Supplement with flat file entries for any players whose raw_data is still null
        loadFlatFilePlayersForMissing();
        AranarthCore.getInstance().getLogger().info("All aranarth players have been initialized from MySQL");
        loadAllBlacklistPresetsFromDatabase();
    }

    /**
     * Reads aranarth_players.txt and adds any player whose UUID is not already present
     * in the in-memory players map.
     */
    private static void loadFlatFilePlayersForMissing() {
        String filePath = System.getProperty("user.dir") + File.separator + "plugins"
                + File.separator + "AranarthCore" + File.separator + "aranarth_players.txt";
        File file = new File(filePath);
        if (!file.exists()) {
            return;
        }
        int recovered = 0;
        try (Scanner reader = new Scanner(file)) {
            while (reader.hasNextLine()) {
                String row = reader.nextLine();
                if (row.startsWith("#") || row.isEmpty()) {
                    continue;
                }
                String[] fields = row.split("\\|");
                if (fields.length == 0) {
                    continue;
                }
                try {
                    UUID uuid = UUID.fromString(fields[0]);
                    if (!AranarthUtils.getAranarthPlayers().containsKey(uuid)) {
                        parseAndAddAranarthPlayer(row);
                        // Immediately persist to MySQL so /baltop and future startups
                        // don't require this player to log in first.
                        if (DatabaseManager.isActive()) {
                            AranarthPlayer recoveredAp = AranarthUtils.getPlayer(uuid);
                            String recoveredUsername =
                                    Objects.nonNull(recoveredAp) && Objects.nonNull(recoveredAp.getUsername()) ? recoveredAp.getUsername() : "";
                            DatabaseManager.getInstance().saveAranarthPlayerRaw(uuid, recoveredUsername, row);
                        }
                        recovered++;
                    }
                } catch (Exception ignored) {
                    // Malformed row - skip silently as loadAranarthPlayers() already logs these
                }
            }
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[Load] Error reading flat file for missing-player recovery: " + e.getMessage());
        }
        if (recovered > 0) {
            AranarthCore.getInstance().getLogger().info("[Load] Recovered " + recovered
                    + " player(s) from flat file (raw_data was null in MySQL)");
        }
    }

    /**
     * Loads kill/death data from MySQL. Falls back to file if empty.
     */
    public static void loadKillDeathCountFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, Map<String, int[]>> all = db.loadAllKillDeathData();
        if (all.isEmpty()) {
            loadKillDeathCount();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading kill/death data from MySQL...");
        for (Map.Entry<UUID, Map<String, int[]>> entry : all.entrySet()) {
            UUID uuid = entry.getKey();
            for (Map.Entry<String, int[]> kd : entry.getValue().entrySet()) {
                AranarthUtils.addPlayerKillDeathScore(new PlayerKillDeathScore(uuid, kd.getKey(), kd.getValue()[0], kd.getValue()[1]));
            }
        }
        AranarthCore.getInstance().getLogger().info("Kill/death data initialized from MySQL");
    }

    /**
     * Loads chat game guess counts from MySQL. Falls back to file if empty.
     */
    public static void loadChatGameGuessesFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, DatabaseManager.ChatGameEntry> all = db.loadAllChatGameGuesses();
        if (all.isEmpty()) {
            loadChatGameGuesses();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading chat game guesses from MySQL...");
        for (Map.Entry<UUID, DatabaseManager.ChatGameEntry> entry : all.entrySet()) {
            for (int i = 0; i < entry.getValue().guessCount(); i++) {
                AranarthUtils.addChatGameGuess(entry.getKey());
            }
            AranarthUtils.setChatGameEarnings(entry.getKey(), entry.getValue().totalEarnings());
            if (entry.getValue().bestTime() > 0) {
                AranarthUtils.setChatGameBestTime(entry.getKey(), entry.getValue().bestTime());
            }
            if (entry.getValue().highestStreak() > 0) {
                AranarthUtils.setChatGameHighestStreak(entry.getKey(), entry.getValue().highestStreak());
            }
        }
        AranarthCore.getInstance().getLogger().info("Chat game guesses initialized from MySQL");
        ChatGameUtils.loadGlobalBestFromDatabase();
    }

    /**
     * Loads vote data from MySQL. Falls back to files if empty.
     */
    public static void loadVotesFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> histories = db.loadAllVoteHistories();
        Map<UUID, int[]> counts = db.loadAllVoteCounts();
        if (Objects.isNull(counts)) {
            // DB query failed so fall back to flat files so the server is not left with no data
            AranarthCore.getInstance().getLogger().warning("[DB] loadAllVoteCounts failed; falling back to flat files");
            loadVotes();
            loadVoteKeys();
            loadRareKeys();
            loadEpicKeys();
            loadGodlyKeys();
            return;
        }
        if (counts.isEmpty()) {
            AranarthCore.getInstance().getLogger().info("[DB] No vote rows in MySQL - starting with empty vote data");
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading vote data from MySQL - " + counts.size() + " player row(s), "
                + (Objects.nonNull(histories) ? histories.size() : 0) + " with history_json");
        // Restore individual vote history
        if (Objects.isNull(histories)) {
            AranarthCore.getInstance().getLogger().warning("[DB] loadAllVoteHistories failed; vote history will be empty this session");
        } else {
            int totalRestoredVotes = 0;
            for (Map.Entry<UUID, String> entry : histories.entrySet()) {
                UUID uuid = entry.getKey();
                try {
                    JsonArray arr = GSON.fromJson(entry.getValue(), JsonArray.class);
                    for (JsonElement el : arr) {
                        JsonObject v = el.getAsJsonObject();
                        int keyNum = v.get("keyNum").getAsInt();
                        long timestamp = v.get("timestamp").getAsLong();
                        AranarthUtils.addVote(new AranarthVote(uuid, keyNum, timestamp));
                        totalRestoredVotes++;
                    }
                } catch (Exception e) {
                    AranarthCore.getInstance().getLogger().warning("Failed to parse vote history for " + uuid + ": " + e.getMessage());
                }
            }
            AranarthCore.getInstance().getLogger().info(
                    "[VOTE] Restored " + totalRestoredVotes + " vote record(s) across " + histories.size() + " player(s) from history_json");
            // Warn about players who have a vote_count in DB but no history_json
            for (Map.Entry<UUID, int[]> entry : counts.entrySet()) {
                UUID uuid = entry.getKey();
                int dbVoteCount = entry.getValue()[0];
                if (dbVoteCount > 0 && !histories.containsKey(uuid)) {
                    AranarthCore.getInstance().getLogger().warning("[VOTE] Player " + uuid + " has vote_count=" + dbVoteCount
                            + " in DB but no history_json - their vote points will show as 0 this session!");
                }
            }
        }
        // Restore pending key counts
        int totalVote = 0, totalRare = 0, totalEpic = 0, totalGodly = 0;
        for (Map.Entry<UUID, int[]> entry : counts.entrySet()) {
            UUID uuid = entry.getKey();
            int[] vals = entry.getValue();
            if (vals[1] > 0) {
                AranarthUtils.setPendingVoteKeys(uuid, vals[1]);
                totalVote += vals[1];
            }
            if (vals[2] > 0) {
                AranarthUtils.setPendingRareKeys(uuid, vals[2]);
                totalRare += vals[2];
            }
            if (vals[3] > 0) {
                AranarthUtils.setPendingEpicKeys(uuid, vals[3]);
                totalEpic += vals[3];
            }
            if (vals[4] > 0) {
                AranarthUtils.setPendingGodlyKeys(uuid, vals[4]);
                totalGodly += vals[4];
            }
        }
        AranarthCore.getInstance().getLogger().info("Vote data initialized from MySQL - " + counts.size() + " player(s) with pending keys"
                + " (vote=" + totalVote + ", rare=" + totalRare + ", epic=" + totalEpic + ", godly=" + totalGodly + ")");
    }

    /**
     * Loads quest state (global reset timestamps) from MySQL. Falls back to file if empty.
     */
    public static void loadQuestStateFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String[]> all = db.loadAllQuestData();
        if (all.isEmpty()) {
            loadQuestState();
            return;
        }
        UUID stateKey = new UUID(0L, 0L);
        String[] stateRow = all.get(stateKey);
        if (Objects.isNull(stateRow) || Objects.isNull(stateRow[0])) {
            loadQuestState();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading quest state from MySQL...");
        try {
            JsonObject state = GSON.fromJson(stateRow[0], JsonObject.class);
            if (state.has("lastDailyReset")) {
                QuestUtils.setLastDailyReset(state.get("lastDailyReset").getAsLong());
            }
            if (state.has("lastWeeklyReset")) {
                QuestUtils.setLastWeeklyReset(state.get("lastWeeklyReset").getAsLong());
            }
            AranarthCore.getInstance().getLogger().info("Quest state initialized from MySQL");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to parse quest state from DB: " + e.getMessage());
            loadQuestState();
        }
    }

    /**
     * Loads every player's quest board from MySQL. Falls back to file if empty.
     * Boards from the quest system before #450 are skipped, so those players get a new board.
     */
    public static void loadQuestProgressFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String[]> all = db.loadAllQuestData();
        if (all.isEmpty()) {
            loadQuestProgress();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading quest progress from MySQL...");
        UUID stateKey = new UUID(0L, 0L);
        int loaded = 0;
        for (Map.Entry<UUID, String[]> entry : all.entrySet()) {
            UUID uuid = entry.getKey();
            if (uuid.equals(stateKey)) {
                continue;
            }
            PlayerQuestBoard board = QuestBoardSerializer.fromJson(entry.getValue()[1]);
            if (Objects.isNull(board)) {
                continue;
            }
            QuestUtils.setBoard(uuid, board);
            loaded++;
        }
        AranarthCore.getInstance().getLogger().info("Quest progress loaded from MySQL: " + loaded + " players");
    }

    /**
     * Loads login streak data from MySQL. Falls back to file if empty.
     */
    public static void loadLoginStreaksFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllLoginStreaks();
        if (all.isEmpty()) {
            loadLoginStreaks();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading login streaks from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID uuid = entry.getKey();
            try {
                JsonObject j = GSON.fromJson(entry.getValue(), JsonObject.class);
                int day = j.has("day") ? j.get("day").getAsInt() : 1;
                long lastClaim = j.has("lastClaim") ? j.get("lastClaim").getAsLong() : 0L;
                long lastLogin = j.has("lastLogin") ? j.get("lastLogin").getAsLong() : lastClaim;
                LoginStreakUtils.setStreakDay(uuid, day);
                LoginStreakUtils.setLastClaimEpochDay(uuid, lastClaim);
                LoginStreakUtils.setLastLoginEpochDay(uuid, lastLogin);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse login streak for " + uuid + ": " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Login streaks initialized from MySQL");
    }

    /**
     * Loads mail data from MySQL. Falls back to file if empty.
     */
    public static void loadMailFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllMailData();
        if (Objects.isNull(all)) {
            // DB query failed - fall back to flat file as best-effort. #195
            AranarthCore.getInstance().getLogger().warning("[DB] loadAllMailData failed; falling back to flat file");
            loadMail();
            return;
        }
        if (all.isEmpty()) {
            // Table is genuinely empty (e.g. everyone has cleared their mail). Do NOT fall back
            // to mail.txt - the file may contain old mail that was already read/deleted from DB,
            // and loading it would resurface it. #195
            AranarthCore.getInstance().getLogger().info("[DB] No mail rows in MySQL - starting with empty mailbox");
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading mail from MySQL...");
        HashMap<UUID, List<Mail>> mailData = new HashMap<>();
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID recipientUuid = entry.getKey();
            try {
                JsonArray arr = GSON.fromJson(entry.getValue(), JsonArray.class);
                List<Mail> list = new ArrayList<>();
                for (JsonElement el : arr) {
                    JsonObject m = el.getAsJsonObject();
                    UUID sender = UUID.fromString(m.get("sender").getAsString());
                    long timestamp = m.get("timestamp").getAsLong();
                    String message = m.get("message").getAsString();
                    list.add(new Mail(sender, recipientUuid, timestamp, message));
                }
                mailData.put(recipientUuid, list);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse mail for " + recipientUuid + ": " + e.getMessage());
            }
        }
        MailUtils.setAllMail(mailData);
        int totalMessages = mailData.values().stream().mapToInt(List::size).sum();
        AranarthCore.getInstance().getLogger().info("Mail initialized from MySQL - " + mailData.size() + " recipient(s), " + totalMessages + " message(s)");
    }

    /**
     * Loads mount data from MySQL. Falls back to file if empty.
     */
    public static void loadMountsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllMountsData();
        if (all.isEmpty()) {
            loadMounts();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading mounts from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            applyPlayerMountsJson(entry.getKey(), entry.getValue());
        }
        AranarthCore.getInstance().getLogger().info("Mounts initialized from MySQL");
    }

    /**
     * Loads punishment data from MySQL. Falls back to file if empty.
     */
    public static void loadPunishmentsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllPunishmentsData();
        if (all.isEmpty()) {
            loadPunishments();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading punishments from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID uuid = entry.getKey();
            try {
                JsonArray arr = GSON.fromJson(entry.getValue(), JsonArray.class);
                for (JsonElement el : arr) {
                    JsonObject po = el.getAsJsonObject();
                    LocalDateTime date = LocalDateTime.ofInstant(
                            Instant.ofEpochMilli(po.get("date").getAsLong()),
                            ZoneId.systemDefault());
                    String type = po.get("type").getAsString();
                    String reason = po.get("reason").getAsString();
                    UUID appliedBy = po.get("appliedBy").getAsString().equals("CONSOLE") ? null
                            : UUID.fromString(po.get("appliedBy").getAsString());
                    String category = po.has("category") ? po.get("category").getAsString() : null;
                    AranarthUtils.addPunishment(uuid, new Punishment(uuid, date, type, reason, appliedBy, category), true);
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse punishments for " + uuid + ": " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Punishments initialized from MySQL");
    }

    /**
     * Loads server boosts from MySQL. Falls back to file if empty.
     */
    public static void loadBoostsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        String json = db.loadBoosts();
        if (Objects.isNull(json) || json.isEmpty()) {
            AranarthCore.getInstance().getLogger().info("Loading boosts from MySQL... DB returned empty, falling back to file");
            loadBoosts();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading boosts from MySQL... raw=" + json);
        try {
            JsonArray arr = GSON.fromJson(json, JsonArray.class);
            int loaded = 0;
            for (JsonElement el : arr) {
                JsonObject bo = el.getAsJsonObject();
                Boost boost = Boost.valueOf(bo.get("boost").getAsString());
                LocalDateTime end = LocalDateTime.ofInstant(
                        Instant.ofEpochMilli(bo.get("end").getAsLong()),
                        ZoneId.systemDefault());
                if (end.isBefore(LocalDateTime.now())) {
                    AranarthCore.getInstance().getLogger().info("Skipping expired boost on load: " + boost.name() + " (expired=" + end + ")");
                    continue;
                }
                AranarthUtils.addServerBoost(boost, end, null, false);
                loaded++;
            }
            AranarthCore.getInstance().getLogger().info("Boosts initialized from MySQL: " + loaded + " active");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to parse boosts from DB: " + e.getMessage());
            loadBoosts();
        }
    }

    /**
     * Loads homepads from MySQL. Falls back to file if empty.
     */
    public static void loadHomepadsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        String json = db.loadHomepads();
        if (Objects.isNull(json) || json.isEmpty()) {
            loadHomepads();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading homepads from MySQL...");
        try {
            JsonArray arr = GSON.fromJson(json, JsonArray.class);
            for (JsonElement el : arr) {
                JsonObject h = el.getAsJsonObject();
                String homeName = h.get("name").getAsString();
                String worldName = h.get("worldName").getAsString();
                double x = h.get("x").getAsDouble();
                double y = h.get("y").getAsDouble();
                double z = h.get("z").getAsDouble();
                float yaw = h.get("yaw").getAsFloat();
                float pitch = h.get("pitch").getAsFloat();
                Material icon = Material.valueOf(h.get("icon").getAsString());
                Location location = new Location(Bukkit.getWorld(toBukkitWorldName(worldName)), x, y, z, yaw, pitch);
                String effectiveName = (Objects.isNull(homeName) || homeName.equals("NEW")) ? "NEW" : homeName;
                AranarthUtils.getHomepads().add(new Home(effectiveName, location, icon, worldName));
            }
            AranarthCore.getInstance().getLogger().info("Homepads initialized from MySQL");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to parse homepads from DB: " + e.getMessage());
            loadHomepads();
        }
    }

    /**
     * Loads toggled features from MySQL. Must be called AFTER loadAranarthPlayersFromDatabase().
     * Falls back to file if empty.
     */
    public static void loadToggledFeaturesFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllPlayerToggles();
        if (all.isEmpty()) {
            loadToggledFeatures();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading toggled features from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID uuid = entry.getKey();
            AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
            if (Objects.isNull(ap)) {
                continue;
            }
            try {
                JsonObject obj = GSON.fromJson(entry.getValue(), JsonObject.class);
                if (obj.has("chat")) {
                    ap.setTogglingChat(obj.get("chat").getAsBoolean());
                }
                if (obj.has("messages")) {
                    ap.setTogglingMessages(obj.get("messages").getAsBoolean());
                }
                if (obj.has("teleport")) {
                    ap.setTogglingTp(obj.get("teleport").getAsBoolean());
                }
                if (obj.has("spawnBoost")) {
                    ap.setUsingSpawnBoost(obj.get("spawnBoost").getAsBoolean());
                }
                if (obj.has("changeClaim")) {
                    ap.setTogglingChangeClaim(obj.get("changeClaim").getAsBoolean());
                }
                if (obj.has("inventory")) {
                    ap.setTogglingInventoryAssist(obj.get("inventory").getAsBoolean());
                }
                if (obj.has("shulker")) {
                    ap.setAddingToShulker(obj.get("shulker").getAsBoolean());
                }
                if (obj.has("blacklistMethod")) {
                    ap.setBlacklistingMethod(obj.get("blacklistMethod").getAsInt());
                }
                if (obj.has("blacklistLastMethod")) {
                    ap.setLastActiveBlacklistingMethod(obj.get("blacklistLastMethod").getAsInt());
                }
                if (obj.has("compressing")) {
                    ap.setCompressingItems(obj.get("compressing").getAsBoolean());
                }
                if (obj.has("chestLock")) {
                    ap.setAutoLockingChests(obj.get("chestLock").getAsBoolean());
                }
                if (obj.has("fireType")) {
                    ap.setFireType(FireType.fromString(obj.get("fireType").getAsString()));
                } else if (obj.has("blueFireDisabled")) {
                    // Backward compat: old boolean field
                    ap.setFireType(obj.get("blueFireDisabled").getAsBoolean() ? FireType.DEFAULT : FireType.BLUE);
                }
                if (obj.has("gradientChatEnabled")) {
                    ap.setGradientChatEnabled(obj.get("gradientChatEnabled").getAsBoolean());
                }
                if (obj.has("gradientChatColors")) {
                    ap.setGradientChatColors(obj.get("gradientChatColors").getAsString());
                }
                if (obj.has("dayMessageDisabled")) {
                    ap.setDayMessageDisabled(obj.get("dayMessageDisabled").getAsBoolean());
                }
                if (obj.has("weatherMessageDisabled")) {
                    ap.setWeatherMessageDisabled(obj.get("weatherMessageDisabled").getAsBoolean());
                }
                if (obj.has("dominionMsgCompact")) {
                    ap.setDominionMsgCompact(obj.get("dominionMsgCompact").getAsBoolean());
                }
                if (obj.has("bulkSellShulker")) {
                    ap.setBulkSellShulkerEnabled(obj.get("bulkSellShulker").getAsBoolean());
                }
                if (obj.has("joinSoundVolume")) {
                    ap.setJoinSoundVolume(obj.get("joinSoundVolume").getAsInt());
                }
                if (obj.has("leaveSoundVolume")) {
                    ap.setLeaveSoundVolume(obj.get("leaveSoundVolume").getAsInt());
                }
                if (obj.has("voteSoundVolume")) {
                    ap.setVoteSoundVolume(obj.get("voteSoundVolume").getAsInt());
                }
                if (obj.has("crateSoundVolume")) {
                    ap.setCrateSoundVolume(obj.get("crateSoundVolume").getAsInt());
                }
                if (obj.has("weatherSoundVolume")) {
                    ap.setWeatherSoundVolume(obj.get("weatherSoundVolume").getAsInt());
                }
                if (obj.has("newDaySoundVolume")) {
                    ap.setNewDaySoundVolume(obj.get("newDaySoundVolume").getAsInt());
                }
                if (obj.has("newMonthSoundVolume")) {
                    ap.setNewMonthSoundVolume(obj.get("newMonthSoundVolume").getAsInt());
                }
                if (obj.has("privateMsgSoundVolume")) {
                    ap.setPrivateMsgSoundVolume(obj.get("privateMsgSoundVolume").getAsInt());
                }
                if (obj.has("teleportSoundVolume")) {
                    ap.setTeleportSoundVolume(obj.get("teleportSoundVolume").getAsInt());
                }
                if (obj.has("avatarSoundVolume")) {
                    ap.setAvatarSoundVolume(obj.get("avatarSoundVolume").getAsInt());
                }
                if (obj.has("dominionSoundVolume")) {
                    ap.setDominionSoundVolume(obj.get("dominionSoundVolume").getAsInt());
                }
                if (obj.has("aranarthiumSoundVolume")) {
                    ap.setAranarthiumSoundVolume(obj.get("aranarthiumSoundVolume").getAsInt());
                }
                if (obj.has("chatGameSoundVolume")) {
                    ap.setChatGameSoundVolume(obj.get("chatGameSoundVolume").getAsInt());
                }
                if (obj.has("chestSortSoundVolume")) {
                    ap.setChestSortSoundVolume(obj.get("chestSortSoundVolume").getAsInt());
                }
                if (obj.has("jobsSoundVolume")) {
                    ap.setJobsSoundVolume(obj.get("jobsSoundVolume").getAsInt());
                }
                if (obj.has("expStoreSoundVolume")) {
                    ap.setExpStoreSoundVolume(obj.get("expStoreSoundVolume").getAsInt());
                }
                if (obj.has("infiniteLibraryCooldownEnd")) {
                    ap.setInfiniteLibraryCooldownEnd(obj.get("infiniteLibraryCooldownEnd").getAsLong());
                }
                if (obj.has("lowHealthSoundVolume")) {
                    ap.setLowHealthSoundVolume(obj.get("lowHealthSoundVolume").getAsInt());
                }
                if (obj.has("voiceChatSoundVolume")) {
                    ap.setVoiceChatSoundVolume(obj.get("voiceChatSoundVolume").getAsInt());
                }
                if (obj.has("interactiveChat")) {
                    ap.setInteractiveChatEnabled(obj.get("interactiveChat").getAsBoolean());
                }
                if (obj.has("emojiEnabled")) {
                    ap.setEmojiEnabled(obj.get("emojiEnabled").getAsBoolean());
                }
                if (obj.has("sizeScaleEnabled")) {
                    ap.setSizeScaleEnabled(obj.get("sizeScaleEnabled").getAsBoolean());
                }
                if (obj.has("reaperDisabled")) {
                    ap.setReaperDisabled(obj.get("reaperDisabled").getAsBoolean());
                }
                if (obj.has("serverTipsDisabled")) {
                    ap.setServerTipsDisabled(obj.get("serverTipsDisabled").getAsBoolean());
                }
                if (obj.has("sitDisabled")) {
                    ap.setSitDisabled(obj.get("sitDisabled").getAsBoolean());
                }
                if (obj.has("jobsMessageDisabled")) {
                    ap.setJobsMessageDisabled(obj.get("jobsMessageDisabled").getAsBoolean());
                }
                if (obj.has("bigTreeDisabled")) {
                    ap.setBigTreeDisabled(obj.get("bigTreeDisabled").getAsBoolean());
                }
                if (obj.has("aranarthiumParticlesDisabled")) {
                    ap.setAranarthiumParticlesDisabled(obj.get("aranarthiumParticlesDisabled").getAsBoolean());
                }
                if (obj.has("disabledTrees")) {
                    ap.setEncodedDisabledTrees(obj.get("disabledTrees").getAsString());
                }
                if (obj.has("armorHidden")) {
                    ap.setArmorHidden(obj.get("armorHidden").getAsBoolean());
                }
                if (obj.has("sitCushionColor")) {
                    ap.setSitCushionColor(obj.get("sitCushionColor").getAsString());
                }
                if (obj.has("prefixStyles")) {
                    ap.setEncodedPrefixStyles(obj.get("prefixStyles").getAsString());
                }
                if (obj.has("language")) {
                    ap.setLanguage(obj.get("language").getAsString());
                }
                RandomizerUtils.readFromJson(obj, ap);
                AranarthUtils.setPlayer(uuid, ap);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse toggles for " + uuid + ": " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Toggled features initialized from MySQL");
    }

    /**
     * Builds the toggle JSON string for the given player from their current in-memory state.
     * Safe to call on the main thread; the returned string can be written to MySQL on an async thread.
     */
    public static String buildPlayerToggleJson(UUID uuid) {
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(ap)) {
            return null;
        }
        JsonObject obj = new JsonObject();
        obj.addProperty("chat", ap.isTogglingChat());
        obj.addProperty("messages", ap.isTogglingMessages());
        obj.addProperty("teleport", ap.isTogglingTp());
        obj.addProperty("spawnBoost", ap.isUsingSpawnBoost());
        obj.addProperty("changeClaim", ap.isTogglingChangeClaim());
        obj.addProperty("inventory", ap.isTogglingInventoryAssist());
        obj.addProperty("shulker", ap.isAddingToShulker());
        obj.addProperty("blacklistMethod", ap.getBlacklistingMethod());
        obj.addProperty("blacklistLastMethod", ap.getLastActiveBlacklistingMethod());
        obj.addProperty("compressing", ap.isCompressingItems());
        obj.addProperty("chestLock", ap.isAutoLockingChests());
        obj.addProperty("fireType", ap.getFireType().name());
        obj.addProperty("gradientChatEnabled", ap.isGradientChatEnabled());
        obj.addProperty("gradientChatColors", ap.getGradientChatColors());
        obj.addProperty("dayMessageDisabled", ap.isDayMessageDisabled());
        obj.addProperty("weatherMessageDisabled", ap.isWeatherMessageDisabled());
        obj.addProperty("dominionMsgCompact", ap.isDominionMsgCompact());
        obj.addProperty("bulkSellShulker", ap.isBulkSellShulkerEnabled());
        obj.addProperty("joinSoundVolume", ap.getJoinSoundVolume());
        obj.addProperty("leaveSoundVolume", ap.getLeaveSoundVolume());
        obj.addProperty("voteSoundVolume", ap.getVoteSoundVolume());
        obj.addProperty("crateSoundVolume", ap.getCrateSoundVolume());
        obj.addProperty("weatherSoundVolume", ap.getWeatherSoundVolume());
        obj.addProperty("newDaySoundVolume", ap.getNewDaySoundVolume());
        obj.addProperty("newMonthSoundVolume", ap.getNewMonthSoundVolume());
        obj.addProperty("privateMsgSoundVolume", ap.getPrivateMsgSoundVolume());
        obj.addProperty("teleportSoundVolume", ap.getTeleportSoundVolume());
        obj.addProperty("avatarSoundVolume", ap.getAvatarSoundVolume());
        obj.addProperty("dominionSoundVolume", ap.getDominionSoundVolume());
        obj.addProperty("aranarthiumSoundVolume", ap.getAranarthiumSoundVolume());
        obj.addProperty("chatGameSoundVolume", ap.getChatGameSoundVolume());
        obj.addProperty("chestSortSoundVolume", ap.getChestSortSoundVolume());
        obj.addProperty("jobsSoundVolume", ap.getJobsSoundVolume());
        obj.addProperty("expStoreSoundVolume", ap.getExpStoreSoundVolume());
        obj.addProperty("lowHealthSoundVolume", ap.getLowHealthSoundVolume());
        obj.addProperty("voiceChatSoundVolume", ap.getVoiceChatSoundVolume());
        obj.addProperty("interactiveChat", ap.isInteractiveChatEnabled());
        obj.addProperty("emojiEnabled", ap.isEmojiEnabled());
        obj.addProperty("sizeScaleEnabled", ap.isSizeScaleEnabled());
        obj.addProperty("adminMode", ap.isInAdminMode());
        obj.addProperty("architectMode", ap.isInArchitectMode());
        obj.addProperty("isBarbarian", ap.isBarbarian());
        obj.addProperty("barbarianCooldownEnd", ap.getBarbarianCooldownEnd());
        obj.addProperty("infiniteLibraryCooldownEnd", ap.getInfiniteLibraryCooldownEnd());
        obj.addProperty("reaperDisabled", ap.isReaperDisabled());
        obj.addProperty("serverTipsDisabled", ap.isServerTipsDisabled());
        obj.addProperty("sitDisabled", ap.isSitDisabled());
        obj.addProperty("jobsMessageDisabled", ap.isJobsMessageDisabled());
        obj.addProperty("bigTreeDisabled", ap.isBigTreeDisabled());
        obj.addProperty("aranarthiumParticlesDisabled", ap.isAranarthiumParticlesDisabled());
        obj.addProperty("disabledTrees", ap.getEncodedDisabledTrees());
        obj.addProperty("armorHidden", ap.isArmorHidden());
        obj.addProperty("sitCushionColor", ap.getSitCushionColor());
        obj.addProperty("prefixStyles", ap.getEncodedPrefixStyles());
        obj.addProperty("language", ap.getLanguage());
        RandomizerUtils.writeToJson(obj, ap);
        return GSON.toJson(obj);
    }

    /**
     * Loads a single player's toggle settings from MySQL and applies them to their in-memory AranarthPlayer.
     * Must be called on the main thread (brief synchronous DB read).
     */
    public static void loadPlayerTogglesFromDatabase(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(ap)) {
            return;
        }
        try {
            String json = DatabaseManager.getInstance().loadPlayerToggles(uuid);
            if (Objects.isNull(json) || json.isEmpty()) {
                return;
            }
            JsonObject obj = GSON.fromJson(json, JsonObject.class);
            if (obj.has("chat")) {
                ap.setTogglingChat(obj.get("chat").getAsBoolean());
            }
            if (obj.has("messages")) {
                ap.setTogglingMessages(obj.get("messages").getAsBoolean());
            }
            if (obj.has("teleport")) {
                ap.setTogglingTp(obj.get("teleport").getAsBoolean());
            }
            if (obj.has("spawnBoost")) {
                ap.setUsingSpawnBoost(obj.get("spawnBoost").getAsBoolean());
            }
            if (obj.has("changeClaim")) {
                ap.setTogglingChangeClaim(obj.get("changeClaim").getAsBoolean());
            }
            if (obj.has("inventory")) {
                ap.setTogglingInventoryAssist(obj.get("inventory").getAsBoolean());
            }
            if (obj.has("shulker")) {
                ap.setAddingToShulker(obj.get("shulker").getAsBoolean());
            }
            if (obj.has("blacklistMethod")) {
                ap.setBlacklistingMethod(obj.get("blacklistMethod").getAsInt());
            }
            if (obj.has("blacklistLastMethod")) {
                ap.setLastActiveBlacklistingMethod(obj.get("blacklistLastMethod").getAsInt());
            }
            if (obj.has("compressing")) {
                ap.setCompressingItems(obj.get("compressing").getAsBoolean());
            }
            if (obj.has("chestLock")) {
                ap.setAutoLockingChests(obj.get("chestLock").getAsBoolean());
            }
            if (obj.has("fireType")) {
                ap.setFireType(FireType.fromString(obj.get("fireType").getAsString()));
            } else if (obj.has("blueFireDisabled")) {
                // Backward compat: old boolean field
                ap.setFireType(obj.get("blueFireDisabled").getAsBoolean() ? FireType.DEFAULT : FireType.BLUE);
            }
            if (obj.has("gradientChatEnabled")) {
                ap.setGradientChatEnabled(obj.get("gradientChatEnabled").getAsBoolean());
            }
            if (obj.has("gradientChatColors")) {
                ap.setGradientChatColors(obj.get("gradientChatColors").getAsString());
            }
            if (obj.has("dayMessageDisabled")) {
                ap.setDayMessageDisabled(obj.get("dayMessageDisabled").getAsBoolean());
            }
            if (obj.has("weatherMessageDisabled")) {
                ap.setWeatherMessageDisabled(obj.get("weatherMessageDisabled").getAsBoolean());
            }
            if (obj.has("dominionMsgCompact")) {
                ap.setDominionMsgCompact(obj.get("dominionMsgCompact").getAsBoolean());
            }
            if (obj.has("bulkSellShulker")) {
                ap.setBulkSellShulkerEnabled(obj.get("bulkSellShulker").getAsBoolean());
            }
            if (obj.has("joinSoundVolume")) {
                ap.setJoinSoundVolume(obj.get("joinSoundVolume").getAsInt());
            }
            if (obj.has("leaveSoundVolume")) {
                ap.setLeaveSoundVolume(obj.get("leaveSoundVolume").getAsInt());
            }
            if (obj.has("voteSoundVolume")) {
                ap.setVoteSoundVolume(obj.get("voteSoundVolume").getAsInt());
            }
            if (obj.has("crateSoundVolume")) {
                ap.setCrateSoundVolume(obj.get("crateSoundVolume").getAsInt());
            }
            if (obj.has("weatherSoundVolume")) {
                ap.setWeatherSoundVolume(obj.get("weatherSoundVolume").getAsInt());
            }
            if (obj.has("newDaySoundVolume")) {
                ap.setNewDaySoundVolume(obj.get("newDaySoundVolume").getAsInt());
            }
            if (obj.has("newMonthSoundVolume")) {
                ap.setNewMonthSoundVolume(obj.get("newMonthSoundVolume").getAsInt());
            }
            if (obj.has("privateMsgSoundVolume")) {
                ap.setPrivateMsgSoundVolume(obj.get("privateMsgSoundVolume").getAsInt());
            }
            if (obj.has("teleportSoundVolume")) {
                ap.setTeleportSoundVolume(obj.get("teleportSoundVolume").getAsInt());
            }
            if (obj.has("avatarSoundVolume")) {
                ap.setAvatarSoundVolume(obj.get("avatarSoundVolume").getAsInt());
            }
            if (obj.has("dominionSoundVolume")) {
                ap.setDominionSoundVolume(obj.get("dominionSoundVolume").getAsInt());
            }
            if (obj.has("aranarthiumSoundVolume")) {
                ap.setAranarthiumSoundVolume(obj.get("aranarthiumSoundVolume").getAsInt());
            }
            if (obj.has("chatGameSoundVolume")) {
                ap.setChatGameSoundVolume(obj.get("chatGameSoundVolume").getAsInt());
            }
            if (obj.has("chestSortSoundVolume")) {
                ap.setChestSortSoundVolume(obj.get("chestSortSoundVolume").getAsInt());
            }
            if (obj.has("jobsSoundVolume")) {
                ap.setJobsSoundVolume(obj.get("jobsSoundVolume").getAsInt());
            }
            if (obj.has("expStoreSoundVolume")) {
                ap.setExpStoreSoundVolume(obj.get("expStoreSoundVolume").getAsInt());
            }
            if (obj.has("lowHealthSoundVolume")) {
                ap.setLowHealthSoundVolume(obj.get("lowHealthSoundVolume").getAsInt());
            }
            if (obj.has("voiceChatSoundVolume")) {
                ap.setVoiceChatSoundVolume(obj.get("voiceChatSoundVolume").getAsInt());
            }
            if (obj.has("adminMode")) {
                ap.setInAdminMode(obj.get("adminMode").getAsBoolean());
            }
            if (obj.has("architectMode")) {
                ap.setInArchitectMode(obj.get("architectMode").getAsBoolean());
            }
            if (obj.has("interactiveChat")) {
                ap.setInteractiveChatEnabled(obj.get("interactiveChat").getAsBoolean());
            }
            if (obj.has("emojiEnabled")) {
                ap.setEmojiEnabled(obj.get("emojiEnabled").getAsBoolean());
            }
            if (obj.has("sizeScaleEnabled")) {
                ap.setSizeScaleEnabled(obj.get("sizeScaleEnabled").getAsBoolean());
            }
            if (obj.has("isBarbarian")) {
                ap.setBarbarian(obj.get("isBarbarian").getAsBoolean());
            }
            if (obj.has("barbarianCooldownEnd")) {
                ap.setBarbarianCooldownEnd(obj.get("barbarianCooldownEnd").getAsLong());
            }
            if (obj.has("infiniteLibraryCooldownEnd")) {
                ap.setInfiniteLibraryCooldownEnd(obj.get("infiniteLibraryCooldownEnd").getAsLong());
            }
            if (obj.has("reaperDisabled")) {
                ap.setReaperDisabled(obj.get("reaperDisabled").getAsBoolean());
            }
            if (obj.has("serverTipsDisabled")) {
                ap.setServerTipsDisabled(obj.get("serverTipsDisabled").getAsBoolean());
            }
            if (obj.has("sitDisabled")) {
                ap.setSitDisabled(obj.get("sitDisabled").getAsBoolean());
            }
            if (obj.has("jobsMessageDisabled")) {
                ap.setJobsMessageDisabled(obj.get("jobsMessageDisabled").getAsBoolean());
            }
            if (obj.has("bigTreeDisabled")) {
                ap.setBigTreeDisabled(obj.get("bigTreeDisabled").getAsBoolean());
            }
            if (obj.has("aranarthiumParticlesDisabled")) {
                ap.setAranarthiumParticlesDisabled(obj.get("aranarthiumParticlesDisabled").getAsBoolean());
            }
            if (obj.has("disabledTrees")) {
                ap.setEncodedDisabledTrees(obj.get("disabledTrees").getAsString());
            }
            if (obj.has("armorHidden")) {
                ap.setArmorHidden(obj.get("armorHidden").getAsBoolean());
            }
            if (obj.has("sitCushionColor")) {
                ap.setSitCushionColor(obj.get("sitCushionColor").getAsString());
            }
            if (obj.has("prefixStyles")) {
                ap.setEncodedPrefixStyles(obj.get("prefixStyles").getAsString());
            }
            if (obj.has("language")) {
                ap.setLanguage(obj.get("language").getAsString());
            }
            RandomizerUtils.readFromJson(obj, ap);
            AranarthUtils.setPlayer(uuid, ap);
            // Toggles load after the join permissions, and an Architect's permissions depend on architect mode
            Player player = Bukkit.getPlayer(uuid);
            if (Objects.nonNull(player) && ap.getArchitectRank() >= 1) {
                PermissionUtils.evaluatePlayerPermissions(player);
                AranarthUtils.removeRevokedGameMode(player);
            }
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load toggles for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Loads shop data from MySQL. Falls back to file if empty.
     */
    public static void loadShopsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllPlayerShops();
        if (all.isEmpty()) {
            loadShops();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading shops from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID uuid = entry.getKey();
            try {
                JsonArray arr = GSON.fromJson(entry.getValue(), JsonArray.class);
                for (JsonElement el : arr) {
                    ShopUtils.addShop(uuid, shopFromJson(uuid, el.getAsJsonObject(), true));
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse shops for " + uuid + ": " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Shops initialized from MySQL");
    }

    /**
     * Loads server shop data (null-UUID shops) from MySQL.
     */
    public static void loadServerShopsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        String json = db.loadServerShops();
        if (Objects.isNull(json) || json.isEmpty()) {
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading server shops from MySQL...");
        try {
            JsonArray arr = GSON.fromJson(json, JsonArray.class);
            for (JsonElement el : arr) {
                ShopUtils.addShop(null, shopFromJson(null, el.getAsJsonObject(), true));
            }
            AranarthCore.getInstance().getLogger().info("Server shops initialized from MySQL");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to parse server shops from DB: " + e.getMessage());
        }
    }

    /**
     * Loads market dynamics from MySQL and populates the in-memory MarketUtils map.
     */
    public static void loadMarketDynamicsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        List<Object[]> rows = db.loadAllMarketDynamics();
        for (Object[] row : rows) {
            String shopKey = (String) row[0];
            double defaultSellPrice = (double) row[1];
            double modifier = (double) row[2];
            double pressure = (double) row[3];
            MarketDynamics data = new MarketDynamics(shopKey, defaultSellPrice, modifier, pressure);
            // Keeps sales made since the last price tick from being treated as already applied
            MarketDynamics previous = MarketUtils.getMarketData(shopKey);
            if (Objects.nonNull(previous)) {
                data.setAppliedPressure(previous.getAppliedPressure());
            }
            MarketUtils.addMarketData(data);
        }

        // Auto-create entries for any server shop that has no market dynamics row yet,
        // and immediately persist them so addMarketSellPressure (an UPDATE) can find the row.
        List<Shop> serverShops = ShopUtils.getShops().get(null);
        if (Objects.nonNull(serverShops)) {
            for (Shop shop : serverShops) {
                if (shop.getSellPrice() <= 0) {
                    continue;
                }
                String key = MarketUtils.getShopKey(shop);
                MarketDynamics existing = MarketUtils.getMarketData(key);
                if (Objects.isNull(existing)) {
                    MarketDynamics data = new MarketDynamics(key, shop.getSellPrice(), 1.0, 0.0);
                    MarketUtils.addMarketData(data);
                    db.saveMarketDynamic(key, shop.getSellPrice(), 1.0, 0.0);
                } else {
                    // The modifier is the source of truth - the server shops blob can hold a stale
                    // sell price (e.g. written by SMP, which never runs the price tick)
                    double price = existing.getDefaultSellPrice() * existing.getCurrentPriceModifier();
                    shop.setSellPrice(Math.round(price * 100.0) / 100.0);
                }
            }
        }

        AranarthCore.getInstance().getLogger().info("Market dynamics initialized from MySQL");
    }

    /**
     * Loads trade market data from MySQL and populates the in-memory TradeMarketUtils map.
     */
    public static void loadTradeMarketDataFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        List<TradeMarketData> rows = db.loadAllTradeMarketData();
        for (TradeMarketData data : rows) {
            TradeMarketUtils.addTradeMarketData(data);
        }
    }

    /**
     * Saves all in-memory market dynamics to the database asynchronously.
     */
    public static void syncMarketDynamicsToDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<String, MarketDynamics> all = MarketUtils.getAllMarketData();
        runDbSync(() -> {
            for (Map.Entry<String, MarketDynamics> entry : all.entrySet()) {
                MarketDynamics data = entry.getValue();
                db.saveMarketDynamic(data.getShopKey(), data.getDefaultSellPrice(),
                        data.getCurrentPriceModifier(), data.getSellPressure());
            }
        });
    }

    /**
     * Loads server date from MySQL. Falls back to file if empty.
     */
    public static void loadServerDateFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        String json = db.loadServerDate();
        if (Objects.isNull(json) || json.isEmpty()) {
            loadServerDate();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading server date from MySQL...");
        try {
            JsonObject obj = GSON.fromJson(json, JsonObject.class);
            if (obj.has("day")) {
                AranarthUtils.setDay(obj.get("day").getAsInt());
            }
            if (obj.has("weekday")) {
                AranarthUtils.setWeekday(obj.get("weekday").getAsInt());
            }
            if (obj.has("month")) {
                AranarthUtils.setMonth(Month.valueOf(obj.get("month").getAsString()));
            }
            if (obj.has("year")) {
                AranarthUtils.setYear(obj.get("year").getAsInt());
            }
            if (obj.has("lastResourceWorldResetTime")) {
                AranarthUtils.setLastResourceWorldResetTime(obj.get("lastResourceWorldResetTime").getAsLong());
            }
            long worldEventStartTime = obj.has("worldEventStartTime") ? obj.get("worldEventStartTime").getAsLong() : 0L;
            AranarthUtils.setWorldEventStartTime(worldEventStartTime);
            if (obj.has("worldEventType") && worldEventStartTime > 0) {
                try {
                    WorldEvent event = WorldEvent.valueOf(obj.get("worldEventType").getAsString());
                    int intensity = obj.has("worldEventIntensity") ? obj.get("worldEventIntensity").getAsInt() : 1;
                    AranarthUtils.setActiveWorldEvent(event);
                    AranarthUtils.setActiveWorldEventIntensity(intensity);
                } catch (IllegalArgumentException ignored) {
                }
            }
            AranarthCore.getInstance().getLogger().info("Server date initialized from MySQL");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to parse server date from DB: " + e.getMessage());
            loadServerDate();
        }
    }

    /**
     * Loads locked containers from MySQL. Falls back to file if empty.
     */
    public static void loadLockedContainersFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        String json = db.loadLockedContainers();
        if (Objects.isNull(json) || json.isEmpty()) {
            loadLockedContainers();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading locked containers from MySQL...");
        try {
            JsonArray arr = GSON.fromJson(json, JsonArray.class);
            for (JsonElement el : arr) {
                JsonObject obj = el.getAsJsonObject();
                UUID owner = UUID.fromString(obj.get("owner").getAsString());
                List<UUID> trusted = new ArrayList<>();
                for (JsonElement t : obj.get("trusted").getAsJsonArray()) {
                    trusted.add(UUID.fromString(t.getAsString()));
                }
                String worldName = obj.get("worldName").getAsString();
                int x1 = obj.get("x1").getAsInt();
                int y1 = obj.get("y1").getAsInt();
                int z1 = obj.get("z1").getAsInt();
                Location loc1 = new Location(Bukkit.getWorld(worldName), x1, y1, z1);
                Location loc2 = null;
                if (obj.has("x2")) {
                    loc2 = new Location(Bukkit.getWorld(worldName), obj.get("x2").getAsInt(), obj.get("y2").getAsInt(), obj.get("z2").getAsInt());
                }
                LockedContainer lc = new LockedContainer(owner, trusted, new Location[]{loc1, loc2});
                lc.setWorldName(worldName);
                AranarthUtils.addLockedContainer(lc);
            }
            AranarthCore.getInstance().getLogger().info("Locked containers initialized from MySQL");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to parse locked containers from DB: " + e.getMessage());
            loadLockedContainers();
        }
    }

    /**
     * Parses a single pipe-delimited dominion row and registers it via DominionUtils.
     * Mirrors the while-loop body of loadDominions().
     */
    private static void parseAndAddDominionRow(String row) throws Exception {
        DominionUtils.createDominion(parseDominionRow(row, true));
    }

    /**
     * Parses a stored dominion row without registering it.
     *
     * @param resolveChunks False to skip loading the claimed chunks, for example when only the other
     * fields of an already loaded dominion are being refreshed.
     */
    private static Dominion parseDominionRow(String row, boolean resolveChunks) throws Exception {
        String[] fields = row.split("\\|");

        UUID id = null;
        if (!fields[0].isEmpty()) {
            id = UUID.fromString(fields[0]);
        }

        String name = fields[1];
        UUID leader = UUID.fromString(fields[2]);
        List<UUID> members = new ArrayList<>();
        String[] memberParts = fields[3].split("\\*\\*\\*");
        if (!memberParts[0].isEmpty()) {
            for (String member : memberParts) {
                members.add(UUID.fromString(member));
            }
        }

        List<UUID> allies = new ArrayList<>();
        String[] alliesParts = fields[4].split("\\*\\*\\*");
        if (!alliesParts[0].isEmpty()) {
            for (String ally : alliesParts) {
                allies.add(UUID.fromString(ally));
            }
        }

        List<UUID> truced = new ArrayList<>();
        String[] trucedParts = fields[5].split("\\*\\*\\*");
        if (!trucedParts[0].isEmpty()) {
            for (String truce : trucedParts) {
                truced.add(UUID.fromString(truce));
            }
        }

        List<UUID> enemies = new ArrayList<>();
        String[] enemyParts = fields[6].split("\\*\\*\\*");
        if (!enemyParts[0].isEmpty()) {
            for (String enemy : enemyParts) {
                enemies.add(UUID.fromString(enemy));
            }
        }

        String worldName = fields[7];
        // Resolve the world on the current server. Stored names use a "smp:" prefix for SMP worlds
        // so the two servers' "world" (both named "world" in Bukkit) don't collide:
        //   Survival stores its own worlds as "world", "resource", etc.  (no prefix)
        //   SMP stores its own worlds as "smp:world", "smp:world_nether", etc.
        //
        // On SMP: only resolve chunks for rows with "smp:" prefix (our own dominions).
        //   Rows without the prefix belong to Survival - treat as stubs (null world).
        //   Without this guard, Bukkit.getWorld("world") on SMP returns SMP's own overworld,
        //   making Survival's dominions appear as non-stubs. SMP's periodic saves and shutdown
        //   save then write those stale in-memory copies back to MySQL, overwriting Survival's
        //   fresh shutdown save and causing data loss (claims, reserves, members all reset).
        //
        // On Survival: "smp:*" names return null from Bukkit.getWorld() naturally (no such world),
        //   so no special handling needed.
        World world;
        if (!resolveChunks) {
            world = null;
        } else if (AranarthCore.isSmpServer()) {
            world = worldName.startsWith("smp:") ? Bukkit.getWorld(worldName.substring(4)) : null;
        } else {
            world = Bukkit.getWorld(worldName);
        }

        List<Chunk> chunks = new ArrayList<>();
        String[] claimedChunks = fields[8].split("\\*\\*\\*");
        int rawChunkCount = 0;
        for (String chunk : claimedChunks) {
            String[] coordinates = chunk.split(",");
            int cx = Integer.parseInt(coordinates[0]);
            int cz = Integer.parseInt(coordinates[1]);
            rawChunkCount++;
            if (Objects.nonNull(world)) {
                chunks.add(world.getChunkAt(cx, cz));
            }
        }

        double x = Double.parseDouble(fields[9]);
        double y = Double.parseDouble(fields[10]);
        double z = Double.parseDouble(fields[11]);
        float yaw = Float.parseFloat(fields[12]);
        float pitch = Float.parseFloat(fields[13]);
        ItemStack[] food = new ItemStack[54];
        if (!fields[14].isEmpty()) {
            food = ItemUtils.itemStackArrayFromBase64(fields[14]);
        }
        int claimableResources = Integer.parseInt(fields[15]);
        List<UUID> conquered = new ArrayList<>();
        String[] conqueredUuids = fields[16].split("_");
        for (String cuuid : conqueredUuids) {
            if (!cuuid.isEmpty()) {
                conquered.add(UUID.fromString(cuuid));
            }
        }

        double balance = Double.parseDouble(fields[17]);

        Map<UUID, DominionRank> memberRanks = new HashMap<>();
        if (fields.length > 18 && !fields[18].isEmpty()) {
            for (String entry : fields[18].split("\\*\\*\\*")) {
                String[] parts = entry.split(":");
                if (parts.length == 2) {
                    memberRanks.put(UUID.fromString(parts[0]), DominionRank.valueOf(parts[1]));
                }
            }
        }
        for (UUID memberUuid : members) {
            if (!memberRanks.containsKey(memberUuid)) {
                memberRanks.put(memberUuid, memberUuid.equals(leader) ? DominionRank.LEADER : DominionRank.CITIZEN);
            }
        }

        boolean memberPvpEnabled = fields.length > 19 && fields[19].equals("1");
        boolean mobSpawningEnabled = fields.length > 20 && fields[20].equals("1");
        boolean explosionEnabled = fields.length > 40 && fields[40].equals("1");
        long conqueredRequestTimestamp = fields.length > 21 ? Long.parseLong(fields[21]) : 0L;
        long lastConquerAttemptTimestamp = fields.length > 22 ? Long.parseLong(fields[22]) : 0L;
        long rebelRequestTimestamp = fields.length > 23 ? Long.parseLong(fields[23]) : 0L;
        long conqueredRequestDefenderLastSeen = 0L;
        if (fields.length > 24) {
            String f24 = fields[24];
            if (!f24.equals("0") && !f24.equals("1")) {
                conqueredRequestDefenderLastSeen = Long.parseLong(f24);
            }
        }
        long rebelRequestConquerorLastSeen = fields.length > 25 ? Long.parseLong(fields[25]) : 0L;
        long lastRebelAttemptTimestamp = fields.length > 26 ? Long.parseLong(fields[26]) : 0L;
        long conqueredTimestamp = fields.length > 27 ? Long.parseLong(fields[27]) : 0L;
        int boughtChunks = fields.length > 28 ? Integer.parseInt(fields[28]) : 0;
        int dominionLevel = fields.length > 29 ? Integer.parseInt(fields[29]) : 1;
        int cachedFarmlandCount = fields.length > 30 ? Integer.parseInt(fields[30]) : 0;
        int cachedLivestockCount = fields.length > 31 ? Integer.parseInt(fields[31]) : 0;
        long foundedTimestamp = fields.length > 32 ? Long.parseLong(fields[32]) : 0L;
        if (foundedTimestamp > 1_000_000_000L) {
            foundedTimestamp = 0L;
        }
        long levelDropTimestamp = fields.length > 33 ? Long.parseLong(fields[33]) : 0L;
        int boughtOutpostChunks = fields.length > 34 ? Integer.parseInt(fields[34]) : 0;
        String cachedLivestockByWorldString = fields.length > 35 ? fields[35] : "";
        boolean bendingEnabled = fields.length <= 36 || !fields[36].equals("0");
        UUID conqueredRequest = fields.length > 37 && !fields[37].isEmpty() ? UUID.fromString(fields[37]) : null;
        UUID rebelRequest = fields.length > 38 && !fields[38].isEmpty() ? UUID.fromString(fields[38]) : null;
        String mapColor = fields.length > 39 ? fields[39] : "";

        Dominion dominion = new Dominion(id, name, leader, members, memberRanks, allies, truced, enemies, worldName, chunks,
                x, y, z, yaw, pitch, food, claimableResources, conquered, null, balance);
        if (fields.length > 41 && !fields[41].isEmpty()) {
            for (String s : fields[41].split(",")) {
                try {
                    dominion.getClaimFoodYields().add(Double.parseDouble(s));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        if (fields.length > 42 && !fields[42].isEmpty()) {
            for (String s : fields[42].split(",")) {
                try {
                    dominion.getDisabledResourceCategories().add(DominionResourceCategory.valueOf(s));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        if (fields.length > 43) {
            try {
                dominion.setCrumbleNotifiedChunks(Integer.parseInt(fields[43]));
            } catch (NumberFormatException ignored) {
            }
        }
        dominion.setMemberPvpEnabled(memberPvpEnabled);
        dominion.setMobSpawningEnabled(mobSpawningEnabled);
        dominion.setExplosionEnabled(explosionEnabled);
        dominion.setConqueredRequestTimestamp(conqueredRequestTimestamp);
        dominion.setLastConquerAttemptTimestamp(lastConquerAttemptTimestamp);
        dominion.setRebelRequestTimestamp(rebelRequestTimestamp);
        dominion.setConqueredRequestDefenderLastSeen(conqueredRequestDefenderLastSeen);
        dominion.setRebelRequestConquerorLastSeen(rebelRequestConquerorLastSeen);
        dominion.setLastRebelAttemptTimestamp(lastRebelAttemptTimestamp);
        dominion.setConqueredTimestamp(conqueredTimestamp);
        dominion.setBoughtChunks(boughtChunks);
        dominion.setStoredChunkCount(rawChunkCount);
        dominion.setDominionLevel(dominionLevel);
        dominion.setCachedFarmlandCount(cachedFarmlandCount);
        dominion.setCachedLivestockCount(cachedLivestockCount);
        dominion.setFoundedTimestamp(foundedTimestamp);
        dominion.setLevelDropTimestamp(levelDropTimestamp);
        if (boughtOutpostChunks > 0) {
            double refund = OutpostUtils.calculateBuyOutpostChunksCost(0, boughtOutpostChunks, dominion);
            dominion.setBalance(dominion.getBalance() + refund);
            AranarthCore.getInstance().getLogger().info("Refunded " + boughtOutpostChunks + " legacy outpost chunks to dominion " + dominion.getName()
                    + " ($" + Math.round(refund) + ")");
        }
        dominion.setBoughtOutpostChunks(0);
        dominion.setBendingEnabled(bendingEnabled);
        dominion.setConqueredRequest(conqueredRequest);
        dominion.setRebelRequest(rebelRequest);
        dominion.setMapColor(mapColor);
        if (!cachedLivestockByWorldString.isEmpty()) {
            for (String kv : cachedLivestockByWorldString.split(";")) {
                String[] kvParts = kv.split("=", 2);
                if (kvParts.length == 2) {
                    try {
                        dominion.getCachedLivestockByWorld().put(kvParts[0], Integer.parseInt(kvParts[1]));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        DominionUtils.resizeFoodArray(dominion);
        return dominion;
    }

    /**
     * Loads dominions from MySQL. Falls back to file if empty.
     */
    public static void loadDominionsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllDominions();
        if (all.isEmpty()) {
            loadDominions();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading " + all.size() + " dominions from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            try {
                parseAndAddDominionRow(entry.getValue());
            } catch (Exception e) {
                // Log enough detail to diagnose the root cause - the raw row is
                // included so the data can be recovered manually if needed.
                String raw = entry.getValue();
                String preview = Objects.nonNull(raw) && raw.length() > 200 ? raw.substring(0, 200) + "..." : raw;
                AranarthCore.getInstance().getLogger().warning("Failed to parse DB dominion row for " + entry.getKey()
                        + ": " + e.getMessage() + " | row preview: " + preview);
            }
        }
        AranarthCore.getInstance().getLogger().info("All dominions initialized from MySQL");
    }

    /**
     * Immediately persists a single dominion to MySQL without touching other dominions.
     */
    public static void saveSingleDominionToDatabase(Dominion dominion) {
        saveSingleDominionToDatabase(dominion, null);
    }

    public static void saveSingleDominionToDatabase(Dominion dominion, Runnable afterSave) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        // A cross-server stub has no land, so saving it would blank the stored chunks and stop the row
        // from parsing. Balance changes made here reach the hosting server as a delta, which saves them.
        if (!DominionUtils.isHostedHere(dominion)) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            try {
                String row = buildDominionRow(dominion);
                DatabaseManager.getInstance().saveDominion(dominion.getId(), row);
                if (Objects.nonNull(afterSave)) {
                    afterSave.run();
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to immediately save new dominion " + dominion.getId() + ": " + e.getMessage());
            }
        });
    }

    /**
     * Loads a single dominion from MySQL by ID and registers it in memory.
     * No-op if the dominion is already in memory or not found in the database.
     */
    public static void loadSingleDominionFromDatabase(UUID dominionId) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        if (Objects.nonNull(DominionUtils.getDominionById(dominionId))) {
            return;
        }
        String raw = DatabaseManager.getInstance().loadDominion(dominionId);
        if (Objects.isNull(raw)) {
            return;
        }
        try {
            parseAndAddDominionRow(raw);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to parse dominion row for " + dominionId + ": " + e.getMessage());
        }
    }

    /**
     * Checks if the given player's dominion is in the cache, and attempts to load it from MySQL.
     */
    public static void reloadDominionForPlayer(UUID playerUuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        if (Objects.nonNull(DominionUtils.getPlayerDominion(playerUuid))) {
            return;
        }

        DatabaseManager db = DatabaseManager.getInstance();
        String uuidStr = playerUuid.toString();
        Map<UUID, String> all = db.loadAllDominions();
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            if (Objects.nonNull(DominionUtils.getDominionById(entry.getKey()))) {
                continue;
            }
            // Check only the leader and member list
            String[] fields = entry.getValue().split("\\|");
            if (fields.length < 4) {
                continue;
            }
            boolean isMember = fields[2].equals(uuidStr);
            if (!isMember) {
                for (String m : fields[3].split("\\*\\*\\*")) {
                    if (m.equals(uuidStr)) {
                        isMember = true;
                        break;
                    }
                }
            }
            if (!isMember) {
                continue;
            }
            try {
                parseAndAddDominionRow(entry.getValue());
                Dominion loaded = DominionUtils.getPlayerDominion(playerUuid);
                if (Objects.isNull(loaded)) {
                    continue;
                }

                // Load rank permissions for this dominion
                String permsData = db.loadDominionPermissionsById(loaded.getId());
                if (Objects.nonNull(permsData) && !permsData.isEmpty()) {
                    Map<DominionRank, Set<DominionPermission>> allPerms = new EnumMap<>(DominionRank.class);
                    for (String rankEntry : permsData.split(";")) {
                        String[] parts = rankEntry.split(":", 2);
                        if (parts.length == 2) {
                            try {
                                DominionRank rank = DominionRank.valueOf(parts[0]);
                                Set<DominionPermission> perms = new HashSet<>();
                                if (!parts[1].isEmpty()) {
                                    for (String permName : parts[1].split(",")) {
                                        try {
                                            perms.add(DominionPermission.fromName(permName));
                                        } catch (IllegalArgumentException ignored) {
                                        }
                                    }
                                }
                                allPerms.put(rank, perms);
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                    }
                    allPerms.put(DominionRank.LEADER, new HashSet<>(Arrays.asList(DominionPermission.values())));
                    // For ranks with no stored permissions, fall back to defaults
                    DominionPermissions defaults = DominionPermissions.createDefaults();
                    for (DominionRank rank : DominionRank.values()) {
                        if (rank == DominionRank.LEADER) {
                            continue;
                        }
                        if (!allPerms.containsKey(rank)) {
                            allPerms.put(rank, new HashSet<>(defaults.getPermissions(rank)));
                        }
                    }
                    loaded.setDominionPermissions(new DominionPermissions(allPerms));
                }

                // Load per-player permission overrides
                String playerPermsData = db.loadDominionPlayerPermsById(loaded.getId());
                if (Objects.nonNull(playerPermsData) && !playerPermsData.isEmpty()) {
                    Map<UUID, Map<DominionPermission, Boolean>> allOverrides = new HashMap<>();
                    for (String playerEntry : playerPermsData.split(";")) {
                        String[] parts = playerEntry.split(":", 2);
                        if (parts.length != 2) {
                            continue;
                        }
                        try {
                            UUID pUuid = UUID.fromString(parts[0]);
                            Map<DominionPermission, Boolean> overrides = new HashMap<>();
                            if (!parts[1].isEmpty()) {
                                for (String permEntry : parts[1].split(",")) {
                                    String[] kv = permEntry.split("=", 2);
                                    if (kv.length == 2) {
                                        try {
                                            overrides.put(DominionPermission.fromName(kv[0]), Boolean.parseBoolean(kv[1]));
                                        } catch (IllegalArgumentException ignored) {
                                        }
                                    }
                                }
                            }
                            if (!overrides.isEmpty()) {
                                allOverrides.put(pUuid, overrides);
                            }
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    loaded.setPlayerPermissionOverrides(allOverrides);
                }

                // Load region assignments
                String regionsData = db.loadDominionRegionsById(loaded.getId());
                if (Objects.nonNull(regionsData) && !regionsData.isEmpty()) {
                    applyDominionRegionsString(regionsData, loaded);
                }

                AranarthCore.getInstance().getLogger().info("Reloaded dominion '" + loaded.getName() + "' from MySQL for cross-server player " + playerUuid);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to reload dominion for player " + playerUuid + ": " + e.getMessage());
            }
            break; // A player belongs to at most one dominion
        }
    }

    /**
     * Loads dominion permissions from MySQL. Must be called after loadDominionsFromDatabase().
     * Falls back to file if empty.
     */
    public static void loadDominionPermissionsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllDominionPermissions();
        if (all.isEmpty()) {
            loadDominionPermissions();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading dominion permissions from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID dominionId = entry.getKey();
            Dominion dominion = DominionUtils.getDominionById(dominionId);
            if (Objects.isNull(dominion)) {
                continue;
            }
            try {
                Map<DominionRank, Set<DominionPermission>> allPerms = new EnumMap<>(DominionRank.class);
                if (!entry.getValue().isEmpty()) {
                    for (String rankEntry : entry.getValue().split(";")) {
                        String[] parts = rankEntry.split(":", 2);
                        if (parts.length == 2) {
                            try {
                                DominionRank rank = DominionRank.valueOf(parts[0]);
                                Set<DominionPermission> perms = new HashSet<>();
                                if (!parts[1].isEmpty()) {
                                    for (String permName : parts[1].split(",")) {
                                        try {
                                            perms.add(DominionPermission.fromName(permName));
                                        } catch (IllegalArgumentException ignored) {
                                        }
                                    }
                                }
                                allPerms.put(rank, perms);
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                    }
                }
                allPerms.put(DominionRank.LEADER, new HashSet<>(Arrays.asList(DominionPermission.values())));
                // For ranks with no stored permissions, fall back to defaults
                DominionPermissions defaults = DominionPermissions.createDefaults();
                for (DominionRank rank : DominionRank.values()) {
                    if (rank == DominionRank.LEADER) {
                        continue; // Already handled above
                    }
                    if (!allPerms.containsKey(rank)) {
                        allPerms.put(rank, new HashSet<>(defaults.getPermissions(rank)));
                    }
                }
                dominion.setDominionPermissions(new DominionPermissions(allPerms));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse dominion permissions for " + dominionId + ": " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Dominion permissions initialized from MySQL");
    }

    /**
     * Loads dominion player permission overrides from MySQL. Falls back to file if empty.
     */
    public static void loadDominionPlayerPermissionsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllDominionPlayerPerms();
        if (all.isEmpty()) {
            loadDominionPlayerPermissions();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading dominion player permissions from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID dominionId = entry.getKey();
            Dominion dominion = DominionUtils.getDominionById(dominionId);
            if (Objects.isNull(dominion)) {
                continue;
            }
            try {
                Map<UUID, Map<DominionPermission, Boolean>> allOverrides = new HashMap<>();
                if (!entry.getValue().isEmpty()) {
                    for (String playerEntry : entry.getValue().split(";")) {
                        String[] parts = playerEntry.split(":", 2);
                        if (parts.length != 2) {
                            continue;
                        }
                        UUID playerUuid;
                        try {
                            playerUuid = UUID.fromString(parts[0]);
                        } catch (IllegalArgumentException ignored) {
                            continue;
                        }
                        Map<DominionPermission, Boolean> overrides = new HashMap<>();
                        if (!parts[1].isEmpty()) {
                            for (String permEntry : parts[1].split(",")) {
                                String[] kv = permEntry.split("=", 2);
                                if (kv.length != 2) {
                                    continue;
                                }
                                try {
                                    overrides.put(DominionPermission.fromName(kv[0]), Boolean.parseBoolean(kv[1]));
                                } catch (IllegalArgumentException ignored) {
                                }
                            }
                        }
                        if (!overrides.isEmpty()) {
                            allOverrides.put(playerUuid, overrides);
                        }
                    }
                }
                dominion.setPlayerPermissionOverrides(allOverrides);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse dominion player perms for " + dominionId + ": " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Dominion player permissions initialized from MySQL");
    }

    /**
     * Loads warps from MySQL. Falls back to file if empty.
     */
    public static void loadWarpsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        String json = db.loadWarps();
        if (Objects.isNull(json) || json.isEmpty()) {
            loadWarps();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading warps from MySQL...");
        try {
            JsonArray arr = GSON.fromJson(json, JsonArray.class);
            List<Home> warps = new ArrayList<>();
            for (JsonElement el : arr) {
                JsonObject w = el.getAsJsonObject();
                String warpName = w.get("name").getAsString();
                String worldName = w.get("worldName").getAsString();
                double x = w.get("x").getAsDouble();
                double y = w.get("y").getAsDouble();
                double z = w.get("z").getAsDouble();
                float yaw = w.get("yaw").getAsFloat();
                float pitch = w.get("pitch").getAsFloat();
                Material icon = Material.valueOf(w.get("icon").getAsString());
                Location location = new Location(Bukkit.getWorld(worldName), x, y, z, yaw, pitch);
                warps.add(new Home(warpName, location, icon, worldName));
            }
            AranarthUtils.setWarps(warps);
            AranarthCore.getInstance().getLogger().info("Warps initialized from MySQL");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to parse warps from DB: " + e.getMessage());
            loadWarps();
        }
    }

    /**
     * Loads avatars and binds from MySQL. Falls back to both file methods if empty.
     */
    public static void loadAvatarsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        String json = db.loadAvatars();
        if (Objects.isNull(json) || json.isEmpty()) {
            loadAvatars();
            loadAvatarBinds();
            AvatarUtils.logWarning("MySQL had no avatars, loaded from the files instead: " + AvatarUtils.describeState());
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading avatars from MySQL...");
        try {
            JsonObject root = GSON.fromJson(json, JsonObject.class);
            for (Avatar avatar : avatarsFromJson(root.getAsJsonArray("avatars"))) {
                AvatarUtils.addAvatar(avatar);
            }
            // Restore binds
            Avatar currentAvatar = AvatarUtils.getCurrentAvatar();
            if (Objects.nonNull(currentAvatar) && root.has("binds")) {
                JsonArray bindsArr = root.getAsJsonArray("binds");
                OfflineBendingPlayer bendingPlayer =
                        BendingPlayer.getOfflineBendingPlayer(Bukkit.getOfflinePlayer(currentAvatar.getUuid()).getName());
                if (Objects.nonNull(bendingPlayer)) {
                    for (JsonElement bindEl : bindsArr) {
                        JsonObject bind = bindEl.getAsJsonObject();
                        int slot = bind.get("slot").getAsInt();
                        String ability = bind.get("ability").getAsString();
                        bendingPlayer.bindAbility(ability, slot);
                    }
                }
            }
            AranarthCore.getInstance().getLogger().info("Avatars initialized from MySQL");
            AvatarUtils.logInfo("Loaded from MySQL: " + AvatarUtils.describeState());
        } catch (Exception e) {
            AvatarUtils.logError("FAILED to parse the avatars from MySQL, falling back to the files", e);
            loadAvatars();
            loadAvatarBinds();
        }
    }

    /**
     * Loads compressible item types from MySQL. Falls back to file if empty.
     */
    public static void loadCompressibleFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllPlayerCompressible();
        if (all.isEmpty()) {
            loadCompressible();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading compressible items from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID uuid = entry.getKey();
            try {
                JsonArray arr = GSON.fromJson(entry.getValue(), JsonArray.class);
                for (JsonElement el : arr) {
                    try {
                        Material mat = Material.valueOf(el.getAsString());
                        AranarthUtils.addCompressibleItem(uuid, mat);
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse compressible for " + uuid + ": " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Compressible items initialized from MySQL");
    }

    /**
     * Loads shop locations from MySQL. Falls back to file if empty.
     */
    public static void loadShopLocationsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllPlayerShopLocations();
        if (all.isEmpty()) {
            loadShopLocations();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading shop locations from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID uuid = entry.getKey();
            try {
                JsonObject obj = GSON.fromJson(entry.getValue(), JsonObject.class);
                String worldName = obj.get("worldName").getAsString();
                double x = obj.get("x").getAsDouble();
                double y = obj.get("y").getAsDouble();
                double z = obj.get("z").getAsDouble();
                float yaw = obj.get("yaw").getAsFloat();
                float pitch = obj.get("pitch").getAsFloat();
                Location location = new Location(Bukkit.getWorld(worldName), x, y, z, yaw, pitch);
                AranarthUtils.createShopLocation(uuid, location);
                if (obj.has("centerX") && obj.has("centerZ")) {
                    AranarthUtils.addShopIslandCenter(uuid, obj.get("centerX").getAsInt(), obj.get("centerZ").getAsInt());
                }
                if (obj.has("name")) {
                    AranarthUtils.setShopName(uuid, obj.get("name").getAsString());
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse shop location for " + uuid + ": " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Shop locations initialized from MySQL");
    }

    /**
     * Loads shop collaborators from MySQL. Falls back to file if empty.
     */
    public static void loadShopCollaboratorsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllPlayerShopCollaborators();
        if (all.isEmpty()) {
            loadShopCollaborators();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading shop collaborators from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID uuid = entry.getKey();
            try {
                JsonArray arr = GSON.fromJson(entry.getValue(), JsonArray.class);
                for (JsonElement el : arr) {
                    try {
                        AranarthUtils.addShopCollaborator(uuid, UUID.fromString(el.getAsString()));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse shop collaborators for " + uuid + ": " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Shop collaborators initialized from MySQL");
    }

    /**
     * Loads sentinel data from MySQL. Must be called after players are loaded.
     * Falls back to file if empty.
     */
    public static void loadSentinelsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllPlayerSentinels();
        if (all.isEmpty()) {
            loadSentinels();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading sentinels from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID playerUuid = entry.getKey();
            AranarthPlayer ap = AranarthUtils.getPlayer(playerUuid);
            if (Objects.isNull(ap)) {
                continue;
            }
            try {
                JsonObject obj = GSON.fromJson(entry.getValue(), JsonObject.class);
                HashMap<EntityType, List<Sentinel>> sentinels = new HashMap<>();
                for (EntityType type : new EntityType[]{EntityType.HORSE, EntityType.IRON_GOLEM, EntityType.WOLF}) {
                    List<Sentinel> list = new ArrayList<>();
                    if (obj.has(type.name())) {
                        for (JsonElement el : obj.getAsJsonArray(type.name())) {
                            JsonObject s = el.getAsJsonObject();
                            UUID sentinelUuid = UUID.fromString(s.get("uuid").getAsString());
                            String worldName = s.get("worldName").getAsString();
                            int x = s.get("x").getAsInt();
                            int y = s.get("y").getAsInt();
                            int z = s.get("z").getAsInt();
                            World world = Bukkit.getWorld(worldName);
                            Location loc = new Location(world, x, y, z);
                            Sentinel sentinel = new Sentinel(sentinelUuid, type, loc);
                            sentinel.setWorldName(worldName);
                            if (s.has("serverName")) {
                                sentinel.setServerName(s.get("serverName").getAsString());
                            }
                            list.add(sentinel);
                        }
                    }
                    sentinels.put(type, list);
                }
                ap.setSentinels(sentinels);
                AranarthUtils.setPlayer(playerUuid, ap);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse sentinels for " + playerUuid + ": " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Sentinels initialized from MySQL");
    }

    /**
     * Loads gates from MySQL. Falls back to file if empty.
     */
    public static void loadGatesFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        String json = db.loadGates();
        if (Objects.isNull(json) || json.isEmpty()) {
            loadGates();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading gates from MySQL...");
        GateUtils.clearGates();
        try {
            JsonArray arr = GSON.fromJson(json, JsonArray.class);
            for (JsonElement el : arr) {
                JsonObject g = el.getAsJsonObject();
                UUID id = UUID.fromString(g.get("id").getAsString());
                UUID owner = UUID.fromString(g.get("owner").getAsString());
                Gate.GateType gateType = switch (g.get("gateType").getAsString()) {
                    case "METAL" -> Gate.GateType.METAL;
                    case "NETHER_BRICK" -> Gate.GateType.NETHER_BRICK;
                    case "WALL" -> Gate.GateType.WALL;
                    default -> Gate.GateType.WOODEN;
                };
                boolean isOpen = g.get("isOpen").getAsBoolean();
                String axisStr = g.get("axis").getAsString();
                String worldName = g.get("world").getAsString();
                World world = Bukkit.getWorld(worldName);
                if (Objects.isNull(world)) {
                    continue;
                }
                Gate.Axis axis = null;
                if ("X".equals(axisStr)) {
                    axis = Gate.Axis.X;
                } else if ("Z".equals(axisStr)) {
                    axis = Gate.Axis.Z;
                }
                Map<Location, Material> blockMaterials = new HashMap<>();
                for (JsonElement bEl : g.getAsJsonArray("blocks")) {
                    JsonObject b = bEl.getAsJsonObject();
                    Location loc = new Location(world, b.get("x").getAsInt(), b.get("y").getAsInt(), b.get("z").getAsInt());
                    Material mat = Material.matchMaterial(b.get("mat").getAsString());
                    if (Objects.isNull(mat)) {
                        mat = fallbackMaterial(gateType);
                    }
                    blockMaterials.put(loc, mat);
                }
                if (blockMaterials.isEmpty()) {
                    continue;
                }
                Location firstBlock = blockMaterials.keySet().iterator().next();
                Gate gate = new Gate(id, owner, gateType, firstBlock, blockMaterials.get(firstBlock));
                gate.setBlockMaterials(blockMaterials);
                gate.setAxis(axis);
                gate.setOpen(isOpen);
                GateUtils.addGate(gate);
            }
            AranarthCore.getInstance().getLogger().info("Gates initialized from MySQL");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to parse gates from DB: " + e.getMessage());
            loadGates();
        }
    }

    // -------------------------------------------------------------------------
    // Job Data (MySQL only - shared across servers)
    // -------------------------------------------------------------------------

    /**
     * Loads the Creative plots from MySQL.
     */
    public static void loadCreativePlotsFromDatabase() {
        Map<String, String> all = DatabaseManager.getInstance().loadAllCreativePlots();
        if (all.isEmpty()) {
            loadCreativePlots();
            return;
        }
        for (Map.Entry<String, String> entry : all.entrySet()) {
            try {
                PlotUtils.loadPlot(PlotUtils.fromJson(GSON.fromJson(entry.getValue(), JsonObject.class)));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse creative plot " + entry.getKey() + " from DB: " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info(all.size() + " creative plots initialized from MySQL");
    }

    /**
     * Loads the Creative plots from creative_plots.json, used on the test server.
     */
    public static void loadCreativePlots() {
        File file = new File(AranarthCore.getInstance().getDataFolder(), "creative_plots.json");
        if (!file.exists()) {
            return;
        }
        try {
            JsonArray array = GSON.fromJson(Files.readString(file.toPath()), JsonArray.class);
            if (Objects.isNull(array)) {
                return;
            }
            for (int i = 0; i < array.size(); i++) {
                PlotUtils.loadPlot(PlotUtils.fromJson(array.get(i).getAsJsonObject()));
            }
            AranarthCore.getInstance().getLogger().info(array.size() + " creative plots initialized from creative_plots.json");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to load creative_plots.json: " + e.getMessage());
        }
    }

    /**
     * Saves a single Creative plot immediately to MySQL, or to creative_plots.json on the test server.
     */
    public static void saveCreativePlot(CreativePlot plot) {
        if (DatabaseManager.isActive()) {
            DatabaseManager.getInstance().saveCreativePlot(plot.getKey(), GSON.toJson(PlotUtils.toJson(plot)));
        } else {
            saveCreativePlotsFile();
        }
    }

    /**
     * Deletes a single Creative plot immediately from MySQL, or from creative_plots.json on the test server.
     */
    public static void deleteCreativePlot(String plotKey) {
        if (DatabaseManager.isActive()) {
            DatabaseManager.getInstance().deleteCreativePlot(plotKey);
        } else {
            saveCreativePlotsFile();
        }
    }

    private static void saveCreativePlotsFile() {
        File folder = AranarthCore.getInstance().getDataFolder();
        if (!folder.isDirectory() && !folder.mkdirs()) {
            return;
        }
        JsonArray array = new JsonArray();
        for (CreativePlot plot : PlotUtils.getPlots()) {
            array.add(PlotUtils.toJson(plot));
        }
        try (FileWriter writer = new AtomicFileWriter(new File(folder, "creative_plots.json"))) {
            writer.write(GSON.toJson(array));
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Failed to save creative_plots.json: " + e.getMessage());
        }
    }

    /**
     * Loads outposts from MySQL. Must be called after loadDominionsFromDatabase().
     * Falls back to file if empty.
     */
    public static void loadOutpostsFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllOutposts();
        if (all.isEmpty()) {
            loadOutposts();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading outposts from MySQL...");
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            try {
                JsonObject obj = GSON.fromJson(entry.getValue(), JsonObject.class);
                loadSingleOutpostFromJson(obj);
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse outpost " + entry.getKey() + " from DB: " + e.getMessage());
            }
        }
        AranarthCore.getInstance().getLogger().info("Outposts initialized from MySQL");
    }

    /**
     * Loads defenders from MySQL. Must be called after loadDominionsFromDatabase().
     * Falls back to file if empty.
     */
    public static void loadDefendersFromDatabase() {
        DatabaseManager db = DatabaseManager.getInstance();
        Map<UUID, String> all = db.loadAllDefenders();
        if (all.isEmpty()) {
            loadDefenders();
            return;
        }
        AranarthCore.getInstance().getLogger().info("Loading defenders from MySQL...");

        record DefenderEntry(
                UUID dominionId, DefenderType type,
                String worldName, double x, double y, double z,
                DefenderMode mode,
                UUID followPlayerId,
                String guardWorld, double guardX, double guardY, double guardZ,
                UUID assignedOutpostId) {
        }

        List<DefenderEntry> entries = new ArrayList<>();
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            UUID dominionId = entry.getKey();
            try {
                JsonArray arr = GSON.fromJson(entry.getValue(), JsonArray.class);
                for (JsonElement el : arr) {
                    JsonObject d = el.getAsJsonObject();
                    DefenderType type = DefenderType.valueOf(d.get("type").getAsString());
                    String worldName = d.get("world").getAsString();
                    double x = d.get("x").getAsDouble();
                    double y = d.get("y").getAsDouble();
                    double z = d.get("z").getAsDouble();
                    DefenderMode mode = DefenderMode.PATROL;
                    try {
                        mode = DefenderMode.valueOf(d.get("mode").getAsString());
                    } catch (Exception ignored) {
                    }
                    UUID followPlayerId = null;
                    String followStr = d.has("followPlayerId") ? d.get("followPlayerId").getAsString() : "";
                    if (!followStr.isEmpty()) {
                        try {
                            followPlayerId = UUID.fromString(followStr);
                        } catch (Exception ignored) {
                        }
                    }
                    String guardWorld = d.has("guardWorld") ? d.get("guardWorld").getAsString() : "";
                    double guardX = d.has("guardX") ? d.get("guardX").getAsDouble() : 0;
                    double guardY = d.has("guardY") ? d.get("guardY").getAsDouble() : 0;
                    double guardZ = d.has("guardZ") ? d.get("guardZ").getAsDouble() : 0;
                    UUID assignedOutpostId = null;
                    String outpostStr = d.has("assignedOutpostId") ? d.get("assignedOutpostId").getAsString() : "";
                    if (!outpostStr.isEmpty()) {
                        try {
                            assignedOutpostId = UUID.fromString(outpostStr);
                        } catch (Exception ignored) {
                        }
                    }
                    entries.add(new DefenderEntry(dominionId, type, worldName, x, y, z, mode, followPlayerId,
                            guardWorld.isEmpty() ? null : guardWorld, guardX, guardY, guardZ, assignedOutpostId));
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to parse defenders for dominion " + dominionId + ": " + e.getMessage());
            }
        }

        new BukkitRunnable() {
            @Override
            public void run() {
                for (DefenderEntry entry : entries) {
                    Dominion dominion = DominionUtils.getDominionById(entry.dominionId());
                    if (Objects.isNull(dominion)) {
                        continue;
                    }
                    Location spawnLoc;
                    if (entry.mode() == DefenderMode.FOLLOW && Objects.nonNull(dominion.getDominionHome())) {
                        spawnLoc = dominion.getDominionHome();
                    } else {
                        World world = Bukkit.getWorld(entry.worldName());
                        if (Objects.isNull(world)) {
                            continue;
                        }
                        spawnLoc = new Location(world, entry.x(), entry.y(), entry.z());
                    }
                    Location guardPos = null;
                    if (Objects.nonNull(entry.guardWorld())) {
                        World gWorld = Bukkit.getWorld(entry.guardWorld());
                        if (Objects.nonNull(gWorld)) {
                            guardPos = new Location(gWorld, entry.guardX(), entry.guardY(), entry.guardZ());
                        }
                    }
                    DefenderUtils.loadAndSpawnAt(entry.dominionId(), entry.type(), spawnLoc,
                            entry.mode(), entry.followPlayerId(), guardPos, entry.assignedOutpostId());
                }
            }
        }.runTaskLater(AranarthCore.getInstance(), 1L);
        AranarthCore.getInstance().getLogger().info("Defenders scheduled to spawn from MySQL");
    }

    public static void loadJobDataForPlayer(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        String name = playerName(uuid);
        AranarthCore.getInstance().getLogger().info("[Jobs] Loading job data for " + name
                + " (thread=" + Thread.currentThread().getName() + ")");
        try {
            String json = DatabaseManager.getInstance().loadJobData(uuid);
            AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
            if (Objects.isNull(ap)) {
                AranarthCore.getInstance().getLogger().warning("[Jobs] Load skipped for " + name
                        + " - AranarthPlayer not in memory");
                return;
            }
            if (Objects.nonNull(json) && !json.isEmpty()) {
                JobData loaded = deserializeJobData(json);
                ap.setJobData(loaded);
                AranarthCore.getInstance().getLogger().info("[Jobs] Loaded for " + name
                        + " - jobs=" + loaded.getActiveJobs()
                        + " levels=" + loaded.getLevels());
            } else {
                ap.setJobData(new JobData());
                AranarthCore.getInstance().getLogger().info("[Jobs] No DB row for " + name
                        + " - initialised with empty JobData");
            }
            ap.setJobDataLoaded(true);
            AranarthUtils.setPlayer(uuid, ap);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[Jobs] Failed to load job data for " + name + ": " + e.getMessage());
        }
    }

    public static void saveJobData(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(ap)) {
            return;
        }
        if (!ap.isJobDataLoaded()) {
            AranarthCore.getInstance().getLogger().warning("[Jobs] Skipping async save for " + playerName(uuid)
                    + " - job data not yet loaded from DB (join-time async load still pending)");
            return;
        }
        String json = serializeJobData(ap.getJobData());
        String name = playerName(uuid);
        if (AranarthCore.getInstance().isEnabled()) {
            AranarthCore.getInstance().getLogger().info("[Jobs] Dispatching async save for " + name
                    + " - jobs=" + ap.getJobData().getActiveJobs());
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
                try {
                    DatabaseManager.getInstance().saveJobData(uuid, json);
                    AranarthCore.getInstance().getLogger().info("[Jobs] Async save completed for " + name);
                } catch (Exception e) {
                    AranarthCore.getInstance().getLogger().warning("[Jobs] Async save FAILED for " + name + ": " + e.getMessage());
                }
            });
        } else {
            AranarthCore.getInstance().getLogger().info("[Jobs] Saving sync (plugin disabled) for " + name
                    + " - jobs=" + ap.getJobData().getActiveJobs());
            DatabaseManager.getInstance().saveJobData(uuid, json);
        }
    }

    /**
     * Saves job data for a single player synchronously (blocking the calling thread).
     * Use this from quit events and shutdown paths to avoid racing with DatabaseManager.shutdown(),
     * which can close the connection pool before async tasks dispatched by saveJobData() execute.
     */
    public static void saveJobDataSync(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(ap)) {
            return;
        }
        if (!ap.isJobDataLoaded()) {
            AranarthCore.getInstance().getLogger().warning("[Jobs] Skipping sync save for " + playerName(uuid)
                    + " - job data not yet loaded from DB (join-time async load still pending)");
            return;
        }
        String name = playerName(uuid);
        String json = serializeJobData(ap.getJobData());
        AranarthCore.getInstance().getLogger().info("[Jobs] Saving sync for " + name
                + " - jobs=" + ap.getJobData().getActiveJobs()
                + " thread=" + Thread.currentThread().getName());
        try {
            DatabaseManager.getInstance().saveJobData(uuid, json);
            AranarthCore.getInstance().getLogger().info("[Jobs] Sync save completed for " + name);
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("[Jobs] Sync save FAILED for " + name + ": " + e.getMessage());
        }
    }

    public static void saveAllJobData() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        AranarthCore.getInstance().getLogger().info("[Jobs] saveAllJobData - " + online.size() + " online player(s)");
        for (Player player : online) {
            // saveJobData dispatches async when the plugin is enabled (periodic saves)
            // and falls back to sync when the plugin is disabled (shutdown path), avoiding
            // blocking MySQL writes on the main thread during normal operation.
            saveJobData(player.getUniqueId());
        }
    }

    /**
     * Returns a human-readable name for logging: "Name(uuid)" or just the uuid if offline.
     */
    private static String playerName(UUID uuid) {
        Player p = Bukkit.getPlayer(uuid);
        if (Objects.nonNull(p)) {
            return p.getName() + "(" + uuid + ")";
        }
        return uuid.toString();
    }

    public static String serializeJobData(JobData jobData) {
        JsonObject obj = new JsonObject();
        JsonArray activeJobs = new JsonArray();
        for (JobType job : jobData.getActiveJobs()) {
            activeJobs.add(job.name());
        }
        obj.add("activeJobs", activeJobs);
        JsonObject totalXp = new JsonObject();
        for (Map.Entry<JobType, Double> entry : jobData.getTotalXpMap().entrySet()) {
            totalXp.addProperty(entry.getKey().name(), entry.getValue());
        }
        obj.add("totalXp", totalXp);
        obj.addProperty("lastLeftAt", jobData.getLastLeftAt());
        return obj.toString();
    }

    public static JobData deserializeJobData(String json) {
        JobData jobData = new JobData();
        try {
            JsonObject obj = JOB_GSON.fromJson(json, JsonObject.class);
            if (Objects.isNull(obj)) {
                return jobData;
            }
            if (obj.has("activeJobs")) {
                List<JobType> activeJobs = new ArrayList<>();
                for (JsonElement el : obj.getAsJsonArray("activeJobs")) {
                    try {
                        activeJobs.add(JobType.valueOf(el.getAsString()));
                    } catch (Exception ignored) {
                    }
                }
                jobData.setActiveJobs(activeJobs);
            }
            if (obj.has("lastLeftAt")) {
                jobData.setLastLeftAt(obj.get("lastLeftAt").getAsLong());
            }
            if (obj.has("totalXp")) {
                // Total accumulated XP stored directly
                JsonObject xpObj = obj.getAsJsonObject("totalXp");
                for (String key : xpObj.keySet()) {
                    try {
                        JobType job = JobType.valueOf(key);
                        jobData.setTotalXp(job, xpObj.get(key).getAsDouble());
                    } catch (Exception ignored) {
                    }
                }
            } else if (obj.has("levels")) {
                // Separate level + within-level XP - migrate to totalXp
                Map<JobType, Integer> levelsMap = new HashMap<>();
                JsonObject lvlObj = obj.getAsJsonObject("levels");
                for (String key : lvlObj.keySet()) {
                    try {
                        levelsMap.put(JobType.valueOf(key), lvlObj.get(key).getAsInt());
                    } catch (Exception ignored) {
                    }
                }
                Map<JobType, Double> withinLevelXp = new HashMap<>();
                if (obj.has("xp")) {
                    JsonObject xpObj = obj.getAsJsonObject("xp");
                    for (String key : xpObj.keySet()) {
                        try {
                            withinLevelXp.put(JobType.valueOf(key), xpObj.get(key).getAsDouble());
                        } catch (Exception ignored) {
                        }
                    }
                }
                for (JobType job : jobData.getActiveJobs()) {
                    int level = levelsMap.getOrDefault(job, 1);
                    double within = withinLevelXp.getOrDefault(job, 0.0);
                    int clampedLevel = Math.max(1, Math.min(level, 10));
                    double totalXp = OLD_CUMULATIVE_XP[clampedLevel - 1] + within;
                    jobData.setTotalXp(job, totalXp);
                    AranarthCore.getInstance().getLogger().info("[Jobs] Migrated " + job.name()
                            + ": old level=" + level + " within=" + within + " → totalXp=" + totalXp);
                }
            }
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Jobs: Failed to parse job data JSON: " + e.getMessage());
        }
        return jobData;
    }

    /**
     * Saves the blacklist presets for a player asynchronously to MySQL.
     */
    public static void saveBlacklistPresetsAsync(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(ap)) {
            return;
        }

        int activeIndex = ap.getActivePresetIndex();
        JsonObject presetsJson = new JsonObject();
        List<BlacklistPreset> presets = ap.getBlacklistPresets();
        for (int i = 0; i < presets.size(); i++) {
            BlacklistPreset preset = presets.get(i);
            JsonObject p = new JsonObject();
            p.addProperty("name", preset.getName());
            String itemsBase64 = "";
            if (!preset.getItems().isEmpty()) {
                try {
                    itemsBase64 = ItemUtils.itemStackArrayToBase64(preset.getItems().toArray(new ItemStack[0]));
                } catch (Exception ex) {
                    AranarthCore.getInstance().getLogger().warning(
                            "[Blacklist] Failed to encode items for preset " + i + " of " + uuid + ": " + ex.getMessage());
                }
            }
            p.addProperty("items", itemsBase64);
            presetsJson.add(String.valueOf(i), p);
        }
        String json = presetsJson.toString();

        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                DatabaseManager.getInstance().saveBlacklistPresets(uuid, activeIndex, json));
    }

    /**
     * Loads all blacklist presets from MySQL at startup.
     */
    public static void loadAllBlacklistPresetsFromDatabase() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        Map<UUID, Object[]> rows = DatabaseManager.getInstance().loadAllBlacklistPresets();
        for (Map.Entry<UUID, Object[]> entry : rows.entrySet()) {
            UUID uuid = entry.getKey();
            AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
            if (Objects.isNull(ap)) {
                continue;
            }
            applyBlacklistPresetRow(ap, uuid, entry.getValue());
        }
        // Migrate any players who have old blacklist data but no preset row
        for (Map.Entry<UUID, AranarthPlayer> entry : AranarthUtils.getAranarthPlayers().entrySet()) {
            UUID uuid = entry.getKey();
            AranarthPlayer ap = entry.getValue();
            if (!ap.getBlacklistPresets().isEmpty()) {
                continue; // Already loaded
            }
            if (Objects.nonNull(ap.getBlacklist()) && !ap.getBlacklist().isEmpty()) {
                // Migrate to preset 0
                List<BlacklistPreset> presets = new ArrayList<>();
                presets.add(new BlacklistPreset("Default", new ArrayList<>(ap.getBlacklist())));
                ap.setBlacklistPresets(presets);
                ap.setActivePresetIndex(0);
                saveBlacklistPresetsAsync(uuid);
                AranarthCore.getInstance().getLogger().info("[Blacklist] Migrated legacy blacklist for " + uuid + " to Preset 1");
            }
        }
    }

    /**
     * Loads blacklist presets for a single player from MySQL (used on cross-server transfer).
     */
    public static void loadBlacklistPresetsForPlayer(UUID uuid) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(ap)) {
            return;
        }
        Object[] row = DatabaseManager.getInstance().loadBlacklistPresets(uuid);
        if (Objects.isNull(row)) {
            // Migrate if they have legacy data
            if (Objects.nonNull(ap.getBlacklist()) && !ap.getBlacklist().isEmpty() && ap.getBlacklistPresets().isEmpty()) {
                List<BlacklistPreset> presets = new ArrayList<>();
                presets.add(new BlacklistPreset("Default", new ArrayList<>(ap.getBlacklist())));
                ap.setBlacklistPresets(presets);
                ap.setActivePresetIndex(0);
                saveBlacklistPresetsAsync(uuid);
            }
            return;
        }
        applyBlacklistPresetRow(ap, uuid, row);
    }

    private static void applyBlacklistPresetRow(AranarthPlayer ap, UUID uuid, Object[] row) {
        int activeIndex = (int) row[0];
        String json = (String) row[1];

        List<BlacklistPreset> presets = new ArrayList<>();
        if (Objects.nonNull(json) && !json.isEmpty() && !json.equals("{}")) {
            try {
                JsonObject presetsJson = GSON.fromJson(json, JsonObject.class);
                // Find max index
                int maxIndex = -1;
                for (String key : presetsJson.keySet()) {
                    try {
                        maxIndex = Math.max(maxIndex, Integer.parseInt(key));
                    } catch (NumberFormatException ignored) {
                    }
                }
                for (int i = 0; i <= maxIndex; i++) {
                    presets.add(new BlacklistPreset("", new ArrayList<>()));
                }
                for (String key : presetsJson.keySet()) {
                    try {
                        int idx = Integer.parseInt(key);
                        JsonObject p = presetsJson.getAsJsonObject(key);
                        String name = p.has("name") ? p.get("name").getAsString() : "";
                        String itemsBase64 = p.has("items") ? p.get("items").getAsString() : "";
                        List<ItemStack> items = new ArrayList<>();
                        if (!itemsBase64.isEmpty()) {
                            ItemStack[] arr = ItemUtils.itemStackArrayFromBase64(itemsBase64);
                            items = new LinkedList<>(Arrays.asList(arr));
                        }
                        presets.set(idx, new BlacklistPreset(name, items));
                    } catch (Exception ex) {
                        AranarthCore.getInstance().getLogger().warning("[Blacklist] Failed to parse preset key for " + uuid + ": " + ex.getMessage());
                    }
                }
            } catch (Exception ex) {
                AranarthCore.getInstance().getLogger().warning("[Blacklist] Failed to parse preset JSON for " + uuid + ": " + ex.getMessage());
            }
        }
        ap.setBlacklistPresets(presets);
        ap.setActivePresetIndex(activeIndex);
    }
}
