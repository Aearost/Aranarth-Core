package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.FireType;
import com.aearost.aranarthcore.enums.PrefixStyle;
import com.aearost.aranarthcore.enums.Pronouns;
import com.aearost.aranarthcore.enums.RankBoost;
import org.bukkit.Location;
import org.bukkit.MusicInstrument;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles all necessary functionality relating to a player on Aranarth.
 */
public class AranarthPlayer {

    private String username;
    private boolean isStandingOnHomePad;
    private int currentGuiPageNum;
    private String nickname;
    private String survivalInventory;
    private String survivalEnderChest;
    private double survivalHealth;
    private int survivalFoodLevel;
    private float survivalSaturation;
    private int survivalExpLevel;
    private float survivalExpProgress;
    private String survivalEffects = "";
    // -1 means the value was never saved, so the server's own player data is used
    private double lifeRipDrain = -1;
    private double lifeRipGain = -1;
    private String arenaInventory;
    private String creativeInventory;
    private int blacklistingMethod;
    private int lastActiveBlacklistingMethod = 0;
    private HashMap<ItemStack, Integer> potions;
    private List<ItemStack> arrows;
    private List<ItemStack> blacklist;
    private List<BlacklistPreset> blacklistPresets = new ArrayList<>();
    private int activePresetIndex = -1;
    private boolean isHitByTippedArrow;
    private float expBeforeDeath;
    private int levelBeforeDeath;
    private boolean isAddingToShulker;
    private List<RandomItem> randomItems;
    private List<RandomizerPreset> randomizerPresets = new ArrayList<>();
    private boolean isRandomizing;
    private boolean isMissingItemMessageSent;
    private double balance;
    private double balanceSnapshot = -1.0;
    private int potionQuantityToRemove;
    private UUID trustedPlayerUUID;
    private UUID untrustedPlayerUUID;
    private boolean isLockingContainer;
    private boolean isUnlockingContainer;
    private Pronouns pronouns;
    private int rank;
    private int saintRank;
    private int councilRank;
    private int architectRank;
    private Dominion pendingDominion;
    private List<Home> homes;
    private String muteEndDate;
    private UUID teleportToUuid;
    private UUID teleportFromUuid;
    private long teleportRequestTime;
    public static final long TELEPORT_REQUEST_TTL_MS = 2 * 60 * 1000L;
    private Location lastKnownTeleportLocation;
    private int particleNum = 100;
    private boolean isAddingPotions = false;
    private HashMap<Perk, Integer> perks = new HashMap<>();
    private boolean isInAdminMode = false;
    private boolean isInArchitectMode = false;
    private long saintExpireDate;
    private int permanentSaintRank;
    private long conquestDisbandCooldownEnd = 0;
    private boolean isCompressingItems = true;
    private int bulkTransactionNum = 0;
    private Location bulkTransactionShopLocation = null;
    private boolean isOpeningCrateWithCyclingItem = false;
    private CrateType crateTypeBeingOpened = null;
    private boolean isAutoClaimEnabled = false;
    private String autoClaimRegion = null;
    private boolean isTogglingMessages = false;
    private boolean isTogglingChat = false;
    private boolean isTogglingTp = false;
    private boolean isTogglingChangeClaim = false;
    private FireType fireType = FireType.DEFAULT;
    private boolean isUsingGoatHorn = false;
    private HashMap<MusicInstrument, Long> horns = new HashMap<>();
    private long lastWorldCommandUse = 0;
    private HashMap<EntityType, List<Sentinel>> sentinel = new HashMap<>();
    private int plentifulBlocksToDestroy = 0;
    private AfkLocation afkLocation = null;
    private long afkStartTime = 0;
    /** The reason given through {@code /afk}, with its color codes in {@code &} form, or null for none. */
    private String afkReason = null;
    private int votePointsSpent = 0;
    private UUID lastReceivedMessage = null;
    private boolean isUsingSpawnBoost = true;
    private HashMap<UUID, Long> combatLogTime = new HashMap<>();
    private boolean isTogglingInventoryAssist = false;
    private boolean isAutoLockingChests = true;
    private String firstJoinDate = "";
    private boolean isVanished = false;
    private boolean isInCouncilChat = false;
    private boolean isInDominionChat = false;
    private String dominionChatType = "dominion";
    private boolean isInSpyMode = false;
    private boolean isHurtingOwnPets = false;
    private boolean isGradientChatEnabled = false;
    private String gradientChatColors = "";
    private boolean isGradientChatBold = false;
    private UUID petTransferUuid = null;
    private boolean isDayMessageDisabled = false;
    private boolean isWeatherMessageDisabled = false;
    private boolean isBulkSellShulkerEnabled = false;
    private boolean isDominionMsgCompact = false;
    private boolean isInteractiveChatEnabled = true;
    private boolean isEmojiEnabled = true;
    private boolean isSizeScaleEnabled = true;
    private boolean isReaperDisabled = false;
    private boolean isServerTipsDisabled = false;
    private boolean isSitDisabled = false;
    private boolean isJobsMessageDisabled = false;
    private boolean isBigTreeDisabled = false;
    private boolean isAranarthiumParticlesDisabled = false;
    private final Set<String> disabledTrees = new HashSet<>();
    private final Set<RankBoost> disabledRankBoosts = EnumSet.noneOf(RankBoost.class);
    private boolean isArmorHidden = false;
    private String sitCushionColor = "WHITE";
    private PrefixStyle councilPrefixStyle = PrefixStyle.SYMBOL;
    private PrefixStyle saintPrefixStyle = PrefixStyle.SYMBOL;
    private PrefixStyle rankPrefixStyle = PrefixStyle.FULL;
    private int joinSoundVolume = 100;
    private int leaveSoundVolume = 100;
    private int voteSoundVolume = 100;
    private int crateSoundVolume = 100;
    private int weatherSoundVolume = 100;
    private int newDaySoundVolume = 100;
    private int newMonthSoundVolume = 100;
    private int privateMsgSoundVolume = 100;
    private int teleportSoundVolume = 100;
    private int avatarSoundVolume = 100;
    private int dominionSoundVolume = 100;
    private int aranarthiumSoundVolume = 100;
    private int chatGameSoundVolume = 100;
    private int chestSortSoundVolume = 100;
    private int jobsSoundVolume = 100;
    private int expStoreSoundVolume = 100;
    private int lowHealthSoundVolume = 100;
    private int voiceChatSoundVolume = 100;
    private int relicSoundVolume = 100;
    private int transportationSoundVolume = 100;
    private int customMobSoundVolume = 100;
    private long containerToggleExpiry = 0;
    private long bulkTransactionExpiry = 0;
    private int bulkTransactionQuantity = 0;
    private double bulkTransactionPrice = 0;
    private JobData jobData = new JobData();
    private boolean jobDataLoaded = false;
    private boolean isBarbarian = false;
    private long barbarianCooldownEnd = 0;
    private long infiniteLibraryCooldownEnd = 0;
    private String language = "en_US";

    public AranarthPlayer(String username) {
        this.username = username;
        this.isStandingOnHomePad = false;
        this.currentGuiPageNum = 0;
        this.nickname = "";
        this.survivalInventory = "";
        this.survivalEnderChest = "";
        this.survivalHealth = 20.0;
        this.survivalFoodLevel = 20;
        this.survivalSaturation = 5.0f;
        this.survivalExpLevel = 0;
        this.survivalExpProgress = 0.0f;
        this.arenaInventory = "";
        this.creativeInventory = "";
        this.potions = null;
        this.arrows = null;
        this.blacklist = null;
        this.blacklistingMethod = 0;
        this.isHitByTippedArrow = false;
        this.isAddingToShulker = true;
        this.randomItems = new ArrayList<>();
        this.isRandomizing = false;
        this.isMissingItemMessageSent = false;
        this.balance = 0.00;
        this.potionQuantityToRemove = 0;
        this.trustedPlayerUUID = null;
        this.untrustedPlayerUUID = null;
        this.isLockingContainer = false;
        this.isUnlockingContainer = false;
        this.rank = 0;
        this.saintRank = 0;
        this.councilRank = 0;
        this.architectRank = 0;
        this.pendingDominion = null;
        this.homes = new ArrayList<>();
        this.muteEndDate = "";
        this.pronouns = Pronouns.MALE;
        this.teleportFromUuid = null;
        this.teleportToUuid = null;
        this.lastKnownTeleportLocation = null;
        this.particleNum = 100;
        this.isAddingPotions = false;
        this.perks = new HashMap<>();
        this.isInAdminMode = false;
        this.saintExpireDate = 0;
        this.permanentSaintRank = 0;
        this.isCompressingItems = true;
        this.bulkTransactionNum = 0;
        this.votePointsSpent = 0;
        this.isAutoClaimEnabled = false;
        this.autoClaimRegion = null;
        this.isTogglingMessages = false;
        this.isTogglingChat = false;
        this.isTogglingTp = false;
        this.isTogglingChangeClaim = false;
        this.fireType = FireType.DEFAULT;
        this.isUsingGoatHorn = false;
        this.horns = new HashMap<>();
        this.lastWorldCommandUse = 0;
        this.sentinel = new HashMap<>();
        this.afkLocation = null;
        this.lastReceivedMessage = null;
        this.isUsingSpawnBoost = true;
        this.combatLogTime = new HashMap<>();
        this.isTogglingInventoryAssist = false;
        this.isAutoLockingChests = true;
        this.firstJoinDate = "";
        this.isVanished = false;
        this.isInCouncilChat = false;
        this.isHurtingOwnPets = false;
        this.isGradientChatEnabled = false;
        this.gradientChatColors = "";
        this.isGradientChatBold = false;
        this.petTransferUuid = null;
    }

