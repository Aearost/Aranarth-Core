package com.aearost.aranarthcore.objects;

import java.util.Objects;
import java.util.UUID;

/**
 * Stores the state of a siege on a Dominion, started when another Dominion surrounds its land with claims.
 */
public class DominionSiege {

    private final UUID conquerorId;
    private final UUID outpostId;
    private final long startTimestamp;
    private final int startChunks;
    /** Kills of the attackers by the besieged during the current in-game week. */
    private int weekKills;
    /** Deaths of the besieged to the attackers during the current in-game week. */
    private int weekDeaths;
    /** Kills of the attackers by the besieged over the whole siege. */
    private int totalKills;
    private long conquerorLastSeen;
    private long defenderLastSeen;

    /**
     * Creates the siege state.
     *
     * @param conquerorId The ID of the besieging Dominion.
     * @param outpostId The ID of the besieged outpost, or null when the main land is besieged.
     * @param startTimestamp The epoch millisecond when the siege started.
     * @param startChunks The number of chunks the besieged land had when the siege started.
     */
    public DominionSiege(UUID conquerorId, UUID outpostId, long startTimestamp, int startChunks) {
        this.conquerorId = conquerorId;
        this.outpostId = outpostId;
        this.startTimestamp = startTimestamp;
        this.startChunks = startChunks;
        this.conquerorLastSeen = startTimestamp;
        this.defenderLastSeen = startTimestamp;
    }

    /**
     * Converts the siege to the string stored in the Dominion row.
     *
     * @return The serialized siege.
     */
    public String serialize() {
        return conquerorId + ";" + (Objects.nonNull(outpostId) ? outpostId.toString() : "") + ";" + startTimestamp + ";" + startChunks
                + ";" + weekKills + ";" + weekDeaths + ";" + totalKills + ";" + conquerorLastSeen + ";" + defenderLastSeen;
    }

    /**
     * Reads a siege from the string stored in the Dominion row.
     *
     * @param serialized The serialized siege.
     * @return The siege, or null if the string is empty or malformed.
     */
    public static DominionSiege parse(String serialized) {
        if (Objects.isNull(serialized) || serialized.isEmpty()) {
            return null;
        }

        String[] parts = serialized.split(";", -1);
        if (parts.length < 8) {
            return null;
        }

        try {
            UUID outpostId = parts[1].isEmpty() ? null : UUID.fromString(parts[1]);
            DominionSiege siege = new DominionSiege(UUID.fromString(parts[0]), outpostId, Long.parseLong(parts[2]), Integer.parseInt(parts[3]));
            siege.setWeekKills(Integer.parseInt(parts[4]));
            siege.setWeekDeaths(Integer.parseInt(parts[5]));
            siege.setTotalKills(Integer.parseInt(parts[6]));
            siege.setConquerorLastSeen(Long.parseLong(parts[7]));
            if (parts.length > 8) {
                siege.setDefenderLastSeen(Long.parseLong(parts[8]));
            }
            return siege;
        } catch (IllegalArgumentException ignored) {
            // A malformed siege is dropped rather than blocking the whole Dominion from loading
            return null;
        }
    }

    public UUID getConquerorId() {
        return conquerorId;
    }

    public UUID getOutpostId() {
        return outpostId;
    }

    public long getStartTimestamp() {
        return startTimestamp;
    }

    public int getStartChunks() {
        return startChunks;
    }

    public int getWeekKills() {
        return weekKills;
    }

    public void setWeekKills(int weekKills) {
        this.weekKills = weekKills;
    }

    public int getWeekDeaths() {
        return weekDeaths;
    }

    public void setWeekDeaths(int weekDeaths) {
        this.weekDeaths = weekDeaths;
    }

    public int getTotalKills() {
        return totalKills;
    }

    public void setTotalKills(int totalKills) {
        this.totalKills = totalKills;
    }

    public long getConquerorLastSeen() {
        return conquerorLastSeen;
    }

    public void setConquerorLastSeen(long conquerorLastSeen) {
        this.conquerorLastSeen = conquerorLastSeen;
    }

    public long getDefenderLastSeen() {
        return defenderLastSeen;
    }

    public void setDefenderLastSeen(long defenderLastSeen) {
        this.defenderLastSeen = defenderLastSeen;
    }
}
