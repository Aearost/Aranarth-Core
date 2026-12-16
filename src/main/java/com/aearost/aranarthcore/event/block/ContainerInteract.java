package com.aearost.aranarthcore.event.block;

import com.aearost.aranarthcore.commands.general.CommandLock;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.LockedContainer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.ShopUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Handles adding or removing a lock from a container.
 */
public class ContainerInteract {

    public void execute(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        if (Objects.isNull(block)) {
            return;
        }

        if (AranarthUtils.isContainerBlock(block)) {
            Player player = e.getPlayer();
            UUID uuid = player.getUniqueId();
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
            LockedContainer container = AranarthUtils.getLockedContainerAtBlock(block);

            // Logic to trust a player to the container
            if (Objects.nonNull(aranarthPlayer.getTrustedPlayerUUID())) {
                trust(e);
            } else if (Objects.nonNull(aranarthPlayer.getUntrustedPlayerUUID())) {
                // Logic to untrust a player from the container
                untrust(e);
            } else if (aranarthPlayer.isLockingContainer()) {
                // Logic to lock the container
                lock(e);
            } else if (aranarthPlayer.isUnlockingContainer()) {
                // Logic to unlock the container
                unlock(e);
            } else {
                // Trying to open the container
                attemptOpen(e);
            }
        }
    }

    /**
     * Logic to trust a player to the container.
     *
     * @param e The event.
     */
    private void trust(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        Player player = e.getPlayer();
        UUID uuid = player.getUniqueId();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
        aranarthPlayer.setContainerToggleExpiry(System.currentTimeMillis() + 5000);
        CommandLock.scheduleToggleExpiry(uuid);
        LockedContainer container = AranarthUtils.getLockedContainerAtBlock(block);

        if (Objects.isNull(container)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.not_locked")));
        } else {
            // Only the owner can add players
            if (container.getOwner().equals(uuid)) {
                if (uuid.equals(aranarthPlayer.getTrustedPlayerUUID())) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.already_own")));
                } else {
                    AranarthUtils.addPlayerToContainer(aranarthPlayer.getTrustedPlayerUUID(), block.getLocation());
                    String username = Bukkit.getOfflinePlayer(aranarthPlayer.getTrustedPlayerUUID()).getName();
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "trust.added", "player", username)));
                }
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.not_owner")));
            }
        }
        AranarthUtils.setPlayer(uuid, aranarthPlayer);
        e.setCancelled(true);
    }

    /**
     * Logic to untrust a player from the container.
     *
     * @param e The event.
     */
    private void untrust(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        Player player = e.getPlayer();
        UUID uuid = player.getUniqueId();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
        aranarthPlayer.setContainerToggleExpiry(System.currentTimeMillis() + 5000);
        CommandLock.scheduleToggleExpiry(uuid);
        LockedContainer container = AranarthUtils.getLockedContainerAtBlock(block);

        if (Objects.isNull(container)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.not_locked")));
        } else {
            // Only the owner can remove players
            if (container.getOwner().equals(uuid)) {
                if (uuid.equals(aranarthPlayer.getUntrustedPlayerUUID())) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.unlock_instead")));
                } else {
                    boolean wasRemoved = AranarthUtils.removePlayerFromContainer(aranarthPlayer.getUntrustedPlayerUUID(), block.getLocation());
                    String username = Bukkit.getOfflinePlayer(aranarthPlayer.getUntrustedPlayerUUID()).getName();
                    if (wasRemoved) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "trust.removed", "player", username)));
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "trust.untrust_exit_mode")));
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "trust.remove_failed", "player", username)));
                    }
                }
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.not_owner")));
            }
        }
        AranarthUtils.setPlayer(uuid, aranarthPlayer);
        e.setCancelled(true);
    }

    /**
     * Logic to lock a container.
     *
     * @param e The event.
     */
    private void lock(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        Player player = e.getPlayer();
        UUID uuid = player.getUniqueId();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
        aranarthPlayer.setContainerToggleExpiry(System.currentTimeMillis() + 5000);
        CommandLock.scheduleToggleExpiry(uuid);
        LockedContainer container = AranarthUtils.getLockedContainerAtBlock(block);

        Dominion chunkDominion = DominionUtils.getDominionOfChunk(block.getChunk());
        if (!AranarthUtils.isSurvivalWorld(block.getWorld().getName()) || AranarthUtils.isSpawnLocation(block.getLocation())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.cannot_here")));
        } else if (Objects.nonNull(chunkDominion) && !DominionUtils.hasPermissionOrAdmin(player, chunkDominion, DominionPermission.LOCK_CONTAINER)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.no_permission_lock_dominion")));
        } else if (Objects.nonNull(container)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.locked")));
        } else {
            List<UUID> trusted = new ArrayList<>();
            trusted.add(player.getUniqueId());
            Location[] locations = AranarthUtils.getLocationsOfContainer(block);
            LockedContainer lockedContainer = new LockedContainer(player.getUniqueId(), trusted, locations);
            AranarthUtils.addLockedContainer(lockedContainer);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.locked")));
        }
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        e.setCancelled(true);
    }

    /**
     * Logic to unlock a container.
     *
     * @param e The event.
     */
    private void unlock(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        Player player = e.getPlayer();
        UUID uuid = player.getUniqueId();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
        aranarthPlayer.setContainerToggleExpiry(System.currentTimeMillis() + 5000);
        CommandLock.scheduleToggleExpiry(uuid);
        LockedContainer container = AranarthUtils.getLockedContainerAtBlock(block);

        if (Objects.isNull(container)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.not_locked")));
        } else {
            // Owner or admin can remove a lock
            if (container.getOwner().equals(uuid) || aranarthPlayer.isInAdminMode()) {
                int breakResult = AranarthUtils.removeLockedContainer(container.getLocations());
                if (breakResult == 0) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.unlocked")));
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.no_permission_lock")));
                }
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.not_owner")));
            }
        }
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        e.setCancelled(true);
    }

    /**
     * Logic to attempt the opening of a locked container.
     *
     * @param e The event.
     */
    private void attemptOpen(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        Player player = e.getPlayer();
        Dominion chunkDominion = DominionUtils.getDominionOfChunk(block.getChunk());

        // Message is sent in ShopInteract already
        if (Objects.nonNull(ShopUtils.getShopForContainer(block))) {
            return;
        }

        LockedContainer container = AranarthUtils.getLockedContainerAtBlock(block);

        if (Objects.nonNull(container)) {
            List<UUID> trusted = container.getTrusted();
            for (UUID trustedUuid : trusted) {
                if (player.getUniqueId().equals(trustedUuid)) {
                    return;
                }
            }
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            if (!aranarthPlayer.isInAdminMode()) {
                e.setCancelled(true);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.no_permission_open")));
            }
        } else if (Objects.nonNull(chunkDominion)) {
            // No lock - apply normal dominion permission check instead
            return;
        }
    }
}
