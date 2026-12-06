package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.RelicType;
import com.google.gson.JsonObject;

import java.util.Objects;
import java.util.UUID;

/**
 * Stores one player's unlock mission progress for one relic type, and whether the unlocked relic was claimed.
 */
public class RelicProgress {

    private final UUID uuid;
    private final RelicType type;
    private double progress;
    /** When the mission was completed (epoch ms), 0 while it is not. */
    private long unlockedAt;
    /** When the unlocked relic was taken from /claim (epoch ms), 0 while it is still waiting there. */
    private long claimedAt;

    /**
     * Creates the progress of a player towards a relic.
     *
     * @param uuid The player's UUID.
     * @param type The relic type.
     */
    public RelicProgress(UUID uuid, RelicType type) {
        this.uuid = uuid;
        this.type = type;
    }

    public boolean isUnlocked() {
        return unlockedAt > 0;
    }

    public boolean isClaimed() {
        return claimedAt > 0;
    }

    /**
     * Serializes the progress for a network update.
     *
     * @return The progress as JSON.
     */
    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("uuid", uuid.toString());
        json.addProperty("type", type.getId());
        json.addProperty("progress", progress);
        json.addProperty("unlockedAt", unlockedAt);
        json.addProperty("claimedAt", claimedAt);
        return json;
    }

    /**
     * Deserializes progress sent in a network update.
     *
     * @param json The progress as JSON.
     * @return The progress, or null if its relic type is unknown.
     */
    public static RelicProgress fromJson(JsonObject json) {
        RelicType type = RelicType.fromId(json.get("type").getAsString());
        if (Objects.isNull(type)) {
            return null;
        }

        RelicProgress relicProgress = new RelicProgress(UUID.fromString(json.get("uuid").getAsString()), type);
        relicProgress.setProgress(json.get("progress").getAsDouble());
        relicProgress.setUnlockedAt(json.get("unlockedAt").getAsLong());
        relicProgress.setClaimedAt(json.get("claimedAt").getAsLong());
        return relicProgress;
    }

    public UUID getUuid() {
        return uuid;
    }

    public RelicType getType() {
        return type;
    }

    public double getProgress() {
        return progress;
    }

    public void setProgress(double progress) {
        this.progress = progress;
    }

    public long getUnlockedAt() {
        return unlockedAt;
    }

    public void setUnlockedAt(long unlockedAt) {
        this.unlockedAt = unlockedAt;
    }

    public long getClaimedAt() {
        return claimedAt;
    }

    public void setClaimedAt(long claimedAt) {
        this.claimedAt = claimedAt;
    }
}
