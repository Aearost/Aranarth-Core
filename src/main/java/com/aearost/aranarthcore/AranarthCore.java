package com.aearost.aranarthcore;

import com.aearost.aranarthcore.abilities.airbending.soundbending.SoundAbility;
import com.aearost.aranarthcore.abilities.airbending.spiritual.AstralProjection;
import com.aearost.aranarthcore.abilities.avatar.PastLives;
import com.aearost.aranarthcore.abilities.earthbending.Tremorsense;
import com.aearost.aranarthcore.bending.RankCanBindHook;
import com.aearost.aranarthcore.commands.council.CommandAC;
import com.aearost.aranarthcore.commands.council.CommandACCompleter;
import com.aearost.aranarthcore.commands.council.CommandEnchant;
import com.aearost.aranarthcore.commands.council.CommandEnchantCompleter;
import com.aearost.aranarthcore.commands.council.CommandTrash;
import com.aearost.aranarthcore.commands.general.CommandAfk;
import com.aearost.aranarthcore.commands.general.CommandAnvil;
import com.aearost.aranarthcore.commands.general.CommandAranarth;
import com.aearost.aranarthcore.commands.general.CommandAranarthCompleter;
import com.aearost.aranarthcore.commands.general.CommandArena;
import com.aearost.aranarthcore.commands.general.CommandAvatar;
import com.aearost.aranarthcore.commands.general.CommandAvatarCompleter;
import com.aearost.aranarthcore.commands.general.CommandBack;
import com.aearost.aranarthcore.commands.general.CommandBalance;
import com.aearost.aranarthcore.commands.general.CommandBalanceCompleter;
import com.aearost.aranarthcore.commands.general.CommandBalanceTop;
import com.aearost.aranarthcore.commands.general.CommandBlacklist;
import com.aearost.aranarthcore.commands.general.CommandBlacklistCompleter;
import com.aearost.aranarthcore.commands.general.CommandBoosts;
import com.aearost.aranarthcore.commands.general.CommandBoostsCompleter;
import com.aearost.aranarthcore.commands.general.CommandBrewBook;
import com.aearost.aranarthcore.commands.general.CommandBrewBookCompleter;
import com.aearost.aranarthcore.commands.general.CommandCartography;
import com.aearost.aranarthcore.commands.general.CommandClaim;
import com.aearost.aranarthcore.commands.general.CommandColors;
import com.aearost.aranarthcore.commands.general.CommandCompressor;
import com.aearost.aranarthcore.commands.general.CommandCondense;
import com.aearost.aranarthcore.commands.general.CommandCountdown;
import com.aearost.aranarthcore.commands.general.CommandCountdownCompleter;
import com.aearost.aranarthcore.commands.general.CommandCraft;
import com.aearost.aranarthcore.commands.general.CommandCreative;
import com.aearost.aranarthcore.commands.general.CommandCreativeCompleter;
import com.aearost.aranarthcore.commands.general.CommandDate;
import com.aearost.aranarthcore.commands.general.CommandDeaths;
import com.aearost.aranarthcore.commands.general.CommandDeathsCompleter;
import com.aearost.aranarthcore.commands.general.CommandDelhome;
import com.aearost.aranarthcore.commands.general.CommandDelhomeCompleter;
import com.aearost.aranarthcore.commands.general.CommandDominion;
import com.aearost.aranarthcore.commands.general.CommandDominionCompleter;
import com.aearost.aranarthcore.commands.general.CommandEnchanting;
import com.aearost.aranarthcore.commands.general.CommandEnchantingCompleter;
import com.aearost.aranarthcore.commands.general.CommandEnderchest;
import com.aearost.aranarthcore.commands.general.CommandFletching;
import com.aearost.aranarthcore.commands.general.CommandGrindstone;
import com.aearost.aranarthcore.commands.general.CommandHat;
import com.aearost.aranarthcore.commands.general.CommandHeads;
import com.aearost.aranarthcore.commands.general.CommandHeadsCompleter;
import com.aearost.aranarthcore.commands.general.CommandHome;
import com.aearost.aranarthcore.commands.general.CommandHomeCompleter;
import com.aearost.aranarthcore.commands.general.CommandHomePad;
import com.aearost.aranarthcore.commands.general.CommandHomePadCompleter;
import com.aearost.aranarthcore.commands.general.CommandInfo;
import com.aearost.aranarthcore.commands.general.CommandInfoCompleter;
import com.aearost.aranarthcore.commands.general.CommandInteractiveChat;
import com.aearost.aranarthcore.commands.general.CommandItemName;
import com.aearost.aranarthcore.commands.general.CommandItemNameCompleter;
import com.aearost.aranarthcore.commands.general.CommandItemUpgrade;
import com.aearost.aranarthcore.commands.general.CommandJobs;
import com.aearost.aranarthcore.commands.general.CommandJobsCompleter;
import com.aearost.aranarthcore.commands.general.CommandKills;
import com.aearost.aranarthcore.commands.general.CommandKillsCompleter;
import com.aearost.aranarthcore.commands.general.CommandLanguage;
import com.aearost.aranarthcore.commands.general.CommandLanguageCompleter;
import com.aearost.aranarthcore.commands.general.CommandLock;
import com.aearost.aranarthcore.commands.general.CommandLoom;
import com.aearost.aranarthcore.commands.general.CommandMail;
import com.aearost.aranarthcore.commands.general.CommandMailCompleter;
import com.aearost.aranarthcore.commands.general.CommandMap;
import com.aearost.aranarthcore.commands.general.CommandMarketValue;
import com.aearost.aranarthcore.commands.general.CommandMarketValueCompleter;
import com.aearost.aranarthcore.commands.general.CommandMcstats;
import com.aearost.aranarthcore.commands.general.CommandMcstatsCompleter;
import com.aearost.aranarthcore.commands.general.CommandMctop;
import com.aearost.aranarthcore.commands.general.CommandMctopCompleter;
import com.aearost.aranarthcore.commands.general.CommandMessage;
import com.aearost.aranarthcore.commands.general.CommandMessageCompleter;
import com.aearost.aranarthcore.commands.general.CommandMotd;
import com.aearost.aranarthcore.commands.general.CommandMount;
import com.aearost.aranarthcore.commands.general.CommandMountCompleter;
import com.aearost.aranarthcore.commands.general.CommandNickname;
import com.aearost.aranarthcore.commands.general.CommandNicknameCompleter;
import com.aearost.aranarthcore.commands.general.CommandParticles;
import com.aearost.aranarthcore.commands.general.CommandParticlesCompleter;
import com.aearost.aranarthcore.commands.general.CommandPay;
import com.aearost.aranarthcore.commands.general.CommandPayCompleter;
import com.aearost.aranarthcore.commands.general.CommandPetTransfer;
import com.aearost.aranarthcore.commands.general.CommandPetTransferCompleter;
import com.aearost.aranarthcore.commands.general.CommandPing;
import com.aearost.aranarthcore.commands.general.CommandPingCompleter;
import com.aearost.aranarthcore.commands.general.CommandPlot;
import com.aearost.aranarthcore.commands.general.CommandPlotCompleter;
import com.aearost.aranarthcore.commands.general.CommandPotions;
import com.aearost.aranarthcore.commands.general.CommandPotionsCompleter;
import com.aearost.aranarthcore.commands.general.CommandPrefix;
import com.aearost.aranarthcore.commands.general.CommandPrefixCompleter;
import com.aearost.aranarthcore.commands.general.CommandPronouns;
import com.aearost.aranarthcore.commands.general.CommandPronounsCompleter;
import com.aearost.aranarthcore.commands.general.CommandQuests;
import com.aearost.aranarthcore.commands.general.CommandRandomizer;
import com.aearost.aranarthcore.commands.general.CommandRandomizerCompleter;
import com.aearost.aranarthcore.commands.general.CommandRanks;
import com.aearost.aranarthcore.commands.general.CommandRankup;
import com.aearost.aranarthcore.commands.general.CommandRelic;
import com.aearost.aranarthcore.commands.general.CommandRelicCompleter;
import com.aearost.aranarthcore.commands.general.CommandReaper;
import com.aearost.aranarthcore.commands.general.CommandRecipe;
import com.aearost.aranarthcore.commands.general.CommandReply;
import com.aearost.aranarthcore.commands.general.CommandResource;
import com.aearost.aranarthcore.commands.general.CommandRules;
import com.aearost.aranarthcore.commands.general.CommandSMP;
import com.aearost.aranarthcore.commands.general.CommandSawmill;
import com.aearost.aranarthcore.commands.general.CommandSeen;
import com.aearost.aranarthcore.commands.general.CommandSeenCompleter;
import com.aearost.aranarthcore.commands.general.CommandSethome;
import com.aearost.aranarthcore.commands.general.CommandSethomeCompleter;
import com.aearost.aranarthcore.commands.general.CommandShop;
import com.aearost.aranarthcore.commands.general.CommandShopCompleter;
import com.aearost.aranarthcore.commands.general.CommandSit;
import com.aearost.aranarthcore.commands.general.CommandSitCompleter;
import com.aearost.aranarthcore.commands.general.CommandSmithing;
import com.aearost.aranarthcore.commands.general.CommandSmpCreative;
import com.aearost.aranarthcore.commands.general.CommandSmpMap;
import com.aearost.aranarthcore.commands.general.CommandSounds;
import com.aearost.aranarthcore.commands.general.CommandSpawn;
import com.aearost.aranarthcore.commands.general.CommandStonecutter;
import com.aearost.aranarthcore.commands.general.CommandStore;
import com.aearost.aranarthcore.commands.general.CommandStreak;
import com.aearost.aranarthcore.commands.general.CommandSurvival;
import com.aearost.aranarthcore.commands.general.CommandTables;
import com.aearost.aranarthcore.commands.general.CommandTeleport;
import com.aearost.aranarthcore.commands.general.CommandTeleportCompleter;
import com.aearost.aranarthcore.commands.general.CommandToggle;
import com.aearost.aranarthcore.commands.general.CommandToggleCompleter;
import com.aearost.aranarthcore.commands.general.CommandTopDeaths;
import com.aearost.aranarthcore.commands.general.CommandTopGuesses;
import com.aearost.aranarthcore.commands.general.CommandTopKills;
import com.aearost.aranarthcore.commands.general.CommandTpAccept;
import com.aearost.aranarthcore.commands.general.CommandTpDeny;
import com.aearost.aranarthcore.commands.general.CommandTpHere;
import com.aearost.aranarthcore.commands.general.CommandTrade;
import com.aearost.aranarthcore.commands.general.CommandTradeCompleter;
import com.aearost.aranarthcore.commands.general.CommandTreeTest;
import com.aearost.aranarthcore.commands.general.CommandTrees;
import com.aearost.aranarthcore.commands.general.CommandTreesCompleter;
import com.aearost.aranarthcore.commands.general.CommandTrust;
import com.aearost.aranarthcore.commands.general.CommandTrustCompleter;
import com.aearost.aranarthcore.commands.general.CommandUnlock;
import com.aearost.aranarthcore.commands.general.CommandUntrust;
import com.aearost.aranarthcore.commands.general.CommandUntrustCompleter;
import com.aearost.aranarthcore.commands.general.CommandVoiceChat;
import com.aearost.aranarthcore.commands.general.CommandVoiceChatCompleter;
import com.aearost.aranarthcore.commands.general.CommandVote;
import com.aearost.aranarthcore.commands.general.CommandVoteShop;
import com.aearost.aranarthcore.commands.general.CommandVoteTop;
import com.aearost.aranarthcore.commands.general.CommandVoteTopCompleter;
import com.aearost.aranarthcore.commands.general.CommandVpTransfer;
import com.aearost.aranarthcore.commands.general.CommandVpTransferCompleter;
import com.aearost.aranarthcore.commands.general.CommandWarp;
import com.aearost.aranarthcore.commands.general.CommandWarpCompleter;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.enums.Weather;
import com.aearost.aranarthcore.event.block.EssenceMagnetismBlockBreak;
import com.aearost.aranarthcore.event.listener.BlockBreakEventListener;
import com.aearost.aranarthcore.event.listener.BlockFadeEventListener;
import com.aearost.aranarthcore.event.listener.BlockFormEventListener;
import com.aearost.aranarthcore.event.listener.BlockFromToEventListener;
import com.aearost.aranarthcore.event.listener.BlockGrowEventListener;
import com.aearost.aranarthcore.event.listener.BlockPhysicsEventListener;
import com.aearost.aranarthcore.event.listener.BlockPlaceEventListener;
import com.aearost.aranarthcore.event.listener.CreatureSpawnEventListener;
import com.aearost.aranarthcore.event.listener.CustomItemStationListener;
import com.aearost.aranarthcore.event.listener.ElvenDoubleJumpListener;
import com.aearost.aranarthcore.event.listener.EnchanterLockoutListener;
import com.aearost.aranarthcore.event.listener.EnchantingListener;
import com.aearost.aranarthcore.event.listener.EntityBreedEventListener;
import com.aearost.aranarthcore.event.listener.EntityChangeBlockEventListener;
import com.aearost.aranarthcore.event.listener.EntityDamageByEntityEventListener;
import com.aearost.aranarthcore.event.listener.EntityDamageEventListener;
import com.aearost.aranarthcore.event.listener.EntityDeathEventListener;
import com.aearost.aranarthcore.event.listener.EntityPickupItemEventListener;
import com.aearost.aranarthcore.event.listener.EntityRemoveEventListener;
import com.aearost.aranarthcore.event.listener.EntityShootBowEventListener;
import com.aearost.aranarthcore.event.listener.EntitySpawnEventListener;
import com.aearost.aranarthcore.event.listener.EntityTameEventListener;
import com.aearost.aranarthcore.event.listener.EntityTargetEventListener;
import com.aearost.aranarthcore.event.listener.EssenceImbueListener;
import com.aearost.aranarthcore.event.listener.GenericGameEventListener;
import com.aearost.aranarthcore.event.listener.InventoryClickEventListener;
import com.aearost.aranarthcore.event.listener.InventoryCloseEventListener;
import com.aearost.aranarthcore.event.listener.InventoryOpenEventListener;
import com.aearost.aranarthcore.event.listener.ItemSpawnEventListener;
import com.aearost.aranarthcore.event.listener.LootGenerateEventListener;
import com.aearost.aranarthcore.event.listener.OverLeveledAnvilListener;
import com.aearost.aranarthcore.event.listener.PlayerArmSwingEventListener;
import com.aearost.aranarthcore.event.listener.PlayerCommandPreprocessEventListener;
import com.aearost.aranarthcore.event.listener.PlayerCommandSendEventListener;
import com.aearost.aranarthcore.event.listener.PlayerDropItemEventListener;
import com.aearost.aranarthcore.event.listener.PlayerElytraBoostEventListener;
import com.aearost.aranarthcore.event.listener.PlayerInteractEntityEventListener;
import com.aearost.aranarthcore.event.listener.PlayerInteractEventListener;
import com.aearost.aranarthcore.event.listener.PlayerItemConsumeEventListener;
import com.aearost.aranarthcore.event.listener.PlayerItemDamageEventListener;
import com.aearost.aranarthcore.event.listener.PlayerItemHeldEventListener;
import com.aearost.aranarthcore.event.listener.PlayerMoveEventListener;
import com.aearost.aranarthcore.event.listener.PlayerShearEntityEventListener;
import com.aearost.aranarthcore.event.listener.PlayerSwapHandItemsEventListener;
import com.aearost.aranarthcore.event.listener.ProjectileHitEventListener;
import com.aearost.aranarthcore.event.listener.ProjectileLaunchEventListener;
import com.aearost.aranarthcore.event.listener.RaidFinishEventListener;
import com.aearost.aranarthcore.event.listener.WrenchEnchantListener;
import com.aearost.aranarthcore.event.listener.grouped.AfkActivityListener;
import com.aearost.aranarthcore.event.listener.grouped.AranarthCoreBendingListener;
import com.aearost.aranarthcore.event.listener.grouped.ArenaProtection;
import com.aearost.aranarthcore.event.listener.grouped.BoostEffectsListener;
import com.aearost.aranarthcore.event.listener.grouped.CraftingOverridesListener;
import com.aearost.aranarthcore.event.listener.grouped.CropInfoEventListener;
import com.aearost.aranarthcore.event.listener.grouped.CropListener;
import com.aearost.aranarthcore.event.listener.grouped.CustomTreeListener;
import com.aearost.aranarthcore.event.listener.grouped.DominionProtectionListener;
import com.aearost.aranarthcore.event.listener.grouped.EnemyProximityListener;
import com.aearost.aranarthcore.event.listener.grouped.ExplosionListener;
import com.aearost.aranarthcore.event.listener.grouped.FireProtectionListener;
import com.aearost.aranarthcore.event.listener.grouped.ForageListener;
import com.aearost.aranarthcore.event.listener.grouped.FruitListener;
import com.aearost.aranarthcore.event.listener.grouped.GateListener;
import com.aearost.aranarthcore.event.listener.grouped.InvisibleItemFrameListener;
import com.aearost.aranarthcore.event.listener.grouped.JobEventListener;
import com.aearost.aranarthcore.event.listener.grouped.LeafDropsListener;
import com.aearost.aranarthcore.event.listener.grouped.McMMOListener;
import com.aearost.aranarthcore.event.listener.grouped.MountStatsListener;
import com.aearost.aranarthcore.event.listener.grouped.PlayerGameModeChangeEventListener;
import com.aearost.aranarthcore.event.listener.grouped.PlayerRespawnEventListener;
import com.aearost.aranarthcore.event.listener.grouped.PlotProtectionListener;
import com.aearost.aranarthcore.event.listener.grouped.PotionAlchemyExpListener;
import com.aearost.aranarthcore.event.listener.grouped.PotionConsumeListener;
import com.aearost.aranarthcore.event.listener.grouped.QuestEventListener;
import com.aearost.aranarthcore.event.listener.grouped.RootingArrowMovePrevent;
import com.aearost.aranarthcore.event.listener.grouped.ShopProtectionListener;
import com.aearost.aranarthcore.event.listener.grouped.SitListener;
import com.aearost.aranarthcore.event.listener.grouped.SleepSkipListener;
import com.aearost.aranarthcore.event.listener.grouped.SmpVisitorListener;
import com.aearost.aranarthcore.event.listener.grouped.SoilTrampleListener;
import com.aearost.aranarthcore.event.listener.grouped.SparListener;
import com.aearost.aranarthcore.event.listener.grouped.SpawnProtectionListener;
import com.aearost.aranarthcore.event.listener.grouped.TamedPetStealPreventListener;
import com.aearost.aranarthcore.event.listener.grouped.WaterbendingBottleRefillListener;
import com.aearost.aranarthcore.event.listener.misc.AnimalBreedingListener;
import com.aearost.aranarthcore.event.listener.misc.ArmorStandInteractListener;
import com.aearost.aranarthcore.event.listener.misc.ArmorStandSwitchListener;
import com.aearost.aranarthcore.event.listener.misc.BrewAlchemyXpListener;
import com.aearost.aranarthcore.event.listener.misc.BrewRecipeAutoUnlockListener;
import com.aearost.aranarthcore.event.listener.misc.BrewRecipeUnlockListener;
import com.aearost.aranarthcore.event.listener.misc.BrewingListener;
import com.aearost.aranarthcore.event.listener.misc.BroadcastRelayListener;
import com.aearost.aranarthcore.event.listener.misc.ChatGameListener;
import com.aearost.aranarthcore.event.listener.misc.CreativeInventorySwapListener;
import com.aearost.aranarthcore.event.listener.misc.CreativeItemListener;
import com.aearost.aranarthcore.event.listener.misc.DefenderFollowTeleportListener;
import com.aearost.aranarthcore.event.listener.misc.DiscordChatListener;
import com.aearost.aranarthcore.event.listener.misc.ExpGainPreventListener;
import com.aearost.aranarthcore.event.listener.misc.FireParticleListener;
import com.aearost.aranarthcore.event.listener.misc.InvisibilityListener;
import com.aearost.aranarthcore.event.listener.misc.InvisibleArmorManager;
import com.aearost.aranarthcore.event.listener.misc.InvseeListener;
import com.aearost.aranarthcore.event.listener.misc.LeavesPreventBurnListener;
import com.aearost.aranarthcore.event.listener.misc.MobDestroyDoorListener;
import com.aearost.aranarthcore.event.listener.misc.NetworkPlayerTabCompleteListener;
import com.aearost.aranarthcore.event.listener.misc.PhantomSpawnPreventListener;
import com.aearost.aranarthcore.event.listener.misc.PlayerChatListener;
import com.aearost.aranarthcore.event.listener.misc.PlayerFishEventListener;
import com.aearost.aranarthcore.event.listener.misc.PlayerServerJoinListener;
import com.aearost.aranarthcore.event.listener.misc.PlayerServerQuitListener;
import com.aearost.aranarthcore.event.listener.misc.PlayerTeleportBetweenWorldsListener;
import com.aearost.aranarthcore.event.listener.misc.PortalEventListener;
import com.aearost.aranarthcore.event.listener.misc.PotionEffectListener;
import com.aearost.aranarthcore.event.listener.misc.RainbowExpBoostListener;
import com.aearost.aranarthcore.event.listener.misc.RoleReactionListener;
import com.aearost.aranarthcore.event.listener.misc.ShopCreateListener;
import com.aearost.aranarthcore.event.listener.misc.ShopHologramChunkListener;
import com.aearost.aranarthcore.event.listener.misc.SnowballHitListener;
import com.aearost.aranarthcore.event.listener.misc.TransferLockListener;
import com.aearost.aranarthcore.event.listener.misc.VillagerCamelDismountListener;
import com.aearost.aranarthcore.event.listener.misc.VotifierListener;
import com.aearost.aranarthcore.event.listener.misc.WeatherChangeListener;
import com.aearost.aranarthcore.event.mob.CaveSpiderPoisonExtract;
import com.aearost.aranarthcore.event.mob.MountListener;
import com.aearost.aranarthcore.event.world.WorldEventManager;
import com.aearost.aranarthcore.integration.SquaremapIntegration;
import com.aearost.aranarthcore.integration.WorldEditPlotIntegration;
import com.aearost.aranarthcore.integration.WorldEditWorldGuard;
import com.aearost.aranarthcore.items.InvisibleItemFrame;
import com.aearost.aranarthcore.items.brew.ProduceBrewItem;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.PlotChunkGenerator;
import com.aearost.aranarthcore.objects.VoidChunkGenerator;
import com.aearost.aranarthcore.recipes.RecipeAmethystUncraft;
import com.aearost.aranarthcore.recipes.RecipeBambooBlockUncraft;
import com.aearost.aranarthcore.recipes.RecipeBambooPlanks;
import com.aearost.aranarthcore.recipes.RecipeBeeNest;
import com.aearost.aranarthcore.recipes.RecipeBell;
import com.aearost.aranarthcore.recipes.RecipeBlackDye;
import com.aearost.aranarthcore.recipes.RecipeCalcite;
import com.aearost.aranarthcore.recipes.RecipeChainmailBootsA;
import com.aearost.aranarthcore.recipes.RecipeChainmailBootsB;
import com.aearost.aranarthcore.recipes.RecipeChainmailChestplate;
import com.aearost.aranarthcore.recipes.RecipeChainmailHelmetA;
import com.aearost.aranarthcore.recipes.RecipeChainmailHelmetB;
import com.aearost.aranarthcore.recipes.RecipeChainmailLeggings;
import com.aearost.aranarthcore.recipes.RecipeCharcoalToCoal;
import com.aearost.aranarthcore.recipes.RecipeChorusDiamond;
import com.aearost.aranarthcore.recipes.RecipeCobweb;
import com.aearost.aranarthcore.recipes.RecipeCopperExposed;
import com.aearost.aranarthcore.recipes.RecipeCopperOxidized;
import com.aearost.aranarthcore.recipes.RecipeCopperWeathered;
import com.aearost.aranarthcore.recipes.RecipeDeepslateA;
import com.aearost.aranarthcore.recipes.RecipeDeepslateB;
import com.aearost.aranarthcore.recipes.RecipeDiamondOre;
import com.aearost.aranarthcore.recipes.RecipeDripstone;
import com.aearost.aranarthcore.recipes.RecipeEssences;
import com.aearost.aranarthcore.recipes.RecipeGildedBlackstone;
import com.aearost.aranarthcore.recipes.RecipeGlowInkSac;
import com.aearost.aranarthcore.recipes.RecipeGlowstoneUncraft;
import com.aearost.aranarthcore.recipes.RecipeGodApple;
import com.aearost.aranarthcore.recipes.RecipeGreenDye;
import com.aearost.aranarthcore.recipes.RecipeGunpowder;
import com.aearost.aranarthcore.recipes.RecipeHomePad;
import com.aearost.aranarthcore.recipes.RecipeHoneyBlockSugar;
import com.aearost.aranarthcore.recipes.RecipeHoneyGlazedHam;
import com.aearost.aranarthcore.recipes.RecipeHoneycombBlockUncraft;
import com.aearost.aranarthcore.recipes.RecipeHorseArmorDiamond;
import com.aearost.aranarthcore.recipes.RecipeHorseArmorGolden;
import com.aearost.aranarthcore.recipes.RecipeHorseArmorIron;
import com.aearost.aranarthcore.recipes.RecipeInvisibleItemFrame;
import com.aearost.aranarthcore.recipes.RecipeMossBlock;
import com.aearost.aranarthcore.recipes.RecipeMossCarpet;
import com.aearost.aranarthcore.recipes.RecipeMushroomBlockBrown;
import com.aearost.aranarthcore.recipes.RecipeMushroomBlockBrownUncraft;
import com.aearost.aranarthcore.recipes.RecipeMushroomBlockRed;
import com.aearost.aranarthcore.recipes.RecipeMushroomBlockRedUncraft;
import com.aearost.aranarthcore.recipes.RecipeMushroomStem;
import com.aearost.aranarthcore.recipes.RecipeMushroomStew;
import com.aearost.aranarthcore.recipes.RecipePaleMossBlock;
import com.aearost.aranarthcore.recipes.RecipePaleMossCarpet;
import com.aearost.aranarthcore.recipes.RecipeQuartzBlockUncraft;
import com.aearost.aranarthcore.recipes.RecipeQuiver;
import com.aearost.aranarthcore.recipes.RecipeRootedDirt;
import com.aearost.aranarthcore.recipes.RecipeSawmill;
import com.aearost.aranarthcore.recipes.RecipeStick;
import com.aearost.aranarthcore.recipes.RecipeSugarcaneBlockCraft;
import com.aearost.aranarthcore.recipes.RecipeSugarcaneBlockUncraft;
import com.aearost.aranarthcore.recipes.RecipeTuffA;
import com.aearost.aranarthcore.recipes.RecipeTuffB;
import com.aearost.aranarthcore.recipes.RecipeWoodToLog;
import com.aearost.aranarthcore.recipes.RecipeWoolUncraft;
import com.aearost.aranarthcore.recipes.RecipeWrench;
import com.aearost.aranarthcore.recipes.aranarthium.RecipeAquaticAranarthium;
import com.aearost.aranarthcore.recipes.aranarthium.RecipeAranarthiumIngot;
import com.aearost.aranarthcore.recipes.aranarthium.RecipeArdentAranarthium;
import com.aearost.aranarthcore.recipes.aranarthium.RecipeDwarvenAranarthium;
import com.aearost.aranarthcore.recipes.aranarthium.RecipeEchoAranarthium;
import com.aearost.aranarthcore.recipes.aranarthium.RecipeElvenAranarthium;
import com.aearost.aranarthcore.recipes.aranarthium.RecipeFaeAranarthium;
import com.aearost.aranarthcore.recipes.aranarthium.RecipeScorchedAranarthium;
import com.aearost.aranarthcore.recipes.aranarthium.RecipeSoulboundAranarthium;
import com.aearost.aranarthcore.recipes.produce.RecipeFruitSapling;
import com.aearost.aranarthcore.recipes.produce.RecipeProduce;
import com.aearost.aranarthcore.recipes.produce.RecipeRoastedAcorn;
import com.aearost.aranarthcore.trees.WildGrowth;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AfkUtils;
import com.aearost.aranarthcore.utils.AquaticArmorUtils;
import com.aearost.aranarthcore.utils.ArdentArmorUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.AranarthiumEffectsUtils;
import com.aearost.aranarthcore.utils.AvatarUtils;
import com.aearost.aranarthcore.utils.BrewRecipeUtils;
import com.aearost.aranarthcore.utils.ChatGameUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.CouponUtils;
import com.aearost.aranarthcore.utils.CreativeSwapUtils;
import com.aearost.aranarthcore.utils.CropUtils;
import com.aearost.aranarthcore.utils.DateUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.DiscordUtils;
import com.aearost.aranarthcore.utils.DominionLevelUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.DuelUtils;
import com.aearost.aranarthcore.utils.DwarvenArmorUtils;
import com.aearost.aranarthcore.utils.EchoArmourUtils;
import com.aearost.aranarthcore.utils.ElvenArmorUtils;
import com.aearost.aranarthcore.utils.FaeArmorUtils;
import com.aearost.aranarthcore.utils.FireParticleRegistry;
import com.aearost.aranarthcore.utils.GliderRelicUtils;
import com.aearost.aranarthcore.utils.GauntletRelicUtils;
import com.aearost.aranarthcore.utils.HeadsDatabaseManager;
import com.aearost.aranarthcore.utils.HookSwordsRelicUtils;
import com.aearost.aranarthcore.utils.InteractiveChatManager;
import com.aearost.aranarthcore.utils.ItemUtils;
import com.aearost.aranarthcore.utils.JobUtils;
import com.aearost.aranarthcore.utils.KnivesRelicUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.LangManager;
import com.aearost.aranarthcore.utils.MarketUtils;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.MobHeadUtils;
import com.aearost.aranarthcore.utils.MountUtils;
import com.aearost.aranarthcore.utils.PermissionUtils;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.aearost.aranarthcore.utils.PetRallyUtils;
import com.aearost.aranarthcore.utils.PlotUtils;
import com.aearost.aranarthcore.utils.QuestUtils;
import com.aearost.aranarthcore.utils.RelicPairSwingUtils;
import com.aearost.aranarthcore.utils.RelicTwinUtils;
import com.aearost.aranarthcore.utils.RelicUtils;
import com.aearost.aranarthcore.utils.ResourceWorldUtils;
import com.aearost.aranarthcore.utils.ScorchedArmorUtils;
import com.aearost.aranarthcore.utils.ShopUtils;
import com.aearost.aranarthcore.utils.SitUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.aearost.aranarthcore.utils.SoulboundArmorUtils;
import com.aearost.aranarthcore.utils.SparUtils;
import com.aearost.aranarthcore.utils.WaterfallUtils;
import com.aearost.aranarthcore.utils.WorldBendingUtils;
import com.aearost.aranarthcore.voice.VoiceChatManager;
import com.dre.brewery.recipe.PluginItem;
import com.github.retrooper.packetevents.PacketEvents;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.util.TempBlock;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameRules;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.command.SimpleCommandMap;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

