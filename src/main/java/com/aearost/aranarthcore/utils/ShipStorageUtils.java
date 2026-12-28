package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.ShipRecord;
import com.sk89q.worldedit.WorldEditException;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.BlockArrayClipboard;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.BuiltInClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardWriter;
import com.sk89q.worldedit.extent.transform.BlockTransformExtent;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.math.transform.AffineTransform;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.util.SideEffect;
import com.sk89q.worldedit.util.SideEffectSet;
import com.sk89q.worldedit.world.block.BaseBlock;
import com.sk89q.worldedit.world.block.BlockTypes;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Provides the save files of player-built ships: their blocks as WorldEdit schematics, which keep container contents,
 * sign text and every other block entity, and their records as YAML. Files are written in full and flushed to disk
 * before a ship's blocks leave the world, so a crash can never lose them.
 */
public class ShipStorageUtils {

    /** The folder inside the plugin folder that holds the ship files. */
    private static final String FOLDER = "ships";
    /**
     * Blocks are set without physics or neighbor updates, so nothing pops off as an item and no fence or redstone
     * changes, while light and the players' view of the blocks still update.
     */
    private static final SideEffectSet SIDE_EFFECTS = SideEffectSet.none()
            .with(SideEffect.LIGHTING, SideEffect.State.ON)
            .with(SideEffect.NETWORK, SideEffect.State.ON)
            .with(SideEffect.POI_UPDATE, SideEffect.State.ON);

    /**
     * Provides whether ships can be saved, which needs WorldEdit.
     *
     * @return True if WorldEdit is enabled.
     */
    public static boolean isAvailable() {
        return Bukkit.getPluginManager().isPluginEnabled("WorldEdit");
    }

    /**
     * Saves the blocks of a ship with all their data, relative to its pivot block in the top water layer.
     *
     * @param id The ship's id.
     * @param world The world the blocks are in.
     * @param blocks The blocks of the ship.
     * @param pivot The pivot block.
     * @return The saved blocks, keyed by their packed offsets.
     * @throws IOException If the file could not be written.
     */
    public static Map<Long, BaseBlock> saveBlocks(UUID id, org.bukkit.World world, Collection<Block> blocks, Block pivot) throws IOException {
        int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Block block : blocks) {
            min[0] = Math.min(min[0], block.getX());
            min[1] = Math.min(min[1], block.getY());
            min[2] = Math.min(min[2], block.getZ());
            max[0] = Math.max(max[0], block.getX());
            max[1] = Math.max(max[1], block.getY());
            max[2] = Math.max(max[2], block.getZ());
        }

