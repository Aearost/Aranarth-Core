package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Statistic;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.type.Cake;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Places, eats and breaks Pumpkin Pies set down in the world, which are eaten a quarter at a time like a cake, and lets
 * players feast on placed pies and cakes when their hunger bar is already full, as they can with every other food.
 *
 * <p>A placed pie is an interaction entity, which players click, and an item display showing its model. Both are tagged
 * with the block the pie sits in, and the interaction also holds how many bites were taken, so nothing is kept in memory.
 */
public class PlacedFoodUtils {

    /** Marks both entities of a placed pie, holding the x,y,z of the block it sits in. */
    public static final NamespacedKey PIE_KEY = new NamespacedKey("aranarthcore", "placed_pumpkin_pie");
    /** How many bites were taken out of a placed pie, kept on its interaction entity. */
    private static final NamespacedKey BITES_KEY = new NamespacedKey("aranarthcore", "pumpkin_pie_bites");
    /** The bites a whole pie takes to eat, which together give exactly what eating a Pumpkin Pie item does. */
    private static final int MAX_BITES = 4;
    private static final int BITE_NUTRITION = 2;
    private static final float BITE_SATURATION = 1.2F;
    private static final float WIDTH = 0.875F; // 14 pixels
    private static final float HEIGHT = 0.25F; // 4 pixels
    private static final int BITE_PARTICLES = 8;
    private static final int MAX_FOOD_LEVEL = 20;
    private static final int CAKE_SLICE_NUTRITION = 2;
    private static final float CAKE_SLICE_SATURATION = 0.4F;

    /** Player UUID - the tick they last placed or ate placed food, so the off hand does not act on the same click. */
    private static final Map<UUID, Integer> lastUseTicks = new HashMap<>();

    /**
     * Places the Pumpkin Pie in the player's hand against the clicked block, if a pie fits there and the player may
     * build there.
     *
     * @param player The player placing it.
     * @param clicked The block that was right-clicked.
     * @param face The face of the block that was clicked.
     * @param hand The hand holding the pie.
     * @return True if the pie was placed.
     */
    public static boolean place(Player player, Block clicked, BlockFace face, EquipmentSlot hand) {
        Block target = isOpenSpace(clicked) ? clicked : clicked.getRelative(face);
        if (!isOpenSpace(target) || !isSupported(target) || Objects.nonNull(findInteraction(target))) {
            return false;
        }

        Location location = target.getLocation().add(0.5, 0, 0.5);
        Interaction interaction = target.getWorld().createEntity(location, Interaction.class);
        interaction.setInteractionWidth(WIDTH);
        interaction.setInteractionHeight(HEIGHT);
        interaction.setResponsive(true);
        interaction.setPersistent(true);
        interaction.getPersistentDataContainer().set(PIE_KEY, PersistentDataType.STRING, BlockPositionUtils.toTag(target));
        interaction.getPersistentDataContainer().set(BITES_KEY, PersistentDataType.INTEGER, 0);
        // Every Dominion, plot, shop island, spawn and visitor rule already guards entities being placed
        EntityPlaceEvent event = new EntityPlaceEvent(interaction, player, clicked, face, hand);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }

        // A replaceable plant such as short grass makes way for the pie, as it does for a cake
        if (!target.isEmpty()) {
            target.setType(Material.AIR);
        }
        target.getWorld().addEntity(interaction);
        // The model is the full block, so it is shown from the block's centre, turned so the first bite faces the player
        Location displayLocation = target.getLocation().add(0.5, 0.5, 0.5);
        displayLocation.setYaw(Math.round((player.getYaw() + 180) / 90) * 90F);
        displayLocation.setPitch(0);
        target.getWorld().spawn(displayLocation, ItemDisplay.class, display -> {
            display.setItemStack(getStageItem(0));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            display.setBillboard(Display.Billboard.FIXED);
            display.setPersistent(true);
            display.getPersistentDataContainer().set(PIE_KEY, PersistentDataType.STRING, BlockPositionUtils.toTag(target));
        });

