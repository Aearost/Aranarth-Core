package com.aearost.aranarthcore.objects;

import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Describes the shape of a ship: the blocks it is drawn with, the cells it fills, the boxes players can stand on while
 * it is still, and where its seats are. Every offset is in the ship's own frame, where +Z points to the bow, +X to the
 * port side, Y 0 is the bottom of the deck and the cell (0, 0) is the point the ship turns around.
 */
public class ShipBlueprint {

    private final List<Part> parts = new ArrayList<>();
    private final List<ItemPart> itemParts = new ArrayList<>();
    private final Set<Cell> hullCells = new HashSet<>();
    private final Set<BodyCell> bodyCells = new HashSet<>();
    private final List<Collider> colliders = new ArrayList<>();
    private final List<Seat> seats = new ArrayList<>();
    private int blockCount;
    /**
     * How far below the top of the water block the bottom of the deck sits. A player's ship sails at exactly the
     * height it was built at, so its blocks park back where they were.
     */
    private double deckSink;
    /** The cells on the outside of the ship, worked out the first time they are needed. */
    private List<BodyCell> edgeCells;
    /** The ship's radius, worked out the first time it is needed. */
    private double radius = -1;

    /**
     * Adds a block the ship is drawn with.
     *
     * @param blockData The block to draw.
     * @param corner The corner of the block with the lowest X, Y and Z.
     * @param scale The size of the block on each axis.
     */
    public void addPart(BlockData blockData, Vector3f corner, Vector3f scale) {
        parts.add(new Part(blockData, corner, scale));
    }

    /**
     * Adds a block the ship is drawn with, centered on the given point horizontally.
     *
     * @param blockData The block to draw.
     * @param centerX The X of the block's center.
     * @param bottomY The Y of the block's bottom.
     * @param centerZ The Z of the block's center.
     * @param scale The size of the block on each axis.
     */
    public void addCenteredPart(BlockData blockData, float centerX, float bottomY, float centerZ, Vector3f scale) {
        addPart(blockData, new Vector3f(centerX - scale.x / 2, bottomY, centerZ - scale.z / 2), scale);
    }

    /**
     * Adds an item the ship is drawn with, such as the item in an item frame on its deck.
     *
     * @param item The item to draw.
     * @param center The center of the item.
     * @param facing The way the item faces in the ship's frame.
     */
    public void addItemPart(ItemStack item, Vector3f center, BlockFace facing) {
        itemParts.add(new ItemPart(item, center, facing));
    }

    /**
     * Marks a cell as part of the hull, so it must float on open water.
     *
     * @param x The X of the cell.
     * @param z The Z of the cell.
     */
    public void addHullCell(int x, int z) {
        hullCells.add(new Cell(x, z));
        edgeCells = null;
        radius = -1;
    }

    /**
     * Marks a block above the water as filled by the ship, so the ship cannot sail into anything solid there.
     *
     * @param x The X of the cell.
     * @param y The Y of the cell, where 0 is the first block above the water.
     * @param z The Z of the cell.
     */
    public void addBodyCell(int x, int y, int z) {
        bodyCells.add(new BodyCell(x, y, z));
        edgeCells = null;
        radius = -1;
    }

    /**
     * Adds a solid box players can stand on or bump into.
     *
     * @param x The X of the box's center.
     * @param y The Y of the box's bottom.
     * @param z The Z of the box's center.
     */
    public void addCollider(double x, double y, double z) {
        addCollider(x, y, z, 1);
    }

    /**
     * Adds a solid cube players can stand on or bump into.
     *
     * @param x The X of the cube's center.
     * @param y The Y of the cube's bottom.
     * @param z The Z of the cube's center.
     * @param size The length of the cube's sides in blocks.
     */
    public void addCollider(double x, double y, double z, int size) {
        colliders.add(new Collider(new Vector(x, y, z), size));
    }

    /**
     * Adds a seat to the ship.
     *
     * @param position The point the rider sits on.
     * @param isHelm Whether whoever sits here steers the ship.
     * @param cells The cells that seat the player who clicks on them.
     */
    public void addSeat(Vector position, boolean isHelm, Set<Cell> cells) {
        seats.add(new Seat(position, isHelm, cells));
    }

