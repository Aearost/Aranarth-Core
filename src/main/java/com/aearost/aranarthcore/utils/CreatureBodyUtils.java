package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.objects.CreatureBody;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.netty.buffer.ByteBufHelper;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAttack;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateAttributes;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ThrowableProjectile;
import org.bukkit.entity.Trident;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Keeps track of the creatures that wear a {@link CreatureBody} and moves them every tick.
 */
public class CreatureBodyUtils {

    private static final int MAX_BODIES_PER_CHUNK = 6;
    private static final int MAX_BODIES_PER_WORLD = 60;
    /** The most monsters with a body in a world in a regular month, and the least and most that months and events make of it. */
    private static final int REGULAR_MONSTERS_PER_WORLD = 20;
    private static final int MIN_MONSTERS_PER_WORLD = 10;
    private static final int MAX_MONSTERS_PER_WORLD = 40;
    /** The last metadata index that every mob has, after which come those of its own type. */
    private static final int LAST_MOB_DATA_INDEX = 15;

    /** The blocks around a creature in which projectiles are looked for, which is a little more than the fastest arrow flies in a tick. */
    private static final double PROJECTILE_SEARCH_RADIUS = 7;
    private static final double PROJECTILE_SIZE = 0.3;
    /** Ticks a mob that teleported stays off the screens. */
    private static final long JUMP_TICKS = 2;

