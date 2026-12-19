package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.PlacedFoodType;
import com.aearost.aranarthcore.items.Plate;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

import static com.aearost.aranarthcore.objects.CustomKeys.PLATE;
import static com.aearost.aranarthcore.objects.CustomKeys.PLATE_DYE;

/**
 * Handles Plates: their style and crafting, placing them, putting up to 4 foods on them, eating from them,
 * breaking them, and throwing glazed Plates like a frisbee. Feeding, build checks and the per-chunk cap are shared with
 * every placed food through {@link PlacedFoodUtils}.
 *
 * <p>A placed Plate is an interaction entity, which players click, an item display of the Plate, and one item display
 * per food on it. All of them are tagged with the block the Plate sits in. The interaction holds the exact Plate and the
 * exact foods on it, so nothing is kept in memory.
 */
public class PlateUtils {

    /** The value of a glazed Plate's {@code plate} key. */
    public static final String GLAZED = "glazed";
    /** The value of an Unglazed Plate's {@code plate} key. */
    public static final String UNGLAZED = "unglazed";
    /** Marks every entity of a placed Plate, holding the x,y,z of the block it sits in. */
    public static final NamespacedKey PLATE_KEY = new NamespacedKey("aranarthcore", "placed_plate");
    /** The exact Plate that was placed, kept on its interaction entity. */
    private static final NamespacedKey ITEM_KEY = new NamespacedKey("aranarthcore", "plate_item");
    /** Marks a Plate placed in Creative mode, which never drops. */
    private static final NamespacedKey CREATIVE_KEY = new NamespacedKey("aranarthcore", "plate_creative");
    /** The exact foods on a Plate, in the order they were put on it. */
    private static final NamespacedKey FOODS_KEY = new NamespacedKey("aranarthcore", "plate_foods");
    /** For each food on a Plate, whether it was put there in Creative mode, so it never drops. */
    private static final NamespacedKey FOOD_CREATIVE_KEY = new NamespacedKey("aranarthcore", "plate_food_creative");
    /** For each food on a Plate, how many bites were taken out of it. */
    private static final NamespacedKey FOOD_BITES_KEY = new NamespacedKey("aranarthcore", "plate_food_bites");
    /** Marks the display of a food on a Plate, apart from the Plate's own display. */
    private static final NamespacedKey SLOT_KEY = new NamespacedKey("aranarthcore", "plate_slot");
    /** The way the foods on a Plate are turned, picked by whoever put the first one on it. */
    private static final NamespacedKey FOOD_YAW_KEY = new NamespacedKey("aranarthcore", "plate_food_yaw");
    /** Marks a thrown Plate's projectile and spinning display. */
    private static final NamespacedKey FRISBEE_KEY = new NamespacedKey("aranarthcore", "plate_frisbee");
    private static final String SHERD_SUFFIX = "_POTTERY_SHERD";
    private static final String DYE_SUFFIX = "_DYE";
    private static final String LEGACY_PREFIX = "LEGACY_";
    private static final int MAX_FOODS = 4;
    private static final float WIDTH = 0.75F; // 12 pixels
    private static final float HEIGHT = 0.15F;
    /** How high the foods lie, just above the 1 pixel thick Plate. */
    private static final double FOOD_HEIGHT = 1.0 / 16 + 0.01;
    /** Where each food lies for 1 to 4 foods, as x,z offsets from the Plate's middle: centred, halves, triangle, quarters. */
    private static final double[][][] LAYOUTS = {
            {{0, 0}},
            {{-0.165, 0}, {0.165, 0}},
            {{0, -0.15}, {-0.1575, 0.1425}, {0.1575, 0.1425}},
            {{-0.1575, -0.1575}, {0.1575, -0.1575}, {-0.1575, 0.1575}, {0.1575, 0.1575}}
    };
    /** The size of each food for 1 to 4 foods, about a campfire item. */
    private static final float[] FOOD_SCALES = {0.39F, 0.33F, 0.3F, 0.3F};
    /** The glaze brightens the paint a touch, close to how it looked unfired. */
    private static final double GLAZE_BRIGHTEN = 1.04;
    /** The glaze makes the paint a little bolder than it was unfired. */
    private static final double GLAZE_SATURATION = 1.12;
    private static final double FRESH_PAINT_BOOST = 1.08;
    private static final double LIGHT_PAINT = 200;
    private static final double LIGHT_MOTIF_DARKEN = 0.72;
    /** The bare glaze and raw clay colours, which a solid Plate's paint lets show through a little. */
    private static final double[] GLAZE_COLOUR = {238, 236, 229};
    private static final double[] CLAY_COLOUR = {216, 208, 194};
    private static final double SOLID_SHOW_THROUGH = 0.12;
    /** A solid Plate's motif is a deeper shade of its colour. */
    private static final double SOLID_MOTIF_DARKEN = 0.55;
    /** Below this lightness a solid Plate is too dark for a deeper motif, so its motif is lighter instead. */
    private static final double DARK_PAINT = 60;
    private static final double DARK_MOTIF_LIGHTEN = 0.45;
    private static final int BREAK_PARTICLES = 12;
    private static final double DEFAULT_FRISBEE_DAMAGE = 4.0;
    private static final double DEFAULT_FRISBEE_KNOCKBACK = 0.6;
    private static final double DEFAULT_FRISBEE_SPEED = 2.0;
    private static final double DEFAULT_FRISBEE_RANGE = 27;
    private static final double DEFAULT_FRISBEE_CURVE = 0.012;
    private static final int DEFAULT_FRISBEE_COOLDOWN = 10;
    /** How much speed a frisbee keeps once it has flown its range, after which it drops. */
    private static final double SPENT_SPEED = 0.25;
    private static final float SPIN_PER_TICK = 0.7F; // Radians
    /** Raises the Plate's model, which sits at the bottom of its block, to the middle of the thrown projectile. */
    private static final float DISC_LIFT = 0.47F;

