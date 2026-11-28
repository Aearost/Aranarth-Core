package com.aearost.aranarthcore.items.aranarthium.armour;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.items.AranarthItem;
import com.aearost.aranarthcore.utils.AranarthiumAppearanceUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.ARMOR_TYPE;

/**
 * Provides the necessary components of a Scorched Aranarthium Chestplate item.
 */
public class ScorchedAranarthiumChestplate implements AranarthItem {

    /**
     * @return The Scorched Aranarthium Chestplate.
     */
    public ItemStack getItem() {
        ItemStack item = new ItemStack(Material.NETHERITE_CHESTPLATE, 1);
        ArmorMeta meta = (ArmorMeta) item.getItemMeta();
        if (Objects.nonNull(meta)) {
            NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), "aranarthium_scorched_chestplate");
            meta.setItemModel(key);
            AranarthiumAppearanceUtils.applyAppearance(meta, "scorched", Material.NETHERITE_CHESTPLATE);
            ArrayList<String> lore = new ArrayList<>();
            meta.getPersistentDataContainer().set(ARMOR_TYPE, PersistentDataType.STRING, "scorched");

            meta.setDisplayName(ChatUtils.translateToColor(getName()));
            lore.add(ChatUtils.translateToColor(getLore()));
            meta.setLore(lore);
            meta.setFireResistant(true);
            item.setItemMeta(meta);
        }
        return item;
    }

    public String getName() {
        return "&#ff4500&lScorched Aranarthium Chestplate";
    }

    public String getLore() {
        return "&7&oKissed by fire...";
    }
}
