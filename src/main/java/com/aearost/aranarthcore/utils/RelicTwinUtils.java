package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.gui.GuiHolder;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.RELIC_TWIN;

/**
 * Handles the display-only twin of the relics held as a pair (Kyoshi's Fans, Jet's Hook Swords): it is put in the empty
 * off-hand while the relic is in the selected slot, can never be moved, dropped or kept, and is deleted anywhere else it
 * is found.
 */
public class RelicTwinUtils {

    private static final long SYNC_INTERVAL_TICKS = 2L;
    /** The whole inventory is searched for stray twins on every this many syncs (once a second). */
    private static final int FULL_SCAN_EVERY = 10;
    private static final int OFF_HAND_SLOT = 40;
    /** The model state of every twin, which the resource pack shows as the mirrored model. */
    private static final String TWIN_STATE = "twin";
    /** The model state of the twin of closed Fans. */
    private static final String TWIN_CLOSED_STATE = "twin_closed";
    /** The model state of a twin that shows nothing, such as the twin of Hook Swords whose off-hand sword is hooked. */
    private static final String TWIN_HIDDEN_STATE = "twin_linked";

    private static BukkitTask syncTask;
    private static int syncCount;

    /**
     * Starts keeping every online player's off-hand twin in line with what they hold.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        if (Objects.nonNull(syncTask)) {
            syncTask.cancel();
        }
        syncTask = Bukkit.getScheduler().runTaskTimer(plugin, RelicTwinUtils::syncAll, SYNC_INTERVAL_TICKS, SYNC_INTERVAL_TICKS);
    }

    /**
     * Stops the sync and takes every twin away, so none is saved with a player's inventory.
     */
    public static void disable() {
        if (Objects.nonNull(syncTask)) {
            syncTask.cancel();
            syncTask = null;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            removeTwins(player);
        }
    }

    /**
     * Determines if the item is a relic twin.
     *
     * @param item The item.
     * @return True if the item is a twin.
     */
    public static boolean isTwin(ItemStack item) {
        if (Objects.isNull(item) || item.isEmpty()) {
            return false;
        }
        return item.getPersistentDataContainer().has(RELIC_TWIN, PersistentDataType.STRING);
    }

    /**
     * Determines if the player holds a relic with a twin in the selected slot and its twin in the off-hand, which its
     * powers need.
     *
     * @param player The player.
     * @param type The relic type.
     * @return True if the pair is complete.
     */
    public static boolean isHoldingPair(Player player, RelicType type) {
        PlayerInventory inventory = player.getInventory();
        ItemStack mainHand = inventory.getItemInMainHand();
        if (!RelicUtils.isRelic(mainHand) || RelicUtils.getRelicType(mainHand) != type) {
            return false;
        }
        ItemStack offHand = inventory.getItemInOffHand();
        return isTwin(offHand) && getTwinType(offHand) == type;
    }