    public AranarthPlayer(String username, String nickname, String survivalInventory, String arenaInventory,
            String creativeInventory, HashMap<ItemStack, Integer> potions, List<ItemStack> arrows,
            List<ItemStack> blacklist, int blacklistingMethod, double balance, int rank,
            int saintRank, int councilRank, int architectRank, List<Home> homes, String muteEndDate,
            int particleNum, HashMap<Perk, Integer> perks, long saintExpireDate, boolean isCompressingItems,
            int votePointsSpent, boolean isUsingSpawnBoost, String firstJoinDate,
            Pronouns pronouns) {
        this.username = username;
        this.isStandingOnHomePad = false;
        this.currentGuiPageNum = 0;
        this.nickname = nickname;
        this.survivalInventory = survivalInventory;
        this.survivalEnderChest = "";
        this.survivalHealth = 20.0;
        this.survivalFoodLevel = 20;
        this.survivalSaturation = 5.0f;
        this.survivalExpLevel = 0;
        this.survivalExpProgress = 0.0f;
        this.arenaInventory = arenaInventory;
        this.creativeInventory = creativeInventory;
        this.potions = potions;
        this.arrows = arrows;
        this.blacklist = blacklist;
        this.blacklistingMethod = blacklistingMethod;
        this.lastActiveBlacklistingMethod = blacklistingMethod == 1 ? 1 : 0;
        this.isHitByTippedArrow = false;
        this.isAddingToShulker = true;
        this.randomItems = null;
        this.isRandomizing = false;
        this.isMissingItemMessageSent = false;
        this.balance = balance;
        this.potionQuantityToRemove = 0;
        this.trustedPlayerUUID = null;
        this.untrustedPlayerUUID = null;
        this.isLockingContainer = false;
        this.isUnlockingContainer = false;
        this.rank = rank;
        this.saintRank = saintRank;
        this.councilRank = councilRank;
        this.architectRank = architectRank;
        this.pendingDominion = null;
        this.homes = homes;
        this.muteEndDate = muteEndDate;
        this.teleportFromUuid = null;
        this.teleportToUuid = null;
        this.lastKnownTeleportLocation = null;
        this.particleNum = particleNum;
        this.isAddingPotions = false;
        this.perks = perks;
        this.isInAdminMode = false;
        this.saintExpireDate = saintExpireDate;
        this.isCompressingItems = isCompressingItems;
        this.bulkTransactionNum = 0;
        this.votePointsSpent = votePointsSpent;
        this.isAutoClaimEnabled = false;
        this.autoClaimRegion = null;
        this.isTogglingMessages = false;
        this.isTogglingChat = false;
        this.isTogglingTp = false;
        this.isTogglingChangeClaim = false;
        this.fireType = FireType.DEFAULT;
        this.isUsingGoatHorn = false;
        this.horns = new HashMap<>();
        this.lastWorldCommandUse = 0;
        this.sentinel = new HashMap<>();
        this.afkLocation = null;
        this.lastReceivedMessage = null;
        this.isUsingSpawnBoost = isUsingSpawnBoost;
        this.combatLogTime = new HashMap<>();
        this.isTogglingInventoryAssist = false;
        this.isAutoLockingChests = true;
        this.firstJoinDate = firstJoinDate;
        this.isVanished = false;
        this.isInCouncilChat = false;
        this.isHurtingOwnPets = false;
        this.isGradientChatEnabled = false;
        this.gradientChatColors = "";
        this.isGradientChatBold = false;
        this.petTransferUuid = null;

        // Keep pronouns at the end
        this.pronouns = pronouns;
    }

    /**
     * Provides the username of the player.
     *
     * @return The current username.
     */
    public String getUsername() {
        return username;
    }

    /**
     * Updates the username of the player.
     *
     * @param username The new username.
     */
    public void setUsername(String username) {
        this.username = username;
    }

    /**
     * Provides confirmation whether the player is on a homepad.
     *
     * @return Confirmation whether they are on a homepad.
     */
    public boolean isStandingOnHomePad() {
        return isStandingOnHomePad;
    }

    /**
     * Updates whether the player is on a homepad.
     *
     * @param isStandingOnHomePad The new value.
     */
    public void setStandingOnHomePad(boolean isStandingOnHomePad) {
        this.isStandingOnHomePad = isStandingOnHomePad;
    }

    /**
     * Provides the current page of GUI the player is on.
     *
     * @return The current page number.
     */
    public int getCurrentGuiPageNum() {
        return currentGuiPageNum;
    }

    /**
     * Updates the current page number.
     *
     * @param currentGuiPageNum The new page number.
     */
    public void setCurrentGuiPageNum(int currentGuiPageNum) {
        this.currentGuiPageNum = currentGuiPageNum;
    }

    /**
     * Provides the player's current nickname.
     *
     * @return The current nickname.
     */
    public String getNickname() {
        return (Objects.isNull(nickname) || nickname.isEmpty()) ? getUsername() : nickname;
    }

    /**
     * Updates the current nickname.
     *
     * @param nickname The new nickname.
     */
    public void setNickname(String nickname) {
        nickname = nickname.replaceAll("\\|", "");
        this.nickname = nickname;
    }

    /**
     * Provides the player's current Survival inventory.
     *
     * @return The player's current Survival inventory.
     */
    public String getSurvivalInventory() {
        return Objects.isNull(survivalInventory) ? "" : survivalInventory;
    }

    /**
     * Updates the player's Survival inventory.
     *
     * @param survivalInventory The new Survival inventory.
     */
    public void setSurvivalInventory(String survivalInventory) {
        this.survivalInventory = survivalInventory;
    }

    /**
     * Provides the player's Survival ender chest contents.
     *
     * @return The Base64-serialized ender chest, or empty string if not yet saved.
     */
    public String getSurvivalEnderChest() {
        return Objects.isNull(survivalEnderChest) ? "" : survivalEnderChest;
    }

    /**
     * Updates the player's Survival ender chest contents.
     *
     * @param survivalEnderChest The Base64-serialized ender chest.
     */
    public void setSurvivalEnderChest(String survivalEnderChest) {
        this.survivalEnderChest = survivalEnderChest;
    }

    public double getSurvivalHealth() {
        return survivalHealth;
    }

    public void setSurvivalHealth(double survivalHealth) {
        this.survivalHealth = survivalHealth;
    }

    /**
     * Provides the potion effects the player had in Survival, serialized by AranarthUtils.serializePotionEffects().
     */
    public String getSurvivalEffects() {
        return survivalEffects;
    }

    public void setSurvivalEffects(String survivalEffects) {
        this.survivalEffects = survivalEffects;
    }

    /**
     * Provides the maximum health taken from the player by LifeRip, or -1 if it was never saved.
     */
    public double getLifeRipDrain() {
        return lifeRipDrain;
    }

    public void setLifeRipDrain(double lifeRipDrain) {
        this.lifeRipDrain = lifeRipDrain;
    }

    /**
     * Provides the maximum health gained by the player from LifeRip, or -1 if it was never saved.
     */
    public double getLifeRipGain() {
        return lifeRipGain;
    }

    public void setLifeRipGain(double lifeRipGain) {
        this.lifeRipGain = lifeRipGain;
    }

    public int getSurvivalFoodLevel() {
        return survivalFoodLevel;
    }

    public void setSurvivalFoodLevel(int survivalFoodLevel) {
        this.survivalFoodLevel = survivalFoodLevel;
    }

    public float getSurvivalSaturation() {
        return survivalSaturation;
    }

    public void setSurvivalSaturation(float survivalSaturation) {
        this.survivalSaturation = survivalSaturation;
    }

    public int getSurvivalExpLevel() {
        return survivalExpLevel;
    }

    public void setSurvivalExpLevel(int survivalExpLevel) {
        this.survivalExpLevel = survivalExpLevel;
    }

    public float getSurvivalExpProgress() {
        return survivalExpProgress;
    }

    public void setSurvivalExpProgress(float survivalExpProgress) {
        this.survivalExpProgress = survivalExpProgress;
    }

    /**
     * Provides the player's current Arena inventory.
     *
     * @return The player's current Arena inventory.
     */
    public String getArenaInventory() {
        return Objects.isNull(arenaInventory) ? "" : arenaInventory;
    }