public class AranarthCore extends JavaPlugin {

    private static AranarthCore plugin;
    private DiscordChatListener discordChatListener;
    private RoleReactionListener roleReactionListener;
    private FireParticleListener fireParticleListener;
    private volatile boolean savedOnDisable = false;
    private boolean configLoadFailed = false;
    private static volatile boolean shutdownHookMode = false;

    public static boolean isShutdownHookMode() {
        return shutdownHookMode;
    }

    private SquaremapIntegration squaremapIntegration;

    /**
     * Triggers an immediate async refresh of the SquareMap dominion layer, if active.
     */
    public static void refreshSquaremap() {
        AranarthCore instance = plugin;
        if (Objects.nonNull(instance) && Objects.nonNull(instance.squaremapIntegration)) {
            Bukkit.getScheduler().runTaskAsynchronously(instance, instance.squaremapIntegration::refresh);
        }
    }

    public static AranarthCore getInstance() {
        return plugin;
    }

    public FireParticleListener getFireParticleListener() {
        return fireParticleListener;
    }

    public static boolean isPublicServer() {
        return plugin.getConfig().getBoolean("is-public-server", true);
    }

    /**
     * Returns true when this jar is running as the SMP server instance.
     * Always false on the test server (is-public-server: false).
     */
    public static boolean isSmpServer() {
        if (!isPublicServer()) {
            return false;
        }
        String thisServer = plugin.getConfig().getString("network.this-server", "survival");
        String smpServer = plugin.getConfig().getString("network.servers.smp", "smp");
        return thisServer.equals(smpServer);
    }

