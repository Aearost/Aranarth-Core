package com.aearost.aranarthcore.utils;

import com.projectkorra.projectkorra.ability.util.ComboManager;
import com.projectkorra.projectkorra.ability.util.ComboManager.AbilityInformation;
import com.projectkorra.projectkorra.ability.util.ComboManager.ComboAbilityInfo;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Provides ability aliases for bending combos, letting one ability stand in for another in every combo that uses it.
 */
public class ComboAliasUtils {

    /** Alias ability name - the ability name it counts as in combos. */
    private static final Map<String, String> ALIASES = Map.of("FrostBreath", "IceBreath");

    /** How many of the player's recent combo steps PK compares against, matching ComboManager.checkForValidCombo(). */
    private static final int RECENT_STEPS = 8;

    /**
     * Renames the player's recent combo steps that were made with an alias ability to the ability it stands in for.
     * PK matches combo steps by exact ability name, so this lets FrostBreath fill IceBreath's steps (such as in IceDrill).
     * <p>
     * PK records a step and checks for a combo in the same call, so an alias only counts from the step after it is
     * recorded. That covers every current use, as no combo ends with an ability that has an alias (IceBreath).
     *
     * @param player The player.
     */
    public static void applyAliases(Player player) {
        List<AbilityInformation> recentSteps = ComboManager.getRecentlyUsedAbilities(player, RECENT_STEPS);
        for (AbilityInformation step : recentSteps) {
            String target = ALIASES.get(step.getAbilityName());
            if (Objects.isNull(target) || isUsedInCombo(step.getAbilityName())) {
                continue;
            }

            // The returned list is a copy, but its entries are the ones PK keeps
            step.setAbilityName(target);
        }
    }

    /**
     * Checks whether any registered combo uses the ability itself, in which case aliasing it would break that combo.
     *
     * @param abilityName The ability name.
     * @return True if a registered combo has a step with this ability.
     */
    private static boolean isUsedInCombo(String abilityName) {
        for (ComboAbilityInfo combo : ComboManager.getComboAbilities().values()) {
            for (AbilityInformation step : combo.getAbilities()) {
                if (step.getAbilityName().equals(abilityName)) {
                    return true;
                }
            }
        }
        return false;
    }
}
