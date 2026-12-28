package com.aearost.aranarthcore.crops;

import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceHeads;
import com.aearost.aranarthcore.items.produce.ProduceType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Candle;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * What a crop looks like at one of its stages, including all blocks and ItemDisplay components that make up the crop.
 */
public class CropLayout {

    /**
     * A block offset from the base of the crop.
     */
    public record Offset(int x, int y, int z) {

        public Offset add(int dx, int dy, int dz) {
            return new Offset(x + dx, y + dy, z + dz);
        }
    }

    /**
     * A head showing a piece of fruit.
     *
     * @param texture The base64 head texture.
     * @param facing The direction of a wall head, or the rotation of a head on the ground.
     * @param wall Whether it clings to the side of the block next to it.
     */
    public record Head(Offset at, String texture, BlockFace facing, boolean wall) {

    }

    /**
     * A small item shown floating in or around the crop, such as a berry on a bush.
     *
     * @param faceViewer Whether it turns to face whoever looks at it, like a dropped item, for flat items.
     * @param yaw The direction a flat item that does not face the viewer is turned to, in degrees.
     * @param rotation How it is turned about its own centre, such as a stem leaning out from a plant, or null for not at all.
     */
    public record Display(Vector at, ItemStack item, float scale, boolean faceViewer, float yaw, Quaternionf rotation) {

        public Display(Vector at, ItemStack item, float scale, boolean faceViewer, float yaw) {
            this(at, item, scale, faceViewer, yaw, null);
        }

        public Display(Vector at, ItemStack item, float scale, boolean faceViewer) {
            this(at, item, scale, faceViewer, 0F);
        }

        public Display(Vector at, ItemStack item, float scale) {
            this(at, item, scale, false, 0F);
        }
    }

    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
    private static final BlockFace[] ROTATIONS = {BlockFace.NORTH, BlockFace.NORTH_EAST, BlockFace.EAST, BlockFace.SOUTH_EAST,
            BlockFace.SOUTH, BlockFace.SOUTH_WEST, BlockFace.WEST, BlockFace.NORTH_WEST};
    private static final float DRAGONFRUIT_FRUIT_SCALE = 0.5F;
    private static final float DRAGONFRUIT_FLOWER_SCALE = 0.45F;
    /** How far out and up from a stem's bend its flower or fruit grows, so it sits against the outside of the bend. */
    private static final double DRAGONFRUIT_FRUIT_OUT = 0.1;
    private static final double DRAGONFRUIT_FRUIT_UP = 0.12;
    /** The stem a young dragonfruit plant grows, too short to bend over and fruit. */
    private static final StemShape YOUNG_STEM = new StemShape("dragonfruit_stem_young", 0, 0);
    /** The stems a grown dragonfruit plant picks from, each a model of the resource pack, with where each bends over. */
    private static final List<StemShape> GROWN_STEMS = List.of(new StemShape("dragonfruit_stem_long", 1.069, 0.481),
            new StemShape("dragonfruit_stem_wide", 0.818, 0.318), new StemShape("dragonfruit_stem_tall", 0.734, 0.496));
    /**
     * The 3D model each piece of fruit shows in place of a head. Each draws no more faces than the head it replaces (12),
     * and is one display, just as the head was.
     */
    private static final Map<ProduceType, FruitModel> FRUIT_MODELS = Map.ofEntries(
            Map.entry(ProduceType.GREEN_GRAPES, new FruitModel("crop_green_grapes", 1.6F, 0, 16, FruitAlign.TOP)),
            Map.entry(ProduceType.RED_GRAPES, new FruitModel("crop_red_grapes", 1.6F, 0, 16, FruitAlign.TOP)),
            Map.entry(ProduceType.KIWI, new FruitModel("crop_kiwi", 1F, 0, 16, FruitAlign.TOP)),
            Map.entry(ProduceType.BLUEBERRY, new FruitModel("crop_blueberry", 1.5F, 0, 16, FruitAlign.CENTER)),
            Map.entry(ProduceType.RASPBERRY, new FruitModel("crop_raspberry", 1.5F, 0, 16, FruitAlign.CENTER)),
            Map.entry(ProduceType.BLACKBERRY, new FruitModel("crop_blackberry", 1.5F, 0, 16, FruitAlign.CENTER)),
            Map.entry(ProduceType.STRAWBERRY, new FruitModel("crop_strawberry", 1.5F, 0, 16, FruitAlign.CENTER)),
            Map.entry(ProduceType.CABBAGE, new FruitModel("crop_cabbage", 1.25F, 0, 11, FruitAlign.BOTTOM)),
            Map.entry(ProduceType.LETTUCE, new FruitModel("crop_lettuce", 1.4F, 0, 10, FruitAlign.BOTTOM)),
            Map.entry(ProduceType.PINEAPPLE, new FruitModel("crop_pineapple", 1.3F, 0, 22, FruitAlign.BOTTOM)));

