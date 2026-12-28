package com.aearost.aranarthcore.event.world;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.WorldEvent;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DiscordUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PermissionUtils;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

public class WorldEventManager implements Listener {

    private static WorldEventManager instance;
    private final Map<UUID, Integer> nightBlindnessCounts = new HashMap<>();
    private final Random random = new Random();

    public WorldEventManager(AranarthCore plugin) {
        instance = this;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public static WorldEventManager getInstance() {
        return instance;
    }

    /**
     * Starts the given world event at the specified intensity.
     * Broadcasts announcement and applies effects to all online players.
     *
     * @param event The world event to start.
     * @param intensity 0=Weak, 1=Normal, 2=Strong
     */
    public void startEvent(WorldEvent event, int intensity) {
        AranarthUtils.setActiveWorldEvent(event);
        AranarthUtils.setActiveWorldEventIntensity(intensity);

        if (!AranarthCore.isSmpServer()) {
            String title = ChatUtils.translateToColor(event.getTitleText(intensity));
            String subtitle = ChatUtils.translateToColor(event.getSubtitleText(intensity));
            String descMsg = ChatUtils.chatMessage(event.getSubtitleText(intensity));
            for (Player player : Bukkit.getOnlinePlayers()) {
                String worldName = player.getWorld().getName();
                if (!AranarthUtils.isSurvivalWorld(worldName) || worldName.equals("spawn") || worldName.equals("shops")) {
                    continue;
                }
                player.sendTitle(title, subtitle, 20, 120, 20);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "world_event.begun", "event", event.getColor() + event.getName(intensity))));
                player.sendMessage(descMsg);
            }

