package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.utils.ArrowModelUtils;
import com.aearost.aranarthcore.utils.SpecialArrowUtils;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.ARROW;

/**
 * Handles adding the Persistent Data attributes to the custom special arrows.
 */
public class SpecialArrowShoot {

    public void execute(EntityShootBowEvent e) {
        ItemStack arrowItem = e.getConsumable();
        if (Objects.isNull(arrowItem)) {
            return;
        }

        if (e.getEntity() instanceof Player player) {
            // Apply the value to the projectile entity
            if (arrowItem.hasItemMeta()) {
                if (arrowItem.getItemMeta().getPersistentDataContainer().has(ARROW)) {
                    String arrowType = arrowItem.getItemMeta().getPersistentDataContainer().get(ARROW, PersistentDataType.STRING);
                    Entity projectile = e.getProjectile();
                    projectile.getPersistentDataContainer().set(ARROW, PersistentDataType.STRING, arrowType);

                    if (projectile instanceof AbstractArrow abstractArrow) {
                        ArrowModelUtils.attach(abstractArrow);
                        if ("homing".equals(arrowType)) {
                            SpecialArrowUtils.startHoming(player, abstractArrow);
                        } else if ("tide".equals(arrowType)) {
                            SpecialArrowUtils.startTide(abstractArrow);
                        }
                    }

                    // Manual arrow reduction if using a bow with infinity for special arrows
                    if (Objects.nonNull(e.getBow()) && e.getBow().containsEnchantment(Enchantment.INFINITY)) {
                        // Vanilla takes from the off-hand before the rest of the inventory
                        ItemStack offHand = player.getInventory().getItemInOffHand();
                        ItemStack shotStack = offHand.isSimilar(arrowItem) ? offHand : null;
                        if (Objects.isNull(shotStack)) {
                            for (ItemStack item : player.getInventory().getStorageContents()) {
                                if (Objects.nonNull(item) && item.isSimilar(arrowItem)) {
                                    shotStack = item;
                                    break;
                                }
                            }
                        }

                        if (Objects.nonNull(shotStack)) {
                            shotStack.setAmount(shotStack.getAmount() - 1);
                            // Also allows the arrow to be picked up
                            if (projectile instanceof Arrow arrow) {
                                arrow.setPickupStatus(AbstractArrow.PickupStatus.ALLOWED);
                            }
                        }
                    }
                }
            }
        }
    }
}
