package com.aearost.aranarthcore.enums;

import org.bukkit.Material;

import java.util.Objects;
import java.util.stream.IntStream;

/**
 * Represents the furnaces that smelt several items at once in their own GUI, with the layout, speed and fuel use of each.
 */
public enum SpecialistFurnaceType {

    /** 4 inputs left of 4 outputs, with the fuel below. As fast as a furnace, and fuel lasts half as long. */
    BLAST_FURNACE(Material.BLAST_FURNACE, "block.minecraft.blast_furnace", 18, IntStream.rangeClosed(0, 3).toArray(), 13,
            IntStream.rangeClosed(5, 8).toArray(), new int[]{4}, Textures.ARROW_RIGHT, 200, 0.5),
    /** 9 inputs above 9 outputs, with the fuel in between. Half as fast as a furnace, and a coal averages 20 items. */
    SMOKER(Material.SMOKER, "block.minecraft.smoker", 45, IntStream.rangeClosed(9, 17).toArray(), 22,
            IntStream.rangeClosed(27, 35).toArray(), new int[]{18, 26}, Textures.ARROW_DOWN, 400, 5.0 / 9);

    private static final int ROW_SIZE = 9;

    private final Material material;
    private final String titleKey;
    private final int size;
    private final int[] inputSlots;
    private final int fuelSlot;
    private final int[] outputSlots;
    private final int[] arrowSlots;
    private final String arrowTexture;
    private final int cookTicks;
    private final double fuelMultiplier;

    /**
     * Creates a type of furnace.
     *
     * @param material The block.
     * @param titleKey Minecraft's own translation key of the block's name.
     * @param size The number of slots of the GUI.
     * @param inputSlots The slots items are smelted from.
     * @param fuelSlot The slot of the fuel.
     * @param outputSlots The slots smelted items end up in, each belonging to the input slot at the same position.
     * @param arrowSlots The slots of the arrows that point from the inputs to the outputs.
     * @param arrowTexture The head texture of those arrows.
     * @param cookTicks How long an item takes. Every input slot smelts at the same time.
     * @param fuelMultiplier How long fuel lasts compared to a furnace, however many slots are smelting.
     */
    SpecialistFurnaceType(Material material, String titleKey, int size, int[] inputSlots, int fuelSlot, int[] outputSlots, int[] arrowSlots,
            String arrowTexture, int cookTicks, double fuelMultiplier) {
        this.material = material;
        this.titleKey = titleKey;
        this.size = size;
        this.inputSlots = inputSlots;
        this.fuelSlot = fuelSlot;
        this.outputSlots = outputSlots;
        this.arrowSlots = arrowSlots;
        this.arrowTexture = arrowTexture;
        this.cookTicks = cookTicks;
        this.fuelMultiplier = fuelMultiplier;
    }

    /**
     * Provides the type of furnace a block is.
     *
     * @param material The material of the block.
     * @return The type, or null if the block is not one of these furnaces.
     */
    public static SpecialistFurnaceType of(Material material) {
        for (SpecialistFurnaceType type : values()) {
            if (type.material == material) {
                return type;
            }
        }
        return null;
    }

    /**
     * Determines if a block is one of these furnaces.
     *
     * @param material The material of the block.
     * @return True if the block is a Blast Furnace or Smoker.
     */
    public static boolean isSpecialist(Material material) {
        return Objects.nonNull(of(material));
    }

    /**
     * Determines if a slot of the GUI is one items are smelted from.
     *
     * @param slot The slot.
     * @return True if the slot is an input slot.
     */
    public boolean isInput(int slot) {
        return IntStream.of(inputSlots).anyMatch(input -> input == slot);
    }

    /**
     * Determines if a slot of the GUI is one smelted items end up in.
     *
     * @param slot The slot.
     * @return True if the slot is an output slot.
     */
    public boolean isOutput(int slot) {
        return IntStream.of(outputSlots).anyMatch(output -> output == slot);
    }

    /**
     * Provides the slots on both sides of the fuel, which hold the flames that point it out.
     *
     * @return The slots.
     */
    public int[] getFlameSlots() {
        return new int[]{fuelSlot - 1, fuelSlot + 1};
    }

    /**
     * Provides the slots without items, arrows or flames.
     *
     * @return The slots, from left to right.
     */
    public int[] getPaneSlots() {
        return IntStream.range(0, size)
                .filter(slot -> !isInput(slot) && !isOutput(slot) && Math.abs(slot - fuelSlot) > 1)
                .filter(slot -> IntStream.of(arrowSlots).noneMatch(arrow -> arrow == slot)).toArray();
    }

    /**
     * Provides the slots that show the progress, which are the panes in the same row as the fuel.
     *
     * @return The slots, from left to right.
     */
    public int[] getProgressSlots() {
        return IntStream.of(getPaneSlots()).filter(slot -> slot / ROW_SIZE == fuelSlot / ROW_SIZE).toArray();
    }

    public Material getMaterial() {
        return material;
    }

    public String getTitleKey() {
        return titleKey;
    }

    public int getSize() {
        return size;
    }

    public int[] getInputSlots() {
        return inputSlots;
    }

    public int getFuelSlot() {
        return fuelSlot;
    }

    public int[] getOutputSlots() {
        return outputSlots;
    }

    public int[] getArrowSlots() {
        return arrowSlots;
    }

    public String getArrowTexture() {
        return arrowTexture;
    }

    public int getCookTicks() {
        return cookTicks;
    }

    public double getFuelMultiplier() {
        return fuelMultiplier;
    }

    /**
     * Stores the head textures of the arrows, as an enum cannot use its own constants while it is being created.
     */
    private static class Textures {

        private static final String ARROW_RIGHT = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMT"
                + "liZjMyOTJlMTI2YTEwNWI1NGViYTcxM2FhMWIxNTJkNTQxYTFkODkzODgyOWM1NjM2NGQxNzhlZDIyYmYifX19";
        private static final String ARROW_DOWN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNz"
                + "QzNzM0NmQ4YmRhNzhkNTI1ZDE5ZjU0MGE5NWU0ZTc5ZGFlZGE3OTVjYmM1YTEzMjU2MjM2MzEyY2YifX19";
    }
}