    /**
     * Determines if the item is a Plate, glazed or not.
     *
     * @param item The item.
     * @return True if the item is a Plate.
     */
    public static boolean isPlate(ItemStack item) {
        return Objects.nonNull(item) && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(PLATE);
    }

    /**
     * Determines if the item is a glazed Plate, which can be placed and thrown.
     *
     * @param item The item.
     * @return True if the item is a glazed Plate.
     */
    public static boolean isGlazed(ItemStack item) {
        return isPlate(item) && GLAZED.equals(item.getItemMeta().getPersistentDataContainer().get(PLATE, PersistentDataType.STRING));
    }

    /**
     * Provides the name of a Plate, such as "Unglazed Red Angler Plate" or "Solid Blue Plate".
     *
     * @param glazed True for a glazed Plate.
     * @param dye The dye colour, or null if undyed.
     * @param sherd The sherd motif, or null if it has none.
     * @param solid True if the whole Plate is painted, false if only its rim is.
     * @return The name, with colour codes.
     */
    public static String getName(boolean glazed, DyeColor dye, String sherd, boolean solid) {
        String key = glazed ? "plate.name" : "plate.name_unglazed";
        if (Objects.isNull(dye)) {
            return Lang.getDefault(key);
        }
        String colour = Lang.getDefault("plate.colour_" + dye.name().toLowerCase(Locale.ROOT));
        if (Objects.isNull(sherd)) {
            return Lang.getDefault(key + (solid ? "_solid" : "_dyed"), "colour", colour);
        }
        return Lang.getDefault(key + (solid ? "_solid_motif" : "_motif"), "colour", colour, "sherd", Lang.getDefault("plate.sherd_" + sherd));
    }

    /**
     * Provides what the Plate's item models read: the model to use, and the colours of its paint (the rim, or the whole
     * Plate when solid) and its motif. The held and placed models share it.
     *
     * @param glazed True for a glazed Plate.
     * @param dye The dye colour, or null if undyed.
     * @param sherd The sherd motif, or null if it has none.
     * @param solid True if the whole Plate is painted, false if only its rim is.
     * @return The custom model data.
     */
    public static CustomModelData getModelData(boolean glazed, DyeColor dye, String sherd, boolean solid) {
        String variant = Objects.isNull(dye) ? "blank" : (Objects.isNull(sherd) ? "plain" : sherd);
        if (Objects.nonNull(dye) && solid) {
            variant = Objects.isNull(sherd) ? "solid" : "solid_" + sherd;
        }
        CustomModelData.Builder builder = CustomModelData.customModelData().addString((glazed ? GLAZED : UNGLAZED) + "_" + variant);
        if (Objects.isNull(dye)) {
            return builder.build();
        }

        Color base = dye.getColor();
        double[] paint = {base.getRed(), base.getGreen(), base.getBlue()};
        for (int i = 0; i < paint.length; i++) {
            paint[i] = Math.min(255, paint[i] * (glazed ? GLAZE_BRIGHTEN : FRESH_PAINT_BOOST));
        }
        double lightness = 0.3 * paint[0] + 0.59 * paint[1] + 0.11 * paint[2];
        if (glazed) {
            // Fired paint keeps its unglazed colour but comes out a little bolder and cleaner
            for (int i = 0; i < paint.length; i++) {
                paint[i] = Math.max(0, Math.min(255, lightness + (paint[i] - lightness) * GLAZE_SATURATION));
            }
        }
        if (solid) {
            return addSolidColours(builder, paint, glazed ? GLAZE_COLOUR : CLAY_COLOUR);
        }
        // A very light paint would vanish on the white well, so its motif is drawn a shade darker
        double motifShade = lightness > LIGHT_PAINT ? LIGHT_MOTIF_DARKEN : 1;
        return builder.addColor(toColor(paint, 1)).addColor(toColor(paint, motifShade)).build();
    }

