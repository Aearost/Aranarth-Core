package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.enums.ShipState;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Stores everything about a player's ship that its save file keeps next to its blocks: who owns it, where it was
 * launched and parked, where it last sailed, and the locks and entities that came aboard. Every offset is relative to
 * the ship's pivot block in the top water layer, turned the way the ship faced when its blocks were saved.
 */
public class ShipRecord {

    private final UUID id;
    private final UUID owner;
    private final String worldName;
    private final int blockYaw;
    private final int blockCount;
    private final int[] helm;
    private final List<Spot> spots = new ArrayList<>();
    private final List<StoredLock> locks = new ArrayList<>();
    private final List<StoredEntity> entities = new ArrayList<>();
    private ShipState state;
    private int waterBlockY;
    private int fallbackX;
    private int fallbackZ;
    private int fallbackYaw;
    private double x;
    private double z;
    private float yaw;
    private int parkX;
    private int parkZ;
    private int parkYaw;
    private long parkedAt;

    /**
     * Creates the record of a ship that is being launched.
     *
     * @param id The ship's id, which names its save files.
     * @param owner The UUID of the ship's owner.
     * @param worldName The world the ship sails in.
     * @param waterBlockY The Y of the top water block the ship floats on.
     * @param launchX The X of the pivot block it was launched from.
     * @param launchZ The Z of the pivot block it was launched from.
     * @param blockYaw The way the bow faced when its blocks were saved, a multiple of 90.
     * @param blockCount How many blocks the ship is made of.
     * @param helm The offset of the helm's stair.
     */
    public ShipRecord(UUID id, UUID owner, String worldName, int waterBlockY, int launchX, int launchZ, int blockYaw, int blockCount, int[] helm) {
        this.id = id;
        this.owner = owner;
        this.worldName = worldName;
        this.waterBlockY = waterBlockY;
        this.blockYaw = blockYaw;
        this.blockCount = blockCount;
        this.helm = helm;
        this.state = ShipState.SAILING;
        setFallback(launchX, launchZ, blockYaw);
        this.x = launchX + 0.5;
        this.z = launchZ + 0.5;
        this.yaw = blockYaw;
    }

    /**
     * Writes the record into a YAML document.
     *
     * @return The YAML document.
     */
    public YamlConfiguration toYaml() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", id.toString());
        yaml.set("owner", owner.toString());
        yaml.set("world", worldName);
        yaml.set("state", state.name());
        yaml.set("water-y", waterBlockY);
        yaml.set("block-yaw", blockYaw);
        yaml.set("block-count", blockCount);
        yaml.set("helm", List.of(helm[0], helm[1], helm[2]));
        yaml.set("fallback.x", fallbackX);
        yaml.set("fallback.z", fallbackZ);
        yaml.set("fallback.yaw", fallbackYaw);
        yaml.set("pose.x", x);
        yaml.set("pose.z", z);
        yaml.set("pose.yaw", (double) yaw);
        yaml.set("park.x", parkX);
        yaml.set("park.z", parkZ);
        yaml.set("park.yaw", parkYaw);
        yaml.set("park.time", parkedAt);

        List<Map<String, Object>> spotList = new ArrayList<>();
        for (Spot spot : spots) {
            spotList.add(Map.of("x", spot.x(), "z", spot.z(), "yaw", spot.yaw(), "time", spot.time()));
        }
        yaml.set("spots", spotList);

        List<Map<String, Object>> lockList = new ArrayList<>();
        for (StoredLock lock : locks) {
            Map<String, Object> map = new HashMap<>();
            map.put("owner", lock.owner().toString());
            map.put("trusted", lock.trusted().stream().map(UUID::toString).toList());
            map.put("first", List.of(lock.first()[0], lock.first()[1], lock.first()[2]));
            if (Objects.nonNull(lock.second())) {
                map.put("second", List.of(lock.second()[0], lock.second()[1], lock.second()[2]));
            }
            lockList.add(map);
        }
        yaml.set("locks", lockList);