    /** Mob UUID - its body. Read by the network threads too. */
    private static final Map<UUID, CreatureBody> bodies = new ConcurrentHashMap<>();
    /** Entity ID of a mob that clients see as another one - the mob they see. Read by the network threads too. */
    private static final Map<Integer, CreatureBody.StandIn> standIns = new ConcurrentHashMap<>();
    /** The entity IDs of the mobs whose equipment clients do not see. Read by the network threads too. */
    private static final Set<Integer> bareMobs = ConcurrentHashMap.newKeySet();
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
        standIns.clear();
        bareMobs.clear();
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
        if (Objects.nonNull(body.getStandIn())) {
            showStandIn(body);
        }
        if (body.hidesEquipment()) {
            bareMobs.add(body.getMob().getEntityId());
            sendEquipment(body.getMob());
        }
    }

    /**
     * Sends what a mob holds and wears to everyone who already sees it, which leaves out all of it for a bare mob.
     */
    private static void sendEquipment(LivingEntity mob) {
        EntityEquipment equipment = mob.getEquipment();
        if (mob.getTrackedBy().isEmpty() || Objects.isNull(equipment)) {
            return;
        }

        Map<EquipmentSlot, org.bukkit.inventory.ItemStack> items = new HashMap<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (mob.canUseEquipmentSlot(slot)) {
                items.put(slot, equipment.getItem(slot));
            }
        }
        for (Player viewer : mob.getTrackedBy()) {
            viewer.sendEquipmentChange(mob, items);
        }
    }

    /**
     * Lets clients see the stand-in of a mob from now on.
     */
    private static void showStandIn(CreatureBody body) {
        LivingEntity mob = body.getMob();
        if (mob.getTrackedBy().isEmpty()) {
            standIns.put(mob.getEntityId(), body.getStandIn());
            return;
        }

        // The game only sends the mob as invisible from the next tick on, so the stand-in would show for a moment
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (getBody(mob) == body && mob.isValid()) {
                standIns.put(mob.getEntityId(), body.getStandIn());
                sendAgain(mob);
            }
        }, 1L);
    }

    /**
     * Takes the body of a mob off every screen, and shows the real mob to clients that saw another one.
     */
    private static void remove(CreatureBody body) {
        body.remove();
        if (Objects.nonNull(standIns.remove(body.getMob().getEntityId())) && body.getMob().isValid()) {
            sendAgain(body.getMob());
        }
        if (bareMobs.remove(body.getMob().getEntityId()) && body.getMob().isValid()) {
            sendEquipment(body.getMob());
        }
    }

    /**
     * Makes the clients that already see a mob load it again, as a mob cannot change its type.
     */
    private static void sendAgain(LivingEntity mob) {
        for (Player viewer : List.copyOf(mob.getTrackedBy())) {
            if (viewer.canSee(mob)) {
                viewer.hideEntity(AranarthCore.getInstance(), mob);
                viewer.showEntity(AranarthCore.getInstance(), mob);
            }
        }
    }

    /**
     * Takes a mob that is about to teleport off every screen right away, and shows it again at its new place. Clients would
     * slide it and its body there otherwise.
     *
     * @param mob The mob.
     */
    public static void handleJump(LivingEntity mob) {
        List<Player> viewers = List.copyOf(mob.getTrackedBy());
        if (viewers.isEmpty() || Objects.isNull(getBody(mob))) {
            return;
        }
        viewers.forEach(viewer -> viewer.hideEntity(AranarthCore.getInstance(), mob));
        // The game shows a mob where it was in the last update of its place
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(),
                () -> viewers.forEach(viewer -> viewer.showEntity(AranarthCore.getInstance(), mob)), JUMP_TICKS);
    }

    /**
     * Gives a wild creature or a monster its body if it has none yet and there are not too many around.
     *
     * @param mob The mob.
     * @param bodyCreator Creates the body of the mob.
     * @return True if the mob wears a body.
     */
    public static boolean attachIfRoom(LivingEntity mob, Function<LivingEntity, CreatureBody> bodyCreator) {
        if (Objects.nonNull(getBody(mob))) {
            return true;
        }
        if (!hasRoom(mob.getLocation(), mob instanceof Enemy)) {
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
            remove(body);
        }
    }

    /**
     * Checks whether another wild creature may wear a body, as every one of them costs the players around it frames.
     * Monsters and animals have room of their own, so that a full jungle never leaves a monster without its look.
     *
     * @param location The location of the creature.
     * @param isMonster True for a monster, of which there can be more in the months that have more of them.
     * @return True if neither the chunk nor the world has too many bodies.
     */
    public static boolean hasRoom(Location location, boolean isMonster) {
        double chunkCount = 0;
        double worldCount = 0;
        for (CreatureBody body : bodies.values()) {
            Location other = body.getMob().getLocation();
            if (!location.getWorld().equals(other.getWorld()) || body.getMob() instanceof Enemy != isMonster) {
                continue;
            }
            worldCount += body.getRoomShare();
            if (location.getBlockX() >> 4 == other.getBlockX() >> 4 && location.getBlockZ() >> 4 == other.getBlockZ() >> 4) {
                chunkCount += body.getRoomShare();
            }
        }
        Month month = AranarthUtils.getMonth();
        // The month is missing if the date could not be loaded
        double multiplier = isMonster && Objects.nonNull(month) ? DateUtils.getMonsterSpawnMultiplier(month) : 1;
        int worldLimit = isMonster ? getMonsterLimit(multiplier) : MAX_BODIES_PER_WORLD;
        return chunkCount < MAX_BODIES_PER_CHUNK && worldCount < worldLimit;
    }

    /**
     * Works out how many monsters in a world may wear a body.
     *
     * @param multiplier How many monsters there are right now compared to a regular month.
     */
    static int getMonsterLimit(double multiplier) {
        return Math.clamp(Math.round(REGULAR_MONSTERS_PER_WORLD * multiplier), MIN_MONSTERS_PER_WORLD, MAX_MONSTERS_PER_WORLD);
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
                if (body.getHitWidth() > 0 && !body.getMob().isDead()) {
                    catchProjectiles(body);
                }
                continue;
            }

            remove(body);
            bodies.remove(entry.getKey());
            // A mob that goes to another world is replaced by a copy of itself
            if (Bukkit.getEntity(entry.getKey()) instanceof LivingEntity copy && copy.isValid()) {
                attach(body.createFor(copy));
            }
        }
    }

    /**
     * Lets projectiles hit the parts of a body that are wider than its mob, if nothing is in their way.
     */
    private static void catchProjectiles(CreatureBody body) {
        LivingEntity mob = body.getMob();
        BoundingBox thinBox = mob.getBoundingBox();
        double extraWidth = (body.getHitWidth() - thinBox.getWidthX()) / 2;
        BoundingBox wideBox = thinBox.clone().expand(extraWidth, 0, extraWidth);
        for (Projectile projectile : mob.getLocation().getNearbyEntitiesByType(Projectile.class, PROJECTILE_SEARCH_RADIUS)) {
            Vector path = projectile.getVelocity();
            Vector start = projectile.getLocation().toVector();
            if (!canStillHit(projectile) || mob.equals(projectile.getShooter()) || path.isZero() || wideBox.contains(start)) {
                continue;
            }

            double length = path.length();
            RayTraceResult hit = wideBox.rayTrace(start, path, length);
            // The game itself takes care of the mob and of whoever stands in front of it
            if (Objects.isNull(hit) || Objects.nonNull(thinBox.rayTrace(start, path, length))) {
                continue;
            }
            RayTraceResult obstacle = mob.getWorld().rayTrace(projectile.getLocation(), path, start.distance(hit.getHitPosition()), FluidCollisionMode.NEVER,
                    true, PROJECTILE_SIZE, entity -> entity instanceof LivingEntity && !entity.equals(mob) && !entity.equals(projectile.getShooter()));
            if (Objects.isNull(obstacle)) {
                projectile.hitEntity(mob);
            }
        }
    }

    /**
     * Checks whether a projectile is one that hurts what it hits and has not hit anything yet. One that pierces its targets
     * does not count, as it would hit again on every tick that it flies through.
     */
    private static boolean canStillHit(Projectile projectile) {
        // A trident is a thrown projectile as well, and may be on its way back
        if (projectile instanceof Trident trident && trident.hasDealtDamage()) {
            return false;
        }
        if (projectile instanceof AbstractArrow arrow) {
            return !arrow.isInBlock() && arrow.getPierceLevel() == 0;
        }
        return projectile instanceof ThrowableProjectile;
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
     * would fall off whenever somebody gets on or off otherwise. Also passes clicks on a minimap marker on to its mob, and
     * tells clients that a mob with a stand-in is that one and that a bare mob wears nothing.
     */
    private static class PassengerPacketListener extends PacketListenerAbstract {

        /**
         * Handles a list of passengers, or anything about a mob with a stand-in, that is on its way to a player.
         *
         * @param e The event.
         */
        @Override
        public void onPacketSend(PacketSendEvent e) {
            if (!standIns.isEmpty()) {
                replaceMob(e);
            }
            if (e.getPacketType() == PacketType.Play.Server.ENTITY_EQUIPMENT && !bareMobs.isEmpty()) {
                hideEquipment(e);
                return;
            }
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
         * Empties the hands and armor slots of a mob whose equipment has to stay hidden.
         */
        private static void hideEquipment(PacketSendEvent e) {
            if (!bareMobs.contains(readEntityId(e))) {
                return;
            }
            WrapperPlayServerEntityEquipment packet = new WrapperPlayServerEntityEquipment(e);
            for (Equipment equipment : packet.getEquipment()) {
                equipment.setItem(com.github.retrooper.packetevents.protocol.item.ItemStack.EMPTY);
            }
            e.markForReEncode(true);
        }

        /**
         * Reads only the entity ID that a packet starts with, as nearly all packets are about entities without a body.
         */
        private static int readEntityId(PacketSendEvent e) {
            Object buffer = e.getByteBuf();
            int start = ByteBufHelper.readerIndex(buffer);
            int entityId = ByteBufHelper.readVarInt(buffer);
            ByteBufHelper.readerIndex(buffer, start);
            return entityId;
        }

        /**
         * Changes the type and the size of a mob to those of its stand-in, and leaves out what only the real mob has.
         */
        private static void replaceMob(PacketSendEvent e) {
            PacketTypeCommon type = e.getPacketType();
            if (type != PacketType.Play.Server.SPAWN_ENTITY && type != PacketType.Play.Server.ENTITY_METADATA
                    && type != PacketType.Play.Server.UPDATE_ATTRIBUTES) {
                return;
            }
            CreatureBody.StandIn standIn = standIns.get(readEntityId(e));
            if (Objects.isNull(standIn)) {
                return;
            }

            if (type == PacketType.Play.Server.SPAWN_ENTITY) {
                new WrapperPlayServerSpawnEntity(e).setEntityType(standIn.type());
            } else if (type == PacketType.Play.Server.ENTITY_METADATA) {
                WrapperPlayServerEntityMetadata packet = new WrapperPlayServerEntityMetadata(e);
                List<EntityData<?>> data = new ArrayList<>(packet.getEntityMetadata());
                data.removeIf(entry -> entry.getIndex() > LAST_MOB_DATA_INDEX);
                packet.setEntityMetadata(data);
            } else {
                for (WrapperPlayServerUpdateAttributes.Property property : new WrapperPlayServerUpdateAttributes(e).getProperties()) {
                    if (property.getAttribute() == Attributes.SCALE) {
                        property.setValue(standIn.scale());
                    }
                }
            }
            e.markForReEncode(true);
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
