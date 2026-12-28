package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.enums.SpecialistFurnaceType;
import com.aearost.aranarthcore.objects.SpecialistFurnace;
import com.aearost.aranarthcore.utils.SpecialistFurnaceUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.stream.IntStream;

/**
 * Handles clicks and drags in the GUI of a Blast Furnace or Smoker, so that its slots behave like those of a furnace.
 */
public class GuiSpecialistFurnaceClick {

    private static final int HOTBAR_SIZE = 9;
    private static final int STORAGE_SIZE = 36;

    /**
     * Handles a click while the GUI is open.
     *
     * @param e The event.
     */
    public void execute(InventoryClickEvent e) {
        SpecialistFurnace furnace = SpecialistFurnaceUtils.getFurnace(e.getView().getTopInventory());
        if (Objects.isNull(furnace) || Objects.isNull(e.getClickedInventory()) || !(e.getWhoClicked() instanceof Player player)) {
            return;
        }

        SpecialistFurnaceUtils.setUser(furnace, player);
        // Double-clicking gathers matching items from every slot, and the panes match nothing
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            return;
        }
        if (e.getRawSlot() >= furnace.getType().getSize()) {
            if (e.isShiftClick()) {
                e.setCancelled(true);
                moveIntoFurnace(e, furnace);
            }
            return;
        }

        if (furnace.getType().isOutput(e.getRawSlot())) {
            handleOutput(e, player);
        } else if (furnace.getType().isInput(e.getRawSlot()) || e.getRawSlot() == furnace.getType().getFuelSlot()) {
            handleInput(e, furnace, player);
        } else {
            e.setCancelled(true);
        }
    }

    /**
     * Handles dragging items across the slots of the GUI.
     *
     * @param e The event.
     */
    public void execute(InventoryDragEvent e) {
        SpecialistFurnace furnace = SpecialistFurnaceUtils.getFurnace(e.getView().getTopInventory());
        if (Objects.isNull(furnace) || !(e.getWhoClicked() instanceof Player player)) {
            return;
        }

        SpecialistFurnaceUtils.setUser(furnace, player);
        for (int rawSlot : e.getRawSlots()) {
            if (rawSlot < furnace.getType().getSize() && !isAccepted(furnace, rawSlot, e.getOldCursor())) {
                e.setCancelled(true);
                return;
            }
        }
    }

    /**
     * Moves a shift-clicked stack into the furnace: to the inputs if it can be smelted, or else to the fuel. Anything else
     * moves between the hotbar and the rest of the inventory, as with a normal furnace.
     */
    private void moveIntoFurnace(InventoryClickEvent e, SpecialistFurnace furnace) {
        ItemStack item = e.getCurrentItem();
        if (Objects.isNull(item) || item.isEmpty()) {
            return;
        }

        SpecialistFurnaceType type = furnace.getType();
        boolean isSmeltable = SpecialistFurnaceUtils.isSmeltable(type, item);
        boolean isFuel = SpecialistFurnaceUtils.isFuel(item);
        int left = item.getAmount();
        if (isSmeltable) {
            left = SpecialistFurnaceUtils.insertInput(furnace, item);
            // A stack that was spread over every slot makes way for a different item
            if (left == item.getAmount() && !isFuel && SpecialistFurnaceUtils.freeInput(furnace)) {
                left = SpecialistFurnaceUtils.insertInput(furnace, item);
            }
        }
        if (isFuel && left > 0) {
            left = SpecialistFurnaceUtils.insert(furnace.getInventory(), item.asQuantity(left), new int[]{type.getFuelSlot()});
        }
        if (!isSmeltable && !isFuel) {
            boolean isInHotbar = e.getSlot() < HOTBAR_SIZE;
            int[] slots = isInHotbar ? IntStream.range(HOTBAR_SIZE, STORAGE_SIZE).toArray() : IntStream.range(0, HOTBAR_SIZE).toArray();
            left = SpecialistFurnaceUtils.insert(e.getClickedInventory(), item, slots);
        }
        e.setCurrentItem(left == 0 ? null : item.asQuantity(left));
    }

    /**
     * Lets items only be taken from an output slot, never placed into it.
     */
    private void handleOutput(InventoryClickEvent e, Player player) {
        ItemStack cursor = e.getCursor();
        ItemStack current = e.getCurrentItem();
        boolean isPlainClick = e.getClick() == ClickType.LEFT || e.getClick() == ClickType.RIGHT;
        // Clicking with some of the same item in hand picks up the rest, as in a normal furnace
        if (isPlainClick && !cursor.isEmpty() && Objects.nonNull(current) && cursor.isSimilar(current)) {
            e.setCancelled(true);
            int total = cursor.getAmount() + current.getAmount();
            if (total <= cursor.getMaxStackSize()) {
                e.setCurrentItem(null);
                e.getView().setCursor(cursor.asQuantity(total));
            }
            return;
        }

        boolean isAllowed = switch (e.getAction()) {
            case NOTHING, PICKUP_ALL, PICKUP_SOME, PICKUP_HALF, PICKUP_ONE, PICKUP_ALL_INTO_BUNDLE, PICKUP_SOME_INTO_BUNDLE, DROP_ALL_SLOT,
                    DROP_ONE_SLOT, MOVE_TO_OTHER_INVENTORY, CLONE_STACK -> true;
            // Only onto an empty hotbar or off-hand slot
            case HOTBAR_SWAP -> getSwappedItem(e, player).isEmpty();
            default -> false;
        };
        if (!isAllowed) {
            e.setCancelled(true);
        }
    }

    /**
     * Lets only items that can be smelted into an input slot, and only fuel into the fuel slot.
     */
    private void handleInput(InventoryClickEvent e, SpecialistFurnace furnace, Player player) {
        boolean isAllowed = switch (e.getAction()) {
            case NOTHING, PICKUP_ALL, PICKUP_SOME, PICKUP_HALF, PICKUP_ONE, PICKUP_ALL_INTO_BUNDLE, PICKUP_SOME_INTO_BUNDLE, DROP_ALL_SLOT,
                    DROP_ONE_SLOT, MOVE_TO_OTHER_INVENTORY, CLONE_STACK -> true;
            case PLACE_ALL, PLACE_SOME, PLACE_ONE, SWAP_WITH_CURSOR -> isAccepted(furnace, e.getRawSlot(), e.getCursor());
            case HOTBAR_SWAP -> {
                ItemStack swapped = getSwappedItem(e, player);
                yield swapped.isEmpty() || isAccepted(furnace, e.getRawSlot(), swapped);
            }
            default -> false;
        };
        if (!isAllowed) {
            e.setCancelled(true);
        }
    }

    /**
     * Provides the item a number key or the off-hand key swaps into the clicked slot.
     */
    private ItemStack getSwappedItem(InventoryClickEvent e, Player player) {
        if (e.getClick() == ClickType.SWAP_OFFHAND) {
            return player.getInventory().getItemInOffHand();
        }
        ItemStack item = player.getInventory().getItem(e.getHotbarButton());
        return Objects.isNull(item) ? ItemStack.empty() : item;
    }

    private boolean isAccepted(SpecialistFurnace furnace, int slot, ItemStack item) {
        if (furnace.getType().isInput(slot)) {
            return SpecialistFurnaceUtils.isSmeltable(furnace.getType(), item);
        }
        return slot == furnace.getType().getFuelSlot() && SpecialistFurnaceUtils.isFuel(item);
    }
}
