package com.aearost.aranarthcore.event.block;

import com.aearost.aranarthcore.gui.GuiWrench;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.WrenchUtils;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.WRENCH_LAST_BLOCK;

/**
 * Handles right-clicking a block with a Wrench.
 */
public class WrenchInteract {

    /**
     * Opens the Wrench GUI for the clicked block, using durability when it is not the last block that was edited.
     *
     * @param e The event.
     */
    public void execute(PlayerInteractEvent e) {
        ItemStack item = e.getItem();
        if (!WrenchUtils.isWrench(item)) {
            return;
        }

        e.setCancelled(true);

        Block block = e.getClickedBlock();
        if (Objects.isNull(block)) {
            return;
        }

        Player player = e.getPlayer();
        BlockData data = block.getBlockData();

        // Check that this block actually has properties
        if (GuiWrench.buildPropertyItems(player, data).isEmpty()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "wrench.no_properties")));
            return;
        }

        String lastBlock = item.getItemMeta().getPersistentDataContainer().get(WRENCH_LAST_BLOCK, PersistentDataType.STRING);
        String currentBlockKey = blockKey(block);
        boolean sameBlock = currentBlockKey.equals(lastBlock);

        if (!sameBlock) {
            if (!WrenchUtils.useDurability(player, e.getHand())) {
                return;
            }

            ItemStack wrench = player.getInventory().getItem(e.getHand());
            ItemMeta meta = wrench.getItemMeta();
            meta.getPersistentDataContainer().set(WRENCH_LAST_BLOCK, PersistentDataType.STRING, currentBlockKey);
            wrench.setItemMeta(meta);
            player.getInventory().setItem(e.getHand(), wrench);
        }

        new GuiWrench(player, block).openGui();
        player.playSound(player, Sound.BLOCK_METAL_PLACE, 1F, 0.5F);
    }

    private static String blockKey(Block block) {
        return block.getWorld().getName() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ();
    }
}
