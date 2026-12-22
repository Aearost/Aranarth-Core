package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.enums.RankBoost;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.RankBoostUtils;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Displays the rank boosts GUI, which lets the player choose which bending bonuses of their rank to use.
 */
public class GuiRankBoost {

    public static final int SLOT_ENABLE_ALL = 18;
    public static final int SLOT_EXIT = 22;
    public static final int SLOT_DISABLE_ALL = 26;
    private static final int SIZE = 27;
    private static final int FIRST_BOOST_SLOT = 9;
    /** The middle of the row of boosts, left empty so that four boosts are on each side. */
    private static final int GAP_SLOT = 13;

    private final Player player;
    private final Inventory gui;

    /**
     * Creates the GUI for the given player.
     *
     * @param player The player viewing the GUI.
     */
    public GuiRankBoost(Player player) {
        this.player = player;
        this.gui = initializeGui();
    }

    /**
     * Opens the GUI for the player.
     */
    public void openGui() {
        player.closeInventory();
        player.openInventory(gui);
    }

    private Inventory initializeGui() {
        Inventory inventory = GuiHolder.create(player, SIZE, Lang.getFor(player, "gui.rankboost.title"));
        ItemStack blank = buildItem(Material.GRAY_STAINED_GLASS_PANE, "&f");
        for (int slot = 0; slot < SIZE; slot++) {
            inventory.setItem(slot, blank);
        }

        populateBoosts(player, inventory);
        inventory.setItem(SLOT_ENABLE_ALL, buildItem(Material.LIME_WOOL, Lang.getFor(player, "gui.compressor.enable_all")));
        inventory.setItem(SLOT_EXIT, buildItem(Material.BARRIER, Lang.getFor(player, "gui.exit")));
        inventory.setItem(SLOT_DISABLE_ALL, buildItem(Material.RED_WOOL, Lang.getFor(player, "gui.compressor.disable_all")));
        return inventory;
    }

    private static ItemStack buildItem(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setDisplayName(ChatUtils.translateToColor(name));
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Places the item of every boost, so that an open GUI can be refreshed without closing.
     *
     * @param player The player viewing the GUI.
     * @param inventory The inventory of the GUI.
     */
    public static void populateBoosts(Player player, Inventory inventory) {
        for (RankBoost boost : RankBoost.values()) {
            inventory.setItem(getSlot(boost), buildBoostItem(player, boost));
        }
    }

    private static int getSlot(RankBoost boost) {
        int slot = FIRST_BOOST_SLOT + boost.ordinal();
        return slot < GAP_SLOT ? slot : slot + 1;
    }

    private static ItemStack buildBoostItem(Player player, RankBoost boost) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        boolean isEnabled = !aranarthPlayer.isRankBoostDisabled(boost);
        ItemStack item = GuiToggle.buildToggleItem(player, getMaterial(boost),
                ChatUtils.translateToColor(Lang.getFor(player, "gui.rankboost." + boost.getId())), isEnabled);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        List<String> lore = new ArrayList<>();
        lore.add(ChatUtils.translateToColor(Lang.getFor(player, "gui.rankboost.current",
                "multiplier", RankBoostUtils.formatMultiplier(RankBoostUtils.getMultiplier(player, boost)))));
        if (boost.isLowerBetter()) {
            lore.add(ChatUtils.translateToColor(Lang.getFor(player, "gui.rankboost.lower_better")));
        }
        lore.add(ChatUtils.translateToColor(Lang.getFor(player, "gui.rankboost.bonus_only")));
        lore.add(ChatUtils.translateToColor(Lang.getFor(player, "gui.rankboost.click")));
        meta.setLore(lore);
        meta.setEnchantmentGlintOverride(isEnabled);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private static Material getMaterial(RankBoost boost) {
        return switch (boost) {
            case DAMAGE -> Material.IRON_SWORD;
            case COOLDOWN -> Material.CLOCK;
            case RANGE -> Material.SPYGLASS;
            case RADIUS -> Material.HEART_OF_THE_SEA;
            case SPEED -> Material.SUGAR;
            case DURATION -> Material.REDSTONE;
            case CHARGE_TIME -> Material.BLAZE_POWDER;
            case KNOCKBACK -> Material.WIND_CHARGE;
        };
    }

    /**
     * Provides the boost shown in a slot.
     *
     * @param slot The slot.
     * @return The boost, or null if the slot does not hold one.
     */
    public static RankBoost getBoostAt(int slot) {
        for (RankBoost boost : RankBoost.values()) {
            if (getSlot(boost) == slot) {
                return boost;
            }
        }
        return null;
    }
}