            if (AranarthCore.isPublicServer()) {
                DiscordUtils.worldEventMessage(event, intensity, true);
            }
        }

        if (event.isElementalEvent()) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                applyElementalEventToPlayer(player, event);
            }
        }
        AranarthUtils.setWorldEventStartTime(System.currentTimeMillis());
        PersistenceUtils.saveServerDate();
        AranarthCore.getInstance().getLogger().info("World Event started: " + event.getName(intensity));
    }

    /**
     * Ends the currently active world event.
     */
    public void endEvent() {
        WorldEvent event = AranarthUtils.getActiveWorldEvent();
        if (Objects.isNull(event)) {
            return;
        }
        int intensity = AranarthUtils.getActiveWorldEventIntensity();

        AranarthUtils.setActiveWorldEvent(null);
        AranarthUtils.setActiveWorldEventIntensity(1);

        if (!AranarthCore.isSmpServer()) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                String worldName = player.getWorld().getName();
                if (!AranarthUtils.isSurvivalWorld(worldName) || worldName.equals("spawn") || worldName.equals("shops")) {
                    continue;
                }
                player.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(player, "world_event.ended", "color", event.getColor(), "name", event.getName(intensity))));
            }

            if (AranarthCore.isPublicServer()) {
                DiscordUtils.worldEventMessage(event, intensity, false);
            }
        }

        // Re-evaluate all player permissions to revoke event-granted sub-elements
        if (event.isElementalEvent()) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                PermissionUtils.evaluatePlayerPermissions(player);
            }
        }
        // -1 means this event cycle is done to prevent re-triggering in same window
        // Reset to 0 when a new month begins
        AranarthUtils.setWorldEventStartTime(-1L);
        PersistenceUtils.saveServerDate();
        nightBlindnessCounts.clear();
        AranarthCore.getInstance().getLogger().info("World Event ended: " + event.getName(intensity));
    }

    /**
     * Applies elemental event sub-element permissions to a player.
     * Only has an effect if the player has the matching element.
     *
     * @param player The player.
     * @param event The active elemental world event.
     */
    public void applyElementalEventToPlayer(Player player, WorldEvent event) {
        if (!event.isElementalEvent()) {
            return;
        }
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bendingPlayer) || !bendingPlayer.getElements().contains(event.getElement())) {
            return;
        }

        PermissionAttachment perms = PermissionUtils.addTrackedAttachment(player);
        switch (event) {
            case SEIKOS_COMET -> grantFireEventPerms(perms);
            case BLUE_MOON_OF_LEIKS -> grantWaterEventPerms(perms);
            case HARMONIC_CONVERGENCE_OF_SACHSI -> grantAirEventPerms(perms);
            case AEAROSTS_METEORITE -> grantEarthEventPerms(perms);
            default -> {
            }
        }
        PermissionUtils.updateSubElements(player);
    }

    private void grantFireEventPerms(PermissionAttachment perms) {
        perms.setPermission("bending.fire.combustionbending", true);
        perms.setPermission("bending.fire.lightningbending", true);
        perms.setPermission("bending.ability.barrage", true);
        perms.setPermission("bending.ability.combustivestrike", true);
        perms.setPermission("bending.ability.Combustion", true);
        perms.setPermission("bending.ability.Discharge", true);
        perms.setPermission("bending.ability.Lightning", true);
        perms.setPermission("bending.ability.jolt", true);
        perms.setPermission("bending.ability.static", true);
        perms.setPermission("bending.ability.electricstrike", true);
        perms.setPermission("bending.ability.jetbolt", true);
        perms.setPermission("bending.ability.LightningBurst", true);
        perms.setPermission("bending.ability.Bolt", true);
    }

    private void grantWaterEventPerms(PermissionAttachment perms) {
        perms.setPermission("bending.water.healing", true);
        perms.setPermission("bending.water.plantbending", true);
        perms.setPermission("bending.water.bloodbending", true);
        perms.setPermission("bending.water.bloodbending.anytime", true);
        perms.setPermission("bending.ability.mendingwaters", true);
        perms.setPermission("bending.ability.healinghelix", true);
        perms.setPermission("bending.ability.corruptinghelix", true);
        perms.setPermission("bending.ability.spores", true);
        perms.setPermission("bending.ability.vinewhip", true);
        perms.setPermission("bending.ability.leafscythe", true);
        perms.setPermission("bending.ability.rootsnare", true);
        perms.setPermission("bending.ability.rootrush", true);
        perms.setPermission("bending.ability.rootride", true);
        perms.setPermission("bending.ability.leafage", true);
        perms.setPermission("bending.ability.petalrush", true);
        perms.setPermission("bending.ability.petalshots", true);
        perms.setPermission("bending.ability.sapstrike", true);
        perms.setPermission("bending.ability.petalstorm", true);
        perms.setPermission("bending.ability.bloodfreeze", true);
        perms.setPermission("bending.ability.disalignment", true);
        perms.setPermission("bending.ability.liferip", true);
        perms.setPermission("bending.ability.BloodPuppet", true);
    }

    private void grantAirEventPerms(PermissionAttachment perms) {
        // No flight - too rank-defining
        perms.setPermission("bending.air.spiritual", true);
        perms.setPermission("bending.air.sound", true);
        perms.setPermission("bending.ability.Meditate", true);
        perms.setPermission("bending.ability.astralprojection", true);
        perms.setPermission("bending.ability.astralshot", true);
        perms.setPermission("bending.ability.angeredspirits", true);
        perms.setPermission("bending.ability.energyburst", true);
        perms.setPermission("bending.ability.sonicboom", true);
        perms.setPermission("bending.ability.sonicpulse", true);
        perms.setPermission("bending.ability.deafeningscream", true);
    }

    private void grantEarthEventPerms(PermissionAttachment perms) {
        perms.setPermission("bending.earth.metalbending", true);
        perms.setPermission("bending.earth.lavabending", true);
        perms.setPermission("bending.ability.MetalShred", true);
        perms.setPermission("bending.ability.MagnetShield", true);
        perms.setPermission("bending.ability.MetalFragments", true);
        perms.setPermission("bending.ability.cablethrash", true);
        perms.setPermission("bending.ability.cableslash", true);
        perms.setPermission("bending.ability.metalblade", true);
        perms.setPermission("bending.ability.metalshots", true);
        perms.setPermission("bending.ability.metalstrips", true);
        perms.setPermission("bending.ability.metalshred", true);
        perms.setPermission("bending.ability.LavaThrow", true);
        perms.setPermission("bending.ability.LavaDisc", true);
        perms.setPermission("bending.ability.MagmaBlast", true);
        perms.setPermission("bending.ability.LavaFlux", true);
        perms.setPermission("bending.ability.Fissure", true);
        perms.setPermission("bending.ability.magmawave", true);
        perms.setPermission("bending.ability.magmaglaives", true);
        perms.setPermission("bending.ability.moltenblast", true);
        perms.setPermission("bending.ability.eruption", true);
    }

    /**
     * Attempts to apply a sparse Blindness effect to players during Lunaris Obscura night.
     * Each player can be blinded at most 5 times per in-game day, for 5-10 seconds each.
     * Called every 100 ticks (5 seconds) from DateUtils.
     */
    public void tryApplyLunarisObscuraBlindness() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            String worldName = player.getWorld().getName();
            if (!AranarthUtils.isSurvivalWorld(worldName) || worldName.equals("spawn") || worldName.equals("shops")) {
                continue;
            }
            long time = player.getWorld().getTime();
            if (time < 12300 || time > 23960) {
                continue;
            }
            if (player.hasPotionEffect(PotionEffectType.BLINDNESS)) {
                continue;
            }
            int count = nightBlindnessCounts.getOrDefault(player.getUniqueId(), 0);
            if (count >= 5) {
                continue;
            }
            if (random.nextInt(20) == 0) { // ~5% chance per 5-second tick
                int duration = 100 + random.nextInt(101); // 5-10 seconds (100-200 ticks)
                player.addPotionEffect(new PotionEffect(
                        PotionEffectType.BLINDNESS, duration, 0));
                nightBlindnessCounts.put(player.getUniqueId(), count + 1);
            }
        }
    }

    /**
     * Resets the Lunaris Obscura blindness counter for all players at the start of each new in-game day.
     */
    public void resetNightBlindness() {
        nightBlindnessCounts.clear();
    }

    /**
     * Blocks bed entry during Lunaris (all tiers) at nighttime.
     */
    @EventHandler
    public void onPlayerBedEnter(PlayerBedEnterEvent e) {
        WorldEvent active = AranarthUtils.getActiveWorldEvent();
        if (active != WorldEvent.LUNARIS) {
            return;
        }
        long time = e.getPlayer().getWorld().getTime();
        if (time < 12300 || time > 23960) {
            return;
        }
        int intensity = AranarthUtils.getActiveWorldEventIntensity();
        String eventName = active.getName(intensity);
        e.setUseBed(PlayerBedEnterEvent.Result.DENY);
        e.getPlayer().sendMessage(ChatUtils.chatMessage(Lang.getFor(e.getPlayer(), "world_event.night_cannot_skip", "event", active.getColor() + eventName)));
    }
}
