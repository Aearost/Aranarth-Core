package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiAranarth;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Objects;

/**
 * Handles clicks in the Aranarth guide main menu GUI.
 */
public class GuiAranarthClick {

    /**
     * Opens the topic of the button that was clicked.
     *
     * @param e The event.
     */
    public void execute(InventoryClickEvent e) {
        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }
        e.setCancelled(true);
        // Only the GUI's own buttons count, never the player's inventory
        if (e.getClickedInventory() != e.getView().getTopInventory()) {
            return;
        }

        String topic = getTopic(e.getSlot());
        if (Objects.isNull(topic)) {
            return;
        }

        Player player = (Player) e.getWhoClicked();
        player.closeInventory();
        player.performCommand("aranarth " + topic);
    }

    /**
     * Provides the guide topic that a slot of the menu opens.
     *
     * @param slot The slot that was clicked.
     * @return The topic, or null if the slot holds no button.
     */
    private String getTopic(int slot) {
        return switch (slot) {
            case GuiAranarth.SLOT_RULES -> "rules";
            case GuiAranarth.SLOT_BENDING -> "bending";
            case GuiAranarth.SLOT_DOMINIONS -> "dominions";
            case GuiAranarth.SLOT_RANKS -> "ranks";
            case GuiAranarth.SLOT_ECONOMY -> "economy";
            case GuiAranarth.SLOT_CALENDAR -> "calendar";
            case GuiAranarth.SLOT_ARANARTHIUM -> "aranarthium";
            case GuiAranarth.SLOT_ESSENCES -> "essences";
            case GuiAranarth.SLOT_RELICS -> "relics";
            case GuiAranarth.SLOT_PERKS -> "perks";
            case GuiAranarth.SLOT_MECHANICS -> "mechanics";
            case GuiAranarth.SLOT_SOCIAL -> "social";
            case GuiAranarth.SLOT_WORLDS -> "worlds";
            case GuiAranarth.SLOT_CREATIVE -> "creative";
            case GuiAranarth.SLOT_FARMING -> "herbalism";
            case GuiAranarth.SLOT_FOOD -> "food";
            case GuiAranarth.SLOT_MOBS -> "mobs";
            case GuiAranarth.SLOT_RECIPES -> "recipes";
            default -> null;
        };
    }
}