        if (player.getGameMode() != GameMode.CREATIVE) {
            ItemStack item = player.getInventory().getItem(hand);
            item.setAmount(item.getAmount() - 1);
        }
        player.swingHand(hand);
        target.getWorld().playSound(location, Sound.BLOCK_WOOL_PLACE, SoundCategory.BLOCKS, 1F, 0.8F);
        lastUseTicks.put(player.getUniqueId(), Bukkit.getCurrentTick());
        return true;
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
     * Forgets a player who left the server.
     *
     * @param player The player.
     */
    public static void forget(Player player) {
        lastUseTicks.remove(player.getUniqueId());
    }

    /**
     * Determines if a pie can take up the block: it is air or a plant that is replaced when something is placed in it.
     */
    private static boolean isOpenSpace(Block block) {
        return block.isEmpty() || (block.isReplaceable() && !block.isLiquid());
    }

    /**
     * Determines if the block below can hold a pie, which needs the middle of its top to be solid.
     */
    private static boolean isSupported(Block block) {
        Block below = block.getRelative(BlockFace.DOWN);
        return below.getBlockData().isFaceSturdy(BlockFace.UP, BlockSupport.CENTER);
    }

    /**
     * Takes a bite out of a placed pie, giving the player its share of the pie's food. The last bite removes the pie. A
     * player whose hunger bar is full can still feast on it, which only fills their saturation.
     *
     * @param player The player eating it.
     * @param interaction The pie's interaction entity.
     */
    public static void eat(Player player, Interaction interaction) {
        Block block = getBlock(interaction);
        if (Objects.isNull(block)) {
            return;
        }
        if (!feed(player, BITE_NUTRITION, BITE_SATURATION, Material.PUMPKIN_PIE)) {
            return;
        }

        playBite(interaction.getLocation().add(0, HEIGHT / 2, 0), Material.PUMPKIN_PIE);
        lastUseTicks.put(player.getUniqueId(), Bukkit.getCurrentTick());

        int bites = getBites(interaction) + 1;
        if (bites >= MAX_BITES) {
            remove(block);
            return;
        }
        interaction.getPersistentDataContainer().set(BITES_KEY, PersistentDataType.INTEGER, bites);
        ItemDisplay display = findDisplay(block);
        if (Objects.nonNull(display)) {
            display.setItemStack(getStageItem(bites));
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
        if (!feed(player, CAKE_SLICE_NUTRITION, CAKE_SLICE_SATURATION, Material.CAKE)) {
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
        playBite(center, Material.CAKE);
        lastUseTicks.put(player.getUniqueId(), Bukkit.getCurrentTick());
        return true;
    }

    /**
     * Gives the player food from placed food, letting a full player feast to fill their saturation.
     *
     * @return True if the food was eaten, or false if another plugin or protection stopped it.
     */
    private static boolean feed(Player player, int nutrition, float saturation, Material food) {
        int foodLevel = Math.min(MAX_FOOD_LEVEL, player.getFoodLevel() + nutrition);
        FoodLevelChangeEvent event = new FoodLevelChangeEvent(player, foodLevel, new ItemStack(food));
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }

        player.setFoodLevel(event.getFoodLevel());
        player.setSaturation(Math.min(player.getFoodLevel(), player.getSaturation() + saturation));
        player.swingHand(EquipmentSlot.HAND);
        return true;
    }

    private static void playBite(Location location, Material food) {
        location.getWorld().playSound(location, Sound.ENTITY_GENERIC_EAT, SoundCategory.PLAYERS, 1F, 1F);
        location.getWorld().spawnParticle(Particle.ITEM, location, BITE_PARTICLES, 0.2, 0.05, 0.2, 0.05, new ItemStack(food));
    }

    /**
     * Breaks a placed pie that a player punched. An untouched pie is given back as an item, while one that was partly
     * eaten is lost, as with a cake.
     *
     * @param player The player breaking it.
     * @param interaction The pie's interaction entity.
     */
    public static void punch(Player player, Interaction interaction) {
        Block block = getBlock(interaction);
        if (Objects.isNull(block)) {
            return;
        }
        // Breaking a pie needs the same building rights as placing one
        Interaction check = block.getWorld().createEntity(interaction.getLocation(), Interaction.class);
        EntityPlaceEvent event = new EntityPlaceEvent(check, player, block.getRelative(BlockFace.DOWN), BlockFace.UP, EquipmentSlot.HAND);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }

        // Players in Creative mode get nothing, as items dropped there could be picked up again in Survival
        breakPie(block, player.getGameMode() != GameMode.CREATIVE);
    }

