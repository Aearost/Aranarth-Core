package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.PlacedFoodType;
import com.dre.brewery.BPlayer;
import com.dre.brewery.Brew;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.PotionContents;
import io.papermc.paper.datacomponent.item.SuspiciousStewEffects;
import io.papermc.paper.datacomponent.item.consumable.ConsumeEffect;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import io.papermc.paper.potion.SuspiciousEffectEntry;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Statistic;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.type.Cake;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LingeringPotion;
import org.bukkit.entity.Player;
import org.bukkit.entity.SplashPotion;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Places, eats and breaks foods set down on top of blocks, which are eaten a bite at a time, and provides what placed
 * foods and Plates share: feeding with a food's effects, build checks, the per-chunk cap and the flat food look. Also
 * lets players feast on placed cakes when their hunger bar is already full, as they can with every other food.
 *
 * <p>A placed food is an interaction entity, which players click, and an item display showing it. Both are tagged with
 * the block the food sits in. The interaction also holds the food's type, the exact item that was placed and how many
 * bites were taken, so nothing is kept in memory. The tag and bite keys date from when only Pumpkin Pies could be
 * placed, so an interaction without a type is a Pumpkin Pie.
 *
 * <p>Small single-bite foods such as Golden Apples pile up: right-clicking a pile with the same food adds one, and each
 * bite eats one off the top. The pile keeps one copy of the item and how many there are.
 *
 * <p>Potions and brews are drunk in one sip with the full effect of drinking them from the hand, and show the colour of
 * their liquid, read from the item, through the model's tint. Splash and Lingering Potions shatter into their effect
 * when broken.
 */
public class PlacedFoodUtils {

    /** Marks both entities of a placed food, holding the x,y,z of the block it sits in. */
    public static final NamespacedKey FOOD_KEY = new NamespacedKey("aranarthcore", "placed_pumpkin_pie");
    /** How many bites were taken out of a placed food, kept on its interaction entity. */
    private static final NamespacedKey BITES_KEY = new NamespacedKey("aranarthcore", "pumpkin_pie_bites");
    /** The id of the placed food's type, kept on its interaction entity. */
    private static final NamespacedKey TYPE_KEY = new NamespacedKey("aranarthcore", "placed_food_type");
    /** The exact item that was placed, kept on its interaction entity so a whole food is given back unchanged. */
    private static final NamespacedKey ITEM_KEY = new NamespacedKey("aranarthcore", "placed_food_item");
    /** Marks food placed by a player in Creative mode, which never drops anything, as it was never taken from them. */
    private static final NamespacedKey CREATIVE_KEY = new NamespacedKey("aranarthcore", "placed_food_creative");
    /** How many foods are in a pile, kept on its interaction entity. Missing means a single food. */
    private static final NamespacedKey PILE_KEY = new NamespacedKey("aranarthcore", "placed_food_count");
    /** Marks the stand-in entity of a build check, which is never spawned, so entity limits are not applied to it. */
    private static final NamespacedKey BUILD_CHECK_KEY = new NamespacedKey("aranarthcore", "placed_food_build_check");
    private static final float FLAT_WIDTH = 0.5F;
    private static final float FLAT_HEIGHT = 0.125F;
    /** The size of a flat food lying on the ground. */
    private static final float FLAT_SCALE = 0.5F;
    /** How high a flat food lies above the block under it, so it does not flicker into the block. */
    private static final double FLAT_LIFT = 0.02;
    private static final int BITE_PARTICLES = 8;
    private static final float GLASS_BREAK_VOLUME = 0.7F;
    private static final int MAX_FOOD_LEVEL = 20;
    private static final int CAKE_SLICE_NUTRITION = 2;
    private static final float CAKE_SLICE_SATURATION = 0.4F;
    private static final int DEFAULT_CHUNK_CAP = 64;
    private static final int TELEPORT_ATTEMPTS = 16;

    /** Player UUID - the tick they last placed or ate placed food, so the off hand does not act on the same click. */
    private static final Map<UUID, Integer> lastUseTicks = new HashMap<>();
    /** The tick each player last punched placed food or a Plate, so the punch does not also set off mcMMO's Berserk. */
    private static final Map<UUID, Integer> lastPunchTicks = new HashMap<>();

