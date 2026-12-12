package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.enums.WorldEvent;
import com.aearost.aranarthcore.event.listener.grouped.PlayerRespawnEventListener;
import com.aearost.aranarthcore.items.relic.RelicItemFactory;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.RelicProgress;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.chiblocking.QuickStrike;
import com.projectkorra.projectkorra.chiblocking.SwiftKick;
import com.projectkorra.projectkorra.chiblocking.passive.ChiPassive;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.raid.RaidFinishEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.awt.Color;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static com.aearost.aranarthcore.objects.CustomKeys.RELIC_KNIVES;
import static com.aearost.aranarthcore.objects.CustomKeys.RELIC_KNIFE_REFILL;

/**
 * Handles the unlock missions of the Avatar relics: counting progress for all seven, delivering unlocks to /claim and the
 * /relic admin actions that change unlocks or hand out relics.
 */
public class RelicMissionUtils {

    private static final Color UNLOCK_COLOR = new Color(85, 255, 85);
    /** How long a recorded headshot stays valid, in ticks. The killing blow lands in the same tick as its damage. */
    private static final int HEADSHOT_TICKS = 1;
    /** A mob at least this many times taller than it is wide carries its head on top, otherwise at the front. */
    private static final double UPRIGHT_RATIO = 1.9;
    /** The most of an upright mob's height its headshot margin can cover. */
    private static final double UPRIGHT_HEAD_SHARE = 0.2;
    /** How far below the eyes a front-headed mob's head reaches, as a share of its height. */
    private static final double FRONT_HEAD_SHARE = 0.35;
    /** How far ahead of its centre a hit on a front-headed mob must land, as a share of its width. */
    private static final double FRONT_SHARE = 0.2;
    private static final float HEADSHOT_SOUND_VOLUME = 0.8F;
    private static final float HEADSHOT_SOUND_PITCH = 1.2F;
    private static final double SECONDS_PER_MINUTE = 60.0;
    private static final long JOIN_DELAY_TICKS = 60L;
    /** How long mission progress is gathered before it is shown in the action bar, in ms. */
    private static final long PROGRESS_SUMMARY_INTERVAL_MS = 10 * 1000L;

    /** Player UUID - when their current progress summary window started (epoch ms). */
    private static final Map<UUID, Long> progressWindowStart = new HashMap<>();
    /** Player UUID - each relic type progressed this window, with its whole progress when the window started. */
    private static final Map<UUID, Map<RelicType, Long>> progressAtWindowStart = new HashMap<>();
    /** Victim UUID - the last projectile headshot it took. */
    private static final Map<UUID, Headshot> lastHeadshots = new HashMap<>();
    /** Players whose chi state is being watched this tick, so one punch is never counted twice. */
    private static final Set<UUID> watchedChiTargets = new HashSet<>();
    /** Relic id, attacker UUID and victim UUID - when the victim last counted towards the attacker's mission (epoch ms). */
    private static final Map<String, Long> lastPlayerCounts = new HashMap<>();

    /**
     * Provides how much progress unlocks the relic type.
     *
     * @param type The relic type.
     * @return The target, 1 for the Fans whose mission is done in one step.
     */
    public static double getTarget(RelicType type) {
        return switch (type) {
            case FANS -> 1;
            case KNIVES -> RelicConfig.getDouble("Knives.Mission.HeadshotKills");
            case GLIDER -> RelicConfig.getDouble("Glider.Mission.ElytraBlocks");
            case SWORD -> RelicConfig.getDouble("Sword.Mission.CometMinutes");
            case GAUNTLET -> RelicConfig.getDouble("Glove.Mission.Chiblocks");
            case HOOKS -> RelicConfig.getDouble("HookSwords.Mission.RaidsWon");
            case MASK -> RelicConfig.getDouble("Mask.Mission.NightSneakBlocks");
        };
    }

