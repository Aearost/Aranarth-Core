package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AranarthUtils;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.FoodProperties;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Lets players keep eating food when their hunger bar is already full, still filling saturation up to its maximum.
 */
public class GluttonyEat {

    private static final int MAX_FOOD_LEVEL = 20;

    /**
     * Starts eating the held food one tick after a right-click at full hunger, which vanilla refuses to do on its own.
     *
     * @param e The event.
     */
    public void execute(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        EquipmentSlot hand = e.getHand();
        if (hand != EquipmentSlot.HAND && hand != EquipmentSlot.OFF_HAND) {
            return;
        }

        Player player = e.getPlayer();
        if (!isGluttonyCandidate(player, hand)) {
            return;
        }
        // The click opens or uses the block instead of eating, unless sneaking skips the block
        Block clickedBlock = e.getClickedBlock();
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && Objects.nonNull(clickedBlock) && clickedBlock.getType().isInteractable()
                && !AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
            return;
        }

        ItemStack snapshot = player.getInventory().getItem(hand).clone();
        // Waits a tick so every other listener has had its say, and so a carrot or berry planted by this click is caught
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            if (e.useItemInHand() == Event.Result.DENY || !player.isOnline()) {
                return;
            }
            if (!isGluttonyCandidate(player, hand)) {
                return;
            }
            // Planted, swapped or otherwise used since the click
            if (!player.getInventory().getItem(hand).equals(snapshot)) {
                return;
            }
            if (player.getOpenInventory().getType() != InventoryType.CRAFTING) {
                return;
            }

            player.startUsingItem(hand);
        });
    }

    /**
     * Checks whether the player is in a state where only a full hunger bar stops them from eating the food in the hand.
     *
     * @param player The player.
     * @param hand The hand holding the food.
     * @return True if the player should start eating at full hunger.
     */
    private boolean isGluttonyCandidate(Player player, EquipmentSlot hand) {
        // Creative players can always eat, and lower food levels are handled by vanilla
        if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
            return false;
        }
        if (player.getFoodLevel() < MAX_FOOD_LEVEL || player.hasActiveItem()) {
            return false;
        }

        ItemStack item = player.getInventory().getItem(hand);
        if (item.isEmpty() || !item.hasData(DataComponentTypes.CONSUMABLE) || player.hasCooldown(item)) {
            return false;
        }
        FoodProperties food = item.getData(DataComponentTypes.FOOD);
        // Foods such as golden apples can already be eaten at full hunger
        return Objects.nonNull(food) && !food.canAlwaysEat();
    }
}
