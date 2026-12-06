package com.aearost.aranarthcore.event.block;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.LockedContainer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.ShopUtils;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;

import java.util.Objects;

/**
 * Handles removing a container from the list of locked containers.
 */
public class ContainerBreak {

    public void execute(BlockBreakEvent e) {
        Player player = e.getPlayer();
        Block block = e.getBlock();
        if (AranarthUtils.isContainerBlock(block)) {
            if (Objects.nonNull(AranarthUtils.getLockedContainers())) {
                LockedContainer lockedContainer = AranarthUtils.getLockedContainerAtBlock(e.getBlock());
                if (Objects.isNull(lockedContainer)) {
                    return;
                }

                // If breaking your own locked container
                if (lockedContainer.getOwner().equals(player.getUniqueId())) {
                    Location[] singleContainerLocation = new Location[]{e.getBlock().getLocation(), null};
                    int breakResult = AranarthUtils.removeLockedContainer(singleContainerLocation);
                    if (breakResult == 0) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.container_destroyed")));
                    } else if (breakResult == -1) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.no_permission_destroy")));
                        e.setCancelled(true);
                    }
                } else {
                    // Breaking someone else's locked container
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    if (aranarthPlayer.isInAdminMode()) {
                        boolean hasShop = Objects.nonNull(ShopUtils.getShopForContainer(e.getBlock()));
                        Location[] singleContainerLocation = new Location[]{e.getBlock().getLocation(), null};
                        int breakResult = AranarthUtils.removeLockedContainer(singleContainerLocation);
                        if (breakResult == 0) {
                            // If there's a shop on this chest, ShopDestroy will handle the success message
                            if (!hasShop) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.container_destroyed")));
                            }
                        } else if (breakResult == -1) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.no_permission_destroy")));
                            e.setCancelled(true);
                        }
                    } else {
                        // Getting the locations of the locked container
                        Location[] locations = lockedContainer.getLocations();

                        // Only display message if there are no shops on either container half
                        boolean hasShop = Objects.nonNull(ShopUtils.getShopForContainer(locations[0].getBlock()))
                                || (Objects.nonNull(locations[1]) && Objects.nonNull(ShopUtils.getShopForContainer(locations[1].getBlock())));
                        if (!hasShop) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.no_permission_destroy")));
                            e.setCancelled(true);
                        }
                    }
                }
            }
        }
    }
}
