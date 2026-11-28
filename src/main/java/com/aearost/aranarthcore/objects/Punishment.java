package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.ChatUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;

/**
 * Handles all necessary functionality relating to a dominion on Aranarth.
 */
public class Punishment {

    private UUID uuid;
    private LocalDateTime date;
    private String type;
    private String reason;
    private UUID appliedBy;
    private final String category;

    public Punishment(UUID uuid, LocalDateTime date, String type, String reason, UUID appliedBy) {
        this(uuid, date, type, reason, appliedBy, null);
    }

    public Punishment(UUID uuid, LocalDateTime date, String type, String reason, UUID appliedBy, String category) {
        this.uuid = uuid;
        this.date = date;
        this.type = type;
        reason = ChatUtils.removeSpecialCharacters(reason);
        this.reason = reason;
        this.appliedBy = appliedBy;
        this.category = Objects.isNull(category) || category.isEmpty() ? null : category;
    }

    /**
     * Provides the key of the offence category the punishment was issued under.
     */
    public String getCategory() {
        return category;
    }

    /**
     * Provides the date of the punishment in epoch milliseconds, which identifies it across both servers.
     */
    public long getDateMillis() {
        return date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /**
     * Provides the punished player's UUID.
     *
     * @return the punished player's UUID.
     */
    public UUID getUuid() {
        return uuid;
    }

    /**
     * Updates the punished player's UUID.
     *
     * @param uuid The punished player's UUID.
     */
    public void setUuid(UUID uuid) {
        this.uuid = uuid;
    }

    /**
     * Provides the date of the punishment.
     */
    public LocalDateTime getDate() {
        return date;
    }

    /**
     * Updates the date of the punishment.
     *
     * @param date The date of the punishment.
     */
    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    /**
     * Provides the type of the punishment.
     */
    public String getType() {
        return type;
    }

    /**
     * Updates the type of the punishment.
     *
     * @param type The type of the punishment.
     */
    public void setType(String type) {
        this.type = type.toUpperCase();
    }

    /**
     * Provides the reason of the punishment.
     *
     * @return The reason of the punishment.
     */
    public String getReason() {
        return reason;
    }

    /**
     * Updates the reason of the punishment.
     *
     * @param reason The reason of the punishment.
     */
    public void setReason(String reason) {
        this.reason = reason;
    }

    /**
     * Provides the UUID of the council member that applied the punishment.
     */
    public UUID getAppliedBy() {
        return appliedBy;
    }

    /**
     * Updates the UUID of the council member that applied the punishment.
     *
     * @param appliedBy The UUID of the council member that applied the punishment.
     */
    public void setAppliedBy(UUID appliedBy) {
        this.appliedBy = appliedBy;
    }
}
