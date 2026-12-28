package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.CropUtils;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Egg;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.ThrownExpBottle;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.Objects;
import java.util.function.BiPredicate;

/**
 * Provides functionality to automatically replenish a player's slot with a stack from their inventory.
 */
public class PlayerAutoReplenishSlot {

    public void execute(BlockPlaceEvent e) {
        Player player = e.getPlayer();

        // Creative placements never use up the stack, so there is nothing to replenish
        if (!player.hasPermission("aranarth.inventory") || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (aranarthPlayer.isTogglingInventoryAssist()) {
            return;
        }

        if (e.getItemInHand().getMaxStackSize() > 1 && e.getItemInHand().getAmount() - 1 == 0) {
            PlayerInventory inventory = player.getInventory();
            int placedSlot;
            if (e.getHand() == EquipmentSlot.HAND) {
                placedSlot = inventory.getHeldItemSlot();
            } else {
                placedSlot = 40; // Hardcoded value of off-hand slot
            }
            replenishSlot(player, e.getItemInHand(), placedSlot, this::isSameItem);
        }
    }

    public void execute(PlayerItemConsumeEvent e, Plugin plugin) {
        Player player = e.getPlayer();

        if (!player.hasPermission("aranarth.inventory")) {
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (aranarthPlayer.isTogglingInventoryAssist()) {
            return;
        }

        // Only replenish if consuming the last item in the stack
        if (e.getItem().getAmount() != 1) {
            return;
        }

        PlayerInventory inventory = player.getInventory();
        ItemStack referenceItem = e.getItem().clone();

        // Determine which hand the item is being consumed from
        int consumedSlot;
        if (inventory.getItemInMainHand().isSimilar(e.getItem())) {
            consumedSlot = inventory.getHeldItemSlot();
        } else {
            consumedSlot = 40; // Offhand
        }

        // Schedule replenishment to run after the item has been consumed
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            replenishSlot(player, referenceItem, consumedSlot, this::isSameItem);
        });
    }

    public void execute(PlayerDropItemEvent e) {
        Player player = e.getPlayer();

        if (!player.hasPermission("aranarth.inventory")) {
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (aranarthPlayer.isTogglingInventoryAssist()) {
            return;
        }

        // At event time the inventory is already updated; players can only drop from main hand,
        // so only replenish if the main hand slot is now empty
        PlayerInventory inventory = player.getInventory();
        if (inventory.getItemInMainHand().getType() != Material.AIR) {
            return;
        }

        replenishSlot(player, e.getItemDrop().getItemStack(), inventory.getHeldItemSlot(), this::isSameItem);
    }

    public void execute(ProjectileLaunchEvent e, Plugin plugin) {
        if (!(e.getEntity().getShooter() instanceof Player player)) {
            return;
        }

        if (!player.hasPermission("aranarth.inventory")) {
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (aranarthPlayer.isTogglingInventoryAssist()) {
            return;
        }

        Material projectileMaterial = getProjectileMaterial(e.getEntity());
        if (Objects.isNull(projectileMaterial)) {
            return;
        }

        // At event time the item is still in the player's hand, find which slot holds it
        PlayerInventory inventory = player.getInventory();
        int thrownSlot;
        if (inventory.getItemInMainHand().getType() == projectileMaterial
                && inventory.getItemInMainHand().getAmount() == 1) {
            thrownSlot = inventory.getHeldItemSlot();
        } else if (inventory.getItemInOffHand().getType() == projectileMaterial
                && inventory.getItemInOffHand().getAmount() == 1) {
            thrownSlot = 40;
        } else {
            return;
        }

        ItemStack referenceItem = inventory.getItem(thrownSlot).clone();

        // Schedule replenishment to run after the item has been removed
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            replenishSlot(player, referenceItem, thrownSlot, this::isSameItem);
        });
    }

