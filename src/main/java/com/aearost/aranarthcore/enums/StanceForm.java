package com.aearost.aranarthcore.enums;

/**
 * Represents a form of the Stance ability, in the order of the hotbar slots they are picked from.
 */
public enum StanceForm {
    ACROBAT("Acrobat", 0),
    WARRIOR("Warrior", 0),
    GUARDIAN("Guardian", 3),
    SHADOW("Shadow", 4),
    VIPER("Viper", 5),
    MONK("Monk", 6);

    private final String displayName;
    private final int requiredRank;

    StanceForm(String displayName, int requiredRank) {
        this.displayName = displayName;
        this.requiredRank = requiredRank;
    }

    /**
     * Provides the form picked from a hotbar slot.
     *
     * @param slot The hotbar slot, starting at 0.
     * @return The form, or null if the slot has none.
     */
    public static StanceForm fromSlot(int slot) {
        return slot >= 0 && slot < values().length ? values()[slot] : null;
    }

    /**
     * Provides the name that this form's own cooldown is tracked under.
     *
     * @return The cooldown name, such as {@code StanceMonk}.
     */
    public String getCooldownName() {
        return "Stance" + displayName;
    }

    /**
     * Provides the path of one of this form's values in abilities.yml.
     *
     * @param key The name of the value.
     * @return The path, such as {@code Stance.Monk.Cooldown}.
     */
    public String getConfigPath(String key) {
        return "Stance." + displayName + "." + key;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getRequiredRank() {
        return requiredRank;
    }
}
