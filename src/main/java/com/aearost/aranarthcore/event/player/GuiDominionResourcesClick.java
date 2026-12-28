package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.gui.GuiDominionPermissions;
import com.aearost.aranarthcore.gui.GuiDominionResourceFilters;
import com.aearost.aranarthcore.gui.GuiDominionResources;
import com.aearost.aranarthcore.gui.GuiDominionResourcesPreview;
import com.aearost.aranarthcore.gui.GuiHolder;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.DominionResourceCategory;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.block.Biome;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Handles preventing the items from being added to and from the Dominion Resources inventory.
 */
public class GuiDominionResourcesClick {

    // Tracks the pending 10-second claim timeout task for each dominion (by dominion ID)
    public static final Map<UUID, BukkitTask> claimTimerTasks = new ConcurrentHashMap<>();

    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);

        if (Objects.isNull(e.getClickedInventory()) || e.getClickedInventory() != e.getView().getTopInventory()) {
            return;
        }
        GuiHolder holder = GuiHolder.of(e.getView().getTopInventory());
        if (Objects.isNull(holder) || !(holder.getData() instanceof Map<?, ?> biomeBySlot)) {
            return;
        }

        Player player = (Player) e.getWhoClicked();
        int slot = e.getSlot();
        int invSize = e.getClickedInventory().getSize();

        // Top row - only the filter button (slot 4) opens the filter GUI
        if (slot < 9) {
            if (slot == 4) {
                Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
                if (Objects.nonNull(dominion) && DominionUtils.hasPermission(player, dominion, DominionPermission.RESOURCES)) {
                    new GuiDominionResourceFilters(player).openGui();
                    player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5F, 1F);
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.resources_no_permission")));
                }
            }
            return;
        }

        // Bottom row - back button, pagination nav, or filler
        if (slot >= invSize - 9) {
            if (slot == 40) {
                // Back button - return to dominion hub
                new GuiDominionPermissions(player).openGui();
                player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5F, 1F);
                return;
            }
            ItemStack navItem = e.getClickedInventory().getItem(slot);
            if (Objects.nonNull(navItem) && navItem.hasItemMeta()) {
                String navName = ChatUtils.stripColorFormatting(navItem.getItemMeta().getDisplayName());
                int currentPage = GuiDominionResources.playerPage.getOrDefault(player.getUniqueId(), 0);
                if (navName.equals(ChatUtils.stripColorFormatting(Lang.getFor(player, "gui.dominionresources.prev")))) {
                    new GuiDominionResources(player, currentPage - 1).openGui();
                } else if (navName.equals(ChatUtils.stripColorFormatting(Lang.getFor(player, "gui.dominionresources.next")))) {
                    new GuiDominionResources(player, currentPage + 1).openGui();
                }
            }
            return;
        }

        // Content area - biome items
        if (!(biomeBySlot.get(slot) instanceof Biome biome)) {
            return;
        }
        String biomeNameUnformatted = DominionUtils.getBiomeName(biome);

        if (e.getClick() == ClickType.RIGHT) {
            new GuiDominionResourcesPreview(player, biome).openGui();
            return;
        }

        if (e.getClick() != ClickType.LEFT) {
            return;
        }

        // Left-click - begin claim flow
        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        // The biome must be one the Dominion owns, and only members allowed to claim resources may start a claim
        if (Objects.isNull(dominion) || !DominionUtils.isHostedHere(dominion)
                || !DominionUtils.hasPermission(player, dominion, DominionPermission.RESOURCES)
                || !DominionUtils.getResourceClaimTypes(dominion).contains(biome)) {
            player.closeInventory();
            return;
        }
        dominion.setBiomeResourcesBeingClaimed(biome);
        DominionUtils.updateDominion(dominion);

        // Average claim yield across all pending slots
        List<Double> yields = dominion.getClaimFoodYields();
        int claimable = dominion.getClaimableResources();
        double avgYield;
        if (claimable == 0) {
            avgYield = DominionUtils.foodPercentageToYield(DominionUtils.getBaseFoodPercentage(dominion));
        } else {
            double sum = yields.stream().mapToDouble(Double::doubleValue).sum();
            int missing = Math.max(0, claimable - yields.size());
            avgYield = (sum + missing) / claimable;
        }
        int avgYieldPct = (int) Math.round(avgYield * 100);
        String yieldColor = avgYieldPct >= 80 ? "&a" : avgYieldPct >= 50 ? "&e" : "&c";
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.resources_available", "biome", biomeNameUnformatted,
                "chunks", claimable + "/" + DominionUtils.getMaxClaimableResourcesAmount(dominion), "color", yieldColor, "yield", avgYieldPct)));
        sendDisabledCategories(player, dominion);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.resources_enter_claims")));
        player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5F, 1F);
        player.closeInventory();

        // Start 10-second auto-cancel timer
        UUID dominionId = dominion.getId();
        BukkitTask existing = claimTimerTasks.remove(dominionId);
        if (Objects.nonNull(existing)) {
            existing.cancel();
        }
        BukkitTask task = Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            claimTimerTasks.remove(dominionId);
            if (Objects.nonNull(dominion.getBiomeResourcesBeingClaimed())) {
                dominion.setBiomeResourcesBeingClaimed(null);
                DominionUtils.updateDominion(dominion);
                // Notify the member who started the claim, who is not always the leader
                if (player.isOnline()) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.resources_timer_expired")));
                }
            }
        }, 200L); // 10 seconds
        claimTimerTasks.put(dominionId, task);
    }

    /**
     * Warns the player about the resource categories their Dominion has disabled, with how to re-enable them on hover.
     *
     * @param player The player claiming the resources.
     * @param dominion The Dominion the resources are claimed for.
     */
    private void sendDisabledCategories(Player player, Dominion dominion) {
        Set<DominionResourceCategory> disabled = dominion.getDisabledResourceCategories();
        if (disabled.isEmpty()) {
            return;
        }

        // The category names carry their own color for the GUI, which would override the red
        String categoryNames = disabled.stream()
                .map(category -> "&c" + ChatUtils.stripColorFormatting(
                        Lang.getFor(player, "gui.dominionresourcefilters.category_" + category.name().toLowerCase())))
                .collect(Collectors.joining("&7, "));
        String message = ChatUtils.chatMessage(Lang.getFor(player, "dominion.resources_categories_disabled", "categories", categoryNames));
        String hint = ChatUtils.translateToColor(Lang.getFor(player, "dominion.resources_categories_hint"));
        player.sendMessage(LegacyComponentSerializer.legacySection().deserialize(message)
                .hoverEvent(HoverEvent.showText(LegacyComponentSerializer.legacySection().deserialize(hint))));
    }
}
