package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.enums.PrefixStyle;
import com.aearost.aranarthcore.enums.Pronouns;
import com.aearost.aranarthcore.enums.TabGroup;
import com.aearost.aranarthcore.enums.Weather;
import com.aearost.aranarthcore.enums.WorldEvent;
import com.aearost.aranarthcore.event.listener.misc.InvisibilityListener;
import com.aearost.aranarthcore.event.listener.misc.PotionEffectListener;
import com.aearost.aranarthcore.event.player.AfkCancelByInteract;
import com.aearost.aranarthcore.items.SugarcaneBlock;
import com.aearost.aranarthcore.items.arrow.ArrowAmethyst;
import com.aearost.aranarthcore.items.arrow.ArrowDiamond;
import com.aearost.aranarthcore.items.arrow.ArrowDragon;
import com.aearost.aranarthcore.items.arrow.ArrowExplosive;
import com.aearost.aranarthcore.items.arrow.ArrowGold;
import com.aearost.aranarthcore.items.arrow.ArrowGrapple;
import com.aearost.aranarthcore.items.arrow.ArrowGust;
import com.aearost.aranarthcore.items.arrow.ArrowHoming;
import com.aearost.aranarthcore.items.arrow.ArrowIron;
import com.aearost.aranarthcore.items.arrow.ArrowLightning;
import com.aearost.aranarthcore.items.arrow.ArrowObsidian;
import com.aearost.aranarthcore.items.arrow.ArrowRooting;
import com.aearost.aranarthcore.items.arrow.ArrowShifting;
import com.aearost.aranarthcore.items.arrow.ArrowSmoke;
import com.aearost.aranarthcore.items.arrow.ArrowTether;
import com.aearost.aranarthcore.items.arrow.ArrowTide;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.network.NetworkTabManager;
import com.aearost.aranarthcore.objects.AfkLocation;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.AranarthVote;
import com.aearost.aranarthcore.objects.Avatar;
import com.aearost.aranarthcore.objects.Boost;
import com.aearost.aranarthcore.objects.ChatPrefix;
import com.aearost.aranarthcore.objects.CrateType;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.objects.LockedContainer;
import com.aearost.aranarthcore.objects.Perk;
import com.aearost.aranarthcore.objects.PlayerKillDeathScore;
import com.aearost.aranarthcore.objects.Punishment;
import com.aearost.aranarthcore.objects.Sentinel;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import com.gmail.nossr50.util.skills.SkillTools;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projectkorra.projectkorra.BendingPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.MusicInstrument;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.ban.ProfileBanList;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BannerMeta;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import static com.aearost.aranarthcore.objects.CustomKeys.ARMOR_TYPE;
import static com.aearost.aranarthcore.objects.CustomKeys.ARROW;
import static com.aearost.aranarthcore.objects.CustomKeys.ESSENCE_LEVEL;
import static com.aearost.aranarthcore.objects.CustomKeys.ESSENCE_TYPE;

/**
 * Provides a large variety of utility methods for everything related to AranarthCore.
 */
public class AranarthUtils {

    private static final int ARENA_SPAWN_RADIUS = 250;
    public static final Map<UUID, Boolean> playerInFaeBiome = new HashMap<>();
    public static final Map<UUID, Boolean> playerUnderground = new HashMap<>();
    public static final Map<UUID, Boolean> playerWasOnGround = new HashMap<>();
    public static final Map<UUID, Location> playerLastFlowerLocation = new HashMap<>();
    public static final Set<UUID> elvenCanDoubleJump = new HashSet<>();
    private static final HashMap<UUID, AranarthPlayer> players = new HashMap<>();
    private static final HashMap<Location, Integer> dragonHeads = new HashMap<>();
    private static final HashMap<UUID, BannerMeta> playerBanners = new HashMap<>();
    private static final List<UUID> mutedPlayers = new ArrayList<>();
    private static final HashMap<UUID, List<Punishment>> punishments = new HashMap<>();
    private static final List<UUID> originalPlayers = new ArrayList<>();
    private static final HashMap<Boost, LocalDateTime> serverBoosts = new HashMap<>();
    private static final Set<String> sentBoostReminders = new HashSet<>();
    private static final HashMap<UUID, List<Material>> compressibleTypes = new HashMap<>();
    private static final List<CrateType> cratesInUse = new ArrayList<>();
    private static final Set<UUID> physicallySneaking = new HashSet<>();
    private static final HashMap<UUID, Location> shopLocations = new LinkedHashMap<>();
    private static final Set<Material> VALID_TRAIL_SOIL = EnumSet.of(
            Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
            Material.PODZOL, Material.ROOTED_DIRT, Material.MUD,
            Material.MUDDY_MANGROVE_ROOTS, Material.MYCELIUM
    );
    private static final HashMap<UUID, int[]> shopIslandCenters = new HashMap<>();
    private static final Set<UUID> customTabViewers = new HashSet<>();
    private static final PrimarySkillType[][] MCMMO_CATEGORIES = {
            {PrimarySkillType.EXCAVATION, PrimarySkillType.FISHING, PrimarySkillType.HERBALISM,
                    PrimarySkillType.MINING, PrimarySkillType.WOODCUTTING},
            {PrimarySkillType.ARCHERY, PrimarySkillType.AXES, PrimarySkillType.CROSSBOWS, PrimarySkillType.MACES,
                    PrimarySkillType.SWORDS, PrimarySkillType.SPEARS, PrimarySkillType.TAMING,
                    PrimarySkillType.TRIDENTS, PrimarySkillType.UNARMED},
            {PrimarySkillType.ACROBATICS, PrimarySkillType.ALCHEMY, PrimarySkillType.REPAIR,
                    PrimarySkillType.SALVAGE, PrimarySkillType.SMELTING}
    };
    // Prefix display data for each rank, indexed from Peasant (0) to Emperor (8)
    private static final String[] RANK_BRACKET_COLORS = {"&8", "&d", "&7", "&5", "&8", "&6", "&6", "&6", "&6"};
    private static final String[] RANK_TEXT_COLORS = {"&a", "&a", "&f", "&d", "&7", "&e", "&b", "&9", "&4"};
    private static final String[] RANK_SYMBOL_COLORS = {"&#6FCF4F", "&#FF9EC7", "&#F0F0F0", "&#B05CE6", "&#8A8A8A", "&#FFE14D", "&#4DE0FF", "&#4D6BFF", "&#D11A1A"};
    private static final String RANK_SYMBOL = "❖";
    private static final String ARCHITECT_SYMBOL = "&#4CA64C&l\uD83D\uDD28&r"; // Hammer emoji
    private static final String AVATAR_SYMBOL = "&5❋&r";
    // Prefix display data for Council (Helper, Moderator, Admin) and Saint (Acolyte, Disciple, Seraph) ranks
    private static final String[] COUNCIL_NAMES = {"Helper", "Moderator", "Admin"};
    private static final String[] COUNCIL_COLORS = {"&6", "&3", "&4"};
    private static final String[] SAINT_NAMES = {"Acolyte", "Disciple", "Seraph"};
    private static final String[] SAINT_COLORS = {"&#FFE58A", "&#8AB8FF", "&#FF8A8A"};
    private static final String ROLE_BRACKET_COLOR = "&8";
    private static final HashMap<UUID, Set<UUID>> shopCollaborators = new HashMap<>();
    private static final HashMap<UUID, UUID> collaboratorShop = new HashMap<>(); // collaborator UUID - owner UUID
    private static final HashMap<UUID, UUID> pendingShopInvites = new HashMap<>(); // invitee UUID - owner UUID
    private static final HashMap<UUID, String> shopNames = new HashMap<>();
    private static final HashMap<UUID, BukkitTask> teleportingPlayers = new HashMap<>();
    // Where each player stood when their teleport countdown began, used to detect real movement
    private static final HashMap<UUID, Location> teleportAnchors = new HashMap<>();
    // How many position changes each player has made during their teleport countdown
    private static final HashMap<UUID, Integer> teleportMoveCounts = new HashMap<>();
    private static final Set<UUID> skipCountdown = new HashSet<>();
    // Travel rewards: moves larger than this (in blocks) or shortly after a teleport are not active travel
    private static final Map<UUID, Long> recentTeleports = new HashMap<>();
    private static final double MAX_TRAVEL_DISTANCE_PER_MOVE = 32.0;
    private static final long TELEPORT_TRAVEL_GRACE_MS = 1000L;
    // Worlds disabled via /ac disable - world names are not unique across the network, so each server tracks its own
    private static final Set<String> disabledWorlds = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> lastDisabledWorldMessage = new HashMap<>();
    private static final String KEY_DISABLED_WORLDS = "disabled_worlds:";
    private static final List<AranarthVote> votes = new ArrayList<>();
    private static final HashMap<UUID, List<PlayerKillDeathScore>> killDeathScores = new HashMap<>();
    private static final HashMap<UUID, Integer> chatGameGuesses = new HashMap<>();
    private static final HashMap<UUID, Double> chatGameEarnings = new HashMap<>();
    private static final HashMap<UUID, Double> chatGameBestTimes = new HashMap<>();
    private static final HashMap<UUID, Integer> chatGameHighestStreaks = new HashMap<>();
    private static final HashMap<UUID, Integer> pendingVoteKeys = new HashMap<>();
    private static final HashMap<UUID, Integer> pendingRareKeys = new HashMap<>();
    private static final HashMap<UUID, Integer> pendingEpicKeys = new HashMap<>();
    private static final HashMap<UUID, Integer> pendingGodlyKeys = new HashMap<>();
    // Players looked up in the shared DB with no row there, so NPC UUIDs etc. are not queried on every call
    private static final Map<UUID, Long> missingPlayerLookups = new ConcurrentHashMap<>();
    private static final long MISSING_PLAYER_RETRY_MS = 5L * 60 * 1000;
    private static boolean isLoadingMissingPlayers = false;
    private static final Set<String> SURVIVAL_WORLD_PREFIXES = Set.of("world", "resource", "spawn");
    private static List<Home> homes = new ArrayList<>();
    private static List<LockedContainer> lockedContainers;
    private static int day;
    private static int weekday;
    private static Month month;
    private static int year;
    private static WorldEvent activeWorldEvent = null;
    private static int activeWorldEventIntensity = 1;
    private static long worldEventStartTime = 0L; // epoch ms; -1 = ended this cycle, 0 = none
    private static long lastResourceWorldResetTime = 0L;
    private static int stormDuration;
    private static int stormDelay;
    private static boolean hasStormedInMonth;
    public static final double RAINBOW_MULTIPLIER = 1.5;
    private static int currentTime;
    private static int windPlayTimer;
    private static boolean isPlayingWindSound;
    private static int cherryParticleDelay;
    private static Weather weather;
    private static List<Home> warps = new ArrayList<>();
    private static int phantomSpawnDelay = 0;
    private static int shopIslandCounter = 0;

    /**
     * Determines if the player has played on the server before.
     *
     * @param player The player to determine.
     * @return Confirmation of whether they've played before.
     */
    public static boolean hasPlayedBefore(Player player) {
        return players.containsKey(player.getUniqueId());
    }

