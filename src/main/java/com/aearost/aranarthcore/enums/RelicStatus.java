package com.aearost.aranarthcore.enums;

/**
 * Represents where a relic instance currently is, as stored in the database.
 */
public enum RelicStatus {

    HELD("held"),
    STORED("stored"),
    DROPPED("dropped"),
    DESTROYED("destroyed");

    /** Stored in the database, so it must never change. */
    private final String id;

    RelicStatus(String id) {
        this.id = id;
    }

    /**
     * Provides the status with the given persisted id.
     *
     * @param id The persisted id.
     * @return The status, defaulting to {@link #STORED} for an unknown id.
     */
    public static RelicStatus fromId(String id) {
        for (RelicStatus status : values()) {
            if (status.id.equalsIgnoreCase(id)) {
                return status;
            }
        }
        return STORED;
    }

    public String getId() {
        return id;
    }
}
