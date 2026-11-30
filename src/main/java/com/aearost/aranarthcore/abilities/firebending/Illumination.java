package com.aearost.aranarthcore.abilities.firebending;

import com.aearost.aranarthcore.utils.AbilityConfig;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.FireAbility;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.ability.WaterAbility;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents the Illumination fire passive, which keeps a small flame by the player's hand that lights up dark areas
 * while they sneak and grows brighter with each left-click.
 */
public class Illumination extends FireAbility implements AddonAbility, PassiveAbility {

    /** Ticks between hand flame particles. */
    private static final int PARTICLE_INTERVAL_TICKS = 3;
    /** Ticks between resending the light block, so players who come into range also see it. */
    private static final int RESEND_INTERVAL_TICKS = 10;
    private static final int MAX_BLOCK_LIGHT = 15;

    private static final Map<UUID, Illumination> activeInstances = new HashMap<>();

    private int darkThreshold;
    private int lightPerClick;
    private int maxLightLevel;
    private long refreshWindow;
    private long idleFadeInterval;
    private long releaseFadeInterval;
    private double anchorRange;

    private int lightLevel;
    private long lastClickTime;
    private long lastFadeTime;
    private boolean released;
    private int ticks;
    /** The block currently shown to clients as a light block, or null when no open block is in range. */
    private Block lightBlock;
    private int sentLightLevel;

    /**
     * Lights the flame for the player if they are sneaking in a dark area.
     *
     * @param player The player.
     */
    public Illumination(Player player) {
        super(player);

        if (Objects.isNull(bPlayer) || !bPlayer.canBendPassive(this) || !bPlayer.canUsePassive(this)) {
            return;
        }
        if (!player.isSneaking() || WaterAbility.isWater(player.getEyeLocation().getBlock())) {
            return;
        }

        darkThreshold = AbilityConfig.getInt("Illumination.DarkThreshold");
        lightPerClick = AbilityConfig.getInt("Illumination.LightPerClick");
        maxLightLevel = Math.min(MAX_BLOCK_LIGHT, AbilityConfig.getInt("Illumination.MaxLightLevel"));
        refreshWindow = AbilityConfig.getLong("Illumination.RefreshWindow");
        idleFadeInterval = AbilityConfig.getLong("Illumination.IdleFadeInterval");
        releaseFadeInterval = AbilityConfig.getLong("Illumination.ReleaseFadeInterval");
        anchorRange = AbilityConfig.getDouble("Illumination.AnchorRange");
        if (!isDark()) {
            return;
        }

        lightLevel = Math.min(maxLightLevel, AbilityConfig.getInt("Illumination.StartLightLevel"));
        lastClickTime = System.currentTimeMillis();
        lastFadeTime = lastClickTime;
        activeInstances.put(player.getUniqueId(), this);
        start();
    }

    /**
     * Lights the flame for the player, or brightens and refreshes it if it is already lit.
     *
     * @param player The player who left-clicked while sneaking.
     */
    public static void onLeftClick(Player player) {
        Illumination existing = activeInstances.get(player.getUniqueId());
        if (Objects.isNull(existing)) {
            new Illumination(player);
            return;
        }

        existing.refresh();
    }

    /**
     * Checks whether the player's held slot is free for Illumination, meaning nothing else is bound to it.
     *
     * @param bendingPlayer The player's bending data.
     * @return True if the held slot has no ability bound, or has Illumination bound from before it became a passive.
     */
    public static boolean isSlotFree(BendingPlayer bendingPlayer) {
        CoreAbility bound = bendingPlayer.getBoundAbility();
        return Objects.isNull(bound) || bound instanceof Illumination;
    }

    private void refresh() {
        if (!player.isSneaking()) {
            return;
        }

        released = false;
        lightLevel = Math.min(maxLightLevel, lightLevel + lightPerClick);
        lastClickTime = System.currentTimeMillis();
        lastFadeTime = lastClickTime;
    }

