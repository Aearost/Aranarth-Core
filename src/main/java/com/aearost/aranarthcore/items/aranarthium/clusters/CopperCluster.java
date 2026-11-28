package com.aearost.aranarthcore.items.aranarthium.clusters;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.items.AranarthItem;
import com.aearost.aranarthcore.utils.ChatUtils;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.CLUSTER;

/**
 * Provides the necessary components of a Copper Cluster item.
 */
public class CopperCluster implements AranarthItem {

    /**
     * @return The Copper Cluster.
     */
    public ItemStack getItem() {
        ItemStack item = new ItemStack(Material.BLAZE_POWDER, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.nonNull(meta)) {
            NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), "cluster_copper");
            meta.setItemModel(key);
            meta.getPersistentDataContainer().set(CLUSTER, PersistentDataType.STRING, "copper");
            meta.setDisplayName(ChatUtils.translateToColor(getName()));
            meta.setFireResistant(true);
            item.setItemMeta(meta);
        }
        return item;
    }

    public String getName() {
        return "&#b87333&lCopper Cluster";
    }
}
