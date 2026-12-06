package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.gui.GuiInvsee;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.CreativeSwapUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Objects;
import java.util.UUID;

/**
 * Centralizes all event handling for the /ac invsee GUI.
 */
public class InvseeListener implements Listener {

    private final AranarthCore plugin;

    public InvseeListener(AranarthCore plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    // Tracked by inventory rather than title, as the title changes with the viewer's language
    private boolean isInvsee(InventoryView view) {
        return GuiInvsee.getOpenInvsees().containsKey(view.getTopInventory());
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!isInvsee(e.getView())) {
            return;
        }
        if (!(e.getWhoClicked() instanceof Player viewer)) {
            return;
        }

        UUID targetUUID = GuiInvsee.getOpenInvsees().get(e.getInventory());
        if (Objects.isNull(targetUUID)) {
            return;
        }

        // A double-click would gather copies of the target's items out of the GUI
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            e.setCancelled(true);
            return;
        }

        if (GuiInvsee.isRemote(e.getInventory())) {
            handleRemoteClick(e, viewer, targetUUID);
            return;
        }

        Player target = Bukkit.getPlayer(targetUUID);
        if (Objects.isNull(target)) {
            e.setCancelled(true);
            viewer.closeInventory();
            viewer.sendMessage(ChatUtils.chatMessage(Lang.getFor(viewer, "invsee.offline")));
            return;
        }
        // The target holds their creative inventory, so nothing may be moved in or out of it
        if (CreativeSwapUtils.isSwapped(targetUUID) && (e.getClickedInventory() == e.getInventory()
                || e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY)) {
            e.setCancelled(true);
            viewer.sendMessage(ChatUtils.chatMessage(Lang.getFor(viewer, "user.edit_blocked_target_creative",
                    "player", AranarthUtils.getNickname(target))));
            return;
        }
        // Once the click is applied, anyone viewing the target from the other server sees the change
        scheduleRefresh(target);

        // Viewer's own inventory (bottom section)
        if (Objects.nonNull(e.getClickedInventory()) && e.getClickedInventory() != e.getInventory()) {
            if (e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
                e.setCancelled(true);
                ItemStack item = normalize(e.getCurrentItem());
                if (Objects.isNull(item)) {
                    return;
                }
                if (isBlockedFromEditing(viewer)) {
                    return;
                }

                int targetSlot = findAvailableSlot(target, item);
                if (targetSlot == -1) {
                    return;
                }

                ItemStack existing = normalize(target.getInventory().getItem(targetSlot));
                if (Objects.nonNull(existing) && existing.isSimilar(item)) {
                    int space = existing.getMaxStackSize() - existing.getAmount();
                    int toMove = Math.min(space, item.getAmount());
                    existing.setAmount(existing.getAmount() + toMove);
                    target.getInventory().setItem(targetSlot, existing);
                    e.getInventory().setItem(toGuiSlot(targetSlot), existing.clone());
                    item.setAmount(item.getAmount() - toMove);
                    e.setCurrentItem(item.getAmount() <= 0 ? null : item);
                } else {
                    target.getInventory().setItem(targetSlot, item.clone());
                    e.getInventory().setItem(toGuiSlot(targetSlot), item.clone());
                    e.setCurrentItem(null);
                }
            }
            return;
        }