    /**
     * Updates the player's Arena inventory.
     *
     * @param arenaInventory The new Arena inventory.
     */
    public void setArenaInventory(String arenaInventory) {
        this.arenaInventory = arenaInventory;
    }

    /**
     * Provides the player's current Creative inventory.
     *
     * @return The player's current Creative inventory.
     */
    public String getCreativeInventory() {
        return Objects.isNull(creativeInventory) ? "" : creativeInventory;
    }

    /**
     * Updates the player's Creative inventory.
     *
     * @param creativeInventory The new Creative inventory.
     */
    public void setCreativeInventory(String creativeInventory) {
        this.creativeInventory = creativeInventory;
    }

    /**
     * Provides the blacklisting method used by the player.
     *
     * @return The blacklisting method used by the player.
     */
    public int getBlacklistingMethod() {
        return blacklistingMethod;
    }

    /**
     * Updates the blacklisting method used by the player.
     *
     * @param blacklistingMethod The blacklisting method used by the player.
     */
    public void setBlacklistingMethod(int blacklistingMethod) {
        this.blacklistingMethod = blacklistingMethod;
        if (blacklistingMethod == 0 || blacklistingMethod == 1) {
            this.lastActiveBlacklistingMethod = blacklistingMethod;
        }
    }

    /**
     * Provides the blacklisting method (0 = ignore, 1 = trash) that is restored when the blacklist is toggled back on.
     *
     * @return The last active blacklisting method.
     */
    public int getLastActiveBlacklistingMethod() {
        return lastActiveBlacklistingMethod;
    }

    /**
     * Updates the blacklisting method (0 = ignore, 1 = trash) that is restored when the blacklist is toggled back on.
     *
     * @param lastActiveBlacklistingMethod The last active blacklisting method.
     */
    public void setLastActiveBlacklistingMethod(int lastActiveBlacklistingMethod) {
        this.lastActiveBlacklistingMethod = lastActiveBlacklistingMethod == 1 ? 1 : 0;
    }

    /**
     * Provides the List of potions that the player currently has in their potion inventory.
     *
     * @return The List of the player's potions.
     */
    public HashMap<ItemStack, Integer> getPotions() {
        return potions;
    }

    /**
     * Updates the player's current List of potions.
     *
     * @param potions The new List of potions.
     */
    public void setPotions(HashMap<ItemStack, Integer> potions) {
        this.potions = potions;
    }

    /**
     * Provides the List of arrows that the player currently has in their quiver.
     *
     * @return The List of the player's arrows.
     */
    public List<ItemStack> getArrows() {
        return arrows;
    }

    /**
     * Updates the player's current List of arrows.
     *
     * @param arrows The new List of arrows.
     */
    public void setArrows(List<ItemStack> arrows) {
        this.arrows = arrows;
    }

    /**
     * Provides the List of blacklisted items that the player has.
     *
     * @return The List of the player's blacklisted items.
     */
    public List<ItemStack> getBlacklist() {
        return blacklist;
    }

    /**
     * Updates the player's current List of blacklisted items.
     *
     * @param blacklist The new List of blacklisted Items.
     */
    public void setBlacklist(List<ItemStack> blacklist) {
        this.blacklist = blacklist;
    }

    public List<BlacklistPreset> getBlacklistPresets() {
        return blacklistPresets;
    }

    public void setBlacklistPresets(List<BlacklistPreset> blacklistPresets) {
        this.blacklistPresets = Objects.nonNull(blacklistPresets) ? blacklistPresets : new ArrayList<>();
    }

    public int getActivePresetIndex() {
        return activePresetIndex;
    }

    public void setActivePresetIndex(int activePresetIndex) {
        this.activePresetIndex = activePresetIndex;
    }

    /**
     * Returns the items from the currently active preset, or null.
     */
    public List<ItemStack> getActivePresetItems() {
        if (activePresetIndex < 0 || Objects.isNull(blacklistPresets) || blacklistPresets.isEmpty()) {
            return null;
        }
        if (activePresetIndex >= blacklistPresets.size()) {
            return null;
        }
        BlacklistPreset preset = blacklistPresets.get(activePresetIndex);
        if (Objects.isNull(preset) || Objects.isNull(preset.getItems()) || preset.getItems().isEmpty()) {
            return null;
        }
        return preset.getItems();
    }

    /**
     * Provides the current value confirming if they were hit by a tipped arrow.
     *
     * @return The current value confirming if they were hit by a tipped arrow.
     */
    public boolean isHitByTippedArrow() {
        return isHitByTippedArrow;
    }

    /**
     * Updates the player's current value confirming if they were hit by a tipped arrow.
     *
     * @param isHitByTippedArrow The new confirmation of if they were hit by a tipped arrow.
     */
    public void setHitByTippedArrow(boolean isHitByTippedArrow) {
        this.isHitByTippedArrow = isHitByTippedArrow;
    }

    /**
     * Provides the player's EXP before they died in the arena or creative world.
     *
     * @return The player's EXP before they died in the arena or creative world.
     */
    public float getExpBeforeDeath() {
        return expBeforeDeath;
    }

    /**
     * Updates the player's current EXP before they died in the arena or creative world.
     *
     * @param expBeforeDeath The player's current EXP before they died in the arena or creative world.
     */
    public void setExpBeforeDeath(float expBeforeDeath) {
        this.expBeforeDeath = expBeforeDeath;
    }

    /**
     * Provides the player's level before they died in the arena or creative world.
     *
     * @return The player's level before they died in the arena or creative world.
     */
    public int getLevelBeforeDeath() {
        return levelBeforeDeath;
    }

    /**
     * Updates the player's current level before they died in the arena or creative world.
     *
     * @param levelBeforeDeath The player's current level before they died in the arena or creative world.
     */
    public void setLevelBeforeDeath(int levelBeforeDeath) {
        this.levelBeforeDeath = levelBeforeDeath;
    }

    /**
     * Temporary variable tracking if the player is actively adding to their shulker box.
     *
     * @return Whether the player is adding to their shulker box.
     */
    public boolean isAddingToShulker() {
        return isAddingToShulker;
    }

    /**
     * Setting the temporary variable tracking whether the player is adding to their shulker box.
     *
     * @param isAddingToShulker Whether the player is adding to their shulker box.
     */
    public void setAddingToShulker(boolean isAddingToShulker) {
        this.isAddingToShulker = isAddingToShulker;
    }

    /**
     * Provides the items and percentages the player is randomizing.
     *
     * @return The list of items and percentages the player is randomizing.
     */
    public List<RandomItem> getRandomItems() {
        return randomItems;
    }

    /**
     * Setting the list of items and percentages the player is randomizing.
     *
     * @param randomItems The list of items and percentages the player will randomize.
     */
    public void setRandomItems(List<RandomItem> randomItems) {
        this.randomItems = randomItems;
    }

    /**
     * Provides the randomizer patterns the player has saved as presets.
     *
     * @return The player's saved randomizer presets.
     */
    public List<RandomizerPreset> getRandomizerPresets() {
        return randomizerPresets;
    }

    /**
     * Setting the randomizer patterns the player has saved as presets.
     *
     * @param randomizerPresets The player's saved randomizer presets.
     */
    public void setRandomizerPresets(List<RandomizerPreset> randomizerPresets) {
        this.randomizerPresets = Objects.nonNull(randomizerPresets) ? randomizerPresets : new ArrayList<>();
    }

    /**
     * Tracks if the player is actively randomizing items.
     *
     * @return Whether the player is randomizing items.
     */
    public boolean isRandomizing() {
        return isRandomizing;
    }

    /**
     * Setting whether the player is randomizing items.
     *
     * @param isRandomizing Whether the player is randomizing items.
     */
    public void isRandomizing(boolean isRandomizing) {
        this.isRandomizing = isRandomizing;
    }

    /**
     * Temporary variable tracking if the player is missing items from the randomizer pattern.
     *
     * @return Whether the player is missing items from the randomizer pattern.
     */
    public boolean isMissingItemMessageSent() {
        return isMissingItemMessageSent;
    }

    /**
     * Setting the temporary variable tracking whether the player is missing items from the randomizer pattern.
     *
     * @param isMissingItemMessageSent Whether the player is missing items from the randomizer pattern.
     */
    public void isMissingItemMessageSent(boolean isMissingItemMessageSent) {
        this.isMissingItemMessageSent = isMissingItemMessageSent;
    }

    /**
     * Provides the player's current balance.
     *
     * @return The player's current balance.
     */
    public double getBalance() {
        return balance;
    }

    /**
     * Sets the player's current balance.
     *
     * @param balance The new value for the player's balance.
     */
    public void setBalance(double balance) {
        // A NaN or infinite balance would pass every "balance < price" check, so it is never stored
        if (!Double.isFinite(balance)) {
            AranarthCore.getInstance().getLogger().warning("Refused to set a non-finite balance for " + username);
            return;
        }
        this.balance = balance;
    }

    /**
     * Returns the balance as it was when last synced from/to MySQL on this server.
     */
    public double getBalanceSnapshot() {
        return balanceSnapshot;
    }

