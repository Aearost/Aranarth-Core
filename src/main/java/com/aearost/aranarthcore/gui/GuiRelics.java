package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RelicDestroyCause;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.items.relic.RelicItemFactory;
import com.aearost.aranarthcore.objects.Relic;
import com.aearost.aranarthcore.objects.RelicProgress;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.RelicConfig;
import com.aearost.aranarthcore.utils.RelicMissionUtils;
import com.aearost.aranarthcore.utils.RelicUtils;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Displays the {@code /relic} GUI, which lets the player see the seven relics with their missions, and every copy of a
 * relic they own or lost, as the item last looked.
 */
public class GuiRelics {

    public static final int OVERVIEW_SIZE = 27;
    public static final int HEAD_SLOT = 4;
    /** The first of the seven relic type slots on the overview, one per column of the middle row. */
    public static final int FIRST_TYPE_SLOT = 10;
    private static final int ROW = 9;
    /** Rows of copies shown on one page of a relic's page. */
    private static final int MAX_COPY_ROWS = 4;
    private static final int PAGE_SIZE = MAX_COPY_ROWS * ROW;
    private static final String DATE_FORMAT = "MMM d, yyyy";

    private final Player player;
    private final Inventory gui;

    /**
     * Creates the GUI for the given player, showing the missions and relics of the target.
     *
     * @param player The player viewing the GUI.
     * @param targetUuid The player whose missions and relics are shown.
     */
    public GuiRelics(Player player, UUID targetUuid) {
        this.player = player;
        this.gui = GuiHolder.create(player, OVERVIEW_SIZE, ChatUtils.translateToColor(Lang.getFor(player, "relic.gui_title")));
        render(player, gui, new Screen(targetUuid, null, 0));
    }

    /**
     * Opens the GUI for the player.
     */
    public void openGui() {
        player.openInventory(gui);
    }

    /**
     * Switches the open GUI to the given screen. The slots are updated in place when the screen has the same size, as a
     * relic's page has a row for every nine copies. A relic the player never owned has no page, so the GUI closes with a
     * message instead.
     *
     * @param viewer The player viewing the GUI.
     * @param inventory The GUI's current inventory.
     * @param screen The screen to show.
     */
    public static void show(Player viewer, Inventory inventory, Screen screen) {
        if (Objects.nonNull(screen.type()) && getCopies(screen.type(), screen.targetUuid()).isEmpty()) {
            String relicName = Lang.getFor(viewer, screen.type().getNameKey());
            String message = screen.targetUuid().equals(viewer.getUniqueId())
                    ? Lang.getFor(viewer, "relic.gui_never_owned", "relic", relicName)
                    : Lang.getFor(viewer, "relic.gui_never_owned_other", "player", getName(screen.targetUuid()), "relic", relicName);
            viewer.sendMessage(ChatUtils.chatMessage(message));
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> viewer.closeInventory());
            return;
        }

        int size = getSize(screen);
        if (inventory.getSize() == size) {
            render(viewer, inventory, screen);
            return;
        }

