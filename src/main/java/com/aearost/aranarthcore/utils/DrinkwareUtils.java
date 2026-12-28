package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.DrinkwareType;
import com.aearost.aranarthcore.enums.PlacedFoodType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.PotionContents;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import io.papermc.paper.registry.keys.SoundEventKeys;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.DRINKWARE;
import static com.aearost.aranarthcore.objects.CustomKeys.DRINKWARE_DRINK;

/**
 * Handles drinking cups such as a Wine Glass: filling them with a potion or brew, in a crafting grid or by pouring onto a
 * placed cup, drinking from them in hand or where they stand, and placing and breaking them.
 *
 * <p>A placed cup is a placed food of type {@link PlacedFoodType#DRINKWARE}, so it shares the placed food entities, build
 * checks, Dominion permission and per-chunk cap. Its interaction also holds the cup's type and the drink inside it. A cup
 * stands in the middle of its block, or in the corner looked at when the block already holds a Plate, which then slides
 * away from it. Only one cup stands beside a Plate. Drinking gives the drink's full effect through the same path as a
 * placed potion, and the empty cup stays where it is.
 */
public class DrinkwareUtils {

    /** The type id of a placed cup, kept on its interaction entity. */
    private static final NamespacedKey CUP_KEY = new NamespacedKey("aranarthcore", "placed_cup");
    /** The exact potion or brew in a placed cup, kept on its interaction entity. Missing when the cup is empty. */
    private static final NamespacedKey DRINK_KEY = new NamespacedKey("aranarthcore", "placed_cup_drink");
    /** Marks a drink poured in Creative mode, which never drops, as it was never taken from anyone. */
    private static final NamespacedKey DRINK_CREATIVE_KEY = new NamespacedKey("aranarthcore", "placed_cup_drink_creative");
    private static final float PIXEL = 1F / 16;
    /** How far a Plate slides away from a cup standing beside it. */
    private static final double PLATE_SLIDE = 2.0 / 16;
    /** How high the top of a Plate lies, where the player's line of sight picks the corner. */
    private static final double PLATE_TOP = 1.0 / 16;
    /** How long drinking from a full cup in hand takes, as long as a potion. */
    private static final float DRINK_SECONDS = 1.6F;
    private static final int BREAK_PARTICLES = 8;
    /** How far an item display turns the model it shows, in degrees. */
    private static final int DISPLAY_TURN = 180;
    /** The liquid colour of a drink with no potion contents, the vanilla water colour. */
    private static final Color DEFAULT_LIQUID = Color.fromRGB(0x385DC6);

    /**
     * Determines if the item is a drinking cup, empty or full.
     *
     * @param item The item.
     * @return True if the item is a cup.
     */
    public static boolean isDrinkware(ItemStack item) {
        return Objects.nonNull(getType(item));
    }

    /**
     * Provides the type of a cup.
     *
     * @param item The item.
     * @return The cup's type, or null if the item is not a cup.
     */
    public static DrinkwareType getType(ItemStack item) {
        if (Objects.isNull(item) || !item.hasItemMeta()) {
            return null;
        }
        return DrinkwareType.fromId(item.getItemMeta().getPersistentDataContainer().get(DRINKWARE, PersistentDataType.STRING));
    }

    /**
     * Provides the potion or brew a cup holds.
     *
     * @param item The cup.
     * @return The drink, or null if the cup is empty or the item is not a cup.
     */
    public static ItemStack getDrink(ItemStack item) {
        if (!isDrinkware(item)) {
            return null;
        }
        byte[] bytes = item.getItemMeta().getPersistentDataContainer().get(DRINKWARE_DRINK, PersistentDataType.BYTE_ARRAY);
        return Objects.isNull(bytes) ? null : ItemStack.deserializeBytes(bytes);
    }

    /**
     * Determines if the item is a cup holding a drink.
     *
     * @param item The item.
     * @return True if the item is a full cup.
     */
    public static boolean isFull(ItemStack item) {
        return Objects.nonNull(getDrink(item));
    }

    /**
     * Determines if the item can be poured into a cup: a drinkable potion, a Water Bottle or a BreweryX brew. Splash and
     * Lingering Potions cannot.
     *
     * @param item The item.
     * @return True if the item is a drink.
     */
    public static boolean isDrink(ItemStack item) {
        PlacedFoodType type = PlacedFoodType.of(item);
        return type == PlacedFoodType.POTION || type == PlacedFoodType.BREW;
    }