        List<Map<String, Object>> entityList = new ArrayList<>();
        for (StoredEntity entity : entities) {
            Map<String, Object> map = new HashMap<>();
            map.put("data", entity.data());
            map.put("x", entity.x());
            map.put("y", entity.y());
            map.put("z", entity.z());
            map.put("yaw", (double) entity.yaw());
            if (Objects.nonNull(entity.facing())) {
                map.put("facing", entity.facing());
            }
            entityList.add(map);
        }
        yaml.set("entities", entityList);
        return yaml;
    }

    /**
     * Reads a record from a YAML document.
     *
     * @param yaml The YAML document.
     * @return The record.
     */
    public static ShipRecord fromYaml(YamlConfiguration yaml) {
        int[] helm = toOffset(yaml.getList("helm"));
        ShipRecord record = new ShipRecord(UUID.fromString(yaml.getString("id")), UUID.fromString(yaml.getString("owner")), yaml.getString("world"),
                yaml.getInt("water-y"), yaml.getInt("fallback.x"), yaml.getInt("fallback.z"), yaml.getInt("block-yaw"), yaml.getInt("block-count"),
                Objects.nonNull(helm) ? helm : new int[3]);
        record.fallbackYaw = yaml.getInt("fallback.yaw");
        record.state = ShipState.valueOf(yaml.getString("state", ShipState.SAILING.name()));
        record.x = yaml.getDouble("pose.x");
        record.z = yaml.getDouble("pose.z");
        record.yaw = (float) yaml.getDouble("pose.yaw");
        record.parkX = yaml.getInt("park.x");
        record.parkZ = yaml.getInt("park.z");
        record.parkYaw = yaml.getInt("park.yaw");
        record.parkedAt = yaml.getLong("park.time");

        for (Map<?, ?> map : yaml.getMapList("spots")) {
            record.spots.add(new Spot(toInt(map.get("x")), toInt(map.get("z")), toInt(map.get("yaw")), ((Number) map.get("time")).longValue()));
        }
        for (Map<?, ?> map : yaml.getMapList("locks")) {
            List<UUID> trusted = new ArrayList<>();
            if (map.get("trusted") instanceof List<?> list) {
                for (Object uuid : list) {
                    trusted.add(UUID.fromString(String.valueOf(uuid)));
                }
            }
            record.locks.add(new StoredLock(UUID.fromString(String.valueOf(map.get("owner"))), trusted, toOffset(map.get("first")), toOffset(map.get("second"))));
        }
        for (Map<?, ?> map : yaml.getMapList("entities")) {
            Object facing = map.get("facing");
            record.entities.add(new StoredEntity(String.valueOf(map.get("data")), toDouble(map.get("x")), toDouble(map.get("y")), toDouble(map.get("z")),
                    (float) toDouble(map.get("yaw")), Objects.nonNull(facing) ? String.valueOf(facing) : null));
        }
        return record;
    }

    private static int toInt(Object value) {
        return ((Number) value).intValue();
    }

    private static double toDouble(Object value) {
        return ((Number) value).doubleValue();
    }

    private static int[] toOffset(Object value) {
        if (!(value instanceof List<?> list) || list.size() != 3) {
            return null;
        }
        return new int[]{toInt(list.get(0)), toInt(list.get(1)), toInt(list.get(2))};
    }

    /**
     * Provides whether the YAML document holds a ship record, so a damaged or empty file is skipped.
     *
     * @param yaml The YAML document.
     * @return True if the document holds a ship record.
     */
    public static boolean isRecord(ConfigurationSection yaml) {
        return yaml.isString("id") && yaml.isString("owner") && yaml.isString("world");
    }

    /**
     * Saves where the ship is sailing now, so a crash can park it close to where it was.
     *
     * @param x The X of the ship's center.
     * @param z The Z of the ship's center.
     * @param yaw The way the bow faces.
     */
    public void setPose(double x, double z, float yaw) {
        this.x = x;
        this.z = z;
        this.yaw = yaw;
    }

    /**
     * Marks the ship as parked at the given pivot block and turn.
     *
     * @param parkX The X of the pivot block.
     * @param parkZ The Z of the pivot block.
     * @param parkYaw The way the bow faces, a multiple of 90.
     * @param parkedAt When it was parked, in epoch milliseconds.
     */
    public void setParked(int parkX, int parkZ, int parkYaw, long parkedAt) {
        this.state = ShipState.PARKED;
        this.parkX = parkX;
        this.parkZ = parkZ;
        this.parkYaw = parkYaw;
        this.parkedAt = parkedAt;
    }

    /**
     * Sets the spot the ship parks at when it cannot park where it is: where it was launched or summoned, which it
     * filled itself just before.
     *
     * @param fallbackX The X of the pivot block.
     * @param fallbackZ The Z of the pivot block.
     * @param fallbackYaw The way the bow faces there, a multiple of 90.
     */
    public void setFallback(int fallbackX, int fallbackZ, int fallbackYaw) {
        this.fallbackX = fallbackX;
        this.fallbackZ = fallbackZ;
        this.fallbackYaw = fallbackYaw;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwner() {
        return owner;
    }

    public String getWorldName() {
        return worldName;
    }

    public int getWaterBlockY() {
        return waterBlockY;
    }

    public void setWaterBlockY(int waterBlockY) {
        this.waterBlockY = waterBlockY;
    }

    public int getBlockYaw() {
        return blockYaw;
    }

    public int getBlockCount() {
        return blockCount;
    }

    public int[] getHelm() {
        return helm;
    }

    public List<Spot> getSpots() {
        return spots;
    }

    public List<StoredLock> getLocks() {
        return locks;
    }

    public List<StoredEntity> getEntities() {
        return entities;
    }

    public ShipState getState() {
        return state;
    }

    public void setState(ShipState state) {
        this.state = state;
    }

    public int getFallbackX() {
        return fallbackX;
    }

    public int getFallbackZ() {
        return fallbackZ;
    }

    public int getFallbackYaw() {
        return fallbackYaw;
    }

    public double getX() {
        return x;
    }

    public double getZ() {
        return z;
    }

    public float getYaw() {
        return yaw;
    }

    public int getParkX() {
        return parkX;
    }

    public int getParkZ() {
        return parkZ;
    }

    public int getParkYaw() {
        return parkYaw;
    }

    public long getParkedAt() {
        return parkedAt;
    }

    /**
     * Represents a place the ship's blocks stood in the world not long ago. If a crash rolls the world back to before
     * the ship left it, the blocks are still there and must not be placed a second time.
     *
     * @param x The X of the pivot block.
     * @param z The Z of the pivot block.
     * @param yaw The way the bow faced there, a multiple of 90.
     * @param time When the ship left that place, in epoch milliseconds.
     */
    public record Spot(int x, int z, int yaw, long time) {
    }

    /**
     * Represents the lock of a container aboard the ship.
     *
     * @param owner The UUID of the lock's owner.
     * @param trusted The UUIDs of the players trusted with the lock.
     * @param first The offset of the container, or of the first half of a double chest.
     * @param second The offset of the second half of a double chest, or null.
     */
    public record StoredLock(UUID owner, List<UUID> trusted, int[] first, int[] second) {
    }

    /**
     * Represents an item frame, armor stand or painting aboard the ship.
     *
     * @param data The entity, as the server writes it in text form.
     * @param x The X offset of the entity, or of the block a hanging entity is in.
     * @param y The Y offset of the entity, or of the block a hanging entity is in.
     * @param z The Z offset of the entity, or of the block a hanging entity is in.
     * @param yaw The way the entity faces.
     * @param facing The block face a hanging entity hangs towards, or null for an armor stand.
     */
    public record StoredEntity(String data, double x, double y, double z, float yaw, String facing) {
    }
}
