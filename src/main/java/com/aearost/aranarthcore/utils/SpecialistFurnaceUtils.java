package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.SpecialistFurnaceType;
import com.aearost.aranarthcore.gui.GuiHolder;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.objects.SpecialistFurnace;
import com.gmail.nossr50.datatypes.player.McMMOPlayer;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import com.gmail.nossr50.datatypes.skills.SubSkillType;
import com.gmail.nossr50.mcMMO;
import com.gmail.nossr50.util.ContainerMetadataUtils;
import com.gmail.nossr50.util.ItemUtils;
import com.gmail.nossr50.util.Permissions;
import com.gmail.nossr50.util.player.UserManager;
import com.projectkorra.projectkorra.util.TempBlock;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Furnace;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.type.Hopper;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.HopperMinecart;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.SmokingRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.stream.IntStream;

import static com.aearost.aranarthcore.objects.CustomKeys.SPECIALIST_FURNACE_BURN;
import static com.aearost.aranarthcore.objects.CustomKeys.SPECIALIST_FURNACE_EXPERIENCE;
import static com.aearost.aranarthcore.objects.CustomKeys.SPECIALIST_FURNACE_ITEMS;

/**
 * Handles Blast Furnaces and Smokers, which smelt several items at once in their own GUI. Their contents are saved on the
 * block, whose real inventory is only the hatch that hoppers insert into and take from. Only furnaces with something to do
 * are kept in memory.
 */
public class SpecialistFurnaceUtils {

    /** How far a player can be from a furnace before its GUI closes. */
    private static final double MAX_VIEW_DISTANCE_SQUARED = 64;
    private static final double MINECART_SEARCH_RADIUS = 0.5;

    private static final Map<Block, SpecialistFurnace> furnaces = new HashMap<>();
    /** Furnaces whose saved contents could not be read. They are left untouched until the server restarts. */
    private static final Set<Block> unreadable = new HashSet<>();
    private static final Map<SpecialistFurnaceType, List<CookingRecipe<?>>> recipes = new EnumMap<>(SpecialistFurnaceType.class);
    /** Whether the burn event being fired is from these furnaces, rather than from vanilla trying to light the block. */
    private static boolean igniting;

