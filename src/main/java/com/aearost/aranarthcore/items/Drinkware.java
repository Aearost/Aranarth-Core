package com.aearost.aranarthcore.items;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.DrinkwareType;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DrinkwareUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.DRINKWARE;

/**
 * Represents a drinking cup, such as a Wine Glass, which is placed in the world and filled with a potion or brew, or
 * filled in a crafting grid and drunk from the hand.
 */
public class Drinkware implements AranarthItem {

    private final DrinkwareType type;
    private final ItemStack drink;

    /**
     * Creates a cup of the given type.
     *
     * @param type The cup.
     * @param drink The potion or brew it holds, or null if it is empty.
     */
    public Drinkware(DrinkwareType type, ItemStack drink) {
        this.type = type;
        this.drink = drink;
    }

    @Override
    public ItemStack getItem() {
        ItemStack item = new ItemStack(Material.PAPER, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), type.getId()));
        meta.getPersistentDataContainer().set(DRINKWARE, PersistentDataType.STRING, type.getId());
        meta.setDisplayName(ChatUtils.translateToColor(getName()));
        item.setItemMeta(meta);
        return Objects.isNull(drink) ? item : DrinkwareUtils.fill(item, drink);
    }

    @Override
    public String getName() {
        return Lang.getDefault("drinkware.name_" + type.getId());
    }
}