    /**
     * Counts a second of play during Seiko's Comet towards the Sword for every player in a relic world who is not AFK, and
     * shows players their recent mission progress. Called once a second by the relic scan.
     */
    public static void tick() {
        processProgressSummaries();
        int currentTick = Bukkit.getCurrentTick();
        lastHeadshots.values().removeIf(headshot -> currentTick - headshot.tick() > HEADSHOT_TICKS);
        long now = System.currentTimeMillis();
        long longestCooldown = Math.max(RelicConfig.getLong("Knives.Mission.SamePlayerCooldownSeconds"),
                RelicConfig.getLong("Glove.Mission.SamePlayerCooldownSeconds")) * 1000L;
        lastPlayerCounts.values().removeIf(countedAt -> now - countedAt >= longestCooldown);
        if (AranarthUtils.getActiveWorldEvent() != WorldEvent.SEIKOS_COMET) {
            return;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!isCounting(player) || !RelicUtils.isRelicWorld(player.getWorld().getName())) {
                continue;
            }
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            if (Objects.isNull(aranarthPlayer) || AfkUtils.isAfk(aranarthPlayer)) {
                continue;
            }
            addProgress(player, RelicType.SWORD, 1 / SECONDS_PER_MINUTE);
        }
    }

    /**
     * Records whether a projectile shot by a player hit its target in the head, so a kill by it counts towards the Knives,
     * and plays the headshot sound when it did.
     *
     * @param e The event.
     */
    public static void handleProjectileDamage(EntityDamageByEntityEvent e) {
        if (e.isCancelled() || !(e.getDamager() instanceof Projectile projectile) || !(e.getEntity() instanceof LivingEntity victim)) {
            return;
        }
        if (!(projectile.getShooter() instanceof Player shooter) || shooter.equals(victim) || victim instanceof ArmorStand
                || !isProjectileHeadshot(projectile, victim)) {
            lastHeadshots.remove(victim.getUniqueId());
            return;
        }

        lastHeadshots.put(victim.getUniqueId(), new Headshot(shooter.getUniqueId(), Bukkit.getCurrentTick(), false));
        // A snowball or egg deals no damage, and a shield blocks it all
        if (e.getFinalDamage() > 0) {
            playHeadshotSound(shooter, victim);
        }
    }

    /**
     * Plays the Aranarth headshot sound to the shooter and, when the victim is a player, to the victim, each at their own
     * Relic sound volume.
     *
     * @param shooter The player who landed the headshot.
     * @param victim The entity that was hit in the head.
     */
    public static void playHeadshotSound(Player shooter, LivingEntity victim) {
        playScaledHeadshotSound(shooter);
        if (victim instanceof Player victimPlayer && !victimPlayer.equals(shooter)) {
            playScaledHeadshotSound(victimPlayer);
        }
    }

    private static void playScaledHeadshotSound(Player listener) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(listener.getUniqueId());
        int percent = Objects.isNull(aranarthPlayer) ? 100 : aranarthPlayer.getRelicSoundVolume();
        if (percent > 0) {
            listener.playSound(listener.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, HEADSHOT_SOUND_VOLUME * (percent / 100F), HEADSHOT_SOUND_PITCH);
        }
    }

    /**
     * Records whether a knife thrown from Mai's Knives hit its target in the head, so a kill by it counts towards the
     * Knives. Must be called before the knife's damage, as a lethal hit kills the target during it.
     *
     * @param thrower The player who threw the knife.
     * @param victim The entity it hit.
     * @param isHeadshot True if it hit the head.
     */
    public static void recordKnifeHit(Player thrower, LivingEntity victim, boolean isHeadshot) {
        if (!isHeadshot || victim instanceof ArmorStand) {
            lastHeadshots.remove(victim.getUniqueId());
            return;
        }
        lastHeadshots.put(victim.getUniqueId(), new Headshot(thrower.getUniqueId(), Bukkit.getCurrentTick(), true));
    }

    /**
     * Determines if the projectile hits the victim's head. The projectile has not moved into the victim yet, so its path
     * is traced into the victim's hitbox to find the real hit point.
     *
     * @param projectile The projectile.
     * @param victim The entity it hits.
     * @return True if it is a headshot.
     */
    public static boolean isProjectileHeadshot(Projectile projectile, LivingEntity victim) {
        Location start = projectile.getLocation();
        Vector velocity = projectile.getVelocity();
        Vector hitPosition = start.toVector();
        if (velocity.lengthSquared() > 0) {
            BoundingBox box = victim.getBoundingBox().clone().expand(0.2);
            RayTraceResult result = box.rayTrace(start.toVector(), velocity.clone().normalize(), velocity.length() + 2);
            if (Objects.nonNull(result)) {
                hitPosition = result.getHitPosition();
            }
        }
        return isHeadHit(victim, hitPosition);
    }

    /**
     * Determines if a hit at the given point lands on the victim's head. Upright mobs and players carry their head on top,
     * so a hit at or above their eye-line, less the margin, counts. Mobs about as wide as they are tall (pigs, cows,
     * wolves, spiders) carry it at the front, so the hit must also land on the front of their body.
     *
     * @param victim The entity that was hit.
     * @param hitPosition Where it was hit.
     * @return True if it is a headshot.
     */
    public static boolean isHeadHit(LivingEntity victim, Vector hitPosition) {
        double height = victim.getHeight();
        double width = victim.getWidth();
        boolean isUpright = height >= width * UPRIGHT_RATIO;
        // Small heads get a margin in line with their size, and front heads reach further down the face
        double margin = isUpright ? Math.min(RelicConfig.getDouble("Knives.Mission.HeadshotMargin"), height * UPRIGHT_HEAD_SHARE)
                : height * FRONT_HEAD_SHARE;
        if (hitPosition.getY() < victim.getEyeLocation().getY() - margin) {
            return false;
        }
        if (isUpright) {
            return true;
        }

        double yaw = Math.toRadians(victim.getBodyYaw());
        Location location = victim.getLocation();
        double ahead = (hitPosition.getX() - location.getX()) * -Math.sin(yaw) + (hitPosition.getZ() - location.getZ()) * Math.cos(yaw);
        return ahead >= width * FRONT_SHARE;
    }

    /**
     * Counts a kill towards the shooter's Knives when its killing blow was a headshot. A player counts as several kills.
     *
     * @param e The event.
     */
    public static void handleEntityDeath(EntityDeathEvent e) {
        LivingEntity victim = e.getEntity();
        Headshot headshot = lastHeadshots.remove(victim.getUniqueId());
        if (Objects.isNull(headshot) || Bukkit.getCurrentTick() - headshot.tick() > HEADSHOT_TICKS) {
            return;
        }
        if (victim instanceof Player && PlayerRespawnEventListener.isDuplicateDeath(victim.getUniqueId())) {
            return;
        }
        // The headshot must be the killing blow, not an earlier hit. A knife from the Knives has no projectile entity, as
        // the thrower deals its damage themselves
        EntityDamageEvent lastDamage = victim.getLastDamageCause();
        if (!(lastDamage instanceof EntityDamageByEntityEvent byEntity)) {
            return;
        }
        if (!(byEntity.getDamager() instanceof Projectile) && !isKnifeKill(headshot, byEntity)) {
            return;
        }
        Player shooter = Bukkit.getPlayer(headshot.shooterUuid());
        if (Objects.isNull(shooter) || !isCounting(shooter)) {
            return;
        }

        if (victim instanceof Player && !claimPlayerCount(shooter.getUniqueId(), victim.getUniqueId(), RelicType.KNIVES,
                "Knives.Mission.SamePlayerCooldownSeconds")) {
            return;
        }
        double worth = victim instanceof Player ? RelicConfig.getDouble("Knives.Mission.PlayerWorth") : 1;
        addProgress(shooter, RelicType.KNIVES, worth);
    }

    /**
     * Determines if a knife headshot was the killing blow: a knife deals its damage as its thrower in the same tick.
     */
    private static boolean isKnifeKill(Headshot headshot, EntityDamageByEntityEvent killingBlow) {
        Entity cause = killingBlow.getDamageSource().getCausingEntity();
        return headshot.isKnife() && headshot.tick() == Bukkit.getCurrentTick() && Objects.nonNull(cause)
                && headshot.shooterUuid().equals(cause.getUniqueId());
    }

    /**
     * Starts watching a player hit by a chiblocker, as the chiblock itself happens later in the hit. Must run before
     * ProjectKorra handles the hit.
     *
     * @param e The event.
     */
    public static void watchMeleeChiblock(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player attacker) {
            watchChiblock(attacker, e.getEntity());
        }
    }

    /**
     * Counts Chi ability hits towards the Gauntlet: a player hit by one is watched for a chiblock, and a mob counts when the
     * ability's chiblock chance roll succeeds, as ProjectKorra cannot chiblock mobs.
     *
     * @param e The event.
     */
    public static void handleChiAbilityDamage(AbilityDamageEntityEvent e) {
        Ability ability = e.getAbility();
        Player attacker = e.getSource();
        if (Objects.isNull(ability) || Objects.isNull(attacker) || !isChiElement(ability.getElement())) {
            return;
        }
        if (e.getEntity() instanceof Player) {
            watchChiblock(attacker, e.getEntity());
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity) || e.getEntity() instanceof ArmorStand || !isCounting(attacker)) {
            return;
        }

        double chance = ChiPassive.getChance();
        if (ability instanceof QuickStrike quickStrike) {
            chance += quickStrike.getBlockChance();
        } else if (ability instanceof SwiftKick swiftKick) {
            chance += swiftKick.getBlockChance();
        }
        if (Math.random() < chance / 100.0) {
            addProgress(attacker, RelicType.GAUNTLET, 1);
        }
    }

    private static boolean isChiElement(Element element) {
        if (element == Element.CHI) {
            return true;
        }
        return element instanceof Element.SubElement subElement && subElement.getParentElement() == Element.CHI;
    }

    /**
     * Checks one tick later whether the hit chiblocked the player, counting it towards the attacker's Gauntlet if it did.
     */
    private static void watchChiblock(Player attacker, Entity target) {
        if (!(target instanceof Player victim) || victim.equals(attacker) || !isCounting(attacker)) {
            return;
        }
        BendingPlayer attackerBender = BendingPlayer.getBendingPlayer(attacker);
        BendingPlayer victimBender = BendingPlayer.getBendingPlayer(victim);
        if (Objects.isNull(attackerBender) || Objects.isNull(victimBender) || !attackerBender.hasElement(Element.CHI)
                || victimBender.isChiBlocked() || !watchedChiTargets.add(victim.getUniqueId())) {
            return;
        }

        UUID attackerUuid = attacker.getUniqueId();
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            watchedChiTargets.remove(victim.getUniqueId());
            Player onlineAttacker = Bukkit.getPlayer(attackerUuid);
            if (Objects.isNull(onlineAttacker) || !victim.isOnline() || !victimBender.isChiBlocked()) {
                return;
            }
            if (!claimPlayerCount(attackerUuid, victim.getUniqueId(), RelicType.GAUNTLET, "Glove.Mission.SamePlayerCooldownSeconds")) {
                return;
            }
            addProgress(onlineAttacker, RelicType.GAUNTLET, RelicConfig.getDouble("Glove.Mission.PlayerWorth"));
        });
    }

    /**
     * Determines if a player victim may count towards the attacker's mission now, and if so starts the wait before the
     * same victim counts for that attacker again, so a friend cannot be farmed for the extra worth of a player.
     */
    private static boolean claimPlayerCount(UUID attackerUuid, UUID victimUuid, RelicType type, String cooldownKey) {
        long now = System.currentTimeMillis();
        String key = type.getId() + ":" + attackerUuid + ":" + victimUuid;
        Long countedAt = lastPlayerCounts.get(key);
        if (Objects.nonNull(countedAt) && now - countedAt < RelicConfig.getLong(cooldownKey) * 1000L) {
            return false;
        }
        lastPlayerCounts.put(key, now);
        return true;
    }

    /**
     * Counts blocks glided with an Elytra towards the Glider, and blocks sneaked at night towards the Mask.
     *
     * @param e The event.
     */
    public static void handleMove(PlayerMoveEvent e) {
        Player player = e.getPlayer();
        Location to = e.getTo();
        boolean isGliding = player.isGliding();
        boolean isSneaking = player.isSneaking();
        if (e.isCancelled() || (!isGliding && !isSneaking)) {
            return;
        }
        if (Objects.isNull(to) || !Objects.equals(to.getWorld(), e.getFrom().getWorld()) || !RelicUtils.isRelicWorld(to.getWorld().getName())
                || !isCounting(player)) {
            return;
        }

        if (isGliding) {
            // A worn-out Elytra cannot glide, so a player wearing one is carried by the Glider relic and must not count
            if (GliderRelicUtils.isChestGliding(player)) {
                double distance = Math.min(to.distance(e.getFrom()), RelicConfig.getDouble("Glider.Mission.MaxBlocksPerMove"));
                addProgress(player, RelicType.GLIDER, distance);
            }
            return;
        }

        World world = to.getWorld();
        long time = world.getTime();
        if (world.getEnvironment() != World.Environment.NORMAL || time < RelicConfig.getLong("Mask.Mission.NightStart")
                || time > RelicConfig.getLong("Mask.Mission.NightEnd")) {
            return;
        }
        // Being carried or floated along must not count as sneaking
        if (!player.isOnGround() || player.isInWater() || player.isInsideVehicle() || player.isFlying()) {
            return;
        }
        double dx = to.getX() - e.getFrom().getX();
        double dz = to.getZ() - e.getFrom().getZ();
        double distance = Math.min(Math.sqrt(dx * dx + dz * dz), RelicConfig.getDouble("Mask.Mission.MaxBlocksPerMove"));
        if (distance > 0) {
            addProgress(player, RelicType.MASK, distance);
        }
    }

    /**
     * Counts a won raid towards the Hook Swords of every winner.
     *
     * @param e The event.
     */
    public static void handleRaidFinish(RaidFinishEvent e) {
        if (!RelicUtils.isRelicWorld(e.getWorld().getName())) {
            return;
        }
        for (Player winner : e.getWinners()) {
            if (isCounting(winner)) {
                addProgress(winner, RelicType.HOOKS, 1);
            }
        }
    }

    /**
     * Completes the Fans mission for a player who just joined or created a Dominion.
     *
     * @param player The player.
     */
    public static void handleDominionJoin(Player player) {
        completeMission(player, RelicType.FANS, true);
    }

    /**
     * Gives the Fans to a player who was already in a Dominion before relics existed, shortly after they join so the
     * message is not lost among the join messages.
     *
     * @param player The player who joined.
     */
    public static void handleJoin(Player player) {
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            UUID uuid = player.getUniqueId();
            if (!player.isOnline() || Objects.isNull(DominionUtils.getPlayerDominion(uuid))) {
                return;
            }
            // Not announced, as every Dominion member would trigger it on their first login after the release
            completeMission(player, RelicType.FANS, false);
        }, JOIN_DELAY_TICKS);
    }

    /**
     * Determines if the player's actions count towards relic missions: they must be in Survival or Adventure mode and not
     * in a creative world.
     */
    private static boolean isCounting(Player player) {
        GameMode gameMode = player.getGameMode();
        if (gameMode != GameMode.SURVIVAL && gameMode != GameMode.ADVENTURE) {
            return false;
        }
        return !player.getWorld().getName().startsWith("creative") && !CreativeSwapUtils.isSwapped(player.getUniqueId());
    }

    /**
     * Adds to the player's mission progress, unlocking the relic once the target is reached.
     *
     * @param player The player.
     * @param type The relic type.
     * @param amount The amount to add.
     */
    public static void addProgress(Player player, RelicType type, double amount) {
        RelicProgress relicProgress = RelicUtils.getProgress(player.getUniqueId(), type);
        if (relicProgress.isUnlocked()) {
            return;
        }

        UUID uuid = player.getUniqueId();
        progressWindowStart.putIfAbsent(uuid, System.currentTimeMillis());
        progressAtWindowStart.computeIfAbsent(uuid, k -> new EnumMap<>(RelicType.class))
                .putIfAbsent(type, (long) Math.floor(relicProgress.getProgress()));
        RelicUtils.addProgress(uuid, type, amount);
        if (relicProgress.getProgress() >= getTarget(type)) {
            completeMission(player, type, true);
        }
    }

    /**
     * Shows each player, once their summary window has elapsed, the progress of every relic mission whose whole count
     * went up during it, the way job pay is summarized.
     */
    private static void processProgressSummaries() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Long>> iterator = progressWindowStart.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Long> entry = iterator.next();
            UUID uuid = entry.getKey();
            Player player = Bukkit.getPlayer(uuid);
            Map<RelicType, Long> startValues = progressAtWindowStart.get(uuid);
            if (Objects.isNull(player) || Objects.isNull(startValues) || startValues.isEmpty()) {
                iterator.remove();
                progressAtWindowStart.remove(uuid);
                continue;
            }
            if (now - entry.getValue() < PROGRESS_SUMMARY_INTERVAL_MS) {
                continue;
            }

            // The window ends here, and the next progress starts a new one
            iterator.remove();
            progressAtWindowStart.remove(uuid);
            List<String> parts = new ArrayList<>();
            for (Map.Entry<RelicType, Long> start : startValues.entrySet()) {
                RelicType type = start.getKey();
                RelicProgress relicProgress = RelicUtils.getProgress(uuid, type);
                long target = (long) getTarget(type);
                long progress = Math.min(target, (long) Math.floor(relicProgress.getProgress()));
                // Unlocks get their own message, and fractions (Sword seconds, part blocks) are not shown
                if (relicProgress.isUnlocked() || progress <= start.getValue()) {
                    continue;
                }
                parts.add(Lang.getFor(player, "relic.progress_bar", "relic", Lang.getFor(player, type.getNameKey()), "progress", progress,
                        "target", target));
            }
            if (!parts.isEmpty()) {
                player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(String.join(" &8| ", parts))));
            }
        }
    }

    /**
     * Unlocks the relic for the player and tells them to take it from /claim. Each relic type is unlocked once per player,
     * ever.
     *
     * @param player The player.
     * @param type The relic type.
     * @param isAnnounced True to announce the unlock on both servers and Discord.
     * @return True if the relic was unlocked now, false if it already was.
     */
    public static boolean completeMission(Player player, RelicType type, boolean isAnnounced) {
        UUID uuid = player.getUniqueId();
        RelicProgress relicProgress = RelicUtils.getProgress(uuid, type);
        if (relicProgress.isUnlocked()) {
            return false;
        }

        relicProgress.setProgress(Math.max(relicProgress.getProgress(), getTarget(type)));
        relicProgress.setUnlockedAt(System.currentTimeMillis());
        relicProgress.setClaimedAt(0);
        RelicUtils.saveProgress(relicProgress);

        String nickname = AranarthUtils.getNickname(player);
        if (isAnnounced) {
            Lang.broadcastWithHead(uuid, "relic.unlocked","player", nickname, "relic", Lang.key(type.getNameKey()));
            DiscordUtils.relicMessage(Lang.getDefault("relic.unlocked", "player", nickname, "relic", Lang.getDefault(type.getNameKey())), UNLOCK_COLOR);
        }
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "relic.unlocked_claim", "relic", Lang.getFor(player, type.getNameKey()))));
        AranarthUtils.playPingSound(player);
        AranarthCore.getInstance().getLogger().info(player.getName() + " unlocked the relic " + type.getId());
        return true;
    }

    /**
     * Provides how many unlocked relics are waiting in the player's /claim.
     *
     * @param uuid The player's UUID.
     * @return The number of unclaimed unlocks.
     */
    public static int getWaitingCount(UUID uuid) {
        int waiting = 0;
        for (RelicType type : RelicType.values()) {
            RelicProgress relicProgress = RelicUtils.getProgress(uuid, type);
            if (relicProgress.isUnlocked() && !relicProgress.isClaimed()) {
                waiting++;
            }
        }
        return waiting;
    }

    /**
     * Gives the player every unlocked relic waiting in their /claim that fits in their inventory. The database marks each
     * claim first, so the same unlock can never be claimed twice, even on both servers at once.
     *
     * @param player The player.
     * @return What was claimed and what is still waiting.
     */
    public static ClaimResult claimRelics(Player player) {
        UUID uuid = player.getUniqueId();
        List<RelicType> claimed = new ArrayList<>();
        int remaining = 0;
        boolean shouldRetry = false;
        for (RelicType type : RelicType.values()) {
            RelicProgress relicProgress = RelicUtils.getProgress(uuid, type);
            if (!relicProgress.isUnlocked() || relicProgress.isClaimed()) {
                continue;
            }
            PlayerInventory inventory = player.getInventory();
            if (inventory.firstEmpty() == -1) {
                remaining++;
                continue;
            }

            long now = System.currentTimeMillis();
            if (DatabaseManager.isActive()) {
                try {
                    if (!DatabaseManager.getInstance().claimRelicUnlock(uuid, type, now)) {
                        // Either the unlock is still being written, or the other server already claimed it
                        shouldRetry = true;
                        continue;
                    }
                } catch (SQLException e) {
                    AranarthCore.getInstance().getLogger().warning("[DB] Failed to claim relic " + type.getId() + " for " + player.getName()
                            + ": " + e.getMessage());
                    shouldRetry = true;
                    continue;
                }
            }

            relicProgress.setClaimedAt(now);
            RelicUtils.saveProgress(relicProgress);
            inventory.addItem(RelicUtils.createRelic(type, uuid));
            claimed.add(type);
        }
        return new ClaimResult(claimed, remaining, shouldRetry);
    }

    /**
     * Runs a /relic admin action sent by the other server for a player online here.
     *
     * @param action The action: {@code give}, {@code refill}, {@code unlock} or {@code progress}.
     * @param target The player online on this server.
     * @param argument The relic type id, or {@code type:value} for {@code progress}.
     * @param adminName The admin who ran the command.
     */
    public static void runRemoteAdminAction(String action, Player target, String argument, String adminName) {
        AranarthCore.getInstance().getLogger().info("[RELIC] " + adminName + " ran /relic " + action + " " + argument + " on " + target.getName());
        if (action.equals("refill")) {
            refillKnives(target);
            return;
        }

        String[] parts = argument.split(":");
        RelicType type = RelicType.fromId(parts[0]);
        if (Objects.isNull(type)) {
            return;
        }
        switch (action) {
            case "give" -> giveRelic(target, type);
            case "unlock" -> completeMission(target, type, false);
            case "progress" -> setProgress(target.getUniqueId(), type, Double.parseDouble(parts[1]));
            default -> AranarthCore.getInstance().getLogger().warning("[RELIC] Unknown admin action " + action);
        }
    }

    /**
     * Creates a new relic owned by the player and puts it in their inventory.
     *
     * @param target The player.
     * @param type The relic type.
     * @return True if it was given, false if their inventory is full or not available on this server.
     */
    public static boolean giveRelic(Player target, RelicType type) {
        if (!RelicUtils.isInventoryAvailable(target) || target.getInventory().firstEmpty() == -1) {
            AranarthCore.getInstance().getLogger().warning("[RELIC] Could not give " + type.getId() + " to " + target.getName()
                    + " as their inventory is full or not available");
            return false;
        }

        target.getInventory().addItem(RelicUtils.createRelic(type, target.getUniqueId()));
        target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "relic.admin_received", "relic", Lang.getFor(target, type.getNameKey()))));
        return true;
    }

    /**
     * Fills every set of Knives in the player's inventory back up to the full number of knives.
     *
     * @param target The player.
     * @return How many sets of Knives were refilled.
     */
    public static int refillKnives(Player target) {
        int maxKnives = RelicConfig.getInt("Knives.MaxKnives");
        int refilled = 0;
        ItemStack[] contents = target.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (RelicUtils.getRelicType(item) != RelicType.KNIVES || !RelicUtils.isRelic(item)) {
                continue;
            }
            ItemStack refilledItem = item.clone();
            ItemMeta meta = refilledItem.getItemMeta();
            meta.getPersistentDataContainer().set(RELIC_KNIVES, PersistentDataType.INTEGER, maxKnives);
            meta.getPersistentDataContainer().remove(RELIC_KNIFE_REFILL);
            refilledItem.setItemMeta(meta);
            RelicItemFactory.setState(refilledItem, RelicItemFactory.getKnivesState(maxKnives));
            target.getInventory().setItem(slot, refilledItem);
            refilled++;
        }
        return refilled;
    }

    /**
     * Sets a player's mission progress, unlocking the relic if it reaches the target. Lowering it does not take back an
     * unlock; use {@link #resetUnlock} for that.
     *
     * @param uuid The player's UUID.
     * @param type The relic type.
     * @param value The new progress.
     */
    public static void setProgress(UUID uuid, RelicType type, double value) {
        RelicProgress relicProgress = RelicUtils.getProgress(uuid, type);
        relicProgress.setProgress(Math.max(0, value));
        Player online = Bukkit.getPlayer(uuid);
        if (value >= getTarget(type) && !relicProgress.isUnlocked() && Objects.nonNull(online)) {
            completeMission(online, type, false);
            return;
        }
        if (value >= getTarget(type) && !relicProgress.isUnlocked()) {
            relicProgress.setUnlockedAt(System.currentTimeMillis());
            relicProgress.setClaimedAt(0);
        }
        RelicUtils.overwriteProgress(relicProgress);
    }

    /**
     * Takes back a player's unlock and progress for the relic type, so they can do the mission again. Relics they already
     * claimed are not touched.
     *
     * @param uuid The player's UUID.
     * @param type The relic type.
     */
    public static void resetUnlock(UUID uuid, RelicType type) {
        RelicProgress relicProgress = RelicUtils.getProgress(uuid, type);
        relicProgress.setProgress(0);
        relicProgress.setUnlockedAt(0);
        relicProgress.setClaimedAt(0);
        RelicUtils.overwriteProgress(relicProgress);
    }

    /**
     * Stores the outcome of claiming relics.
     *
     * @param claimed The relic types that were claimed.
     * @param remaining How many are still waiting because the inventory is full.
     * @param shouldRetry True if some could not be claimed yet and the player should try again shortly.
     */
    public record ClaimResult(List<RelicType> claimed, int remaining, boolean shouldRetry) {
    }

    /**
     * Stores a projectile headshot.
     *
     * @param shooterUuid The player who shot it.
     * @param tick The server tick it hit on.
     * @param isKnife True if a knife of Mai's Knives hit, which deals its damage as the thrower rather than as a projectile.
     */
    private record Headshot(UUID shooterUuid, int tick, boolean isKnife) {
    }
}
