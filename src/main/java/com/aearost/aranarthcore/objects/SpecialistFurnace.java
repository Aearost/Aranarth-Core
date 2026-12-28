package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.SpecialistFurnaceType;
import com.aearost.aranarthcore.gui.GuiHolder;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * Represents a Blast Furnace or Smoker that is in use. Its inventory is the GUI itself, shared by everyone looking at it.
 */
public class SpecialistFurnace {

    private final Block block;
    private final SpecialistFurnaceType type;
    private final Inventory inventory;
    /** What each input slot was last smelting, which tells when its recipe has to be looked up again. */
    private final ItemStack[] smelting;
    /** The recipe of what each input slot is smelting, which only changes along with the item. */
    private final CookingRecipe<?>[] recipes;
    /** How many of each item the outputs held when last checked, which tells how many a player took since. */
    private final Map<Material, Integer> knownOutputs = new EnumMap<>(Material.class);
    /** How long the burning piece of fuel still lasts, which every input slot shares. */
    private int burnTicks;
    /** How many ticks the current batch has been smelting, which every input slot shares. */
    private int progress;
    private float experience;
    private UUID lastUser;
    private boolean unsaved;

    /**
     * Creates the empty state of a furnace.
     *
     * @param block The furnace.
     * @param type The type of furnace.
     */
    public SpecialistFurnace(Block block, SpecialistFurnaceType type) {
        this.block = block;
        this.type = type;
        // Minecraft's own name of the block, which every viewer sees in their own language
        this.inventory = GuiHolder.create(type.getSize(), Component.translatable(type.getTitleKey()), this);
        this.smelting = new ItemStack[type.getInputSlots().length];
        this.recipes = new CookingRecipe<?>[type.getInputSlots().length];
    }

    public Block getBlock() {
        return block;
    }

    public SpecialistFurnaceType getType() {
        return type;
    }

    public Inventory getInventory() {
        return inventory;
    }

    public ItemStack[] getSmelting() {
        return smelting;
    }

    public CookingRecipe<?>[] getRecipes() {
        return recipes;
    }

    public Map<Material, Integer> getKnownOutputs() {
        return knownOutputs;
    }

    public int getBurnTicks() {
        return burnTicks;
    }

    public void setBurnTicks(int burnTicks) {
        this.burnTicks = burnTicks;
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
    }

    public float getExperience() {
        return experience;
    }

    public void setExperience(float experience) {
        this.experience = experience;
    }

    public UUID getLastUser() {
        return lastUser;
    }

    public void setLastUser(UUID lastUser) {
        this.lastUser = lastUser;
    }

    public boolean isUnsaved() {
        return unsaved;
    }

    public void setUnsaved(boolean unsaved) {
        this.unsaved = unsaved;
    }
}
