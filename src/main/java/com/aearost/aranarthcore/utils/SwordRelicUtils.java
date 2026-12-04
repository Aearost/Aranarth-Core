package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.enums.WorldEvent;
import com.aearost.aranarthcore.items.relic.RelicItemFactory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Handles Sokka's Meteorite Sword, whose blade takes on the ember edge of Seiko's Comet while any stage of it is active.
 */
public class SwordRelicUtils {

    /** The model state of the Sword, its default. */
    public static final String NORMAL_STATE = "normal";
    /** The model state of the Sword while Seiko's Comet is active. */
    public static final String COMET_STATE = "comet";

    /**
     * Determines if the item is the Sword relic.
     *
     * @param item The item.
     * @return True if the item is the Sword.
     */
    public static boolean isSword(ItemStack item) {
        return RelicUtils.isRelic(item) && RelicUtils.getRelicType(item) == RelicType.SWORD;
    }

    /**
     * Determines if the player holds the Sword in their main hand.
     *
     * @param player The player.
     * @return True if they hold the Sword.
     */
    public static boolean isHolding(Player player) {
        return isSword(player.getInventory().getItemInMainHand());
    }

    /**
     * Determines if Seiko's Comet is in the sky, in any of its stages.
     *
     * @return True if the comet is active.
     */
    public static boolean isCometActive() {
        return AranarthUtils.getActiveWorldEvent() == WorldEvent.SEIKOS_COMET;
    }

    /**
     * Provides the model state every Sword should show right now.
     *
     * @return The comet state while Seiko's Comet is active, otherwise the normal state.
     */
    public static String getCurrentState() {
        return isCometActive() ? COMET_STATE : NORMAL_STATE;
    }

    /**
     * Gives every Sword in the player's inventory the comet edge while Seiko's Comet is active, and takes it away once the
     * comet has passed. Only Swords whose state changes are rewritten. Called once a second by the relic scan.
     *
     * @param player The player.
     */
    public static void refreshItems(Player player) {
        String state = getCurrentState();
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (!isSword(item) || state.equals(RelicItemFactory.getState(item))) {
                continue;
            }
            ItemStack updated = item.clone();
            RelicItemFactory.setState(updated, state);
            inventory.setItem(slot, updated);
        }
    }
}