    /**
     * Updates the snapshot to match the value that was just written to (or read from) MySQL.
     */
    public void setBalanceSnapshot(double balanceSnapshot) {
        this.balanceSnapshot = balanceSnapshot;
    }

    /**
     * Provides the temporary amount of the potion to be removed from the /potions remove command.
     *
     * @return The quantity to be removed.
     */
    public int getPotionQuantityToRemove() {
        return potionQuantityToRemove;
    }

    /**
     * Updates the temporary amount of the potion to be removed from the /potions remove command.
     *
     * @param potionQuantityToRemove The quantity of the potion to be removed.
     */
    public void setPotionQuantityToRemove(int potionQuantityToRemove) {
        this.potionQuantityToRemove = potionQuantityToRemove;
    }

    /**
     * Provides the temporary variable tracking which player is being trusted to a container.
     *
     * @return The player's UUID that will be trusted to the container.
     */
    public UUID getTrustedPlayerUUID() {
        return trustedPlayerUUID;
    }

    /**
     * Updates the temporary variable tracking which player is being trusted to a container.
     *
     * @param trustedPlayerUUID The UUID of the player to be trusted.
     */
    public void setTrustedPlayerUUID(UUID trustedPlayerUUID) {
        this.trustedPlayerUUID = trustedPlayerUUID;
    }

    /**
     * Provides the temporary variable tracking which player is being untrusted from a container.
     *
     * @return The player's UUID that will be untrusted from the container.
     */
    public UUID getUntrustedPlayerUUID() {
        return untrustedPlayerUUID;
    }

    /**
     * Updates the temporary variable tracking which player is being untrusted from a container.
     *
     * @param untrustedPlayerUUID The UUID of the player to be untrusted.
     */
    public void setUntrustedPlayerUUID(UUID untrustedPlayerUUID) {
        this.untrustedPlayerUUID = untrustedPlayerUUID;
    }

    /**
     * Provides the temporary variable tracking whether the player is attempting to unlock a container.
     *
     * @return Whether the player is attempting to unlock a container.
     */
    public boolean isUnlockingContainer() {
        return isUnlockingContainer;
    }

    /**
     * Updates the temporary variable tracking whether the player is attempting to unlock a container.
     *
     * @param isUnlockingContainer The temporary variable of whether the player is attempting to unlock a container.
     */
    public void setUnlockingContainer(boolean isUnlockingContainer) {
        this.isUnlockingContainer = isUnlockingContainer;
    }

    /**
     * Provides the temporary variable tracking whether the player is attempting to lock a container.
     *
     * @return Whether the player is attempting to lock a container.
     */
    public boolean isLockingContainer() {
        return isLockingContainer;
    }

    /**
     * Updates the temporary variable tracking whether the player is attempting to lock a container.
     *
     * @param isLockingContainer The temporary variable of whether the player is attempting to lock a container.
     */
    public void setLockingContainer(boolean isLockingContainer) {
        this.isLockingContainer = isLockingContainer;
    }

    /**
     * Provides the player's pronouns.
     *
     * @return The player's pronouns.
     */
    public Pronouns getPronouns() {
        return pronouns;
    }

    /**
     * Updates the player's pronouns to the input value.
     *
     * @param pronouns The new value.
     */
    public void setPronouns(Pronouns pronouns) {
        this.pronouns = pronouns;
    }

    /**
     * Provides the rank of the player.
     *
     * @return The rank of the player.
     */
    public int getRank() {
        return rank;
    }

    /**
     * Updates the rank of the player.
     *
     * @param rank The new rank of the player.
     */
    public void setRank(int rank) {
        this.rank = rank;
    }

    /**
     * Provides the Saint rank of the player.
     *
     * @return The Saint rank of the player.
     */
    public int getSaintRank() {
        return saintRank;
    }

    /**
     * Updates the Saint rank of the player.
     *
     * @param saintRank The new Saint rank of the player.
     */
    public void setSaintRank(int saintRank) {
        this.saintRank = saintRank;
    }

    /**
     * Provides the Council rank of the player.
     *
     * @return The Council rank of the player.
     */
    public int getCouncilRank() {
        return councilRank;
    }

    /**
     * Updates the Council rank of the player.
     *
     * @param councilRank The new Council rank of the player.
     */
    public void setCouncilRank(int councilRank) {
        this.councilRank = councilRank;
        if (councilRank != 3) {
            this.isInAdminMode = false;
        }
    }

    /**
     * Provides the Architect rank of the player.
     *
     * @return The Architect rank of the player.
     */
    public int getArchitectRank() {
        return architectRank;
    }

    /**
     * Updates the Architect rank of the player.
     *
     * @param architectRank The new Architect rank of the player.
     */
    public void setArchitectRank(int architectRank) {
        this.architectRank = architectRank;
    }

    /**
     * Provides the pending Dominion of the player.
     *
     * @return The pending Dominion of the player.
     */
    public Dominion getPendingDominion() {
        return pendingDominion;
    }

    /**
     * Updates the pending Dominion of the player.
     *
     * @param pendingDominion The pending Dominion.
     */
    public void setPendingDominion(Dominion pendingDominion) {
        this.pendingDominion = pendingDominion;
    }

    /**
     * Provides the player's homes.
     *
     * @return The player's homes.
     */
    public List<Home> getHomes() {
        return homes;
    }

    /**
     * Updates the homes of the player.
     *
     * @param homes The new homes of the player.
     */
    public void setHomes(List<Home> homes) {
        this.homes = homes;
    }

    /**
     * Provides the player's mute end date.
     * YYMMDDhhmm - Year | Month | Day | Hour | Minute
     * If value is "none", the player is muted indefinitely.
     *
     * @return The player's mute end date.
     */
    public String getMuteEndDate() {
        return muteEndDate;
    }

    /**
     * Updates the player's mute end date.
     * YYMMDDhhmm - Year | Month | Day | Hour | Minute
     * If value is "none", the player is muted indefinitely.
     *
     * @param muteEndDate The player's new mute end date.
     */
    public void setMuteEndDate(String muteEndDate) {
        this.muteEndDate = muteEndDate;
    }

    /**
     * Provides the UUID of the player that sent the request to teleport to them.
     *
     * @return The UUID of the player that sent the request to teleport to them.
     */
    public UUID getTeleportToUuid() {
        if (Objects.nonNull(teleportToUuid) && System.currentTimeMillis() - teleportRequestTime > TELEPORT_REQUEST_TTL_MS) {
            teleportToUuid = null;
        }
        return teleportToUuid;
    }

    /**
     * Updates the UUID of the player that sent the request to teleport to them.
     *
     * @param teleportToUuid The new UUID of the player that sent the request to teleport to them.
     */
    public void setTeleportToUuid(UUID teleportToUuid) {
        this.teleportToUuid = teleportToUuid;
        if (Objects.nonNull(teleportToUuid)) {
            teleportRequestTime = System.currentTimeMillis();
        }
    }

    /**
     * Provides the UUID of the player that sent the request to teleport to this player.
     *
     * @return The UUID of the player that sent the request to teleport to this player.
     */
    public UUID getTeleportFromUuid() {
        if (Objects.nonNull(teleportFromUuid) && System.currentTimeMillis() - teleportRequestTime > TELEPORT_REQUEST_TTL_MS) {
            teleportFromUuid = null;
        }
        return teleportFromUuid;
    }

    /**
     * Updates the UUID of the player that sent the request to teleport to this player
     *
     * @param teleportFromUuid The new UUID of the player that sent the request to teleport to this player
     */
    public void setTeleportFromUuid(UUID teleportFromUuid) {
        this.teleportFromUuid = teleportFromUuid;
        if (Objects.nonNull(teleportFromUuid)) {
            teleportRequestTime = System.currentTimeMillis();
        }
    }

    /**
     * Provides the last known location of the player before a previous teleport.
     *
     * @return The last known location of the player before a previous teleport.
     */
    public Location getLastKnownTeleportLocation() {
        return lastKnownTeleportLocation;
    }

    /**
     * Updates the last known location of the player before a previous teleport.
     *
     * @param lastKnownTeleportLocation The new last known location of the player before a previous teleport.
     */
    public void setLastKnownTeleportLocation(Location lastKnownTeleportLocation) {
        this.lastKnownTeleportLocation = lastKnownTeleportLocation;
    }

    /**
     * Provides the number of Aranarth particles seen by the player.
     *
     * @return The number of Aranarth particles seen by the player.
     */
    public int getParticleNum() {
        return particleNum;
    }

    /**
     * Updates the number of Aranarth particles seen by the player.
     *
     * @param particleNum The number of Aranarth particles seen by the player.
     */
    public void setParticleNum(int particleNum) {
        this.particleNum = particleNum;
    }

    /**
     * Provides whether the player is adding potions to their potions pouch.
     *
     * @return Whether the player is adding potions to their potions pouch
     */
    public boolean isAddingPotions() {
        return isAddingPotions;
    }

