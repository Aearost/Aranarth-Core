package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiBlacklist;
import com.aearost.aranarthcore.gui.GuiBlacklistEditor;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.BlacklistPreset;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class GuiBlacklistEditorClick {

    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);
        Player player = (Player) e.getWhoClicked();
        int presetIndex = GuiBlacklistEditor.getPresetIndex(player.getUniqueId());

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());

        // Ensure presets list is large enough
        while (ap.getBlacklistPresets().size() <= presetIndex) {
            ap.getBlacklistPresets().add(new BlacklistPreset("", new ArrayList<>()));
        }

        BlacklistPreset preset = ap.getBlacklistPresets().get(presetIndex);

        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }

        int slot = e.getSlot();

        // Rename button
        if (e.getClickedInventory().getType() == InventoryType.CHEST && slot == 4) {
            ItemStack clicked = e.getClickedInventory().getItem(4);
            if (Objects.nonNull(clicked) && clicked.getType() == Material.NAME_TAG) {
                player.closeInventory();
                GuiBlacklistEditor.setAwaitingRename(player.getUniqueId(), presetIndex);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "gradient.enter_preset_name")));
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.type_cancel")));
                return;
            }
        }

        // Back button
        if (e.getClickedInventory().getType() == InventoryType.CHEST && slot == 49) {
            ItemStack clicked = e.getClickedInventory().getItem(49);
            if (Objects.nonNull(clicked) && clicked.getType() == Material.ARROW) {
                PersistenceUtils.saveBlacklistPresetsAsync(player.getUniqueId());
                new GuiBlacklist(player).openGui();
                return;
            }
        }

        // Clicking in player inventory
        if (e.getClickedInventory().getType() == InventoryType.PLAYER) {
            ItemStack clickedItem = e.getClickedInventory().getItem(slot);
            if (Objects.isNull(clickedItem) || clickedItem.getType() == Material.AIR) {
                return;
            }

            List<ItemStack> items = preset.getItems();
            if (items.size() >= 36) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "blacklist.preset_full")));
                return;
            }
            for (ItemStack existing : items) {
                if (existing.getType() == clickedItem.getType()) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "blacklist.already_in_preset")));
                    return;
                }
            }
            items.add(new ItemStack(clickedItem.getType(), 1));
            preset.setItems(items);
            PersistenceUtils.saveBlacklistPresetsAsync(player.getUniqueId());
            String presetLabel = preset.getName().isEmpty()
                    ? Lang.getFor(player, "blacklist.preset_default", "number", presetIndex + 1)
                    : Lang.getFor(player, "blacklist.preset_named", "name", ChatUtils.translateToColor(preset.getName()));
            player.sendMessage(ChatUtils.chatMessage(
                    Lang.getFor(player, "blacklist.item_added", "item", ChatUtils.getFormattedItemName(clickedItem.getType().name()), "preset", presetLabel)));
            player.playSound(player, Sound.ENTITY_CHICKEN_EGG, 0.5F, 1.75F);
            refreshEditorSlots(player, items);
            return;
        }

        // Clicking in editor GUI
        if (e.getClickedInventory().getType() == InventoryType.CHEST) {
            if (slot < 9 || slot > 44) {
                return; // Top/bottom border rows
            }
            ItemStack clicked = e.getClickedInventory().getItem(slot);
            if (Objects.isNull(clicked) || clicked.getType() == Material.AIR) {
                return;
            }

            int itemIndex = slot - 9;
            List<ItemStack> items = preset.getItems();
            if (itemIndex >= items.size()) {
                return;
            }

            ItemStack removed = items.get(itemIndex);
            items.remove(itemIndex);
            preset.setItems(items);
            PersistenceUtils.saveBlacklistPresetsAsync(player.getUniqueId());
            player.sendMessage(
                    ChatUtils.chatMessage(Lang.getFor(player, "blacklist.item_removed", "item", ChatUtils.getFormattedItemName(removed.getType().name()))));
            player.playSound(player, Sound.ENTITY_CHICKEN_EGG, 0.5F, 0.8F);
            refreshEditorSlots(player, items);
        }
    }

    private void refreshEditorSlots(Player player, List<ItemStack> items) {
        Inventory top = player.getOpenInventory().getTopInventory();
        for (int i = 0; i < 36; i++) {
            top.setItem(9 + i, i < items.size() ? items.get(i) : null);
        }
    }
}
