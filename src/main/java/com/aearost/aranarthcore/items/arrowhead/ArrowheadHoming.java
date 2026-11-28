package com.aearost.aranarthcore.items.arrowhead;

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

import static com.aearost.aranarthcore.objects.CustomKeys.ARROW_HEAD;

public class ArrowheadHoming implements AranarthItem {

    /**
     * @return The Homing Arrowhead.
     */
    public ItemStack getItem() {
        ItemStack item = new ItemStack(Material.FLINT, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.nonNull(meta)) {
            NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), "arrowhead_homing");
            meta.setItemModel(key);
            meta.getPersistentDataContainer().set(ARROW_HEAD, PersistentDataType.STRING, "homing");
            meta.setDisplayName(ChatUtils.translateToColor(getName()));
            meta.setLore(List.of(
                    ChatUtils.translateToColor("&7&oCurves towards nearby targets"),
                    ChatUtils.translateToColor("&7&oHalf damage against players")));
            item.setItemMeta(meta);
        }
        return item;
    }

    public String getName() {
        return "&#3fbf7aHoming Arrowhead";
    }
}