    /**
     * The Bukkit world name for the SMP overworld on whichever server is currently running.
     */
    public static String getSmpMainWorldName() {
        return isSmpServer() ? "world" : "smp";
    }

    /**
     * The Bukkit world name for the SMP nether on whichever server is currently running.
     */
    public static String getSmpNetherWorldName() {
        return isSmpServer() ? "world_nether" : "smp_nether";
    }

    /**
     * The Bukkit world name for the SMP end on whichever server is currently running.
     */
    public static String getSmpEndWorldName() {
        return isSmpServer() ? "world_the_end" : "smp_the_end";
    }

    /**
     * Resets the resource world automatically.
     * Called automatically on the 1st of Ignivór (new year).
     * The resource worlds are only used on Survival, so the SMP server only launches the fireworks.
     */
    public static void resetResourceWorlds() {
        if (!isSmpServer()) {
            // Relayed to the SMP server by the broadcast relay
            Lang.broadcast("resource.reset_broadcast");

            // Record the reset time so offline players can be detected on next login
            AranarthUtils.setLastResourceWorldResetTime(System.currentTimeMillis());
            PersistenceUtils.saveServerDate();

            ResourceWorldUtils.startReset();
        } else {
            AranarthCore.getInstance().getLogger().info("[ResourceReset] Skipping the resource world reset on the SMP server");
        }
        launchNewYearFireworks();
    }

