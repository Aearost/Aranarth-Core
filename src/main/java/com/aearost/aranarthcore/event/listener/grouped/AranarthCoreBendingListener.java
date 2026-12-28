package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.abilities.BendingRing;
import com.aearost.aranarthcore.abilities.airbending.combo.AirCrush;
import com.aearost.aranarthcore.abilities.airbending.combo.AirSnipe;
import com.aearost.aranarthcore.abilities.airbending.combo.JetStream;
import com.aearost.aranarthcore.abilities.airbending.soundbending.Amplification;
import com.aearost.aranarthcore.abilities.airbending.soundbending.DeafeningScream;
import com.aearost.aranarthcore.abilities.airbending.soundbending.SonicBoom;
import com.aearost.aranarthcore.abilities.airbending.soundbending.SonicClap;
import com.aearost.aranarthcore.abilities.airbending.soundbending.SonicPulse;
import com.aearost.aranarthcore.abilities.airbending.soundbending.SoundAbility;
import com.aearost.aranarthcore.abilities.airbending.spiritual.AngeredSpirits;
import com.aearost.aranarthcore.abilities.airbending.spiritual.AstralProjection;
import com.aearost.aranarthcore.abilities.airbending.spiritual.AstralShot;
import com.aearost.aranarthcore.abilities.airbending.spiritual.EnergyBurst;
import com.aearost.aranarthcore.abilities.avatar.LightOfRaava;
import com.aearost.aranarthcore.abilities.avatar.PastLives;
import com.aearost.aranarthcore.abilities.chiblocking.DaggerThrow;
import com.aearost.aranarthcore.abilities.chiblocking.DaggerVolley;
import com.aearost.aranarthcore.abilities.chiblocking.HighJump;
import com.aearost.aranarthcore.abilities.chiblocking.Stance;
import com.aearost.aranarthcore.abilities.earthbending.Tremorsense;
import com.aearost.aranarthcore.abilities.earthbending.combo.CableSlash;
import com.aearost.aranarthcore.abilities.earthbending.combo.EarthRush;
import com.aearost.aranarthcore.abilities.earthbending.combo.SandRing;
import com.aearost.aranarthcore.abilities.earthbending.lavabending.Eruption;
import com.aearost.aranarthcore.abilities.earthbending.lavabending.MagmaGlaives;
import com.aearost.aranarthcore.abilities.earthbending.lavabending.MagmaWave;
import com.aearost.aranarthcore.abilities.earthbending.lavabending.combo.MoltenBlast;
import com.aearost.aranarthcore.abilities.earthbending.metalbending.CableThrash;
import com.aearost.aranarthcore.abilities.earthbending.metalbending.CableWhip;
import com.aearost.aranarthcore.abilities.earthbending.metalbending.MagneticField;
import com.aearost.aranarthcore.abilities.earthbending.metalbending.MetalBlade;
import com.aearost.aranarthcore.abilities.earthbending.metalbending.MetalShots;
import com.aearost.aranarthcore.abilities.earthbending.metalbending.MetalShred;
import com.aearost.aranarthcore.abilities.earthbending.metalbending.MetalStrips;
import com.aearost.aranarthcore.abilities.earthbending.sandbending.Burial;
import com.aearost.aranarthcore.abilities.earthbending.sandbending.Crumble;
import com.aearost.aranarthcore.abilities.earthbending.sandbending.SandRide;
import com.aearost.aranarthcore.abilities.earthbending.sandbending.SandWave;
import com.aearost.aranarthcore.abilities.earthbending.sandbending.Sandstorm;
import com.aearost.aranarthcore.abilities.firebending.Illumination;
import com.aearost.aranarthcore.abilities.firebending.combustion.Barrage;
import com.aearost.aranarthcore.abilities.firebending.combustion.CombustiveStrike;
import com.aearost.aranarthcore.abilities.firebending.combustion.JetFumes;
import com.aearost.aranarthcore.abilities.firebending.combustion.NoxiousFumes;
import com.aearost.aranarthcore.abilities.firebending.lightningbending.Discharge;
import com.aearost.aranarthcore.abilities.firebending.lightningbending.ElectricStrike;
import com.aearost.aranarthcore.abilities.firebending.lightningbending.JetBolt;
import com.aearost.aranarthcore.abilities.firebending.lightningbending.Jolt;
import com.aearost.aranarthcore.abilities.firebending.lightningbending.Lightning;
import com.aearost.aranarthcore.abilities.firebending.lightningbending.LightningBurst;
import com.aearost.aranarthcore.abilities.firebending.lightningbending.Static;
import com.aearost.aranarthcore.abilities.waterbending.bloodbending.BloodFreeze;
import com.aearost.aranarthcore.abilities.waterbending.bloodbending.BloodGrip;
import com.aearost.aranarthcore.abilities.waterbending.bloodbending.Disalignment;
import com.aearost.aranarthcore.abilities.waterbending.bloodbending.LifeRip;
import com.aearost.aranarthcore.abilities.waterbending.combo.IceDiscs;
import com.aearost.aranarthcore.abilities.waterbending.combo.IceShards;
import com.aearost.aranarthcore.abilities.waterbending.combo.WaterRing;
import com.aearost.aranarthcore.abilities.waterbending.healing.CorruptingHelix;
import com.aearost.aranarthcore.abilities.waterbending.healing.HealingHelix;
import com.aearost.aranarthcore.abilities.waterbending.healing.MendingWaters;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.LeafScythe;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.Leafage;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.PetalRush;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.PetalShots;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.PetalStorm;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.RazorLeaves;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.Regrowth;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.RootRide;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.RootRush;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.RootSnare;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.SapStrike;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.Spores;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.VineWhip;
import com.aearost.aranarthcore.enums.FireType;
import com.aearost.aranarthcore.event.listener.misc.FireParticleListener;
import com.aearost.aranarthcore.event.mob.MountListener;
import com.aearost.aranarthcore.event.player.ArrowConsume;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ArdentArmorUtils;
import com.aearost.aranarthcore.utils.ArrowModelUtils;
import com.aearost.aranarthcore.utils.AvatarUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.ChiBlockUtils;
import com.aearost.aranarthcore.utils.CombustionSmokeUtils;
import com.aearost.aranarthcore.utils.ComboAliasUtils;
import com.aearost.aranarthcore.utils.ComboHitUtils;
import com.aearost.aranarthcore.utils.DwarvenArmorUtils;
import com.aearost.aranarthcore.utils.ElvenArmorUtils;
import com.aearost.aranarthcore.utils.FansRelicUtils;
import com.aearost.aranarthcore.utils.GauntletRelicUtils;
import com.aearost.aranarthcore.utils.GliderRelicUtils;
import com.aearost.aranarthcore.utils.KnivesRelicUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.RankBoostUtils;
import com.aearost.aranarthcore.utils.RelicMissionUtils;
import com.aearost.aranarthcore.utils.ScorchedArmorUtils;
import com.aearost.aranarthcore.utils.ShopIslandUtils;
import com.aearost.aranarthcore.utils.SitUtils;
import com.aearost.aranarthcore.utils.StanceUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.aearost.aranarthcore.utils.SoulboundArmorUtils;
import com.aearost.aranarthcore.utils.WorldBendingUtils;
import com.gmail.nossr50.api.ExperienceAPI;
import com.gmail.nossr50.api.exceptions.McMMOPlayerNotFoundException;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.AirAbility;
import com.projectkorra.projectkorra.ability.AvatarAbility;
import com.projectkorra.projectkorra.ability.BloodAbility;
import com.projectkorra.projectkorra.ability.ChiAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.EarthAbility;
import com.projectkorra.projectkorra.ability.FireAbility;
import com.projectkorra.projectkorra.ability.HealingAbility;
import com.projectkorra.projectkorra.ability.LavaAbility;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.ability.PlantAbility;
import com.projectkorra.projectkorra.ability.SandAbility;
import com.projectkorra.projectkorra.ability.SpiritualAbility;
import com.projectkorra.projectkorra.ability.WaterAbility;
import com.projectkorra.projectkorra.ability.util.ComboManager;
import com.projectkorra.projectkorra.airbending.AirBlast;
import com.projectkorra.projectkorra.airbending.Suffocate;
import com.projectkorra.projectkorra.airbending.combo.AirStream;
import com.projectkorra.projectkorra.avatar.AvatarState;
import com.projectkorra.projectkorra.configuration.ConfigManager;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import com.projectkorra.projectkorra.event.AbilityEndEvent;
import com.projectkorra.projectkorra.event.AbilityProgressEvent;
import com.projectkorra.projectkorra.event.AbilityRecalculateAttributeEvent;
import com.projectkorra.projectkorra.event.AbilityStartEvent;
import com.projectkorra.projectkorra.event.AbilityVelocityAffectEntityEvent;
import com.projectkorra.projectkorra.event.BendingReloadEvent;
import com.projectkorra.projectkorra.event.PlayerCooldownChangeEvent;
import com.projectkorra.projectkorra.event.PlayerSwingEvent;
import com.projectkorra.projectkorra.util.TempBlock;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.ComplexEntityPart;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.SpectralArrow;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles all logic regarding the use of AranarthCore bending abilities.
 */
public class AranarthCoreBendingListener implements Listener {

    private static Field airBlastOriginsField;
    private static final String AIR_BLAST_ARROW = "airblastarrow";
    /** Players holding a sneak that was withheld from bending, as they pressed it where bending is restricted. */
    private static final Set<UUID> restrictedSneakers = new HashSet<>();

