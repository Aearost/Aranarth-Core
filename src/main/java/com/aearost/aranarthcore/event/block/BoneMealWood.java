package com.aearost.aranarthcore.event.block;

import com.aearost.aranarthcore.utils.WoodUtils;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Objects;

/**
 * Allows for bone meal to re-add bark to stripped logs, and make logs 6-sided bark.
 */
public class BoneMealWood {

    public void execute(PlayerInteractEvent e) {
        if (e.getHand() == EquipmentSlot.HAND) {
            if (isHoldingBoneMeal(e.getPlayer())) {
                String name = e.getClickedBlock().getType().name();
                // Anything that's been stripped, wood or nether mushrooms
                if (name.startsWith("STRIPPED_")) {
                    String nonStrippedItem = name.substring(9);
                    e.getClickedBlock().setType(Material.valueOf(nonStrippedItem));
                } else if (Objects.nonNull(WoodUtils.getWoodVariant(e.getClickedBlock().getType()))) {
                    // Turning logs into six-sided wood, and nether mushroom stems into hyphae
                    e.getClickedBlock().setType(WoodUtils.getWoodVariant(e.getClickedBlock().getType()));
                } else {
                    // Only apply when clicking on wood
                    return;
                }

                int newAmount = e.getPlayer().getInventory().getItemInMainHand().getAmount() - 1;
                e.getPlayer().getInventory().getItemInMainHand().setAmount(newAmount);
                e.getClickedBlock().getWorld().spawnParticle(Particle.HAPPY_VILLAGER, e.getClickedBlock().getLocation(), 5, 0.6, 0.3, 0.6);
                e.getClickedBlock().getWorld().playSound(e.getClickedBlock().getLocation(), Sound.ITEM_AXE_STRIP, 1F, 0.1F);
            }
        }
    }

    /**
     * Determines if the player is holding bone meal or not.
     *
     * @param player The player.
     * @return Confirmation whether the player is holding bone meal or not.
     */
    private boolean isHoldingBoneMeal(Player player) {
        Material item = player.getInventory().getItemInMainHand().getType();
        return item == Material.BONE_MEAL;
    }
}