    /**
     * Adds a solid Plate's colours: the paint over the whole Plate, with a little of the glaze or clay showing through,
     * and its motif a deeper shade, or a lighter one when the paint is too dark to go deeper.
     */
    private static CustomModelData addSolidColours(CustomModelData.Builder builder, double[] paint, double[] base) {
        double[] body = new double[paint.length];
        for (int i = 0; i < paint.length; i++) {
            body[i] = paint[i] + (base[i] - paint[i]) * SOLID_SHOW_THROUGH;
        }
        double lightness = 0.3 * body[0] + 0.59 * body[1] + 0.11 * body[2];
        double[] motif = new double[body.length];
        for (int i = 0; i < body.length; i++) {
            motif[i] = lightness < DARK_PAINT ? body[i] + (255 - body[i]) * DARK_MOTIF_LIGHTEN : body[i] * SOLID_MOTIF_DARKEN;
        }
        return builder.addColor(toColor(body, 1)).addColor(toColor(motif, 1)).build();
    }

    private static Color toColor(double[] rgb, double shade) {
        return Color.fromRGB((int) Math.round(rgb[0] * shade), (int) Math.round(rgb[1] * shade), (int) Math.round(rgb[2] * shade));
    }

    /**
     * Provides the result of customizing an Unglazed Plate in a crafting grid: one undyed Unglazed Plate with one dye
     * colours its rim, 2 of the same dye colour the whole Plate, and adding one Pottery Sherd too adds the sherd's motif
     * in that colour. A dyed Plate cannot be dyed again.
     *
     * @param matrix The crafting grid.
     * @return The customized Unglazed Plate, or null if the grid holds anything else.
     */
    public static ItemStack getCraftResult(ItemStack[] matrix) {
        ItemStack plate = null;
        DyeColor dye = null;
        int dyes = 0;
        String sherd = null;
        for (ItemStack item : matrix) {
            if (Objects.isNull(item) || item.isEmpty()) {
                continue;
            }
            if (isPlate(item)) {
                if (Objects.nonNull(plate) || isGlazed(item) || item.getItemMeta().getPersistentDataContainer().has(PLATE_DYE)) {
                    return null;
                }
                plate = item;
            } else if (Objects.nonNull(getDye(item.getType())) && !CustomItemUtils.isCustomItem(item)) {
                DyeColor colour = getDye(item.getType());
                if (dyes == 2 || (Objects.nonNull(dye) && dye != colour)) {
                    return null;
                }
                dye = colour;
                dyes++;
            } else if (Objects.nonNull(getSherd(item.getType())) && !CustomItemUtils.isCustomItem(item)) {
                if (Objects.nonNull(sherd)) {
                    return null;
                }
                sherd = getSherd(item.getType());
            } else {
                return null;
            }
        }
        if (Objects.isNull(plate) || Objects.isNull(dye)) {
            return null;
        }
        return new Plate(false, dye, sherd, dyes == 2).getItem();
    }

    /**
     * Provides the dye colour of a dye.
     *
     * @param material The material.
     * @return The colour, or null if the material is not a dye.
     */
    public static DyeColor getDye(Material material) {
        if (!material.name().endsWith(DYE_SUFFIX) || material.name().startsWith(LEGACY_PREFIX)) {
            return null;
        }
        String colour = material.name().substring(0, material.name().length() - DYE_SUFFIX.length());
        for (DyeColor dye : DyeColor.values()) {
            if (dye.name().equals(colour)) {
                return dye;
            }
        }
        return null;
    }

    /**
     * Provides the motif id of a Pottery Sherd, such as "angler".
     *
     * @param material The material.
     * @return The motif id, or null if the material is not a Pottery Sherd.
     */
    public static String getSherd(Material material) {
        if (!material.name().endsWith(SHERD_SUFFIX) || material.name().startsWith(LEGACY_PREFIX)) {
            return null;
        }
        return material.name().substring(0, material.name().length() - SHERD_SUFFIX.length()).toLowerCase(Locale.ROOT);
    }

    /**
     * Provides every Pottery Sherd motif id.
     *
     * @return The motif ids.
     */
    public static List<String> getSherds() {
        List<String> sherds = new ArrayList<>();
        for (Material material : Material.values()) {
            String sherd = getSherd(material);
            if (Objects.nonNull(sherd)) {
                sherds.add(sherd);
            }
        }
        return sherds;
    }

    /**
     * Provides the item the display of a placed or thrown Plate shows: the same Plate, with its 3D model.
     */
    private static ItemStack getPlacedItem(ItemStack plate) {
        ItemStack item = plate.asOne();
        item.setData(DataComponentTypes.ITEM_MODEL, new NamespacedKey("aranarthcore", "placed_plate"));
        return item;
    }