    static {
        try {
            airBlastOriginsField = AirBlast.class.getDeclaredField("ORIGINS");
            airBlastOriginsField.setAccessible(true);
        } catch (NoSuchFieldException e) {
            airBlastOriginsField = null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<Player, Location> getAirBlastOrigins() {
        if (Objects.isNull(airBlastOriginsField)) {
            return null;
        }
        try {
            return (Map<Player, Location>) airBlastOriginsField.get(null);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    private static boolean airBlastHasOrigin(Player player) {
        Map<Player, Location> origins = getAirBlastOrigins();
        return Objects.nonNull(origins) && origins.containsKey(player);
    }

    private static void airBlastClearOrigin(Player player) {
        Map<Player, Location> origins = getAirBlastOrigins();
        if (Objects.nonNull(origins)) {
            origins.remove(player);
        }
    }

    public AranarthCoreBendingListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles applying the per-world bending overrides from world-bending.yml, then the rank, relic and Aranarthium
     * attribute buffs, when an ability's attributes are calculated.
     *
     * @param e The event.
     */
    @EventHandler
    public void onAbilityRecalculateAttribute(AbilityRecalculateAttributeEvent e) {
        WorldBendingUtils.applyOverride(e);
        RankBoostUtils.applyAttributeBoost(e);
        FansRelicUtils.applyAttributeBuff(e);
        ScorchedArmorUtils.applyNetherPressure(e);
        SoulboundArmorUtils.applyNightReach(e);
    }

    /**
     * Handles preventing a player stunned by the Equalist Gauntlet from bending.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onGauntletStunnedAbilityStart(AbilityStartEvent e) {
        GauntletRelicUtils.handleAbilityStart(e);
    }

    /**
     * Handles preventing a wearer of the Blue Spirit Mask from starting bending abilities, which would give away who they are.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onMaskAbilityStart(AbilityStartEvent e) {
        MaskRelicUtils.handleAbilityStart(e);
    }

    /**
     * Handles preventing a throw of Mai's Knives from also starting a bending ability.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onKnivesAbilityStart(AbilityStartEvent e) {
        KnivesRelicUtils.handleAbilityStart(e);
    }

    /**
     * Handles marking an ability started from the slot of Kyoshi's Fans as buffed.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFansAbilityStart(AbilityStartEvent e) {
        FansRelicUtils.handleAbilityStart(e);
    }

    /**
     * Handles shortening the cooldown of a waterbending ability bound to the slot of Kyoshi's Fans.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onFansCooldown(PlayerCooldownChangeEvent e) {
        FansRelicUtils.applyCooldownBuff(e);
    }

    /**
     * Handles raising the damage of an earthbending ability buffed by Kyoshi's Fans.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onFansAbilityDamage(AbilityDamageEntityEvent e) {
        FansRelicUtils.applyDamageBuff(e);
    }

    /**
     * Handles doubling the burn of what a firebending ability buffed by Kyoshi's Fans hits.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFansAbilityBurn(AbilityDamageEntityEvent e) {
        FansRelicUtils.applyBurnBuff(e);
    }

    /**
     * Handles raising the damage of an Ardent wearer's Metal ability with Spiked strikes while they are at low health.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onArdentSpikedStrikes(AbilityDamageEntityEvent e) {
        ArdentArmorUtils.applySpikedStrikes(e);
    }

    /**
     * Handles shortening an Ardent wearer's other Metal cooldowns with Momentum when a Metal ability lands a hit.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onArdentMomentum(AbilityDamageEntityEvent e) {
        ArdentArmorUtils.applyMomentum(e);
    }

    /**
     * Handles giving a Dwarven wearer Fire Resistance with Heat-forged when they start a Lava ability.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDwarvenHeatForged(AbilityStartEvent e) {
        DwarvenArmorUtils.applyHeatForged(e);
    }

    /**
     * Handles sprouting grass and flowers with an Elven wearer's Trail of bloom where a Plant ability hits.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onElvenTrailOfBloom(AbilityDamageEntityEvent e) {
        ElvenArmorUtils.applyTrailOfBloom(e);
    }

    /**
     * Handles cancelling the damage a Scorched wearer's own Combustion ability deals to them with Blast-proof.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onScorchedBlastProof(AbilityDamageEntityEvent e) {
        ScorchedArmorUtils.applyBlastProof(e);
    }

    /**
     * Handles putting out a Scorched wearer whose own Combustion ability has ended, as Blast-proof never lets it burn them.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onScorchedBlastProofEnd(AbilityEndEvent e) {
        ScorchedArmorUtils.extinguishBlastProofCaster(e);
    }

    /**
     * Handles remembering that a Combustion ability of another plugin hit something, for the smoke it leaves behind.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCombustionHit(AbilityDamageEntityEvent e) {
        CombustionSmokeUtils.trackHit(e);
    }

    /**
     * Handles leaving smoke behind where a Combustion ability of another plugin exploded.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onCombustionEnd(AbilityEndEvent e) {
        CombustionSmokeUtils.leaveSmokeOnEnd(e);
    }

    /**
     * Handles a sneaking player's raised shield blocking weak bending hits, reading the raw damage before any multiplier.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onShieldBlockBending(AbilityDamageEntityEvent e) {
        AranarthBendingUtils.applyShieldBlock(e);
    }

    /**
     * Handles the chance of a sandbending ability blinding what it hits.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSandAbilityBlind(AbilityDamageEntityEvent e) {
        AranarthBendingUtils.applySandBlindness(e);
    }

    /**
     * Handles the chance of a lightningbending ability electrocuting what it hits.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLightningAbilityStun(AbilityDamageEntityEvent e) {
        AranarthBendingUtils.applyLightningStun(e);
    }

    /**
     * Handles applying the per-world cooldown overrides to cooldowns that abilities add before they start.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onWorldBendingCooldown(PlayerCooldownChangeEvent e) {
        WorldBendingUtils.applyCooldownOverride(e);
    }

    /**
     * Handles scaling ability cooldowns by the rank of the player.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onRankCooldown(PlayerCooldownChangeEvent e) {
        RankBoostUtils.applyCooldownBoost(e);
    }

    /**
     * Handles shortening the Chi cooldowns of a player in the Viper stance.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onStanceCooldown(PlayerCooldownChangeEvent e) {
        StanceUtils.applyCooldownBoost(e);
    }

    /**
     * Handles scaling ability damage by the per-world damage multipliers from world-bending.yml.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onWorldBendingDamage(AbilityDamageEntityEvent e) {
        WorldBendingUtils.applyDamageMultiplier(e);
    }

    /**
     * Handles reloading the abilities when ProjectKorra is reloaded.
     *
     * @param event The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPKReload(BendingReloadEvent event) {
        // End all active projections before PK clears and re-registers abilities,
        // so players are safely returned to their body location.
        AstralProjection.endAllProjections();
        PastLives.endAllInstances();
        Stance.endAllInstances();
        new ArrayList<>(CoreAbility.getAbilities(AirSnipe.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(JetStream.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(AirCrush.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(AstralShot.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(CableSlash.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(EarthRush.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(CableWhip.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(CableThrash.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(MetalShred.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(MetalBlade.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(MetalShots.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(IceDiscs.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(IceShards.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(SandRing.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(WaterRing.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(PetalStorm.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(JetFumes.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(DaggerVolley.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(BloodGrip.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(BloodFreeze.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(Disalignment.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(LifeRip.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(HealingHelix.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(CorruptingHelix.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(Eruption.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(MagmaWave.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(RootSnare.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(MoltenBlast.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(Burial.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(Jolt.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(ElectricStrike.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(JetBolt.class)).forEach(CoreAbility::remove);
        new ArrayList<>(CoreAbility.getAbilities(Lightning.class)).forEach(a -> a.removeWithTasks());
        new ArrayList<>(CoreAbility.getAbilities(LightningBurst.class)).forEach(CoreAbility::remove);

        new BukkitRunnable() {
            @Override
            public void run() {
                CoreAbility.registerPluginAbilities(AranarthCore.getInstance(), "com.aearost.aranarthcore.abilities");
                disableProjectKorraLowHealth();
                AranarthCore.getInstance().getLogger().info("AranarthCore Bending Reloaded");
            }
        }.runTaskLater(AranarthCore.getInstance(), 1L);
    }

    /**
     * Turns off ProjectKorra's low health Avatar State activation, as onAvatarStateLowHealth replaces it.
     */
    public static void disableProjectKorraLowHealth() {
        ConfigManager.avatarStateConfig.get().set("LowHealth.Enabled", false);
    }

    /**
     * Auto activates the Avatar State when the Avatar drops to 3 hearts or below with it bound.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAvatarStateLowHealth(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player) || !AvatarUtils.isCurrentAvatar(player.getUniqueId())) {
            return;
        }
        double healthAfterDamage = player.getHealth() - e.getFinalDamage();
        if (healthAfterDamage <= 0 || healthAfterDamage > AbilityConfig.getDouble("AvatarState.AutoActivateHealth")) {
            return;
        }
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bendingPlayer) || !bendingPlayer.getAbilities().containsValue("AvatarState")
                || bendingPlayer.isOnCooldown("AvatarState") || CoreAbility.hasAbility(player, AvatarState.class)) {
            return;
        }
        if (!bendingPlayer.canBendIgnoreBindsCooldowns(CoreAbility.getAbility(AvatarState.class))
                || isBendingRestricted(player, player.getLocation())) {
            return;
        }

        new AvatarState(player);
        if (!CoreAbility.hasAbility(player, AvatarState.class)) {
            return;
        }

        // Delayed by a tick as the health is only reduced once this event has finished
        double boost = AbilityConfig.getDouble("AvatarState.AutoActivateHealthBoost");
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (player.isOnline() && !player.isDead()) {
                player.setHealth(Math.min(player.getHealth() + boost, player.getAttribute(Attribute.MAX_HEALTH).getValue()));
            }
        }, 1L);
    }

    /**
     * Cancels water flow from IceShards dome blocks, or into the dome radius,
     * preventing external water from entering and creating infinite sources.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onIceShardsBlockFromTo(BlockFromToEvent e) {
        if (e.getBlock().getType() != Material.WATER) {
            return;
        }
        if (TempBlock.isTempBlock(e.getBlock())) {
            e.setCancelled(true);
            return;
        }
        Location toLoc = e.getToBlock().getLocation();
        for (IceShards inst : IceShards.getActiveInstances()) {
            if (!inst.getPlayer().getWorld().equals(toLoc.getWorld())) {
                continue;
            }
            Location centre = inst.getPlayer().getLocation().clone().add(0, 1, 0);
            double r = 12; // domeRadius + 2
            if (toLoc.distanceSquared(centre) <= r * r) {
                e.setCancelled(true);
                return;
            }
        }
    }

    /**
     * Suppresses fluid physics on IceShards dome water blocks and any water within
     * the dome radius, preventing flow ticks that bypass BlockFromToEvent.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onIceShardsBlockPhysics(BlockPhysicsEvent e) {
        if (e.getBlock().getType() != Material.WATER) {
            return;
        }
        if (TempBlock.isTempBlock(e.getBlock())) {
            e.setCancelled(true);
            return;
        }
        Location loc = e.getBlock().getLocation();
        for (IceShards inst : IceShards.getActiveInstances()) {
            if (!inst.getPlayer().getWorld().equals(loc.getWorld())) {
                continue;
            }
            Location centre = inst.getPlayer().getLocation().clone().add(0, 1, 0);
            double r = 12; // domeRadius + 2
            if (loc.distanceSquared(centre) <= r * r) {
                e.setCancelled(true);
                return;
            }
        }
    }

    /**
     * Returns true if bending should be blocked for the player at the given location.
     */
    private boolean isBendingRestricted(Player player, Location loc) {
        if (AranarthUtils.isProtectedSpawnLocation(loc)) {
            return true;
        }
        if (Objects.nonNull(loc.getWorld()) && loc.getWorld().getName().equals(ShopIslandUtils.SHOPS_WORLD)) {
            UUID owner = ShopIslandUtils.getIslandOwnerAtLocation(loc);
            if (Objects.isNull(owner) || (!player.getUniqueId().equals(owner) && !AranarthUtils.isShopCollaborator(owner, player.getUniqueId()))) {
                return true;
            }
        }
        return AranarthBendingUtils.isBendingBlockedAtLocation(player, loc);
    }

    /**
     * Prevents bending abilities from starting when the player is in a restricted zone.
     * Passive abilities are always exempt.
     */
    @EventHandler(ignoreCancelled = true)
    public void onAbilityStartInRestrictedZone(AbilityStartEvent e) {
        if (e.getAbility() instanceof PassiveAbility) {
            return;
        }
        Player player = e.getAbility().getPlayer();
        if (Objects.isNull(player)) {
            return;
        }
        if (isBendingRestricted(player, player.getLocation())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents the AirBlast from the final left-click of the JetStream combo from firing at all.
     * PK only starts the combo a tick after the click, so the AirBlast would otherwise get to travel briefly.
     */
    @EventHandler(ignoreCancelled = true)
    public void onJetStreamAirBlastStart(AbilityStartEvent e) {
        if (!(e.getAbility() instanceof AirBlast airBlast)) {
            return;
        }
        Player player = airBlast.getPlayer();
        ComboManager.ComboAbilityInfo combo = ComboManager.checkForValidCombo(player);
        if (Objects.isNull(combo) || !combo.getName().equals("JetStream")) {
            return;
        }
        // Only suppress the AirBlast if JetStream will actually start
        BendingPlayer bendingPlayer = airBlast.getBendingPlayer();
        CoreAbility jetStream = CoreAbility.getAbility(JetStream.class);
        if (Objects.isNull(jetStream) || bendingPlayer.isOnCooldown(jetStream)
                || !bendingPlayer.canBendIgnoreBindsCooldowns(jetStream)
                || CoreAbility.hasAbility(player, JetStream.class)) {
            return;
        }
        e.setCancelled(true);
        // AirBlast applies its cooldown before starting
        bendingPlayer.removeCooldown("AirBlast");
    }

    /**
     * Prevents the Suffocate from the final sneak of the AirCrush combo from starting at all.
     */
    @EventHandler(ignoreCancelled = true)
    public void onAirCrushSuffocateStart(AbilityStartEvent e) {
        if (!(e.getAbility() instanceof Suffocate suffocate)) {
            return;
        }
        Player player = suffocate.getPlayer();
        ComboManager.ComboAbilityInfo combo = ComboManager.checkForValidCombo(player);
        if (Objects.isNull(combo) || !combo.getName().equals("AirCrush")) {
            return;
        }
        // Only suppress the Suffocate if AirCrush will actually start
        BendingPlayer bendingPlayer = suffocate.getBendingPlayer();
        CoreAbility airCrush = CoreAbility.getAbility(AirCrush.class);
        if (Objects.isNull(airCrush) || bendingPlayer.isOnCooldown(airCrush)
                || !bendingPlayer.canBendIgnoreBindsCooldowns(airCrush)
                || Objects.nonNull(AirCrush.getActiveInstance(player.getUniqueId()))) {
            return;
        }
        e.setCancelled(true);
    }

    /**
     * Prevents AirBlast from being used while riding anything (horses, mounts, chairs, boats, etc).
     */
    @EventHandler(ignoreCancelled = true)
    public void onAirBlastStartWhileRiding(AbilityStartEvent e) {
        if (!(e.getAbility() instanceof AirBlast airBlast) || Objects.nonNull(airBlast.getSource())) {
            return;
        }
        Player player = airBlast.getPlayer();
        if (Objects.isNull(player) || !player.isInsideVehicle()) {
            return;
        }
        e.setCancelled(true);
        // AirBlast applies its cooldown before starting
        airBlast.getBendingPlayer().removeCooldown("AirBlast");
    }

    /**
     * Launches the held arrow into the AirBlast when an airbender with 100+ Archery fires it while sneaking and holding arrows.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAirBlastArrowLaunch(AbilityStartEvent e) {
        if (!(e.getAbility() instanceof AirBlast airBlast) || Objects.nonNull(airBlast.getSource())) {
            return;
        }
        Player player = airBlast.getPlayer();
        // Launching arrows is too strong for the arena, so the AirBlast fires as normal instead
        if (player.getWorld().getName().startsWith("arena")) {
            return;
        }
        if (!player.isSneaking()) {
            return;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        Material type = held.getType();
        if (type != Material.ARROW && type != Material.TIPPED_ARROW && type != Material.SPECTRAL_ARROW) {
            return;
        }
        try {
            if (ExperienceAPI.getLevel(player, PrimarySkillType.ARCHERY) < 100) {
                return;
            }
        } catch (McMMOPlayerNotFoundException ex) {
            return;
        }

        // AstralShot removes this AirBlast on the next tick, so the arrow would have nothing to carry it
        ComboManager.ComboAbilityInfo combo = ComboManager.checkForValidCombo(player);
        if (Objects.nonNull(combo) && combo.getName().equals("AstralShot")) {
            CoreAbility astralShot = CoreAbility.getAbility(AstralShot.class);
            BendingPlayer bendingPlayer = airBlast.getBendingPlayer();
            if (Objects.nonNull(astralShot) && !bendingPlayer.isOnCooldown(astralShot)
                    && bendingPlayer.canBendIgnoreBindsCooldowns(astralShot)) {
                return;
            }
        }

        Vector direction = airBlast.getDirection().clone().normalize();
        Location spawnLocation = airBlast.getOrigin().clone().add(direction.clone().multiply(0.5));
        // Arrows use a different rotation convention than players, matching it prevents the arrow from visibly spinning into place
        spawnLocation.setYaw((float) Math.toDegrees(Math.atan2(direction.getX(), direction.getZ())));
        spawnLocation.setPitch((float) Math.toDegrees(Math.atan2(direction.getY(),
                Math.sqrt(direction.getX() * direction.getX() + direction.getZ() * direction.getZ()))));
        Vector velocity = direction.clone().multiply(AbilityConfig.getDouble("AirBlastArrow.Speed"));
        if (!spawnLocation.getBlock().isPassable() || spawnLocation.getBlock().isLiquid()
                || GeneralMethods.isRegionProtectedFromBuild(airBlast, spawnLocation)) {
            return;
        }

        ItemStack template = held.clone();
        template.setAmount(1);

        // The shooter and velocity are set before the arrow is added to the world so the launch event treats it like a bow shot,
        // letting mcMMO track it for Archery XP and letting launch protections cancel it
        AbstractArrow arrow;
        if (type == Material.SPECTRAL_ARROW) {
            arrow = player.getWorld().spawn(spawnLocation, SpectralArrow.class, spectralArrow -> {
                spectralArrow.setShooter(player);
                spectralArrow.setVelocity(velocity);
                spectralArrow.setMetadata(AIR_BLAST_ARROW, new FixedMetadataValue(AranarthCore.getInstance(), true));
                spectralArrow.setItemStack(template.clone());
            });
        } else {
            arrow = player.getWorld().spawn(spawnLocation, Arrow.class, normalArrow -> {
                normalArrow.setShooter(player);
                normalArrow.setVelocity(velocity);
                normalArrow.setMetadata(AIR_BLAST_ARROW, new FixedMetadataValue(AranarthCore.getInstance(), true));
                normalArrow.setItemStack(template.clone());
                if (type == Material.TIPPED_ARROW && template.getItemMeta() instanceof PotionMeta meta) {
                    if (Objects.nonNull(meta.getBasePotionType())) {
                        normalArrow.setBasePotionType(meta.getBasePotionType());
                    }
                    for (PotionEffect effect : meta.getCustomEffects()) {
                        normalArrow.addCustomEffect(effect, true);
                    }
                }
            });
        }
        if (!arrow.isValid()) {
            return;
        }

        String arrowType = Objects.nonNull(template.getItemMeta())
                ? template.getItemMeta().getPersistentDataContainer().get(CustomKeys.ARROW, PersistentDataType.STRING)
                : null;
        if (Objects.nonNull(arrowType)) {
            arrow.getPersistentDataContainer().set(CustomKeys.ARROW, PersistentDataType.STRING, arrowType);
            ArrowModelUtils.attach(arrow);
        }

        if (player.getGameMode() == GameMode.CREATIVE) {
            arrow.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
            return;
        }
        arrow.setPickupStatus(AbstractArrow.PickupStatus.ALLOWED);
        // Quiver refill runs before the arrow is removed, the same as when shooting a bow
        int heldSlot = player.getInventory().getHeldItemSlot();
        new ArrowConsume().replaceArrow(player, template.clone());
        // Re-read the slot as the refill replaces the held stack, so the earlier reference would no longer be in the inventory
        ItemStack heldAfterRefill = player.getInventory().getItem(heldSlot);
        if (Objects.nonNull(heldAfterRefill) && heldAfterRefill.isSimilar(template)) {
            heldAfterRefill.setAmount(heldAfterRefill.getAmount() - 1);
            player.getInventory().setItem(heldSlot, heldAfterRefill.getAmount() > 0 ? heldAfterRefill : null);
        } else {
            player.getInventory().removeItem(template.clone());
        }
    }

    /**
     * Prevents the player's own AirBlast from overriding the launch velocity of the arrow it fired.
     */
    @EventHandler(ignoreCancelled = true)
    public void onAirBlastArrowPush(AbilityVelocityAffectEntityEvent e) {
        if (!(e.getAbility() instanceof AirBlast airBlast) || !(e.getAffected() instanceof AbstractArrow arrow)) {
            return;
        }
        if (arrow.hasMetadata(AIR_BLAST_ARROW) && airBlast.getPlayer().equals(arrow.getShooter())) {
            e.setCancelled(true);
        }
    }

    /**
     * Holds an AirStream in front of terrain instead of letting it end there, so it keeps carrying what it grabbed.
     *
     * @param e The event.
     */
    @EventHandler
    public void onAirStreamProgress(AbilityProgressEvent e) {
        if (!(e.getAbility() instanceof AirStream airStream) || airStream.isRemoved()) {
            return;
        }
        Location current = airStream.getCurrentLoc();
        Vector direction = airStream.getDirection();
        if (Objects.isNull(current) || Objects.isNull(direction)) {
            return;
        }

        // AirStream ends the moment its next step enters a solid block, which happens almost instantly when aiming at
        // someone standing on the ground. Stepping it back here makes the next step land on this same spot instead
        Vector step = direction.clone().multiply(airStream.getSpeed());
        if (!airStream.isTransparent(current.clone().add(step).getBlock())) {
            airStream.setCurrentLoc(current.clone().subtract(step));
        }
    }

    /**
     * Registers the initial position of a fire ability as a fire source immediately on start,
     * before the per-tick scheduler can pick it up. This eliminates the 1-tick gap on the
     * first frame of a new ability.
     */
    @EventHandler(ignoreCancelled = true)
    public void onFireAbilityStart(AbilityStartEvent e) {
        if (!(e.getAbility() instanceof FireAbility)) {
            return;
        }
        Player player = e.getAbility().getPlayer();
        if (Objects.isNull(player)) {
            return;
        }
        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap) || ap.getFireType() == FireType.DEFAULT) {
            return;
        }
        FireType ft = ap.getFireType();
        for (Location loc : ((FireAbility) e.getAbility()).getLocations()) {
            if (Objects.isNull(loc)) {
                continue;
            }
            FireParticleListener.registerFireSource(loc, ft);
            FireParticleListener.registerFireSource(loc.clone().add(0, 1, 0), ft);
        }
    }

    /**
     * Prevents bending abilities from progressing when the player is in a restricted zone.
     * Passive abilities are always exempt.
     */
    @EventHandler
    public void onAbilityProgressInRestrictedZone(AbilityProgressEvent e) {
        if (e.getAbility() instanceof PassiveAbility) {
            return;
        }
        Player player = e.getAbility().getPlayer();
        if (Objects.isNull(player)) {
            return;
        }
        // A laid RootSnare trap stays put wherever its caster goes, so only its own location matters
        boolean placedTrap = e.getAbility() instanceof RootSnare rootSnare && rootSnare.isPlacedTrap();
        if (!placedTrap && isBendingRestricted(player, player.getLocation())) {
            e.getAbility().remove();
            return;
        }
        // Kill abilities whose effect has traveled into a bending-disabled dominion
        Location abilityLoc = e.getAbility().getLocation();
        if (Objects.nonNull(abilityLoc) && AranarthBendingUtils.isBendingBlockedAtLocation(player, abilityLoc)) {
            e.getAbility().remove();
        }
    }

    /**
     * Tracks the raw physical sneak state before any cancellation so that shop and shulker
     * handlers can check the real key-press even when the event is cancelled by the bending
     * restriction below.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerSneakTrack(PlayerToggleSneakEvent e) {
        AranarthUtils.setPhysicallySneaking(e.getPlayer().getUniqueId(), e.isSneaking());
        if (e.isSneaking()) {
            restrictedSneakers.remove(e.getPlayer().getUniqueId());
        }
    }

    /**
     * Makes the player crouch, or stand back up, when their sneak was only cancelled to keep it from bending. It runs after
     * every other handler, as ProjectKorra reads the state from before the key press.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRestrictedSneak(PlayerToggleSneakEvent e) {
        Player player = e.getPlayer();
        if (e.isSneaking()) {
            if (restrictedSneakers.contains(player.getUniqueId())) {
                player.setSneaking(true);
            }
        } else if (restrictedSneakers.remove(player.getUniqueId())) {
            player.setSneaking(false);
        }
    }

    /**
     * Clears the sneak state and the last combo hit of a leaving player.
     *
     * @param e The event.
     */
    @EventHandler
    public void onPlayerQuitClearSneak(PlayerQuitEvent e) {
        AranarthUtils.setPhysicallySneaking(e.getPlayer().getUniqueId(), false);
        restrictedSneakers.remove(e.getPlayer().getUniqueId());
        ComboHitUtils.clear(e.getPlayer().getUniqueId());
    }

    /**
     * Determines if the player is sneaking and may use that sneak for bending.
     */
    private boolean isSneakingToBend(Player player) {
        return player.isSneaking() && !restrictedSneakers.contains(player.getUniqueId());
    }

    /**
     * Counts a left-click that hits an entity as a combo step, which PK misses.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAttackComboStep(PrePlayerAttackEntityEvent e) {
        ComboHitUtils.recordHit(e);
    }

    /**
     * Keeps PK from matching a click that already counted as a hit while it handles the same click again.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractHideComboHit(PlayerInteractEvent e) {
        ComboHitUtils.hideRecordedHit(e);
    }

    /**
     * Removes the duplicate combo step PK recorded for a click that already counted as a hit.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteractRestoreComboHit(PlayerInteractEvent e) {
        ComboHitUtils.restoreRecordedHit(e);
    }

    /**
     * Applies combo aliases to the click PK just recorded, so FrostBreath can stand in for IceBreath in combos.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteractComboAlias(PlayerInteractEvent e) {
        ComboAliasUtils.applyAliases(e.getPlayer());
    }

    /**
     * Handles starting or dropping an Ardent wearer's Shrapnel charge when they toggle sneak.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onArdentShrapnelSneak(PlayerToggleSneakEvent e) {
        ArdentArmorUtils.handleShrapnelSneak(e.getPlayer(), e.isSneaking());
    }

    /**
     * Handles raising MagneticField with a double-tap of sneak while looking up, and lowering it when sneak is released.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMagneticFieldSneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking()) {
            MagneticField.handleSneakPress(e.getPlayer());
        } else {
            MagneticField.handleSneakRelease(e.getPlayer());
        }
    }

    /**
     * Applies combo aliases to the sneak PK just recorded, so FrostBreath can stand in for IceBreath in combos.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onSneakComboAlias(PlayerToggleSneakEvent e) {
        ComboAliasUtils.applyAliases(e.getPlayer());
    }

    /**
     * Clears stale AirBlast origins when a player enters a restricted zone.
     * Without this, particles persist if the player sourced outside and walked in.
     */
    @EventHandler(ignoreCancelled = true)
    public void onPlayerMoveClearAirBlastOrigin(PlayerMoveEvent e) {
        if (!airBlastHasOrigin(e.getPlayer())) {
            return;
        }
        if (isBendingRestricted(e.getPlayer(), e.getTo())) {
            airBlastClearOrigin(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPlayerSneak(PlayerToggleSneakEvent e) {
        Player player = e.getPlayer();
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bendingPlayer)) {
            return;
        }

        CoreAbility ability = bendingPlayer.getBoundAbility();
        String abilityName = bendingPlayer.getBoundAbilityName();

        // Sneaking while riding a JetStream - cancel so PK cannot activate the bound ability, and tapping sneak ends the stream
        JetStream jetStream = CoreAbility.getAbility(player, JetStream.class);
        if (Objects.nonNull(jetStream) && jetStream.isCasterRiding()) {
            e.setCancelled(true);
            if (e.isSneaking()) {
                jetStream.onSneakPress();
            }
            return;
        }

        // Tapping sneak mid-ride ends SandRide, cancelled so the press cannot start anything else
        SandRide sandRide = SandRide.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(sandRide)) {
            e.setCancelled(true);
            if (e.isSneaking()) {
                sandRide.remove();
            }
            return;
        }

        // Tapping sneak mid-ride ends RootRide, cancelled so the press cannot start anything else
        RootRide rootRide = RootRide.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(rootRide) && rootRide.isRiding()) {
            e.setCancelled(true);
            if (e.isSneaking()) {
                rootRide.remove();
            }
            return;
        }

        // Sneak press during FIRING - cancel so PK cannot activate IceSpike via SHIFT_DOWN
        if (e.isSneaking()) {
            IceDiscs iceDiscs = IceDiscs.getActiveInstance(player.getUniqueId());
            if (Objects.nonNull(iceDiscs) && iceDiscs.getPhase() == IceDiscs.Phase.FIRING) {
                e.setCancelled(true);
                return;
            }
        }

        // Sneak release
        if (!e.isSneaking()) {
            IceDiscs iceDiscs = IceDiscs.getActiveInstance(player.getUniqueId());
            if (Objects.nonNull(iceDiscs) && iceDiscs.getPhase() == IceDiscs.Phase.CHARGING) {
                iceDiscs.cancelWithCooldown();
                return;
            }
            MoltenBlast moltenBlastSneak = MoltenBlast.getActiveInstance(player.getUniqueId());
            if (Objects.nonNull(moltenBlastSneak)) {
                MoltenBlast.Phase p = moltenBlastSneak.getPhase();
                if (p == MoltenBlast.Phase.CHARGING || p == MoltenBlast.Phase.GRABBED) {
                    moltenBlastSneak.onSneakRelease();
                    return;
                }
            }
            RootSnare rootSnareRelease = RootSnare.getActiveInstance(player.getUniqueId());
            if (Objects.nonNull(rootSnareRelease)) {
                rootSnareRelease.onSneakRelease();
                return;
            }
            PetalStorm petalStormRelease = PetalStorm.getActiveInstance(player.getUniqueId());
            if (Objects.nonNull(petalStormRelease) && petalStormRelease.getPhase() == PetalStorm.Phase.FIRING) {
                petalStormRelease.onSneakRelease();
                return;
            }
            PetalRush petalRushRelease = PetalRush.getActiveInstance(player.getUniqueId());
            if (Objects.nonNull(petalRushRelease) && petalRushRelease.getPhase() == PetalRush.Phase.CHARGING) {
                petalRushRelease.onSneakRelease();
                return;
            }
            PetalShots petalShotsRelease = PetalShots.getActiveInstance(player.getUniqueId());
            if (Objects.nonNull(petalShotsRelease) && petalShotsRelease.getPhase() == PetalShots.Phase.SOURCING) {
                petalShotsRelease.onSneakRelease();
                return;
            }
            ElectricStrike electricStrikeRelease = ElectricStrike.getActiveInstance(player.getUniqueId());
            if (Objects.nonNull(electricStrikeRelease) && electricStrikeRelease.getPhase() == ElectricStrike.Phase.CHARGING) {
                electricStrikeRelease.onSneakRelease();
                return;
            }
            if (abilityName.equalsIgnoreCase("earthsmash")) {
                MoltenBlast.markEarthSmashSneak(player.getUniqueId());
            }
            if (abilityName.equalsIgnoreCase("raiseearth")
                    && EarthRush.hasRecentShockwaveSneak(player.getUniqueId())
                    && !EarthRush.hasActiveInstance(player.getUniqueId())) {
                EarthRush.markRaiseEarthTransition(player.getUniqueId());
            }
            PastLives pastLivesRelease = PastLives.getActiveInstance(player.getUniqueId());
            if (Objects.nonNull(pastLivesRelease)) {
                pastLivesRelease.onSneakRelease();
            }
            Stance stanceRelease = Stance.getActiveInstance(player.getUniqueId());
            if (Objects.nonNull(stanceRelease)) {
                stanceRelease.onSneakRelease();
            }
        }

        if (e.isSneaking()) {
            if (BloodGrip.isControlled(player.getUniqueId())) {
                e.setCancelled(true);
                return;
            }
            if (isBendingRestricted(player, player.getLocation())) {
                // Cancelling the sneak also blocks the vanilla dismount, so stand sitting players up manually
                if (SitUtils.isSitting(player)) {
                    SitUtils.standUp(player);
                }
                // Cancel the sneak-press event to prevent PK from sourcing abilities, while onRestrictedSneak still makes
                // the player crouch. Also clear any stale AirBlast origin so particles don't persist
                airBlastClearOrigin(player);
                restrictedSneakers.add(player.getUniqueId());
                e.setCancelled(true);
                return;
            }
        } else if (restrictedSneakers.contains(player.getUniqueId())
                || (isBendingRestricted(player, player.getLocation()) && !player.isSneaking())) {
            // PK never saw the press, so it must not see the release either, also when the player has since left the
            // restricted area. A press that was cancelled for another reason leaves isSneaking() false, which PK would
            // mistake for a new press and source an AirBlast
            airBlastClearOrigin(player);
            e.setCancelled(true);
            return;
        }

        if (e.isSneaking() && player.getGameMode() == GameMode.SURVIVAL) {
            // Elven Ingrained starts Regrowth from a slot with no ability bound, while Regrowth is bound to another. It runs
            // before the weapon check, which always fails when nothing is bound to the selected slot
            if (Objects.isNull(ability)) {
                Regrowth.startIngrained(player);
                return;
            }
            if (!bendingPlayer.canCurrentlyBendWithWeapons()) {
                return;
            }
            // Airbending
            if (ability instanceof AirAbility && bendingPlayer.isElementToggled(Element.AIR)) {
                if (ability instanceof SpiritualAbility) {
                    if (abilityName.equalsIgnoreCase("astralprojection")) {
                        // Guard: do not start a new projection while already projecting
                        if (!AstralProjection.isProjecting(player.getUniqueId())) {
                            new AstralProjection(e.getPlayer());
                        }
                    } else if (abilityName.equalsIgnoreCase("astralshot")) {
                        new AstralShot(player);
                    } else if (abilityName.equalsIgnoreCase("angeredspirits")) {
                        if (!AngeredSpirits.hasActiveInstance(player.getUniqueId())) {
                            new AngeredSpirits(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("energyburst")) {
                        if (!EnergyBurst.hasActiveInstance(player.getUniqueId())) {
                            new EnergyBurst(player);
                        }
                    }
                } else if (ability instanceof SoundAbility) {
                    if (abilityName.equalsIgnoreCase("sonicboom")) {
                        new SonicBoom(player);
                    } else if (abilityName.equalsIgnoreCase("amplification")) {
                        if (!CoreAbility.hasAbility(player, Amplification.class)) {
                            new Amplification(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("deafeningscream")) {
                        if (!CoreAbility.hasAbility(player, DeafeningScream.class)) {
                            new DeafeningScream(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("sonicpulse")) {
                        if (!CoreAbility.hasAbility(player, SonicPulse.class)) {
                            new SonicPulse(player);
                        }
                    }
                }
            } else if (ability instanceof WaterAbility && bendingPlayer.isElementToggled(Element.WATER)) {
                // Waterbending
                if (ability instanceof HealingAbility) {
                    if (abilityName.equalsIgnoreCase("healinghelix")) {
                        if (!HealingHelix.hasActiveInstance(player.getUniqueId())) {
                            new HealingHelix(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("corruptinghelix")) {
                        if (!CorruptingHelix.hasActiveInstance(player.getUniqueId())) {
                            new CorruptingHelix(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("mendingwaters")) {
                        if (!MendingWaters.hasActiveInstance(player.getUniqueId())) {
                            new MendingWaters(player);
                        }
                    }
                } else if (ability instanceof BloodAbility) {
                    if (abilityName.equalsIgnoreCase("bloodgrip")) {
                        if (!BloodGrip.hasActiveInstance(player.getUniqueId())) {
                            new BloodGrip(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("bloodfreeze")) {
                        if (!BloodFreeze.hasActiveInstance(player.getUniqueId())) {
                            new BloodFreeze(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("disalignment")) {
                        if (!Disalignment.hasActiveInstance(player.getUniqueId())) {
                            new Disalignment(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("liferip")) {
                        if (!LifeRip.hasActiveInstance(player.getUniqueId())) {
                            new LifeRip(player);
                        }
                    }
                } else if (ability instanceof PlantAbility) {
                    if (abilityName.equalsIgnoreCase("vinewhip")) {
                        // Guard: only one active instance per player
                        if (!VineWhip.hasActiveInstance(e.getPlayer().getUniqueId())) {
                            new VineWhip(e.getPlayer());
                        }
                    } else if (abilityName.equalsIgnoreCase("rootsnare")) {
                        if (!RootSnare.hasActiveInstance(player.getUniqueId())) {
                            new RootSnare(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("razorleaves")) {
                        RazorLeaves existing = RazorLeaves.getActiveInstance(player.getUniqueId());
                        if (Objects.isNull(existing)) {
                            new RazorLeaves(player);
                        } else {
                            // Re-source in SOURCED phase; ignored in CASTING phase
                            existing.onSneak();
                        }
                    } else if (abilityName.equalsIgnoreCase("spores")) {
                        if (!Spores.hasActiveInstance(player.getUniqueId())) {
                            new Spores(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("petalrush")) {
                        if (!PetalRush.hasActiveInstance(player.getUniqueId())) {
                            new PetalRush(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("petalshots")) {
                        if (!PetalShots.hasActiveInstance(player.getUniqueId())) {
                            new PetalShots(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("sapstrike")) {
                        if (!SapStrike.hasActiveInstance(player.getUniqueId())) {
                            new SapStrike(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("rootrush")) {
                        if (!RootRush.hasActiveInstance(player.getUniqueId())) {
                            new RootRush(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("rootride")) {
                        if (!RootRide.hasActiveInstance(player.getUniqueId())) {
                            new RootRide(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("regrowth")) {
                        if (!Regrowth.hasActiveInstance(player.getUniqueId())) {
                            new Regrowth(player);
                        }
                    }
                }
            } else if (ability instanceof FireAbility && bendingPlayer.isElementToggled(Element.FIRE)) {
                // Firebending
                if (abilityName.equalsIgnoreCase("barrage")) {
                    if (!Barrage.hasActiveInstance(player.getUniqueId())) {
                        new Barrage(player);
                    }
                } else if (abilityName.equalsIgnoreCase("combustivestrike")) {
                    if (!CombustiveStrike.hasActiveInstance(player.getUniqueId())) {
                        new CombustiveStrike(player);
                    }
                } else if (abilityName.equalsIgnoreCase("noxiousfumes")) {
                    if (!NoxiousFumes.hasActiveInstance(player.getUniqueId())) {
                        new NoxiousFumes(player);
                    }
                } else if (abilityName.equalsIgnoreCase("jolt")) {
                    if (!Jolt.hasActiveInstance(player.getUniqueId())) {
                        Jolt.markPendingCharge(player.getUniqueId());
                        new Jolt(player);
                    }
                } else if (abilityName.equalsIgnoreCase("electricstrike")) {
                    if (!ElectricStrike.hasActiveInstance(player.getUniqueId())) {
                        ElectricStrike.markPendingCharge(player.getUniqueId());
                        new ElectricStrike(player);
                    }
                } else if (abilityName.equalsIgnoreCase("lightning")) {
                    new Lightning(player);
                } else if (abilityName.equalsIgnoreCase("lightningburst")) {
                    if (!LightningBurst.hasActiveInstance(player.getUniqueId())) {
                        new LightningBurst(player);
                    }
                }
            } else if (ability instanceof EarthAbility && bendingPlayer.isElementToggled(Element.EARTH)) {
                // Earthbending
                if (ability instanceof SandAbility) {
                    if (abilityName.equalsIgnoreCase("sandstorm")) {
                        Sandstorm sandstorm = Sandstorm.getActiveInstance(player.getUniqueId());
                        if (Objects.nonNull(sandstorm)) {
                            sandstorm.startCasting();
                        }
                    } else if (abilityName.equalsIgnoreCase("sandwave")) {
                        if (!SandWave.hasActiveInstance(player.getUniqueId())) {
                            Block target = player.getTargetBlock(null, 5);
                            if (Objects.nonNull(target) && EarthAbility.isSandbendable(player, target.getType())) {
                                SandWave.setPendingSource(player.getUniqueId(), target);
                            }
                        }
                    } else if (abilityName.equalsIgnoreCase("sandride")) {
                        SandRide.selectSource(player);
                    }
                } else if (ability instanceof LavaAbility) {
                    if (abilityName.equalsIgnoreCase("magmaglaives")) {
                        if (!MagmaGlaives.hasActiveInstance(player.getUniqueId())) {
                            new MagmaGlaives(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("eruption")) {
                        if (!Eruption.hasActiveInstance(player.getUniqueId())) {
                            new Eruption(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("magmawave")) {
                        // Tap sneak selects a nearby lava source; left-click fires the wave.
                        if (!MagmaWave.hasActiveInstance(player.getUniqueId())
                                && !bendingPlayer.isOnCooldown("MagmaWave")) {
                            MagmaWave.trySelectSource(player);
                        }
                    } else if (abilityName.equalsIgnoreCase("lavaflow")) {
                        // MoltenBlast sneak-press path: player held sneak on EarthSmash, released it
                        // (or switched first), then presses sneak again on LavaFlow within the window.
                        // This is the reliable fallback when no slot-change-while-sneaking event fired.
                        if (!MoltenBlast.hasActiveInstance(player.getUniqueId())
                                && MoltenBlast.hasRecentEarthSmashSneak(player.getUniqueId())) {
                            new MoltenBlast(player);
                            return;
                        }
                    } else if (abilityName.equalsIgnoreCase("lavathrow")) {
                        MoltenBlast moltenBlastGrab = MoltenBlast.getActiveInstance(player.getUniqueId());
                        if (Objects.nonNull(moltenBlastGrab) && moltenBlastGrab.getPhase() == MoltenBlast.Phase.LIFTED) {
                            moltenBlastGrab.grab();
                            return;
                        }
                    }
                } else if (abilityName.equalsIgnoreCase("cablewhip")) {
                    if (!CableWhip.hasActiveInstance(player.getUniqueId())) {
                        new CableWhip(player);
                    }
                } else if (abilityName.equalsIgnoreCase("metalshred")) {
                    if (!MetalShred.hasActiveInstance(player.getUniqueId())) {
                        new MetalShred(player);
                    }
                } else if (abilityName.equalsIgnoreCase("metalshots")) {
                    MetalShots existing = MetalShots.getActiveInstance(player.getUniqueId());
                    if (Objects.nonNull(existing)) {
                        existing.onSneak();
                    } else {
                        new MetalShots(player);
                    }
                } else if (abilityName.equalsIgnoreCase("metalblade")) {
                    if (!MetalBlade.hasActiveInstance(player.getUniqueId())) {
                        new MetalBlade(player);
                    }
                } else if (abilityName.equalsIgnoreCase("cablethrash")) {
                    if (!CableThrash.hasActiveInstance(player.getUniqueId())) {
                        new CableThrash(player);
                    }
                } else if (abilityName.equalsIgnoreCase("shockwave")) {
                    EarthRush.markShockwaveSneak(player.getUniqueId());
                } else if (abilityName.equalsIgnoreCase("raiseearth")
                        && !EarthRush.hasActiveInstance(player.getUniqueId())
                        && EarthRush.canCreateShot(player.getUniqueId())) {
                    // Add cooldown before constructing so PK cannot activate RaiseEarth this tick
                    bendingPlayer.addCooldown("RaiseEarth", 1000L);
                    EarthRush.markListenerTriggered(player.getUniqueId());
                    new EarthRush(player);
                    return;
                } else if (abilityName.equalsIgnoreCase("earthtunnel") || abilityName.equalsIgnoreCase("collapse")) {
                    e.setCancelled(AranarthBendingUtils.preventAbilityNearDominion(player));
                }
            } else if (ability instanceof ChiAbility) {
                // Chiblocking
                if (abilityName.equalsIgnoreCase("highjump") && !HighJump.hasActiveInstance(player.getUniqueId())) {
                    boolean isOnGround = player.getLocation().getBlock()
                            .getRelative(BlockFace.DOWN).getType().isSolid();
                    if (isOnGround) {
                        new HighJump(player, HighJump.JumpType.EVADE);
                    } else {
                        new HighJump(player, HighJump.JumpType.DOUBLEJUMP);
                    }
                } else if (abilityName.equalsIgnoreCase("stance")) {
                    Stance existingStance = Stance.getActiveInstance(player.getUniqueId());
                    if (Objects.isNull(existingStance)) {
                        new Stance(player);
                    } else {
                        existingStance.openMenu();
                    }
                }
            } else if (ability instanceof AvatarAbility && bendingPlayer.isElementToggled(Element.AVATAR)) {
                // Avatar abilities
                if (abilityName.equalsIgnoreCase("pastlives")) {
                    PastLives existingPastLives = PastLives.getActiveInstance(player.getUniqueId());
                    if (Objects.isNull(existingPastLives)) {
                        new PastLives(player);
                    } else {
                        existingPastLives.onSneakPress();
                    }
                } else if (abilityName.equalsIgnoreCase("lightofraava")) {
                    if (!CoreAbility.hasAbility(player, LightOfRaava.class)) {
                        new LightOfRaava(player);
                    }
                }
            }
        }
    }

    /**
     * Handles left-click activation for AstralProjection sub-abilities and VineWhip firing.
     */
    @EventHandler
    public void onLeftClick(PlayerAnimationEvent e) {
        if (e.getAnimationType() != PlayerAnimationType.ARM_SWING) {
            return;
        }
        Player player = e.getPlayer();

        if (BloodGrip.isControlled(player.getUniqueId())) {
            return;
        }
        // The arm swing that follows a throw of Mai's Knives is not a left-click
        if (KnivesRelicUtils.isThrowClick(player)) {
            return;
        }

        // SandRide: left-clicking mid-ride ends it
        SandRide sandRide = SandRide.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(sandRide)) {
            sandRide.remove();
            return;
        }

        // RootRide: left-clicking ends it, whether the roots are still gathering or already carrying the player
        RootRide rootRide = RootRide.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(rootRide)) {
            rootRide.remove();
            return;
        }

        // MagneticField: left-clicking while looking down with the field up swaps Pull and Repel
        if (MagneticField.handleLeftClick(player)) {
            return;
        }

        // Ardent Shrapnel only fires from a slot with no ability bound, so it never competes with a bound ability
        if (ArdentArmorUtils.handleShrapnelClick(player)) {
            return;
        }

        // AstralProjection sub-ability activation (Slot 0 = Aura, 1 = Scream, 2 = Possess)
        if (AstralProjection.isProjecting(player.getUniqueId())) {
            AstralProjection projection = AstralProjection.getActiveProjection(player.getUniqueId());
            switch (player.getInventory().getHeldItemSlot()) {
                case 0 -> projection.activateAura();
                case 1 -> projection.activateScream();
                case 2 -> projection.activatePossess();
            }
            return;
        }

        // BloodGrip: left-click while controlling flings the target in the look direction
        BloodGrip bloodGrip = BloodGrip.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(bloodGrip)) {
            bloodGrip.onLeftClick();
            return;
        }

        // Disalignment: left-click while charged applies the disalignment to the target
        Disalignment disalignment = Disalignment.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(disalignment)) {
            disalignment.onLeftClick();
            return;
        }

        // CableWhip: left-click while ready cracks one whip in the current look direction
        CableWhip cableWhip = CableWhip.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(cableWhip)) {
            cableWhip.onLeftClick();
            return;
        }

        // MetalShred: left-click while sourced fires the coil toward the look direction
        MetalShred metalShred = MetalShred.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(metalShred)) {
            metalShred.onLeftClick();
            return;
        }

        // VineWhip: left-click while selecting fires the vine
        VineWhip vineWhip = VineWhip.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(vineWhip)) {
            vineWhip.onLeftClick();
            return;
        }

        // RazorLeaves: left-click fires a leaf in the player's current look direction
        RazorLeaves razorLeaves = RazorLeaves.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(razorLeaves)) {
            razorLeaves.onLeftClick();
            return;
        }

        // LeafScythe: left-click a plant source to confirm it or initiate the swing
        LeafScythe leafScythe = LeafScythe.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(leafScythe)) {
            leafScythe.onLeftClick();
            return;
        }
        BendingPlayer bpLeaf = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpLeaf)) {
            CoreAbility boundLeaf = bpLeaf.getBoundAbility();
            if (Objects.nonNull(boundLeaf) && boundLeaf.getName().equalsIgnoreCase("leafscythe")) {
                new LeafScythe(player);
                return;
            }
        }

        // AirSnipe: left-click with AirPunch fires the charged snipe
        AirSnipe airSnipe = AirSnipe.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(airSnipe)) {
            airSnipe.fire();
            return;
        }

        // AirCrush: left-click crushes the target, stronger the longer it was charged
        AirCrush airCrush = AirCrush.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(airCrush)) {
            airCrush.crush();
            return;
        }

        // JetBolt: block other left-click abilities during active flight
        if (JetBolt.hasActiveInstance(player.getUniqueId())) {
            return;
        }

        // JetFumes: left-click cancels active flight
        JetFumes jetFumes = JetFumes.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(jetFumes)) {
            jetFumes.onLeftClick();
            return;
        }

        // NoxiousFumes: left-click begins channeling from the READY state
        NoxiousFumes noxiousFumes = NoxiousFumes.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(noxiousFumes)) {
            noxiousFumes.startChanneling();
            return;
        }

        // Spores: left-click begins channeling from the READY state
        Spores spores = Spores.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(spores)) {
            spores.startChanneling();
            return;
        }

        // PetalStorm: left-click fires a random petal while the storm is active
        PetalStorm petalStorm = PetalStorm.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(petalStorm) && petalStorm.getPhase() == PetalStorm.Phase.FIRING) {
            petalStorm.onLeftClick();
            return;
        }

        // PetalRush: left-click sources the targeted flower while charging
        PetalRush petalRush = PetalRush.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(petalRush)) {
            petalRush.onLeftClick();
            return;
        }

        // PetalShots: left-click fires a petal once the line has reached the player
        PetalShots petalShots = PetalShots.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(petalShots)) {
            petalShots.onLeftClick();
            return;
        }

        // SapStrike: left-click extracts the sap, then fires the darts
        SapStrike sapStrike = SapStrike.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(sapStrike)) {
            sapStrike.onLeftClick();
            return;
        }

        // RootRush: left-click lashes a root out of the ground once charged
        RootRush rootRush = RootRush.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(rootRush)) {
            rootRush.onLeftClick();
            return;
        }

        // SandRing and WaterRing: left-click fires a shot out of the ring
        BendingRing bendingRing = getActiveBendingRing(player.getUniqueId());
        if (Objects.nonNull(bendingRing)) {
            bendingRing.fire();
            return;
        }

        // IceShards: left-click fires the charged shards
        IceShards iceShards = IceShards.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(iceShards)) {
            iceShards.fire();
            return;
        }

        // IceDiscs: left-click fires the next disc from the pillar
        IceDiscs iceDiscs = IceDiscs.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(iceDiscs)) {
            iceDiscs.fireDisc();
            return;
        }

        // AngeredSpirits: left-click fires the next spirit during the firing window
        AngeredSpirits angeredSpirits = AngeredSpirits.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(angeredSpirits)) {
            angeredSpirits.onLeftClick();
            return;
        }

        // Eruption: left-click during SOURCING confirms the target and begins the warm-up.
        Eruption eruption = Eruption.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(eruption)) {
            eruption.onLeftClick();
            return;
        }

        // MagmaWave: left-click fires the wave from the previously-tapped lava source.
        if (MagmaWave.hasPendingSource(player.getUniqueId())
                && !MagmaWave.hasActiveInstance(player.getUniqueId())) {
            BendingPlayer bpMagmaWave = BendingPlayer.getBendingPlayer(player);
            if (Objects.nonNull(bpMagmaWave) && bpMagmaWave.getBoundAbilityName().equalsIgnoreCase("magmawave")) {
                new MagmaWave(player);
                return;
            }
        }

        // RootSnare: left-click crushes everything the held snare roots, otherwise picks ground connected to a tree for the next trap
        BendingPlayer bpRootSnare = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpRootSnare) && bpRootSnare.getBoundAbilityName().equalsIgnoreCase("rootsnare")
                && bpRootSnare.isElementToggled(Element.WATER)) {
            RootSnare rootSnareClick = RootSnare.getActiveInstance(player.getUniqueId());
            if (Objects.nonNull(rootSnareClick)) {
                rootSnareClick.onLeftClick();
            } else {
                RootSnare.trySelectTrapSource(player);
            }
            return;
        }

        // MagmaGlaives: left-click fires the next glaive (right first, then left)
        MagmaGlaives magmaGlaives = MagmaGlaives.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(magmaGlaives)) {
            magmaGlaives.onLeftClick();
            return;
        }

        // EarthRush: left-click with RaiseEarth equipped fires the loaded boulder
        EarthRush earthRush = EarthRush.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(earthRush) && earthRush.getPhase() == EarthRush.Phase.LOADED) {
            earthRush.fire();
            return;
        }

        // MoltenBlast: left-click with LavaThrow equipped fires the heated ball
        MoltenBlast moltenBlast = MoltenBlast.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(moltenBlast)) {
            moltenBlast.fire();
            return;
        }

        // MetalShots: left-click fires a projectile from the first available floating source block
        MetalShots metalShots = MetalShots.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(metalShots)) {
            metalShots.onLeftClick();
            return;
        }

        // HighJump: left-click to jump straight up (or lunge forward while sprinting/in water)
        BendingPlayer bpChi = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpChi) && bpChi.getBoundAbilityName().equalsIgnoreCase("highjump")
                && !HighJump.hasActiveInstance(player.getUniqueId())) {
            if (player.isSprinting() || player.isInWater()) {
                new HighJump(player, HighJump.JumpType.LUNGE);
            } else {
                new HighJump(player, HighJump.JumpType.JUMP);
            }
            return;
        }

        // Jolt: left-click fires the charged lightning bolt
        Jolt jolt = Jolt.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(jolt)) {
            jolt.onLeftClick();
            return;
        }

        // Discharge: left-click fires a branching lightning bolt in the player's look direction
        BendingPlayer bpDischarge = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpDischarge) && bpDischarge.getBoundAbilityName().equalsIgnoreCase("discharge")
                && bpDischarge.isElementToggled(Element.FIRE)
                && !Discharge.hasActiveInstance(player.getUniqueId())) {
            new Discharge(player);
            return;
        }

        // Static: left-click fires a chaining bolt of static electricity
        BendingPlayer bpStatic = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpStatic) && bpStatic.getBoundAbilityName().equalsIgnoreCase("static")
                && bpStatic.isElementToggled(Element.FIRE)
                && !Static.hasActiveInstance(player.getUniqueId())) {
            new Static(player);
            return;
        }