    private final Map<Offset, BlockData> blocks = new LinkedHashMap<>();
    private final List<Head> heads = new ArrayList<>();
    private final List<Display> displays = new ArrayList<>();
    /** How many pieces of fruit it shows among its displays, for a crop whose displays are not all fruit. */
    private int fruitCount;

    public Map<Offset, BlockData> getBlocks() {
        return blocks;
    }

    public List<Head> getHeads() {
        return heads;
    }

    public List<Display> getDisplays() {
        return displays;
    }

    public int getFruitCount() {
        return fruitCount;
    }

    /**
     * Provides every block the crop takes up, heads included.
     */
    public List<Offset> getOffsets() {
        List<Offset> offsets = new ArrayList<>(blocks.keySet());
        for (Head head : heads) {
            offsets.add(head.at());
        }
        return offsets;
    }

    /**
     * Determines if the block is a head of fruit, which is picked when broken.
     */
    public boolean isFruit(Offset offset) {
        for (Head head : heads) {
            if (head.at().equals(offset)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Works out what a crop looks like at a stage.
     *
     * @param seed The crop's seed, which decides its small differences, such as how many ears of corn it grows.
     * @param side For a stem, the side its fruit grows on, from 0 to 3.
     */
    public static CropLayout of(CropType type, int stage, long seed, int side) {
        CropLayout layout = new CropLayout();
        Random r = new Random(seed);
        Offset base = new Offset(0, 0, 0);
        switch (type) {
            case BLUEBERRY, RASPBERRY, BLACKBERRY, STRAWBERRY -> {
                // A small bush, a full bush, a few small berries, then many full-sized ones
                layout.blocks.put(base, berryBush(stage == 0 ? 0 : 1));
                if (stage >= 2) {
                    boolean full = stage >= 3;
                    int count = full ? type.getYieldMin() + r.nextInt(type.getYieldMax() - type.getYieldMin() + 1)
                            : 1 + r.nextInt(3);
                    for (int i = 0; i < count; i++) {
                        layout.berry(type.getYield(), inBushPoint(r), full ? 0.22F : 0.15F);
                    }
                }
            }
            case TOMATO -> layout = tomato(stage, -1);
            case BELL_PEPPER -> layout = pepper(stage, seed, defaultPieces(type, stage, seed, 0, 0));
            case CORN -> {
                int ears = 2 + r.nextInt(3);
                switch (stage) {
                    case 0 -> layout.blocks.put(base, pitcher(0));
                    case 1 -> layout.blocks.put(base, Material.SHORT_GRASS.createBlockData());
                    case 2 -> layout.blocks.put(base, half(Material.TALL_GRASS, Bisected.Half.BOTTOM));
                    default -> {
                        layout.blocks.put(base, half(Material.TALL_GRASS, Bisected.Half.BOTTOM));
                        layout.blocks.put(base.add(0, 1, 0), half(Material.TALL_GRASS, Bisected.Half.TOP));
                        if (stage >= 4) {
                            Material candle = stage == 4 ? Material.GREEN_CANDLE : stage == 5 ? Material.LIME_CANDLE
                                    : Material.YELLOW_CANDLE;
                            Candle data = (Candle) candle.createBlockData();
                            data.setCandles(stage == 4 ? 1 : ears);
                            data.setLit(false);
                            layout.blocks.put(base.add(0, 2, 0), data);
                        }
                    }
                }
            }
            case RICE -> layout.blocks.put(base, (stage == 0 ? Material.SHORT_GRASS : stage == 1 ? Material.FERN
                    : Material.TALL_DRY_GRASS).createBlockData());
            case ONION -> layout.blocks.put(base, pitcher(Math.min(stage, 2)));
            case GARLIC -> {
                // Short grass, then a seed pod among tufts of grass, which makes it bushier than an onion
                if (stage == 0) {
                    layout.blocks.put(base, Material.SHORT_GRASS.createBlockData());
                } else {
                    layout.blocks.put(base, pitcher(stage == 1 ? 0 : 1));
                    ItemStack grass = new ItemStack(Material.SHORT_GRASS);
                    int tufts = stage == 1 ? 2 : 4;
                    float scale = stage == 1 ? 0.55F : 0.7F;
                    List<BlockFace> sides = shuffled(r);
                    for (int i = 0; i < tufts; i++) {
                        BlockFace face = sides.get(i);
                        Vector at = new Vector(0.5 + face.getModX() * 0.22, scale * 0.5, 0.5 + face.getModZ() * 0.22);
                        // Two crossed sprites per tuft, like a placed plant
                        float yaw = r.nextInt(90);
                        layout.displays.add(new Display(at, grass, scale, false, yaw + 45));
                        layout.displays.add(new Display(at, grass, scale, false, yaw + 135));
                    }
                }
            }
            case SWEET_POTATO -> {
                // A beetroot plant, whose red-veined leaves are close to a real sweet potato's
                Ageable plant = (Ageable) Material.BEETROOTS.createBlockData();
                plant.setAge(Math.min(stage, plant.getMaximumAge()));
                layout.blocks.put(base, plant);
            }
            case CABBAGE, LETTUCE -> {
                // Short grass, with the head growing bigger among it until it is full-sized
                layout.blocks.put(base, Material.SHORT_GRASS.createBlockData());
                if (stage >= 1) {
                    float scale = new float[]{0.3F, 0.55F, 0.85F}[Math.min(stage, 3) - 1];
                    layout.displays.add(fruitDisplay(type.getYield(), new Vector(0.5, scale * 0.5, 0.5), scale, 0F));
                }
            }
            case CANTALOUPE -> {
                BlockFace face = SIDES[Math.floorMod(side, 4)];
                if (stage < 4) {
                    Ageable stem = (Ageable) Material.MELON_STEM.createBlockData();
                    stem.setAge(new int[]{0, 3, 5, 7}[stage]);
                    layout.blocks.put(base, stem);
                } else {
                    Directional stem = (Directional) Material.ATTACHED_MELON_STEM.createBlockData();
                    stem.setFacing(face);
                    layout.blocks.put(base, stem);
                    layout.heads.add(new Head(base.add(face.getModX(), 0, face.getModZ()),
                            ProduceHeads.get(type.getYield().getId()), ROTATIONS[r.nextInt(8)], false));
                }
            }
            case GREEN_GRAPES, RED_GRAPES, KIWI -> layout = vine(type, stage, seed, new Vine());
            case DRAGONFRUIT -> layout = dragonfruit(stage, seed);
            case COFFEE -> layout = coffee(stage, seed, defaultPieces(type, stage, seed, 0, 0));
            case PINEAPPLE -> {
                // A fern, then a + of azalea leaves, with a pineapple growing from mini to full-sized in grass on the middle one
                if (stage == 0) {
                    layout.blocks.put(base, Material.FERN.createBlockData());
                } else {
                    layout.blocks.put(base, shrubLeaves(Material.AZALEA_LEAVES));
                }
                if (stage >= 2) {
                    for (BlockFace face : SIDES) {
                        layout.blocks.put(base.add(face.getModX(), 0, face.getModZ()), shrubLeaves(Material.AZALEA_LEAVES));
                    }
                }
                if (stage >= 3) {
                    layout.blocks.put(base.add(0, 1, 0), Material.SHORT_GRASS.createBlockData());
                    float scale = stage == 3 ? 0.25F : stage == 4 ? 0.55F : 1F;
                    layout.displays.add(fruitDisplay(ProduceType.PINEAPPLE, new Vector(0.5, 1 + scale * 0.5, 0.5), scale, r.nextInt(360)));
                }
            }
        }
        layout.heads.removeIf(head -> Objects.isNull(head.texture()));
        return layout;
    }

    /**
     * One piece of fruit on a crop that grows and is picked and grows back on its own.
     *
     * @param stage -1 while it has not grown, or else the stage it has grown to: a pepper's colour from 2 (green) to 5
     * (red), or the coffee plant's ripe stage for a bean.
     * @param start When it reached its stage, or was picked.
     * @param picks How many times it has been picked.
     */
    public record Piece(int stage, long start, int picks) {

    }

    /**
     * Provides the pieces of fruit a crop has while nothing has been saved for them yet.
     */
    public static List<Piece> defaultPieces(CropType type, int stage, long seed, long start, int picks) {
        int count = type == CropType.BELL_PEPPER ? pepperFaces(type, seed).size() : coffeeSpots(type, seed).size();
        int grown = type == CropType.BELL_PEPPER ? (stage >= 2 ? stage : -1) : (stage >= type.getRipeStage() ? stage : -1);
        List<Piece> pieces = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            pieces.add(new Piece(grown, start, picks));
        }
        return pieces;
    }

    /**
     * Provides the sides of its leaf block a bell pepper plant grows its peppers on, one pepper on each.
     */
    public static List<BlockFace> pepperFaces(CropType type, long seed) {
        Random r = new Random(seed);
        int count = type.getYieldMin() + r.nextInt(Math.max(1, type.getYieldMax() - type.getYieldMin() + 1));
        return shuffled(r).subList(0, Math.min(4, count));
    }

    /**
     * Provides where each coffee bean shows on the sides of the plant's leaves.
     */
    public static List<Vector> coffeeSpots(CropType type, long seed) {
        Random r = new Random(seed);
        int count = type.getYieldMin() + r.nextInt(Math.max(1, type.getYieldMax() - type.getYieldMin() + 1));
        List<Vector> spots = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BlockFace face = SIDES[i % 4];
            double y = 1.15 + r.nextDouble() * 1.7;
            spots.add(new Vector(0.5 + face.getModX() * 0.56, y, 0.5 + face.getModZ() * 0.56));
        }
        return spots;
    }

    /**
     * Works out what a bell pepper plant looks like.
     */
    public static CropLayout pepper(int stage, long seed, List<Piece> pieces) {
        CropLayout layout = new CropLayout();
        Offset base = new Offset(0, 0, 0);
        layout.blocks.put(base, stage == 0 ? Material.JUNGLE_SAPLING.createBlockData() : shrubLeaves(Material.JUNGLE_LEAVES));
        if (stage == 0) {
            return layout;
        }
        List<BlockFace> faces = pepperFaces(CropType.BELL_PEPPER, seed);
        for (int i = 0; i < faces.size() && i < pieces.size(); i++) {
            if (pieces.get(i).stage() < 2) {
                continue;
            }
            String texture = ProduceHeads.get(pepperColour(pieces.get(i).stage()).getId());
            if (Objects.isNull(texture)) {
                texture = ProduceHeads.get(ProduceType.ORANGE_BELL_PEPPER.getId());
            }
            BlockFace face = faces.get(i);
            layout.heads.add(new Head(base.add(face.getModX(), 0, face.getModZ()), texture, face, true));
        }
        layout.heads.removeIf(head -> Objects.isNull(head.texture()));
        return layout;
    }

    /**
     * Works out what a coffee plant looks like.
     */
    public static CropLayout coffee(int stage, long seed, List<Piece> pieces) {
        CropLayout layout = new CropLayout();
        Offset base = new Offset(0, 0, 0);
        layout.blocks.put(base, Material.AZALEA.createBlockData());
        if (stage >= 1) {
            layout.blocks.put(base.add(0, 1, 0), shrubLeaves(Material.AZALEA_LEAVES));
        }
        if (stage >= 2) {
            layout.blocks.put(base.add(0, 2, 0), shrubLeaves(Material.AZALEA_LEAVES));
        }
        if (stage >= CropType.COFFEE.getRipeStage()) {
            ItemStack beans = new Produce(ProduceType.COFFEE_BEANS).getItem();
            List<Vector> spots = coffeeSpots(CropType.COFFEE, seed);
            for (int i = 0; i < spots.size() && i < pieces.size(); i++) {
                if (pieces.get(i).stage() >= 0) {
                    layout.displays.add(new Display(spots.get(i), beans, 0.35F));
                }
            }
        }
        return layout;
    }

    /**
     * Works out what a dragonfruit plant looks like: a cactus stalk whose four-ribbed stems arch out from its top and hang
     * back down, flowering and then fruiting on the outside of each stem's bend. Every stage from fully grown on keeps the
     * same stems, so its flowers turn into fruit in the same spots.
     */
    private static CropLayout dragonfruit(int stage, long seed) {
        CropLayout layout = new CropLayout();
        Random r = new Random(seed);
        int height = stage == 0 ? 1 : 2;
        for (int y = 0; y < height; y++) {
            layout.blocks.put(new Offset(0, y, 0), Material.CACTUS.createBlockData());
        }

        // Each stem is one model, reaching out from the top of the stalk and turned to its own side
        Vector top = new Vector(0.5, height, 0.5);
        int stems = stage == 0 ? 2 : stage == 1 ? 3 : 4 + r.nextInt(2);
        double firstYaw = r.nextDouble() * 360;
        List<Vector> bends = new ArrayList<>();
        for (int i = 0; i < stems; i++) {
            StemShape shape = stage < 2 ? YOUNG_STEM : GROWN_STEMS.get(r.nextInt(GROWN_STEMS.size()));
            float scale = (stage == 0 ? 0.6F : 1F) * (0.9F + r.nextFloat() * 0.2F);
            float yaw = (float) Math.toRadians(firstYaw + i * 360.0 / stems + r.nextInt(31) - 15);
            Quaternionf rotation = new Quaternionf().rotationY(yaw);
            layout.displays.add(new Display(top, modelItem(Material.CACTUS, shape.model()), scale, false, 0F, rotation));
            if (shape.hasBend()) {
                // On the outside of the bend, where the fruit grows out from the stem's edge
                Vector3f bend = rotation.transform(new Vector3f((float) (shape.bendOut() + DRAGONFRUIT_FRUIT_OUT) * scale,
                        (float) (shape.bendUp() + DRAGONFRUIT_FRUIT_UP) * scale, 0));
                bends.add(top.clone().add(new Vector(bend.x(), bend.y(), bend.z())));
            }
        }
        if (stage < 3 || bends.isEmpty()) {
            return layout;
        }

        Collections.shuffle(bends, r);
        CropType type = CropType.DRAGONFRUIT;
        int count = Math.min(bends.size(), type.getYieldMin() + r.nextInt(type.getYieldMax() - type.getYieldMin() + 1));
        if (stage == 3) {
            ItemStack flower = modelItem(Material.OXEYE_DAISY, "dragonfruit_flower");
            for (int i = 0; i < count; i++) {
                layout.displays.add(new Display(bends.get(i), flower, DRAGONFRUIT_FLOWER_SCALE, true));
            }
            return layout;
        }
        String texture = ProduceHeads.get(type.getYield().getId());
        ItemStack fruit = Objects.isNull(texture) ? new Produce(type.getYield()).getItem() : CropHeads.item(texture);
        for (int i = 0; i < count; i++) {
            // A head's centre sits a quarter of its size below the display, so it is raised to centre it on the spot
            Vector at = bends.get(i).clone().add(new Vector(0, DRAGONFRUIT_FRUIT_SCALE * 0.25, 0));
            layout.displays.add(new Display(at, fruit, DRAGONFRUIT_FRUIT_SCALE, false, r.nextInt(360)));
        }
        layout.fruitCount = count;
        return layout;
    }

    /**
     * Provides an item that only ever shows a model of the resource pack in a display, such as a dragonfruit stem.
     *
     * @param fallback What shows without the resource pack.
     * @param model The model's name.
     */
    private static ItemStack modelItem(Material fallback, String model) {
        ItemStack item = new ItemStack(fallback);
        item.setData(DataComponentTypes.ITEM_MODEL, new NamespacedKey("aranarthcore", model));
        return item;
    }

    /**
     * Works out what a tomato plant looks like.
     *
     * @param lower The stage of the bush at the bottom: 0 small, 1 large, 2 ripe.
     * @param upper The stage of the bush on top of it: -1 not grown yet, 1 large, 2 ripe.
     */
    public static CropLayout tomato(int lower, int upper) {
        CropLayout layout = new CropLayout();
        layout.blocks.put(new Offset(0, 0, 0), berryBush(lower <= 0 ? 0 : lower == 1 ? 1 : 3));
        if (upper >= 1) {
            layout.blocks.put(new Offset(0, 1, 0), berryBush(upper == 1 ? 1 : 3));
        }
        return layout;
    }

    /**
     * Works out what a vine looks like, involving the leaves over the trellis and the fruits hanging from it.
     */
    public static CropLayout vine(CropType type, int stage, long seed, Vine vine) {
        CropLayout layout = new CropLayout();
        layout.blocks.put(new Offset(0, 0, 0), (stage == 0 ? Material.SHORT_GRASS : Material.FERN).createBlockData());
        for (Vine.Leaf leaf : vine.getLeaves()) {
            layout.blocks.put(leaf.at(), shrubLeaves(Material.JUNGLE_LEAVES));
            if (Objects.isNull(leaf.face())) {
                continue;
            }
            for (int k = 0; k < leaf.slots().size(); k++) {
                if (leaf.slots().get(k) == 0) {
                    layout.berry(type.getYield(), fruitSpot(type, seed, leaf, k), fruitScale(type));
                }
            }
        }
        return layout;
    }

    private static float fruitScale(CropType type) {
        return type == CropType.KIWI ? 0.3F : 0.4F;
    }

    /**
     * Provides where a piece of fruit on a vine's leaf shows, which always stays the same for that leaf and piece.
     *
     * @param slot Which piece of fruit on the leaf.
     */
    public static Vector fruitSpot(CropType type, long seed, Vine.Leaf leaf, int slot) {
        Offset at = leaf.at();
        Random r = new Random(seed * 31 + (at.x() * 73856093L ^ at.y() * 19349663L ^ at.z() * 83492791L) * 7 + slot);
        float scale = fruitScale(type);
        double a = 0.22 + r.nextDouble() * 0.56;
        double b = 0.22 + r.nextDouble() * 0.56;
        BlockFace face = leaf.face();
        if (face == BlockFace.DOWN) {
            // Hanging, touching the bottom of the leaf
            return new Vector(at.x() + a, at.y() - 0.01, at.z() + b);
        }
        if (face == BlockFace.UP) {
            return new Vector(at.x() + a, at.y() + 1 + scale * 0.5, at.z() + b);
        }
        double top = at.y() + scale * 0.5 + r.nextDouble() * (0.92 - scale * 0.5);
        return new Vector(at.x() + (face.getModX() != 0 ? 0.5 + face.getModX() * 0.6 : a), top,
                at.z() + (face.getModZ() != 0 ? 0.5 + face.getModZ() * 0.6 : b));
    }

    /**
     * Provides the colour a bell pepper has ripened to at a stage: green, then yellow, orange and red.
     */
    public static ProduceType pepperColour(int stage) {
        return switch (stage) {
            case 3 -> ProduceType.YELLOW_BELL_PEPPER;
            case 4 -> ProduceType.ORANGE_BELL_PEPPER;
            case 5 -> ProduceType.RED_BELL_PEPPER;
            default -> ProduceType.GREEN_BELL_PEPPER;
        };
    }

    private void berry(ProduceType type, Vector at, float scale) {
        displays.add(fruitDisplay(type, at, scale, 0F));
    }

    /**
     * Provides the display of a piece of fruit, showing its 3D model where it has one, or else its head.
     *
     * @param at Where a head's display goes: a head hangs below it, so its top is at this spot. A vine's fruit keeps its
     * top there too, a bush's berry is centred on it, and produce sits on the ground the head sat on.
     * @param scale The head's scale, of which the head is half as big.
     * @param yaw The direction it is turned to, in degrees.
     */
    private static Display fruitDisplay(ProduceType type, Vector at, float scale, float yaw) {
        FruitModel model = FRUIT_MODELS.get(type);
        if (Objects.isNull(model)) {
            String texture = ProduceHeads.get(type.getId());
            ItemStack item = Objects.isNull(texture) ? new Produce(type).getItem() : CropHeads.item(texture);
            return new Display(at, item, scale, false, yaw);
        }

        // A model is centred on its display, its 16 units as big as the display's scale
        float modelScale = 0.5F * scale * model.size();
        double low = (model.low() - 8) / 16 * modelScale;
        double high = (model.high() - 8) / 16 * modelScale;
        double y = switch (model.align()) {
            case TOP -> at.getY() - high;
            case CENTER -> at.getY() - (low + high) / 2;
            case BOTTOM -> at.getY() - 0.5 * scale - low;
        };
        return new Display(new Vector(at.getX(), y, at.getZ()), modelItem(type.getBaseMaterial(), model.model()), modelScale, false, yaw);
    }

    /**
     * Provides a spot inside a bush, on one of the two crossed planes its leaves are drawn on, so its berries grow from
     * within the bush instead of floating around it.
     */
    private static Vector inBushPoint(Random r) {
        double along = -0.36 + r.nextDouble() * 0.72;
        double y = 0.2 + r.nextDouble() * 0.6;
        // Just in front of or behind the leaves, so they never cut through the berry
        double out = r.nextBoolean() ? 0.06 : -0.06;
        int diagonal = r.nextBoolean() ? 1 : -1;
        double half = Math.sqrt(0.5);
        return new Vector(0.5 + (along + out) * half, y, 0.5 + diagonal * (along - out) * half);
    }

    private static List<BlockFace> shuffled(Random r) {
        List<BlockFace> sides = new ArrayList<>(List.of(SIDES));
        Collections.shuffle(sides, r);
        return sides;
    }

    private static BlockData berryBush(int age) {
        Ageable bush = (Ageable) Material.SWEET_BERRY_BUSH.createBlockData();
        bush.setAge(age);
        return bush;
    }

    private static BlockData pitcher(int age) {
        Ageable crop = (Ageable) Material.PITCHER_CROP.createBlockData();
        crop.setAge(age);
        return crop;
    }

    private static BlockData half(Material material, Bisected.Half half) {
        Bisected data = (Bisected) material.createBlockData();
        data.setHalf(half);
        return data;
    }

    private static BlockData vineTip() {
        Ageable vine = (Ageable) Material.TWISTING_VINES.createBlockData();
        vine.setAge(vine.getMaximumAge());
        return vine;
    }

    private static BlockData vineLeaves() {
        return shrubLeaves(Material.JUNGLE_LEAVES);
    }

    private static BlockData shrubLeaves(Material material) {
        Leaves leaves = (Leaves) material.createBlockData();
        leaves.setPersistent(true);
        return leaves;
    }

    /**
     * The shape of one dragonfruit stem: its model, and where it bends over to hang down, as how far out from the stalk
     * and up from the stalk's top it is in blocks, or 0 and 0 if it is too short to bend.
     */
    private record StemShape(String model, double bendOut, double bendUp) {

        boolean hasBend() {
            return bendOut > 0;
        }
    }

    /**
     * The 3D model a piece of fruit shows, and how it sits where the head it replaces sat.
     *
     * @param model The model's name in the resource pack.
     * @param size How big it is next to the head, where 1 makes its 16 model units as big as the head.
     * @param low The lowest point of the model, in model units.
     * @param high The highest point of the model, in model units.
     * @param align How it lines up with the head's spot.
     */
    private record FruitModel(String model, float size, double low, double high, FruitAlign align) {

    }

    /**
     * Lines a fruit model up with the spot of the head it replaces.
     */
    private enum FruitAlign {
        /** Its top at the head's top, so a vine's fruit still hangs from the leaf. */
        TOP,
        /** Centred on the spot, for berries growing inside a bush. */
        CENTER,
        /** Its bottom on the ground the head sat on, for produce. */
        BOTTOM
    }
}
