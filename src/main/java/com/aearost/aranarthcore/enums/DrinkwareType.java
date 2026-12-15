package com.aearost.aranarthcore.enums;

import com.aearost.aranarthcore.utils.ChatUtils;
import org.bukkit.Sound;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Represents every drinking cup, with the size of its placed 3D model and whether it may stand in the corner of a block
 * holding a Plate.
 *
 * <p>Bounds are the cup's body in model pixels (0-16) while it faces south with any handle to the east, leaving the
 * handle out, as it may hang over into the next block. A cup is the same size wherever it is placed: the size that fits
 * beside a Plate slid away from it.
 */
public enum DrinkwareType {

    WINE_GLASS(6, 10, 6, 10, 9, true, false, 1F, Sound.BLOCK_GLASS_PLACE, Sound.BLOCK_GLASS_BREAK),
    GOBLET(5, 11, 5, 11, 9, true, false, 1F, Sound.BLOCK_CHAIN_PLACE, Sound.BLOCK_CHAIN_BREAK),
    GILDED_CHALICE(4, 12, 4, 12, 10, false, false, 1F, Sound.BLOCK_CHAIN_PLACE, Sound.BLOCK_CHAIN_BREAK),
    CRYSTAL_GOBLET(5, 11, 5, 11, 9, true, false, 1F, Sound.BLOCK_AMETHYST_BLOCK_PLACE, Sound.BLOCK_AMETHYST_BLOCK_BREAK),
    COPPER_ALE_HORN(0, 16, 5, 12, 13, false, false, 1F, Sound.BLOCK_BONE_BLOCK_PLACE, Sound.BLOCK_BONE_BLOCK_BREAK),
    GOLDEN_ALE_HORN(0, 16, 5, 12, 13, false, false, 1F, Sound.BLOCK_BONE_BLOCK_PLACE, Sound.BLOCK_BONE_BLOCK_BREAK),
    IRON_ALE_HORN(0, 16, 5, 12, 13, false, false, 1F, Sound.BLOCK_BONE_BLOCK_PLACE, Sound.BLOCK_BONE_BLOCK_BREAK),
    COCONUT_CUP(4, 12, 4, 12, 4, false, false, 1F, Sound.BLOCK_WOOD_PLACE, Sound.BLOCK_WOOD_BREAK),
    SKULL_MUG(5, 11, 4, 11, 6, true, false, 0.95F, Sound.BLOCK_BONE_BLOCK_PLACE, Sound.BLOCK_BONE_BLOCK_BREAK),
    WOODEN_MUG(5, 11, 5, 11, 7, true, true, 1F, Sound.BLOCK_WOOD_PLACE, Sound.BLOCK_WOOD_BREAK);

    private final int minX;
    private final int maxX;
    private final int minZ;
    private final int maxZ;
    private final int height;
    private final boolean cornerAllowed;
    private final boolean handled;
    private final float scale;
    private final Sound placeSound;
    private final Sound breakSound;

    DrinkwareType(int minX, int maxX, int minZ, int maxZ, int height, boolean cornerAllowed, boolean handled, float scale, Sound placeSound,
            Sound breakSound) {
        this.minX = minX;
        this.maxX = maxX;
        this.minZ = minZ;
        this.maxZ = maxZ;
        this.height = height;
        this.cornerAllowed = cornerAllowed;
        this.handled = handled;
        this.scale = scale;
        this.placeSound = placeSound;
        this.breakSound = breakSound;
    }

    /**
     * Provides the cup with the given id.
     *
     * @param id The id, such as "wine_glass".
     * @return The cup, or null if no cup has that id.
     */
    public static DrinkwareType fromId(String id) {
        if (Objects.isNull(id)) {
            return null;
        }
        for (DrinkwareType type : values()) {
            if (type.getId().equals(id)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Provides the cup of an /ac give name, such as {@code CupWineGlass}.
     *
     * @param giveName The give name.
     * @return The cup, or null if the name is not a cup's.
     */
    public static DrinkwareType fromGiveName(String giveName) {
        for (DrinkwareType type : values()) {
            if (type.getGiveName().equals(giveName)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Provides the name of every cup that /ac give hands out.
     *
     * @return The give names.
     */
    public static List<String> getGiveNames() {
        List<String> names = new ArrayList<>();
        for (DrinkwareType type : values()) {
            names.add(type.getGiveName());
        }
        return names;
    }

    /**
     * Provides the name /ac give uses for the cup, which starts with "Cup" so every cup sorts together, such as
     * {@code CupWineGlass} and {@code CupCoconut}.
     *
     * @return The give name.
     */
    public String getGiveName() {
        return "Cup" + ChatUtils.toPascalCase(getId().replaceAll("_cup$", ""));
    }

    /**
     * Provides the id stored on the cup's item and placed entity, which also names its models, such as
     * {@code aranarthcore:wine_glass} and {@code aranarthcore:placed_wine_glass_0}.
     *
     * @return The id.
     */
    public String getId() {
        return name().toLowerCase(Locale.ROOT);
    }

    public int getMinX() {
        return minX;
    }

    public int getMaxX() {
        return maxX;
    }

    public int getMinZ() {
        return minZ;
    }

    public int getMaxZ() {
        return maxZ;
    }

    public int getHeight() {
        return height;
    }

    /**
     * Determines if the cup may stand in a corner of a block holding a Plate. Cups too big for a corner only stand in
     * the middle of a block of their own.
     *
     * @return True if the cup may stand beside a Plate.
     */
    public boolean isCornerAllowed() {
        return cornerAllowed;
    }

    /**
     * Determines if the cup has a handle on its east side, which must face out of the block in a corner.
     *
     * @return True if the cup has a handle.
     */
    public boolean isHandled() {
        return handled;
    }

    public float getScale() {
        return scale;
    }

    public Sound getPlaceSound() {
        return placeSound;
    }

    public Sound getBreakSound() {
        return breakSound;
    }
}
