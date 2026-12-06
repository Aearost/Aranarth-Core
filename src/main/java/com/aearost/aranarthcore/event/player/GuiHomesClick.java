package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.PendingTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;

import java.util.Objects;

/**
 * Handles the teleport logic for homes.
 */
public class GuiHomesClick {

    public void execute(InventoryClickEvent e) {
        // If the user did not click a slot
        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }

        if (e.getWhoClicked() instanceof Player player) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            Location bedSpawn = player.getBedSpawnLocation();
            boolean hasBedSpawn = Objects.nonNull(bedSpawn);
            int totalSlots = aranarthPlayer.getHomes().size() + (hasBedSpawn ? 1 : 0);

            // Ensures the player is actually clicking a home
            if (e.getSlot() >= totalSlots) {
                return;
            }

            if (e.getClickedInventory().getType() == InventoryType.CHEST) {
                // The icon must never be picked up, even if the teleport is cancelled
                e.setCancelled(true);
                // Bed spawn is always at slot 0 when present
                if (hasBedSpawn && e.getSlot() == 0) {
                    Material heldItem = e.getCursor().getType();
                    if (heldItem != Material.AIR) {
                        e.setCancelled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.bed_no_icon")));
                        player.closeInventory();
                        return;
                    }
                    AranarthUtils.teleportToBedSpawn(player);
                    player.closeInventory();
                    return;
                }

                int homeIndex = hasBedSpawn ? e.getSlot() - 1 : e.getSlot();
                Home home = aranarthPlayer.getHomes().get(homeIndex);

                if (home.isSmpHome() && !AranarthUtils.isOriginalPlayer(player.getUniqueId())) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.og_only_smp_homes")));
                    player.closeInventory();
                    return;
                }

                Material heldItem = e.getCursor().getType();
                // If the user is trying to update the icon of a home
                if (heldItem != Material.AIR) {
                    e.setCancelled(true);
                    if (heldItem == home.getIcon()) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.home_same_icon")));
                    } else {
                        AranarthUtils.updateHome(player, home.getName(), home.getLocation(), heldItem);
                        player.sendMessage(ChatUtils.chatMessage(
                                Lang.getFor(player, "home.icon_set", "name", home.getName(), "icon", ChatUtils.getFormattedItemName(heldItem.name()))));
                    }
                    player.closeInventory();
                    return;
                } else {
                    boolean networkActive = NetworkManager.isActive();
                    // Survival - SMP home
                    if (networkActive && home.isSmpHome() && !AranarthCore.isSmpServer()) {
                        String smpWorldPart = home.getWorldName().substring(4);
                        double hx = home.getLocation().getX();
                        double hy = home.getLocation().getY();
                        double hz = home.getLocation().getZ();
                        float hyaw = home.getLocation().getYaw();
                        float hpitch = home.getLocation().getPitch();
                        String smpServer = AranarthCore.getInstance().getConfig().getString("network.servers.smp", "smp");
                        player.closeInventory();
                        AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                                aranarthPlayer.isInAdminMode(), home.getName(), Lang.getFor(player, "teleport.transferring_named", "name", home.getName()),
                                success -> {
                                    if (success) {
                                        NetworkManager.getInstance().saveInventoryAndTransfer(player, smpServer,
                                                new PendingTeleport(smpWorldPart, hx, hy, hz, hyaw, hpitch,
                                                        home.getName(), Lang.getFor(player, "home.teleported", "name", home.getName())));
                                    }
                                });
                        return;
                    }
                    // SMP - Survival home
                    if (networkActive && !home.isSmpHome() && AranarthCore.isSmpServer()) {
                        double hx = home.getLocation().getX();
                        double hy = home.getLocation().getY();
                        double hz = home.getLocation().getZ();
                        float hyaw = home.getLocation().getYaw();
                        float hpitch = home.getLocation().getPitch();
                        String survivalServer = AranarthCore.getInstance().getConfig().getString("network.servers.survival", "survival");
                        player.closeInventory();
                        AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                                aranarthPlayer.isInAdminMode(), home.getName(), Lang.getFor(player, "teleport.transferring_named", "name", home.getName()),
                                success -> {
                                    if (success) {
                                        NetworkManager.getInstance().saveInventoryAndTransfer(player, survivalServer,
                                                new PendingTeleport(home.getWorldName(), hx, hy, hz, hyaw, hpitch,
                                                        home.getName(), Lang.getFor(player, "home.teleported", "name", home.getName())));
                                    }
                                });
                        return;
                    }
                    // Same-server home
                    AranarthUtils.teleportPlayer(player, player.getLocation(), home.getLocation(), aranarthPlayer.isInAdminMode(), home.getName(),
                            Lang.getFor(player, "home.teleported", "name", home.getName()), success -> {
                                if (success) {
                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.teleported", "name", home.getName())));
                                } else {
                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.teleport_failed", "name", home.getName())));
                                }
                            });
                    player.closeInventory();
                    return;
                }
            }
        }
    }
}
