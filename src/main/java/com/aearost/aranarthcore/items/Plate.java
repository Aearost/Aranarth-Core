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

import java.util.ArrayList;
import java.util.List;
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

    /** The /ac give name for a dyed Plate, whose colour and motif follow as their own arguments. */
    public static final String GIVE_OTHER = "PlateOther";
    /** Ends a {@code PlateOther} colour to dye the whole Plate rather than its rim. */
    private static final String FULL = "Full";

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

    /**
     * Provides the Plate of a plain /ac give name: {@code Plate} or {@code PlateUnglazed}.
     *
     * @param giveName The give name.
     * @return The Plate, or null if the name is not a plain Plate's.
     */
    public static Plate fromGiveName(String giveName) {
        return switch (giveName) {
            case "Plate" -> new Plate(true, null, null, false);
            case "PlateUnglazed" -> new Plate(false, null, null, false);
            default -> null;
        };
    }

    /**
     * Provides the glazed Plate that {@code /ac give <player> PlateOther <colour> [SHERD]} hands out: a colour such as
     * {@code Red} dyes its rim, {@code RedFull} the whole Plate, and an optional sherd such as {@code ANGLER} adds its motif.
     *
     * @param colour The colour, with "Full" on the end for a whole dyed Plate.
     * @param sherd The sherd motif in capitals, or null for none.
     * @return The Plate, or null if the colour or sherd is not a real one.
     */
    public static Plate fromGiveStyle(String colour, String sherd) {
        boolean solid = colour.endsWith(FULL);
        String colourName = solid ? colour.substring(0, colour.length() - FULL.length()) : colour;
        String motif = Objects.isNull(sherd) ? null : sherd.toLowerCase(Locale.ROOT);
        if (Objects.nonNull(motif) && !PlateUtils.getSherds().contains(motif)) {
            return null;
        }
        for (DyeColor dye : DyeColor.values()) {
            if (ChatUtils.toPascalCase(dye.name()).equals(colourName)) {
                return new Plate(true, dye, motif, solid);
            }
        }
        return null;
    }

    /**
     * Provides every colour {@code PlateOther} takes: each dye colour for a dyed rim, and with "Full" for a whole dyed Plate.
     *
     * @return The colours.
     */
    public static List<String> getGiveColours() {
        List<String> colours = new ArrayList<>();
        for (DyeColor dye : DyeColor.values()) {
            String colour = ChatUtils.toPascalCase(dye.name());
            colours.add(colour);
            colours.add(colour + FULL);
        }
        return colours;
    }

    /**
     * Provides every sherd motif {@code PlateOther} takes, in capitals, such as {@code ANGLER}.
     *
     * @return The sherd motifs.
     */
    public static List<String> getGiveSherds() {
        List<String> sherds = new ArrayList<>();
        for (String sherd : PlateUtils.getSherds()) {
            sherds.add(sherd.toUpperCase(Locale.ROOT));
        }
        return sherds;
    }
}
