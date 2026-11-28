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

public class ArrowRooting implements AranarthItem {

    /**
     * @return The Rooting Arrow.
     */
    public ItemStack getItem() {
        ItemStack item = new ItemStack(Material.ARROW, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.nonNull(meta)) {
            NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), "arrow_rooting");
            meta.setItemModel(key);
            meta.getPersistentDataContainer().set(ARROW, PersistentDataType.STRING, "rooting");
            meta.setDisplayName(ChatUtils.translateToColor(getName()));
            meta.setLore(List.of(ChatUtils.translateToColor("&7&oRoots targets in place")));
            item.setItemMeta(meta);
        }
        return item;
    }

    public String getName() {
        return "&#964B00Rooting Arrow";
    }
}
