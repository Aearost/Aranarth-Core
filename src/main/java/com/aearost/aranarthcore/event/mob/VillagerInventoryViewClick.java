package com.aearost.aranarthcore.event.mob;

import com.aearost.aranarthcore.gui.GuiVillager;
import com.aearost.aranarthcore.utils.AranarthUtils;
import org.bukkit.entity.Villager;
import org.bukkit.event.player.PlayerInteractEntityEvent;

/**
 * Opens a GUI to view a villager's inventory when right-clicked while sneaking.
 */
public class VillagerInventoryViewClick {

    public void execute(PlayerInteractEntityEvent e) {
        if (AranarthUtils.isPhysicallySneaking(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
            Villager villager = (Villager) e.getRightClicked();
            GuiVillager gui = new GuiVillager(e.getPlayer(), villager);
            gui.openGui();
        }
    }
}