    /**
     * Updates whether the player is adding potions to their potions pouch.
     *
     * @param isAddingPotions Whether the player is adding potions to their potions pouch.
     */
    public void setAddingPotions(boolean isAddingPotions) {
        this.isAddingPotions = isAddingPotions;
    }

    /**
     * Provides the perks that the player has access to.
     *
     * @return The perks that the player has access to.
     */
    public HashMap<Perk, Integer> getPerks() {
        return perks;
    }

    /**
     * Updates the perks that the player has access to.
     *
     * @param perks The player's new perks.
     */
    public void setPerks(HashMap<Perk, Integer> perks) {
        this.perks = perks;
    }

    /**
     * Provides the variable tracking whether the player is in admin mode.
     *
     * @return Whether the player is in admin mode.
     */
    public boolean isInAdminMode() {
        // Only Council rank 3 can use admin mode, so a demoted player loses it immediately
        return isInAdminMode && councilRank == 3;
    }

    /**
     * Updates the variable tracking whether the player is in admin mode.
     *
     * @param isInAdminMode Whether the player is in admin mode.
     */
    public void setInAdminMode(boolean isInAdminMode) {
        this.isInAdminMode = isInAdminMode;
    }

    /**
     * Provides whether the player is in architect mode.
     *
     * @return Whether the player is in architect mode.
     */
    public boolean isInArchitectMode() {
        // Only Architects and Council can use architect mode, so a demoted player loses it immediately
        return isInArchitectMode && (councilRank > 0 || architectRank >= 1);
    }

    /**
     * Updates the variable tracking whether the player is in architect mode.
     *
     * @param isInArchitectMode Whether the player is in architect mode.
     */
    public void setInArchitectMode(boolean isInArchitectMode) {
        this.isInArchitectMode = isInArchitectMode;
    }

    /**
     * Provides the expiration date of the player's temporary saint rank.
     *
     * @return The expiration date of the player's temporary saint rank.
     */
    public long getSaintExpireDate() {
        return saintExpireDate;
    }

    /**
     * Updates the expiration date of the player's temporary saint rank.
     *
     * @param saintExpireDate The expiration date of the player's temporary saint rank.
     */
    public void setSaintExpireDate(long saintExpireDate) {
        this.saintExpireDate = saintExpireDate;
    }

    /**
     * Provides the player's permanent saint rank which is the fallback when a monthly saint rank expires.
     *
     * @return The permanent saint rank.
     */
    public int getPermanentSaintRank() {
        return permanentSaintRank;
    }

    /**
     * Updates the player's permanent saint rank.
     *
     * @param permanentSaintRank The permanent saint rank (0-3).
     */
    public void setPermanentSaintRank(int permanentSaintRank) {
        this.permanentSaintRank = permanentSaintRank;
    }

    /**
     * Provides the timestamp at which the player's conquest-disband cooldown expires.
     * While active, the player cannot create a new Dominion.
     *
     * @return The epoch millisecond when the cooldown expires, or 0 if there is none.
     */
    public long getConquestDisbandCooldownEnd() {
        return conquestDisbandCooldownEnd;
    }

    /**
     * Updates the conquest-disband cooldown expiry timestamp for the player.
     *
     * @param conquestDisbandCooldownEnd The epoch millisecond when the cooldown expires.
     */
    public void setConquestDisbandCooldownEnd(long conquestDisbandCooldownEnd) {
        this.conquestDisbandCooldownEnd = conquestDisbandCooldownEnd;
    }

    /**
     * Provides the variable tracking whether the player is compressing items or not.
     *
     * @return Whether the player is compressing items or not.
     */
    public boolean isCompressingItems() {
        return isCompressingItems;
    }

    /**
     * Updates the variable tracking whether the player is compressing items or not.
     *
     * @param isCompressingItems Whether the player is compressing items or not.
     */
    public void setCompressingItems(boolean isCompressingItems) {
        this.isCompressingItems = isCompressingItems;
    }

    /**
     * Provides the variable tracking which point of the bulk transaction the player is currently making.
     * 0 is none, 1 is actively making a bulk purchase, -1 is just finished making a bulk purchase.
     */
    public int getBulkTransactionNum() {
        return bulkTransactionNum;
    }

    /**
     * Updates the variable tracking which point of the bulk transaction the player is currently making.
     *
     * @param bulkTransactionNum Which point of the bulk transaction the player is currently making.
     */
    public void setBulkTransactionNum(int bulkTransactionNum) {
        this.bulkTransactionNum = bulkTransactionNum;
    }

    /**
     * Provides the variable tracking whether the player is currently opening a crate with a cycling item.
     *
     * @return The variable tracking whether the player is currently opening a crate with a cycling item.
     */
    public boolean isOpeningCrateWithCyclingItem() {
        return isOpeningCrateWithCyclingItem;
    }

    /**
     * Updates the variable tracking whether the player is currently opening a crate with a cycling item.
     *
     * @param isOpeningCrateWithCyclingItem The variable tracking whether the player is currently opening a crate with a cycling item.
     */
    public void setOpeningCrateWithCyclingItem(boolean isOpeningCrateWithCyclingItem) {
        this.isOpeningCrateWithCyclingItem = isOpeningCrateWithCyclingItem;
    }

    /**
     * Provides the variable tracking what kind of crate is currently being opened by the player.
     *
     * @return The crate type that is currently being opened by the player.
     */
    public CrateType getCrateTypeBeingOpened() {
        return crateTypeBeingOpened;
    }

    /**
     * Updates the variable tracking what kind of crate is currently being opened by the player.
     *
     * @param crateTypeBeingOpened The crate type that is currently being opened by the player.
     */
    public void setCrateTypeBeingOpened(CrateType crateTypeBeingOpened) {
        this.crateTypeBeingOpened = crateTypeBeingOpened;
    }

    /**
     * Provides the value tracking whether the player is claiming chunks.
     *
     * @return The value tracking whether the player is claiming chunks.
     */
    public boolean isAutoClaimEnabled() {
        return isAutoClaimEnabled;
    }

    /**
     * Updates the value tracking whether the player is claiming chunks.
     *
     * @param isAutoClaimEnabled The value tracking whether the player is claiming chunks.
     */
    public void setAutoClaimEnabled(boolean isAutoClaimEnabled) {
        this.isAutoClaimEnabled = isAutoClaimEnabled;
    }

    /**
     * Provides the name of the region that the player is automatically adding chunks to.
     *
     * @return The region name, or null if the player is not auto-claiming chunks into a region.
     */
    public String getAutoClaimRegion() {
        return autoClaimRegion;
    }

    /**
     * Updates the name of the region that the player is automatically adding chunks to.
     *
     * @param autoClaimRegion The region name, or null to stop auto-claiming chunks into a region.
     */
    public void setAutoClaimRegion(String autoClaimRegion) {
        this.autoClaimRegion = autoClaimRegion;
    }

    /**
     * Provides the value tracking whether the player is toggling incoming messages.
     *
     * @return The value tracking whether the player is toggling incoming messages.
     */
    public boolean isTogglingMessages() {
        return isTogglingMessages;
    }

    /**
     * Updates the value tracking whether the player is toggling incoming messages.
     *
     * @param togglingMessages The value tracking whether the player is toggling incoming messages.
     */
    public void setTogglingMessages(boolean togglingMessages) {
        isTogglingMessages = togglingMessages;
    }

    /**
     * Updates the value tracking whether the player is toggling incoming chat messages.
     *
     * @return The value tracking whether the player is toggling incoming chat messages.
     */
    public boolean isTogglingChat() {
        return isTogglingChat;
    }

    /**
     * Updates the value tracking whether the player is toggling incoming chat messages.
     *
     * @param togglingChat The value tracking whether the player is toggling incoming chat messages.
     */
    public void setTogglingChat(boolean togglingChat) {
        isTogglingChat = togglingChat;
    }

    /**
     * Provides the value tracking whether the player is toggling incoming teleport requests.
     *
     * @return The value tracking whether the player is toggling incoming teleport requests.
     */
    public boolean isTogglingTp() {
        return isTogglingTp;
    }

    /**
     * Updates the value tracking whether the player is toggling incoming teleport requests.
     *
     * @param togglingTp The value tracking whether the player is toggling incoming teleport requests.
     */
    public void setTogglingTp(boolean togglingTp) {
        isTogglingTp = togglingTp;
    }

    /**
     * Updates the value tracking whether the player is toggling claim change messages.
     *
     * @return The value tracking whether the player is toggling claim change messages.
     */
    public boolean isTogglingChangeClaim() {
        return isTogglingChangeClaim;
    }

    /**
     * Updates the value tracking whether the player is toggling claim change messages.
     *
     * @param togglingChangeClaim The value tracking whether the player is toggling claim change messages.
     */
    public void setTogglingChangeClaim(boolean togglingChangeClaim) {
        isTogglingChangeClaim = togglingChangeClaim;
    }

    /**
     * Provides the value tracking whether the player currently has blue fire disabled.
     *
     * @return The player's current fire type.
     */
    public FireType getFireType() {
        return fireType;
    }