    /**
     * Sets the username of a player. This is used to update a player's username
     * value in the case that they changed it.
     *
     * @param player The player whose username will be changed.
     */
    public static void setUsername(Player player) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        aranarthPlayer.setUsername(player.getName());
        players.put(player.getUniqueId(), aranarthPlayer);
    }

    /**
     * Gets the AranarthPlayer corresponding to an input UUID.
     *
     * @param uuid The UUID of the player to be found.
     * @return The AranarthPlayer tied to the UUID.
     */
    public static AranarthPlayer getPlayer(UUID uuid) {
        AranarthPlayer aranarthPlayer = players.get(uuid);
        if (Objects.isNull(aranarthPlayer) && Objects.nonNull(uuid) && shouldLoadMissingPlayer(uuid)) {
            PersistenceUtils.loadMissingPlayerFromDatabase(uuid);
            aranarthPlayer = players.get(uuid);
            if (Objects.isNull(aranarthPlayer)) {
                missingPlayerLookups.put(uuid, System.currentTimeMillis());
            }
        }
        return aranarthPlayer;
    }

    /**
     * Gets the AranarthPlayer corresponding to an input UUID only if this server already has them in memory.
     *
     * @param uuid The UUID of the player to be found.
     * @return The AranarthPlayer tied to the UUID, or null if this server does not have them.
     */
    public static AranarthPlayer getLoadedPlayer(UUID uuid) {
        return players.get(uuid);
    }

    /**
     * Determines whether a player missing from memory should be looked up in the shared database.
     */
    private static boolean shouldLoadMissingPlayer(UUID uuid) {
        if (!isLoadingMissingPlayers || !DatabaseManager.isActive() || !Bukkit.isPrimaryThread()) {
            return false;
        }
        Long lastLookup = missingPlayerLookups.get(uuid);
        return Objects.isNull(lastLookup) || System.currentTimeMillis() - lastLookup >= MISSING_PLAYER_RETRY_MS;
    }

    /**
     * Allows players missing from memory to be loaded from the shared database.
     */
    public static void enableLoadingMissingPlayers() {
        isLoadingMissingPlayers = true;
    }

    /**
     * Adds or overrides a player to the players HashMap.
     *
     * @param uuid The UUID of the player to be updated.
     * @param aranarthPlayer The new AranarthPlayer to be used.
     */
    public static void setPlayer(UUID uuid, AranarthPlayer aranarthPlayer) {
        players.put(uuid, aranarthPlayer);
        missingPlayerLookups.remove(uuid);
    }

    /**
     * Returns whether the player is physically holding the sneak key, regardless of whether the
     * server-side sneak state was cancelled (e.g. by the bending restriction handler).
     * Updated at EventPriority.LOWEST in AranarthCoreBendingListener before any cancellation.
     */
    public static boolean isPhysicallySneaking(UUID uuid) {
        return physicallySneaking.contains(uuid);
    }

    public static void setPhysicallySneaking(UUID uuid, boolean sneaking) {
        if (sneaking) {
            physicallySneaking.add(uuid);
        } else {
            physicallySneaking.remove(uuid);
        }
    }

    /**
     * Adds a player to the players HashMap.
     *
     * @param uuid The UUID of the player to be added.
     * @param aranarthPlayer The new AranarthPlayer to be added.
     */
    public static void addPlayer(UUID uuid, AranarthPlayer aranarthPlayer) {
        players.put(uuid, aranarthPlayer);
        missingPlayerLookups.remove(uuid);
    }

    /**
     * Returns the names/nicknames of all players currently online across the entire network
     * (both this server and any remote servers), filtered by the given prefix.
     * Falls back to local-only when the network layer is not active (test server).
     */
    public static List<String> getNetworkPlayerNames(String prefix) {
        List<String> names = new ArrayList<>();
        String lowerPrefix = prefix.toLowerCase();

        for (Player p : Bukkit.getOnlinePlayers()) {
            String username = p.getName();
            if (lowerPrefix.isEmpty() || username.toLowerCase().startsWith(lowerPrefix)) {
                names.add(username);
            }
        }

        boolean active = NetworkManager.isActive();
        int remoteRosterSize = active ? NetworkManager.getInstance().getRemoteRoster().size() : -1;
        if (active) {
            for (NetworkPlayer np : NetworkManager.getInstance().getRemoteRoster().values()) {
                String username = np.getUsername();
                if (!username.isEmpty()
                        && (lowerPrefix.isEmpty() || username.toLowerCase().startsWith(lowerPrefix))) {
                    names.add(username);
                }
            }
        }

        return names;
    }

    /**
     * Determines if the player is one of the original players of Aranarth.
     *
     * @param uuid The player's UUID.
     * @return Confirmation whether the player is one of the original players of Aranarth.
     */
    public static boolean isOriginalPlayer(UUID uuid) {
        return originalPlayers.contains(uuid);
    }

    public static void addOriginalPlayer(UUID uuid) {
        if (!originalPlayers.contains(uuid)) {
            originalPlayers.add(uuid);
        }
    }

    public static void removeOriginalPlayer(UUID uuid) {
        originalPlayers.remove(uuid);
    }

    public static List<UUID> getOriginalPlayers() {
        return originalPlayers;
    }

    public static void setOriginalPlayers(List<UUID> uuids) {
        originalPlayers.clear();
        originalPlayers.addAll(uuids);
    }

    /**
     * Gets the stored username of a player.
     *
     * @param player The player whose username is to be found.
     * @return The username of the player.
     */
    public static String getUsername(OfflinePlayer player) {
        return getPlayer(player.getUniqueId()).getUsername();
    }

    /**
     * Gets the stored nickname of a player.
     *
     * @param player The player whose nickname is to be found.
     * @return The nickname of the player, or username if no nickname was found.
     */
    public static String getNickname(OfflinePlayer player) {
        AranarthPlayer ap = getPlayer(player.getUniqueId());
        if (Objects.nonNull(ap)) {
            String nickname = ap.getNickname();
            return (Objects.isNull(nickname) || nickname.isEmpty()) ? getUsername(player) : nickname;
        }
        // Fall back to remote roster for players on another server
        if (NetworkManager.isActive()) {
            NetworkPlayer remote = NetworkManager.getInstance().getRemotePlayer(player.getUniqueId());
            if (Objects.nonNull(remote)) {
                String nick = remote.getNickname();
                return (Objects.isNull(nick) || nick.isEmpty()) ? remote.getUsername() : ChatUtils.stripColorFormatting(nick);
            }
        }
        // Fall back to Bukkit's cached name
        String name = player.getName();
        return Objects.nonNull(name) ? name : "Unknown";
    }

    /**
     * Adds a new homepad location.
     *
     * @param location The Location that the homepad is located at.
     */
    public static void addNewHomepad(Location location) {
        homes.add(new Home("NEW", location, Material.HEAVY_WEIGHTED_PRESSURE_PLATE));
    }

    /**
     * Updates the name, location, and/or icon of an existing homepad.
     *
     * @param homeName The new name to be used for the home.
     * @param direction The Location containing the direction of the homepad to be used.
     * @param icon The Material that will be displayed for the homepad.
     */
    public static void updateHomepad(String homeName, Location direction, Material icon) {
        for (int i = 0; i < homes.size(); i++) {
            if (homes.get(i).getLocation().getBlockX() == direction.getBlockX()
                    && homes.get(i).getLocation().getBlockY() == direction.getBlockY()
                    && homes.get(i).getLocation().getBlockZ() == direction.getBlockZ()) {
                Home updatedHome = new Home(homeName, direction, icon);
                homes.set(i, updatedHome);
            }
        }
    }

    /**
     * Provides the list of homepads being used.
     *
     * @return The List of homepads.
     */
    public static List<Home> getHomepads() {
        return homes;
    }

    /**
     * Overrides the list of homepads being used.
     *
     * @param newHomes The new list of homepads.
     */
    public static void setHomepads(List<Home> newHomes) {
        homes = newHomes;
    }

    /**
     * Provides the HashMap of AranarthPlayers separated by UUID.
     *
     * @return The List of AranarthPlayers
     */
    public static HashMap<UUID, AranarthPlayer> getAranarthPlayers() {
        return players;
    }

    /**
     * Provides the homepad at the specified Location.
     *
     * @param location The location of the homepad.
     * @return The homepad at the location.
     */
    public static Home getHomepad(Location location) {
        for (Home home : homes) {
            if (locationsMatch(location, home.getLocation())) {
                return home;
            }
        }
        return null;
    }

    /**
     * Removes the homepad at the specified Location.
     *
     * @param location The location of the homepad to be removed.
     */
    public static void removeHomepad(Location location) {
        Home toRemove = null;
        for (Home home : homes) {
            if (locationsMatch(location, home.getLocation())) {
                toRemove = home;
            }
        }
        homes.remove(toRemove);
    }

    /**
     * Verifies that the two locations share the same block coordinate.
     *
     * @param location1 The first location.
     * @param location2 The second location.
     * @return Confirmation of whether the two locations are the same.
     */
    public static boolean locationsMatch(Location location1, Location location2) {
        if (Objects.nonNull(location1.getWorld()) && Objects.nonNull(location2.getWorld())) {
            return location1.getBlockX() == location2.getBlockX() && location1.getBlockY() == location2.getBlockY()
                    && location1.getBlockZ() == location2.getBlockZ()
                    && location1.getWorld().getName().equals(location2.getWorld().getName());
        } else {
            return false;
        }
    }

    /**
     * Returns the number of non-null slots in the player's main inventory (for logging).
     */
    private static int invSize(Player player) {
        int count = 0;
        for (ItemStack s : player.getInventory().getContents()) {
            if (Objects.nonNull(s)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Provides the inventory that is used in the input world.
     *
     * @param worldName The name of the world.
     * @return "arena" or "creative" for those worlds, otherwise "world" as all other worlds share the Survival inventory.
     */
    public static String getInventoryGroup(String worldName) {
        if (worldName.startsWith("arena")) {
            return "arena";
        } else if (worldName.startsWith("creative")) {
            return "creative";
        }
        return "world";
    }

    /**
     * Serializes the player's potion effects so they can be restored once they are back in Survival.
     *
     * @param player The player.
     * @return The serialized effects, or an empty string if there are none.
     */
    public static String serializePotionEffects(Player player) {
        List<String> parts = new ArrayList<>();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (effect.isInfinite()) {
                continue;
            }
            parts.add(effect.getType().getKey() + "," + effect.getDuration() + "," + effect.getAmplifier() + ","
                    + (effect.isAmbient() ? 1 : 0) + "," + (effect.hasParticles() ? 1 : 0) + "," + (effect.hasIcon() ? 1 : 0));
        }
        return String.join(";", parts);
    }

    /**
     * Replaces the player's potion effects with the serialized effects.
     *
     * @param player The player.
     * @param effects The effects serialized by serializePotionEffects().
     */
    public static void applyPotionEffects(Player player, String effects) {
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        if (Objects.isNull(effects) || effects.isEmpty()) {
            return;
        }
        for (String part : effects.split(";")) {
            String[] fields = part.split(",");
            if (fields.length < 6) {
                continue;
            }
            NamespacedKey key = NamespacedKey.fromString(fields[0]);
            PotionEffectType type = Objects.isNull(key) ? null : Registry.EFFECT.get(key);
            if (Objects.isNull(type)) {
                continue;
            }
            try {
                player.addPotionEffect(new PotionEffect(type, Integer.parseInt(fields[1]), Integer.parseInt(fields[2]),
                        fields[3].equals("1"), fields[4].equals("1"), fields[5].equals("1")));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    public static void switchInventory(Player player, String currentWorld, String destinationWorld) throws IOException {
        // The game modes set while switching must not swap in the creative inventory, as this already gives the right inventory
        boolean isSwitchStarted = CreativeSwapUtils.beginWorldSwitch(player.getUniqueId());
        try {
            switchInventoryBetweenWorlds(player, currentWorld, destinationWorld);
        } finally {
            if (isSwitchStarted) {
                CreativeSwapUtils.endWorldSwitch(player.getUniqueId());
            }
        }
    }

    private static void switchInventoryBetweenWorlds(Player player, String currentWorld, String destinationWorld) throws IOException {
        // The creative inventory held in Creative mode only stays while the player is in the Survival worlds
        if (!getInventoryGroup(destinationWorld).equals("world")) {
            CreativeSwapUtils.restoreBeforeLeaving(player);
        }
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

        String rawFrom = currentWorld;
        String rawTo = destinationWorld;

        // Include any world that should share the inventory of Survival
        if (isSmpWorld(currentWorld) || currentWorld.startsWith("resource") || currentWorld.startsWith("spawn") || currentWorld.equals("shops")) {
            currentWorld = "world";
        }
        if (isSmpWorld(destinationWorld) || destinationWorld.startsWith("resource") || destinationWorld.startsWith("spawn") ||
                destinationWorld.equals("shops")) {
            destinationWorld = "world";
        }

        boolean isSurvivalToSurvival = currentWorld.startsWith("world") && destinationWorld.startsWith("world");
        boolean isSameWorld = currentWorld.equals(destinationWorld);

        // Architects keep their game mode when teleporting within a world they can change it in
        boolean isArchitectStaying = rawFrom.equals(rawTo) && aranarthPlayer.getArchitectRank() >= 1
                && canArchitectChangeGameMode(rawTo);

        // No need to change inventory
        if (isSurvivalToSurvival || isSameWorld) {
            if (!destinationWorld.startsWith("creative")) {
                if (aranarthPlayer.getCouncilRank() != 3 && !isArchitectStaying) {
                    player.setGameMode(GameMode.SURVIVAL);
                }
                return;
            }
        } else {
            // Invisibility removes the armor from the inventory, so it must be back on before that inventory is saved
            InvisibilityListener.restoreArmorBeforeLeaving(player, currentWorld);
            // Survival effects are kept so they can be given back when the player returns
            if (currentWorld.startsWith("world")) {
                aranarthPlayer.setSurvivalEffects(serializePotionEffects(player));
            }
            // Remove potion effects when changing the world
            for (PotionEffect effect : player.getActivePotionEffects()) {
                player.removePotionEffect(effect.getType());
            }
        }

        // The 2x2 crafting grid and the cursor are not part of the inventory contents
        player.closeInventory();

        if (currentWorld.startsWith("world")) {
            aranarthPlayer.setSurvivalInventory(ItemUtils.toBase64(player.getInventory()));
            if (destinationWorld.startsWith("arena")) {
                // Capture health/food/saturation before the immediate DB write
                aranarthPlayer.setSurvivalHealth(player.getHealth());
                aranarthPlayer.setSurvivalFoodLevel(player.getFoodLevel());
                aranarthPlayer.setSurvivalSaturation(player.getSaturation());
            }
            // Immediately persist the survival snapshot to MySQL so it survives a rapid server
            // restart before the next periodic save or quit-time async write can run.
            PersistenceUtils.saveAranarthPlayerImmediately(player.getUniqueId());
            if (destinationWorld.startsWith("arena")) {
                boolean hasArena = !aranarthPlayer.getArenaInventory().isEmpty();
                if (hasArena) {
                    player.getInventory().setContents(ItemUtils.itemStackArrayFromBase64(aranarthPlayer.getArenaInventory()));
                    player.setFoodLevel(20);
                    player.setSaturation(0f);
                    fillArenaHealth(player);
                    player.setGameMode(GameMode.SURVIVAL);
                    PermissionUtils.toggleArenaBendingPermissions(player, true);
                    PermissionUtils.updateSubElements(player);
                    player.updateCommands();
                    return;
                }
                player.getInventory().clear();
                player.setFoodLevel(20);
                player.setSaturation(0f);
                fillArenaHealth(player);
                player.setGameMode(GameMode.SURVIVAL);
                PermissionUtils.toggleArenaBendingPermissions(player, true);
                PermissionUtils.updateSubElements(player);
                player.updateCommands();
                return;
            } else if (destinationWorld.startsWith("creative")) {
                boolean hasCreative = !aranarthPlayer.getCreativeInventory().isEmpty();
                if (hasCreative) {
                    player.getInventory().setContents(ItemUtils.itemStackArrayFromBase64(aranarthPlayer.getCreativeInventory()));
                } else {
                    player.getInventory().clear();
                }
                player.setGameMode(GameMode.CREATIVE);
                player.setAllowFlight(true);
                return;
            }
            player.getInventory().clear();
        } else if (currentWorld.startsWith("arena")) {
            if (destinationWorld.startsWith("world")) {
                aranarthPlayer.setArenaInventory(ItemUtils.toBase64(player.getInventory()));
                boolean hasSurvival = !aranarthPlayer.getSurvivalInventory().isEmpty();
                if (hasSurvival) {
                    player.getInventory().setContents(ItemUtils.itemStackArrayFromBase64(aranarthPlayer.getSurvivalInventory()));
                } else {
                    // survivalInventory is empty - this should not happen for a player who has
                    // previously played in survival. Skipping clear to avoid wiping items that
                    // were not properly persisted (MySQL race condition on restart). Logging so
                    // admins can investigate and use /invswap to correct if needed.
                    AranarthCore.getInstance().getLogger().warning("[Inv] survivalInventory empty for "
                            + player.getName() + " during arena->world switch - skipping clear to protect items");
                }
                player.setFoodLevel(aranarthPlayer.getSurvivalFoodLevel());
                player.setSaturation(aranarthPlayer.getSurvivalSaturation());
                restoreSurvivalHealth(player, aranarthPlayer.getSurvivalHealth());
                applyPotionEffects(player, aranarthPlayer.getSurvivalEffects());
                player.setGameMode(GameMode.SURVIVAL);
                PermissionUtils.evaluatePlayerPermissions(player);
                return;
            } else if (destinationWorld.startsWith("creative")) {
                aranarthPlayer.setArenaInventory(ItemUtils.toBase64(player.getInventory()));
                boolean hasCreative = !aranarthPlayer.getCreativeInventory().isEmpty();
                if (hasCreative) {
                    player.getInventory().setContents(ItemUtils.itemStackArrayFromBase64(aranarthPlayer.getCreativeInventory()));
                } else {
                    player.getInventory().clear();
                }
                player.setGameMode(GameMode.CREATIVE);
                player.setAllowFlight(true);
                PermissionUtils.evaluatePlayerPermissions(player);
                return;
            }
            player.getInventory().clear();
        } else if (currentWorld.startsWith("creative")) {
            if (destinationWorld.startsWith("world")) {
                aranarthPlayer.setCreativeInventory(ItemUtils.toBase64(player.getInventory()));
                boolean hasSurvival = !aranarthPlayer.getSurvivalInventory().isEmpty();
                AranarthCore.getInstance().getLogger().info("[Inv] creative→world switch for "
                        + player.getName() + ": survivalInventory "
                        + (hasSurvival ? "set (length=" + aranarthPlayer.getSurvivalInventory().length() + ")" : "EMPTY"));
                if (hasSurvival) {
                    player.getInventory().setContents(ItemUtils.itemStackArrayFromBase64(aranarthPlayer.getSurvivalInventory()));
                } else {
                    // survivalInventory is empty - this should not happen for a player who has
                    // previously played in survival. Skipping clear to avoid wiping items that
                    // were not properly persisted (MySQL race condition on restart). Logging so
                    // admins can investigate and use /invswap to correct if needed.
                    AranarthCore.getInstance().getLogger().warning("[Inv] survivalInventory empty for "
                            + player.getName() + " during creative→world switch - skipping clear to protect items");
                }
                applyPotionEffects(player, aranarthPlayer.getSurvivalEffects());
                player.setGameMode(GameMode.SURVIVAL);
                return;
            } else if (destinationWorld.startsWith("arena")) {
                aranarthPlayer.setCreativeInventory(ItemUtils.toBase64(player.getInventory()));
                boolean hasArena = !aranarthPlayer.getArenaInventory().isEmpty();
                if (hasArena) {
                    player.getInventory().setContents(ItemUtils.itemStackArrayFromBase64(aranarthPlayer.getArenaInventory()));
                    player.setFoodLevel(20);
                    player.setSaturation(0f);
                    fillArenaHealth(player);
                    player.setGameMode(GameMode.SURVIVAL);
                    PermissionUtils.toggleArenaBendingPermissions(player, true);
                    PermissionUtils.updateSubElements(player);
                    player.updateCommands();
                    return;
                }
                player.getInventory().clear();
                player.setFoodLevel(20);
                player.setSaturation(0f);
                fillArenaHealth(player);
                player.setGameMode(GameMode.SURVIVAL);
                PermissionUtils.toggleArenaBendingPermissions(player, true);
                PermissionUtils.updateSubElements(player);
                player.updateCommands();
                return;
            } else if (destinationWorld.startsWith("creative")) {
                // Both creative worlds share the same creative inventory
                return;
            }
            player.getInventory().clear();
        } else {
            AranarthCore.getInstance().getLogger().warning(
                    "[Inv] switchInventory: unrecognised currentWorld \"" + currentWorld + "\" for " + player.getName() + " - no inventory action taken");
            return;
        }
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
    }

    /**
     * Fills the player's health on entering the arena, as the arena keeps its own health bar separate from Survival.
     * It is filled again a tick later, once the maximum health from the arena armor has been applied.
     *
     * @param player The player.
     */
    private static void fillArenaHealth(Player player) {
        player.setHealth(getMaxHealth(player));
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            if (player.isOnline() && !player.isDead() && getInventoryGroup(player.getWorld().getName()).equals("arena")) {
                player.setHealth(getMaxHealth(player));
            }
        });
    }

    /**
     * Gives the player back the health they had in Survival before entering the arena. It is applied again a tick
     * later, once the maximum health from the Survival armor has been applied, but never heals damage taken since.
     *
     * @param player The player.
     * @param survivalHealth The health the player had in Survival.
     */
    private static void restoreSurvivalHealth(Player player, double survivalHealth) {
        if (survivalHealth <= 0) {
            return;
        }

        player.setHealth(Math.min(survivalHealth, getMaxHealth(player)));
        double appliedHealth = player.getHealth();
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            boolean isUntouched = player.getHealth() == appliedHealth;
            if (player.isOnline() && !player.isDead() && isUntouched && getInventoryGroup(player.getWorld().getName()).equals("world")) {
                player.setHealth(Math.min(survivalHealth, getMaxHealth(player)));
            }
        });
    }

    private static double getMaxHealth(Player player) {
        AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
        return Objects.isNull(maxHealth) ? 20.0 : maxHealth.getValue();
    }

    /**
     * Cycles through online players and verifies if they are wearing a full set of Aranarthium armor.
     */
    public static void applyArmourEffects() {
        for (AranarthPlayer aranarthPlayer : players.values()) {
            if (Objects.nonNull(aranarthPlayer.getUsername())) {
                Player player = Bukkit.getPlayer(aranarthPlayer.getUsername());
                if (Objects.nonNull(player)) {
                    ItemStack[] armor = player.getInventory().getArmorContents();
                    if (Objects.nonNull(armor[0]) && Objects.nonNull(armor[1]) && Objects.nonNull(armor[2]) && Objects.nonNull(armor[3])) {
                        verifyAndApplyAranarthiumArmourEffects(player);
                    }
                    applyAranarthiumScale(player);
                }
            }
        }
    }

    /**
     * Ensures that the given player is wearing a full set of Aranarthium Armour and applies its effects.
     *
     * @param player The player being verified.
     */
    private static void verifyAndApplyAranarthiumArmourEffects(Player player) {
        if (isWearingArmorType(player, "aquatic")) {
            BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
            boolean waterArmsBound = Objects.nonNull(bPlayer) && bPlayer.getAbilities().containsValue("WaterArms");
            if (waterArmsBound) {
                player.removePotionEffect(PotionEffectType.DOLPHINS_GRACE);
            } else {
                player.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 320, 0));
            }
            player.addPotionEffect(new PotionEffect(PotionEffectType.CONDUIT_POWER, 320, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
            boolean isRaining = AranarthUtils.getWeather() == Weather.RAIN || AranarthUtils.getWeather() == Weather.THUNDER;
            boolean isInOceanBiome = isAquaticBiome(player.getLocation().getBlock().getBiome());
            if (isRaining || player.isInWater() || isInOceanBiome) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 2));
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 1));
            }
        } else if (isWearingArmorType(player, "ardent")) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 2));
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 320, 1));
            player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
        } else if (isWearingArmorType(player, "dwarven")) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 320, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
        } else if (isWearingArmorType(player, "elven")) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 2));
            player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 320, 1));
            player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 9));
        } else if (isWearingArmorType(player, "scorched")) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 320, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 320, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
            if (player.getWorld().getName().endsWith("_nether")) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 2));
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 1));
            }
        } else if (isWearingArmorType(player, "soulbound")) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
        } else if (isWearingArmorType(player, "echo")) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
        } else if (isWearingArmorType(player, "fae")) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 0));
            Biome biome = player.getLocation().getBlock().getBiome();
            boolean isNight = player.getWorld().getTime() >= 13000 && player.getWorld().getTime() <= 23000;
            if (DateUtils.isFaeBiome(biome)) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 2));
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 1));
                if (isNight) {
                    PotionEffect existingRegen = player.getPotionEffect(PotionEffectType.REGENERATION);
                    int regenAmp = (Objects.nonNull(existingRegen)) ? existingRegen.getAmplifier() + 1 : 0;
                    regenAmp = PotionEffectListener.determineEffectAmplifierRestriction(regenAmp, PotionEffectType.REGENERATION, player);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 320, regenAmp), true);
                }
            } else if (DateUtils.isMushroomFieldsBiome(biome)) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 4));
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 2));
                if (isNight) {
                    PotionEffect existingRegen = player.getPotionEffect(PotionEffectType.REGENERATION);
                    int regenAmp = (Objects.nonNull(existingRegen)) ? existingRegen.getAmplifier() + 1 : 0;
                    regenAmp = PotionEffectListener.determineEffectAmplifierRestriction(regenAmp, PotionEffectType.REGENERATION, player);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 320, regenAmp), true);
                }
            }
        }
    }

    /**
     * Pulls nearby XP orbs towards players wearing a full set of Soulbound Aranarthium armour.
     */
    public static void applySoulboundXpMagnet() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (!isWearingArmorType(player, "soulbound")) {
                continue;
            }

            Location target = player.getLocation().add(0, 0.5, 0);
            for (Entity entity : player.getNearbyEntities(5, 5, 5)) {
                if (!(entity instanceof ExperienceOrb orb) || !orb.isValid()) {
                    continue;
                }
                double distance = orb.getLocation().distance(target);
                if (distance > 6 || distance < 1) {
                    continue;
                }
                // Prevents pulling orbs through walls
                if (!player.hasLineOfSight(orb)) {
                    continue;
                }
                orb.setVelocity(target.toVector().subtract(orb.getLocation().toVector()).normalize().multiply(0.8));
            }
        }
    }

    /**
     * Returns true if the given biome is any ocean or river biome.
     *
     * @param biome The biome to check.
     * @return Whether the biome is an ocean biome.
     */
    private static boolean isAquaticBiome(Biome biome) {
        return biome == Biome.OCEAN || biome == Biome.DEEP_OCEAN
                || biome == Biome.COLD_OCEAN || biome == Biome.DEEP_COLD_OCEAN
                || biome == Biome.FROZEN_OCEAN || biome == Biome.DEEP_FROZEN_OCEAN
                || biome == Biome.LUKEWARM_OCEAN || biome == Biome.DEEP_LUKEWARM_OCEAN
                || biome == Biome.WARM_OCEAN
                || biome == Biome.RIVER || biome == Biome.FROZEN_RIVER;
    }

    /**
     * Unequips any armour with the Curse of Binding after a death where the inventory was kept (i.e Soulbound or the arena).
     *
     * @param player The player who respawned.
     * @return Whether any armour was released.
     */
    public static boolean releaseBindingCurseArmor(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] armor = inventory.getArmorContents();
        List<ItemStack> released = new ArrayList<>();
        for (int i = 0; i < armor.length; i++) {
            ItemStack piece = armor[i];
            if (Objects.nonNull(piece) && piece.containsEnchantment(Enchantment.BINDING_CURSE)) {
                released.add(piece);
                armor[i] = null;
            }
        }
        if (released.isEmpty()) {
            return false;
        }
        inventory.setArmorContents(armor);
        for (ItemStack piece : released) {
            for (ItemStack leftover : inventory.addItem(piece).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }
        return true;
    }

    /**
     * Verifies if the input armor type is fully equipped by the player.
     *
     * @param player The player being verified.
     * @param type The armor type to be verified.
     * @return Confirmation whether the specified type is fully equipped.
     */
    public static boolean isWearingArmorType(Player player, String type) {
        ItemStack[] armor = player.getInventory().getArmorContents();
        int counter = 0;
        for (ItemStack is : player.getInventory().getArmorContents()) {
            if (Objects.isNull(is)) {
                return false;
            }

            if (is.hasItemMeta()) {
                if (is.getItemMeta().getPersistentDataContainer().has(ARMOR_TYPE, PersistentDataType.STRING)) {
                    if (is.getItemMeta().getPersistentDataContainer().get(ARMOR_TYPE, PersistentDataType.STRING).equals(type)) {
                        counter++;
                    }
                }
            }
        }
        // Ensures that all 4 pieces of armour are Dwarven
        return counter == 4;
    }

    /**
     * Applies or resets the player's scale and step height based on their Aranarthium set and size toggle.
     */
    public static void applyAranarthiumScale(Player player) {
        AranarthPlayer ap = getPlayer(player.getUniqueId());
        if (Objects.nonNull(ap) && ap.isSizeScaleEnabled() && ap.getCombatLogTime().isEmpty()) {
            if (isWearingArmorType(player, "dwarven")) {
                setPlayerScale(player, 0.75, 0.6);
                return;
            } else if (isWearingArmorType(player, "elven")) {
                setPlayerScale(player, 1.25, 1.0);
                return;
            } else if (isWearingArmorType(player, "fae")) {
                setPlayerScale(player, 0.25, 0.6);
                return;
            }
        }
        resetAranarthiumScale(player);
    }

    public static void resetAranarthiumScale(Player player) {
        setPlayerScale(player, 1.0, 0.6);
    }

    private static void setPlayerScale(Player player, double scale, double stepHeight) {
        AttributeInstance scaleAttr = player.getAttribute(Attribute.SCALE);
        if (Objects.nonNull(scaleAttr)) {
            scaleAttr.setBaseValue(scale);
        }
        AttributeInstance stepAttr = player.getAttribute(Attribute.STEP_HEIGHT);
        if (Objects.nonNull(stepAttr)) {
            stepAttr.setBaseValue(stepHeight);
        }
    }

    /**
     * Returns true if the given block is a valid spot for the Fae Aranarthium flower trail -
     * i.e. the block itself is air and sits on valid soil.
     */
    public static boolean isValidTrailSpot(Block feetBlock) {
        Block ground = feetBlock.getRelative(BlockFace.DOWN);
        return VALID_TRAIL_SOIL.contains(ground.getType()) && feetBlock.getType() == Material.AIR;
    }

    /**
     * Handles updates to the fuel source of a dragon head at a particular location.
     *
     * @param location The Location of the dragon head.
     * @param isPoweredByRedstone Whether the head is powered by redstone.
     * @return The amount of fuel that will be added to the dragon head.
     */
    public static int updateDragonHead(Location location, boolean isPoweredByRedstone) {
        int amount = 8;
        if (isPoweredByRedstone) {
            amount = amount * 2;
        }
        // If no dragon heads have been running since the server was started
        if (dragonHeads.isEmpty()) {
            dragonHeads.put(location, amount);
        } else {
            for (Location locationInMap : dragonHeads.keySet()) {
                // If the coordinate is already added
                if (location.getX() == locationInMap.getX()
                        && location.getY() == locationInMap.getY()
                        && location.getZ() == locationInMap.getZ()) {
                    Integer newAmount = dragonHeads.get(location) + amount;
                    dragonHeads.put(location, newAmount);
                } else {
                    dragonHeads.put(location, amount);
                }
            }
        }
        return amount;
    }

    /**
     * Provides the quantity of fuel that remains in the input dragon head's Location.
     *
     * @param location The Location of the dragon head.
     * @return The quantity of fuel that remains.
     */
    public static int getDragonHeadFuelAmount(Location location) {
        if (Objects.isNull(dragonHeads.get(location))) {
            return -1;
        } else {
            return dragonHeads.get(location);
        }
    }

    /**
     * Handles the decrementing of fuel in the dragon head at the input Location.
     *
     * @param location The Location of the dragon head to be decremented.
     */
    public static void decrementDragonHeadFuelAmount(Location location) {
        Integer newAmount = dragonHeads.get(location) - 1;
        dragonHeads.put(location, newAmount);
    }

    /**
     * Provides the current server day.
     *
     * @return The server day.
     */
    public static int getDay() {
        return day;
    }

    /**
     * Updates the current server day.
     *
     * @param newDay The new server day.
     */
    public static void setDay(int newDay) {
        day = newDay;
    }

    /**
     * Provides the current server weekday.
     *
     * @return The server weekday.
     */
    public static int getWeekday() {
        return weekday;
    }

    /**
     * Updates the current server weekday.
     *
     * @param newWeekday The new server weekday.
     */
    public static void setWeekday(int newWeekday) {
        weekday = newWeekday;
    }

    /**
     * Provides the current server month.
     *
     * @return The server month.
     */
    public static Month getMonth() {
        return month;
    }

    /**
     * Updates the current server month.
     *
     * @param newMonth The new server month.
     */
    public static void setMonth(Month newMonth) {
        if (newMonth != month) {
            // Ensures that each month has a new value
            hasStormedInMonth = false;
            stormDelay = 0;
            stormDuration = 0;
        }
        month = newMonth;
    }

    /**
     * Provides the current server year.
     *
     * @return The server year.
     */
    public static int getYear() {
        return year;
    }

    /**
     * Updates the current server year.
     *
     * @param newYear The new server year.
     */
    public static void setYear(int newYear) {
        year = newYear;
    }

    public static long getLastResourceWorldResetTime() {
        return lastResourceWorldResetTime;
    }

    public static void setLastResourceWorldResetTime(long time) {
        lastResourceWorldResetTime = time;
    }

    /**
     * Provides the intended duration of the current storm.
     *
     * @return The duration of the current storm.
     */
    public static int getStormDuration() {
        return stormDuration;
    }

    /**
     * Updates the value of the current storm duration.
     *
     * @param newStormDuration The new duration of the storm.
     */
    public static void setStormDuration(int newStormDuration) {
        stormDuration = newStormDuration;
    }

    /**
     * Provides the current delay between storms.
     *
     * @return The current delay between storms.
     */
    public static int getStormDelay() {
        return stormDelay;
    }

    /**
     * Updates the value of the delay between storms.
     *
     * @param newStormDelay The new delay between storms.
     */
    public static void setStormDelay(int newStormDelay) {
        stormDelay = newStormDelay;
    }

    /**
     * Provides the confirmation whether it has stormed since server startup or new month.
     *
     * @return Confirmation if it has stormed since the server startup or new month.
     */
    public static boolean getHasStormedInMonth() {
        return hasStormedInMonth;
    }

    /**
     * Updates the value of whether it has stormed in the month since the server startup or new month.
     *
     * @param newHasStormedInMonth The new confirmation whether it has stormed since the server startup or new month.
     */
    public static void setHasStormedInMonth(boolean newHasStormedInMonth) {
        hasStormedInMonth = newHasStormedInMonth;
    }

    /**
     * Provides the current timer since the last wind began.
     *
     * @return The current timer since the last wind began.
     */
    public static int getWindPlayTimer() {
        return windPlayTimer;
    }

    /**
     * Updates the current timer since the last wind began.
     *
     * @param newWindPlayTimer The new current timer since the last wind began.
     */
    public static void setWindPlayTimer(int newWindPlayTimer) {
        windPlayTimer = newWindPlayTimer;
    }

    /**
     * Provides confirmation whether the wind sound is currently playing.
     *
     * @return Confirmation whether the wind sound is currently playing.
     */
    public static boolean getIsPlayingWindSound() {
        return isPlayingWindSound;
    }

    /**
     * Updates the value of whether the wind sound is currently playing.
     *
     * @param newIsPlayingWindSound The new value of whether the wind sound is currently playing.
     */
    public static void setIsPlayingWindSound(boolean newIsPlayingWindSound) {
        isPlayingWindSound = newIsPlayingWindSound;
    }

    /**
     * Provides the current delay since the last display of cherry leaf particles.
     *
     * @return The delay since the last display of cherry leaf particles.
     */
    public static int getCherryParticleDelay() {
        return cherryParticleDelay;
    }

    /**
     * Updates the value of the current delay since the last display of cherry leaf particles.
     *
     * @param newCherryParticleDelay The new value of the delay since the last display of cherry leaf particles.
     */
    public static void setCherryParticleDelay(int newCherryParticleDelay) {
        cherryParticleDelay = newCherryParticleDelay;
    }

    /**
     * Provides the banner the player is editing.
     *
     * @param uuid The player's UUID.
     * @return The banner's meta.
     */
    public static BannerMeta getPlayerBanner(UUID uuid) {
        return playerBanners.get(uuid);
    }

    /**
     * Updates the value of the player's banner.
     *
     * @param uuid The UUID of the player.
     * @param bannerMeta The banner's meta.
     */
    public static void setPlayerBanner(UUID uuid, BannerMeta bannerMeta) {
        // If the player is done with editing the banner
        if (Objects.isNull(bannerMeta)) {
            playerBanners.remove(uuid);
            return;
        }

        playerBanners.put(uuid, bannerMeta);
    }

    /**
     * Confirms if the input item is indeed a crop.
     *
     * @param type The type of item it is.
     * @return Confirmation of whether the block is a crop or not.
     */
    public static boolean isBlockCrop(Material type) {
        return type == Material.WHEAT || type == Material.CARROTS
                || type == Material.POTATOES || type == Material.BEETROOTS
                || type == Material.NETHER_WART || type == Material.COCOA
                || type == Material.CACTUS || type == Material.SUGAR_CANE
                || type == Material.MELON || type == Material.PUMPKIN;
    }

    /**
     * Confirms if the input item can be harvested by a hoe.
     *
     * @param type The type of item it is.
     * @return Confirmation of whether the input item can be harvested by a hoe.
     */
    public static boolean isHarvestableWithHoe(Material type) {
        return isBlockCrop(type) || Tag.MINEABLE_HOE.isTagged(type);
    }

    /**
     * Confirms if the input item can be harvested by a pickaxe.
     *
     * @param type The type of item it is.
     * @return Confirmation of whether the input item can be harvested by a pickaxe.
     */
    public static boolean isHarvestableWithPickaxe(Material type) {
        return type == Material.STONE || type == Material.DEEPSLATE
                || type == Material.COBBLESTONE || type == Material.COBBLED_DEEPSLATE
                || type == Material.SANDSTONE || type == Material.RED_SANDSTONE
                || type == Material.GRANITE || type == Material.DIORITE
                || type == Material.ANDESITE || type == Material.CALCITE
                || type == Material.TUFF || type == Material.DRIPSTONE_BLOCK
                || type == Material.POINTED_DRIPSTONE || type == Material.MAGMA_BLOCK
                || type == Material.NETHERRACK || type == Material.CRIMSON_NYLIUM
                || type == Material.BASALT || type == Material.SMOOTH_BASALT
                || type == Material.END_STONE || type == Material.ANCIENT_DEBRIS
                || type == Material.AMETHYST_BLOCK || type == Material.BUDDING_AMETHYST
                || type == Material.ICE || type == Material.PACKED_ICE || type == Material.BLUE_ICE
                || type == Material.PRISMARINE_BRICKS || type == Material.PRISMARINE
                || type == Material.BONE_BLOCK || type == Material.OBSIDIAN
                || type == Material.CRYING_OBSIDIAN || type == Material.WARPED_NYLIUM
                || type == Material.BLACKSTONE || type == Material.GLOWSTONE
                || type == Material.SULFUR || type == Material.CINNABAR
                || type == Material.TERRACOTTA
                || (type.name().endsWith("_TERRACOTTA"))
                || type.name().endsWith("_ORE") || type.name().endsWith("_CORAL_BLOCK");
    }

    /**
     * Confirms if the input item can be harvested by an axe.
     *
     * @param type The type of item it is.
     * @return Confirmation of whether the input item can be harvested by an axe.
     */
    public static boolean isHarvestableWithAxe(Material type) {
        if ((type.name().endsWith("_LOG") && !type.name().endsWith("_STRIPPED_LOG")) || type.name().endsWith("_LEAVES")) {
            return true;
        } else if (type == Material.CRIMSON_STEM || type == Material.CRIMSON_HYPHAE
                || type == Material.WARPED_STEM || type == Material.WARPED_HYPHAE
                || type == Material.NETHER_WART_BLOCK || type == Material.WARPED_WART_BLOCK) {
            return true;
        }
        return false;
    }

    /**
     * Confirms if the input item can be harvested by a shovel.
     *
     * @param type The type of item it is.
     * @return Confirmation of whether the input item can be harvested by a shovel.
     */
    public static boolean isHarvestableWithShovel(Material type) {
        return type == Material.DIRT || type == Material.COARSE_DIRT || type == Material.PODZOL
                || type == Material.GRASS_BLOCK || type == Material.MYCELIUM || type == Material.ROOTED_DIRT
                || type == Material.MUD || type == Material.SAND || type == Material.RED_SAND
                || type == Material.GRAVEL || type == Material.CLAY || type == Material.SNOW_BLOCK
                || type == Material.SOUL_SAND || type == Material.SOUL_SOIL;
    }

    /**
     * Provides the current state of the weather.
     *
     * @return The current state of the weather.
     */
    public static Weather getWeather() {
        return weather;
    }

    /**
     * Updates the value of the current state of the weather.
     *
     * @param newWeather The new value of the current state of the weather.
     */
    public static void setWeather(Weather newWeather) {
        weather = newWeather;
    }

    /**
     * Provides whether the Aquinvor rainbow is currently shining, granting bonus EXP and job earnings.
     * The rainbow shines whenever the sky is clear during Aquinvor.
     *
     * @return Confirmation whether the rainbow is active.
     */
    public static boolean isRainbowActive() {
        return month == Month.AQUINVOR && weather == Weather.CLEAR;
    }

    /**
     * Provides the list of locked containers.
     *
     * @return The list of locked containers.
     */
    public static List<LockedContainer> getLockedContainers() {
        if (Objects.isNull(lockedContainers) || lockedContainers.isEmpty()) {
            return null;
        }
        return lockedContainers;
    }

    /**
     * Updates the list of locked containers.
     *
     * @param newLockedContainers The new list of locked containers.
     */
    public static void setLockedContainers(List<LockedContainer> newLockedContainers) {
        lockedContainers = newLockedContainers;
    }

    /**
     * Adds a new locked container to the list.
     *
     * @param lockedContainer The locked container to be added to the list.
     */
    public static void addLockedContainer(LockedContainer lockedContainer) {
        if (Objects.isNull(getLockedContainers()) || getLockedContainers().isEmpty()) {
            lockedContainers = new ArrayList<>();
        }
        lockedContainers.add(lockedContainer);
    }

    /**
     * Removes a container if it was a locked container in the list.
     *
     * @param locations The locations of the container being removed.
     * @return 0 if the whole container was removed, 1 if one of the container locations was removed, -1 if unsuccessful
     */
    public static int removeLockedContainer(Location[] locations) {
        if (Objects.isNull(lockedContainers) || lockedContainers.isEmpty()) {
            return -1;
        }

        boolean isLockedContainer = false;
        boolean isDoubleContainer = false;
        int i = 0;

        while (i < lockedContainers.size()) {
            Location loc1 = lockedContainers.get(i).getLocations()[0];
            Location loc2 = lockedContainers.get(i).getLocations()[1];
            isDoubleContainer = Objects.nonNull(loc1) && Objects.nonNull(loc2);

            if (isDoubleContainer) {
                // If the whole container is being removed
                if (Objects.nonNull(locations[1])) {
                    if (isSameLocation(loc1, locations[0]) && isSameLocation(loc2, locations[1])) {
                        isLockedContainer = true;
                        lockedContainers.remove(i);
                        return 0;
                    }
                } else {
                    // Only one of the two locations is being removed
                    // Breaking left chest
                    if (isSameLocation(loc1, locations[0])) {
                        locations[0] = loc2;
                        isLockedContainer = true;
                        break;
                    } else if (isSameLocation(loc2, locations[0])) {
                        // Breaking right chest
                        locations[0] = loc1;
                        isLockedContainer = true;
                        break;
                    }
                }
            } else {
                if (isSameLocation(loc1, locations[0])) {
                    isLockedContainer = true;
                    break;
                }
            }
            i++;
        }

        if (isLockedContainer) {
            if (isDoubleContainer) {
                lockedContainers.get(i).setLocations(locations);
                return 1;
            } else {
                lockedContainers.remove(i);
                return 0;
            }
        } else {
            return -1;
        }
    }

    /**
     * Removes all non-shop chest lock protections for containers located in the given chunk.
     *
     * @param chunk The chunk whose locks should be cleared.
     */
    public static void removeLocksInChunk(Chunk chunk) {
        if (Objects.isNull(lockedContainers) || lockedContainers.isEmpty()) {
            return;
        }
        Iterator<LockedContainer> iterator = lockedContainers.iterator();
        while (iterator.hasNext()) {
            LockedContainer container = iterator.next();
            Location loc1 = container.getLocations()[0];
            Location loc2 = container.getLocations()[1];
            boolean inChunk = (Objects.nonNull(loc1) && Objects.nonNull(loc1.getWorld()) && loc1.getChunk().equals(chunk))
                    || (Objects.nonNull(loc2) && Objects.nonNull(loc2.getWorld()) && loc2.getChunk().equals(chunk));
            if (!inChunk) {
                continue;
            }
            // Skip chest shops
            boolean isShop = (Objects.nonNull(loc1) && Objects.nonNull(loc1.getWorld()) && Objects.nonNull(ShopUtils.getShopForContainer(loc1.getBlock())))
                    || (Objects.nonNull(loc2) && Objects.nonNull(loc2.getWorld()) && Objects.nonNull(ShopUtils.getShopForContainer(loc2.getBlock())));
            if (!isShop) {
                iterator.remove();
            }
        }
    }

    /**
     * Provides the Location[] of the container, locked or unlocked.
     * If it is a double chest, the left chest is the first index, right is the second.
     *
     * @param container The container that the location is being fetched for.
     * @return The Location[] of the container.
     */
    public static Location[] getLocationsOfContainer(Block container) {
        Location loc1 = container.getLocation();
        Location loc2 = null;
        if (container.getState() instanceof Chest chest) {
            InventoryHolder holder = chest.getInventory().getHolder();
            // Chests can be two blocks wide and the non-clicked block may be the locked container
            if (holder instanceof DoubleChest doubleChest) {
                Chest leftChest = (Chest) doubleChest.getLeftSide();
                Chest rightChest = (Chest) doubleChest.getRightSide();
                loc1 = leftChest.getLocation();
                loc2 = rightChest.getLocation();
            }
        }
        return new Location[]{loc1, loc2};
    }

    /**
     * Adds a player to the list of trusted players to access the container.
     *
     * @param uuidToAdd The UUID of the player being added to the container.
     * @param location The location of the container.
     */
    public static void addPlayerToContainer(UUID uuidToAdd, Location location) {
        List<UUID> trusted = null;
        for (LockedContainer container : getLockedContainers()) {
            Location loc1 = container.getLocations()[0];
            Location loc2 = container.getLocations()[1];
            if (Objects.isNull(loc2)) {
                if (isSameLocation(loc1, location)) {
                    trusted = container.getTrusted();
                    // If the UUID is already there, do nothing
                    if (!trusted.contains(uuidToAdd)) {
                        trusted.add(uuidToAdd);
                    }
                }
            } else {
                if (isSameLocation(loc1, location) || isSameLocation(loc2, location)) {
                    trusted = container.getTrusted();
                    // If the UUID is already there, do nothing
                    if (!trusted.contains(uuidToAdd)) {
                        trusted.add(uuidToAdd);
                    }
                }
            }
        }
    }

    /**
     * Removes a player from the list of trusted players to access the container.
     *
     * @param uuidToRemove The UUID of the player being removed from the container.
     * @param location The location of the container.
     */
    public static boolean removePlayerFromContainer(UUID uuidToRemove, Location location) {
        List<UUID> trusted = null;
        for (LockedContainer container : getLockedContainers()) {
            Location loc1 = container.getLocations()[0];
            Location loc2 = container.getLocations()[1];
            if (Objects.isNull(loc2)) {
                if (isSameLocation(loc1, location)) {
                    trusted = container.getTrusted();
                    if (trusted.contains(uuidToRemove)) {
                        trusted.remove(uuidToRemove);
                        return true;
                    }
                }
            } else {
                if (isSameLocation(loc1, location) || isSameLocation(loc2, location)) {
                    trusted = container.getTrusted();
                    if (trusted.contains(uuidToRemove)) {
                        trusted.remove(uuidToRemove);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Confirms if the input block is a container block.
     *
     * @param block The block being verified.
     * @return Confirmation whether the input block is a container block.
     */
    public static boolean isContainerBlock(Block block) {
        if (Objects.isNull(block)) {
            return false;
        }

        return block.getType() == Material.CHEST
                || block.getType() == Material.TRAPPED_CHEST
                || block.getType() == Material.BARREL
                || block.getType() == Material.COPPER_CHEST
                || block.getType() == Material.EXPOSED_COPPER_CHEST
                || block.getType() == Material.WEATHERED_COPPER_CHEST
                || block.getType() == Material.OXIDIZED_COPPER_CHEST
                || block.getType() == Material.WAXED_COPPER_CHEST
                || block.getType() == Material.WAXED_EXPOSED_COPPER_CHEST
                || block.getType() == Material.WAXED_WEATHERED_COPPER_CHEST
                || block.getType() == Material.WAXED_OXIDIZED_COPPER_CHEST
                || block.getType().name().endsWith("SHULKER_BOX");
    }

    /**
     * Helper method to determine if the input locations are the same.
     *
     * @param loc1 The first location.
     * @param loc2 The second location.
     * @return Confirmation whether the input locations are the same.
     */
    private static boolean isSameLocation(Location loc1, Location loc2) {
        return loc1.getBlockX() == loc2.getBlockX()
                && loc1.getBlockY() == loc2.getBlockY()
                && loc1.getBlockZ() == loc2.getBlockZ();
    }

    /**
     * Provides the LockedContainer at the given block, if it is indeed a locked container.
     *
     * @param block The block being searched.
     * @return The LockedContainer object if found, or null if not.
     */
    public static LockedContainer getLockedContainerAtBlock(Block block) {
        if (Objects.isNull(getLockedContainers()) || getLockedContainers().isEmpty()) {
            return null;
        }

        if (isContainerBlock(block)) {
            for (LockedContainer container : getLockedContainers()) {
                Location loc1 = container.getLocations()[0];
                Location loc2 = container.getLocations()[1];
                // If it is a single chest/container
                if (Objects.isNull(loc2)) {
                    if (isSameLocation(loc1, block.getLocation())) {
                        return container;
                    }
                } else {
                    if (isSameLocation(loc1, block.getLocation()) || isSameLocation(loc2, block.getLocation())) {
                        return container;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Confirms whether the player is trusted to the container they are interacting with.
     *
     * @param player The player clicking the block.
     * @param block The block that was clicked.
     * @return Confirmation whether the player is trusted to the container.
     */
    public static boolean canOpenContainer(Player player, Block block) {
        List<LockedContainer> lockedContainers = getLockedContainers();

        if (Objects.isNull(lockedContainers) || lockedContainers.isEmpty()) {
            return true;
        }

        if (isContainerBlock(block)) {
            LockedContainer lockedContainer = getLockedContainerAtBlock(block);
            if (Objects.nonNull(lockedContainer)) {
                List<UUID> trusted = lockedContainer.getTrusted();
                if (trusted.contains(player.getUniqueId())) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Verifies if the launched arrow and the arrow from the Quiver are the same.
     *
     * @param launchedArrow The launched arrow.
     * @param quiverArrow The arrow in the quiver.
     * @return The arrow if it matches.
     */
    public static ItemStack verifyIsSameArrow(ItemStack launchedArrow, ItemStack quiverArrow) {
        // Firework rockets must match flight duration and explosion effects
        if (launchedArrow.getType() == Material.FIREWORK_ROCKET || quiverArrow.getType() == Material.FIREWORK_ROCKET) {
            if (launchedArrow.isSimilar(quiverArrow)) {
                return launchedArrow;
            } else {
                return null;
            }
        } else if (launchedArrow.getType() == Material.ARROW) {
            // Basic or special arrow
            if (quiverArrow.getType() == Material.ARROW) {
                if (launchedArrow.hasItemMeta()) {
                    if (quiverArrow.hasItemMeta()) {
                        // Both have meta
                        ItemMeta launchedMeta = launchedArrow.getItemMeta();
                        ItemMeta quiverMeta = quiverArrow.getItemMeta();
                        if (launchedMeta.getPersistentDataContainer().has(ARROW)) {
                            if (quiverMeta.getPersistentDataContainer().has(ARROW)) {
                                String launchedType = launchedMeta.getPersistentDataContainer().get(ARROW, PersistentDataType.STRING);
                                String quiverType = quiverMeta.getPersistentDataContainer().get(ARROW, PersistentDataType.STRING);
                                if (launchedType.equals(quiverType)) {
                                    return launchedArrow;
                                } else {
                                    return null;
                                }
                            }
                        }
                        // One of them is not a Special arrow but has meta somehow
                        AranarthCore.getInstance().getLogger().info("Something went wrong with identifying the arrows...");
                        return null;
                    } else {
                        return null;
                    }
                } else {
                    if (quiverArrow.hasItemMeta()) {
                        return null;
                    } else {
                        // Both are regular arrows
                        return launchedArrow;
                    }
                }
            } else {
                return null;
            }
        } else if (launchedArrow.getType() == Material.SPECTRAL_ARROW) {
            // Spectral arrow
            if (quiverArrow.getType() == Material.SPECTRAL_ARROW) {
                return launchedArrow;
            }
        } else {
            // Tipped arrow
            if (quiverArrow.hasItemMeta()) {
                if (launchedArrow.getItemMeta() instanceof PotionMeta launchedMeta
                        && quiverArrow.getItemMeta() instanceof PotionMeta quiverMeta) {
                    if (launchedMeta.getBasePotionType() == quiverMeta.getBasePotionType()) {
                        return launchedArrow;
                    } else {
                        return null;
                    }
                }
            } else {
                return null;
            }
        }

        return null;
    }

    /**
     * Provides the ItemStack with a single quantity of the input arrow type.
     *
     * @param arrowType The type of custom arrow.
     * @return The arrow with a single quantity.
     */
    public static ItemStack getArrowFromType(String arrowType) {
        return switch (arrowType) {
            case "arrowhead" -> new ItemStack(Material.ARROW, 4);
            case "iron" -> new ArrowIron().getItem();
            case "gold" -> new ArrowGold().getItem();
            case "amethyst" -> new ArrowAmethyst().getItem();
            case "obsidian" -> new ArrowObsidian().getItem();
            case "diamond" -> new ArrowDiamond().getItem();
            case "explosive" -> new ArrowExplosive().getItem();
            case "lightning" -> new ArrowLightning().getItem();
            case "spectral" -> new ItemStack(Material.SPECTRAL_ARROW, 4);
            case "rooting" -> new ArrowRooting().getItem();
            case "gust" -> new ArrowGust().getItem();
            case "dragon" -> new ArrowDragon().getItem();
            case "grapple" -> new ArrowGrapple().getItem();
            case "homing" -> new ArrowHoming().getItem();
            case "smoke" -> new ArrowSmoke().getItem();
            case "shifting" -> new ArrowShifting().getItem();
            case "tether" -> new ArrowTether().getItem();
            case "tide" -> new ArrowTide().getItem();
            default -> null;
        };
    }

    /**
     * Provides the UUID associated to the given username.
     *
     * @param username The username being verified.
     * @return The UUID of the associated player.
     */
    public static UUID getUUIDFromUsername(String username) {
        for (UUID uuid : players.keySet()) {
            if (Objects.isNull(getPlayer(uuid).getUsername())) {
                continue;
            }

            if (getPlayer(uuid).getUsername().equalsIgnoreCase(username)) {
                return uuid;
            }
        }
        return null;
    }

    /**
     * Provides whether the player is vanished from the viewer.
     *
     * @param viewer The sender looking up the player.
     * @param uuid The player being looked up.
     * @return Whether the player must be treated as offline for the viewer.
     */
    public static boolean isVanishedFrom(CommandSender viewer, UUID uuid) {
        if (!(viewer instanceof Player viewerPlayer) || viewerPlayer.getUniqueId().equals(uuid)) {
            return false;
        }
        AranarthPlayer viewerAranarthPlayer = getPlayer(viewerPlayer.getUniqueId());
        if (viewerPlayer.hasPermission("aranarth.vanish.see")) {
            return false;
        }
        if (Objects.nonNull(Bukkit.getPlayer(uuid))) {
            AranarthPlayer aranarthPlayer = getPlayer(uuid);
            return Objects.nonNull(aranarthPlayer) && aranarthPlayer.isVanished();
        }
        if (NetworkManager.isActive()) {
            NetworkPlayer remotePlayer = NetworkManager.getInstance().getRemotePlayer(uuid);
            return Objects.nonNull(remotePlayer) && remotePlayer.isVanished();
        }
        return false;
    }

    /**
     * Provides whether the player is online anywhere on the network and not vanished from the viewer.
     *
     * @param viewer The sender looking up the player.
     * @param uuid The player being looked up.
     * @return Whether the player should be shown as online.
     */
    public static boolean isVisiblyOnline(CommandSender viewer, UUID uuid) {
        boolean isOnline = Objects.nonNull(Bukkit.getPlayer(uuid))
                || (NetworkManager.isActive() && Objects.nonNull(NetworkManager.getInstance().getRemotePlayer(uuid)));
        return isOnline && !isVanishedFrom(viewer, uuid);
    }

    /**
     * Provides whether the name matches another player's username or nickname, ignoring colors and case.
     *
     * @param strippedName The name without color codes.
     * @param ownUuid The player choosing the name, whose own names are allowed.
     * @return Whether another player already uses the name.
     */
    public static boolean isNameTakenByOther(String strippedName, UUID ownUuid) {
        if (Objects.isNull(strippedName) || strippedName.isEmpty()) {
            return false;
        }
        for (Map.Entry<UUID, AranarthPlayer> entry : players.entrySet()) {
            if (entry.getKey().equals(ownUuid)) {
                continue;
            }
            AranarthPlayer other = entry.getValue();
            if (strippedName.equalsIgnoreCase(other.getUsername())) {
                return true;
            }
            String otherNickname = other.getNickname();
            if (Objects.nonNull(otherNickname) && !otherNickname.isEmpty()
                    && strippedName.equalsIgnoreCase(ChatUtils.stripColorFormatting(otherNickname))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Provides the UUID associated to the given username or nickname.
     * Searches usernames first, then nicknames if no username match is found.
     *
     * @param input The username or nickname being searched.
     * @return The UUID of the associated player, or null if not found.
     */
    public static UUID getUUIDFromUsernameOrNickname(String input) {
        UUID uuid = getUUIDFromUsername(input);
        if (Objects.nonNull(uuid)) {
            return uuid;
        }

        // Cycles through nicknames second
        for (Map.Entry<UUID, AranarthPlayer> entry : players.entrySet()) {
            AranarthPlayer aranarthPlayer = entry.getValue();
            if (Objects.isNull(aranarthPlayer.getNickname()) || aranarthPlayer.getNickname().isEmpty()) {
                continue;
            }
            if (ChatUtils.stripColorFormatting(aranarthPlayer.getNickname()).equalsIgnoreCase(input)) {
                return entry.getKey();
            }
        }

        // Fall back to the network roster for players on other servers
        if (NetworkManager.isActive()) {
            for (NetworkPlayer np : NetworkManager.getInstance().getRemoteRoster().values()) {
                if (np.getUsername().equalsIgnoreCase(input)) {
                    return np.getUuid();
                }
                if (np.getNickname().equalsIgnoreCase(input)) {
                    return np.getUuid();
                }
                // Also check if input matches the stored nickname stripped of colour codes
                if (ChatUtils.stripColorFormatting(np.getNickname()).equalsIgnoreCase(input)) {
                    return np.getUuid();
                }
            }
        }

        // Final fallback
        if (DatabaseManager.isActive()) {
            UUID dbUuid = DatabaseManager.getInstance().getUUIDByUsername(input);
            if (Objects.nonNull(dbUuid)) {
                return dbUuid;
            }
        }

        return null;
    }

    /**
     * Provides the combined total number of homes that a given player can set.
     * Includes homes from both the in-game rank, and Saint ranks.
     *
     * @param player The player.
     * @return The combined total number of homes that a given player can set.
     */
    public static int getMaxHomeNum(Player player) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        int rankHomeNum = 0;
        int saintHomeNum = 0;
        int perksHomeNum = 0;

        int rank = aranarthPlayer.getRank();
        if (rank == 0 || rank == 1) {
            rankHomeNum = 1;
        } else if (rank == 2 || rank == 3) {
            rankHomeNum = 2;
        } else if (rank == 4 || rank == 5) {
            rankHomeNum = 3;
        } else if (rank == 6 || rank == 7) {
            rankHomeNum = 4;
        } else if (rank == 8) {
            rankHomeNum = 5;
        }

        if (aranarthPlayer.getSaintRank() == 1 || aranarthPlayer.getCouncilRank() == 1) {
            saintHomeNum = 1;
        }
        if (aranarthPlayer.getSaintRank() == 2 || aranarthPlayer.getCouncilRank() == 2) {
            saintHomeNum = 3;
        }
        if (aranarthPlayer.getSaintRank() == 3 || aranarthPlayer.getCouncilRank() == 3) {
            saintHomeNum = 5;
        }

        int perksHomeAmount = 0;
        if (Objects.nonNull(aranarthPlayer.getPerks())) {
            if (aranarthPlayer.getPerks().containsKey(Perk.HOMES)) {
                perksHomeAmount = aranarthPlayer.getPerks().get(Perk.HOMES);
            }
        }

        return rankHomeNum + saintHomeNum + perksHomeAmount;
    }

    /**
     * Adds a new home to the player.
     * Assumes validation was done.
     *
     * @param player The player.
     * @param home The player's home.
     */
    public static void addPlayerHome(Player player, Home home) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        aranarthPlayer.getHomes().add(home);
        setPlayer(player.getUniqueId(), aranarthPlayer);
    }

    public static final String BED_HOME_NAME = "Bed";

    /**
     * Determines whether the given home name is reserved and cannot be used for a regular home.
     *
     * @param homeName The home name, with or without color formatting.
     * @return Whether the name is reserved.
     */
    public static boolean isReservedHomeName(String homeName) {
        return ChatUtils.stripColorFormatting(homeName).trim().equalsIgnoreCase(BED_HOME_NAME);
    }

    /**
     * Teleports the player to their bed spawn (or respawn anchor), notifying them of the result.
     *
     * @param player The player.
     */
    public static void teleportToBedSpawn(Player player) {
        Location bedSpawn = player.getBedSpawnLocation();
        if (Objects.isNull(bedSpawn)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.no_bed")));
            return;
        }
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        teleportPlayer(player, player.getLocation(), bedSpawn, aranarthPlayer.isInAdminMode(), "&eBed Spawn", Lang.getFor(player, "player.tp_bed_success"),
                success -> {
                    if (success) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.tp_bed_success")));
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.tp_bed_fail")));
                    }
                });
    }

    /**
     * Deletes one of the player's homes.
     *
     * @param player The player.
     * @param homeName The player's home name that they will be deleting.
     */
    public static void deletePlayerHome(Player player, String homeName) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        Home homeToDelete = null;
        for (Home home : aranarthPlayer.getHomes()) {
            if (homeName.equalsIgnoreCase(ChatUtils.stripColorFormatting(home.getName()))) {
                homeToDelete = home;
            }
        }
        aranarthPlayer.getHomes().remove(homeToDelete);
        setPlayer(player.getUniqueId(), aranarthPlayer);
    }

    /**
     * Provides the Location with a solid block that is directly underneath the player.
     *
     * @param loc The teleport location.
     * @return The Location.
     */
    public static Location getSafeTeleportLocation(Location loc) {
        World world = loc.getWorld();
        if (Objects.isNull(world)) {
            return null;
        }

        // Start from the player's current Y position and go downward
        int x = loc.getBlockX();
        int z = loc.getBlockZ();
        int y = loc.getBlockY();

        Block solidBlock = null;

        for (int currentY = y; currentY >= world.getMinHeight(); currentY--) {
            Block currentBlock = world.getBlockAt(x, currentY, z);
            Material type = currentBlock.getType();

            // Check if this block is solid and not water/lava
            if (type.isSolid() && type != Material.WATER && type != Material.LAVA) {
                solidBlock = currentBlock;
                break;
            }
        }

        // If a solid block was found, place the player just above it.
        // Preserve the original X,Z so admin-set locations (warps, homes) land exactly
        // where they were placed rather than being snapped to block centres.
        Location surfaceLoc = null;
        if (Objects.nonNull(solidBlock)) {
            surfaceLoc = new Location(world, loc.getX(), solidBlock.getY() + 1, loc.getZ(),
                    loc.getYaw(), loc.getPitch());
        } else {
            return null;
        }
        return surfaceLoc;
    }

    /**
     * Refreshes all muted players.
     */
    public static void refreshMutes() {
        // Initial startup of server
        if (mutedPlayers.isEmpty()) {
            for (UUID uuid : players.keySet()) {
                AranarthPlayer aranarthPlayer = getPlayer(uuid);
                if (!aranarthPlayer.getMuteEndDate().isEmpty()) {
                    mutedPlayers.add(uuid);
                }
            }
        } else {
            LocalDateTime currentDate = LocalDateTime.now();
            List<UUID> toRemove = new ArrayList<>();
            for (UUID uuid : mutedPlayers) {
                AranarthPlayer aranarthPlayer = getPlayer(uuid);
                String muteEndDate = aranarthPlayer.getMuteEndDate();

                if (muteEndDate.isEmpty()) {
                    continue;
                }

                LocalDateTime definedMuteDate = null;
                if (!muteEndDate.equals("none")) {
                    try {
                        int year = Integer.parseInt("20" + muteEndDate.substring(0, 2));
                        int month = Integer.parseInt(trimZero(muteEndDate.substring(2, 4)));
                        int day = Integer.parseInt(trimZero(muteEndDate.substring(4, 6)));
                        int hour = Integer.parseInt(trimZero(muteEndDate.substring(6, 8)));
                        int minute = Integer.parseInt(trimZero(muteEndDate.substring(8, 10)));
                        definedMuteDate = LocalDateTime.of(year, month, day, hour, minute);
                    } catch (NumberFormatException e) {
                        AranarthCore.getInstance().getLogger().info("Something went wrong with parsing the player's mute date...");
                        return;
                    }
                } else {
                    // Always will be after the current date if "none" is the end date
                    definedMuteDate = LocalDateTime.of(9999, 1, 1, 1, 1);
                }

                if (definedMuteDate.isBefore(currentDate)) {
                    toRemove.add(uuid);
                }
            }

            for (UUID uuid : toRemove) {
                AranarthPlayer aranarthPlayer = getPlayer(uuid);
                AranarthUtils.removeMutedPlayer(uuid);
                aranarthPlayer.setMuteEndDate("");
                AranarthUtils.setPlayer(uuid, aranarthPlayer);

                // Both servers expire the mute, so only Survival posts it to Discord
                if (!AranarthCore.isSmpServer()) {
                    Punishment punishment = new Punishment(
                            uuid, LocalDateTime.now(), "UNMUTE", "The player's mute has automatically ended", null);
                    DiscordUtils.addPunishmentToDiscord(punishment);
                }

                OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(uuid);
                if (offlinePlayer.isOnline()) {
                    Player player = Bukkit.getPlayer(uuid);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "mute.no_longer_muted")));
                }
            }
        }
    }

    /**
     * Refreshes all banned players.
     */
    public static void refreshBans() {
        ProfileBanList profileBanList = Bukkit.getBanList(BanList.Type.PROFILE);
        List<BanEntry<PlayerProfile>> toRemove = new ArrayList<>();
        for (BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile> entry : profileBanList.getEntries()) {
            PlayerProfile profile = (PlayerProfile) entry.getBanTarget();
            UUID uuid = profile.getUniqueId();
            // If the player's ban is temporary
            if (Objects.nonNull(entry.getExpiration())) {
                // If they are no longer banned
                if (entry.getExpiration().before(new Date())) {
                    // Both servers expire the ban, so only Survival posts it to Discord
                    if (!AranarthCore.isSmpServer()) {
                        Punishment punishment = new Punishment(
                                uuid, LocalDateTime.now(), "UNBAN", "The player's ban has automatically ended", null);
                        DiscordUtils.addPunishmentToDiscord(punishment);
                    }
                    entry.remove();
                }
            }
        }
    }

    /**
     * Trims the leading zero if the value is only one digit.
     *
     * @param value The value.
     * @return The trimmed value.
     */
    private static String trimZero(String value) {
        if (value.startsWith("0")) {
            return value.substring(1);
        } else {
            return value;
        }
    }

    /**
     * Adds the player's UUID to the list of muted players.
     *
     * @param uuid The player's UUID.
     */
    public static void addMutedPlayer(UUID uuid) {
        mutedPlayers.add(uuid);
        DiscordUtils.toggleMuteRole(uuid, true);
    }

    /**
     * Removes the player's UUID from the list of muted players.
     *
     * @param uuid The player's UUID.
     */
    public static void removeMutedPlayer(UUID uuid) {
        mutedPlayers.remove(uuid);
        DiscordUtils.toggleMuteRole(uuid, false);
    }

    /**
     * Provides the String portion of the player's rank.
     *
     * @param aranarthPlayer The AranarthPlayer that is being analyzed.
     * @return The String portion of the player's rank.
     */
    public static String getRank(AranarthPlayer aranarthPlayer) {
        return formatRank(aranarthPlayer.getRank(), aranarthPlayer.getPronouns(), PrefixStyle.FULL) + " &r";
    }

    /**
     * Provides the String portion of a rank in the given prefix style.
     *
     * @param rank The rank, where 0 is Peasant and 8 is Emperor.
     * @param pronouns The pronouns that determine the variant of the rank name.
     * @param style The prefix style to display the rank in.
     * @return The String portion of the rank.
     */
    public static String getRankPrefix(int rank, Pronouns pronouns, PrefixStyle style) {
        return formatRank(rank, pronouns, style) + "&r";
    }

    /**
     * Formats a rank in the given prefix style, without any trailing reset or spacing.
     */
    private static String formatRank(int rank, Pronouns pronouns, PrefixStyle style) {
        if (rank < 0 || rank >= RANK_SYMBOL_COLORS.length) {
            rank = 0;
        }
        if (style == PrefixStyle.SYMBOL) {
            return RANK_SYMBOL_COLORS[rank] + RANK_SYMBOL;
        }
        String name = pronouns.getRankName(rank);
        if (style == PrefixStyle.SHORT) {
            name = name.substring(0, 1);
        }
        return RANK_BRACKET_COLORS[rank] + "&l[" + RANK_TEXT_COLORS[rank] + "&l" + name + RANK_BRACKET_COLORS[rank] + "&l]";
    }

    /**
     * Provides the styles the viewer sees everyone's prefixes in.
     * The console and any other non-player viewer always uses the default styles.
     *
     * @param viewer The user who will see the prefixes.
     * @return The council, saint, and rank prefix styles.
     */
    public static PrefixStyle[] getPrefixStyles(CommandSender viewer) {
        if (viewer instanceof Player player) {
            AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
            if (Objects.nonNull(aranarthPlayer)) {
                return aranarthPlayer.getPrefixStyles();
            }
        }
        return PrefixStyle.defaults();
    }

    /**
     * Builds the prefix elements, grouped as symbols on the left, short values in the middle, and full values
     * on the right. Within each group, the Council, Architect, Saint, Avatar, and rank priority is kept.
     *
     * @return The prefix elements, without any trailing space.
     */
    public static String buildPrefixElements(int councilRank, PrefixStyle councilStyle, boolean isArchitect,
            int saintRank, PrefixStyle saintStyle, boolean isAvatar,
            int rank, Pronouns pronouns, PrefixStyle rankStyle) {
        // Indexed by PrefixStyle ordinal: FULL, SHORT, SYMBOL
        StringBuilder[] groups = {new StringBuilder(), new StringBuilder(), new StringBuilder()};
        groups[councilStyle.ordinal()].append(getCouncilPrefix(councilRank, councilStyle));
        if (isArchitect) {
            groups[PrefixStyle.SYMBOL.ordinal()].append(ARCHITECT_SYMBOL);
        }
        groups[saintStyle.ordinal()].append(getSaintPrefix(saintRank, saintStyle));
        if (isAvatar) {
            groups[PrefixStyle.SYMBOL.ordinal()].append(AVATAR_SYMBOL);
        }
        groups[rankStyle.ordinal()].append(getRankPrefix(rank, pronouns, rankStyle));
        return groups[PrefixStyle.SYMBOL.ordinal()].toString()
                + groups[PrefixStyle.SHORT.ordinal()]
                + groups[PrefixStyle.FULL.ordinal()];
    }

    /**
     * Provides the sum of mcMMO levels in each of the three rank-up categories (Gathering, Combat, Miscellaneous).
     *
     * @param levelOf Provides the level of the given skill, including child skills.
     * @return The totals in the order Gathering, Combat, Miscellaneous.
     */
    public static int[] getMcmmoCategoryTotals(ToIntFunction<PrimarySkillType> levelOf) {
        int[] totals = new int[MCMMO_CATEGORIES.length];
        for (int i = 0; i < MCMMO_CATEGORIES.length; i++) {
            for (PrimarySkillType skill : MCMMO_CATEGORIES[i]) {
                totals[i] += levelOf.applyAsInt(skill);
            }
        }
        return totals;
    }

    /**
     * Provides every non-child skill that counts towards one of the mcMMO rank-up categories.
     *
     * @return The non-child skills of all three categories, without duplicates.
     */
    public static Set<PrimarySkillType> getMcmmoCategoryParentSkills() {
        Set<PrimarySkillType> skills = new LinkedHashSet<>();
        for (PrimarySkillType[] category : MCMMO_CATEGORIES) {
            for (PrimarySkillType skill : category) {
                if (!SkillTools.isChildSkill(skill)) {
                    skills.add(skill);
                }
            }
        }
        return skills;
    }

    /**
     * Provides the String portion of a Saint rank in the given prefix style.
     *
     * @param saintRank The Saint rank, where 0 is no Saint rank.
     * @param style The prefix style to display the Saint rank in.
     * @return The String portion of the Saint rank.
     */
    public static String getSaintPrefix(int saintRank, PrefixStyle style) {
        if (saintRank < 1 || saintRank > SAINT_NAMES.length) {
            return "";
        }
        String color = SAINT_COLORS[saintRank - 1];
        return switch (style) {
            case SYMBOL -> color + "⚜&r";
            case SHORT -> ROLE_BRACKET_COLOR + "&l[" + color + "&lS" + ROLE_BRACKET_COLOR + "&l]&r";
            case FULL -> ROLE_BRACKET_COLOR + "&l[" + color + "&l" + SAINT_NAMES[saintRank - 1] + ROLE_BRACKET_COLOR + "&l]&r";
        };
    }

    /**
     * Provides the String portion of a Council rank in the given prefix style.
     *
     * @param councilRank The Council rank, where 0 is no Council rank.
     * @param style The prefix style to display the Council rank in.
     * @return The String portion of the Council rank.
     */
    public static String getCouncilPrefix(int councilRank, PrefixStyle style) {
        if (councilRank < 1 || councilRank > COUNCIL_NAMES.length) {
            return "";
        }
        String color = COUNCIL_COLORS[councilRank - 1];
        String name = COUNCIL_NAMES[councilRank - 1];
        return switch (style) {
            case SYMBOL -> color + "۞&r";
            case SHORT -> ROLE_BRACKET_COLOR + "&l[" + color + "&l" + name.charAt(0) + ROLE_BRACKET_COLOR + "&l]&r";
            case FULL -> ROLE_BRACKET_COLOR + "&l[" + color + "&l" + name + ROLE_BRACKET_COLOR + "&l]&r";
        };
    }

    /**
     * Provides the String portion of the player's Architect rank.
     *
     * @param aranarthPlayer The AranarthPlayer that is being analyzed.
     * @return The String portion of the player's Architect rank.
     */
    public static String getArchitectRank(AranarthPlayer aranarthPlayer) {
        int architectRank = aranarthPlayer.getArchitectRank();
        return switch (architectRank) {
            case 1 -> ARCHITECT_SYMBOL;
            default -> "";
        };
    }

    /**
     * Provides the String portion of the player's Architect rank.
     *
     * @param aranarthPlayer The AranarthPlayer that is being analyzed.
     * @return The String portion of the player's Architect rank.
     */
    public static String getAvatarRank(AranarthPlayer aranarthPlayer) {
        if (Objects.nonNull(AvatarUtils.getCurrentAvatar())) {
            UUID uuid = AvatarUtils.getCurrentAvatar().getUuid();
            if (Objects.nonNull(uuid) && Objects.nonNull(getUUIDFromUsername(aranarthPlayer.getUsername())) &&
                    uuid.equals(getUUIDFromUsername(aranarthPlayer.getUsername()))) {
                return AVATAR_SYMBOL;
            }
        }

        return "";
    }

    /**
     * Confirms if the input coordinate is within the server Spawn world.
     *
     * @param loc The location of the block or entity.
     * @return Confirmation if the input coordinate is within the server Spawn world.
     */
    public static boolean isSpawnLocation(Location loc) {
        return loc.getWorld().getName().equals("spawn") || PlotUtils.isSpawnPlotLocation(loc);
    }

    /**
     * Confirms if the input coordinate has the Spawn protections, being either Spawn or the arena spawn area.
     *
     * @param loc The location of the block or entity.
     * @return Confirmation if the input coordinate has the Spawn protections.
     */
    public static boolean isProtectedSpawnLocation(Location loc) {
        return isSpawnLocation(loc) || isArenaSpawnLocation(loc);
    }

    /**
     * Provides the spawn location of the arena world.
     *
     * @return The spawn location of the arena world.
     */
    public static Location getArenaSpawnLocation() {
        return new Location(Bukkit.getWorld("arena"), 0.5, 4, 0.5, 0, 0);
    }

    /**
     * Provides the location that players respawn at after dying in the arena world.
     *
     * @return The respawn location of the arena world.
     */
    public static Location getArenaRespawnLocation() {
        return new Location(Bukkit.getWorld("arena"), 0.5, 2, 54.5, 0, 0);
    }

    /**
     * Confirms if the input coordinate is within the protected spawn area of the arena world.
     *
     * @param loc The location of the block or entity.
     * @return Confirmation if the input coordinate is within the arena spawn area.
     */
    public static boolean isArenaSpawnLocation(Location loc) {
        if (Objects.isNull(loc.getWorld()) || !loc.getWorld().getName().equals("arena")) {
            return false;
        }

        int x = loc.getBlockX();
        int z = loc.getBlockZ();
        return (x >= -ARENA_SPAWN_RADIUS && x <= ARENA_SPAWN_RADIUS) && (z >= -ARENA_SPAWN_RADIUS && z <= ARENA_SPAWN_RADIUS);
    }

    /**
     * Confirms if the input world has been disabled on this server via /ac disable.
     *
     * @param worldName The name of the world.
     * @return Confirmation if the world is disabled.
     */
    public static boolean isWorldDisabled(String worldName) {
        return disabledWorlds.contains(worldName);
    }

    /**
     * Confirms if the input world cannot be entered by the player, as they are not in admin or architect mode.
     *
     * @param player The player.
     * @param worldName The name of the world.
     * @return Confirmation if the world is disabled for the player.
     */
    public static boolean isWorldDisabledFor(Player player, String worldName) {
        if (!isWorldDisabled(worldName)) {
            return false;
        }
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        return Objects.isNull(aranarthPlayer) || (!aranarthPlayer.isInAdminMode() && !aranarthPlayer.isInArchitectMode());
    }

    /**
     * Provides the names of all disabled worlds on this server.
     *
     * @return The sorted names of the disabled worlds.
     */
    public static List<String> getDisabledWorlds() {
        List<String> names = new ArrayList<>(disabledWorlds);
        Collections.sort(names);
        return names;
    }

    /**
     * Disables or re-enables the world, moving every player in it that cannot bypass it when disabling.
     *
     * @param worldName The name of the world.
     * @param isDisabled Whether the world is being disabled.
     * @return Confirmation if the world's state was changed.
     */
    public static boolean setWorldDisabled(String worldName, boolean isDisabled) {
        boolean isChanged = isDisabled ? disabledWorlds.add(worldName) : disabledWorlds.remove(worldName);
        if (!isChanged) {
            return false;
        }
        // Saved so the world stays disabled across restarts
        if (NetworkManager.isActive()) {
            String key = KEY_DISABLED_WORLDS + NetworkManager.getInstance().getThisServer();
            JsonArray json = new JsonArray();
            getDisabledWorlds().forEach(json::add);
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(),
                    () -> DatabaseManager.getInstance().saveTempData(key, json.toString(), 365 * 24 * 60 * 60));
        }
        World world = Bukkit.getWorld(worldName);
        if (isDisabled && Objects.nonNull(world)) {
            for (Player player : world.getPlayers()) {
                if (isWorldDisabledFor(player, worldName)) {
                    evacuateDisabledWorld(player);
                }
            }
        }
        return true;
    }

    /**
     * Loads this server's disabled worlds from the database.
     */
    public static void loadDisabledWorlds() {
        if (!NetworkManager.isActive()) {
            return;
        }
        String json = DatabaseManager.getInstance().loadTempData(KEY_DISABLED_WORLDS + NetworkManager.getInstance().getThisServer());
        if (Objects.isNull(json)) {
            return;
        }
        JsonParser.parseString(json).getAsJsonArray().forEach(name -> disabledWorlds.add(name.getAsString()));
        if (!disabledWorlds.isEmpty()) {
            AranarthCore.getInstance().getLogger().info("Loaded disabled worlds: " + disabledWorlds);
        }
    }

    /**
     * Informs the player that the world is currently disabled.
     *
     * @param player The player.
     */
    public static void sendWorldDisabledMessage(Player player) {
        long now = System.currentTimeMillis();
        Long last = lastDisabledWorldMessage.get(player.getUniqueId());
        // Prevents spam while standing in a portal
        if (Objects.nonNull(last) && now - last < 3000) {
            return;
        }
        lastDisabledWorldMessage.put(player.getUniqueId(), now);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.world_disabled")));
    }

    /**
     * Moves the player to Spawn, or this server's main world if Spawn is unavailable, out of a disabled world.
     *
     * @param player The player.
     */
    public static void evacuateDisabledWorld(Player player) {
        World spawn = Bukkit.getWorld("spawn");
        World main = Bukkit.getWorlds().get(0);
        Location destination = null;
        if (Objects.nonNull(spawn) && !isWorldDisabled(spawn.getName())) {
            destination = new Location(spawn, 0.5, 101, 0.5, 180, 0);
        } else if (!isWorldDisabled(main.getName())) {
            destination = main.getSpawnLocation();
        }

        Runnable kick = () -> {
            AranarthCore.getInstance().getLogger().warning("Could not move " + player.getName() + " out of the disabled world "
                    + player.getWorld().getName() + " - kicked them instead");
            player.kick(LegacyComponentSerializer.legacySection().deserialize(
                    ChatUtils.translateToColor(Lang.getFor(player, "teleport.world_disabled_kick"))));
        };
        if (Objects.isNull(destination) || player.isDead()) {
            kick.run();
            return;
        }

        player.leaveVehicle();
        String title = destination.getWorld() == spawn ? "&e&lSpawn" : Lang.getFor(player, "teleport.title_survival");
        // Switches the inventory when leaving i.e the creative or arena world
        teleportPlayer(player, player.getLocation(), destination, true, title,
                Lang.getFor(player, "teleport.world_disabled_moved"), success -> {
                    if (success) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.world_disabled_moved")));
                    } else {
                        kick.run();
                    }
                });
    }

    /**
     * Handles creating the teleport task timer and initializing the callback method.
     *
     * @param player The player that is being teleported.
     * @param from The location that the player is teleporting from.
     * @param to The location that the player is teleporting to.
     * @param isImmediateTeleport Whether the teleportation should be immediate or not.
     * @param teleportTitle The main title text shown on success, e.g. the destination name.
     * @param teleportSubtitle The smaller subtitle text shown on success.
     * @param resultCallback Confirmation whether the teleportation was successful or not.
     */
    public static void teleportPlayer(Player player, Location from, Location to, boolean isImmediateTeleport, String teleportTitle, String teleportSubtitle,
            Consumer<Boolean> resultCallback) {
        if (isImmediateTeleport || skipCountdown.contains(player.getUniqueId())) {
            boolean result = handleTeleportLogic(player, from, to);
            if (result) {
                sendTeleportTitle(player, teleportTitle, teleportSubtitle);
            }
            resultCallback.accept(result);
        } else {
            AranarthPlayer aranarthPlayerCheck = getPlayer(player.getUniqueId());
            if (Objects.nonNull(aranarthPlayerCheck) && !aranarthPlayerCheck.getCombatLogTime().isEmpty()) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.combat_tagged")));
                resultCallback.accept(false);
                return;
            }
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.countdown")));
            initiateTeleport(player, () -> {
                boolean result = handleTeleportLogic(player, from, to);
                if (result) {
                    sendTeleportTitle(player, teleportTitle, teleportSubtitle);
                }
                resultCallback.accept(result);
            });
        }
    }

    /**
     * Runs the action with any teleport it starts skipping the countdown and combat check.
     */
    public static void runWithoutCountdown(Player player, Runnable action) {
        skipCountdown.add(player.getUniqueId());
        try {
            action.run();
        } finally {
            skipCountdown.remove(player.getUniqueId());
        }
    }

    /**
     * Prepares the player to be teleported by creating the teleport task.
     *
     * @param player The player.
     * @param onSuccess The method to be called once the timer ends to handle the actual teleportation.
     */
    public static void initiateTeleport(Player player, Runnable onSuccess) {
        // Cancel and override the previous task if exists with the new one
        BukkitTask existingTask = teleportingPlayers.remove(player.getUniqueId());
        if (Objects.nonNull(existingTask)) {
            existingTask.cancel();
        }

        // Initiate the teleportation after a 3 second delay, storing the task for the duration
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                teleportingPlayers.remove(player.getUniqueId());
                teleportAnchors.remove(player.getUniqueId());
                teleportMoveCounts.remove(player.getUniqueId());
                onSuccess.run();
            }
        }.runTaskLater(AranarthCore.getInstance(), 60);

        // This is run before the above task itself due to the delay
        teleportingPlayers.put(player.getUniqueId(), task);
        teleportAnchors.put(player.getUniqueId(), player.getLocation());
        teleportMoveCounts.remove(player.getUniqueId());
    }

    /**
     * Handles the actual teleportation of the player.
     *
     * @param player The player that is being teleported.
     * @param from The location that the player is teleporting from.
     * @param to The location that the player is teleporting to.
     * @return Confirmation if the teleportation was successful.
     */
    private static boolean handleTeleportLogic(Player player, Location from, Location to) {
        // The world was disabled via /ac disable
        if (Objects.nonNull(to.getWorld()) && to.getWorld() != player.getWorld()
                && isWorldDisabledFor(player, to.getWorld().getName())) {
            sendWorldDisabledMessage(player);
            return false;
        }
        // The resource world is still being reset and pre-generated
        if (Objects.nonNull(to.getWorld()) && ResourceWorldUtils.isLockedFor(player, to.getWorld().getName())) {
            ResourceWorldUtils.sendLockedMessage(player);
            return false;
        }
        Location locToTeleportTo = getSafeTeleportLocation(to);
        // If i.e over the void
        if (Objects.isNull(locToTeleportTo)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.failed")));
            return false;
        }

        List<LivingEntity> leashedEntities = new ArrayList<>();
        for (Entity nearby : from.getNearbyEntities(25, 25, 25)) {
            if (nearby instanceof LivingEntity mob) {
                if (mob.isLeashed()) {
                    if (mob.getLeashHolder() instanceof Player holder) {
                        if (holder.getUniqueId().equals(player.getUniqueId())) {
                            boolean isFromSurvivalWorld = from.getWorld().getName().startsWith("world")
                                    || isSmpWorld(from.getWorld().getName())
                                    || from.getWorld().getName().startsWith("resource");
                            boolean isToSurvivalWorld = to.getWorld().getName().startsWith("world")
                                    || isSmpWorld(to.getWorld().getName())
                                    || to.getWorld().getName().startsWith("resource");
                            if (isFromSurvivalWorld && isToSurvivalWorld) {
                                leashedEntities.add(mob);
                            } else {
                                mob.setLeashHolder(null);
                            }
                        }
                    }
                }
            }
        }

        // Capture the player's actual current world before teleporting; the `from` parameter
        // may be stale (captured at /tpaccept time) if the player changed worlds during the delay.
        String actualFromWorld = Objects.nonNull(player.getLocation().getWorld())
                ? player.getLocation().getWorld().getName()
                : from.getWorld().getName();

        // The inventory must not be switched if the player never left (i.e the teleport was cancelled)
        if (!player.teleport(locToTeleportTo)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.failed")));
            return false;
        }
        for (Entity leashed : leashedEntities) {
            leashed.teleport(locToTeleportTo);
        }

        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        int tpVol = aranarthPlayer.getTeleportSoundVolume();
        if (tpVol > 0) {
            player.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, tpVol / 100f, 0.9F);
        }

        // Saves the player's last location for /ac back
        aranarthPlayer.setLastKnownTeleportLocation(from);

        // Keep survival stats in sync on every teleport so the data is always current in memory
        // (and therefore in the next periodic DB write). For cross-server transfers this snapshot
        // is what saveInventoryAndTransfer() will flush to MySQL before the BungeeCord handoff.
        if (isSurvivalWorld(actualFromWorld)) {
            try {
                aranarthPlayer.setSurvivalInventory(CreativeSwapUtils.getSurvivalInventory(player));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to serialize inventory for " + player.getName());
            }
            try {
                aranarthPlayer.setSurvivalEnderChest(ItemUtils.itemStackArrayToBase64(player.getEnderChest().getContents()));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to serialize ender chest for " + player.getName());
            }
            aranarthPlayer.setSurvivalHealth(player.getHealth());
            aranarthPlayer.setSurvivalFoodLevel(player.getFoodLevel());
            aranarthPlayer.setSurvivalSaturation(player.getSaturation());
            aranarthPlayer.setSurvivalExpLevel(player.getLevel());
            aranarthPlayer.setSurvivalExpProgress(player.getExp());
            aranarthPlayer.setSurvivalEffects(serializePotionEffects(player));
        }

        setPlayer(player.getUniqueId(), aranarthPlayer);

        try {
            AranarthUtils.switchInventory(player, actualFromWorld, to.getWorld().getName());

            for (LivingEntity leashed : leashedEntities) {
                leashed.setLeashHolder(player);
            }

            return true;
        } catch (IOException e) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error_changing_world")));
            return false;
        }
    }

    /**
     * Provides the BukkitTask associated to the player's teleportation.
     *
     * @param uuid The player's UUID.
     * @return The BukkitTask associated to the player's teleportation.
     */
    public static BukkitTask getTeleportTask(UUID uuid) {
        return teleportingPlayers.get(uuid);
    }

    /**
     * Provides the BukkitTask associated to the player's teleportation.
     *
     * @param uuid The player's UUID.
     */
    public static void removeTeleportTask(UUID uuid) {
        teleportingPlayers.remove(uuid);
        teleportAnchors.remove(uuid);
        teleportMoveCounts.remove(uuid);
    }

    /**
     * Records a position change made during the player's teleport countdown.
     *
     * @param uuid The player's UUID.
     * @return The total number of position changes made since the countdown began.
     */
    public static int incrementTeleportMoveCount(UUID uuid) {
        return teleportMoveCounts.merge(uuid, 1, Integer::sum);
    }

    /**
     * Provides the location the player was standing at when their teleport countdown began.
     *
     * @param uuid The player's UUID.
     * @return The starting location, or null if they are not teleporting.
     */
    public static Location getTeleportAnchor(UUID uuid) {
        return teleportAnchors.get(uuid);
    }

    /**
     * Displays a teleport confirmation popup to the player.
     *
     * @param player The player.
     * @param title The main (large) title text, e.g. the destination name (supports color codes).
     * @param subtitle The smaller subtitle text, e.g. "You have teleported to your home" (supports color codes).
     */
    private static void sendTeleportTitle(Player player, String title, String subtitle) {
        player.sendTitle(ChatUtils.translateToColor("&e" + title), ChatUtils.translateToColor(subtitle));
    }

    /**
     * Calculates the number of particles to be displayed based on the player's particle value.
     *
     * @param particleNum The particle amount from the calculated server functionality.
     * @param playerParticleNum The amount of particles the player has set to be displayed.
     * @return The number of particles to display for the player.
     */
    public static int calculateParticlesForPlayer(int particleNum, int playerParticleNum) {
        double calculatedDouble = particleNum;
        calculatedDouble = particleNum * ((double) playerParticleNum / 100);
        int calculatedInt = (int) Math.floor(calculatedDouble);

        // If the calculated amount yields a value lower than 0 yet the player has particles enabled
        if (calculatedInt == 0 && playerParticleNum != 0) {
            return 1;
        } else {
            return calculatedInt;
        }
    }

    /**
     * Each player's timezone, looked up once from their IP address.
     */
    private static final Map<UUID, ZoneId> playerTimezones = new ConcurrentHashMap<>();

    /**
     * Provides the player's timezone.
     *
     * @param player The player.
     * @param callback The player's timezone.
     */
    public static void getPlayerTimezone(Player player, Consumer<ZoneId> callback) {
        // Looked up once per player per server start, so the lookup service is never spammed
        UUID uuid = player.getUniqueId();
        ZoneId cachedZone = playerTimezones.get(uuid);
        if (Objects.nonNull(cachedZone)) {
            callback.accept(cachedZone);
            return;
        }
        String ip = player.getAddress().getAddress().getHostAddress();
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            try {
                HttpURLConnection connection = (HttpURLConnection) new URL("http://ip-api.com/json/" + ip + "?fields=timezone").openConnection();
                connection.setConnectTimeout(3000);
                connection.setReadTimeout(3000);
                ZoneId zoneId;
                try (InputStreamReader reader = new InputStreamReader(connection.getInputStream())) {
                    JsonObject response = JsonParser.parseReader(reader).getAsJsonObject();
                    zoneId = ZoneId.of(response.get("timezone").getAsString());
                } finally {
                    connection.disconnect();
                }
                playerTimezones.put(uuid, zoneId);

                // Switch back to main thread for player messaging
                Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> callback.accept(zoneId));
            } catch (Exception e) {
                Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> callback.accept(null));
            }
        });
    }

    /**
     * Provides the list of warps.
     *
     * @return The list of warps.
     */
    public static List<Home> getWarps() {
        return warps;
    }

    /**
     * Updates the list of warps.
     *
     * @param newWarps The list of warps.
     */
    public static void setWarps(List<Home> newWarps) {
        warps = newWarps;
    }

    /**
     * Adds a new warp to the list of warps.
     *
     * @param warp The new warp.
     */
    public static void addWarp(Home warp) {
        warps.add(warp);
    }

    /**
     * Removes a warp from the list of warps.
     *
     * @param warp The warp to be removed.
     */
    public static void removeWarp(Home warp) {
        warps.remove(warp);
    }

    /**
     * Provides the HashMap of all punishments for all players.
     *
     * @return The HashMap of all punishments for all players.
     */
    public static HashMap<UUID, List<Punishment>> getAllPunishments() {
        return punishments;
    }

    /**
     * Provides the HashMap of all punishments for a given player's UUID.
     *
     * @param uuid The player's UUID.
     * @return The HashMap of all punishments for a given player's UUID.
     */
    public static List<Punishment> getPunishments(UUID uuid) {
        return punishments.get(uuid);
    }

    /**
     * Adds a new punishment to the player's List.
     *
     * @param uuid The player's UUID.
     * @param punishment The new punishment.
     * @param isFromStartup Whether the punishment is added from server startup or a true new punishment.
     */
    public static void addPunishment(UUID uuid, Punishment punishment, boolean isFromStartup) {
        if (Objects.isNull(punishments.get(uuid))) {
            punishments.put(uuid, new ArrayList<>());
        }

        // Send message to #punishment-history in Discord if it's a new punishment being added
        if (!isFromStartup) {
            DiscordUtils.addPunishmentToDiscord(punishment);
        }

        punishments.get(uuid).add(punishment);
    }

    /**
     * Removes an existing punishment from the player.
     *
     * @param uuid The player's UUID.
     * @param punishment The punishment being removed.
     */
    public static void removePunishment(UUID uuid, Punishment punishment) {
        punishments.get(uuid).remove(punishment);
    }

    /**
     * Applies passive effects to all players that are in Spawn.
     */
    public static void applySpawnBuffs() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isProtectedSpawnLocation(player.getLocation())) {
                if (AranarthUtils.getPlayer(player.getUniqueId()).isUsingSpawnBoost()) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 4));
                    player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 100, 2));
                }
            }
        }
    }

    /**
     * Provides the names for the potions that a player has.
     * Note the inner HashMap reflects only one single potion per outer HashMap.
     *
     * @param player The player.
     * @return The HashMap of names and the quantities of the associated potion.
     */
    public static HashMap<String, HashMap<ItemStack, Integer>> getPlayerPotionNames(Player player) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        HashMap<ItemStack, Integer> potions = aranarthPlayer.getPotions();
        HashMap<String, HashMap<ItemStack, Integer>> nameToPotionAmount = new HashMap<>();

        for (ItemStack potion : potions.keySet()) {
            String potionName = null;
            if (potion.getType() == Material.AIR) {
                potions.remove(potion);
                continue;
            }

            // If it is an mcMMO potion
            if (potion.hasItemMeta() && potion.getItemMeta().hasCustomName()) {
                Component customName = potion.getItemMeta().customName();
                potionName = PlainTextComponentSerializer.plainText().serialize(customName);
                if (potionName.isBlank()) {
                    AranarthCore.getInstance().getLogger().warning("Potion could not be serialized correctly - " + customName);
                    continue;
                }
            } else {
                PotionMeta meta = (PotionMeta) potion.getItemMeta();
                if (Objects.nonNull(meta)) {
                    potionName = addPotionConsumptionMethodToName(potion, ChatUtils.getFormattedItemName(meta.getBasePotionType().name()));
                }
            }
            HashMap<ItemStack, Integer> potionToAdd = new HashMap<>();
            potionToAdd.put(potion, potions.get(potion));
            nameToPotionAmount.put(potionName, potionToAdd);
        }
        return nameToPotionAmount;
    }

    /**
     * Provides the formatted name for a given potion.
     *
     * @param potion The potion item.
     * @param potionName The base name for the potion.
     * @return The formatted name for a given potion.
     */
    private static String addPotionConsumptionMethodToName(ItemStack potion, String potionName) {
        String[] partsOfName = potionName.split(" ");
        StringBuilder finalName = new StringBuilder();

        if (potionName.startsWith("Long")) {
            if (potion.getType() == Material.POTION) {
                finalName = new StringBuilder("Extended Potion of ");
            } else if (potion.getType() == Material.SPLASH_POTION) {
                finalName = new StringBuilder("Extended Splash Potion of ");
            } else if (potion.getType() == Material.LINGERING_POTION) {
                finalName = new StringBuilder("Extended Lingering Potion of ");
            }
        } else {
            if (potion.getType() == Material.POTION) {
                finalName = new StringBuilder("Potion of ");
            } else if (potion.getType() == Material.SPLASH_POTION) {
                finalName = new StringBuilder("Splash Potion of ");
            } else if (potion.getType() == Material.LINGERING_POTION) {
                finalName = new StringBuilder("Lingering Potion of ");
            }
        }

        // Handles formatting the actual potion name
        for (int i = 0; i < partsOfName.length; i++) {
            if (partsOfName[i].equals("Long") || partsOfName[i].equals("Strong") || partsOfName[i].equals("of")) {
                continue;
            } else {
                if (i == partsOfName.length - 1) {
                    finalName.append(partsOfName[i]);
                } else {
                    finalName.append(partsOfName[i]).append(" ");
                }
            }
        }

        if (potionName.startsWith("Strong")) {
            finalName.append(" II");
        }

        return finalName.toString();
    }

    /**
     * Provides the combined total number of potions that a given player has.
     * Includes potion from both the in-game rank, and Saint ranks.
     *
     * @param player The player.
     * @return The combined total number of potions that a given player has.
     */
    public static int getMaxPotionNum(Player player) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        int rankPotionNum = 0;
        int saintPotionNum = 0;

        if (aranarthPlayer.getRank() == 1) {
            rankPotionNum = 100;
        } else if (aranarthPlayer.getRank() == 2) {
            rankPotionNum = 200;
        } else if (aranarthPlayer.getRank() == 3) {
            rankPotionNum = 350;
        } else if (aranarthPlayer.getRank() == 4) {
            rankPotionNum = 500;
        } else if (aranarthPlayer.getRank() == 5) {
            rankPotionNum = 750;
        } else if (aranarthPlayer.getRank() == 6) {
            rankPotionNum = 1000;
        } else if (aranarthPlayer.getRank() == 7) {
            rankPotionNum = 1500;
        } else if (aranarthPlayer.getRank() == 8) {
            rankPotionNum = 2500;
        } else {
            rankPotionNum = 50;
        }

        if (aranarthPlayer.getSaintRank() == 1 || aranarthPlayer.getCouncilRank() == 1) {
            saintPotionNum = 500;
        }
        if (aranarthPlayer.getSaintRank() == 2 || aranarthPlayer.getCouncilRank() == 2) {
            saintPotionNum = 1000;
        }
        if (aranarthPlayer.getSaintRank() == 3 || aranarthPlayer.getCouncilRank() == 3) {
            saintPotionNum = 2500;
        }

        return rankPotionNum + saintPotionNum;
    }

    /**
     * Provides the current number of potions that the player has stored in their potions pouch.
     *
     * @param player The player.
     * @return The number of potions that the player has stored in their potions pouch.
     */
    public static int getPlayerStoredPotionNum(Player player) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        if (Objects.isNull(aranarthPlayer.getPotions()) || aranarthPlayer.getPotions().isEmpty()) {
            return 0;
        }

        int storedPotionNum = 0;
        for (int amount : aranarthPlayer.getPotions().values()) {
            storedPotionNum += amount;
        }
        return storedPotionNum;
    }

    /**
     * Provides the combined total number of Quiver slots that a given player has.
     * Includes quiver slots from both the in-game rank, and Saint ranks.
     *
     * @param player The player.
     * @return The combined total number of Quiver slots that a given player has.
     */
    public static int getMaxQuiverSize(Player player) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        int rankQuiverSlotNum = 0;
        int saintQuiverSlotNum = 0;

        if (aranarthPlayer.getRank() == 1) {
            rankQuiverSlotNum = 5;
        } else if (aranarthPlayer.getRank() == 2) {
            rankQuiverSlotNum = 9;
        } else if (aranarthPlayer.getRank() == 3) {
            rankQuiverSlotNum = 12;
        } else if (aranarthPlayer.getRank() == 4) {
            rankQuiverSlotNum = 18;
        } else if (aranarthPlayer.getRank() == 5) {
            rankQuiverSlotNum = 25;
        } else if (aranarthPlayer.getRank() == 6) {
            rankQuiverSlotNum = 30;
        } else if (aranarthPlayer.getRank() == 7) {
            rankQuiverSlotNum = 36;
        } else if (aranarthPlayer.getRank() == 8) {
            rankQuiverSlotNum = 45;
        } else {
            rankQuiverSlotNum = 3;
        }

        if (aranarthPlayer.getSaintRank() == 1 || aranarthPlayer.getCouncilRank() == 1) {
            saintQuiverSlotNum = 3;
        }
        if (aranarthPlayer.getSaintRank() == 2 || aranarthPlayer.getCouncilRank() == 2) {
            saintQuiverSlotNum = 6;
        }
        if (aranarthPlayer.getSaintRank() == 3 || aranarthPlayer.getCouncilRank() == 3) {
            saintQuiverSlotNum = 9;
        }

        return rankQuiverSlotNum + saintQuiverSlotNum;
    }

    /**
     * Provides the total number of player shops that a given player can create.
     *
     * @param player The player.
     * @return The total number of player shops that a given player can create.
     */
    public static int getMaxShopNum(Player player) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        int rankShopNum = 0;

        if (aranarthPlayer.getRank() == 3) {
            rankShopNum = 3;
        } else if (aranarthPlayer.getRank() == 4) {
            rankShopNum = 7;
        } else if (aranarthPlayer.getRank() == 5) {
            rankShopNum = 15;
        } else if (aranarthPlayer.getRank() == 6) {
            rankShopNum = 30;
        } else if (aranarthPlayer.getRank() == 7) {
            rankShopNum = 50;
        } else if (aranarthPlayer.getRank() == 8) {
            return -1;
        } else {
            rankShopNum = 0;
        }

        return rankShopNum;
    }

    /**
     * Determines if the player is currently blacklisting the given item.
     *
     * @param aranarthPlayer The aranarth player.
     * @param item The item that is attempting to be picked up.
     * @return 0 if the item should be deleted, 1 if the item should be ignored, -1 if the item is not blacklisted.
     */
    public static int getBlacklistMethod(Player player, AranarthPlayer aranarthPlayer, ItemStack item) {
        if (!player.hasPermission("aranarth.blacklist")) {
            return -1;
        }

        List<ItemStack> blacklistedItems = aranarthPlayer.getActivePresetItems();
        if (Objects.isNull(blacklistedItems) || blacklistedItems.isEmpty()) {
            return -1;
        }

        for (ItemStack blacklistedItem : blacklistedItems) {
            // Dropped berries are given a faster eat speed, so they no longer match a blacklisted stack that was not
            if (blacklistedItem.isSimilar(item) || CropUtils.isSameSeasonalItem(item, blacklistedItem) || CropUtils.isSameBerry(item, blacklistedItem)) {
                return aranarthPlayer.getBlacklistingMethod();
            }
        }
        return -1;
    }

    /**
     * Provides the value for the manual spawning of phantoms during the month of Obscurvor.
     *
     * @return The value for the manual spawning of phantoms during the month of Obscurvor.
     */
    public static int getPhantomSpawnDelay() {
        return phantomSpawnDelay;
    }

    /**
     * Updates the value for the manual spawning of phantoms during the month of Obscurvor.
     *
     * @param newPhantomSpawnDelay The new value for the manual spawning of phantoms during the month of Obscurvor.
     */
    public static void setPhantomSpawnDelay(int newPhantomSpawnDelay) {
        phantomSpawnDelay = newPhantomSpawnDelay;
    }

    /**
     * Provides all server boosts that are currently active.
     *
     * @return The HashMap of server boosts that are currently active.
     */
    public static HashMap<Boost, LocalDateTime> getServerBoosts() {
        return serverBoosts;
    }

    public static WorldEvent getActiveWorldEvent() {
        return activeWorldEvent;
    }

    public static void setActiveWorldEvent(WorldEvent event) {
        activeWorldEvent = event;
    }

    public static int getActiveWorldEventIntensity() {
        return activeWorldEventIntensity;
    }

    public static void setActiveWorldEventIntensity(int intensity) {
        activeWorldEventIntensity = intensity;
    }

    public static long getWorldEventStartTime() {
        return worldEventStartTime;
    }

    public static void setWorldEventStartTime(long time) {
        worldEventStartTime = time;
    }

    /**
     * Applies a new server boost or increases the duration of an existing server boost.
     *
     * @param boost The type of boost being applied. A null value signifies 24 hours.
     * @param duration The duration of the boost being applied.
     * @param uuid The username of the player that is applying the boost.
     */
    public static void addServerBoost(Boost boost, LocalDateTime duration, UUID uuid, boolean fromVoteShop) {
        String name = "";
        if (boost == Boost.MINER) {
            name = Lang.key("boost.name_miner");
        } else if (boost == Boost.HARVEST) {
            name = Lang.key("boost.name_harvest");
        } else if (boost == Boost.HUNTER) {
            name = Lang.key("boost.name_hunter");
        } else if (boost == Boost.CHI) {
            name = Lang.key("boost.name_chi");
        } else {
            name = Lang.key("boost.name_unspecified");
        }

        // A new boost will automatically apply for 24 hours
        if (Objects.isNull(duration)) {
            // SMP forwards the add to Survival, which applies it and syncs the end time back
            if (AranarthCore.isSmpServer() && NetworkManager.isActive()) {
                NetworkManager.getInstance().publishBoostAddRequest(boost.name(), uuid, fromVoteShop);
                return;
            }

            // Increase by 24 hours if it already exists i.e the same boost was purchased twice
            if (Objects.nonNull(serverBoosts.get(boost))) {
                LocalDateTime currentBoostEnd = serverBoosts.get(boost);
                LocalDateTime newBoostEnd = currentBoostEnd.plusDays(1);
                serverBoosts.put(boost, newBoostEnd);
            } else {
                // Create a new boost as it doesn't exist yet
                LocalDateTime now = LocalDateTime.now();
                LocalDateTime newBoostEnd = now.plusDays(1);
                serverBoosts.put(boost, newBoostEnd);
            }

            // Clear reminders so they fire again for the new/extended duration
            sentBoostReminders.remove(boost.name() + "_60");
            sentBoostReminders.remove(boost.name() + "_30");
            sentBoostReminders.remove(boost.name() + "_10");
            sentBoostReminders.remove(boost.name() + "_1");

            // Handles messages - only broadcast and notify Discord on the primary (Survival) server
            // to avoid duplicate messages when both servers independently receive a boost event.
            if (!AranarthCore.isSmpServer()) {
                String appliedKey;
                Object[] appliedArgs;
                if (Objects.isNull(uuid)) {
                    appliedKey = "boost.applied";
                    appliedArgs = new Object[]{"boost", name};
                    if (AranarthCore.isPublicServer()) {
                        DiscordUtils.updateBoostInDiscord(null, boost, true, fromVoteShop);
                    }
                } else {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
                    if (fromVoteShop) {
                        appliedKey = "boost.player_purchased";
                        appliedArgs = new Object[]{"player", aranarthPlayer.getNickname(), "boost", name};
                    } else {
                        appliedKey = "boost.player_applied";
                        appliedArgs = new Object[]{"player", aranarthPlayer.getNickname(), "boost", name};
                    }
                    if (AranarthCore.isPublicServer()) {
                        DiscordUtils.updateBoostInDiscord(uuid, boost, true, fromVoteShop);
                    }
                }
                Lang.broadcastLocal(appliedKey, appliedArgs);
                // Sync boost end-time to other servers so they apply effects without re-broadcasting
                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishLangBroadcast(appliedKey, appliedArgs);
                    LocalDateTime endTime = serverBoosts.get(boost);
                    if (Objects.nonNull(endTime)) {
                        NetworkManager.getInstance().publishBoostSync(boost.name(), endTime.toString(), false);
                    }
                }
                // Immediately persist to DB so the boost survives a crash within the 30-minute save window
                PersistenceUtils.saveBoosts();
            }
        } else {
            // Should only be called during server startup
            serverBoosts.put(boost, duration);
        }
    }

    /**
     * Removes the specified server boost.
     *
     * @param boost The boost being removed.
     */
    public static void removeServerBoost(Boost boost) {
        removeServerBoost(boost, false);
    }

    /**
     * Removes the specified server boost.
     *
     * @param boost The boost being removed.
     * @param fromNetwork True when called as a result of a network sync (prevents SMP from
     * re-forwarding a removal that Survival already initiated).
     */
    public static void removeServerBoost(Boost boost, boolean fromNetwork) {
        if (AranarthUtils.getServerBoosts().containsKey(boost)) {
            String name = "";
            if (boost == Boost.MINER) {
                name = Lang.key("boost.name_miner");
            } else if (boost == Boost.HARVEST) {
                name = Lang.key("boost.name_harvest");
            } else if (boost == Boost.HUNTER) {
                name = Lang.key("boost.name_hunter");
            } else if (boost == Boost.CHI) {
                name = Lang.key("boost.name_chi");
            } else {
                name = Lang.key("boost.name_unspecified");
            }
            if (!AranarthCore.isSmpServer()) {
                Lang.broadcast("boost.expired", "boost", name);
                if (AranarthCore.isPublicServer()) {
                    DiscordUtils.updateBoostInDiscord(null, boost, false, false);
                    DiscordUtils.sendBoostExpiredToDiscord(boost);
                }
                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishBoostSync(boost.name(), "", true);
                }
            } else if (!fromNetwork) {
                // SMP: forward the removal to Survival so it handles broadcast/Discord/persistence
                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishBoostSync(boost.name(), "", true);
                }
            }
            serverBoosts.remove(boost);
            sentBoostReminders.remove(boost.name() + "_60");
            sentBoostReminders.remove(boost.name() + "_30");
            sentBoostReminders.remove(boost.name() + "_10");
            sentBoostReminders.remove(boost.name() + "_1");
        }
    }

    /**
     * Provides the messages for all active server boosts, specifying the name and the remaining duration of the boost
     *
     * @return The formatted name of the boost as the key, and the remaining duration of the boost as the value.
     */
    public static HashMap<String, String> getActiveServerBoostsMessages() {
        HashMap<String, String> boostMessages = new HashMap<>();
        for (Boost boost : serverBoosts.keySet()) {
            LocalDateTime ldt = serverBoosts.get(boost);
            String name = "";
            if (boost == Boost.MINER) {
                name = Lang.key("boost.name_miner");
            } else if (boost == Boost.HARVEST) {
                name = Lang.key("boost.name_harvest");
            } else if (boost == Boost.HUNTER) {
                name = Lang.key("boost.name_hunter");
            } else if (boost == Boost.CHI) {
                name = Lang.key("boost.name_chi");
            } else {
                name = Lang.key("boost.name_unspecified");
            }
            boostMessages.put(ChatUtils.translateToColor(name), getRemainingBoostDuration(boost));
        }
        return boostMessages;
    }

    /**
     * Builds the tab list footer listing the active server boosts in the player's language.
     *
     * @param player The player viewing the tab list.
     * @return The footer text.
     */
    private static String buildBoostFooter(Player player) {
        StringBuilder boostFooter = new StringBuilder();
        for (Boost boost : serverBoosts.keySet()) {
            String color = switch (boost) {
                case MINER -> "&8";
                case HARVEST -> "&6";
                case HUNTER -> "&c";
                case CHI -> "&f";
            };
            String name = Lang.getFor(player, "boost.short_" + switch (boost) {
                case MINER -> "miner";
                case HARVEST -> "harvest";
                case HUNTER -> "hunter";
                case CHI -> "chi";
            });
            String duration = getRemainingBoostDuration(boost).replace("&e", "&e&o");
            if (!boostFooter.isEmpty()) {
                boostFooter.append("\n");
            }
            boostFooter.append(color).append("&o").append(name)
                    .append(" ").append(color).append("&o(").append(duration).append(color).append("&o)");
        }
        return boostFooter.toString();
    }

    /**
     * Provides a String containing the text value of the remaining amount of time for the currently applied boost.
     *
     * @param boost The boost.
     * @return The String containing the text value of the remaining amount of time for the currently applied boost.
     */
    private static String getRemainingBoostDuration(Boost boost) {
        LocalDateTime expiry = AranarthUtils.getServerBoosts().get(boost);

        Duration duration = Duration.between(LocalDateTime.now(), expiry);
        int minutes = (int) duration.toMinutes();
        int hours = minutes / 60;
        int days = minutes / 1440;

        int remainingHours = hours % 24;
        int remainingMinutes = minutes % 60;

        if (days > 0) {
            return "&e" + days + "d " + remainingHours + "h " + remainingMinutes + "m";
        } else if (hours > 0) {
            return "&e" + hours + "h " + remainingMinutes + "m";
        } else {
            return "&e" + minutes + "m";
        }
    }

    /**
     * Refreshes server boost functionality and deactivates them once they are no longer active.
     */
    public static void refreshServerBoosts() {
        List<Boost> toRemove = new ArrayList<>();
        for (Boost boost : serverBoosts.keySet()) {
            if (serverBoosts.get(boost).isBefore(LocalDateTime.now())) {
                toRemove.add(boost);
            }
        }
        for (Boost boost : toRemove) {
            String name = "";
            if (boost == Boost.MINER) {
                name = Lang.key("boost.name_miner");
            } else if (boost == Boost.HARVEST) {
                name = Lang.key("boost.name_harvest");
            } else if (boost == Boost.HUNTER) {
                name = Lang.key("boost.name_hunter");
            } else if (boost == Boost.CHI) {
                name = Lang.key("boost.name_chi");
            } else {
                name = Lang.key("boost.name_unspecified");
            }
            // Always clean up memory on every server
            serverBoosts.remove(boost);
            sentBoostReminders.remove(boost.name() + "_60");
            sentBoostReminders.remove(boost.name() + "_30");
            sentBoostReminders.remove(boost.name() + "_10");
            sentBoostReminders.remove(boost.name() + "_1");
            // Only Survival broadcasts and notifies Discord/network
            if (!AranarthCore.isSmpServer()) {
                Lang.broadcast("boost.expired", "boost", name);
                if (AranarthCore.isPublicServer()) {
                    DiscordUtils.updateBoostInDiscord(null, boost, false, false);
                    DiscordUtils.sendBoostExpiredToDiscord(boost);
                }
                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishBoostSync(boost.name(), "", true);
                }
            }
        }

        // Send reminder messages at 60, 30, 10, and 1 minute remaining (Discord only at 60)
        for (Boost boost : serverBoosts.keySet()) {
            String name = "";
            if (boost == Boost.MINER) {
                name = Lang.key("boost.name_miner");
            } else if (boost == Boost.HARVEST) {
                name = Lang.key("boost.name_harvest");
            } else if (boost == Boost.HUNTER) {
                name = Lang.key("boost.name_hunter");
            } else if (boost == Boost.CHI) {
                name = Lang.key("boost.name_chi");
            } else {
                name = Lang.key("boost.name_unspecified");
            }

            Duration remaining = Duration.between(LocalDateTime.now(), serverBoosts.get(boost));
            long minutesLeft = remaining.toMinutes();

            int[] thresholds = {60, 30, 10, 1};
            String[] labels = {Lang.key("boost.time_hour"), Lang.key("boost.time_30_minutes"), Lang.key("boost.time_10_minutes"), Lang.key(
                    "boost.time_minute")};
            String[] discordLabels = {"1 hour", null, null, null};
            for (int i = 0; i < thresholds.length; i++) {
                String key = boost.name() + "_" + thresholds[i];
                if (minutesLeft == thresholds[i] && !sentBoostReminders.contains(key)) {
                    sentBoostReminders.add(key);
                    if (!AranarthCore.isSmpServer()) {
                        Lang.broadcast("boost.expires_in", "boost", name, "time", labels[i]);
                        if (Objects.nonNull(discordLabels[i]) && AranarthCore.isPublicServer()) {
                            DiscordUtils.sendBoostReminderToDiscord(boost, discordLabels[i]);
                        }
                    }
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        int domVol = getPlayer(player.getUniqueId()).getDominionSoundVolume();
                        if (domVol > 0) {
                            player.playSound(player.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_0, domVol / 100f, 0.7f);
                        }
                    }
                }
            }
        }

        if (serverBoosts.containsKey(Boost.MINER)) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 220, 1));
            }
        }
        if (serverBoosts.containsKey(Boost.HUNTER) || serverBoosts.containsKey(Boost.CHI)) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 220, 1));
            }
        }
    }

    /**
     * Provides the HashMap of all UUIDs and the lists of Materials that they are compressing.
     *
     * @return The HashMap of all UUIDs and the lists of Materials that they are compressing.
     */
    public static HashMap<UUID, List<Material>> getCompressibleTypes() {
        return compressibleTypes;
    }

    /**
     * Adds the material to the player's list of compressible items.
     *
     * @param uuid The UUID of the player.
     * @param material The Material that is being added to their list.
     */
    public static void addCompressibleItem(UUID uuid, Material material) {
        List<Material> materials = new ArrayList<>();
        if (compressibleTypes.containsKey(uuid)) {
            materials = compressibleTypes.get(uuid);
        }
        // Avoid duplicate entry of materials
        if (materials.contains(material)) {
            return;
        }
        materials.add(material);
        compressibleTypes.put(uuid, materials);
    }

    /**
     * Removes the material from the player's list of compressible items.
     *
     * @param uuid The UUID of the player.
     * @param material The Material that is being removed to their list.
     */
    public static void removeCompressibleItem(UUID uuid, Material material) {
        if (compressibleTypes.containsKey(uuid)) {
            List<Material> materials = compressibleTypes.get(uuid);
            materials.remove(material);
            compressibleTypes.put(uuid, materials);
        }
    }

    /**
     * Determines if the Material is in the player's list of compressible items.
     *
     * @param uuid The UUID of the player.
     * @param material The Material that is being verified.
     */
    public static boolean isItemBeingCompressed(UUID uuid, Material material) {
        if (compressibleTypes.containsKey(uuid)) {
            if (compressibleTypes.get(uuid).contains(material)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Confirms if the input ItemStack is a compressible item.
     *
     * @param item The item that is being verified.
     * @param shouldCheckItemMeta Whether the method should be checking itemMeta.
     * @return Confirmation if the input item is compressible.
     */
    public static boolean isCompressible(ItemStack item, boolean shouldCheckItemMeta) {
        if (shouldCheckItemMeta) {
            if (item.hasItemMeta() && !item.getItemMeta().getPersistentDataContainer().getKeys().isEmpty()) {
                return false;
            }
        }

        Material type = item.getType();
        return type == Material.COAL || type == Material.RAW_COPPER || type == Material.COPPER_NUGGET
                || type == Material.COPPER_INGOT || type == Material.RAW_IRON || type == Material.IRON_NUGGET
                || type == Material.IRON_INGOT || type == Material.RAW_GOLD || type == Material.GOLD_NUGGET
                || type == Material.GOLD_INGOT || type == Material.REDSTONE || type == Material.LAPIS_LAZULI
                || type == Material.DIAMOND || type == Material.EMERALD || type == Material.NETHERITE_INGOT
                || type == Material.AMETHYST_SHARD || type == Material.RESIN_CLUMP || type == Material.GLOWSTONE_DUST
                || type == Material.WHEAT || type == Material.MELON_SLICE || type == Material.DRIED_KELP
                || type == Material.SUGAR_CANE || type == Material.HONEYCOMB || type == Material.SLIME_BALL
                || type == Material.BONE_MEAL || type == Material.SNOWBALL || type == Material.CLAY_BALL
                || type == Material.QUARTZ || type == Material.BAMBOO;
    }

    /**
     * Enables the compressor for all Materials.
     *
     * @param uuid The player's UUID.
     */
    public static void compressAllMaterials(UUID uuid) {
        addCompressibleItem(uuid, Material.COAL);
        addCompressibleItem(uuid, Material.RAW_COPPER);
        addCompressibleItem(uuid, Material.COPPER_NUGGET);
        addCompressibleItem(uuid, Material.COPPER_INGOT);
        addCompressibleItem(uuid, Material.RAW_IRON);
        addCompressibleItem(uuid, Material.IRON_NUGGET);
        addCompressibleItem(uuid, Material.IRON_INGOT);
        addCompressibleItem(uuid, Material.RAW_GOLD);
        addCompressibleItem(uuid, Material.GOLD_NUGGET);
        addCompressibleItem(uuid, Material.GOLD_INGOT);
        addCompressibleItem(uuid, Material.REDSTONE);
        addCompressibleItem(uuid, Material.LAPIS_LAZULI);
        addCompressibleItem(uuid, Material.DIAMOND);
        addCompressibleItem(uuid, Material.EMERALD);
        addCompressibleItem(uuid, Material.NETHERITE_INGOT);
        addCompressibleItem(uuid, Material.AMETHYST_SHARD);
        addCompressibleItem(uuid, Material.RESIN_CLUMP);
        addCompressibleItem(uuid, Material.GLOWSTONE_DUST);
        addCompressibleItem(uuid, Material.WHEAT);
        addCompressibleItem(uuid, Material.MELON_SLICE);
        addCompressibleItem(uuid, Material.DRIED_KELP);
        addCompressibleItem(uuid, Material.SUGAR_CANE);
        addCompressibleItem(uuid, Material.HONEYCOMB);
        addCompressibleItem(uuid, Material.SLIME_BALL);
        addCompressibleItem(uuid, Material.BONE_MEAL);
        addCompressibleItem(uuid, Material.SNOWBALL);
        addCompressibleItem(uuid, Material.CLAY_BALL);
        addCompressibleItem(uuid, Material.QUARTZ);
        addCompressibleItem(uuid, Material.BAMBOO);
    }

    /**
     * Toggles the player's compressor on or off and notifies them.
     *
     * @param player The player toggling their compressor.
     * @return The new compressor state.
     */
    public static boolean toggleCompressor(Player player) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        boolean enabled = !aranarthPlayer.isCompressingItems();
        aranarthPlayer.setCompressingItems(enabled);
        setPlayer(player.getUniqueId(), aranarthPlayer);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, enabled ? "toggle.compressor_enabled" : "toggle.compressor_disabled")));
        return enabled;
    }

    /**
     * Toggles the player's blacklist on or off and notifies them.
     *
     * @param player The player toggling their blacklist.
     * @return The new blacklisting method.
     */
    public static int toggleBlacklist(Player player) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        int method = aranarthPlayer.getBlacklistingMethod() != -1 ? -1 : aranarthPlayer.getLastActiveBlacklistingMethod();
        setBlacklistMethod(player, method);
        return method;
    }

    /**
     * Sets the player's blacklisting method and notifies them.
     *
     * @param player The player updating their blacklist.
     * @param method The new blacklisting method (0 = ignore, 1 = trash, -1 = off).
     */
    public static void setBlacklistMethod(Player player, int method) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        aranarthPlayer.setBlacklistingMethod(method);
        setPlayer(player.getUniqueId(), aranarthPlayer);
        String key = method == 0 ? "toggle.blacklist_ignore" : method == 1 ? "toggle.blacklist_trash" : "toggle.blacklist_off";
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, key)));
    }

    /**
     * Disables the compressor for all Materials.
     *
     * @param uuid The player's UUID.
     */
    public static void stopCompressingAllMaterials(UUID uuid) {
        removeCompressibleItem(uuid, Material.COAL);
        removeCompressibleItem(uuid, Material.RAW_COPPER);
        removeCompressibleItem(uuid, Material.COPPER_NUGGET);
        removeCompressibleItem(uuid, Material.COPPER_INGOT);
        removeCompressibleItem(uuid, Material.RAW_IRON);
        removeCompressibleItem(uuid, Material.IRON_NUGGET);
        removeCompressibleItem(uuid, Material.IRON_INGOT);
        removeCompressibleItem(uuid, Material.RAW_GOLD);
        removeCompressibleItem(uuid, Material.GOLD_NUGGET);
        removeCompressibleItem(uuid, Material.GOLD_INGOT);
        removeCompressibleItem(uuid, Material.REDSTONE);
        removeCompressibleItem(uuid, Material.LAPIS_LAZULI);
        removeCompressibleItem(uuid, Material.DIAMOND);
        removeCompressibleItem(uuid, Material.EMERALD);
        removeCompressibleItem(uuid, Material.NETHERITE_INGOT);
        removeCompressibleItem(uuid, Material.AMETHYST_SHARD);
        removeCompressibleItem(uuid, Material.RESIN_CLUMP);
        removeCompressibleItem(uuid, Material.GLOWSTONE_DUST);
        removeCompressibleItem(uuid, Material.WHEAT);
        removeCompressibleItem(uuid, Material.MELON_SLICE);
        removeCompressibleItem(uuid, Material.DRIED_KELP);
        removeCompressibleItem(uuid, Material.SUGAR_CANE);
        removeCompressibleItem(uuid, Material.HONEYCOMB);
        removeCompressibleItem(uuid, Material.SLIME_BALL);
        removeCompressibleItem(uuid, Material.BONE_MEAL);
        removeCompressibleItem(uuid, Material.SNOWBALL);
        removeCompressibleItem(uuid, Material.CLAY_BALL);
        removeCompressibleItem(uuid, Material.QUARTZ);
        removeCompressibleItem(uuid, Material.BAMBOO);
    }

    /**
     * Provides the list of crates that are currently in use.
     *
     * @return The list of crates that are currently in use.
     */
    public static List<CrateType> getCratesInUse() {
        return cratesInUse;
    }

    /**
     * Adds the crate to be in use.
     *
     * @param type The type of crate.
     */
    public static void addCrateInUse(CrateType type) {
        cratesInUse.add(type);
    }

    /**
     * Removes the crate from being in use.
     *
     * @param type The type of crate.
     */
    public static void removeCrateFromUse(CrateType type) {
        cratesInUse.remove(type);
    }

    /**
     * Updates the name, location, and/or icon of an existing warp.
     *
     * @param warpName The new name to be used for the warp.
     * @param direction The Location containing the direction of the warp to be used.
     * @param icon The Material that will be displayed for the warp.
     */
    public static void updateWarp(String warpName, Location direction, Material icon) {
        for (int i = 0; i < warps.size(); i++) {
            if (warps.get(i).getLocation().getBlockX() == direction.getBlockX()
                    && warps.get(i).getLocation().getBlockY() == direction.getBlockY()
                    && warps.get(i).getLocation().getBlockZ() == direction.getBlockZ()) {
                if (!warps.get(i).getName().equals(warpName)) {
                    continue;
                }

                Home updatedWarp = new Home(warpName, direction, icon);
                warps.set(i, updatedWarp);
            }
        }
    }

    /**
     * Updates the name, location, and/or icon of an existing home.
     *
     * @param player The player updating the home.
     * @param homeName The new name to be used for the home.
     * @param direction The Location containing the direction of the home to be used.
     * @param icon The Material that will be displayed for the home.
     */
    public static void updateHome(Player player, String homeName, Location direction, Material icon) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        List<Home> homes = aranarthPlayer.getHomes();
        for (int i = 0; i < homes.size(); i++) {
            if (homes.get(i).getLocation().getBlockX() == direction.getBlockX()
                    && homes.get(i).getLocation().getBlockY() == direction.getBlockY()
                    && homes.get(i).getLocation().getBlockZ() == direction.getBlockZ()) {
                // Prevents bug where incorrect home icon updates when they share the same location
                if (!homes.get(i).getName().equals(homeName)) {
                    continue;
                }

                // Preserve the existing worldName so cross-server homes are not reset to "world"
                Home updatedHome = new Home(homeName, direction, icon, homes.get(i).getWorldName());
                homes.set(i, updatedHome);
                aranarthPlayer.setHomes(homes);
                setPlayer(player.getUniqueId(), aranarthPlayer);
            }
        }
    }

    /**
     * Removes all LockedContainers for players that have been inactive for 90 days.
     */
    public static void removeInactiveLockedContainers() {
        List<Integer> toRemove = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        if (Objects.isNull(lockedContainers)) {
            return;
        }

        for (int i = 0; i < lockedContainers.size(); i++) {
            LockedContainer locked = lockedContainers.get(i);
            OfflinePlayer player = Bukkit.getOfflinePlayer(locked.getOwner());
            LocalDateTime localDateTime = null;
            Instant lastPlayed = Instant.ofEpochMilli(player.getLastPlayed());
            localDateTime = LocalDateTime.ofInstant(lastPlayed, ZoneId.systemDefault());
            if (!player.isOnline() && localDateTime.isBefore(now.minusDays(90))) {
                toRemove.add(i);
            }
        }

        // Going in reverse to avoid deleting incorrect ones
        for (int i = lockedContainers.size() - 1; i > 0; i--) {
            if (toRemove.contains(i)) {
                lockedContainers.remove(i);
            }
        }
    }

    /**
     * Provides the HashMap of Shop Locations.
     *
     * @return The HashMap of Shop Locations.
     */
    public static HashMap<UUID, Location> getShopLocations() {
        return shopLocations;
    }

    /**
     * Creates a new Shop Location that can be teleported to.
     *
     * @param uuid The shop owner's UUID.
     * @param location The location of the shop's home.
     */
    public static void createShopLocation(UUID uuid, Location location) {
        shopLocations.put(uuid, location);
    }

    /**
     * Deletes an existing Shop Location.
     *
     * @param uuid The shop owner's UUID.
     */
    public static void deleteShopLocation(UUID uuid) {
        shopLocations.remove(uuid);
    }

    /**
     * Provides the HashMap of shop island centers (UUID - {centerX, centerZ}).
     *
     * @return The HashMap of shop island centers.
     */
    public static HashMap<UUID, int[]> getShopIslandCenters() {
        return shopIslandCenters;
    }

    /**
     * Registers the island center coordinates for the given player.
     *
     * @param uuid The shop owner's UUID.
     * @param centerX The X coordinate of the island center in the shops world.
     * @param centerZ The Z coordinate of the island center in the shops world.
     */
    public static void addShopIslandCenter(UUID uuid, int centerX, int centerZ) {
        shopIslandCenters.put(uuid, new int[]{centerX, centerZ});
    }

    /**
     * Removes the island center registration for the given player.
     *
     * @param uuid The shop owner's UUID.
     */
    public static void removeShopIslandCenter(UUID uuid) {
        shopIslandCenters.remove(uuid);
    }

    /**
     * Returns the full shop names map.
     */
    public static HashMap<UUID, String> getShopNames() {
        return shopNames;
    }

    /**
     * Returns the custom name for the given shop owner, or the provided default if none is set.
     */
    public static String getShopName(UUID uuid, String defaultName) {
        return shopNames.getOrDefault(uuid, defaultName);
    }

    /**
     * Sets a custom display name for the given player's shop.
     */
    public static void setShopName(UUID uuid, String name) {
        shopNames.put(uuid, name);
    }

    /**
     * Removes the custom shop name for the given player.
     */
    public static void removeShopName(UUID uuid) {
        shopNames.remove(uuid);
    }

    /**
     * Provides the current island counter (total islands ever created, never decremented on deletion).
     *
     * @return The island counter.
     */
    public static int getShopIslandCounter() {
        return shopIslandCounter;
    }

    /**
     * Sets the island counter (used during persistence load).
     *
     * @param counter The counter value to restore.
     */
    public static void setShopIslandCounter(int counter) {
        shopIslandCounter = counter;
    }

    /**
     * Increments and returns the next island index, then advances the counter.
     *
     * @return The island index to use for the new island.
     */
    public static int claimNextShopIslandIndex() {
        return shopIslandCounter++;
    }

    /**
     * Returns the full collaborator map.
     */
    public static HashMap<UUID, Set<UUID>> getShopCollaborators() {
        return shopCollaborators;
    }

    /**
     * Returns the set of collaborator UUIDs for the given shop owner.
     */
    public static Set<UUID> getCollaboratorsForOwner(UUID ownerUuid) {
        return shopCollaborators.getOrDefault(ownerUuid, new HashSet<>());
    }

    /**
     * Adds a collaborator to the given owner's shop and updates the reverse lookup.
     */
    public static void addShopCollaborator(UUID ownerUuid, UUID collaboratorUuid) {
        shopCollaborators.computeIfAbsent(ownerUuid, k -> new HashSet<>()).add(collaboratorUuid);
        collaboratorShop.put(collaboratorUuid, ownerUuid);
    }

    /**
     * Removes a collaborator from the given owner's shop and clears the reverse lookup.
     */
    public static boolean removeShopCollaborator(UUID ownerUuid, UUID collaboratorUuid) {
        Set<UUID> collaborators = shopCollaborators.get(ownerUuid);
        if (Objects.isNull(collaborators)) {
            return false;
        }
        boolean removed = collaborators.remove(collaboratorUuid);
        if (removed) {
            collaboratorShop.remove(collaboratorUuid);
        }
        if (collaborators.isEmpty()) {
            shopCollaborators.remove(ownerUuid);
        }
        return removed;
    }

    /**
     * Returns whether the given player UUID is a collaborator on the given owner's shop.
     */
    public static boolean isShopCollaborator(UUID ownerUuid, UUID playerUuid) {
        Set<UUID> collaborators = shopCollaborators.get(ownerUuid);
        return Objects.nonNull(collaborators) && collaborators.contains(playerUuid);
    }

    /**
     * Returns the owner UUID of the shop the given player is a collaborator on, or null if none.
     */
    public static UUID getCollaboratorShopOwner(UUID playerUuid) {
        return collaboratorShop.get(playerUuid);
    }

    /**
     * Returns whether the given player is a collaborator on any shop.
     */
    public static boolean isCollaboratorOnAnyShop(UUID playerUuid) {
        return collaboratorShop.containsKey(playerUuid);
    }

    /**
     * Removes all collaborator entries for the given owner and clears their reverse lookups.
     */
    public static void removeAllShopCollaborators(UUID ownerUuid) {
        Set<UUID> collaborators = shopCollaborators.remove(ownerUuid);
        if (Objects.nonNull(collaborators)) {
            for (UUID collab : collaborators) {
                collaboratorShop.remove(collab);
            }
        }
    }

    /**
     * Returns the owner UUID that has a pending invite for the given invitee, or null if none.
     */
    public static UUID getPendingShopInvite(UUID inviteeUuid) {
        return pendingShopInvites.get(inviteeUuid);
    }

    /**
     * Records a pending shop invite from the given owner to the given invitee.
     */
    public static void setPendingShopInvite(UUID inviteeUuid, UUID ownerUuid) {
        pendingShopInvites.put(inviteeUuid, ownerUuid);
    }

    /**
     * Removes the pending shop invite for the given invitee.
     */
    public static void removePendingShopInvite(UUID inviteeUuid) {
        pendingShopInvites.remove(inviteeUuid);
    }

    /**
     * Plays the standard notification ping sound for a player.
     *
     * @param player The player to play the sound for.
     */
    public static void playPingSound(Player player) {
        player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1F, 1F);
    }

    /**
     * Plays the donation sound for all online players on this server.
     */
    public static void playDonationSound() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 1F, ThreadLocalRandom.current().nextFloat(1.2F, 1.6F));
        }
    }

    /**
     * Plays the donation sound for all online players across the network.
     */
    public static void playNetworkDonationSound() {
        playDonationSound();
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishSoundAll("minecraft:entity.player.levelup", 1F, ThreadLocalRandom.current().nextFloat(1.2F, 1.6F));
        }
    }

    /**
     * Plays the jingle when a player sends or receives a teleport request.
     *
     * @param player The player that sent or received the request.
     */
    public static void playTeleportSound(Player player) {
        Sound sound = Sound.BLOCK_NOTE_BLOCK_HARP;
        new BukkitRunnable() {
            int runs = 0;

            @Override
            public void run() {
                float pitch = 1.5F;

                switch (runs) {
                    case 0 -> pitch = 1.5F;
                    case 1 -> pitch = 1.25F;
                    case 2 -> pitch = 1.5F;
                    case 3 -> pitch = 2F;
                    default -> {
                        pitch = 0;
                    }
                }

                // No sound
                if (pitch != 0) {
                    player.playSound(player, sound, 1F, pitch);
                }

                if (runs == 5) {
                    cancel();
                }
                runs++;
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0, 3); // Runs every 3 ticks
    }

    /**
     * Handles logic to update how the tab list displays
     */
    public static void updateTab() {
        List<Player> onlinePlayers = new ArrayList<>(Bukkit.getOnlinePlayers());

        int onlineNum = (int) onlinePlayers.stream()
                .filter(player -> {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    return !aranarthPlayer.isVanished();
                })
                .count();

        // Include non-vanished players on other servers in the displayed count
        if (NetworkManager.isActive()) {
            onlineNum += (int) NetworkManager.getInstance().getRemoteRoster().values().stream()
                    .filter(np -> !np.isVanished())
                    .count();
        }

        int day = AranarthUtils.getDay();
        String weekday = DateUtils.provideWeekdayName(AranarthUtils.getWeekday());
        String month = DateUtils.provideMonthName(AranarthUtils.getMonth());
        int year = AranarthUtils.getYear();
        String tps = String.format("%.1f", Bukkit.getServer().getTPS()[0]);

        // Header / Footer
        for (Player player : onlinePlayers) {
            String dateLine = Lang.getFor(player, "tab.date", "weekday", weekday, "day", DateUtils.getDayNumWithSuffix(player, day), "month", month, "year",
                    year);
            String infoLine = Lang.getFor(player, onlineNum == 1 ? "tab.info_one" : "tab.info_many", "count", onlineNum, "tps", tps);
            player.setPlayerListHeader(ChatUtils.translateToColor(Lang.getFor(player, "tab.header", "date", dateLine, "info", infoLine)));
            player.setPlayerListFooter(ChatUtils.translateToColor(buildBoostFooter(player)));
        }

        // Handle vanish visibility
        for (Player player : onlinePlayers) {
            for (Player hiddenPlayer : onlinePlayers) {
                AranarthPlayer hiddenAranarthPlayer = AranarthUtils.getPlayer(hiddenPlayer.getUniqueId());

                if (hiddenAranarthPlayer.isVanished()) {
                    if (player.hasPermission("aranarth.vanish.see")) {
                        player.showPlayer(AranarthCore.getInstance(), hiddenPlayer);
                    } else {
                        player.hidePlayer(AranarthCore.getInstance(), hiddenPlayer);
                    }
                } else {
                    // Always show non-vanished players
                    player.showPlayer(AranarthCore.getInstance(), hiddenPlayer);
                }
            }
        }

        // Collect non-vanished remote players for the combined sort
        List<NetworkPlayer> remotePlayers = new ArrayList<>();
        if (NetworkManager.isActive()) {
            for (NetworkPlayer np : NetworkManager.getInstance().getRemoteRoster().values()) {
                if (!np.isVanished()) {
                    remotePlayers.add(np);
                }
            }
        }

        // Build a unified sorted list so that both local and remote players share
        // a single rank-ordered sequence. Sort keys (all descending):
        //   1. roleGroup  - council(5) > architect(4) > saint(3) > avatar(2) > regular(1)
        //   2. roleTier   - councilRank/saintRank/architectRank within the same group
        //   3. playerRank - game rank (8-0) as tiebreaker within the same role+tier
        //   4. name       - alphabetical (ascending), so players with the same ranks stay in a consistent order
        // Vanished local players are included so that players who can see them have them in the right group
        record SortEntry(int roleGroup, int roleTier, int playerRank, String name, Player localPlayer, NetworkPlayer remotePlayer, boolean vanished) {

        }

        List<SortEntry> combined = new ArrayList<>();
        for (Player p : onlinePlayers) {
            AranarthPlayer ap = getPlayer(p.getUniqueId());
            if (Objects.nonNull(ap)) {
                int[] fields = computeSortFields(p.getUniqueId(), ap.getCouncilRank(), ap.getArchitectRank(), ap.getSaintRank(), ap.getRank());
                String name = Objects.nonNull(ap.getNickname()) && !ap.getNickname().isEmpty() ? ap.getNickname() : p.getName();
                combined.add(new SortEntry(fields[0], fields[1], fields[2], ChatUtils.stripColorFormatting(name), p, null, ap.isVanished()));
            }
        }
        for (NetworkPlayer np : remotePlayers) {
            int[] fields = computeSortFields(np.getUuid(), np.getCouncilRank(), np.getArchitectRank(), np.getSaintRank(), np.getRank());
            String name = Objects.nonNull(np.getNickname()) && !np.getNickname().isEmpty() ? np.getNickname() : np.getUsername();
            combined.add(new SortEntry(fields[0], fields[1], fields[2], ChatUtils.stripColorFormatting(name), null, np, false));
        }

        // Sort highest priority first across all servers combined
        combined.sort((a, b) -> {
            if (a.roleGroup() != b.roleGroup()) {
                return Integer.compare(b.roleGroup(), a.roleGroup());
            }
            if (a.roleTier() != b.roleTier()) {
                return Integer.compare(b.roleTier(), a.roleTier());
            }
            if (a.playerRank() != b.playerRank()) {
                return Integer.compare(b.playerRank(), a.playerRank());
            }
            return a.name().compareToIgnoreCase(b.name());
        });

        // Apply display names. The list name set here uses the default prefix styles, and is overridden below for
        // any viewer who has chosen their own prefix styles.
        Map<UUID, ChatPrefix> localPrefixes = new LinkedHashMap<>();
        Map<UUID, String> localSuffixes = new HashMap<>();
        // Vanished players are formatted too, as those who can see them would otherwise see a plain name.
        // Who sees a vanished player at all is decided by the vanish visibility above and the tab layout below
        for (SortEntry entry : combined) {
            if (Objects.nonNull(entry.localPlayer())) {
                Player player = entry.localPlayer();
                UUID uuid = player.getUniqueId();
                ChatPrefix prefix = ChatPrefix.of(player);
                String suffix = "";
                AranarthPlayer aranarthPlayer = getPlayer(uuid);
                if (isAfk(aranarthPlayer)) {
                    suffix += " &7[AFK]";
                }
                int ping = player.getPing();
                if (ping <= 150) {
                    suffix += " &8[&a" + ping + "ms&8]";
                } else if (ping <= 250) {
                    suffix += " &8[&e" + ping + "ms&8]";
                } else {
                    suffix += " &8[&c" + ping + "ms&8]";
                }
                localPrefixes.put(uuid, prefix);
                localSuffixes.put(uuid, suffix);
                player.setPlayerListName(ChatUtils.translateToColor(prefix.formatName(PrefixStyle.defaults()) + suffix));
            }
        }

        // Builds every tab name in each set of prefix styles that a viewer uses
        Map<String, Map<UUID, String>> displayNamesByStyles = new HashMap<>();
        Function<PrefixStyle[], Map<UUID, String>> getDisplayNames = styles -> displayNamesByStyles.computeIfAbsent(
                PrefixStyle.encode(styles[0], styles[1], styles[2]), k -> {
                    Map<UUID, String> names = new HashMap<>();
                    for (Map.Entry<UUID, ChatPrefix> local : localPrefixes.entrySet()) {
                        names.put(local.getKey(), ChatUtils.translateToColor(
                                local.getValue().formatName(styles) + localSuffixes.get(local.getKey())));
                    }
                    for (NetworkPlayer np : remotePlayers) {
                        names.put(np.getUuid(), NetworkTabManager.buildDisplayName(np, styles));
                    }
                    return names;
                });

        // Sends each viewer with custom prefix styles their own version of every tab name. Viewers who just
        // went back to the default styles are sent the default names once, replacing their old overrides.
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            PrefixStyle[] styles = getPrefixStyles(viewer);
            if (Arrays.equals(styles, PrefixStyle.defaults())) {
                if (!customTabViewers.remove(viewer.getUniqueId())) {
                    continue;
                }
            } else {
                customTabViewers.add(viewer.getUniqueId());
            }
            NetworkTabManager.sendDisplayNames(viewer, getDisplayNames.apply(styles));
        }

        // Arranges each viewer's tab list into groups based on where each player is, keeping the rank order within each group.
        // The names each viewer sees are used to size the group dividers to the width of the columns.
        List<TabLayoutUtils.TabMember> members = new ArrayList<>();
        for (SortEntry entry : combined) {
            if (Objects.nonNull(entry.localPlayer())) {
                members.add(new TabLayoutUtils.TabMember(entry.localPlayer().getUniqueId(),
                        TabGroup.fromWorld(entry.localPlayer().getWorld().getName()), entry.vanished()));
            } else {
                members.add(new TabLayoutUtils.TabMember(entry.remotePlayer().getUuid(), entry.remotePlayer().getTabGroup(), false));
            }
        }
        TabLayoutUtils.applyLayout(members, Bukkit.getOnlinePlayers(), viewer -> getDisplayNames.apply(getPrefixStyles(viewer)));
    }

    /**
     * Returns the three sort keys used for tab-list ordering: [roleGroup, roleTier, playerRank].
     * Role groups (descending priority): council=5, architect=4, saint=3, avatar=2, regular=1.
     * Within the same group, roleTier distinguishes council/saint tiers.
     * playerRank is used as the final tiebreaker.
     */
    private static int[] computeSortFields(UUID uuid, int councilRank, int architectRank, int saintRank, int rank) {
        if (councilRank >= 1) {
            return new int[]{5, councilRank, rank};
        }
        if (architectRank >= 1) {
            return new int[]{4, architectRank, rank};
        }
        if (saintRank >= 1) {
            return new int[]{3, saintRank, rank};
        }
        Avatar currentAvatar = AvatarUtils.getCurrentAvatar();
        if (Objects.nonNull(currentAvatar) && uuid.equals(currentAvatar.getUuid())) {
            return new int[]{2, 0, rank};
        }
        return new int[]{1, 0, rank};
    }

    /**
     * Provides the roman numeral equivalent of the input level.
     *
     * @param level The level of the essence.
     * @return The roman numeral equivalent of the input level.
     */
    public static String getEssenceLevelInNumerals(int level) {
        String levelLetter = "I";
        if (level == 2) {
            return "II";
        } else if (level == 3) {
            return "III";
        } else if (level == 4) {
            return "IV";
        } else if (level == 5) {
            return "V";
        }
        return levelLetter;
    }

    /**
     * Returns the essence type string on an item.
     *
     * @param item The item to inspect.
     * @return The essence type (e.g. "essence_beheading"), or null if the item has no essence.
     */
    public static String getEssenceType(ItemStack item) {
        if (Objects.isNull(item) || !item.hasItemMeta()) {
            return null;
        }
        if (item.getItemMeta().getPersistentDataContainer().has(LEGACY_INCANTATION_TYPE, PersistentDataType.STRING)) {
            migrateEssenceItem(item);
        }
        return item.getItemMeta().getPersistentDataContainer().get(ESSENCE_TYPE, PersistentDataType.STRING);
    }

    public static boolean hasEssence(ItemStack item, String essence) {
        return essence.equals(getEssenceType(item));
    }

    /**
     * Provides
     *
     * @param item The item.
     * @return The level of the applied essence. -1 if the level is not determined.
     */
    public static int getEssenceLevel(ItemStack item) {
        if (Objects.isNull(item) || !item.hasItemMeta()) {
            return -1;
        }
        if (item.getItemMeta().getPersistentDataContainer().has(LEGACY_INCANTATION_TYPE, PersistentDataType.STRING)) {
            migrateEssenceItem(item);
        }
        if (item.getItemMeta().getPersistentDataContainer().has(ESSENCE_LEVEL, PersistentDataType.INTEGER)) {
            return item.getItemMeta().getPersistentDataContainer().get(ESSENCE_LEVEL, PersistentDataType.INTEGER);
        }
        return -1;
    }

    // Legacy PDC keys from before the Incantation - Essence rename
    private static final NamespacedKey LEGACY_INCANTATION_TYPE = new NamespacedKey(AranarthCore.getInstance(), "incantation_type");
    private static final NamespacedKey LEGACY_INCANTATION_LEVEL = new NamespacedKey(AranarthCore.getInstance(), "incantation_level");

    /**
     * Migrates a single item from the old Incantation PDC keys/values to the new Essence ones.
     *
     * @param item The item to migrate.
     * @return Whether the item was migrated.
     */
    public static boolean migrateEssenceItem(ItemStack item) {
        if (Objects.isNull(item) || item.getType() == Material.AIR || !item.hasItemMeta()) {
            return false;
        }

        NamespacedKey oldTypeKey = LEGACY_INCANTATION_TYPE;
        NamespacedKey oldLevelKey = LEGACY_INCANTATION_LEVEL;

        ItemMeta meta = item.getItemMeta();
        if (!meta.getPersistentDataContainer().has(oldTypeKey, PersistentDataType.STRING)) {
            return false;
        }

        String oldTypeValue = meta.getPersistentDataContainer().get(oldTypeKey, PersistentDataType.STRING);
        int level = meta.getPersistentDataContainer().getOrDefault(oldLevelKey, PersistentDataType.INTEGER, 1);

        // Migrate PDC keys and values
        String newTypeValue = oldTypeValue.replace("incantation_", "essence_");
        meta.getPersistentDataContainer().set(ESSENCE_TYPE, PersistentDataType.STRING, newTypeValue);
        meta.getPersistentDataContainer().set(ESSENCE_LEVEL, PersistentDataType.INTEGER, level);
        meta.getPersistentDataContainer().remove(oldTypeKey);
        meta.getPersistentDataContainer().remove(oldLevelKey);

        // Unapplied essence items also need their item model and display name updated
        NamespacedKey model = meta.getItemModel();
        if (Objects.nonNull(model) && model.getNamespace().equals("aranarthcore") && model.getKey().startsWith("incantation_")) {
            meta.setItemModel(new NamespacedKey("aranarthcore", model.getKey().replace("incantation_", "essence_")));
            if (meta.hasDisplayName()) {
                meta.setDisplayName(meta.getDisplayName().replace("Incantation of", "Essence of"));
            }
        }

        item.setItemMeta(meta);
        return true;
    }

    /**
     * Scans every slot of the given inventory and migrates any old Incantation items to Essences.
     *
     * @param inventory The inventory to scan.
     */
    public static void migrateInventoryEssences(Inventory inventory) {
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack item = inventory.getItem(i);
            if (migrateEssenceItem(item)) {
                inventory.setItem(i, item);
            }
        }
    }

    /**
     * Attempts to use the given horn based on the previous use of the horn.
     *
     * @param player The player.
     * @param horn The type of horn.
     */
    public static boolean canUseHornSuccessfully(Player player, MusicInstrument horn) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        HashMap<MusicInstrument, Long> horns = aranarthPlayer.getHorns();
        long lastHornUse = 0;
        long cooldown = getHornCooldown(horn);

        if (horn.equals(MusicInstrument.PONDER_GOAT_HORN)) {
            lastHornUse = Objects.nonNull(horns.get(MusicInstrument.PONDER_GOAT_HORN)) ? horns.get(MusicInstrument.PONDER_GOAT_HORN) : -1;
        } else if (horn.equals(MusicInstrument.SING_GOAT_HORN)) {
            lastHornUse = Objects.nonNull(horns.get(MusicInstrument.SING_GOAT_HORN)) ? horns.get(MusicInstrument.SING_GOAT_HORN) : -1;
        } else if (horn.equals(MusicInstrument.SEEK_GOAT_HORN)) {
            lastHornUse = Objects.nonNull(horns.get(MusicInstrument.SEEK_GOAT_HORN)) ? horns.get(MusicInstrument.SEEK_GOAT_HORN) : -1;
        } else if (horn.equals(MusicInstrument.FEEL_GOAT_HORN)) {
            lastHornUse = Objects.nonNull(horns.get(MusicInstrument.FEEL_GOAT_HORN)) ? horns.get(MusicInstrument.FEEL_GOAT_HORN) : -1;
        } else if (horn.equals(MusicInstrument.ADMIRE_GOAT_HORN)) {
            lastHornUse = Objects.nonNull(horns.get(MusicInstrument.ADMIRE_GOAT_HORN)) ? horns.get(MusicInstrument.ADMIRE_GOAT_HORN) : -1;
        } else if (horn.equals(MusicInstrument.CALL_GOAT_HORN)) {
            lastHornUse = Objects.nonNull(horns.get(MusicInstrument.CALL_GOAT_HORN)) ? horns.get(MusicInstrument.CALL_GOAT_HORN) : -1;
        } else if (horn.equals(MusicInstrument.YEARN_GOAT_HORN)) {
            lastHornUse = Objects.nonNull(horns.get(MusicInstrument.YEARN_GOAT_HORN)) ? horns.get(MusicInstrument.YEARN_GOAT_HORN) : -1;
        } else if (horn.equals(MusicInstrument.DREAM_GOAT_HORN)) {
            lastHornUse = Objects.nonNull(horns.get(MusicInstrument.DREAM_GOAT_HORN)) ? horns.get(MusicInstrument.DREAM_GOAT_HORN) : -1;
        }

        MusicInstrument hornWithLongestCooldown = null;
        // Ensures only one horn can be used at a time (limiting stacking)
        for (MusicInstrument hornOnCooldown : horns.keySet()) {
            long lastUse = Objects.nonNull(horns.get(hornOnCooldown)) ? horns.get(hornOnCooldown) : -1;

            // If the horn is actively on cooldown
            if (lastUse + getHornCooldown(hornOnCooldown) > System.currentTimeMillis()) {
                if (Objects.isNull(hornWithLongestCooldown)) {
                    hornWithLongestCooldown = hornOnCooldown;
                }

                if (horns.get(hornOnCooldown) >= horns.get(hornWithLongestCooldown)) {
                    hornWithLongestCooldown = hornOnCooldown;
                }
            }
        }

        // If there are no horns on cooldown
        if (Objects.isNull(hornWithLongestCooldown)) {
            horns.put(horn, System.currentTimeMillis());
            aranarthPlayer.setHorns(horns);
            setPlayer(player.getUniqueId(), aranarthPlayer);
            String hornName = getHornName(horn);

            // Goat horns are heard up to 256 blocks away, inform nearby players
            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                if (player.getWorld().getName().equals(onlinePlayer.getWorld().getName())) {
                    if (onlinePlayer.getName().equals(player.getName())) {
                        onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "horn.used", "horn", hornName)));
                        continue;
                    }

                    if (player.getWorld().equals(onlinePlayer.getWorld())) {
                        if (player.getLocation().distance(onlinePlayer.getLocation()) <= 256) {
                            onlinePlayer.sendMessage(ChatUtils.chatMessage(
                                    Lang.getFor(onlinePlayer, "horn.player_used", "player", aranarthPlayer.getNickname(), "horn", hornName)));
                        }
                    }
                }
            }

            return true;
        } else {
            // If there was a horn on cooldown
            // Goat horns are heard up to 256 blocks away, this is to prevent it from being heard again
            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                if (player.getWorld().getName().equals(onlinePlayer.getWorld().getName())) {
                    if (player.getLocation().distance(onlinePlayer.getLocation()) <= 256) {
                        onlinePlayer.stopSound(SoundCategory.RECORDS);
                    }
                }
            }
            long remainder = (horns.get(hornWithLongestCooldown) + getHornCooldown(hornWithLongestCooldown)) - System.currentTimeMillis();
            remainder = remainder / 1000;
            int seconds = (int) remainder;
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "horn.cooldown", "seconds", seconds)));
            return false;
        }
    }

    /**
     * Provides the cooldown of the input horn.
     *
     * @param horn The horn.
     * @return The cooldown of the input horn.
     */
    private static long getHornCooldown(MusicInstrument horn) {
        long cooldown = 60000;
        if (horn.equals(MusicInstrument.PONDER_GOAT_HORN)) {
            cooldown = 60000;
        } else if (horn.equals(MusicInstrument.SING_GOAT_HORN)) {
            cooldown = 5000;
        } else if (horn.equals(MusicInstrument.SEEK_GOAT_HORN)) {
            cooldown = 60000;
        } else if (horn.equals(MusicInstrument.FEEL_GOAT_HORN)) {
            cooldown = 90000;
        } else if (horn.equals(MusicInstrument.ADMIRE_GOAT_HORN)) {
            cooldown = 180000;
        } else if (horn.equals(MusicInstrument.CALL_GOAT_HORN)) {
            cooldown = 150000;
        } else if (horn.equals(MusicInstrument.YEARN_GOAT_HORN)) {
            cooldown = 120000;
        } else if (horn.equals(MusicInstrument.DREAM_GOAT_HORN)) {
            cooldown = 30000;
        }
        return cooldown;
    }

    /**
     * Provides the custom name for each horn.
     *
     * @param horn The horn.
     * @return The name of the horn.
     */
    private static String getHornName(MusicInstrument horn) {
        // Returned as a nested key so each recipient sees the name in their own language
        String name = "horn.name_default";
        if (horn.equals(MusicInstrument.PONDER_GOAT_HORN)) {
            name = "horn.name_traveller";
        } else if (horn.equals(MusicInstrument.SING_GOAT_HORN)) {
            name = "horn.name_target";
        } else if (horn.equals(MusicInstrument.SEEK_GOAT_HORN)) {
            name = "horn.name_brute";
        } else if (horn.equals(MusicInstrument.FEEL_GOAT_HORN)) {
            name = "horn.name_resilient";
        } else if (horn.equals(MusicInstrument.ADMIRE_GOAT_HORN)) {
            name = "horn.name_armored";
        } else if (horn.equals(MusicInstrument.CALL_GOAT_HORN)) {
            name = "horn.name_beasts";
        } else if (horn.equals(MusicInstrument.YEARN_GOAT_HORN)) {
            name = "horn.name_stallion";
        } else if (horn.equals(MusicInstrument.DREAM_GOAT_HORN)) {
            name = "horn.name_pure";
        }
        return Lang.key(name);
    }

    /**
     * Refreshes the Locations of all sentinels.
     */
    public static void refreshSentinels() {
        for (AranarthPlayer aranarthPlayer : players.values()) {
            UUID uuid = AranarthUtils.getUuidOfAranarthPlayer(aranarthPlayer);
            HashMap<EntityType, List<Sentinel>> sentinels = aranarthPlayer.getSentinels();
            List<Integer> sentinelsToRemove = new ArrayList<>();
            for (EntityType type : sentinels.keySet()) {
                for (int i = 0; i < sentinels.get(type).size(); i++) {
                    Sentinel sentinel = sentinels.get(type).get(i);

                    // Skip sentinels that belong to a different server - they won't have entities here
                    String sentinelServer = sentinel.getServerName();
                    if (!sentinelServer.isEmpty()
                            && NetworkManager.isActive()
                            && !sentinelServer.equals(NetworkManager.getInstance().getThisServer())) {
                        continue;
                    }

                    // Must manually load the chunk to allow the entity to teleport
                    if (Objects.isNull(sentinel.getLocation().getWorld())) {
                        continue;
                    }
                    Chunk chunk = sentinel.getLocation().getChunk();
                    if (chunk.isLoaded()) {
                        Entity entity = Bukkit.getEntity(sentinel.getUuid());
                        // Cleans up any sentinels that have died
                        if (Objects.isNull(entity)) {
                            sentinelsToRemove.add(i);
                        } else {
                            // Updates the location of the sentinel
                            sentinel.setLocation(entity.getLocation());
                            sentinels.get(type).set(i, sentinel);
                        }
                    }
                }

                // Remove in reverse order to avoid shifting indexes
                for (int i = sentinelsToRemove.size() - 1; i >= 0; i--) {
                    int index = sentinelsToRemove.get(i);
                    sentinels.get(type).remove(index);
                }
                sentinelsToRemove.clear();
            }
            aranarthPlayer.setSentinels(sentinels);
            AranarthUtils.setPlayer(uuid, aranarthPlayer);
        }
    }

    /**
     * Provides the UUID of the AranarthPlayer.
     *
     * @param aranarthPlayer The AranarthPlayer.
     * @return The UUID of the AranarthPlayer.
     */
    public static UUID getUuidOfAranarthPlayer(AranarthPlayer aranarthPlayer) {
        for (UUID uuid : players.keySet()) {
            if (players.get(uuid).equals(aranarthPlayer)) {
                return uuid;
            }
        }
        return null;
    }

    /**
     * Toggles the player's AFK status.
     *
     * @param uuid The UUID of the player.
     * @param isEnablingAfk Whether the player is enabling their AFK status.
     */
    public static void toggleAfkStatus(UUID uuid, boolean isEnablingAfk) {
        Player player = Bukkit.getPlayer(uuid);
        AranarthPlayer aranarthPlayer = getPlayer(uuid);
        if (isEnablingAfk) {
            if (Objects.isNull(aranarthPlayer.getAfkLocation())) {
                AfkLocation afkLocation = new AfkLocation(player.getLocation(), getAfkSecondsAmount());
                aranarthPlayer.setAfkLocation(afkLocation);
            }
            aranarthPlayer.setAfkStartTime(System.currentTimeMillis());

            String nickname = aranarthPlayer.getNickname();
            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                if (onlinePlayer.getUniqueId().equals(player.getUniqueId())) {
                    onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "afk.now_afk")));
                } else if (!isVanishedFrom(onlinePlayer, uuid)) {
                    onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "afk.player_now_afk", "name", nickname)));
                }
            }
            AranarthCore.getInstance().getLogger().info(
                    ChatUtils.translateToColor(ChatUtils.stripColorFormatting(aranarthPlayer.getNickname()) + " is now AFK"));
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishAfkStatus(uuid, aranarthPlayer.getNickname(), true);
            }
        } else {
            if (Objects.isNull(aranarthPlayer.getAfkLocation())) {
                return;
            }
            // They reached the timeout but were never announced as AFK, so only reset their timer
            if (!isAfk(aranarthPlayer)) {
                aranarthPlayer.setAfkLocation(null);
                setPlayer(uuid, aranarthPlayer);
                return;
            }
            aranarthPlayer.setAfkLocation(null);
            aranarthPlayer.setAfkStartTime(0);
            String nickname = aranarthPlayer.getNickname();
            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                if (onlinePlayer.getUniqueId().equals(player.getUniqueId())) {
                    onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "afk.no_longer_afk")));
                } else if (!isVanishedFrom(onlinePlayer, uuid)) {
                    onlinePlayer.sendMessage(ChatUtils.chatMessage(Lang.getFor(onlinePlayer, "afk.player_no_longer_afk", "name", nickname)));
                }
            }
            AranarthCore.getInstance().getLogger().info(
                    ChatUtils.translateToColor(ChatUtils.stripColorFormatting(aranarthPlayer.getNickname()) + " is no longer AFK"));
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishAfkStatus(uuid, aranarthPlayer.getNickname(), false);
            }
        }
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
    }

    /**
     * Updates all players' current AFK Locations.
     */
    public static void updateAfkLocations() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            // A key held through a long ride or walk only fires an input event when it is first pressed
            Input input = player.getCurrentInput();
            if (input.isForward() || input.isBackward() || input.isLeft() || input.isRight()) {
                new AfkCancelByInteract().execute(player);
            }
            AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
            AfkLocation afkLocation = aranarthPlayer.getAfkLocation();
            if (Objects.isNull(afkLocation)) {
                afkLocation = new AfkLocation(player.getLocation(), 0);
                aranarthPlayer.setAfkLocation(afkLocation);
                setPlayer(player.getUniqueId(), aranarthPlayer);
            } else if (afkLocation.getSeconds() < getAfkSecondsAmount()) {
                // Only real input resets the timer, so being pushed around by water, mobs or pistons still counts as AFK
                afkLocation.setSeconds(afkLocation.getSeconds() + 5);
                aranarthPlayer.setAfkLocation(afkLocation);
                setPlayer(player.getUniqueId(), aranarthPlayer);
            } else if (aranarthPlayer.getAfkStartTime() == 0) {
                // Auto-afk after the timeout, even if the timeout is not a multiple of 5
                toggleAfkStatus(player.getUniqueId(), true);
                // Prevents further calls
                afkLocation.setSeconds(AranarthUtils.getAfkSecondsAmount() + 5);
                aranarthPlayer.setAfkLocation(afkLocation);
                setPlayer(player.getUniqueId(), aranarthPlayer);
            }
        }
    }

    /**
     * Increases the amount of drops from a mob in an EntityDeathEvent.
     *
     * @param e The event.
     */
    public static void increaseMobDrops(EntityDeathEvent e) {
        EntityEquipment equipment = e.getEntity().getEquipment();
        List<ItemStack> equipmentList = new ArrayList<>();
        equipmentList.addAll(Arrays.asList(equipment.getArmorContents()));
        equipmentList.add(equipment.getItemInMainHand());
        equipmentList.add(equipment.getItemInOffHand());

        for (ItemStack drop : e.getDrops()) {
            // Avoid duplication of held items or worn armor
            if (equipmentList.contains(drop)) {
                continue;
            }

            // Avoids duplication of saddles and armor on mounts
            if (drop.getType() == Material.SADDLE || drop.getType().name().contains("_ARMOR") || drop.getType() == Material.ARMOR_STAND) {
                continue;
            }

            int rand = new Random().nextInt(4);
            // 50% chance to increase the drop by 1
            if (rand <= 1) {
                drop.setAmount(drop.getAmount() + 1);
            } else if (rand == 3) {
                // 25% chance to increase the drop by 2
                drop.setAmount(drop.getAmount() + 2);
            }
        }
    }

    /**
     * Adds a vote to the list of votes.
     *
     * @param vote The vote being added.
     */
    public static void addVote(AranarthVote vote) {
        votes.add(vote);
    }

    /**
     * Provides the list of votes.
     *
     * @return The list of votes.
     */
    public static List<AranarthVote> getVotes() {
        return votes;
    }

    /**
     * Provides the number of times a player has voted - not the vote points.
     *
     * @param uuid The UUID of the player.
     * @return The number of times a player has voted - not the vote points.
     */
    public static int getVoteNum(UUID uuid) {
        int voteNum = 0;
        for (AranarthVote vote : votes) {
            if (vote.getUuid().equals(uuid)) {
                voteNum++;
            }
        }
        return voteNum;
    }

    /**
     * Provides the number of vote points a player has - not necessarily usable.
     *
     * @param uuid The UUID of the player.
     * @return The number of vote points a player has - not necessarily usable.
     */
    public static int getVotePoints(UUID uuid) {
        int pointsNum = 0;
        for (AranarthVote vote : votes) {
            if (vote.getUuid().equals(uuid)) {
                pointsNum += vote.getPointsRewarded();
            }
        }
        return pointsNum;
    }

    /**
     * Provides the number of vote points a player has available.
     *
     * @param uuid The UUID of the player.
     * @return The number of vote points a player has available.
     */
    public static int getAvailableVotePoints(UUID uuid) {
        int totalPoints = getVotePoints(uuid);
        return totalPoints - AranarthUtils.getPlayer(uuid).getVotePointsSpent();
    }

    /**
     * Provides the number of seconds that a player is AFK to automatically be placed in the AFK status.
     *
     * @return The number of seconds that a player is AFK to automatically be placed in the AFK status.
     */
    public static int getAfkSecondsAmount() {
        return AranarthCore.getInstance().getConfig().getInt("players.afk-timeout-seconds", 300);
    }

    /**
     * Determines whether the player has actually been placed in the AFK status, rather than just reaching the timeout.
     *
     * @param aranarthPlayer The player.
     * @return Whether the player is currently AFK.
     */
    public static boolean isAfk(AranarthPlayer aranarthPlayer) {
        return Objects.nonNull(aranarthPlayer) && aranarthPlayer.getAfkStartTime() != 0;
    }

    /**
     * Provides the HashMap of the kills and deaths of all players across all worlds.
     *
     * @return The HashMap of the kills and deaths of all players across all worlds.
     */
    public static HashMap<UUID, List<PlayerKillDeathScore>> getKillDeathScores() {
        return killDeathScores;
    }

    /**
     * Adds the player's kills and deaths to the HashMap.
     *
     * @param pkds The player's kills and deaths to be added to the HashMap.
     */
    public static void addPlayerKillDeathScore(PlayerKillDeathScore pkds) {
        List<PlayerKillDeathScore> list = killDeathScores.get(pkds.getUuid());
        if (Objects.isNull(list)) {
            list = new ArrayList<>();
        }

        for (int i = 0; i < list.size(); i++) {
            PlayerKillDeathScore inList = list.get(i);
            if (inList.getWorldPrefix().equals(pkds.getWorldPrefix())) {
                // Combines the two
                inList.setKills(inList.getKills() + pkds.getKills());
                inList.setDeaths(inList.getDeaths() + pkds.getDeaths());
                list.set(i, inList);
                killDeathScores.put(pkds.getUuid(), list);
                return;
            }
        }

        // Only adds if it isn't already in the list
        list.add(pkds);
        killDeathScores.put(pkds.getUuid(), list);
    }

    /**
     * Returns true if the given world prefix belongs to the Survival server group.
     */
    private static boolean isSurvivalWorldPrefix(String prefix) {
        return SURVIVAL_WORLD_PREFIXES.contains(prefix.toLowerCase());
    }

    /**
     * Provides the number of kills/deaths the player has in the input world.
     *
     * @param uuid The UUID of the player.
     * @param world The world to verify the number of kills/deaths in.
     * @param isGettingKills Whether the method is getting the player's kills/deaths. False if getting deaths.
     * @return The number of kills/deaths the player has in the input world.
     */
    public static int getKillsOrDeathsInWorld(UUID uuid, World world, boolean isGettingKills) {
        if (Objects.isNull(killDeathScores.get(uuid))) {
            killDeathScores.put(uuid, new ArrayList<>());
            return 0;
        }

        String worldPrefix = world.getName().split("_")[0];
        List<PlayerKillDeathScore> scores = killDeathScores.get(uuid);

        if (isSurvivalWorldPrefix(worldPrefix)) {
            int total = 0;
            for (PlayerKillDeathScore pkds : scores) {
                if (isSurvivalWorldPrefix(pkds.getWorldPrefix())) {
                    total += isGettingKills ? pkds.getKills() : pkds.getDeaths();
                }
            }
            return total;
        }

        for (PlayerKillDeathScore pkds : scores) {
            if (pkds.getWorldPrefix().equals(worldPrefix)) {
                return isGettingKills ? pkds.getKills() : pkds.getDeaths();
            }
        }
        return 0;
    }

    /**
     * Determines the player responsible for a death.
     * If the final damage had no source (such as fire tick, fall damage or the void),
     * the death is credited to the last player who hit them, then the player they are combat tagged by.
     *
     * @param e The death event.
     * @return The player responsible for the death, or null if it was not caused by a player.
     */
    public static Player getKillingPlayer(EntityDeathEvent e) {
        Entity causingEntity = e.getDamageSource().getCausingEntity();
        if (causingEntity instanceof Player killer) {
            return killer;
        }
        if (Objects.nonNull(causingEntity)) {
            return null;
        }

        // Covers projectiles, which do not combat tag
        Player lastHitBy = e.getEntity().getKiller();
        if (Objects.nonNull(lastHitBy) && !lastHitBy.equals(e.getEntity())) {
            return lastHitBy;
        }

        if (!(e.getEntity() instanceof Player victim)) {
            return null;
        }
        AranarthPlayer aranarthPlayer = getPlayer(victim.getUniqueId());
        if (Objects.isNull(aranarthPlayer)) {
            return null;
        }
        UUID taggedBy = null;
        long latestTime = 0;
        for (Map.Entry<UUID, Long> entry : aranarthPlayer.getCombatLogTime().entrySet()) {
            if (entry.getValue() > latestTime) {
                latestTime = entry.getValue();
                taggedBy = entry.getKey();
            }
        }
        return Objects.nonNull(taggedBy) ? Bukkit.getPlayer(taggedBy) : null;
    }

    /**
     * Updates the number of kills and deaths of the input players based on who was the killer and who was the victim.
     *
     * @param killer The player who did the killing.
     * @param victim The player who died.
     * @param world The world that the player was killed in.
     */
    public static void updateKillAndDeath(Player killer, Player victim, World world) {
        String deathWorld = victim.getWorld().getName().split("_")[0];

        boolean wasKillerScoreUpdated = false;
        if (Objects.nonNull(killer) && Objects.isNull(killDeathScores.get(killer.getUniqueId()))) {
            PlayerKillDeathScore pkds = new PlayerKillDeathScore(killer.getUniqueId(), deathWorld, 1, 0);
            List<PlayerKillDeathScore> list = new ArrayList<>();
            list.add(pkds);
            killDeathScores.put(killer.getUniqueId(), list);
            wasKillerScoreUpdated = true;
        }

        boolean wasVictimScoreUpdated = false;
        if (Objects.isNull(killDeathScores.get(victim.getUniqueId()))) {
            PlayerKillDeathScore pkds = new PlayerKillDeathScore(victim.getUniqueId(), deathWorld, 0, 1);
            List<PlayerKillDeathScore> list = new ArrayList<>();
            list.add(pkds);
            killDeathScores.put(victim.getUniqueId(), list);
            wasVictimScoreUpdated = true;
        }

        // Increases the killer's kill count by 1 in the world
        if (Objects.nonNull(killer) && !wasKillerScoreUpdated) {
            List<PlayerKillDeathScore> list = killDeathScores.get(killer.getUniqueId());
            boolean foundKillerWorld = false;
            for (int i = 0; i < list.size(); i++) {
                PlayerKillDeathScore pkds = list.get(i);
                if (deathWorld.equals(pkds.getWorldPrefix())) {
                    pkds.setKills(pkds.getKills() + 1);
                    list.set(i, pkds);
                    foundKillerWorld = true;
                    break;
                }
            }
            if (!foundKillerWorld) {
                list.add(new PlayerKillDeathScore(killer.getUniqueId(), deathWorld, 1, 0));
            }
            killDeathScores.put(killer.getUniqueId(), list);
        }
        // Increases the victim's death count by 1 in the world
        if (!wasVictimScoreUpdated) {
            List<PlayerKillDeathScore> list = killDeathScores.get(victim.getUniqueId());
            boolean foundVictimWorld = false;
            for (int i = 0; i < list.size(); i++) {
                PlayerKillDeathScore pkds = list.get(i);
                if (deathWorld.equals(pkds.getWorldPrefix())) {
                    pkds.setDeaths(pkds.getDeaths() + 1);
                    list.set(i, pkds);
                    foundVictimWorld = true;
                    break;
                }
            }
            if (!foundVictimWorld) {
                list.add(new PlayerKillDeathScore(victim.getUniqueId(), deathWorld, 0, 1));
            }
            killDeathScores.put(victim.getUniqueId(), list);
        }
    }

    /**
     * Provides a list of the UUIDs of the players with the most kills, sorted by kills.
     *
     * @param world The world to verify the kills in.
     * @return The list of the UUIDs of the players with the most kills, sorted by kills.
     */
    public static List<UUID> getTopKills(World world) {
        String worldName = world.getName().split("_")[0];
        boolean isSurvival = isSurvivalWorldPrefix(worldName);
        Map<UUID, Integer> totalKills = new HashMap<>();
        for (Map.Entry<UUID, List<PlayerKillDeathScore>> entry : killDeathScores.entrySet()) {
            int sum = 0;

            for (PlayerKillDeathScore score : entry.getValue()) {
                if (isSurvival ? isSurvivalWorldPrefix(score.getWorldPrefix()) : score.getWorldPrefix().equalsIgnoreCase(worldName)) {
                    sum += score.getKills();
                }
            }

            // Only include players who actually have kills
            if (sum > 0) {
                totalKills.put(entry.getKey(), sum);
            }
        }

        // Sort by kills descending and return UUIDs
        return totalKills.entrySet()
                .stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * Provides a list of the UUIDs of the players with the most deaths, sorted by deaths.
     *
     * @param world The world to verify the deaths in.
     * @return The list of the UUIDs of the players with the most deaths, sorted by deaths.
     */
    public static List<UUID> getTopDeaths(World world) {
        String worldName = world.getName().split("_")[0];
        boolean isSurvival = isSurvivalWorldPrefix(worldName);
        Map<UUID, Integer> totalDeaths = new HashMap<>();
        for (Map.Entry<UUID, List<PlayerKillDeathScore>> entry : killDeathScores.entrySet()) {
            int sum = 0;

            for (PlayerKillDeathScore score : entry.getValue()) {
                if (isSurvival ? isSurvivalWorldPrefix(score.getWorldPrefix()) : score.getWorldPrefix().equalsIgnoreCase(worldName)) {
                    sum += score.getDeaths();
                }
            }

            // Only include players who actually have deaths
            if (sum > 0) {
                totalDeaths.put(entry.getKey(), sum);
            }
        }

        // Sort by deaths descending and return UUIDs
        return totalDeaths.entrySet()
                .stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * Provides the map of chat game guess counts for all players.
     */
    public static HashMap<UUID, Integer> getChatGameGuesses() {
        return chatGameGuesses;
    }

    /**
     * Increments the chat game guess count for the given player by 1.
     */
    public static void addChatGameGuess(UUID uuid) {
        chatGameGuesses.merge(uuid, 1, Integer::sum);
    }

    /**
     * Provides the map of all-time chat game earnings for all players.
     */
    public static HashMap<UUID, Double> getChatGameEarnings() {
        return chatGameEarnings;
    }

    /**
     * Adds to the all-time chat game earnings for the given player.
     */
    public static void addChatGameEarnings(UUID uuid, double amount) {
        chatGameEarnings.merge(uuid, amount, Double::sum);
    }

    /**
     * Sets the all-time chat game earnings for the given player directly (used during load).
     */
    public static void setChatGameEarnings(UUID uuid, double amount) {
        chatGameEarnings.put(uuid, amount);
    }

    /**
     * Provides the map of personal best unscramble times for all players (0 = unset).
     */
    public static HashMap<UUID, Double> getChatGameBestTimes() {
        return chatGameBestTimes;
    }

    /**
     * Returns the player's personal best unscramble time in seconds, or 0 if never set.
     */
    public static double getChatGameBestTime(UUID uuid) {
        return chatGameBestTimes.getOrDefault(uuid, 0.0);
    }

    /**
     * Sets the personal best unscramble time for the given player (used during load and on record).
     */
    public static void setChatGameBestTime(UUID uuid, double time) {
        chatGameBestTimes.put(uuid, time);
    }

    /**
     * Provides the map of personal best chat game streaks for all players.
     */
    public static HashMap<UUID, Integer> getChatGameHighestStreaks() {
        return chatGameHighestStreaks;
    }

    /**
     * Returns the player's personal best chat game streak, or 0 if never set.
     */
    public static int getChatGameHighestStreak(UUID uuid) {
        return chatGameHighestStreaks.getOrDefault(uuid, 0);
    }

    /**
     * Sets the personal best chat game streak for the given player (used during load and on record).
     */
    public static void setChatGameHighestStreak(UUID uuid, int streak) {
        chatGameHighestStreaks.put(uuid, streak);
    }

    /**
     * Provides a list of UUIDs sorted by total chat game earnings descending.
     */
    public static List<UUID> getTopGuesses() {
        return chatGameGuesses.entrySet()
                .stream()
                .filter(e -> e.getValue() > 0)
                .sorted((a, b) -> Double.compare(
                        chatGameEarnings.getOrDefault(b.getKey(), 0.0),
                        chatGameEarnings.getOrDefault(a.getKey(), 0.0)))
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * Provides the map of pending vote keys awaiting claim.
     *
     * @return The HashMap of UUID to pending key count.
     */
    public static HashMap<UUID, Integer> getPendingVoteKeys() {
        return pendingVoteKeys;
    }

    /**
     * Adds pending vote keys for a player.
     *
     * @param uuid The UUID of the player.
     * @param amount The number of keys to add.
     */
    public static void addPendingVoteKeys(UUID uuid, int amount) {
        pendingVoteKeys.merge(uuid, amount, Integer::sum);
    }

    /**
     * Sets the pending vote key count for a player.
     *
     * @param uuid The UUID of the player.
     * @param amount The number of pending keys.
     */
    public static void setPendingVoteKeys(UUID uuid, int amount) {
        pendingVoteKeys.put(uuid, amount);
    }

    /**
     * Removes a player's pending vote key entry entirely.
     *
     * @param uuid The UUID of the player.
     */
    public static void removePendingVoteKeys(UUID uuid) {
        pendingVoteKeys.remove(uuid);
    }

    public static HashMap<UUID, Integer> getPendingRareKeys() {
        return pendingRareKeys;
    }

    public static void addPendingRareKeys(UUID uuid, int amount) {
        pendingRareKeys.merge(uuid, amount, Integer::sum);
    }

    public static void setPendingRareKeys(UUID uuid, int amount) {
        pendingRareKeys.put(uuid, amount);
    }

    public static void removePendingRareKeys(UUID uuid) {
        pendingRareKeys.remove(uuid);
    }

    public static HashMap<UUID, Integer> getPendingEpicKeys() {
        return pendingEpicKeys;
    }

    public static void addPendingEpicKeys(UUID uuid, int amount) {
        pendingEpicKeys.merge(uuid, amount, Integer::sum);
    }

    public static void setPendingEpicKeys(UUID uuid, int amount) {
        pendingEpicKeys.put(uuid, amount);
    }

    public static void removePendingEpicKeys(UUID uuid) {
        pendingEpicKeys.remove(uuid);
    }

    public static HashMap<UUID, Integer> getPendingGodlyKeys() {
        return pendingGodlyKeys;
    }

    public static void addPendingGodlyKeys(UUID uuid, int amount) {
        pendingGodlyKeys.merge(uuid, amount, Integer::sum);
    }

    public static void setPendingGodlyKeys(UUID uuid, int amount) {
        pendingGodlyKeys.put(uuid, amount);
    }

    public static void removePendingGodlyKeys(UUID uuid) {
        pendingGodlyKeys.remove(uuid);
    }

    /**
     * Stores a crate key ItemStack as pending for the given player, routing to the
     * correct map based on the key's PDC type tag.
     */
    public static void addPendingKey(UUID uuid, ItemStack keyItem, int amount) {
        if (Objects.isNull(keyItem) || !keyItem.hasItemMeta()) {
            return;
        }
        String keyType = keyItem.getItemMeta().getPersistentDataContainer()
                .get(CustomKeys.CRATE_KEY, PersistentDataType.STRING);
        if (Objects.isNull(keyType)) {
            return;
        }
        switch (keyType) {
            case "key_vote" -> addPendingVoteKeys(uuid, amount);
            case "key_rare" -> addPendingRareKeys(uuid, amount);
            case "key_epic" -> addPendingEpicKeys(uuid, amount);
            case "key_godly" -> addPendingGodlyKeys(uuid, amount);
        }
    }

    /**
     * Returns the subset of the three time/weather-synced worlds ("world", SMP main, "resource")
     * that actually exist on this server. Worlds that are hosted on a different server in the
     * network return null from Bukkit.getWorld() and are silently skipped.
     */
    public static List<World> getSyncWorlds() {
        // Use a set to deduplicate: on the SMP server getSmpMainWorldName() returns "world",
        // which is the same as the survival main world name.
        Set<String> names = new LinkedHashSet<>(Arrays.asList("world", AranarthCore.getSmpMainWorldName(), "resource"));
        List<World> worlds = new ArrayList<>();
        for (String name : names) {
            World w = Bukkit.getWorld(name);
            if (Objects.nonNull(w)) {
                worlds.add(w);
            }
        }
        return worlds;
    }

    /**
     * Converts a Bukkit world name to the canonical stored form used in the dominion database row.
     * On the SMP server, worlds are named "world", "world_nether", "world_the_end", which clash with
     * the Survival server's world names. We prefix them with "smp:" so the stored value is unambiguous
     * (matching the convention already used by the homepad system).
     */
    public static String toStoredDominionWorldName(String worldName) {
        if (AranarthCore.isSmpServer() && isSmpWorld(worldName)) {
            return "smp:" + worldName;
        }
        return worldName;
    }

    /**
     * Returns true if the world is one of the SMP worlds on whichever server is currently running.
     * On the test server or survival server: "smp", "smp_nether", "smp_the_end".
     * On the SMP server: "overworld", "the_nether", "the_end".
     */
    public static boolean isSmpWorld(String worldName) {
        if (AranarthCore.isSmpServer()) {
            return worldName.equals("world") || worldName.equals("world_nether") || worldName.equals("world_the_end");
        }
        return worldName.startsWith("smp");
    }

    /**
     * Returns true if the world is a valid survival world for quest progress.
     */
    public static boolean isSurvivalWorld(String worldName) {
        return worldName.equals("world") || worldName.equals("world_nether") || worldName.equals("world_the_end")
                || isSmpWorld(worldName)
                || worldName.equals("resource") || worldName.equals("resource_nether") || worldName.equals("resource_the_end")
                || worldName.equals("spawn") || worldName.equals("shops");
    }

    /**
     * Provides whether Architects can change their game mode in the world, being spawn and every non-Survival world.
     *
     * @param worldName The name of the world.
     * @return Confirmation if Architects can change their game mode in the world.
     */
    public static boolean canArchitectChangeGameMode(String worldName) {
        return worldName.equals("spawn") || !isSurvivalWorld(worldName);
    }

    /**
     * Provides whether the player can change game modes without the Architect restrictions.
     *
     * @param player The player.
     * @return Confirmation if the player is an operator or Council 2 and above.
     */
    public static boolean hasUnrestrictedGameMode(Player player) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        return player.isOp() || (Objects.nonNull(aranarthPlayer) && aranarthPlayer.getCouncilRank() >= 2);
    }

    /**
     * Returns a player who lost their Architect rank or left architect mode to survival mode, unless they are in a creative world.
     *
     * @param player The player.
     */
    public static void removeRevokedGameMode(Player player) {
        AranarthPlayer aranarthPlayer = getPlayer(player.getUniqueId());
        GameMode gameMode = player.getGameMode();
        if (Objects.isNull(aranarthPlayer) || (aranarthPlayer.getArchitectRank() >= 1 && aranarthPlayer.isInArchitectMode())
                || hasUnrestrictedGameMode(player)
                || (gameMode != GameMode.CREATIVE && gameMode != GameMode.SPECTATOR)
                || getInventoryGroup(player.getWorld().getName()).equals("creative")) {
            return;
        }
        player.setGameMode(GameMode.SURVIVAL);
    }

    /**
     * Marks the player as having just teleported, so their next few moves do not count as travel.
     */
    public static void markTeleported(UUID uuid) {
        recentTeleports.put(uuid, System.currentTimeMillis());
    }

    /**
     * Returns true if the move is the player actively travelling, rather than a teleport.
     */
    public static boolean isActiveTravel(Player player, Location from, Location to) {
        if (Objects.isNull(to) || from.getWorld() != to.getWorld()) {
            return false;
        }
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        if (dx * dx + dz * dz > MAX_TRAVEL_DISTANCE_PER_MOVE * MAX_TRAVEL_DISTANCE_PER_MOVE) {
            return false;
        }
        Long teleportedAt = recentTeleports.get(player.getUniqueId());
        if (Objects.nonNull(teleportedAt)) {
            if (System.currentTimeMillis() - teleportedAt < TELEPORT_TRAVEL_GRACE_MS) {
                return false;
            }
            recentTeleports.remove(player.getUniqueId());
        }
        return true;
    }

    /**
     * Determines if the destroyed block is a flower.
     *
     * @param type The Material.
     * @return Whether the destroyed block is a flower.
     */
    public static boolean isFlower(Material type) {
        return type == Material.DANDELION || type == Material.POPPY || type == Material.BLUE_ORCHID || type == Material.ALLIUM
                || type == Material.AZURE_BLUET || type == Material.RED_TULIP || type == Material.ORANGE_TULIP
                || type == Material.WHITE_TULIP || type == Material.PINK_TULIP || type == Material.OXEYE_DAISY
                || type == Material.CORNFLOWER || type == Material.LILY_OF_THE_VALLEY || type == Material.TORCHFLOWER
                || type == Material.PITCHER_PLANT || type == Material.CACTUS_FLOWER || type == Material.OPEN_EYEBLOSSOM
                || type == Material.CLOSED_EYEBLOSSOM || type == Material.WITHER_ROSE || type == Material.PINK_PETALS
                || type == Material.WILDFLOWERS || type == Material.SPORE_BLOSSOM || type == Material.SUNFLOWER || type == Material.LILAC
                || type == Material.ROSE_BUSH || type == Material.PEONY || type == Material.CHORUS_FLOWER;
    }

    /**
     * Compresses a player's inventory, including an optional extra item (e.g. a picked-up item).
     * Pass null for additionalItem when compressing from a command rather than a pickup event.
     *
     * @param player The player whose inventory is being compressed.
     * @param aranarthPlayer The AranarthPlayer data for the player.
     * @param additionalItem An extra item to include in compression, or null if none.
     */
    public static void compressPlayerInventory(Player player, AranarthPlayer aranarthPlayer, ItemStack additionalItem) {
        boolean isIncludingShulkers = player.hasPermission("aranarth.shulker");
        HashMap<Material, List<ItemStack>> compressibleItems = new HashMap<>();
        ItemStack[] allContents = player.getInventory().getContents();

        for (int ii = 0; ii < allContents.length; ii++) {
            ItemStack inventoryItem = allContents[ii];
            if (Objects.isNull(inventoryItem) || inventoryItem.getType() == Material.AIR) {
                continue;
            }

            int result = getBlacklistMethod(player, aranarthPlayer, inventoryItem);
            if (result >= 0) {
                continue;
            }

            if (inventoryItem.hasItemMeta()) {
                if (inventoryItem.getItemMeta() instanceof BlockStateMeta im) {
                    if (im.getBlockState() instanceof ShulkerBox shulker) {
                        if (isIncludingShulkers) {
                            boolean shulkerModified = false;
                            ItemStack[] shulkerContents = shulker.getInventory().getContents();
                            for (int si = 0; si < shulkerContents.length; si++) {
                                ItemStack shulkerItem = shulkerContents[si];
                                if (Objects.isNull(shulkerItem) || shulkerItem.getType() == Material.AIR) {
                                    continue;
                                }

                                int shulkerResult = getBlacklistMethod(player, aranarthPlayer, shulkerItem);
                                if (shulkerResult >= 0) {
                                    continue;
                                }

                                if (isCompressible(shulkerItem, true)) {
                                    if (!isItemBeingCompressed(player.getUniqueId(), shulkerItem.getType())) {
                                        continue;
                                    }

                                    Material type = shulkerItem.getType();
                                    if (compressibleItems.containsKey(type)) {
                                        compressibleItems.get(type).add(shulkerItem.clone());
                                    } else {
                                        List<ItemStack> stacks = new ArrayList<>();
                                        stacks.add(shulkerItem.clone());
                                        compressibleItems.put(type, stacks);
                                    }
                                    shulker.getInventory().setItem(si, null);
                                    shulkerModified = true;
                                }
                            }
                            if (shulkerModified) {
                                im.setBlockState(shulker);
                                inventoryItem.setItemMeta(im);
                            }
                        }
                    }
                }
            } else {
                if (isCompressible(inventoryItem, true)) {
                    if (!isItemBeingCompressed(player.getUniqueId(), inventoryItem.getType())) {
                        continue;
                    }

                    Material type = inventoryItem.getType();
                    if (compressibleItems.containsKey(type)) {
                        compressibleItems.get(type).add(inventoryItem.clone());
                    } else {
                        List<ItemStack> stacks = new ArrayList<>();
                        stacks.add(inventoryItem.clone());
                        compressibleItems.put(type, stacks);
                    }
                    player.getInventory().setItem(ii, null);
                }
            }
        }

        if (Objects.nonNull(additionalItem) && isCompressible(additionalItem, true)
                && isItemBeingCompressed(player.getUniqueId(), additionalItem.getType())) {
            Material type = additionalItem.getType();
            if (compressibleItems.containsKey(type)) {
                compressibleItems.get(type).add(additionalItem);
            } else {
                List<ItemStack> stacks = new ArrayList<>();
                stacks.add(additionalItem);
                compressibleItems.put(type, stacks);
            }
        }

        for (Material type : compressibleItems.keySet()) {
            switch (type) {
                case Material.COAL -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.RAW_COPPER -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.COPPER_NUGGET -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.COPPER_INGOT -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.RAW_IRON -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.IRON_NUGGET -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.IRON_INGOT -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.RAW_GOLD -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.GOLD_NUGGET -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.GOLD_INGOT -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.REDSTONE -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.LAPIS_LAZULI -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.DIAMOND -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.EMERALD -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.NETHERITE_INGOT -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.AMETHYST_SHARD -> calculateCompressedAmounts(player, compressibleItems.get(type), 4);
                case Material.RESIN_CLUMP -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.GLOWSTONE_DUST -> calculateCompressedAmounts(player, compressibleItems.get(type), 4);
                case Material.WHEAT -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.MELON_SLICE -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.DRIED_KELP -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.SUGAR_CANE -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.HONEYCOMB -> calculateCompressedAmounts(player, compressibleItems.get(type), 4);
                case Material.SLIME_BALL -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.BONE_MEAL -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
                case Material.SNOWBALL -> calculateCompressedAmounts(player, compressibleItems.get(type), 4);
                case Material.CLAY_BALL -> calculateCompressedAmounts(player, compressibleItems.get(type), 4);
                case Material.QUARTZ -> calculateCompressedAmounts(player, compressibleItems.get(type), 4);
                case Material.BAMBOO -> calculateCompressedAmounts(player, compressibleItems.get(type), 9);
            }
        }

        player.updateInventory();
    }

    private static void calculateCompressedAmounts(Player player, List<ItemStack> allStacksOfUncompressedItem, int amountRequiredToCompress) {
        int totalAmountOfItem = 0;
        for (ItemStack stack : allStacksOfUncompressedItem) {
            totalAmountOfItem += stack.getAmount();
        }

        int totalAmountOfCompressedItem = totalAmountOfItem / amountRequiredToCompress;
        int remainder = totalAmountOfItem % amountRequiredToCompress;

        addCompressedToInventory(player, allStacksOfUncompressedItem.getFirst().getType(), totalAmountOfCompressedItem, remainder);
    }

    private static void addCompressedToInventory(Player player, Material type, int totalAmountOfCompressedItem, int remainder) {
        Material compressedType = getCompressedMaterialType(type);

        if (totalAmountOfCompressedItem > 0) {
            ItemStack compressedItemToAdd;
            if (type == Material.SUGAR_CANE) {
                compressedItemToAdd = new SugarcaneBlock().getItem();
                compressedItemToAdd.setAmount(totalAmountOfCompressedItem);
            } else {
                compressedItemToAdd = new ItemStack(compressedType, totalAmountOfCompressedItem);
            }

            if (player.hasPermission("aranarth.shulker")) {
                for (ItemStack inventoryItem : player.getInventory().getContents()) {
                    if (Objects.isNull(inventoryItem) || inventoryItem.getType() == Material.AIR) {
                        continue;
                    }

                    if (inventoryItem.hasItemMeta()) {
                        if (inventoryItem.getItemMeta() instanceof BlockStateMeta im) {
                            if (im.getBlockState() instanceof ShulkerBox shulker) {
                                for (ItemStack shulkerItem : shulker.getInventory().getContents()) {
                                    if (Objects.isNull(shulkerItem) || shulkerItem.getType() == Material.AIR) {
                                        continue;
                                    }

                                    if (shulkerItem.isSimilar(compressedItemToAdd)) {
                                        while (shulkerItem.getAmount() < shulkerItem.getMaxStackSize()) {
                                            if (totalAmountOfCompressedItem > 0) {
                                                shulkerItem.setAmount(shulkerItem.getAmount() + 1);
                                                totalAmountOfCompressedItem--;
                                            } else {
                                                break;
                                            }
                                        }
                                    }
                                }
                                im.setBlockState(shulker);
                                inventoryItem.setItemMeta(im);
                            }
                        }
                    }
                }
            }

            if (totalAmountOfCompressedItem > 0) {
                compressedItemToAdd.setAmount(totalAmountOfCompressedItem);
                addCompressedResultsToInventory(player, compressedItemToAdd, false);
            }
        }

        if (remainder > 0) {
            addCompressedResultsToInventory(player, new ItemStack(type, remainder), true);
        }
    }

    /**
     * Adds the results of the compressed and remaining items to the inventory.
     *
     * @param player The player.
     * @param item The compressed or remaining item being added to the inventory.
     * @param hotbarFirst When true, empty hotbar slots are filled before empty main-inventory slots.
     */
    public static void addCompressedResultsToInventory(Player player, ItemStack item, boolean hotbarFirst) {
        int remainingToAdd = item.getAmount();

        if (player.hasPermission("aranarth.shulker")) {
            for (int i = 0; i < player.getInventory().getStorageContents().length; i++) {
                ItemStack inventoryItem = player.getInventory().getStorageContents()[i];
                if (Objects.nonNull(inventoryItem) && inventoryItem.getType() != Material.AIR) {
                    if (inventoryItem.getType().name().contains("SHULKER_BOX")) {
                        ItemMeta meta = inventoryItem.getItemMeta();
                        if (meta instanceof BlockStateMeta im) {
                            if (im.getBlockState() instanceof ShulkerBox shulker) {
                                for (ItemStack shulkerItem : shulker.getInventory().getContents()) {
                                    if (Objects.nonNull(shulkerItem) && shulkerItem.getType() != Material.AIR) {
                                        if (shulkerItem.isSimilar(item)) {
                                            while (remainingToAdd > 0) {
                                                if (shulkerItem.getAmount() == shulkerItem.getMaxStackSize()) {
                                                    break;
                                                }
                                                shulkerItem.setAmount(shulkerItem.getAmount() + 1);
                                                remainingToAdd--;
                                                if (remainingToAdd == 0) {
                                                    break;
                                                }
                                            }
                                            if (remainingToAdd == 0) {
                                                break;
                                            }
                                        }
                                    }
                                }
                                im.setBlockState(shulker);
                                inventoryItem.setItemMeta(im);
                                if (remainingToAdd == 0) {
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }

        for (int i = 0; i < player.getInventory().getStorageContents().length; i++) {
            ItemStack inventoryItem = player.getInventory().getStorageContents()[i];
            if (Objects.nonNull(inventoryItem) && inventoryItem.getType() != Material.AIR) {
                while (remainingToAdd > 0) {
                    if (inventoryItem.isSimilar(item)) {
                        if (inventoryItem.getAmount() == inventoryItem.getMaxStackSize()) {
                            break;
                        }
                        inventoryItem.setAmount(inventoryItem.getAmount() + 1);
                        remainingToAdd--;
                        if (remainingToAdd == 0) {
                            break;
                        }
                    } else {
                        break;
                    }
                }

                if (remainingToAdd == 0) {
                    player.getInventory().setItem(i, inventoryItem);
                    break;
                }
            }
        }

        int[] slotOrder;
        if (hotbarFirst) {
            slotOrder = new int[36];
            for (int i = 0; i < 36; i++) {
                slotOrder[i] = i;
            }
        } else {
            slotOrder = new int[27];
            for (int i = 0; i < 27; i++) {
                slotOrder[i] = i + 9;
            }
        }
        for (int idx = 0; idx < slotOrder.length && remainingToAdd > 0; idx++) {
            int i = slotOrder[idx];
            ItemStack inventoryItem = player.getInventory().getStorageContents()[i];
            if (Objects.isNull(inventoryItem) || inventoryItem.getType() == Material.AIR) {
                ItemStack filling = null;
                while (remainingToAdd > 0) {
                    if (Objects.isNull(filling) || filling.getType() == Material.AIR) {
                        if (item.hasItemMeta()) {
                            filling = item.clone();
                            filling.setAmount(1);
                        } else {
                            filling = new ItemStack(item.getType(), 1);
                        }
                        remainingToAdd--;
                    } else {
                        filling.setAmount(filling.getAmount() + 1);
                        remainingToAdd--;
                    }

                    if (filling.getAmount() == filling.getMaxStackSize()) {
                        player.getInventory().setItem(i, filling);
                        filling = null;
                        break;
                    }
                }

                if (Objects.nonNull(filling)) {
                    player.getInventory().setItem(i, filling);
                }
            }
        }

        item.setAmount(remainingToAdd);

        HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(item);
        if (!leftover.isEmpty()) {
            player.getLocation().getWorld().dropItemNaturally(player.getLocation(), leftover.get(0));
        }
    }

    /**
     * Returns the compressed equivalent of the given material.
     *
     * @param type The uncompressed material.
     * @return The compressed material, or null for sugar cane (uses a custom item).
     */
    public static Material getCompressedMaterialType(Material type) {
        return switch (type) {
            case Material.COAL -> Material.COAL_BLOCK;
            case Material.RAW_COPPER -> Material.RAW_COPPER_BLOCK;
            case Material.COPPER_NUGGET -> Material.COPPER_INGOT;
            case Material.COPPER_INGOT -> Material.COPPER_BLOCK;
            case Material.RAW_IRON -> Material.RAW_IRON_BLOCK;
            case Material.IRON_NUGGET -> Material.IRON_INGOT;
            case Material.IRON_INGOT -> Material.IRON_BLOCK;
            case Material.RAW_GOLD -> Material.RAW_GOLD_BLOCK;
            case Material.GOLD_NUGGET -> Material.GOLD_INGOT;
            case Material.GOLD_INGOT -> Material.GOLD_BLOCK;
            case Material.REDSTONE -> Material.REDSTONE_BLOCK;
            case Material.LAPIS_LAZULI -> Material.LAPIS_BLOCK;
            case Material.DIAMOND -> Material.DIAMOND_BLOCK;
            case Material.EMERALD -> Material.EMERALD_BLOCK;
            case Material.NETHERITE_INGOT -> Material.NETHERITE_BLOCK;
            case Material.AMETHYST_SHARD -> Material.AMETHYST_BLOCK;
            case Material.RESIN_CLUMP -> Material.RESIN_BLOCK;
            case Material.GLOWSTONE_DUST -> Material.GLOWSTONE;
            case Material.WHEAT -> Material.HAY_BLOCK;
            case Material.MELON_SLICE -> Material.MELON;
            case Material.DRIED_KELP -> Material.DRIED_KELP_BLOCK;
            case Material.SUGAR_CANE -> null;
            case Material.HONEYCOMB -> Material.HONEYCOMB_BLOCK;
            case Material.SLIME_BALL -> Material.SLIME_BLOCK;
            case Material.BONE_MEAL -> Material.BONE_BLOCK;
            case Material.SNOWBALL -> Material.SNOW_BLOCK;
            case Material.CLAY_BALL -> Material.CLAY;
            case Material.QUARTZ -> Material.QUARTZ_BLOCK;
            case Material.BAMBOO -> Material.BAMBOO_BLOCK;
            default -> null;
        };
    }
}