        Inventory resized = GuiHolder.create(viewer, size, ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_title")));
        render(viewer, resized, screen);
        // Opening another inventory inside the click event is unsafe, so it waits a tick
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> viewer.openInventory(resized));
    }

    /**
     * Fills the GUI with the given screen.
     *
     * @param viewer The player viewing the GUI.
     * @param inventory The GUI's inventory, already of the screen's size.
     * @param screen The screen to show.
     */
    public static void render(Player viewer, Inventory inventory, Screen screen) {
        GuiHolder holder = GuiHolder.of(inventory);
        if (Objects.isNull(holder)) {
            return;
        }

        holder.setData(screen);
        ItemStack filler = buildFiller();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, filler);
        }
        if (Objects.isNull(screen.type())) {
            inventory.setItem(HEAD_SLOT, buildHead(viewer, Bukkit.getOfflinePlayer(screen.targetUuid())));
            RelicType[] types = RelicType.values();
            for (int index = 0; index < types.length; index++) {
                inventory.setItem(FIRST_TYPE_SLOT + index, buildTypeItem(viewer, types[index], screen.targetUuid()));
            }
        } else {
            renderTypePage(viewer, inventory, screen);
        }
    }

    /**
     * Shows the player's copies of the relic between a top and a bottom row of panes, the copies they lost last.
     */
    private static void renderTypePage(Player viewer, Inventory inventory, Screen screen) {
        List<Relic> copies = getCopies(screen.type(), screen.targetUuid());
        int first = screen.page() * PAGE_SIZE;
        int shown = Math.max(0, Math.min(PAGE_SIZE, copies.size() - first));
        int rows = getCopyRows(shown);
        for (int slot = ROW; slot < (1 + rows) * ROW; slot++) {
            inventory.setItem(slot, null);
        }
        for (int index = 0; index < shown; index++) {
            int row = index / ROW;
            // Each row is centred, so a part-filled last row sits in the middle
            int inRow = Math.min(ROW, shown - row * ROW);
            int slot = (1 + row) * ROW + (ROW - inRow) / 2 + index % ROW;
            inventory.setItem(slot, buildCopyItem(viewer, copies.get(first + index), screen.targetUuid()));
        }

        int size = inventory.getSize();
        inventory.setItem(getBackSlot(size), buildButton(Material.BARRIER, Lang.getFor(viewer, "gui.back_red")));
        if (screen.page() > 0) {
            inventory.setItem(getBackSlot(size) - 1, buildButton(Material.ARROW, Lang.getFor(viewer, "relic.gui_previous")));
        }
        if (first + PAGE_SIZE < copies.size()) {
            inventory.setItem(getBackSlot(size) + 1, buildButton(Material.ARROW, Lang.getFor(viewer, "relic.gui_next")));
        }
    }

    /**
     * Provides the size of a screen: the overview, or a relic's page with a row for every nine copies on the page
     * between its two rows of panes.
     *
     * @param screen The screen.
     * @return The size in slots.
     */
    public static int getSize(Screen screen) {
        if (Objects.isNull(screen.type())) {
            return OVERVIEW_SIZE;
        }
        int onPage = Math.max(0, Math.min(PAGE_SIZE, getCopies(screen.type(), screen.targetUuid()).size() - screen.page() * PAGE_SIZE));
        return (2 + getCopyRows(onPage)) * ROW;
    }

    private static int getCopyRows(int copiesOnPage) {
        return Math.max(1, (copiesOnPage + ROW - 1) / ROW);
    }

    /**
     * Provides the back button's slot, in the middle of the bottom row.
     *
     * @param size The size of the GUI.
     * @return The slot.
     */
    public static int getBackSlot(int size) {
        return size - ROW / 2 - 1;
    }

    /**
     * Provides the number of pages a relic's page has.
     *
     * @param screen The relic's page.
     * @return The number of pages, at least 1.
     */
    public static int getPageCount(Screen screen) {
        return Math.max(1, (getCopies(screen.type(), screen.targetUuid()).size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    /**
     * Provides the copies of a relic the player owns, then the ones they lost: destroyed while theirs, or claimed by
     * them and now owned by someone else.
     */
    private static List<Relic> getCopies(RelicType type, UUID targetUuid) {
        List<Relic> owned = new ArrayList<>();
        List<Relic> lost = new ArrayList<>();
        for (Relic relic : RelicUtils.getRelics()) {
            if (relic.getType() != type) {
                continue;
            }
            boolean isOwner = relic.getOwnerUuid().equals(targetUuid);
            if (isOwner && !relic.isDestroyed()) {
                owned.add(relic);
            } else if (isOwner || relic.getFirstOwnerUuid().equals(targetUuid)) {
                lost.add(relic);
            }
        }
        owned.sort(Comparator.comparingLong(Relic::getOwnedSince));
        lost.sort(Comparator.comparingLong(GuiRelics::getLostAt));
        owned.addAll(lost);
        return owned;
    }

    private static long getLostAt(Relic relic) {
        return relic.isDestroyed() ? relic.getDestroyedAt() : relic.getOwnedSince();
    }

    private static ItemStack buildHead(Player viewer, OfflinePlayer target) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        if (head.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(target);
            String name = target.getUniqueId().equals(viewer.getUniqueId())
                    ? Lang.getFor(viewer, "relic.gui_head_self")
                    : Lang.getFor(viewer, "relic.gui_head", "player", AranarthUtils.getNickname(target));
            meta.setDisplayName(ChatUtils.translateToColor(name));
            head.setItemMeta(meta);
        }
        return head;
    }

    /**
     * Builds the icon of a relic: its power and stats, and the viewed player's mission and progress. A relic the player
     * has not unlocked is marked as locked.
     */
    private static ItemStack buildTypeItem(Player viewer, RelicType type, UUID targetUuid) {
        RelicProgress relicProgress = RelicUtils.getProgress(targetUuid, type);
        List<String> lore = new ArrayList<>();
        lore.add(ChatUtils.translateToColor(Lang.getFor(viewer, type.getPowerKey())));
        lore.add("");
        lore.addAll(RelicItemFactory.buildStatLines(type, viewer));
        lore.add("");
        long target = (long) RelicMissionUtils.getTarget(type);
        lore.add(ChatUtils.translateToColor(Lang.getFor(viewer, "relic.mission_" + type.getId(), "target", target, "worth", getPlayerWorth(type))));
        String progressLine = buildProgressLine(viewer, type, relicProgress);
        if (Objects.nonNull(progressLine)) {
            lore.add(progressLine);
        }
        lore.add("");
        lore.add(ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_click_view")));

        String name = Lang.getFor(viewer, type.getNameKey());
        if (!relicProgress.isUnlocked()) {
            // Lang values lose their leading spaces, so the gap is added here
            name += " " + Lang.getFor(viewer, "relic.gui_locked_tag");
        }
        return RelicItemFactory.createDisplayItem(type, ChatUtils.translateToColor(name), lore);
    }

    /**
     * Provides the mission progress, the claim reminder or the claim date, or null for a locked relic without a counter.
     */
    private static String buildProgressLine(Player viewer, RelicType type, RelicProgress relicProgress) {
        if (relicProgress.isClaimed()) {
            return ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_claimed", "date", formatDate(relicProgress.getClaimedAt())));
        }
        if (relicProgress.isUnlocked()) {
            return ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_waiting"));
        }
        if (type == RelicType.FANS) {
            return null;
        }
        long target = (long) RelicMissionUtils.getTarget(type);
        long progress = Math.min(target, (long) Math.floor(relicProgress.getProgress()));
        return ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_progress", "progress", progress, "target", target));
    }

    /**
     * Builds one copy as the item last looked: its custom name and enchantments, its owner, when it was unlocked and
     * when it changed hands. A lost copy also says how it was lost.
     */
    private static ItemStack buildCopyItem(Player viewer, Relic relic, UUID targetUuid) {
        boolean isLostToOther = !relic.isDestroyed() && !relic.getOwnerUuid().equals(targetUuid);
        List<String> lore = new ArrayList<>();
        lore.add(ChatUtils.translateToColor(Lang.getFor(viewer, "relic.lore_owner", "owner", getName(relic.getOwnerUuid()))));
        lore.add(ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_unlocked_on", "date", formatDate(relic.getObtainedAt()))));
        boolean isTransferred = !relic.getFirstOwnerUuid().equals(relic.getOwnerUuid());
        if (isTransferred && !isLostToOther) {
            lore.add(ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_transferred_on", "date", formatDate(relic.getOwnedSince()))));
        }
        if (relic.isDestroyed()) {
            String relicName = Lang.getFor(viewer, relic.getType().getNameKey());
            lore.add("");
            RelicDestroyCause cause = Objects.requireNonNullElse(relic.getDestroyedCause(), RelicDestroyCause.OTHER);
            lore.add(ChatUtils.translateToColor(Lang.getFor(viewer, cause.getMessageKey(), "owner",
                    getName(relic.getOwnerUuid()), "relic", relicName)));
            lore.add(ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_lost_on", "date", formatDate(relic.getDestroyedAt()))));
        } else if (isLostToOther) {
            lore.add("");
            lore.add(ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_taken_by", "player", getName(relic.getOwnerUuid()), "date",
                    formatDate(relic.getOwnedSince()))));
        }
        if (viewer.hasPermission("aranarth.relic.admin")) {
            lore.add(ChatUtils.translateToColor(Lang.getFor(viewer, "relic.gui_id", "id", relic.getId().toString().substring(0, 8))));
        }

        String name = ChatUtils.translateToColor(Lang.getFor(viewer, relic.getType().getNameKey()));
        ItemStack item = RelicItemFactory.createDisplayItem(relic.getType(), name, lore);
        applyMemory(item, relic);
        return item;
    }

    /**
     * Gives the display item the custom name and enchantments the relic last had.
     */
    private static void applyMemory(ItemStack item, Relic relic) {
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return;
        }

        if (Objects.nonNull(relic.getCustomName())) {
            meta.displayName(GsonComponentSerializer.gson().deserialize(relic.getCustomName()));
        }
        if (Objects.nonNull(relic.getEnchantments())) {
            Registry<Enchantment> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);
            for (String pair : relic.getEnchantments().split(",")) {
                int separator = pair.lastIndexOf(':');
                NamespacedKey key = NamespacedKey.fromString(pair.substring(0, Math.max(0, separator)));
                Enchantment enchantment = Objects.isNull(key) ? null : registry.get(key);
                if (Objects.nonNull(enchantment)) {
                    meta.addEnchant(enchantment, Integer.parseInt(pair.substring(separator + 1)), true);
                }
            }
        }
        item.setItemMeta(meta);
    }

    /**
     * Provides how many kills or chiblocks a player counts as in the relic's mission, shown in its mission line.
     */
    private static long getPlayerWorth(RelicType type) {
        return switch (type) {
            case KNIVES -> (long) RelicConfig.getDouble("Knives.Mission.PlayerWorth");
            case GAUNTLET -> (long) RelicConfig.getDouble("Glove.Mission.PlayerWorth");
            default -> 1;
        };
    }

    private static ItemStack buildButton(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatUtils.translateToColor(name));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildFiller() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(" ");
        item.setItemMeta(meta);
        return item;
    }

    private static String getName(UUID uuid) {
        return AranarthUtils.getNickname(Bukkit.getOfflinePlayer(uuid));
    }

    private static String formatDate(long epochMillis) {
        return new SimpleDateFormat(DATE_FORMAT).format(new Date(epochMillis));
    }

    /**
     * Stores which screen of the GUI is shown.
     *
     * @param targetUuid The player whose missions and relics are shown.
     * @param type The relic whose page is shown, or null on the overview.
     * @param page The page of the list, from 0.
     */
    public record Screen(UUID targetUuid, RelicType type, int page) {
    }
}