    /**
     * Updates the player's current fire type.
     *
     * @param fireType The fire type.
     */
    public void setFireType(FireType fireType) {
        this.fireType = fireType;
    }

    /**
     * Provides the HashMap tracking the last executions of each horn.
     *
     * @return The HashMap tracking the last executions of each horn.
     */
    public HashMap<MusicInstrument, Long> getHorns() {
        return horns;
    }

    /**
     * Updates the HashMap tracking the last executions of each horn.
     *
     * @param horns The HashMap tracking the last executions of each horn.
     */
    public void setHorns(HashMap<MusicInstrument, Long> horns) {
        this.horns = horns;
    }

    /**
     * Provides the value tracking whether the player has just used a Goat Horn.
     *
     * @return The value tracking whether the player has just used a Goat Horn.
     */
    public boolean isUsingGoatHorn() {
        return isUsingGoatHorn;
    }

    /**
     * Updates the value tracking whether the player has just used a Goat Horn.
     *
     * @param usingGoatHorn The value tracking whether the player has just used a Goat Horn.
     */
    public void setUsingGoatHorn(boolean usingGoatHorn) {
        isUsingGoatHorn = usingGoatHorn;
    }

    /**
     * Provides the last time that the player changed world via commands.
     *
     * @return The last time that the player changed world via commands.
     */
    public long getLastWorldCommandUse() {
        return lastWorldCommandUse;
    }

    /**
     * Updates the last time that the player changed world via commands.
     *
     * @param lastWorldCommandUse The last time that the player changed world via commands.
     */
    public void setLastWorldCommandUse(long lastWorldCommandUse) {
        this.lastWorldCommandUse = lastWorldCommandUse;
    }

    /**
     * Provides the HashMap of the player's designated sentinels to be summoned by a horn.
     *
     * @return The HashMap of the player's designated sentinels to be summoned by a horn.
     */
    public HashMap<EntityType, List<Sentinel>> getSentinels() {
        return sentinel;
    }

    /**
     * Updates the HashMap of the player's designated sentinels to be summoned by a horn.
     *
     * @param sentinels The HashMap of the player's designated sentinels to be summoned by a horn.
     */
    public void setSentinels(HashMap<EntityType, List<Sentinel>> sentinels) {
        this.sentinel = sentinels;
    }

    /**
     * Provides the temporary variable tracking the number of blocks to destroy from the Essence of Plentiful.
     *
     * @return The temporary variable tracking the number of blocks to destroy from the Essence of Plentiful.
     */
    public int getPlentifulBlocksToDestroy() {
        return plentifulBlocksToDestroy;
    }

    /**
     * Updates the temporary variable tracking the number of blocks to destroy from the Essence of Plentiful.
     *
     * @param plentifulBlocksToDestroy The temporary variable tracking the number of blocks to destroy from the Essence of Plentiful.
     */
    public void setPlentifulBlocksToDestroy(int plentifulBlocksToDestroy) {
        this.plentifulBlocksToDestroy = plentifulBlocksToDestroy;
    }

    /**
     * Provides the AFK Location tracking where the player is currently located.
     *
     * @return The AFK Location tracking where the player is currently located.
     */
    public AfkLocation getAfkLocation() {
        return afkLocation;
    }

    /**
     * Updates the AFK Location tracking where the player is currently located.
     *
     * @param afkLocation The AFK Location tracking where the player is currently located.
     */
    public void setAfkLocation(AfkLocation afkLocation) {
        this.afkLocation = afkLocation;
    }

    public long getAfkStartTime() {
        return afkStartTime;
    }

    public void setAfkStartTime(long afkStartTime) {
        this.afkStartTime = afkStartTime;
    }

    public String getAfkReason() {
        return afkReason;
    }

    public void setAfkReason(String afkReason) {
        this.afkReason = afkReason;
    }

    /**
     * Provides the number of vote points that have been spent by the player.
     *
     * @return The number of vote points that have been spent by the player.
     */
    public int getVotePointsSpent() {
        return votePointsSpent;
    }

    /**
     * Updates the number of vote points that have been spent by the player.
     *
     * @param votePointsSpent The number of vote points that have been spent by the player.
     */
    public void setVotePointsSpent(int votePointsSpent) {
        this.votePointsSpent = votePointsSpent;
    }

    /**
     * Provides the UUID of the player who last messaged this player.
     *
     * @return The UUID of the player who last messaged this player.
     */
    public UUID getLastReceivedMessage() {
        return lastReceivedMessage;
    }

    /**
     * Updates the UUID of the player who last messaged this player.
     *
     * @param lastReceivedMessage The UUID of the player who last messaged this player.
     */
    public void setLastReceivedMessage(UUID lastReceivedMessage) {
        this.lastReceivedMessage = lastReceivedMessage;
    }

    /**
     * Provides the value tracking if the player is using the spawn boost effects.
     *
     * @return The value tracking if the player is using the spawn boost effects.
     */
    public boolean isUsingSpawnBoost() {
        return isUsingSpawnBoost;
    }

    /**
     * Updates the value tracking if the player is using the spawn boost effects.
     *
     * @param usingSpawnBoost The value tracking if the player is using the spawn boost effects.
     */
    public void setUsingSpawnBoost(boolean usingSpawnBoost) {
        isUsingSpawnBoost = usingSpawnBoost;
    }

    /**
     * Provides the player and the time that combat logged the Aranarth Player.
     *
     * @return The player and the time that combat logged the Aranarth Player.
     */
    public HashMap<UUID, Long> getCombatLogTime() {
        return combatLogTime;
    }

    /**
     * The player and the time that combat logged the Aranarth Player.
     *
     * @param combatLogTime The player and the time that combat logged the Aranarth Player.
     */
    public void setCombatLogTime(HashMap<UUID, Long> combatLogTime) {
        this.combatLogTime = combatLogTime;
    }

    /**
     * Provides the value tracking if the player's inventory assist is disabled.
     *
     * @return The value tracking if the player's inventory assist is disabled.
     */
    public boolean isTogglingInventoryAssist() {
        return isTogglingInventoryAssist;
    }

    /**
     * Updates the value tracking if the player's inventory assist is disabled.
     *
     * @param togglingInventoryAssist The value tracking if the player's inventory assist is disabled.
     */
    public void setTogglingInventoryAssist(boolean togglingInventoryAssist) {
        isTogglingInventoryAssist = togglingInventoryAssist;
    }

    /**
     * Provides the value tracking if the player is automatically locking places chests.
     *
     * @return The value tracking if the player is automatically locking places chests.
     */
    public boolean isAutoLockingChests() {
        return isAutoLockingChests;
    }

    /**
     * Updates the value tracking if the player is automatically locking places chests.
     *
     * @param autoLockingChests The value tracking if the player is automatically locking places chests.
     */
    public void setAutoLockingChests(boolean autoLockingChests) {
        isAutoLockingChests = autoLockingChests;
    }

    /**
     * Provides the date that the player first joined the server.
     *
     * @return The date that the player first joined the server.
     */
    public String getFirstJoinDate() {
        return firstJoinDate;
    }

    /**
     * Updates the date that the player first joined the server.
     *
     * @param firstJoinDate The date that the player first joined the server.
     */
    public void setFirstJoinDate(String firstJoinDate) {
        this.firstJoinDate = firstJoinDate;
    }

    /**
     * Provides the variable tracking whether the player is vanished or not.
     *
     * @return The variable tracking whether the player is vanished or not.
     */
    public boolean isVanished() {
        return isVanished;
    }

    /**
     * Updates the variable tracking whether the player is vanished or not.
     *
     * @param isVanished The variable tracking whether the player is vanished or not.
     */
    public void setVanished(boolean isVanished) {
        this.isVanished = isVanished;
    }

    /**
     * Provides the temporary variable tracking whether the player is sending messages in council chat or not.
     *
     * @return The temporary variable tracking whether the player is sending messages in council chat or not.
     */
    public boolean isInCouncilChat() {
        return isInCouncilChat;
    }

    /**
     * Updates the temporary variable tracking whether the player is sending messages in council chat or not.
     *
     * @param inCouncilChat The temporary variable tracking whether the player is sending messages in council chat or not.
     */
    public void setInCouncilChat(boolean inCouncilChat) {
        isInCouncilChat = inCouncilChat;
    }

    /**
     * Provides the temporary variable tracking whether the player is sending messages in dominion chat or not.
     *
     * @return The temporary variable tracking whether the player is sending messages in dominion chat or not.
     */
    public boolean isInDominionChat() {
        return isInDominionChat;
    }

    /**
     * Updates the temporary variable tracking whether the player is sending messages in dominion chat or not.
     *
     * @param inDominionChat The temporary variable tracking whether the player is sending messages in dominion chat or not.
     */
    public void setInDominionChat(boolean inDominionChat) {
        isInDominionChat = inDominionChat;
    }

    /**
     * Provides the current dominion chat type for the player.
     * Valid values are: "dominion", "ally", "truce", "allytruce".
     *
     * @return The dominion chat type.
     */
    public String getDominionChatType() {
        return dominionChatType;
    }