        com.sk89q.worldedit.world.World editWorld = BukkitAdapter.adapt(world);
        BlockArrayClipboard clipboard = new BlockArrayClipboard(new CuboidRegion(BlockVector3.at(min[0], min[1], min[2]),
                BlockVector3.at(max[0], max[1], max[2])));
        clipboard.setOrigin(BlockVector3.at(pivot.getX(), pivot.getY(), pivot.getZ()));
        Map<Long, BaseBlock> saved = new HashMap<>();
        // Everything in the box that is not part of the ship is marked, so it is never placed back
        BaseBlock marker = Objects.requireNonNull(BlockTypes.STRUCTURE_VOID).getDefaultState().toBaseBlock();
        for (BlockVector3 position : clipboard.getRegion()) {
            clipboard.setBlock(position, marker);
        }
        for (Block block : blocks) {
            BlockVector3 position = BlockVector3.at(block.getX(), block.getY(), block.getZ());
            BaseBlock fullBlock = editWorld.getFullBlock(position);
            clipboard.setBlock(position, fullBlock);
            saved.put(BlockPositionUtils.pack(block.getX() - pivot.getX(), block.getY() - pivot.getY(), block.getZ() - pivot.getZ()), fullBlock);
        }

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ClipboardWriter writer = BuiltInClipboardFormat.SPONGE_V3_SCHEMATIC.getWriter(bytes)) {
            writer.write(clipboard);
        }
        writeAtomically(getSchematicFile(id), bytes.toByteArray());
        return saved;
    }

    /**
     * Loads the blocks of a ship.
     *
     * @param id The ship's id.
     * @return The blocks, keyed by their packed offsets from the pivot block.
     * @throws IOException If the file is missing or could not be read.
     */
    public static Map<Long, BaseBlock> loadBlocks(UUID id) throws IOException {
        byte[] data = Files.readAllBytes(getSchematicFile(id).toPath());
        Clipboard clipboard;
        try (ClipboardReader reader = BuiltInClipboardFormat.SPONGE_V3_SCHEMATIC.getReader(new ByteArrayInputStream(data))) {
            clipboard = reader.read();
        }

        BlockVector3 origin = clipboard.getOrigin();
        Map<Long, BaseBlock> blocks = new HashMap<>();
        for (BlockVector3 position : clipboard.getRegion()) {
            BaseBlock block = clipboard.getFullBlock(position);
            if (block.getBlockType() == BlockTypes.STRUCTURE_VOID) {
                continue;
            }
            blocks.put(BlockPositionUtils.pack(position.x() - origin.x(), position.y() - origin.y(), position.z() - origin.z()), block);
        }
        return blocks;
    }

    /**
     * Saves the record of a ship.
     *
     * @param record The record.
     * @throws IOException If the file could not be written.
     */
    public static void saveRecord(ShipRecord record) throws IOException {
        writeAtomically(getRecordFile(record.getId()), record.toYaml().saveToString().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Saves the record of a ship, logging instead of failing, for updates that are not needed to keep its blocks safe.
     *
     * @param record The record.
     */
    public static void trySaveRecord(ShipRecord record) {
        try {
            saveRecord(record);
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Could not save the record of ship " + record.getId() + ": " + e.getMessage());
        }
    }

    /**
     * Loads the record of every ship that still has save files.
     *
     * @return The records.
     */
    public static List<ShipRecord> loadRecords() {
        List<ShipRecord> records = new ArrayList<>();
        File[] files = getFolder().listFiles((folder, name) -> name.endsWith(".yml"));
        if (Objects.isNull(files)) {
            return records;
        }

        for (File file : files) {
            YamlConfiguration yaml = new YamlConfiguration();
            try {
                yaml.load(file);
                if (ShipRecord.isRecord(yaml)) {
                    records.add(ShipRecord.fromYaml(yaml));
                }
            } catch (IOException | InvalidConfigurationException | IllegalArgumentException e) {
                AranarthCore.getInstance().getLogger().severe("Could not read the ship file " + file.getName() + ", it was left as it is: " + e.getMessage());
            }
        }
        return records;
    }

    /**
     * Deletes the save files of a ship, once its blocks are safely back in the world.
     *
     * @param id The ship's id.
     */
    public static void delete(UUID id) {
        try {
            Files.deleteIfExists(getRecordFile(id).toPath());
            Files.deleteIfExists(getSchematicFile(id).toPath());
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().warning("Could not delete the files of ship " + id + ": " + e.getMessage());
        }
    }

    /**
     * Sets a block with all its data, without physics or neighbor updates.
     *
     * @param world The world.
     * @param x The X of the block.
     * @param y The Y of the block.
     * @param z The Z of the block.
     * @param block The block to set.
     * @return True if the block was set.
     */
    public static boolean setBlock(org.bukkit.World world, int x, int y, int z, BaseBlock block) {
        try {
            return BukkitAdapter.adapt(world).setBlock(BlockVector3.at(x, y, z), block, SIDE_EFFECTS);
        } catch (WorldEditException e) {
            AranarthCore.getInstance().getLogger().warning("Could not set a ship block at " + x + ", " + y + ", " + z + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Empties a block a ship has just been saved from: water in the top water layer, air above it.
     *
     * @param world The world.
     * @param x The X of the block.
     * @param y The Y of the block.
     * @param z The Z of the block.
     * @param isWater Whether the block is in the top water layer.
     */
    public static void clearBlock(org.bukkit.World world, int x, int y, int z, boolean isWater) {
        setBlock(world, x, y, z, BukkitAdapter.adapt((isWater ? Material.WATER : Material.AIR).createBlockData()).toBaseBlock());
    }

    /**
     * Turns a saved block by a multiple of 90 degrees, keeping its data.
     *
     * @param block The block.
     * @param yaw The degrees to turn, the same way a ship's yaw turns.
     * @return The turned block.
     */
    public static BaseBlock rotate(BaseBlock block, int yaw) {
        // WorldEdit turns the other way around the vertical axis, so the yaw is negated
        return BlockTransformExtent.transform(block, new AffineTransform().rotateY(-yaw));
    }

    /**
     * Converts a saved block into the server's block data, without its block entity data.
     *
     * @param block The block.
     * @return The block data.
     */
    public static BlockData toBlockData(BaseBlock block) {
        return BukkitAdapter.adapt(block);
    }

    /**
     * Writes a file in full and flushes it to disk before it replaces the old one, so a crash leaves either the old
     * file or the new one, never half of it.
     *
     * @param file The file.
     * @param data The contents.
     * @throws IOException If the file could not be written.
     */
    private static void writeAtomically(File file, byte[] data) throws IOException {
        File temporary = new File(file.getParentFile(), file.getName() + ".tmp");
        try (FileOutputStream output = new FileOutputStream(temporary)) {
            output.write(data);
            output.getFD().sync();
        }
        Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static File getFolder() {
        File folder = new File(AranarthCore.getInstance().getDataFolder(), FOLDER);
        if (!folder.exists() && !folder.mkdirs()) {
            AranarthCore.getInstance().getLogger().warning("Could not create the ships folder");
        }
        return folder;
    }

    private static File getRecordFile(UUID id) {
        return new File(getFolder(), id + ".yml");
    }

    private static File getSchematicFile(UUID id) {
        return new File(getFolder(), id + ".schem");
    }
}
