package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.ARROW;

/**
 * Prevents players from adding non-arrow and non-firework items to the arrows inventory.
 */
public class GuiQuiverClick {

    public void execute(InventoryClickEvent e) {
        Player viewer = (Player) e.getWhoClicked();
        String title = ChatUtils.stripColorFormatting(e.getView().getTitle());
        if (title.equals(Lang.getFor(viewer, "gui.quiver.title"))) {
            // If the user did not click a slot
            if (Objects.isNull(e.getClickedInventory())) {
                return;
            }

            // Prevent all hotbar swapping in a Quiver GUI
            if (e.getAction() == InventoryAction.HOTBAR_SWAP) {
                e.setCancelled(true);
                return;
            }

            ItemStack clickedItem = e.getClickedInventory().getItem(e.getSlot());
            // Ensures a non-empty slot is clicked
            if (Objects.nonNull(clickedItem)) {
                // If adding a new item to the arrows inventory
                if (e.getClickedInventory().getType() == InventoryType.PLAYER) {
                    // If placing an arrow back into player slots
                    if (Objects.nonNull(e.getCursor()) && isItemArrow(e.getCursor())) {
                        return;
                    }

                    if (!isItemArrow(clickedItem)) {
                        e.setCancelled(true);
                    }
                } else if (e.getClickedInventory().getType() == InventoryType.CHEST) {
                    if (clickedItem.getType() == Material.BLACK_STAINED_GLASS_PANE) {
                        e.setCancelled(true);
                    }
                }
            }
        } else if (title.equals(Lang.getFor(viewer, "gui.quiver.title_select")) && e.getView().getType() == InventoryType.CHEST) {
            // If the user did not click a slot
            if (Objects.isNull(e.getClickedInventory())) {
                return;
            }

            // Prevent inventory updates
            e.setCancelled(true);

            // Handles logic to switch slots if inventory contains that kind of arrow
            if (e.getClickedInventory().getType() == InventoryType.CHEST) {
                if (e.getWhoClicked() instanceof Player player) {
                    ItemStack clickedSelection = e.getCurrentItem();
                    if (Objects.nonNull(clickedSelection) && clickedSelection.getType() == Material.FIREWORK_ROCKET && !hasCrossbowInHotbar(player)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "quiver.needs_crossbow")));
                        player.closeInventory();
                        return;
                    }

                    ItemStack[] playerInventory = player.getInventory().getContents();
                    for (int i = 0; i < playerInventory.length; i++) {
                        if (Objects.nonNull(playerInventory[i])) {
                            // Gets the first arrow (or firework rocket if one was selected) in the player's inventory
                            if (isSameCategory(playerInventory[i], e.getCurrentItem())) {
                                ItemStack selectedArrow = e.getCurrentItem();
                                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                                List<ItemStack> playerArrows = aranarthPlayer.getArrows();

                                for (int j = 0; j < playerArrows.size(); j++) {
                                    if (Objects.nonNull(selectedArrow) && Objects.nonNull(playerArrows.get(j))) {
                                        // Finds first stack in quiver matching what was clicked
                                        if (Objects.nonNull(AranarthUtils.verifyIsSameArrow(playerArrows.get(j), selectedArrow))) {
                                            ItemStack stackFromQuiver = playerArrows.get(j).clone();
                                            // Updates quiver stack with what's in inventory
                                            playerArrows.set(j, playerInventory[i]);
                                            // Updates inventory stack with what's in the quiver
                                            player.getInventory().setItem(i, stackFromQuiver);

                                            if (stackFromQuiver.getItemMeta() instanceof FireworkMeta fireworkMeta) {
                                                player.sendMessage(
                                                        ChatUtils.chatMessage(Lang.getFor(player, "arrow.now_firework", "duration", fireworkMeta.getPower())));
                                                player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                            } else if (stackFromQuiver.hasItemMeta()) {
                                                // Tipped arrows
                                                if (stackFromQuiver.getItemMeta() instanceof PotionMeta meta) {
                                                    // If mcMMO arrow
                                                    if (meta.hasCustomEffects()) {
                                                        String arrowName = meta.getCustomEffects().getFirst().getType().getKey().getKey();
                                                        String newName = arrowName.substring(0, 1).toUpperCase();
                                                        newName = newName + arrowName.substring(1);

                                                        Color color = meta.getCustomEffects().getFirst().getType().getColor();
                                                        String rgbAsHex = String.format("#%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
                                                        player.sendMessage(ChatUtils.chatMessage(
                                                                Lang.getFor(player, "arrow.now_custom", "color", rgbAsHex, "name", newName)));
                                                        player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                                    } else {
                                                        StringBuilder newNameSB = new StringBuilder();
                                                        String[] splitArrowName = ChatUtils.getFormattedItemName(meta.getBasePotionType().name()).split(" ");
                                                        for (int k = 0; k < splitArrowName.length; k++) {
                                                            if (splitArrowName[k].equals("Long") || splitArrowName[k].equals("Strong")) {
                                                                continue;
                                                            }
                                                            newNameSB.append(splitArrowName[k]);
                                                            if (k == splitArrowName.length - 1) {
                                                                break;
                                                            } else {
                                                                newNameSB.append(" ");
                                                            }
                                                        }
                                                        // Puts the text in the color of the potion
                                                        Color color = meta.getBasePotionType().getPotionEffects().getFirst().getType().getColor();
                                                        String rgbAsHex = String.format("#%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
                                                        player.sendMessage(ChatUtils.chatMessage(
                                                                Lang.getFor(player, "arrow.now_custom", "color", rgbAsHex, "name", newNameSB)));
                                                        player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                                    }
                                                } else {
                                                    // Custom Arrows
                                                    if (stackFromQuiver.getItemMeta().getPersistentDataContainer().has(ARROW)) {
                                                        String type = stackFromQuiver.getItemMeta().getPersistentDataContainer().get(ARROW,
                                                                PersistentDataType.STRING);
                                                        ItemStack arrowItem = AranarthUtils.getArrowFromType(type);
                                                        // Arrows of a removed type (i.e Sonar) have no item of their own anymore
                                                        if (Objects.isNull(arrowItem)) {
                                                            arrowItem = stackFromQuiver;
                                                        }
                                                        String arrowName = arrowItem.getItemMeta().getDisplayName() + "s";
                                                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "arrow.now_named", "name", arrowName)));
                                                        player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                                    }
                                                }
                                            } else {
                                                // Regular or Spectral Arrows
                                                if (selectedArrow.getType() == Material.ARROW) {
                                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "arrow.now_regular")));
                                                    player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                                } else if (selectedArrow.getType() == Material.SPECTRAL_ARROW) {
                                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "arrow.now_spectral")));
                                                    player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                                }
                                            }
                                            break;
                                        }
                                    }
                                }
                                player.closeInventory();
                                return;
                            }
                        }
                    }
                    // No arrows in player's inventory - try to add selected arrow from quiver
                    ItemStack selectedArrow = e.getCurrentItem();
                    if (Objects.nonNull(selectedArrow)) {
                        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                        List<ItemStack> playerArrows = aranarthPlayer.getArrows();

                        for (int j = 0; j < playerArrows.size(); j++) {
                            if (Objects.nonNull(playerArrows.get(j)) && Objects.nonNull(AranarthUtils.verifyIsSameArrow(playerArrows.get(j), selectedArrow))) {
                                int freeSlot = player.getInventory().firstEmpty();
                                if (freeSlot == -1) {
                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "quiver.no_free_slots")));
                                } else {
                                    ItemStack stackFromQuiver = playerArrows.get(j).clone();
                                    playerArrows.set(j, null);
                                    player.getInventory().setItem(freeSlot, stackFromQuiver);

                                    if (stackFromQuiver.getItemMeta() instanceof FireworkMeta fireworkMeta) {
                                        player.sendMessage(
                                                ChatUtils.chatMessage(Lang.getFor(player, "arrow.now_firework", "duration", fireworkMeta.getPower())));
                                        player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                    } else if (stackFromQuiver.hasItemMeta()) {
                                        if (stackFromQuiver.getItemMeta() instanceof PotionMeta meta) {
                                            if (meta.hasCustomEffects()) {
                                                String arrowName = meta.getCustomEffects().getFirst().getType().getKey().getKey();
                                                String newName = arrowName.substring(0, 1).toUpperCase();
                                                newName = newName + arrowName.substring(1);
                                                Color color = meta.getCustomEffects().getFirst().getType().getColor();
                                                String rgbAsHex = String.format("#%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
                                                player.sendMessage(
                                                        ChatUtils.chatMessage(Lang.getFor(player, "arrow.now_custom", "color", rgbAsHex, "name", newName)));
                                                player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                            } else {
                                                StringBuilder newNameSB = new StringBuilder();
                                                String[] splitArrowName = ChatUtils.getFormattedItemName(meta.getBasePotionType().name()).split(" ");
                                                for (int k = 0; k < splitArrowName.length; k++) {
                                                    if (splitArrowName[k].equals("Long") || splitArrowName[k].equals("Strong")) {
                                                        continue;
                                                    }
                                                    newNameSB.append(splitArrowName[k]);
                                                    if (k == splitArrowName.length - 1) {
                                                        break;
                                                    } else {
                                                        newNameSB.append(" ");
                                                    }
                                                }
                                                Color color = meta.getBasePotionType().getPotionEffects().getFirst().getType().getColor();
                                                String rgbAsHex = String.format("#%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
                                                player.sendMessage(
                                                        ChatUtils.chatMessage(Lang.getFor(player, "arrow.now_custom", "color", rgbAsHex, "name", newNameSB)));
                                                player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                            }
                                        } else {
                                            if (stackFromQuiver.getItemMeta().getPersistentDataContainer().has(ARROW)) {
                                                String type = stackFromQuiver.getItemMeta().getPersistentDataContainer().get(ARROW, PersistentDataType.STRING);
                                                ItemStack arrowItem = AranarthUtils.getArrowFromType(type);
                                                // Arrows of a removed type (i.e Sonar) have no item of their own anymore
                                                if (Objects.isNull(arrowItem)) {
                                                    arrowItem = stackFromQuiver;
                                                }
                                                String arrowName = arrowItem.getItemMeta().getDisplayName() + "s";
                                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "arrow.now_named", "name", arrowName)));
                                                player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                            }
                                        }
                                    } else {
                                        if (selectedArrow.getType() == Material.ARROW) {
                                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "arrow.now_regular")));
                                            player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                        } else if (selectedArrow.getType() == Material.SPECTRAL_ARROW) {
                                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "arrow.now_spectral")));
                                            player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 1F, 1);
                                        }
                                    }
                                }
                                player.closeInventory();
                                return;
                            }
                        }
                    }
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "quiver.must_have_arrow")));
                    player.closeInventory();
                }
            }
        }
    }

    private boolean isItemArrow(ItemStack item) {
        return (item.getType() == Material.ARROW
                || item.getType() == Material.TIPPED_ARROW
                || item.getType() == Material.SPECTRAL_ARROW
                || item.getType() == Material.FIREWORK_ROCKET);
    }

    /**
     * Determines whether the player has a crossbow in their hotbar or off hand, as fireworks can only be fired from one.
     *
     * @param player The player.
     * @return True if a crossbow is in the player's hotbar or off hand.
     */
    private boolean hasCrossbowInHotbar(Player player) {
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < 9; slot++) {
            ItemStack item = inventory.getItem(slot);
            if (Objects.nonNull(item) && item.getType() == Material.CROSSBOW) {
                return true;
            }
        }
        return inventory.getItemInOffHand().getType() == Material.CROSSBOW;
    }

    /**
     * Determines whether the item is a firework rocket when a firework rocket was selected, otherwise an arrow.
     *
     * @param item The item in the player's inventory.
     * @param selected The item selected in the GUI.
     * @return Whether the item is in the same category as the selected item.
     */
    private boolean isSameCategory(ItemStack item, ItemStack selected) {
        if (!isItemArrow(item)) {
            return false;
        }
        if (Objects.isNull(selected)) {
            return true;
        }
        return (item.getType() == Material.FIREWORK_ROCKET) == (selected.getType() == Material.FIREWORK_ROCKET);
    }
}