    /**
     * Places the food in the player's hand against the clicked block, if it fits there and the player may build there.
     * Exactly one food is taken, or none in Creative mode.
     *
     * @param player The player placing it.
     * @param clicked The block that was right-clicked.
     * @param face The face of the block that was clicked.
     * @param hand The hand holding the food.
     * @param type The food's type.
     * @return True if the food was placed.
     */
    public static boolean place(Player player, Block clicked, BlockFace face, EquipmentSlot hand, PlacedFoodType type) {
        if (type == PlacedFoodType.DRINKWARE) {
            return DrinkwareUtils.place(player, clicked, face, hand);
        }
        Block target = isOpenSpace(clicked) ? clicked : clicked.getRelative(face);
        if (!isOpenSpace(target) || !isSupported(target) || isOccupied(target)) {
            return false;
        }

        ItemStack held = player.getInventory().getItem(hand);
        ItemStack placed = held.asOne();
        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        boolean show = type.getModel() == PlacedFoodType.Model.SHOW;
        Location location = target.getLocation().add(0.5, 0, 0.5);
        Interaction interaction = target.getWorld().createEntity(location, Interaction.class);
        interaction.setInteractionWidth(show ? type.getModelWidth() : FLAT_WIDTH);
        interaction.setInteractionHeight(show ? type.getModelHeight() : FLAT_HEIGHT);
        tag(interaction, target, type, placed, creative);
        // Every Dominion, plot, shop island, spawn and visitor rule already guards entities being placed
        EntityPlaceEvent event = new EntityPlaceEvent(interaction, player, clicked, face, hand);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled() || isChunkFull(player, target.getChunk(), 1)) {
            return false;
        }

        // A replaceable plant such as short grass makes way for the food, as it does for a cake
        if (!target.isEmpty()) {
            target.setType(Material.AIR);
        }
        target.getWorld().addEntity(interaction);
        // The first bite faces the player
        float yaw = Math.round((player.getYaw() + 180) / 90) * 90F;
        ItemDisplay display;
        if (show) {
            // A 3D model is the full block, so it is shown from the block's centre
            Location displayLocation = target.getLocation().add(0.5, 0.5, 0.5);
            displayLocation.setYaw(yaw);
            displayLocation.setPitch(0);
            display = target.getWorld().spawn(displayLocation, ItemDisplay.class, spawned -> {
                spawned.setItemStack(getModelItem(type, 0, 1, placed));
                spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                setupDisplay(spawned, FOOD_KEY, target);
            });
        } else {
            display = spawnFlatDisplay(target.getLocation().add(0.5, FLAT_LIFT, 0.5), placed, FLAT_SCALE, yaw, FOOD_KEY, target);
        }
        DisplayCapUtils.track(display);