    /**
     * Places the glazed Plate in the player's hand against the clicked block, if it fits there and the player may build
     * there. Exactly one Plate is taken, or none in Creative mode.
     *
     * @param player The player placing it.
     * @param clicked The block that was right-clicked.
     * @param face The face of the block that was clicked.
     * @param hand The hand holding the Plate.
     * @return True if the Plate was placed.
     */
    public static boolean place(Player player, Block clicked, BlockFace face, EquipmentSlot hand) {
        Block target = BlockPositionUtils.isOpenSpace(clicked) ? clicked : clicked.getRelative(face);
        if (!BlockPositionUtils.isOpenSpace(target) || !PlacedFoodUtils.isSupported(target) || PlacedFoodUtils.isOccupied(target)) {
            return false;
        }

        ItemStack held = player.getInventory().getItem(hand);
        ItemStack placed = held.asOne();
        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        Location location = target.getLocation().add(0.5, 0, 0.5);
        Interaction interaction = target.getWorld().createEntity(location, Interaction.class);
        interaction.setInteractionWidth(WIDTH);
        interaction.setInteractionHeight(HEIGHT);
        interaction.setResponsive(true);
        interaction.setPersistent(true);
        PersistentDataContainer container = interaction.getPersistentDataContainer();
        container.set(PLATE_KEY, PersistentDataType.STRING, BlockPositionUtils.toTag(target));
        container.set(ITEM_KEY, PersistentDataType.BYTE_ARRAY, placed.serializeAsBytes());
        if (creative) {
            container.set(CREATIVE_KEY, PersistentDataType.BOOLEAN, true);
        }
        EntityPlaceEvent event = new EntityPlaceEvent(interaction, player, clicked, face, hand);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled() || PlacedFoodUtils.isChunkFull(player, target.getChunk(), 1)) {
            return false;
        }

        if (!target.isEmpty()) {
            target.setType(Material.AIR);
        }
        target.getWorld().addEntity(interaction);
        Location displayLocation = target.getLocation().add(0.5, 0.5, 0.5);
        // An item display shows its model turned half way round, so the player's own facing turns the Plate towards them
        displayLocation.setYaw(Math.round(player.getYaw() / 90) * 90F);
        displayLocation.setPitch(0);
        ItemDisplay display = target.getWorld().spawn(displayLocation, ItemDisplay.class, spawned -> {
            spawned.setItemStack(getPlacedItem(placed));
            spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            spawned.setPersistent(true);
            spawned.getPersistentDataContainer().set(PLATE_KEY, PersistentDataType.STRING, BlockPositionUtils.toTag(target));
        });
        DisplayCapUtils.track(display);

