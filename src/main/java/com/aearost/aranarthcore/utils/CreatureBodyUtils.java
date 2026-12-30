package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.objects.CreatureBody;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAttack;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Keeps track of the creatures that wear a {@link CreatureBody} and moves them every tick.
 */
public class CreatureBodyUtils {

    private static final int MAX_BODIES_PER_CHUNK = 6;
    private static final int MAX_BODIES_PER_WORLD = 60;

    /** Mob UUID - its body. Read by the network threads too. */
    private static final Map<UUID, CreatureBody> bodies = new ConcurrentHashMap<>();
    private static BukkitTask tickTask;
    private static PassengerPacketListener packetListener;

    /**
     * Starts moving the bodies. The mounts have to be started first, so that a body follows its rider in the same tick.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        packetListener = new PassengerPacketListener();
        PacketEvents.getAPI().getEventManager().registerListener(packetListener);
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, CreatureBodyUtils::tick, 1L, 1L);
    }

    /**
     * Removes every body, used when the plugin is disabled.
     */
    public static void disable() {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
            tickTask = null;
        }
        if (Objects.nonNull(packetListener)) {
            PacketEvents.getAPI().getEventManager().unregisterListener(packetListener);
            packetListener = null;
        }
        for (CreatureBody body : bodies.values()) {
            body.remove();
        }
        bodies.clear();
    }

    /**
     * Gives a mob its body.
     *
     * @param body The body.
     */
    public static void attach(CreatureBody body) {
        CreatureBody previous = bodies.put(body.getMob().getUniqueId(), body);
        if (Objects.nonNull(previous)) {
            previous.remove();
        }
    }

    /**
     * Gives a wild creature its body if it has none yet and there are not too many around.
     *
     * @param mob The mob.
     * @param bodyCreator Creates the body of the mob.
     * @return True if the mob wears a body.
     */
    public static boolean attachIfRoom(LivingEntity mob, Function<LivingEntity, CreatureBody> bodyCreator) {
        if (Objects.nonNull(getBody(mob))) {
            return true;
        }
        if (!hasRoom(mob.getLocation())) {
            return false;
        }
        attach(bodyCreator.apply(mob));
        return true;
    }

    /**
     * Takes the body of a mob away, used when it needs another one.
     *
     * @param mob The mob.
     */
    public static void detach(Entity mob) {
        CreatureBody body = bodies.remove(mob.getUniqueId());
        if (Objects.nonNull(body)) {
            body.remove();
        }
    }

    /**
     * Checks whether another wild creature may wear a body, as every one of them costs the players around it frames.
     *
     * @param location The location of the creature.
     * @return True if neither the chunk nor the world has too many bodies.
     */
    public static boolean hasRoom(Location location) {
        double chunkCount = 0;
        double worldCount = 0;
        for (CreatureBody body : bodies.values()) {
            Location other = body.getMob().getLocation();
            if (!location.getWorld().equals(other.getWorld())) {
                continue;
            }
            worldCount += body.getRoomShare();
            if (location.getBlockX() >> 4 == other.getBlockX() >> 4 && location.getBlockZ() >> 4 == other.getBlockZ() >> 4) {
                chunkCount += body.getRoomShare();
            }
        }
        return chunkCount < MAX_BODIES_PER_CHUNK && worldCount < MAX_BODIES_PER_WORLD;
    }

    /**
     * Provides the body that a mob wears.
     *
     * @param mob The mob.
     * @return The body, or null if the mob has none.
     */
    public static CreatureBody getBody(Entity mob) {
        return bodies.get(mob.getUniqueId());
    }

    /**
     * Takes a body off the screen of a player who goes out of its mob's sight, as their client only removes the mob.
     *
     * @param viewer The player who no longer sees the entity.
     * @param entity The entity that went out of sight.
     */
    public static void handleUntrack(Player viewer, Entity entity) {
        CreatureBody body = getBody(entity);
        if (Objects.nonNull(body)) {
            body.hideFrom(viewer);
        }
    }

    private static void tick() {
        for (Map.Entry<UUID, CreatureBody> entry : bodies.entrySet()) {
            CreatureBody body = entry.getValue();
            if (body.getMob().isValid() || isDying(body.getMob())) {
                body.tick();
                continue;
            }

            body.remove();
            bodies.remove(entry.getKey());
            // A mob that goes to another world is replaced by a copy of itself
            if (Bukkit.getEntity(entry.getKey()) instanceof LivingEntity copy && copy.isValid()) {
                attach(body.createFor(copy));
            }
        }
    }

    /**
     * Checks whether a mob was killed but is still falling over, during which it keeps its body.
     */
    private static boolean isDying(LivingEntity mob) {
        // A mob that was removed or went to another world still has its health
        return mob.isDead() && mob.getHealth() <= 0 && Objects.nonNull(Bukkit.getEntity(mob.getUniqueId()));
    }

    /**
     * Adds the pieces of a body to every list of its mob's passengers that is sent to someone who sees it, as the body
     * would fall off whenever somebody gets on or off otherwise. Also passes clicks on a minimap marker on to its mob.
     */
    private static class PassengerPacketListener extends PacketListenerAbstract {

        /**
         * Handles a list of passengers that is on its way to a player.
         *
         * @param e The event.
         */
        @Override
        public void onPacketSend(PacketSendEvent e) {
            if (e.getPacketType() != PacketType.Play.Server.SET_PASSENGERS || bodies.isEmpty() || Objects.isNull(e.getUser().getUUID())) {
                return;
            }

            WrapperPlayServerSetPassengers packet = new WrapperPlayServerSetPassengers(e);
            for (CreatureBody body : bodies.values()) {
                int[] passengers = body.extendPassengers(e.getUser().getUUID(), packet.getEntityId(), packet.getPassengers());
                if (Objects.nonNull(passengers)) {
                    packet.setPassengers(passengers);
                    e.markForReEncode(true);
                    return;
                }
            }
        }

        /**
         * Handles a player clicking an entity.
         *
         * @param e The event.
         */
        @Override
        public void onPacketReceive(PacketReceiveEvent e) {
            if (bodies.isEmpty() || Objects.isNull(e.getUser().getUUID())) {
                return;
            }

            if (e.getPacketType() == PacketType.Play.Client.ATTACK) {
                WrapperPlayClientAttack packet = new WrapperPlayClientAttack(e);
                LivingEntity mob = findMobOfMarker(e.getUser().getUUID(), packet.getEntityId());
                if (Objects.nonNull(mob)) {
                    packet.setEntityId(mob.getEntityId());
                    e.markForReEncode(true);
                }
            } else if (e.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
                WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(e);
                LivingEntity mob = findMobOfMarker(e.getUser().getUUID(), packet.getEntityId());
                if (Objects.nonNull(mob)) {
                    packet.setEntityId(mob.getEntityId());
                    e.markForReEncode(true);
                }
            }
        }

        private static LivingEntity findMobOfMarker(UUID viewerUuid, int entityId) {
            for (CreatureBody body : bodies.values()) {
                if (body.isMarker(viewerUuid, entityId)) {
                    return body.getMob();
                }
            }
            return null;
        }
    }
}
