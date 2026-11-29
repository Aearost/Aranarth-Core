package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.ItemUpgradeUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Map;
import java.util.Objects;

/**
 * Allows the player to update their held custom item to its latest version, keeping its enchantments, durability and
 * essences.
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

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        if (heldItem.getType() == Material.AIR) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.not_holding_item")));
            return true;
        }
        ItemStack upgradedItem = ItemUpgradeUtils.upgrade(heldItem, player.getWorld());
        if (Objects.isNull(upgradedItem)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "itemupgrade.not_custom")));
            return true;
        }
        if (upgradedItem.isSimilar(heldItem)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "itemupgrade.already_current")));
            return true;
        }

        // A template with a smaller stack size splits the stack instead of leaving an oversized one in the hand
        int overflow = upgradedItem.getAmount() - upgradedItem.getMaxStackSize();
        ItemStack overflowItem = null;
        if (overflow > 0) {
            upgradedItem.setAmount(upgradedItem.getMaxStackSize());
            overflowItem = upgradedItem.clone();
            overflowItem.setAmount(overflow);
        }
        player.getInventory().setItemInMainHand(upgradedItem);
        if (Objects.nonNull(overflowItem)) {
            Map<Integer, ItemStack> remainder = player.getInventory().addItem(overflowItem);
            for (ItemStack leftover : remainder.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }

        ItemMeta meta = upgradedItem.getItemMeta();
        String itemName = Objects.nonNull(meta) && meta.hasDisplayName() ? meta.getDisplayName() : ChatUtils.getFormattedItemName(upgradedItem.getType().name());
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "itemupgrade.success", "item", itemName)));
        return true;
    }
}
