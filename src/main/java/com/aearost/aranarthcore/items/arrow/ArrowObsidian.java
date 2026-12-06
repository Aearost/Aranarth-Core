package com.aearost.aranarthcore.items.arrow;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.items.AranarthItem;
import com.aearost.aranarthcore.utils.ChatUtils;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.ARROW;

public class ArrowObsidian implements AranarthItem {

    /**
     * @return The Obsidian Arrow.
     */
    public ItemStack getItem() {
        ItemStack item = new ItemStack(Material.ARROW, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.nonNull(meta)) {
            NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), "arrow_obsidian");
            meta.setItemModel(key);
            meta.getPersistentDataContainer().set(ARROW, PersistentDataType.STRING, "obsidian");
            meta.setDisplayName(ChatUtils.translateToColor(getName()));
            meta.setLore(List.of(
                    ChatUtils.translateToColor("&7&o+5 hearts extra damage"),
                    ChatUtils.translateToColor("&7&o60% chance to shatter if missed")));
            item.setItemMeta(meta);
        }
        return item;
    }

    public String getName() {
        return "&#4B0082Obsidian Arrow";
    }
}