    /**
     * Updates the current dominion chat type for the player.
     * Valid values are: "dominion", "ally", "truce", "allytruce".
     *
     * @param dominionChatType The new dominion chat type.
     */
    public void setDominionChatType(String dominionChatType) {
        this.dominionChatType = dominionChatType;
    }

    /**
     * Provides the temporary variable tracking whether the player is in spy mode, intercepting private and dominion chat messages.
     *
     * @return Whether the player is in spy mode.
     */
    public boolean isInSpyMode() {
        return isInSpyMode;
    }

    /**
     * Updates the temporary variable tracking whether the player is in spy mode.
     *
     * @param inSpyMode Whether the player is in spy mode.
     */
    public void setInSpyMode(boolean inSpyMode) {
        isInSpyMode = inSpyMode;
    }

    /**
     * Provides the temporary variable tracking whether the player is allowed to hurt their own pets or not.
     *
     * @return Whether the player is allowed to hurt their own pets or not.
     */
    public boolean isHurtingOwnPets() {
        return isHurtingOwnPets;
    }

    /**
     * Updates the temporary variable tracking whether the player is allowed to hurt their own pets or not.
     *
     * @param isHurtingOwnPets Whether the player is allowed to hurt their own pets or not.
     */
    public void setHurtingOwnPets(boolean isHurtingOwnPets) {
        this.isHurtingOwnPets = isHurtingOwnPets;
    }

    /**
     * Provides whether the player has gradient chat enabled.
     *
     * @return Whether gradient chat is enabled.
     */
    public boolean isGradientChatEnabled() {
        return isGradientChatEnabled;
    }

    /**
     * Updates whether the player has gradient chat enabled.
     *
     * @param isGradientChatEnabled Whether gradient chat is enabled.
     */
    public void setGradientChatEnabled(boolean isGradientChatEnabled) {
        this.isGradientChatEnabled = isGradientChatEnabled;
    }

    /**
     * Provides the player's saved gradient chat colors as a comma-separated hex string.
     *
     * @return The gradient chat colors (e.g. "#FF0000,#00FF00,#0000FF"), or empty string if none set.
     */
    public String getGradientChatColors() {
        return gradientChatColors;
    }

    /**
     * Updates the player's saved gradient chat colors.
     *
     * @param gradientChatColors Comma-separated hex color string (e.g. "#FF0000,#00FF00").
     */
    public void setGradientChatColors(String gradientChatColors) {
        this.gradientChatColors = gradientChatColors;
    }

    /**
     * Provides whether the player has gradient chat bold mode enabled.
     *
     * @return Whether gradient chat bold is enabled.
     */
    public boolean isGradientChatBold() {
        return isGradientChatBold;
    }

    /**
     * Updates whether the player has gradient chat bold mode enabled.
     *
     * @param isGradientChatBold Whether gradient chat bold is enabled.
     */
    public void setGradientChatBold(boolean isGradientChatBold) {
        this.isGradientChatBold = isGradientChatBold;
    }

    /**
     * Provides the UUID of the player that will become the owner of the next clicked pet.
     *
     * @return The UUID of the player that will become the owner of the next clicked pet.
     */
    public UUID getPetTransferUuid() {
        return petTransferUuid;
    }

    /**
     * Updates the UUID of the player that will become the owner of the next clicked pet.
     *
     * @param petTransferUuid The UUID of the player that will become the owner of the next clicked pet.
     */
    public void setPetTransferUuid(UUID petTransferUuid) {
        this.petTransferUuid = petTransferUuid;
    }

    public boolean isDayMessageDisabled() {
        return isDayMessageDisabled;
    }

    public void setDayMessageDisabled(boolean isDayMessageDisabled) {
        this.isDayMessageDisabled = isDayMessageDisabled;
    }

    public boolean isWeatherMessageDisabled() {
        return isWeatherMessageDisabled;
    }

    public void setWeatherMessageDisabled(boolean isWeatherMessageDisabled) {
        this.isWeatherMessageDisabled = isWeatherMessageDisabled;
    }

    public boolean isBulkSellShulkerEnabled() {
        return isBulkSellShulkerEnabled;
    }

    public void setBulkSellShulkerEnabled(boolean isBulkSellShulkerEnabled) {
        this.isBulkSellShulkerEnabled = isBulkSellShulkerEnabled;
    }

    public boolean isDominionMsgCompact() {
        return isDominionMsgCompact;
    }

    public void setDominionMsgCompact(boolean isDominionMsgCompact) {
        this.isDominionMsgCompact = isDominionMsgCompact;
    }

    public long getContainerToggleExpiry() {
        return containerToggleExpiry;
    }

    public void setContainerToggleExpiry(long containerToggleExpiry) {
        this.containerToggleExpiry = containerToggleExpiry;
    }

    public long getBulkTransactionExpiry() {
        return bulkTransactionExpiry;
    }

    public void setBulkTransactionExpiry(long bulkTransactionExpiry) {
        this.bulkTransactionExpiry = bulkTransactionExpiry;
    }

    public Location getBulkTransactionShopLocation() {
        return bulkTransactionShopLocation;
    }

    public void setBulkTransactionShopLocation(Location bulkTransactionShopLocation) {
        this.bulkTransactionShopLocation = bulkTransactionShopLocation;
    }

    public int getBulkTransactionQuantity() {
        return bulkTransactionQuantity;
    }

    public void setBulkTransactionQuantity(int bulkTransactionQuantity) {
        this.bulkTransactionQuantity = bulkTransactionQuantity;
    }

    public double getBulkTransactionPrice() {
        return bulkTransactionPrice;
    }

    public void setBulkTransactionPrice(double bulkTransactionPrice) {
        this.bulkTransactionPrice = bulkTransactionPrice;
    }

    public JobData getJobData() {
        return jobData;
    }

    public void setJobData(JobData jobData) {
        this.jobData = jobData;
    }

    public boolean isJobDataLoaded() {
        return jobDataLoaded;
    }

    public void setJobDataLoaded(boolean jobDataLoaded) {
        this.jobDataLoaded = jobDataLoaded;
    }

    public int getJoinSoundVolume() {
        return joinSoundVolume;
    }

    public void setJoinSoundVolume(int joinSoundVolume) {
        this.joinSoundVolume = joinSoundVolume;
    }

    public int getLeaveSoundVolume() {
        return leaveSoundVolume;
    }

    public void setLeaveSoundVolume(int leaveSoundVolume) {
        this.leaveSoundVolume = leaveSoundVolume;
    }

    public int getVoteSoundVolume() {
        return voteSoundVolume;
    }

    public void setVoteSoundVolume(int voteSoundVolume) {
        this.voteSoundVolume = voteSoundVolume;
    }

    public int getCrateSoundVolume() {
        return crateSoundVolume;
    }

    public void setCrateSoundVolume(int crateSoundVolume) {
        this.crateSoundVolume = crateSoundVolume;
    }

    public int getWeatherSoundVolume() {
        return weatherSoundVolume;
    }

    public void setWeatherSoundVolume(int weatherSoundVolume) {
        this.weatherSoundVolume = weatherSoundVolume;
    }

    public int getNewDaySoundVolume() {
        return newDaySoundVolume;
    }

    public void setNewDaySoundVolume(int newDaySoundVolume) {
        this.newDaySoundVolume = newDaySoundVolume;
    }

    public int getNewMonthSoundVolume() {
        return newMonthSoundVolume;
    }

    public void setNewMonthSoundVolume(int newMonthSoundVolume) {
        this.newMonthSoundVolume = newMonthSoundVolume;
    }

    public int getPrivateMsgSoundVolume() {
        return privateMsgSoundVolume;
    }

    public void setPrivateMsgSoundVolume(int privateMsgSoundVolume) {
        this.privateMsgSoundVolume = privateMsgSoundVolume;
    }

    public int getTeleportSoundVolume() {
        return teleportSoundVolume;
    }

    public void setTeleportSoundVolume(int teleportSoundVolume) {
        this.teleportSoundVolume = teleportSoundVolume;
    }

    public int getAvatarSoundVolume() {
        return avatarSoundVolume;
    }

    public void setAvatarSoundVolume(int avatarSoundVolume) {
        this.avatarSoundVolume = avatarSoundVolume;
    }

    public int getDominionSoundVolume() {
        return dominionSoundVolume;
    }

    public void setDominionSoundVolume(int dominionSoundVolume) {
        this.dominionSoundVolume = dominionSoundVolume;
    }

    public int getAranarthiumSoundVolume() {
        return aranarthiumSoundVolume;
    }

    public void setAranarthiumSoundVolume(int aranarthiumSoundVolume) {
        this.aranarthiumSoundVolume = aranarthiumSoundVolume;
    }

    public int getChatGameSoundVolume() {
        return chatGameSoundVolume;
    }

    public void setChatGameSoundVolume(int chatGameSoundVolume) {
        this.chatGameSoundVolume = chatGameSoundVolume;
    }

