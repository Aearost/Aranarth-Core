package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Shop;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.ShopUtils;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;

import java.util.Objects;

/**
 * Handles the deletion of a player shop.
 */
public class ShopDestroy {

    public void execute(BlockBreakEvent e) {
        Player player = e.getPlayer();

        int deletionResult = -1;
        Material type = e.getBlock().getType();

        if (type.name().endsWith("_SIGN")) {
            Location signLocation = e.getBlock().getLocation();
            Shop playerShop = ShopUtils.getShopFromLocation(signLocation);
            if (Objects.nonNull(playerShop)) {
                deletionResult = deleteShopIfPossible(player, signLocation);
            } else {
                // If the sign is not a shop
                return;
            }
        } else if (AranarthUtils.isContainerBlock(e.getBlock())) {
            Shop playerShop = ShopUtils.getShopForContainer(e.getBlock());
            if (Objects.nonNull(playerShop)) {
                Location signLocation = playerShop.getLocation();
                deletionResult = deleteShopIfPossible(player, signLocation);

                // Only clear sign text for signs above the chest - front-facing wall signs
                // drop naturally when their attachment block is broken
                Block signBlock = signLocation.getBlock();
                if (signBlock.getRelative(BlockFace.DOWN).equals(e.getBlock()) && signBlock.getState() instanceof Sign sign) {
                    SignSide back = sign.getSide(Side.BACK);
                    back.setLine(0, ChatUtils.stripColorFormatting(back.getLine(0)));
                    back.setLine(1, ChatUtils.stripColorFormatting(back.getLine(1)));
                    back.setLine(2, ChatUtils.stripColorFormatting(back.getLine(2)));
                    back.setLine(3, ChatUtils.stripColorFormatting(back.getLine(3)));

                    SignSide front = sign.getSide(Side.FRONT);
                    front.setLine(0, ChatUtils.stripColorFormatting(front.getLine(0)));
                    front.setLine(1, ChatUtils.stripColorFormatting(front.getLine(1)));
                    front.setLine(2, ChatUtils.stripColorFormatting(front.getLine(2)));
                    front.setLine(3, ChatUtils.stripColorFormatting(front.getLine(3)));

                    sign.update(true, false);
                }
            } else {
                // If the chest is not a shop
                return;
            }
        } else {
            // Prevents breaking a block that has a shop on it
            Block signBlock = isRelativeBlockShop(e.getBlock());
            if (Objects.nonNull(signBlock)) {
                Shop shop = ShopUtils.getShopFromLocation(signBlock.getLocation());

                if (Objects.isNull(shop.getUuid()) || shop.getUuid().equals(player.getUniqueId())) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.must_destroy_first")));
                    e.setCancelled(true);
                    return;
                } else {
                    deletionResult = 0;
                }
            } else {
                return;
            }
        }

        if (deletionResult == 1) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.destroyed")));
            player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 0.1F);
        } else if (deletionResult == 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.cannot_destroy_others")));
            e.setCancelled(true);
        } else {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "shop.delete_error")));
            e.setCancelled(true);
        }
    }

    /**
     * Determines if the surrounding blocks are shops.
     *
     * @return The relative sign block.
     */
    private Block isRelativeBlockShop(Block block) {
        for (BlockFace face : BlockFace.values()) {
            if (!face.isCartesian()) {
                continue;
            }

            Block relative = block.getRelative(face);

            if (!(relative.getState() instanceof Sign signState)) {
                continue;
            } else {
                if (signState.getBlockData() instanceof WallSign wallSign) {
                    BlockFace attachedFace = wallSign.getFacing().getOppositeFace();

                    if (relative.getRelative(attachedFace).equals(block)) {
                        if (Objects.nonNull(ShopUtils.getShopFromLocation(relative.getLocation()))) {
                            return relative;
                        }
                    }
                }
            }
        }

        return null;
    }

    /**
     * Determines if the player shop can be deleted or not.
     * -1 if there is no shop at the sign's location.
     * 0 if there is a shop however it does not belong to the player.
     * 1 if the shop belongs to the player.
     *
     * @param player The player trying to delete the shop.
     * @param destroyedSignLocation The location of the sign being destroyed.
     * @return The result of whether the shop was able to be deleted.
     */
    private int deleteShopIfPossible(Player player, Location destroyedSignLocation) {
        Shop shop = ShopUtils.getShopFromLocation(destroyedSignLocation);
        if (Objects.isNull(shop)) {
            return -1;
        }

        // If it is the player's shop
        if (shop.getUuid().equals(player.getUniqueId())) {
            ShopUtils.removeShop(shop);
            return 1;
        } else if (Objects.isNull(shop.getUuid())) {
            // If it is a server shop
            if (player.hasPermission("aranarth.shop.modify")) {
                ShopUtils.removeShop(shop);
                return 1;
            }
        } else {
            // Admin override for any player shop
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            if (aranarthPlayer.isInAdminMode()) {
                ShopUtils.removeShop(shop);
                return 1;
            }
        }
        return 0;
    }
}
