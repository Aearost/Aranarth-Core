package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.RelicDestroyCause;
import com.aearost.aranarthcore.enums.RelicStatus;
import com.aearost.aranarthcore.enums.RelicType;
import com.google.gson.JsonObject;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents one relic instance on the network: its owner, who last held it, its ownership lock and whether it was destroyed.
 */
public class Relic {

    private final UUID id;
    private final RelicType type;
    private final UUID firstOwnerUuid;
    private final long obtainedAt;
    private UUID ownerUuid;
    /** When the current owner became the owner (epoch ms), the claim time until the relic changes hands. */
    private long ownedSince;
    /** When the ownership lock ends (epoch ms). Nobody can become the owner before then. */
    private long lockUntil;
    /** The last player whose inventory held the relic, or null if nobody has held it yet. */
    private UUID holderUuid;
    /** The server the holder was on when they last held the relic. */
    private String holderServer;
    private RelicStatus status;
    private RelicDestroyCause destroyedCause;
    private long destroyedAt;
    /** The name the item was given in an anvil, as Adventure JSON, or null if it keeps the relic's name. */
    private String customName;
    /** The item's enchantments as {@code key:level} pairs joined by commas, or null if it has none. */
    private String enchantments;

    /**
     * Creates a relic instance.
     *
     * @param id The instance id, also stored on the item.
     * @param type The relic type.
     * @param ownerUuid The current owner.
     * @param firstOwnerUuid The player who unlocked and claimed it.
     * @param obtainedAt When it was claimed (epoch ms).
     */
    public Relic(UUID id, RelicType type, UUID ownerUuid, UUID firstOwnerUuid, long obtainedAt) {
        this.id = id;
        this.type = type;
        this.ownerUuid = ownerUuid;
        this.firstOwnerUuid = firstOwnerUuid;
        this.obtainedAt = obtainedAt;
        this.ownedSince = obtainedAt;
        this.status = RelicStatus.STORED;
    }

    /**
     * Determines if the ownership lock is still running.
     *
     * @return True if nobody can become the owner yet.
     */
    public boolean isLocked() {
        return lockUntil > System.currentTimeMillis();
    }

    public boolean isDestroyed() {
        return status == RelicStatus.DESTROYED;
    }

    /**
     * Serializes the relic for a network update.
     *
     * @return The relic as JSON.
     */
    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("id", id.toString());
        json.addProperty("type", type.getId());
        json.addProperty("owner", ownerUuid.toString());
        json.addProperty("firstOwner", firstOwnerUuid.toString());
        json.addProperty("obtainedAt", obtainedAt);
        json.addProperty("lockUntil", lockUntil);
        json.addProperty("ownedSince", ownedSince);
        if (Objects.nonNull(holderUuid)) {
            json.addProperty("holder", holderUuid.toString());
        }
        if (Objects.nonNull(holderServer)) {
            json.addProperty("holderServer", holderServer);
        }
        json.addProperty("status", status.getId());
        if (Objects.nonNull(destroyedCause)) {
            json.addProperty("destroyedCause", destroyedCause.getId());
        }
        json.addProperty("destroyedAt", destroyedAt);
        if (Objects.nonNull(customName)) {
            json.addProperty("customName", customName);
        }
        if (Objects.nonNull(enchantments)) {
            json.addProperty("enchantments", enchantments);
        }
        return json;
    }

    /**
     * Deserializes a relic sent in a network update.
     *
     * @param json The relic as JSON.
     * @return The relic, or null if its type is unknown.
     */
    public static Relic fromJson(JsonObject json) {
        RelicType type = RelicType.fromId(json.get("type").getAsString());
        if (Objects.isNull(type)) {
            return null;
        }

        Relic relic = new Relic(UUID.fromString(json.get("id").getAsString()), type, UUID.fromString(json.get("owner").getAsString()),
                UUID.fromString(json.get("firstOwner").getAsString()), json.get("obtainedAt").getAsLong());
        relic.setLockUntil(json.get("lockUntil").getAsLong());
        if (json.has("ownedSince")) {
            relic.setOwnedSince(json.get("ownedSince").getAsLong());
        }
        if (json.has("holder")) {
            relic.setHolderUuid(UUID.fromString(json.get("holder").getAsString()));
        }
        if (json.has("holderServer")) {
            relic.setHolderServer(json.get("holderServer").getAsString());
        }
        relic.setStatus(RelicStatus.fromId(json.get("status").getAsString()));
        if (json.has("destroyedCause")) {
            relic.setDestroyedCause(RelicDestroyCause.fromId(json.get("destroyedCause").getAsString()));
        }
        relic.setDestroyedAt(json.get("destroyedAt").getAsLong());
        if (json.has("customName")) {
            relic.setCustomName(json.get("customName").getAsString());
        }
        if (json.has("enchantments")) {
            relic.setEnchantments(json.get("enchantments").getAsString());
        }
        return relic;
    }

    public UUID getId() {
        return id;
    }

    public RelicType getType() {
        return type;
    }

    public UUID getFirstOwnerUuid() {
        return firstOwnerUuid;
    }

    public long getObtainedAt() {
        return obtainedAt;
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public void setOwnerUuid(UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public long getOwnedSince() {
        return ownedSince;
    }

    public void setOwnedSince(long ownedSince) {
        this.ownedSince = ownedSince;
    }

    public long getLockUntil() {
        return lockUntil;
    }

    public void setLockUntil(long lockUntil) {
        this.lockUntil = lockUntil;
    }

    public UUID getHolderUuid() {
        return holderUuid;
    }

    public void setHolderUuid(UUID holderUuid) {
        this.holderUuid = holderUuid;
    }

    public String getHolderServer() {
        return holderServer;
    }

    public void setHolderServer(String holderServer) {
        this.holderServer = holderServer;
    }

    public RelicStatus getStatus() {
        return status;
    }

    public void setStatus(RelicStatus status) {
        this.status = status;
    }

    public RelicDestroyCause getDestroyedCause() {
        return destroyedCause;
    }

    public void setDestroyedCause(RelicDestroyCause destroyedCause) {
        this.destroyedCause = destroyedCause;
    }

    public long getDestroyedAt() {
        return destroyedAt;
    }

    public void setDestroyedAt(long destroyedAt) {
        this.destroyedAt = destroyedAt;
    }

    public String getCustomName() {
        return customName;
    }

    public void setCustomName(String customName) {
        this.customName = customName;
    }

    public String getEnchantments() {
        return enchantments;
    }

    public void setEnchantments(String enchantments) {
        this.enchantments = enchantments;
    }
}