    /**
     * Launches themed fireworks for each online player at the start of a new in-game month.
     * Fireworks use the month's signature color plus one lighter and one darker shade.
     * Runs for approximately 1 second (3 waves, 10 ticks apart).
     */
    public static void launchMonthFireworks(Month month) {
        Color[] colors = getMonthFireworkColors(month);
        Random random = new Random();
        FireworkEffect.Type[] types = FireworkEffect.Type.values();

        new BukkitRunnable() {
            int iterations = 0;

            @Override
            public void run() {
                if (iterations >= 3) {
                    cancel();
                    return;
                }
                for (Player player : Bukkit.getOnlinePlayers()) {
                    String worldName = player.getWorld().getName();
                    if (worldName.equals("arena") || worldName.startsWith("creative")) {
                        continue;
                    }
                    double offsetX = (random.nextDouble() - 0.5) * 5;
                    double offsetZ = (random.nextDouble() - 0.5) * 5;
                    double offsetY = random.nextDouble() * 2 + 2;
                    Location loc = player.getLocation().add(offsetX, offsetY, offsetZ);

                    Firework fw = player.getWorld().spawn(loc, Firework.class);
                    FireworkMeta meta = fw.getFireworkMeta();
                    Color mainColor = colors[random.nextInt(colors.length)];
                    Color fadeColor = colors[random.nextInt(colors.length)];
                    FireworkEffect effect = FireworkEffect.builder()
                            .with(types[random.nextInt(types.length)])
                            .withColor(mainColor)
                            .withFade(fadeColor)
                            .trail(random.nextBoolean())
                            .flicker(random.nextBoolean())
                            .build();
                    meta.addEffect(effect);
                    meta.setPower(0);
                    fw.setFireworkMeta(meta);
                    fw.setMetadata("newYearFirework", new FixedMetadataValue(plugin, true));
                    fw.detonate();
                }
                iterations++;
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    private static Color[] getMonthFireworkColors(Month month) {
        return switch (month) {
            // #ffe082 - warm gold; lighter pastel gold + deeper amber
            case IGNIVOR -> new Color[]{Color.fromRGB(255, 224, 130), Color.fromRGB(255, 242, 185), Color.fromRGB(200, 162, 75)};
            // &3 (#00AAAA) - dark aqua; brighter teal + deep teal
            case AQUINVOR -> new Color[]{Color.fromRGB(0, 170, 170), Color.fromRGB(50, 215, 215), Color.fromRGB(0, 105, 105)};
            // #d1e5f4 - very light sky blue; only darken
            case VENTIVOR -> new Color[]{Color.fromRGB(209, 229, 244), Color.fromRGB(155, 188, 222), Color.fromRGB(95, 140, 185)};
            // #FDA4BA - soft pink; lighter blush + deeper rose
            case FLORIVOR -> new Color[]{Color.fromRGB(253, 164, 186), Color.fromRGB(255, 205, 218), Color.fromRGB(200, 95, 128)};
            // &e (#FFFF55) - bright yellow; lighter cream + deeper golden yellow
            case AESTIVOR -> new Color[]{Color.fromRGB(255, 255, 85), Color.fromRGB(255, 255, 165), Color.fromRGB(195, 195, 0)};
            // &6 (#FFAA00) - gold; lighter golden + deep amber
            case CALORVOR -> new Color[]{Color.fromRGB(255, 170, 0), Color.fromRGB(255, 208, 75), Color.fromRGB(185, 115, 0)};
            // #ff4500 - orange-red; lighter orange + deep scarlet
            case ARDORVOR -> new Color[]{Color.fromRGB(255, 69, 0), Color.fromRGB(255, 125, 55), Color.fromRGB(175, 25, 0)};
            // #BD5745 - muted terracotta; lighter salmon + deep rust
            case SOLARVOR -> new Color[]{Color.fromRGB(189, 87, 69), Color.fromRGB(230, 135, 112), Color.fromRGB(125, 42, 32)};
            // #a17100 - dark amber; lighter ochre + deep brown-gold
            case FOLLIVOR -> new Color[]{Color.fromRGB(161, 113, 0), Color.fromRGB(210, 158, 45), Color.fromRGB(95, 60, 0)};
            // #8a00c2 - vibrant purple; lighter violet + deep indigo-purple
            case STRIGAVOR -> new Color[]{Color.fromRGB(138, 0, 194), Color.fromRGB(182, 55, 242), Color.fromRGB(78, 0, 125)};
            // #5b0001 - very dark crimson; only lighten
            case FAUNIVOR -> new Color[]{Color.fromRGB(91, 0, 1), Color.fromRGB(145, 28, 28), Color.fromRGB(205, 72, 72)};
            // #2B3856 - dark navy-grey; only lighten
            case UMBRAVOR -> new Color[]{Color.fromRGB(43, 56, 86), Color.fromRGB(78, 100, 142), Color.fromRGB(118, 148, 202)};
            // #DBE9FA - very pale ice blue; only darken
            case GLACIVOR -> new Color[]{Color.fromRGB(219, 233, 250), Color.fromRGB(155, 188, 228), Color.fromRGB(92, 138, 195)};
            // #79BAEC - medium cornflower blue; lighter sky + deeper cerulean
            case FRIGORVOR -> new Color[]{Color.fromRGB(121, 186, 236), Color.fromRGB(178, 220, 255), Color.fromRGB(55, 128, 190)};
            // #2C041C - very dark maroon-purple; only lighten
            case OBSCURVOR -> new Color[]{Color.fromRGB(44, 4, 28), Color.fromRGB(102, 18, 68), Color.fromRGB(162, 58, 118)};
        };
    }

    private static void launchNewYearFireworks() {
        Random random = new Random();
        Color[] brightColors = {
                Color.RED, Color.ORANGE, Color.YELLOW, Color.GREEN, Color.AQUA,
                Color.BLUE, Color.PURPLE, Color.FUCHSIA, Color.WHITE, Color.LIME
        };
        FireworkEffect.Type[] types = FireworkEffect.Type.values();

        new BukkitRunnable() {
            int iterations = 0;

            @Override
            public void run() {
                if (iterations >= 6) {
                    cancel();
                    return;
                }
                for (Player player : Bukkit.getOnlinePlayers()) {
                    for (int i = 0; i < 2; i++) {
                        double offsetX = (random.nextDouble() - 0.5) * 6;
                        double offsetZ = (random.nextDouble() - 0.5) * 6;
                        double offsetY = random.nextDouble() * 3 + 2;
                        Location loc = player.getLocation().add(offsetX, offsetY, offsetZ);

                        Firework fw = player.getWorld().spawn(loc, Firework.class);
                        FireworkMeta meta = fw.getFireworkMeta();
                        FireworkEffect effect = FireworkEffect.builder()
                                .with(types[random.nextInt(types.length)])
                                .withColor(brightColors[random.nextInt(brightColors.length)],
                                        brightColors[random.nextInt(brightColors.length)])
                                .withFade(brightColors[random.nextInt(brightColors.length)])
                                .trail(random.nextBoolean())
                                .flicker(random.nextBoolean())
                                .build();
                        meta.addEffect(effect);
                        meta.setPower(0);
                        fw.setFireworkMeta(meta);
                        fw.setMetadata("newYearFirework", new FixedMetadataValue(plugin, true));
                        fw.detonate();
                    }
                }
                iterations++;
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    private static Material getFaeTrailFlower(Biome biome) {
        Random rng = new Random();
        if (biome == Biome.FLOWER_FOREST) {
            Material[] flowers = {
                    Material.DANDELION, Material.POPPY, Material.OXEYE_DAISY, Material.AZURE_BLUET,
                    Material.CORNFLOWER, Material.ORANGE_TULIP, Material.RED_TULIP, Material.WHITE_TULIP,
                    Material.PINK_TULIP, Material.ALLIUM, Material.BLUE_ORCHID, Material.LILY_OF_THE_VALLEY
            };
            return flowers[rng.nextInt(flowers.length)];
        } else if (biome == Biome.FOREST
                || biome == Biome.BIRCH_FOREST
                || biome == Biome.OLD_GROWTH_BIRCH_FOREST) {
            Material[] flowers = {
                    Material.DANDELION, Material.POPPY, Material.OXEYE_DAISY, Material.AZURE_BLUET,
                    Material.CORNFLOWER, Material.ORANGE_TULIP, Material.RED_TULIP, Material.WHITE_TULIP,
                    Material.PINK_TULIP, Material.ALLIUM
            };
            return flowers[rng.nextInt(flowers.length)];
        } else if (biome == Biome.DARK_FOREST) {
            Material[] flowers = {Material.DANDELION, Material.POPPY, Material.ALLIUM, Material.AZURE_BLUET};
            return flowers[rng.nextInt(flowers.length)];
        } else if (biome == Biome.CHERRY_GROVE) {
            return Material.PINK_PETALS;
        } else if (biome == Biome.MEADOW) {
            Material[] flowers = {
                    Material.DANDELION, Material.POPPY, Material.ALLIUM,
                    Material.AZURE_BLUET, Material.CORNFLOWER, Material.OXEYE_DAISY
            };
            return flowers[rng.nextInt(flowers.length)];
        } else if (biome == Biome.MUSHROOM_FIELDS) {
            return rng.nextBoolean() ? Material.BROWN_MUSHROOM : Material.RED_MUSHROOM;
        }
        return null;
    }

    /**
     * Reloads config.yml, adding any values from the bundled copy that are missing from the server's copy
     * so newly added settings appear in the file with their defaults. Existing values are left untouched.
     * If the server's copy cannot be parsed, saving is blocked until it is fixed so it is never overwritten with defaults.
     */
    @Override
    public void reloadConfig() {
        super.reloadConfig();
        File configFile = new File(getDataFolder(), "config.yml");
        configLoadFailed = false;
        if (configFile.exists()) {
            try {
                new YamlConfiguration().load(configFile);
            } catch (IOException | InvalidConfigurationException e) {
                configLoadFailed = true;
                getLogger().severe(
                        "config.yml could not be parsed - it will NOT be saved until fixed, to avoid overwriting it with defaults: " + e.getMessage());
                return;
            }
        }

        FileConfiguration config = getConfig();
        Configuration defaults = config.getDefaults();
        if (Objects.isNull(defaults)) {
            return;
        }

        for (String key : defaults.getKeys(true)) {
            if (!defaults.isConfigurationSection(key) && !config.isSet(key)) {
                config.options().copyDefaults(true);
                saveConfig();
                return;
            }
        }
    }

    /**
     * Saves config.yml, unless the server's copy failed to parse on the last load.
     */
    @Override
    public void saveConfig() {
        if (configLoadFailed) {
            getLogger().severe("Skipped saving config.yml because it failed to parse on load - fix the file and restart");
            return;
        }
        super.saveConfig();
    }

    /**
     * Called when the plugin is loaded, before any plugin is enabled.
     */
    @Override
    public void onLoad() {
        if (Objects.nonNull(Bukkit.getPluginManager().getPlugin("BreweryX"))) {
            PluginItem.registerForConfig(ProduceBrewItem.PREFIX, ProduceBrewItem::new);
        }
    }

    /**
     * Called when the plugin is first enabled on server startup.
     * Responsible for initializing all functionality of AranarthCore.
     */
    @Override
    public void onEnable() {
        plugin = this;
        saveDefaultConfig();
        AbilityConfig.load(this);
        WorldBendingUtils.load(this);

        PacketEvents.setAPI(SpigotPacketEventsBuilder.build(this));
        PacketEvents.getAPI().getSettings().reEncodeByDefault(false).checkForUpdates(false);
        PacketEvents.getAPI().load();
        PacketEvents.getAPI().init();
        fireParticleListener = new FireParticleListener(this);
        PacketEvents.getAPI().getEventManager().registerListeners(fireParticleListener);
        FireParticleListener.initReflection();

        initializeWorlds();

        // Initialize MySQL before loading data so DB-primary loads can activate.
        // Only on the public server; test server skips this entirely.
        if (isPublicServer()) {
            String host = getConfig().getString("network.mysql.host", "127.0.0.1");
            int port = getConfig().getInt("network.mysql.port", 3306);
            String database = getConfig().getString("network.mysql.database", "");
            String username = getConfig().getString("network.mysql.username", "");
            String password = getConfig().getString("network.mysql.password", "");

            DatabaseManager.initialize(host, port, database, username, password);
        }

        LangManager.getInstance().load();
        initializeUtils();
        // Every stored player is loaded by now, so any still missing are looked up as they are needed
        AranarthUtils.enableLoadingMissingPlayers();
        shareLastSeenTimes();
        initializeEvents();
        initializeRecipes();
        initializeCommands();
        initializeItems();

        Bukkit.getScheduler().runTask(this, () -> {
            SimpleCommandMap commandMap = (SimpleCommandMap) Bukkit.getServer().getCommandMap();
            commandMap.getKnownCommands().put("ac", getCommand("ac"));
            commandMap.getKnownCommands().put("aranarthcore:ac", getCommand("ac"));
            commandMap.getKnownCommands().put("mctop", getCommand("mctop"));
            commandMap.getKnownCommands().put("aranarthcore:mctop", getCommand("mctop"));
            commandMap.getKnownCommands().put("mcstats", getCommand("mcstats"));
            commandMap.getKnownCommands().put("aranarthcore:mcstats", getCommand("mcstats"));
            commandMap.getKnownCommands().put("enchant", getCommand("enchant"));
            commandMap.getKnownCommands().put("aranarthcore:enchant", getCommand("enchant"));
            // Simple Voice Chat registers its own /voicechat, so it must be overridden
            commandMap.getKnownCommands().put("voicechat", getCommand("voicechat"));
            commandMap.getKnownCommands().put("vc", getCommand("voicechat"));
        });

        // Purge expired reaper inventories once on startup, then every hour
        if (isPublicServer()) {
            long expiryMs = 24L * 60 * 60 * 1000;
            long oneHourTicks = 20L * 60 * 60;
            Bukkit.getScheduler().runTaskTimerAsynchronously(this, () ->
                    DatabaseManager.getInstance().deleteExpiredReaperInventories(expiryMs), 0L, oneHourTicks);
        }

        // Sets default storm values
        AranarthUtils.setWeather(Weather.CLEAR);
        AranarthUtils.setStormDelay(new Random().nextInt(18000));
        // SMP only learns the weather from Survival when it changes, so it starts from its own world's storm state
        // Otherwise a restart during a storm would treat the sky as clear, such as granting the Aquinvor rainbow in the rain
        if (isSmpServer()) {
            World smpWorld = Bukkit.getWorld(getSmpMainWorldName());
            if (Objects.nonNull(smpWorld) && smpWorld.hasStorm()) {
                AranarthUtils.setWeather(smpWorld.isThundering() ? Weather.THUNDER : Weather.RAIN);
            }
        }

        SoundAbility.SOUND = new Element.SubElement("Sound", Element.AIR, Element.ElementType.NO_SUFFIX, this);
        FireParticleRegistry.WHITE_FIRE_SUB = new Element.SubElement("WhiteFire", Element.FIRE, Element.ElementType.NO_SUFFIX, this);
        FireParticleRegistry.PRISMATIC_FIRE_SUB = new Element.SubElement("PrismaticFire", Element.FIRE, Element.ElementType.NO_SUFFIX, this);
        try {
            Field colorField = Element.class.getDeclaredField("color");
            colorField.setAccessible(true);
            colorField.set(SoundAbility.SOUND, net.md_5.bungee.api.ChatColor.of("#6644CC"));
            colorField.set(Element.LIGHTNING, net.md_5.bungee.api.ChatColor.of("#FFF050"));
            colorField.set(FireParticleRegistry.WHITE_FIRE_SUB, net.md_5.bungee.api.ChatColor.of("#FFFFFF"));
            colorField.set(FireParticleRegistry.PRISMATIC_FIRE_SUB, net.md_5.bungee.api.ChatColor.of("#FFB3C6"));
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to set sub-element colors: " + e.getMessage());
        }
        CoreAbility.registerPluginAbilities(AranarthCore.getInstance(), "com.aearost.aranarthcore.abilities");
        AranarthCoreBendingListener.disableProjectKorraLowHealth();
        BendingPlayer.registerCanBindHook(this, new RankCanBindHook());
        AranarthCore.getInstance().getLogger().info("AranarthCore Bending has been loaded");

        runRepeatingTasks();

        // Initialize SquareMap dominion layer (soft-depend - only if squaremap is loaded)
        if (Bukkit.getPluginManager().isPluginEnabled("squaremap")) {
            squaremapIntegration = new SquaremapIntegration();
            squaremapIntegration.enable();
        }

        // Restrict WorldEdit to the player's own plots in the Creative plots world (soft-depend)
        if (!isSmpServer() && Bukkit.getPluginManager().isPluginEnabled("WorldEdit")) {
            WorldEditPlotIntegration.enable();
        }
        // Players only get WorldEdit in the creative worlds, so it can never change a survival world
        if (Bukkit.getPluginManager().isPluginEnabled("WorldEdit")) {
            WorldEditWorldGuard.enable();
        }

        // Start cross-server networking (NetworkManager) now that the DB is already connected.
        // Only on the public server.
        if (isPublicServer() && DatabaseManager.isActive()) {
            String serverName = getConfig().getString("network.this-server", "survival");
            NetworkManager.initialize(serverName);
            if (NetworkManager.isActive()) {
                // Re-populate remote roster in case the other server was already running
                NetworkManager.getInstance().syncRosterFromDatabase();
                // Keeps worlds disabled via /ac disable disabled across restarts
                AranarthUtils.loadDisabledWorlds();
                // Register BungeeCord plugin messaging channel for player transfers
                getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");
                AranarthCore.getInstance().getLogger().info("Cross-server networking enabled via MySQL");
            }
        }

        // /vc channels (soft-depend - only if Simple Voice Chat is loaded)
        VoiceChatManager.initialize(this);

        // Fallback shutdown hook for restarters (i.e UltimateAutoRestart) that may
        // terminate the JVM via System.exit() without triggering onDisable()
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (!savedOnDisable) {
                // Force runDbSync() to execute synchronously: isEnabled() may still return true
                // here if Paper never called onDisable() (e.g. bare System.exit()). Without this
                // flag, runDbSync() would schedule async tasks that never run before the JVM dies.
                shutdownHookMode = true;
                saveAll();
                NetworkManager.shutdown();
                DatabaseManager.shutdown();
            }
        }, "AranarthCore-ShutdownHook"));
    }

    private void runRepeatingTasks() {
        // Update the persistence files every 30 minutes to protect from loss of data
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, new Runnable() {
            @Override
            public void run() {
                // Snapshot online players' survival inventory into their AranarthPlayer so MySQL
                // has a recent copy - limits inventory loss to at most 30 minutes on ungraceful shutdown.
                for (Player p : Bukkit.getOnlinePlayers()) {
                    try {
                        // Their inventory and location here are not theirs until they are routed
                        if (NetworkManager.isActive() && NetworkManager.getInstance().isNonAuthoritative(p.getUniqueId())) {
                            continue;
                        }
                        if (AranarthUtils.isSurvivalWorld(p.getWorld().getName())) {
                            AranarthPlayer ap = AranarthUtils.getPlayer(p.getUniqueId());
                            if (Objects.nonNull(ap)) {
                                ap.setSurvivalInventory(CreativeSwapUtils.getSurvivalInventory(p));
                                CreativeSwapUtils.snapshotCreativeInventory(p);
                                ap.setSurvivalEnderChest(ItemUtils.itemStackArrayToBase64(p.getEnderChest().getContents()));
                                ap.setSurvivalHealth(p.getHealth());
                                ap.setSurvivalFoodLevel(p.getFoodLevel());
                                ap.setSurvivalSaturation(p.getSaturation());
                                ap.setSurvivalExpLevel(p.getLevel());
                                ap.setSurvivalExpProgress(p.getExp());
                                ap.setSurvivalEffects(AranarthUtils.serializePotionEffects(p));
                                AranarthUtils.setPlayer(p.getUniqueId(), ap);
                            }
                        }
                        // Periodically persist each player's current location to MySQL.
                        // Limits location rollback to at most 30 minutes on a hard crash
                        // (SIGKILL, OOM) where even the JVM shutdown hook cannot run.
                        if (DatabaseManager.isActive()) {
                            Location loc = p.getLocation();
                            String server = NetworkManager.isActive() ? NetworkManager.getInstance().getThisServer() : "survival";
                            DatabaseManager.getInstance().saveLastLocation(
                                    p.getUniqueId(), server, loc.getWorld().getName(),
                                    loc.getX(), loc.getY(), loc.getZ(),
                                    loc.getYaw(), loc.getPitch());
                            // Write raw_data (inventory snapshot) synchronously, immediately after snapshotting
                            String rawRow = PersistenceUtils.buildPlayerRowForTransfer(p.getUniqueId());
                            if (Objects.nonNull(rawRow)) {
                                DatabaseManager.getInstance().saveAranarthPlayerRaw(p.getUniqueId(), p.getName(), rawRow);
                            }
                        }
                    } catch (Exception e) {
                        AranarthCore.getInstance().getLogger().warning(
                                "Failed to snapshot inventory for " + p.getName() + " during periodic save: " + e.getMessage());
                    }
                }
                PersistenceUtils.saveHomepads();
                PersistenceUtils.saveSentinels();
                PersistenceUtils.saveAranarthPlayers();
                PersistenceUtils.saveVotes();
                PersistenceUtils.saveVoteKeys();
                PersistenceUtils.saveRareKeys();
                PersistenceUtils.saveEpicKeys();
                PersistenceUtils.saveGodlyKeys();
                PersistenceUtils.saveToggledFeatures();
                PersistenceUtils.saveLockedContainers();
                PersistenceUtils.saveServerDate();
                // Recounted before saving so the saved shop search stock is current
                ShopUtils.refreshAllShopStock();
                PersistenceUtils.saveShops();
                ShopUtils.removeAllHolograms();
                ShopUtils.initializeAllHolograms();
                // Each server saves its own dominions
                PersistenceUtils.saveDominions();
                PersistenceUtils.saveDominionPermissions();
                PersistenceUtils.saveDominionPlayerPermissions();
                PersistenceUtils.saveDominionRegions();
                PersistenceUtils.saveOutposts();
                if (!isSmpServer()) {
                    DominionUtils.checkAndProcessConquestDeadlines();
                }
                PersistenceUtils.saveWarps();
                PersistenceUtils.savePunishments();
                PersistenceUtils.saveAvatars();
                PersistenceUtils.saveBoosts();
                PersistenceUtils.saveCompressible();
                if (!isSmpServer()) {
                    PersistenceUtils.saveShopLocations();
                    PersistenceUtils.saveShopIslandCounter();
                    PersistenceUtils.saveShopCollaborators();
                }
                PersistenceUtils.saveKillDeathCount();
                if (!isSmpServer()) {
                    PersistenceUtils.saveChatGameGuesses();
                }
                PersistenceUtils.saveQuestState();
                PersistenceUtils.saveQuestProgress();
                PersistenceUtils.saveLoginStreaks();
                PersistenceUtils.saveGates();
                MountUtils.syncAllActiveHealthToData();
                PersistenceUtils.saveMounts();
                PersistenceUtils.saveMail();
                PersistenceUtils.saveAllJobData();
                JobUtils.clearBuilderPlacedBlocks();
                DiscordUtils.updateAllDiscordRoles();
                AranarthCore.getInstance().getLogger().info("Aranarth data has been saved");

                // Resets the bending arena (Survival server only - arena world doesn't exist on SMP)
                if (!isSmpServer()) {
                    Bukkit.dispatchCommand(Bukkit.getServer().getConsoleSender(), "arenas reset largearena1");
                }

                AranarthUtils.removeInactiveLockedContainers();
            }
        }, 36000, 36000);

        // Run every 10 minutes
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, new Runnable() {
            @Override
            public void run() {
                // Tips use Bukkit.broadcastMessage() so BroadcastRelayListener forwards them to SMP.
                // Only send from one server to prevent players from receiving duplicates.
                if (!isSmpServer()) {
                    ChatUtils.sendServerTips();
                }

                for (Player player : Bukkit.getOnlinePlayers()) {
                    // An expired Saint must lose their permissions right away, not on their next evaluation
                    if (PermissionUtils.reEvaluateMonthlySaints(player)) {
                        PermissionUtils.evaluatePlayerPermissions(player);
                    }
                }
                // Each server scans only its own dominions
                DominionLevelUtils.runPeriodicScan();
                CaveSpiderPoisonExtract.resetExtractionCounts();
            }
        }, 12000, 12000);

        // Run every minute - the automatic Avatar selection and inactivity checks (Survival server only)
        if (!isSmpServer()) {
            Bukkit.getScheduler().scheduleSyncRepeatingTask(this, AvatarUtils::runScheduledChecks, 1200, 1200);
            // Refreshes the mannequins in case the Avatars changed while this server was offline
            Bukkit.getScheduler().runTaskLater(this, AvatarUtils::refreshAvatarMannequins, 200);
        }
        Bukkit.getScheduler().runTaskLater(this, AvatarUtils::logStartupStatus, 200);
        // Run every 5 minutes - logs if this server's Avatars no longer match MySQL
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, AvatarUtils::verifyAgainstDatabase, 6000, 6000);

        // Check every 5 seconds to update Aranarthium effects, and to see if it is a new day
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, new Runnable() {
            @Override
            public void run() {
                AranarthUtils.applyArmourEffects();
                AranarthUtils.applySpawnBuffs();
                AranarthUtils.refreshMutes();
                AranarthUtils.refreshBans();
                AranarthUtils.refreshServerBoosts();
                AranarthUtils.refreshSentinels();
                AfkUtils.updateAfkLocations();
                AranarthUtils.updateTab();
                QuestUtils.checkAndPerformResets();
                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishPingUpdates();
                }
                if (Objects.nonNull(roleReactionListener)) {
                    roleReactionListener.pollReactions();
                }

                // Seasons functionality
                DateUtils dateUtils = new DateUtils();
                dateUtils.calculateServerDate();

                // Use the updated date to refresh all player inventories
                for (Player player : Bukkit.getOnlinePlayers()) {
                    CropUtils.refreshInventory(player.getInventory(), player.getWorld());
                    // Fallback if the player goes offline while vanished
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    if (!aranarthPlayer.isVanished() && player.isInvisible()
                            && !player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
                        player.setInvisible(false);
                    }
                }
            }
        }, 0, 100);

        // Particle trails for Scorched (nether boost) and Aquatic (water/rain/thunder boost) armor sets
        // (Fae's particles are the fairy dust in AranarthiumEffectsUtils; Fae keeps its biome sounds here)
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                Location loc = player.getLocation();
                World world = player.getWorld();
                if (AranarthUtils.isWearingArmorType(player, "scorched")
                        && world.getName().endsWith("_nether")) {
                    AranarthiumEffectsUtils.spawn(player, Particle.FLAME, loc, 3, 0.3, 0.15, 0.3, 0.02, null);
                    AranarthiumEffectsUtils.spawn(player, Particle.LAVA, loc, 1, 0.25, 0.1, 0.25, 0, null);
                    if (new Random().nextInt(20) == 0) {
                        int arVol = AranarthUtils.getPlayer(player.getUniqueId()).getAranarthiumSoundVolume();
                        if (arVol > 0) {
                            player.playSound(loc, Sound.BLOCK_FIRE_AMBIENT, 0.3f * (arVol / 100f), 1.0f);
                        }
                    }
                } else if (AranarthUtils.isWearingArmorType(player, "aquatic")) {
                    boolean isRaining = AranarthUtils.getWeather() == Weather.RAIN
                            || AranarthUtils.getWeather() == Weather.THUNDER;
                    if (isRaining || player.isInWater()) {
                        Location above = loc.clone().add(0, 0.3, 0);
                        AranarthiumEffectsUtils.spawn(player, Particle.DRIPPING_WATER, above, 5, 0.3, 0.2, 0.3, 0, null);
                        AranarthiumEffectsUtils.spawn(player, Particle.RAIN, above, 3, 0.3, 0.2, 0.3, 0, null);
                        if (new Random().nextInt(20) == 0) {
                            int arVol = AranarthUtils.getPlayer(player.getUniqueId()).getAranarthiumSoundVolume();
                            if (arVol > 0) {
                                player.playSound(loc, Sound.BLOCK_WATER_AMBIENT, 0.3f * (arVol / 100f), 1.0f);
                            }
                        }
                    }
                } else if (AranarthUtils.isWearingArmorType(player, "fae")) {
                    Biome biome = loc.getBlock().getBiome();
                    boolean inFaeBiome = DateUtils.isFaeBiome(biome) || DateUtils.isMushroomFieldsBiome(biome);
                    Boolean wasInFaeBiome = AranarthUtils.playerInFaeBiome.get(player.getUniqueId());

                    // Biome transition sounds
                    if (Objects.isNull(wasInFaeBiome) || wasInFaeBiome != inFaeBiome) {
                        AranarthUtils.playerInFaeBiome.put(player.getUniqueId(), inFaeBiome);
                        int arVol = AranarthUtils.getPlayer(player.getUniqueId()).getAranarthiumSoundVolume();
                        if (inFaeBiome) {
                            // Entered Fae biome - magical sound
                            if (arVol > 0) {
                                player.playSound(loc, Sound.ENTITY_ALLAY_AMBIENT_WITHOUT_ITEM, 0.9f * (arVol / 100f), 1.2f);
                            }
                        } else if (Objects.nonNull(wasInFaeBiome)) {
                            // Left Fae biome - dimming sound
                            if (arVol > 0) {
                                player.playSound(loc, Sound.ENTITY_ALLAY_AMBIENT_WITH_ITEM, 0.9f * (arVol / 100f), 0.6f);
                            }
                        }
                    }
                } else if (AranarthUtils.isWearingArmorType(player, "dwarven")) {
                    boolean underground = loc.getY() < 0;
                    Boolean wasUnderground = AranarthUtils.playerUnderground.get(player.getUniqueId());
                    if (Objects.isNull(wasUnderground) || wasUnderground != underground) {
                        AranarthUtils.playerUnderground.put(player.getUniqueId(), underground);
                        int arVol = AranarthUtils.getPlayer(player.getUniqueId()).getAranarthiumSoundVolume();
                        if (arVol > 0) {
                            if (underground) {
                                player.playSound(loc, Sound.BLOCK_DEEPSLATE_BREAK, 0.7f * (arVol / 100f), 1.0f);
                                new BukkitRunnable() {
                                    @Override
                                    public void run() {
                                        player.playSound(loc, Sound.BLOCK_DEEPSLATE_BREAK, 0.4f * (arVol / 100f), 0.9f);
                                    }
                                }.runTaskLater(this, 2L);
                                new BukkitRunnable() {
                                    @Override
                                    public void run() {
                                        player.playSound(loc, Sound.BLOCK_DEEPSLATE_BREAK, 0.2f * (arVol / 100f), 0.85f);
                                    }
                                }.runTaskLater(this, 5L);
                            } else if (Objects.nonNull(wasUnderground)) {
                                player.playSound(loc, Sound.BLOCK_GRASS_STEP, 0.6f * (arVol / 100f), 1.1f);
                                new BukkitRunnable() {
                                    @Override
                                    public void run() {
                                        player.playSound(loc, Sound.BLOCK_GRASS_STEP, 0.4f * (arVol / 100f), 1.0f);
                                    }
                                }.runTaskLater(this, 3L);
                                new BukkitRunnable() {
                                    @Override
                                    public void run() {
                                        player.playSound(loc, Sound.BLOCK_GRASS_STEP, 0.25f * (arVol / 100f), 1.2f);
                                    }
                                }.runTaskLater(this, 6L);
                            }
                        }
                    }
                }
            }
        }, 0, 3);

        // Increased XP orb pickup range for Soulbound Aranarthium
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, AranarthUtils::applySoulboundXpMagnet, 0, 2);
        // Tracks Echo Aranarthium wearers
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, EchoArmourUtils::refreshWearers, 0, 10);
        // Tracks Aquatic Aranarthium wearers and shows their Bleeding tide marks
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, AquaticArmorUtils::refreshWearers, 0, 10);
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, AquaticArmorUtils::tickMarks, 0, 4);
        // Tracks Ardent Aranarthium wearers, whose Shrapnel ticks on its own task while in use
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, ArdentArmorUtils::refreshWearers, 0, 10);
        // Tracks Dwarven Aranarthium wearers, whose Heat-forged window ticks on its own task while active
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, DwarvenArmorUtils::refreshWearers, 0, 10);
        // Tracks Elven Aranarthium wearers, whose Vaulting lance ticks on its own task while armed
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, ElvenArmorUtils::refreshWearers, 0, 10);
        // Tracks Fae Aranarthium wearers and checks who has stood still long enough for the Fairy ring
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, FaeArmorUtils::refreshWearers, 0, 10);
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, FaeArmorUtils::tickFairyRings, 1, 10);
        // Tracks Scorched Aranarthium wearers, whose Combustion boosts are checked as abilities are cast
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, ScorchedArmorUtils::refreshWearers, 0, 10);
        // Tracks Soulbound Aranarthium wearers, whose Spiritual boosts and Soul-mended repairs are checked as they happen
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, SoulboundArmorUtils::refreshWearers, 0, 10);
        // Particle-based Aranarthium armour animations (texture animations and glow live in the resource pack shader)
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, AranarthiumEffectsUtils::tick, 0, AranarthiumEffectsUtils.PERIOD_TICKS);

        // Flower trail for Fae Aranarthium in Fae biomes - random 1-10 tick interval, only when moving
        scheduleFaeFlowerTrail();

        // Periodically broadcast world time from the Survival server so the SMP server
        // stays in lockstep even after restarts. Runs every 5 minutes (6000 ticks).
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, () -> {
            if (!AranarthCore.isSmpServer() && NetworkManager.isActive()) {
                World timeWorld = Bukkit.getWorld("world");
                if (Objects.nonNull(timeWorld)) {
                    NetworkManager.getInstance().publishSyncTime(timeWorld.getTime(), false);
                }
            }
        }, 6000, 6000);

        // Purge expired interactive chat snapshots every 10 minutes
        long tenMinutes = 20L * 60 * 10;
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, InteractiveChatManager::purgeExpired, tenMinutes, tenMinutes);

        // Remind players every hour if their chat is toggled off
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, new Runnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    if (aranarthPlayer.isTogglingChat()) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.chat_muted_toggle")));
                    }
                }
            }
        }, 72000, 72000);

        // Dynamic market pricing - adjust server shop sell prices hourly
        long oneHour = 20L * 60 * 60;
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, () -> MarketUtils.runPriceTick(this), oneHour, oneHour);

        // Pull drops harvested with Magnetism
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, new Runnable() {
            @Override
            public void run() {
                EssenceMagnetismBlockBreak.tickMagnetismPull();
            }
        }, 2L, 2L);

        // Autoclaim chunk particles - show colored dust on surface blocks of nearby chunks while autoclaim is active
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                if (Objects.isNull(aranarthPlayer) || (!aranarthPlayer.isAutoClaimEnabled() && Objects.isNull(aranarthPlayer.getAutoClaimRegion()))) {
                    continue;
                }
                String autoClaimRegion = aranarthPlayer.getAutoClaimRegion();
                String worldName = player.getWorld().getName();
                if (!worldName.startsWith("world") && !worldName.startsWith("smp")) {
                    continue;
                }

                Dominion playerDominion = DominionUtils.getPlayerDominion(player.getUniqueId());
                Chunk playerChunk = player.getLocation().getChunk();
                World world = player.getWorld();

                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        Chunk chunk = world.getChunkAt(playerChunk.getX() + dx, playerChunk.getZ() + dz);
                        Dominion chunkDominion = DominionUtils.getDominionOfChunk(chunk);

                        Color particleColor;
                        if (Objects.nonNull(autoClaimRegion)) {
                            // Region auto-claim only works within the player's own Dominion
                            if (Objects.isNull(chunkDominion) || Objects.isNull(playerDominion) || !chunkDominion.isSameDominion(playerDominion)) {
                                continue;
                            }
                            String chunkRegion = chunkDominion.getRegionChunkNames().get(DominionUtils.getChunkKey(chunk));
                            if (Objects.isNull(chunkRegion)) {
                                // Not in a region yet - white
                                particleColor = Color.WHITE;
                            } else if (chunkRegion.equals(autoClaimRegion)) {
                                // Already in this region - lime green
                                particleColor = Color.LIME;
                            } else {
                                // Part of a different region - orange
                                particleColor = Color.ORANGE;
                            }
                        } else if (Objects.isNull(chunkDominion)) {
                            // Unclaimed - white
                            particleColor = Color.WHITE;
                        } else if (Objects.nonNull(playerDominion) && chunkDominion.isSameDominion(playerDominion)) {
                            // Own dominion - lime green
                            particleColor = Color.LIME;
                        } else if (Objects.nonNull(playerDominion) && playerDominion.isAllied(chunkDominion)) {
                            // Ally - purple
                            particleColor = Color.PURPLE;
                        } else if (Objects.nonNull(playerDominion) && playerDominion.isTruced(chunkDominion)) {
                            // Truce - pink
                            particleColor = Color.fromRGB(255, 105, 180);
                        } else if (Objects.nonNull(playerDominion) && playerDominion.isEnemied(chunkDominion)) {
                            // Enemy - red
                            particleColor = Color.RED;
                        } else {
                            // Neutral (unrelated dominion) - orange
                            particleColor = Color.ORANGE;
                        }

                        Particle.DustOptions dust = new Particle.DustOptions(particleColor, 1.2f);
                        int baseX = chunk.getX() * 16;
                        int baseZ = chunk.getZ() * 16;

                        for (int x = 2; x < 16; x += 4) {
                            for (int z = 2; z < 16; z += 4) {
                                int bx = baseX + x;
                                int bz = baseZ + z;
                                int by = world.getHighestBlockYAt(bx, bz, HeightMap.MOTION_BLOCKING_NO_LEAVES);
                                player.spawnParticle(Particle.DUST, bx + 0.5, by + 1.25, bz + 0.5, 1, 0, 0, 0, 0, dust);
                            }
                        }
                    }
                }
            }
        }, 10L, 10L);

        // Waterfall mist - landing spots are scanned asynchronously and cached per chunk
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, WaterfallUtils::refreshCache, 20L, 20L);
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, WaterfallUtils::spawnParticles, 2L, 2L);

        // Low health heartbeat sound - interval speeds up as health drops
        Map<UUID, Integer> lowHealthCounters = new HashMap<>();
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, () -> {
            double threshold = 6.0; // 3 hearts
            for (Player player : Bukkit.getOnlinePlayers()) {
                UUID uuid = player.getUniqueId();
                if (player.isDead() || player.getHealth() > threshold) {
                    lowHealthCounters.remove(uuid);
                    continue;
                }
                AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
                if (Objects.isNull(ap)) {
                    continue;
                }
                int volSetting = ap.getLowHealthSoundVolume();
                if (volSetting <= 0) {
                    lowHealthCounters.remove(uuid);
                    continue;
                }
                int remaining = lowHealthCounters.getOrDefault(uuid, 0) - 1;
                if (remaining <= 0) {
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, volSetting / 100f, 1.0f);
                    // Interval scales linearly: 26 ticks at threshold, 8 ticks at 0 HP
                    int interval = (int) (8 + 18 * (player.getHealth() / threshold));
                    lowHealthCounters.put(uuid, interval);
                } else {
                    lowHealthCounters.put(uuid, remaining);
                }
            }
        }, 1L, 1L);

        // Manage Tremorsense passive glow block (runs every 4 ticks)
        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, () -> Tremorsense.managePassiveGlow(Bukkit.getServer()), 0L, 4L);
    }

    /**
     * Initializes necessary Utilities functionality needed on server startup.
     */
    private void initializeUtils() {
        boolean db = DatabaseManager.isActive();

        if (db) {
            PersistenceUtils.loadServerDateFromDatabase();
        } else {
            PersistenceUtils.loadServerDate();
        }
        if (db) {
            PersistenceUtils.loadHomepadsFromDatabase();
        } else {
            PersistenceUtils.loadHomepads();
        }
        if (db) {
            PersistenceUtils.loadAranarthPlayersFromDatabase();
        } else {
            PersistenceUtils.loadAranarthPlayers();
        }
        PersistenceUtils.loadOriginalPlayers();
        if (db) {
            PersistenceUtils.loadShopsFromDatabase();
            PersistenceUtils.loadServerShopsFromDatabase();
        } else {
            PersistenceUtils.loadShops();
        }
        if (db) {
            PersistenceUtils.loadMarketDynamicsFromDatabase();
            PersistenceUtils.loadTradeMarketDataFromDatabase();
        }
        ShopUtils.initializeAllHolograms();
        if (db) {
            PersistenceUtils.loadLockedContainersFromDatabase();
        } else {
            PersistenceUtils.loadLockedContainers();
        }
        // Dominions must load before permissions, outposts, and defenders
        if (db) {
            PersistenceUtils.loadDominionsFromDatabase();
        } else {
            PersistenceUtils.loadDominions();
        }
        if (db) {
            PersistenceUtils.loadDominionPermissionsFromDatabase();
        } else {
            PersistenceUtils.loadDominionPermissions();
        }
        if (db) {
            PersistenceUtils.loadDominionPlayerPermissionsFromDatabase();
        } else {
            PersistenceUtils.loadDominionPlayerPermissions();
        }
        if (db) {
            PersistenceUtils.loadDominionRegionsFromDatabase();
        } else {
            PersistenceUtils.loadDominionRegions();
        }
        if (db) {
            PersistenceUtils.loadOutpostsFromDatabase();
        } else {
            PersistenceUtils.loadOutposts();
        }
        if (db) {
            PersistenceUtils.loadDefendersFromDatabase();
        } else {
            PersistenceUtils.loadDefenders();
        }
        if (db) {
            PersistenceUtils.loadWarpsFromDatabase();
        } else {
            PersistenceUtils.loadWarps();
        }
        if (db) {
            PersistenceUtils.loadPunishmentsFromDatabase();
        } else {
            PersistenceUtils.loadPunishments();
        }
        if (db) {
            PersistenceUtils.loadAvatarsFromDatabase();
        } else {
            PersistenceUtils.loadAvatars();
        }
        if (db) {
            PersistenceUtils.loadBoostsFromDatabase();
        } else {
            PersistenceUtils.loadBoosts();
        }
        if (db) {
            PersistenceUtils.loadCompressibleFromDatabase();
        } else {
            PersistenceUtils.loadCompressible();
        }
        // Shop locations are loaded on both servers so the /shop GUI and cross-server
        // teleport work from SMP. The island counter and collaborators are only needed
        // on Survival where islands are actually created and managed.
        if (db) {
            PersistenceUtils.loadShopLocationsFromDatabase();
        } else {
            PersistenceUtils.loadShopLocations();
        }
        if (!isSmpServer()) {
            PersistenceUtils.loadShopIslandCounter();
            if (db) {
                PersistenceUtils.loadShopCollaboratorsFromDatabase();
            } else {
                PersistenceUtils.loadShopCollaborators();
            }
        }
        // Creative plots are loaded on both servers so /plot list and /plot home work from the SMP
        if (db) {
            PersistenceUtils.loadCreativePlotsFromDatabase();
        } else {
            PersistenceUtils.loadCreativePlots();
        }
        // Sentinels and toggles must load after aranarth players
        if (db) {
            PersistenceUtils.loadSentinelsFromDatabase();
        } else {
            PersistenceUtils.loadSentinels();
        }
        if (db) {
            PersistenceUtils.loadVotesFromDatabase();
        } else {
            PersistenceUtils.loadVotes();
            PersistenceUtils.loadVoteKeys();
            PersistenceUtils.loadRareKeys();
            PersistenceUtils.loadEpicKeys();
            PersistenceUtils.loadGodlyKeys();
        }
        if (db) {
            PersistenceUtils.loadToggledFeaturesFromDatabase();
        } else {
            PersistenceUtils.loadToggledFeatures();
        }
        if (db) {
            PersistenceUtils.loadKillDeathCountFromDatabase();
        } else {
            PersistenceUtils.loadKillDeathCount();
        }
        if (db) {
            PersistenceUtils.loadChatGameGuessesFromDatabase();
        } else {
            PersistenceUtils.loadChatGameGuesses();
        }
        if (db) {
            PersistenceUtils.loadQuestStateFromDatabase();
        } else {
            PersistenceUtils.loadQuestState();
        }
        QuestUtils.initialize(this);
        BrewRecipeUtils.initialize(this);
        RelicUtils.initialize(this);
        RelicTwinUtils.initialize(this);
        KnivesRelicUtils.initialize(this);
        GliderRelicUtils.initialize(this);
        GauntletRelicUtils.initialize(this);
        RelicPairSwingUtils.initialize(this);
        HookSwordsRelicUtils.initialize(this);
        MaskRelicUtils.initialize(this);
        MobHeadUtils.initialize(this);
        HeadsDatabaseManager.initialize(this);
        CouponUtils.initialize(getDataFolder());
        // Load shared quest reset timestamps from DB so both servers stay synchronized
        if (db) {
            try {
                String lastDaily = DatabaseManager.getInstance().loadTempData("quest:lastDailyReset");
                if (Objects.nonNull(lastDaily)) {
                    QuestUtils.setLastDailyReset(Long.parseLong(lastDaily));
                }
                String lastWeekly = DatabaseManager.getInstance().loadTempData("quest:lastWeeklyReset");
                if (Objects.nonNull(lastWeekly)) {
                    QuestUtils.setLastWeeklyReset(Long.parseLong(lastWeekly));
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to load quest reset timestamps: " + e.getMessage());
            }
        }
        if (db) {
            PersistenceUtils.loadQuestProgressFromDatabase();
        } else {
            PersistenceUtils.loadQuestProgress();
        }
        if (db) {
            PersistenceUtils.loadLoginStreaksFromDatabase();
        } else {
            PersistenceUtils.loadLoginStreaks();
        }
        if (db) {
            PersistenceUtils.loadGatesFromDatabase();
        } else {
            PersistenceUtils.loadGates();
        }
        if (db) {
            PersistenceUtils.loadMountsFromDatabase();
        } else {
            PersistenceUtils.loadMounts();
        }
        if (db) {
            PersistenceUtils.loadMailFromDatabase();
        } else {
            PersistenceUtils.loadMail();
        }
        DefenderUtils.startRegenTask();
        DefenderUtils.startBoundaryTask();
        DefenderUtils.startTargetingTask();
        DefenderUtils.startFollowTask();
        DefenderUtils.startGuardTask();
        DefenderUtils.startBlazeBreezeFiringTask();
        DefenderUtils.startElderGuardianMiningFatigueTask();
        // Only Survival runs the game; its broadcast is relayed to SMP via BroadcastRelayListener.
        if (!isSmpServer()) {
            ChatGameUtils.initialize(this);
        }
    }

    /**
     * Initializes all AranarthCore events.
     */
    private void initializeEvents() {
        // Listeners that must run early
        new CropInfoEventListener(this);
        new QuestEventListener(this);
        new JobEventListener(this);
        new WorldEventManager(this);

        // General listeners
        new BlockBreakEventListener(this);
        new BlockPlaceEventListener(this);
        new InventoryClickEventListener(this);
        new InventoryCloseEventListener(this);
        new InventoryOpenEventListener(this);
        new PlayerInteractEventListener(this);
        new PlayerInteractEntityEventListener(this);
        new PlayerArmSwingEventListener(this);
        new PlayerShearEntityEventListener(this);
        new PlayerMoveEventListener(this);
        new ElvenDoubleJumpListener(this);
        new EntityChangeBlockEventListener(this);
        new EntityPickupItemEventListener(this);
        new CreatureSpawnEventListener(this);
        new BlockGrowEventListener(this);
        new BlockFadeEventListener(this);
        new PlayerItemConsumeEventListener(this);
        new EntitySpawnEventListener(this);
        new EntityDamageByEntityEventListener(this);
        new EntityDamageEventListener(this);
        new EntityTargetEventListener(this);
        new EntityDeathEventListener(this);
        new EntityShootBowEventListener(this);
        new PlayerElytraBoostEventListener(this);
        new BlockFormEventListener(this);
        new BlockPhysicsEventListener(this);
        new BlockFromToEventListener(this);
        new ProjectileHitEventListener(this);
        new GenericGameEventListener(this);
        new ProjectileLaunchEventListener(this);
        new PlayerCommandPreprocessEventListener(this);
        new EntityBreedEventListener(this);
        new EntityTameEventListener(this);
        new PlayerDropItemEventListener(this);
        new PlayerItemDamageEventListener(this);
        new PlayerItemHeldEventListener(this);
        new ItemSpawnEventListener(this);
        new EntityRemoveEventListener(this);
        new RaidFinishEventListener(this);
        new PlayerSwapHandItemsEventListener(this);
        new LootGenerateEventListener(this);
        new WrenchEnchantListener(this);
        new EnchanterLockoutListener(this);
        new OverLeveledAnvilListener(this);
        new EssenceImbueListener(this);
        new EnchantingListener(this);

        // Multi-event listeners for single purpose
        new InvisibleItemFrameListener(this);
        new ExplosionListener(this);
        new SoilTrampleListener(this);
        new CraftingOverridesListener(this);
        new CustomItemStationListener(this);
        new CustomTreeListener(this);
        new FruitListener(this);
        new CropListener(this);
        new PotionConsumeListener(this);
        new WaterbendingBottleRefillListener(this);
        new PlayerRespawnEventListener(this);
        new PlayerGameModeChangeEventListener(this);
        new CreativeInventorySwapListener(this);
        new DominionProtectionListener(this);
        new EnemyProximityListener(this);
        new SpawnProtectionListener(this);
        new ShopProtectionListener(this);
        new PlotProtectionListener(this);
        new CreativeItemListener(this);
        new PortalEventListener(this);
        new ArenaProtection(this);
        new FireProtectionListener(this);
        new SleepSkipListener(this);
        new AfkActivityListener(this);
        new BoostEffectsListener(this);
        new McMMOListener(this);
        new LeafDropsListener(this);
        new ForageListener(this);
        new AranarthCoreBendingListener(this);
        new MountStatsListener(this);
        new SitListener(this);
        new SparListener(this);
        new MountListener(this);
        new PotionAlchemyExpListener(this);
        new TamedPetStealPreventListener(this);
        new RootingArrowMovePrevent(this);
        new GateListener(this);
        new SmpVisitorListener(this);
        // Single-purpose and single-event event listeners
        new PlayerCommandSendEventListener(this);
        new PlayerServerJoinListener(this);
        new PlayerServerQuitListener(this);
        new TransferLockListener(this);
        new ChatGameListener(this);
        new PlayerChatListener(this);
        new BroadcastRelayListener(this);
        discordChatListener = new DiscordChatListener(this);
        new MobDestroyDoorListener(this);
        new PlayerTeleportBetweenWorldsListener(this);
        new DefenderFollowTeleportListener(this);
        new ExpGainPreventListener(this);
        new RainbowExpBoostListener(this);
        new VillagerCamelDismountListener(this);
        new PotionEffectListener(this);
        new InvisibilityListener(this);
        new InvisibleArmorManager(this);
        new BrewingListener(this);
        new BrewRecipeUnlockListener(this);
        new BrewRecipeAutoUnlockListener(this);
        new BrewAlchemyXpListener(this);
        new ShopCreateListener(this);
        new ShopHologramChunkListener(this);
        new WeatherChangeListener(this);
        new LeavesPreventBurnListener(this);
        new SnowballHitListener(this);
        new PhantomSpawnPreventListener(this);
        new ArmorStandSwitchListener(this);
        new AnimalBreedingListener(this);
        // Only register Votifier on one server. If VotifierPlus is installed on both servers
        // the external voting site would trigger the event on both, doubling vote rewards and
        // announcements. Survival is the single authority; it relays announcements to SMP via
        // NetworkManager.publishBroadcast / publishSoundAll in VotifierListener.
        if (!isSmpServer() && Bukkit.getPluginManager().isPluginEnabled("VotifierPlus")) {
            new VotifierListener(this);
        }
        new ArmorStandInteractListener(this);
        new PlayerFishEventListener(this);
        new InvseeListener(this);
        new NetworkPlayerTabCompleteListener(this);
        new BukkitRunnable() {
            @Override
            public void run() {
                roleReactionListener = new RoleReactionListener();
                roleReactionListener.initReactions();
            }
        }.runTaskLater(AranarthCore.getInstance(), 1);
    }

    /**
     * Initializes all AranarthCore recipes.
     */
    private void initializeRecipes() {
        new RecipeWrench(this);
        new RecipeHomePad(this);
        new RecipeChorusDiamond(this);
        new RecipeAmethystUncraft(this);
        new RecipeProduce(this);
        new RecipeFruitSapling(this);
        new RecipeRoastedAcorn(this);
        new RecipeDeepslateA(this);
        new RecipeDeepslateB(this);
        new RecipeHorseArmorIron(this);
        new RecipeHorseArmorGolden(this);
        new RecipeHorseArmorDiamond(this);
        new RecipeCharcoalToCoal(this);
        new RecipeBell(this);
        new RecipeGlowInkSac(this);
        new RecipeChainmailHelmetA(this);
        new RecipeChainmailHelmetB(this);
        new RecipeChainmailChestplate(this);
        new RecipeChainmailLeggings(this);
        new RecipeChainmailBootsA(this);
        new RecipeChainmailBootsB(this);
        new RecipeCobweb(this);
        new RecipeWoolUncraft(this);
        new RecipeCalcite(this);
        new RecipeDripstone(this);
        new RecipeSugarcaneBlockCraft(this);
        new RecipeSugarcaneBlockUncraft(this);
        new RecipeQuartzBlockUncraft(this);
        new RecipeBambooBlockUncraft(this);
        new RecipeBambooPlanks(this);
        new RecipeGildedBlackstone(this);
        new RecipeRootedDirt(this);
        new RecipeTuffA(this);
        new RecipeTuffB(this);
        new RecipeDiamondOre(this);
        new RecipeInvisibleItemFrame(this);
        new RecipeHoneyGlazedHam(this);
        new RecipeQuiver(this);
        new RecipeMushroomBlockBrown(this);
        new RecipeMushroomBlockBrownUncraft(this);
        new RecipeMushroomBlockRed(this);
        new RecipeMushroomBlockRedUncraft(this);
        new RecipeMushroomStem(this);
        new RecipeGlowstoneUncraft(this);
        new RecipeStick(this);
        new RecipeMossBlock(this);
        new RecipeMossCarpet(this);
        new RecipeBlackDye(this);
        new RecipePaleMossBlock(this);
        new RecipePaleMossCarpet(this);
        new RecipeHoneycombBlockUncraft(this);
        new RecipeHoneyBlockSugar(this);
        new RecipeBeeNest(this);
        new RecipeCopperExposed(this);
        new RecipeCopperWeathered(this);
        new RecipeCopperOxidized(this);
        new RecipeAranarthiumIngot(this);
        new RecipeAquaticAranarthium(this);
        new RecipeDwarvenAranarthium(this);
        new RecipeElvenAranarthium(this);
        new RecipeScorchedAranarthium(this);
        new RecipeArdentAranarthium(this);
        new RecipeSoulboundAranarthium(this);
        new RecipeEchoAranarthium(this);
        new RecipeEssences(this);
        new RecipeFaeAranarthium(this);
        new RecipeGodApple(this);
        new RecipeGreenDye(this);
        new RecipeGunpowder(this);
        new RecipeMushroomStew(this);
        new RecipeSawmill(this);
        new RecipeWoodToLog(this);
    }

    /**
     * Initializes the AranarthCore command and tab completion.
     */
    private void initializeCommands() {
        getCommand("ac").setExecutor(new CommandAC());
        getCommand("ac").setTabCompleter(new CommandACCompleter());
        getCommand("afk").setExecutor(new CommandAfk());
        getCommand("anvil").setExecutor(new CommandAnvil());
        getCommand("aranarth").setExecutor(new CommandAranarth());
        getCommand("aranarth").setTabCompleter(new CommandAranarthCompleter());
        getCommand("arena").setExecutor(new CommandArena());
        getCommand("avatar").setExecutor(new CommandAvatar());
        getCommand("avatar").setTabCompleter(new CommandAvatarCompleter());
        getCommand("back").setExecutor(new CommandBack());
        getCommand("balance").setExecutor(new CommandBalance());
        getCommand("balance").setTabCompleter(new CommandBalanceCompleter());
        getCommand("balancetop").setExecutor(new CommandBalanceTop());
        getCommand("blacklist").setExecutor(new CommandBlacklist());
        getCommand("blacklist").setTabCompleter(new CommandBlacklistCompleter());
        getCommand("boosts").setExecutor(new CommandBoosts());
        getCommand("boosts").setTabCompleter(new CommandBoostsCompleter());
        getCommand("cartography").setExecutor(new CommandCartography());
        getCommand("colors").setExecutor(new CommandColors());
        getCommand("compressor").setExecutor(new CommandCompressor());
        getCommand("condense").setExecutor(new CommandCondense());
        getCommand("craft").setExecutor(new CommandCraft());
        getCommand("countdown").setExecutor(new CommandCountdown());
        getCommand("countdown").setTabCompleter(new CommandCountdownCompleter());
        getCommand("creative").setExecutor(new CommandCreative());
        getCommand("creative").setTabCompleter(new CommandCreativeCompleter());
        getCommand("treetest").setExecutor(new CommandTreeTest());
        getCommand("date").setExecutor(new CommandDate());
        getCommand("deaths").setExecutor(new CommandDeaths());
        getCommand("deaths").setTabCompleter(new CommandDeathsCompleter());
        getCommand("delhome").setExecutor(new CommandDelhome());
        getCommand("delhome").setTabCompleter(new CommandDelhomeCompleter());
        getCommand("dominion").setExecutor(new CommandDominion());
        getCommand("dominion").setTabCompleter(new CommandDominionCompleter());
        getCommand("enchant").setExecutor(new CommandEnchant());
        getCommand("enchant").setTabCompleter(new CommandEnchantCompleter());
        getCommand("enderchest").setExecutor(new CommandEnderchest());
        getCommand("fletching").setExecutor(new CommandFletching());
        getCommand("grindstone").setExecutor(new CommandGrindstone());
        getCommand("hat").setExecutor(new CommandHat());
        getCommand("heads").setExecutor(new CommandHeads());
        getCommand("heads").setTabCompleter(new CommandHeadsCompleter());
        getCommand("home").setExecutor(new CommandHome());
        getCommand("home").setTabCompleter(new CommandHomeCompleter());
        getCommand("homepad").setExecutor(new CommandHomePad());
        getCommand("homepad").setTabCompleter(new CommandHomePadCompleter());
        getCommand("info").setExecutor(new CommandInfo());
        getCommand("info").setTabCompleter(new CommandInfoCompleter());
        getCommand("itemname").setExecutor(new CommandItemName());
        getCommand("itemname").setTabCompleter(new CommandItemNameCompleter());
        getCommand("itemupgrade").setExecutor(new CommandItemUpgrade());
        getCommand("claim").setExecutor(new CommandClaim());
        getCommand("kills").setExecutor(new CommandKills());
        getCommand("kills").setTabCompleter(new CommandKillsCompleter());
        getCommand("language").setExecutor(new CommandLanguage());
        getCommand("language").setTabCompleter(new CommandLanguageCompleter());
        getCommand("lock").setExecutor(new CommandLock());
        getCommand("loom").setExecutor(new CommandLoom());
        getCommand("message").setExecutor(new CommandMessage());
        getCommand("message").setTabCompleter(new CommandMessageCompleter());
        getCommand("motd").setExecutor(new CommandMotd());
        getCommand("nickname").setExecutor(new CommandNickname());
        getCommand("nickname").setTabCompleter(new CommandNicknameCompleter());
        getCommand("particles").setExecutor(new CommandParticles());
        getCommand("particles").setTabCompleter(new CommandParticlesCompleter());
        getCommand("pay").setExecutor(new CommandPay());
        getCommand("pay").setTabCompleter(new CommandPayCompleter());
        getCommand("pettransfer").setExecutor(new CommandPetTransfer());
        getCommand("pettransfer").setTabCompleter(new CommandPetTransferCompleter());
        getCommand("plot").setExecutor(new CommandPlot());
        getCommand("plot").setTabCompleter(new CommandPlotCompleter());
        getCommand("ping").setExecutor(new CommandPing());
        getCommand("ping").setTabCompleter(new CommandPingCompleter());
        getCommand("potions").setExecutor(new CommandPotions());
        getCommand("potions").setTabCompleter(new CommandPotionsCompleter());
        getCommand("prefix").setExecutor(new CommandPrefix());
        getCommand("prefix").setTabCompleter(new CommandPrefixCompleter());
        getCommand("pronouns").setExecutor(new CommandPronouns());
        getCommand("pronouns").setTabCompleter(new CommandPronounsCompleter());
        getCommand("randomizer").setExecutor(new CommandRandomizer());
        getCommand("randomizer").setTabCompleter(new CommandRandomizerCompleter());
        getCommand("ranks").setExecutor(new CommandRanks());
        getCommand("rankup").setExecutor(new CommandRankup());
        getCommand("relic").setExecutor(new CommandRelic());
        getCommand("relic").setTabCompleter(new CommandRelicCompleter());
        getCommand("jobs").setExecutor(new CommandJobs());
        getCommand("jobs").setTabCompleter(new CommandJobsCompleter());
        getCommand("reply").setExecutor(new CommandReply());
        getCommand("resource").setExecutor(new CommandResource());
        getCommand("rules").setExecutor(new CommandRules());
        getCommand("seen").setExecutor(new CommandSeen());
        getCommand("seen").setTabCompleter(new CommandSeenCompleter());
        getCommand("sethome").setExecutor(new CommandSethome());
        getCommand("sethome").setTabCompleter(new CommandSethomeCompleter());
        getCommand("shop").setExecutor(new CommandShop());
        getCommand("shop").setTabCompleter(new CommandShopCompleter());
        getCommand("smithing").setExecutor(new CommandSmithing());
        getCommand("smp").setExecutor(new CommandSMP());
        getCommand("smpcreative").setExecutor(new CommandSmpCreative());
        getCommand("sounds").setExecutor(new CommandSounds());
        getCommand("spawn").setExecutor(new CommandSpawn());
        getCommand("stonecutter").setExecutor(new CommandStonecutter());
        getCommand("sawmill").setExecutor(new CommandSawmill());
        getCommand("store").setExecutor(new CommandStore());
        getCommand("survival").setExecutor(new CommandSurvival());
        getCommand("tables").setExecutor(new CommandTables());
        getCommand("teleport").setExecutor(new CommandTeleport());
        getCommand("teleport").setTabCompleter(new CommandTeleportCompleter());
        getCommand("ichat").setExecutor(new CommandInteractiveChat());
        getCommand("toggle").setExecutor(new CommandToggle());
        getCommand("trees").setExecutor(new CommandTrees());
        getCommand("trees").setTabCompleter(new CommandTreesCompleter());
        // Carries on growing wild plants where it stopped, once every world has loaded
        Bukkit.getScheduler().runTaskLater(this, WildGrowth::resumeAll, 20L * 30);
        getCommand("toggle").setTabCompleter(new CommandToggleCompleter());
        getCommand("topdeaths").setExecutor(new CommandTopDeaths());
        getCommand("topkills").setExecutor(new CommandTopKills());
        getCommand("topguesses").setExecutor(new CommandTopGuesses());
        getCommand("tpaccept").setExecutor(new CommandTpAccept());
        getCommand("tpdeny").setExecutor(new CommandTpDeny());
        getCommand("tphere").setExecutor(new CommandTpHere());
        getCommand("trade").setExecutor(new CommandTrade());
        getCommand("trade").setTabCompleter(new CommandTradeCompleter());
        getCommand("marketvalue").setExecutor(new CommandMarketValue());
        getCommand("marketvalue").setTabCompleter(new CommandMarketValueCompleter());
        getCommand("trash").setExecutor(new CommandTrash());
        getCommand("trust").setExecutor(new CommandTrust());
        getCommand("trust").setTabCompleter(new CommandTrustCompleter());
        getCommand("unlock").setExecutor(new CommandUnlock());
        getCommand("untrust").setExecutor(new CommandUntrust());
        getCommand("untrust").setTabCompleter(new CommandUntrustCompleter());
        getCommand("vote").setExecutor(new CommandVote());
        getCommand("votetop").setExecutor(new CommandVoteTop());
        getCommand("votetop").setTabCompleter(new CommandVoteTopCompleter());
        getCommand("voteshop").setExecutor(new CommandVoteShop());
        getCommand("vptransfer").setExecutor(new CommandVpTransfer());
        getCommand("vptransfer").setTabCompleter(new CommandVpTransferCompleter());
        getCommand("voicechat").setExecutor(new CommandVoiceChat());
        getCommand("voicechat").setTabCompleter(new CommandVoiceChatCompleter());
        getCommand("warp").setExecutor(new CommandWarp());
        getCommand("warp").setTabCompleter(new CommandWarpCompleter());
        getCommand("quests").setExecutor(new CommandQuests());
        getCommand("reaper").setExecutor(new CommandReaper());
        getCommand("streak").setExecutor(new CommandStreak());
        getCommand("mount").setExecutor(new CommandMount());
        getCommand("mount").setTabCompleter(new CommandMountCompleter());
        getCommand("sit").setExecutor(new CommandSit());
        getCommand("sit").setTabCompleter(new CommandSitCompleter());
        getCommand("mctop").setExecutor(new CommandMctop());
        getCommand("mctop").setTabCompleter(new CommandMctopCompleter());
        getCommand("mcstats").setExecutor(new CommandMcstats());
        getCommand("mcstats").setTabCompleter(new CommandMcstatsCompleter());
        getCommand("enchanting").setExecutor(new CommandEnchanting());
        getCommand("enchanting").setTabCompleter(new CommandEnchantingCompleter());
        getCommand("mail").setExecutor(new CommandMail());
        getCommand("mail").setTabCompleter(new CommandMailCompleter());
        getCommand("map").setExecutor(new CommandMap());
        getCommand("smpmap").setExecutor(new CommandSmpMap());
        getCommand("brewbook").setExecutor(new CommandBrewBook());
        getCommand("brewbook").setTabCompleter(new CommandBrewBookCompleter());
        getCommand("recipe").setExecutor(new CommandRecipe());
        getCommand("recipe").setTabCompleter(new CommandRecipe());
    }

    /**
     * Loads or creates the Creative plots world.
     */
    private void loadCreativePlotsWorld() {
        PlotUtils.loadPattern();
        if (Objects.nonNull(Bukkit.getWorld(PlotUtils.WORLD_NAME))) {
            return;
        }
        File worldFolder = PlotUtils.getWorldFolder(PlotUtils.WORLD_NAME);
        boolean isNewWorld = Objects.isNull(worldFolder);
        if (!isNewWorld && !new File(worldFolder, PlotUtils.MARKER_FILE).exists()) {
            AranarthCore.getInstance().getLogger().severe("[Plots] The \"" + PlotUtils.WORLD_NAME + "\" folder is the SMP creative world."
                    + " It was NOT loaded to protect it. Move it to the SMP server and restart to generate the plots world");
            return;
        }

        WorldCreator wc = new WorldCreator(PlotUtils.WORLD_NAME);
        wc.environment(World.Environment.NORMAL);
        wc.generator(new PlotChunkGenerator());
        World world = wc.createWorld();
        if (Objects.isNull(world)) {
            return;
        }
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setGameRule(GameRules.LOCATOR_BAR, false);
        world.setSpawnLocation(PlotUtils.getSpawnLocation(world));

        if (isNewWorld) {
            try {
                File marker = new File(PlotUtils.getWorldFolder(PlotUtils.WORLD_NAME), PlotUtils.MARKER_FILE);
                if (!marker.createNewFile()) {
                    AranarthCore.getInstance().getLogger().warning("[Plots] Could not create the plots world marker file");
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("[Plots] Could not create the plots world marker file: " + e.getMessage());
            }
            // The border is fitted to whole rings of plots, as close to the configured size as possible
            int borderSize = getConfig().getInt("creative-plots.border-size", 2500); // Expandable via /creative expand <amount>
            PlotUtils.setRings(world, PlotUtils.getRingsForBorderSize(borderSize));
        }
    }

    /**
     * Loads the SMP creative world.
     */
    private void loadCreativeSmpWorld() {
        if (Objects.nonNull(Bukkit.getWorld(PlotUtils.WORLD_NAME))) {
            return;
        }
        File worldFolder = PlotUtils.getWorldFolder(PlotUtils.WORLD_NAME);
        if (Objects.isNull(worldFolder) || !new File(worldFolder, "region").isDirectory()) {
            AranarthCore.getInstance().getLogger().info("[Plots] No \"" + PlotUtils.WORLD_NAME + "\" world folder found - skipping");
            return;
        }
        WorldCreator wc = new WorldCreator(PlotUtils.WORLD_NAME);
        wc.environment(World.Environment.NORMAL);
        wc.type(WorldType.FLAT);
        World world = wc.createWorld();
        if (Objects.nonNull(world)) {
            world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
            world.setGameRule(GameRules.LOCATOR_BAR, false);
        }
    }

    /**
     * Initializes the AranarthCore worlds.
     */
    private void initializeWorlds() {
        if (isSmpServer()) {
            // SMP server: only load its three worlds; all other worlds live on the survival server.
            // The SMP server uses the default Minecraft world names (world/world_nether/world_the_end).
            if (Objects.isNull(Bukkit.getWorld("world"))) {
                WorldCreator wc = new WorldCreator("world");
                wc.environment(World.Environment.NORMAL);
                wc.type(WorldType.NORMAL);
                wc.createWorld();
            }
            if (Objects.isNull(Bukkit.getWorld("world_nether"))) {
                WorldCreator wc = new WorldCreator("world_nether");
                wc.environment(World.Environment.NETHER);
                wc.type(WorldType.NORMAL);
                wc.createWorld();
            }
            if (Objects.isNull(Bukkit.getWorld("world_the_end"))) {
                WorldCreator wc = new WorldCreator("world_the_end");
                wc.environment(World.Environment.THE_END);
                wc.type(WorldType.NORMAL);
                wc.createWorld();
            }

            // The creative world, transferred from the Survival server
            loadCreativeSmpWorld();

            // Disable advancement announcements and locator bar in SMP worlds
            for (World w : Bukkit.getWorlds()) {
                w.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
                w.setGameRule(GameRules.LOCATOR_BAR, false);
            }
            return;
        }

        // Survival server (public or test) - load all survival-side worlds.

        // Main survival worlds
        if (Objects.isNull(Bukkit.getWorld("world"))) {
            WorldCreator wc = new WorldCreator("world");
            wc.environment(World.Environment.NORMAL);
            wc.type(WorldType.NORMAL);
            wc.createWorld();
        }
        if (Objects.isNull(Bukkit.getWorld("world_nether"))) {
            WorldCreator wc = new WorldCreator("world_nether");
            wc.environment(World.Environment.NETHER);
            wc.type(WorldType.NORMAL);
            wc.createWorld();
        }
        if (Objects.isNull(Bukkit.getWorld("world_the_end"))) {
            WorldCreator wc = new WorldCreator("world_the_end");
            wc.environment(World.Environment.THE_END);
            wc.type(WorldType.NORMAL);
            wc.createWorld();
        }

        // SMP worlds - only on the test server (single-server setup).
        // On the public survival server the SMP worlds live on the separate SMP server.
        if (!isPublicServer()) {
            if (Objects.isNull(Bukkit.getWorld("smp"))) {
                WorldCreator wc = new WorldCreator("smp");
                wc.environment(World.Environment.NORMAL);
                wc.type(WorldType.NORMAL);
                wc.createWorld();
            }
            if (Objects.isNull(Bukkit.getWorld("smp_nether"))) {
                WorldCreator wc = new WorldCreator("smp_nether");
                wc.environment(World.Environment.NETHER);
                wc.type(WorldType.NORMAL);
                wc.createWorld();
            }
            if (Objects.isNull(Bukkit.getWorld("smp_the_end"))) {
                WorldCreator wc = new WorldCreator("smp_the_end");
                wc.environment(World.Environment.THE_END);
                wc.type(WorldType.NORMAL);
                wc.createWorld();
            }
        }

        // Resource worlds
        if (Objects.isNull(Bukkit.getWorld("resource"))) {
            WorldCreator wc = new WorldCreator("resource");
            wc.environment(World.Environment.NORMAL);
            wc.type(WorldType.NORMAL);
            wc.createWorld();
        }
        if (Objects.isNull(Bukkit.getWorld("resource_nether"))) {
            WorldCreator wc = new WorldCreator("resource_nether");
            wc.environment(World.Environment.NETHER);
            wc.type(WorldType.NORMAL);
            wc.createWorld();
        }
        if (Objects.isNull(Bukkit.getWorld("resource_the_end"))) {
            WorldCreator wc = new WorldCreator("resource_the_end");
            wc.environment(World.Environment.THE_END);
            wc.type(WorldType.NORMAL);
            wc.createWorld();
        }
        for (String resourceWorldName : new String[]{"resource", "resource_nether", "resource_the_end"}) {
            World resourceWorld = Bukkit.getWorld(resourceWorldName);
            if (Objects.nonNull(resourceWorld)) {
                resourceWorld.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
            }
        }

        // Arena and creative
        if (Objects.isNull(Bukkit.getWorld("arena"))) {
            WorldCreator wc = new WorldCreator("arena");
            wc.environment(World.Environment.NORMAL);
            wc.type(WorldType.FLAT);
            wc.createWorld();
        }
        loadCreativePlotsWorld();

        // Spawn (void world)
        if (Objects.isNull(Bukkit.getWorld("spawn"))) {
            WorldCreator wc = new WorldCreator("spawn");
            wc.environment(World.Environment.NORMAL);
            wc.generator(new VoidChunkGenerator());
            wc.createWorld();

            World spawn = Bukkit.getWorld("spawn");
            spawn.setGameRule(GameRules.ADVANCE_TIME, false);
            spawn.setGameRule(GameRules.ADVANCE_WEATHER, false);
            spawn.setGameRule(GameRules.SPAWN_MOBS, false);
            Block block = spawn.getBlockAt(0, 100, 0);
            block.setType(Material.BEDROCK);
        }

        // Shops (void world)
        if (Objects.isNull(Bukkit.getWorld("shops"))) {
            WorldCreator wc = new WorldCreator("shops");
            wc.environment(World.Environment.NORMAL);
            wc.generator(new VoidChunkGenerator());
            wc.createWorld();
        }
        World shops = Bukkit.getWorld("shops");
        if (Objects.nonNull(shops)) {
            shops.setGameRule(GameRules.ADVANCE_TIME, false);
            shops.setGameRule(GameRules.ADVANCE_WEATHER, false);
            shops.setGameRule(GameRules.SPAWN_MOBS, false);
            shops.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
            shops.setGameRule(GameRules.FIRE_DAMAGE, false);
        }

        // Disable advancement announcements and locator bar in every world
        for (World w : Bukkit.getWorlds()) {
            w.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
            w.setGameRule(GameRules.LOCATOR_BAR, false);
        }

        // Apply world borders (always set so they survive world resets)
        // Skip on SMP server - "world", "world_nether", "world_the_end" are SMP worlds there and have no border
        if (!isSmpServer()) {
            for (String worldName : new String[]{"world", "world_nether", "world_the_end"}) {
                World w = Bukkit.getWorld(worldName);
                if (Objects.nonNull(w)) {
                    w.getWorldBorder().setCenter(0, 0);
                    w.getWorldBorder().setSize(25250);
                }
            }
        }
        for (String worldName : new String[]{"resource", "resource_nether", "resource_the_end"}) {
            World w = Bukkit.getWorld(worldName);
            if (Objects.nonNull(w)) {
                w.getWorldBorder().setCenter(0, 0);
                w.getWorldBorder().setSize(5000);
            }
        }
    }

    /**
     * Initializes the AranarthCore custom items needing namespace keys.
     */
    private void initializeItems() {
        new InvisibleItemFrame();
    }

    /**
     * Called when the plugin is disabled on server shut down.
     */
    @Override
    public void onDisable() {
        savedOnDisable = true;
        WildGrowth.shutdown();
        SparUtils.clearAllStuns();
        DuelUtils.clearAllDuels();
        SitUtils.standUpAll();
        PetRallyUtils.endAllRallies();
        // Relic twins are display-only, so they are taken away before the inventories are saved
        RelicTwinUtils.disable();
        KnivesRelicUtils.disable();
        GliderRelicUtils.disable();
        GauntletRelicUtils.disable();
        HookSwordsRelicUtils.disable();
        RelicPairSwingUtils.disable();
        MaskRelicUtils.disable();
        saveAll();

        EchoArmourUtils.disable();
        AquaticArmorUtils.disable();
        ArdentArmorUtils.disable();
        DwarvenArmorUtils.disable();
        ElvenArmorUtils.disable();
        FaeArmorUtils.disable();
        ScorchedArmorUtils.disable();
        SoulboundArmorUtils.disable();
        AranarthiumEffectsUtils.disable();
        RelicUtils.disable();
        if (Objects.nonNull(squaremapIntegration)) {
            squaremapIntegration.disable();
        }

        VoiceChatManager.shutdown();
        NetworkManager.shutdown();
        DatabaseManager.shutdown();

        Bukkit.resetRecipes();
        if (Objects.nonNull(discordChatListener)) {
            discordChatListener.unsubscribe();
        }

        PacketEvents.getAPI().terminate();
    }

    /**
     * Shares this server's last played times with the network, so that players who have never joined
     * the other server still have a last seen time there. It also repairs any times missed by a crash.
     */
    private void shareLastSeenTimes() {
        if (!DatabaseManager.isActive()) {
            return;
        }
        OfflinePlayer[] offlinePlayers = Bukkit.getOfflinePlayers();
        // getLastPlayed() reads each player's data file, so it must not hold up the main thread
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            Map<UUID, Long> lastSeenTimes = new HashMap<>();
            for (OfflinePlayer offlinePlayer : offlinePlayers) {
                long lastPlayed = offlinePlayer.getLastPlayed();
                if (lastPlayed > 0) {
                    lastSeenTimes.put(offlinePlayer.getUniqueId(), lastPlayed);
                }
            }
            DatabaseManager.getInstance().savePlayerLastSeen(lastSeenTimes);
        });
    }

    /**
     * Saves all persistent data to disk.
     */
    private void saveAll() {
        // Flush all online players' Bukkit data (inventory, ender chest, XP, health, etc.) to
        // player.dat files before we exit. This is a no-op for graceful /stop (Paper already
        // saved them while kicking players), but it protects against restart scripts that call
        // System.exit() directly and bypass Paper's normal shutdown sequence - the JVM shutdown
        // hook fires but Paper never got to write player.dat, causing inventory/EC rollbacks.
        // We also snapshot each online player's live inventory into AranarthPlayer.survivalInventory
        // so that MySQL stays in sync (avoids stale data if they transfer cross-server shortly
        // after the restart).
        Collection<? extends Player> onlinePlayers = Bukkit.getOnlinePlayers();
        AranarthCore.getInstance().getLogger().info("[Shutdown] saveAll() called - " + onlinePlayers.size() + " player(s) still online.");
        // Quit events are not received during a shutdown, so the last seen times must be saved here
        if (DatabaseManager.isActive()) {
            Map<UUID, Long> lastSeenTimes = new HashMap<>();
            for (Player p : onlinePlayers) {
                lastSeenTimes.put(p.getUniqueId(), System.currentTimeMillis());
            }
            DatabaseManager.getInstance().savePlayerLastSeen(lastSeenTimes);
        }
        for (Player p : onlinePlayers) {
            try {
                // Quit events are not received during a shutdown, so the armor must be put back here to be saved
                InvisibilityListener.restoreArmorBeforeLeaving(p, p.getWorld().getName());
                // The survival inventory must be the one in their player data and the snapshot below
                CreativeSwapUtils.restoreBeforeLeaving(p);
                // Both servers auto-restart around the same time, so SMP players can get bounced here
                // seconds before this server also shuts down. SMP already saved their data and location,
                // so writing ours would send them to Survival on next login and could overwrite SMP's data.
                // The same applies to anyone still waiting to be routed to the server that holds their inventory
                if (NetworkManager.isActive() && (NetworkManager.getInstance().isRecentFallbackLanding(p.getUniqueId())
                        || NetworkManager.getInstance().isNonAuthoritative(p.getUniqueId()))) {
                    AranarthCore.getInstance().getLogger().info("[Shutdown] Skipping player row and last location for "
                            + p.getName() + " - landed here as a fallback less than a minute ago");
                    p.saveData();
                    continue;
                }
                if (AranarthUtils.isSurvivalWorld(p.getWorld().getName())) {
                    AranarthPlayer ap = AranarthUtils.getPlayer(p.getUniqueId());
                    if (Objects.nonNull(ap)) {
                        ap.setSurvivalInventory(ItemUtils.itemStackArrayToBase64(p.getInventory().getContents()));
                        ap.setSurvivalEnderChest(ItemUtils.itemStackArrayToBase64(p.getEnderChest().getContents()));
                        ap.setSurvivalHealth(p.getHealth());
                        ap.setSurvivalFoodLevel(p.getFoodLevel());
                        ap.setSurvivalSaturation(p.getSaturation());
                        ap.setSurvivalExpLevel(p.getLevel());
                        ap.setSurvivalExpProgress(p.getExp());
                        ap.setSurvivalEffects(AranarthUtils.serializePotionEffects(p));
                        AranarthUtils.setPlayer(p.getUniqueId(), ap);
                        // Write raw_data synchronously during shutdown so MySQL is current even if
                        // syncAranarthPlayersToDatabase's async path never fires (plugin disabled).
                        if (DatabaseManager.isActive()) {
                            String rawRow = PersistenceUtils.buildPlayerRowForTransfer(p.getUniqueId());
                            if (Objects.nonNull(rawRow)) {
                                DatabaseManager.getInstance().saveAranarthPlayerRaw(p.getUniqueId(), p.getName(), rawRow);
                            }
                        }
                    }
                }
                p.saveData();
                // Save the player's current location to MySQL so that if onDisable() was bypassed
                // by a restarter (System.exit()), PlayerQuitEvent never fires and saveLastLocation()
                // in the quit listener is never called. Without this, the next login restores the
                // location from the player's PREVIOUS session, teleporting them potentially thousands
                // of blocks away from where they actually were when the server shut down.
                if (DatabaseManager.isActive()) {
                    Location loc = p.getLocation();
                    String server = NetworkManager.isActive() ? NetworkManager.getInstance().getThisServer() : "survival";
                    AranarthCore.getInstance().getLogger().info("[Shutdown] Saving last location for " + p.getName()
                            + " - server=" + server + " world=" + loc.getWorld().getName()
                            + " pos=(" + String.format("%.1f", loc.getX()) + "," + String.format("%.1f", loc.getY()) + "," + String.format("%.1f", loc.getZ()) +
                            ")");
                    DatabaseManager.getInstance().saveLastLocation(
                            p.getUniqueId(), server, loc.getWorld().getName(),
                            loc.getX(), loc.getY(), loc.getZ(),
                            loc.getYaw(), loc.getPitch());
                }
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning("Failed to save data for " + p.getName() + " on shutdown: " + e.getMessage());
            }
        }

        // On SMP shutdown: write a fallback inventory snapshot for each online player so
        // Survival can restore it if Velocity routes them there during the restart window.
        // The periodic task (every 30s) is the primary mechanism; this is a belt-and-suspenders
        // write for the final seconds before the server stops accepting connections.
        if (isSmpServer() && NetworkManager.isActive()) {
            for (Player p : onlinePlayers) {
                NetworkManager.getInstance().writeSmpFallbackSnapshot(p);
            }
        }

        // End all active AstralProjections/cancel the abilities
        AstralProjection.endAllProjections();
        PastLives.endAllInstances();

        ShopUtils.removeAllHolograms();
        PersistenceUtils.saveServerDate();
        PersistenceUtils.saveHomepads();
        PersistenceUtils.saveSentinels();
        PersistenceUtils.saveVotes();
        PersistenceUtils.saveVoteKeys();
        PersistenceUtils.saveRareKeys();
        PersistenceUtils.saveEpicKeys();
        PersistenceUtils.saveGodlyKeys();
        PersistenceUtils.saveToggledFeatures();
        PersistenceUtils.saveKillDeathCount();
        if (!isSmpServer()) {
            PersistenceUtils.saveChatGameGuesses();
        }
        PersistenceUtils.saveAranarthPlayers();
        PersistenceUtils.saveShops();
        PersistenceUtils.saveLockedContainers();
        // Each server saves its own dominions
        PersistenceUtils.saveDominions();
        PersistenceUtils.saveDominionPermissions();
        PersistenceUtils.saveDominionPlayerPermissions();
        PersistenceUtils.saveDominionRegions();
        PersistenceUtils.saveOutposts();
        if (!isSmpServer()) {
            PersistenceUtils.saveDefenders();
        }
        PersistenceUtils.saveWarps();
        PersistenceUtils.savePunishments();
        PersistenceUtils.saveAvatars();
        PersistenceUtils.saveBoosts();
        PersistenceUtils.saveCompressible();
        if (!isSmpServer()) {
            PersistenceUtils.saveShopLocations();
            PersistenceUtils.saveShopIslandCounter();
            PersistenceUtils.saveShopCollaborators();
        }
        PersistenceUtils.saveQuestState();
        PersistenceUtils.saveQuestProgress();
        // saveQuestProgress() only DB-syncs locallyModifiedUuids, which is empty by shutdown
        // (quit events cleared it). Sync all known players instead to avoid data loss.
        if (DatabaseManager.isActive()) {
            PersistenceUtils.syncAllQuestDataToDatabase();
        }
        PersistenceUtils.saveLoginStreaks();
        PersistenceUtils.saveGates();
        MountUtils.syncAllActiveHealthToData();
        PersistenceUtils.saveMounts();
        PersistenceUtils.saveMail();
        PersistenceUtils.saveAllJobData();
        AranarthCore.getInstance().getLogger().info("Aranarth data has been saved (shutdown)");
    }

    private void scheduleFaeFlowerTrail() {
        int delay = new Random().nextInt(10) + 1; // random 1-10 ticks
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    // Visitors on the SMP cannot change the world, even for a moment
                    if (!AranarthUtils.isWearingArmorType(player, "fae") || SmpVisitorUtils.isVisitor(player)) {
                        continue;
                    }
                    Location loc = player.getLocation();
                    // Only scatter flowers if the player has moved since the last check
                    Location lastLoc = AranarthUtils.playerLastFlowerLocation.get(player.getUniqueId());
                    AranarthUtils.playerLastFlowerLocation.put(player.getUniqueId(), loc.clone());
                    if (Objects.nonNull(lastLoc)
                            && loc.getBlockX() == lastLoc.getBlockX()
                            && loc.getBlockY() == lastLoc.getBlockY()
                            && loc.getBlockZ() == lastLoc.getBlockZ()) {
                        continue; // Hasn't moved to a new block
                    }
                    Biome biome = loc.getBlock().getBiome();
                    if (!DateUtils.isFaeBiome(biome)
                            && !DateUtils.isMushroomFieldsBiome(biome)) {
                        continue;
                    }
                    Material flower = getFaeTrailFlower(biome);
                    if (Objects.isNull(flower)) {
                        continue;
                    }
                    Random rng = new Random();
                    int originX = loc.getBlockX();
                    int originY = loc.getBlockY();
                    int originZ = loc.getBlockZ();

                    double radians = Math.toRadians(loc.getYaw());
                    double perpX = Math.cos(radians);
                    double perpZ = Math.sin(radians);
                    for (int bx = -3; bx <= 3; bx++) {
                        for (int bz = -3; bz <= 3; bz++) {
                            if (bx * bx + bz * bz > 9) {
                                continue;
                            }
                            // Perpendicular distance from the player's movement axis
                            double perpDist = Math.abs(bx * perpX + bz * perpZ);
                            float spawnChance;
                            if (perpDist < 0.5) {
                                spawnChance = 0.25f; // Center
                            } else if (perpDist < 1.5) {
                                spawnChance = 0.14f; // 1 block off
                            } else if (perpDist < 2.5) {
                                spawnChance = 0.07f; // 2 blocks off
                            } else {
                                spawnChance = 0.03f; // 3 blocks off
                            }
                            if (rng.nextFloat() >= spawnChance) {
                                continue;
                            }
                            Block candidate = loc.getWorld().getBlockAt(originX + bx, originY, originZ + bz);
                            if (!AranarthUtils.isValidTrailSpot(candidate)) {
                                continue;
                            }
                            if (TempBlock.isTempBlock(candidate)) {
                                continue;
                            }
                            new TempBlock(candidate, flower.createBlockData(), 5000L);
                        }
                    }
                }
                scheduleFaeFlowerTrail(); // Reschedule with a new random delay
            }
        }.runTaskLater(this, delay);
    }
}
