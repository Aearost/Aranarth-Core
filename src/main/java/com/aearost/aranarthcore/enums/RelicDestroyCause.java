package com.aearost.aranarthcore.enums;

import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

import java.util.Objects;

/**
 * Represents how a relic was destroyed, which decides the message players see and what /relic shows.
 */
public enum RelicDestroyCause {

    LAVA("lava"),
    FIRE("fire"),
    CACTUS("cactus"),
    VOID("void"),
    EXPLOSION("explosion"),
    DESPAWN("despawn"),
    BROKEN("broken"),
    ADMIN("admin"),
    OTHER("other");

    /** Stored in the database, so it must never change. */
    private final String id;

    RelicDestroyCause(String id) {
        this.id = id;
    }

    /**
     * Provides the cause with the given persisted id.
     *
     * @param id The persisted id.
     * @return The cause, or null if the id is null or unknown.
     */
    public static RelicDestroyCause fromId(String id) {
        if (Objects.isNull(id)) {
            return null;
        }
        for (RelicDestroyCause cause : values()) {
            if (cause.id.equalsIgnoreCase(id)) {
                return cause;
            }
        }
        return null;
    }

    /**
     * Provides the cause matching the damage that destroyed a dropped relic.
     *
     * @param damageCause The damage cause, or null if it is unknown.
     * @return The matching cause, {@link #OTHER} if none matches.
     */
    public static RelicDestroyCause fromDamageCause(DamageCause damageCause) {
        if (Objects.isNull(damageCause)) {
            return OTHER;
        }
        return switch (damageCause) {
            case LAVA -> LAVA;
            case FIRE, FIRE_TICK, CAMPFIRE, HOT_FLOOR, LIGHTNING -> FIRE;
            case CONTACT -> CACTUS;
            case VOID -> VOID;
            case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> EXPLOSION;
            default -> OTHER;
        };
    }

    /**
     * Provides the lang key of the broadcast sent when a relic is destroyed this way.
     *
     * @return The lang key.
     */
    public String getMessageKey() {
        return "relic.destroyed_" + id;
    }

    /**
     * Provides the lang key of the short cause shown in /relic.
     *
     * @return The lang key.
     */
    public String getCauseKey() {
        return "relic.cause_" + id;
    }

    public String getId() {
        return id;
    }
}