    /**
     * Starts smelting in every loaded furnace.
     *
     * @param plugin The plugin.
     */
    public static void initialize(AranarthCore plugin) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (World world : Bukkit.getWorlds()) {
                for (Chunk chunk : world.getLoadedChunks()) {
                    handleChunkLoad(chunk);
                }
            }
        });
        Bukkit.getScheduler().runTaskTimer(plugin, SpecialistFurnaceUtils::tickAll, 1L, 1L);
    }

    /**
     * Closes and saves every furnace, used when the plugin is disabled.
     */
    public static void disable() {
        for (SpecialistFurnace furnace : List.copyOf(furnaces.values())) {
            release(furnace.getBlock());
        }
    }

    /**
     * Wakes the furnaces of a chunk that hold something.
     *
     * @param chunk The chunk that loaded.
     */
    public static void handleChunkLoad(Chunk chunk) {
        for (BlockState state : chunk.getTileEntities(block -> SpecialistFurnaceType.isSpecialist(block.getType()), false)) {
            if (state instanceof Furnace furnace
                    && (furnace.getPersistentDataContainer().has(SPECIALIST_FURNACE_ITEMS) || !furnace.getInventory().isEmpty())) {
                wake(furnace.getBlock());
            }
        }
    }

    /**
     * Forgets the furnaces of a chunk, which were saved as soon as anything in them changed.
     *
     * @param chunk The chunk that is unloading.
     */
    public static void handleChunkUnload(Chunk chunk) {
        for (SpecialistFurnace furnace : List.copyOf(furnaces.values())) {
            Block block = furnace.getBlock();
            if (block.getWorld().equals(chunk.getWorld()) && block.getX() >> 4 == chunk.getX() && block.getZ() >> 4 == chunk.getZ()) {
                // An open GUI of a forgotten furnace would hold a second copy of its items
                closeViewers(furnace);
                furnaces.remove(block);
            }
        }
    }

    /**
     * Provides the furnace a GUI belongs to.
     *
     * @param inventory The top inventory of the view.
     * @return The furnace, or null if the inventory is not the GUI of one.
     */
    public static SpecialistFurnace getFurnace(Inventory inventory) {
        GuiHolder holder = GuiHolder.of(inventory);
        return Objects.nonNull(holder) && holder.getData() instanceof SpecialistFurnace furnace ? furnace : null;
    }

    /**
     * Provides the furnace at a block, reading its saved contents if it was not in use. It goes back to sleep by itself once
     * it has nothing to do. Also has to be called before a furnace may be destroyed, so that its contents drop.
     *
     * @param block The block.
     * @return The furnace, or null if the block is not one or its contents could not be read.
     */
    public static SpecialistFurnace wake(Block block) {
        SpecialistFurnaceType type = SpecialistFurnaceType.of(block.getType());
        if (Objects.isNull(type) || unreadable.contains(block)) {
            return null;
        }
        SpecialistFurnace known = furnaces.get(block);
        if (Objects.nonNull(known)) {
            return known;
        }
        if (!(block.getState(false) instanceof TileState state)) {
            return null;
        }

        SpecialistFurnace furnace = new SpecialistFurnace(block, type);
        try {
            load(furnace, state.getPersistentDataContainer());
        } catch (RuntimeException e) {
            unreadable.add(block);
            AranarthCore.getInstance().getLogger().log(Level.SEVERE, "The contents of the furnace at " + block.getLocation()
                    + " could not be read, so it was left as it is", e);
            return null;
        }
        updateProgressPanes(furnace);
        rememberOutputs(furnace);
        furnaces.put(block, furnace);
        return furnace;
    }

    private static void load(SpecialistFurnace furnace, PersistentDataContainer data) {
        byte[] bytes = data.get(SPECIALIST_FURNACE_ITEMS, PersistentDataType.BYTE_ARRAY);
        if (Objects.isNull(bytes)) {
            return;
        }

        ItemStack[] items = ItemStack.deserializeItemsFromBytes(bytes);
        int[] slots = getItemSlots(furnace.getType());
        for (int i = 0; i < slots.length && i < items.length; i++) {
            furnace.getInventory().setItem(slots[i], items[i]);
        }
        furnace.setBurnTicks(data.getOrDefault(SPECIALIST_FURNACE_BURN, PersistentDataType.INTEGER, 0));
        furnace.setExperience(data.getOrDefault(SPECIALIST_FURNACE_EXPERIENCE, PersistentDataType.FLOAT, 0F));
    }

    /**
     * Provides every slot that holds items, in the order they are saved in.
     */
    private static int[] getItemSlots(SpecialistFurnaceType type) {
        return IntStream.concat(IntStream.concat(IntStream.of(type.getInputSlots()), IntStream.of(type.getFuelSlot())),
                IntStream.of(type.getOutputSlots())).toArray();
    }

    /**
     * Saves the contents of a furnace on its block.
     *
     * @param furnace The furnace.
     */
    public static void save(SpecialistFurnace furnace) {
        if (furnace.getBlock().getType() != furnace.getType().getMaterial() || !(furnace.getBlock().getState() instanceof TileState state)) {
            return;
        }

        int[] slots = getItemSlots(furnace.getType());
        ItemStack[] items = new ItemStack[slots.length];
        for (int i = 0; i < slots.length; i++) {
            items[i] = furnace.getInventory().getItem(slots[i]);
        }

        PersistentDataContainer data = state.getPersistentDataContainer();
        data.set(SPECIALIST_FURNACE_ITEMS, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(items));
        data.set(SPECIALIST_FURNACE_BURN, PersistentDataType.INTEGER, furnace.getBurnTicks());
        data.set(SPECIALIST_FURNACE_EXPERIENCE, PersistentDataType.FLOAT, furnace.getExperience());
        state.update(false, false);
        furnace.setUnsaved(false);
    }

    /**
     * Opens the GUI of a furnace for a player, if both are still there.
     *
     * @param player The player.
     * @param block The furnace.
     */
    public static void open(Player player, Block block) {
        if (!player.isOnline() || player.isDead() || !isInReach(player, block)) {
            return;
        }
        SpecialistFurnace furnace = wake(block);
        if (Objects.nonNull(furnace)) {
            addGuides(furnace, player);
            player.openInventory(furnace.getInventory());
        }
    }

    /**
     * Adds the arrows and flames that explain the slots. The GUI is shared, so they are in the language of whoever opened
     * it last.
     */
    private static void addGuides(SpecialistFurnace furnace, Player player) {
        SpecialistFurnaceType type = furnace.getType();
        boolean isSmoker = type == SpecialistFurnaceType.SMOKER;
        ItemStack arrow = MobHeadUtils.createCustomHead(type.getArrowTexture(), Lang.getFor(player, "gui.specialistfurnace.smelting"));
        setLore(arrow, List.of(
                Lang.getFor(player, isSmoker ? "gui.specialistfurnace.input_top" : "gui.specialistfurnace.input_left"),
                Lang.getFor(player, isSmoker ? "gui.specialistfurnace.output_bottom" : "gui.specialistfurnace.output_right"),
                Lang.getFor(player, "gui.specialistfurnace.together")));
        for (int slot : type.getArrowSlots()) {
            furnace.getInventory().setItem(slot, arrow);
        }

        ItemStack flame = new ItemStack(Material.BLAZE_POWDER);
        ItemMeta meta = flame.getItemMeta();
        if (Objects.nonNull(meta)) {
            meta.setDisplayName(ChatUtils.translateToColor(Lang.getFor(player, "gui.specialistfurnace.fuel")));
            flame.setItemMeta(meta);
        }
        double coalTicks = ItemType.COAL.getBurnDuration() * type.getFuelMultiplier();
        long itemsPerCoal = Math.round(coalTicks * type.getInputSlots().length / type.getCookTicks());
        setLore(flame, List.of(
                Lang.getFor(player, "gui.specialistfurnace.fuel_slot"),
                Lang.getFor(player, "gui.specialistfurnace.fuel_amount", "amount", itemsPerCoal)));
        for (int slot : type.getFlameSlots()) {
            furnace.getInventory().setItem(slot, flame);
        }
    }

    private static void setLore(ItemStack item, List<String> lines) {
        ItemMeta meta = item.getItemMeta();
        if (Objects.nonNull(meta)) {
            meta.setLore(lines.stream().map(ChatUtils::translateToColor).toList());
            item.setItemMeta(meta);
        }
    }

    private static boolean isInReach(HumanEntity player, Block block) {
        return player.getWorld().equals(block.getWorld())
                && player.getLocation().distanceSquared(block.getLocation().toCenterLocation()) <= MAX_VIEW_DISTANCE_SQUARED;
    }

    /**
     * Marks a player as the one using a furnace, who receives the experience of what is taken out, and the mcMMO Smelting
     * experience of what it smelts.
     *
     * @param furnace The furnace.
     * @param player The player.
     */
    public static void setUser(SpecialistFurnace furnace, Player player) {
        // Whatever the previous user took is theirs
        settleTakenItems(furnace);
        furnace.setLastUser(player.getUniqueId());
        furnace.setUnsaved(true);
        if (SpecialistFurnaceType.isSpecialist(furnace.getBlock().getType())
                && mcMMO.p.getSkillTools().doesPlayerHaveSkillPermission(player, PrimarySkillType.SMELTING)) {
            ContainerMetadataUtils.processContainerOwnership(furnace.getBlock().getState(), player);
        }
    }

    /**
     * Saves a furnace whose GUI a player closed.
     *
     * @param furnace The furnace.
     */
    public static void handleClose(SpecialistFurnace furnace) {
        // A furnace that is no longer tracked was already saved or emptied
        if (furnaces.get(furnace.getBlock()) != furnace) {
            return;
        }
        settleTakenItems(furnace);
        save(furnace);
    }

    /**
     * Closes a furnace for everyone and saves it, used before its block is taken along by a ship.
     *
     * @param block The block.
     */
    public static void release(Block block) {
        SpecialistFurnace furnace = furnaces.get(block);
        if (Objects.isNull(furnace)) {
            return;
        }
        closeViewers(furnace);
        settleTakenItems(furnace);
        save(furnace);
        furnaces.remove(block);
    }

    private static void closeViewers(SpecialistFurnace furnace) {
        for (HumanEntity viewer : List.copyOf(furnace.getInventory().getViewers())) {
            viewer.closeInventory();
        }
    }

    /**
     * Makes sure a newly placed furnace starts empty, and lets a furnace notice a hopper or rail placed under it.
     *
     * @param block The placed block.
     */
    public static void handlePlace(Block block) {
        if (!SpecialistFurnaceType.isSpecialist(block.getType())) {
            wake(block.getRelative(BlockFace.UP));
            return;
        }

        SpecialistFurnace previous = furnaces.remove(block);
        if (Objects.nonNull(previous)) {
            dropContents(previous);
        }
        unreadable.remove(block);
        // An item copied from a furnace in Creative carries its contents
        if (block.getState() instanceof TileState state && state.getPersistentDataContainer().has(SPECIALIST_FURNACE_ITEMS)) {
            state.getPersistentDataContainer().remove(SPECIALIST_FURNACE_ITEMS);
            state.getPersistentDataContainer().remove(SPECIALIST_FURNACE_BURN);
            state.getPersistentDataContainer().remove(SPECIALIST_FURNACE_EXPERIENCE);
            state.update(false, false);
        }
    }

    /**
     * Lets hoppers and droppers only insert what the furnace has room for: items to smelt from above, and fuel from the
     * sides. The inserted item is picked up from the block's real inventory on the next tick.
     *
     * @param e The event.
     */
    public static void handleHopper(InventoryMoveItemEvent e) {
        if (isSpecialistInventory(e.getSource())) {
            wake(e.getSource().getLocation().getBlock());
        }
        if (!isSpecialistInventory(e.getDestination())) {
            return;
        }

        Location destination = e.getDestination().getLocation();
        Location source = e.getSource().getLocation();
        SpecialistFurnace furnace = wake(destination.getBlock());
        if (Objects.isNull(furnace)) {
            e.setCancelled(true);
            return;
        }
        boolean isFromAbove = Objects.nonNull(source) && source.getBlockY() > destination.getBlockY();
        if (canInsert(furnace, e.getItem(), isFromAbove)) {
            return;
        }
        e.setCancelled(true);
        if (e.getSource().getType() == InventoryType.HOPPER) {
            insertNextItem(furnace, e, isFromAbove);
        }
    }

    private static boolean canInsert(SpecialistFurnace furnace, ItemStack item, boolean isFromAbove) {
        SpecialistFurnaceType type = furnace.getType();
        return isFromAbove ? isSmeltable(type, item) && hasRoom(furnace.getInventory(), item, type.getInputSlots())
                : isFuel(item) && hasRoom(furnace.getInventory(), item, new int[]{type.getFuelSlot()});
    }

    /**
     * Inserts the first item of a hopper that the furnace does accept. A cancelled event makes the hopper give up on
     * everything behind the refused item, while a normal furnace would still receive it.
     */
    private static void insertNextItem(SpecialistFurnace furnace, InventoryMoveItemEvent e, boolean isFromAbove) {
        for (int slot = 0; slot < e.getSource().getSize(); slot++) {
            ItemStack item = e.getSource().getItem(slot);
            // The server restores the amount of the refused stack after this event, so it can never be taken from
            if (isEmpty(item) || item.isSimilar(e.getItem()) || !canInsert(furnace, item.asOne(), isFromAbove)) {
                continue;
            }
            if (isFromAbove) {
                insertInput(furnace, item.asOne());
            } else {
                insert(furnace.getInventory(), item.asOne(), new int[]{furnace.getType().getFuelSlot()});
            }
            e.getSource().setItem(slot, item.getAmount() == 1 ? null : item.asQuantity(item.getAmount() - 1));
            furnace.setUnsaved(true);
            return;
        }
    }

    /**
     * Determines if an inventory is the real one of a Blast Furnace or Smoker in the world.
     *
     * @param inventory The inventory.
     * @return True if the inventory belongs to the block.
     */
    public static boolean isSpecialistInventory(Inventory inventory) {
        return inventory instanceof FurnaceInventory && Objects.nonNull(inventory.getLocation())
                && SpecialistFurnaceType.isSpecialist(inventory.getLocation().getBlock().getType());
    }

    /**
     * Determines if vanilla is trying to light a Blast Furnace or Smoker, which it never may.
     *
     * @param block The furnace.
     * @return True if the burn is vanilla's.
     */
    public static boolean isVanillaBurn(Block block) {
        return !igniting && SpecialistFurnaceType.isSpecialist(block.getType());
    }

    /**
     * Determines if an item can be used as fuel.
     *
     * @param item The item.
     * @return True if the item is fuel.
     */
    public static boolean isFuel(ItemStack item) {
        return !isEmpty(item) && item.getType().isFuel() && CustomItemUtils.isAllowed(item, CustomItemUtils.Station.FURNACE);
    }

    /**
     * Determines if an item can be smelted in a type of furnace.
     *
     * @param type The type of furnace.
     * @param item The item.
     * @return True if the item can be smelted.
     */
    public static boolean isSmeltable(SpecialistFurnaceType type, ItemStack item) {
        return Objects.nonNull(getRecipe(type, item));
    }

    private static CookingRecipe<?> getRecipe(SpecialistFurnaceType type, ItemStack item) {
        if (isEmpty(item) || !CustomItemUtils.isAllowed(item, CustomItemUtils.Station.FURNACE)) {
            return null;
        }
        // Food belongs in the Smoker, and anything else a normal furnace smelts can go in the Blast Furnace
        if (type == SpecialistFurnaceType.BLAST_FURNACE && isSmeltable(SpecialistFurnaceType.SMOKER, item)) {
            return null;
        }
        // Produce shows seasonal lore in a player's inventory, which its recipes do not expect
        ItemStack plain = Objects.nonNull(Produce.getType(item)) ? Produce.withoutLore(item) : item;
        for (CookingRecipe<?> recipe : recipes.computeIfAbsent(type, SpecialistFurnaceUtils::findRecipes)) {
            if (recipe.getInputChoice().test(plain)) {
                return recipe;
            }
        }
        return null;
    }

    /**
     * Finds every recipe of a type of furnace, with those for one exact item ahead of those for any item of a material.
     */
    private static List<CookingRecipe<?>> findRecipes(SpecialistFurnaceType type) {
        List<CookingRecipe<?>> found = new ArrayList<>();
        Iterator<Recipe> iterator = Bukkit.recipeIterator();
        while (iterator.hasNext()) {
            Recipe recipe = iterator.next();
            boolean isMatch = type == SpecialistFurnaceType.SMOKER ? recipe instanceof SmokingRecipe
                    : recipe instanceof BlastingRecipe || recipe instanceof FurnaceRecipe;
            if (!isMatch) {
                continue;
            }
            CookingRecipe<?> cooking = (CookingRecipe<?>) recipe;
            if (cooking.getInputChoice() instanceof RecipeChoice.ExactChoice) {
                found.addFirst(cooking);
            } else {
                found.add(cooking);
            }
        }
        return found;
    }

    private static boolean isEmpty(ItemStack item) {
        return Objects.isNull(item) || item.isEmpty();
    }

    /**
     * Determines if a whole stack fits into some slots of an inventory.
     */
    private static boolean hasRoom(Inventory inventory, ItemStack item, int[] slots) {
        int room = 0;
        for (int slot : slots) {
            ItemStack current = inventory.getItem(slot);
            if (isEmpty(current)) {
                room += item.getMaxStackSize();
            } else if (current.isSimilar(item)) {
                room += current.getMaxStackSize() - current.getAmount();
            }
        }
        return room >= item.getAmount();
    }

    /**
     * Adds a stack to some slots of an inventory, filling up matching stacks before using empty slots.
     *
     * @param inventory The inventory.
     * @param item The stack, which is not changed.
     * @param slots The slots.
     * @return How many items did not fit.
     */
    public static int insert(Inventory inventory, ItemStack item, int[] slots) {
        int left = item.getAmount();
        for (boolean isFillingEmpty : new boolean[]{false, true}) {
            for (int slot : slots) {
                ItemStack current = inventory.getItem(slot);
                boolean isSlotEmpty = isEmpty(current);
                if (left == 0 || isSlotEmpty != isFillingEmpty || (!isSlotEmpty && !current.isSimilar(item))) {
                    continue;
                }
                int amount = isSlotEmpty ? 0 : current.getAmount();
                int moved = Math.min(left, item.getMaxStackSize() - amount);
                if (moved > 0) {
                    inventory.setItem(slot, item.asQuantity(amount + moved));
                    left -= moved;
                }
            }
        }
        return left;
    }

    /**
     * Adds a stack to the input slots of a furnace, spread evenly so that as many items as possible smelt at once.
     *
     * @param furnace The furnace.
     * @param item The stack, which is not changed.
     * @return How many items did not fit.
     */
    public static int insertInput(SpecialistFurnace furnace, ItemStack item) {
        Inventory inventory = furnace.getInventory();
        for (int left = item.getAmount(); left > 0; left--) {
            int bestSlot = -1;
            int bestAmount = item.getMaxStackSize();
            for (int slot : furnace.getType().getInputSlots()) {
                ItemStack current = inventory.getItem(slot);
                if (!isEmpty(current) && !current.isSimilar(item)) {
                    continue;
                }
                int amount = isEmpty(current) ? 0 : current.getAmount();
                if (amount < bestAmount) {
                    bestSlot = slot;
                    bestAmount = amount;
                }
            }
            if (bestSlot == -1) {
                return left;
            }
            inventory.setItem(bestSlot, item.asQuantity(bestAmount + 1));
        }
        return 0;
    }

    /**
     * Empties one input slot by moving its items onto the same item in other input slots.
     *
     * @param furnace The furnace.
     * @return True if a slot was emptied.
     */
    public static boolean freeInput(SpecialistFurnace furnace) {
        Inventory inventory = furnace.getInventory();
        int freedSlot = -1;
        int[] freedInto = null;
        for (int slot : furnace.getType().getInputSlots()) {
            ItemStack item = inventory.getItem(slot);
            if (isEmpty(item)) {
                continue;
            }
            int[] matching = IntStream.of(furnace.getType().getInputSlots())
                    .filter(other -> other != slot && item.isSimilar(inventory.getItem(other))).toArray();
            boolean isSmallest = freedSlot == -1 || item.getAmount() <= inventory.getItem(freedSlot).getAmount();
            if (isSmallest && hasRoom(inventory, item, matching)) {
                freedSlot = slot;
                freedInto = matching;
            }
        }
        if (freedSlot == -1) {
            return false;
        }

        ItemStack freed = inventory.getItem(freedSlot);
        inventory.setItem(freedSlot, null);
        insert(inventory, freed, freedInto);
        return true;
    }

    /**
     * Advances every furnace in use by a tick.
     */
    private static void tickAll() {
        for (SpecialistFurnace furnace : List.copyOf(furnaces.values())) {
            // Closing a GUI below may have already released another furnace
            if (furnaces.get(furnace.getBlock()) != furnace) {
                continue;
            }
            try {
                tick(furnace);
            } catch (RuntimeException e) {
                furnaces.remove(furnace.getBlock());
                closeViewers(furnace);
                AranarthCore.getInstance().getLogger().log(Level.SEVERE, "The furnace at " + furnace.getBlock().getLocation() + " stopped", e);
            }
        }
    }

    private static void tick(SpecialistFurnace furnace) {
        Block block = furnace.getBlock();
        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            closeViewers(furnace);
            furnaces.remove(block);
            return;
        }
        if (block.getType() != furnace.getType().getMaterial()) {
            closeViewers(furnace);
            // Bending may only be covering the furnace for a moment
            if (!TempBlock.isTempBlock(block)) {
                furnaces.remove(block);
                settleTakenItems(furnace);
                dropContents(furnace);
            }
            return;
        }

        settleTakenItems(furnace);
        FurnaceInventory hatch = ((Furnace) block.getState(false)).getInventory();
        ItemStack next = getNextExtracted(furnace, hatch);
        boolean isExtracting = Objects.nonNull(next) && canExtract(block, next);
        emptyHatch(furnace, hatch, isExtracting);
        boolean isSmelting = smelt(furnace);
        if (isExtracting) {
            fillHatch(furnace, hatch);
        }
        rememberOutputs(furnace);
        updateProgressPanes(furnace);

        if (furnace.isUnsaved()) {
            save(furnace);
        }
        if (block.getBlockData() instanceof Lightable lightable && lightable.isLit() != isSmelting) {
            lightable.setLit(isSmelting);
            // Observers notice this, as with a normal furnace
            block.setBlockData(lightable, true);
        }
        for (HumanEntity viewer : List.copyOf(furnace.getInventory().getViewers())) {
            if (!isInReach(viewer, block)) {
                viewer.closeInventory();
            }
        }

        boolean isWaitingForHopper = Objects.nonNull(next) && isExtractor(block.getRelative(BlockFace.DOWN).getType());
        if (!isSmelting && !isWaitingForHopper && hatch.isEmpty() && furnace.getInventory().getViewers().isEmpty()) {
            furnaces.remove(block);
        }
    }

    /**
     * Drops everything a destroyed furnace held, along with its experience.
     */
    private static void dropContents(SpecialistFurnace furnace) {
        closeViewers(furnace);
        Location location = furnace.getBlock().getLocation().toCenterLocation();
        for (int slot : getItemSlots(furnace.getType())) {
            ItemStack item = furnace.getInventory().getItem(slot);
            if (!isEmpty(item)) {
                location.getWorld().dropItemNaturally(location, item);
                furnace.getInventory().setItem(slot, null);
            }
        }
        spawnExperience(location, takeExperience(furnace));
    }

    /**
     * Rewards the last user for every item that left the outputs since they were last checked, however it was taken.
     */
    private static void settleTakenItems(SpecialistFurnace furnace) {
        Map<Material, Integer> current = countOutputs(furnace);
        Player player = Objects.isNull(furnace.getLastUser()) ? null : Bukkit.getPlayer(furnace.getLastUser());
        Map<Material, Integer> known = new EnumMap<>(furnace.getKnownOutputs());
        rememberOutputs(furnace);
        for (Map.Entry<Material, Integer> entry : known.entrySet()) {
            int taken = entry.getValue() - current.getOrDefault(entry.getKey(), 0);
            if (taken <= 0) {
                continue;
            }
            furnace.setUnsaved(true);
            if (Objects.isNull(player)) {
                continue;
            }
            // Quests and mcMMO's experience boost listen to this event
            FurnaceExtractEvent event = new FurnaceExtractEvent(player, furnace.getBlock(), new ItemStack(entry.getKey()), taken, takeExperience(furnace));
            Bukkit.getPluginManager().callEvent(event);
            spawnExperience(player.getLocation(), event.getExpToDrop());
        }
    }

    private static Map<Material, Integer> countOutputs(SpecialistFurnace furnace) {
        Map<Material, Integer> counts = new EnumMap<>(Material.class);
        for (int slot : furnace.getType().getOutputSlots()) {
            ItemStack item = furnace.getInventory().getItem(slot);
            if (!isEmpty(item)) {
                counts.merge(item.getType(), item.getAmount(), Integer::sum);
            }
        }
        return counts;
    }

    private static void rememberOutputs(SpecialistFurnace furnace) {
        furnace.getKnownOutputs().clear();
        furnace.getKnownOutputs().putAll(countOutputs(furnace));
    }

    /**
     * Empties the experience of a furnace. As in vanilla, a leftover fraction is the chance of one more point.
     */
    private static int takeExperience(SpecialistFurnace furnace) {
        int whole = (int) furnace.getExperience();
        float fraction = furnace.getExperience() - whole;
        furnace.setExperience(0);
        return whole + (ThreadLocalRandom.current().nextFloat() < fraction ? 1 : 0);
    }

    private static void spawnExperience(Location location, int amount) {
        if (amount > 0) {
            location.getWorld().spawn(location, ExperienceOrb.class, orb -> orb.setExperience(amount));
        }
    }

    /**
     * Provides the item a hopper takes next: the one already in the hatch, the first output, or an emptied bucket.
     */
    private static ItemStack getNextExtracted(SpecialistFurnace furnace, FurnaceInventory hatch) {
        if (!isEmpty(hatch.getResult())) {
            return hatch.getResult();
        }
        int slot = getExtractedSlot(furnace);
        return slot == -1 ? null : furnace.getInventory().getItem(slot);
    }

    private static int getExtractedSlot(SpecialistFurnace furnace) {
        for (int slot : furnace.getType().getOutputSlots()) {
            if (!isEmpty(furnace.getInventory().getItem(slot))) {
                return slot;
            }
        }
        ItemStack fuel = furnace.getInventory().getItem(furnace.getType().getFuelSlot());
        return isEmpty(fuel) || fuel.getType().isFuel() ? -1 : furnace.getType().getFuelSlot();
    }

    private static boolean isExtractor(Material below) {
        return below == Material.HOPPER || Tag.RAILS.isTagged(below);
    }

    /**
     * Determines if a hopper or hopper minecart under a furnace is ready to take an item.
     */
    private static boolean canExtract(Block block, ItemStack item) {
        Block below = block.getRelative(BlockFace.DOWN);
        if (below.getBlockData() instanceof Hopper hopper) {
            return hopper.isEnabled() && below.getState(false) instanceof Container container && hasRoomForOne(container.getInventory(), item);
        }
        if (!Tag.RAILS.isTagged(below.getType())) {
            return false;
        }
        for (HopperMinecart minecart : below.getWorld().getNearbyEntitiesByType(HopperMinecart.class, below.getLocation().toCenterLocation(),
                MINECART_SEARCH_RADIUS)) {
            if (minecart.isEnabled() && hasRoomForOne(minecart.getInventory(), item)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasRoomForOne(Inventory inventory, ItemStack item) {
        return hasRoom(inventory, item.asOne(), IntStream.range(0, inventory.getSize()).toArray());
    }

    /**
     * Moves what hoppers inserted into the furnace, as well as anything left in the block from before it had its own GUI.
     */
    private static void emptyHatch(SpecialistFurnace furnace, FurnaceInventory hatch, boolean isExtracting) {
        int[] outputSlots = furnace.getType().getOutputSlots();
        ItemStack input = hatch.getSmelting();
        if (!isEmpty(input)) {
            int left = isSmeltable(furnace.getType(), input) ? insertInput(furnace, input) : insert(furnace.getInventory(), input, outputSlots);
            if (left < input.getAmount()) {
                hatch.setSmelting(left == 0 ? null : input.asQuantity(left));
                furnace.setUnsaved(true);
            }
        }
        ItemStack fuel = hatch.getFuel();
        if (!isEmpty(fuel)) {
            int[] slots = isFuel(fuel) ? new int[]{furnace.getType().getFuelSlot()} : outputSlots;
            int left = insert(furnace.getInventory(), fuel, slots);
            if (left < fuel.getAmount()) {
                hatch.setFuel(left == 0 ? null : fuel.asQuantity(left));
                furnace.setUnsaved(true);
            }
        }
        ItemStack result = hatch.getResult();
        if (!isEmpty(result) && !isExtracting) {
            int left = insert(furnace.getInventory(), result, outputSlots);
            if (left < result.getAmount()) {
                hatch.setResult(left == 0 ? null : result.asQuantity(left));
                furnace.setUnsaved(true);
            }
        }
    }

    /**
     * Puts one item where the hopper under the furnace can take it.
     */
    private static void fillHatch(SpecialistFurnace furnace, FurnaceInventory hatch) {
        int slot = getExtractedSlot(furnace);
        if (slot == -1 || !isEmpty(hatch.getResult())) {
            return;
        }
        ItemStack item = furnace.getInventory().getItem(slot);
        hatch.setResult(item.asOne());
        furnace.getInventory().setItem(slot, item.getAmount() == 1 ? null : item.asQuantity(item.getAmount() - 1));
        furnace.setUnsaved(true);
    }

    /**
     * Advances the batch by a tick. Everything in the input slots finishes at the same moment, including items that were
     * added while the batch was already smelting.
     *
     * @return True if anything is smelting.
     */
    private static boolean smelt(SpecialistFurnace furnace) {
        int[] ready = IntStream.range(0, furnace.getType().getInputSlots().length).filter(index -> isReady(furnace, index)).toArray();
        if (ready.length == 0) {
            furnace.setProgress(0);
            return false;
        }
        if (furnace.getBurnTicks() <= 0 && !ignite(furnace)) {
            return false;
        }

        furnace.setBurnTicks(furnace.getBurnTicks() - 1);
        furnace.setProgress(furnace.getProgress() + 1);
        if (furnace.getProgress() >= furnace.getType().getCookTicks()) {
            furnace.setProgress(0);
            for (int index : ready) {
                finish(furnace, index);
            }
        }
        return true;
    }

    /**
     * Determines if an input slot has something to smelt and its own output slot has room for it.
     */
    private static boolean isReady(SpecialistFurnace furnace, int index) {
        SpecialistFurnaceType type = furnace.getType();
        ItemStack input = furnace.getInventory().getItem(type.getInputSlots()[index]);
        if (isEmpty(input)) {
            return false;
        }
        if (!input.isSimilar(furnace.getSmelting()[index])) {
            furnace.getSmelting()[index] = input.asOne();
            furnace.getRecipes()[index] = getRecipe(type, input);
        }
        CookingRecipe<?> recipe = furnace.getRecipes()[index];
        return Objects.nonNull(recipe) && hasRoom(furnace.getInventory(), recipe.getResult(), new int[]{type.getOutputSlots()[index]});
    }

    /**
     * Burns one piece of fuel.
     */
    private static boolean ignite(SpecialistFurnace furnace) {
        int fuelSlot = furnace.getType().getFuelSlot();
        ItemStack fuel = furnace.getInventory().getItem(fuelSlot);
        if (!isFuel(fuel)) {
            return false;
        }

        ItemType fuelType = fuel.getType().asItemType();
        FurnaceBurnEvent event = new FurnaceBurnEvent(furnace.getBlock(), fuel.clone(), fuelType.getBurnDuration());
        igniting = true;
        try {
            Bukkit.getPluginManager().callEvent(event);
        } finally {
            igniting = false;
        }
        if (event.isCancelled() || !event.isBurning() || event.getBurnTime() <= 0) {
            return false;
        }

        if (event.willConsumeFuel()) {
            Material remainder = fuel.getType().getCraftingRemainingItem();
            if (fuel.getAmount() > 1) {
                furnace.getInventory().setItem(fuelSlot, fuel.asQuantity(fuel.getAmount() - 1));
            } else {
                furnace.getInventory().setItem(fuelSlot, Objects.isNull(remainder) ? null : new ItemStack(remainder));
            }
        }
        long burnTicks = Math.round(applyFuelEfficiency(furnace, event.getBurnTime()) * furnace.getType().getFuelMultiplier());
        furnace.setBurnTicks((int) Math.max(1, burnTicks));
        furnace.setUnsaved(true);
        return true;
    }

    /**
     * Applies mcMMO's Fuel Efficiency, which mcMMO only does itself for items in the block's real inventory.
     */
    private static int applyFuelEfficiency(SpecialistFurnace furnace, int burnTime) {
        OfflinePlayer owner = ContainerMetadataUtils.getContainerOwner(furnace.getBlock().getState(false));
        boolean isBoosted = IntStream.of(furnace.getType().getInputSlots())
                .anyMatch(slot -> ItemUtils.isSmeltable(furnace.getInventory().getItem(slot)));
        if (!isBoosted || Objects.isNull(owner) || !(owner.getPlayer() instanceof Player player)
                || !Permissions.isSubSkillEnabled(player, SubSkillType.SMELTING_FUEL_EFFICIENCY)) {
            return burnTime;
        }
        McMMOPlayer mcMMOPlayer = UserManager.getPlayer(player);
        return Objects.isNull(mcMMOPlayer) ? burnTime : mcMMOPlayer.getSmeltingManager().fuelEfficiency(burnTime);
    }

    /**
     * Turns one item of an input slot into its result, in the output slot at the same position.
     */
    private static void finish(SpecialistFurnace furnace, int index) {
        ItemStack input = furnace.getInventory().getItem(furnace.getType().getInputSlots()[index]);
        CookingRecipe<?> recipe = furnace.getRecipes()[index];
        // Gives mcMMO's Smelting experience and Second Smelt
        FurnaceSmeltEvent event = new FurnaceSmeltEvent(furnace.getBlock(), input.asOne(), recipe.getResult(), recipe);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }

        furnace.getInventory().setItem(furnace.getType().getInputSlots()[index], input.getAmount() == 1 ? null : input.asQuantity(input.getAmount() - 1));
        if (!isEmpty(event.getResult())) {
            insert(furnace.getInventory(), event.getResult(), new int[]{furnace.getType().getOutputSlots()[index]});
        }
        furnace.setExperience(furnace.getExperience() + recipe.getExperience());
        furnace.setUnsaved(true);
    }

    /**
     * Fills the slots that hold nothing else with panes. Those beside the fuel light up from left to right as the items smelt.
     */
    private static void updateProgressPanes(SpecialistFurnace furnace) {
        SpecialistFurnaceType type = furnace.getType();
        int[] progressSlots = type.getProgressSlots();
        for (int i = 0; i < progressSlots.length; i++) {
            boolean isLit = furnace.getProgress() * progressSlots.length > i * type.getCookTicks();
            setPane(furnace, progressSlots[i], isLit ? Material.ORANGE_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE);
        }
        for (int slot : type.getPaneSlots()) {
            if (isEmpty(furnace.getInventory().getItem(slot))) {
                setPane(furnace, slot, Material.GRAY_STAINED_GLASS_PANE);
            }
        }
    }

    private static void setPane(SpecialistFurnace furnace, int slot, Material material) {
        ItemStack current = furnace.getInventory().getItem(slot);
        if (isEmpty(current) || current.getType() != material) {
            furnace.getInventory().setItem(slot, createPane(material));
        }
    }

    private static ItemStack createPane(Material material) {
        ItemStack pane = new ItemStack(material);
        ItemMeta meta = pane.getItemMeta();
        if (Objects.nonNull(meta)) {
            meta.setHideTooltip(true);
            pane.setItemMeta(meta);
        }
        return pane;
    }
}
