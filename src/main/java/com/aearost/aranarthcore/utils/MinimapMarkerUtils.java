package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateAttributes;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.entity.Frog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Provides the markers that show a custom creature on minimaps, which leave out the invisible mob under its body. A
 * marker is a tiny frog with a see-through skin that only exists on the screens of players, and the resource pack gives
 * minimaps the icon that belongs to that skin.
 */
public class MinimapMarkerUtils {

    /** The smallest size the game allows, which makes a frog 0.03 blocks big. */
    private static final double MARKER_SCALE = 0.0625;
    /** Metadata index of the variant of a frog, as the client numbers it. */
    private static final int FROG_VARIANT_INDEX = 18;

    /** Frog variant - the metadata of its marker. */
    private static final Map<String, List<EntityData<?>>> markerData = new HashMap<>();

    /**
     * Creates the packets that show a marker.
     *
     * @param entityId The entity ID of the marker.
     * @param variantName The name of the frog variant with the see-through skin.
     * @param name The name of the creature, which minimaps can show next to the icon.
     * @param location Where the creature is.
     * @return The packets, or an empty list if the server does not know the variant, which it only does once restarted.
     */
    public static List<PacketWrapper<?>> createSpawnPackets(int entityId, String variantName, String name, Location location) {
        List<EntityData<?>> data = markerData.get(variantName);
        if (Objects.isNull(data)) {
            Frog.Variant variant = DartFrogUtils.getVariant(variantName);
            if (Objects.isNull(variant)) {
                return List.of();
            }
            data = createData(variant, name, location);
            markerData.put(variantName, data);
        }
        if (data.isEmpty()) {
            return List.of();
        }

        Vector3d position = new Vector3d(location.getX(), location.getY(), location.getZ());
        return List.of(
                new WrapperPlayServerSpawnEntity(entityId, Optional.of(UUID.randomUUID()), EntityTypes.FROG, position, 0, 0, 0, 0, Optional.empty()),
                new WrapperPlayServerUpdateAttributes(entityId,
                        List.of(new WrapperPlayServerUpdateAttributes.Property(Attributes.SCALE, MARKER_SCALE, List.of()))),
                new WrapperPlayServerEntityMetadata(entityId, data));
    }

    /**
     * Creates the metadata of a marker.
     *
     * @return The metadata, or an empty list if this version of Paper works differently.
     */
    private static List<EntityData<?>> createData(Frog.Variant variant, String name, Location location) {
        // Never added to the world, it only provides the metadata
        Frog frog = location.getWorld().createEntity(location, Frog.class);
        frog.setSilent(true);
        frog.setGravity(false);
        frog.customName(Component.text(name));
        try {
            List<EntityData<?>> data = new ArrayList<>(SpigotConversionUtil.getEntityMetadata(frog));
            data.removeIf(entry -> entry.getIndex() == FROG_VARIANT_INDEX);
            // PacketEvents only knows the vanilla variants, so any other has to be written as its number
            data.add(new EntityData<>(FROG_VARIANT_INDEX, EntityDataTypes.FROG_VARIANT, getNetworkId(variant)));
            return data;
        } catch (ReflectiveOperationException | RuntimeException e) {
            AranarthCore.getInstance().getLogger().warning("Custom creatures can not show on minimaps on this version of Paper: " + e);
            return List.of();
        }
    }

    /**
     * Provides the number that stands for a frog variant in packets, which Paper has no method for.
     */
    private static int getNetworkId(Frog.Variant variant) throws ReflectiveOperationException {
        Class<?> craftRegistryClass = Class.forName("org.bukkit.craftbukkit.CraftRegistry");
        Object registryKey = Class.forName("net.minecraft.core.registries.Registries").getField("FROG_VARIANT").get(null);
        Class<?> registryKeyClass = Class.forName("net.minecraft.resources.ResourceKey");
        Object registry = craftRegistryClass.getMethod("getMinecraftRegistry", registryKeyClass).invoke(null, registryKey);
        Object handle = craftRegistryClass.getMethod("bukkitToMinecraft", Keyed.class).invoke(null, variant);
        return (int) Class.forName("net.minecraft.core.Registry").getMethod("getId", Object.class).invoke(registry, handle);
    }
}
