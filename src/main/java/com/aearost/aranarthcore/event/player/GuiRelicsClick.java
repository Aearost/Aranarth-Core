package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.gui.GuiHolder;
import com.aearost.aranarthcore.gui.GuiRelics;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.Objects;

/**
 * Handles clicks in the {@code /relic} GUI: opening a relic's copies, paging and going back.
 */
public class GuiRelicsClick {

    /**
     * Switches the GUI to the clicked screen. Every click is cancelled, as the GUI only shows information.
     *
     * @param e The event.
     */
    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);
        Inventory top = e.getView().getTopInventory();
        GuiHolder holder = GuiHolder.of(top);
        if (Objects.isNull(holder) || !(holder.getData() instanceof GuiRelics.Screen screen) || !(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (Objects.isNull(e.getClickedInventory()) || !e.getClickedInventory().equals(top)) {
            return;
        }

        GuiRelics.Screen next = getNextScreen(screen, e.getSlot(), top.getSize());
        if (Objects.isNull(next)) {
            return;
        }
        GuiRelics.show(player, top, next);
        player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5F, 1F);
    }

    /**
     * Provides the screen the clicked slot leads to.
     *
     * @param screen The screen shown.
     * @param slot The clicked slot.
     * @param size The size of the open GUI.
     * @return The next screen, or null if the slot does nothing.
     */
    private GuiRelics.Screen getNextScreen(GuiRelics.Screen screen, int slot, int size) {
        if (Objects.isNull(screen.type())) {
            int typeIndex = slot - GuiRelics.FIRST_TYPE_SLOT;
            if (typeIndex >= 0 && typeIndex < RelicType.values().length) {
                return new GuiRelics.Screen(screen.targetUuid(), RelicType.values()[typeIndex], 0);
            }
            return null;
        }

        int backSlot = GuiRelics.getBackSlot(size);
        if (slot == backSlot) {
            return new GuiRelics.Screen(screen.targetUuid(), null, 0);
        }
        if (slot == backSlot - 1 && screen.page() > 0) {
            return new GuiRelics.Screen(screen.targetUuid(), screen.type(), screen.page() - 1);
        }
        if (slot == backSlot + 1 && screen.page() + 1 < GuiRelics.getPageCount(screen)) {
            return new GuiRelics.Screen(screen.targetUuid(), screen.type(), screen.page() + 1);
        }
        return null;
    }
}
