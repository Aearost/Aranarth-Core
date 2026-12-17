package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles all necessary functionality relating to a dominion on Aranarth.
 */
public class Dominion {

    private final UUID id;
    private String name;
    private UUID leader;
    private List<UUID> members;
    private Map<UUID, DominionRank> memberRanks;
    private DominionPermissions dominionPermissions;
    private List<UUID> allied;
    private List<UUID> allianceRequests;
    private List<UUID> truced;
    private List<UUID> truceRequests;
    private List<UUID> enemied;
    private List<UUID> neutralRequests;
    private List<Chunk> chunks;
    private Location dominionHome;
    private String dominionHomeWorldName;
    private ItemStack[] food;
    private int foodPowerBeingConsumed;
    private int claimableResources;
    private final List<Double> claimFoodYields = new ArrayList<>();
    private Biome biomeResourcesBeingClaimed;
    private final Set<DominionResourceCategory> disabledResourceCategories = new HashSet<>();
    private List<UUID> conquered;
    private UUID conqueredRequest;
    private long conqueredRequestTimestamp;
    private long conqueredRequestDefenderLastSeen;
    private UUID rebelRequest;
    private long rebelRequestTimestamp;
    private long rebelRequestConquerorLastSeen;
    private long lastConquerAttemptTimestamp;
    private long lastRebelAttemptTimestamp;
    private long conqueredTimestamp;
    /** The siege on this Dominion's land, or null when it is not besieged. */
    private DominionSiege siege;

    private boolean memberPvpEnabled;
    private boolean mobSpawningEnabled;
    private boolean explosionEnabled;
    private boolean bendingEnabled;
    private int boughtChunks;

    // Dominion level system (1-5), updated automatically every 30 minutes.
    private int dominionLevel;
    private int cachedFarmlandCount;
    private int cachedLivestockCount;
    private final Map<String, Integer> cachedLivestockByWorld = new HashMap<>();
    private long foundedTimestamp;     // ms epoch; 0 = "ancient" (pre-feature legacy dominion)
    private long levelDropTimestamp;   // ms epoch when this dominion first dropped a level; 0 = compliant
    private int crumbleNotifiedChunks; // chunk count at the last crumble Discord notification; 0 = not crumbling

    private int boughtOutpostChunks;
    private int storedChunkCount = -1; // set when chunks can't be loaded (cross-server stub)
    private Set<Biome> cachedBiomes = new HashSet<>();
    private Map<String, String> regionChunkNames;  // chunk key - region name
    private Map<String, Set<UUID>> regionMembers;  // region name - member UUIDs
    private Set<String> publicRegions;             // names of regions that use the normal Dominion permissions
    private Map<String, String> regionMapColors;   // region name - map color (&x or &#RRGGBB), absent = Dominion's color
    private Map<String, Material> regionIcons;     // region name - GUI icon, absent = grass block
    // A null entry for a permission means it is inherited from the player's rank or relation
    private Map<UUID, Map<DominionPermission, Boolean>> playerPermissionOverrides;

    // Keep balance at the end
    private double balance;

    private String mapColor = ""; // stored as &x or &#RRGGBB; empty = default white

    public Dominion(UUID id, String name, UUID leader, List<UUID> members, Map<UUID, DominionRank> memberRanks,
            List<UUID> allied, List<UUID> truced, List<UUID> enemied,
            String worldName, List<Chunk> chunks, double x, double y, double z, float yaw, float pitch, ItemStack[] food,
            int claimableResources, List<UUID> conquered,
            DominionPermissions dominionPermissions,
            // Keep balance at the end
            double balance) {
        this.id = Objects.nonNull(id) ? id : UUID.randomUUID();
        name = ChatUtils.removeSpecialCharacters(name);
        this.name = name;
        this.leader = leader;
        this.allied = allied;
        this.allianceRequests = new ArrayList<>();
        this.truced = truced;
        this.truceRequests = new ArrayList<>();
        this.enemied = enemied;
        this.neutralRequests = new ArrayList<>();
        this.members = members;
        this.memberRanks = Objects.nonNull(memberRanks) ? memberRanks : new HashMap<>();
        this.dominionPermissions = Objects.nonNull(dominionPermissions) ? dominionPermissions : DominionPermissions.createDefaults();
        this.regionChunkNames = new HashMap<>();
        this.regionMembers = new HashMap<>();
        this.publicRegions = new HashSet<>();
        this.regionMapColors = new HashMap<>();
        this.regionIcons = new HashMap<>();
        this.playerPermissionOverrides = new HashMap<>();
        this.chunks = chunks;
        // worldName may be stored in "smp:<name>" form to distinguish SMP worlds from Survival worlds.
        // Strip the prefix to get the actual Bukkit world name for this server.
        String actualWorldName = Objects.nonNull(worldName) && worldName.startsWith("smp:") ? worldName.substring(4) : worldName;
        this.dominionHome = new Location(Bukkit.getWorld(actualWorldName), x, y, z, yaw, pitch);
        this.dominionHomeWorldName = worldName;
        this.food = food;
        this.claimableResources = claimableResources;
        this.biomeResourcesBeingClaimed = null;
        this.conquered = conquered;
        this.conqueredRequest = null;

        // Dominion level system defaults
        this.dominionLevel = 1;
        this.cachedFarmlandCount = 0;
        this.cachedLivestockCount = 0;
        this.foundedTimestamp = 0L;

        // Keep balance at the end
        this.balance = balance;
    }

