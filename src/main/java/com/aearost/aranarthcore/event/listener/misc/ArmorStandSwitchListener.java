package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.aearost.aranarthcore.utils.WrenchUtils;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Switches the player's armor if shift right-clicking an armor stand.
 */
public class ArmorStandSwitchListener implements Listener {

    public ArmorStandSwitchListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Handles swapping the player's armor and hands with the armor stand's when sneaking. Runs after the protection
     * listeners, so nothing can be swapped where they stopped the click.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void execute(PlayerInteractAtEntityEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            return;
        }

        if (e.getRightClicked() instanceof ArmorStand armorStand) {
            Player player = e.getPlayer();
            boolean isInAdminMode = AranarthUtils.getPlayer(player.getUniqueId()).isInAdminMode();
            if (!isInAdminMode && (player.getWorld().getName().equals("spawn") || AranarthUtils.isArenaSpawnLocation(e.getRightClicked().getLocation()))) {
                e.setCancelled(true);
                return;
            }

            Dominion dominion = DominionUtils.getDominionOfChunk(e.getRightClicked().getLocation().getChunk());
            // Do not proceed if the player lacks ARMOR_STAND permission in this dominion
            if (Objects.nonNull(dominion)) {
                if (!DominionUtils.hasPermissionOrAdmin(player, dominion, DominionPermission.ARMOR_STAND)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_permission_in", "name", dominion.getName())));
                    e.setCancelled(true);
                    return;
                }
            }

            // Sneaking with a Wrench locks the armor stand instead, see ArmorStandInteractListener
            if (WrenchUtils.isWrench(player.getInventory().getItemInMainHand())) {
                return;
            }

            if (AranarthUtils.isPhysicallySneaking(e.getPlayer().getUniqueId())) {
                if (Objects.nonNull(armorStand.getEquipment())) {
                    // Block swap if player is wearing any armor with Curse of Binding
                    for (ItemStack piece : player.getInventory().getArmorContents()) {
                        if (Objects.nonNull(piece) && piece.containsEnchantment(Enchantment.BINDING_CURSE)) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "access.curse_binding")));
                            e.setCancelled(true);
                            return;
                        }
                    }

                    // Gets the player's current armor
                    ItemStack playerHelmet = player.getInventory().getArmorContents()[3];
                    ItemStack playerChestplate = player.getInventory().getArmorContents()[2];
                    ItemStack playerLeggings = player.getInventory().getArmorContents()[1];
                    ItemStack playerBoots = player.getInventory().getArmorContents()[0];
                    ItemStack playerMainHand = player.getInventory().getItemInMainHand();
                    ItemStack playerOffHand = player.getInventory().getItemInOffHand();

                    // Updates the player's armor to match what is on the armor stand
                    player.getInventory().setArmorContents(new ItemStack[]{
                            armorStand.getEquipment().getBoots(),
                            armorStand.getEquipment().getLeggings(),
                            armorStand.getEquipment().getChestplate(),
                            armorStand.getEquipment().getHelmet(),
                    });
                    player.getInventory().setItemInMainHand(armorStand.getEquipment().getItemInMainHand());
                    player.getInventory().setItemInOffHand(armorStand.getEquipment().getItemInOffHand());
                    // Updates the armor stand's armor to match what was on the player
                    armorStand.getEquipment().setArmorContents(new ItemStack[]{
                            playerBoots, playerLeggings, playerChestplate, playerHelmet
                    });
                    armorStand.getEquipment().setItemInMainHand(playerMainHand);
                    armorStand.getEquipment().setItemInOffHand(playerOffHand);

                    player.playSound(player, Sound.BLOCK_ANVIL_USE, 0.5F, 1.5F);
                    e.setCancelled(true);
                }
            }
        }
    }
}