    public int getChestSortSoundVolume() {
        return chestSortSoundVolume;
    }

    public void setChestSortSoundVolume(int chestSortSoundVolume) {
        this.chestSortSoundVolume = chestSortSoundVolume;
    }

    public int getJobsSoundVolume() {
        return jobsSoundVolume;
    }

    public void setJobsSoundVolume(int jobsSoundVolume) {
        this.jobsSoundVolume = jobsSoundVolume;
    }

    public int getExpStoreSoundVolume() {
        return expStoreSoundVolume;
    }

    public void setExpStoreSoundVolume(int expStoreSoundVolume) {
        this.expStoreSoundVolume = expStoreSoundVolume;
    }

    public int getLowHealthSoundVolume() {
        return lowHealthSoundVolume;
    }

    public void setLowHealthSoundVolume(int lowHealthSoundVolume) {
        this.lowHealthSoundVolume = lowHealthSoundVolume;
    }

    public int getVoiceChatSoundVolume() {
        return voiceChatSoundVolume;
    }

    public void setVoiceChatSoundVolume(int voiceChatSoundVolume) {
        this.voiceChatSoundVolume = voiceChatSoundVolume;
    }

    public int getRelicSoundVolume() {
        return relicSoundVolume;
    }

    public void setRelicSoundVolume(int relicSoundVolume) {
        this.relicSoundVolume = relicSoundVolume;
    }

    public int getTransportationSoundVolume() {
        return transportationSoundVolume;
    }

    public void setTransportationSoundVolume(int transportationSoundVolume) {
        this.transportationSoundVolume = transportationSoundVolume;
    }

    public int getCustomMobSoundVolume() {
        return customMobSoundVolume;
    }

    public void setCustomMobSoundVolume(int customMobSoundVolume) {
        this.customMobSoundVolume = customMobSoundVolume;
    }

    public boolean isInteractiveChatEnabled() {
        return isInteractiveChatEnabled;
    }

    public void setInteractiveChatEnabled(boolean interactiveChatEnabled) {
        this.isInteractiveChatEnabled = interactiveChatEnabled;
    }

    public boolean isEmojiEnabled() {
        return isEmojiEnabled;
    }

    public void setEmojiEnabled(boolean emojiEnabled) {
        this.isEmojiEnabled = emojiEnabled;
    }

    public boolean isSizeScaleEnabled() {
        return isSizeScaleEnabled;
    }

    public void setSizeScaleEnabled(boolean sizeScaleEnabled) {
        this.isSizeScaleEnabled = sizeScaleEnabled;
    }

    public boolean isBarbarian() {
        return isBarbarian;
    }

    public void setBarbarian(boolean isBarbarian) {
        this.isBarbarian = isBarbarian;
    }

    public long getBarbarianCooldownEnd() {
        return barbarianCooldownEnd;
    }

    public void setBarbarianCooldownEnd(long barbarianCooldownEnd) {
        this.barbarianCooldownEnd = barbarianCooldownEnd;
    }

    public long getInfiniteLibraryCooldownEnd() {
        return infiniteLibraryCooldownEnd;
    }

    public void setInfiniteLibraryCooldownEnd(long infiniteLibraryCooldownEnd) {
        this.infiniteLibraryCooldownEnd = infiniteLibraryCooldownEnd;
    }

    public boolean isReaperDisabled() {
        return isReaperDisabled;
    }

    public void setReaperDisabled(boolean reaperDisabled) {
        this.isReaperDisabled = reaperDisabled;
    }

    public boolean isServerTipsDisabled() {
        return isServerTipsDisabled;
    }

    public void setServerTipsDisabled(boolean serverTipsDisabled) {
        this.isServerTipsDisabled = serverTipsDisabled;
    }

    public boolean isSitDisabled() {
        return isSitDisabled;
    }

    public void setSitDisabled(boolean sitDisabled) {
        this.isSitDisabled = sitDisabled;
    }

    public boolean isJobsMessageDisabled() {
        return isJobsMessageDisabled;
    }

    public void setJobsMessageDisabled(boolean jobsMessageDisabled) {
        this.isJobsMessageDisabled = jobsMessageDisabled;
    }

    /**
     * Provides whether the saplings this player plants or bone meals grow into vanilla trees instead of custom trees.
     */
    public boolean isBigTreeDisabled() {
        return isBigTreeDisabled;
    }

    public void setBigTreeDisabled(boolean bigTreeDisabled) {
        this.isBigTreeDisabled = bigTreeDisabled;
    }

    /**
     * Provides whether the player has hidden every Aranarthium armour particle, their own included.
     */
    public boolean isAranarthiumParticlesDisabled() {
        return isAranarthiumParticlesDisabled;
    }

    public void setAranarthiumParticlesDisabled(boolean aranarthiumParticlesDisabled) {
        this.isAranarthiumParticlesDisabled = aranarthiumParticlesDisabled;
    }

    /**
     * Provides whether the player has turned off a custom tree, so their saplings never grow into it.
     *
     * @param variant The name of the tree's variant.
     */
    public boolean isTreeDisabled(String variant) {
        return disabledTrees.contains(variant);
    }

    /**
     * Turns a custom tree off or back on for the saplings this player plants or bone meals.
     *
     * @param variant The name of the tree's variant.
     */
    public void setTreeDisabled(String variant, boolean disabled) {
        if (disabled) {
            disabledTrees.add(variant);
        } else {
            disabledTrees.remove(variant);
        }
    }

    /**
     * Provides the custom trees the player has turned off, as their variant names separated by commas.
     */
    public String getEncodedDisabledTrees() {
        return String.join(",", disabledTrees.stream().sorted().toList());
    }

    /**
     * Applies the custom trees turned off from a String created by getEncodedDisabledTrees().
     */
    public void setEncodedDisabledTrees(String encoded) {
        disabledTrees.clear();
        if (Objects.isNull(encoded) || encoded.isBlank()) {
            return;
        }
        for (String variant : encoded.split(",")) {
            if (!variant.isBlank()) {
                disabledTrees.add(variant.trim());
            }
        }
    }

    /**
     * Provides whether the player has turned off the bonus their rank gives to a group of bending stats.
     *
     * @param boost The group of stats.
     * @return True if the bonus is turned off.
     */
    public boolean isRankBoostDisabled(RankBoost boost) {
        return disabledRankBoosts.contains(boost);
    }

    /**
     * Turns the bonus the player's rank gives to a group of bending stats off or back on.
     *
     * @param boost The group of stats.
     * @param disabled True to turn the bonus off.
     */
    public void setRankBoostDisabled(RankBoost boost, boolean disabled) {
        if (disabled) {
            disabledRankBoosts.add(boost);
        } else {
            disabledRankBoosts.remove(boost);
        }
    }

    /**
     * Provides whether the player has the Invisible Armor perk toggled on, hiding their armor from other players.
     */
    public boolean isArmorHidden() {
        return isArmorHidden;
    }

    public void setArmorHidden(boolean armorHidden) {
        this.isArmorHidden = armorHidden;
    }

    public String getSitCushionColor() {
        return sitCushionColor;
    }

    public void setSitCushionColor(String sitCushionColor) {
        this.sitCushionColor = sitCushionColor;
    }

    public PrefixStyle getCouncilPrefixStyle() {
        return councilPrefixStyle;
    }

    public void setCouncilPrefixStyle(PrefixStyle councilPrefixStyle) {
        this.councilPrefixStyle = councilPrefixStyle;
    }

    public PrefixStyle getSaintPrefixStyle() {
        return saintPrefixStyle;
    }

    public void setSaintPrefixStyle(PrefixStyle saintPrefixStyle) {
        this.saintPrefixStyle = saintPrefixStyle;
    }

    public PrefixStyle getRankPrefixStyle() {
        return rankPrefixStyle;
    }

    public void setRankPrefixStyle(PrefixStyle rankPrefixStyle) {
        this.rankPrefixStyle = rankPrefixStyle;
    }

    /**
     * Provides the styles this player sees everyone's council, saint, and rank prefixes in.
     *
     * @return The council, saint, and rank prefix styles.
     */
    public PrefixStyle[] getPrefixStyles() {
        return new PrefixStyle[]{councilPrefixStyle, saintPrefixStyle, rankPrefixStyle};
    }

    /**
     * Provides the player's council, saint, and rank prefix styles encoded into a single String.
     *
     * @return The encoded prefix styles.
     */
    public String getEncodedPrefixStyles() {
        return PrefixStyle.encode(councilPrefixStyle, saintPrefixStyle, rankPrefixStyle);
    }

    /**
     * Applies the prefix styles from a String created by getEncodedPrefixStyles().
     *
     * @param encoded The encoded prefix styles.
     */
    public void setEncodedPrefixStyles(String encoded) {
        PrefixStyle[] styles = PrefixStyle.decode(encoded);
        this.councilPrefixStyle = styles[0];
        this.saintPrefixStyle = styles[1];
        this.rankPrefixStyle = styles[2];
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }
}