    /**
     * Provides the dominion's stable unique ID.
     *
     * @return The dominion's stable unique ID.
     */
    public UUID getId() {
        return id;
    }

    /**
     * Provides the dominion's name.
     *
     * @return The dominion's name.
     */
    public String getName() {
        return name;
    }

    /**
     * Updates the dominion's name.
     *
     * @param name The new name of the dominion.
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Provides the dominion's leader's UUID.
     *
     * @return the dominion's leader's UUID.
     */
    public UUID getLeader() {
        return leader;
    }

    /**
     * Updates the dominion's leader's UUID.
     *
     * @param leader The dominion's leader's UUID.
     */
    public void setLeader(UUID leader) {
        this.leader = leader;
    }

    /**
     * Provides the list of players that are trusted to open the dominion.
     *
     * @return the list of players that are trusted to open the dominion.
     */
    public List<UUID> getMembers() {
        return this.members;
    }

    /**
     * Updates the list of players that are trusted in the dominion.
     *
     * @param members The list of players that will be in the dominion.
     */
    public void setMembers(List<UUID> members) {
        this.members = members;
    }

    /**
     * Provides the map of member UUIDs to their respective ranks.
     *
     * @return The map of member UUIDs to their ranks.
     */
    public Map<UUID, DominionRank> getMemberRanks() {
        return memberRanks;
    }

    /**
     * Updates the map of member UUIDs to their respective ranks.
     *
     * @param memberRanks The new member ranks map.
     */
    public void setMemberRanks(Map<UUID, DominionRank> memberRanks) {
        this.memberRanks = memberRanks;
    }

    /**
     * Provides the rank of a specific member.
     *
     * @param uuid The UUID of the member.
     * @return The rank of the member, or null if not found.
     */
    public DominionRank getMemberRank(UUID uuid) {
        return memberRanks.get(uuid);
    }

    /**
     * Sets the rank of a specific member.
     *
     * @param uuid The UUID of the member.
     * @param rank The rank to assign.
     */
    public void setMemberRank(UUID uuid, DominionRank rank) {
        memberRanks.put(uuid, rank);
    }

    /**
     * Provides the permissions configuration for this dominion.
     *
     * @return The DominionPermissions instance.
     */
    public DominionPermissions getDominionPermissions() {
        return dominionPermissions;
    }

    /**
     * Updates the permissions configuration for this dominion.
     *
     * @param dominionPermissions The new DominionPermissions instance.
     */
    public void setDominionPermissions(DominionPermissions dominionPermissions) {
        this.dominionPermissions = dominionPermissions;
    }

    /**
     * Provides the full map of per-player permission overrides.
     *
     * @return A map of player UUID to their permission overrides (permission - Boolean override, null means inherited).
     */
    public Map<UUID, Map<DominionPermission, Boolean>> getPlayerPermissionOverrides() {
        if (Objects.isNull(playerPermissionOverrides)) {
            playerPermissionOverrides = new HashMap<>();
        }
        return playerPermissionOverrides;
    }

    /**
     * Replaces the full per-player permission overrides map (used during persistence load).
     *
     * @param overrides The new overrides map.
     */
    public void setPlayerPermissionOverrides(Map<UUID, Map<DominionPermission, Boolean>> overrides) {
        this.playerPermissionOverrides = Objects.nonNull(overrides) ? overrides : new HashMap<>();
    }