        if (!creative) {
            held.setAmount(held.getAmount() - 1);
        }
        player.swingHand(hand);
        target.getWorld().playSound(location, Sound.BLOCK_DECORATED_POT_PLACE, SoundCategory.BLOCKS, 1F, 1.2F);
        PlacedFoodUtils.markUsed(player);
        return true;
    }

    /**
     * Handles a player right-clicking a placed Plate with their main hand: a food that fits in hand is put on it, an empty
     * hand eats the food being looked at, and sneaking with an empty hand takes the last food back.
     *
     * @param player The player.
     * @param interaction The Plate's interaction entity.
     */
    public static void interact(Player player, Interaction interaction) {
        Block block = getBlock(interaction);
        if (Objects.isNull(block)) {
            return;
        }

        ItemStack hand = player.getInventory().getItemInMainHand();
        // A cup clicked onto a Plate stands in the corner looked at
        if (DrinkwareUtils.isDrinkware(hand)) {
            DrinkwareUtils.placeBesidePlate(player, block, EquipmentSlot.HAND);
            return;
        }
        if (hand.isEmpty()) {
            if (AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
                takeBack(player, interaction, block);
            } else {
                eat(player, interaction, block);
            }
            return;
        }
        PlacedFoodType type = PlacedFoodType.of(hand);
        if (Objects.nonNull(type) && type.fitsOnPlate()) {
            addFood(player, interaction, block, hand, type);
        }
    }

    private static void addFood(Player player, Interaction interaction, Block block, ItemStack hand, PlacedFoodType type) {
        List<byte[]> foods = getFoods(interaction);
        if (foods.size() >= MAX_FOODS || !PlacedFoodUtils.canBuild(player, block)
                || PlacedFoodUtils.isChunkFull(player, block.getChunk(), 1)) {
            return;
        }

        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        // The first food faces the player who puts it on, and the rest are turned from it
        if (foods.isEmpty()) {
            interaction.getPersistentDataContainer().set(FOOD_YAW_KEY, PersistentDataType.FLOAT, Math.round((player.getYaw() + 180) / 90) * 90F);
        }
        foods.add(hand.asOne().serializeAsBytes());
        List<Boolean> creativeFlags = getCreativeFlags(interaction);
        creativeFlags.add(creative);
        List<Integer> bites = getFoodBites(interaction);
        bites.add(0);
        save(interaction, foods, creativeFlags, bites);
        if (!creative) {
            hand.setAmount(hand.getAmount() - 1);
        }
        player.swingMainHand();
        block.getWorld().playSound(interaction.getLocation(), Sound.BLOCK_DECORATED_POT_INSERT, SoundCategory.BLOCKS, 1F, 1.2F);
        PlacedFoodUtils.markUsed(player);
        layout(block, interaction);
    }

    /**
     * Takes a bite of the food on the Plate that the player looks at. Works at full hunger, like every placed food.
     */
    private static void eat(Player player, Interaction interaction, Block block) {
        List<byte[]> foods = getFoods(interaction);
        if (foods.isEmpty()) {
            return;
        }

        int slot = getLookedAtSlot(player, interaction, foods.size());
        ItemStack food = ItemStack.deserializeBytes(foods.get(slot));
        PlacedFoodType type = PlacedFoodType.of(food);
        if (Objects.isNull(type)) {
            return;
        }
        List<Integer> bites = getFoodBites(interaction);
        if (!PlacedFoodUtils.feed(player, type, food, bites.get(slot))) {
            return;
        }

        PlacedFoodUtils.playBite(interaction.getLocation().add(0, FOOD_HEIGHT, 0), food);
        PlacedFoodUtils.markUsed(player);
        List<Boolean> creativeFlags = getCreativeFlags(interaction);
        int taken = bites.get(slot) + 1;
        if (taken < type.getBites()) {
            bites.set(slot, taken);
            save(interaction, foods, creativeFlags, bites);
            return;
        }

        PlacedFoodUtils.dropLeftover(interaction.getLocation().add(0, FOOD_HEIGHT, 0), type, creativeFlags.get(slot));
        foods.remove(slot);
        creativeFlags.remove(slot);
        bites.remove(slot);
        save(interaction, foods, creativeFlags, bites);
        layout(block, interaction);
    }

    /**
     * Finds the food the player looks at, by where their line of sight meets the top of the Plate.
     */
    private static int getLookedAtSlot(Player player, Interaction interaction, int count) {
        double[] point = getLookedAtPoint(player, interaction.getLocation(), FOOD_HEIGHT);
        if (Objects.isNull(point)) {
            return count - 1;
        }
        double x = point[0];
        double z = point[1];
        int best = count - 1;
        double bestDistance = Double.MAX_VALUE;
        double[][] layout = LAYOUTS[count - 1];
        for (int i = 0; i < count; i++) {
            double gap = Math.pow(layout[i][0] - x, 2) + Math.pow(layout[i][1] - z, 2);
            if (gap < bestDistance) {
                bestDistance = gap;
                best = i;
            }
        }
        return best;
    }

    /**
     * Finds where the player's line of sight meets a flat surface, such as the top of a Plate.
     *
     * @param player The player.
     * @param center The middle of the surface.
     * @param height How far above the middle the surface lies, in blocks.
     * @return The x and z offsets from the middle, or null if the player looks level and never meets it.
     */
    public static double[] getLookedAtPoint(Player player, Location center, double height) {
        Location eye = player.getEyeLocation();
        Vector look = eye.getDirection();
        if (Math.abs(look.getY()) < 1.0E-4) {
            return null;
        }
        double distance = (center.getY() + height - eye.getY()) / look.getY();
        return new double[]{eye.getX() + look.getX() * distance - center.getX(), eye.getZ() + look.getZ() * distance - center.getZ()};
    }

    /**
     * Gives the last food put on the Plate back to the player. Food put there in Creative mode is simply removed.
     */
    private static void takeBack(Player player, Interaction interaction, Block block) {
        List<byte[]> foods = getFoods(interaction);
        if (foods.isEmpty() || !PlacedFoodUtils.canBuild(player, block)) {
            return;
        }

        int last = foods.size() - 1;
        ItemStack food = ItemStack.deserializeBytes(foods.remove(last));
        List<Boolean> creativeFlags = getCreativeFlags(interaction);
        boolean creative = creativeFlags.remove(last);
        List<Integer> bites = getFoodBites(interaction);
        int taken = bites.remove(last);
        save(interaction, foods, creativeFlags, bites);
        // A food that was bitten into cannot be taken back whole, so it is only removed
        if (!creative && taken == 0) {
            for (ItemStack leftover : player.getInventory().addItem(food).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }
        player.swingMainHand();
        block.getWorld().playSound(interaction.getLocation(), Sound.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.6F, 1.2F);
        PlacedFoodUtils.markUsed(player);
        layout(block, interaction);
    }

    /**
     * Breaks a placed Plate that a player punched, if they may build there.
     *
     * @param player The player breaking it.
     * @param interaction The Plate's interaction entity.
     */
    public static void punch(Player player, Interaction interaction) {
        Block block = getBlock(interaction);
        if (Objects.isNull(block) || !PlacedFoodUtils.canBuild(player, block)) {
            return;
        }

        breakPlate(block, player);
    }

    /**
     * Breaks the Plate in the block, if there is one, such as when the block under it was broken.
     *
     * @param block The block.
     */
    public static void breakIfPlaced(Block block) {
        if (hasPlate(block)) {
            breakPlate(block, null);
        }
    }

    /**
     * Breaks the Plate in the block, dropping the Plate and every whole food on it. Players in Creative mode get nothing,
     * and nothing placed in Creative mode ever drops.
     *
     * @param block The block.
     * @param player The player breaking it, or null if it broke on its own.
     */
    private static void breakPlate(Block block, Player player) {
        Interaction interaction = findInteraction(block);
        if (Objects.isNull(interaction)) {
            return;
        }

        boolean creativeBreaker = Objects.nonNull(player) && player.getGameMode() == GameMode.CREATIVE;
        Location center = interaction.getLocation().add(0, FOOD_HEIGHT, 0);
        ItemStack plate = getPlate(interaction);
        List<byte[]> foods = getFoods(interaction);
        List<Boolean> creativeFlags = getCreativeFlags(interaction);
        List<Integer> bites = getFoodBites(interaction);
        boolean creativePlate = interaction.getPersistentDataContainer().has(CREATIVE_KEY);
        remove(block);

        block.getWorld().playSound(center, Sound.BLOCK_DECORATED_POT_BREAK, SoundCategory.BLOCKS, 1F, 1.2F);
        block.getWorld().spawnParticle(Particle.ITEM, center, BREAK_PARTICLES, 0.2, 0.05, 0.2, 0.08, plate.asOne());
        if (creativeBreaker) {
            return;
        }
        for (int i = 0; i < foods.size(); i++) {
            if (!creativeFlags.get(i) && bites.get(i) == 0) {
                block.getWorld().dropItemNaturally(center, ItemStack.deserializeBytes(foods.get(i)));
            }
        }
        if (!creativePlate) {
            block.getWorld().dropItemNaturally(center, plate);
        }
    }

    /**
     * Slides the Plate in the block, with every food on it, so its middle lies the given distance from the middle of the
     * block, such as away from a cup standing in a corner. Nothing happens if no Plate is there.
     *
     * @param block The block.
     * @param offsetX How far east the Plate's middle lies from the block's, in blocks.
     * @param offsetZ How far south the Plate's middle lies from the block's, in blocks.
     */
    public static void slide(Block block, double offsetX, double offsetZ) {
        Interaction interaction = findInteraction(block);
        if (Objects.isNull(interaction)) {
            return;
        }

        Location target = block.getLocation().add(0.5 + offsetX, 0, 0.5 + offsetZ);
        double moveX = target.getX() - interaction.getX();
        double moveZ = target.getZ() - interaction.getZ();
        for (Entity entity : findEntities(block)) {
            entity.teleport(entity.getLocation().add(moveX, 0, moveZ));
        }
    }

    /**
     * Shows the foods on a Plate where they lie for their count: 1 centred, 2 in halves, 3 in a triangle, 4 in quarters.
     */
    private static void layout(Block block, Interaction interaction) {
        for (Entity entity : findEntities(block)) {
            if (entity.getPersistentDataContainer().has(SLOT_KEY)) {
                entity.remove();
            }
        }

        List<byte[]> foods = getFoods(interaction);
        if (!foods.isEmpty()) {
            double[][] layout = LAYOUTS[foods.size() - 1];
            float scale = FOOD_SCALES[foods.size() - 1];
            float yaw = interaction.getPersistentDataContainer().getOrDefault(FOOD_YAW_KEY, PersistentDataType.FLOAT, 0F);
            for (int i = 0; i < foods.size(); i++) {
                Location location = interaction.getLocation().add(layout[i][0], FOOD_HEIGHT, layout[i][1]);
                ItemDisplay display = PlacedFoodUtils.spawnFlatDisplay(location, ItemStack.deserializeBytes(foods.get(i)), scale, yaw + i * 90F,
                        PLATE_KEY, block);
                display.getPersistentDataContainer().set(SLOT_KEY, PersistentDataType.INTEGER, i);
                DisplayCapUtils.track(display);
            }
        }
        DisplayCapUtils.queueRefresh(block.getChunk());
    }

    /**
     * Throws one glazed Plate from the player's hand like a frisbee. It spins as it flies, curves a little as if caught by
     * the wind, and drops once it has flown its range. It shatters on whatever it hits.
     *
     * @param player The player throwing it.
     * @param hand The hand holding the Plate.
     */
    public static void throwPlate(Player player, EquipmentSlot hand) {
        ItemStack held = player.getInventory().getItem(hand);
        if (player.hasCooldown(held)) {
            return;
        }

        FileConfiguration config = AranarthCore.getInstance().getConfig();
        double speed = config.getDouble("plates.frisbee.speed", DEFAULT_FRISBEE_SPEED);
        double range = config.getDouble("plates.frisbee.range", DEFAULT_FRISBEE_RANGE);
        double curve = config.getDouble("plates.frisbee.curve", DEFAULT_FRISBEE_CURVE);
        ItemStack thrown = held.asOne();
        Snowball projectile = player.launchProjectile(Snowball.class, player.getEyeLocation().getDirection().multiply(speed));
        projectile.setItem(thrown);
        // The spinning display is what players see
        projectile.setVisibleByDefault(false);
        projectile.setPersistent(false);
        projectile.setSilent(true);
        projectile.getPersistentDataContainer().set(FRISBEE_KEY, PersistentDataType.BYTE_ARRAY, thrown.serializeAsBytes());
        ItemDisplay disc = projectile.getWorld().spawn(projectile.getLocation(), ItemDisplay.class, spawned -> {
            spawned.setItemStack(getPlacedItem(thrown));
            spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            spawned.setPersistent(false);
            spawned.setInterpolationDuration(1);
            spawned.setTeleportDuration(1);
            spawned.getPersistentDataContainer().set(FRISBEE_KEY, PersistentDataType.BYTE_ARRAY, thrown.serializeAsBytes());
        });

        if (player.getGameMode() != GameMode.CREATIVE) {
            held.setAmount(held.getAmount() - 1);
        }
        player.setCooldown(thrown, config.getInt("plates.frisbee.cooldown-ticks", DEFAULT_FRISBEE_COOLDOWN));
        player.swingHand(hand);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_SNOWBALL_THROW, SoundCategory.PLAYERS, 0.8F, 0.6F);

        Location start = projectile.getLocation();
        double side = ThreadLocalRandom.current().nextBoolean() ? 1 : -1;
        new BukkitRunnable() {
            private boolean spent = false;
            private float angle = 0;

            @Override
            public void run() {
                // A frisbee that hit something, left the loaded world or lost its thrower is simply gone, never dropped
                if (!projectile.isValid() || !player.isOnline() || !projectile.getLocation().isChunkLoaded()) {
                    projectile.remove();
                    disc.remove();
                    cancel();
                    return;
                }
                Vector velocity = projectile.getVelocity();
                if (!spent && projectile.getLocation().distance(start) >= range) {
                    spent = true;
                    projectile.setVelocity(velocity.multiply(SPENT_SPEED));
                } else if (!spent) {
                    Vector across = new Vector(-velocity.getZ(), 0, velocity.getX());
                    if (across.lengthSquared() > 1.0E-6) {
                        projectile.setVelocity(velocity.add(across.normalize().multiply(curve * side)));
                    }
                }
                // The disc follows the hidden projectile, as clients that cannot see a vehicle never move its passengers
                disc.teleport(projectile.getLocation());
                angle += SPIN_PER_TICK;
                disc.setInterpolationDelay(0);
                disc.setTransformation(new Transformation(new Vector3f(0, DISC_LIFT, 0), new Quaternionf(new AxisAngle4f(angle, 0, 1, 0)),
                        new Vector3f(1, 1, 1), new Quaternionf()));
            }
        }.runTaskTimer(AranarthCore.getInstance(), 1L, 1L);
    }

    /**
     * Shatters a thrown Plate on whatever it hit, hurting and knocking back a player or mob it hit where they may be hurt.
     * The Plate is gone for good.
     *
     * @param e The event.
     */
    public static void shatter(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Snowball projectile)) {
            return;
        }
        byte[] bytes = projectile.getPersistentDataContainer().get(FRISBEE_KEY, PersistentDataType.BYTE_ARRAY);
        if (Objects.isNull(bytes)) {
            return;
        }

        e.setCancelled(true);
        ItemStack plate = ItemStack.deserializeBytes(bytes);
        Location location = projectile.getLocation();
        if (e.getHitEntity() instanceof LivingEntity target && projectile.getShooter() instanceof Player thrower && target != thrower) {
            hit(thrower, projectile, target);
        }
        // Its disc is removed with it on the next tick
        projectile.remove();
        location.getWorld().playSound(location, Sound.BLOCK_DECORATED_POT_SHATTER, SoundCategory.PLAYERS, 1F, 1.2F);
        location.getWorld().spawnParticle(Particle.ITEM, location, BREAK_PARTICLES, 0.15, 0.15, 0.15, 0.1, plate);
    }

    /**
     * Hurts the target as a thrown item, so PvP, mob and arena rules apply, and knocks it back if it was hurt.
     */
    private static void hit(Player thrower, Snowball projectile, LivingEntity target) {
        FileConfiguration config = AranarthCore.getInstance().getConfig();
        double before = target.getHealth() + target.getAbsorptionAmount();
        DamageSource source = DamageSource.builder(DamageType.THROWN).withCausingEntity(thrower).withDirectEntity(projectile).build();
        target.damage(config.getDouble("plates.frisbee.damage", DEFAULT_FRISBEE_DAMAGE), source);
        if (!target.isValid() || target.getHealth() + target.getAbsorptionAmount() >= before) {
            return;
        }

        Vector direction = projectile.getVelocity().setY(0);
        if (direction.lengthSquared() < 1.0E-6) {
            return;
        }
        direction.normalize();
        // Knockback pushes away from the given direction, so it is given the way the Plate came from
        target.knockback(config.getDouble("plates.frisbee.knockback", DEFAULT_FRISBEE_KNOCKBACK), -direction.getX(), -direction.getZ());
    }

    /**
     * Determines if the entity is part of a thrown Plate.
     *
     * @param entity The entity.
     * @return True if the entity is a thrown Plate's projectile or display.
     */
    public static boolean isFrisbee(Entity entity) {
        return entity.getPersistentDataContainer().has(FRISBEE_KEY);
    }

    /**
     * Determines if a placed Plate sits in the block.
     *
     * @param block The block.
     * @return True if a Plate sits in the block.
     */
    public static boolean hasPlate(Block block) {
        return Objects.nonNull(findInteraction(block));
    }

    /**
     * Determines if the entity is part of a placed Plate.
     *
     * @param entity The entity.
     * @return True if the entity is a Plate's interaction or one of its displays.
     */
    public static boolean isPlacedPlate(Entity entity) {
        return entity.getPersistentDataContainer().has(PLATE_KEY, PersistentDataType.STRING);
    }

    /**
     * Provides how many foods are on a placed Plate.
     *
     * @param interaction The Plate's interaction entity.
     * @return The number of foods.
     */
    public static int getFoodCount(Interaction interaction) {
        return getFoods(interaction).size();
    }

    private static List<byte[]> getFoods(Interaction interaction) {
        return new ArrayList<>(interaction.getPersistentDataContainer().getOrDefault(FOODS_KEY,
                PersistentDataType.LIST.byteArrays(), List.of()));
    }

    private static List<Boolean> getCreativeFlags(Interaction interaction) {
        return new ArrayList<>(interaction.getPersistentDataContainer().getOrDefault(FOOD_CREATIVE_KEY,
                PersistentDataType.LIST.booleans(), List.of()));
    }

    private static List<Integer> getFoodBites(Interaction interaction) {
        return new ArrayList<>(interaction.getPersistentDataContainer().getOrDefault(FOOD_BITES_KEY,
                PersistentDataType.LIST.integers(), List.of()));
    }

    private static void save(Interaction interaction, List<byte[]> foods, List<Boolean> creativeFlags, List<Integer> bites) {
        PersistentDataContainer container = interaction.getPersistentDataContainer();
        container.set(FOODS_KEY, PersistentDataType.LIST.byteArrays(), foods);
        container.set(FOOD_CREATIVE_KEY, PersistentDataType.LIST.booleans(), creativeFlags);
        container.set(FOOD_BITES_KEY, PersistentDataType.LIST.integers(), bites);
    }

    private static ItemStack getPlate(Interaction interaction) {
        byte[] bytes = interaction.getPersistentDataContainer().get(ITEM_KEY, PersistentDataType.BYTE_ARRAY);
        return Objects.isNull(bytes) ? new Plate(true, null, null, false).getItem() : ItemStack.deserializeBytes(bytes);
    }

    private static void remove(Block block) {
        for (Entity entity : findEntities(block)) {
            entity.remove();
        }
        DisplayCapUtils.queueRefresh(block.getChunk());
    }

    /**
     * Provides the block a Plate entity sits in.
     */
    private static Block getBlock(Entity entity) {
        return BlockPositionUtils.fromTag(entity.getWorld(), entity.getPersistentDataContainer().get(PLATE_KEY, PersistentDataType.STRING));
    }

    private static Interaction findInteraction(Block block) {
        for (Entity entity : findEntities(block)) {
            if (entity instanceof Interaction interaction) {
                return interaction;
            }
        }
        return null;
    }

    /**
     * Finds every entity of the Plate in the block.
     */
    private static Collection<Entity> findEntities(Block block) {
        String tag = BlockPositionUtils.toTag(block);
        return block.getWorld().getNearbyEntities(block.getLocation().add(0.5, 0.5, 0.5), 0.5, 0.5, 0.5,
                entity -> tag.equals(entity.getPersistentDataContainer().get(PLATE_KEY, PersistentDataType.STRING)));
    }
}
