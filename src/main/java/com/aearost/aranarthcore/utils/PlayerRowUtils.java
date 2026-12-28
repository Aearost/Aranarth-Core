package com.aearost.aranarthcore.utils;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Provides the checks that a player row must pass before it may replace the stored one.
 */
public class PlayerRowUtils {

    /** The number of fields in a player row. Must be raised whenever a field is added to the row. */
    public static final int FIELD_COUNT = 37;

    private static final int UUID_FIELD = 0;
    private static final int PERKS_FIELD = 17;
    private static final int PRONOUNS_FIELD = FIELD_COUNT - 1;
    private static final Set<Integer> INTEGER_FIELDS = Set.of(8, 10, 11, 12, 13, 16, 19, 20, 21, 26, 28, 30, 32);
    private static final Set<Integer> LONG_FIELDS = Set.of(18, 23, 31);
    private static final Set<Integer> DECIMAL_FIELDS = Set.of(9, 25, 27, 29, 34, 35);
    private static final Set<String> PRONOUNS = Set.of("M", "F", "N");

    /**
     * Finds the reason that a player row is not safe to store.
     *
     * @param uuid The UUID of the player that the row must belong to.
     * @param row The row.
     * @return The problem with the row, or null if it is safe to store.
     */
    public static String findProblem(UUID uuid, String row) {
        if (Objects.isNull(row) || row.isEmpty()) {
            return "the row is empty";
        }
        if (row.contains("\n") || row.contains("\r")) {
            return "the row contains a line break";
        }

        String[] fields = row.split("\\|", -1);
        if (fields.length != FIELD_COUNT) {
            return "the row has " + fields.length + " fields instead of " + FIELD_COUNT;
        }
        if (!fields[UUID_FIELD].equals(uuid.toString())) {
            return "the row belongs to " + fields[UUID_FIELD];
        }
        if (!PRONOUNS.contains(fields[PRONOUNS_FIELD])) {
            return "field " + PRONOUNS_FIELD + " is not a pronoun";
        }

        for (int field = 0; field < fields.length; field++) {
            if (!isValidNumber(field, fields[field])) {
                return "field " + field + " is not a valid number";
            }
        }
        return null;
    }

    private static boolean isValidNumber(int field, String value) {
        try {
            if (INTEGER_FIELDS.contains(field)) {
                Integer.parseInt(value);
            } else if (LONG_FIELDS.contains(field)) {
                Long.parseLong(value);
            } else if (DECIMAL_FIELDS.contains(field)) {
                return Double.isFinite(Double.parseDouble(value));
            } else if (field == PERKS_FIELD) {
                for (String perk : value.split("\\*", -1)) {
                    Integer.parseInt(perk);
                }
            }
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