    /**
     * Breaks the pie in the block or the pie resting on it, if either can no longer stay where it is, such as when the
     * block under a pie was broken or a block was pushed into a pie's space. It is checked a tick later, once the
     * change has happened.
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
        if (Objects.isNull(findInteraction(block))) {
            return;
        }
        if (!isSupported(block) || !block.isPassable()) {
            breakPie(block, true);
        }
    }

    /**
     * Determines if a placed pie sits in the block.
     *
     * @param block The block.
     * @return True if a pie sits in the block.
     */
    public static boolean hasPie(Block block) {
        return Objects.nonNull(findInteraction(block));
    }

    /**
     * Determines if the entity is part of a placed pie.
     *
     * @param entity The entity.
     * @return True if the entity is a pie's interaction or display entity.
     */
    public static boolean isPie(Entity entity) {
        return entity.getPersistentDataContainer().has(PIE_KEY, PersistentDataType.STRING);
    }

    /**
     * Removes the pie in the block, dropping a Pumpkin Pie if it was never bitten into and drops are allowed.
     */
    private static void breakPie(Block block, boolean drop) {
        Interaction interaction = findInteraction(block);
        if (Objects.isNull(interaction)) {
            return;
        }

        Location center = interaction.getLocation().add(0, HEIGHT / 2, 0);
        boolean whole = getBites(interaction) == 0;
        remove(block);
        block.getWorld().playSound(center, Sound.BLOCK_WOOL_BREAK, SoundCategory.BLOCKS, 1F, 0.8F);
        block.getWorld().spawnParticle(Particle.ITEM, center, BITE_PARTICLES, 0.2, 0.05, 0.2, 0.05, new ItemStack(Material.PUMPKIN_PIE));
        if (drop && whole) {
            block.getWorld().dropItemNaturally(center, new ItemStack(Material.PUMPKIN_PIE));
        }
    }

    private static void remove(Block block) {
        for (Entity entity : findEntities(block)) {
            entity.remove();
        }
    }

    private static int getBites(Interaction interaction) {
        return interaction.getPersistentDataContainer().getOrDefault(BITES_KEY, PersistentDataType.INTEGER, 0);
    }

    /**
     * Provides the item a pie's display shows after the given number of bites.
     */
    private static ItemStack getStageItem(int bites) {
        ItemStack item = new ItemStack(Material.PUMPKIN_PIE);
        item.setData(DataComponentTypes.ITEM_MODEL, new NamespacedKey("aranarthcore", "placed_pumpkin_pie_" + bites));
        return item;
    }

    /**
     * Provides the block a pie entity sits in.
     */
    private static Block getBlock(Entity entity) {
        PersistentDataContainer container = entity.getPersistentDataContainer();
        return BlockPositionUtils.fromTag(entity.getWorld(), container.get(PIE_KEY, PersistentDataType.STRING));
    }

    private static Interaction findInteraction(Block block) {
        for (Entity entity : findEntities(block)) {
            if (entity instanceof Interaction interaction) {
                return interaction;
            }
        }
        return null;
    }

    private static ItemDisplay findDisplay(Block block) {
        for (Entity entity : findEntities(block)) {
            if (entity instanceof ItemDisplay display) {
                return display;
            }
        }
        return null;
    }

    /**
     * Finds both entities of the pie in the block.
     */
    private static Collection<Entity> findEntities(Block block) {
        String tag = BlockPositionUtils.toTag(block);
        return block.getWorld().getNearbyEntities(block.getLocation().add(0.5, 0.5, 0.5), 0.5, 0.5, 0.5,
                entity -> tag.equals(entity.getPersistentDataContainer().get(PIE_KEY, PersistentDataType.STRING)));
    }
}
