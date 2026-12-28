package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.player.RespawnNonSurvival;
import com.aearost.aranarthcore.event.player.RespawnSurvival;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Avatar;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.AranarthiumUtils;
import com.aearost.aranarthcore.utils.AvatarUtils;
import com.aearost.aranarthcore.utils.RelicTwinUtils;
import com.aearost.aranarthcore.utils.RelicUtils;
import com.aearost.aranarthcore.utils.SoulboundArmorUtils;
import com.aearost.aranarthcore.utils.ShulkerUtils;
import com.aearost.aranarthcore.utils.SpawnBoostUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Centralizes all logic to be called by clicking in an inventory.
 */
public class PlayerRespawnEventListener implements Listener {

    // Players who have died and not yet respawned
    private static final Set<UUID> deadPlayers = new HashSet<>();
    // Players whose currently processing death event is a duplicate of a death that already happened
    private static final Set<UUID> duplicateDeaths = new HashSet<>();

    public PlayerRespawnEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Flags a death event as a duplicate if the player has already died and not yet respawned.
     * Some damage (such as bending fire tick) can cause the death to be processed a second time.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerDeathDuplicateCheck(PlayerDeathEvent e) {
        Player player = e.getEntity();
        if (deadPlayers.add(player.getUniqueId())) {
            return;
        }

        duplicateDeaths.add(player.getUniqueId());
        EntityDamageEvent lastDamage = player.getLastDamageCause();
        String cause = Objects.nonNull(lastDamage) ? lastDamage.getCause().name() : "UNKNOWN";
        AranarthCore.getInstance().getLogger().info("Suppressed a duplicate death of " + player.getName() + " (cause: " + cause + ")");
    }

    /**
     * Saves a held shulker GUI the player has open, before anything reads the drops.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerDeathSaveHeldShulker(PlayerDeathEvent e) {
        ShulkerUtils.saveOnDeath(e);
    }

    /**
     * Suppresses the message and any drops of a duplicate death, as they were already handled by the original death.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeathDuplicateSuppress(PlayerDeathEvent e) {
        if (isDuplicateDeath(e.getEntity().getUniqueId())) {
            e.setDeathMessage(null);
            e.getDrops().clear();
            e.setDroppedExp(0);
            e.setKeepInventory(true);
            e.setKeepLevel(true);
        }
    }

    /**
     * Takes the relics and relic twins out of a dying player's inventory before Soulbound, keepInventory or the Reaper can
     * keep them.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onPlayerDeathTakeRelics(PlayerDeathEvent e) {
        RelicTwinUtils.handleDeath(e);
        RelicUtils.takeDeathDrops(e);
    }

    /**
     * Drops the relics taken from a dying player at their death location.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeathDropRelics(PlayerDeathEvent e) {
        RelicUtils.dropDeathDrops(e);
    }

    /**
     * Clears the duplicate flag once all listeners have processed the death event.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeathDuplicateClear(PlayerDeathEvent e) {
        duplicateDeaths.remove(e.getEntity().getUniqueId());
    }

    /**
     * Determines if the death event currently being processed for the player is a duplicate.
     *
     * @param uuid The player's UUID.
     * @return Confirmation if the death is a duplicate and should be ignored.
     */
    public static boolean isDuplicateDeath(UUID uuid) {
        return duplicateDeaths.contains(uuid);
    }

    /**
     * Saves the player's level and EXP before dying in the arena or creative world.
     *
     * @param e The event.
     */
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent e) {
        if (isDuplicateDeath(e.getEntity().getUniqueId())) {
            return;
        }

        String world = e.getEntity().getWorld().getName();
        Player player = e.getEntity();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

        aranarthPlayer.setLastKnownTeleportLocation(player.getLocation());

        if (world.equalsIgnoreCase("arena") || world.startsWith("creative")) {
            aranarthPlayer.setLevelBeforeDeath(player.getLevel());
            aranarthPlayer.setExpBeforeDeath(player.getExp());
            e.getDrops().clear();
            e.setDroppedExp(0);
            // Players keep their arena inventory when dying in the arena
            if (world.equalsIgnoreCase("arena")) {
                e.setKeepInventory(true);
            }
        } else {
            SoulboundArmorUtils.keepInventoryOnDeath(e, aranarthPlayer);
        }
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);

        // Dying in a creative world does not end the Avatar's reign
        Avatar avatar = AvatarUtils.getCurrentAvatar();
        if (Objects.nonNull(avatar) && (AranarthUtils.isSurvivalWorld(world) || world.equalsIgnoreCase("arena"))) {
            if (avatar.getUuid().equals(player.getUniqueId())) {
                AvatarUtils.removeCurrentAvatar("died in " + world);
            }
        }
    }

    /**
     * Handles logic on the player's actual respawn.
     *
     * @param e The event.
     */
    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent e) {
        deadPlayers.remove(e.getPlayer().getUniqueId());

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(e.getPlayer().getUniqueId());
        Location deathLocation = aranarthPlayer.getLastKnownTeleportLocation();
        String world = (Objects.nonNull(deathLocation) && Objects.nonNull(deathLocation.getWorld()))
                ? deathLocation.getWorld().getName()
                : e.getPlayer().getWorld().getName();
        if (world.equalsIgnoreCase("arena") || world.startsWith("creative")) {
            new RespawnNonSurvival().execute(e);
        } else {
            new RespawnSurvival().execute(e);
        }

        // The player respawned in a world that was disabled via /ac disable, i.e at their bed
        Player player = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (player.isOnline() && AranarthUtils.isWorldDisabledFor(player, player.getWorld().getName())) {
                AranarthUtils.evacuateDisabledWorld(player);
            }
        }, 1L);
        // Dying cleared the effects, and respawning is not a teleport
        SpawnBoostUtils.applySpawnBoostNextTick(player);
        AranarthiumUtils.applyArmorEffectsNextTick(player);
    }

    /**
     * Stops tracking a player as dead if they leave before respawning.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        deadPlayers.remove(e.getPlayer().getUniqueId());
        duplicateDeaths.remove(e.getPlayer().getUniqueId());
    }
}
