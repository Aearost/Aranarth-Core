package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.gmail.nossr50.datatypes.player.McMMOPlayer;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import com.gmail.nossr50.util.skills.SkillTools;
import org.bukkit.command.CommandSender;

import java.text.NumberFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * Provides the rules of the progression ranks, from Peasant to Emperor: rankup costs, mcMMO requirements and the
 * mcMMO rankup categories.
 */
public class RankUtils {

    /** The highest progression rank (Emperor). */
    public static final int MAX_RANK = 8;
    /** The skills of the three mcMMO rankup categories, in the order Gathering, Combat, Miscellaneous. */
    private static final PrimarySkillType[][] MCMMO_CATEGORIES = {
            {PrimarySkillType.EXCAVATION, PrimarySkillType.FISHING, PrimarySkillType.HERBALISM,
                    PrimarySkillType.MINING, PrimarySkillType.WOODCUTTING},
            {PrimarySkillType.ARCHERY, PrimarySkillType.AXES, PrimarySkillType.CROSSBOWS, PrimarySkillType.MACES,
                    PrimarySkillType.SWORDS, PrimarySkillType.SPEARS, PrimarySkillType.TAMING,
                    PrimarySkillType.TRIDENTS, PrimarySkillType.UNARMED},
            {PrimarySkillType.ACROBATICS, PrimarySkillType.ALCHEMY, PrimarySkillType.REPAIR,
                    PrimarySkillType.SALVAGE, PrimarySkillType.SMELTING}
    };

    /**
     * Provides the cost of ranking up from the given rank, read from {@code economy.rankup-costs} in the config.
     *
     * @param rank The current rank, where 0 is Peasant.
     * @return The cost of reaching the next rank, or -1 if there is no next rank or its cost is invalid.
     */
    public static double getRankupCost(int rank) {
        List<Double> rankupCosts = AranarthCore.getInstance().getConfig().getDoubleList("economy.rankup-costs");
        if (rank < 0 || rank >= MAX_RANK || rank >= rankupCosts.size()) {
            return -1;
        }

        // Index 0 of the config is the cost to go from rank 0 to rank 1
        double cost = rankupCosts.get(rank);
        if (!Double.isFinite(cost) || cost < 0) {
            return -1;
        }
        return cost;
    }

    /**
     * Provides the display cost of reaching each rank, read from {@code economy.rankup-costs} in the config.
     *
     * @param recipient The player or console the labels are shown to, used for the free label's language.
     * @return The cost labels indexed by rank, where index 0 is Peasant (free) and the last index is Emperor.
     */
    public static String[] getRankupCostLabels(CommandSender recipient) {
        List<Double> configCosts = AranarthCore.getInstance().getConfig().getDoubleList("economy.rankup-costs");
        NumberFormat numberFormat = NumberFormat.getNumberInstance();
        String[] rankupCosts = new String[configCosts.size() + 1];
        rankupCosts[0] = Lang.getFor(recipient, "rank.cost_free");
        for (int i = 0; i < configCosts.size(); i++) {
            rankupCosts[i + 1] = "$" + numberFormat.format(configCosts.get(i).longValue());
        }
        return rankupCosts;
    }

    /**
     * Determines if the player has the overall mcMMO power level needed to rank up from the given rank.
     *
     * @param mcMMOPlayer The player's mcMMO data.
     * @param rank The player's current rank.
     * @return True if the player's power level meets {@code mcmmo.total-level-requirements}.
     */
    public static boolean hasRequiredPowerLevel(McMMOPlayer mcMMOPlayer, int rank) {
        return mcMMOPlayer.getPowerLevel() >= getRequirement("mcmmo.total-level-requirements", rank);
    }

    /**
     * Determines if each of the three mcMMO categories (Gathering, Combat, Miscellaneous) independently has the
     * levels needed to rank up from the given rank.
     *
     * @param mcMMOPlayer The player's mcMMO data.
     * @param rank The player's current rank.
     * @return True if every category meets {@code mcmmo.per-category-requirements}.
     */
    public static boolean hasRequiredCategoryLevels(McMMOPlayer mcMMOPlayer, int rank) {
        int minimum = getRequirement("mcmmo.per-category-requirements", rank);
        if (minimum == 0) {
            return true;
        }

        for (int categoryTotal : getMcmmoCategoryTotals(mcMMOPlayer::getSkillLevel)) {
            if (categoryTotal < minimum) {
                return false;
            }
        }
        return true;
    }

    /**
     * Reads an mcMMO requirement for the given rank, where ranks past the end of the list use its last entry.
     *
     * @param path The config path of the requirement list.
     * @param rank The player's current rank.
     * @return The required level.
     */
    private static int getRequirement(String path, int rank) {
        List<Integer> requirements = AranarthCore.getInstance().getConfig().getIntegerList(path);
        if (requirements.isEmpty()) {
            return 0;
        }
        return rank < requirements.size() ? requirements.get(rank) : requirements.getLast();
    }

    /**
     * Provides the sum of mcMMO levels in each of the three rankup categories (Gathering, Combat, Miscellaneous).
     *
     * @param levelOf Provides the level of the given skill, including child skills.
     * @return The totals in the order Gathering, Combat, Miscellaneous.
     */
    public static int[] getMcmmoCategoryTotals(ToIntFunction<PrimarySkillType> levelOf) {
        int[] totals = new int[MCMMO_CATEGORIES.length];
        for (int i = 0; i < MCMMO_CATEGORIES.length; i++) {
            for (PrimarySkillType skill : MCMMO_CATEGORIES[i]) {
                totals[i] += levelOf.applyAsInt(skill);
            }
        }
        return totals;
    }

    /**
     * Provides every non-child skill that counts towards one of the mcMMO rankup categories.
     *
     * @return The non-child skills of all three categories, without duplicates.
     */
    public static Set<PrimarySkillType> getMcmmoCategoryParentSkills() {
        Set<PrimarySkillType> skills = new LinkedHashSet<>();
        for (PrimarySkillType[] category : MCMMO_CATEGORIES) {
            for (PrimarySkillType skill : category) {
                if (!SkillTools.isChildSkill(skill)) {
                    skills.add(skill);
                }
            }
        }
        return skills;
    }
}
