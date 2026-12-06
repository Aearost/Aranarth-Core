package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiDefenderAreaSelect;
import com.aearost.aranarthcore.gui.GuiDefenders;
import com.aearost.aranarthcore.gui.GuiHolder;
import com.aearost.aranarthcore.objects.DefenderType;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.DominionRank;
import com.aearost.aranarthcore.objects.Outpost;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Handles click events for the Defenders GUI.
 */
public class GuiDefendersClick {

    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);

        if (Objects.isNull(e.getClickedInventory()) || e.getClickedInventory().getType() != InventoryType.CHEST) {
            return;
        }

        Player player = (Player) e.getWhoClicked();
        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        if (Objects.isNull(dominion)) {
            return;
        }

        DominionRank memberRank = dominion.getMemberRank(player.getUniqueId());
        boolean canManage = dominion.getLeader().equals(player.getUniqueId())
                || (Objects.nonNull(memberRank) && dominion.getDominionPermissions().hasPermission(memberRank, DominionPermission.MANAGE_DEFENDERS));
        if (!canManage) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_permission_defenders")));
            return;
        }

        ItemStack clicked = e.getCurrentItem();
        if (Objects.isNull(clicked) || !clicked.hasItemMeta() || !clicked.getItemMeta().hasDisplayName()) {
            return;
        }

        // Back button
        if (clicked.getType() == Material.BARRIER) {
            GuiDefenderAreaSelect.open(player);
            player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5F, 1F);
            return;
        }

        // Match clicked material to a DefenderType spawn egg
        DefenderType clickedType = null;
        for (DefenderType type : DefenderType.values()) {
            if (clicked.getType() == type.getSpawnEgg()) {
                clickedType = type;
                break;
            }
        }
        if (Objects.isNull(clickedType)) {
            return;
        }

        // Area context set when the player picked an area in the area-select GUI
        Outpost assignTo = GuiDefenders.getContext(player.getUniqueId());

        String result;
        if (e.getClick() == ClickType.RIGHT) {
            result = DefenderUtils.purchaseDefender(player, dominion, clickedType, assignTo);
            player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5F, 1F);
        } else if (e.getClick() == ClickType.LEFT) {
            result = DefenderUtils.sellDefender(player, dominion, clickedType, null);
            player.playSound(player, Sound.ENTITY_ITEM_PICKUP, 0.5F, 1F);
        } else {
            return;
        }

        player.sendMessage(ChatUtils.chatMessage(result));
        String openTitle = ChatUtils.stripColorFormatting(player.getOpenInventory().getTitle());
        String defendersTitlePrefix = ChatUtils.stripColorFormatting(Lang.getFor(player, GuiDefenders.TITLE_PREFIX_KEY, "total", "", "limit", "")).split(
                "\\(")[0].trim();
        if (GuiHolder.isGui(player.getOpenInventory()) && openTitle.startsWith(defendersTitlePrefix)) {
            GuiDefenders.populate(player, player.getOpenInventory().getTopInventory(), dominion);
        } else {
            GuiDefenders.open(player);
        }
    }
}
