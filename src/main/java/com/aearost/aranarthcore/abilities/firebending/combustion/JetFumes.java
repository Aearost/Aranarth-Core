package com.aearost.aranarthcore.abilities.firebending.combustion;

import com.aearost.aranarthcore.objects.SmokeField;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.ScorchedArmorUtils;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.ComboAbility;
import com.projectkorra.projectkorra.ability.CombustionAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.util.ComboManager.AbilityInformation;
import com.projectkorra.projectkorra.ability.util.ComboUtil;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.firebending.FireJet;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class JetFumes extends CombustionAbility implements AddonAbility, ComboAbility {

    public enum Phase {FLYING, DISPERSING}

    @Attribute("PuffLifespan")
    private long puffLifespan;
    private static final long TRAIL_PUFF_INTERVAL_MS = 100L;
    /** Milliseconds during which a new trail cloud does not affect the caster flying out of it. */
    private static final long CASTER_GRACE_PERIOD_MS = 1000L;
    private static final long SOUND_INTERVAL_MS = 50L;
    private double sourceRadius;
    private long fireJetCooldown;

    @Attribute(Attribute.DURATION)
    private long duration;
    @Attribute("FlightSpeed")
    private double flightSpeed;
    @Attribute("PuffRadius")
    private double puffRadius;

    private Phase phase;
    private long flightStartTime;
    private long lastTrailPuffTime;
    private long lastSoundTime;

    private SmokeField smokeField;

    private static final Map<UUID, JetFumes> ACTIVE_INSTANCES = new HashMap<>();
    private long cooldown;

    private boolean started = false;
    private long flightEndTime = 0L;

    public JetFumes(Player player) {
        super(player);

        if (!bPlayer.canBendIgnoreBindsCooldowns(this)) {
            return;
        }
        if (bPlayer.isOnCooldown(this)) {
            return;
        }
        if (!NoxiousFumes.wasRecentlyCharged(player.getUniqueId())) {
            return;
        }

        duration = AbilityConfig.getLong("JetFumes.Duration");
        flightSpeed = AbilityConfig.getDouble("JetFumes.FlightSpeed");
        puffRadius = AbilityConfig.getDouble("JetFumes.PuffRadius");
        cooldown = AbilityConfig.getLong("JetFumes.Cooldown");
        puffLifespan = AbilityConfig.getLong("JetFumes.PuffLifespan");
        sourceRadius = AbilityConfig.getDouble("JetFumes.SourceRadius");
        fireJetCooldown = AbilityConfig.getLong("JetFumes.FireJetCooldown");
        smokeField = new SmokeField(player, AbilityConfig.getLong("JetFumes.EffectInterval"),
                AbilityConfig.getInt("JetFumes.BaseEffectDurationTicks"), Integer.MAX_VALUE, CASTER_GRACE_PERIOD_MS, false);

        phase = Phase.FLYING;
        flightStartTime = System.currentTimeMillis();
        lastTrailPuffTime = 0L;
        lastSoundTime = 0L;

        // Must be near a fire or lava source to launch, or with Scorched Aranarthium any burning entity
        if (!isNearFireOrLava(player, sourceRadius) && !ScorchedArmorUtils.hasBurningSource(player, sourceRadius)) {
            return;
        }

        NoxiousFumes.clearChargeTimestamp(player.getUniqueId());

        // Register as active BEFORE removing FireJet so that the PlayerCooldownChangeEvent
        // listener can intercept and cancel the cooldown PK applies inside remove().
        ACTIVE_INSTANCES.put(player.getUniqueId(), this);

        // Remove any active FireJet so it doesn't conflict with JetFumes' own flight.
        FireJet activeFireJet = CoreAbility.getAbility(player, FireJet.class);
        if (Objects.nonNull(activeFireJet)) {
            activeFireJet.remove();
        }
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, 0.6f, 0.8f);

        start();
        started = true;
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            smokeField.clear();
            remove();
            return;
        }
        switch (phase) {
            case FLYING -> progressFlying();
            case DISPERSING -> progressDispersing();
        }
    }

    private void progressFlying() {
        // Suppress any FireJet that activates during flight.
        // The PlayerCooldownChangeEvent listener blocks any cooldown PK applies via remove().
        FireJet activeFireJet = CoreAbility.getAbility(player, FireJet.class);
        if (Objects.nonNull(activeFireJet)) {
            activeFireJet.remove();
        }

        long now = System.currentTimeMillis();
        if (now - flightStartTime >= duration) {
            endFlight();
            return;
        }
        tickFlight();
        spawnFlightParticles();
        tickTrail(now);
        smokeField.tick(puffRadius);
        tickSounds(now);
    }

    private void progressDispersing() {
        smokeField.tick(puffRadius);
        if (smokeField.isEmpty()) {
            remove();
        }
    }

    public void onLeftClick() {
        if (phase == Phase.FLYING && System.currentTimeMillis() - getStartTime() > 250) {
            endFlight();
        }
    }

    private void endFlight() {
        phase = Phase.DISPERSING;
        flightEndTime = System.currentTimeMillis();
        bPlayer.addCooldown("JetFumes", cooldown);
        bPlayer.addCooldown("FireJet", fireJetCooldown);
    }

    private void tickFlight() {
        Vector velocity = player.getEyeLocation().getDirection().normalize().multiply(flightSpeed);
        player.setVelocity(velocity);
        player.setFallDistance(0f);
        player.setFireTicks(0);
    }

    private void spawnFlightParticles() {
        Location loc = player.getLocation().add(0, 1, 0);
        AranarthBendingUtils.spawnParticle(player.getWorld(), Particle.FLAME, loc, 4, 0.25, 0.4, 0.25, 0.02);
    }

    private void tickTrail(long now) {
        if (now - lastTrailPuffTime >= TRAIL_PUFF_INTERVAL_MS) {
            smokeField.addCloud(player.getLocation().add(0, 1, 0), puffLifespan);
            lastTrailPuffTime = now;
        }
    }

    private void tickSounds(long now) {
        if (now - lastSoundTime >= SOUND_INTERVAL_MS) {
            lastSoundTime = now;
            Location loc = player.getLocation();
            loc.getWorld().playSound(loc, Sound.ENTITY_CREEPER_PRIMED, 0.5f, 0.5f);
        }
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.containsKey(uuid);
    }

    public static JetFumes getActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.get(uuid);
    }

    private static boolean isNearFireOrLava(Player player, double radius) {
        int r = (int) Math.ceil(radius);
        double radiusSq = radius * radius;
        Location loc = player.getLocation();
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if (x * x + y * y + z * z > radiusSq) {
                        continue;
                    }
                    Material mat = loc.getBlock().getRelative(x, y, z).getType();
                    if (mat == Material.FIRE || mat == Material.SOUL_FIRE || mat == Material.LAVA) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public void remove() {
        super.remove(); // PK applies getCooldown() here, resetting JetFumes to 12s from now
        CoreAbility fireJetAbility = CoreAbility.getAbility("FireJet");
        long fireJetCooldown = Objects.nonNull(fireJetAbility) ? fireJetAbility.getCooldown() : 7000L;
        // Remove from active instances BEFORE applying cooldowns so the PlayerCooldownChangeEvent
        // listener allows them through (it only blocks while the player is still in ACTIVE_INSTANCES).
        ACTIVE_INSTANCES.remove(player.getUniqueId());
        if (started) {
            if (flightEndTime == 0) {
                // endFlight() was never called (e.g. player died or disconnected mid-flight)
                bPlayer.addCooldown("FireJet", fireJetCooldown);
                bPlayer.addCooldown("JetFumes", cooldown);
            } else {
                // endFlight() already started both cooldowns, but super.remove() just reset
                // JetFumes to a fresh 12s. Restore the correct remaining time.
                long elapsed = System.currentTimeMillis() - flightEndTime;
                long remaining = cooldown - elapsed;
                if (remaining > 0) {
                    bPlayer.addCooldown("JetFumes", remaining);
                } else {
                    bPlayer.getCooldowns().remove("JetFumes");
                }
            }
        }
    }

    @Override
    public boolean isSneakAbility() {
        return false;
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
        return "JetFumes";
    }

    @Override
    public Location getLocation() {
        if (Objects.nonNull(smokeField) && !smokeField.isEmpty()) {
            return smokeField.getFirstCenter();
        }
        return player.getLocation();
    }

    public Phase getPhase() {
        return phase;
    }

    @Override
    public Object createNewComboInstance(Player player) {
        return new JetFumes(player);
    }

    @Override
    public ArrayList<AbilityInformation> getCombination() {
        return ComboUtil.generateCombinationFromList(this, new ArrayList<>(Arrays.asList(
                "FireJet:SHIFT_DOWN",
                "FireJet:SHIFT_UP",
                "FireJet:SHIFT_DOWN",
                "FireJet:SHIFT_UP",
                "NoxiousFumes:SHIFT_DOWN",
                "FireJet:LEFT_CLICK"
        )));
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
        ACTIVE_INSTANCES.clear();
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
        return "Harness the toxic fumes from a fire or lava source to launch yourself through the air, " +
                "leaving poisonous clouds of smoke in your trail.\n" +
                ChatUtils.translateToColor(
                        "&fUsage: FireJet (Tap Shift) > FireJet (Tap Shift) > " +
                                "NoxiousFumes (Hold Shift) > FireJet (Left-Click if NoxiousFumes is charged)");
    }
}