    /**
     * Keeps the flame by the player's hand, fades it while idle, after releasing sneak or in bright areas, and moves the
     * client-side light block along with the hand.
     */
    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead()) {
            remove();
            return;
        }
        if (!bPlayer.canBendPassive(this) || !bPlayer.canUsePassive(this)) {
            remove();
            return;
        }
        if (WaterAbility.isWater(player.getEyeLocation().getBlock())) {
            remove();
            return;
        }

        if (!player.isSneaking()) {
            released = true;
        }
        updateLightLevel();
        if (lightLevel <= 0) {
            remove();
            return;
        }

        Location hand = GeneralMethods.getMainHandLocation(player);
        if (ticks % PARTICLE_INTERVAL_TICKS == 0) {
            playFirebendingParticles(hand, 1, 0.05, 0.05, 0.05);
        }
        updateLightBlock(hand.getBlock());
        ticks++;
    }

    /**
     * Lowers the light level one step at a time, quickly once sneak is released or the area is bright, and slowly once
     * the player has gone too long without clicking.
     */
    private void updateLightLevel() {
        long now = System.currentTimeMillis();
        boolean fastFade = released || !isDark();
        boolean idle = now - lastClickTime >= refreshWindow;
        if (!fastFade && !idle) {
            lastFadeTime = now;
            return;
        }

        long interval = fastFade ? releaseFadeInterval : idleFadeInterval;
        if (now - lastFadeTime >= interval) {
            lightLevel--;
            lastFadeTime = now;
        }
    }

    /**
     * Shows the light block in the hand's block when it is open. Otherwise the light stays at the last open block until
     * the hand moves more than {@code AnchorRange} blocks away from it.
     *
     * @param handBlock The block the player's hand is in.
     */
    private void updateLightBlock(Block handBlock) {
        Block target = null;
        if (handBlock.getType().isAir()) {
            target = handBlock;
        } else if (Objects.nonNull(lightBlock) && lightBlock.getType().isAir() && lightBlock.getWorld().equals(handBlock.getWorld())
                && lightBlock.getLocation().distanceSquared(handBlock.getLocation()) <= anchorRange * anchorRange) {
            target = lightBlock;
        }

        if (Objects.isNull(target)) {
            revertLightBlock();
            return;
        }

        if (!target.equals(lightBlock)) {
            revertLightBlock();
            lightBlock = target;
            sendLightBlock(false);
        } else if (sentLightLevel != lightLevel) {
            sendLightBlock(false);
        } else if (ticks % RESEND_INTERVAL_TICKS == 0) {
            sendLightBlock(true);
        }
    }

    /**
     * Sends the light block at the current light level to every player in the world.
     *
     * @param resetFirst True to send the real block first, as clients that were out of range for the first change
     * ignore further changes to the same block otherwise.
     */
    private void sendLightBlock(boolean resetFirst) {
        BlockData lightData = Material.LIGHT.createBlockData();
        ((Levelled) lightData).setLevel(lightLevel);
        Location location = lightBlock.getLocation();
        for (Player viewer : lightBlock.getWorld().getPlayers()) {
            if (resetFirst) {
                viewer.sendBlockChange(location, lightBlock.getBlockData());
            }
            viewer.sendBlockChange(location, lightData);
        }
        sentLightLevel = lightLevel;
    }

    private void revertLightBlock() {
        if (Objects.isNull(lightBlock)) {
            return;
        }

        Location location = lightBlock.getLocation();
        BlockData realData = lightBlock.getBlockData();
        for (Player viewer : lightBlock.getWorld().getPlayers()) {
            viewer.sendBlockChange(location, realData);
        }
        lightBlock = null;
        sentLightLevel = 0;
    }

    private boolean isDark() {
        return player.getEyeLocation().getBlock().getLightLevel() < darkThreshold;
    }

    @Override
    public void remove() {
        super.remove();
        activeInstances.remove(player.getUniqueId());
        revertLightBlock();
    }

    @Override
    public boolean isInstantiable() {
        return false;
    }

    @Override
    public boolean isProgressable() {
        return true;
    }

    @Override
    public boolean isSneakAbility() {
        return true;
    }

    @Override
    public boolean isHarmlessAbility() {
        return true;
    }

    @Override
    public long getCooldown() {
        return 0;
    }

    @Override
    public Location getLocation() {
        return player.getEyeLocation();
    }

    @Override
    public String getName() {
        return "Illumination";
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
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
        return "Hold a flame in your hand to light up the darkness. While sneaking in a dark area, " +
                "left-click numerous times with an unbound slot to light the flame, clicking to keep it lit. The flame slowly " +
                "fades if you stop clicking for 5 seconds, and quickly dies out once you release sneak.";
    }
}