        // Top (invsee) inventory
        e.setCancelled(true);
        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }

        int slot = e.getSlot();

        // Filler pane slots
        if (slot == 0 || slot == 5 || slot == 7 || slot == 8) {
            return;
        }

        ClickType clickType = e.getClick();
        ItemStack slotItem = normalize(e.getCurrentItem());
        ItemStack cursor = normalize(e.getView().getCursor());

        // Items can never cross between Creative mode or another world's inventory and a Survival player
        boolean isPlacing = Objects.nonNull(cursor) || (clickType == ClickType.NUMBER_KEY
                && Objects.nonNull(normalize(viewer.getInventory().getItem(e.getHotbarButton()))));
        if ((isPlacing || Objects.nonNull(slotItem)) && isBlockedFromEditing(viewer)) {
            return;
        }

        switch (clickType) {
            case LEFT -> handleLeft(e, target, slot, slotItem, cursor);
            case RIGHT -> handleRight(e, target, slot, slotItem, cursor);
            case SHIFT_LEFT, SHIFT_RIGHT -> handleShift(e, viewer, target, slot, slotItem);
            case NUMBER_KEY -> handleNumberKey(e, viewer, target, slot, slotItem);
            case DROP -> handleDrop(e, target, slot, slotItem, false);
            case CONTROL_DROP -> handleDrop(e, target, slot, slotItem, true);
            default -> {
            } // Double-click, middle-click, etc.
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent e) {
        if (isInvsee(e.getView())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent e) {
        if (isInvsee(e.getView())) {
            Inventory inv = e.getInventory();
            if (GuiInvsee.isRemote(inv) && NetworkManager.isActive()) {
                UUID targetUuid = GuiInvsee.getOpenInvsees().get(inv);
                if (Objects.nonNull(targetUuid)) {
                    NetworkManager.getInstance().publishInvseeUnwatch(e.getPlayer().getUniqueId(), targetUuid,
                            GuiInvsee.isRemoteEnder(inv) ? NetworkManager.CONTAINER_ENDER_CHEST : NetworkManager.CONTAINER_INVENTORY);
                }
            }
            GuiInvsee.close(inv);
        }
    }

    /**
     * Sends the viewer's changes to a copy of an inventory or ender chest on the other server.
     */
    private void handleRemoteClick(InventoryClickEvent e, Player viewer, UUID targetUuid) {
        Inventory gui = e.getInventory();
        String container = GuiInvsee.isRemoteEnder(gui) ? NetworkManager.CONTAINER_ENDER_CHEST : NetworkManager.CONTAINER_INVENTORY;
        if (!NetworkManager.isActive() || Objects.isNull(NetworkManager.getInstance().getRemotePlayer(targetUuid))) {
            e.setCancelled(true);
            return;
        }
        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }
        NetworkManager network = NetworkManager.getInstance();

        // Viewer's own inventory (bottom section), where only shift-clicks reach the target
        if (e.getClickedInventory() != gui) {
            if (e.isShiftClick()) {
                e.setCancelled(true);
                ItemStack item = normalize(e.getCurrentItem());
                if (Objects.isNull(item) || isBlockedFromEditing(viewer)) {
                    return;
                }
                e.setCurrentItem(null);
                network.publishInvseePut(viewer.getUniqueId(), targetUuid, container, -1, item.clone());
            }
            return;
        }

        e.setCancelled(true);
        int slot = e.getSlot();
        if (container.equals(NetworkManager.CONTAINER_INVENTORY) && (slot == 0 || slot == 5 || slot == 7 || slot == 8)) {
            return;
        }
        ClickType clickType = e.getClick();
        ItemStack slotItem = normalize(e.getCurrentItem());
        ItemStack cursor = normalize(e.getView().getCursor());
        if (Objects.isNull(cursor)) {
            if (Objects.nonNull(slotItem) && (clickType == ClickType.LEFT || clickType == ClickType.RIGHT
                    || clickType == ClickType.SHIFT_LEFT || clickType == ClickType.SHIFT_RIGHT)) {
                if (isBlockedFromEditing(viewer)) {
                    return;
                }
                // Cleared right away so it cannot be requested twice, and the item arrives once it is taken
                gui.setItem(slot, null);
                network.publishInvseeTake(viewer.getUniqueId(), targetUuid, container, slot, slotItem.clone());
            }
        } else if (clickType == ClickType.LEFT || clickType == ClickType.RIGHT) {
            if (isBlockedFromEditing(viewer)) {
                return;
            }
            e.getView().setCursor(null);
            network.publishInvseePut(viewer.getUniqueId(), targetUuid, container, slot, cursor.clone());
        }
    }

    /**
     * Whether the viewer may not move items into or out of another player's inventory or ender chest, as items
     * would cross between another world's inventory, such as the arena or Creative worlds, and Survival.
     */
    private boolean isBlockedFromEditing(Player viewer) {
        // In Creative mode in a Survival world, the viewer holds their creative inventory
        if (CreativeSwapUtils.isSwapped(viewer.getUniqueId())) {
            viewer.sendMessage(ChatUtils.chatMessage(Lang.getFor(viewer, "user.edit_blocked_creative")));
            return true;
        }
        if (!AranarthUtils.isSurvivalWorld(viewer.getWorld().getName())) {
            viewer.sendMessage(ChatUtils.chatMessage(Lang.getFor(viewer, "general.survival_only")));
            return true;
        }
        return false;
    }

    /**
     * Whether the player's inventory is being viewed from this server or the other one.
     */
    private boolean isWatched(UUID uuid) {
        return GuiInvsee.isBeingWatched(uuid)
                || (NetworkManager.isActive() && NetworkManager.getInstance().hasRemoteWatchers(uuid));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnderChestClick(InventoryClickEvent e) {
        checkEnderChestChange(e.getView().getTopInventory());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnderChestDrag(InventoryDragEvent e) {
        checkEnderChestChange(e.getView().getTopInventory());
    }

    /**
     * Sends the new contents of an ender chest to its viewers on the other server.
     */
    private void checkEnderChestChange(Inventory top) {
        if (top.getType() != InventoryType.ENDER_CHEST || !NetworkManager.isActive()) {
            return;
        }
        for (UUID uuid : NetworkManager.getInstance().getRemoteEnderWatchedTargets()) {
            Player owner = Bukkit.getPlayer(uuid);
            if (Objects.nonNull(owner) && owner.getEnderChest().equals(top)) {
                Bukkit.getScheduler().runTask(plugin, () -> NetworkManager.getInstance().publishRemoteEnderUpdate(owner));
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!isWatched(player.getUniqueId())) {
            return;
        }
        // Skip clicks the viewer makes inside an invsee GUI - already handled above
        if (isInvsee(e.getView())) {
            return;
        }
        scheduleRefresh(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetDrop(PlayerDropItemEvent e) {
        if (!isWatched(e.getPlayer().getUniqueId())) {
            return;
        }
        scheduleRefresh(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player player)) {
            return;
        }
        if (!isWatched(player.getUniqueId())) {
            return;
        }
        scheduleRefresh(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetConsume(PlayerItemConsumeEvent e) {
        if (!isWatched(e.getPlayer().getUniqueId())) {
            return;
        }
        scheduleRefresh(e.getPlayer());
    }

    private void scheduleRefresh(Player target) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            GuiInvsee.refreshForTarget(target);
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishRemoteInvseeUpdate(target);
            }
        });
    }

    private void handleLeft(InventoryClickEvent e, Player target, int slot,
            ItemStack slotItem, ItemStack cursor) {
        if (Objects.isNull(cursor) && Objects.isNull(slotItem)) {
            return;
        }

        if (Objects.isNull(cursor)) {
            setTargetItem(target, slot, null);
            e.getInventory().setItem(slot, null);
            e.getView().setCursor(slotItem);
        } else if (Objects.isNull(slotItem)) {
            setTargetItem(target, slot, cursor.clone());
            e.getInventory().setItem(slot, cursor.clone());
            e.getView().setCursor(null);
        } else if (slotItem.isSimilar(cursor)) {
            int space = slotItem.getMaxStackSize() - slotItem.getAmount();
            int toAdd = Math.min(space, cursor.getAmount());
            slotItem.setAmount(slotItem.getAmount() + toAdd);
            cursor.setAmount(cursor.getAmount() - toAdd);
            setTargetItem(target, slot, slotItem.clone());
            e.getInventory().setItem(slot, slotItem.clone());
            e.getView().setCursor(cursor.getAmount() <= 0 ? null : cursor);
        } else {
            setTargetItem(target, slot, cursor.clone());
            e.getInventory().setItem(slot, cursor.clone());
            e.getView().setCursor(slotItem);
        }
    }

    private void handleRight(InventoryClickEvent e, Player target, int slot,
            ItemStack slotItem, ItemStack cursor) {
        if (Objects.isNull(cursor) && Objects.isNull(slotItem)) {
            return;
        }

        if (Objects.isNull(cursor)) {
            int half = (int) Math.ceil(slotItem.getAmount() / 2.0);
            ItemStack taken = slotItem.clone();
            taken.setAmount(half);
            slotItem.setAmount(slotItem.getAmount() - half);
            setTargetItem(target, slot, slotItem.getAmount() <= 0 ? null : slotItem.clone());
            e.getInventory().setItem(slot, slotItem.getAmount() <= 0 ? null : slotItem.clone());
            e.getView().setCursor(taken);
        } else if (Objects.isNull(slotItem)) {
            ItemStack one = cursor.clone();
            one.setAmount(1);
            setTargetItem(target, slot, one.clone());
            e.getInventory().setItem(slot, one.clone());
            cursor.setAmount(cursor.getAmount() - 1);
            e.getView().setCursor(cursor.getAmount() <= 0 ? null : cursor);
        } else if (slotItem.isSimilar(cursor) && slotItem.getAmount() < slotItem.getMaxStackSize()) {
            slotItem.setAmount(slotItem.getAmount() + 1);
            setTargetItem(target, slot, slotItem.clone());
            e.getInventory().setItem(slot, slotItem.clone());
            cursor.setAmount(cursor.getAmount() - 1);
            e.getView().setCursor(cursor.getAmount() <= 0 ? null : cursor);
        } else {
            setTargetItem(target, slot, cursor.clone());
            e.getInventory().setItem(slot, cursor.clone());
            e.getView().setCursor(slotItem);
        }
    }

    private void handleShift(InventoryClickEvent e, Player viewer, Player target,
            int slot, ItemStack slotItem) {
        if (Objects.isNull(slotItem)) {
            return;
        }
        HashMap<Integer, ItemStack> leftover = viewer.getInventory().addItem(slotItem.clone());
        if (leftover.isEmpty()) {
            setTargetItem(target, slot, null);
            e.getInventory().setItem(slot, null);
        } else {
            ItemStack remaining = leftover.get(0);
            int moved = slotItem.getAmount() - remaining.getAmount();
            if (moved > 0) {
                ItemStack newAmount = slotItem.clone();
                newAmount.setAmount(remaining.getAmount());
                setTargetItem(target, slot, newAmount.clone());
                e.getInventory().setItem(slot, newAmount.clone());
            }
        }
    }

    private void handleNumberKey(InventoryClickEvent e, Player viewer, Player target,
            int slot, ItemStack slotItem) {
        int hotbarSlot = e.getHotbarButton();
        ItemStack hotbarItem = normalize(viewer.getInventory().getItem(hotbarSlot));
        setTargetItem(target, slot, Objects.nonNull(hotbarItem) ? hotbarItem.clone() : null);
        e.getInventory().setItem(slot, Objects.nonNull(hotbarItem) ? hotbarItem.clone() : null);
        viewer.getInventory().setItem(hotbarSlot, Objects.nonNull(slotItem) ? slotItem.clone() : null);
    }

    private void handleDrop(InventoryClickEvent e, Player target, int slot,
            ItemStack slotItem, boolean all) {
        if (Objects.isNull(slotItem)) {
            return;
        }
        if (all) {
            setTargetItem(target, slot, null);
            e.getInventory().setItem(slot, null);
            target.getWorld().dropItemNaturally(target.getLocation(), slotItem.clone());
        } else {
            ItemStack drop = slotItem.clone();
            drop.setAmount(1);
            slotItem.setAmount(slotItem.getAmount() - 1);
            setTargetItem(target, slot, slotItem.getAmount() <= 0 ? null : slotItem.clone());
            e.getInventory().setItem(slot, slotItem.getAmount() <= 0 ? null : slotItem.clone());
            target.getWorld().dropItemNaturally(target.getLocation(), drop);
        }
    }

    private void setTargetItem(Player target, int guiSlot, ItemStack item) {
        switch (guiSlot) {
            case 1 -> target.getInventory().setHelmet(item);
            case 2 -> target.getInventory().setChestplate(item);
            case 3 -> target.getInventory().setLeggings(item);
            case 4 -> target.getInventory().setBoots(item);
            case 6 -> target.getInventory().setItemInOffHand(item);
            default -> {
                if (guiSlot >= 9 && guiSlot <= 35) {
                    target.getInventory().setItem(guiSlot, item);
                } else if (guiSlot >= 36 && guiSlot <= 44) {
                    target.getInventory().setItem(guiSlot - 36, item);
                }
            }
        }
    }

    private int toGuiSlot(int playerSlot) {
        if (playerSlot >= 9 && playerSlot <= 35) {
            return playerSlot;
        }
        if (playerSlot >= 0 && playerSlot <= 8) {
            return playerSlot + 36;
        }
        return -1;
    }

    private int findAvailableSlot(Player target, ItemStack item) {
        for (int i = 9; i <= 35; i++) {
            ItemStack s = target.getInventory().getItem(i);
            if (!isEmpty(s) && s.isSimilar(item) && s.getAmount() < s.getMaxStackSize()) {
                return i;
            }
        }
        for (int i = 0; i <= 8; i++) {
            ItemStack s = target.getInventory().getItem(i);
            if (!isEmpty(s) && s.isSimilar(item) && s.getAmount() < s.getMaxStackSize()) {
                return i;
            }
        }
        for (int i = 9; i <= 35; i++) {
            if (isEmpty(target.getInventory().getItem(i))) {
                return i;
            }
        }
        for (int i = 0; i <= 8; i++) {
            if (isEmpty(target.getInventory().getItem(i))) {
                return i;
            }
        }
        return -1;
    }

    private ItemStack normalize(ItemStack item) {
        return (Objects.isNull(item) || item.getType() == Material.AIR) ? null : item;
    }

    private boolean isEmpty(ItemStack item) {
        return Objects.isNull(item) || item.getType() == Material.AIR;
    }
}