        if (!creative) {
            held.setAmount(held.getAmount() - 1);
        }
        player.swingHand(hand);
        target.getWorld().playSound(location, Sound.BLOCK_WOOL_PLACE, SoundCategory.BLOCKS, 1F, 0.8F);
        markUsed(player);
        return true;
    }

    /**
     * Sets up a placed food's interaction entity: clickable, saved with the world, and tagged with its block, its type
     * and the exact item that was placed.
     *
     * @param interaction The interaction entity, not yet added to the world.
     * @param block The block the food sits in.
     * @param type The food's type.
     * @param placed The exact item that was placed.
     * @param creative True if it was placed in Creative mode, so it never drops.
     */
    public static void tag(Interaction interaction, Block block, PlacedFoodType type, ItemStack placed, boolean creative) {
        interaction.setResponsive(true);
        interaction.setPersistent(true);
        PersistentDataContainer container = interaction.getPersistentDataContainer();
        container.set(FOOD_KEY, PersistentDataType.STRING, BlockPositionUtils.toTag(block));
        container.set(BITES_KEY, PersistentDataType.INTEGER, 0);
        container.set(TYPE_KEY, PersistentDataType.STRING, type.getId());
        container.set(ITEM_KEY, PersistentDataType.BYTE_ARRAY, placed.serializeAsBytes());
        if (creative) {
            container.set(CREATIVE_KEY, PersistentDataType.BOOLEAN, true);
        }
    }

    /**
     * Spawns an item display showing a food lying flat, as on a campfire, face up and the right way round as in the
     * inventory, its top pointing the way of the given yaw.
     *
     * @param location Where the middle of the food lies.
     * @param item The food.
     * @param scale The food's size, where 1 is a full block.
     * @param yaw The way the food is turned.
     * @param key The key tagging the display with its block.
     * @param block The block it belongs to.
     * @return The display.
     */
    public static ItemDisplay spawnFlatDisplay(Location location, ItemStack item, float scale, float yaw, NamespacedKey key, Block block) {
        return location.getWorld().spawn(location, ItemDisplay.class, spawned -> {
            spawned.setItemStack(item.asOne());
            spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            Quaternionf rotation = new Quaternionf(new AxisAngle4f((float) Math.toRadians(-yaw), 0, 1, 0))
                    .mul(new Quaternionf(new AxisAngle4f((float) Math.toRadians(-90), 1, 0, 0)));
            spawned.setTransformation(new Transformation(new Vector3f(), rotation, new Vector3f(scale, scale, scale), new Quaternionf()));
            setupDisplay(spawned, key, block);
        });
    }

    /**
     * Sets up a placed food's item display: fixed in place, saved with the world, and tagged with its block.
     *
     * @param display The display.
     * @param key The key tagging the display with its block.
     * @param block The block it belongs to.
     */
    public static void setupDisplay(ItemDisplay display, NamespacedKey key, Block block) {
        display.setBillboard(Display.Billboard.FIXED);
        display.setPersistent(true);
        display.getPersistentDataContainer().set(key, PersistentDataType.STRING, BlockPositionUtils.toTag(block));
    }

    /**
     * Determines if the player placed or ate placed food with their other hand on this same click.
     *
     * @param player The player.
     * @return True if the player placed or ate placed food this tick.
     */
    public static boolean usedThisTick(Player player) {
        Integer tick = lastUseTicks.get(player.getUniqueId());
        return Objects.nonNull(tick) && tick == Bukkit.getCurrentTick();
    }

    /**
     * Remembers that the player placed or ate placed food on this click, so their other hand does not act on it too.
     *
     * @param player The player.
     */
    public static void markUsed(Player player) {
        lastUseTicks.put(player.getUniqueId(), Bukkit.getCurrentTick());
    }

    /**
     * Remembers that the player punched placed food or a Plate, whether or not it broke.
     *
     * @param player The player.
     */
    public static void markPunched(Player player) {
        lastPunchTicks.put(player.getUniqueId(), Bukkit.getCurrentTick());
    }

    /**
     * Determines if the player punched placed food or a Plate this tick or the one before. The arm swing that follows a
     * punch can reach the server a tick after the punch itself.
     *
     * @param player The player.
     * @return True if the player just punched placed food or a Plate.
     */
    public static boolean punchedRecently(Player player) {
        Integer tick = lastPunchTicks.get(player.getUniqueId());
        return Objects.nonNull(tick) && Bukkit.getCurrentTick() - tick <= 1;
    }

    /**
     * Forgets a player who left the server.
     *
     * @param player The player.
     */
    public static void forget(Player player) {
        lastUseTicks.remove(player.getUniqueId());
        lastPunchTicks.remove(player.getUniqueId());
    }

    /**
     * Determines if placed food or a Plate can take up the block: it is air or a plant that is replaced when something is
     * placed in it.
     *
     * @param block The block.
     * @return True if the block is open.
     */
    public static boolean isOpenSpace(Block block) {
        return block.isEmpty() || (block.isReplaceable() && !block.isLiquid());
    }

    /**
     * Determines if the block below can hold placed food or a Plate, which needs the middle of its top to be solid.
     *
     * @param block The block the food would sit in.
     * @return True if it is held up.
     */
    public static boolean isSupported(Block block) {
        Block below = block.getRelative(BlockFace.DOWN);
        return below.getBlockData().isFaceSturdy(BlockFace.UP, BlockSupport.CENTER);
    }

    /**
     * Determines if the player may build where placed food or a Plate sits, the same check that placing one passes, used
     * before breaking it, taking food off it or putting food on it.
     *
     * @param player The player.
     * @param block The block the food or Plate sits in.
     * @return True if the player may change it.
     */
    public static boolean canBuild(Player player, Block block) {
        Interaction check = block.getWorld().createEntity(block.getLocation().add(0.5, 0, 0.5), Interaction.class);
        check.getPersistentDataContainer().set(BUILD_CHECK_KEY, PersistentDataType.BOOLEAN, true);
        EntityPlaceEvent event = new EntityPlaceEvent(check, player, block.getRelative(BlockFace.DOWN), BlockFace.UP, EquipmentSlot.HAND);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    /**
     * Determines if the entity of an EntityPlaceEvent is only the stand-in of a build check, which changes nothing that
     * is already there, so limits on how many entities may be placed must not refuse it.
     *
     * @param entity The entity being placed.
     * @return True if the entity is a build check's stand-in.
     */
    public static boolean isBuildCheck(Entity entity) {
        return entity.getPersistentDataContainer().has(BUILD_CHECK_KEY);
    }

    /**
     * Determines if the chunk already holds as much placed food as it may, telling the player if so. Each food on the
     * ground counts 1, and each Plate counts 1 plus 1 per food on it.
     *
     * @param player The player trying to place more.
     * @param chunk The chunk.
     * @param adding How much the new food or Plate counts.
     * @return True if placing it is refused.
     */
    public static boolean isChunkFull(Player player, Chunk chunk, int adding) {
        int cap = AranarthCore.getInstance().getConfig().getInt("placed-food.chunk-cap", DEFAULT_CHUNK_CAP);
        int count = 0;
        for (Entity entity : chunk.getEntities()) {
            if (!(entity instanceof Interaction interaction)) {
                continue;
            }
            if (interaction.getPersistentDataContainer().has(FOOD_KEY)) {
                count++;
            } else if (interaction.getPersistentDataContainer().has(PlateUtils.PLATE_KEY)) {
                count += 1 + PlateUtils.getFoodCount(interaction);
            }
        }
        if (count + adding <= cap) {
            return false;
        }

        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "placedfood.chunk_full", "max", cap)));
        return true;
    }

    /**
     * Takes a bite out of a placed food, giving the player its share of the food and its effects. The last bite removes
     * the food, or leaves its empty container in place, such as the Bowl of a stew. A player whose hunger bar is full can
     * still feast on it, which only fills their saturation.
     *
     * @param player The player eating it.
     * @param interaction The food's interaction entity.
     */
    public static void eat(Player player, Interaction interaction) {
        Block block = getBlock(interaction);
        if (Objects.isNull(block)) {
            return;
        }
        PlacedFoodType type = getType(interaction);
        if (type == PlacedFoodType.DRINKWARE) {
            DrinkwareUtils.use(player, interaction, block);
            return;
        }
        ItemStack item = getItem(interaction);
        int bites = getBites(interaction);
        // An empty container left in place has nothing left to eat
        if (bites >= type.getBites() || !feed(player, type, item, bites)) {
            return;
        }

        playBite(interaction.getLocation().add(0, interaction.getInteractionHeight() / 2, 0), item);
        markUsed(player);

        if (type.getMaxPile() > 1) {
            int count = getPileCount(interaction) - 1;
            if (count <= 0) {
                remove(block);
                return;
            }
            interaction.getPersistentDataContainer().set(PILE_KEY, PersistentDataType.INTEGER, count);
            updateModel(block, type, 0, count, item);
            return;
        }

        bites++;
        if (bites >= type.getBites() && type.keepsLeftoverPlaced()) {
            interaction.getPersistentDataContainer().set(BITES_KEY, PersistentDataType.INTEGER, bites);
            showLeftover(block, type, item);
            return;
        }
        if (bites >= type.getBites()) {
            remove(block);
            return;
        }
        interaction.getPersistentDataContainer().set(BITES_KEY, PersistentDataType.INTEGER, bites);
        updateModel(block, type, bites, 1, item);
    }

    /**
     * Adds the food in the player's hand to a pile of the same food. Nothing happens when the pile is full, the player may
     * not build there, or the held food is not exactly the same as the pile's, such as a renamed Golden Apple, so a pile
     * always gives back what went into it. Food from Creative mode and from Survival mode never share a pile, as only
     * one of them drops when broken.
     *
     * @param player The player adding to the pile.
     * @param interaction The pile's interaction entity.
     * @param hand The hand holding the food.
     * @return True if the held food is the pile's food, whether or not it was added, so the click does nothing else.
     */
    public static boolean addToPile(Player player, Interaction interaction, EquipmentSlot hand) {
        PlacedFoodType type = getType(interaction);
        ItemStack held = player.getInventory().getItem(hand);
        if (type.getMaxPile() <= 1 || PlacedFoodType.of(held) != type) {
            return false;
        }
        Block block = getBlock(interaction);
        int count = getPileCount(interaction);
        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        if (Objects.isNull(block) || count >= type.getMaxPile() || creative != isCreativePlaced(interaction)
                || !held.isSimilar(getItem(interaction)) || !canBuild(player, block)) {
            return true;
        }

        count++;
        interaction.getPersistentDataContainer().set(PILE_KEY, PersistentDataType.INTEGER, count);
        updateModel(block, type, 0, count, held);
        if (!creative) {
            held.setAmount(held.getAmount() - 1);
        }
        player.swingHand(hand);
        block.getWorld().playSound(interaction.getLocation(), Sound.BLOCK_WOOL_PLACE, SoundCategory.BLOCKS, 1F, 0.8F);
        markUsed(player);
        return true;
    }

    /**
     * Shows the empty container a food leaves in place once it is eaten up, such as the Glass Bottle of a Honey Bottle. A
     * food that was placed while it still lay flat shows the container's item lying flat instead.
     */
    private static void showLeftover(Block block, PlacedFoodType type, ItemStack food) {
        ItemDisplay display = findDisplay(block);
        if (Objects.isNull(display)) {
            return;
        }
        if (display.getItemDisplayTransform() == ItemDisplay.ItemDisplayTransform.NONE) {
            display.setItemStack(getModelItem(type, type.getBites(), 1, food));
        } else {
            display.setItemStack(new ItemStack(type.getLeftover()));
        }
    }

    /**
     * Shows the 3D model of the food's current bite stage or pile size. Flat foods look the same at every stage, and so
     * does food placed while it still lay flat, as its display is turned to lie on the ground.
     */
    private static void updateModel(Block block, PlacedFoodType type, int bites, int count, ItemStack food) {
        ItemDisplay display = findDisplay(block);
        if (Objects.nonNull(display) && type.getModel() == PlacedFoodType.Model.SHOW
                && display.getItemDisplayTransform() == ItemDisplay.ItemDisplayTransform.NONE) {
            display.setItemStack(getModelItem(type, bites, count, food));
        }
    }

    /**
     * Drops what is left once a food is eaten up, such as the Bowl of a stew. Food placed in Creative mode leaves nothing.
     *
     * @param location Where the food was.
     * @param type The food's type.
     * @param creative True if the food was placed in Creative mode.
     */
    public static void dropLeftover(Location location, PlacedFoodType type, boolean creative) {
        if (Objects.nonNull(type.getLeftover()) && !creative) {
            location.getWorld().dropItemNaturally(location, new ItemStack(type.getLeftover()));
        }
    }

    /**
     * Eats a slice of a placed cake for a player whose hunger bar is already full, which vanilla refuses to do. It only
     * fills their saturation. A candle cake drops its candle first, as it does when eaten normally.
     *
     * @param player The player eating it.
     * @param block The cake or unlit candle cake.
     * @return True if a slice was eaten.
     */
    public static boolean feastOnCake(Player player, Block block) {
        Material type = block.getType();
        boolean candleCake = Tag.CANDLE_CAKES.isTagged(type);
        if (type != Material.CAKE && !candleCake) {
            return false;
        }
        // A lit candle is put out by the click instead, as vanilla does
        if (candleCake && block.getBlockData() instanceof Lightable lightable && lightable.isLit()) {
            return false;
        }
        if (!feed(player, CAKE_SLICE_NUTRITION, CAKE_SLICE_SATURATION, new ItemStack(Material.CAKE))) {
            return false;
        }

        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        if (candleCake) {
            Material candle = Material.matchMaterial(type.name().substring(0, type.name().length() - "_CAKE".length()));
            block.setType(Material.CAKE);
            if (Objects.nonNull(candle)) {
                block.getWorld().dropItemNaturally(center, new ItemStack(candle));
            }
        }
        Cake cake = (Cake) block.getBlockData();
        if (cake.getBites() >= cake.getMaximumBites()) {
            block.setType(Material.AIR);
        } else {
            cake.setBites(cake.getBites() + 1);
            block.setBlockData(cake);
        }
        player.incrementStatistic(Statistic.CAKE_SLICES_EATEN);
        playBite(center, new ItemStack(Material.CAKE));
        markUsed(player);
        return true;
    }

    /**
     * Gives the player one bite of a placed food, with the bite's share of the food's effects, such as a Golden Apple's
     * Absorption or a Chorus Fruit's teleport. Effects of a food eaten over several bites last a matching share of their
     * time, so all of the bites together give what eating the item would. A brew is drunk through BreweryX, so its
     * alcohol, quality effects and drunkenness apply as they do from the hand.
     *
     * @param player The player eating it.
     * @param type The food's type.
     * @param item The exact food that was placed.
     * @param bite The bite being taken, counted from 0.
     * @return True if the bite was eaten, or false if another plugin or protection stopped it.
     */
    public static boolean feed(Player player, PlacedFoodType type, ItemStack item, int bite) {
        // Stunned players cannot eat or drink from the hand either
        if (SparUtils.isStunned(player)) {
            return false;
        }
        if (type == PlacedFoodType.BREW && !drinkBrew(player, item)) {
            return false;
        }
        if (!feed(player, type.getBiteNutrition(bite), type.getBiteSaturation(), item)) {
            return false;
        }

        applyEffects(player, type, item);
        return true;
    }

    /**
     * Gives the player food from placed food, letting a full player feast to fill their saturation.
     *
     * @return True if the food was eaten, or false if another plugin or protection stopped it.
     */
    private static boolean feed(Player player, int nutrition, float saturation, ItemStack food) {
        // A drink without food, such as a potion, leaves the hunger bar alone
        if (nutrition == 0 && saturation == 0) {
            player.swingHand(EquipmentSlot.HAND);
            return true;
        }
        int foodLevel = Math.min(MAX_FOOD_LEVEL, player.getFoodLevel() + nutrition);
        FoodLevelChangeEvent event = new FoodLevelChangeEvent(player, foodLevel, food.asOne());
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }

        player.setFoodLevel(event.getFoodLevel());
        player.setSaturation(Math.min(player.getFoodLevel(), player.getSaturation() + saturation));
        // The client is only told about saturation when the hunger bar changes, which it does not at full hunger
        player.sendHealthUpdate();
        player.swingHand(EquipmentSlot.HAND);
        return true;
    }

    /**
     * Drinks a brew through BreweryX, as drinking it from the hand does.
     *
     * @return True if it was drunk, or false if BreweryX or a listener of its drink event stopped it.
     */
    private static boolean drinkBrew(Player player, ItemStack item) {
        if (!Bukkit.getPluginManager().isPluginEnabled("BreweryX")) {
            return false;
        }
        Brew brew = Brew.get(item);
        return Objects.isNull(brew) || BPlayer.drink(brew, player, item.getItemMeta(), null);
    }

    /**
     * Applies the effects the food gives when eaten from the hand, read from the item itself, so custom and vanilla
     * foods behave alike.
     */
    private static void applyEffects(Player player, PlacedFoodType type, ItemStack item) {
        if (type == PlacedFoodType.GOD_APPLE_FRAGMENT) {
            GodAppleFragmentUtils.giveAbsorption(player);
            return;
        }
        if (type == PlacedFoodType.POTION || type == PlacedFoodType.BREW) {
            applyPotionContents(player, item);
        }

        int bites = type.getBites();
        Consumable consumable = item.getData(DataComponentTypes.CONSUMABLE);
        if (Objects.nonNull(consumable)) {
            for (ConsumeEffect effect : consumable.consumeEffects()) {
                if (effect instanceof ConsumeEffect.ApplyStatusEffects apply) {
                    if (ThreadLocalRandom.current().nextFloat() >= apply.probability()) {
                        continue;
                    }
                    for (PotionEffect potion : apply.effects()) {
                        player.addPotionEffect(potion.withDuration(Math.max(1, potion.getDuration() / bites)));
                    }
                } else if (effect instanceof ConsumeEffect.RemoveStatusEffects removal) {
                    for (PotionEffectType removed : removal.removeEffects().resolve(Registry.MOB_EFFECT)) {
                        player.removePotionEffect(removed);
                    }
                } else if (effect instanceof ConsumeEffect.ClearAllStatusEffects) {
                    for (PotionEffect active : player.getActivePotionEffects()) {
                        player.removePotionEffect(active.getType());
                    }
                } else if (effect instanceof ConsumeEffect.TeleportRandomly teleport) {
                    teleportRandomly(player, teleport.diameter());
                }
            }
        }
        SuspiciousStewEffects stew = item.getData(DataComponentTypes.SUSPICIOUS_STEW_EFFECTS);
        if (Objects.nonNull(stew)) {
            for (SuspiciousEffectEntry entry : stew.effects()) {
                player.addPotionEffect(new PotionEffect(entry.effect(), Math.max(1, entry.duration() / bites), 0));
            }
        }
    }

    /**
     * Applies every effect of a potion or brew at its full time, its base potion's and its custom ones, as drinking it
     * from the hand does.
     */
    private static void applyPotionContents(Player player, ItemStack item) {
        PotionContents contents = item.getData(DataComponentTypes.POTION_CONTENTS);
        if (Objects.isNull(contents)) {
            return;
        }

        Float durationScale = item.getData(DataComponentTypes.POTION_DURATION_SCALE);
        float scale = Objects.isNull(durationScale) ? 1F : durationScale;
        for (PotionEffect effect : contents.allEffects()) {
            if (effect.getType().isInstant() || effect.isInfinite()) {
                player.addPotionEffect(effect);
            } else {
                player.addPotionEffect(effect.withDuration(Math.max(1, Math.round(effect.getDuration() * scale))));
            }
        }
    }

    /**
     * Teleports the player to a random safe spot nearby, as eating a Chorus Fruit does.
     */
    private static void teleportRandomly(Player player, float diameter) {
        World world = player.getWorld();
        Location from = player.getLocation();
        double reach = diameter / 2;
        for (int i = 0; i < TELEPORT_ATTEMPTS; i++) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            int x = (int) Math.floor(from.getX() + random.nextDouble(-reach, reach));
            int z = (int) Math.floor(from.getZ() + random.nextDouble(-reach, reach));
            int y = (int) Math.floor(Math.clamp(from.getY() + random.nextDouble(-reach, reach), world.getMinHeight(),
                    world.getMinHeight() + world.getLogicalHeight() - 1));
            // Falls to the first block it can stand on, as vanilla does
            while (y > world.getMinHeight() && world.getBlockAt(x, y - 1, z).isPassable()) {
                y--;
            }
            Block feet = world.getBlockAt(x, y, z);
            Block head = feet.getRelative(BlockFace.UP);
            if (feet.getRelative(BlockFace.DOWN).isPassable() || !feet.isPassable() || !head.isPassable() || feet.isLiquid()
                    || head.isLiquid()) {
                continue;
            }

            Location to = new Location(world, x + 0.5, y, z + 0.5, from.getYaw(), from.getPitch());
            if (player.teleport(to, PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT)) {
                world.playSound(from, Sound.ITEM_CHORUS_FRUIT_TELEPORT, SoundCategory.PLAYERS, 1F, 1F);
                world.playSound(to, Sound.ITEM_CHORUS_FRUIT_TELEPORT, SoundCategory.PLAYERS, 1F, 1F);
                return;
            }
        }
    }

    /**
     * Plays the sound and crumbs of a bite of placed food. The sound is the one the item makes when eaten or drunk from
     * the hand, such as a Honey Bottle's or a potion's drinking sound, and drinks leave no crumbs.
     *
     * @param location Where the food is.
     * @param food The food, whose sound it makes and whose look the crumbs take.
     */
    public static void playBite(Location location, ItemStack food) {
        Consumable consumable = food.getData(DataComponentTypes.CONSUMABLE);
        if (Objects.isNull(consumable)) {
            location.getWorld().playSound(location, Sound.ENTITY_GENERIC_EAT, SoundCategory.PLAYERS, 1F, 1F);
        } else {
            location.getWorld().playSound(location, consumable.sound().asString(), SoundCategory.PLAYERS, 1F, 1F);
        }
        if (Objects.nonNull(consumable) && consumable.animation() == ItemUseAnimation.DRINK) {
            return;
        }

        location.getWorld().spawnParticle(Particle.ITEM, location, BITE_PARTICLES, 0.2, 0.05, 0.2, 0.05, food.asOne());
    }

    /**
     * Breaks a placed food that a player punched. An untouched food is given back as the exact item that was placed,
     * while one that was partly eaten is lost, as with a cake, leaving only its container, such as a Bowl.
     *
     * @param player The player breaking it.
     * @param interaction The food's interaction entity.
     */
    public static void punch(Player player, Interaction interaction) {
        Block block = getBlock(interaction);
        if (Objects.isNull(block) || !canBuild(player, block)) {
            return;
        }

        // Players in Creative mode get nothing, as items dropped there could be picked up again in Survival
        breakFood(block, player.getGameMode() != GameMode.CREATIVE, player);
    }

    /**
     * Breaks the food or Plate in the block, or resting on it, if either can no longer stay where it is, such as when the
     * block under it was broken or a block was pushed into its space. It is checked a tick later, once the change has
     * happened.
     *
     * @param block The block that changed.
     */
    public static void checkLater(Block block) {
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            checkStays(block);
            checkStays(block.getRelative(BlockFace.UP));
        });
    }

    private static void checkStays(Block block) {
        if (isSupported(block) && block.isPassable()) {
            return;
        }
        if (Objects.nonNull(findInteraction(block))) {
            breakFood(block, true, null);
        }
        PlateUtils.breakIfPlaced(block);
    }

    /**
     * Determines if placed food or a Plate sits in the block.
     *
     * @param block The block.
     * @return True if the block is taken.
     */
    public static boolean isOccupied(Block block) {
        return Objects.nonNull(findInteraction(block)) || PlateUtils.hasPlate(block);
    }

    /**
     * Determines if the entity is part of a placed food.
     *
     * @param entity The entity.
     * @return True if the entity is a placed food's interaction or display entity.
     */
    public static boolean isPlacedFood(Entity entity) {
        return entity.getPersistentDataContainer().has(FOOD_KEY, PersistentDataType.STRING);
    }

    /**
     * Removes the food in the block, giving back the exact item that was placed if it was never bitten into, or else only
     * its container, when drops are allowed and it was not placed in Creative mode. A Splash or Lingering Potion shatters
     * into its effect instead, unless a player in Creative mode clears it away.
     *
     * @param breaker The player breaking it, or null if it broke on its own.
     */
    private static void breakFood(Block block, boolean drop, Player breaker) {
        Interaction interaction = findInteraction(block);
        if (Objects.isNull(interaction)) {
            return;
        }

        Location center = interaction.getLocation().add(0, interaction.getInteractionHeight() / 2, 0);
        PlacedFoodType type = getType(interaction);
        if (type == PlacedFoodType.DRINKWARE) {
            DrinkwareUtils.breakCup(block, interaction, drop);
            return;
        }
        if (type.shattersIntoEffect()) {
            ItemStack potion = getItem(interaction);
            remove(block);
            if (drop) {
                shatter(center, potion, breaker);
            } else {
                block.getWorld().playSound(center, Sound.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, GLASS_BREAK_VOLUME, 1F);
            }
            return;
        }
        int bites = getBites(interaction);
        boolean empty = bites >= type.getBites();
        boolean creative = isCreativePlaced(interaction);
        ItemStack item = empty ? new ItemStack(type.getLeftover()) : getItem(interaction);
        int count = getPileCount(interaction);
        remove(block);
        if (type.isGlass()) {
            block.getWorld().playSound(center, Sound.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, GLASS_BREAK_VOLUME, 1F);
        } else {
            block.getWorld().playSound(center, Sound.BLOCK_WOOL_BREAK, SoundCategory.BLOCKS, 1F, 0.8F);
        }
        block.getWorld().spawnParticle(Particle.ITEM, center, BITE_PARTICLES, 0.2, 0.05, 0.2, 0.05, item);
        if (!drop || creative) {
            return;
        }
        // An untouched food comes back whole, and a partly or fully eaten one gives back only its container
        if (bites == 0) {
            block.getWorld().dropItemNaturally(center, item.asQuantity(count));
        } else if (Objects.nonNull(type.getLeftover())) {
            block.getWorld().dropItemNaturally(center, new ItemStack(type.getLeftover()));
        }
    }

    /**
     * Shatters a Splash or Lingering Potion where it stood, as if it had been thrown there.
     */
    private static void shatter(Location location, ItemStack potion, Player breaker) {
        Class<? extends ThrownPotion> kind = potion.getType() == Material.LINGERING_POTION ? LingeringPotion.class : SplashPotion.class;
        ThrownPotion thrown = location.getWorld().spawn(location, kind, spawned -> spawned.setItem(potion));
        // Set once it is spawned, so the launch is not taken as a throw from the breaker's hand, which refills it from their
        // potion pouch and pays Alchemists
        if (Objects.nonNull(breaker)) {
            thrown.setShooter(breaker);
        }
        thrown.splash();
        thrown.remove();
    }

    /**
     * Removes every entity of the placed food in the block, dropping nothing.
     *
     * @param block The block.
     */
    public static void remove(Block block) {
        for (Entity entity : findEntities(block)) {
            entity.remove();
        }
        DisplayCapUtils.queueRefresh(block.getChunk());
    }

    private static int getBites(Interaction interaction) {
        return interaction.getPersistentDataContainer().getOrDefault(BITES_KEY, PersistentDataType.INTEGER, 0);
    }

    private static int getPileCount(Interaction interaction) {
        return interaction.getPersistentDataContainer().getOrDefault(PILE_KEY, PersistentDataType.INTEGER, 1);
    }

    /**
     * Determines if the placed food was placed in Creative mode, so it never drops.
     *
     * @param interaction The food's interaction entity.
     * @return True if it was placed in Creative mode.
     */
    public static boolean isCreativePlaced(Interaction interaction) {
        return interaction.getPersistentDataContainer().has(CREATIVE_KEY);
    }

    /**
     * Provides the type of a placed food. Pies placed before other foods could be placed have no type.
     */
    private static PlacedFoodType getType(Interaction interaction) {
        PlacedFoodType type = PlacedFoodType.fromId(interaction.getPersistentDataContainer().get(TYPE_KEY, PersistentDataType.STRING));
        return Objects.isNull(type) ? PlacedFoodType.PUMPKIN_PIE : type;
    }

    /**
     * Provides the exact item that was placed, or a plain item of its type for pies placed before items were kept.
     *
     * @param interaction The food's interaction entity.
     * @return The item.
     */
    public static ItemStack getItem(Interaction interaction) {
        byte[] bytes = interaction.getPersistentDataContainer().get(ITEM_KEY, PersistentDataType.BYTE_ARRAY);
        return Objects.isNull(bytes) ? new ItemStack(getType(interaction).getMaterial()) : ItemStack.deserializeBytes(bytes);
    }

    /**
     * Provides the item a food with a 3D model shows after the given number of bites, or for a food that piles up, with the
     * given number in the pile. The food's own item is used, so an Enchanted Golden Apple keeps its glint, and a potion's
     * contents are copied, so the model's liquid takes the potion's own colour.
     */
    private static ItemStack getModelItem(PlacedFoodType type, int bites, int count, ItemStack food) {
        ItemStack item = new ItemStack(type.getMaterial());
        String stage = type.getMaxPile() > 1 ? "stack_" + count : String.valueOf(bites);
        item.setData(DataComponentTypes.ITEM_MODEL, new NamespacedKey("aranarthcore", "placed_" + type.getId() + "_" + stage));
        PotionContents contents = food.getData(DataComponentTypes.POTION_CONTENTS);
        if (Objects.nonNull(contents)) {
            item.setData(DataComponentTypes.POTION_CONTENTS, contents);
        }
        return item;
    }

    /**
     * Provides the block a placed food entity sits in.
     */
    private static Block getBlock(Entity entity) {
        PersistentDataContainer container = entity.getPersistentDataContainer();
        return BlockPositionUtils.fromTag(entity.getWorld(), container.get(FOOD_KEY, PersistentDataType.STRING));
    }

    /**
     * Finds the interaction entity of the placed food in the block.
     *
     * @param block The block.
     * @return The interaction, or null if no food sits there.
     */
    public static Interaction findInteraction(Block block) {
        for (Entity entity : findEntities(block)) {
            if (entity instanceof Interaction interaction) {
                return interaction;
            }
        }
        return null;
    }

    /**
     * Finds the item display of the placed food in the block.
     *
     * @param block The block.
     * @return The display, or null if no food sits there.
     */
    public static ItemDisplay findDisplay(Block block) {
        for (Entity entity : findEntities(block)) {
            if (entity instanceof ItemDisplay display) {
                return display;
            }
        }
        return null;
    }

    /**
     * Finds both entities of the food in the block.
     */
    private static Collection<Entity> findEntities(Block block) {
        String tag = BlockPositionUtils.toTag(block);
        return block.getWorld().getNearbyEntities(block.getLocation().add(0.5, 0.5, 0.5), 0.5, 0.5, 0.5,
                entity -> tag.equals(entity.getPersistentDataContainer().get(FOOD_KEY, PersistentDataType.STRING)));
    }
}
