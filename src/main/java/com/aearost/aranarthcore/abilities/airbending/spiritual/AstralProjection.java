package com.aearost.aranarthcore.abilities.airbending.spiritual;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.listener.misc.InvisibilityListener;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.MultiAbility;
import com.projectkorra.projectkorra.ability.SpiritualAbility;
import com.projectkorra.projectkorra.ability.util.MultiAbilityManager;
import com.projectkorra.projectkorra.ability.util.MultiAbilityManager.MultiAbilityInfoSub;
import com.projectkorra.projectkorra.attribute.Attribute;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

public class AstralProjection extends SpiritualAbility implements AddonAbility, MultiAbility {

    @Attribute("MaxUses")
    private int maxUses;
    private long auraCooldown;
    private long screamCooldown;
    private long possessCooldown;

    // PDC keys for crash-safe armor persistence (index matches getArmorContents: 0=boots,1=legs,2=chest,3=helmet)
    private static final String PDC_ARMOR_PREFIX = "astral_armor_";

    private static final HashMap<UUID, AstralProjection> activeProjections = new HashMap<>();
    // Tracks UUIDs currently dealing sub-ability damage so the listener doesn't cancel it
    private static final HashSet<UUID> subAbilityDamaging = new HashSet<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.RANGE)
    private int range;
    @Attribute(Attribute.DURATION)
    private int duration;
    @Attribute(Attribute.CHARGE_DURATION)
    private int chargeDuration;

    private boolean isCharged;
    private Mannequin mannequin;
    private long abilityStart;
    private int sneakToggleNum;
    private long toggleStart;
    private int usesRemaining;
    // Armor stripped from the player when the projection launches; restored on end
    private ItemStack[] storedArmor;
    // Snapshot of the player's potion effects taken before projection (fallback for restore)
    private Collection<PotionEffect> storedEffects;
    // An Invisibility potion the player had, kept off the mannequin so the body stays visible
    private PotionEffect storedInvisibility;
    private boolean isRestored = false;
    // Pre-projection glowing state so it can be restored accurately on end
    private boolean wasGlowing;
    // Dedicated task that re-applies projection effects each tick AFTER PK's own tick completes
    private BukkitTask projectionEffectTask;

    public AstralProjection(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) {
            return;
        }

        cooldown = AbilityConfig.getLong("AstralProjection.Cooldown");
        range = AbilityConfig.getInt("AstralProjection.Range");
        duration = AbilityConfig.getInt("AstralProjection.Duration");
        chargeDuration = AbilityConfig.getInt("AstralProjection.ChargeDuration");
        maxUses = AbilityConfig.getInt("AstralProjection.MaxUses");
        auraCooldown = AbilityConfig.getLong("AstralProjection.AuraCooldown");
        screamCooldown = AbilityConfig.getLong("AstralProjection.ScreamCooldown");
        possessCooldown = AbilityConfig.getLong("AstralProjection.PossessCooldown");

        start();
        // Set after start so a per-world MaxUses override is used
        usesRemaining = maxUses;
    }

    @Override
    public void progress() {
        if (Objects.isNull(mannequin)) {
            if (!isCharged) {
                if (player.isSneaking()) {
                    chargeProjection();
                } else {
                    remove();
                }
            } else {
                if (player.isSneaking()) {
                    Location eyeLoc = player.getEyeLocation();
                    AranarthBendingUtils.spawnParticle(player.getWorld(), Particle.ENCHANT, eyeLoc, 4, 0.25, 0.25, 0.25, 0.05);
                } else {
                    launchAstralForm();
                }
            }
        } else {
            boolean isExceedingRange = player.getLocation().distance(mannequin.getLocation()) > range;
            if (isExceedingRange
                    || (sneakToggleNum == 4 && !isSneakToggleExceeded())
                    || (abilityStart + duration < System.currentTimeMillis())) {
                endAbility();
                return;
            }

            if (toggleStart != 0 && isSneakToggleExceeded()) {
                toggleStart = 0;
                sneakToggleNum = 0;
            }

            if (!player.isSneaking()) {
                if (sneakToggleNum % 2 != 0) {
                    sneakToggleNum++;
                }
            } else {
                if (sneakToggleNum % 2 == 0) {
                    if (toggleStart == 0) {
                        toggleStart = System.currentTimeMillis();
                    }
                    sneakToggleNum++;
                }
            }

            AranarthBendingUtils.spawnParticle(player.getWorld(), Particle.END_ROD, player.getLocation(), 1, 0.2, 0.2, 0.2, 0.0);
        }
    }

    private void launchAstralForm() {
        Mannequin m = (Mannequin) player.getWorld().spawnEntity(player.getLocation(), EntityType.MANNEQUIN);
        m.setProfile(ResolvableProfile.resolvableProfile(player.getPlayerProfile()));
        m.setPose(Pose.SNEAKING);
        // Never saved with the chunk, so a crash cannot leave a mannequin wearing the armor behind
        m.setPersistent(false);
        this.mannequin = m;
        abilityStart = System.currentTimeMillis();

        // Armor left over from the old Invisibility system is put back on first, so that the mannequin wears it
        InvisibilityListener.restoreArmor(player);

        // Transfer armor: save to field + PDC, equip on mannequin, strip from player
        storedArmor = player.getInventory().getArmorContents().clone();
        persistArmorToPlayer(player, storedArmor);
        equipArmorOnMannequin(m, storedArmor);
        player.getInventory().setArmorContents(new ItemStack[4]);

        // Snapshot effects BEFORE adding invisibility, transfer to mannequin, clear from player
        storedEffects = player.getActivePotionEffects();
        storedInvisibility = player.getPotionEffect(PotionEffectType.INVISIBILITY);
        for (PotionEffect effect : storedEffects) {
            // The body must stay visible so that it can still be found and struck
            if (effect.getType() == PotionEffectType.INVISIBILITY) {
                continue;
            }
            m.addPotionEffect(effect);
        }
        for (PotionEffect effect : storedEffects) {
            player.removePotionEffect(effect.getType());
        }

        // Store pre-projection glowing state for accurate restoration
        wasGlowing = player.isGlowing();

        player.setAllowFlight(true);
        player.setFlying(true);
        // Immediately launch upward so the player is airborne without manual input
        player.setVelocity(new Vector(0, 0.5, 0));
        player.setInvulnerable(true);
        player.setCollidable(false);

        activeProjections.put(player.getUniqueId(), this);
        MultiAbilityManager.bindMultiAbility(player, "AstralProjection");
        // Start a dedicated task registered AFTER PK's own tick loop so it always runs last
        // each tick, ensuring our invisibility and glowing are never overridden by PK internals.
        // Starts 2 ticks out so bindMultiAbility's own deferred work has fully settled first.
        projectionEffectTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!isProjecting(player.getUniqueId())) {
                    cancel();
                    return;
                }
                player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 60, 0, false, false, false));
                player.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, false, false, false));
                player.setGlowing(true);
            }
        }.runTaskTimer(AranarthCore.getInstance(), 2L, 1L);

        player.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 1F, 0.7F);
    }

    public void endAbility() {
        if (Objects.isNull(mannequin)) {
            bPlayer.addCooldown(this);
            remove();
            return;
        }
        Location bodyLocation = mannequin.getLocation();
        // restorePlayer must run before mannequin.remove() so it can read ticked-down effects
        restorePlayer();
        mannequin.remove();
        mannequin = null;
        if (!player.isDead()) {
            player.teleport(bodyLocation);
            player.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 1F, 1.3F);
        }
        bPlayer.addCooldown(this);
        remove();
    }

    public void endAbilityWithDamage(double damage) {
        Location bodyLocation = (Objects.nonNull(mannequin)) ? mannequin.getLocation() : player.getLocation();
        // restorePlayer must run before mannequin.remove() so it can read ticked-down effects
        restorePlayer();
        if (Objects.nonNull(mannequin)) {
            mannequin.remove();
            mannequin = null;
        }
        if (!player.isDead()) {
            player.teleport(bodyLocation);
            player.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 1F, 1.3F);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "bending.astral_body_struck")));
        }
        bPlayer.addCooldown(this);
        remove();
        if (!player.isDead()) {
            player.damage(damage);
        }
    }

    @Override
    public void remove() {
        // Guard: restore state if still projecting (e.g. forced PK removal)
        if (activeProjections.containsKey(player.getUniqueId())) {
            restorePlayer();
            if (Objects.nonNull(mannequin)) {
                mannequin.remove();
                mannequin = null;
            }
            activeProjections.remove(player.getUniqueId());
        }
        MultiAbilityManager.unbindMultiAbility(player);
        super.remove();
    }

    /**
     * Restores the player's old potion effects and armor upon the end of the ability.
     */
    private void restorePlayer() {
        // endAbility() restores the player and then calls remove(), which would otherwise restore them a second time
        // and strip the Invisibility potion that was just given back
        if (isRestored) {
            return;
        }
        isRestored = true;
        if (Objects.nonNull(projectionEffectTask)) {
            projectionEffectTask.cancel();
            projectionEffectTask = null;
        }
        player.setAllowFlight(false);
        player.setFlying(false);
        player.setInvulnerable(false);
        player.setGlowing(wasGlowing);
        player.setCollidable(true);
        // Remove projection effects before restoring - don't let them linger or be double-applied
        player.removePotionEffect(PotionEffectType.INVISIBILITY);
        player.removePotionEffect(PotionEffectType.GLOWING);

        // Transfer effects back from the mannequin (reflects ticked-down durations during projection).
        // Fall back to the original snapshot only if the mannequin is already gone.
        if (Objects.nonNull(mannequin)) {
            for (PotionEffect effect : mannequin.getActivePotionEffects()) {
                player.addPotionEffect(effect);
            }
        } else if (Objects.nonNull(storedEffects)) {
            for (PotionEffect effect : storedEffects) {
                if (effect.getType() == PotionEffectType.INVISIBILITY) {
                    continue;
                }
                player.addPotionEffect(effect);
            }
        }
        storedEffects = null;
        // The Invisibility potion kept ticking down during the projection
        if (Objects.nonNull(storedInvisibility)) {
            if (storedInvisibility.isInfinite()) {
                player.addPotionEffect(storedInvisibility);
            } else {
                int elapsedTicks = (int) ((System.currentTimeMillis() - abilityStart) / 50);
                int remaining = storedInvisibility.getDuration() - elapsedTicks;
                if (remaining > 0) {
                    player.addPotionEffect(storedInvisibility.withDuration(remaining));
                }
            }
            storedInvisibility = null;
        }

        // Restore armor from the in-memory store (covers all normal end paths)
        if (Objects.nonNull(storedArmor)) {
            player.getInventory().setArmorContents(storedArmor);
            storedArmor = null;
        }
        clearArmorFromPdc(player);
    }

    // -------------------------------------------------------------------------
    // Armor helpers
    // -------------------------------------------------------------------------

    /**
     * Equips the player's armor on the mannequin.
     */
    private static void equipArmorOnMannequin(Mannequin mannequin, ItemStack[] armor) {
        EntityEquipment eq = mannequin.getEquipment();
        if (Objects.isNull(eq)) {
            return;
        }
        // getArmorContents order: [boots, leggings, chestplate, helmet]
        eq.setBoots(armor[0]);
        eq.setLeggings(armor[1]);
        eq.setChestplate(armor[2]);
        eq.setHelmet(armor[3]);
    }

    /**
     * Persists armor pieces to the player's PersistentDataContainer so they can
     * be recovered if the server crashes before the projection ends cleanly.
     */
    private static void persistArmorToPlayer(Player player, ItemStack[] armor) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        for (int i = 0; i < armor.length; i++) {
            if (Objects.nonNull(armor[i]) && armor[i].getType() != Material.AIR) {
                NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), PDC_ARMOR_PREFIX + i);
                pdc.set(key, PersistentDataType.BYTE_ARRAY, armor[i].serializeAsBytes());
            }
        }
    }

    /**
     * Removes all persisted armor entries from the player (called after a successful restore).
     */
    private static void clearArmorFromPdc(Player player) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        for (int i = 0; i < 4; i++) {
            pdc.remove(new NamespacedKey(AranarthCore.getInstance(), PDC_ARMOR_PREFIX + i));
        }
    }

    /**
     * Restores the player's persisted armor upon server join for crash recovery.
     */
    public static void restoreArmorFromPdc(Player player) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        ItemStack[] armor = new ItemStack[4];
        boolean found = false;
        for (int i = 0; i < 4; i++) {
            NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), PDC_ARMOR_PREFIX + i);
            if (pdc.has(key, PersistentDataType.BYTE_ARRAY)) {
                byte[] bytes = pdc.get(key, PersistentDataType.BYTE_ARRAY);
                armor[i] = ItemStack.deserializeBytes(bytes);
                pdc.remove(key);
                found = true;
            }
        }
        if (found) {
            player.getInventory().setArmorContents(armor);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "bending.astral_armor_restored")));
        }
    }

    // -------------------------------------------------------------------------
    // Sub-ability activation - triggered by the listener on left-click per slot
    // -------------------------------------------------------------------------

    /**
     * Slot 0: Emit a disorienting aura (Slowness II + Nausea) in a 5-block radius.
     */
    public void activateAura() {
        if (!isAuraReady()) {
            int cooldown = (int) (bPlayer.getCooldown("Aura") - System.currentTimeMillis()) / 1000 + 1;
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "bending.astral_cooldown", "ability", "Aura", "seconds", cooldown)));
            return;
        }
        if (!consumeUse()) {
            return;
        }

        double radius = 5.0;
        int durationTicks = 100; // 5 seconds
        Location loc = player.getLocation();

        for (double angle = 0; angle < Math.PI * 2; angle += Math.PI / 16) {
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            AranarthBendingUtils.spawnParticle(player.getWorld(), Particle.WITCH, loc.clone().add(x, 0.5, z), 3, 0.1, 0.1, 0.1, 0);
            AranarthBendingUtils.spawnParticle(player.getWorld(), Particle.WITCH, loc.clone().add(x, 1.5, z), 2, 0.1, 0.1, 0.1, 0);
        }

        for (Entity entity : player.getWorld().getNearbyEntities(loc, radius, radius, radius)) {
            if (entity.equals(player) || entity.equals(mannequin)) {
                continue;
            }
            if (entity instanceof LivingEntity living) {
                living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, durationTicks, 1, false, true, true));
                living.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, durationTicks, 0, false, true, true));
            }
        }

        bPlayer.addCooldown("Aura", auraCooldown);
        endIfOutOfUses();
    }

    /**
     * Slot 1: Release a ghastly scream that erupts soul particles and damages nearby entities.
     */
    public void activateScream() {
        if (!isScreamReady()) {
            int cooldown = (int) (bPlayer.getCooldown("Scream") - System.currentTimeMillis()) / 1000 + 1;
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "bending.astral_cooldown", "ability", "Scream", "seconds", cooldown)));
            return;
        }
        if (!consumeUse()) {
            return;
        }

        double radius = 4.0;
        double damage = 2.0;
        Location loc = player.getLocation();

        player.getWorld().playSound(loc, Sound.ENTITY_GHAST_SCREAM, 2.0F, 0.8F);

        for (double pitch = 0; pitch <= Math.PI; pitch += Math.PI / 8) {
            for (double yaw = 0; yaw < Math.PI * 2; yaw += Math.PI / 8) {
                double x = Math.sin(pitch) * Math.cos(yaw) * radius;
                double y = Math.cos(pitch) * radius;
                double z = Math.sin(pitch) * Math.sin(yaw) * radius;
                AranarthBendingUtils.spawnParticle(player.getWorld(), Particle.SOUL, loc.clone().add(x, y, z), 2, 0.1, 0.1, 0.1, 0);
            }
        }
        AranarthBendingUtils.spawnParticle(player.getWorld(), Particle.SOUL_FIRE_FLAME, loc, 30, 0.5, 0.5, 0.5, 0.05);

        subAbilityDamaging.add(player.getUniqueId());
        for (Entity entity : player.getWorld().getNearbyEntities(loc, radius, radius, radius)) {
            if (entity.equals(player) || entity.equals(mannequin)) {
                continue;
            }
            if (entity instanceof LivingEntity living) {
                living.damage(damage, player);
            }
        }
        subAbilityDamaging.remove(player.getUniqueId());

        bPlayer.addCooldown("Scream", screamCooldown);
        endIfOutOfUses();
    }

    /**
     * Slot 2: Possess a player in line of sight within 8 blocks, scrambling their movement.
     */
    public void activatePossess() {
        if (!isPossessReady()) {
            int cooldown = (int) (bPlayer.getCooldown("Possess") - System.currentTimeMillis()) / 1000 + 1;
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "bending.astral_cooldown", "ability", "Possess", "seconds", cooldown)));
            return;
        }

        Player victim = findPossessTarget();
        if (Objects.isNull(victim)) {
            return;
        }

        if (!consumeUse()) {
            return;
        }

        victim.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 80, 1, false, true, true));
        victim.sendMessage(ChatUtils.chatMessage(Lang.getFor(victim, "bending.astral_force_seizes")));

        new BukkitRunnable() {
            private int ticks = 0;
            private final Random rand = new Random();

            @Override
            public void run() {
                if (ticks >= 60 || !victim.isOnline() || victim.isDead()) {
                    victim.sendMessage(ChatUtils.chatMessage(Lang.getFor(victim, "bending.astral_regain_control")));
                    cancel();
                    return;
                }
                if (ticks % 8 == 0) {
                    double x = (rand.nextDouble() - 0.5) * 1.2;
                    double z = (rand.nextDouble() - 0.5) * 1.2;
                    victim.setVelocity(new Vector(x, 0.15, z));
                }
                ticks++;
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0L, 1L);

        bPlayer.addCooldown("Possess", possessCooldown);
        endIfOutOfUses();
    }

    /**
     * Finds a valid possession target: a Survival player the caster is roughly looking at within 8 blocks.
     * Requires line of sight and the target to be within ~25 degrees of the look direction.
     */
    private Player findPossessTarget() {
        Vector lookDir = player.getLocation().getDirection().normalize();
        for (Entity entity : player.getNearbyEntities(8, 8, 8)) {
            if (!(entity instanceof Player candidate)) {
                continue;
            }
            if (candidate.getGameMode() != GameMode.SURVIVAL) {
                continue;
            }
            if (isProjecting(candidate.getUniqueId())) {
                continue;
            }
            if (!player.hasLineOfSight(entity)) {
                continue;
            }
            Vector toTarget = entity.getLocation().toVector()
                    .subtract(player.getLocation().toVector()).normalize();
            if (toTarget.dot(lookDir) > 0.9) {
                return candidate;
            }
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // Use and cooldown helpers
    // -------------------------------------------------------------------------

    private boolean consumeUse() {
        if (usesRemaining <= 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "bending.astral_no_uses")));
            return false;
        }
        usesRemaining--;
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "bending.astral_uses_remaining", "current", usesRemaining, "max", maxUses)));
        return true;
    }

    /**
     * Returns the player to their body as soon as the last sub-ability use has been spent.
     */
    private void endIfOutOfUses() {
        if (usesRemaining <= 0) {
            endAbility();
        }
    }

    public int getUsesRemaining() {
        return usesRemaining;
    }

    private boolean isAuraReady() {
        return !bPlayer.isOnCooldown("Aura");
    }

    private boolean isScreamReady() {
        return !bPlayer.isOnCooldown("Scream");
    }

    private boolean isPossessReady() {
        return !bPlayer.isOnCooldown("Possess");
    }

    // -------------------------------------------------------------------------
    // Static access
    // -------------------------------------------------------------------------

    public static boolean isProjecting(UUID uuid) {
        return activeProjections.containsKey(uuid);
    }

    public static AstralProjection getActiveProjection(UUID uuid) {
        return activeProjections.get(uuid);
    }

    public static HashMap<UUID, AstralProjection> getActiveProjections() {
        return activeProjections;
    }

    public static boolean isSubAbilityDamaging(UUID uuid) {
        return subAbilityDamaging.contains(uuid);
    }

    /**
     * Ends all active AstralProjections, teleporting each player back to their
     * mannequin location and restoring their state. Safe to call on PK reload or
     * plugin disable.
     */
    public static void endAllProjections() {
        new ArrayList<>(activeProjections.values()).forEach(AstralProjection::endAbility);
    }

    // -------------------------------------------------------------------------
    // PK ability interface
    // -------------------------------------------------------------------------

    @Override
    public boolean isSneakAbility() {
        return true;
    }

    @Override
    public boolean isHarmlessAbility() {
        return false;
    }

    @Override
    public long getCooldown() {
        return cooldown;
    }

    @Override
    public String getName() {
        return "AstralProjection";
    }

    @Override
    public Location getLocation() {
        return player.getLocation();
    }

    @Override
    public ArrayList<MultiAbilityInfoSub> getMultiAbilities() {
        ArrayList<MultiAbilityInfoSub> abils = new ArrayList<>();
        abils.add(new MultiAbilityInfoSub("Aura", Element.SPIRITUAL));
        abils.add(new MultiAbilityInfoSub("Scream", Element.SPIRITUAL));
        abils.add(new MultiAbilityInfoSub("Possess", Element.SPIRITUAL));
        return abils;
    }

    public void chargeProjection() {
        if (!isCharged) {
            if (chargeDuration != 0) {
                if (System.currentTimeMillis() > getStartTime() + chargeDuration) {
                    isCharged = true;
                }
            }
        }
    }

    public boolean isSneakToggleExceeded() {
        return System.currentTimeMillis() - toggleStart > 500;
    }

    public Mannequin getMannequin() {
        return mannequin;
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
        if (Objects.nonNull(player) && activeProjections.containsKey(player.getUniqueId())) {
            restorePlayer();
            if (Objects.nonNull(mannequin)) {
                mannequin.remove();
                mannequin = null;
            }
            activeProjections.remove(player.getUniqueId());
            MultiAbilityManager.unbindMultiAbility(player);
        }
    }

    @Override
    public String getAuthor() {
        return "Aearost";
    }

    @Override
    public String getVersion() {
        return "1.0";
    }

    @Override
    public String getDescription() {
        return "This Spiritual ability allows the bender to leave their body, and project themselves as a flying, invisible, and invulnerable form. " +
                "While projecting, up to " + AbilityConfig.getInt("AstralProjection.MaxUses") + " sub-abilities can be used: " +
                "Aura (Slowness + Nausea in radius), Scream (soul burst + damage), and Possess (disorient a nearby player's movement). " +
                "Enemies who strike your body will snap you back and deal that damage to you. " +
                "Travel too far away from your body, or double-tap sneak to return early.\n" +
                ChatUtils.translateToColor("&fTo activate: Hold sneak until you see particles") + "\n" +
                ChatUtils.translateToColor("&fTo cancel: Double-tap Sneak") + "\n" +
                ChatUtils.translateToColor("&fSub-abilities: Left-click while projecting with the correct hotbar slot selected");
    }
}