    /**
     * Returns the explicit override value for a specific player and permission.
     *
     * @param playerUuid The player's UUID.
     * @param permission The permission to check.
     * @return True/false if explicitly overridden, or null if inherited.
     */
    public Boolean getPlayerPermissionOverride(UUID playerUuid, DominionPermission permission) {
        Map<DominionPermission, Boolean> overrides = getPlayerPermissionOverrides().get(playerUuid);
        if (Objects.isNull(overrides)) {
            return null;
        }
        return overrides.get(permission);
    }

    /**
     * Toggles an explicit override for the given player and permission.
     *
     * @param playerUuid The player's UUID.
     * @param permission The permission to toggle.
     * @param inheritedValue The value the player would inherit without any override.
     */
    public void togglePlayerPermissionOverride(UUID playerUuid, DominionPermission permission, boolean inheritedValue) {
        Map<DominionPermission, Boolean> overrides = getPlayerPermissionOverrides().computeIfAbsent(playerUuid, k -> new HashMap<>());
        boolean newValue = overrides.containsKey(permission) ? !overrides.get(permission) : !inheritedValue;
        if (newValue == inheritedValue) {
            // Toggled back to inherited - remove the override so no stale * marker remains
            overrides.remove(permission);
            if (overrides.isEmpty()) {
                getPlayerPermissionOverrides().remove(playerUuid);
            }
        } else {
            overrides.put(permission, newValue);
        }
    }

    /**
     * Removes all per-player permission overrides for the given player.
     *
     * @param playerUuid The player's UUID.
     */
    public void clearPlayerPermissionOverrides(UUID playerUuid) {
        getPlayerPermissionOverrides().remove(playerUuid);
    }

    /**
     * Provides the chunk-to-region-name map (chunk key - region name).
     */
    public Map<String, String> getRegionChunkNames() {
        if (Objects.isNull(regionChunkNames)) {
            regionChunkNames = new HashMap<>();
        }
        return regionChunkNames;
    }

    /**
     * Replaces the chunk-to-region-name map.
     */
    public void setRegionChunkNames(Map<String, String> regionChunkNames) {
        this.regionChunkNames = Objects.nonNull(regionChunkNames) ? regionChunkNames : new HashMap<>();
    }

    /**
     * Provides the region-name-to-members map (region name - member UUIDs).
     */
    public Map<String, Set<UUID>> getRegionMembers() {
        if (Objects.isNull(regionMembers)) {
            regionMembers = new HashMap<>();
        }
        return regionMembers;
    }

    /**
     * Replaces the region-name-to-members map.
     */
    public void setRegionMembers(Map<String, Set<UUID>> regionMembers) {
        this.regionMembers = Objects.nonNull(regionMembers) ? regionMembers : new HashMap<>();
    }

    /**
     * Provides the names of the regions that are public. A public region adds no restrictions, while a
     * private region can only be used by its members.
     */
    public Set<String> getPublicRegions() {
        if (Objects.isNull(publicRegions)) {
            publicRegions = new HashSet<>();
        }
        return publicRegions;
    }

    /**
     * Replaces the names of the regions that are public.
     */
    public void setPublicRegions(Set<String> publicRegions) {
        this.publicRegions = Objects.nonNull(publicRegions) ? publicRegions : new HashSet<>();
    }

    /**
     * Determines whether the given region is public.
     */
    public boolean isRegionPublic(String regionName) {
        return getPublicRegions().contains(regionName);
    }

    /**
     * Provides the map colors of the regions that have their own color.
     */
    public Map<String, String> getRegionMapColors() {
        if (Objects.isNull(regionMapColors)) {
            regionMapColors = new HashMap<>();
        }
        return regionMapColors;
    }

    /**
     * Replaces the map colors of the regions that have their own color.
     */
    public void setRegionMapColors(Map<String, String> regionMapColors) {
        this.regionMapColors = Objects.nonNull(regionMapColors) ? regionMapColors : new HashMap<>();
    }

    /**
     * Provides the GUI icons of the regions that have their own icon.
     */
    public Map<String, Material> getRegionIcons() {
        if (Objects.isNull(regionIcons)) {
            regionIcons = new HashMap<>();
        }
        return regionIcons;
    }

    /**
     * Replaces the GUI icons of the regions that have their own icon.
     */
    public void setRegionIcons(Map<String, Material> regionIcons) {
        this.regionIcons = Objects.nonNull(regionIcons) ? regionIcons : new HashMap<>();
    }

    /**
     * Provides the GUI icon of the given region.
     */
    public Material getRegionIcon(String regionName) {
        return getRegionIcons().getOrDefault(regionName, Material.GRASS_BLOCK);
    }

