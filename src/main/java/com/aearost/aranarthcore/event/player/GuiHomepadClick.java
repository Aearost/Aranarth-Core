package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.gui.GuiTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Camel;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/**
 * Deals with all clicks of the homepad GUI elements.
 */
public class GuiHomepadClick {

    public void execute(InventoryClickEvent e) {
        Player player = (Player) e.getWhoClicked();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        int slot = e.getSlot();

        // If the user did not click a slot
        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }

        boolean isClickedHomepadGui = e.getClickedInventory().getSize() == 36;
        Material heldItem = e.getCursor().getType();

        // If they click Previous, bring them back to the previous page
        if (isClickedHomepadGui && slot == 27 && heldItem == Material.AIR) {
            e.setCancelled(true);
            int currentPage = aranarthPlayer.getCurrentGuiPageNum();
            if (currentPage > 0) {
                currentPage--;
                aranarthPlayer.setCurrentGuiPageNum(currentPage);
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                new GuiTeleport(player, currentPage).populateInto(e.getClickedInventory());
                player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
            } else if (currentPage == 0) {
                int numOfHomes = AranarthUtils.getHomepads().size();
                int maxPages;
                // If the amount is a multiple of 27
                if (numOfHomes % 27 == 0) {
                    maxPages = numOfHomes / 27;
                } else {
                    maxPages = (int) (double) (numOfHomes / 27) + 1;
                }
                if (maxPages > 1) {
                    aranarthPlayer.setCurrentGuiPageNum(maxPages - 1);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    new GuiTeleport(player, maxPages - 1).populateInto(e.getClickedInventory());
                    player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
                }
            }
        } else if (isClickedHomepadGui && slot == 31 && heldItem == Material.AIR) {
            // If they click Exit
            e.setCancelled(true);
            player.closeInventory();
            player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
        } else if (isClickedHomepadGui && slot == 35 && heldItem == Material.AIR) {
            // If they click Next
            e.setCancelled(true);
            int numOfHomes = AranarthUtils.getHomepads().size();
            int currentPage = aranarthPlayer.getCurrentGuiPageNum();
            int maxPages;

            // If the amount is a multiple of 27
            if (numOfHomes % 27 == 0) {
                maxPages = numOfHomes / 27;
            } else {
                maxPages = (int) (double) (numOfHomes / 27) + 1;
            }
            if (currentPage + 1 < maxPages) {
                currentPage++;
                aranarthPlayer.setCurrentGuiPageNum(currentPage);
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                new GuiTeleport(player, currentPage).populateInto(e.getClickedInventory());
                player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
            } else {
                aranarthPlayer.setCurrentGuiPageNum(0);
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                new GuiTeleport(player, 0).populateInto(e.getClickedInventory());
                player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
            }
        } else {
            if (isClickedHomepadGui) {
                // If clicking a slot in the last row
                if (slot >= 27) {
                    e.setCancelled(true);
                    return;
                }

                List<Home> homes = AranarthUtils.getHomepads();
                Home home = null;
                try {
                    home = homes.get((aranarthPlayer.getCurrentGuiPageNum() * 27) + slot);
                } catch (IndexOutOfBoundsException exception) {
                    e.setCancelled(true);
                }

                // Only proceed if the slot they click is actually a homepad
                if (!Objects.isNull(home)) {
                    // The icon must never be picked up, even if the teleport is cancelled
                    e.setCancelled(true);

                    // If the user is trying to update the icon of a home
                    if (heldItem != Material.AIR) {
                        if (heldItem == home.getIcon()) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.home_same_icon")));
                        } else {
                            AranarthUtils.updateHomepad(home.getName(), home.getLocation(), heldItem);
                            player.sendMessage(ChatUtils.chatMessage(
                                    Lang.getFor(player, "home.icon_set", "name", home.getName(), "icon", ChatUtils.getFormattedItemName(heldItem.name()))));
                        }
                    } else {
                        // Homepads are instant, so they cannot be used to escape combat
                        if (!aranarthPlayer.isInAdminMode() && !aranarthPlayer.getCombatLogTime().isEmpty()) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.combat_tagged")));
                            player.closeInventory();
                            return;
                        }
                        // Mounts only travel between survival worlds, so creative mounts never reach survival
                        boolean canBringMount = (player.getVehicle() instanceof Horse || player.getVehicle() instanceof Camel)
                                && AranarthUtils.isSurvivalWorld(player.getWorld().getName())
                                && AranarthUtils.isSurvivalWorld(home.getLocation().getWorld().getName());
                        if (player.isInsideVehicle() && !canBringMount) {
                            player.leaveVehicle();
                        }
                        if (player.isInsideVehicle()) {
                            Entity mount = player.getVehicle();
                            if (canBringMount) {
                                String fromWorld = player.getLocation().getWorld().getName();
                                aranarthPlayer.setLastKnownTeleportLocation(player.getLocation().clone());
                                Location destination = home.getLocation();
                                player.leaveVehicle();
                                mount.teleport(destination);
                                player.teleport(destination);
                                int tpVol = AranarthUtils.getPlayer(player.getUniqueId()).getTeleportSoundVolume();
                                if (tpVol > 0) {
                                    player.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, tpVol / 100f, 0.9F);
                                }
                                AranarthCore.getInstance().getLogger().info(player.getName() + " has teleported to " + home.getName() + " via homepad");
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.wooshed", "name", home.getName())));
                                try {
                                    AranarthUtils.switchInventory(player, fromWorld, destination.getWorld().getName());
                                } catch (IOException ex) {
                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error")));
                                }
                                new BukkitRunnable() {
                                    @Override
                                    public void run() {
                                        mount.addPassenger(player);
                                    }
                                }.runTaskLater(AranarthCore.getInstance(), 2L);
                            }
                        } else {
                            String fromWorld = player.getLocation().getWorld().getName();
                            aranarthPlayer.setLastKnownTeleportLocation(player.getLocation().clone());
                            AranarthCore.getInstance().getLogger().info(player.getName() + " has teleported to " + home.getName() + " via homepad");
                            player.teleport(home.getLocation());
                            int tpVol = AranarthUtils.getPlayer(player.getUniqueId()).getTeleportSoundVolume();
                            if (tpVol > 0) {
                                player.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, tpVol / 100f, 0.9F);
                            }
                            player.sendMessage(ChatUtils
                                    .chatMessage(Lang.getFor(player, "home.wooshed", "name", home.getName())));
                            try {
                                AranarthUtils.switchInventory(player, fromWorld, home.getLocation().getWorld().getName());
                            } catch (IOException ex) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error")));
                            }
                        }
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    }
                    player.closeInventory();
                } else {
                    e.setCancelled(true);
                }
            }
        }
    }
}
