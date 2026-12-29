package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;

/**
 * Provides what is needed to show displays that only exist on the screens of the players who see them.
 */
public class PacketDisplayUtils {

    /** Metadata indexes of a display, as the client numbers them. */
    public static final int INTERPOLATION_DELAY_INDEX = 8;
    public static final int INTERPOLATION_DURATION_INDEX = 9;
    public static final int TELEPORT_DURATION_INDEX = 10;
    public static final int TRANSLATION_INDEX = 11;
    public static final int SCALE_INDEX = 12;
    public static final int LEFT_ROTATION_INDEX = 13;
    public static final int BILLBOARD_INDEX = 15;
    public static final int VIEW_RANGE_INDEX = 17;
    /** Metadata index of the item shown by an item display. */
    public static final int ITEM_INDEX = 23;
    /** Metadata indexes of a text display. */
    public static final int TEXT_INDEX = 23;
    public static final int STYLE_FLAGS_INDEX = 27;

    public static final byte BILLBOARD_CENTER = 3;
    public static final byte SEE_THROUGH_FLAG = 0x02;

    /** The queue of packets that Paper has yet to send to a player, or null if this version of Paper has none. */
    private static final Field pendingPacketsField = findPendingPacketsField();

    private static Field findPendingPacketsField() {
        try {
            Field field = SpigotReflectionUtil.NETWORK_MANAGER_CLASS.getDeclaredField("pendingActions");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException e) {
            AranarthCore.getInstance().getLogger().warning("Packet displays can not wait for queued packets on this version of Paper: " + e);
            return null;
        }
    }

    /**
     * Determines if Paper is still holding back packets for the viewer, which it does while a chunk is being hidden by
     * the anti-xray. Display packets skip that queue, so they could arrive before the entity they have to ride.
     *
     * @param viewer The player to send packets to.
     * @return True if packets are still waiting to be sent.
     */
    public static boolean hasPendingPackets(Player viewer) {
        if (Objects.isNull(pendingPacketsField)) {
            return false;
        }
        try {
            return pendingPacketsField.get(SpigotReflectionUtil.getNetworkManager(viewer)) instanceof Queue<?> queue && !queue.isEmpty();
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // The viewer is disconnecting, so the order no longer matters
            return false;
        }
    }

    /**
     * Sends a packet to the viewer.
     *
     * @param viewer The player to send the packet to.
     * @param packet The packet.
     */
    public static void send(Player viewer, PacketWrapper<?> packet) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, packet);
    }

    /**
     * Sends several packets to the viewer at once, which is lighter than sending them one by one.
     *
     * @param viewer The player to send the packets to.
     * @param packets The packets, in the order they have to arrive in.
     */
    public static void sendAll(Player viewer, List<PacketWrapper<?>> packets) {
        for (int i = 0; i < packets.size() - 1; i++) {
            PacketEvents.getAPI().getPlayerManager().writePacket(viewer, packets.get(i));
        }
        if (!packets.isEmpty()) {
            send(viewer, packets.getLast());
        }
    }

    /**
     * Shows a new display to the viewer.
     *
     * @param viewer The player who sees the display.
     * @param entityId The entity ID of the display, unique within the viewer's world.
     * @param type The type of display.
     * @param position Where the display appears.
     * @param data The metadata of the display.
     */
    public static void spawn(Player viewer, int entityId, EntityType type, Vector3d position, List<EntityData<?>> data) {
        send(viewer, new WrapperPlayServerSpawnEntity(entityId, Optional.of(UUID.randomUUID()), type, position, 0, 0, 0, 0, Optional.empty()));
        send(viewer, new WrapperPlayServerEntityMetadata(entityId, data));
    }

    /**
     * Provides the metadata that sets the text of a text display.
     *
     * @param text The text.
     * @return The metadata.
     */
    public static EntityData<?> getTextData(Component text) {
        return new EntityData<>(TEXT_INDEX, EntityDataTypes.ADV_COMPONENT, text);
    }
}