    /**
     * Provides the list of Dominion leaders that are allies.
     *
     * @return The list of Dominion leaders that are allies.
     */
    public List<UUID> getAllied() {
        return allied;
    }

    /**
     * Updates the list of Dominion leaders that are allies.
     *
     * @param allied The list of Dominion leaders that are allies.
     */
    public void setAllied(List<UUID> allied) {
        this.allied = allied;
    }

    /**
     * Provides the list of Dominion leaders that have sent Alliance requests.
     *
     * @return The list of Dominion leaders that have sent Alliance requests.
     */
    public List<UUID> getAllianceRequests() {
        return allianceRequests;
    }

    /**
     * Updates the list of Dominion leaders that have sent Alliance requests.
     *
     * @param allianceRequests The list of Dominion leaders that have sent Alliance requests.
     */
    public void setAllianceRequests(List<UUID> allianceRequests) {
        this.allianceRequests = allianceRequests;
    }

    /**
     * Provides the list of Dominion leaders that are truced.
     *
     * @return The list of Dominion leaders that are truced.
     */
    public List<UUID> getTruced() {
        return truced;
    }

    /**
     * Updates the list of Dominion leaders that are truced.
     *
     * @param truced The list of Dominion leaders that are truced.
     */
    public void setTruced(List<UUID> truced) {
        this.truced = truced;
    }

    /**
     * Provides the list of Dominion leaders that have sent Truce requests.
     *
     * @return The list of Dominion leaders that have sent Truce requests.
     */
    public List<UUID> getTruceRequests() {
        return truceRequests;
    }

    /**
     * Updates the list of Dominion leaders that have sent Truce requests.
     *
     * @param truceRequests The list of Dominion leaders that have sent Truce requests.
     */
    public void setTruceRequests(List<UUID> truceRequests) {
        this.truceRequests = truceRequests;
    }

    /**
     * Provides the list of Dominion leaders that are enemies.
     *
     * @return The list of Dominion leaders that are enemies.
     */
    public List<UUID> getEnemied() {
        return enemied;
    }

    /**
     * Updates the list of Dominion leaders that are enemies.
     *
     * @param enemied The list of Dominion leaders that are enemies.
     */
    public void setEnemied(List<UUID> enemied) {
        this.enemied = enemied;
    }

    /**
     * Provides the list of Dominion leaders that have sent Neutrality requests.
     *
     * @return The list of Dominion leaders that have sent Neutrality requests.
     */
    public List<UUID> getNeutralRequests() {
        return neutralRequests;
    }

    /**
     * Updates the list of Dominion leaders that have sent Neutrality requests.
     *
     * @param neutralRequests The list of Dominion leaders that have sent Neutrality requests.
     */
    public void setNeutralRequests(List<UUID> neutralRequests) {
        this.neutralRequests = neutralRequests;
    }

    /**
     * Provides the current chunks of the dominion.
     *
     * @return The current chunks of the dominion.
     */
    public List<Chunk> getChunks() {
        return chunks;
    }

    /**
     * Updates the chunks of the dominion.
     *
     * @param chunks The new chunks of the dominion.
     */
    public void setChunks(List<Chunk> chunks) {
        this.chunks = chunks;
    }

    /**
     * Returns the number of claimed chunks. Uses the loaded chunk list when available,
     * falling back to the stored count for cross-server stubs where the world isn't loaded.
     */
    public int getChunkCount() {
        return storedChunkCount >= 0 && chunks.isEmpty() ? storedChunkCount : chunks.size();
    }

    public void setStoredChunkCount(int count) {
        this.storedChunkCount = count;
    }

    /**
     * Provides the current Location of the dominion's home.
     *
     * @return The current Location of the dominion's home.
     */
    public Location getDominionHome() {
        return dominionHome;
    }

    /**
     * Updates the Location of the dominion's home.
     */
    public String getDominionHomeWorldName() {
        return dominionHomeWorldName;
    }

    public void setDominionHome(Location dominionHome) {
        this.dominionHome = dominionHome;
        if (Objects.nonNull(dominionHome) && Objects.nonNull(dominionHome.getWorld())) {
            this.dominionHomeWorldName = AranarthUtils.toStoredDominionWorldName(dominionHome.getWorld().getName());
        }
    }

    /**
     * Returns whether PvP between members of this dominion is enabled.
     *
     * @return True if member PvP is enabled.
     */
    public boolean isMemberPvpEnabled() {
        return memberPvpEnabled;
    }

