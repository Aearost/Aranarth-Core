package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiWrench;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Axis;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Orientable;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.Gate;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.Switch;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.block.data.type.Wall;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Handles clicks inside the Wrench GUI.
 */
public class GuiWrenchClick {

    /**
     * Lang key suffixes (gui.wrench.prop_*) of every property button.
     */
    private static final String[] PROPERTY_KEYS = {
            "facing", "axis", "shape", "half", "slab", "attachment", "wall_dir", "hinge", "open", "in_wall", "rotation",
            "north_conn", "south_conn", "east_conn", "west_conn", "up_conn", "down_conn",
            "north_height", "south_height", "east_height", "west_height", "wall_up"
    };

    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);
        // Only the GUI's own buttons count, never the player's inventory
        if (e.getClickedInventory() != e.getView().getTopInventory()) {
            return;
        }

        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (Objects.isNull(e.getCurrentItem()) || !e.getCurrentItem().hasItemMeta()) {
            return;
        }
        if (e.getCurrentItem().getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }
        if (e.getCurrentItem().getType() == Material.KNOWLEDGE_BOOK) {
            return;
        }

        Block block = GuiWrench.openBlocks.get(player.getUniqueId());
        if (Objects.isNull(block)) {
            return;
        }

        BlockData data = block.getBlockData();
        String propertyName = ChatUtils.stripColorFormatting(
                e.getCurrentItem().getItemMeta().getDisplayName());

        // Buttons are named in the player's language, so match the name back to its lang key
        String propertyKey = null;
        for (String key : PROPERTY_KEYS) {
            if (propertyName.equals(ChatUtils.stripColorFormatting(Lang.getFor(player, "gui.wrench.prop_" + key)))) {
                propertyKey = key;
                break;
            }
        }
        if (Objects.isNull(propertyKey)) {
            return;
        }

        switch (propertyKey) {
            case "facing" -> cycleFacing(player, block, data);
            case "axis" -> cycleAxis(player, block, data);
            case "shape" -> cycleShape(player, block, data);
            case "half" -> cycleHalf(player, block, data);
            case "slab" -> cycleSlabType(player, block, data);
            case "attachment" -> cycleAttachment(player, block, data);
            case "wall_dir" -> cycleWallDirection(player, block, data);
            case "hinge" -> cycleHinge(player, block, data);
            case "open" -> cycleOpen(player, block, data);
            case "in_wall" -> cycleInWall(player, block, data);
            case "rotation" -> cycleRotation(player, block, data);
            case "north_conn" -> toggleFaceConnection(block, data, BlockFace.NORTH);
            case "south_conn" -> toggleFaceConnection(block, data, BlockFace.SOUTH);
            case "east_conn" -> toggleFaceConnection(block, data, BlockFace.EAST);
            case "west_conn" -> toggleFaceConnection(block, data, BlockFace.WEST);
            case "up_conn" -> toggleFaceConnection(block, data, BlockFace.UP);
            case "down_conn" -> toggleFaceConnection(block, data, BlockFace.DOWN);
            case "north_height" -> cycleWallHeight(block, data, BlockFace.NORTH);
            case "south_height" -> cycleWallHeight(block, data, BlockFace.SOUTH);
            case "east_height" -> cycleWallHeight(block, data, BlockFace.EAST);
            case "west_height" -> cycleWallHeight(block, data, BlockFace.WEST);
            case "wall_up" -> toggleWallUp(block, data);
        }

        GuiWrench.refresh(player);
        player.playSound(player, Sound.BLOCK_METAL_PLACE, 1F, 0.5F);
    }

    private void cycleFacing(Player player, Block block, BlockData data) {
        if (!(data instanceof Directional directional)) {
            return;
        }

        List<BlockFace> faces = new ArrayList<>(directional.getFaces());
        int idx = faces.indexOf(directional.getFacing());
        BlockFace next = faces.get((idx + 1) % faces.size());

        // New facing must have a supporting block
        if (data instanceof TrapDoor) {
            if (!block.getRelative(next).getType().isSolid()) {
                player.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(player, "wrench.cannot_face", "direction", Lang.key("general.direction_" + next.name().toLowerCase()))));
                return;
            }
        }

        directional.setFacing(next);

        // Sync both halves of doors so top and bottom stay consistent
        if (data instanceof Door door) {
            applyDoorChange(block, door);
        } else {
            block.setBlockData(directional, false);
        }
    }

    private void cycleAxis(Player player, Block block, BlockData data) {
        if (!(data instanceof Orientable orientable)) {
            return;
        }
        Axis[] axes = Axis.values();
        int idx = orientable.getAxis().ordinal();
        orientable.setAxis(axes[(idx + 1) % axes.length]);
        block.setBlockData(orientable, false);
    }

    private void cycleShape(Player player, Block block, BlockData data) {
        if (!(data instanceof Stairs stairs)) {
            return;
        }
        Stairs.Shape[] shapes = Stairs.Shape.values();
        int idx = stairs.getShape().ordinal();
        stairs.setShape(shapes[(idx + 1) % shapes.length]);
        block.setBlockData(stairs, false);
    }

    private void cycleHalf(Player player, Block block, BlockData data) {
        if (!(data instanceof Bisected bisected)) {
            return;
        }
        Bisected.Half next = bisected.getHalf() == Bisected.Half.BOTTOM
                ? Bisected.Half.TOP : Bisected.Half.BOTTOM;
        bisected.setHalf(next);
        block.setBlockData(bisected, false);
    }

    private void cycleSlabType(Player player, Block block, BlockData data) {
        if (!(data instanceof Slab slab)) {
            return;
        }
        // Cycle only BOTTOM and TOP - never set DOUBLE
        Slab.Type next = slab.getType() == Slab.Type.BOTTOM ? Slab.Type.TOP : Slab.Type.BOTTOM;
        slab.setType(next);
        block.setBlockData(slab, false);
    }

    private void cycleAttachment(Player player, Block block, BlockData data) {
        if (!(data instanceof Switch switchData)) {
            return;
        }

        Switch.Face[] faces = Switch.Face.values(); // FLOOR, WALL, CEILING
        int idx = switchData.getFace().ordinal();
        Switch.Face next = faces[(idx + 1) % faces.length];

        // Verify the target surface exists
        if (!attachmentSupported(block, switchData, next)) {
            player.sendMessage(ChatUtils.chatMessage(
                    Lang.getFor(player, "wrench.cannot_attach", "direction", Lang.key("general.direction_" + next.name().toLowerCase()))));
            return;
        }

        switchData.setFace(next);
        block.setBlockData(switchData, false);
    }

    private void cycleWallDirection(Player player, Block block, BlockData data) {
        if (!(data instanceof Switch switchData)) {
            return;
        }

        List<BlockFace> faces = new ArrayList<>(switchData.getFaces());
        int idx = faces.indexOf(switchData.getFacing());
        BlockFace next = faces.get((idx + 1) % faces.size());

        // Only validate float when the attachment is currently WALL
        if (switchData.getFace() == Switch.Face.WALL) {
            // When face is WALL, the support is on the opposite side of the facing direction
            if (!block.getRelative(next.getOppositeFace()).getType().isSolid()) {
                player.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(player, "wrench.cannot_face_wall", "direction", Lang.key("general.direction_" + next.name().toLowerCase()))));
                return;
            }
        }

        switchData.setFacing(next);
        block.setBlockData(switchData, false);
    }

    private void cycleHinge(Player player, Block block, BlockData data) {
        if (!(data instanceof Door door)) {
            return;
        }
        Door.Hinge next = door.getHinge() == Door.Hinge.LEFT ? Door.Hinge.RIGHT : Door.Hinge.LEFT;
        door.setHinge(next);
        applyDoorChange(block, door);
    }

    private void cycleOpen(Player player, Block block, BlockData data) {
        if (!(data instanceof Openable openable)) {
            return;
        }
        openable.setOpen(!openable.isOpen());

        if (data instanceof Door door) {
            applyDoorChange(block, door);
        } else {
            block.setBlockData(openable, false);
        }
    }

    private void cycleInWall(Player player, Block block, BlockData data) {
        if (!(data instanceof Gate gate)) {
            return;
        }
        gate.setInWall(!gate.isInWall());
        block.setBlockData(gate, false);
    }

    private void cycleRotation(Player player, Block block, BlockData data) {
        if (!(data instanceof Rotatable rotatable)) {
            return;
        }
        List<BlockFace> rots = GuiWrench.ROTATIONS;
        int idx = rots.indexOf(rotatable.getRotation());
        rotatable.setRotation(rots.get((idx + 1) % rots.size()));
        block.setBlockData(rotatable, false);
    }

    private void cycleWallHeight(Block block, BlockData data, BlockFace face) {
        if (!(data instanceof Wall wall)) {
            return;
        }
        Wall.Height[] heights = Wall.Height.values(); // NONE, LOW, TALL
        int idx = wall.getHeight(face).ordinal();
        wall.setHeight(face, heights[(idx + 1) % heights.length]);
        block.setBlockData(wall, false);
    }

    private void toggleWallUp(Block block, BlockData data) {
        if (!(data instanceof Wall wall)) {
            return;
        }
        wall.setUp(!wall.isUp());
        block.setBlockData(wall, false);
    }

    private void toggleFaceConnection(Block block, BlockData data, BlockFace face) {
        if (!(data instanceof MultipleFacing multiFacing)) {
            return;
        }
        multiFacing.setFace(face, !multiFacing.hasFace(face));
        block.setBlockData(multiFacing, false);
    }

    /**
     * Returns whether the proposed attachment face has a supporting block.
     */
    private boolean attachmentSupported(Block block, Switch switchData, Switch.Face proposedFace) {
        return switch (proposedFace) {
            case FLOOR -> block.getRelative(BlockFace.DOWN).getType().isSolid();
            case CEILING -> block.getRelative(BlockFace.UP).getType().isSolid();
            case WALL -> block.getRelative(switchData.getFacing().getOppositeFace()).getType().isSolid();
        };
    }

    /**
     * Applies a door's current BlockData to both the top and bottom halves to stay in sync.
     */
    private void applyDoorChange(Block block, Door door) {
        block.setBlockData(door, false);

        BlockFace otherFace = door.getHalf() == Bisected.Half.BOTTOM ? BlockFace.UP : BlockFace.DOWN;
        Block other = block.getRelative(otherFace);
        if (other.getBlockData() instanceof Door otherDoor) {
            otherDoor.setFacing(door.getFacing());
            otherDoor.setHinge(door.getHinge());
            otherDoor.setOpen(door.isOpen());
            other.setBlockData(otherDoor, false);
        }
    }
}