    /**
     * Provides a copy of the cup holding the given drink, or emptied, keeping everything else about it, such as a name
     * given in an anvil. A full cup is drunk from the hand like a potion, never stacks, shows the same effects and lore
     * as its drink, and shows the drink's colour in its held model.
     *
     * @param cup The cup.
     * @param drink The drink to hold, or null to empty it.
     * @return The filled or emptied cup.
     */
    public static ItemStack fill(ItemStack cup, ItemStack drink) {
        ItemStack item = cup.asOne();
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer container = meta.getPersistentDataContainer();
        if (Objects.isNull(drink)) {
            container.remove(DRINKWARE_DRINK);
            meta.lore(null);
            item.setItemMeta(meta);
            item.resetData(DataComponentTypes.MAX_STACK_SIZE);
            item.unsetData(DataComponentTypes.CONSUMABLE);
            item.unsetData(DataComponentTypes.CUSTOM_MODEL_DATA);
            item.unsetData(DataComponentTypes.POTION_CONTENTS);
            item.resetData(DataComponentTypes.TOOLTIP_DISPLAY);
            return item;
        }

        ItemStack held = drink.asOne();
        container.set(DRINKWARE_DRINK, PersistentDataType.BYTE_ARRAY, held.serializeAsBytes());
        // The cup shows exactly what the drink shows: its effects as a potion lists them, and a brew's own lore
        meta.lore(held.hasItemMeta() ? held.getItemMeta().lore() : null);
        item.setItemMeta(meta);
        PotionContents contents = held.getData(DataComponentTypes.POTION_CONTENTS);
        if (Objects.nonNull(contents)) {
            item.setData(DataComponentTypes.POTION_CONTENTS, contents);
        }
        TooltipDisplay tooltip = held.getData(DataComponentTypes.TOOLTIP_DISPLAY);
        if (Objects.nonNull(tooltip)) {
            item.setData(DataComponentTypes.TOOLTIP_DISPLAY, tooltip);
        }
        item.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        item.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable().consumeSeconds(DRINK_SECONDS).animation(ItemUseAnimation.DRINK)
                .sound(SoundEventKeys.ENTITY_GENERIC_DRINK).hasConsumeParticles(false).build());
        // Flag 0 switches the held model to its full look, and colour 0 tints its liquid
        item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addFlag(true).addColor(getLiquidColor(held)).build());
        return item;
    }

    /**
     * Provides the colour of a drink's liquid, as the vanilla potion bottle shows it.
     *
     * @param drink The potion or brew.
     * @return The colour.
     */
    public static Color getLiquidColor(ItemStack drink) {
        PotionContents contents = drink.getData(DataComponentTypes.POTION_CONTENTS);
        return Objects.isNull(contents) ? DEFAULT_LIQUID : contents.computeEffectiveColor();
    }

    /**
     * Drinks a full cup held in hand once its drinking time is over, giving the drink's full effect as a placed cup does
     * and leaving the empty cup in hand. A synthetic consume of the drink itself is never fired, as the potion pouch would
     * refill it.
     *
     * @param e The event.
     */
    public static void drinkFromHand(PlayerItemConsumeEvent e) {
        ItemStack drink = getDrink(e.getItem());
        if (Objects.isNull(drink)) {
            return;
        }

        // The cup carries the drink's potion contents for its tooltip, which vanilla would also apply, so the drink is
        // always given here instead and the cup emptied by hand
        e.setCancelled(true);
        Player player = e.getPlayer();
        PlacedFoodType type = PlacedFoodType.of(drink);
        if (Objects.isNull(type) || !PlacedFoodUtils.feed(player, type, drink, 0)) {
            return;
        }
        if (player.getGameMode() != GameMode.CREATIVE) {
            player.getInventory().setItem(e.getHand(), fill(e.getItem(), null));
        }
    }

    /**
     * Provides the result of filling a cup in a crafting grid: one empty cup and one drinkable potion or brew, and
     * nothing else.
     *
     * @param matrix The crafting grid.
     * @return The full cup, or null if the grid holds anything else.
     */
    public static ItemStack getFillResult(ItemStack[] matrix) {
        ItemStack cup = null;
        ItemStack drink = null;
        for (ItemStack item : matrix) {
            if (Objects.isNull(item) || item.isEmpty()) {
                continue;
            }
            if (isDrinkware(item) && !isFull(item) && Objects.isNull(cup)) {
                cup = item;
            } else if (isDrink(item) && Objects.isNull(drink)) {
                drink = item;
            } else {
                return null;
            }
        }
        if (Objects.isNull(cup) || Objects.isNull(drink)) {
            return null;
        }
        return fill(cup, drink);
    }

    /**
     * Gives back the Glass Bottle left after filling a cup in a crafting grid, as pouring a potion leaves one.
     *
     * @param player The player who filled the cup.
     */
    public static void giveBackBottle(HumanEntity player) {
        for (ItemStack leftover : player.getInventory().addItem(new ItemStack(Material.GLASS_BOTTLE)).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    /**
     * Places the cup in the player's hand against the clicked block: in the middle of an open block, or in the corner
     * looked at of a block holding a Plate. A full cup is placed too, and drunk when the player clicks the air.
     *
     * @param player The player placing it.
     * @param clicked The block that was right-clicked.
     * @param face The face of the block that was clicked.
     * @param hand The hand holding the cup.
     * @return True if the cup was placed.
     */
    public static boolean place(Player player, Block clicked, BlockFace face, EquipmentSlot hand) {
        Block target = BlockPositionUtils.isOpenSpace(clicked) ? clicked : clicked.getRelative(face);
        if (PlateUtils.hasPlate(target)) {
            return placeBesidePlate(player, target, hand);
        }
        if (!canPlace(player, hand) || !BlockPositionUtils.isOpenSpace(target) || !PlacedFoodUtils.isSupported(target)
                || PlacedFoodUtils.isOccupied(target)) {
            return false;
        }

        return spawn(player, target, clicked, face, hand, 0, 0);
    }

    /**
     * Places the cup in the player's hand in the corner of the Plate's block that they look at, if the cup is small
     * enough for a corner and no cup stands there yet. The Plate then slides away from it.
     *
     * @param player The player placing it.
     * @param block The block holding the Plate.
     * @param hand The hand holding the cup.
     * @return True if the cup was placed.
     */
    public static boolean placeBesidePlate(Player player, Block block, EquipmentSlot hand) {
        DrinkwareType type = getType(player.getInventory().getItem(hand));
        if (Objects.isNull(type) || !type.isCornerAllowed() || !canPlace(player, hand) || Objects.nonNull(PlacedFoodUtils.findInteraction(block))) {
            return false;
        }

        double[] point = PlateUtils.getLookedAtPoint(player, block.getLocation().add(0.5, 0, 0.5), PLATE_TOP);
        int cornerX = Objects.nonNull(point) && point[0] < 0 ? -1 : 1;
        int cornerZ = Objects.nonNull(point) && point[1] < 0 ? -1 : 1;
        if (!spawn(player, block, block.getRelative(BlockFace.DOWN), BlockFace.UP, hand, cornerX, cornerZ)) {
            return false;
        }
        PlateUtils.slide(block, -cornerX * PLATE_SLIDE, -cornerZ * PLATE_SLIDE);
        return true;
    }

    /**
     * Determines if the item in the player's hand is a cup that can be placed. Full cups place too, as clicking a block
     * places one and clicking the air drinks it.
     */
    private static boolean canPlace(Player player, EquipmentSlot hand) {
        return isDrinkware(player.getInventory().getItem(hand));
    }

    /**
     * Spawns the cup's entities in the block, in its middle or in the given corner, if the player may build there and the
     * chunk has room. Exactly one cup is taken, or none in Creative mode. A corner of -1 is the west or north half, 1 the
     * east or south half, and 0 the middle.
     */
    private static boolean spawn(Player player, Block target, Block clicked, BlockFace face, EquipmentSlot hand, int cornerX, int cornerZ) {
        ItemStack held = player.getInventory().getItem(hand);
        DrinkwareType type = getType(held);
        ItemStack drink = getDrink(held);
        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        Placement placement = new Placement(type, getYaw(player, target, type, cornerX, cornerZ), cornerX, cornerZ);
        Location location = target.getLocation().add(0.5 + placement.centerX(), 0, 0.5 + placement.centerZ());
        Interaction interaction = target.getWorld().createEntity(location, Interaction.class);
        interaction.setInteractionWidth(placement.width());
        interaction.setInteractionHeight(type.getHeight() * type.getScale() * PIXEL);
        PlacedFoodUtils.tag(interaction, target, PlacedFoodType.DRINKWARE, fill(held, null), creative);
        PersistentDataContainer container = interaction.getPersistentDataContainer();
        container.set(CUP_KEY, PersistentDataType.STRING, type.getId());
        if (Objects.nonNull(drink)) {
            container.set(DRINK_KEY, PersistentDataType.BYTE_ARRAY, drink.serializeAsBytes());
            if (creative) {
                container.set(DRINK_CREATIVE_KEY, PersistentDataType.BOOLEAN, true);
            }
        }
        // Every Dominion, plot, shop island, spawn and visitor rule already guards entities being placed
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
        ItemDisplay display = target.getWorld().spawn(displayLocation, ItemDisplay.class, spawned -> {
            spawned.setItemStack(getModelItem(type, drink));
            spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            spawned.setTransformation(placement.transformation());
            PlacedFoodUtils.setupDisplay(spawned, PlacedFoodUtils.FOOD_KEY, target);
        });
        DisplayCapUtils.track(display);

        if (!creative) {
            held.setAmount(held.getAmount() - 1);
        }
        player.swingHand(hand);
        target.getWorld().playSound(location, type.getPlaceSound(), SoundCategory.BLOCKS, 1F, 1F);
        PlacedFoodUtils.markUsed(player);
        return true;
    }

    /**
     * Picks the way the cup is turned: its front towards the player, as near as it can be. A cup with a handle standing
     * in a corner keeps its handle facing out of the block, as it may hang over into the next one.
     */
    private static int getYaw(Player player, Block block, DrinkwareType type, int cornerX, int cornerZ) {
        double toPlayerX = player.getX() - (block.getX() + 0.5);
        double toPlayerZ = player.getZ() - (block.getZ() + 0.5);
        int best = 0;
        double bestFacing = -Double.MAX_VALUE;
        for (int yaw = 0; yaw < 360; yaw += 90) {
            int handleX = cos(yaw);
            int handleZ = sin(yaw);
            boolean corner = cornerX != 0;
            if (corner && type.isHandled() && !(handleX == cornerX && handleZ == 0) && !(handleZ == cornerZ && handleX == 0)) {
                continue;
            }
            // The front of a model faces south, turned with the yaw like any entity
            double facing = -sin(yaw) * toPlayerX + cos(yaw) * toPlayerZ;
            if (facing > bestFacing) {
                bestFacing = facing;
                best = yaw;
            }
        }
        return best;
    }

    private static int cos(int yaw) {
        return switch (yaw) {
            case 0 -> 1;
            case 180 -> -1;
            default -> 0;
        };
    }

    private static int sin(int yaw) {
        return switch (yaw) {
            case 90 -> 1;
            case 270 -> -1;
            default -> 0;
        };
    }

    /**
     * Provides the item the display of a placed cup shows: its full model with the drink's colour copied over for the
     * liquid's tint, or its empty model.
     */
    private static ItemStack getModelItem(DrinkwareType type, ItemStack drink) {
        ItemStack item = new ItemStack(Material.PAPER);
        String stage = Objects.isNull(drink) ? "1" : "0";
        item.setData(DataComponentTypes.ITEM_MODEL, new NamespacedKey("aranarthcore", "placed_" + type.getId() + "_" + stage));
        if (Objects.nonNull(drink)) {
            PotionContents contents = drink.getData(DataComponentTypes.POTION_CONTENTS);
            if (Objects.nonNull(contents)) {
                item.setData(DataComponentTypes.POTION_CONTENTS, contents);
            }
        }
        return item;
    }

    /**
     * Handles a player right-clicking a placed cup: a full cup is poured into a Glass Bottle or empty cup in hand, or else
     * drunk with the drink's full effect, leaving the empty cup standing. An empty cup is filled from a potion or brew in
     * hand, which gives back a Glass Bottle.
     *
     * @param player The player.
     * @param interaction The cup's interaction entity.
     * @param block The block the cup stands in.
     */
    public static void use(Player player, Interaction interaction, Block block) {
        PersistentDataContainer container = interaction.getPersistentDataContainer();
        DrinkwareType type = DrinkwareType.fromId(container.get(CUP_KEY, PersistentDataType.STRING));
        if (Objects.isNull(type)) {
            return;
        }

        ItemStack held = player.getInventory().getItemInMainHand();
        byte[] bytes = container.get(DRINK_KEY, PersistentDataType.BYTE_ARRAY);
        if (Objects.nonNull(bytes) && canHoldDrink(held)) {
            pourIntoHand(player, interaction, block, type, ItemStack.deserializeBytes(bytes));
            return;
        }
        if (Objects.nonNull(bytes)) {
            ItemStack drink = ItemStack.deserializeBytes(bytes);
            PlacedFoodType drinkType = PlacedFoodType.of(drink);
            if (Objects.isNull(drinkType) || !PlacedFoodUtils.feed(player, drinkType, drink, 0)) {
                return;
            }
            container.remove(DRINK_KEY);
            container.remove(DRINK_CREATIVE_KEY);
            showModel(block, type, null);
            PlacedFoodUtils.playBite(interaction.getLocation().add(0, interaction.getInteractionHeight() / 2, 0), drink);
            PlacedFoodUtils.markUsed(player);
            return;
        }

        if (!isDrink(held) || !PlacedFoodUtils.canBuild(player, block)) {
            return;
        }
        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        container.set(DRINK_KEY, PersistentDataType.BYTE_ARRAY, held.asOne().serializeAsBytes());
        if (creative) {
            container.set(DRINK_CREATIVE_KEY, PersistentDataType.BOOLEAN, true);
        }
        showModel(block, type, held);
        if (!creative) {
            if (held.getAmount() == 1) {
                player.getInventory().setItemInMainHand(new ItemStack(Material.GLASS_BOTTLE));
            } else {
                held.setAmount(held.getAmount() - 1);
                giveBackBottle(player);
            }
        }
        player.swingMainHand();
        block.getWorld().playSound(interaction.getLocation(), Sound.ITEM_BOTTLE_EMPTY, SoundCategory.PLAYERS, 1F, 1F);
        PlacedFoodUtils.markUsed(player);
    }

    /**
     * Determines if the item can take the drink from a placed cup: a plain Glass Bottle or an empty cup.
     */
    private static boolean canHoldDrink(ItemStack item) {
        if (isDrinkware(item)) {
            return !isFull(item);
        }
        return item.getType() == Material.GLASS_BOTTLE && Objects.isNull(CustomItemUtils.getIdentityKey(item));
    }

    /**
     * Pours a placed cup's drink into the Glass Bottle or empty cup in the player's main hand, leaving the placed cup
     * empty. One item of a stack is filled and the rest stay in hand. A drink poured in Creative mode can only be taken in
     * Creative mode, so it never reaches Survival.
     */
    private static void pourIntoHand(Player player, Interaction interaction, Block block, DrinkwareType type, ItemStack drink) {
        PersistentDataContainer container = interaction.getPersistentDataContainer();
        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        if (!PlacedFoodUtils.canBuild(player, block) || (container.has(DRINK_CREATIVE_KEY) && !creative)) {
            return;
        }

        ItemStack held = player.getInventory().getItemInMainHand();
        ItemStack filled = isDrinkware(held) ? fill(held, drink) : drink.asOne();
        container.remove(DRINK_KEY);
        container.remove(DRINK_CREATIVE_KEY);
        showModel(block, type, null);
        if (held.getAmount() == 1) {
            player.getInventory().setItemInMainHand(filled);
        } else {
            held.setAmount(held.getAmount() - 1);
            for (ItemStack leftover : player.getInventory().addItem(filled).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }
        player.swingMainHand();
        block.getWorld().playSound(interaction.getLocation(), Sound.ITEM_BOTTLE_FILL, SoundCategory.PLAYERS, 1F, 1F);
        PlacedFoodUtils.markUsed(player);
    }

    private static void showModel(Block block, DrinkwareType type, ItemStack drink) {
        ItemDisplay display = PlacedFoodUtils.findDisplay(block);
        if (Objects.nonNull(display)) {
            display.setItemStack(getModelItem(type, drink));
        }
    }

    /**
     * Breaks a placed cup, dropping the cup with whatever drink is left in it, as one full cup, so nothing more comes out
     * than went in. Nothing placed in Creative mode drops, and a drink poured in Creative mode is lost. A Plate the cup
     * stood beside slides back to the middle of its block.
     *
     * @param block The block the cup stands in.
     * @param interaction The cup's interaction entity.
     * @param drop True if the cup may drop, false when a player in Creative mode broke it.
     */
    public static void breakCup(Block block, Interaction interaction, boolean drop) {
        PersistentDataContainer container = interaction.getPersistentDataContainer();
        DrinkwareType type = DrinkwareType.fromId(container.get(CUP_KEY, PersistentDataType.STRING));
        byte[] bytes = container.get(DRINK_KEY, PersistentDataType.BYTE_ARRAY);
        boolean drinkCreative = container.has(DRINK_CREATIVE_KEY);
        boolean creative = PlacedFoodUtils.isCreativePlaced(interaction);
        ItemStack cup = PlacedFoodUtils.getItem(interaction);
        Location center = interaction.getLocation().add(0, interaction.getInteractionHeight() / 2, 0);
        PlacedFoodUtils.remove(block);
        PlateUtils.slide(block, 0, 0);

        Sound sound = Objects.isNull(type) ? Sound.BLOCK_GLASS_BREAK : type.getBreakSound();
        block.getWorld().playSound(center, sound, SoundCategory.BLOCKS, 1F, 1F);
        block.getWorld().spawnParticle(Particle.ITEM, center, BREAK_PARTICLES, 0.1, 0.05, 0.1, 0.05, cup);
        if (!drop || creative) {
            return;
        }
        ItemStack drink = Objects.isNull(bytes) || drinkCreative ? null : ItemStack.deserializeBytes(bytes);
        block.getWorld().dropItemNaturally(center, fill(cup, drink));
    }

    /**
     * Holds where a placed cup stands and how it is turned: its display's transformation and the box players click.
     *
     * @param type The cup.
     * @param yaw The way the cup is turned, a multiple of 90.
     * @param cornerX -1 for the west half, 1 for the east half, 0 for the middle.
     * @param cornerZ -1 for the north half, 1 for the south half, 0 for the middle.
     */
    private record Placement(DrinkwareType type, int yaw, int cornerX, int cornerZ) {

        /**
         * Provides the cup's turned body bounds in model pixels from the middle of the block: min x, max x, min z, max z.
         */
        private double[] bounds() {
            double minX = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE;
            double minZ = Double.MAX_VALUE;
            double maxZ = -Double.MAX_VALUE;
            for (int x : new int[]{type.getMinX(), type.getMaxX()}) {
                for (int z : new int[]{type.getMinZ(), type.getMaxZ()}) {
                    double turnedX = (x - 8) * cos(yaw) - (z - 8) * sin(yaw);
                    double turnedZ = (x - 8) * sin(yaw) + (z - 8) * cos(yaw);
                    minX = Math.min(minX, turnedX);
                    maxX = Math.max(maxX, turnedX);
                    minZ = Math.min(minZ, turnedZ);
                    maxZ = Math.max(maxZ, turnedZ);
                }
            }
            return new double[]{minX, maxX, minZ, maxZ};
        }

        /**
         * Provides how far the model is moved from the middle of the block, in blocks, so its body sits flush with the
         * corner's two edges.
         */
        private double shift(int corner, double min, double max) {
            if (corner == 0) {
                return 0;
            }
            return corner > 0 ? 0.5 - max * type.getScale() * PIXEL : -0.5 - min * type.getScale() * PIXEL;
        }

        private double shiftX() {
            double[] bounds = bounds();
            return shift(cornerX, bounds[0], bounds[1]);
        }

        private double shiftZ() {
            double[] bounds = bounds();
            return shift(cornerZ, bounds[2], bounds[3]);
        }

        private double centerX() {
            double[] bounds = bounds();
            return shiftX() + (bounds[0] + bounds[1]) / 2 * type.getScale() * PIXEL;
        }

        private double centerZ() {
            double[] bounds = bounds();
            return shiftZ() + (bounds[2] + bounds[3]) / 2 * type.getScale() * PIXEL;
        }

        private float width() {
            double[] bounds = bounds();
            return (float) (Math.max(bounds[1] - bounds[0], bounds[3] - bounds[2]) * type.getScale() * PIXEL);
        }

        /**
         * Provides the display's transformation: turned, scaled with its base kept on the ground, and moved into its
         * corner. The display itself is never turned, so the move is in world directions.
         */
        private Transformation transformation() {
            float scale = type.getScale();
            Vector3f translation = new Vector3f((float) shiftX(), -0.5F + 0.5F * scale, (float) shiftZ());
            // An item display shows its model turned half way round, so it is turned back to face the way picked
            Quaternionf rotation = new Quaternionf(new AxisAngle4f((float) Math.toRadians(-(yaw + DISPLAY_TURN)), 0, 1, 0));
            return new Transformation(translation, rotation, new Vector3f(scale, scale, scale), new Quaternionf());
        }
    }
}