    /**
     * Sets whether PvP between members of this dominion is enabled.
     *
     * @param memberPvpEnabled True to allow members to harm each other.
     */
    public void setMemberPvpEnabled(boolean memberPvpEnabled) {
        this.memberPvpEnabled = memberPvpEnabled;
    }

    /**
     * Returns whether mob spawning is allowed in this dominion's chunks.
     *
     * @return True if mob spawning is allowed.
     */
    public boolean isMobSpawningEnabled() {
        return mobSpawningEnabled;
    }

    /**
     * Sets whether mob spawning is allowed in this dominion's chunks.
     *
     * @param mobSpawningEnabled True to allow mobs to spawn.
     */
    public void setMobSpawningEnabled(boolean mobSpawningEnabled) {
        this.mobSpawningEnabled = mobSpawningEnabled;
    }

    public boolean isExplosionEnabled() {
        return explosionEnabled;
    }

    public void setExplosionEnabled(boolean explosionEnabled) {
        this.explosionEnabled = explosionEnabled;
    }

    /**
     * Returns whether bending is enabled in this dominion.
     */
    public boolean isBendingEnabled() {
        return bendingEnabled;
    }

    /**
     * Sets whether bending is globally enabled in this dominion.
     *
     * @param bendingEnabled True to allow bending (defers to per-relation permissions), false to block everyone.
     */
    public void setBendingEnabled(boolean bendingEnabled) {
        this.bendingEnabled = bendingEnabled;
    }

    /**
     * Provides the number of extra chunks purchased beyond the member-based limit.
     *
     * @return The number of bought extra chunks.
     */
    public int getBoughtChunks() {
        return boughtChunks;
    }

    /**
     * Updates the number of extra chunks purchased beyond the member-based limit.
     *
     * @param boughtChunks The new count of bought extra chunks.
     */
    public void setBoughtChunks(int boughtChunks) {
        this.boughtChunks = boughtChunks;
    }

    /**
     * Provides the maximum number of chunks this Dominion is allowed to claim,
     * based on member count and bought chunks.
     *
     * @return The maximum claimable chunk count.
     */
    public int getMaxChunks() {
        return this.members.size() * 25 + this.boughtChunks;
    }

    /**
     * Provides the balance of the dominion.
     *
     * @return The balance of the dominion.
     */
    public double getBalance() {
        return balance;
    }

    /**
     * Updates the balance of the dominion.
     *
     * @param balance The new balance of the dominion.
     */
    public void setBalance(double balance) {
        this.balance = balance;
    }

    /**
     * Provides the raw map color code for this dominion (e.g. "&a" or "&#FF5500"), or empty string for the default.
     */
    public String getMapColor() {
        return mapColor;
    }

    /**
     * Returns the map color code to use when rendering this dominion on the /dominion map.
     * Falls back to white ("&f") if no custom color has been set.
     */
    public String getMapColorCode() {
        return mapColor.isEmpty() ? "&f" : mapColor;
    }

    /**
     * Sets the raw map color code for this dominion.
     *
     * @param mapColor The color code string (e.g. "&a", "&#FF5500") or empty to reset to default.
     */
    public void setMapColor(String mapColor) {
        this.mapColor = Objects.isNull(mapColor) ? "" : mapColor;
    }

    /**
     * Provides the food that a dominion has stored.
     *
     * @return The food that a dominion has stored.
     */
    public ItemStack[] getFood() {
        return food;
    }

    /**
     * Updates the food that a dominion has stored.
     *
     * @param food The food that a dominion has stored.
     */
    public void setFood(ItemStack[] food) {
        this.food = food;
    }

    /**
     * Provides the temporary variable tracking the power from the food item that is currently being consumed.
     *
     * @return The temporary variable tracking the power from the food item that is currently being consumed.
     */
    public int getFoodPowerBeingConsumed() {
        return foodPowerBeingConsumed;
    }

    /**
     * Updates the temporary variable tracking the power from the food item that is currently being consumed.
     *
     * @param foodPowerBeingConsumed The temporary variable tracking the power from the food item that is currently being consumed.
     */
    public void setFoodPowerBeingConsumed(int foodPowerBeingConsumed) {
        this.foodPowerBeingConsumed = foodPowerBeingConsumed;
    }

    /**
     * Provides the chunk count of the Dominion when its last crumble notification was sent to Discord.
     *
     * @return The chunk count at the last crumble notification, or 0 if the Dominion is not crumbling.
     */
    public int getCrumbleNotifiedChunks() {
        return crumbleNotifiedChunks;
    }