        // DaggerThrow: left-click fires one aimed dagger; rapid clicks throw up to 5 in succession
        BendingPlayer bpDaggerThrow = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpDaggerThrow) && bpDaggerThrow.getBoundAbilityName().equalsIgnoreCase("daggerthrow")) {
            new DaggerThrow(player);
            return;
        }

        // DaggerVolley: instant left-click fire - advances the 3 - 6 - 9 arrow cycle
        BendingPlayer bpDaggerVolley = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpDaggerVolley) && bpDaggerVolley.getBoundAbilityName().equalsIgnoreCase("daggervolley")) {
            new DaggerVolley(player);
            return;
        }

        // MetalStrips: instant left-click fire - one iron ingot per shot
        BendingPlayer bpMetal = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpMetal) && bpMetal.getBoundAbilityName().equalsIgnoreCase("metalstrips")
                && bpMetal.isElementToggled(Element.EARTH)) {
            MetalStrips.markLeftClick(player.getUniqueId());
            new MetalStrips(player);
            return;
        }

        // SonicClap: instant left-click fire
        BendingPlayer bpClap = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpClap) && bpClap.getBoundAbilityName().equalsIgnoreCase("sonicclap")
                && bpClap.isElementToggled(Element.AIR)) {
            new SonicClap(player);
            return;
        }

        // Tremorsense: sneak + left-click on an unbound slot reveals the smoke and starts the earth passive's entity glow.
        // It takes priority over Illumination, so an Avatar only lights Illumination while Earth is toggled off.
        // An element counts as toggled on even for players who do not have it, so having Earth is checked as well
        BendingPlayer bpTremorsense = BendingPlayer.getBendingPlayer(player);
        boolean tremorsenseClicked = isSneakingToBend(player) && Objects.nonNull(bpTremorsense) && Tremorsense.isSlotFree(bpTremorsense);
        if (tremorsenseClicked && bpTremorsense.hasElement(Element.EARTH) && bpTremorsense.isElementToggled(Element.EARTH)) {
            Tremorsense.onLeftClick(player);
            return;
        }

        // Illumination: sneak + left-click on an unbound slot lights the fire passive or makes it brighter
        BendingPlayer bpIllumination = BendingPlayer.getBendingPlayer(player);
        if (isSneakingToBend(player) && Objects.nonNull(bpIllumination) && Illumination.isSlotFree(bpIllumination)) {
            Illumination.onLeftClick(player);
            return;
        }
        if (tremorsenseClicked) {
            return;
        }

        // Burial: left-click while sneaking fires the crevice toward the target
        BendingPlayer bpBurial = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpBurial) && bpBurial.getBoundAbilityName().equalsIgnoreCase("burial")
                && bpBurial.isElementToggled(Element.EARTH)
                && player.isSneaking()
                && !Burial.hasActiveInstance(player.getUniqueId())) {
            new Burial(player);
            return;
        }

        // Crumble: left-click stomps an earth source, then holding and releasing sneak crumbles it
        BendingPlayer bpCrumble = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpCrumble) && bpCrumble.getBoundAbilityName().equalsIgnoreCase("crumble")
                && !Crumble.hasActiveInstance(player.getUniqueId())) {
            new Crumble(player);
            return;
        }

        // SandWave: left-click launches the wave from a previously sneaked source
        if (SandWave.hasPendingSource(player.getUniqueId())) {
            BendingPlayer bp = BendingPlayer.getBendingPlayer(player);
            if (Objects.nonNull(bp) && bp.getBoundAbilityName().equalsIgnoreCase("sandwave")
                    && !SandWave.hasActiveInstance(player.getUniqueId())) {
                Block sourceBlock = SandWave.getPendingSource(player.getUniqueId());
                SandWave.clearPendingSource(player.getUniqueId());
                new SandWave(player, sourceBlock);
            }
        }

        // SandRide: left-click raises the wave from a previously sneaked source and starts the ride
        if (SandRide.hasPendingSource(player.getUniqueId())) {
            BendingPlayer bpSandRide = BendingPlayer.getBendingPlayer(player);
            if (Objects.nonNull(bpSandRide) && bpSandRide.getBoundAbilityName().equalsIgnoreCase("sandride")) {
                Block sourceBlock = SandRide.getPendingSource(player.getUniqueId());
                SandRide.clearPendingSource(player.getUniqueId());
                new SandRide(player, sourceBlock);
                return;
            }
        }

        // MendingWaters: left-click fires a water projectile while the ability is active
        MendingWaters mendingWaters = MendingWaters.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(mendingWaters)) {
            mendingWaters.onLeftClick();
            return;
        }

        // HealingHelix: left-click aims at a water/ice/snow block to register it as the source
        if (!HealingHelix.hasActiveInstance(player.getUniqueId())) {
            BendingPlayer bpHelix = BendingPlayer.getBendingPlayer(player);
            if (Objects.nonNull(bpHelix) && bpHelix.getBoundAbilityName().equalsIgnoreCase("healinghelix")) {
                Block sourceBlock = player.getTargetBlockExact(5, FluidCollisionMode.ALWAYS);
                if (Objects.nonNull(sourceBlock)) {
                    HealingHelix.trySelectSource(player, sourceBlock);
                }
            }
        }

        // CorruptingHelix: left-click aims at a water/ice/snow block to register it as the source
        if (!CorruptingHelix.hasActiveInstance(player.getUniqueId())) {
            BendingPlayer bpCorrupting = BendingPlayer.getBendingPlayer(player);
            if (Objects.nonNull(bpCorrupting) && bpCorrupting.getBoundAbilityName().equalsIgnoreCase("corruptinghelix")) {
                Block sourceBlock = player.getTargetBlockExact(5, FluidCollisionMode.ALWAYS);
                if (Objects.nonNull(sourceBlock)) {
                    CorruptingHelix.trySelectSource(player, sourceBlock);
                }
            }
        }

        // MendingWaters: left-click aims at a water/ice/snow block to register it as the source
        if (!MendingWaters.hasActiveInstance(player.getUniqueId())) {
            BendingPlayer bpMending = BendingPlayer.getBendingPlayer(player);
            if (Objects.nonNull(bpMending) && bpMending.getBoundAbilityName().equalsIgnoreCase("mendingwaters")) {
                Block sourceBlock = player.getTargetBlockExact(5, FluidCollisionMode.ALWAYS);
                if (Objects.nonNull(sourceBlock)) {
                    MendingWaters.trySelectSource(player, sourceBlock);
                }
            }
        }

        // Regrowth (crop growth)
        if (!Regrowth.hasActiveInstance(player.getUniqueId())) {
            BendingPlayer bpRegrowth = BendingPlayer.getBendingPlayer(player);
            // Elven Ingrained also selects the source from a slot with no ability bound
            if (Objects.nonNull(bpRegrowth) && (bpRegrowth.getBoundAbilityName().equalsIgnoreCase("regrowth")
                    || ElvenArmorUtils.canUseIngrained(player))) {
                Block sourceBlock = player.getTargetBlockExact(6, FluidCollisionMode.ALWAYS);
                if (Objects.nonNull(sourceBlock)) {
                    Regrowth.trySelectSource(player, sourceBlock);
                }
            }
        }
    }

    /**
     * Cancels block breaking while an ability is active.
     */
    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent e) {
        Player player = e.getPlayer();
        if (VineWhip.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (RazorLeaves.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (Sandstorm.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (IceShards.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (IceDiscs.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (Objects.nonNull(getActiveBendingRing(player.getUniqueId()))) {
            e.setCancelled(true);
            return;
        }
        if (Barrage.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (CombustiveStrike.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (NoxiousFumes.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (JetFumes.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (JetBolt.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (Spores.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (LeafScythe.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (RootSnare.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (PetalRush.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (PetalShots.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (SapStrike.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (RootRush.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (PetalStorm.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        // Left-clicking on a plant to source it should never destroy the block
        BendingPlayer bpLeafBreak = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bpLeafBreak)) {
            CoreAbility boundLeafBreak = bpLeafBreak.getBoundAbility();
            if (Objects.nonNull(boundLeafBreak) && boundLeafBreak.getName().equalsIgnoreCase("leafscythe")) {
                e.setCancelled(true);
                return;
            }
        }
        // An Ingrained Regrowth runs from a slot with no ability bound, so the held item keeps working
        Regrowth regrowth = Regrowth.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(regrowth) && !regrowth.isIngrained()) {
            e.setCancelled(true);
            return;
        }
        if (AngeredSpirits.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (EnergyBurst.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (SandWave.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (Burial.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (MagmaGlaives.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (Eruption.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (MagmaWave.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (MoltenBlast.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (CableWhip.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (MetalShred.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (MetalShots.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (MetalBlade.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (CableThrash.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (BloodGrip.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (BloodFreeze.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (LifeRip.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (HealingHelix.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (CorruptingHelix.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (MendingWaters.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        if (Jolt.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
        }
        Disalignment disalignment = Disalignment.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(disalignment) && disalignment.getPhase() != Disalignment.Phase.DISALIGNING) {
            e.setCancelled(true);
        }
    }

    /**
     * Immediately cancels an ability when the player switches to a different ability slot.
     */
    @EventHandler
    public void onSlotChange(PlayerItemHeldEvent e) {
        // In ACTIVE state it returns false, letting normal slot-change logic proceed.
        PastLives pastLives = PastLives.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(pastLives) && pastLives.onSlotChange(e.getNewSlot())) {
            return;
        }
        Stance stance = Stance.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(stance) && stance.onSlotChange(e.getNewSlot())) {
            return;
        }

        if (HealingHelix.hasActiveInstance(e.getPlayer().getUniqueId())
                || CorruptingHelix.hasActiveInstance(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        MendingWaters mendingWatersSlot = MendingWaters.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(mendingWatersSlot)) {
            mendingWatersSlot.endWithCooldown();
        }
        Jolt joltSlot = Jolt.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(joltSlot)) {
            joltSlot.endWithCooldown();
        }
        Jolt.clearPendingCharge(e.getPlayer().getUniqueId());
        ElectricStrike electricStrikeSlot = ElectricStrike.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(electricStrikeSlot) && electricStrikeSlot.getPhase() == ElectricStrike.Phase.CHARGING) {
            electricStrikeSlot.remove();
        }
        ElectricStrike.clearPendingCharge(e.getPlayer().getUniqueId());
        Lightning lightningSlot = CoreAbility.getAbility(e.getPlayer(), Lightning.class);
        if (Objects.nonNull(lightningSlot) && lightningSlot.getState() == Lightning.State.START) {
            lightningSlot.removeWithTasks();
        }
        VineWhip vineWhip = VineWhip.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(vineWhip)) {
            vineWhip.cancelInstantly();
        }
        RazorLeaves razorLeaves = RazorLeaves.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(razorLeaves)) {
            razorLeaves.endWithCooldown();
        }
        LeafScythe leafScytheSlot = LeafScythe.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(leafScytheSlot)) {
            leafScytheSlot.cancelInstantly();
        }
        Sandstorm sandstorm = Sandstorm.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(sandstorm)) {
            sandstorm.cancelFromSlotChange();
        }
        IceShards iceShards = IceShards.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(iceShards)) {
            iceShards.remove();
        }
        IceDiscs iceDiscs = IceDiscs.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(iceDiscs)) {
            iceDiscs.cancelWithCooldown();
        }
        BendingRing bendingRingSlot = getActiveBendingRing(e.getPlayer().getUniqueId());
        if (Objects.nonNull(bendingRingSlot)) {
            bendingRingSlot.onSlotChange(e.getNewSlot());
        }
        NoxiousFumes noxiousFumes = NoxiousFumes.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(noxiousFumes)) {
            noxiousFumes.endChanneling();
        }
        Spores spores = Spores.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(spores)) {
            spores.endChanneling();
        }
        RootSnare rootSnareSlot = RootSnare.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(rootSnareSlot)) {
            rootSnareSlot.cancelFromSlotChange();
        }
        PetalRush petalRushSlot = PetalRush.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(petalRushSlot)) {
            petalRushSlot.onSlotChange(e.getNewSlot());
        }
        PetalShots petalShotsSlot = PetalShots.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(petalShotsSlot)) {
            petalShotsSlot.cancelFromSlotChange();
        }
        SapStrike sapStrikeSlot = SapStrike.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(sapStrikeSlot)) {
            sapStrikeSlot.cancelFromSlotChange();
        }
        RootRush rootRushSlot = RootRush.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(rootRushSlot)) {
            rootRushSlot.cancelFromSlotChange();
        }
        RootRide rootRideSlot = RootRide.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(rootRideSlot)) {
            rootRideSlot.remove();
        }
        Regrowth regrowth = Regrowth.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(regrowth)) {
            regrowth.remove();
        }
        Regrowth.clearPendingSource(e.getPlayer().getUniqueId());
        AngeredSpirits angeredSpirits = AngeredSpirits.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(angeredSpirits)) {
            angeredSpirits.onSlotChange();
        }
        EnergyBurst energyBurst = EnergyBurst.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(energyBurst)) {
            energyBurst.onSlotChange();
        }
        CombustiveStrike combustiveStrike = CombustiveStrike.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(combustiveStrike) && combustiveStrike.getPhase() != CombustiveStrike.Phase.TRAVELING) {
            combustiveStrike.cancelInstantly();
        }
        MagmaGlaives magmaGlaives = MagmaGlaives.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(magmaGlaives)) {
            if (magmaGlaives.getPhase() == MagmaGlaives.Phase.CHARGING) {
                magmaGlaives.cancelInstantly();
            } else {
                magmaGlaives.endWithCooldown();
            }
        }
        // Slot changes during CHARGING cancel the ability
        MoltenBlast moltenBlastSlot = MoltenBlast.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(moltenBlastSlot) && moltenBlastSlot.getPhase() == MoltenBlast.Phase.CHARGING) {
            moltenBlastSlot.cancelInstantly();
        }
        Eruption eruption = Eruption.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(eruption)) {
            if (eruption.getPhase() == Eruption.Phase.SOURCING) {
                eruption.cancelInstantly();
            } else {
                eruption.endWithCooldown();
            }
        }
        MagmaWave.clearPendingSource(e.getPlayer().getUniqueId());
        RootSnare.clearPendingTrapSource(e.getPlayer().getUniqueId());
        MagmaWave magmaWave = MagmaWave.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(magmaWave)) {
            magmaWave.endWithCooldown();
        }
        CableWhip cableWhip = CableWhip.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(cableWhip)) {
            if (cableWhip.getWhipsDone() > 0) {
                cableWhip.endWithCooldown();
            } else {
                cableWhip.cancelInstantly();
            }
        }
        MetalShred metalShred = MetalShred.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(metalShred)) {
            if (metalShred.getPhase() == MetalShred.Phase.FIRING
                    || metalShred.getPhase() == MetalShred.Phase.STAYING) {
                metalShred.endWithCooldown();
            } else {
                metalShred.cancelInstantly();
            }
        }
        MetalShots metalShots = MetalShots.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(metalShots)) {
            metalShots.endWithCooldown();
        }
        // Once fully charged, MetalBlade acts like a stim and persists across slot changes
        MetalBlade metalBlade = MetalBlade.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(metalBlade) && metalBlade.getPhase() == MetalBlade.Phase.CHARGING) {
            metalBlade.cancelInstantly();
        }
        CableThrash cableThrash = CableThrash.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(cableThrash)) {
            cableThrash.endWithCooldown();
        }
        BloodGrip bloodGrip = BloodGrip.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(bloodGrip)) {
            bloodGrip.endWithCooldown();
        }
        BloodFreeze bloodFreeze = BloodFreeze.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(bloodFreeze)) {
            if (bloodFreeze.getPhase() == BloodFreeze.Phase.CHARGING) {
                bloodFreeze.remove();
            } else {
                bloodFreeze.endWithCooldown();
            }
        }
        Disalignment disalignment = Disalignment.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(disalignment) && disalignment.getPhase() != Disalignment.Phase.DISALIGNING) {
            disalignment.remove();
        }
        LifeRip lifeRip = LifeRip.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(lifeRip)) {
            lifeRip.remove();
        }
        SandWave.clearPendingSource(e.getPlayer().getUniqueId());
        SandRide.clearPendingSource(e.getPlayer().getUniqueId());
        SandRide sandRideSlot = SandRide.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(sandRideSlot)) {
            sandRideSlot.remove();
        }
        HealingHelix.clearPendingSource(e.getPlayer().getUniqueId());
        CorruptingHelix.clearPendingSource(e.getPlayer().getUniqueId());

        Burial burial = Burial.getActiveInstance(e.getPlayer().getUniqueId());
        if (Objects.nonNull(burial) && burial.getPhase() == Burial.Phase.CASTING) {
            burial.cancelInstantly();
        }
    }

    /**
     * Locks XYZ for any ability that roots the player in place.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerMoveRooted(PlayerMoveEvent e) {
        Player player = e.getPlayer();
        UUID uuid = player.getUniqueId();

        Sandstorm sandstorm = Sandstorm.getActiveInstance(uuid);
        IceShards iceShards = IceShards.getActiveInstance(uuid);
        boolean rooted = (Objects.nonNull(sandstorm) && sandstorm.isCasting())
                || (Objects.nonNull(iceShards) && iceShards.isCharging())
                || RootSnare.isSnaredPlayer(uuid)
                || RootRide.isRootedPlayer(uuid);

        if (!rooted) {
            return;
        }
        lockXYZ(e);
    }

    /**
     * Snaps the player's XYZ back to the event's from-location while preserving head rotation.
     */
    private static void lockXYZ(PlayerMoveEvent e) {
        Location to = e.getTo();
        if (Objects.isNull(to)) {
            return;
        }
        Location from = e.getFrom();
        if (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ()) {
            return;
        }
        Location locked = from.clone();
        locked.setYaw(to.getYaw());
        locked.setPitch(to.getPitch());
        e.setTo(locked);
    }

    /**
     * Prevents the projecting player from dealing any melee or projectile damage.
     * Their sub-abilities use living.damage() directly and are unaffected by this.
     */
    @EventHandler(ignoreCancelled = true)
    public void onDamageByProjector(EntityDamageByEntityEvent e) {
        Entity damager = e.getDamager();
        Player attacker = null;

        if (damager instanceof Player p) {
            attacker = p;
        } else if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            attacker = p;
        }

        if (Objects.nonNull(attacker) && AstralProjection.isProjecting(attacker.getUniqueId())
                && !AstralProjection.isSubAbilityDamaging(attacker.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    /**
     * Blocks FireJet from receiving a cooldown while the player is in the flying phase of a
     * jet combo ability (JetFumes or JetBolt). Every PK addCooldown() call fires this
     * cancellable event, so this intercepts all sources (combo manager, CoreAbility.remove(),
     * etc.) without any timing fragility. Each ability's endFlight() leaves the flying state
     * before applying the real cooldown, and remove() clears ACTIVE_INSTANCES before applying
     * cooldowns, so death/disconnect edge cases are also unaffected.
     */
    @EventHandler
    public void onFireJetCooldownDuringJetCombo(PlayerCooldownChangeEvent e) {
        if (!e.getAbility().equalsIgnoreCase("FireJet")) {
            return;
        }
        if (e.getResult() != PlayerCooldownChangeEvent.Result.ADDED) {
            return;
        }
        if (!e.isOnline()) {
            return;
        }
        Player player = (Player) e.getPlayer();
        UUID uuid = player.getUniqueId();
        JetFumes jf = JetFumes.getActiveInstance(uuid);
        if (Objects.nonNull(jf) && jf.getPhase() == JetFumes.Phase.FLYING) {
            e.setCancelled(true);
            return;
        }
        JetBolt jb = JetBolt.getActiveInstance(uuid);
        if (Objects.nonNull(jb) && !jb.isFlightEnded()) {
            e.setCancelled(true);
        }
    }

    /**
     * Ends an active BloodGrip immediately when the caster takes any damage while casting
     * or controlling, applying the cooldown and freeing the controlled target.
     */
    @EventHandler(ignoreCancelled = true)
    public void onBloodGripCasterDamaged(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player)) {
            return;
        }
        BloodGrip bloodGrip = BloodGrip.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(bloodGrip)) {
            bloodGrip.cancelFromDamage();
        }
    }

    /**
     * Ends an active BloodFreeze immediately when the caster takes any damage while casting,
     * applying the cooldown and releasing the frozen target.
     */
    @EventHandler(ignoreCancelled = true)
    public void onBloodFreezeCasterDamaged(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player)) {
            return;
        }
        BloodFreeze bloodFreeze = BloodFreeze.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(bloodFreeze)) {
            bloodFreeze.cancelFromDamage();
        }
    }

    /**
     * Handles Leafage catching plantbenders who fall near trees. It runs after ProjectKorra's own fall passives, so they
     * go first, and before mcMMO, so a fall that never hurt grants no Acrobatics XP.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLeafageLanding(EntityDamageEvent e) {
        Leafage.catchLanding(e);
    }

    /**
     * Keeps players caught in a JetStream gliding, even without an elytra equipped.
     */
    @EventHandler(ignoreCancelled = true)
    public void onJetStreamGlideToggle(EntityToggleGlideEvent e) {
        if (!e.isGliding() && JetStream.isGliding(e.getEntity().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    /**
     * Handles keeping a player gliding on Aang's Glider in the air without an Elytra.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onGliderGlideToggle(EntityToggleGlideEvent e) {
        GliderRelicUtils.handleGlideToggle(e);
    }

    /**
     * Handles noting a jump, so Aang's Glider opens once its holder is in the air and holds right-click.
     *
     * @param e The event.
     */
    @EventHandler
    public void onGliderJump(PlayerInputEvent e) {
        GliderRelicUtils.handleInput(e);
    }

    /**
     * Prevents players gliding in a JetStream from taking wall impact damage when smashing into the arena's barriers.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onJetStreamArenaWallImpact(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FLY_INTO_WALL) {
            return;
        }
        if (!e.getEntity().getWorld().getName().equals("arena")) {
            return;
        }
        if (JetStream.isGliding(e.getEntity().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    /**
     * Ends the caster's JetStream when they left-click while riding it.
     * Runs before PK's own swing handler, which then has its ability start suppressed below.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJetStreamLeftClick(PlayerSwingEvent e) {
        JetStream jetStream = CoreAbility.getAbility(e.getPlayer(), JetStream.class);
        if (Objects.nonNull(jetStream) && jetStream.isCasterRiding() && jetStream.onLeftClick()) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents the left click that ended a JetStream from also activating the caster's bound ability.
     */
    @EventHandler(ignoreCancelled = true)
    public void onJetStreamCancelClickAbilityStart(AbilityStartEvent e) {
        if (!(e.getAbility() instanceof CoreAbility ability) || ability instanceof JetStream || ability instanceof PassiveAbility) {
            return;
        }
        Player player = ability.getPlayer();
        if (Objects.isNull(player)) {
            return;
        }
        JetStream jetStream = CoreAbility.getAbility(player, JetStream.class);
        if (Objects.isNull(jetStream) || !jetStream.wasClickReleasedThisTick()) {
            return;
        }
        e.setCancelled(true);
        // Some abilities apply their cooldown before starting, and the ability could not have started while already on cooldown
        ability.getBendingPlayer().removeCooldown(ability.getName());
    }

    /**
     * Handles blocking the abilities used as inputs of SandRing and WaterRing while the ring is out, so firing the ring
     * or holding sneak does not also start SandBlast, Sandstorm, IceSpike or Torrent.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onBendingRingInputAbilityStart(AbilityStartEvent e) {
        if (!(e.getAbility() instanceof CoreAbility ability) || ability instanceof SandRing || ability instanceof WaterRing) {
            return;
        }
        Player player = ability.getPlayer();
        if (Objects.isNull(player)) {
            return;
        }
        BendingRing bendingRing = getActiveBendingRing(player.getUniqueId());
        if (Objects.isNull(bendingRing) || !bendingRing.isBlockedAbility(ability.getName())) {
            return;
        }

        e.setCancelled(true);
        // Some abilities apply their cooldown before starting, and the ability could not have started while already on cooldown
        ability.getBendingPlayer().removeCooldown(ability.getName());
    }

    /**
     * Provides the ring of the player's active SandRing or WaterRing.
     *
     * @param uuid The player's UUID.
     * @return The ring, or null if the player has neither active.
     */
    private static BendingRing getActiveBendingRing(UUID uuid) {
        SandRing sandRing = SandRing.getActiveInstance(uuid);
        if (Objects.nonNull(sandRing)) {
            return sandRing.getRing();
        }
        WaterRing waterRing = WaterRing.getActiveInstance(uuid);
        if (Objects.nonNull(waterRing)) {
            return waterRing.getRing();
        }
        return null;
    }

    /**
     * Suppresses vanilla suffocation damage for entities currently buried by Burial.
     * Manual ticking damage is applied by the ability itself instead.
     */
    @EventHandler(ignoreCancelled = true)
    public void onBurialSuffocation(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.SUFFOCATION) {
            return;
        }
        if (Burial.isBuried(e.getEntity().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    /**
     * Triggers EnergyBurst as a fall proc when the player lands with EnergyBurst bound.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnergyBurstFallProc(PlayerMoveEvent e) {
        Player player = e.getPlayer();
        UUID uuid = player.getUniqueId();
        BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bPlayer) || !bPlayer.getBoundAbilityName().equalsIgnoreCase("EnergyBurst")) {
            EnergyBurst.clearFallTracking(uuid);
            return;
        }
        if (player.isFlying() || player.isGliding() || player.isInWater() || player.isClimbing() || player.isInsideVehicle()) {
            EnergyBurst.clearFallTracking(uuid);
            return;
        }
        if (!player.isOnGround()) {
            EnergyBurst.trackFall(uuid, e.getTo(), player.getFallDistance());
            return;
        }

        float trackedDistance = EnergyBurst.consumeFall(uuid, e.getFrom());
        if (trackedDistance < 0) {
            return;
        }
        // The landing move's own drop is not yet included in the tracked distance
        float fallDistance = Math.max(player.getFallDistance(),
                trackedDistance + (float) Math.max(0, e.getFrom().getY() - e.getTo().getY()));
        if (fallDistance < EnergyBurst.getFallBurstTriggerDistance()) {
            return;
        }
        if (bPlayer.isChiBlocked() || bPlayer.isOnCooldown("EnergyBurst") || EnergyBurst.hasActiveInstance(uuid)) {
            return;
        }
        new EnergyBurst(player, fallDistance);
    }

    /**
     * Cancels an active LifeRip immediately when the user takes damage.
     */
    @EventHandler(ignoreCancelled = true)
    public void onLifeRipCasterDamaged(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player)) {
            return;
        }
        LifeRip lifeRip = LifeRip.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(lifeRip)) {
            lifeRip.cancelFromDamage();
        }
    }

    /**
     * Cancels a Disalignment charge or charged state when the caster takes damage. Has no effect
     * once the disalignment has been applied, as the effect persists independently of the caster.
     */
    @EventHandler(ignoreCancelled = true)
    public void onDisalignmentCasterDamaged(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player)) {
            return;
        }
        Disalignment disalignment = Disalignment.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(disalignment)) {
            disalignment.cancelFromDamage();
        }
    }

    /**
     * Ends HealingHelix or CorruptingHelix immediately when the caster takes any damage
     * while casting, applying the cooldown.
     */
    @EventHandler(ignoreCancelled = true)
    public void onHelixCasterDamaged(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player)) {
            return;
        }
        HealingHelix healingHelix = HealingHelix.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(healingHelix)) {
            healingHelix.cancelFromDamage();
            return;
        }
        CorruptingHelix corruptingHelix = CorruptingHelix.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(corruptingHelix)) {
            corruptingHelix.cancelFromDamage();
        }
    }

    /**
     * Suppresses lava and fire damage for the Eruption caster throughout the ability,
     * and for enemy entities that are still within the geyser's ground footprint while
     * the column is actively rising. Once entities are airborne and the column is gone
     * the suppression ends, so natural lava damage from other sources is unaffected.
     */
    @EventHandler(ignoreCancelled = true)
    public void onEruptionLavaDamage(EntityDamageEvent e) {
        EntityDamageEvent.DamageCause cause = e.getCause();
        if (cause != EntityDamageEvent.DamageCause.LAVA
                && cause != EntityDamageEvent.DamageCause.FIRE
                && cause != EntityDamageEvent.DamageCause.FIRE_TICK
                && cause != EntityDamageEvent.DamageCause.HOT_FLOOR) {
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity entity)) {
            return;
        }
        for (Eruption eruption : Eruption.getActiveInstances().values()) {
            if (eruption.isLavaProtected(entity)) {
                e.setCancelled(true);
                return;
            }
        }
    }

    /**
     * Cancels fire and lava damage to the caster of any jet combo ability (JetFumes or JetBolt)
     * while they are in active flight. JetFumes starts near a fire/lava source so the player
     * would take immediate environmental fire damage; JetBolt's combo sequence leaves a fire
     * block behind that causes FIRE_TICK damage the moment the ability activates.
     */
    @EventHandler(ignoreCancelled = true)
    public void onJetComboFireDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) {
            return;
        }
        EntityDamageEvent.DamageCause cause = e.getCause();
        if (cause != EntityDamageEvent.DamageCause.FIRE
                && cause != EntityDamageEvent.DamageCause.FIRE_TICK
                && cause != EntityDamageEvent.DamageCause.LAVA
                && cause != EntityDamageEvent.DamageCause.HOT_FLOOR) {
            return;
        }
        UUID uuid = p.getUniqueId();
        JetFumes jf = JetFumes.getActiveInstance(uuid);
        if (Objects.nonNull(jf) && jf.getPhase() == JetFumes.Phase.FLYING) {
            e.setCancelled(true);
            return;
        }
        JetBolt jb = JetBolt.getActiveInstance(uuid);
        if (Objects.nonNull(jb) && !jb.isFlightEnded()) {
            e.setCancelled(true);
        }
    }

    /**
     * Restores armor from PDC when the player joins, covering the case where the
     * server crashed while the player was mid-projection (so endAbility never ran).
     */
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        AstralProjection.restoreArmorFromPdc(e.getPlayer());
        HealingHelix.cleanupOrphanedAbsorption(e.getPlayer());
    }

    /**
     * When a mannequin belonging to a projection is damaged, the damage is transferred
     * to the projecting player and the projection ends.
     */
    @EventHandler
    public void onMannequinDamage(EntityDamageEvent e) {
        if (e.getEntityType() != EntityType.MANNEQUIN) {
            return;
        }
        if (e.getCause() == EntityDamageEvent.DamageCause.KILL) {
            return;
        }

        UUID projectorUuid = null;
        for (UUID uuid : AstralProjection.getActiveProjections().keySet()) {
            AstralProjection projection = AstralProjection.getActiveProjection(uuid);
            if (Objects.nonNull(projection.getMannequin()) && projection.getMannequin().equals(e.getEntity())) {
                projectorUuid = uuid;
                break;
            }
        }

        if (Objects.isNull(projectorUuid)) {
            return;
        }

        double damage = e.getFinalDamage();
        e.setDamage(0);

        AstralProjection projection = AstralProjection.getActiveProjection(projectorUuid);
        if (Objects.nonNull(projection)) {
            projection.endAbilityWithDamage(damage);
        }
    }

    /**
     * Cancels commands while the player is astral projecting.
     */
    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (AstralProjection.isProjecting(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(ChatUtils.chatMessage(Lang.getFor(e.getPlayer(), "bending.no_commands_astral")));
        }
    }

    /**
     * Cancels all block interactions while the player is astral projecting or has VineWhip active.
     * Also handles Sandstorm source-block selection on left-click.
     * Sub-ability activation uses PlayerAnimationEvent and is unaffected.
     */
    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.isBlockedInteraction(e)) {
            return;
        }

        Player player = e.getPlayer();

        if (AstralProjection.isProjecting(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (BloodGrip.isControlled(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (VineWhip.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (RazorLeaves.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (LeafScythe.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (Spores.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (RootSnare.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (PetalRush.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (PetalShots.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (SapStrike.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (RootRush.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (PetalStorm.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        // An Ingrained Regrowth runs from a slot with no ability bound, so the held item keeps working
        Regrowth regrowth = Regrowth.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(regrowth) && !regrowth.isIngrained()) {
            e.setCancelled(true);
            return;
        }
        if (MagmaGlaives.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (Eruption.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (MagmaWave.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (MoltenBlast.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (CableWhip.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (MetalShred.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (BloodGrip.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (BloodFreeze.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (LifeRip.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (HealingHelix.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (CorruptingHelix.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (MendingWaters.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (Jolt.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        Disalignment disalignmentInteract = Disalignment.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(disalignmentInteract) && disalignmentInteract.getPhase() != Disalignment.Phase.DISALIGNING) {
            e.setCancelled(true);
            return;
        }
        if (IceDiscs.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (MetalShots.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (Burial.hasActiveInstance(player.getUniqueId())) {
            e.setCancelled(true);
            return;
        }

        // Sandstorm: left-clicking a sandbendable block selects the source
        if (e.getAction() == Action.LEFT_CLICK_BLOCK && Objects.nonNull(e.getClickedBlock())) {
            BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
            if (Objects.nonNull(bendingPlayer)
                    && bendingPlayer.getBoundAbilityName().equalsIgnoreCase("sandstorm")
                    && EarthAbility.isSandbendable(player, e.getClickedBlock().getType())
                    && !Sandstorm.hasActiveInstance(player.getUniqueId())) {
                new Sandstorm(player, e.getClickedBlock());
            }
        }
    }

    /**
     * Cancels inventory clicks while the player is astral projecting.
     */
    @EventHandler
    public void onInteract(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player player && AstralProjection.isProjecting(player.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    /**
     * Cancels item drops while the player is astral projecting.
     */
    @EventHandler
    public void onDropItem(PlayerDropItemEvent e) {
        if (AstralProjection.isProjecting(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    /**
     * Ends the projection cleanly if the player dies while projecting.
     */
    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player player = e.getPlayer();
        if (AstralProjection.isProjecting(player.getUniqueId())) {
            AstralProjection.getActiveProjection(player.getUniqueId()).endAbility();
        }
        PastLives pastLivesDeath = PastLives.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(pastLivesDeath)) {
            pastLivesDeath.endAbility(true);
        }
        Stance.endInstance(player.getUniqueId());
        SandWave.clearPendingSource(player.getUniqueId());
        SandRide.clearPendingSource(player.getUniqueId());
        AranarthBendingUtils.clearLandingGrace(player.getUniqueId());
        RootRide.clearRooted(player.getUniqueId());
        MagmaWave.clearPendingSource(player.getUniqueId());
        RootSnare.clearPendingTrapSource(player.getUniqueId());
        HealingHelix.clearPendingSource(player.getUniqueId());
        CorruptingHelix.clearPendingSource(player.getUniqueId());
        Jolt.clearPendingCharge(player.getUniqueId());
        ElectricStrike.clearPendingCharge(player.getUniqueId());
        LifeRip.resetTargetDrain(player);
        LifeRip.resetCasterGain(player);
    }

    /**
     * Removes all LifeRip health changes from a player when they enter or leave the arena world, so arena fights
     * start on a level playing field and hearts gained or lost there never carry over to other worlds.
     * Also ends PastLives if the player enters the arena while a form is active.
     *
     * @param e The event.
     */
    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent e) {
        boolean isEnteringArena = e.getPlayer().getWorld().getName().equalsIgnoreCase("arena");
        if (isEnteringArena || e.getFrom().getName().equalsIgnoreCase("arena")) {
            LifeRip.resetTargetDrain(e.getPlayer());
            LifeRip.resetCasterGain(e.getPlayer());
        }
        if (isEnteringArena) {
            PastLives pastLivesWorld = PastLives.getActiveInstance(e.getPlayer().getUniqueId());
            if (Objects.nonNull(pastLivesWorld)) {
                pastLivesWorld.endAbility(true);
            }
        }
    }

    /**
     * Ends the projection when the player disconnects.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDisconnect(PlayerQuitEvent e) {
        Player player = e.getPlayer();
        if (AstralProjection.isProjecting(player.getUniqueId())) {
            AstralProjection.getActiveProjection(player.getUniqueId()).endAbility();
        }
        PastLives pastLivesQuit = PastLives.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(pastLivesQuit)) {
            pastLivesQuit.endAbility(false);
        }
        Stance.endInstance(player.getUniqueId());
        SandWave.clearPendingSource(player.getUniqueId());
        SandRide.clearPendingSource(player.getUniqueId());
        AranarthBendingUtils.clearLandingGrace(player.getUniqueId());
        RootRide.clearRooted(player.getUniqueId());
        MagmaWave.clearPendingSource(player.getUniqueId());
        RootSnare.clearPendingTrapSource(player.getUniqueId());
        HealingHelix.clearPendingSource(player.getUniqueId());
        CorruptingHelix.clearPendingSource(player.getUniqueId());
        Jolt.clearPendingCharge(player.getUniqueId());
        ElectricStrike.clearPendingCharge(player.getUniqueId());
        DaggerVolley.resetStage(player.getUniqueId());
        EnergyBurst.clearFallTracking(player.getUniqueId());
        ArdentArmorUtils.clearShrapnel(player);
        MagneticField.clearSneakTaps(player);
    }

    /**
     * Enforces owner-only pickup for iron ingots fired by MetalStrips. Any player other than the
     * caster who tagged the item is prevented from collecting it. When the owner steps on their
     * own ingot, it is removed from the MetalStrips tracking map.
     */
    @EventHandler(ignoreCancelled = true)
    public void onPickupMetalStrip(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player player)) {
            return;
        }

        String ownerUuid = e.getItem().getPersistentDataContainer().get(
                MetalStrips.getStripOwnerKey(), PersistentDataType.STRING);
        if (Objects.isNull(ownerUuid)) {
            return;
        }

        if (!player.getUniqueId().toString().equals(ownerUuid)) {
            e.setCancelled(true);
            return;
        }

        // Owner is collecting their ingot - swap the tagged stack for a clean stack of the
        // correct metal type so the player never receives the internal instance-ID metadata.
        e.getItem().setItemStack(new ItemStack(MetalStrips.getStoredMaterial(e.getItem()), 1));
        MetalStrips.removeTrackedItem(e.getItem(), player.getUniqueId());
    }

    /**
     * Handles scaling bending damage by the rank of the caster.
     *
     * @param e The event.
     */
    @EventHandler
    public void onRankBendingDamage(AbilityDamageEntityEvent e) {
        RankBoostUtils.applyDamageBoost(e);
    }

    /**
     * Applies the Amplification damage multiplier to all hits from the SoundAbility that consumed the buff.
     * The multiplier is locked in on first contact and reused for every subsequent hit from the same cast.
     */
    @EventHandler
    public void onAmplificationDamage(AbilityDamageEntityEvent e) {
        Ability ability = e.getAbility();
        if (!(ability instanceof SoundAbility)) {
            return;
        }
        if (ability instanceof Amplification) {
            return;
        }

        Player p = ability.getPlayer();
        if (Objects.isNull(p)) {
            return;
        }

        Amplification amp = Amplification.getActiveAmplification(p);
        if (Objects.isNull(amp)) {
            return;
        }

        amp.applyMultiplier(e);
    }

    /**
     * Cancels vanilla arrow damage for DaggerThrow projectiles and applies the fixed damage
     * value through ProjectKorra's pipeline so that region protection is respected.
     */
    @EventHandler(ignoreCancelled = true)
    public void onDaggerThrowArrowHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof AbstractArrow arrow)) {
            return;
        }
        if (!arrow.hasMetadata("daggerthrow")) {
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (!(arrow.getShooter() instanceof Player shooter)) {
            return;
        }

        e.setCancelled(true);

        DaggerThrow dt = CoreAbility.getAbility(shooter, DaggerThrow.class);
        if (Objects.isNull(dt)) {
            arrow.remove();
            return;
        }
        dt.damageEntityFromArrow(target, arrow);
    }

    /**
     * Cancels vanilla arrow damage for DaggerVolley projectiles and replaces it with the
     * per-arrow damage roll so that region protection and rank scaling are applied through
     * ProjectKorra's standard pipeline.
     */
    @EventHandler(ignoreCancelled = true)
    public void onDaggerVolleyArrowHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof AbstractArrow arrow)) {
            return;
        }
        if (!arrow.hasMetadata("daggervolley")) {
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (!(arrow.getShooter() instanceof Player shooter)) {
            return;
        }

        e.setCancelled(true);

        DaggerVolley dv = CoreAbility.getAbility(shooter, DaggerVolley.class);
        if (Objects.isNull(dv)) {
            // Ability already ended (all other arrows resolved); discard without dealing damage.
            arrow.remove();
            return;
        }
        dv.damageEntityFromArrow(target, arrow);
    }

    /**
     * Suppresses lava and fire damage for the MagmaWave caster throughout the ability,
     * and for enemy entities that remain within the active wave's footprint.
     */
    @EventHandler(ignoreCancelled = true)
    public void onMagmaWaveLavaDamage(EntityDamageEvent e) {
        EntityDamageEvent.DamageCause cause = e.getCause();
        if (cause != EntityDamageEvent.DamageCause.LAVA
                && cause != EntityDamageEvent.DamageCause.FIRE
                && cause != EntityDamageEvent.DamageCause.FIRE_TICK
                && cause != EntityDamageEvent.DamageCause.HOT_FLOOR) {
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity entity)) {
            return;
        }
        for (MagmaWave wave : MagmaWave.getActiveInstances().values()) {
            if (wave.isLavaProtected(entity)) {
                e.setCancelled(true);
                return;
            }
        }
    }

    /**
     * Prevents wave lava blocks from flowing to adjacent blocks.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMagmaWaveBlockFromTo(BlockFromToEvent e) {
        if (e.getBlock().getType() != Material.LAVA) {
            return;
        }
        if (MagmaWave.isWaveBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /**
     * Suppresses physics updates on wave lava blocks so their placed levels remain stable.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMagmaWaveBlockPhysics(BlockPhysicsEvent e) {
        if (e.getBlock().getType() != Material.LAVA) {
            return;
        }
        if (MagmaWave.isWaveBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents MoltenBlast ball lava blocks from flowing to adjacent blocks.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMoltenBlastBlockFromTo(BlockFromToEvent e) {
        if (e.getBlock().getType() != Material.LAVA) {
            return;
        }
        if (MoltenBlast.isBallLavaBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /**
     * Suppresses physics updates on MoltenBlast ball lava blocks so their level remains stable.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMoltenBlastBlockPhysics(BlockPhysicsEvent e) {
        if (e.getBlock().getType() != Material.LAVA) {
            return;
        }
        if (MoltenBlast.isBallLavaBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /**
     * Applies MetalBlade's melee buff when the player punches a living entity while the blade is
     * ready. The vanilla damage is replaced entirely by the ability's damage so that region
     * protection and rank scaling are applied through ProjectKorra's standard pipeline.
     */
    @EventHandler(ignoreCancelled = true)
    public void onMetalBladeMeleeHit(EntityDamageByEntityEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            return;
        }
        if (!(e.getDamager() instanceof Player player)) {
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity target)) {
            return;
        }

        MetalBlade metalBlade = MetalBlade.getActiveInstance(player.getUniqueId());
        if (Objects.isNull(metalBlade) || metalBlade.getPhase() != MetalBlade.Phase.READY) {
            return;
        }

        metalBlade.onMeleeHit(target, e);
    }

    /**
     * Prevents Fang from dealing any contact or melee damage to surrounding entities.
     * The dragon has AI disabled, but Minecraft still fires collision damage events.
     */
    @EventHandler
    public void onFangDamageEntity(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof EnderDragon)) {
            return;
        }
        if (Objects.isNull(PastLives.getFangInstance(e.getDamager().getUniqueId()))) {
            return;
        }
        e.setCancelled(true);
    }

    /**
     * Allows the Avatar to right-click Fang to re-mount after dismounting.
     * The mount is delayed by 2 ticks to avoid an immediate sneak-dismount if the
     * player is still holding shift when the interaction fires.
     */
    @EventHandler
    public void onFangInteract(PlayerInteractEntityEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            return;
        }

        // Resolve the clicked entity to the main EnderDragon - the player often
        // clicks a body part (head, wing, tail) which is a ComplexEntityPart, not the dragon itself.
        EnderDragon dragon;
        if (e.getRightClicked() instanceof EnderDragon d) {
            dragon = d;
        } else if (e.getRightClicked() instanceof ComplexEntityPart part
                && part.getParent() instanceof EnderDragon d) {
            dragon = d;
        } else {
            return;
        }
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        PastLives pastLives = PastLives.getFangInstance(dragon.getUniqueId());
        if (Objects.isNull(pastLives)) {
            return;
        }
        Player player = e.getPlayer();
        if (!pastLives.getPlayer().equals(player)) {
            return;
        }
        if (dragon.getPassengers().contains(player)) {
            return;
        }
        e.setCancelled(true);
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (!dragon.isDead() && !dragon.getPassengers().contains(player)) {
                dragon.addPassenger(player);
                MountListener.getInstance().registerFang(dragon, player, AbilityConfig.getDouble("PastLives.RokuMinSpeed"));
            }
        }, 2L);
    }

    /**
     * When Fang (the Roku form's Ender Dragon) is killed by an external source, clears
     * drops and applies a 15-minute cooldown penalty to the Avatar.
     */
    @EventHandler
    public void onFangDeath(EntityDeathEvent e) {
        if (!(e.getEntity() instanceof EnderDragon)) {
            return;
        }
        PastLives pastLives = PastLives.getFangInstance(e.getEntity().getUniqueId());
        if (Objects.isNull(pastLives)) {
            return;
        }
        e.getDrops().clear();
        e.setDroppedExp(0);
        pastLives.onFangDeath();
    }

    /**
     * Wan form: 1.5x multiplier on bending damage only (not melee).
     */
    @EventHandler(ignoreCancelled = true)
    public void onWanBendingDamage(AbilityDamageEntityEvent e) {
        Player attacker = e.getSource();
        if (Objects.isNull(attacker)) {
            return;
        }
        PastLives pastLives = PastLives.getActiveInstance(attacker.getUniqueId());
        if (Objects.isNull(pastLives) || pastLives.getActiveForm() != PastLives.AvatarForm.WAN) {
            return;
        }
        e.setDamage(e.getDamage() * 1.5);
    }

    /**
     * Kuruk form: melee hit stacking.
     */
    @EventHandler(ignoreCancelled = true)
    public void onKurukMeleeHit(EntityDamageByEntityEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            return;
        }
        if (!(e.getDamager() instanceof Player attacker)) {
            return;
        }
        PastLives pastLives = PastLives.getActiveInstance(attacker.getUniqueId());
        if (Objects.isNull(pastLives) || pastLives.getActiveForm() != PastLives.AvatarForm.KURUK) {
            return;
        }
        pastLives.onPlayerMeleeHit(e);
    }

    /**
     * Cancels ability damage that lands in a dominion where bending is disabled.
     */
    @EventHandler(ignoreCancelled = true)
    public void onAbilityDamageInBendingDisabledDominion(AbilityDamageEntityEvent e) {
        Player caster = e.getAbility().getPlayer();
        if (Objects.isNull(caster)) {
            return;
        }
        Location targetLocation = e.getEntity().getLocation();
        if (AranarthBendingUtils.isBendingBlockedAtLocation(caster, targetLocation)) {
            e.setCancelled(true);
        }
    }

    /**
     * Handles Chi ability hits that count towards the Equalist Gauntlet's chiblock mission, and their chance to chiblock.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChiAbilityDamage(AbilityDamageEntityEvent e) {
        RelicMissionUtils.handleChiAbilityDamage(e);
        // The Gauntlet's mission must read the target's chi before the strike may block it
        ChiBlockUtils.applyMissingChance(e);
    }

    // Rank-based choose-element cooldowns (ms): Peasant - Emperor
    private static final long[] CHOOSE_COOLDOWNS_MS = {
            24L * 3600_000, // Rank 0: Peasant  - 24h
            22L * 3600_000, // Rank 1: Esquire  - 22h
            20L * 3600_000, // Rank 2: Knight   - 20h
            18L * 3600_000, // Rank 3: Baron    - 18h
            16L * 3600_000, // Rank 4: Count    - 16h
            14L * 3600_000, // Rank 5: Duke     - 14h
            12L * 3600_000, // Rank 6: Prince   - 12h
            8L * 3600_000, // Rank 7: King     - 8h
            6L * 3600_000, // Rank 8: Emperor  - 6h
    };

    /**
     * Shows the Tremorsense passive on the bending board while it is on cooldown and removes it once the cooldown ends.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTremorsenseCooldown(PlayerCooldownChangeEvent e) {
        if (!"Tremorsense".equals(e.getAbility())) {
            return;
        }
        if (!(e.getPlayer() instanceof Player player)) {
            return;
        }

        Tremorsense.updateBoardCooldown(player, e.getResult() == PlayerCooldownChangeEvent.Result.ADDED);
    }

    /**
     * Scales the element-change cooldown down as the player's rank increases.
     */
    @EventHandler(ignoreCancelled = true)
    public void onChooseElementCooldown(PlayerCooldownChangeEvent e) {
        if (e.getResult() != PlayerCooldownChangeEvent.Result.ADDED) {
            return;
        }
        if (!"ChooseElement".equals(e.getAbility())) {
            return;
        }
        if (!(e.getPlayer() instanceof Player player)) {
            return;
        }
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        int rank = Math.min(aranarthPlayer.getRank(), CHOOSE_COOLDOWNS_MS.length - 1);
        e.setCooldown(CHOOSE_COOLDOWNS_MS[rank]);
    }

    /**
     * Aang form reduces all incoming ability cooldowns by 30%.
     */
    @EventHandler(ignoreCancelled = true)
    public void onAangCooldownReduce(PlayerCooldownChangeEvent e) {
        if (e.getResult() != PlayerCooldownChangeEvent.Result.ADDED) {
            return;
        }
        if (!(e.getPlayer() instanceof Player player)) {
            return;
        }
        PastLives pastLives = PastLives.getActiveInstance(player.getUniqueId());
        if (Objects.isNull(pastLives) || pastLives.getActiveForm() != PastLives.AvatarForm.AANG) {
            return;
        }
        // Ignore PastLives' own cooldown (applied on form end) to avoid interfering with it
        if ("PastLives".equals(e.getAbility())) {
            return;
        }
        e.setCooldown(e.getCooldown() / 3); // 2/3 reduction - ability runs at 1/3 of normal cooldown
    }
}