    /**
     * Provides whether the cell is part of the hull.
     *
     * @param x The X of the cell.
     * @param z The Z of the cell.
     * @return True if the cell is part of the hull.
     */
    public boolean isHullCell(int x, int z) {
        return hullCells.contains(new Cell(x, z));
    }

    /**
     * Provides how far the furthest cell of the ship is from the point it turns around.
     *
     * @return The radius of the ship in blocks.
     */
    public double getRadius() {
        if (radius >= 0) {
            return radius;
        }
        double furthest = 0;
        for (Cell cell : hullCells) {
            furthest = Math.max(furthest, Math.hypot(cell.x(), cell.z()));
        }
        for (BodyCell cell : bodyCells) {
            furthest = Math.max(furthest, Math.hypot(cell.x(), cell.z()));
        }
        radius = furthest + 1;
        return radius;
    }

    /**
     * Provides the cells on the outside of the ship: those with a side facing north, south, east or west that is not
     * part of the ship. A ship only ever moves sideways, in steps shorter than a block, so anything it runs into
     * meets one of these cells first, and a sailing ship only needs to check them. Hull cells are given with a Y of
     * -1, the top water layer.
     *
     * @return The cells on the outside of the ship.
     */
    public List<BodyCell> getEdgeCells() {
        if (Objects.nonNull(edgeCells)) {
            return edgeCells;
        }
        Set<BodyCell> cells = new HashSet<>(bodyCells);
        for (Cell cell : hullCells) {
            cells.add(new BodyCell(cell.x(), -1, cell.z()));
        }
        List<BodyCell> edges = new ArrayList<>();
        for (BodyCell cell : cells) {
            if (!cells.contains(new BodyCell(cell.x() + 1, cell.y(), cell.z())) || !cells.contains(new BodyCell(cell.x() - 1, cell.y(), cell.z()))
                    || !cells.contains(new BodyCell(cell.x(), cell.y(), cell.z() + 1)) || !cells.contains(new BodyCell(cell.x(), cell.y(), cell.z() - 1))) {
                edges.add(cell);
            }
        }
        edgeCells = edges;
        return edgeCells;
    }

    public List<Part> getParts() {
        return parts;
    }

    public List<ItemPart> getItemParts() {
        return itemParts;
    }

    public Set<Cell> getHullCells() {
        return hullCells;
    }

    public Set<BodyCell> getBodyCells() {
        return bodyCells;
    }

    public List<Collider> getColliders() {
        return colliders;
    }

    public List<Seat> getSeats() {
        return seats;
    }

    public int getBlockCount() {
        return blockCount;
    }

    public void setBlockCount(int blockCount) {
        this.blockCount = blockCount;
    }

    public double getDeckSink() {
        return deckSink;
    }

    public void setDeckSink(double deckSink) {
        this.deckSink = deckSink;
    }

    /**
     * Represents one block the ship is drawn with.
     *
     * @param blockData The block to draw.
     * @param corner The corner of the block with the lowest X, Y and Z.
     * @param scale The size of the block on each axis.
     */
    public record Part(BlockData blockData, Vector3f corner, Vector3f scale) {
    }

    /**
     * Represents one item the ship is drawn with.
     *
     * @param item The item to draw.
     * @param center The center of the item.
     * @param facing The way the item faces in the ship's frame.
     */
    public record ItemPart(ItemStack item, Vector3f center, BlockFace facing) {
    }

    /**
     * Represents one column of the ship's grid.
     *
     * @param x The X of the cell.
     * @param z The Z of the cell.
     */
    public record Cell(int x, int z) {
    }

    /**
     * Represents one block above the water that the ship fills.
     *
     * @param x The X of the cell.
     * @param y The Y of the cell, where 0 is the first block above the water.
     * @param z The Z of the cell.
     */
    public record BodyCell(int x, int y, int z) {
    }

    /**
     * Represents a solid cube players can stand on.
     *
     * @param offset The center of the cube's bottom.
     * @param size The length of the cube's sides in blocks.
     */
    public record Collider(Vector offset, int size) {
    }

    /**
     * Represents a place a player can sit on the ship.
     *
     * @param position The point the rider sits on.
     * @param isHelm Whether whoever sits here steers the ship.
     * @param cells The cells that seat the player who clicks on them.
     */
    public record Seat(Vector position, boolean isHelm, Set<Cell> cells) {
    }
}