    /**
     * Updates the chunk count of the Dominion when its last crumble notification was sent to Discord.
     *
     * @param crumbleNotifiedChunks The chunk count at the last crumble notification, or 0 if the Dominion is not crumbling.
     */
    public void setCrumbleNotifiedChunks(int crumbleNotifiedChunks) {
        this.crumbleNotifiedChunks = crumbleNotifiedChunks;
    }

    /**
     * Provides the number of available resource claims a Dominion has available.
     *
     * @return The number of available resource claims a Dominion has available.
     */
    public int getClaimableResources() {
        return claimableResources;
    }

    /**
     * Updates the number of available resource claims a Dominion has available.
     *
     * @param claimableResources The number of available resource claims a Dominion has available.
     */
    public void setClaimableResources(int claimableResources) {
        this.claimableResources = claimableResources;
    }

    /**
     * Provides the list of yield multipliers (0.33-1.0) for each pending claimable resource slot.
     */
    public List<Double> getClaimFoodYields() {
        return claimFoodYields;
    }

    /**
     * Provides the Biome that the Dominion is currently attempting to claim resources from.
     *
     * @return The Biome that the Dominion is currently attempting to claim resources from.
     */
    public Biome getBiomeResourcesBeingClaimed() {
        return biomeResourcesBeingClaimed;
    }

    /**
     * Updates the Biome that the Dominion is currently attempting to claim resources from.
     *
     * @param biomeResourcesBeingClaimed The Biome that the Dominion is currently attempting to claim resources from.
     */
    public void setBiomeResourcesBeingClaimed(Biome biomeResourcesBeingClaimed) {
        this.biomeResourcesBeingClaimed = biomeResourcesBeingClaimed;
    }

    /**
     * Provides the set of resource categories that are disabled for this Dominion's claims.
     *
     * @return The set of disabled resource categories.
     */
    public Set<DominionResourceCategory> getDisabledResourceCategories() {
        return disabledResourceCategories;
    }

    /**
     * Provides the list of Dominion leaders that have been conquered by this Dominion.
     *
     * @return The list of Dominion leaders that have been conquered by this Dominion.
     */
    public List<UUID> getConquered() {
        return conquered;
    }

    /**
     * Updates the list of Dominion leaders that have been conquered by this Dominion.
     *
     * @param conquered The list of Dominion leaders that have been conquered by this Dominion.
     */
    public void setConquered(List<UUID> conquered) {
        this.conquered = conquered;
    }

    /**
     * Provides the UUID of the Dominion leader that sent a conquer request.
     *
     * @return The UUID of the Dominion leader that sent a conquer request.
     */
    public UUID getConqueredRequest() {
        return conqueredRequest;
    }

    /**
     * Updates the UUID of the Dominion leader that sent a conquer request.
     *
     * @param conqueredRequest The UUID of the Dominion leader that sent a conquer request.
     */
    public void setConqueredRequest(UUID conqueredRequest) {
        this.conqueredRequest = conqueredRequest;
    }

    /**
     * Provides the timestamp of when the active conquer request was issued on this Dominion.
     *
     * @return The timestamp.
     */
    public long getConqueredRequestTimestamp() {
        return conqueredRequestTimestamp;
    }

    /**
     * Updates the timestamp of when the active conquer request was issued on this Dominion.
     *
     * @param conqueredRequestTimestamp The timestamp.
     */
    public void setConqueredRequestTimestamp(long conqueredRequestTimestamp) {
        this.conqueredRequestTimestamp = conqueredRequestTimestamp;
    }

    /**
     * Provides the timestamp of the last time any defending member logged on during an active conquest window.
     * Used for rolling 3-day inactivity detection (auto-conquest if no defender seen for 3 consecutive days).
     *
     * @return The timestamp in milliseconds, or 0 if not set.
     */
    public long getConqueredRequestDefenderLastSeen() {
        return conqueredRequestDefenderLastSeen;
    }

    /**
     * Updates the last-seen timestamp for defending members during an active conquest window.
     *
     * @param timestamp The timestamp in milliseconds.
     */
    public void setConqueredRequestDefenderLastSeen(long timestamp) {
        this.conqueredRequestDefenderLastSeen = timestamp;
    }

    /**
     * Provides the timestamp of the last time this Dominion issued a conquer attempt.
     *
     * @return The timestamp.
     */
    public long getLastConquerAttemptTimestamp() {
        return lastConquerAttemptTimestamp;
    }

