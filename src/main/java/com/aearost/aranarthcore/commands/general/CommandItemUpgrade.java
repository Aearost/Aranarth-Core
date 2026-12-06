package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.ItemUpgradeUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Allows the player to update every custom item in their inventory to its latest version, keeping its enchantments,
 * durability and essences, and raising any built-in enchantment to the template's level.
 */
public class CommandItemUpgrade implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
        if (!player.hasPermission("aranarth.itemupgrade")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            return true;
        }

        PlayerInventory inventory = player.getInventory();
        // Covers the storage, armor and off hand slots
        ItemStack[] contents = inventory.getContents();
        List<ItemStack> overflowItems = new ArrayList<>();
        ItemStack lastUpgradedItem = null;
        int upgradedCount = 0;
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            ItemStack upgradedItem = ItemUpgradeUtils.upgrade(item, player.getWorld());
            if (Objects.isNull(upgradedItem) || upgradedItem.isSimilar(item)) {
                continue;
            }

            // A template with a smaller stack size splits the stack instead of leaving an oversized one in the slot
            int overflow = upgradedItem.getAmount() - upgradedItem.getMaxStackSize();
            if (overflow > 0) {
                upgradedItem.setAmount(upgradedItem.getMaxStackSize());
                ItemStack overflowItem = upgradedItem.clone();
                overflowItem.setAmount(overflow);
                overflowItems.add(overflowItem);
            }
            inventory.setItem(slot, upgradedItem);
            lastUpgradedItem = upgradedItem;
            upgradedCount++;
        }

        if (Objects.isNull(lastUpgradedItem)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "itemupgrade.already_current")));
            return true;
        }

        // Overflow is only added once every slot is upgraded, so it never merges into a stack that is still outdated
        for (ItemStack overflowItem : overflowItems) {
            Map<Integer, ItemStack> remainder = inventory.addItem(overflowItem);
            for (ItemStack leftover : remainder.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }

        if (upgradedCount > 1) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "itemupgrade.success_multiple", "count", String.valueOf(upgradedCount))));
            return true;
        }
        ItemMeta meta = lastUpgradedItem.getItemMeta();
        String itemName = Objects.nonNull(meta) && meta.hasDisplayName() ? meta.getDisplayName() : ChatUtils.getFormattedItemName(lastUpgradedItem.getType().name());
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "itemupgrade.success", "item", itemName)));
        return true;
    }
}