    public void execute(PlayerItemBreakEvent e, Plugin plugin) {
        Player player = e.getPlayer();

        if (!player.hasPermission("aranarth.inventory")) {
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (aranarthPlayer.isTogglingInventoryAssist()) {
            return;
        }

        PlayerInventory inventory = player.getInventory();
        ItemStack brokenItem = e.getBrokenItem().clone();

        // Determine which slot the tool broke from
        ItemStack mainHand = inventory.getItemInMainHand();
        ItemStack offHand = inventory.getItemInOffHand();
        int brokenSlot;
        if (mainHand.getType() == brokenItem.getType()) {
            brokenSlot = inventory.getHeldItemSlot();
        } else if (offHand.getType() == brokenItem.getType()) {
            brokenSlot = 40;
        } else if (mainHand.getType() == Material.AIR) {
            brokenSlot = inventory.getHeldItemSlot();
        } else {
            brokenSlot = 40;
        }

        // Schedule replenishment to run after the item has been removed
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            replenishSlot(player, brokenItem, brokenSlot, this::isSameToolType);
        });
    }

    public void execute(PlayerInteractEvent e, Plugin plugin) {
        if (Objects.isNull(e.getItem()) || e.getItem().getType() != Material.BONE_MEAL) {
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = e.getPlayer();

        if (!player.hasPermission("aranarth.inventory")) {
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (aranarthPlayer.isTogglingInventoryAssist()) {
            return;
        }

        if (e.getItem().getAmount() != 1) {
            return;
        }

        PlayerInventory inventory = player.getInventory();
        int usedSlot = e.getHand() == EquipmentSlot.HAND ? inventory.getHeldItemSlot() : 40;
        ItemStack referenceItem = e.getItem().clone();

        // Schedule replenishment for after the server processes the bone meal use
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            ItemStack current = inventory.getItem(usedSlot);
            if (Objects.nonNull(current) && current.getType() != Material.AIR) {
                return;
            }
            replenishSlot(player, referenceItem, usedSlot, this::isSameItem);
        });
    }

    /**
     * Replenishes the slot when the last item of a stack is fed to a mob, such as breeding animals or healing a wolf.
     *
     * @param e The event.
     */
    public void execute(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Mob)) {
            return;
        }

        Player player = e.getPlayer();
        if (!player.hasPermission("aranarth.inventory")) {
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (aranarthPlayer.isTogglingInventoryAssist()) {
            return;
        }

        PlayerInventory inventory = player.getInventory();
        int usedSlot = e.getHand() == EquipmentSlot.HAND ? inventory.getHeldItemSlot() : 40;
        ItemStack usedItem = inventory.getItem(usedSlot);
        if (Objects.isNull(usedItem) || usedItem.getType() == Material.AIR || usedItem.getMaxStackSize() == 1 || usedItem.getAmount() != 1) {
            return;
        }

        ItemStack referenceItem = usedItem.clone();

        // The item is only taken after the event, and only if the mob accepted it, so an occupied slot means nothing was fed
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            if (!player.isOnline()) {
                return;
            }

            ItemStack current = inventory.getItem(usedSlot);
            if (Objects.nonNull(current) && current.getType() != Material.AIR) {
                return;
            }
            replenishSlot(player, referenceItem, usedSlot, this::isSameItem);
        });
    }

    /**
     * Maps a thrown projectile entity to the inventory item that produced it.
     */
    private Material getProjectileMaterial(Entity projectile) {
        if (projectile instanceof Egg) {
            return Material.EGG;
        }
        if (projectile instanceof Snowball) {
            return Material.SNOWBALL;
        }
        if (projectile instanceof ThrownExpBottle) {
            return Material.EXPERIENCE_BOTTLE;
        }
        return null;
    }

    /**
     * Determines if both items are the same, ignoring seasonal lore and eat speed. Items in shulker boxes can have outdated
     * or missing seasonal lore, as only the player's own inventory is kept up to date.
     *
     * @param first The first item.
     * @param second The second item.
     * @return True if the first item can replenish the second.
     */
    private boolean isSameItem(ItemStack first, ItemStack second) {
        return first.isSimilar(second) || CropUtils.isSameSeasonalItem(first, second) || CropUtils.isSameSpedUpFood(first, second);
    }

    private boolean isSameToolType(ItemStack a, ItemStack b) {
        if (a.getType() != b.getType()) {
            return false;
        }
        ItemMeta metaA = a.getItemMeta();
        ItemMeta metaB = b.getItemMeta();
        if (Objects.isNull(metaA) && Objects.isNull(metaB)) {
            return true;
        }
        if (Objects.isNull(metaA) || Objects.isNull(metaB)) {
            return false;
        }
        if (metaA.hasDisplayName() != metaB.hasDisplayName()) {
            return false;
        }
        if (metaA.hasDisplayName() && !metaA.getDisplayName().equals(metaB.getDisplayName())) {
            return false;
        }
        if (!Objects.equals(metaA.getLore(), metaB.getLore())) {
            return false;
        }
        if (!metaA.getEnchants().equals(metaB.getEnchants())) {
            return false;
        }
        return true;
    }

    private void replenishSlot(Player player, ItemStack referenceItem, int slot, BiPredicate<ItemStack, ItemStack> matcher) {
        // Inventory Assist is disabled in the arena. Checked here so it also covers replenishments
        // that are scheduled for the next tick, as the player's world may have changed by then
        if (player.getWorld().getName().startsWith("arena")) {
            return;
        }

        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();

        // Prioritize direct inventory matches before looking inside shulker boxes
        for (int i = 0; i < inventory.getSize(); i++) {
            // Skip armor slots (36-39) and off-hand slot (40) to avoid pulling equipped gear
            if (i >= 36) {
                continue;
            }

            ItemStack itemStack = contents[i];
            if (Objects.isNull(itemStack) || itemStack.getItemMeta() instanceof BlockStateMeta) {
                continue;
            }

            if (i != slot && matcher.test(itemStack, referenceItem)) {
                // Preserve any item currently occupying the slot (e.g. glass bottle after
                // drinking a water bottle) before overwriting it with the replenished stack
                ItemStack displaced = inventory.getItem(slot);
                if (Objects.nonNull(displaced) && displaced.getType() != Material.AIR) {
                    if (!inventory.addItem(displaced.clone()).isEmpty()) {
                        return;
                    }
                }
                inventory.setItem(slot, new ItemStack(contents[i]));
                inventory.setItem(i, null);
                player.updateInventory();
                player.playSound(player.getLocation(), Sound.ENTITY_CHICKEN_EGG, 1.0F, 1.5F);
                return;
            }
        }

        // No direct match found - check inside shulker boxes
        if (!player.hasPermission("aranarth.shulker")) {
            return;
        }
        for (int i = 0; i < inventory.getSize(); i++) {
            if (i >= 36) {
                continue;
            }

            ItemStack itemStack = contents[i];
            if (Objects.isNull(itemStack)) {
                continue;
            }

            if (itemStack.getItemMeta() instanceof BlockStateMeta im) {
                if (im.getBlockState() instanceof ShulkerBox shulker) {
                    Inventory shulkerInventory = shulker.getInventory();
                    ItemStack[] shulkerContents = shulkerInventory.getContents();
                    for (int j = 0; j < shulkerInventory.getSize(); j++) {
                        if (Objects.nonNull(shulkerContents[j]) && matcher.test(shulkerContents[j], referenceItem)) {
                            // Preserve any item currently occupying the slot before overwriting it
                            ItemStack displaced = inventory.getItem(slot);
                            if (Objects.nonNull(displaced) && displaced.getType() != Material.AIR) {
                                if (!inventory.addItem(displaced.clone()).isEmpty()) {
                                    return;
                                }
                            }
                            ItemStack replenished = new ItemStack(shulkerContents[j]);
                            CropUtils.updateSeedLore(replenished, player.getWorld());
                            inventory.setItem(slot, replenished);
                            shulkerInventory.setItem(j, null);
                            shulker.update();
                            im.setBlockState(shulker);
                            itemStack.setItemMeta(im);
                            inventory.setItem(i, itemStack);
                            contents[i].setItemMeta(im);
                            player.updateInventory();
                            player.playSound(player.getLocation(), Sound.ENTITY_CHICKEN_EGG, 1.0F, 1.5F);
                            return;
                        }
                    }
                }
            }
        }
    }
}