    /**
     * Updates the timestamp of the last time this Dominion issued a conquer attempt.
     *
     * @param lastConquerAttemptTimestamp The timestamp.
     */
    public void setLastConquerAttemptTimestamp(long lastConquerAttemptTimestamp) {
        this.lastConquerAttemptTimestamp = lastConquerAttemptTimestamp;
    }

    /**
     * Provides the UUID of the Dominion leader of the conquered Dominion.
     *
     * @return The UUID of the Dominion leader of the conquered Dominion.
     */
    public UUID getRebelRequest() {
        return rebelRequest;
    }

    /**
     * Updates the UUID of the Dominion leader of the conquered Dominion.
     *
     * @param rebelRequest The UUID of the Dominion leader of the conquered Dominion.
     */
    public void setRebelRequest(UUID rebelRequest) {
        this.rebelRequest = rebelRequest;
    }

    /**
     * Provides the timestamp of when the active rebel request was issued on this Dominion.
     *
     * @return The timestamp, or 0 if none.
     */
    public long getRebelRequestTimestamp() {
        return rebelRequestTimestamp;
    }

    /**
     * Updates the timestamp of when the rebel request was issued on this Dominion.
     *
     * @param rebelRequestTimestamp The timestamp, or 0 to clear.
     */
    public void setRebelRequestTimestamp(long rebelRequestTimestamp) {
        this.rebelRequestTimestamp = rebelRequestTimestamp;
    }

    /**
     * Provides the last time any member of this (conquering) Dominion logged on since a rebellion started.
     * Used for the rolling 3-day inactivity check. 0 means never updated.
     *
     * @return The timestamp, or 0 if no rebellion is active.
     */
    public long getRebelRequestConquerorLastSeen() {
        return rebelRequestConquerorLastSeen;
    }

    /**
     * Updates the last-seen timestamp for the conquering Dominion during an active rebellion.
     *
     * @param rebelRequestConquerorLastSeen The timestamp.
     */
    public void setRebelRequestConquerorLastSeen(long rebelRequestConquerorLastSeen) {
        this.rebelRequestConquerorLastSeen = rebelRequestConquerorLastSeen;
    }

    /**
     * Provides the timestamp of when the last rebellion attempt by this Dominion ended.
     * Used to enforce the 3-day rebellion cooldown.
     *
     * @return The timestamp, or 0 if they have never rebelled.
     */
    public long getLastRebelAttemptTimestamp() {
        return lastRebelAttemptTimestamp;
    }

    /**
     * Updates the timestamp of when the last rebellion attempt ended.
     *
     * @param lastRebelAttemptTimestamp The timestamp, or 0 to clear.
     */
    public void setLastRebelAttemptTimestamp(long lastRebelAttemptTimestamp) {
        this.lastRebelAttemptTimestamp = lastRebelAttemptTimestamp;
    }

    /**
     * Provides the timestamp of when this Dominion was conquered.
     *
     * @return The epoch millisecond when conquest completed, or 0 if never conquered.
     */
    public long getConqueredTimestamp() {
        return conqueredTimestamp;
    }

    /**
     * Updates the timestamp of when this Dominion was conquered.
     *
     * @param conqueredTimestamp The epoch millisecond when conquest completed, or 0 to clear.
     */
    public void setConqueredTimestamp(long conqueredTimestamp) {
        this.conqueredTimestamp = conqueredTimestamp;
    }

    public DominionSiege getSiege() {
        return siege;
    }

    public void setSiege(DominionSiege siege) {
        this.siege = siege;
    }

    /**
     * Provides the current dominion level (1-5).
     *
     * @return The dominion level.
     */
    public int getDominionLevel() {
        return dominionLevel;
    }

    /**
     * Updates the dominion level (1-5).
     *
     * @param dominionLevel The new dominion level.
     */
    public void setDominionLevel(int dominionLevel) {
        this.dominionLevel = dominionLevel;
    }

    /**
     * Provides the cached farmland-with-crop count from the last periodic scan.
     *
     * @return The cached farmland block count.
     */
    public int getCachedFarmlandCount() {
        return cachedFarmlandCount;
    }

    /**
     * Updates the cached farmland-with-crop count.
     *
     * @param cachedFarmlandCount The new count.
     */
    public void setCachedFarmlandCount(int cachedFarmlandCount) {
        this.cachedFarmlandCount = cachedFarmlandCount;
    }

