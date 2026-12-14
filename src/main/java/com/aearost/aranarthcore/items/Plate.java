package com.aearost.aranarthcore.items;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.PlateUtils;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;
import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.PLATE;
import static com.aearost.aranarthcore.objects.CustomKeys.PLATE_DYE;
import static com.aearost.aranarthcore.objects.CustomKeys.PLATE_SHERD;
import static com.aearost.aranarthcore.objects.CustomKeys.PLATE_SOLID;

/**
 * Represents a Plate, a clay dish that holds up to 4 foods once glazed in a furnace, or is thrown like a frisbee. Before
 * it is glazed its rim can be dyed, or the whole Plate with 2 dyes, and given a Pottery Sherd's motif along with the dye.
 */
public class Plate implements AranarthItem {

    private final boolean glazed;
    private final DyeColor dye;
    private final String sherd;
    private final boolean solid;

    /**
     * Creates a Plate of the given style.
     *
     * @param glazed True for a glazed Plate, false for an Unglazed Plate.
     * @param dye The dye colour, or null if it is undyed.
     * @param sherd The Pottery Sherd motif in its middle, without "_pottery_sherd", or null if it has none. Ignored without
     * a dye.
     * @param solid True if the whole Plate is painted in the dye colour, false if only its rim is. Ignored without a dye.
     */
    public Plate(boolean glazed, DyeColor dye, String sherd, boolean solid) {
        this.glazed = glazed;
        this.dye = dye;
        this.sherd = Objects.isNull(dye) ? null : sherd;
        this.solid = Objects.nonNull(dye) && solid;
    }

    @Override
    public ItemStack getItem() {
        ItemStack item = new ItemStack(Material.BRICK, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), "plate"));
        PersistentDataContainer container = meta.getPersistentDataContainer();
        container.set(PLATE, PersistentDataType.STRING, glazed ? PlateUtils.GLAZED : PlateUtils.UNGLAZED);
        if (Objects.nonNull(dye)) {
            container.set(PLATE_DYE, PersistentDataType.STRING, dye.name().toLowerCase(Locale.ROOT));
        }
        if (Objects.nonNull(sherd)) {
            container.set(PLATE_SHERD, PersistentDataType.STRING, sherd);
        }
        if (solid) {
            container.set(PLATE_SOLID, PersistentDataType.BOOLEAN, true);
        }
        meta.setDisplayName(ChatUtils.translateToColor(getName()));
        item.setItemMeta(meta);
        item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, PlateUtils.getModelData(glazed, dye, sherd, solid));
        return item;
    }

    @Override
    public String getName() {
        return PlateUtils.getName(glazed, dye, sherd, solid);
    }
}
