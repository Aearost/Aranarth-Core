package com.aearost.aranarthcore.items.pastry;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.PastryType;
import com.aearost.aranarthcore.items.AranarthItem;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.UseRemainder;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.PASTRY;

/**
 * Represents a pastry, or the Pastry Dough and Pie Crust that pastries are made from.
 */
public class Pastry implements AranarthItem {

    private final PastryType type;

    public Pastry(PastryType type) {
        this.type = type;
    }

    @Override
    public ItemStack getItem() {
        ItemStack item = new ItemStack(PastryType.BASE_MATERIAL, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), "pastry/" + type.getId()));
        meta.getPersistentDataContainer().set(PASTRY, PersistentDataType.STRING, type.getId());
        meta.setDisplayName(ChatUtils.translateToColor(getName()));
        if (Objects.nonNull(type.getMonth())) {
            meta.setLore(List.of(ChatUtils.translateToColor(Lang.getDefault("gui.recipes.note_pastry_" + type.getMonth().name().toLowerCase(Locale.ROOT)))));
        }
        item.setItemMeta(meta);
        item.setData(DataComponentTypes.MAX_STACK_SIZE, type.getMaxStackSize());
        if (!type.isFood()) {
            // Pastry Dough and Pie Crust are raw, so the edible Pumpkin Pie base must not be eaten
            item.unsetData(DataComponentTypes.FOOD);
            item.unsetData(DataComponentTypes.CONSUMABLE);
            return item;
        }
        // Eaten whole from the hand, it gives everything its bites would on the ground
        item.setData(DataComponentTypes.FOOD, FoodProperties.food().nutrition(type.getNutrition()).saturation(type.getSaturation()).build());
        item.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable().consumeSeconds(type.getEatSeconds())
                .animation(ItemUseAnimation.EAT).build());
        if (type.isInBowl()) {
            item.setData(DataComponentTypes.USE_REMAINDER, UseRemainder.useRemainder(new ItemStack(Material.BOWL)));
        }
        return item;
    }

    @Override
    public String getName() {
        return Lang.getDefault(type.getLangKey());
    }

    /**
     * Provides the pastry type of the item.
     *
     * @param item The item.
     * @return The pastry type, or null if the item is not a pastry.
     */
    public static PastryType getType(ItemStack item) {
        if (Objects.isNull(item) || !item.hasItemMeta()) {
            return null;
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        if (!pdc.has(PASTRY, PersistentDataType.STRING)) {
            return null;
        }
        return PastryType.fromId(pdc.get(PASTRY, PersistentDataType.STRING));
    }

    public PastryType getType() {
        return type;
    }
}