    /**
     * Provides the cached domesticated livestock count from the last periodic scan.
     *
     * @return The cached livestock count.
     */
    public int getCachedLivestockCount() {
        return cachedLivestockCount;
    }

    /**
     * Updates the cached domesticated livestock count.
     *
     * @param cachedLivestockCount The new count.
     */
    public void setCachedLivestockCount(int cachedLivestockCount) {
        this.cachedLivestockCount = cachedLivestockCount;
    }

    /**
     * Provides the per-world livestock count cache, used to preserve counts for unloaded worlds.
     *
     * @return Mutable map of world name - last known livestock count.
     */
    public Map<String, Integer> getCachedLivestockByWorld() {
        return cachedLivestockByWorld;
    }

    /**
     * Provides the epoch-millisecond timestamp when this dominion was founded.
     * A value of 0 indicates a legacy dominion (treated as "ancient" for age criteria).
     *
     * @return The founded timestamp, or 0 for legacy dominions.
     */
    public long getFoundedTimestamp() {
        return foundedTimestamp;
    }

    /**
     * Updates the epoch-millisecond timestamp when this dominion was founded.
     *
     * @param foundedTimestamp The founded timestamp.
     */
    public void setFoundedTimestamp(long foundedTimestamp) {
        this.foundedTimestamp = foundedTimestamp;
    }

    /**
     * Provides the epoch-millisecond timestamp when this dominion first dropped a level.
     * A value of 0 indicates the dominion is currently compliant (no active penalty window).
     *
     * @return The level-drop timestamp, or 0 if compliant.
     */
    public long getLevelDropTimestamp() {
        return levelDropTimestamp;
    }

    /**
     * Updates the epoch-millisecond timestamp when this dominion first dropped a level.
     * Set to 0 to clear the penalty window (dominion has recovered).
     *
     * @param levelDropTimestamp The timestamp, or 0 to clear.
     */
    public void setLevelDropTimestamp(long levelDropTimestamp) {
        this.levelDropTimestamp = levelDropTimestamp;
    }

    public Set<Biome> getCachedBiomes() {
        return cachedBiomes;
    }

    public void setCachedBiomes(Set<Biome> cachedBiomes) {
        this.cachedBiomes = cachedBiomes;
    }

    /**
     * Provides the number of extra outpost chunks purchased beyond each outpost's base limit.
     * This value applies equally to every outpost owned by this dominion.
     *
     * @return The number of bought extra outpost chunks.
     */
    public int getBoughtOutpostChunks() {
        return boughtOutpostChunks;
    }

    /**
     * Updates the number of extra outpost chunks purchased.
     *
     * @param boughtOutpostChunks The new count.
     */
    public void setBoughtOutpostChunks(int boughtOutpostChunks) {
        this.boughtOutpostChunks = boughtOutpostChunks;
    }

    /**
     * Determines if this Dominion and the other Dominion are mutual allies.
     * Both dominions must have each other in their allied lists.
     *
     * @param other The other Dominion.
     * @return True if both dominions are allied with each other.
     */
    public boolean isAllied(Dominion other) {
        return this.allied.contains(other.leader) && other.allied.contains(this.leader);
    }

    /**
     * Determines if this Dominion and the other Dominion have a mutual truce.
     * Both dominions must have each other in their truced lists.
     *
     * @param other The other Dominion.
     * @return True if both dominions are truced with each other.
     */
    public boolean isTruced(Dominion other) {
        return this.truced.contains(other.leader) && other.truced.contains(this.leader);
    }

    /**
     * Determines if this Dominion and the other Dominion are enemies.
     * If either dominion has the other in their enemy list, both are considered enemies.
     *
     * @param other The other Dominion.
     * @return True if either dominion has marked the other as an enemy.
     */
    public boolean isEnemied(Dominion other) {
        return this.enemied.contains(other.leader) || other.enemied.contains(this.leader);
    }

    /**
     * Determines if this Dominion and the other Dominion are neutral with each other.
     * Two dominions are neutral if they are not allied, truced, or enemied.
     *
     * @param other The other Dominion.
     * @return True if the two dominions have no active relationship.
     */
    public boolean isNeutral(Dominion other) {
        return !isAllied(other) && !isTruced(other) && !isEnemied(other);
    }

    /**
     * Determines if this Dominion is the same as the other Dominion.
     *
     * @param other The other Dominion.
     * @return True if both dominions share the same stable ID.
     */
    public boolean isSameDominion(Dominion other) {
        return this.id.equals(other.id);
    }
}