    /**
     * Creates the display-only twin of a relic type, in the given model state. It has no relic id, so it can never be
     * treated as the relic itself.
     */
    private static ItemStack createTwin(RelicType type, String state) {
        ItemStack item = new ItemStack(type.getBaseMaterial(), 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setMaxStackSize(1);
        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), "relic_" + type.getId()));
        CustomModelDataComponent modelData = meta.getCustomModelDataComponent();
        modelData.setStrings(List.of(state));
        meta.setCustomModelDataComponent(modelData);
        meta.getPersistentDataContainer().set(RELIC_TWIN, PersistentDataType.STRING, type.getId());
        meta.setDisplayName(ChatUtils.translateToColor(Lang.getDefault(type.getNameKey())));
        meta.setLore(List.of(ChatUtils.translateToColor(Lang.getDefault("relic.twin_lore"))));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        RelicPairSwingUtils.applyTwinCooldownGroup(meta, type);
        item.setItemMeta(meta);
        return item;
    }

    private static String getTwinState(ItemStack twin) {
        ItemMeta meta = twin.getItemMeta();
        if (Objects.isNull(meta)) {
            return null;
        }
        List<String> strings = meta.getCustomModelDataComponent().getStrings();
        return strings.isEmpty() ? null : strings.getFirst();
    }

    private static RelicType getTwinType(ItemStack twin) {
        return RelicType.fromId(twin.getPersistentDataContainer().get(RELIC_TWIN, PersistentDataType.STRING));
    }

    /**
     * Syncs the player's twin and the model states of their pair right away, rather than at the next timed sync.
     *
     * @param player The player.
     */
    public static void syncNow(Player player) {
        sync(player, false);
    }

    private static void syncAll() {
        syncCount++;
        boolean isFullScan = syncCount % FULL_SCAN_EVERY == 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            sync(player, isFullScan);
        }
    }

    /**
     * Puts the twin in the empty off-hand of a player holding a paired relic, and takes it away from everyone else.
     */
    private static void sync(Player player, boolean isFullScan) {
        FansRelicUtils.syncFold(player);
        RelicPairSwingUtils.syncFastSwing(player);
        PlayerInventory inventory = player.getInventory();
        ItemStack offHand = inventory.getItemInOffHand();
        boolean isOffHandTwin = isTwin(offHand);
        RelicType wanted = getWantedTwin(player);
        if (Objects.nonNull(wanted)) {
            String state = chooseTwinState(player, inventory.getItemInMainHand());
            boolean isWrongTwin = isOffHandTwin && (getTwinType(offHand) != wanted || !state.equals(getTwinState(offHand)));
            if (offHand.isEmpty() || isWrongTwin) {
                inventory.setItemInOffHand(createTwin(wanted, state));
            }
        } else if (isOffHandTwin) {
            inventory.setItemInOffHand(null);
        }

        if (isTwin(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }
        if (isFullScan) {
            removeStrayTwins(player);
        }
    }

    /**
     * Provides the model state the twin of the held relic shows: the twin fan folds shut while its own swing cools down,
     * and the twin of Hook Swords hides while its sword is hooked into a block.
     */
    private static String chooseTwinState(Player player, ItemStack mainHand) {
        if (FansRelicUtils.isFans(mainHand) && RelicPairSwingUtils.isOffHandCoolingDown(player)) {
            return TWIN_CLOSED_STATE;
        }
        if (HookSwordsRelicUtils.isHookSwords(mainHand) && HookSwordsRelicUtils.isOffHandHooked(player)) {
            return TWIN_HIDDEN_STATE;
        }
        return TWIN_STATE;
    }

    /**
     * Provides the relic type whose twin belongs in the player's off-hand right now.
     *
     * @return The relic type, or null if no twin belongs there.
     */
    private static RelicType getWantedTwin(Player player) {
        if (player.isDead() || player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR
                || !RelicUtils.isInventoryAvailable(player)) {
            return null;
        }
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (!RelicUtils.isRelic(mainHand)) {
            return null;
        }
        RelicType type = RelicUtils.getRelicType(mainHand);
        return Objects.nonNull(type) && type.hasTwin() ? type : null;
    }

    /**
     * Deletes every twin that is not in the player's off-hand: in their inventory, armor, crafting grid or an open
     * container.
     */
    private static void removeStrayTwins(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (slot != OFF_HAND_SLOT && isTwin(contents[slot])) {
                inventory.setItem(slot, null);
            }
        }

        InventoryView view = player.getOpenInventory();
        Inventory top = view.getTopInventory();
        if (GuiHolder.isGui(view)) {
            return;
        }
        for (int slot = 0; slot < top.getSize(); slot++) {
            if (isTwin(top.getItem(slot))) {
                top.setItem(slot, null);
            }
        }
    }

    /**
     * Takes every twin away from the player at once, used before their inventory is saved or handed to another server.
     *
     * @param player The player.
     */
    public static void removeTwins(Player player) {
        if (isTwin(player.getInventory().getItemInOffHand())) {
            player.getInventory().setItemInOffHand(null);
        }
        if (isTwin(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }
        removeStrayTwins(player);
    }

    /**
     * Updates the twin once the new slot is selected, and tells a player who selects a paired relic that their off-hand
     * must be free for its powers.
     *
     * @param e The event.
     */
    public static void handleHeldChange(PlayerItemHeldEvent e) {
        Player player = e.getPlayer();
        // The new slot is only selected once the event is over
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            if (!player.isOnline()) {
                return;
            }
            sync(player, false);
            ItemStack mainHand = player.getInventory().getItemInMainHand();
            RelicType type = RelicUtils.getRelicType(mainHand);
            if (Objects.isNull(type) || !type.hasTwin() || !RelicUtils.isRelic(mainHand) || isHoldingPair(player, type)) {
                return;
            }
            if (!player.getInventory().getItemInOffHand().isEmpty()) {
                sendOffHandNeeded(player, type);
            }
        });
    }

    /**
     * Tells the player that the relic's powers need a free off-hand.
     *
     * @param player The player.
     * @param type The relic type.
     */
    public static void sendOffHandNeeded(Player player, RelicType type) {
        player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(
                Lang.getFor(player, "relic.twin_offhand_needed", "relic", Lang.getFor(player, type.getNameKey())))));
    }

    /**
     * Prevents a twin from being moved, swapped, dropped or replaced in any inventory, and deletes one clicked outside
     * the off-hand.
     *
     * @param e The event.
     * @return True if the click involved a twin and was cancelled.
     */
    public static boolean handleInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) {
            return false;
        }

        PlayerInventory inventory = player.getInventory();
        ItemStack current = e.getCurrentItem();
        boolean isInvolved = isTwin(current) || isTwin(e.getCursor());
        if (e.getClick() == ClickType.SWAP_OFFHAND && isTwin(inventory.getItemInOffHand())) {
            isInvolved = true;
        }
        if (e.getHotbarButton() >= 0 && isTwin(inventory.getItem(e.getHotbarButton()))) {
            isInvolved = true;
        }
        if (!isInvolved) {
            return false;
        }

        e.setCancelled(true);
        boolean isOffHandSlot = e.getClickedInventory() instanceof PlayerInventory && e.getSlot() == OFF_HAND_SLOT;
        if (isTwin(current) && !isOffHandSlot) {
            e.setCurrentItem(null);
        }
        ItemStack mainHand = inventory.getItemInMainHand();
        RelicType type = RelicUtils.getRelicType(mainHand);
        if (Objects.nonNull(type) && type.hasTwin()) {
            player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(
                    Lang.getFor(player, "relic.twin_cannot_move", "relic", Lang.getFor(player, type.getNameKey())))));
        }
        return true;
    }

    /**
     * Prevents a dragged item from landing on the twin in the off-hand, and a twin from being dragged anywhere.
     *
     * @param e The event.
     */
    public static void handleInventoryDrag(InventoryDragEvent e) {
        if (isTwin(e.getOldCursor())) {
            e.setCancelled(true);
            return;
        }
        if (!(e.getWhoClicked() instanceof Player player) || !isTwin(player.getInventory().getItemInOffHand())) {
            return;
        }

        InventoryView view = e.getView();
        for (int rawSlot : e.getRawSlots()) {
            if (view.getInventory(rawSlot) instanceof PlayerInventory && view.convertSlot(rawSlot) == OFF_HAND_SLOT) {
                e.setCancelled(true);
                return;
            }
        }
    }

    /**
     * Determines if the player is using the twin in their off-hand, which is never allowed.
     *
     * @param player The player.
     * @param hand The hand the interaction uses, or null if none.
     * @return True if the interaction uses a twin.
     */
    public static boolean isOffHandTwinUse(Player player, EquipmentSlot hand) {
        return hand == EquipmentSlot.OFF_HAND && isTwin(player.getInventory().getItemInOffHand());
    }

    /**
     * Prevents the twin and the relic from being swapped between the hands.
     *
     * @param e The event.
     */
    public static void handleSwapHands(PlayerSwapHandItemsEvent e) {
        if (isTwin(e.getMainHandItem()) || isTwin(e.getOffHandItem())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents a twin from ever becoming an item entity.
     *
     * @param e The event.
     */
    public static void handleItemSpawn(ItemSpawnEvent e) {
        if (isTwin(e.getEntity().getItemStack())) {
            e.setCancelled(true);
        }
    }

    /**
     * Takes the twin out of a dying player's inventory and drops, so it is neither dropped nor kept.
     *
     * @param e The event.
     */
    public static void handleDeath(PlayerDeathEvent e) {
        removeTwins(e.getEntity());
        e.getDrops().removeIf(RelicTwinUtils::isTwin);
    }
}
